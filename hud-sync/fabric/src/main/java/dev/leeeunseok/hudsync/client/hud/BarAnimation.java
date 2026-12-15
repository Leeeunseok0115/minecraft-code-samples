package dev.leeeunseok.hudsync.client.hud;

/**
 * 체력이 깎이면 채움은 빠르게 줄고, 잔상은 잠깐 멈췄다가 따라 내려온다.
 * 움직이는 양을 경과 시간으로 계산해서 FPS 가 달라도 속도가 같다.
 */
final class BarAnimation {
    private static final float HOLD_SECONDS = 0.38f;
    private static final float FALL_RATE = 18f, RISE_RATE = 6f, TRAIL_RATE = 3.5f;

    private float fill = -1, trail, target;
    private float hold;

    void update(float newTarget, float seconds) {
        if (fill < 0) {
            fill = trail = target = newTarget;
            return;
        }
        hold = newTarget < target ? HOLD_SECONDS : Math.max(0, hold - seconds);
        target = newTarget;
        fill = approach(fill, target, target < fill ? FALL_RATE : RISE_RATE, seconds);
        if (hold == 0) trail = approach(trail, fill, TRAIL_RATE, seconds);
        trail = Math.max(trail, fill);
    }

    float fill() {
        return fill;
    }

    float trail() {
        return trail;
    }

    private static float approach(float from, float to, float rate, float seconds) {
        float next = from + (to - from) * (1 - (float) Math.exp(-rate * seconds));
        return Math.abs(to - next) < 0.001f ? to : next;
    }
}
