package com.encoredrop.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * POST /api/orders body. There is deliberately no userId or amount: the user comes from the access
 * token and the price from event-inventory-service. Extra fields an older client still sends are ignored.
 */
public record CreateOrderRequest(
        @NotBlank @Size(max = 100) String idempotencyKey,
        @NotNull UUID eventId,
        @NotNull UUID seatId,
        @NotNull UUID holdId
) {
}
