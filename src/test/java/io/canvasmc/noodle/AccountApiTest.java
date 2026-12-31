package io.canvasmc.noodle;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.ByteString;
import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.amethyst.proto.ReportFile;
import io.canvasmc.noodle.controller.ProfileController;
import io.canvasmc.noodle.database.entity.ProfileEntity;
import io.canvasmc.noodle.database.entity.UserEntity;
import io.canvasmc.noodle.database.entity.UserStatus;
import io.canvasmc.noodle.database.repository.ApiTokenRepository;
import io.canvasmc.noodle.database.repository.ProfileRepository;
import io.canvasmc.noodle.database.repository.SettingRepository;
import io.canvasmc.noodle.database.repository.UserRepository;
import io.canvasmc.noodle.service.UserService;
import io.canvasmc.noodle.settings.SettingsService;
import io.canvasmc.noodle.storage.MissingBlobException;
import io.canvasmc.noodle.storage.ProfileStorage;
import io.canvasmc.noodle.util.KeyCodec;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@IntegrationTest
class AccountApiTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final AtomicLong GITHUB_IDS = new AtomicLong(1000);

    @LocalServerPort
    private int port;
    @Autowired
    private GithubStub github;
    @Autowired
    private UserRepository users;
    @Autowired
    private ApiTokenRepository tokens;
    @Autowired
    private ProfileRepository profiles;
    @Autowired
    private SettingRepository settingRows;
    @Autowired
    private SettingsService settings;
    @Autowired
    private UserService userService;
    @Autowired
    private ProfileStorage storage;
    @Autowired
    private KeyCodec keys;

    private final String address = TestAddresses.next();
    private Browser browser;
    private long githubId;

    @BeforeEach
    void open() {
        this.browser = new Browser(this.port);
        this.githubId = GITHUB_IDS.incrementAndGet();
    }

    @AfterEach
    void reset() {
        this.browser.close();
        for (final ProfileEntity profile : this.profiles.findAll()) {
            this.storage.delete(profile.getId());
        }
        this.profiles.deleteAll();
        this.users.deleteAll();
        this.settingRows.deleteAll();
        this.settings.reload();
    }

    private String login() throws IOException, InterruptedException {
        return this.browser.login(this.github.grant(this.githubId, "octocat"));
    }

    private UserEntity user() {
        return this.users.findByGithubId(this.githubId).orElseThrow();
    }

    private String newToken(final String name) throws IOException, InterruptedException {
        final HttpResponse<String> response = this.browser.post("/v1/me/tokens", "{\"name\":\"" + name + "\"}");
        assertThat(response.statusCode()).isEqualTo(201);
        return JSON.readTree(response.body()).get("token").asString();
    }

    private HttpResponse<String> upload(final String token) throws IOException, InterruptedException {
        final byte[] report = ReportFile.newBuilder()
                .setHeader(Header.newBuilder().setPlatformName("Canvas").setStartEpochMillis(1_767_000_000_000L))
                .setBody(ByteString.copyFromUtf8("body"))
                .build()
                .toByteArray();
        final HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + this.port + "/v1/profiles"))
                .header("Content-Type", ProfileController.REPORT_MEDIA_TYPE)
                .header(TestAddresses.HEADER, this.address)
                .POST(HttpRequest.BodyPublishers.ofByteArray(report));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private String uploadedKey(final String token) throws IOException, InterruptedException {
        final HttpResponse<String> response = this.upload(token);
        assertThat(response.statusCode()).isEqualTo(201);
        return JSON.readTree(response.body()).get("key").asString();
    }

    private ProfileEntity stored(final String key) {
        return this.profiles.findById(this.keys.decode(key).orElseThrow()).orElseThrow();
    }

    private boolean hasBlob(final long id) throws IOException {
        try (InputStream ignored = this.storage.get(id).getInputStream()) {
            return true;
        } catch (final MissingBlobException exception) {
            return false;
        }
    }

    private static void assertError(final HttpResponse<String> response, final int status, final String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(JSON.readTree(response.body()).get("error").asString()).isEqualTo(code);
    }

    @Test
    void loggingInWithGithubCreatesTheAccountAndASession() throws IOException, InterruptedException {
        assertThat(this.login()).isEqualTo(Browser.VIEWER + "/panel");

        final JsonNode session = this.browser.json("/v1/authentication/session");
        assertThat(session.get("kind").asString()).isEqualTo("user");
        assertThat(session.get("login").asString()).isEqualTo("octocat");
        assertThat(session.get("avatar_url").asString()).isEqualTo("https://avatars.test/" + this.githubId);
        assertThat(this.browser.json("/v1/me").get("login").asString()).isEqualTo("octocat");
        assertThat(this.user().getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    // the CORS filter is the CSRF defence: another site can't name the viewer as its origin
    @Test
    void anotherSiteCantActWithTheSession() throws IOException, InterruptedException {
        this.login();

        this.browser.origin("https://elsewhere.test");
        assertThat(this.browser.post("/v1/me/tokens", "{\"name\":\"stolen\"}").statusCode()).isEqualTo(403);
        assertThat(this.browser.delete("/v1/me").statusCode()).isEqualTo(403);

        assertThat(this.tokens.count()).isZero();
        assertThat(this.user().getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void anUploadWithATokenBelongsToItsUser() throws IOException, InterruptedException {
        this.login();
        final String token = this.newToken("survival");
        assertThat(token).matches("amy_[A-Za-z0-9_-]{43}");
        final Instant before = Instant.now();

        final String key = this.uploadedKey(token);

        final ProfileEntity profile = this.stored(key);
        assertThat(this.profiles.findByIdAndUserId(profile.getId(), this.user().getId())).isPresent();
        // a month, extendable up to three
        assertThat(profile.getExpiresAt()).isBetween(before.plus(Duration.ofDays(30)), Instant.now().plus(Duration.ofDays(30)));
        assertThat(profile.getHardExpiresAt()).isBetween(before.plus(Duration.ofDays(90)), Instant.now().plus(Duration.ofDays(90)));

        final JsonNode listed = this.browser.json("/v1/me/profiles").get("profiles");
        assertThat(listed).hasSize(1);
        assertThat(listed.get(0).get("key").asString()).isEqualTo(key);
        assertThat(listed.get(0).get("platform_name").asString()).isEqualTo("Canvas");

        final JsonNode tokenRow = this.browser.json("/v1/me/tokens").get(0);
        assertThat(tokenRow.get("name").asString()).isEqualTo("survival");
        assertThat(tokenRow.get("hint").asString()).isEqualTo(token.substring(token.length() - 4));
        assertThat(tokenRow.get("last_used_at").isNull()).isFalse();
        // shown once, at creation
        assertThat(tokenRow.has("token")).isFalse();
    }

    @Test
    void aTokenThatDoesntExistOrWasRevokedIsRefused() throws IOException, InterruptedException {
        this.login();
        final String token = this.newToken("temporary");
        final long tokenId = this.browser.json("/v1/me/tokens").get(0).get("id").asLong();

        assertError(this.upload("amy_" + "A".repeat(43)), 401, "invalid_token");
        assertError(this.upload("not-a-token"), 401, "invalid_token");

        assertThat(this.browser.delete("/v1/me/tokens/" + tokenId).statusCode()).isEqualTo(204);
        assertError(this.upload(token), 401, "invalid_token");
        assertThat(this.profiles.count()).isZero();
    }

    @Test
    void profilesAreListedNewestFirstInPages() throws IOException, InterruptedException {
        this.login();
        final String token = this.newToken("pages");
        final List<String> uploaded = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            uploaded.add(this.uploadedKey(token));
        }
        // someone else's and nobody's
        this.uploadedKey(null);

        final JsonNode first = this.browser.json("/v1/me/profiles?limit=2");
        assertThat(first.get("profiles")).hasSize(2);
        assertThat(first.get("profiles").get(0).get("key").asString()).isEqualTo(uploaded.get(2));
        assertThat(first.get("profiles").get(1).get("key").asString()).isEqualTo(uploaded.get(1));

        final JsonNode second = this.browser.json("/v1/me/profiles?limit=2&cursor=" + first.get("next_cursor").asString());
        assertThat(second.get("profiles")).hasSize(1);
        assertThat(second.get("profiles").get(0).get("key").asString()).isEqualTo(uploaded.get(0));
        assertThat(second.get("next_cursor").isNull()).isTrue();
    }

    @Test
    void extendingRestartsTheLifetimeButNeverPassesTheHardExpiry() throws IOException, InterruptedException {
        this.login();
        final String key = this.uploadedKey(this.newToken("extend"));
        final ProfileEntity profile = this.stored(key);
        profile.setExpiresAt(Instant.now().plus(Duration.ofDays(1)));
        this.profiles.save(profile);

        final Instant before = Instant.now();
        assertThat(this.browser.post("/v1/me/profiles/" + key + "/extend").statusCode()).isEqualTo(200);
        assertThat(this.stored(key).getExpiresAt())
                .isBetween(before.plus(Duration.ofDays(30)), Instant.now().plus(Duration.ofDays(30)));

        // PostgreSQL keeps microseconds
        final Instant hard = Instant.now().plus(Duration.ofDays(10)).truncatedTo(ChronoUnit.MICROS);
        final ProfileEntity capped = this.stored(key);
        capped.setHardExpiresAt(hard);
        this.profiles.save(capped);
        assertThat(this.browser.post("/v1/me/profiles/" + key + "/extend").statusCode()).isEqualTo(200);
        assertThat(this.stored(key).getExpiresAt()).isEqualTo(hard);
    }

    @Test
    void aUserDeletesOnlyTheirOwnProfiles() throws IOException, InterruptedException {
        this.login();
        final String own = this.uploadedKey(this.newToken("delete"));
        final String anonymous = this.uploadedKey(null);
        final long ownId = this.stored(own).getId();

        assertError(this.browser.delete("/v1/me/profiles/" + anonymous), 404, "not_found");
        assertError(this.browser.post("/v1/me/profiles/" + anonymous + "/extend"), 404, "not_found");
        assertThat(this.browser.delete("/v1/me/profiles/" + own).statusCode()).isEqualTo(204);

        assertThat(this.profiles.findById(ownId)).isEmpty();
        assertThat(this.hasBlob(ownId)).isFalse();
        assertThat(this.hasBlob(this.stored(anonymous).getId())).isTrue();
    }

    @Test
    void aDeactivatedAccountIsLockedUntilItLogsInAgain() throws IOException, InterruptedException {
        this.login();
        final String token = this.newToken("deactivate");
        final String key = this.uploadedKey(token);

        assertThat(this.browser.delete("/v1/me").statusCode()).isEqualTo(204);

        assertThat(this.user().getStatus()).isEqualTo(UserStatus.DEACTIVATED);
        assertError(this.browser.get("/v1/me"), 401, "unauthenticated");
        assertError(this.upload(token), 403, "account_disabled");
        // the profiles stay viewable until the account is deleted
        assertThat(this.browser.get("/v1/profiles/" + key).statusCode()).isEqualTo(200);

        this.login();
        assertThat(this.user().getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(this.upload(token).statusCode()).isEqualTo(201);
    }

    @Test
    void anAccountDeactivatedForTooLongIsDeletedWithEverythingItOwns() throws IOException, InterruptedException {
        this.login();
        final String key = this.uploadedKey(this.newToken("purge"));
        final long profileId = this.stored(key).getId();
        this.browser.delete("/v1/me");

        // not yet: the period has just started
        this.userService.purgeDeactivated();
        assertThat(this.users.count()).isEqualTo(1);

        final UserEntity user = this.user();
        user.setStatusChangedAt(Instant.now().minus(Duration.ofDays(31)));
        this.users.save(user);
        this.userService.purgeDeactivated();

        assertThat(this.users.count()).isZero();
        assertThat(this.tokens.count()).isZero();
        assertThat(this.profiles.findById(profileId)).isEmpty();
        assertThat(this.hasBlob(profileId)).isFalse();
    }

    @Test
    void aBannedAccountCantLogInOrUpload() throws IOException, InterruptedException {
        this.login();
        final String token = this.newToken("banned");
        final UserEntity user = this.user();
        user.setStatus(UserStatus.BANNED);
        this.users.save(user);

        // the session it still has is worth nothing
        assertError(this.browser.get("/v1/me"), 401, "unauthenticated");
        assertError(this.upload(token), 403, "account_disabled");

        assertThat(this.login()).isEqualTo(Browser.VIEWER + "/panel?error=account_banned");
        assertError(this.browser.get("/v1/me"), 401, "unauthenticated");
        assertThat(this.user().getStatus()).isEqualTo(UserStatus.BANNED);
    }

}
