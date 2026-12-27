package dev.solarion;

import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.*;

public class WalpurgisNightTest {
    private static String readText(String path) throws IOException {
        try (var stream = WalpurgisNightTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing resource: " + path, stream);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void recipesMatchExactRequestedPatterns() throws IOException {
        var blood = JsonParser.parseString(readText("/data/solarion/recipes/nosferatu_pure_blood.json")).getAsJsonObject();
        assertEquals("solarion:nosferatu_pure_blood", blood.getAsJsonObject("result").get("item").getAsString());
        assertEquals("VVV", blood.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("GOG", blood.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals("VVV", blood.getAsJsonArray("pattern").get(2).getAsString());
        assertEquals("solarion:crimson_vial", blood.getAsJsonObject("key").getAsJsonObject("V").get("item").getAsString());
        assertEquals("solarion:crimson_gem", blood.getAsJsonObject("key").getAsJsonObject("G").get("item").getAsString());
        assertEquals("solarion:order_prism", blood.getAsJsonObject("key").getAsJsonObject("O").get("item").getAsString());

        var walp = JsonParser.parseString(readText("/data/solarion/recipes/walpurgis_night.json")).getAsJsonObject();
        assertEquals("solarion:walpurgis_night", walp.getAsJsonObject("result").get("item").getAsString());
        assertEquals(" P ", walp.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("WBW", walp.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals(" P ", walp.getAsJsonArray("pattern").get(2).getAsString());
        assertEquals("solarion:nosferatu_pure_blood", walp.getAsJsonObject("key").getAsJsonObject("P").get("item").getAsString());
        assertEquals("solarion:luxurious_wings", walp.getAsJsonObject("key").getAsJsonObject("W").get("item").getAsString());
        assertEquals("solarion:bell_of_memories", walp.getAsJsonObject("key").getAsJsonObject("B").get("item").getAsString());
    }

    @Test
    public void configAndFourDistinctSummonSigilsValid() throws IOException {
        var cfg = JsonParser.parseString(readText("/solarion-castle-mobs.json")).getAsJsonObject().getAsJsonObject("rewards");
        assertEquals(120, cfg.get("walpurgisMana").getAsInt());
        assertTrue(cfg.get("walpurgisDelayTicks").getAsInt() > 0);
        assertTrue(cfg.get("walpurgisRingRadius").getAsDouble() > 1.0);

        var styles = JsonParser.parseString(readText("/assets/solarion/vfx/sigils.json")).getAsJsonObject().getAsJsonObject("styles");
        var seen = new HashSet<String>();
        for (String key : List.of("satarat_summon_circle", "abyssal_demon_summon_circle", "guapal_summon_circle", "agra_summon_circle")) {
            assertTrue("Missing sigil: " + key, styles.has(key));
            assertTrue("Duplicate sigil definition: " + key, seen.add(styles.getAsJsonObject(key).toString()));
        }
    }

    @Test
    public void itemsHaveArtModelsGuideCreativeAndLang() throws IOException {
        var guide = readText("/solarion-guide.json");
        var creative = readText("/solarion-creative.json");
        var ja = JsonParser.parseString(readText("/assets/solarion/lang/ja_jp.json")).getAsJsonObject();
        var en = JsonParser.parseString(readText("/assets/solarion/lang/en_us.json")).getAsJsonObject();

        for (String id : List.of("nosferatu_pure_blood", "walpurgis_night")) {
            assertNotNull("model " + id, WalpurgisNightTest.class.getResourceAsStream("/assets/solarion/models/item/" + id + ".json"));
            assertNotNull("texture " + id, WalpurgisNightTest.class.getResourceAsStream("/assets/solarion/textures/item/" + id + ".png"));
            var meta = JsonParser.parseString(readText("/assets/solarion/textures/item/" + id + ".png.mcmeta")).getAsJsonObject();
            assertTrue("interpolate " + id, meta.getAsJsonObject("animation").get("interpolate").getAsBoolean());
            assertTrue("guide " + id, guide.contains("\"solarion:" + id + "\""));
            assertTrue("creative " + id, creative.contains("\"" + id + "\""));
            assertTrue("ja " + id, ja.has("item.solarion." + id));
            assertTrue("en " + id, en.has("item.solarion." + id));
        }
        for (String key : List.of("entity.solarion.agra_ally", "entity.solarion.guapal_ally", "entity.solarion.abyssal_demon_ally",
                "message.solarion.walpurgis_already_summoned", "message.solarion.walpurgis_cast",
                "message.solarion.walpurgis_summoned", "message.solarion.retainer_fallen")) {
            assertTrue("ja missing " + key, ja.has(key));
            assertTrue("en missing " + key, en.has(key));
        }
    }

    @Test
    public void retainerOverhaulConfigAndActionInterfacesValid() {
        var rules = CastleMobsRules.load();
        assertTrue("Agra barrage cooldown", rules.agra().barrageCooldownTicks() >= 20);
        assertTrue("Agra sigil cooldown", rules.agra().sigilCooldownTicks() >= 20);
        assertTrue("Satarat pounce cooldown", rules.satarat().pounceCooldownTicks() >= 15);
        assertTrue("Satarat pounce damage", rules.satarat().pounceDamage() > 0);
        assertTrue("Guapal blink cooldown", rules.guapal().blinkCooldownTicks() >= 20);
        assertTrue("Guapal boomerang out ticks", rules.guapal().boomerangOutTicks() >= 6);
        assertTrue("Demon fissure cooldown", rules.abyssalDemon().fissureCooldownTicks() >= 20);
        assertTrue("Demon fissure damage", rules.abyssalDemon().fissureDamage() > 0);
        assertTrue("Demon fissure length", rules.abyssalDemon().fissureLength() > 2.0);
        assertTrue("SataratAlly must implement CastleActionMob for pounce/slash animations",
                CastleMobEntities.CastleActionMob.class.isAssignableFrom(CastleMobEntities.SataratAlly.class));
    }
}
