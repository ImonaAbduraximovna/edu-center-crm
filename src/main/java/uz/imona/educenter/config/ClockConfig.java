package uz.imona.educenter.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /** All "now" checks go through this clock, in the training center's time zone. */
    @Bean
    Clock centerClock(AppProperties properties) {
        return Clock.system(properties.centerZone());
    }
}
