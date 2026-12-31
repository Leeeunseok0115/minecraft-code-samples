package dev.leeeunseok.skillscript;

import dev.leeeunseok.skillscript.LineParser.ParsedLine;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LineParserTest {

    @Test
    void fullLine() throws Exception {
        ParsedLine p = LineParser.parse("damage{amount=4} @entitiesInRadius{r=3; exclude=self} ?health{below=0.5} ?!sneaking");
        assertEquals("damage", p.mechanic().name());
        assertEquals(Map.of("amount", "4"), p.mechanic().options());
        assertEquals("entitiesinradius", p.targeter().name());
        assertEquals(Map.of("r", "3", "exclude", "self"), p.targeter().options());
        assertEquals(2, p.conditions().size());
        assertEquals("health", p.conditions().get(0).name());
        assertFalse(p.conditions().get(0).negated());
        assertEquals("sneaking", p.conditions().get(1).name());
        assertTrue(p.conditions().get(1).negated());
    }

    @Test
    void quotedValuesKeepSeparatorsAndBraces() throws Exception {
        ParsedLine p = LineParser.parse("damage{amount=\"10 + {stat.intelligence} * 0.8\"} @target");
        assertEquals("10 + {stat.intelligence} * 0.8", p.mechanic().options().get("amount"));
        p = LineParser.parse("message{text='a; b } c'}");
        assertEquals("a; b } c", p.mechanic().options().get("text"));
        p = LineParser.parse("message{text=\"say \\\"hi\\\"\"}");
        assertEquals("say \"hi\"", p.mechanic().options().get("text"));
    }

    @Test
    void unquotedValueWithBalancedBraces() throws Exception {
        ParsedLine p = LineParser.parse("heal{amount={stat.vitality}*2; x=1}");
        assertEquals("{stat.vitality}*2", p.mechanic().options().get("amount"));
        assertEquals("1", p.mechanic().options().get("x"));
    }

    @Test
    void minimalForms() throws Exception {
        ParsedLine p = LineParser.parse("  delay{ticks=10}  ");
        assertNull(p.targeter());
        assertTrue(p.conditions().isEmpty());
        p = LineParser.parse("heal @self");
        assertTrue(p.mechanic().options().isEmpty());
        assertEquals("self", p.targeter().name());
        p = LineParser.parse("sound{sound=x;} @self");
        assertEquals(Map.of("sound", "x"), p.mechanic().options());
        p = LineParser.parse("sound{ sound = x ; pitch = 2 }");
        assertEquals(Map.of("sound", "x", "pitch", "2"), p.mechanic().options());
    }

    @Test
    void structuralErrors() {
        assertError("", "비어");
        assertError("damage{amount=4", "'}' 가 없습니다");
        assertError("damage{amount}", "'=' 가 필요");
        assertError("damage{amount=}", "값이 비어");
        assertError("damage{amount=1; amount=2}", "두 번");
        assertError("damage{amount=\"4}", "닫는");
        assertError("damage{amount=4} @self @target", "하나만");
        assertError("damage{amount=4} target", "@대상이나 ?조건");
        assertError("damage{amount=4}x", "올 수 없는 글자 'x'");
        assertError("{amount=4}", "이름이 필요");
        assertError("damage{amount=\"4\" pitch=2}", "';' 나 '}' 가 필요");
        assertError("damage @", "이름이 필요");
    }

    private static void assertError(String line, String expected) {
        SkillParseException e = assertThrows(SkillParseException.class, () -> LineParser.parse(line));
        assertTrue(e.getMessage().contains(expected), () -> "'" + line + "' -> " + e.getMessage());
    }
}
