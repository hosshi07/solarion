package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import static dev.solarion.Ability.*;
import static org.junit.Assert.*;

public class MagicStateTest {
    private final MagicState fresh = MagicState.load(new CompoundTag(), 30);

    @Test
    public void stageZeroSaveIsPreservedAndGuideIsRemembered() {
        var root = new CompoundTag();
        var old = new CompoundTag();
        old.putInt("mp", 12);
        root.put("solarion", old.copy());
        assertEquals(fresh, MagicState.load(root, 30));
        assertFalse(fresh.guided());
        assertEquals(LIGHT_ARROW, fresh.selected());
        var updated = fresh.start().cycle(false).spend(100, 8, 60);
        updated.save(root);
        assertEquals(old, root.getCompound("solarion"));
        assertEquals(updated, MagicState.load(root.copy(), 30));
        assertEquals(10, MagicState.load(root, 10).mana());
    }

    @Test
    public void timersRemainIndependentAcrossSwitches() {
        var shot = fresh.start().spend(10, 4, 12);
        assertTrue(shot.coolingDown(21));
        assertFalse(shot.coolingDown(22));
        var other = shot.cycle(false);
        assertEquals(POLLEN_HEAL, other.selected());
        assertFalse(other.coolingDown(11));
        var healed = other.spend(11, 8, 60);
        assertEquals(18, healed.mana());
        assertTrue(healed.cycle(true).coolingDown(21));
        assertFalse(healed.cycle(true).coolingDown(22));
        assertTrue(healed.coolingDown(70));
        assertFalse(healed.coolingDown(71));
    }

    @Test
    public void displayKeepsBothCooldownsWhileCycling() {
        var display = new MagicState.Display(POLLEN_HEAL, 18, 30, 22, 71);
        assertEquals(71, display.ready(display.selected()));
        assertEquals(22, display.ready(display.selected().cycle(true)));
        assertEquals(22, display.ready(display.selected().cycle(false)));
    }

    @Test
    public void rejectLockedAndUnaffordableCastsAndCapRegeneration() {
        assertThrows(IllegalStateException.class, () -> fresh.spend(0, 4, 1));
        var spent = fresh.start().spend(0, 30, 5);
        assertThrows(IllegalStateException.class, () -> spent.spend(5, 1, 1));
        assertThrows(IllegalStateException.class, () -> spent.spend(4, 0, 1));
        assertEquals(1, spent.recharge(1, 30).mana());
        assertEquals(30, spent.recharge(40, 30).mana());
    }
}
