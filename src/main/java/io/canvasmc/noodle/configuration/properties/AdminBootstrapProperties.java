package io.canvasmc.noodle.configuration.properties;

import org.jspecify.annotations.NullMarked;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The root admin created on the first start
 */
@ConfigurationProperties("noodle.admin")
@NullMarked
public record AdminBootstrapProperties(String username, String password) {
}
