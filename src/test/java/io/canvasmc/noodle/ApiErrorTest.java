package io.canvasmc.noodle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@IntegrationTest
class ApiErrorTest {

    @LocalServerPort
    private int port;

    private HttpResponse<String> send(final String method, final String path) throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + this.port + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    void anUnknownPathIsNotFound() throws IOException, InterruptedException {
        final HttpResponse<String> response = this.send("GET", "/v1/nothing-here");

        assertThat(response.statusCode()).isEqualTo(404);
        final JsonNode body = new ObjectMapper().readTree(response.body());
        assertThat(body.get("error").asString()).isEqualTo("not_found");
        assertThat(body.get("message").asString()).isNotBlank();
    }

    @Test
    void anUnsupportedMethodKeepsItsStatusAndSaysWhatIsAllowed() throws IOException, InterruptedException {
        final HttpResponse<String> response = this.send("DELETE", "/v1/health");

        assertThat(response.statusCode()).isEqualTo(405);
        assertThat(response.headers().firstValue("Allow")).hasValueSatisfying((allow) -> assertThat(allow).contains("GET"));
        assertThat(new ObjectMapper().readTree(response.body()).get("error").asString()).isEqualTo("invalid_request");
    }

}
