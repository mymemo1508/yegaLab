
package com.yegalab.neat.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Configuration
@EnableScheduling
@ConditionalOnProperty(
        name = "neat.schedule.enabled",
        havingValue = "true",
        matchIfMissing = false
)
public class NeatSchedulingConfig {
}
