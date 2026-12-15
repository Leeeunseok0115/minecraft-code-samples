package dev.leeeunseok.particlebudget;

import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.Map;

/**
 * 파티클 패킷을 보낼지 정하는 규칙. 서버 없이 테스트할 수 있게 ProtocolLib 과 떼어 두었다.
 *
 * 가까운 파티클은 예산 안에서 다 보내고, 먼 것은 비율만큼 솎는다.
 * 예산의 nearReserve 몫은 가까운 것만 쓸 수 있어서 멀리 있는 전투가 내 화면의 스킬을 밀어내지 못한다.
 */
final class BudgetRules {
    static final class Limit {
        final int perWindow;
        final double midKeep, farKeep;

        Limit(int perWindow, double midKeep, double farKeep) {
            this.perWindow = Math.max(1, perWindow);
            this.midKeep = clamp01(midKeep);
            this.farKeep = clamp01(farKeep);
        }
    }

    private final boolean enabled;
    private final double nearSq, farSq, nearReserve;
    private final Map<Level, Limit> limits;

    BudgetRules(boolean enabled, double near, double far, double nearReserve, Map<Level, Limit> limits) {
        if (limits.size() != Level.values().length) throw new IllegalArgumentException("단계가 빠졌습니다: " + limits.keySet());
        this.enabled = enabled;
        this.nearSq = near * near;
        this.farSq = Math.max(near, far) * Math.max(near, far);
        this.nearReserve = clamp01(nearReserve);
        this.limits = new EnumMap<>(limits);
    }

    static BudgetRules load(ConfigurationSection c) {
        Map<Level, Limit> limits = new EnumMap<>(Level.class);
        for (Level l : Level.values()) {
            limits.put(l, new Limit(c.getInt("per-tick." + l.key(), 250),
                    c.getDouble("mid-keep." + l.key(), 0.5), c.getDouble("far-keep." + l.key(), 0.2)));
        }
        return new BudgetRules(c.getBoolean("enabled", true), c.getDouble("near-radius", 10),
                c.getDouble("far-radius", 24), c.getDouble("near-reserve", 0.4), limits);
    }

    boolean enabled() {
        return enabled;
    }

    /**
     * @param window 예산이 다시 차는 시간 칸 번호
     * @param count  패킷에 든 파티클 수 (1개짜리를 0 으로 보내기도 한다)
     */
    boolean allow(Viewer v, int window, double x, double y, double z, int count) {
        if (!enabled) return true;
        int n = Math.max(1, count);
        Limit limit = limits.get(v.level);
        double d = v.distanceSquared(x, y, z);
        boolean near = d <= nearSq;
        synchronized (v) {
            if (v.window != window) {
                v.window = window;
                v.used = 0;
            }
            int cap = near ? limit.perWindow : (int) (limit.perWindow * (1 - nearReserve));
            // used + n 이 아니라 used 로 비교한다. 예산보다 큰 폭발 하나가 통째로 사라지지 않게.
            if ((!near && !keep(v, limit, d <= farSq)) || v.used >= cap) {
                v.dropped += n;
                return false;
            }
            v.used += n;
            v.passed += n;
            return true;
        }
    }

    /** 비율을 쌓다가 1 이 넘을 때만 보낸다. 무작위로 버리는 것보다 이펙트 모양이 고르게 남는다. */
    private static boolean keep(Viewer v, Limit limit, boolean mid) {
        double carry = mid ? v.midCarry + limit.midKeep : v.farCarry + limit.farKeep;
        boolean keep = carry >= 1;
        if (keep) carry -= 1;
        if (mid) v.midCarry = carry;
        else v.farCarry = carry;
        return keep;
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
