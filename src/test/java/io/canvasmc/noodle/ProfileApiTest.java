package io.canvasmc.noodle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.protobuf.ByteString;
import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.amethyst.proto.Mode;
import io.canvasmc.amethyst.proto.ReportFile;
import io.canvasmc.amethyst.proto.StopReason;
import io.canvasmc.noodle.configuration.properties.StorageProperties;
import io.canvasmc.noodle.controller.ProfileController;
import io.canvasmc.noodle.database.entity.ProfileEntity;
import io.canvasmc.noodle.database.repository.ProfileRepository;
import io.canvasmc.noodle.database.repository.SettingRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.service.ProfileExpiryService;
import io.canvasmc.noodle.service.ProfileService;
import io.canvasmc.noodle.settings.SettingsService;
import io.canvasmc.noodle.storage.MissingBlobException;
import io.canvasmc.noodle.storage.ProfileStorage;
import io.canvasmc.noodle.util.KeyCodec;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@IntegrationTest
class ProfileApiTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Header HEADER = Header.newBuilder()
            .setFormatVersion(1)
            .setPlatformName("Canvas")
            .setPlatformVersion("1.21.11-142")
            .setMinecraftVersion("1.21.11")
            .setProfilerVersion("1.0.0")
            .setStartEpochMillis(1_767_000_000_000L)
            .setDurationMicros(90_000_000L)
            .setMode(Mode.MODE_ALL)
            .setStopReason(StopReason.STOP_REASON_COMMAND)
            .build();

    @LocalServerPort
    private int port;
    @Autowired
    private ProfileService service;
    @Autowired
    private ProfileExpiryService expiry;
    @Autowired
    private ProfileRepository repository;
    @Autowired
    private SettingRepository settingRows;
    @Autowired
    private ProfileStorage storage;
    @Autowired
    private StorageProperties storageProperties;
    @Autowired
    private SettingsService settings;
    @Autowired
    private KeyCodec keys;

    // blobs a run before this one left behind would be taken for blobs of a refused upload
    @BeforeEach
    void emptyTheStorage() throws IOException {
        FileSystemUtils.deleteRecursively(this.storageProperties.disk().path());
    }

    @AfterEach
    void reset() {
        for (final ProfileEntity profile : this.repository.findAll()) {
            this.storage.delete(profile.getId());
        }
        this.repository.deleteAll();
        this.settingRows.deleteAll();
        this.settings.reload();
    }

    private static byte[] report(final int bodyBytes) {
        final byte[] body = new byte[bodyBytes];
        new Random(bodyBytes).nextBytes(body);
        return ReportFile.newBuilder().setHeader(HEADER).setBody(ByteString.copyFrom(body)).build().toByteArray();
    }

    private URI uri(final String path) {
        return URI.create("http://localhost:" + this.port + path);
    }

    private static <T> HttpResponse<T> send(final HttpRequest request, final HttpResponse.BodyHandler<T> handler)
            throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            return client.send(request, handler);
        }
    }

    private HttpRequest.Builder uploadRequest(final byte[] body) {
        return HttpRequest.newBuilder(this.uri("/v1/profiles"))
                .header("Content-Type", ProfileController.REPORT_MEDIA_TYPE)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body));
    }

    private HttpResponse<String> upload(final byte[] body) throws IOException, InterruptedException {
        return send(this.uploadRequest(body).build(), HttpResponse.BodyHandlers.ofString());
    }

    private String uploadedKey(final byte[] body) throws IOException, InterruptedException {
        final HttpResponse<String> response = this.upload(body);
        assertThat(response.statusCode()).isEqualTo(201);
        return JSON.readTree(response.body()).get("key").asString();
    }

    private HttpResponse<byte[]> fetch(final String key, final String... headers) throws IOException, InterruptedException {
        final HttpRequest.Builder request = HttpRequest.newBuilder(this.uri("/v1/profiles/" + key));
        if (headers.length > 0) {
            request.headers(headers);
        }
        return send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private ProfileEntity stored(final String key) {
        return this.repository.findById(this.keys.decode(key).orElseThrow()).orElseThrow();
    }

    private boolean hasBlob(final long id) throws IOException {
        try (InputStream ignored = this.storage.get(id).getInputStream()) {
            return true;
        } catch (final MissingBlobException exception) {
            return false;
        }
    }

    private void assertNothingStored() throws IOException {
        assertThat(this.repository.count()).isZero();
        final Path directory = this.storageProperties.disk().path();
        if (Files.exists(directory)) {
            try (Stream<Path> files = Files.walk(directory)) {
                assertThat(files.filter(Files::isRegularFile)).isEmpty();
            }
        }
    }

    private static void assertError(final HttpResponse<String> response, final int status, final String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        final JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("error").asString()).isEqualTo(code);
        assertThat(body.get("message").asString()).isNotBlank();
    }

    @Test
    void anUploadedReportComesBackByteForByte() throws IOException, InterruptedException {
        final byte[] report = report(300_000);
        final Instant before = Instant.now();

        final String key = this.uploadedKey(report);

        assertThat(key).matches("[0-9A-Za-z]{9}");
        final ProfileEntity profile = this.stored(key);
        assertThat(profile.getUser()).isNull();
        assertThat(profile.getSizeBytes()).isEqualTo(report.length);
        assertThat(profile.getStorage()).isEqualTo(this.storage.type());
        assertThat(profile.getPlatformName()).isEqualTo("Canvas");
        assertThat(profile.getPlatformVersion()).isEqualTo("1.21.11-142");
        assertThat(profile.getMinecraftVersion()).isEqualTo("1.21.11");
        assertThat(profile.getProfilerVersion()).isEqualTo("1.0.0");
        assertThat(profile.getStartedAt()).isEqualTo(Instant.ofEpochMilli(1_767_000_000_000L));
        assertThat(profile.getDurationMicros()).isEqualTo(90_000_000L);
        assertThat(profile.getMode()).isEqualTo(Mode.MODE_ALL_VALUE);
        assertThat(profile.getViews()).isZero();
        // anonymous: a week, and it can't be extended past that
        assertThat(profile.getExpiresAt())
                .isBetween(before.plus(Duration.ofDays(7)), Instant.now().plus(Duration.ofDays(7)));
        assertThat(profile.getHardExpiresAt()).isEqualTo(profile.getExpiresAt());

        final HttpResponse<byte[]> fetched = this.fetch(key);
        assertThat(fetched.statusCode()).isEqualTo(200);
        assertThat(fetched.headers().firstValue("Content-Type")).hasValue(ProfileController.REPORT_MEDIA_TYPE);
        assertThat(fetched.headers().firstValueAsLong("Content-Length")).hasValue(report.length);
        assertThat(fetched.headers().firstValue("Cache-Control")).hasValue("private, max-age=60");
        assertThat(fetched.body()).isEqualTo(report);
        assertThat(this.stored(key).getViews()).isEqualTo(1);
    }

    // the address comes from the reverse proxy's header, not from the connection
    @Test
    void theUploaderIsTheForwardedAddress() throws IOException, InterruptedException {
        final HttpRequest request = this.uploadRequest(report(100)).header("X-Forwarded-For", "203.0.113.7").build();

        final HttpResponse<String> response = send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(201);
        final String key = JSON.readTree(response.body()).get("key").asString();
        assertThat(this.stored(key).getUploaderIp()).isEqualTo(InetAddress.getByName("203.0.113.7"));
    }

    @Test
    void whatIsNotAReportIsRefusedAndNotKept() throws IOException, InterruptedException {
        final byte[] noise = new byte[50_000];
        new Random(1).nextBytes(noise);

        assertError(this.upload(noise), 400, "invalid_report");

        this.assertNothingStored();
    }

    @Test
    void aReportAboveTheLimitIsRefused() throws IOException, InterruptedException {
        this.settings.update(Map.of("upload.max-size-bytes", "1000"), null);

        assertError(this.upload(report(2000)), 413, "too_large");

        this.assertNothingStored();
        assertThat(this.upload(report(500)).statusCode()).isEqualTo(201);
    }

    // The size check is made on the declared length, so a refused upload must be answered without waiting for a body
    // that never comes: only the first kilobyte of the declared 50 MiB is sent.
    @Test
    void aRefusedUploadIsAnsweredWithoutItsBodyBeingRead() throws IOException {
        try (Socket socket = new Socket("localhost", this.port)) {
            socket.setSoTimeout(60_000);
            final OutputStream out = socket.getOutputStream();
            out.write(("POST /v1/profiles HTTP/1.1\r\n"
                    + "Host: localhost\r\n"
                    + "Content-Type: " + ProfileController.REPORT_MEDIA_TYPE + "\r\n"
                    + "Content-Length: " + 50L * 1024 * 1024 + "\r\n"
                    + "\r\n").getBytes(StandardCharsets.US_ASCII));
            out.write(new byte[1024]);
            out.flush();

            final byte[] status = socket.getInputStream().readNBytes("HTTP/1.1 413".length());

            assertThat(new String(status, StandardCharsets.US_ASCII)).isEqualTo("HTTP/1.1 413");
        }
        assertThat(this.repository.count()).isZero();
    }

    // a chunked upload doesn't say how large it is
    @Test
    void anUploadWithoutALengthIsRefused() throws IOException, InterruptedException {
        final byte[] report = report(100);
        final HttpRequest request = HttpRequest.newBuilder(this.uri("/v1/profiles"))
                .header("Content-Type", ProfileController.REPORT_MEDIA_TYPE)
                .POST(HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(report)))
                .build();

        assertError(send(request, HttpResponse.BodyHandlers.ofString()), 411, "length_required");

        this.assertNothingStored();
    }

    @Test
    void uploadsCanBeSwitchedOff() throws IOException, InterruptedException {
        this.settings.update(Map.of("upload.anonymous-enabled", "false"), null);
        assertError(this.upload(report(100)), 403, "uploads_disabled");

        this.settings.update(Map.of("upload.anonymous-enabled", "true", "upload.enabled", "false"), null);
        assertError(this.upload(report(100)), 403, "uploads_disabled");

        this.assertNothingStored();
    }

    @Test
    void aBodyShorterThanDeclaredIsRefusedAndNotKept() throws IOException {
        final byte[] report = report(1000);

        assertThatThrownBy(() -> this.service.upload(null, null, report.length + 10, new ByteArrayInputStream(report)))
                .isInstanceOfSatisfying(ApiException.class, (thrown) -> assertThat(thrown.code()).isEqualTo(ErrorCode.INVALID_REPORT));

        this.assertNothingStored();
    }

    // a key that was never handed out and one that can't be a key look the same from outside
    @Test
    void aKeyWithoutAProfileIsNotFound() throws IOException, InterruptedException {
        final List<String> bodies = new ArrayList<>();

        for (final String key : new String[]{this.keys.encode(KeyCodec.MAX_ID), "nope", "abc-efghi", "zzzzzzzzz"}) {
            final HttpResponse<byte[]> response = this.fetch(key);
            assertThat(response.statusCode()).as(key).isEqualTo(404);
            bodies.add(new String(response.body(), StandardCharsets.UTF_8));
        }

        assertThat(JSON.readTree(bodies.getFirst()).get("error").asString()).isEqualTo("not_found");
        assertThat(bodies).containsOnly(bodies.getFirst());
    }

    @Test
    void anExpiredProfileIsGoneAtOnceAndPurgedLater() throws IOException, InterruptedException {
        final String expiredKey = this.uploadedKey(report(100));
        final String liveKey = this.uploadedKey(report(200));
        final ProfileEntity expired = this.stored(expiredKey);
        expired.setExpiresAt(Instant.now().minus(Duration.ofMinutes(1)));
        this.repository.save(expired);

        // not served any more, although nothing has deleted it yet
        assertThat(this.fetch(expiredKey).statusCode()).isEqualTo(404);
        assertThat(this.stored(expiredKey).getViews()).isZero();

        this.expiry.purgeExpired();

        assertThat(this.repository.findById(expired.getId())).isEmpty();
        assertThat(this.hasBlob(expired.getId())).isFalse();
        assertThat(this.hasBlob(this.stored(liveKey).getId())).isTrue();
        assertThat(this.fetch(liveKey).statusCode()).isEqualTo(200);
    }

    // more expired profiles than one batch holds
    @Test
    void thePurgeGoesOnUntilNothingIsLeft() {
        final Instant past = Instant.now().minus(Duration.ofHours(1));
        final List<ProfileEntity> profiles = new ArrayList<>();
        for (int i = 0; i < 250; i++) {
            final ProfileEntity profile = new ProfileEntity();
            profile.setSizeBytes(10);
            profile.setStorage(this.storage.type());
            profile.setPlatformName("Canvas");
            profile.setPlatformVersion("1");
            profile.setMinecraftVersion("1.21.11");
            profile.setProfilerVersion("1.0.0");
            profile.setStartedAt(past);
            profile.setCreatedAt(past);
            profile.setExpiresAt(past);
            profile.setHardExpiresAt(past);
            profiles.add(profile);
        }
        this.repository.saveAll(profiles);

        this.expiry.purgeExpired();

        assertThat(this.repository.count()).isZero();
    }

    @Test
    void viewsAtTheSameTimeAreAllCounted() throws Exception {
        final String key = this.uploadedKey(report(100));
        final int views = 24;

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            final List<Future<Integer>> statuses = new ArrayList<>();
            for (int i = 0; i < views; i++) {
                statuses.add(executor.submit(() -> this.fetch(key).statusCode()));
            }
            for (final Future<Integer> status : statuses) {
                assertThat(status.get()).isEqualTo(200);
            }
        }

        assertThat(this.stored(key).getViews()).isEqualTo(views);
    }

    // the viewer is served from another origin and reads profiles with fetch
    @Test
    void onlyTheViewerMayReadFromABrowser() throws IOException, InterruptedException {
        final String key = this.uploadedKey(report(100));

        final HttpResponse<byte[]> viewer = this.fetch(key, "Origin", "https://viewer.test");
        assertThat(viewer.statusCode()).isEqualTo(200);
        assertThat(viewer.headers().firstValue("Access-Control-Allow-Origin")).hasValue("https://viewer.test");
        assertThat(viewer.headers().firstValue("Access-Control-Allow-Credentials")).hasValue("true");

        final HttpResponse<byte[]> elsewhere = this.fetch(key, "Origin", "https://elsewhere.test");
        assertThat(elsewhere.statusCode()).isEqualTo(403);
        assertThat(elsewhere.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

}
