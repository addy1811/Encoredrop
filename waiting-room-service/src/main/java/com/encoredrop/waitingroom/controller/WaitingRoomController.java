package com.encoredrop.waitingroom.controller;

import com.encoredrop.waitingroom.dto.AdmissionStatusResponse;
import com.encoredrop.waitingroom.dto.JoinQueueRequest;
import com.encoredrop.waitingroom.dto.JoinQueueResponse;
import com.encoredrop.waitingroom.security.AccessTokenParser;
import com.encoredrop.waitingroom.service.WaitingRoomService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

/** Reached via the Gateway at /api/waiting-room/**. Both calls need the user's access token. */
@RestController
@RequestMapping("/api/waiting-room")
public class WaitingRoomController {

    private final WaitingRoomService waitingRoomService;
    private final AccessTokenParser tokenParser;

    public WaitingRoomController(WaitingRoomService waitingRoomService, AccessTokenParser tokenParser) {
        this.waitingRoomService = waitingRoomService;
        this.tokenParser = tokenParser;
    }

    @PostMapping("/join")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Mono<JoinQueueResponse> join(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody JoinQueueRequest request) {
        String userId = tokenParser.requireUserId(authorization);
        // The body's userId is kept for older clients but must match the token; you can only queue as yourself.
        if (!userId.equals(request.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only join the queue as yourself.");
        }
        return waitingRoomService.join(request.eventId(), userId);
    }

    @GetMapping("/status")
    public Mono<AdmissionStatusResponse> status(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam String eventId,
            @RequestParam String userId) {
        String authenticated = tokenParser.requireUserId(authorization);
        if (!authenticated.equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only check your own place in the queue.");
        }
        return waitingRoomService.checkStatus(eventId, authenticated);
    }
}
