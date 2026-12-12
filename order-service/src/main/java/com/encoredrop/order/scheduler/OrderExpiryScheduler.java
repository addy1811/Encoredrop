package com.encoredrop.order.scheduler;

import com.encoredrop.order.service.OrderService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OrderExpiryScheduler {

    private final OrderService orderService;

    public OrderExpiryScheduler(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelay = 30_000)
    public void expire() {
        orderService.expireStaleOrders();
    }
}
