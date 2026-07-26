package com.zhiqu.server.magic;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static com.zhiqu.server.magic.MagicGameDtos.CastRequest;
import static com.zhiqu.server.magic.MagicGameDtos.CreateRoomRequest;
import static com.zhiqu.server.magic.MagicGameDtos.JoinRoomRequest;
import static com.zhiqu.server.magic.MagicGameDtos.MagicGameSnapshot;
import static com.zhiqu.server.magic.MagicGameDtos.SwapRequest;

@RestController
public class MagicGameController {
    private final MagicGameService magicGames;

    public MagicGameController(MagicGameService magicGames) { this.magicGames = magicGames; }

    @PostMapping("/api/magic-game-rooms")
    ResponseEntity<MagicGameSnapshot> create(@Valid @RequestBody CreateRoomRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(magicGames.create(authentication.getName(), request));
    }

    @PostMapping("/api/magic-game-rooms/join")
    MagicGameSnapshot join(@Valid @RequestBody JoinRoomRequest request, Authentication authentication) {
        return magicGames.join(authentication.getName(), request);
    }

    @GetMapping("/api/magic-game-rooms/active")
    MagicGameSnapshot active(Authentication authentication) { return magicGames.active(authentication.getName()); }

    @GetMapping("/api/magic-game-rooms/{roomId}")
    MagicGameSnapshot get(@PathVariable String roomId, Authentication authentication) { return magicGames.get(authentication.getName(), roomId); }

    @DeleteMapping("/api/magic-game-rooms/{roomId}")
    MagicGameSnapshot cancel(@PathVariable String roomId, Authentication authentication) { return magicGames.cancel(authentication.getName(), roomId); }

    @PostMapping("/api/magic-game-rooms/{roomId}/mentor-cast")
    MagicGameSnapshot castMentor(@PathVariable String roomId, @Valid @RequestBody CastRequest request, Authentication authentication) {
        return magicGames.castMentor(authentication.getName(), roomId, request);
    }

    @PostMapping("/api/magic-game-rooms/{roomId}/novice-cast")
    MagicGameSnapshot castNovice(@PathVariable String roomId, @Valid @RequestBody CastRequest request, Authentication authentication) {
        return magicGames.castNovice(authentication.getName(), roomId, request);
    }

    @PostMapping("/api/magic-game-rooms/{roomId}/swap")
    MagicGameSnapshot swap(@PathVariable String roomId, @Valid @RequestBody SwapRequest request, Authentication authentication) {
        return magicGames.swap(authentication.getName(), roomId, request);
    }
}
