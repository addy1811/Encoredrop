package com.encoredrop.waitingroom.scheduler;

import com.encoredrop.waitingroom.config.WaitingRoomProperties;
import com.encoredrop.waitingroom.service.WaitingRoomService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * The heartbeat of the waiting room: every `admit-interval-ms`, this pulls
 * the next `admit-batch-size` users off each active event's queue and
 * issues them an admission token. See docs/ARCHITECTURE.md section 4.1.
 *
 * Iterates the `active-queues` SET rather than scanning all Redis keys —
 * keeps this cheap even with many events tracked historically.
 */
@Component
public class WaitingRoomAdmissionScheduler {

    private static final Logger log = LoggerFactory.getLogger(WaitingRoomAdmissionScheduler.class);
    private static final String ACTIVE_QUEUES_KEY = "active-queues";

    private final ReactiveRedisTemplate<String, String> redis;
    private final WaitingRoomService waitingRoomService;
    private final WaitingRoomProperties properties;

    public WaitingRoomAdmissionScheduler(ReactiveRedisTemplate<String, String> redis,
                                          WaitingRoomService waitingRoomService,
                                          WaitingRoomProperties properties) {
        this.redis = redis;
        this.waitingRoomService = waitingRoomService;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${waiting-room.admit-interval-ms}")
    public void admitNextBatchForAllActiveEvents() {
        Duration tokenTtl = Duration.ofSeconds(properties.admissionTokenTtlSeconds());

        redis.opsForSet().members(ACTIVE_QUEUES_KEY)
                .flatMap(eventId -> waitingRoomService
                        .admitNextBatch(eventId, properties.admitBatchSize(), tokenTtl)
                        .doOnNext(admittedCount -> {
                            if (admittedCount > 0) {
                                log.info("Admitted {} user(s) into event {}", admittedCount, eventId);
                            }
                        }))
                .subscribe(
                        null,
                        error -> log.error("Waiting room admission tick failed", error)
                );
    }
}