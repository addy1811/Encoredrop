package com.encoredrop.payment.config;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RazorpayConfig {

    @Bean
    public RazorpayClient razorpayClient(RazorpayProperties props) throws RazorpayException {
        if (props.keyId() == null || props.keyId().isBlank() || props.keySecret() == null || props.keySecret().isBlank()) {
            throw new IllegalStateException("Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET (test-mode keys)");
        }
        return new RazorpayClient(props.keyId(), props.keySecret());
    }
}
