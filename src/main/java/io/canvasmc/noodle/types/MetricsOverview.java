package io.canvasmc.noodle.types;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record MetricsOverview(long profiles, long activeUsers, long deactivatedUsers, long bannedUsers, long tokens) {
}
