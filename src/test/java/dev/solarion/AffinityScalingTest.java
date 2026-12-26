package dev.solarion;

import org.junit.Test;

import java.util.List;
import java.util.Map;

import static dev.solarion.PlayerData.Affinity.*;
import static org.junit.Assert.*;

public class AffinityScalingTest {
    @Test public void configLoadsAndZeroPointsAreNeutral() {
        var rules = AffinityScaling.load();
        assertTrue(rules.powerPerPoint() > 0);
        assertTrue(rules.rangePerPoint() > 0);
        assertTrue(rules.efficiencyPerPoint() > 0);
        assertTrue(rules.maxBonus() > 0);

        var zero = new PlayerData(1, 0, 0, 0, 0, 0, 0, 0, 0, Map.of(), List.of());
        for (var affinity : PlayerData.Affinity.values()) {
            assertEquals(1.0, AffinityScaling.power(zero, affinity, rules), 1e-9);
            assertEquals(1.0, AffinityScaling.range(zero, affinity, rules), 1e-9);
            assertEquals(1.0, AffinityScaling.efficiency(zero, affinity, rules), 1e-9);
            assertEquals(30, AffinityScaling.mana(zero, affinity, 30, rules));
            assertEquals(40, AffinityScaling.cooldown(zero, affinity, 40, rules));
            assertEquals(0, AffinityScaling.mana(zero, affinity, 0, rules));
            assertEquals(0, AffinityScaling.cooldown(zero, affinity, 0, rules));
        }
        assertEquals(1.0, AffinityScaling.power(null, NATURE, rules), 1e-9);
        assertEquals(1.0, AffinityScaling.range(null, null, rules), 1e-9);
        assertEquals(20, AffinityScaling.mana(null, CHAOS, 20, rules));
    }

    @Test public void eachAffinityScalesIndependentlyAndCapsAtMaxBonus() {
        var rules = new AffinityScaling.Rules(0.05, 0.02, 0.03, 1.0);
        var data = new PlayerData(10, 0, 0, 0, 0, 10, 5, 0, 100, Map.of(), List.of());

        // NATURE = 10
        assertEquals(1.5, AffinityScaling.power(data, NATURE, rules), 1e-9);
        assertEquals(1.2, AffinityScaling.range(data, NATURE, rules), 1e-9);
        assertEquals(1.3, AffinityScaling.efficiency(data, NATURE, rules), 1e-9);
        assertEquals((int) Math.ceil(20 / 1.3), AffinityScaling.mana(data, NATURE, 20, rules));
        assertEquals((int) Math.ceil(100 / 1.3), AffinityScaling.cooldown(data, NATURE, 100, rules));

        // SPACE = 5
        assertEquals(1.25, AffinityScaling.power(data, SPACE, rules), 1e-9);
        assertEquals(1.10, AffinityScaling.range(data, SPACE, rules), 1e-9);

        // ORDER = 0 (unaffected by others)
        assertEquals(1.0, AffinityScaling.power(data, ORDER, rules), 1e-9);
        assertEquals(1.0, AffinityScaling.range(data, ORDER, rules), 1e-9);

        // CHAOS = 100 (capped at 1 + maxBonus = 2.0)
        assertEquals(2.0, AffinityScaling.power(data, CHAOS, rules), 1e-9);
        assertEquals(2.0, AffinityScaling.range(data, CHAOS, rules), 1e-9);
        assertEquals(2.0, AffinityScaling.efficiency(data, CHAOS, rules), 1e-9);
        assertEquals(15, AffinityScaling.mana(data, CHAOS, 30, rules));
        assertEquals(50, AffinityScaling.cooldown(data, CHAOS, 100, rules));
    }

    @Test public void rejectsInvalidRules() {
        assertThrows(IllegalArgumentException.class, () -> new AffinityScaling.Rules(-0.1, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new AffinityScaling.Rules(0, Double.NaN, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new AffinityScaling.Rules(0, 0, Double.POSITIVE_INFINITY, 1));
        assertThrows(IllegalArgumentException.class, () -> new AffinityScaling.Rules(0, 0, 0, -1));
    }
}
