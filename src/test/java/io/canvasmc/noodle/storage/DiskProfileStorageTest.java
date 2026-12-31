package io.canvasmc.noodle.storage;

import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class DiskProfileStorageTest extends ProfileStorageContract {

    @TempDir
    private Path directory;
    private DiskProfileStorage storage;

    @BeforeEach
    void create() {
        // not there yet, initialize has to create it
        this.storage = new DiskProfileStorage(this.directory.resolve("nested/profiles"));
        this.storage.initialize();
    }

    @Override
    ProfileStorage storage() {
        return this.storage;
    }

}
