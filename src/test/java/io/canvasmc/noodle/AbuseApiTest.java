package io.canvasmc.noodle;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.ByteString;
import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.amethyst.proto.ReportFile;
import io.canvasmc.noodle.controller.ProfileController;
import io.canvasmc.noodle.database.entity.ProfileEntity;
import io.canvasmc.noodle.database.repository.IpBlockRepository;
import io.canvasmc.noodle.database.repository.ProfileRepository;
import io.canvasmc.noodle.database.repository.SettingRepository;
import io.canvasmc.noodle.service.IpBlockService;
import io.canvasmc.noodle.settings.SettingsService;
import io.canvasmc.noodle.storage.ProfileStorage;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@IntegrationTest
class AbuseApiTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String MISSING_KEY = "zzzzzzzzz";

    @LocalServerPort
    private int port;
    @Autowired
    private IpBlockService ipBlocks;
    @Autowired
    private IpBlockRepository blockRows;
    @Autowired
    private ProfileRepository profiles;
    @Autowired
    private ProfileStorage storage;
    @Autowired
    private SettingRepository settingRows;
    @Autowired
    private SettingsService settings;

    @AfterEach
    void reset() {
        for (final ProfileEntity profile : this.profiles.findAll()) {
            this.storage.delete(profile.getId());
        }
        this.profiles.deleteAll();
        this.blockRows.deleteAll();
        this.ipBlocks.reload();
        this.settingRows.deleteAll();
        this.settings.reload();
    }

    private HttpResponse<String> send(final HttpRequest.Builder request, final String address)
            throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            return client.send(request.header(TestAddresses.HEADER, address).build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<String> upload(final String address) throws IOException, InterruptedException {
        final byte[] report = ReportFile.newBuilder()
                .setHeader(Header.newBuilder().setPlatformName("Canvas").setStartEpochMillis(1_767_000_000_000L))
                .setBody(ByteString.copyFromUtf8("body"))
                .build()
                .toByteArray();
        return this.send(HttpRequest.newBuilder(this.uri("/v1/profiles"))
                .header("Content-Type", ProfileController.REPORT_MEDIA_TYPE)
                .POST(HttpRequest.BodyPublishers.ofByteArray(report)), address);
    }

    private HttpResponse<String> get(final String path, final String address) throws IOException, InterruptedException {
        return this.send(HttpRequest.newBuilder(this.uri(path)), address);
    }

    private URI uri(final String path) {
        return URI.create("http://localhost:" + this.port + path);
    }

    private static String error(final HttpResponse<String> response) {
        final JsonNode body = JSON.readTree(response.body());
        return response.statusCode() + " " + body.get("error").asString();
    }

    @Test
    void uploadsAboveTheLimitAreRefusedWithTheTimeToWait() throws IOException, InterruptedException {
        this.settings.update(Map.of("rate.upload.anonymous", "2/600"), null);
        final String address = TestAddresses.next();
        assertThat(this.upload(address).statusCode()).isEqualTo(201);
        assertThat(this.upload(address).statusCode()).isEqualTo(201);

        final HttpResponse<String> refused = this.upload(address);

        assertThat(error(refused)).isEqualTo("429 rate_limited");
        final long retryAfter = Long.parseLong(refused.headers().firstValue("Retry-After").orElseThrow());
        assertThat(retryAfter).isBetween(1L, 600L);
        assertThat(this.profiles.count()).isEqualTo(2);
        // counted per address
        assertThat(this.upload(TestAddresses.next()).statusCode()).isEqualTo(201);
    }

    // trying keys until one exists is what this stops
    @Test
    void askingForMissingProfilesTooOftenLocksTheAddressOut() throws IOException, InterruptedException {
        this.settings.update(Map.of("rate.fetch-not-found", "2/600"), null);
        final String address = TestAddresses.next();
        final String key = JSON.readTree(this.upload(address).body()).get("key").asString();
        for (int i = 0; i < 3; i++) {
            assertThat(this.get("/v1/profiles/" + MISSING_KEY, address).statusCode()).isEqualTo(404);
        }

        final HttpResponse<String> refused = this.get("/v1/profiles/" + key, address);

        assertThat(error(refused)).isEqualTo("429 rate_limited");
        assertThat(refused.headers().firstValue("Retry-After")).isPresent();
        assertThat(this.get("/v1/profiles/" + key, TestAddresses.next()).statusCode()).isEqualTo(200);
    }

    @Test
    void aBlockedNetworkIsRefusedEverywhereButTheHealthCheck() throws IOException, InterruptedException {
        final String inside = "203.0.113.77";
        final String outside = "203.0.114.77";
        final String key = JSON.readTree(this.upload(outside).body()).get("key").asString();

        final long block = this.ipBlocks.add("203.0.113.0/24", "abuse", null, null);

        assertThat(error(this.upload(inside))).isEqualTo("403 ip_blocked");
        assertThat(error(this.get("/v1/profiles/" + key, inside))).isEqualTo("403 ip_blocked");
        assertThat(error(this.get("/v1/authentication/github", inside))).isEqualTo("403 ip_blocked");
        assertThat(this.get("/v1/health", inside).statusCode()).isEqualTo(200);
        assertThat(this.get("/v1/profiles/" + key, outside).statusCode()).isEqualTo(200);

        this.ipBlocks.remove(block);
        assertThat(this.get("/v1/profiles/" + key, inside).statusCode()).isEqualTo(200);
    }

    @Test
    void aBlockEndsWhenItExpiresAndASingleAddressCanBeBlocked() throws IOException, InterruptedException {
        this.ipBlocks.add("2001:db8::1", null, Instant.now().plus(Duration.ofHours(1)), null);
        this.ipBlocks.add("198.51.100.9", null, Instant.now().minus(Duration.ofHours(1)), null);

        // the same address, written differently
        assertThat(error(this.get("/v1/profiles/" + MISSING_KEY, "2001:0db8:0:0:0:0:0:1"))).isEqualTo("403 ip_blocked");
        assertThat(this.get("/v1/profiles/" + MISSING_KEY, "2001:db8::2").statusCode()).isEqualTo(404);
        assertThat(this.get("/v1/profiles/" + MISSING_KEY, "198.51.100.9").statusCode()).isEqualTo(404);
    }

}
