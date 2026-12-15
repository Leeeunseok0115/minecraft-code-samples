package dev.leeeunseok.hudsync.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 화면 아래 가운데의 체력 바와 경험치 줄. 렌더 스레드에서만 만진다. */
public final class VitalsHud {
    private static final int WIDTH = 182, HP_HEIGHT = 10, EXP_HEIGHT = 3, BOTTOM = 42;
    private static final int FRAME = 0xFF14100E, EMPTY = 0xFF2A211D, HP = 0xFFC8423C, TRAIL = 0xFFF2DACB, EXP = 0xFFE7B54A;

    private HudState state;
    private BarAnimation hp = new BarAnimation();
    private long lastNanos = System.nanoTime();

    public void apply(HudState next) {
        state = next;
    }

    public void reset() {
        state = null;
        hp = new BarAnimation();
    }

    /** 플러그인이 없는 서버에서는 값이 오지 않으므로 바닐라 HUD 를 그대로 둔다. */
    public boolean active() {
        return state != null;
    }

    public void draw(GuiGraphicsExtractor g) {
        long now = System.nanoTime();
        float seconds = Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        Minecraft mc = Minecraft.getInstance();
        if (state == null || mc.player == null || mc.player.isSpectator() || mc.player.isCreative()) return;

        hp.update(ratio(state.hp(), state.maxHp()), seconds);

        int x = (g.guiWidth() - WIDTH) / 2, y = g.guiHeight() - BOTTOM;
        g.fill(x - 1, y - 1, x + WIDTH + 1, y + HP_HEIGHT + EXP_HEIGHT + 2, FRAME);
        bar(g, x, y, HP_HEIGHT, 1, EMPTY);
        bar(g, x, y, HP_HEIGHT, hp.trail(), TRAIL);
        bar(g, x, y, HP_HEIGHT, hp.fill(), HP);
        bar(g, x, y + HP_HEIGHT + 1, EXP_HEIGHT, 1, EMPTY);
        bar(g, x, y + HP_HEIGHT + 1, EXP_HEIGHT, ratio(state.expPercent(), 100), EXP);

        String health = state.hp() + " / " + state.maxHp();
        g.text(mc.font, health, x + (WIDTH - mc.font.width(health)) / 2, y + 1, 0xFFFFFFFF, true);
        String level = "Lv." + state.level();
        g.text(mc.font, level, x - mc.font.width(level) - 5, y + 1, 0xFFFFFFFF, true);
    }

    private static void bar(GuiGraphicsExtractor g, int x, int y, int height, float ratio, int color) {
        g.fill(x, y, x + Math.round(WIDTH * ratio), y + height, color);
    }

    private static float ratio(int value, int max) {
        return max <= 0 ? 0 : Math.clamp(value / (float) max, 0f, 1f);
    }
}
