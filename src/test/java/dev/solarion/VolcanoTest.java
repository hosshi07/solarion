package dev.solarion;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class VolcanoTest {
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
