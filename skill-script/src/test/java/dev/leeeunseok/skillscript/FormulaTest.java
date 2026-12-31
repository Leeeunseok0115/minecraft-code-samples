package dev.leeeunseok.skillscript;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FormulaTest {

    private static double eval(String s) throws FormulaException {
        return Formula.compile(s).eval(Formula.Vars.ZERO);
    }

    private static final Formula.Vars VARS = (v, arg) -> switch (v) {
        case STAT -> arg.equals("intelligence") ? 10 : 0;
        case LEVEL -> 5;
        case SKILL_LEVEL -> 2;
        case CASTER_HEALTH -> 18;
        case CASTER_MAX_HEALTH -> 20;
        case CASTER_MANA -> 50;
        case TARGET_HEALTH -> 7;
        case TARGET_MAX_HEALTH -> 30;
    };

    @Test
    void precedenceAndAssociativity() throws Exception {
        assertEquals(14, eval("2 + 3 * 4"));
        assertEquals(20, eval("(2 + 3) * 4"));
        assertEquals(512, eval("2 ^ 3 ^ 2"));
        assertEquals(-4, eval("-2 ^ 2"));
        assertEquals(2.5, eval("10 / 4"));
        assertEquals(1, eval("10 - 4 - 5"));
        assertEquals(3, eval("--3"));
    }

    @Test
    void functions() throws Exception {
        assertEquals(1, eval("min(4, 1, 3)"));
        assertEquals(4, eval("max(4, 1, 3)"));
        assertEquals(3, eval("abs(-3)"));
        assertEquals(2, eval("floor(2.7)"));
        assertEquals(3, eval("ceil(2.1)"));
        assertEquals(3, eval("sqrt(9)"));
        for (int i = 0; i < 200; i++) {
            double r = eval("random(2, 5)");
            assertTrue(r >= 2 && r < 5, "범위 밖: " + r);
        }
        assertEquals(4, eval("random(4, 4)"));
    }

    @Test
    void variables() throws Exception {
        Formula f = Formula.compile("10 + {stat.intelligence} * 0.8");
        assertFalse(f.isConstant());
        assertEquals(18, f.eval(VARS), 1e-9);
        assertEquals(10, f.eval(Formula.Vars.ZERO), 1e-9);
        assertEquals(5 + 2 + 18 + 20 + 50 + 7 + 30, Formula.compile(
                "{level} + {skill.level} + {caster.health} + {caster.max_health} + {caster.mana} + {target.health}"
                        + " + {TARGET.MAX_HEALTH}").eval(VARS), 1e-9);
        assertEquals(0, Formula.compile("{stat.unknown_stat}").eval(VARS));
    }

    @Test
    void constantsAreFolded() throws Exception {
        assertTrue(Formula.compile("2 * (3 + 4) - max(1, 2)").isConstant());
        assertFalse(Formula.compile("random(1, 2)").isConstant());
    }

    @Test
    void notFiniteBecomesZero() throws Exception {
        assertEquals(0, eval("1 / 0"));
        assertEquals(0, Formula.compile("{level} / 0").eval(VARS));
        assertEquals(0, eval("sqrt(-1)"));
    }

    @Test
    void errorsSayWhatIsWrong() {
        assertMessage("", "비어");
        assertMessage("2 +", "중간에 끝났습니다");
        assertMessage("(2 + 3", "')' 가 없습니다");
        assertMessage("2 3", "올 수 없는 글자 '3'");
        assertMessage("{mana.max}", "없는 변수 {mana.max}");
        assertMessage("{level", "'}' 가 없습니다");
        assertMessage("pow(2, 3)", "없는 함수 pow");
        assertMessage("random(1)", "random 의 인자는 2개여야");
        assertMessage("1.2.3", "숫자가 아닙니다");
        assertMessage("2 $ 3", "올 수 없는 글자 '$'");
    }

    private static void assertMessage(String formula, String expected) {
        FormulaException e = assertThrows(FormulaException.class, () -> Formula.compile(formula));
        assertTrue(e.getMessage().contains(expected), () -> "'" + formula + "' -> " + e.getMessage());
    }
}
