package dev.leeeunseok.particlebudget;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

import static org.junit.Assert.*;

public class BudgetRulesTest {
    private final BudgetRules rules = rules();

    private static BudgetRules rules() {
        Map<Level, BudgetRules.Limit> limits = new EnumMap<>(Level.class);
        limits.put(Level.ALL, new BudgetRules.Limit(100, 1.0, 0.5));
        limits.put(Level.REDUCED, new BudgetRules.Limit(50, 0.5, 0.25));
        limits.put(Level.MINIMAL, new BudgetRules.Limit(20, 0.0, 0.0));
        return new BudgetRules(true, 10, 24, 0.4, limits);
    }

    private static Viewer viewer(Level level) {
        Viewer v = new Viewer();
        v.moveTo(0, 0, 0);
        v.level = level;
        return v;
    }

    private int send(Viewer v, int window, double distance, int packets) {
        int passed = 0;
        for (int i = 0; i < packets; i++) {
            if (rules.allow(v, window, distance, 0, 0, 1)) passed++;
        }
        return passed;
    }

    @Test
    public void budgetRefillsEachWindow() {
        Viewer v = viewer(Level.ALL);
        assertEquals(100, send(v, 1, 3, 500));
        assertEquals(100, send(v, 2, 3, 500));
    }

    @Test
    public void farParticlesCannotUseTheNearReserve() {
        Viewer v = viewer(Level.ALL);
        assertEquals(60, send(v, 1, 15, 500));
        assertEquals(40, send(v, 1, 2, 500));
    }

    @Test
    public void thinsByKeepRatio() {
        Viewer v = viewer(Level.REDUCED);
        assertEquals(10, send(v, 1, 15, 20));
        assertEquals(5, send(v, 2, 40, 20));
    }

    @Test
    public void minimalKeepsOnlyNearParticles() {
        Viewer v = viewer(Level.MINIMAL);
        assertEquals(0, send(v, 1, 15, 100));
        assertEquals(20, send(v, 1, 3, 100));
    }

    @Test
    public void oneBigBurstStillShows() {
        Viewer v = viewer(Level.MINIMAL);
        assertTrue(rules.allow(v, 1, 0, 0, 0, 500));
        assertFalse(rules.allow(v, 1, 0, 0, 0, 1));
        assertArrayEquals(new long[]{500, 1}, v.drain());
    }

    @Test
    public void unknownPositionCountsAsNear() {
        assertTrue(rules.allow(new Viewer(), 1, 1000, 0, 1000, 1));
    }

    @Test
    public void bundledConfigLoads() {
        BudgetRules loaded = BudgetRules.load(YamlConfiguration.loadConfiguration(
                new InputStreamReader(getClass().getResourceAsStream("/config.yml"), StandardCharsets.UTF_8)));
        Viewer v = viewer(Level.MINIMAL);
        int passed = 0;
        for (int i = 0; i < 500; i++) {
            if (loaded.allow(v, 1, 1, 0, 0, 1)) passed++;
        }
        assertEquals(120, passed);
    }
}
