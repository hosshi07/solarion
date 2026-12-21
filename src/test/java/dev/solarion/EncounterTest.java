package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import java.util.List;
import java.util.Map;
import static dev.solarion.PlayerData.Affinity.*;
import static org.junit.Assert.*;

public class EncounterTest {
    private static final Encounters.Rules RULES = new Encounters.Rules(2, 3, 6, 12, .5, .02, 1);

    @Test public void diminishAndStopAtConfiguredGaps() {
        assertEquals(8, RULES.reward(1, 6, 8));
        assertEquals(8, RULES.reward(11, 6, 8));
        assertEquals(4, RULES.reward(12, 6, 8));
        assertEquals(4, RULES.reward(17, 6, 8));
        assertEquals(0, RULES.reward(18, 6, 8));
        assertEquals(1, RULES.reward(8, 2, 3));
    }

    @Test public void dropBoundaryAndPointConsumption() {
        assertTrue(RULES.drops(.01999));
        assertFalse(RULES.drops(.02));
        var d = new PlayerData(3, 50, 4, 0, 0, 1, 2, 0, 0, Map.of(), List.of());
        assertEquals(5, d.addPoints(RULES.points()).points());
        assertEquals(4, d.points());
        assertThrows(ArithmeticException.class, () -> d.addPoints(Integer.MAX_VALUE));
    }

    @Test public void individualOverridesOnlySpecifiedAffinities() {
        var base = List.of(.5, 1.5, .75, 1.25);
        var individual = new CompoundTag();
        individual.putDouble("ORDER", 2);
        individual.putDouble("SPACE", -1);
        individual.putDouble("CHAOS", Double.NaN);
        assertEquals(.5, Encounters.factor(base, individual, NATURE), 0);
        assertEquals(1.5, Encounters.factor(base, individual, SPACE), 0);
        assertEquals(2, Encounters.factor(base, individual, ORDER), 0);
        assertEquals(1.25, Encounters.factor(base, individual, CHAOS), 0);
        assertEquals(.75, Encounters.factor(base, new CompoundTag(), ORDER), 0);
    }

    @Test public void rejectBadProfiles() {
        assertThrows(IllegalArgumentException.class, () -> new Encounters.Profile(1, 2, List.of(1.0)));
        assertThrows(IllegalArgumentException.class, () -> new Encounters.Rules(2, 3, 6, 12, .5, 2, 1));
    }
}
