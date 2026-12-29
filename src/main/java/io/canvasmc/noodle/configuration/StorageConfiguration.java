package io.canvasmc.noodle.configuration;

import io.canvasmc.noodle.configuration.properties.StorageProperties;
import io.canvasmc.noodle.storage.DiskProfileStorage;
import io.canvasmc.noodle.storage.ProfileStorage;
import io.canvasmc.noodle.storage.S3ProfileStorage;
import java.time.Duration;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.http.nio.netty.NettyNioAsyncHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.S3AsyncClientBuilder;

@Configuration
@NullMarked
public class StorageConfiguration {

    private static final Duration INITIALIZATION_TIMEOUT = Duration.ofSeconds(30);

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "noodle.storage.type", havingValue = "s3")
    public S3AsyncClient s3Client(final StorageProperties properties) {
        return createS3Client(properties.s3());
    }

    /**
     * The storage new uploads go to. It is made ready here, so a missing bucket or an unwritable directory stops the
     * start instead of failing the first upload.
     */
    @Bean
    public ProfileStorage profileStorage(final StorageProperties properties, final ObjectProvider<S3AsyncClient> s3Client) {
        final ProfileStorage storage = switch (properties.type()) {
            case DISK -> new DiskProfileStorage(properties.disk().path());
            case S3 -> new S3ProfileStorage(s3Client.getObject(), properties.s3().bucket());
        };
        storage.initialize().block(INITIALIZATION_TIMEOUT);
        return storage;
    }

    public static S3AsyncClient createS3Client(final StorageProperties.S3 properties) {
        final S3AsyncClientBuilder client = S3AsyncClient.builder()
                .httpClientBuilder(NettyNioAsyncHttpClient.builder().connectionTimeout(Duration.ofSeconds(10)))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())
                ))
                .region(Region.of(properties.region()))
                .forcePathStyle(properties.pathStyle())
                // the newer default adds checksum trailers that several S3-compatible stores reject
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
        if (properties.endpoint() != null) {
            client.endpointOverride(properties.endpoint());
        }

        return client.build();
    }

}
