package io.canvasmc.noodle.controller.admin;

import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.model.response.MetricsOverviewResponse;
import io.canvasmc.noodle.model.response.SeriesPointResponse;
import io.canvasmc.noodle.service.StatsService;
import io.canvasmc.noodle.types.Metric;
import io.canvasmc.noodle.types.MetricsOverview;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/metrics")
@NullMarked
@RequiredArgsConstructor
public class AdminMetricsController {

    private static final long MAX_SPAN_DAYS = 366;

    private final StatsService stats;

    @GetMapping("/overview")
    public ResponseEntity<MetricsOverviewResponse> overview() {
        final MetricsOverview overview = this.stats.overview();
        return ResponseEntity.ok(new MetricsOverviewResponse(overview.profiles(), overview.activeUsers(),
                overview.deactivatedUsers(), overview.bannedUsers(), overview.tokens()));
    }

    @GetMapping("/series")
    public ResponseEntity<List<SeriesPointResponse>> series(
            final @RequestParam String metric,
            final @RequestParam LocalDate from,
            final @RequestParam LocalDate to
    ) throws ApiException {
        final Metric parsed;
        try {
            parsed = Metric.of(metric);
        } catch (final IllegalArgumentException exception) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "No such metric");
        }
        if (to.isBefore(from)) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "The last day is before the first");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_SPAN_DAYS) {
            throw new ApiException(ErrorCode.INVALID_REQUEST,
                    "The days are more than " + MAX_SPAN_DAYS + " days apart");
        }
        final List<SeriesPointResponse> points = this.stats.series(parsed, from, to).stream()
                .map((point) -> new SeriesPointResponse(point.day(), point.dimension(), point.value()))
                .toList();
        return ResponseEntity.ok(points);
    }

}
