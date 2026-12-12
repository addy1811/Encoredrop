package com.encoredrop.payment.outbox;

import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

/**
 * Call this inside the same @Transactional method that changes the database. The event is stored
 * with that change and only sent to Kafka after the transaction commits (see OutboxRelay).
 */
@Service
public class OutboxService {

    private final OutboxRepository repository;
    private final JacksonJsonSerializer<Object> serializer = new JacksonJsonSerializer<>();

    public OutboxService(OutboxRepository repository) {
        this.repository = repository;
    }

    /** @param eventType the logical type token consumers map in spring.json.type.mapping, e.g. "orderConfirmed" */
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(String topic, String key, String eventType, Object event) {
        String json = new String(serializer.serialize(topic, event), StandardCharsets.UTF_8);
        repository.save(new OutboxEvent(topic, key, eventType, json));
    }
}
