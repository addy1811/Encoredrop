package com.encoredrop.order.kafka;

public final class KafkaTopics {
    public static final String ORDER_CREATED = "encoredrop.order.created";
    public static final String ORDER_CONFIRMED = "encoredrop.order.confirmed";
    public static final String PAYMENT_COMPLETED = "encoredrop.payment.completed";
    public static final String PAYMENT_FAILED = "encoredrop.payment.failed";
    public static final String SEAT_RELEASE_REQUESTED = "encoredrop.seat.release-requested";
 
    private KafkaTopics() {
    }
}