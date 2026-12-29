package io.canvasmc.noodle.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import reactor.core.publisher.Flux;

class DiskProfileStorageTest extends ProfileStorageContract {

    @TempDir
    private Path directory;

    private DiskProfileStorage storage;

    @BeforeEach
    void create() {
        // not there yet, initialize has to create it
        this.storage = new DiskProfileStorage(this.directory.resolve("nested/profiles"));
        this.storage.initialize().block(Duration.ofSeconds(30));
    }

    @Override
    ProfileStorage storage() {
        return this.storage;
    }

    @Test
    void aBrokenWriteLeavesNoFileBehind() throws IOException {
        final DataBuffer some = DefaultDataBufferFactory.sharedInstance.wrap(new byte[5000]);
        final Flux<DataBuffer> breaking = Flux.just(some).concatWith(Flux.error(new IllegalStateException("connection lost")));

        this.storage.put(21L, breaking, 10_000L).onErrorComplete().block(Duration.ofSeconds(30));

        try (final Stream<Path> files = Files.walk(this.directory)) {
            final List<Path> left = files.filter(Files::isRegularFile).toList();
            assertThat(left).isEmpty();
        }
    }

}
