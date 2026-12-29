package io.canvasmc.noodle.configuration.properties;

import java.net.URI;
import java.nio.file.Path;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the profile blobs are kept.
 *
 * @param type which storage new uploads go to
 */
@ConfigurationProperties("noodle.storage")
@NullMarked
public record StorageProperties(Type type, Disk disk, S3 s3) {

    public enum Type {
        DISK,
        S3
    }

    /**
     * @param path the directory the blobs are written under, created when missing
     */
    public record Disk(Path path) {
    }

    /**
     * @param endpoint  null for the default endpoint of the region (AWS)
     * @param pathStyle address the bucket as a path and not as a subdomain, needed by most self-hosted stores
     */
    public record S3(
            @Nullable URI endpoint,
            String region,
            String bucket,
            String accessKey,
            String secretKey,
            boolean pathStyle
    ) {
    }

}
