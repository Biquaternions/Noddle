package io.canvasmc.noodle;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:18-alpine");
    }

    @Bean(destroyMethod = "stop")
    GithubStub githubStub() {
        return new GithubStub();
    }

    @Bean
    DynamicPropertyRegistrar githubProperties(final GithubStub github) {
        final String provider = "spring.security.oauth2.client.provider.github.";
        return (registry) -> {
            registry.add(provider + "authorization-uri", () -> github.url() + "/login/oauth/authorize");
            registry.add(provider + "token-uri", () -> github.url() + "/login/oauth/access_token");
            registry.add(provider + "user-info-uri", () -> github.url() + "/user");
        };
    }

}
