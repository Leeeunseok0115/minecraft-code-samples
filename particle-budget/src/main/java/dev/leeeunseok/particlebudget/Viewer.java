package dev.leeeunseok.particlebudget;

/** 파티클을 받는 플레이어 한 명의 상태. 위치는 메인 스레드가 쓰고 패킷 스레드가 읽는다. */
final class Viewer {
    private static final class Pos {
        final double x, y, z;

        Pos(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private volatile Pos pos;
    volatile Level level = Level.ALL;

    // 아래는 BudgetRules.allow 가 이 객체를 잠그고 쓴다
    int window = Integer.MIN_VALUE;
    int used;
    double midCarry, farCarry;
    long passed, dropped;

    void moveTo(double x, double y, double z) {
        pos = new Pos(x, y, z);
    }

    /** 아직 위치를 모르면 0 (바로 옆으로 친다). */
    double distanceSquared(double x, double y, double z) {
        Pos p = pos;
        if (p == null) return 0;
        double dx = x - p.x, dy = y - p.y, dz = z - p.z;
        return dx * dx + dy * dy + dz * dz;
    }

    /** 쌓인 [보냄, 버림] 을 꺼내고 0 으로 되돌린다. */
    synchronized long[] drain() {
        long[] r = {passed, dropped};
        passed = dropped = 0;
        return r;
    }
}
