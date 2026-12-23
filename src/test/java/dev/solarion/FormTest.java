package dev.solarion;

import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

public class FormTest {
    @Test
    public void affinityScalesAndCapsEachEffect() {
        var base = new FormConfig.Skill(6, 3, 8, 30);
        assertEquals(base, base.scale(0, .05, .02, .03, 1));
        var scaled = base.scale(10, .05, .02, .03, 1);
        assertEquals(9, scaled.damage(), .00001);
        assertEquals(3.6, scaled.range(), .00001);
        assertEquals(7, scaled.mana());
        assertEquals(24, scaled.delay());
        assertEquals(new FormConfig.Skill(12, 6, 4, 15), base.scale(100, .05, .02, .03, 1));
    }

    @Test
    public void cooldownsAreIndependentAndDoNotExtendTheForm() {
        var id = UUID.randomUUID();
        var slots=new java.util.ArrayList<Form.Slot>();
        slots.add(new Form.Slot("claw",2,0,12,312));
        slots.add(new Form.Slot("ray",3,8,30,331));
        var started = new Form.View(id,UUID.randomUUID(),"solarion:star_spirit",900,600,slots,0,100,"",0,0,true);
        slots.clear();
        assertEquals(312,started.slots().get(0).ready());
        assertEquals(331,started.slots().get(1).ready());
        assertEquals(900,started.end());
    }

    @Test
    public void spellSharesManaButPreservesWandAndGuide() {
        var state = new MagicState(false, 8, Ability.POLLEN_HEAL, 10, 20);
        assertEquals(new MagicState(false, 0, Ability.POLLEN_HEAL, 10, 20), state.spendForm(8));
        assertThrows(IllegalStateException.class, () -> state.spendForm(9));
    }

    @Test public void registeredDefinitionFilesCoverVariableSlots() {
        var star=FormDefinitions.read("/solarion-star-form.json",FormDefinitions.Spec.class);
        assertEquals(2,star.skills().size());
        var fixtures=FormDefinitions.read("/solarion-form-test-definitions.json",FormDefinitions.Spec[].class);
        assertEquals(java.util.List.of(1,3,5,12),java.util.Arrays.stream(fixtures).map(f->f.skills().size()).toList());
        for(var fixture:fixtures) {
            int count=fixture.skills().size();
            int selected=0;
            for(int i=0;i<count;i++) {
                int visible=Math.min(4,count);
                int first=FormDefinitions.firstVisible(selected,visible,count);
                assertTrue(first<=selected && selected<first+visible);
                selected=FormDefinitions.wrap(selected,1,count);
            }
            assertEquals(0,selected);
            assertEquals(count-1,FormDefinitions.wrap(selected,-1,count));
        }
        assertFalse(fixtures[2].removable());
        assertEquals("minecraft:amethyst_shard",fixtures[2].gauge().consumable());
        assertEquals(.25,fixtures[2].parts().get(0).value(),0);
    }
}
