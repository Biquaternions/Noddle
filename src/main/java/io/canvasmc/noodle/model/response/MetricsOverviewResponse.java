package io.canvasmc.noodle.model.response;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record MetricsOverviewResponse(
        long profiles,
        long activeUsers,
        long deactivatedUsers,
        long bannedUsers,
        long tokens
) {
}
