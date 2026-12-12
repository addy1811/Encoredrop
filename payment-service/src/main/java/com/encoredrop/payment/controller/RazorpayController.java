package com.encoredrop.payment.controller;

import com.encoredrop.payment.service.RazorpayPaymentService;
import com.encoredrop.payment.service.RazorpayPaymentService.RazorpayOrderResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

/** Reached via the gateway at /api/payments/**. Everything except the webhook needs the buyer's access token. */
@RestController
@RequestMapping("/api/payments/razorpay")
public class RazorpayController {

    public record CreateRequest(@NotNull UUID orderId) {}

    public record VerifyRequest(@NotNull UUID orderId,
                                @NotBlank @Size(max = 100) String razorpayOrderId,
                                @NotBlank @Size(max = 100) String razorpayPaymentId,
                                @NotBlank @Size(max = 200) String razorpaySignature) {}

    private final RazorpayPaymentService service;

    public RazorpayController(RazorpayPaymentService service) {
        this.service = service;
    }

    @PostMapping("/order")
    public RazorpayOrderResponse createOrder(@Valid @RequestBody CreateRequest request,
                                             @RequestAttribute("userId") UUID userId) {
        return service.createRazorpayOrder(request.orderId(), userId);
    }

    @PostMapping("/verify")
    public Map<String, String> verify(@Valid @RequestBody VerifyRequest r, @RequestAttribute("userId") UUID userId) {
        String result = service.verify(r.orderId(), userId, r.razorpayOrderId(), r.razorpayPaymentId(), r.razorpaySignature());
        return Map.of("status", result);
    }

    /** Authenticated by Razorpay's signature over the exact bytes received, not by a user token. */
    @PostMapping("/webhook")
    public Map<String, String> webhook(@RequestBody byte[] body,
                                       @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
                                       @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId) {
        service.handleWebhook(new String(body, StandardCharsets.UTF_8), signature, eventId);
        return Map.of("status", "OK");
    }
}
