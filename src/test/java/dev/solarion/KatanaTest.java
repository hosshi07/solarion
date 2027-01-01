package dev.solarion;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;
import static org.junit.Assert.*;

public class KatanaTest {
    private final KatanaRules rules=KatanaRules.IRON;
    private final AABB body=new AABB(-.3,0,-.3,.3,1.8,.3);
    private final Vec3 forward=new Vec3(0,0,1);
    private int charge(int ticks,int mana) {
        return rules.charge(ticks,mana,KatanaRules.Stage::mana);
    }
    @Test public void stagesRespectTimeAndAvailableMana(){
        assertEquals(0,charge(60,7));
        assertEquals(1,charge(0,8));
        assertEquals(1,charge(11,22));
        assertEquals(2,charge(12,14));
        assertEquals(2,charge(27,22));
        assertEquals(3,charge(28,22));
        assertEquals(2,charge(100,21));
        assertEquals(1,charge(100,13));
        assertEquals(3,rules.charge(100,11,s->s.mana()/2));
    }
    @Test public void iaiDrawsOnContactAndSeatsAfterTheWristTurn(){
        var finish=rules.finish();
        assertEquals(0,finish.extension(0),0);
        assertEquals(1,finish.extension(finish.drawTicks()),0);
        int hit=finish.drawTicks()+finish.cutTicks();
        assertEquals(1,finish.sweep(hit),0);
        assertEquals(1,finish.wrist(hit+finish.turnTicks()),0);
        assertEquals(1,finish.extension(hit+finish.turnTicks()),0);
        int aligned=finish.duration()-finish.slideTicks();
        assertEquals(KatanaRules.Finish.SEATED_TIP,finish.extension(aligned),.0001);
        for(int i=aligned;i<finish.duration();i++){
            assertTrue(finish.extension(i+1)<finish.extension(i));
            assertEquals(0,finish.wrist(i),0);
        }
        assertEquals(0,finish.extension(finish.duration()),0);
        assertTrue(finish.duration()<rules.sheatheTicks());
    }
    @Test public void chargedBladeStaysPartiallySheathed(){
        assertTrue(rules.chargeReveal()>0 && rules.chargeReveal()<1);
        assertTrue(rules.dashFovBoost()>=0);
    }
    @Test public void dashIsContinuousAndFinishesExactlyAtRange(){
        for (var stage:rules.stages()) {
            assertTrue(stage.dashTicks()>1);
            assertEquals(0,stage.fraction(0),0);
            double distance=0;
            for(int i=1;i<=stage.dashTicks();i++){
                double step=stage.distance()*(stage.fraction(i)-stage.fraction(i-1));
                assertTrue(step>0 && step<stage.distance());
                distance+=step;
            }
            assertEquals(stage.distance(),distance,1e-6);
            assertEquals(1,stage.fraction(stage.dashTicks()+1),0);
        }
    }
    @Test public void approachLeavesRoomWithoutBackingUpOrCatchingSideTargets(){
        var target=new AABB(-.3,0,4.7,.3,2,5.3);
        double distance=KatanaRules.approach(body,forward,10,rules.standOff(),target);
        assertEquals(rules.standOff(),target.minZ-body.maxZ-distance,.0001);
        assertEquals(0,KatanaRules.approach(body,forward,1,rules.standOff(),target.move(0,0,-4)),0);
        assertEquals(1,KatanaRules.approach(body,forward,1,rules.standOff(),target),0);
        assertEquals(10,KatanaRules.approach(body,forward,10,rules.standOff(),target.move(1,0,0)),0);
    }

    @Test public void diagonalDashRemainsInReachOfWideEnemies(){
        var dir=new Vec3(1,0,1).normalize();
        var target=new AABB(5,0,5,9,6,9);
        double stop=KatanaRules.approach(body,dir,10,rules.standOff(),target);
        var origin=dir.scale(stop).add(0,1,0);
        assertTrue(origin.distanceTo(target.getCenter())>rules.radius());
        assertTrue(origin.distanceTo(KatanaRules.closestPoint(origin,target))<=rules.radius());
    }
    @Test public void thinObstaclesAndHeadHeightStopTheEntireBody(){
        var wall=new AABB(-1,1.7,4,1,2,4.01);
        assertEquals(3.7,KatanaRules.limit(body,forward,10,wall),.0001);
        assertEquals(10,KatanaRules.limit(body,forward,10,new AABB(-2,-1,0,2,0,10)),0);
        assertEquals(10,KatanaRules.limit(body,forward,10,wall.move(2,0,0)),0);
        assertEquals(0,KatanaRules.limit(body,forward,10,new AABB(-1,0,.3,1,2,1)),0);
    }
    @Test public void diagonalDashStopsAtFirstContactRegardlessOfOrder(){
        var direction=new Vec3(1,0,1).normalize();
        var pillar=new AABB(3,0,3,3.01,1,3.01);
        var mob=new AABB(1,0,1,1.4,1.8,1.4);
        double first=KatanaRules.limit(body,direction,10,pillar);
        double second=KatanaRules.limit(body,direction,first,mob);
        assertEquals(.7*Math.sqrt(2),second,.0001);
        assertEquals(second,KatanaRules.limit(body,direction,second,pillar),0);
    }
}
