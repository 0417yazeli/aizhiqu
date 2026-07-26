package com.zhiqu.server.blindbox;

import com.zhiqu.server.config.AiProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Base64;
import java.util.List;
import java.util.Map;

@Component
class QwenClient {
    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient client = RestClient.builder().build();

    QwenClient(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    BlindBoxTaskEntity generateTask() {
        String result = json("""
                你是儿童AI通识游戏的关卡编辑。只返回JSON对象，字段为 vagueRequirement、hiddenDetails、questions、sketchPrompt。
                生成一个安全、积极、适合7至14岁、可用于生图沟通训练的任务。questions必须正好3个简短中文追问。
                sketchPrompt只能描述表面需求，绝不能泄露hiddenDetails。""", "生成一条新关卡。", null);
        JsonNode node = objectMapper.readTree(result);
        JsonNode questionNode = node.path("questions");
        if (!questionNode.isArray() || questionNode.size() != 3) throw new IllegalStateException("AI任务问题格式不完整");
        List<String> questions = List.of(questionNode.get(0).asText(), questionNode.get(1).asText(), questionNode.get(2).asText());
        String sketchPrompt = node.path("sketchPrompt").asText().replaceAll("\\s+", " ").trim();
        if (questions.stream().anyMatch(String::isBlank) || sketchPrompt.isBlank()) throw new IllegalStateException("AI任务格式不完整");
        // Percent-encoding Chinese text expands each character; keep the persisted Pollinations URL below its 1000-character limit.
        if (sketchPrompt.length() > 60) sketchPrompt = sketchPrompt.substring(0, 60);
        String sketchUrl = "https://image.pollinations.ai/prompt/" + java.net.URLEncoder.encode("simple black ink line art, " + sketchPrompt + ", white background, no text", java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20") + "?width=512&height=512&nologo=true";
        return new BlindBoxTaskEntity("AI", sketchUrl, node.path("vagueRequirement").asText(), node.path("hiddenDetails").asText(), questions);
    }

    String answerQuestion(String hiddenDetails, String question, List<BlindBoxDtos.DiscoveryEntry> history) {
        String historyText = history.stream().map(entry -> "问：" + entry.question() + " 答：" + entry.answer()).reduce("", (a, b) -> a + "\n" + b);
        String raw = chat("你是严格但幽默的内置甲方。真实隐藏要求是【" + hiddenDetails + "】。只回答当前问题，不能主动透露未被问到的隐藏细节；最多60字。已问历史：" + historyText + "。只返回JSON：{\"answer\":\"...\"}", question);
        String answer = objectMapper.readTree(raw).path("answer").asText();
        return answer.isBlank() ? "甲方正在喝茶，请换个问法。" : answer;
    }

    BlindBoxJudgeResult judge(String hiddenDetails, String prompt, byte[] imageBytes) {
        String instruction = """
                你是严格但幽默的甲方面试官。对比真实隐藏要求、设计师Prompt与生成图。
                只返回JSON：promptScore、imageScore、totalScore、comment、matchedDetails、missingDetails。
                分数0-100，totalScore必须等于promptScore*0.6+imageScore*0.4四舍五入；comment不超过50字；数组均为中文短语。
                """;
        String imageUrl = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(imageBytes);
        String result = json(instruction + "真实隐藏要求：【" + hiddenDetails + "】\n设计师Prompt：【" + prompt + "】", "请验收这张图。", imageUrl);
        JsonNode node = objectMapper.readTree(result);
        int promptScore = bounded(node.path("promptScore").asInt());
        int imageScore = bounded(node.path("imageScore").asInt());
        int totalScore = Math.round(promptScore * 0.6f + imageScore * 0.4f);
        return new BlindBoxJudgeResult(promptScore, imageScore, totalScore, node.path("comment").asText("甲方正在整理验收单。"), strings(node.path("matchedDetails")), strings(node.path("missingDetails")));
    }

    private String chat(String system, String user) { return json(system, user, null); }

    private String json(String system, String user, String imageUrl) {
        if (apiKey().isBlank() || baseUrl().isBlank()) throw new IllegalStateException("AI服务尚未配置");
        Object content = imageUrl == null ? user : List.of(Map.of("type", "text", "text", user), Map.of("type", "image_url", "image_url", Map.of("url", imageUrl)));
        Map<String, Object> body = Map.of(
                "model", model(),
                "temperature", 0.2,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", content))
        );
        String response = client.post().uri(baseUrl().replaceAll("/+$", "") + "/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + apiKey())
                .body(objectMapper.writeValueAsString(body)).retrieve().body(String.class);
        JsonNode payload = objectMapper.readTree(response);
        String answer = payload.path("choices").get(0).path("message").path("content").asText();
        if (answer.isBlank()) throw new IllegalStateException("AI没有返回可用内容");
        return answer;
    }

    private int bounded(int value) { return Math.max(0, Math.min(100, value)); }
    private String baseUrl() { return nonBlank(properties.baseUrl(), System.getenv("DASHSCOPE_BASE_URL")); }
    private String apiKey() { return nonBlank(properties.apiKey(), System.getenv("DASHSCOPE_API_KEY")); }
    private String model() { return nonBlank(properties.model(), System.getenv("DASHSCOPE_MODEL"), "qwen3.7-flash"); }
    private String nonBlank(String... values) { for (String value : values) if (value != null && !value.isBlank()) return value; return ""; }
    private List<String> strings(JsonNode node) {
        if (!node.isArray()) return List.of();
        java.util.ArrayList<String> result = new java.util.ArrayList<>();
        for (JsonNode item : node) if (!item.asText().isBlank()) result.add(item.asText());
        return List.copyOf(result);
    }
}
