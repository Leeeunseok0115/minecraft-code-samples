package dev.leeeunseok.playerdata;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 플레이어 한 명의 성장 데이터. 값은 메인 스레드에서만 바꾸고, 저장 스레드에는 {@link #snapshot()} 만 넘긴다. */
public final class PlayerProfile {
    public enum AllocationResult { OK, INVALID_AMOUNT, NOT_ENOUGH_POINTS, MAX_REACHED }

    private final UUID uuid;
    private final Map<String, Integer> stats;
    private int level;
    private long exp;
    private int unspentPoints;
    private volatile boolean dirty; // 저장에 실패하면 저장 스레드가 다시 켠다

    private PlayerProfile(UUID uuid, int level, long exp, int unspentPoints, Map<String, Integer> stats) {
        this.uuid = uuid;
        this.level = Math.max(1, level);
        this.exp = Math.max(0, exp);
        this.unspentPoints = Math.max(0, unspentPoints);
        this.stats = new HashMap<>(stats);
    }

    public static PlayerProfile create(UUID uuid, int startingPoints) {
        return new PlayerProfile(uuid, 1, 0, startingPoints, Map.of());
    }

    public static PlayerProfile fromSnapshot(ProfileSnapshot s) {
        return new PlayerProfile(s.uuid(), s.level(), s.exp(), s.unspentPoints(), s.stats());
    }

    public ProfileSnapshot snapshot() {
        return new ProfileSnapshot(uuid, level, exp, unspentPoints, stats);
    }

    /** @param max 한 스탯에 찍을 수 있는 최대 포인트, 0 이면 제한 없음 */
    public AllocationResult allocate(String stat, int amount, int max) {
        if (amount < 1) return AllocationResult.INVALID_AMOUNT;
        int current = points(stat);
        if (max > 0 && (long) current + amount > max) return AllocationResult.MAX_REACHED;
        if (unspentPoints < amount) return AllocationResult.NOT_ENOUGH_POINTS;
        unspentPoints -= amount;
        stats.put(stat, current + amount);
        dirty = true;
        return AllocationResult.OK;
    }

    /** @return 돌려받은 포인트 */
    public int resetStats() {
        int refund = stats.values().stream().mapToInt(Integer::intValue).sum();
        if (refund == 0) return 0;
        stats.clear();
        unspentPoints += refund;
        dirty = true;
        return refund;
    }

    /** @return 오른 레벨 수 */
    public int addExp(long amount, LevelCurve curve) {
        if (amount <= 0 || curve.isMax(level)) return 0;
        exp = exp > Long.MAX_VALUE - amount ? Long.MAX_VALUE : exp + amount;
        int before = level;
        while (!curve.isMax(level) && exp >= curve.expToNext(level)) {
            exp -= curve.expToNext(level);
            level++;
        }
        if (curve.isMax(level)) exp = 0;
        unspentPoints += (level - before) * curve.pointsPerLevel();
        dirty = true;
        return level - before;
    }

    public int points(String stat) {
        return stats.getOrDefault(stat, 0);
    }

    public Map<String, Integer> stats() {
        return Collections.unmodifiableMap(stats);
    }

    public UUID uuid() {
        return uuid;
    }

    public int level() {
        return level;
    }

    public long exp() {
        return exp;
    }

    public int unspentPoints() {
        return unspentPoints;
    }

    boolean isDirty() {
        return dirty;
    }

    void markClean() {
        dirty = false;
    }

    void markDirty() {
        dirty = true;
    }
}
