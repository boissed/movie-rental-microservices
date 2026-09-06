package com.example.common.config.jooq;

import org.jooq.conf.Settings;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnClass(Settings.class)
public class JooqConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public Settings jooqSettings() {
        return new Settings()
                .withMapRecordComponentParameterNames(true)
                .withRenderSchema(false)
                .withExecuteWithOptimisticLocking(false)
                .withExecuteLogging(true);
    }
}
