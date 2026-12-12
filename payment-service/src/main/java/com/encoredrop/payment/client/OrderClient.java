package com.encoredrop.payment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/** Reads the order (owner, amount, status) from order-service, the source of truth. */
@Component
public class OrderClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record InternalOrder(UUID id, UUID userId, UUID eventId, UUID seatId, UUID holdId,
                                long amountCents, String status) {
    }

    private final RestClient client;

    public OrderClient(@Qualifier("orderRestClient") RestClient client) {
        this.client = client;
    }

    public InternalOrder get(UUID orderId) {
        try {
            InternalOrder order = client.get().uri("/internal/orders/{id}", orderId).retrieve().body(InternalOrder.class);
            if (order == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Order service returned nothing.");
            }
            return order;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found.");
        }
    }
}
