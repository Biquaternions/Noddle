package io.canvasmc.noodle;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.ByteString;
import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.amethyst.proto.ReportFile;
import io.canvasmc.noodle.controller.ProfileController;
import io.canvasmc.noodle.database.entity.AdminEntity;
import io.canvasmc.noodle.database.entity.ProfileEntity;
import io.canvasmc.noodle.database.entity.UserStatus;
import io.canvasmc.noodle.database.repository.AdminRepository;
import io.canvasmc.noodle.database.repository.IpBlockRepository;
import io.canvasmc.noodle.database.repository.ProfileRepository;
import io.canvasmc.noodle.database.repository.SettingRepository;
import io.canvasmc.noodle.database.repository.UserRepository;
import io.canvasmc.noodle.service.IpBlockService;
import io.canvasmc.noodle.service.StatsService;
import io.canvasmc.noodle.settings.SettingsService;
import io.canvasmc.noodle.storage.ProfileStorage;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@IntegrationTest
class AdminApiTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String ROOT = "root";
    private static final String ROOT_PASSWORD = "root-password-for-tests";
    private static final String PASSWORD = "a-password-of-an-admin";
    private static final AtomicLong GITHUB_IDS = new AtomicLong(50_000);

    @LocalServerPort
    private int port;
    @Autowired
    private GithubStub github;
    @Autowired
    private AdminRepository admins;
    @Autowired
    private UserRepository users;
    @Autowired
    private ProfileRepository profiles;
    @Autowired
    private ProfileStorage storage;
    @Autowired
    private IpBlockRepository blockRows;
    @Autowired
    private IpBlockService ipBlocks;
    @Autowired
    private SettingRepository settingRows;
    @Autowired
    private SettingsService settings;
    @Autowired
    private StatsService stats;

    private final List<Browser> browsers = new ArrayList<>();

    @AfterEach
    void reset() {
        this.browsers.forEach(Browser::close);
        for (final ProfileEntity profile : this.profiles.findAll()) {
            this.storage.delete(profile.getId());
        }
        this.profiles.deleteAll();
        this.users.deleteAll();
        this.admins.deleteAll(this.admins.findAll().stream().filter((admin) -> !admin.isRoot()).toList());
        this.blockRows.deleteAll();
        this.ipBlocks.reload();
        this.settingRows.deleteAll();
        this.settings.reload();
    }

    private Browser browser() {
        final Browser browser = new Browser(this.port);
        this.browsers.add(browser);
        return browser;
    }

    private static HttpResponse<String> login(final Browser browser, final String username, final String password)
            throws IOException, InterruptedException {
        return browser.post("/v1/admin/authentication/login",
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }

    private Browser root() throws IOException, InterruptedException {
        final Browser browser = this.browser();
        assertThat(login(browser, ROOT, ROOT_PASSWORD).statusCode()).isEqualTo(204);
        return browser;
    }

    private Browser admin(final String username, final String... permissions) throws IOException, InterruptedException {
        this.create(this.root(), username, permissions);
        final Browser browser = this.browser();
        assertThat(login(browser, username, PASSWORD).statusCode()).isEqualTo(204);
        return browser;
    }

    private long create(final Browser by, final String username, final String... permissions)
            throws IOException, InterruptedException {
        final String list = permissions.length == 0 ? "" : "\"" + String.join("\",\"", permissions) + "\"";
        final HttpResponse<String> created = by.post("/v1/admin/admins", "{\"username\":\"" + username
                + "\",\"password\":\"" + PASSWORD + "\",\"permissions\":[" + list + "]}");
        assertThat(created.statusCode()).isEqualTo(201);
        return JSON.readTree(created.body()).get("id").asLong();
    }

    private AdminEntity rootRow() {
        return this.admins.findByUsername(ROOT).orElseThrow();
    }

    private Browser user(final long githubId, final String login) throws IOException, InterruptedException {
        final Browser browser = this.browser();
        browser.login(this.github.grant(githubId, login));
        return browser;
    }

    private String upload(final String token) throws IOException, InterruptedException {
        final byte[] report = ReportFile.newBuilder()
                .setHeader(Header.newBuilder().setPlatformName("Canvas").setStartEpochMillis(1_767_000_000_000L))
                .setBody(ByteString.copyFromUtf8("body"))
                .build()
                .toByteArray();
        final HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + this.port + "/v1/profiles"))
                .header("Content-Type", ProfileController.REPORT_MEDIA_TYPE)
                .header(TestAddresses.HEADER, TestAddresses.next())
                .POST(HttpRequest.BodyPublishers.ofByteArray(report));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            final HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isEqualTo(201);
            return JSON.readTree(response.body()).get("key").asString();
        }
    }

    private static String token(final Browser user) throws IOException, InterruptedException {
        return JSON.readTree(user.post("/v1/me/tokens", "{\"name\":\"t\"}").body()).get("token").asString();
    }

    private static String error(final HttpResponse<String> response) {
        return response.statusCode() + " " + JSON.readTree(response.body()).get("error").asString();
    }

    @Test
    void theRootAdminFromTheConfigurationLogsInWithEveryPermission() throws IOException, InterruptedException {
        final Browser root = this.root();

        final JsonNode session = root.json("/v1/authentication/session");
        assertThat(session.get("kind").asString()).isEqualTo("admin");
        assertThat(session.get("login").asString()).isEqualTo(ROOT);
        assertThat(session.get("permissions")).hasSize(6);
        assertThat(this.rootRow().getPasswordHash()).doesNotContain(ROOT_PASSWORD);

        final Browser stranger = this.browser();
        assertThat(error(login(stranger, ROOT, "not-the-password"))).isEqualTo("401 invalid_credentials");
        assertThat(error(login(stranger, "nobody", ROOT_PASSWORD))).isEqualTo("401 invalid_credentials");
        assertThat(error(stranger.get("/v1/admin/admins"))).isEqualTo("401 unauthenticated");
    }

    @Test
    void anAdminReachesOnlyWhatItsPermissionsOpen() throws IOException, InterruptedException {
        final Browser admin = this.admin("blocker", "ip_blocks_manage");

        assertThat(admin.get("/v1/admin/ip-blocks").statusCode()).isEqualTo(200);
        assertThat(error(admin.get("/v1/admin/settings"))).isEqualTo("403 forbidden");
        assertThat(error(admin.get("/v1/admin/admins"))).isEqualTo("403 forbidden");
        assertThat(error(admin.get("/v1/admin/users"))).isEqualTo("403 forbidden");
        assertThat(error(admin.get("/v1/admin/profiles"))).isEqualTo("403 forbidden");
        assertThat(error(admin.get("/v1/admin/metrics/overview"))).isEqualTo("403 forbidden");
        assertThat(error(admin.get("/v1/me"))).isEqualTo("403 forbidden");

        final Browser user = this.user(GITHUB_IDS.incrementAndGet(), "someone");
        assertThat(error(user.get("/v1/admin/ip-blocks"))).isEqualTo("403 forbidden");
        assertThat(error(user.put("/v1/admin/authentication/password", "{\"current\":\"x\",\"replacement\":\"" + PASSWORD + "\"}")))
                .isEqualTo("403 forbidden");
    }

    // the session keeps only who it is, so what an admin may do is what the database says now
    @Test
    void changesToAnAdminApplyToTheSessionsItAlreadyHas() throws IOException, InterruptedException {
        final Browser root = this.root();
        final long id = this.create(root, "changing", "settings_edit");
        final Browser admin = this.browser();
        login(admin, "changing", PASSWORD);
        assertThat(admin.get("/v1/admin/settings").statusCode()).isEqualTo(200);

        assertThat(root.put("/v1/admin/admins/" + id, "{\"permissions\":[\"metrics_view\"]}").statusCode()).isEqualTo(200);
        assertThat(error(admin.get("/v1/admin/settings"))).isEqualTo("403 forbidden");
        assertThat(admin.get("/v1/admin/metrics/overview").statusCode()).isEqualTo(200);

        assertThat(root.put("/v1/admin/admins/" + id, "{\"enabled\":false}").statusCode()).isEqualTo(200);
        assertThat(error(admin.get("/v1/admin/metrics/overview"))).isEqualTo("401 unauthenticated");
        assertThat(error(login(admin, "changing", PASSWORD))).isEqualTo("401 invalid_credentials");
    }

    @Test
    void nobodyButTheRootAdminItselfTouchesTheRootAdmin() throws IOException, InterruptedException {
        final long rootId = this.rootRow().getId();
        final Browser manager = this.admin("manager", "admins_manage");

        assertThat(error(manager.put("/v1/admin/admins/" + rootId, "{\"enabled\":false}"))).isEqualTo("403 forbidden");
        assertThat(error(manager.put("/v1/admin/admins/" + rootId, "{\"permissions\":[]}"))).isEqualTo("403 forbidden");
        assertThat(error(manager.put("/v1/admin/admins/" + rootId + "/password", "{\"password\":\"" + PASSWORD + "\"}")))
                .isEqualTo("403 forbidden");
        assertThat(error(manager.delete("/v1/admin/admins/" + rootId))).isEqualTo("403 forbidden");
        assertThat(this.rootRow().isEnabled()).isTrue();
        assertThat(login(this.browser(), ROOT, ROOT_PASSWORD).statusCode()).isEqualTo(204);

        final HttpResponse<String> created = manager.post("/v1/admin/admins", "{\"username\":\"second\",\"password\":\""
                + PASSWORD + "\",\"permissions\":[],\"root\":true}");
        assertThat(created.statusCode()).isEqualTo(201);
        final long second = JSON.readTree(created.body()).get("id").asLong();
        manager.put("/v1/admin/admins/" + second, "{\"root\":true}");
        assertThat(this.admins.findByUsername("second").orElseThrow().isRoot()).isFalse();
        assertThat(this.admins.findAll().stream().filter(AdminEntity::isRoot)).hasSize(1);
    }

    @Test
    void adminAccountsAreCreatedChangedAndDeleted() throws IOException, InterruptedException {
        final Browser root = this.root();
        final long id = this.create(root, "temporary", "users_manage");
        assertThat(error(root.post("/v1/admin/admins", "{\"username\":\"temporary\",\"password\":\"" + PASSWORD
                + "\",\"permissions\":[]}"))).isEqualTo("409 username_taken");
        assertThat(error(root.post("/v1/admin/admins", "{\"username\":\"short\",\"password\":\"short\",\"permissions\":[]}")))
                .isEqualTo("400 invalid_request");

        final Browser admin = this.browser();
        login(admin, "temporary", PASSWORD);
        // the current password has to be right, and the change logs the admin out everywhere
        assertThat(error(admin.put("/v1/admin/authentication/password",
                "{\"current\":\"wrong\",\"replacement\":\"another-long-password\"}"))).isEqualTo("401 invalid_credentials");
        assertThat(admin.put("/v1/admin/authentication/password",
                "{\"current\":\"" + PASSWORD + "\",\"replacement\":\"another-long-password\"}").statusCode()).isEqualTo(204);
        assertThat(error(admin.get("/v1/authentication/session"))).isEqualTo("401 unauthenticated");
        assertThat(error(login(admin, "temporary", PASSWORD))).isEqualTo("401 invalid_credentials");
        assertThat(login(admin, "temporary", "another-long-password").statusCode()).isEqualTo(204);

        assertThat(root.delete("/v1/admin/admins/" + this.rootRow().getId()).statusCode()).isEqualTo(403);
        assertThat(root.delete("/v1/admin/admins/" + id).statusCode()).isEqualTo(204);
        assertThat(error(admin.get("/v1/authentication/session"))).isEqualTo("401 unauthenticated");
        assertThat(root.json("/v1/admin/admins")).hasSize(1);
    }

    @Test
    void tooManyFailedLoginsLockTheNameForAWhile() throws IOException, InterruptedException {
        this.create(this.root(), "guessed");
        this.settings.update(Map.of("rate.login.target", "2/600"), null);
        final Browser guesser = this.browser();
        login(guesser, "guessed", "wrong-password-1");
        login(guesser, "guessed", "wrong-password-2");

        // even the right password, and from another address
        final HttpResponse<String> refused = login(this.browser(), "guessed", PASSWORD);

        assertThat(error(refused)).isEqualTo("429 rate_limited");
        assertThat(refused.headers().firstValue("Retry-After")).isPresent();
        assertThat(login(this.browser(), ROOT, ROOT_PASSWORD).statusCode()).isEqualTo(204);
    }

    @Test
    void settingsAreListedAndChangedAllOrNone() throws IOException, InterruptedException {
        final Browser admin = this.admin("configurer", "settings_edit");
        final JsonNode listed = admin.json("/v1/admin/settings");
        assertThat(listed.findValuesAsString("key")).contains("upload.enabled", "lifetime.hard", "rate.fetch");

        assertThat(error(admin.put("/v1/admin/settings", "{\"upload.enabled\":\"false\",\"tokens.max-per-user\":\"none\"}")))
                .isEqualTo("400 invalid_setting");
        assertThat(this.settingRows.count()).isZero();

        final HttpResponse<String> changed = admin.put("/v1/admin/settings", "{\"upload.enabled\":\"false\"}");
        assertThat(changed.statusCode()).isEqualTo(200);
        for (final JsonNode setting : JSON.readTree(changed.body())) {
            if (setting.get("key").asString().equals("upload.enabled")) {
                assertThat(setting.get("value").asString()).isEqualTo("false");
                assertThat(setting.get("default_value").asString()).isEqualTo("true");
                assertThat(setting.get("type").asString()).isEqualTo("boolean");
            }
        }
        assertThat(this.settingRows.findById("upload.enabled").orElseThrow().getUpdatedBy().getId())
                .isEqualTo(this.admins.findByUsername("configurer").orElseThrow().getId());
    }

    @Test
    void aBannedUserIsLockedOutAndCanLoseTheirProfiles() throws IOException, InterruptedException {
        final long githubId = GITHUB_IDS.incrementAndGet();
        final Browser user = this.user(githubId, "troublemaker");
        final String token = token(user);
        final String key = this.upload(token);
        this.user(GITHUB_IDS.incrementAndGet(), "bystander");
        final Browser admin = this.admin("moderator", "users_manage");

        final JsonNode found = admin.json("/v1/admin/users?query=TROUBLE");
        assertThat(found.get("users")).hasSize(1);
        final long id = found.get("users").get(0).get("id").asLong();
        assertThat(admin.json("/v1/admin/users?status=banned").get("users")).isEmpty();
        assertThat(error(admin.get("/v1/admin/users?status=nonsense"))).isEqualTo("400 invalid_request");

        final HttpResponse<String> banned =
                admin.post("/v1/admin/users/" + id + "/ban", "{\"reason\":\"spam\",\"delete_profiles\":true}");

        assertThat(banned.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(banned.body()).get("status").asString()).isEqualTo("banned");
        assertThat(JSON.readTree(banned.body()).get("status_reason").asString()).isEqualTo("spam");
        assertThat(error(user.get("/v1/me"))).isEqualTo("401 unauthenticated");
        assertThat(user.get("/v1/profiles/" + key).statusCode()).isEqualTo(404);
        assertThat(this.profiles.count()).isZero();
        assertThat(admin.json("/v1/admin/users?status=banned").get("users")).hasSize(1);

        assertThat(admin.post("/v1/admin/users/" + id + "/unban").statusCode()).isEqualTo(200);
        assertThat(this.users.findByGithubId(githubId).orElseThrow().getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(this.upload(token)).isNotNull();
    }

    @Test
    void profilesAreFoundByTheirUploaderAndDeleted() throws IOException, InterruptedException {
        final long githubId = GITHUB_IDS.incrementAndGet();
        final String owned = this.upload(token(this.user(githubId, "uploader")));
        final String anonymous = this.upload(null);
        final long userId = this.users.findByGithubId(githubId).orElseThrow().getId();
        final Browser admin = this.admin("cleaner", "profiles_delete");

        final JsonNode all = admin.json("/v1/admin/profiles").get("profiles");
        assertThat(all).hasSize(2);
        assertThat(all.get(0).get("profile").get("key").asString()).isEqualTo(anonymous);
        assertThat(all.get(0).get("user_id").isNull()).isTrue();
        assertThat(all.get(0).get("uploader_ip").asString()).startsWith("10.");

        final JsonNode ofUser = admin.json("/v1/admin/profiles?user=" + userId).get("profiles");
        assertThat(ofUser).hasSize(1);
        assertThat(ofUser.get(0).get("profile").get("key").asString()).isEqualTo(owned);
        assertThat(ofUser.get(0).get("user_id").asLong()).isEqualTo(userId);
        final String address = all.get(0).get("uploader_ip").asString();
        assertThat(admin.json("/v1/admin/profiles?address=" + address).get("profiles")).hasSize(1);

        assertThat(admin.delete("/v1/admin/profiles/" + owned).statusCode()).isEqualTo(204);
        assertThat(error(admin.delete("/v1/admin/profiles/" + owned))).isEqualTo("404 not_found");
        assertThat(admin.get("/v1/profiles/" + owned).statusCode()).isEqualTo(404);
        assertThat(this.profiles.count()).isEqualTo(1);
    }

    @Test
    void ipBlocksAreManagedAndApplyAtOnce() throws IOException, InterruptedException {
        final Browser admin = this.admin("guard", "ip_blocks_manage");
        final Browser visitor = this.browser();
        visitor.address("192.0.2.200");

        final HttpResponse<String> created =
                admin.post("/v1/admin/ip-blocks", "{\"network\":\"192.0.2.77/24\",\"reason\":\"abuse\"}");

        assertThat(created.statusCode()).isEqualTo(201);
        final JsonNode block = JSON.readTree(created.body());
        assertThat(block.get("network").asString()).isEqualTo("192.0.2.0/24");
        assertThat(error(visitor.get("/v1/profiles/zzzzzzzzz"))).isEqualTo("403 ip_blocked");
        assertThat(admin.json("/v1/admin/ip-blocks")).hasSize(1);
        assertThat(error(admin.post("/v1/admin/ip-blocks", "{\"network\":\"not a network\"}"))).isEqualTo("400 invalid_request");

        assertThat(admin.delete("/v1/admin/ip-blocks/" + block.get("id").asLong()).statusCode()).isEqualTo(204);
        assertThat(visitor.get("/v1/profiles/zzzzzzzzz").statusCode()).isEqualTo(404);
    }

    @Test
    void whatHappensIsCountedPerDay() throws IOException, InterruptedException {
        final Browser admin = this.admin("analyst", "metrics_view");
        final String today = LocalDate.now(ZoneOffset.UTC).toString();
        final String key = this.upload(null);
        admin.get("/v1/profiles/" + key);
        this.stats.flush();

        final long uploads = seriesTotal(admin, "uploads", today, "anonymous");
        final long views = seriesTotal(admin, "views", today, "");
        assertThat(uploads).isPositive();
        assertThat(views).isPositive();
        assertThat(seriesTotal(admin, "uploads_by_platform", today, "Canvas")).isPositive();

        // a second flush adds to the day's row instead of replacing it
        this.upload(null);
        this.stats.flush();
        assertThat(seriesTotal(admin, "uploads", today, "anonymous")).isEqualTo(uploads + 1);

        final JsonNode overview = admin.json("/v1/admin/metrics/overview");
        assertThat(overview.get("profiles").asLong()).isEqualTo(2);
        assertThat(error(admin.get("/v1/admin/metrics/series?metric=nonsense&from=" + today + "&to=" + today)))
                .isEqualTo("400 invalid_request");
    }

    private static long seriesTotal(final Browser admin, final String metric, final String day, final String dimension)
            throws IOException, InterruptedException {
        long total = 0;
        for (final JsonNode point : admin.json("/v1/admin/metrics/series?metric=" + metric + "&from=" + day + "&to=" + day)) {
            if (point.get("dimension").asString().equals(dimension)) {
                total += point.get("value").asLong();
            }
        }
        return total;
    }

}
