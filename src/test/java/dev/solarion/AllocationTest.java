package dev.solarion;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class AllocationTest {
    final Allocation rules=Allocation.DATA;

    @Test public void escalatingCostsAreIndependentAndBothLimitsAreEnforced(){
        var tag=new CompoundTag();
        for(int i=1;i<=3;i++){
            var plan=rules.plan(tag,rules.weapon(),0);
            assertEquals(i,plan.materials().get("solarion:forged_ember_ingot").intValue());
            assertEquals(i*2,plan.materials().get("solarion:magma_beast_fang").intValue());
            tag=Allocation.apply(tag,plan,0);
        }
        assertEquals(.24,rules.bonus(tag,"attack"),1e-9);
        assertEquals(0,rules.bonus(tag,"ability"),0);
        assertFalse(rules.plan(tag,rules.weapon(),0).allowed(0));
        assertEquals(1,rules.plan(tag,rules.weapon(),1).materials().get(rules.ingot()).intValue());
        for(int i=0;i<2;i++)tag=Allocation.apply(tag,rules.plan(tag,rules.weapon(),1),1);
        assertEquals(.16,rules.bonus(tag,"ability"),1e-9);
        assertEquals("max",rules.plan(tag,rules.weapon(),2).error());
    }

    @Test public void oldRankAndTraitsAreRetainedWithoutGrantingExtraMilestones(){
        var old=new CompoundTag();
        old.putInt("rank",1);
        var tag=Allocation.apply(old,rules.plan(old,rules.armor(),2),2);
        assertEquals(old,Allocation.legacy(tag));
        assertEquals(2,UpgradeRules.rank(tag));
        assertEquals(4,rules.bonus(tag,"hp"),0);
        assertFalse(rules.plan(tag,List.of("attack"),1).allowed(1));
        assertFalse(rules.plan(tag,List.of(),0).allowed(0));
        assertEquals(List.of("armor","defense","hp","mp","regen"),rules.armor());
    }
}
