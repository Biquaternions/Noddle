package io.canvasmc.noodle;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * A browser on the viewer's page: keeps cookies, doesn't follow redirects, and names the viewer as its origin.
 */
final class Browser implements AutoCloseable {

    static final String VIEWER = "https://viewer.test";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final String base;
    private String origin = VIEWER;
    private String address = TestAddresses.next();

    Browser(final int port) {
        this.base = "http://localhost:" + port;
    }

    void origin(final String origin) {
        this.origin = origin;
    }

    void address(final String address) {
        this.address = address;
    }

    HttpResponse<String> get(final String path) throws IOException, InterruptedException {
        return this.send("GET", path, null);
    }

    HttpResponse<String> post(final String path) throws IOException, InterruptedException {
        return this.send("POST", path, null);
    }

    HttpResponse<String> post(final String path, final String json) throws IOException, InterruptedException {
        return this.send("POST", path, json);
    }

    HttpResponse<String> put(final String path, final String json) throws IOException, InterruptedException {
        return this.send("PUT", path, json);
    }

    HttpResponse<String> delete(final String path) throws IOException, InterruptedException {
        return this.send("DELETE", path, null);
    }

    JsonNode json(final String path) throws IOException, InterruptedException {
        return JSON.readTree(this.get(path).body());
    }

    /**
     * Goes through the GitHub login with a code granted by the stub.
     *
     * @return where Noodle sends the browser at the end
     */
    String login(final String code) throws IOException, InterruptedException {
        final String toGithub = this.get("/v1/authentication/github").headers().firstValue("Location").orElseThrow();
        final String state = toGithub.replaceAll(".*[?&]state=([^&]+).*", "$1");
        final HttpResponse<String> callback =
                this.get("/v1/authentication/github/callback?code=" + code + "&state=" + state);
        return callback.headers().firstValue("Location").orElseThrow();
    }

    private HttpResponse<String> send(final String method, final String path, final String json)
            throws IOException, InterruptedException {
        final HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(this.base + path));
        if (json == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.method(method, HttpRequest.BodyPublishers.ofString(json))
                    .header("Content-Type", "application/json");
        }
        request.header(TestAddresses.HEADER, this.address);
        if (!method.equals("GET")) {
            request.header("Origin", this.origin);
        }
        return this.client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Override
    public void close() {
        this.client.close();
    }

}
