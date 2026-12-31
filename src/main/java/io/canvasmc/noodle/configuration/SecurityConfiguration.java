package io.canvasmc.noodle.configuration;

import org.jspecify.annotations.NullMarked;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@NullMarked
public class SecurityConfiguration {

    // Only public endpoints exist so far
    @Bean
    public SecurityFilterChain publicChain(final HttpSecurity http) {
        return http
                .cors(Customizer.withDefaults())
                // nothing is authenticated by a cookie yet
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // would start a session to remember the request that was refused
                .requestCache(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests((requests) -> requests.anyRequest().permitAll())
                .build();
    }

}
