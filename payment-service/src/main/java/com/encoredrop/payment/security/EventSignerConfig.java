package com.encoredrop.payment.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EventSignerConfig {

    /** Only payment-service holds this secret, so only payment-service can produce a valid PaymentCompleted. */
    @Bean
    public EventSigner paymentEventSigner(@Value("${security.payment-event-secret}") String secret) {
        return new EventSigner(secret);
    }
}
