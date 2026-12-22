package dev.solarion;

import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import javax.imageio.ImageIO;
import static org.junit.Assert.*;

public class PetalsTest {
    @Test public void petalGoalAndBladeAreSeparateAndPersonal() {
        var a=new CompoundTag();
        var b=new CompoundTag();
        assertTrue(CraftJournal.discover(a,"solarion:guardian_core"));
        assertFalse(CraftJournal.discover(a,"solarion:guardian_core"));
        assertEquals(Set.of("solarion:red_flower_blade"),a.getCompound(CraftJournal.RECIPES).getAllKeys());
        assertFalse(a.getBoolean("caveGoal"));
        CraftJournal.discover(b,"solarion:guiding_petal");
        assertFalse(b.getBoolean("caveGoal"));
        assertTrue(Navigation.revealCave(b));
        var saved=b.copy();
        assertFalse(Navigation.revealCave(b));
        CraftJournal.discover(b,"solarion:guiding_petal");
        assertTrue(b.getBoolean("caveGoal"));
        assertEquals(saved,b);
        assertFalse(b.contains(CraftJournal.RECIPES));
        assertFalse(a.getBoolean("caveGoal"));
    }

    @Test public void coneAndNatureScaling() {
        var rules=PetalRules.DATA;
        assertTrue(rules.inside(Math.cos(Math.toRadians(49))));
        assertFalse(rules.inside(Math.cos(Math.toRadians(51))));
        assertFalse(rules.inside(-1));
        assertEquals(6,rules.damage(0),0);
        assertTrue(rules.damage(10)>rules.damage(0));
        assertEquals(40,rules.duration(0,false));
        assertTrue(rules.duration(10,false)>rules.duration(0,false));
        assertTrue(rules.duration(10,true)<rules.duration(10,false));
    }

    @Test public void repeatChanceComesFromTheEncounterData() throws Exception {
        try (var in=getClass().getResourceAsStream("/data/solarion/solarion_encounters/progression.json")) {
            var boss=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonObject("bosses").getAsJsonObject("solarion:flower_guardian");
            var reward=new Encounters.Boss(boss.get("cap").getAsInt(),boss.get("chance").getAsDouble());
            assertTrue(reward.drops(.01999));
            assertFalse(reward.drops(.02));
        }
    }

    @Test public void everySkillHasDistinctArtwork() throws Exception {
        try (var in=getClass().getResourceAsStream("/assets/solarion/textures/gui/passives.png")) {
            var image=ImageIO.read(in);
            var seen=new java.util.HashSet<String>();
            for (var node:Growth.Node.values()) {
                int i=node.ordinal();
                int[] pixels=image.getRGB(i%6*24,i/6*24,24,24,null,0,24);
                assertTrue(node.name(),java.util.Arrays.stream(pixels).anyMatch(x->(x>>>24)>0));
                assertTrue(node.name(),seen.add(java.util.Arrays.toString(pixels)));
            }
        }
    }
}
