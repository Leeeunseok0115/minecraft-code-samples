package dev.leeeunseok.actionbarhud;

import java.util.List;

/**
 * 그림을 화면 가운데에서 잰 x 위치에 놓는다. 마지막에 커서를 처음 자리로 돌려 전체 폭을 0 으로 만들기 때문에,
 * 숫자 자릿수가 바뀌어도 액션바의 가운데 정렬에 밀리지 않는다.
 */
final class HudLine {
    private final HudFont font;
    private final StringBuilder text = new StringBuilder();
    private int cursor;

    HudLine(HudFont font) {
        this.font = font;
    }

    static String render(HudFont font, double health, double maxHealth, int food) {
        HudLine line = new HudLine(font);
        line.bar(-91, font.health, health, maxHealth);
        line.bar(10, font.food, food, 20);
        return line.finish();
    }

    private void bar(int x, List<HudFont.Glyph> steps, double value, double max) {
        put(x, font.frame);
        int filled = filled(value, max);
        if (filled > 0) put(x + 1, steps.get(filled - 1));
        number(x + HudFont.BAR_WIDTH / 2, (int) Math.ceil(value) + "/" + (int) Math.ceil(max));
    }

    /** 조금이라도 남아 있으면 1px 은 보인다. */
    static int filled(double value, double max) {
        if (!(value > 0) || !(max > 0)) return 0;
        return (int) Math.clamp(Math.round(value / max * HudFont.FILL_WIDTH), 1, HudFont.FILL_WIDTH);
    }

    private void put(int x, HudFont.Glyph glyph) {
        text.append(font.space(x - cursor)).append(glyph.ch());
        cursor = x + glyph.advance();
    }

    private void number(int center, String value) {
        int width = value.length() * HudFont.DIGIT_ADVANCE;
        int start = center - width / 2;
        text.append(font.space(start - cursor));
        for (char c : value.toCharArray()) text.append(font.digit(c));
        cursor = start + width;
    }

    private String finish() {
        return text.append(font.space(-cursor)).toString();
    }
}
