package dev.solarion;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class FountainLight {
    private final Matrix4f pose;
    private final VertexConsumer mesh;
    private final Vec3 eye;
    private final double t;
    private FountainLight(RenderLevelStageEvent event,VertexConsumer mesh){
        this.pose=event.getPoseStack().last().pose();
        this.mesh=mesh;
        eye=event.getCamera().getPosition();
        t=Minecraft.getInstance().level.getGameTime()+event.getPartialTick();
    }
    private void point(Vec3 p,int tint,int alpha){
        mesh.vertex(pose,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
                .color(tint>>16&255,tint>>8&255,tint&255,alpha).endVertex();
    }
    private void strand(Vec3 a,Vec3 b,int color,double width,int alpha){
        var n=b.subtract(a).cross(eye.subtract(a)).normalize().scale(width);
        point(a.subtract(n),color,alpha);point(a.add(n),color,alpha);
        point(b.add(n),color,alpha);point(b.subtract(n),color,alpha);
    }
    private void jewel(Vec3 p,double r,int tint){
        for(int i=0;i<4;i++){
            double a=i*Math.PI/2+t*.025;
            point(p.add(0,1.8*r,0),0xffecd0,230);
            point(p.add(r*Math.cos(a),0,r*Math.sin(a)),tint,140);
            point(p.add(0,-1.8*r,0),tint,200);
            point(p.add(-r*Math.sin(a),0,r*Math.cos(a)),tint,90);
        }
    }
    private void fountain(Vec3 center){
        for(int i=0;i<8;i++){
            double a=i*Math.PI/4+t*.009;
            Vec3 last=center;
            for(int j=1;j<=24;j++){
                double u=j/24.,r=.2+u*1.17,angle=a+.7*u;
                var p=center.add(r*Math.cos(angle),u*(2.4-3.95*u),r*Math.sin(angle));
                int shine=(int)(85+60*Math.cos(t*.21-u*13+i));
                strand(last,p,0x28afff,.042,shine);
                strand(last,p,0x8fffff,.012,190);
                last=p;
            }
            jewel(center.add(Math.cos(a),.6+.15*Math.sin(t*.06+i),Math.sin(a)),.074,0xffc25d);
        }
    }
    private void canopy(Vec3 a,Vec3 b){
        Vec3 last=a;
        for(int i=1;i<=24;i++){
            double u=i/24.;
            var p=a.lerp(b,u).add(0,-7*u*(1-u),0);
            strand(last,p,0xffdb80,.018,150);
            if(i%3==0 && i!=24){
                var gem=p.add(0,-.33-.11*Math.sin(t*.05+i),0);
                strand(p,gem,0xffcf7a,.011,170);
                jewel(gem,.135,i%2==0?0x3ddfff:0xff9b45);
            }
            last=p;
        }
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || !Atlas.home() || !Atlas.data.contains("town"))return;
        var w=Minecraft.getInstance().level;
        var c=Atlas.point("town");
        var eye=e.getCamera().getPosition();
        int lane=TownQuarter.CFG.avenue();
        if(!c.closerToCenterThan(eye,TownQuarter.CFG.radius()*2))return;
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=RenderType.lightning();
        var light=new FountainLight(e,buffers.getBuffer(type));
        if(c.closerToCenterThan(eye,lane) && w.getBlockState(c.above(2)).is(Meadow.WARP.get()))
            light.fountain(Vec3.atCenterOf(c.above(2)));
        for(var d:Direction.Plane.HORIZONTAL){
            var x=c.relative(d,lane);
            if(!x.closerToCenterThan(eye,lane+12))continue;
            var l=x.relative(d.getClockWise(),8).above(5).relative(d,4);
            var r=x.relative(d.getCounterClockWise(),8).above(5).relative(d,4);
            if(w.getBlockState(l).is(TradeTownContent.SPIRIT_LIGHT.get()) && w.getBlockState(r).is(TradeTownContent.SPIRIT_LIGHT.get()))
                light.canopy(Vec3.atCenterOf(l),Vec3.atCenterOf(r));
        }
        buffers.endBatch(type);
    }
}
