package com.zhiqu.server.truthgame;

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

import static com.zhiqu.server.truthgame.TruthGameDtos.*;

@RestController
public class TruthGameController {
    private final TruthGameService games;
    public TruthGameController(TruthGameService games) { this.games = games; }
    @PostMapping("/api/truth-game-rooms") ResponseEntity<TruthGameSnapshot> create(@Valid @RequestBody CreateRoomRequest request, Authentication auth) { return ResponseEntity.status(HttpStatus.CREATED).body(games.create(auth.getName(), request)); }
    @PostMapping("/api/truth-game-rooms/join") TruthGameSnapshot join(@Valid @RequestBody JoinRoomRequest request, Authentication auth) { return games.join(auth.getName(), request); }
    @GetMapping("/api/truth-game-rooms/active") TruthGameSnapshot active(Authentication auth) { return games.active(auth.getName()); }
    @GetMapping("/api/truth-game-rooms/{roomId}") TruthGameSnapshot get(@PathVariable String roomId, Authentication auth) { return games.get(auth.getName(), roomId); }
    @DeleteMapping("/api/truth-game-rooms/{roomId}") TruthGameSnapshot cancel(@PathVariable String roomId, Authentication auth) { return games.cancel(auth.getName(), roomId); }
    @PostMapping("/api/truth-game-rooms/{roomId}/constraint") TruthGameSnapshot constraint(@PathVariable String roomId, @Valid @RequestBody ConstraintRequest request, Authentication auth) { return games.useConstraint(auth.getName(), roomId, request); }
    @PostMapping("/api/truth-game-rooms/{roomId}/signal") TruthGameSnapshot signal(@PathVariable String roomId, @Valid @RequestBody ActionRequest request, Authentication auth) { return games.useSignal(auth.getName(), roomId, request); }
    @PostMapping("/api/truth-game-rooms/{roomId}/questions") TruthGameSnapshot ask(@PathVariable String roomId, @Valid @RequestBody TextRequest request, Authentication auth) { return games.ask(auth.getName(), roomId, request); }
    @PostMapping("/api/truth-game-rooms/{roomId}/answers") TruthGameSnapshot answer(@PathVariable String roomId, @Valid @RequestBody TextRequest request, Authentication auth) { return games.answer(auth.getName(), roomId, request); }
    @PostMapping("/api/truth-game-rooms/{roomId}/peek") PeekResponse peek(@PathVariable String roomId, @Valid @RequestBody ActionRequest request, Authentication auth) { return games.peek(auth.getName(), roomId, request); }
    @PostMapping("/api/truth-game-rooms/{roomId}/mirror") MirrorResponse mirror(@PathVariable String roomId, @Valid @RequestBody MirrorRequest request, Authentication auth) { return games.mirror(auth.getName(), roomId, request); }
    @PostMapping("/api/truth-game-rooms/{roomId}/vote") TruthGameSnapshot vote(@PathVariable String roomId, @Valid @RequestBody SlotRequest request, Authentication auth) { return games.vote(auth.getName(), roomId, request); }
    @PostMapping("/api/truth-game-rooms/{roomId}/evidence") TruthGameSnapshot evidence(@PathVariable String roomId, @Valid @RequestBody EvidenceRequest request, Authentication auth) { return games.chooseEvidence(auth.getName(), roomId, request); }
    @PostMapping("/api/truth-game-rooms/{roomId}/swap") TruthGameSnapshot swap(@PathVariable String roomId, @Valid @RequestBody ActionRequest request, Authentication auth) { return games.swap(auth.getName(), roomId, request); }
}
