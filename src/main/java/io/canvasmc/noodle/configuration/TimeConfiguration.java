package io.canvasmc.noodle.configuration;

import java.time.Clock;
import org.jspecify.annotations.NullMarked;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The clock everything time-dependent reads, so tests can replace it instead of waiting.
 */
@Configuration
@NullMarked
public class TimeConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

}
