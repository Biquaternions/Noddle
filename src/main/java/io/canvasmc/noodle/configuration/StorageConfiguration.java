package io.canvasmc.noodle.configuration;

import io.canvasmc.noodle.configuration.properties.StorageProperties;
import io.canvasmc.noodle.storage.DiskProfileStorage;
import io.canvasmc.noodle.storage.ProfileStorage;
import io.canvasmc.noodle.storage.S3ProfileStorage;
import java.net.URI;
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
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

@Configuration
@NullMarked
public class StorageConfiguration {

    private static final Duration CONNECTION_TIMEOUT = Duration.ofSeconds(10);

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "noodle.storage.type", havingValue = "s3")
    public S3Client s3Client(final StorageProperties properties) {
        return createS3Client(properties.s3());
    }

    @Bean
    public ProfileStorage profileStorage(final StorageProperties properties, final ObjectProvider<S3Client> s3Client) {
        final ProfileStorage storage = switch (properties.type()) {
            case DISK -> new DiskProfileStorage(properties.disk().path());
            case S3 -> new S3ProfileStorage(s3Client.getObject(), properties.s3().bucket());
        };
        storage.initialize();
        return storage;
    }

    public static S3Client createS3Client(final StorageProperties.S3 properties) {
        final S3ClientBuilder client = S3Client.builder()
                .httpClientBuilder(UrlConnectionHttpClient.builder().connectionTimeout(CONNECTION_TIMEOUT))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())
                ))
                .region(Region.of(properties.region()))
                .forcePathStyle(properties.pathStyle())
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
        final URI endpoint = properties.endpoint();
        if (endpoint != null) {
            client.endpointOverride(endpoint);
        }
        return client.build();
    }

}
