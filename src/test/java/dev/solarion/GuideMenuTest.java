package dev.solarion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;
import net.minecraft.nbt.CompoundTag;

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

    @Test public void discoveriesAreHistoricalAndPersonal() {
        var book = new CompoundTag();
        var other = new CompoundTag();
        assertFalse(CraftJournal.discover(book,"minecraft:stick"));
        assertFalse(CraftJournal.discover(book,"solarion:light_bloom"));
        assertFalse(CraftJournal.discover(book,"minecraft:amethyst_shard"));
        assertFalse(CraftJournal.discover(other,"minecraft:wheat_seeds"));
        var restored = book.copy();
        assertTrue(CraftJournal.discover(restored,"minecraft:wheat_seeds"));
        assertFalse(CraftJournal.discover(restored,"minecraft:wheat_seeds"));
        assertFalse(other.getCompound(CraftJournal.RECIPES).contains("solarion:guardian_seed"));
        var known = restored.getCompound(CraftJournal.RECIPES);
        assertFalse(CraftJournal.edit(known,"solarion:star_mantle",CraftJournal.Action.PIN));
        assertTrue(CraftJournal.discover(restored,"minecraft:gold_ingot"));
        assertEquals(2,known.size());
        assertTrue(CraftJournal.edit(known,"solarion:guardian_seed",CraftJournal.Action.READ));
        assertTrue(CraftJournal.edit(known,"solarion:guardian_seed",CraftJournal.Action.PIN));
        var saved = known.copy();
        assertTrue(saved.getCompound("solarion:guardian_seed").getBoolean("pin"));
        assertFalse(saved.getCompound("solarion:star_mantle").getBoolean("read"));
        assertTrue(CraftJournal.edit(saved,"solarion:guardian_seed",CraftJournal.Action.UNPIN));
        assertTrue(saved.getCompound("solarion:guardian_seed").getBoolean("read"));
        assertFalse(saved.getCompound("solarion:guardian_seed").getBoolean("pin"));
    }

    @Test public void newlyAddedRecipesUseEarlierDiscoveries() {
        var book = new CompoundTag();
        CraftJournal.discover(book, "minecraft:stick");
        var newRecipe = new GuideData.Recipe("solarion:future", java.util.Map.of("minecraft:stick",3));
        var vanilla = new GuideData.Recipe("minecraft:ladder", java.util.Map.of("minecraft:stick",7));
        assertTrue(CraftJournal.unlock(book,List.of(newRecipe,vanilla)));
        assertFalse(CraftJournal.unlock(book,List.of(newRecipe,vanilla)));
        assertEquals(java.util.Set.of(newRecipe.item()),book.getCompound(CraftJournal.RECIPES).getAllKeys());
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
            assertTrue(guide.item().startsWith("solarion:"));
            var recipe = json("/data/solarion/recipes/" + guide.item().split(":")[1] + ".json");
            assertEquals(guide.item(), recipe.getAsJsonObject("result").get("item").getAsString());
            var counts = new HashMap<String, Integer>();
            for (var ingredient : recipe.getAsJsonArray("ingredients"))
                counts.merge(ingredient.getAsJsonObject().get("item").getAsString(), 1, Integer::sum);
            assertEquals(guide.materials(), counts);
        }
    }
}
