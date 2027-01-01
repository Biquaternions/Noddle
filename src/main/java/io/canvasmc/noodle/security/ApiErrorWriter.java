package io.canvasmc.noodle.security;

import io.canvasmc.noodle.exception.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import io.canvasmc.noodle.model.response.ErrorResponse;
import io.canvasmc.noodle.service.StatsService;
import io.canvasmc.noodle.types.Metric;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Writes the API's error body from a filter, where the exception handler of the controllers doesn't reach.
 */
@Component
@NullMarked
@RequiredArgsConstructor
public class ApiErrorWriter {

    private final ObjectMapper mapper;
    private final StatsService stats;

    public void write(final HttpServletResponse response, final ErrorCode code, final String message)
            throws IOException {
        if (response.isCommitted()) {
            return;
        }
        this.stats.count(Metric.REJECTIONS, code.code(), 1);
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8);
        this.mapper.writeValue(response.getOutputStream(), new ErrorResponse(code.code(), message));
    }

}
