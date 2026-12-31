package io.canvasmc.noodle;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Stands in for GitHub's token and user endpoints. A test grants a login and gets the code GitHub would send the
 * browser back with.
 */
public final class GithubStub {

    private final HttpServer server;
    private final Map<String, String> usersByCode = new ConcurrentHashMap<>();
    private final AtomicLong codes = new AtomicLong();

    public GithubStub() {
        try {
            this.server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (final IOException exception) {
            throw new IllegalStateException(exception);
        }
        this.server.createContext("/login/oauth/access_token", this::token);
        this.server.createContext("/user", this::user);
        this.server.start();
    }

    public String url() {
        return "http://localhost:" + this.server.getAddress().getPort();
    }

    public void stop() {
        this.server.stop(0);
    }

    public String grant(final long githubId, final String login) {
        final String code = "code-" + this.codes.incrementAndGet();
        this.usersByCode.put(code, "{\"id\":" + githubId + ",\"login\":\"" + login
                + "\",\"avatar_url\":\"https://avatars.test/" + githubId + "\"}");
        return code;
    }

    private void token(final HttpExchange exchange) throws IOException {
        final String form = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String code = "";
        for (final String pair : form.split("&")) {
            if (pair.startsWith("code=")) {
                code = pair.substring("code=".length());
            }
        }
        if (!this.usersByCode.containsKey(code)) {
            respond(exchange, 400, "{\"error\":\"bad_verification_code\"}");
            return;
        }
        respond(exchange, 200, "{\"access_token\":\"" + code + "\",\"token_type\":\"bearer\"}");
    }

    private void user(final HttpExchange exchange) throws IOException {
        final String authorization = exchange.getRequestHeaders().getFirst("Authorization");
        final String user = authorization == null ? null : this.usersByCode.get(authorization.replace("Bearer ", ""));
        if (user == null) {
            respond(exchange, 401, "{\"message\":\"Bad credentials\"}");
            return;
        }
        respond(exchange, 200, user);
    }

    private static void respond(final HttpExchange exchange, final int status, final String json) throws IOException {
        final byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

}
