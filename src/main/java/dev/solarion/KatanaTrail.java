package dev.solarion;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Camera-independent, world-space steel facets for the iai dash and strike. */
final class KatanaTrail {
    private static final Map<Integer,KatanaTrail> ACTIVE=new HashMap<>();
    private static final int SPINE=0x314665, STEEL=0x7296ba, SILVER=0xc6e4f6, EDGE=0xf6ffff;
    private final AbstractClientPlayer player;
    private final Vec3 start,forward,right;
    private Vec3 center;
    private int strikeTick;

    private KatanaTrail(AbstractClientPlayer p) {
        player=p;
        start=p.position();
        forward=Vec3.directionFromRotation(0,p.getYRot()).normalize();
        right=new Vec3(-forward.z,0,forward.x);
    }

    static void sync(AbstractClientPlayer p,Katana.Visual state) {
        if (state.drawn() && state.stage()>0) ACTIVE.put(p.getId(),new KatanaTrail(p));
        else if (state.finishing()) {
            var fx=ACTIVE.computeIfAbsent(p.getId(),id->new KatanaTrail(p));
            fx.strikeTick=p.tickCount-state.elapsed();
            fx.center=p.position().add(0,p.getBbHeight()*.765,0);
        } else ACTIVE.remove(p.getId());
    }

    static void clear() { ACTIVE.clear(); }
    static boolean empty() { return ACTIVE.isEmpty(); }

    static void render(SpellVisuals.Mesh mesh,float partial) {
        var level=Minecraft.getInstance().level;
        ACTIVE.values().removeIf(fx -> {
            var p=fx.player;
            if (level!=p.level() || p.isRemoved() || !p.isAlive() || !p.getMainHandItem().is(Magic.IRON_KATANA.get())) return true;
            if (p.isInvisibleTo(Minecraft.getInstance().player)) return true;
            if (fx.center==null) fx.dash(mesh,p.getPosition(partial));
            else {
                float age=p.tickCount-fx.strikeTick+partial;
                var finish=KatanaRules.IRON.finish();
                float time=age/(finish.drawTicks()+finish.cutTicks()+finish.turnTicks());
                if (time>=1) return true;
                fx.slash(mesh,time);
            }
            return false;
        });
    }

    private void dash(SpellVisuals.Mesh mesh,Vec3 end) {
        double length=Math.min(2.6,Math.max(0,end.subtract(start).dot(forward)));
        if (length<.05) return;
        for (int side=-1;side<=1;side+=2) {
            Vec3 tip=end.add(right.scale(.34*side)).add(0,.48,0);
            Vec3 tail=tip.subtract(forward.scale(length)).add(right.scale(side*.14)).add(0,-.23,0);
            Vec3 ridge=tip.add(0,.042,0);
            mesh.tri(tip,ridge,tail,STEEL,174);
            mesh.line(tip,tail,.009,SILVER,225);
            mesh.line(ridge,ridge.lerp(tail,.53).add(0,.045,0),.005,EDGE,205);
        }
    }

    private Vec3 arc(double t,double radius,double height) {
        double angle=(.5-t)*Math.PI;
        return center.add(forward.scale(Math.cos(angle)*radius))
                .add(right.scale(Math.sin(angle)*radius)).add(0,height+.26*(t-.5),0);
    }

    private void slash(SpellVisuals.Mesh mesh,float time) {
        double head=Math.min(1,time*2.1);
        double fade=1-Mth.clamp((time-.44)/.56,0,1);
        double radius=KatanaRules.IRON.radius()*(.63+.12*time);
        int alpha=(int)(255*fade);
        // A dark back, alternating bevels, a polished silver band and a razor edge.
        // Taper the cross-section at both ends and expose it progressively with the swing.
        int count=64;
        for(int i=0;i<count;i++) {
            double a=i/(double)count,b=Math.min(head,(i+1.)/count);
            if (a>=b) break;
            double wa=Math.sin(Math.PI*a)*(.4+.6*fade),wb=Math.sin(Math.PI*b)*(.4+.6*fade);
            Vec3 edgeA=arc(a,radius,0),edgeB=arc(b,radius,0);
            Vec3 ridgeA=arc(a,radius-wa*.15,wa*.055),ridgeB=arc(b,radius-wb*.15,wb*.055);
            Vec3 backA=arc(a,radius-wa*.29,wa*.06),backB=arc(b,radius-wb*.29,wb*.06);
            mesh.quad(backA,backB,ridgeB,ridgeA,SPINE,alpha*3/4);
            mesh.tri(ridgeA,backB,ridgeB,STEEL,alpha*3/4);
            mesh.quad(ridgeA,ridgeB,edgeB,edgeA,i%7==0?EDGE:SILVER,alpha*4/5);
            mesh.line(edgeA,edgeB,.019*wa,EDGE,alpha);
            mesh.line(backA,backB,.008*wa,STEEL,alpha);
            if (i%9<7) mesh.line(arc(a,radius+.17,-.092*wa),arc(b,radius+.17,-.092*wb),.008*wa,SILVER,alpha*3/4);
        }
        // Thin, tumbling flakes eject from the cutting edge with a warm reflection.
        for(int i=0;i<32;i++) {
            double t=(i+.5)/32,age=time-t/2.1;
            if(age<0 || age>.53) continue;
            double lift=.33+.68*Math.sin(i*13.4);
            var pos=arc(t,radius+age*.8,age*lift-age*age*.62);
            var axis=right.scale(.065*Math.cos(i*2.4+age*6)).add(0,.055*Math.sin(i*2.4+age*6),0);
            int light=(int)(alpha*(1-age/.53));
            mesh.tri(pos.add(axis),pos.subtract(axis),pos.add(0,.024,.014),i%4==0?0xffcf78:EDGE,light);
        }
        double shine=Math.max(0,1-Math.abs(time-.31)*6);
        if (shine>0) {
            var at=arc(.5,radius,0);
            var up=new Vec3(0,.24*shine,0);
            var across=right.scale(.46*shine);
            mesh.line(at.subtract(up),at.add(up),.009,EDGE,(int)(shine*255));
            mesh.line(at.subtract(across),at.add(across),.016,EDGE,(int)(shine*255));
        }
    }
}
