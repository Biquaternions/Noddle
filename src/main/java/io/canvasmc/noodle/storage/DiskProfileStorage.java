package io.canvasmc.noodle.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

/**
 * Blobs as files under one directory, spread over subdirectories by id.
 */
@NullMarked
@RequiredArgsConstructor
public class DiskProfileStorage implements ProfileStorage {

    private static final String TEMPORARY_SUFFIX = ".tmp";

    private final Path directory;

    @Override
    public StorageType type() {
        return StorageType.DISK;
    }

    @Override
    public void initialize() throws IllegalStateException {
        try {
            Files.createDirectories(this.directory);
        } catch (final IOException exception) {
            throw new IllegalStateException("Cannot create the profile storage directory " + this.directory, exception);
        }
        // Files.isWritable only looks at permission bits, a read-only mount or a full disk slips through it
        try {
            Files.delete(Files.createTempFile(this.directory, ".probe-", TEMPORARY_SUFFIX));
        } catch (final IOException exception) {
            throw new IllegalStateException("The profile storage directory " + this.directory + " is not writable",
                    exception);
        }
    }

    @Override
    public void put(final long id, final byte[] content) {
        final Path target = this.file(id);
        final Path temporary;
        try {
            final Path parent = Files.createDirectories(target.getParent());
            temporary = Files.createTempFile(parent, "." + target.getFileName() + ".", TEMPORARY_SUFFIX);
        } catch (final IOException exception) {
            throw new UncheckedIOException("Cannot write the blob of profile " + id, exception);
        }
        try {
            write(temporary, content);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (final IOException exception) {
            throw new UncheckedIOException("Cannot write the blob of profile " + id, exception);
        } finally {
            // a no-op after the move
            deleteQuietly(temporary);
        }
    }

    @Override
    public Resource get(final long id) throws MissingBlobException {
        final Path file = this.file(id);
        // checked here so a missing blob is reported by get and not by the first read
        if (!Files.isRegularFile(file)) {
            throw new MissingBlobException(id);
        }
        return new FileSystemResource(file);
    }

    @Override
    public void delete(final long id) {
        try {
            Files.deleteIfExists(this.file(id));
        } catch (final IOException exception) {
            throw new UncheckedIOException("Cannot delete the blob of profile " + id, exception);
        }
    }

    // <directory>/<low byte of the id as 2 hex digits>/<id>
    private Path file(final long id) {
        return this.directory.resolve(HexFormat.of().toHexDigits((byte) (id & 0xff))).resolve(Long.toString(id));
    }

    private static void write(final Path file, final byte[] content) throws IOException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            final ByteBuffer buffer = ByteBuffer.wrap(content);
            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }
            // without it a crash right after the move can leave an empty file in place of the old blob
            channel.force(false);
        }
    }

    private static void deleteQuietly(final Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (final IOException _) {
            // the failure that got here is the one worth reporting
        }
    }

}
