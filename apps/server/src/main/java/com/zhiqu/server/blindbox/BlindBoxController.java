package com.zhiqu.server.blindbox;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import static com.zhiqu.server.blindbox.BlindBoxDtos.*;

@RestController
class BlindBoxController {
    private final BlindBoxService games;

    BlindBoxController(BlindBoxService games) { this.games = games; }

    @PostMapping("/api/blind-box-rooms")
    ResponseEntity<BlindBoxSnapshot> create(@Valid @RequestBody CreateRoomRequest request, Authentication authentication) { return ResponseEntity.status(201).body(games.create(authentication.getName(), request)); }
    @PostMapping("/api/blind-box-rooms/join")
    BlindBoxSnapshot join(@Valid @RequestBody JoinRoomRequest request, Authentication authentication) { return games.join(authentication.getName(), request); }
    @GetMapping("/api/blind-box-rooms/active")
    BlindBoxSnapshot active(Authentication authentication) { return games.active(authentication.getName()); }
    @GetMapping("/api/blind-box-rooms/{roomId}")
    BlindBoxSnapshot get(@PathVariable String roomId, Authentication authentication) { return games.get(authentication.getName(), roomId); }
    @DeleteMapping("/api/blind-box-rooms/{roomId}")
    BlindBoxSnapshot cancel(@PathVariable String roomId, Authentication authentication) { return games.cancel(authentication.getName(), roomId); }
    @PostMapping("/api/blind-box-rooms/{roomId}/questions")
    BlindBoxSnapshot ask(@PathVariable String roomId, @Valid @RequestBody QuestionRequest request, Authentication authentication) { return games.ask(authentication.getName(), roomId, request); }
    @PostMapping("/api/blind-box-rooms/{roomId}/finish-discovery")
    BlindBoxSnapshot finishDiscovery(@PathVariable String roomId, @Valid @RequestBody FinishDiscoveryRequest request, Authentication authentication) { return games.finishDiscovery(authentication.getName(), roomId, request); }
    @PostMapping(value = "/api/blind-box-rooms/{roomId}/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    BlindBoxSnapshot audio(@PathVariable String roomId, @RequestParam String requestId, @RequestParam MultipartFile audio, Authentication authentication) { return games.uploadAudio(authentication.getName(), roomId, requestId, audio); }
    @PostMapping("/api/blind-box-rooms/{roomId}/prompt")
    BlindBoxSnapshot prompt(@PathVariable String roomId, @Valid @RequestBody PromptRequest request, Authentication authentication) { return games.submitPrompt(authentication.getName(), roomId, request); }
    @PostMapping("/api/blind-box-rooms/{roomId}/retry-judge")
    BlindBoxSnapshot retry(@PathVariable String roomId, @Valid @RequestBody RetryRequest request, Authentication authentication) { return games.retryJudge(authentication.getName(), roomId, request); }
    @PostMapping("/api/blind-box-rooms/{roomId}/swap")
    BlindBoxSnapshot swap(@PathVariable String roomId, @Valid @RequestBody SwapRequest request, Authentication authentication) { return games.swap(authentication.getName(), roomId, request); }
    @GetMapping("/api/blind-box-rooms/{roomId}/media/{mediaKey:.+}")
    ResponseEntity<org.springframework.core.io.FileSystemResource> media(@PathVariable String roomId, @PathVariable String mediaKey, Authentication authentication) {
        BlindBoxMediaPayload media = games.mediaFor(authentication.getName(), roomId, mediaKey);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(media.contentType())).body(media.resource());
    }
}
