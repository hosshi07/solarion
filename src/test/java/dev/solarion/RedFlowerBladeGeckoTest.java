package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import net.minecraft.world.item.ItemDisplayContext;
import org.junit.Test;
import static org.junit.Assert.*;

public class RedFlowerBladeGeckoTest {
    private JsonObject asset(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream("/assets/solarion/" + path)) {
            assertNotNull(path, stream);
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test public void geoHasRequiredBonesAndLegacyAssetsStayIntact() throws IOException {
        var bones = asset("geo/red_flower_blade.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones");
        var names = new HashSet<String>();
        for (var el : bones) assertTrue(names.add(el.getAsJsonObject().get("name").getAsString()));

        for (String req : List.of("root", "blade", "stem", "leaf_left", "leaf_right", "flower", "core")) {
            assertTrue("Missing bone " + req, names.contains(req));
        }
        for (int i = 0; i < 8; i++) assertTrue("Missing petal_" + i, names.contains("petal_" + i));

        for (var el : bones) {
            var b = el.getAsJsonObject();
            if (b.has("parent")) assertTrue(names.contains(b.get("parent").getAsString()));
        }

        // GeckoLib assets AND untouched legacy fallback assets must coexist
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/item/red_flower_blade_gecko.png"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/item/red_flower_blade_gecko_glow.png"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/models/item/red_flower_blade.json"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/item/red_flower_blade.png"));
    }

    @Test public void idleKeepsBladeStillWhileLeavesAndPetalsBreatheAndBindBloomsOpen() throws IOException {
        var bones = asset("geo/red_flower_blade.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones");
        var validBones = new HashSet<String>();
        for (var el : bones) validBones.add(el.getAsJsonObject().get("name").getAsString());

        var clips = asset("animations/red_flower_blade.animation.json").getAsJsonObject("animations");
        for (String name : List.of("idle", "slash", "bind")) {
            var clip = clips.getAsJsonObject("animation.red_flower_blade." + name);
            assertNotNull("Missing clip " + name, clip);
            assertTrue(clip.get("animation_length").getAsDouble() > 0);
            for (String bone : clip.getAsJsonObject("bones").keySet()) {
                assertTrue(name + "/" + bone, validBones.contains(bone));
            }
        }

        var idle = clips.getAsJsonObject("animation.red_flower_blade.idle");
        var idleBones = idle.getAsJsonObject("bones");
        // Sword body must NOT wobble continuously in idle!
        assertFalse("idle should not animate root", idleBones.has("root"));
        assertFalse("idle should not animate blade", idleBones.has("blade"));
        assertFalse("idle should not animate stem", idleBones.has("stem"));
        assertTrue("idle should animate leaf_left", idleBones.has("leaf_left"));
        assertTrue("idle should animate leaf_right", idleBones.has("leaf_right"));
        assertTrue("idle should animate petal_0", idleBones.has("petal_0"));

        // Seamless idle loop endpoints
        String endKey = formatKey(idle.get("animation_length").getAsDouble());
        for (String b : idleBones.keySet()) {
            var chs = idleBones.getAsJsonObject(b);
            for (String ch : chs.keySet()) {
                var map = chs.getAsJsonObject(ch);
                JsonArray a0 = map.getAsJsonArray("0.0");
                JsonArray a1 = map.getAsJsonArray(endKey);
                assertNotNull(a0);
                assertNotNull(a1);
                for (int i = 0; i < 3; i++) {
                    assertEquals(b + "/" + ch + "[" + i + "]", a0.get(i).getAsDouble(), a1.get(i).getAsDouble(), 0.02);
                }
            }
        }

        // Bind must bloom petals substantially larger/wider than idle rest pose
        var bindBones = clips.getAsJsonObject("animation.red_flower_blade.bind").getAsJsonObject("bones");
        double idleScaleY = idleBones.getAsJsonObject("petal_0").getAsJsonObject("scale").getAsJsonArray("0.0").get(1).getAsDouble();
        double bindScaleY = bindBones.getAsJsonObject("petal_0").getAsJsonObject("scale").getAsJsonArray("0.36").get(1).getAsDouble();
        assertTrue("Bind should open petals beyond idle: " + idleScaleY + " -> " + bindScaleY, bindScaleY > idleScaleY + 0.25);
    }

    @Test public void nonHeldContextsAndWeaponStandStayIdleOnly() {
        assertTrue(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, false));
        assertTrue(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, false));
        assertTrue(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false));
        assertTrue(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, false));

        assertFalse(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, true));
        assertFalse(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, true));
        assertFalse(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.GUI, false));
        assertFalse(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.GROUND, false));
        assertFalse(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.FIXED, false));
        assertFalse(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.HEAD, false));
        assertFalse(FlowerBladeMotion.allowsActionAnim(ItemDisplayContext.NONE, false));
        assertFalse(FlowerBladeMotion.allowsActionAnim(null, false));
    }

    private static String formatKey(double t) {
        String s = String.format(java.util.Locale.ROOT, "%.2f", t).replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.contains(".") ? s : s + ".0";
    }
}
