package dev.solarion;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.junit.Test;
import static org.junit.Assert.*;

public class ShrineContentTest {
    @Test
    public void shrineMobsConfigIsValidAndMatchesIds() {
        var cfg = ShrineMobsRules.DATA;
        assertTrue(cfg.oni().hp() > 0 && cfg.oni().slamRadius() > 0);
        assertTrue(cfg.tengu().hp() > 0 && cfg.tengu().gustRange() > 0);
        assertTrue(cfg.kappa().hp() > 0 && cfg.kappa().pullRange() > 0);
        assertTrue(cfg.lantern().hp() > 0 && cfg.lantern().fireDamage() > 0);
        assertTrue(cfg.umbrella().hp() > 0 && cfg.umbrella().hopCooldownTicks() > 0);
        assertTrue(cfg.oneEye().hp() > 0 && cfg.oneEye().dashSpeed() > 0);
        assertTrue(cfg.nineTails().hp() > 0 && cfg.nineTails().cloneMax() >= 1 && cfg.nineTails().tailRadius() > 0);

        // Verify boss bar theme is registered for solarion:shrine_nine_tails
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/solarion-boss-bars.json")),
                StandardCharsets.UTF_8)) {
            var root = JsonParser.parseReader(reader).getAsJsonObject();
            assertTrue(root.getAsJsonObject("themes").has("solarion:shrine_nine_tails"));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    public void shrineFoxFormSpecHasFourSkillsAndValidTheme() {
        var spec = FormDefinitions.read("/solarion-shrine-fox-form.json", FormDefinitions.Spec.class);
        assertEquals(ShrineFoxForm.ID, spec.id());
        assertEquals(4, spec.skills().size());
        assertNotNull(spec.normal());
        assertEquals("solarion:shrine_nine_tails", spec.model());
        assertEquals(96, spec.theme().atlasWidth());
        assertEquals(24, spec.theme().atlasHeight());
        assertEquals(24, spec.theme().iconSize());
        assertTrue(spec.removable());
    }

    @Test
    public void shrineSigilsCompileCleanly() throws IOException {
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            assertEquals(3, art.compile("shrine_seal_break_sigil").style().planes().size());
            assertEquals(3, art.compile("shrine_illusion_sigil").style().planes().size());
            assertEquals(3, art.compile("shrine_tail_sweep_sigil").style().planes().size());
        }
    }

    @Test
    public void allSpawnEggsHaveItemModelsAndValidEyeHeights() throws IOException {
        for (var tab : CreativeCatalog.load()) {
            for (String item : tab.items()) {
                if (item.endsWith("_spawn_egg")) {
                    String path = "/assets/solarion/models/item/" + item + ".json";
                    assertNotNull("Missing spawn egg model: " + path, getClass().getResource(path));
                }
            }
        }
        var cfg = ShrineMobsRules.DATA;
        assertTrue(cfg.oni().eyeHeight() >= 0.5f && cfg.oni().eyeHeight() < cfg.oni().height());
        assertTrue(cfg.tengu().eyeHeight() >= 0.5f && cfg.tengu().eyeHeight() < cfg.tengu().height());
        assertTrue(cfg.kappa().eyeHeight() >= 0.5f && cfg.kappa().eyeHeight() < cfg.kappa().height());
        assertTrue(cfg.lantern().eyeHeight() >= 0.5f && cfg.lantern().eyeHeight() < cfg.lantern().height());
        assertTrue(cfg.umbrella().eyeHeight() >= 0.5f && cfg.umbrella().eyeHeight() < cfg.umbrella().height());
        assertTrue(cfg.oneEye().eyeHeight() >= 0.5f && cfg.oneEye().eyeHeight() < cfg.oneEye().height());
        assertTrue(cfg.nineTails().eyeHeight() >= 0.5f && cfg.nineTails().eyeHeight() < cfg.nineTails().height());
    }
}
