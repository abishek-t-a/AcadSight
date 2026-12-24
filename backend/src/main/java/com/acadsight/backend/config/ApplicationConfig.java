package com.acadsight.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

@Configuration
public class ApplicationConfig {

    // Injected wherever "today" matters so date logic is testable.
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    // Only the password hashing primitive is used (spring-security-crypto);
    // no authentication or endpoint security is introduced.
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
