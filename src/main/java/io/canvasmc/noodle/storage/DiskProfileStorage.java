package io.canvasmc.noodle.storage;

import java.io.IOException;
import java.nio.channels.AsynchronousFileChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.NullMarked;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Schedulers;

/**
 * Blobs as files under one directory.
 *
 * <p>The files are spread over 256 subdirectories by the low byte of the id ({@code <root>/<2 hex digits>/<id>}), so no
 * single directory grows without bound. A blob is written to a temporary file next to its final place and moved over
 * atomically, so a reader never sees half a blob.</p>
 */
@NullMarked
public final class DiskProfileStorage implements ProfileStorage {

    public static final String NAME = "disk";

    private static final int READ_BUFFER_SIZE = 64 * 1024;
    private static final String TEMPORARY_SUFFIX = ".tmp";

    private final Path root;

    public DiskProfileStorage(final Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    @Override
    public String name() {
        return NAME;
    }

    /**
     * Creates the root directory and checks it can be written to.
     */
    @Override
    public Mono<Void> initialize() {
        return Mono.<Void>fromRunnable(() -> {
            try {
                Files.createDirectories(this.root);
            } catch (final IOException exception) {
                throw new IllegalStateException("Cannot create the profile storage directory " + this.root, exception);
            }
            if (!Files.isDirectory(this.root)) {
                throw new IllegalStateException("The profile storage path " + this.root + " is not a directory");
            }
            // Files.isWritable only looks at permission bits, a read-only mount or a full disk slips through it
            try {
                Files.delete(Files.createTempFile(this.root, ".probe-", TEMPORARY_SUFFIX));
            } catch (final IOException exception) {
                throw new IllegalStateException("The profile storage directory " + this.root + " is not writable",
                        exception);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Void> put(final long id, final Flux<DataBuffer> content, final long length) {
        final Path target = this.file(id);
        return Mono.defer(() -> {
            // content may only be subscribed once: either written, or drained when the write never gets to it
            final AtomicBoolean consumed = new AtomicBoolean();
            final Flux<DataBuffer> source = Flux.defer(() -> consumed.compareAndSet(false, true)
                    ? content
                    : Flux.error(new IllegalStateException("The content of a blob can only be read once")));
            return Mono.usingWhen(
                    this.createTemporaryFile(target),
                    (temporary) -> this.write(temporary, source, length).then(this.move(temporary, target)),
                    this::deleteIfExists,
                    (temporary, _) -> this.deleteIfExists(temporary),
                    this::deleteIfExists
            ).doFinally((signal) -> {
                if (signal != SignalType.ON_COMPLETE && consumed.compareAndSet(false, true)) {
                    release(content);
                }
            });
        });
    }

    @Override
    public Flux<DataBuffer> get(final long id) {
        final Path file = this.file(id);
        return DataBufferUtils.read(file, DefaultDataBufferFactory.sharedInstance, READ_BUFFER_SIZE)
                .onErrorMap(NoSuchFileException.class, (_) -> new MissingBlobException(id))
                // opening the file blocks, the reads themselves complete on the channel's own threads
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Void> delete(final long id) {
        final Path file = this.file(id);
        return Mono.fromCallable(() -> Files.deleteIfExists(file))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    /**
     * @return the file a blob is stored in
     */
    Path file(final long id) {
        return this.root.resolve(HexFormat.of().toHexDigits((byte) (id & 0xff))).resolve(Long.toString(id));
    }

    private Mono<Path> createTemporaryFile(final Path target) {
        return Mono.fromCallable(() -> {
            final Path directory = Files.createDirectories(target.getParent());
            return Files.createTempFile(directory, "." + target.getFileName() + ".", TEMPORARY_SUFFIX);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    private Mono<Void> write(final Path temporary, final Flux<DataBuffer> content, final long length) {
        final AtomicLong received = new AtomicLong();
        final Flux<DataBuffer> counted = content.doOnNext((buffer) -> received.addAndGet(buffer.readableByteCount()));
        return Mono.usingWhen(
                Mono.fromCallable(() -> AsynchronousFileChannel.open(temporary, StandardOpenOption.WRITE,
                        StandardOpenOption.TRUNCATE_EXISTING)).subscribeOn(Schedulers.boundedElastic()),
                (channel) -> DataBufferUtils.write(counted, channel)
                        .doOnNext(DataBufferUtils::release)
                        // buffers whose write finishes after a cancellation reach the sink only to be discarded
                        .doOnDiscard(DataBuffer.class, DataBufferUtils::release)
                        .then(Mono.defer(() -> {
                            if (received.get() != length) {
                                return Mono.error(new IllegalStateException("Expected " + length
                                        + " bytes for " + temporary.getFileName() + " but got " + received.get()));
                            }
                            return Mono.fromRunnable(() -> force(channel)).subscribeOn(Schedulers.boundedElastic());
                        })),
                this::close
        ).then();
    }

    private Mono<Void> move(final Path temporary, final Path target) {
        return Mono.fromCallable(() -> Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    private Mono<Void> deleteIfExists(final Path file) {
        return Mono.fromCallable(() -> Files.deleteIfExists(file))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    private Mono<Void> close(final AsynchronousFileChannel channel) {
        return Mono.fromCallable(() -> {
            channel.close();
            return channel;
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    private static void force(final AsynchronousFileChannel channel) {
        try {
            // without it a crash right after the move can leave an empty file in place of the old blob
            channel.force(false);
        } catch (final IOException exception) {
            throw new IllegalStateException("Cannot flush a blob to disk", exception);
        }
    }

    private static void release(final Flux<DataBuffer> content) {
        content.subscribe(DataBufferUtils::release, (_) -> {
        });
    }

}
