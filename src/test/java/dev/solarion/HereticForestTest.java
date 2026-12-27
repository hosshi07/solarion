package dev.solarion;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

public class HereticForestTest {
    private static final List<String> FOES = List.of("frankenstein", "werewolf", "vampire", "ghoul");

    @Test public void timedRefillRequiresAnActiveDepletedTimer() {
        assertFalse(Form.canRefresh(0,2400,2400));
        assertFalse(Form.canRefresh(19,2400,2400));
        assertTrue(Form.canRefresh(20,2400,2400));
        assertTrue(Form.canRefresh(2399,2400,2400));
        assertFalse(Form.canRefresh(2400,2400,2400));
        assertFalse(Form.canRefresh(20,Long.MAX_VALUE,-1));
    }

    @Test public void settingsLoadFromResource() {
        var s = HereticForestRules.load();
        assertFalse(s.sourceBiomes().isEmpty());
        assertTrue(s.biomeShare() > 0 && s.biomeShare() <= 1);
        assertEquals("cell", s.climateCluster());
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
        assertEquals(6.0, s.gear().silverKnifeDamage(), 1e-6);
        assertEquals(2.0, s.gear().silverKnifeUndeadMultiplier(), 1e-6);
        assertEquals(10.0, s.gear().silverBulletDamage(), 1e-6);
        assertEquals(10, s.gear().silverBulletMana());
        assertEquals(2.0, s.gear().silverBulletUndeadMultiplier(), 1e-6);
        assertTrue(s.gear().holyCrossUndeadReduction() > 0 && s.gear().holyCrossUndeadReduction() < 1);
        assertEquals(175.0, s.elderVampire().hp(), 1e-6);
        assertTrue(s.elderVampire().eyeHeight() < s.elderVampire().height());
        assertEquals(0, s.armor().durabilityMultiplier());
        assertTrue(s.gear().silverKnifeDurability() > 0);
        assertTrue(s.extraGear().fangClawsDurability() > 0);
        assertTrue(s.armor().chestUndeadReduction() > 0 && s.armor().chestUndeadReduction() < 1);
        assertTrue(s.armor().bootsSpeedBonus() > 0);
        assertTrue(s.armor().fullSetUndeadDamageBonus() > 0);
        assertTrue(s.extraGear().fangClawsDamage() > 0 && s.extraGear().fangClawsUndeadMultiplier() >= 1.0);
        assertTrue(s.extraGear().censerRadius() > 0.5 && s.extraGear().censerDamage() > 0);
        assertTrue(s.extraGear().elixirHeal() > 0 && s.extraGear().elixirMana() > 0);
    }

    @Test public void defaultForestMixPreservesVanillaWithinOneClimateBand() {
        var cfg = HereticForestRules.load();
        int replaced = 0;
        // Sample both signs and enough distinct cells to exercise rare replacements.
        int samples = 2000;
        for (int i = 0; i < samples; i++) {
            float weirdness = 2f * i / samples - 1f;
            var surface = Climate.parameters(0.3f, 0.4f, 0.1f, -0.5f, 0f, weirdness, 0f);
            var below = Climate.parameters(0.3f, 0.4f, 0.1f, -0.5f, 1f, weirdness, 0f);
            boolean selected = HereticForestRules.shouldReplaceClimate(surface, cfg);
            assertEquals(selected, HereticForestRules.shouldReplaceClimate(below, cfg));
            if (selected) replaced++;
        }
        assertTrue(replaced > 0 && replaced < samples / 10);
    }

