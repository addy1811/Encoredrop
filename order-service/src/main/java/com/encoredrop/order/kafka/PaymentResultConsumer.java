package com.encoredrop.order.kafka;

import com.encoredrop.order.service.OrderService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Only PaymentCompleted is consumed, and only if its signature checks out. There is deliberately no
 * PaymentFailed listener: a seat is released only when the order expires, never on someone's say-so.
 */
@Component
public class PaymentResultConsumer {

    private final OrderService orderService;

    public PaymentResultConsumer(OrderService orderService) {
        this.orderService = orderService;
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_COMPLETED, groupId = "order-service")
    public void onPaymentCompleted(PaymentCompletedEvent event) {
        orderService.handlePaymentCompleted(event);
    }
}
