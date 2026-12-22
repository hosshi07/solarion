package dev.solarion;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Climate;
import org.junit.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

public class HereticForestTest {
    private static final List<String> FOES = List.of("frankenstein", "werewolf", "vampire", "ghoul");

    @Test public void settingsLoadFromResource() {
        var s = HereticForestRules.load();
        assertFalse(s.sourceBiomes().isEmpty());
        assertTrue(s.biomeShare() > 0 && s.biomeShare() <= 1);
        assertEquals("broad", s.climateCluster());
        assertTrue(s.lanternLightLevel() >= 0 && s.lanternLightLevel() <= 15);
        assertTrue(s.nightshadeLightLevel() >= 0 && s.nightshadeLightLevel() <= 15);
        assertTrue(s.fog().farDistance() > s.fog().nearDistance());
        assertTrue(s.tree().maxHeight() >= s.tree().minHeight());
        assertTrue(s.tree().giantChance() >= 0 && s.tree().giantChance() <= 1);
        assertTrue(s.tree().minSpacing() >= 0);
        assertTrue(s.graveyard().maxGraves() >= s.graveyard().minGraves());
        assertTrue(s.props().fallenLogChance() > 0 && s.props().ruinedPillarChance() > 0);
        assertTrue(s.mobBehavior().vampireShootInterval() >= 5);
        assertTrue(s.mobBehavior().vampireShootRange() > 1f);
        assertEquals(4, s.foes().size());
        for (String foe : FOES) {
            var spec = s.foes().get(foe);
            assertNotNull("Missing foe settings for " + foe, spec);
            assertTrue(spec.hp() > 0 && spec.damage() > 0 && spec.speed() > 0);
            assertTrue(spec.eyeHeight() > 0 && spec.eyeHeight() < spec.height());
        }
    }

    @Test public void sourceBiomeMatchingAndBroadClustering() {
        var base = HereticForestRules.load();
        assertTrue(HereticForestRules.matchesSourceBiome(ResourceLocation.tryParse("minecraft:dark_forest"), base));
        assertTrue(HereticForestRules.matchesSourceBiome(ResourceLocation.tryParse("minecraft:forest"), base));
        assertFalse(HereticForestRules.matchesSourceBiome(ResourceLocation.tryParse("minecraft:plains"), base));
        assertFalse(HereticForestRules.matchesSourceBiome(null, base));

        var pointA = Climate.parameters(0.3f, 0.4f, 0.1f, -0.5f, 0.0f, 0.1f, 0.0f);
        var pointB = Climate.parameters(0.3f, 0.4f, 0.8f, 0.7f, 0.0f, 0.6f, 0.0f);
        assertEquals("Broad clustering should merge across erosion/continentalness",
                HereticForestRules.shouldReplaceClimate(pointA, base),
                HereticForestRules.shouldReplaceClimate(pointB, base));

        var none = new HereticForestRules.Settings(base.sourceBiomes(), 0.0, base.biomeHashSalt(), base.climateCluster(),
                base.lanternLightLevel(), base.nightshadeLightLevel(), base.ashParticleChance(),
                base.mistParticleChance(), base.briarSlowFactor(), base.fog(), base.ground(), base.tree(),
                base.graveyard(), base.props(), base.mobBehavior(), base.foes());
        var all = new HereticForestRules.Settings(base.sourceBiomes(), 1.0, base.biomeHashSalt(), base.climateCluster(),
                base.lanternLightLevel(), base.nightshadeLightLevel(), base.ashParticleChance(),
                base.mistParticleChance(), base.briarSlowFactor(), base.fog(), base.ground(), base.tree(),
                base.graveyard(), base.props(), base.mobBehavior(), base.foes());
        assertFalse(HereticForestRules.shouldReplaceClimate(pointA, none));
        assertTrue(HereticForestRules.shouldReplaceClimate(pointA, all));
    }

    @Test public void rejectInvalidSettings() {
        var base = HereticForestRules.load();
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.FogSettings(50f, 20f, 0.05f, 0.2f, 0.2f, 0.2f));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.GroundSettings(3, 1, 0.1, 0.1));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.TreeSettings(2, 6, 0.5, 2, 3, 0.3, 0.2, 2));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.TreeSettings(6, 10, 0.5, 2, 3, 0.3, 1.5, 2));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.GraveyardSettings(5, 2, 0.3, 0.5, 0.3, 0.2, 0.2));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.PropsSettings(1.2, 0.3, 0.3, 0.2));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.MobBehaviorSettings(16, 40, 12f, 2f, 1f, 40, 0.1));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.FoeSettings(20, 5, 1, 0.2, 0.3, 16, 1f, 2f, 2.1f));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.Settings(base.sourceBiomes(), 0.2, 1, "invalid",
                10, 5, 0.05, 0.05, 0.7, base.fog(), base.ground(), base.tree(), base.graveyard(), base.props(), base.mobBehavior(), base.foes()));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.Settings(List.of(), 0.2, 1, "broad",
                10, 5, 0.05, 0.05, 0.7, base.fog(), base.ground(), base.tree(), base.graveyard(), base.props(), base.mobBehavior(), base.foes()));
    }

    @Test public void encounterProfilesAndLootTablesParse() throws Exception {
        var gson = new Gson();
        for (String foe : FOES) {
            try (var in = HereticForestTest.class.getResourceAsStream("/data/solarion/solarion_encounters/" + foe + ".json")) {
                assertNotNull("Missing encounter JSON for " + foe, in);
                var profile = gson.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Encounters.Profile.class);
                assertTrue(profile.level() >= 10);
                assertTrue(profile.xp() > 0);
                assertEquals(4, profile.factors().size());
            }
            try (var in = HereticForestTest.class.getResourceAsStream("/data/solarion/loot_tables/entities/" + foe + ".json")) {
                assertNotNull("Missing loot table JSON for " + foe, in);
                var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                var rates = DropRates.parse(json);
                assertEquals(3, rates.getAllKeys().size());
            }
        }
        try (var in = HereticForestTest.class.getResourceAsStream("/data/solarion/loot_tables/entities/frankenstein.json")) {
            var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            var rates = DropRates.parse(json);
            assertEquals(1.0, rates.getDouble("solarion:voltaic_bolt"), 1e-6);
            assertEquals(0.35, rates.getDouble("minecraft:iron_ingot"), 1e-6);
            assertEquals(0.4, rates.getDouble("minecraft:redstone"), 1e-6);
        }
    }
}
