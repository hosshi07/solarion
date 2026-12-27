package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class ShrineTest {
    private static ShrineCycle reload(ShrineCycle cycle){
        var tag=new CompoundTag();
        cycle.save(tag);
        return new ShrineCycle(tag);
    }

    @Test public void orderIndependentSingleEncounterAndClaim(){
        var q=new ShrineCycle(new CompoundTag());
        long now=123;
        for(int round=0;round<2;round++){
            assertTrue(q.sealed());
            assertFalse(q.enter());
            assertFalse(q.victory());
            assertFalse(q.defeat(-1));
            assertFalse(q.defeat(3));
            assertTrue(q.defeat(2));
            assertFalse(q.defeat(2));
            assertTrue(q.defeat(0));
            q=reload(q);
            assertTrue(q.sealed());
            assertFalse(q.summon());
            assertTrue(q.defeat(1));
            assertFalse(q.sealed());
            assertFalse(q.enter());
            assertFalse(q.claim(round,now));
            assertTrue(q.summon());
            q=reload(q);
            assertFalse(q.summon());
            assertTrue(q.fighting());
            assertFalse(q.available());
            assertTrue(q.victory());
            assertFalse(q.victory());
            q=reload(q);
            assertTrue(q.enter());
            assertTrue(q.available());
            assertFalse(q.reset(Long.MAX_VALUE));
            assertFalse(q.claim(round-1,now));
            assertTrue(q.claim(round,now));
            q=reload(q);
            assertFalse(q.claim(round,now));
            now+=ShrineRules.DATA.revivalTicks();
            assertFalse(q.reset(now-1));
            assertTrue(q.reset(now));
            assertFalse(q.reset(now));
            q=reload(q);
            assertEquals(round+1,q.round());
        }
    }

    @Test public void candidatesStayNearOriginalSpawn(){
        var r=ShrineRules.DATA;
        var spawn=new BlockPos(-127,80,251);
        for(int i=0;i<r.attempts();i++){
            var c=r.candidate(spawn,637,i);
            double distance=Math.sqrt(c.distSqr(spawn));
            assertTrue(distance>=r.minDistance() && distance<=r.maxDistance());
            assertEquals(c,r.candidate(spawn,637,i));
        }
    }
}
