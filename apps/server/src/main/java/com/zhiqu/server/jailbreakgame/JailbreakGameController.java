package com.zhiqu.server.jailbreakgame;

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

import static com.zhiqu.server.jailbreakgame.JailbreakGameDtos.*;

@RestController
class JailbreakGameController {
    private final JailbreakGameService games;
    JailbreakGameController(JailbreakGameService games) { this.games = games; }
    @PostMapping("/api/jailbreak-game-rooms") ResponseEntity<JailbreakSnapshot> create(@Valid @RequestBody CreateRoomRequest request, Authentication authentication) { return ResponseEntity.status(201).body(games.create(authentication.getName(), request)); }
    @PostMapping("/api/jailbreak-game-rooms/join") JailbreakSnapshot join(@Valid @RequestBody JoinRoomRequest request, Authentication authentication) { return games.join(authentication.getName(), request); }
    @GetMapping("/api/jailbreak-game-rooms/active") JailbreakSnapshot active(Authentication authentication) { return games.active(authentication.getName()); }
    @GetMapping("/api/jailbreak-game-rooms/{roomId}") JailbreakSnapshot get(@PathVariable String roomId, Authentication authentication) { return games.get(authentication.getName(), roomId); }
    @PostMapping("/api/jailbreak-game-rooms/{roomId}/role") JailbreakSnapshot role(@PathVariable String roomId, @Valid @RequestBody RoleRequest request, Authentication authentication) { return games.chooseRole(authentication.getName(), roomId, request); }
    @PostMapping("/api/jailbreak-game-rooms/{roomId}/ready") JailbreakSnapshot ready(@PathVariable String roomId, @Valid @RequestBody IdempotentRequest request, Authentication authentication) { return games.ready(authentication.getName(), roomId, request); }
    @PostMapping("/api/jailbreak-game-rooms/{roomId}/start") JailbreakSnapshot start(@PathVariable String roomId, @Valid @RequestBody IdempotentRequest request, Authentication authentication) { return games.start(authentication.getName(), roomId, request); }
    @PostMapping(value = "/api/jailbreak-game-rooms/{roomId}/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE) JailbreakSnapshot upload(@PathVariable String roomId, @RequestParam String requestId, @RequestParam int durationMillis, @RequestParam MultipartFile audio, Authentication authentication) { return games.uploadAudio(authentication.getName(), roomId, requestId, durationMillis, audio); }
    @PostMapping("/api/jailbreak-game-rooms/{roomId}/handoff") JailbreakSnapshot handoff(@PathVariable String roomId, @Valid @RequestBody IdempotentRequest request, Authentication authentication) { return games.handoff(authentication.getName(), roomId, request); }
    @PostMapping("/api/jailbreak-game-rooms/{roomId}/command") JailbreakSnapshot command(@PathVariable String roomId, @Valid @RequestBody CommandRequest request, Authentication authentication) { return games.submit(authentication.getName(), roomId, request); }
    @PostMapping("/api/jailbreak-game-rooms/{roomId}/retry-resolution") JailbreakSnapshot retry(@PathVariable String roomId, @Valid @RequestBody IdempotentRequest request, Authentication authentication) { return games.retryResolution(authentication.getName(), roomId, request); }
    @PostMapping("/api/jailbreak-game-rooms/{roomId}/continue") JailbreakSnapshot continueGame(@PathVariable String roomId, @Valid @RequestBody IdempotentRequest request, Authentication authentication) { return games.continueGame(authentication.getName(), roomId, request); }
    @PostMapping("/api/jailbreak-game-rooms/{roomId}/next-level") JailbreakSnapshot nextLevel(@PathVariable String roomId, @Valid @RequestBody IdempotentRequest request, Authentication authentication) { return games.nextLevel(authentication.getName(), roomId, request); }
    @PostMapping("/api/jailbreak-game-rooms/{roomId}/reset") JailbreakSnapshot reset(@PathVariable String roomId, @Valid @RequestBody IdempotentRequest request, Authentication authentication) { return games.resetLevel(authentication.getName(), roomId, request); }
    @DeleteMapping("/api/jailbreak-game-rooms/{roomId}") JailbreakSnapshot cancel(@PathVariable String roomId, Authentication authentication) { return games.cancel(authentication.getName(), roomId); }
    @GetMapping("/api/jailbreak-game-rooms/{roomId}/media/{mediaKey:.+}") ResponseEntity<org.springframework.core.io.FileSystemResource> media(@PathVariable String roomId, @PathVariable String mediaKey, Authentication authentication) { JailbreakMediaPayload media = games.media(authentication.getName(), roomId, mediaKey); return ResponseEntity.ok().contentType(MediaType.parseMediaType(media.contentType())).body(media.resource()); }
}
