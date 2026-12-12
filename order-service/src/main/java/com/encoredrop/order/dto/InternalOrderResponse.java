package com.encoredrop.order.dto;

import com.encoredrop.order.entity.Order;

import java.util.UUID;

/** Only for service-to-service calls (/internal/**), never exposed through the gateway. */
public record InternalOrderResponse(UUID id, UUID userId, UUID eventId, UUID seatId, UUID holdId,
                                    long amountCents, String status) {
    public static InternalOrderResponse from(Order o) {
        return new InternalOrderResponse(o.getId(), o.getUserId(), o.getEventId(), o.getSeatId(),
                o.getHoldId(), o.getAmountCents(), o.getStatus().name());
    }
}
