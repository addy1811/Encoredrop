package com.encoredrop.payment.kafka;

/** Must match the topic name in order-service's KafkaTopics exactly. */
public final class KafkaTopics {
    public static final String PAYMENT_COMPLETED = "encoredrop.payment.completed";

    private KafkaTopics() {
    }
}
