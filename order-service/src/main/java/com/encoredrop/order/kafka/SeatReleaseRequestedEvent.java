package com.encoredrop.order.kafka;
 
import java.util.UUID;

public record SeatReleaseRequestedEvent(UUID orderId , UUID seatId , UUID holdId) {
    
}
