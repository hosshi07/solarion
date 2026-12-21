package dev.solarion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.*;

public class GuideMenuTest {
    private JsonObject json(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(path, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test public void everyGuideItemHasDescriptionAndSourceHints() throws IOException {
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = json("/assets/solarion/lang/" + locale + ".json");
            var seen = new HashSet<String>();
            for (var guide : GuideData.DATA.recipes()) {
                assertTrue(seen.add(guide.item()));
                assertTrue(guide.item(), lang.has("guide.solarion.about." + guide.item().split(":")[1]));
                for (String id : guide.materials().keySet())
                    assertTrue(id, lang.has("guide.solarion.source." + id.split(":")[1]));
            }
        }
    }

    @Test public void solarionGuideCountsMatchCraftingRecipes() throws IOException {
        for (var guide : GuideData.DATA.recipes()) {
            if (!guide.item().startsWith("solarion:")) continue;
            var recipe = json("/data/solarion/recipes/" + guide.item().split(":")[1] + ".json");
            assertEquals(guide.item(), recipe.getAsJsonObject("result").get("item").getAsString());
            var counts = new HashMap<String, Integer>();
            for (var ingredient : recipe.getAsJsonArray("ingredients"))
                counts.merge(ingredient.getAsJsonObject().get("item").getAsString(), 1, Integer::sum);
            assertEquals(guide.materials(), counts);
        }
    }
}
