package dev.leeeunseok.actionbarhud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HudLineTest {
    private final HudFont font = new HudFont();

    @Test
    void lineEndsWhereItStarted() throws IOException {
        Map<Character, Integer> advances = clientAdvances();
        for (double[] v : new double[][]{{20, 20, 20}, {0.5, 20, 0}, {7, 20, 3}, {1234, 5000, 19}}) {
            int width = 0;
            for (char c : HudLine.render(font, v[0], v[1], (int) v[2]).toCharArray()) {
                assertTrue(advances.containsKey(c), "글꼴에 없는 글자 " + Integer.toHexString(c));
                width += advances.get(c);
            }
            assertEquals(0, width);
        }
    }

    @Test
    void fillNeverLooksEmptyWhileAlive() {
        assertEquals(0, HudLine.filled(0, 20));
        assertEquals(1, HudLine.filled(0.01, 20));
        assertEquals(HudFont.FILL_WIDTH, HudLine.filled(20, 20));
        assertEquals(HudFont.FILL_WIDTH, HudLine.filled(30, 20));
        assertEquals(0, HudLine.filled(5, 0));
    }

    @Test
    void ascentIsNeverAboveHeight() {
        // 이 조건을 어기면 클라이언트가 글꼴 전체를 읽지 않는다
        for (JsonElement e : providers()) {
            JsonObject p = e.getAsJsonObject();
            if (p.has("ascent")) assertTrue(p.get("ascent").getAsInt() <= p.get("height").getAsInt());
        }
    }

    @Test
    void samePackHasSameHash() throws IOException {
        assertArrayEquals(PackZip.sha1(PackZip.write(font.files())), PackZip.sha1(PackZip.write(new HudFont().files())));
    }

    private Iterable<JsonElement> providers() {
        String json = new String(font.files().get("assets/actionbarhud/font/hud.json"), StandardCharsets.UTF_8);
        return JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("providers");
    }

    /** 클라이언트처럼 그림에서 글자 폭을 잰다: 마지막으로 칠한 열 + 1 */
    private Map<Character, Integer> clientAdvances() throws IOException {
        Map<Character, Integer> out = new HashMap<>();
        for (JsonElement e : providers()) {
            JsonObject p = e.getAsJsonObject();
            if (p.has("advances")) {
                p.getAsJsonObject("advances").entrySet()
                        .forEach(a -> out.put(a.getKey().charAt(0), a.getValue().getAsInt()));
                continue;
            }
            String file = p.get("file").getAsString();
            BufferedImage img = file.startsWith("minecraft:") ? null : ImageIO.read(new ByteArrayInputStream(
                    font.files().get("assets/actionbarhud/textures/" + file.substring(file.indexOf(':') + 1))));
            int rows = p.getAsJsonArray("chars").size();
            for (int row = 0; row < rows; row++) {
                String chars = p.getAsJsonArray("chars").get(row).getAsString();
                for (int col = 0; col < chars.length(); col++) {
                    if (chars.charAt(col) == 0) continue;
                    out.put(chars.charAt(col), img == null ? HudFont.DIGIT_ADVANCE
                            : inkWidth(img, col, row, img.getWidth() / chars.length(), img.getHeight() / rows) + 1);
                }
            }
        }
        return out;
    }

    private static int inkWidth(BufferedImage img, int col, int row, int width, int height) {
        for (int x = width - 1; x >= 0; x--) {
            for (int y = 0; y < height; y++) {
                if (img.getRGB(col * width + x, row * height + y) >>> 24 != 0) return x + 1;
            }
        }
        return 0;
    }
}
