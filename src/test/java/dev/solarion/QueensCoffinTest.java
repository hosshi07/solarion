package dev.solarion;

import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.junit.Assert.*;

public class QueensCoffinTest {
    private static String readText(String path) throws IOException {
        try (var stream = QueensCoffinTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing resource: " + path, stream);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void recipeConfigAndSigilAreValid() throws IOException {
        var rec = JsonParser.parseString(readText("/data/solarion/recipes/queens_coffin.json")).getAsJsonObject();
        assertEquals("solarion:queens_coffin", rec.getAsJsonObject("result").get("item").getAsString());
        assertEquals(" W ", rec.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("PHP", rec.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals(" O ", rec.getAsJsonArray("pattern").get(2).getAsString());
        var keys = rec.getAsJsonObject("key");
        assertEquals("solarion:luxurious_wings", keys.getAsJsonObject("W").get("item").getAsString());
        assertEquals("solarion:nosferatu_pure_blood", keys.getAsJsonObject("P").get("item").getAsString());
        assertEquals("solarion:elisabeth_heart", keys.getAsJsonObject("H").get("item").getAsString());
        assertEquals("solarion:nosferatu_orb", keys.getAsJsonObject("O").get("item").getAsString());

        var rewards = JsonParser.parseString(readText("/solarion-castle-mobs.json")).getAsJsonObject().getAsJsonObject("rewards");
        assertEquals(150, rewards.get("queensCoffinMana").getAsInt());
        assertTrue(rewards.get("queensCoffinDelayTicks").getAsInt() > 0);
        assertTrue(rewards.get("queensCoffinSkyHeight").getAsDouble() >= 4.0);

        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            var sigil = art.compile("queens_coffin_summon_circle");
            assertEquals(5, sigil.style().planes().size());
        }
    }

    @Test
    public void assetsGuideCreativeAndLangAreComplete() throws IOException {
        assertNotNull(QueensCoffinTest.class.getResourceAsStream("/assets/solarion/models/item/queens_coffin.json"));
        assertNotNull(QueensCoffinTest.class.getResourceAsStream("/assets/solarion/textures/item/queens_coffin.png"));
        var meta = JsonParser.parseString(readText("/assets/solarion/textures/item/queens_coffin.png.mcmeta")).getAsJsonObject();
        assertTrue(meta.getAsJsonObject("animation").get("interpolate").getAsBoolean());
        assertTrue(readText("/solarion-guide.json").contains("\"solarion:queens_coffin\""));
        assertTrue(readText("/solarion-creative.json").contains("\"queens_coffin\""));

        var ja = JsonParser.parseString(readText("/assets/solarion/lang/ja_jp.json")).getAsJsonObject();
        var en = JsonParser.parseString(readText("/assets/solarion/lang/en_us.json")).getAsJsonObject();
        for (String key : List.of(
                "item.solarion.queens_coffin", "tooltip.solarion.queens_coffin", "guide.solarion.about.queens_coffin",
                "entity.solarion.elisabeth_ally", "message.solarion.elisabeth_already_summoned",
                "message.solarion.elisabeth_summoned", "message.solarion.queens_coffin_cast",
                "message.solarion.queens_coffin_in_form")) {
            assertTrue("ja missing " + key, ja.has(key));
            assertTrue("en missing " + key, en.has(key));
        }
    }
}
