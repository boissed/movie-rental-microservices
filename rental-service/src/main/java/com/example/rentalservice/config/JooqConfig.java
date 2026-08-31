package com.example.rentalservice.config;

import org.jooq.conf.Settings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JooqConfig {

    @Bean
    public Settings jooqSettings() {
        return new Settings()
                // Enable Java Record mapping
                .withMapRecordComponentParameterNames(true)

                // Optional but recommended settings:
                .withRenderSchema(false)  // Don't render schema name in queries
                .withExecuteWithOptimisticLocking(false)
                .withExecuteLogging(true);  // Log SQL execution (useful for development)
    }
}
