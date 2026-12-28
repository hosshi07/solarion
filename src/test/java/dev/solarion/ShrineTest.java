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

    @Test public void sharedFloorAndRaisedHall(){
        var points=java.util.stream.IntStream.range(0,10).mapToObj(i->new BlockPos(i,58+i,0)).toList();
        var site=ShrineSite.layout(points,64);
        assertEquals(65,site.chest().getY());
        assertEquals(65,site.hall().getY());
        assertEquals(64,site.boss().getY());
        for(var p:site.shrines())assertEquals(64,p.getY());
        for(var p:site.patrol())assertEquals(64,p.getY());
    }

    @Test public void personalWinsSurviveOfflineRoundsAndLootRule(){
        var actors=new CompoundTag();
        var players=new CompoundTag();
        players.putBoolean("A",true);
        players.putBoolean("B",true);
        actors.put("participants",players);
        AbandonedShrine.reserveWins(actors,true);
        actors=actors.copy();
        AbandonedShrine.reserveWins(actors,true);
        assertEquals(1,actors.getCompound("rewards").getInt("A"));
        players.remove("A");
        actors.put("participants",players);
        AbandonedShrine.reserveWins(actors,true);
        actors.put("participants",players);
        AbandonedShrine.reserveWins(actors,false);
        assertFalse(actors.contains("participants"));
        assertEquals(2,actors.getCompound("rewards").getInt("B"));
        assertEquals(0,actors.getCompound("rewards").getInt("C"));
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
            assertEquals(3,q.remaining());
            assertTrue(q.defeat(2));
            assertEquals(2,q.remaining());
            assertFalse(q.defeat(2));
            assertTrue(q.defeat(0));
            q=reload(q);
            assertTrue(q.sealed());
            assertFalse(q.summon());
            assertEquals(1,q.remaining());
            assertTrue(q.defeat(1));
            assertEquals(0,q.remaining());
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
