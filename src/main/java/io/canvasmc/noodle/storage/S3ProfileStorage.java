package io.canvasmc.noodle.storage;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import software.amazon.awssdk.core.async.AsyncRequestBody;
import software.amazon.awssdk.core.async.AsyncResponseTransformer;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Blobs as objects of one S3 bucket, under {@code profiles/<id>}. The client is owned by whoever created it.
 */
@NullMarked
public final class S3ProfileStorage implements ProfileStorage {

    public static final String NAME = "s3";
    static final String KEY_PREFIX = "profiles/";

    private static final Logger LOGGER = LoggerFactory.getLogger(S3ProfileStorage.class);
    private static final String CONTENT_TYPE = "application/octet-stream";

    private final S3AsyncClient client;
    private final String bucket;

    public S3ProfileStorage(final S3AsyncClient client, final String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    @Override
    public String name() {
        return NAME;
    }

    /**
     * Checks the bucket is there. Noodle never creates it: its credentials are only expected to read, write and
     * delete objects. Credentials that aren't allowed to look at the bucket itself can't be checked, a wrong bucket
     * name then only shows on the first upload.
     *
     * @return fails, naming the bucket, when it doesn't exist or the store can't be reached
     */
    @Override
    public Mono<Void> initialize() {
        return Mono.fromFuture(() -> this.client.headBucket((request) -> request.bucket(this.bucket)))
                .then()
                .onErrorResume(S3ProfileStorage::isForbidden, (_) -> {
                    LOGGER.warn("Not allowed to check the S3 bucket '{}', assuming it exists", this.bucket);
                    return Mono.empty();
                })
                .onErrorMap((exception) -> new IllegalStateException(isMissingBucket(exception)
                        ? "The S3 bucket '" + this.bucket + "' doesn't exist, create it before starting Noodle"
                        : "The S3 bucket '" + this.bucket + "' can't be checked", unwrap(exception)));
    }

    @Override
    public Mono<Void> put(final long id, final Flux<DataBuffer> content, final long length) {
        return Mono.defer(() -> {
            // content may only be subscribed once: either sent, or drained when the request never gets to it
            final AtomicBoolean consumed = new AtomicBoolean();
            final Flux<ByteBuffer> body = Flux.defer(() -> consumed.compareAndSet(false, true)
                            ? content
                            : Flux.error(new IllegalStateException("The content of a blob can only be read once")))
                    .map(S3ProfileStorage::copy)
                    .doOnDiscard(DataBuffer.class, DataBufferUtils::release)
                    .transform((bytes) -> withholdLast(bytes, length));
            return Mono.fromFuture(() -> this.client.putObject(
                    (request) -> request.bucket(this.bucket)
                            .key(key(id))
                            .contentLength(length)
                            .contentType(CONTENT_TYPE),
                    AsyncRequestBody.fromPublisher(body)
            )).doFinally((signal) -> {
                if (signal != SignalType.ON_COMPLETE && consumed.compareAndSet(false, true)) {
                    content.subscribe(DataBufferUtils::release, (_) -> {
                    });
                }
            }).then();
        });
    }

    @Override
    public Flux<DataBuffer> get(final long id) {
        return Mono.fromFuture(() -> this.client.getObject(
                        (request) -> request.bucket(this.bucket).key(key(id)),
                        AsyncResponseTransformer.toPublisher()
                ))
                .onErrorMap((exception) -> unwrap(exception) instanceof NoSuchKeyException,
                        (_) -> new MissingBlobException(id))
                .flatMapMany((response) -> Flux.from(response).map(DefaultDataBufferFactory.sharedInstance::wrap));
    }

    @Override
    public Mono<Void> delete(final long id) {
        return Mono.fromFuture(() -> this.client.deleteObject((request) -> request.bucket(this.bucket).key(key(id))))
                .then();
    }

    static String key(final long id) {
        return KEY_PREFIX + id;
    }

    /**
     * Copies the bytes out, the SDK may still hold the buffer after the data buffer would have been released.
     */
    private static ByteBuffer copy(final DataBuffer buffer) {
        try {
            final byte[] bytes = new byte[buffer.readableByteCount()];
            buffer.read(bytes);
            return ByteBuffer.wrap(bytes);
        } finally {
            DataBufferUtils.release(buffer);
        }
    }

    /**
     * Holds the last buffer back until the content completes with exactly {@code length} bytes. The SDK finishes the
     * request once it has sent content-length bytes, so an error or surplus bytes after that would go unnoticed and
     * the object would be stored anyway.
     */
    private static Flux<ByteBuffer> withholdLast(final Flux<ByteBuffer> bytes, final long length) {
        final AtomicReference<@Nullable ByteBuffer> held = new AtomicReference<>();
        final AtomicLong received = new AtomicLong();
        return bytes.<ByteBuffer>handle((buffer, sink) -> {
            received.addAndGet(buffer.remaining());
            final ByteBuffer previous = held.getAndSet(buffer);
            if (previous != null) {
                sink.next(previous);
            }
        }).concatWith(Mono.defer(() -> {
            if (received.get() != length) {
                return Mono.error(new IllegalStateException("Expected " + length + " bytes but got " + received.get()));
            }
            return Mono.justOrEmpty(held.getAndSet(null));
        }));
    }

    private static boolean isMissingBucket(final Throwable throwable) {
        final Throwable cause = unwrap(throwable);
        return cause instanceof NoSuchBucketException
                || cause instanceof S3Exception exception && exception.statusCode() == 404;
    }

    private static boolean isForbidden(final Throwable throwable) {
        return unwrap(throwable) instanceof S3Exception exception && exception.statusCode() == 403;
    }

    private static Throwable unwrap(final Throwable throwable) {
        Throwable current = throwable;
        while (current instanceof CompletionException && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

}
