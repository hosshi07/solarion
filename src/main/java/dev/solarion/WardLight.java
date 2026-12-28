package dev.solarion;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class WardLight {
    private final VertexConsumer vertices;
    private final Matrix4f pose;
    private final Vec3 eye;
    private final double time;
    private WardLight(RenderLevelStageEvent e,VertexConsumer vertices){
        this.vertices=vertices;
        pose=e.getPoseStack().last().pose();
        eye=e.getCamera().getPosition();
        time=Minecraft.getInstance().level.getGameTime()+e.getPartialTick();
    }
    private void point(Vec3 p,int color,int alpha){
        vertices.vertex(pose,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
                .color(color>>16&255,color>>8&255,color&255,alpha).endVertex();
    }
    private void thread(Vec3 a,Vec3 b,double width,int color,int alpha){
        Vec3 normal=b.subtract(a).cross(eye.subtract(a)).normalize().scale(width);
        point(a.subtract(normal),color,alpha);
        point(a.add(normal),color,alpha);
        point(b.add(normal),color,alpha);
        point(b.subtract(normal),color,alpha);
    }
    private void circle(Vec3 c,double radius,int color,boolean broken){
        int segments=64;
        double angle=time*(broken?-.035:.018);
        Vec3 last=null;
        for(int i=0;i<=segments;i++,angle+=Math.PI*2/segments){
            var p=c.add(Math.cos(angle)*radius,0,Math.sin(angle)*radius);
            if(last!=null && (!broken || i%8<6)){
                thread(last,p,.105,color,52);
                thread(last,p,.037,color,230);
            }
            last=p;
        }
    }
    static int color(int i){return i==0?0xffffac61:i==1?0xff64edff:0xffd2a0ff;}
    private void guide(){
        var tag=Atlas.data;
        if(!tag.contains("lawSite"))return;
        Vec3 center=Vec3.atCenterOf(Atlas.point("lawSite"));
        if(eye.distanceTo(center)>TempleRules.DATA.extent()*2 || Math.abs(eye.y-center.y)>GreatSanctum.maxHeight()+TempleRules.DATA.depth())return;
        var peak=center.add(0,GreatSanctum.maxHeight()+2,0);
        for(int i=0;i<3;i++){
            if(!tag.contains("trial"+i))continue;
            var tablet=Atlas.point("trial"+i);
            Vec3 start=Vec3.atCenterOf(tablet).add(0,1,0);
            Vec3 top=start.add(0,13,0);
            int color=color(i);
            thread(start,top,.16,color,90);
            thread(start,top,.055,color,230);
            circle(top,1.6,color,true);
            thread(top,peak,.14,color,72);
            thread(top,peak,.05,color,230);
            for(int j=0;j<4;j++){
                double t=((time*.005+j*.25)%1);
                thread(top.lerp(peak,t),top.lerp(peak,Math.min(1,t+.04)),.09,0xfff9d1,205);
            }
            if(i==1){
                int step=tag.getInt("lawRunes");
                if(step>=LawTempleContent.CFG.spawner().runeOrder().size())continue;
                Vec3 pad=Vec3.atBottomCenterOf(TempleTrials.rune(tablet,step));
                double r=Adventure.DATA.ringRadius();
                circle(pad.add(0,.12,0),r,color,false);
                circle(pad.add(0,.25+.1*Math.sin(time*.1),0),r*.81,0xfff7bd,true);
                circle(pad.add(0,.3+1.65*(time%35)/35,0),r*.94,color,true);
                thread(pad,pad.add(0,4,0),.065,color,210);
                var pointer=pad.add(0,3.25+Math.sin(time*.13)*.2,0);
                for(int side:new int[]{-1,1}){
                    thread(pointer,pointer.add(.46*side,.48,0),.075,0xfff7bd,245);
                    thread(pointer,pointer.add(0,.48,.46*side),.075,0xfff7bd,245);
                }
            }
        }
    }
    private void face(double distance,Vec3 origin,Vec3 u,Vec3 v,double width,double height){
        double reach=Adventure.DATA.barrierView();
        if(distance>=reach)return;
        Vec3 local=eye.subtract(origin);
        double x=local.dot(u),y=local.dot(v);
        int alpha=(int)(180*(1-distance/reach));
        for(int a=(int)Math.max(0,x-reach);a<Math.min(width,x+reach);a++)
            for(int b=(int)Math.max(0,y-reach);b<Math.min(height,y+reach);b++){
                double f=1-Math.hypot(a+.5-x,b+.5-y)/reach;
                if(f<=0)continue;
                int opacity=(int)(alpha*f);
                Vec3 p=origin.add(u.scale(a)).add(v.scale(b));
                var l=p.add(v.scale(.5));var r=l.add(u);
                var bottom=p.add(u.scale(.5));var top=bottom.add(v);
                thread(l,top,.017,0xffda80,opacity);
                thread(top,r,.017,0xffda80,opacity);
                thread(bottom,l,.017,0xffda80,opacity);
                thread(bottom,r,.017,0xffda80,opacity);
                point(l,0x85bfff,opacity/4);point(top,0x85bfff,opacity/4);
                point(r,0x85bfff,opacity/4);point(bottom,0x85bfff,opacity/4);
            }
    }
    private void barrier(AABB b){
        Vec3 x=new Vec3(1,0,0),y=new Vec3(0,1,0),z=new Vec3(0,0,1);
        for(double a:new double[]{b.minX,b.maxX})face(Math.abs(eye.x-a),new Vec3(a,b.minY,b.minZ),z,y,b.getZsize(),b.getYsize());
        for(double a:new double[]{b.minY,b.maxY})face(Math.abs(eye.y-a),new Vec3(b.minX,a,b.minZ),x,z,b.getXsize(),b.getZsize());
        for(double a:new double[]{b.minZ,b.maxZ})face(Math.abs(eye.z-a),new Vec3(b.minX,b.minY,a),x,y,b.getXsize(),b.getYsize());
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || !Atlas.home())return;
        var mc=Minecraft.getInstance();
        if(mc.player==null)return;
        var box=Wards.client(mc.player);
        if(box==null && !Atlas.data.contains("lawSite"))return;
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.lightning();
        var fx=new WardLight(e,buffers.getBuffer(type));
        fx.guide();
        if(box!=null)fx.barrier(box);
        buffers.endBatch(type);
    }
}
