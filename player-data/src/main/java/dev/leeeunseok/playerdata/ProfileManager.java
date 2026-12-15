package dev.leeeunseok.playerdata;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 접속 전 {@link #prepare} → 입장 {@link #activate} → 퇴장 {@link #unload}.
 * 로드가 끝난 프로필만 밖으로 나가므로, 로드에 실패한 사람의 데이터를 빈 값으로 덮어쓸 일이 없다.
 */
public final class ProfileManager {
    private static final int SAVE_ATTEMPTS = 3;
    private static final long LOAD_TIMEOUT_SECONDS = 10;

    private record Pending(PlayerProfile profile, long preparedAt) {}

    private final ProfileStorage storage;
    private final StorageQueue queue;
    private final Logger logger;
    private final IntSupplier startingPoints;
    private final Map<UUID, PlayerProfile> online = new ConcurrentHashMap<>();
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public ProfileManager(ProfileStorage storage, StorageQueue queue, Logger logger, IntSupplier startingPoints) {
        this.storage = storage;
        this.queue = queue;
        this.logger = logger;
        this.startingPoints = startingPoints;
    }

    /** 비동기 pre-login 스레드에서 부른다. 예외가 나면 들여보내면 안 된다. */
    public void prepare(UUID uuid) throws Exception {
        // 같은 계정이 겹쳐 들어오면 옛 세션이 아직 저장 전이라 DB 값이 낡았다. 메모리의 것을 이어 쓴다.
        PlayerProfile profile = online.get(uuid);
        if (profile == null) {
            profile = queue.submit(() -> storage.load(uuid))
                    .get(LOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .map(PlayerProfile::fromSnapshot)
                    .orElseGet(() -> PlayerProfile.create(uuid, startingPoints.getAsInt()));
        }
        pending.put(uuid, new Pending(profile, System.currentTimeMillis()));
    }

    /** @return 준비된 프로필이 없으면 null */
    public PlayerProfile activate(UUID uuid) {
        Pending p = pending.remove(uuid);
        if (p == null) return null;
        online.put(uuid, p.profile());
        return p.profile();
    }

    public PlayerProfile get(UUID uuid) {
        return online.get(uuid);
    }

    public void unload(UUID uuid) {
        PlayerProfile profile = online.remove(uuid);
        if (profile != null && profile.isDirty()) saveAsync(profile);
    }

    public void saveDirtyAsync() {
        for (PlayerProfile profile : online.values()) {
            if (profile.isDirty()) saveAsync(profile);
        }
    }

    /** 서버가 꺼질 때. 앞서 넣은 저장까지 모두 기다린다. */
    public void saveAllAndWait() {
        saveDirtyAsync();
        try {
            queue.submit(() -> null).get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            logger.log(Level.SEVERE, "플레이어 데이터 저장을 기다리다 실패", e);
        }
    }

    /** 로드까지 했지만 다른 플러그인이 접속을 막아 들어오지 않은 프로필을 버린다. */
    public void purgeStalePending(long maxAgeMillis) {
        long cutoff = System.currentTimeMillis() - maxAgeMillis;
        pending.values().removeIf(p -> p.preparedAt() < cutoff);
    }

    private void saveAsync(PlayerProfile profile) {
        ProfileSnapshot snapshot = profile.snapshot();
        profile.markClean();
        queue.submit(() -> {
            Exception last = null;
            for (int i = 0; i < SAVE_ATTEMPTS; i++) {
                try {
                    storage.save(snapshot);
                    return null;
                } catch (Exception e) {
                    last = e;
                }
            }
            // 접속 중이면 다음 자동 저장이 다시 시도한다. 이미 나간 사람은 로그의 값으로 복구한다.
            profile.markDirty();
            logger.log(Level.SEVERE, "저장 실패: " + snapshot, last);
            return null;
        });
    }
}
