package io.canvasmc.noodle.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.protobuf.ByteString;
import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.amethyst.proto.Mode;
import io.canvasmc.amethyst.proto.ReportFile;
import io.canvasmc.amethyst.proto.StopReason;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ReportFrameTest {

    private static final ByteString BODY = ByteString.copyFrom(new byte[]{(byte) 0xFD, '7', 'z', 'X', 'Z', 0, 1, 2, 3});
    private static final Header HEADER = Header.newBuilder()
            .setFormatVersion(1)
            .setPlatformName("Canvas")
            .setPlatformVersion("1.21.11-142")
            .setMinecraftVersion("1.21.11")
            .setProfilerVersion("1.0.0")
            .setStartEpochMillis(1_767_000_000_000L)
            .setDurationMicros(90_000_000L)
            .setMode(Mode.MODE_AREA)
            .setStopReason(StopReason.STOP_REASON_COMMAND)
            .build();

    private static byte[] report(final Header header) {
        return ReportFile.newBuilder().setHeader(header).setBody(BODY).build().toByteArray();
    }

    @Test
    void readsWhatTheProfilerWrote() {
        assertThat(ReportFrame.read(report(HEADER))).isEqualTo(HEADER);
    }

    @Test
    void whatIsNoReportIsRejected() {
        final byte[] report = report(HEADER);
        final byte[][] uploads = {
                "<html>this is not a report</html>".getBytes(StandardCharsets.UTF_8),
                BODY.toByteArray(),
                // cut off inside the body
                Arrays.copyOf(report, report.length - 4),
                ReportFile.newBuilder().setBody(BODY).build().toByteArray()
        };

        for (int i = 0; i < uploads.length; i++) {
            final byte[] upload = uploads[i];
            assertThatThrownBy(() -> ReportFrame.read(upload)).as("upload %d", i).isInstanceOf(InvalidReportException.class);
        }
    }

    // the header is written by whoever uploads, and its texts end up in the database and on pages
    @Test
    void textsAreCleanedAndCut() {
        final String rocket = "🚀";

        final Header header = ReportFrame.read(report(HEADER.toBuilder()
                .setPlatformName("Can\u0000vas\n\t\u001B[31m")
                .setPlatformVersion("v".repeat(200))
                // the pair would straddle the cut
                .setMinecraftVersion("m".repeat(ReportFrame.MAX_TEXT_LENGTH - 1) + rocket)
                .setProfilerVersion("p".repeat(ReportFrame.MAX_TEXT_LENGTH - 2) + rocket)
                .build()));

        assertThat(header.getPlatformName()).isEqualTo("Canvas[31m");
        assertThat(header.getPlatformVersion()).isEqualTo("v".repeat(ReportFrame.MAX_TEXT_LENGTH));
        assertThat(header.getMinecraftVersion()).isEqualTo("m".repeat(ReportFrame.MAX_TEXT_LENGTH - 1));
        assertThat(header.getProfilerVersion()).isEqualTo("p".repeat(ReportFrame.MAX_TEXT_LENGTH - 2) + rocket);
    }

    // values the database can't hold must not get that far
    @Test
    void timesThatMakeNoSenseAreRejected() {
        final long year10000 = Instant.parse("9999-12-31T23:59:59Z").toEpochMilli() + 1000;

        for (final Header header : new Header[]{
                HEADER.toBuilder().setStartEpochMillis(-1).build(),
                HEADER.toBuilder().setStartEpochMillis(year10000).build(),
                HEADER.toBuilder().setDurationMicros(-1).build()
        }) {
            assertThatThrownBy(() -> ReportFrame.read(report(header)))
                    .as("start %d, duration %d", header.getStartEpochMillis(), header.getDurationMicros())
                    .isInstanceOf(InvalidReportException.class);
        }
    }

    @Test
    void aModeThisBuildDoesntKnowIsKeptAsItsNumber() {
        assertThat(ReportFrame.read(report(HEADER.toBuilder().setModeValue(42).build())).getModeValue()).isEqualTo(42);
    }

}
