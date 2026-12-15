package dev.leeeunseok.playerdata;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class ProfileManagerTest {
    private static final LevelCurve CURVE = new LevelCurve(10, 100, 1, 3);

    /** 저장이 느리거나 실패하는 DB 흉내. */
    private static final class FakeStorage implements ProfileStorage {
        final Map<UUID, ProfileSnapshot> rows = new ConcurrentHashMap<>();
        volatile long saveMillis;
        volatile boolean broken;

        @Override
        public void init() {}

        @Override
        public Optional<ProfileSnapshot> load(UUID uuid) {
            if (broken) throw new IllegalStateException("db down");
            return Optional.ofNullable(rows.get(uuid));
        }

        @Override
        public void save(ProfileSnapshot s) throws Exception {
            if (broken) throw new IllegalStateException("db down");
            Thread.sleep(saveMillis);
            rows.put(s.uuid(), s);
        }

        @Override
        public void close() {}
    }

    private final UUID id = UUID.randomUUID();
    private final FakeStorage storage = new FakeStorage();
    private final StorageQueue queue = new StorageQueue();
    private final ProfileManager manager = new ProfileManager(storage, queue, quietLogger(), () -> 5);

    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setLevel(Level.OFF);
        return logger;
    }

    @AfterEach
    void stop() {
        queue.shutdown(5);
    }

    private PlayerProfile join() throws Exception {
        manager.prepare(id);
        return manager.activate(id);
    }

    @Test
    void newPlayerGetsStartingPoints() throws Exception {
        assertEquals(5, join().unspentPoints());
    }

    @Test
    void quickRejoinSeesTheQuitSave() throws Exception {
        join().addExp(150, CURVE);
        storage.saveMillis = 200;
        manager.unload(id);
        PlayerProfile again = join();
        assertEquals(2, again.level());
        assertEquals(50, again.exp());
    }

    @Test
    void duplicateLoginKeepsTheLiveProfile() throws Exception {
        PlayerProfile live = join();
        assertSame(live, join());
    }

    @Test
    void failedLoadLeavesNothingToActivate() {
        storage.broken = true;
        assertThrows(Exception.class, () -> manager.prepare(id));
        assertNull(manager.activate(id));
    }

    @Test
    void failedSaveIsRetriedByTheNextAutosave() throws Exception {
        join().addExp(150, CURVE);
        storage.broken = true;
        manager.saveAllAndWait();
        assertNull(storage.rows.get(id));
        storage.broken = false;
        manager.saveAllAndWait();
        assertEquals(2, storage.rows.get(id).level());
    }
}
