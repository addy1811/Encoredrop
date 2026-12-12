package com.encoredrop.waitingroom.dto;

public record JoinQueueResponse(
        String eventId,
        String userId,
        long position,
        long estimatedWaitSeconds
) {
}
 