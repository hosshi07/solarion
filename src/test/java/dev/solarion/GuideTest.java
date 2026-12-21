package dev.solarion;

import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.solarion.Anna.Wing.*;
import static org.junit.Assert.*;

public class GuideTest {
    private static PlayerData player(int nature, int space, int order, int chaos) {
        return new PlayerData(1, 10, 0, 0, 0, nature, space, order, chaos, Map.of(), List.of());
    }

    @Test public void tiesApplyOnlyAtMaximum() {
        assertEquals(NEUTRAL, dominant(player(0, 0, 0, 0)));
        assertEquals(NEUTRAL, dominant(player(3, 1, 3, 0)));
        assertEquals(NATURE, dominant(player(4, 1, 1, 0)));
        assertEquals(SPACE, dominant(player(3, 5, 1, 0)));
        assertEquals(ORDER, dominant(player(1, 1, 2, 1)));
        assertEquals(CHAOS, dominant(player(1, 1, 1, 2)));
    }

    @Test public void entriesSurviveReloadAndAreUniquePerPlayer() {
        String zombie = "minecraft:zombie";
        var root = new CompoundTag();
        var entry = Guide.describe(zombie, Set.of("minecraft:rotten_flesh"));
        assertTrue(Guide.record(Guide.book(root), zombie, entry));
        var reloaded = Guide.book(root.copy());
        assertFalse(Guide.record(reloaded, zombie, new CompoundTag()));
        var saved = reloaded.getCompound("entries").getCompound(zombie);
        assertEquals("zombie", saved.getString("tactic"));
        assertEquals("minecraft:rotten_flesh", saved.getList("drops", 8).getString(0));
        for (var affinity : PlayerData.Affinity.values()) assertEquals(1, saved.getDouble(affinity.name()), 0);
        assertTrue(Guide.record(Guide.book(new CompoundTag()), zombie, entry));
    }

    @Test public void experienceDoesNotAlterOtherProgress() {
        var before = player(3, 1, 4, 1);
        var after = before.awardResearch(25);
        assertEquals(35, after.experience());
        assertEquals(before.order(), after.order());
        assertEquals(before.level(), after.level());
        var tag = before.save();
        tag.putLong("experience", Long.MAX_VALUE - 1);
        assertEquals(Long.MAX_VALUE, PlayerData.load(tag).awardResearch(25).experience());
    }

    @Test public void inspectDropsWithoutExecutingLoot() {
        var drops = new HashSet<String>();
        Guide.inspect(JsonParser.parseString("""
                {"pools":[{"entries":[{"children":[{"type":"minecraft:item","name":"minecraft:bone"}]},
                {"type":"minecraft:item","name":"minecraft:bone"}]}]}
                """), drops, id -> fail());
        assertEquals(Set.of("minecraft:bone"), drops);
    }
}
