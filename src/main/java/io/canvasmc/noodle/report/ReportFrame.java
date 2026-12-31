package io.canvasmc.noodle.report;

import com.google.protobuf.InvalidProtocolBufferException;
import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.amethyst.proto.ReportFile;
import java.time.Instant;
import org.jspecify.annotations.NullMarked;

/**
 * Reads the header of a report file. The body is never looked at.
 */
@NullMarked
public final class ReportFrame {

    public static final int MAX_TEXT_LENGTH = 64;

    private static final long MAX_START_MILLIS = Instant.parse("9999-12-31T23:59:59.999Z").toEpochMilli();

    private ReportFrame() {
    }

    /**
     * @return the header with its texts made safe to store: control characters removed, cut to
     *     {@link #MAX_TEXT_LENGTH} characters without splitting a surrogate pair
     */
    public static Header read(final byte[] report) throws InvalidReportException {
        final ReportFile file;
        try {
            file = ReportFile.parseFrom(report);
        } catch (final InvalidProtocolBufferException exception) {
            throw new InvalidReportException("The upload is not a report");
        }
        if (!file.hasHeader()) {
            throw new InvalidReportException("The report has no header");
        }
        final Header header = file.getHeader();
        final long startMillis = header.getStartEpochMillis();
        if (startMillis < 0 || startMillis > MAX_START_MILLIS) {
            throw new InvalidReportException("The start time of the report is not between 1970 and 9999");
        }
        if (header.getDurationMicros() < 0) {
            throw new InvalidReportException("The duration of the report is negative");
        }
        return header.toBuilder()
                .setPlatformName(clean(header.getPlatformName()))
                .setPlatformVersion(clean(header.getPlatformVersion()))
                .setMinecraftVersion(clean(header.getMinecraftVersion()))
                .setProfilerVersion(clean(header.getProfilerVersion()))
                .build();
    }

    private static String clean(final String text) {
        final StringBuilder cleaned = new StringBuilder(Math.min(text.length(), MAX_TEXT_LENGTH));
        text.codePoints()
                .filter((codePoint) -> !Character.isISOControl(codePoint))
                .forEach(cleaned::appendCodePoint);
        if (cleaned.length() <= MAX_TEXT_LENGTH) {
            return cleaned.toString();
        }
        final int end = Character.isHighSurrogate(cleaned.charAt(MAX_TEXT_LENGTH - 1))
                ? MAX_TEXT_LENGTH - 1
                : MAX_TEXT_LENGTH;
        return cleaned.substring(0, end);
    }

}
