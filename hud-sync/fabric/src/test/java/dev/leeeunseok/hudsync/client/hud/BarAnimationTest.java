package dev.leeeunseok.hudsync.client.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BarAnimationTest {
    private static BarAnimation afterHit(int fps, float seconds) {
        BarAnimation bar = new BarAnimation();
        bar.update(1f, 0);
        for (int i = 0; i < Math.round(fps * seconds); i++) bar.update(0.5f, 1f / fps);
        return bar;
    }

    @Test
    void trailWaitsThenFollows() {
        BarAnimation early = afterHit(60, 0.3f);
        assertEquals(0.5f, early.fill(), 0.01f);
        assertEquals(1f, early.trail());
        assertEquals(0.5f, afterHit(60, 3f).trail(), 0.01f);
    }

    @Test
    void sameSpeedAtAnyFrameRate() {
        assertEquals(afterHit(30, 0.1f).fill(), afterHit(240, 0.1f).fill(), 0.005f);
    }
}
