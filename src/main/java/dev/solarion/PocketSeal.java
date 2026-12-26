package dev.solarion;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class PocketSeal {
    private static final int[] TOP={0xc9ffff,0x55caff,0x87faff,0xc7eaff,0x64afff,0x46f2ff};
    private static final int[] BASE={0x6865fa,0x5735bf,0xb380ff,0x3059cf,0x8867ff,0x4550ca};

    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var level=Minecraft.getInstance().level;
        if(level==null || level.dimension()!=PocketSpace.KEY) return;
        var eye=event.getCamera().getPosition();
        var chunk=event.getCamera().getBlockPosition();
        var pos=new BlockPos((chunk.getX()&~15)+8,65,(chunk.getZ()&~15)+6);
        if(!level.getBlockState(pos).is(PocketSpace.SEAL.get())
                || level.getBlockState(pos.south()).canOcclude()) return;
        var center=pos.getCenter().add(0,0,.52).subtract(eye);
        double ticks=level.getGameTime()+(double)event.getPartialTick();
        int period=MagicConfig.POCKET_CRYSTAL_PERIOD.get();
        double turn=SigilArt.TAU*(ticks%period)/period;
        var gem=center.add(0,.032*Math.sin(4*turn),.17);
        var tess=Tesselator.getInstance();
        var b=tess.getBuilder();
        var mesh=new SpellVisuals.Mesh(b,event.getPoseStack().last().pose(),Vec3.ZERO,ticks);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        crystal(mesh,gem,turn);
        tess.end();

        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        SigilRenderer.emblem(mesh,center,"pocket_seal",ticks);
        for(int sign:new int[]{-1,1}){
            var tip=gem.add(0,sign*.228,0);
            double r=.022+.006*Math.cos(6*turn);
            mesh.line(tip.add(-r,0,0),tip.add(r,0,0),.0025,0xffebaa,220);
            mesh.line(tip.add(0,-r*1.65,0),tip.add(0,r*1.65,0),.0025,0xfffcd9,240);
        }
        tess.end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }

    private static Vec3 facet(Vec3 c,double angle,double radius,double y){
        return c.add(radius*Math.sin(angle),y,radius*Math.cos(angle));
    }

    private static void crystal(SpellVisuals.Mesh m,Vec3 c,double turn){
        var top=c.add(0,.228,0);
        var bottom=c.add(0,-.228,0);
        for(int i=0;i<6;i++){
            double a=turn+i*Math.PI/3, b=a+Math.PI/3;
            var u=facet(c,a,.097,.085);
            var v=facet(c,b,.097,.085);
            var x=facet(c,a,.097,-.085);
            var y=facet(c,b,.097,-.085);
            // Split each face diagonally, with a narrow moving reflection on the lit facet.
            int shine=(int)(225*Math.pow(Math.max(0,Math.cos(a+.9)),18));
            m.quad(top,u,v,top,TOP[(i+1)%6],255);
            m.point(u,TOP[i],255); m.point(v,TOP[i],255);
            m.point(x,BASE[i],255); m.point(x,BASE[i],255);
            m.point(v,TOP[(i+2)%6],255); m.point(y,BASE[(i+1)%6],255);
            m.point(x,BASE[(i+1)%6],255); m.point(v,TOP[(i+2)%6],255);
            m.quad(bottom,y,x,bottom,BASE[(i+3)%6],255);
            m.line(u,x,.0018,0xb8faff,255);
            m.line(u,top,.0015,0xf6ffff,255);
            m.line(x,bottom,.0015,0xd4acff,255);
            m.line(u,v,.002,0xffedaa,255);
            m.line(x,y,.002,0xffdd8a,255);
            if(shine>0){
                var l=u.lerp(x,.27);
                var r=v.lerp(y,.1);
                m.quad(l,r,r.add(0,-.013,0),l.add(0,-.013,0),0xffffff,shine);
            }
        }
    }
}
