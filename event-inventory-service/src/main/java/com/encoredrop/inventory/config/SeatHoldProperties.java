package com.encoredrop.inventory.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "seat-hold")
public record SeatHoldProperties(long ttlSeconds) {
}