package com.encoredrop.waitingroom.dto;

import jakarta.validation.constraints.NotBlank;

public record JoinQueueRequest(
        @NotBlank String eventId,
        @NotBlank String userId
) {
}
 