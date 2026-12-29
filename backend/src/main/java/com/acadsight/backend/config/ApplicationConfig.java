package com.acadsight.backend.config;

import com.acadsight.backend.security.NormalizingPasswordEncoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

@Configuration
public class ApplicationConfig {

    // Injected wherever "today" matters so date logic is testable.
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return NormalizingPasswordEncoder.create();
    }
}
