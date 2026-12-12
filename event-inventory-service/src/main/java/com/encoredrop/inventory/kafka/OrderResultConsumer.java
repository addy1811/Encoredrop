package com.encoredrop.inventory.kafka;

import com.encoredrop.inventory.security.EventSigner;
import com.encoredrop.inventory.service.SeatStatusService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderResultConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderResultConsumer.class);

    private final SeatStatusService seatStatusService;
    private final EventSigner orderEventSigner;

    public OrderResultConsumer(SeatStatusService seatStatusService,
                               @Value("${security.order-event-secret}") String orderEventSecret) {
        this.seatStatusService = seatStatusService;
        this.orderEventSigner = new EventSigner(orderEventSecret);
    }

    @KafkaListener(topics = KafkaTopics.ORDER_CONFIRMED)
    public void onOrderConfirmed(OrderConfirmedEvent event) {
        boolean complete = event != null && event.orderId() != null && event.seatId() != null
                && event.eventId() != null && event.holdId() != null;
        // Anyone who can write to Kafka could otherwise mark a held seat SOLD without paying.
        if (!complete || !orderEventSigner.verify(event.signature(),
                event.orderId(), event.seatId(), event.eventId(), event.holdId())) {
            log.error("Rejected OrderConfirmed with a missing or invalid signature: {}", event);
            return;
        }
        seatStatusService.confirmSale(event.seatId(), event.holdId());
    }

    @KafkaListener(topics = KafkaTopics.SEAT_RELEASE_REQUIRED)
    public void onSeatReleaseRequested(SeatReleaseRequest event) {
        if (event == null || event.seatId() == null || event.holdId() == null) {
            log.error("Rejected malformed SeatReleaseRequest: {}", event);
            return;
        }
        seatStatusService.releaseHold(event.seatId(), event.holdId());
    }
}
