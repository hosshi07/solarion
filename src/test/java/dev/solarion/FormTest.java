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
        var started = new Form.View(id, 900, 600, 0, 0);
        assertEquals(new Form.View(id, 900, 600, 312, 331), started.cast(false, 312).cast(true, 331));
    }

    @Test
    public void spellSharesManaButPreservesWandAndGuide() {
        var state = new MagicState(false, 8, Ability.POLLEN_HEAL, 10, 20);
        assertEquals(new MagicState(false, 0, Ability.POLLEN_HEAL, 10, 20), state.spendForm(8));
        assertThrows(IllegalStateException.class, () -> state.spendForm(9));
    }
}
