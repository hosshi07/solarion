package dev.solarion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.*;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
final class SpellVisuals {
    static CompoundTag state=new CompoundTag();
    private record Sample(SpellCasting.Frame frame,long tick) {}
    private static final Map<Integer,Sample> frames=new HashMap<>();

    static void receive(SpellCasting.Frame frame){
        var level=Minecraft.getInstance().level;
        if(level==null) return;
        PixelFx.receive(frame);
        if(frame.hp()==0 && frame.shapes().isEmpty()) frames.remove(frame.owner());
        else frames.put(frame.owner(),new Sample(frame,level.getGameTime()));
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        frames.clear();
        PixelFx.clear();
        state=new CompoundTag();
    }
    static SpellCasting.Frame ward(){
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null) return null;
        var sample=frames.get(mc.player.getId());
        if(sample!=null && sample.frame.hp()>0 && Math.abs(mc.level.getGameTime()-sample.tick)<=4) return sample.frame;
        var antares=AstralWeapons.clientWardFor(mc.player);
        if(antares!=null && antares.hp()>0)
            return new SpellCasting.Frame(mc.player.getId(),antares.hp(),antares.capacity(),0xFF7A28,List.of());
        return null;
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || frames.isEmpty() && PixelFx.empty()) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null) return;
        long now=mc.level.getGameTime();
        frames.values().removeIf(v->Math.abs(now-v.tick)>4);
        if(frames.isEmpty() && PixelFx.empty()) return;
        var camera=event.getCamera();
        var pose=event.getPoseStack();
        pose.pushPose();
        var eye=camera.getPosition();
        pose.translate(-eye.x,-eye.y,-eye.z);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var tess=Tesselator.getInstance();
        var buf=tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        var mesh=new Mesh(buf,pose.last().pose(),eye,(now%2400+event.getPartialTick())*Math.PI/60);
        for(var sample:frames.values()) {
            var frame=sample.frame;
            var owner=mc.level.getEntity(frame.owner());
            if(owner==null) continue;
            boolean first=owner==camera.getEntity() && mc.options.getCameraType().isFirstPerson();
            if(frame.hp()>0 && !first)
                mesh.barrier(owner.getPosition(event.getPartialTick()).add(0,owner.getBbHeight()/2,0),frame.tint());
            for(var s:frame.shapes()) {
                if(PixelFx.has(s.visual())) continue;
                var axis=s.end().subtract(s.start()).normalize();
                if(s.kind()==SpellBook.Kind.CIRCLES) {
                    mesh.sigil(first?s.start().add(axis.scale(1.6)):s.start(),axis,s.radius(),s.color());
                } else {
                    var start=s.start();
                    if(s.kind()==SpellBook.Kind.LASER || first && start.distanceToSqr(eye)<.1) {
                        var hand=Vec3.directionFromRotation(0,owner.getYRot()+90);
                        start=start.add(hand.scale(owner instanceof net.minecraft.world.entity.LivingEntity living && living.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT?-.35:.35)).add(0,-.24,0);
                    }
                    mesh.beam(start,s.end(),s.radius(),s.color());
                }
            }
        }
        PixelFx.render(mesh,event.getPartialTick());
        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    record Mesh(BufferBuilder buf,Matrix4f matrix,Vec3 eye,double time) {
        void point(Vec3 p,int color,int alpha){
            buf.vertex(matrix,(float)p.x,(float)p.y,(float)p.z).color(color>>16&255,color>>8&255,color&255,alpha).endVertex();
        }
        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,int alpha){
            point(a,color,alpha);point(b,color,alpha);point(c,color,alpha);point(d,color,alpha);
        }
        void ribbon(Vec3 a,Vec3 b,Vec3 side,int color,int alpha){
            quad(a.add(side),a.subtract(side),b.subtract(side),b.add(side),color,alpha);
        }
        void line(Vec3 a,Vec3 b,double width,int color,int alpha){
            ribbon(a,b,b.subtract(a).cross(eye.subtract(a)).normalize().scale(width),color,alpha);
        }
        void beam(Vec3 a,Vec3 b,double radius,int color){
            var axis=b.subtract(a).normalize();
            var side=axis.cross(Math.abs(axis.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
            for(int i=0;i<4;i++){
                var offset=side.scale(Math.cos(i*Math.PI/4)).add(axis.cross(side).scale(Math.sin(i*Math.PI/4)));
                ribbon(a,b,offset.scale(radius*1.45),color,36);
                ribbon(a,b,offset.scale(radius*.72),color,136);
                ribbon(a,b,offset.scale(radius*.19),0xfff8fc,230);
            }
        }
        void sigil(Vec3 center,Vec3 axis,double radius,int color){
            var u=axis.cross(Math.abs(axis.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize().scale(radius);
            var v=axis.cross(u);
            Vec3[] dots=new Vec3[24];
            for(int i=0;i<24;i++){
                double a=time+i*Math.PI/12;
                dots[i]=u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
            }
            for(int i=0;i<24;i++) {
                var a=dots[i];var b=dots[(i+1)%24];
                quad(center.add(a),center.add(b),center.add(b.scale(.92)),center.add(a.scale(.92)),color,230);
                if(i%4==0) line(center.add(a.scale(.85)),center.add(dots[(i+8)%24].scale(.85)),radius*.024,color,245);
            }
        }
        Vec3 shell(Vec3 center,int ring,int segment){
            double angle=time*.25+(segment+.5*(ring%2))*Math.PI/5;
            double phi=(ring-2)*Math.PI/4;
            return center.add(Math.cos(angle)*Math.cos(phi),1.23*Math.sin(phi),Math.sin(angle)*Math.cos(phi));
        }
        void barrier(Vec3 center,int color){
            for(int j=0;j<4;j++) for(int i=0;i<10;i++){
                var a=shell(center,j,i);var b=shell(center,j,i+1);
                var c=shell(center,j+1,i+1);var d=shell(center,j+1,i);
                quad(a,b,c,d,color,18+(i+j)%2*12);
                line(a,b,.009,color,165);
                line(a,d,.009,color,155);
            }
        }
    }
}
