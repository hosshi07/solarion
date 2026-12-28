package dev.solarion;

import java.util.*;
import net.minecraft.world.phys.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class AdventureTest {
    @Test public void awardCurveAndCap(){
        var curve=Adventure.DATA;
        assertEquals(8,curve.reward(8,false));
        assertEquals(22,curve.reward(720,false));
        assertEquals(55,curve.reward(225,true));
        assertEquals(75,curve.reward(1000,true));
        var old=new PlayerData(30,9000,42,4,3,1,2,3,4,Map.of(),List.of());
        var limited=old.limitBank(30,25);
        assertEquals(749,limited.experience());
        assertEquals(42,limited.points());
        assertEquals(30,limited.level());
        var next=Growth.advance(limited.gainExperience(curve.reward(450,true)),25,2,10,40);
        assertEquals(33,next.level());
        assertSame(next,next.limitBank(40,25));
    }
    @Test public void wardInterceptsRangedAttacksAndAllowsParallelPaths(){
        var area=new AABB(-2,0,-2,2,6,2);
        assertTrue(Wards.crosses(area,new Vec3(-4,3,0),new Vec3(4,3,0)));
        assertTrue(Wards.crosses(area,new Vec3(0,7,0),new Vec3(0,1,0)));
        assertFalse(Wards.crosses(area,new Vec3(-4,3,4),new Vec3(4,3,4)));
        assertFalse(Wards.crosses(null,Vec3.ZERO,Vec3.ZERO));
    }
}
