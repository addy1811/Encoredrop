package com.encoredrop.notification.service;

import com.encoredrop.notification.kafka.OrderConfirmedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public void sendOrderConfirmation(OrderConfirmedEvent event) {
        log.info("[SIMULATED EMAIL/SMS] Order {} confirmed — seat {} for event {}",
                event.orderId(), event.seatId(), event.eventId());
    }
}