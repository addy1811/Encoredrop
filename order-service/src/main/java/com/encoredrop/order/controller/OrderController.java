package com.encoredrop.order.controller;

import com.encoredrop.order.dto.CreateOrderRequest;
import com.encoredrop.order.dto.OrderResponse;
import com.encoredrop.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse createOrder(@Valid @RequestBody CreateOrderRequest request,
                                     @RequestAttribute("userId") UUID userId) {
        return orderService.createOrder(request, userId);
    }

    /** Owner or admin only; anyone else gets the same 404 as a missing order. */
    @GetMapping("/{orderId}")
    public OrderResponse getOrder(@PathVariable UUID orderId,
                                  @RequestAttribute("userId") UUID userId,
                                  @RequestAttribute("role") String role) {
        return orderService.getOrder(orderId, userId, "ADMIN".equals(role));
    }
}
