package com.encoredrop.order.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/** Asks event-inventory-service whether a hold is real, unexpired, for this event, and what the seat really costs. */
@Component
public class InventoryClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record HoldCheck(UUID seatId, UUID eventId, long priceCents, UUID holdId, UUID buyerUserId, boolean valid) {
    }

    private final RestClient client;

    public InventoryClient(@LoadBalanced RestClient.Builder builder,
                           @Value("${security.internal-api-key}") String internalKey) {
        this.client = builder.clone()
                .baseUrl("http://event-inventory-service")
                .defaultHeader("X-Internal-Key", internalKey)
                .build();
    }

    public HoldCheck check(UUID seatId, UUID holdId, UUID eventId) {
        try {
            HoldCheck result = client.get()
                    .uri("/internal/seats/{seatId}/hold-check?holdId={holdId}&eventId={eventId}", seatId, holdId, eventId)
                    .retrieve().body(HoldCheck.class);
            if (result == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Seat service returned nothing.");
            }
            return result;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Seat not found.");
        }
    }
}