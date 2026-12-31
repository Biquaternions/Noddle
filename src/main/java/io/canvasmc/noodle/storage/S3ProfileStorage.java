package io.canvasmc.noodle.storage;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Blobs as objects of a bucket, under the key {@code profiles/<id>}.
 */
@NullMarked
@RequiredArgsConstructor
public class S3ProfileStorage implements ProfileStorage {

    private static final Logger LOGGER = LoggerFactory.getLogger(S3ProfileStorage.class);
    private static final String KEY_PREFIX = "profiles/";
    private static final String CONTENT_TYPE = "application/octet-stream";

    private final S3Client client;
    private final String bucket;

    @Override
    public StorageType type() {
        return StorageType.S3;
    }

    @Override
    public void initialize() throws IllegalStateException {
        try {
            this.client.headBucket((request) -> request.bucket(this.bucket));
        } catch (final NoSuchBucketException exception) {
            throw this.missingBucket(exception);
        } catch (final S3Exception exception) {
            // HeadBucket has no body, so some stores answer a missing bucket with a bare 404
            if (exception.statusCode() == 404) {
                throw this.missingBucket(exception);
            }
            // credentials that may only read and write objects can't look at the bucket
            if (exception.statusCode() == 403) {
                LOGGER.warn("Not allowed to check the S3 bucket '{}', assuming it exists", this.bucket);
                return;
            }
            throw this.unreachableBucket(exception);
        } catch (final SdkException exception) {
            throw this.unreachableBucket(exception);
        }
    }

    @Override
    public void put(final long id, final byte[] content) {
        this.client.putObject(
                (request) -> request.bucket(this.bucket).key(key(id)).contentType(CONTENT_TYPE),
                RequestBody.fromBytes(content)
        );
    }

    @Override
    public Resource get(final long id) throws MissingBlobException {
        final ResponseInputStream<GetObjectResponse> response;
        try {
            response = this.client.getObject((request) -> request.bucket(this.bucket).key(key(id)));
        } catch (final NoSuchKeyException _) {
            throw new MissingBlobException(id);
        }
        return new InputStreamResource(response, "S3 object " + key(id));
    }

    @Override
    public void delete(final long id) {
        // S3 answers a delete of a missing object with success as well
        this.client.deleteObject((request) -> request.bucket(this.bucket).key(key(id)));
    }

    private static String key(final long id) {
        return KEY_PREFIX + id;
    }

    private IllegalStateException missingBucket(final Exception cause) {
        return new IllegalStateException(
                "The S3 bucket '" + this.bucket + "' doesn't exist, create it before starting Noodle", cause);
    }

    private IllegalStateException unreachableBucket(final Exception cause) {
        return new IllegalStateException("The S3 bucket '" + this.bucket + "' can't be reached", cause);
    }

}
