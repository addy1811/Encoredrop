package com.encoredrop.payment.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestClient;

/** Service-to-service HTTP clients. Both send the internal key; neither goes through the gateway. */
@Configuration
public class InternalClientsConfig {

    /** Plain builder for everything that does not say @LoadBalanced, including Eureka's own client. */
    @Bean
    @Primary
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    public RestClient orderRestClient(@LoadBalanced RestClient.Builder builder,
                                      @Value("${security.internal-api-key}") String key) {
        return builder.clone().baseUrl("http://order-service").defaultHeader("X-Internal-Key", key).build();
    }

    @Bean
    public RestClient inventoryRestClient(@LoadBalanced RestClient.Builder builder,
                                          @Value("${security.internal-api-key}") String key) {
        return builder.clone().baseUrl("http://event-inventory-service").defaultHeader("X-Internal-Key", key).build();
    }
}