package io.canvasmc.noodle.configuration.properties;

import org.jspecify.annotations.NullMarked;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * What Noodle needs to know about itself.
 *
 * @param keySecret keys the permutation that turns profile ids into public keys. Changing it changes the key of every
 *                  stored profile, so every link handed out before stops working
 * @param viewerUrl where the viewer is served, written the way a browser names an origin: scheme and host, a port
 *                  only when it isn't the default, no path, like {@code https://amethyst.canvasmc.io}. It is the
 *                  only origin browsers may call the API from, and is used as it is
 */
@ConfigurationProperties("noodle")
@NullMarked
public record NoodleProperties(String keySecret, String viewerUrl) {

    public static final int MIN_KEY_SECRET_LENGTH = 32;

    /**
     * @throws IllegalArgumentException when the key secret is missing or shorter than {@link #MIN_KEY_SECRET_LENGTH}
     *                                  characters, or the viewer URL is missing. The message names the environment
     *                                  variable to set
     */
    public NoodleProperties {
        // an unset variable arrives as an empty string
        if (keySecret.isBlank()) {
            throw new IllegalArgumentException("NOODLE_KEY_SECRET is not set. Set it to a random secret of at least "
                    + MIN_KEY_SECRET_LENGTH + " characters, for example from: openssl rand -hex 32");
        }
        if (keySecret.length() < MIN_KEY_SECRET_LENGTH) {
            throw new IllegalArgumentException("NOODLE_KEY_SECRET must be at least " + MIN_KEY_SECRET_LENGTH
                    + " characters long, it has " + keySecret.length());
        }
        if (viewerUrl.isBlank()) {
            throw new IllegalArgumentException("NOODLE_VIEWER_URL is not set. Set it to where the viewer is served, "
                    + "like https://amethyst.canvasmc.io");
        }
    }

}
