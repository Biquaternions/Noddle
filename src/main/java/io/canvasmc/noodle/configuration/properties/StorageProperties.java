package io.canvasmc.noodle.configuration.properties;

import io.canvasmc.noodle.storage.StorageType;
import java.net.URI;
import java.nio.file.Path;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the profile blobs are kept.
 */
@ConfigurationProperties("noodle.storage")
@NullMarked
public record StorageProperties(StorageType type, Disk disk, S3 s3) {

    public record Disk(Path path) {
    }

    /**
     * @param endpoint null for the default endpoint of the region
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
