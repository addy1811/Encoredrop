package com.encoredrop.order.dto;

import com.encoredrop.order.entity.Order;
import com.encoredrop.order.entity.OrderStatus;

import java.time.Instant;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        UUID eventId,
        UUID seatId,
        long amountCents,
        OrderStatus status,
        Instant createdAt
) {
    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getEventId(),
                order.getSeatId(),
                order.getAmountCents(),
                order.getStatus(),
                order.getCreatedAt()
        );
    }
}