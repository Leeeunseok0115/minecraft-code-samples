package dev.leeeunseok.playerdata;

import java.util.Map;
import java.util.UUID;

/** 저장 스레드로 넘기는 불변 복사본. */
public record ProfileSnapshot(UUID uuid, int level, long exp, int unspentPoints, Map<String, Integer> stats) {
    public ProfileSnapshot {
        stats = Map.copyOf(stats);
    }
}
