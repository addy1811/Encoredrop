package com.encoredrop.inventory.kafka;

import java.util.UUID;

public record SeatReleaseRequest(UUID orderId, UUID seatId, UUID holdId) {
    
}
