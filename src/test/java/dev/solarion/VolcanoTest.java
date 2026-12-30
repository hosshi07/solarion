package dev.solarion;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class VolcanoTest {
    @Test public void onlyOrdinaryEnemiesReturnOnATimer(){
        var boss=new VolcanoRules.Anchor(BlockPos.ZERO,0,true);
        var ordinary=new VolcanoRules.Anchor(BlockPos.ZERO,0,false);
        var entry=new CompoundTag();
        assertTrue(boss.available(entry,0));
        entry.putFloat("hp",22);
        assertTrue(boss.available(entry,5000));
        entry.remove("hp");
        entry.putLong("next",600);
        assertFalse(boss.available(entry,599));
        assertFalse(boss.available(entry,600));
        assertFalse(boss.available(entry,Long.MAX_VALUE));
        assertFalse(ordinary.available(entry,599));
        assertTrue(ordinary.available(entry,600));
        entry.remove("next");
        entry.putBoolean("defeated",true);
        assertFalse(boss.available(entry.copy(),Long.MAX_VALUE));
    }

    @Test public void randomLocationsStayOnTheirOwnFloor(){
        var r=VolcanoRules.DATA;
        var center=r.center(r.originX(),r.originZ());
        var random=net.minecraft.util.RandomSource.create(1234L);
        var slots=r.encounters(center);
        assertEquals(r.anchors(center).size()+3*r.deckCount(),slots.size());
        var keys=new HashSet<BlockPos>();
        for(var slot:slots){
            assertTrue(keys.add(slot.floor()));
            var sites=new HashSet<BlockPos>();
            for(int attempt=0;attempt<100;attempt++){
                var p=r.candidate(slot,center,random);
                sites.add(p);
                int dx=p.getX()-center.getX(),dz=p.getZ()-center.getZ();
                int landing=r.guardian(center,slot.layer()).getY();
                if(r.deck(slot,center)){
                    assertEquals(landing-(slot.layer()<2?1:0),p.getY());
                    assertTrue(Math.hypot(dx,dz)>r.lavaRadius()+1);
                    assertTrue(Math.hypot(dx,dz)<r.shaft()-r.width());
                }else if(slot.boss()){
                    assertTrue(p.getY()==landing || slot.layer()<2 && p.getY()==landing-1);
                }else assertEquals(r.path(dx,dz,slot.layer()),p.getY());
            }
            assertTrue(sites.size()>1);
        }
    }

    @Test public void gatesAndCheckpointsArePersonalAndReplaySafe(){
        var player=new CompoundTag();
        var visitor=new CompoundTag();
        var r=VolcanoRules.DATA;
        var center=r.center(0,0);
        for(int i=0;i<3;i++){
            var base=r.guardian(center,i);
            assertTrue(ForgeProgress.canEnter(player,i));
            assertFalse(ForgeProgress.canEnter(player,i+1));
            ForgeProgress.checkpoint(player,i,base);
            assertNull(ForgeProgress.arena(player,i));
            assertTrue(ForgeProgress.complete(player,i));
            ForgeProgress.checkpoint(player,i,base);
            player=player.copy();
            for(int j=0;j<=i;j++){
                assertTrue(ForgeProgress.canEnter(player,j));
                assertFalse(ForgeProgress.complete(player,j));
                assertEquals(r.guardian(center,j),ForgeProgress.arena(player,j));
                assertNull(ForgeProgress.arena(visitor,j));
            }
            assertEquals(i+1,ForgeProgress.stage(player));
            assertFalse(ForgeProgress.canEnter(visitor,1));
        }
    }

    @Test public void upgradeCostsAndMilestonesFollowData(){
        var r=ForgingRules.DATA;
        var tracks=UpgradeRules.DATA.tracks();
        for(var steps:tracks.values()){
            assertFalse(steps.isEmpty());
            for(var step:steps)assertFalse(step.materials().isEmpty());
        }
        for(var gear:r.recipes().keySet())
            assertNotNull(getClass().getResource("/assets/solarion/models/item/"+gear+".json"));
        assertTrue(tracks.get("magic").get(1).choices().containsAll(java.util.List.of("range","cooldown","mana_cost")));
        assertFalse(tracks.get("armor").get(1).choices().contains("mana_cost"));
    }

    @Test public void forgePhasesKeepAnEvadeWindow(){
        for(var b:ForgingRules.DATA.battles()){
            assertTrue(b.fastWindup()>0 && b.fastWindup()<b.windup());
            assertTrue(b.fastDelay()<b.delay());
            assertTrue(b.first()>0 && b.shards()>0);
        }
        assertThrows(IllegalArgumentException.class,()->new ForgingRules.Battle(.5,10,11,5,3,5,2,100,1,1));
    }

    @Test public void orderedPersonalUnlocksSurviveCopy(){
        var a=new CompoundTag();
        var b=new CompoundTag();
        assertFalse(ForgeProgress.complete(a,2));
        assertTrue(ForgeProgress.complete(a,0));
        assertFalse(ForgeProgress.complete(a,0));
        a=a.copy();
        assertTrue(ForgeProgress.complete(a,1));
        assertFalse(a.getCompound(ForgeProgress.KEY).getBoolean("equipmentUpgrade"));
        assertTrue(ForgeProgress.complete(a,2));
        assertFalse(ForgeProgress.complete(a,2));
        for(var name:new String[]{"equipmentUpgrade","statUpgrade","traitSelection","volcanoEquipment"})
            assertTrue(a.getCompound(ForgeProgress.KEY).getBoolean(name));
        assertEquals(0,ForgeProgress.stage(b));
    }

    @Test public void anchorsStaySeparateAndMeetTheSpiral(){
        var r=VolcanoRules.DATA;
        var center=r.center(r.originX()-r.spacing(),r.originZ()-r.spacing());
        var positions=new HashSet<BlockPos>();
        int guards=0;
        for(var a:r.anchors(center)){
            var pos=a.floor();
            assertTrue(positions.add(pos));
            assertEquals(center,r.center(pos.getX(),pos.getZ()));
            if(a.boss()){
                assertEquals(guards++,a.layer());
                assertEquals(r.entrance()-(a.layer()+1)*r.drop(),pos.getY());
            }else{
                assertEquals(pos.getY(),r.path(pos.getX()-center.getX(),pos.getZ()-center.getZ(),a.layer()));
            }
        }
        assertEquals(3,guards);
        assertEquals(r.layers().stream().mapToInt(VolcanoRules.Layer::count).sum()+3,positions.size());
    }

    @Test public void gateIsAtTheTopLandingEvenInNegativeRegions(){
        var r=VolcanoRules.DATA;
        for(int i=-2;i<=2;i++){
            var center=r.center(r.originX()+i*r.spacing(),r.originZ()-r.spacing());
            var gate=r.gateway(center.getX(),center.getZ());
            assertEquals(gate,r.gateway(gate.getX(),gate.getZ()));
            assertEquals(r.entrance()+1,gate.getY());
            assertEquals(r.shaft()-r.width()/2,gate.getX()-center.getX());
            assertEquals(center.getZ(),gate.getZ());
        }
    }

    @Test public void warpActionCannotReplaceTheSelectedRoute(){
        var chart=new CompoundTag();
        Navigation.toggle(chart,PlayerSync.Route.VOLCANO);
        Navigation.toggle(chart,PlayerSync.Route.VOLCANO_WARP);
        assertEquals("VOLCANO",chart.getString("route"));
        Navigation.toggle(chart,PlayerSync.Route.VOLCANO);
        assertFalse(chart.contains("route"));
    }

    @Test public void continuousDescentFromEastRimToFurnace(){
        var r=VolcanoRules.DATA;
        int last=r.foot();
        for(int x=r.radius();x>=r.shaft();x--){
            int y=r.ramp(x);
            assertTrue(y>=last && y<=last+1);
            last=y;
        }
        assertEquals(r.entrance(),last);
        for(int lap=0;lap<3;lap++)for(int i=0;i<720;i++){
            double angle=Math.PI*i/360;
            int radius=r.shaft()-r.width()/2;
            int x=(int)Math.round(radius*Math.cos(angle)),z=(int)Math.round(radius*Math.sin(angle));
            // Rounding the end of a turn onto Z=0 reaches the next landing at the same X/Z.
            int turn=lap+(i>540 && z==0?1:0);
            int y=turn==3?r.floor():r.path(x,z,turn);
            assertTrue("lap "+lap+" at "+x+","+z+" from "+last+" to "+y,Math.abs(last-y)<=1);
            last=y;
        }
        assertEquals(r.floor(),last);
    }
}
