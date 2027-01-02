package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import java.util.List;
import java.util.Map;
import static dev.solarion.PlayerData.Affinity.*;
import static org.junit.Assert.*;

public class StageSixTest {
    private static PlayerData player(int level) {
        return new PlayerData(level, 0, 0, 1, 2, 0, 1, 2, 3, Map.of("solarion:trunk", 1), List.of());
    }

    @Test public void capsRetainXpAndNeverDemoteOldSaves() {
        var capped = Growth.advance(player(1).gainExperience(500), 25, 2, 10, 10);
        assertEquals(10, capped.level());
        assertEquals(500, capped.experience());
        assertEquals(18, capped.points());
        var unlocked = Growth.advance(capped, 25, 2, 10, 30);
        assertEquals(21, unlocked.level());
        assertEquals(52, unlocked.points());
        assertSame(unlocked, Growth.advance(unlocked, 25, 2, 10, 10));
        assertSame(unlocked, Growth.advance(unlocked, 25, 2, 10, 30));
    }

    @Test public void formerMaxLevelCanEarnTenMoreLevels() {
        var old = player(50).gainExperience(50 * 25 - 1);
        var next = Growth.advance(old.gainExperience(1), 25, 2, 10, 60);
        assertEquals(51, next.level());
        var max = Growth.advance(next.gainExperience(1000).limitBank(60,25), 25, 2, 10, 60);
        assertEquals(60, max.level());
        assertEquals(60 * 25 - 1, max.experience());
        assertEquals(70, max.points());
    }

    @Test public void separateWinsAndPerBossDrops() {
        var first = new Encounters.Boss(30, 1);
        var other = new Encounters.Boss(40, .25);
        var rules = new Encounters.Progression(10, 5, Map.of("a", first, "b", other));
        var wins = new CompoundTag();
        wins.putBoolean("a", true);
        assertEquals(30, rules.cap(wins));
        assertEquals(10, rules.cap(new CompoundTag()));
        wins.putBoolean("b", true);
        assertEquals(40, rules.cap(wins));
        assertTrue(first.drops(.99999));
        assertTrue(other.drops(.249));
        assertFalse(other.drops(.25));
        assertThrows(IllegalArgumentException.class, () -> new Encounters.Boss(30, -1));
    }

    @Test public void rejectSkippedDuplicateAndPrematureChoices() {
        var first = new Evolution.Choice(10, NATURE);
        var second = new Evolution.Choice(20, CHAOS);
        var early = player(9);
        assertSame(early, Evolution.choose(early, first, 10));
        var eligible = player(30);
        assertSame(eligible, Evolution.choose(eligible, second, 10));
        var one = Evolution.choose(eligible, first, 10);
        assertSame(one, Evolution.choose(one, first, 10));
        var mixed = Evolution.choose(one, second, 10);
        var three = Evolution.choose(mixed, new Evolution.Choice(30, CHAOS), 10);
        assertEquals(List.of(NATURE, CHAOS, CHAOS), three.evolutions().stream().map(PlayerData.Evolution::affinity).toList());
        assertEquals(eligible.passives(), three.passives());
        assertEquals(eligible.points(), three.points());
        assertEquals(three, PlayerData.load(three.save()));
    }
}
