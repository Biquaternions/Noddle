package io.canvasmc.noodle.report;

import org.jspecify.annotations.NullMarked;

/**
 * The bytes are not a report.
 */
@NullMarked
public class InvalidReportException extends RuntimeException {

    /**
     * @param message shown to the uploader
     */
    public InvalidReportException(final String message) {
        super(message);
    }

}
