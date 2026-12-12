package com.encoredrop.order.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EventSignerConfig {

    /** Verifies PaymentCompleted events: only payment-service knows this secret. */
    @Bean
    public EventSigner paymentEventSigner(@Value("${security.payment-event-secret}") String secret) {
        return new EventSigner(secret);
    }

    /** Signs OrderConfirmed events: only order-service can sign, inventory verifies. */
    @Bean
    public EventSigner orderEventSigner(@Value("${security.order-event-secret}") String secret) {
        return new EventSigner(secret);
    }
}
