package dev.solarion;

import net.minecraft.resources.ResourceLocation;
import org.junit.Test;
import javax.imageio.ImageIO;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;

public class AbilityUiTest {
    private static AbilityUi load() throws IOException {
        try (var reader=new InputStreamReader(AbilityUiTest.class.getResourceAsStream(
                "/assets/solarion/ability_ui.json"),StandardCharsets.UTF_8)) {
            return AbilityUi.read(reader);
        }
    }

    @Test public void eachAbilityHasItsOwnSprite() throws IOException {
        var ui=load();
        for (var entry:Map.of("galaxia",List.of("dark_nebula","wave_star","cosmic_rupture"),
                              "agra_staff",List.of("barrage","beam","ward"),
                              "butterfly_wand",List.of("arrow","heal"),
                              "volcano_magma_blade",List.of("arms_rain","forge_buff"),
                              "sword_grimoire",List.of("sword_grimoire_iron","sword_grimoire_gold","sword_grimoire_diamond"),
                              "star_chart_grimoire",List.of("star_constellation","star_turret","star_blink"),
                              "chain_grimoire",List.of("chain_bind","chain_page_press","chain_sweep"),
                              "codex_grimoire",List.of("codex_mana_circle","codex_echo","codex_cleanse_ward")).entrySet()) {
            var theme=ui.items().get(ResourceLocation.tryParse("solarion:"+entry.getKey()));
            assertNotNull(theme);
            assertNotEquals(theme.motif(),theme.selected());
            checkSprite(theme.motif(),40);
            checkSprite(theme.selected(),40);
            var sprites=new HashSet<ResourceLocation>();
            for (String id:entry.getValue()) {
                assertTrue(sprites.add(theme.icons().get(id)));
                checkSprite(theme.icons().get(id),24);
            }
        }
    }

    private static void checkSprite(ResourceLocation path,int size) throws IOException {
        try (var stream=AbilityUiTest.class.getResourceAsStream("/assets/"+path.getNamespace()+"/"+path.getPath())) {
            assertNotNull(stream);
            var image=ImageIO.read(stream);
            assertEquals(size,image.getWidth());
            assertEquals(size,image.getHeight());
            assertTrue(image.getColorModel().hasAlpha());
        }
    }

    @Test public void windowTracksSelectionWithoutDuplicateSlots() throws IOException {
        var layout=load().layout();
        for (int total=1;total<=32;total++) for (int i=0;i<total;i++) {
            var window=layout.window(total,i);
            assertEquals(Math.min(total,3),window.count());
            assertTrue(window.first()>=0 && window.first()<=i);
            assertTrue(window.first()+window.count()>i && window.first()+window.count()<=total);
            assertTrue(window.inset()>=0);
            assertTrue(window.inset()+layout.selected()+(window.count()-1)*(layout.gap()+layout.cell())<=layout.width());
        }
    }
}
