package io.canvasmc.noodle.storage;

import io.canvasmc.noodle.configuration.StorageConfiguration;
import io.canvasmc.noodle.configuration.properties.StorageProperties;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

// against the same store the deployment uses, built with the same client settings
@Testcontainers(disabledWithoutDocker = true)
class S3ProfileStorageTest extends ProfileStorageContract {

    private static final String ACCESS_KEY = "noodle-test";
    private static final String SECRET_KEY = "noodle-test-secret";

    @Container
    private static final GenericContainer<?> STORE = new GenericContainer<>("rustfs/rustfs:latest")
            .withEnv("RUSTFS_ACCESS_KEY", ACCESS_KEY)
            .withEnv("RUSTFS_SECRET_KEY", SECRET_KEY)
            .withExposedPorts(9000)
            // unsigned requests are refused once it is up
            .waitingFor(Wait.forHttp("/").forPort(9000).forStatusCode(403));

    private static S3AsyncClient client;
    private static S3ProfileStorage storage;

    @BeforeAll
    static void create() {
        final URI endpoint = URI.create("http://" + STORE.getHost() + ":" + STORE.getMappedPort(9000));
        client = StorageConfiguration.createS3Client(
                new StorageProperties.S3(endpoint, "us-east-1", "profiles-test", ACCESS_KEY, SECRET_KEY, true)
        );

        // Noodle never creates its bucket, whoever deploys it does
        client.createBucket((request) -> request.bucket("profiles-test")).join();
        storage = new S3ProfileStorage(client, "profiles-test");
        storage.initialize().block(Duration.ofSeconds(30));
    }

    @AfterAll
    static void close() {
        if (client != null) {
            client.close();
        }
    }

    @Test
    void refusesToStartWithoutItsBucket() {
        final S3ProfileStorage missing = new S3ProfileStorage(client, "never-created");

        assertThatThrownBy(() -> missing.initialize().block(Duration.ofSeconds(30)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("never-created");
        // and it must not have created it on the way
        assertThatThrownBy(() -> client.headBucket((request) -> request.bucket("never-created")).join())
                .hasCauseInstanceOf(NoSuchBucketException.class);
    }

    @Override
    ProfileStorage storage() {
        return storage;
    }

}
