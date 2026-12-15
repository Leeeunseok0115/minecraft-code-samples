package dev.leeeunseok.playerdata;

/** 다음 레벨까지 필요한 경험치: base * level^exponent */
public record LevelCurve(int maxLevel, double base, double exponent, int pointsPerLevel) {
    public LevelCurve {
        if (maxLevel < 1 || !(base > 0) || !(exponent >= 0) || pointsPerLevel < 0) {
            throw new IllegalArgumentException("잘못된 레벨 곡선 설정");
        }
    }

    public long expToNext(int level) {
        return Math.max(1L, Math.round(base * Math.pow(Math.max(1, level), exponent)));
    }

    public boolean isMax(int level) {
        return level >= maxLevel;
    }
}
