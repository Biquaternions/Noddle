package io.canvasmc.noodle.model.response;

import java.time.LocalDate;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record SeriesPointResponse(
        LocalDate day,
        String dimension,
        long value
) {
}
