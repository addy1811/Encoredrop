package com.encoredrop.order.controller;

import com.encoredrop.order.dto.InternalOrderResponse;
import com.encoredrop.order.service.OrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Called by payment-service with the internal service key (enforced by JwtAuthFilter). */
@RestController
public class InternalOrderController {

    private final OrderService orderService;

    public InternalOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/internal/orders/{orderId}")
    public InternalOrderResponse get(@PathVariable UUID orderId) {
        return orderService.getInternal(orderId);
    }
}
