package com.zhiqu.server.mentor;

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

import java.util.List;

import static com.zhiqu.server.mentor.MentorDtos.ConfirmRequest;
import static com.zhiqu.server.mentor.MentorDtos.CreateRoomRequest;
import static com.zhiqu.server.mentor.MentorDtos.JoinRoomRequest;
import static com.zhiqu.server.mentor.MentorDtos.LearningTaskResponse;
import static com.zhiqu.server.mentor.MentorDtos.ReviewRequest;
import static com.zhiqu.server.mentor.MentorDtos.RoomSnapshot;
import static com.zhiqu.server.mentor.MentorDtos.SubmissionRequest;

@RestController
public class MentorController {
    private final MentorService mentorService;

    public MentorController(MentorService mentorService) {
        this.mentorService = mentorService;
    }

    @GetMapping("/api/learning-tasks")
    List<LearningTaskResponse> tasks() {
        return mentorService.listTasks();
    }

    @PostMapping("/api/mentor-rooms")
    ResponseEntity<RoomSnapshot> create(
            @Valid @RequestBody CreateRoomRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mentorService.create(authentication.getName(), request));
    }

    @PostMapping("/api/mentor-rooms/join")
    RoomSnapshot join(@Valid @RequestBody JoinRoomRequest request, Authentication authentication) {
        return mentorService.join(authentication.getName(), request);
    }

    @GetMapping("/api/mentor-rooms/active")
    RoomSnapshot active(Authentication authentication) {
        return mentorService.active(authentication.getName());
    }

    @GetMapping("/api/mentor-rooms/{roomId}")
    RoomSnapshot get(@PathVariable String roomId, Authentication authentication) {
        return mentorService.get(authentication.getName(), roomId);
    }

    @DeleteMapping("/api/mentor-rooms/{roomId}")
    RoomSnapshot cancel(@PathVariable String roomId, Authentication authentication) {
        return mentorService.cancel(authentication.getName(), roomId);
    }

    @PostMapping("/api/mentor-rooms/{roomId}/submission")
    RoomSnapshot submit(
            @PathVariable String roomId,
            @Valid @RequestBody SubmissionRequest request,
            Authentication authentication
    ) {
        return mentorService.submit(authentication.getName(), roomId, request);
    }

    @PostMapping("/api/mentor-rooms/{roomId}/review")
    RoomSnapshot review(
            @PathVariable String roomId,
            @Valid @RequestBody ReviewRequest request,
            Authentication authentication
    ) {
        return mentorService.review(authentication.getName(), roomId, request);
    }

    @PostMapping("/api/mentor-rooms/{roomId}/confirm")
    RoomSnapshot confirm(
            @PathVariable String roomId,
            @Valid @RequestBody ConfirmRequest request,
            Authentication authentication
    ) {
        return mentorService.confirm(authentication.getName(), roomId, request);
    }
}
