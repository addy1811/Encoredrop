package com.encoredrop.notification.kafka;

import com.encoredrop.notification.service.NotificationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;


 @Component
public class OrderConfirmedConsumer {
 
    private final NotificationService notificationService;
 
    public OrderConfirmedConsumer(NotificationService notificationService) {
        this.notificationService = notificationService;
    }
 
    @KafkaListener(topics = KafkaTopics.ORDER_CONFIRMED)
    public void onOrderConfirmed(OrderConfirmedEvent event) {
        notificationService.sendOrderConfirmation(event);
    }
}
