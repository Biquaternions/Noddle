package io.canvasmc.noodle.model.response;

import java.time.Instant;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record ProfileResponse(
        String key,
        String platformName,
        String platformVersion,
        String minecraftVersion,
        String profilerVersion,
        Instant startedAt,
        long durationMicros,
        int mode,
        long sizeBytes,
        long views,
        Instant createdAt,
        Instant expiresAt,
        Instant hardExpiresAt
) {
}
