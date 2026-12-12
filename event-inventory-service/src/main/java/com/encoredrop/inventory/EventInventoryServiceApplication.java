package com.encoredrop.inventory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling // drives the seat-hold-expiry sweep
public class EventInventoryServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(EventInventoryServiceApplication.class, args);
    }
}
