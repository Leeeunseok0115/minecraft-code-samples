package dev.leeeunseok.particlebudget;

import java.util.Locale;

/** 플레이어가 고르는 파티클 양. 설정 키는 소문자 이름을 쓴다. */
public enum Level {
    ALL, REDUCED, MINIMAL;

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** @return 없는 이름이면 null */
    static Level parse(String s) {
        for (Level l : values()) {
            if (l.key().equalsIgnoreCase(s)) return l;
        }
        return null;
    }
}
