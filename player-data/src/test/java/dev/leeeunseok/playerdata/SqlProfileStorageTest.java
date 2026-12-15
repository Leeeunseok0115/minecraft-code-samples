package dev.leeeunseok.playerdata;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SqlProfileStorageTest {
    @TempDir
    Path dir;
    private SqlProfileStorage storage;

    @BeforeEach
    void open() throws Exception {
        storage = SqlProfileStorage.sqlite(dir.resolve("data.db"), "test_");
        storage.init();
    }

    @AfterEach
    void close() {
        storage.close();
    }

    @Test
    void unknownPlayerHasNoData() throws Exception {
        assertTrue(storage.load(UUID.randomUUID()).isEmpty());
    }

    @Test
    void saveOverwritesAndDropsResetStats() throws Exception {
        UUID id = UUID.randomUUID();
        storage.save(new ProfileSnapshot(id, 2, 10, 0, Map.of("strength", 3)));
        ProfileSnapshot after = new ProfileSnapshot(id, 3, 0, 3, Map.of());
        storage.save(after);
        assertEquals(after, storage.load(id).orElseThrow());
    }

    @Test
    void dataSurvivesReopen() throws Exception {
        ProfileSnapshot s = new ProfileSnapshot(UUID.randomUUID(), 4, 9, 1, Map.of("agility", 8));
        storage.save(s);
        storage.close();
        assertEquals(s, storage.load(s.uuid()).orElseThrow());
    }

    @Test
    void rejectsUnsafeTablePrefix() {
        assertThrows(IllegalArgumentException.class,
                () -> SqlProfileStorage.sqlite(dir.resolve("x.db"), "x; DROP TABLE y;--"));
    }
}
