package com.zhiqu.server.blindbox;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

@Service
class BlindBoxJobService {
    private final BlindBoxRoomRepository rooms;
    private final BlindBoxTaskRepository tasks;
    private final BlindBoxMediaStorage media;
    private final QwenClient qwen;
    private final BlindBoxNotifier notifier;
    private final TransactionTemplate transactions;
    private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();

    BlindBoxJobService(BlindBoxRoomRepository rooms, BlindBoxTaskRepository tasks, BlindBoxMediaStorage media, QwenClient qwen,
                       BlindBoxNotifier notifier, PlatformTransactionManager transactionManager) {
        this.rooms = rooms; this.tasks = tasks; this.media = media; this.qwen = qwen; this.notifier = notifier;
        this.transactions = new TransactionTemplate(transactionManager);
        this.transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void process(BlindBoxJobRequested event) {
        try {
            BlindBoxJobInput input = transactions.execute(status -> prepare(event.roomId()));
            if (input == null) return;
            byte[] image = input.imageBytes();
            if (image == null) {
                image = downloadImage(input.prompt());
                byte[] downloadedImage = image;
                transactions.executeWithoutResult(status -> persistImage(input.roomId(), downloadedImage));
            }
            BlindBoxJudgeResult result = judgeWithRetries(input.hiddenDetails(), input.prompt(), image);
            transactions.executeWithoutResult(status -> finishJudge(input.roomId(), result));
        } catch (Exception exception) {
            transactions.executeWithoutResult(status -> markFailed(event.roomId()));
        }
    }

    private BlindBoxJobInput prepare(String roomId) {
        BlindBoxRoomEntity room = rooms.findLockedById(roomId).orElse(null);
        if (room == null || (room.getStatus() != BlindBoxGameStatus.IMAGE_GENERATING && room.getStatus() != BlindBoxGameStatus.AI_JUDGING)) return null;
        BlindBoxTaskEntity task = tasks.findById(room.getTaskId()).orElseThrow();
        try {
            byte[] image = room.getImageMediaKey() == null ? null : media.load(room.getImageMediaKey()).getInputStream().readAllBytes();
            return new BlindBoxJobInput(room.getId(), task.getHiddenDetails(), room.getDesignerPrompt(), image);
        } catch (Exception exception) {
            throw new IllegalStateException("无法读取生成图", exception);
        }
    }

    private void persistImage(String roomId, byte[] image) {
        BlindBoxRoomEntity room = rooms.findLockedById(roomId).orElse(null);
        if (room == null || room.getStatus() != BlindBoxGameStatus.IMAGE_GENERATING || room.getImageMediaKey() != null) return;
        room.setImage(media.store(image, "jpg"));
        rooms.save(room); notifier.roomUpdated(room);
    }

    private void finishJudge(String roomId, BlindBoxJudgeResult result) {
        BlindBoxRoomEntity room = rooms.findLockedById(roomId).orElse(null);
        if (room == null || (room.getStatus() != BlindBoxGameStatus.IMAGE_GENERATING && room.getStatus() != BlindBoxGameStatus.AI_JUDGING)) return;
        room.finishJudge(result);
        rooms.save(room); notifier.roomUpdated(room);
    }

    private void markFailed(String roomId) {
        BlindBoxRoomEntity room = rooms.findLockedById(roomId).orElse(null);
        if (room == null || (room.getStatus() != BlindBoxGameStatus.IMAGE_GENERATING && room.getStatus() != BlindBoxGameStatus.AI_JUDGING)) return;
        room.judgeFailed("AI验收暂时不可用，请稍后重新评分");
        rooms.save(room); notifier.roomUpdated(room);
    }

    private byte[] downloadImage(String prompt) throws Exception {
        String encoded = URLEncoder.encode(prompt + "，高质量插画，无文字", StandardCharsets.UTF_8).replace("+", "%20");
        URI uri = URI.create("https://image.pollinations.ai/prompt/" + encoded + "?width=768&height=768&nologo=true");
        HttpResponse<byte[]> response = http.send(HttpRequest.newBuilder(uri).GET().header("Accept", "image/*").build(), HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300 || response.body().length < 256) throw new IllegalStateException("图片生成失败");
        return response.body();
    }

    private BlindBoxJudgeResult judgeWithRetries(String hiddenDetails, String prompt, byte[] image) {
        RuntimeException lastError = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return qwen.judge(hiddenDetails, prompt, image);
            } catch (RuntimeException error) {
                lastError = error;
            }
        }
        throw lastError == null ? new IllegalStateException("评分服务不可用") : lastError;
    }

    private record BlindBoxJobInput(String roomId, String hiddenDetails, String prompt, byte[] imageBytes) {}
}
