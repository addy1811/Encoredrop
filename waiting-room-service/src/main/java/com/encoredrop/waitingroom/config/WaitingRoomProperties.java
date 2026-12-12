package com.encoredrop.waitingroom.config;

import org.springframework.boot.context.properties.ConfigurationProperties;


@ConfigurationProperties(prefix = "waiting-room")
public record WaitingRoomProperties(int admitBatchSize, long admitIntervalMs, long admissionTokenTtlSeconds
){

}