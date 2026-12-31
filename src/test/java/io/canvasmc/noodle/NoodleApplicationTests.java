package io.canvasmc.noodle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

@IntegrationTest
class NoodleApplicationTests {

    @LocalServerPort
    private int port;

    // Every request goes through the session filter, which reads the session tables. They are created by a script of
    // our own under our own names, and a start doesn't notice when the two disagree: only a request does.
    @Test
    void aRequestIsAnsweredAndNotFailedByTheSessionStore() throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + this.port + "/")).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            final HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());

            assertThat(response.statusCode()).isLessThan(500);
        }
    }

}
