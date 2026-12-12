package com.encoredrop.waitingroom.service;
 
import com.encoredrop.waitingroom.config.WaitingRoomProperties;
import com.encoredrop.waitingroom.dto.AdmissionStatusResponse;
import com.encoredrop.waitingroom.dto.JoinQueueResponse;
import com.encoredrop.waitingroom.security.AdmissionTokenIssuer;
import io.jsonwebtoken.Claims;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
 
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
 


@Service
public class WaitingRoomService {

    private static final String QUEUE_KEY = "queue:";
    private static final String ACTIVE_KEY = "active-queues";
    private static final String ADMISSION_KEY = "admission:";


    private static final RedisScript<Long> ZADD_IF_ABSENT_SCRIPT = RedisScript.of(
        "return redis.call('ZADD', KEYS[1], 'NX', ARGV[1], ARGV[2])", Long.class);

    private final ReactiveRedisTemplate<String, String> redis;
    private final AdmissionTokenIssuer tokenIssuer;
    private final WaitingRoomProperties properties;

    public WaitingRoomService(ReactiveRedisTemplate<String, String> redis,
                               AdmissionTokenIssuer tokenIssuer, WaitingRoomProperties properties) {
        this.redis = redis;
        this.tokenIssuer = tokenIssuer;
        this.properties = properties;
    }
    
    private String queueKey(String eventId){
        return QUEUE_KEY + eventId;
    }

    private String admissionKey(String userId, String eventId) {
        return ADMISSION_KEY + userId + ":" + eventId;
    }

    
    public Mono<JoinQueueResponse> join(String eventId, String userId) {
        long score = Instant.now().toEpochMilli();

        return redis.execute(
                 ZADD_IF_ABSENT_SCRIPT, List.of(queueKey(eventId)), List.of(String.valueOf(score), userId))
                 .then(redis.opsForSet().add(ACTIVE_KEY, eventId))
                 .then(position(eventId, userId))
                .map(position -> new JoinQueueResponse(
                        eventId,
                        userId,
                        position,
                        estimateWaitSeconds(position)
                ));
    }
    public Mono<Long> position(String eventId, String userId) {
        return redis.opsForZSet()
                .rank(queueKey(eventId), userId)
                .map(rank -> rank + 1) // ZRANK is 0-indexed
                .defaultIfEmpty(-1L);
    }

    private long estimateWaitSeconds(long position) {
         if (position <= 0){
              return 0;
         }
         long batchSize = Math.max(1, properties.admitBatchSize());
         long ticksAhead  = ( position + batchSize - 1) / batchSize;
         return ticksAhead * (properties.admitIntervalMs() / 1000);
    }

    public Mono<AdmissionStatusResponse> checkStatus(String eventId, String userId) {
        return redis.opsForValue().get(admissionKey(userId, eventId))
           .flatMap(token -> {
             Optional<Claims> claims = tokenIssuer.validate(token, eventId);
               if(claims.isPresent()){
                  long expiresInSeconds = Math.max(0, claims.get().getExpiration().toInstant().getEpochSecond()
                          - Instant.now().getEpochSecond());

                  return Mono.just(new AdmissionStatusResponse(eventId , userId , true , null ,token , expiresInSeconds));

               }
               return notAdmittedStatus(eventId, userId);
           })
           .switchIfEmpty(notAdmittedStatus(eventId, userId));
    }

    private Mono<AdmissionStatusResponse> notAdmittedStatus(String eventId, String userId) {
        return  position(eventId, userId).map(pos -> new AdmissionStatusResponse(eventId, userId, false,
            pos >= 0 ? pos : null, null, null));
    }

    public Mono<Long> admitNextBatch(String eventId, int batchSize, Duration tokenTtl) {
        return redis.opsForZSet()
                .popMin(queueKey(eventId), batchSize)
                .flatMap(tuple -> {
                    String userId = tuple.getValue();
                    String token = tokenIssuer.issue(eventId, userId);
                    return redis.opsForValue()
                            .set(admissionKey(userId, eventId), token, tokenTtl);
                })
                .count()
                .flatMap(admittedCount -> cleanUpIfQueueEmpty(eventId).thenReturn(admittedCount));
    }

    private Mono<Boolean> cleanUpIfQueueEmpty(String eventId) {
        return redis.opsForZSet().size(queueKey(eventId))
                .flatMap(size -> size == 0
                        ? redis.opsForSet().remove(ACTIVE_KEY, eventId).thenReturn(true)
                        : Mono.just(false));
    }
}