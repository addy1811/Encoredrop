package com.encoredrop.payment.outbox;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Sends committed outbox rows to Kafka, oldest first. A failed send is retried on the next tick. */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository repository;
    private final KafkaTemplate<String, String> outboxKafkaTemplate;

    public OutboxRelay(OutboxRepository repository, KafkaTemplate<String, String> outboxKafkaTemplate) {
        this.repository = repository;
        this.outboxKafkaTemplate = outboxKafkaTemplate;
    }

    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void publishPending() {
        List<OutboxEvent> batch = repository.findTop50BySentAtIsNullOrderByCreatedAtAsc();
        for (OutboxEvent event : batch) {
            ProducerRecord<String, String> record =
                    new ProducerRecord<>(event.getTopic(), event.getMessageKey(), event.getPayload());
            // Same header the JSON serializer would add; consumers map this token to their own class.
            record.headers().add("__TypeId__", event.getEventType().getBytes(StandardCharsets.UTF_8));
            try {
                outboxKafkaTemplate.send(record).get(5, TimeUnit.SECONDS);
                event.markSent();
            } catch (Exception e) {
                log.warn("Outbox send failed for topic {}, will retry: {}", event.getTopic(), e.toString());
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                return;   // keep ordering: do not skip ahead of a failed event
            }
        }
    }
}