    @Test public void sourceBiomeMatchingAndBroadClustering() {
        var gson = new Gson();
        var settings = gson.toJsonTree(HereticForestRules.load()).getAsJsonObject();
        settings.addProperty("climateCluster", "broad");
        var base = gson.fromJson(settings, HereticForestRules.Settings.class);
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
                base.graveyard(), base.props(), base.mobBehavior(), base.foes(), base.gear(), base.elderVampire(),
                base.armor(), base.extraGear());
        var all = new HereticForestRules.Settings(base.sourceBiomes(), 1.0, base.biomeHashSalt(), base.climateCluster(),
                base.lanternLightLevel(), base.nightshadeLightLevel(), base.ashParticleChance(),
                base.mistParticleChance(), base.briarSlowFactor(), base.fog(), base.ground(), base.tree(),
                base.graveyard(), base.props(), base.mobBehavior(), base.foes(), base.gear(), base.elderVampire(),
                base.armor(), base.extraGear());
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
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.GearSettings(6, 1.6, 0, 2, 10, 2, 10, 20, 2, 30, 0.3, 20));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.GearSettings(6, 1.6, 250, 2, 10, 2, 10, 20, 2, 30, 1.0, 20));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.ArmorSettings(-1, 3, 7, 6, 3, 1.5f, 14, 2, 0.15, 0.2, 0.12, 10, 0.2, 2));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.ArmorSettings(0, 3, 7, 6, 3, 1.5f, 14, 2, 1.0, 0.2, 0.12, 10, 0.2, 2));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.ArmorSettings(0, 3, 7, 6, 3, 1.5f, 14, 2, 0.15, 0.2, 0.12, 0, 0.2, 2));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.ExtraGearSettings(5.5, 2.4, 320, 0.5, 40, 6, 8, 1.5, 0.9, 50, 1, 14, 90, 8, 15, 120, 0, 24, 60, 16));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.ExtraGearSettings(5.5, 2.4, 320, 1.5, 40, 6, 8, 1.5, 0.9, 50, 1, 14, 90, 8, 15, 120, 0, 24, 60, 65));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.Settings(base.sourceBiomes(), 0.2, 1, "invalid",
                10, 5, 0.05, 0.05, 0.7, base.fog(), base.ground(), base.tree(), base.graveyard(), base.props(),
                base.mobBehavior(), base.foes(), base.gear(), base.elderVampire(), base.armor(), base.extraGear()));
        assertThrows(IllegalArgumentException.class, () -> new HereticForestRules.Settings(List.of(), 0.2, 1, "broad",
                10, 5, 0.05, 0.05, 0.7, base.fog(), base.ground(), base.tree(), base.graveyard(), base.props(),
                base.mobBehavior(), base.foes(), base.gear(), base.elderVampire(), base.armor(), base.extraGear()));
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
                int expected = (foe.equals("frankenstein") || foe.equals("ghoul")) ? 4 : 3;
                assertEquals(expected, rates.getAllKeys().size());
                if (foe.equals("frankenstein") || foe.equals("ghoul")) {
                    assertEquals(0.5, rates.getDouble("solarion:silver_ingot"), 1e-6);
                }
            }
        }
        try (var in = HereticForestTest.class.getResourceAsStream("/data/solarion/solarion_encounters/elder_vampire.json");
             var vin = HereticForestTest.class.getResourceAsStream("/data/solarion/solarion_encounters/vampire.json")) {
            assertNotNull(in);
            assertNotNull(vin);
            var elder = gson.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Encounters.Profile.class);
            var vamp = gson.fromJson(new InputStreamReader(vin, StandardCharsets.UTF_8), Encounters.Profile.class);
            assertEquals(26, elder.level());
            assertEquals(vamp.factors(), elder.factors());
        }
        try (var in = HereticForestTest.class.getResourceAsStream("/data/solarion/loot_tables/entities/elder_vampire.json")) {
            assertNotNull(in);
            var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            var rates = DropRates.parse(json);
            assertEquals(1.0, rates.getDouble("solarion:crimson_gem"), 1e-6);
            assertEquals(1.0, rates.getDouble("minecraft:emerald"), 1e-6);
            assertEquals(1.0, rates.getDouble("solarion:crimson_vial"), 1e-6);
        }
    }

    @Test public void silverShapedRecipesValid() throws Exception {
        var added = List.of(
                "silver_knife", "silver_bullet", "holy_cross", "noble_blood",
                "heretic_helmet", "heretic_chestplate", "heretic_leggings", "heretic_boots",
                "fang_claws", "voltaic_censer", "crimson_elixir"
        );
        for (String name : added) {
            try (var in = HereticForestTest.class.getResourceAsStream("/data/solarion/recipes/" + name + ".json")) {
                assertNotNull("Missing recipe " + name, in);
                var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                assertEquals("minecraft:crafting_shaped", json.get("type").getAsString());
                assertEquals("solarion:" + name, json.getAsJsonObject("result").get("item").getAsString());
            }
        }
        var guideItems = GuideData.DATA.recipes().stream().map(GuideData.Recipe::item).toList();
        for (String name : added) {
            assertTrue("Missing craft guide entry for solarion:" + name, guideItems.contains("solarion:" + name));
        }
    }

    @Test public void nobleBloodFormSpecValid() {
        var spec = FormDefinitions.read("/solarion-noble-blood-form.json", FormDefinitions.Spec.class);
        assertEquals("solarion:noble_vampire", spec.id());
        assertEquals(2400, spec.duration());
        assertFalse(spec.removable());
        assertEquals("solarion:crimson_vial", spec.gauge().consumable());
        assertEquals("solarion:none", spec.gauge().chargeAction());
        assertEquals("solarion:consumable_full", spec.gauge().refillAction());
        assertTrue(spec.theme().supplies());
        assertNotNull(spec.normal());
        assertEquals("solarion:vampire_slash", spec.normal().action());
        assertEquals(3, spec.skills().size());
        assertEquals("solarion:vampire_knife", spec.skills().get(0).action());
        assertEquals(5, spec.skills().get(0).count());
        assertEquals(5.0, spec.skills().get(0).damage(), 1e-6);
        assertEquals(50.0, spec.skills().get(0).range(), 1e-6);
        assertEquals(20, spec.skills().get(0).mana());
        assertEquals(100, spec.skills().get(0).delay());
        assertEquals("solarion:blood_moon_sigil", spec.skills().get(1).action());
        assertEquals(20.0, spec.skills().get(1).damage(), 1e-6);
        assertEquals(30.0, spec.skills().get(1).range(), 1e-6);
        assertEquals(30, spec.skills().get(1).mana());
        assertEquals(240, spec.skills().get(1).delay());
        assertEquals("solarion:summon", spec.skills().get(2).action());
        assertEquals(3, spec.skills().get(2).count());
        assertEquals("solarion:ghoul_familiar", spec.skills().get(2).summonType());
        var parts=spec.parts().stream().collect(java.util.stream.Collectors.toMap(FormDefinitions.Part::id,part->part));
        assertTrue(parts.containsKey("solarion:vial_chime"));
        assertEquals(0.25, parts.get("solarion:lifesteal").value(), 1e-6);
        assertEquals(3.0, parts.get("solarion:mana_on_hit").value(), 1e-6);
        assertEquals("form.solarion.vampire_knife", parts.get("solarion:mana_on_hit").skill());
        var dash = parts.get("solarion:vampire_dash_float");
        assertNotNull(dash);
        assertTrue(dash.value() > 0);
        assertTrue(dash.secondary() < -0.03125);
        assertTrue(dash.tertiary() >= 1.0);
    }

    @Test public void clampFallVelocityPreservesHorizontalSpeed() {
        var falling = new Vec3(0.55, -0.35, -0.42);
        var clamped = NobleBloodForm.clampFallVelocity(falling, -0.04);
        assertEquals(0.55, clamped.x, 1e-9);
        assertEquals(-0.04, clamped.y, 1e-9);
        assertEquals(-0.42, clamped.z, 1e-9);

        var rising = new Vec3(0.55, 0.42, -0.42);
        assertSame(rising, NobleBloodForm.clampFallVelocity(rising, -0.04));

        var slowFall = new Vec3(0.55, -0.02, -0.42);
        assertSame(slowFall, NobleBloodForm.clampFallVelocity(slowFall, -0.04));
    }
}
