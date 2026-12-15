package dev.leeeunseok.playerdata;

import java.util.Optional;
import java.util.UUID;

/** 모든 메서드가 블로킹이다. {@link StorageQueue} 스레드에서만 부른다. */
public interface ProfileStorage extends AutoCloseable {
    void init() throws Exception;

    Optional<ProfileSnapshot> load(UUID uuid) throws Exception;

    void save(ProfileSnapshot snapshot) throws Exception;

    @Override
    void close();
}
