package dev.leeeunseok.actionbarhud;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * HUD 그림을 글자로 바꾼 글꼴과 그 리소스팩 파일. 글자마다 높이가 정해져 있어서 서버는 가로 위치만 맞추면 된다.
 */
final class HudFont {
    static final int BAR_WIDTH = 81;
    static final int BAR_HEIGHT = 9;
    static final int FILL_WIDTH = BAR_WIDTH - 2;
    /** 바닐라 글꼴의 숫자와 '/' 는 폭이 모두 같다 */
    static final int DIGIT_ADVANCE = 6;

    // 액션바 글자의 기준선은 화면 아래에서 65px 위에 있다
    private static final int BASELINE = 65;
    private static final int BAR_TOP = 39; // 바닐라 하트가 있던 줄
    private static final int SHEET_COLUMNS = 16;
    private static final String DIGITS = "0123456789/";

    record Glyph(char ch, int advance) {}

    final Glyph frame;
    final List<Glyph> health;
    final List<Glyph> food;

    private final Map<String, byte[]> files = new TreeMap<>();
    private final JsonArray providers = new JsonArray();
    private final Map<Integer, Character> spaces = new HashMap<>();
    private final Map<Character, Character> digits = new HashMap<>();
    private char next = '\uE000'; // 사용자 정의 영역이라 채팅 글자와 겹치지 않는다

    HudFont() {
        addSpaces();
        frame = addFrame();
        health = addFill("health", new Color(0xC8343C));
        food = addFill("food", new Color(0xC98A2B));
        addDigits();
        hideVanilla();

        JsonObject font = new JsonObject();
        font.add("providers", providers);
        files.put("assets/actionbarhud/font/hud.json", new Gson().toJson(font).getBytes(StandardCharsets.UTF_8));
        files.put("pack.mcmeta", """
                {
                  "pack": {
                    "pack_format": 32,
                    "supported_formats": [32, 999],
                    "min_format": 32,
                    "max_format": 999,
                    "description": "ActionbarHud"
                  }
                }
                """.getBytes(StandardCharsets.UTF_8));
    }

    Map<String, byte[]> files() {
        return Collections.unmodifiableMap(files);
    }

    /** 커서를 px 만큼 옮기는 글자들. 2의 거듭제곱 글자를 이어 붙인다. */
    String space(int px) {
        StringBuilder sb = new StringBuilder();
        int sign = Integer.signum(px);
        int left = Math.abs(px);
        for (int bit = 256; bit > 0; bit >>= 1) {
            for (; left >= bit; left -= bit) sb.append(spaces.get(sign * bit));
        }
        return sb.toString();
    }

    char digit(char c) {
        return digits.get(c);
    }

    private void addSpaces() {
        JsonObject advances = new JsonObject();
        for (int bit = 1; bit <= 256; bit <<= 1) {
            for (int px : new int[]{bit, -bit}) {
                spaces.put(px, next);
                advances.addProperty(String.valueOf(next++), px);
            }
        }
        JsonObject provider = new JsonObject();
        provider.addProperty("type", "space");
        provider.add("advances", advances);
        providers.add(provider);
    }

    private Glyph addFrame() {
        BufferedImage img = new BufferedImage(BAR_WIDTH, BAR_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        fill(img, 0, 0, BAR_WIDTH, BAR_HEIGHT, new Color(0x101014));
        fill(img, 1, 1, FILL_WIDTH, BAR_HEIGHT - 2, new Color(0x33343C));
        char c = next++;
        addImage("frame", img, BAR_TOP, BAR_HEIGHT, List.of(String.valueOf(c)));
        return new Glyph(c, BAR_WIDTH + 1);
    }

    /** 1px 부터 끝까지 채운 그림을 한 장에 모은다. 글자 폭은 클라이언트가 칸마다 그림을 보고 잰다. */
    private List<Glyph> addFill(String name, Color color) {
        int height = BAR_HEIGHT - 2;
        int rows = Math.ceilDiv(FILL_WIDTH, SHEET_COLUMNS);
        BufferedImage sheet = new BufferedImage(SHEET_COLUMNS * FILL_WIDTH, rows * height, BufferedImage.TYPE_INT_ARGB);
        List<Glyph> steps = new ArrayList<>();
        List<String> chars = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            StringBuilder line = new StringBuilder();
            for (int col = 0; col < SHEET_COLUMNS; col++) {
                int width = row * SHEET_COLUMNS + col + 1;
                if (width > FILL_WIDTH) {
                    line.append('\0');
                    continue;
                }
                fill(sheet, col * FILL_WIDTH, row * height, width, height, color);
                steps.add(new Glyph(next, width + 1));
                line.append(next++);
            }
            chars.add(line.toString());
        }
        addImage(name, sheet, BAR_TOP - 1, height, chars);
        return List.copyOf(steps);
    }

    /** 바닐라 글꼴 그림을 높이만 바꿔 다시 쓴다. */
    private void addDigits() {
        List<String> chars = new ArrayList<>();
        for (int row = 0; row < 16; row++) {
            StringBuilder line = new StringBuilder();
            for (int col = 0; col < 16; col++) {
                char c = (char) (row * 16 + col);
                if (DIGITS.indexOf(c) < 0) {
                    line.append('\0');
                    continue;
                }
                digits.put(c, next);
                line.append(next++);
            }
            chars.add(line.toString());
        }
        addProvider("minecraft:font/ascii.png", BAR_TOP - 1, 8, chars);
    }

    private void hideVanilla() {
        byte[] empty = png(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB));
        String dir = "assets/minecraft/textures/gui/sprites/hud/";
        for (String type : List.of("container", "container_hardcore")) {
            files.put(dir + "heart/" + type + ".png", empty);
            files.put(dir + "heart/" + type + "_blinking.png", empty);
        }
        for (String type : List.of("", "poisoned_", "withered_", "absorbing_", "frozen_")) {
            for (String size : List.of("full", "half", "hardcore_full", "hardcore_half")) {
                files.put(dir + "heart/" + type + size + ".png", empty);
                files.put(dir + "heart/" + type + size + "_blinking.png", empty);
            }
        }
        for (String type : List.of("empty", "full", "half")) {
            files.put(dir + "food_" + type + ".png", empty);
            files.put(dir + "food_" + type + "_hunger.png", empty);
        }
    }

    private void addImage(String name, BufferedImage img, int top, int height, List<String> chars) {
        files.put("assets/actionbarhud/textures/hud/" + name + ".png", png(img));
        addProvider("actionbarhud:hud/" + name + ".png", top, height, chars);
    }

    private void addProvider(String file, int top, int height, List<String> chars) {
        JsonObject provider = new JsonObject();
        provider.addProperty("type", "bitmap");
        provider.addProperty("file", file);
        provider.addProperty("ascent", top - BASELINE);
        provider.addProperty("height", height);
        JsonArray rows = new JsonArray();
        chars.forEach(rows::add);
        provider.add("chars", rows);
        providers.add(provider);
    }

    private static void fill(BufferedImage img, int x, int y, int width, int height, Color color) {
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(x, y, width, height);
        g.dispose();
    }

    private static byte[] png(BufferedImage img) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(img, "png", out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }
}
