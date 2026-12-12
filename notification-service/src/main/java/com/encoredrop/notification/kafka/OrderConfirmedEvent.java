package com.encoredrop.notification.kafka;

import java.util.UUID;

public record OrderConfirmedEvent(UUID orderId, UUID seatId, UUID eventId, UUID holdId, String signature) {
}
