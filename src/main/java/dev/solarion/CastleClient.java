package dev.solarion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class CastleClient {
    private static final ResourceLocation MOON=Meadow.id("textures/environment/blood_moon.png");
    private static final ResourceLocation GATE=Meadow.id("textures/environment/castle_rift.png");
    private static final ResourceLocation HOME=Meadow.id("textures/environment/return_rift.png");
    private static Castle.Signal state;
    private static int age,waiting;

    static void receive(Castle.Signal signal) {
        state=signal.phase()==Castle.Phase.CLOSE?null:signal;
        age=waiting=0;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){state=null;}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        var mc=Minecraft.getInstance();
        if(event.phase!=TickEvent.Phase.END || state==null || mc.isPaused()) return;
        if(state.phase()==Castle.Phase.ARRIVE && (mc.screen instanceof ReceivingLevelScreen || mc.level==null
                || mc.player==null || !mc.level.hasChunkAt(mc.player.blockPosition()))
                && ++waiting<Castle.CFG.loadTimeoutTicks()) return;
        if(++age>switch(state.phase()) {
            case ARRIVE -> Castle.CFG.fadeTicks();
            case OPEN -> Castle.CFG.durationTicks()+Castle.CFG.loadTimeoutTicks();
            default -> Castle.CFG.loadTimeoutTicks()+Castle.CFG.fadeTicks();
        }) state=null;
    }

    private static boolean castle() {
        var level=Minecraft.getInstance().level;
        return level!=null && level.dimension().equals(Castle.KEY);
    }

    @Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static class Sky extends DimensionSpecialEffects {
        public Sky(){super(Float.NaN,false,SkyType.NONE,false,false);}
        @SubscribeEvent public static void register(RegisterDimensionSpecialEffectsEvent e){e.register(Castle.ID,new Sky());}
        @Override public Vec3 getBrightnessDependentFogColor(Vec3 rgb,float daylight){return new Vec3(.23,.025,.065);}
        @Override public boolean isFoggyAt(int x,int z){return false;}
        @Override public boolean renderSky(net.minecraft.client.multiplayer.ClientLevel level,int ticks,float partial,
                                            PoseStack pose,net.minecraft.client.Camera camera,Matrix4f projection,
                                            boolean thick,Runnable setup) {
            setup.run();
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(-43));
            pose.translate(0,0,70);
            RenderSystem.depthMask(false);
            quad(pose,MOON,56,56);
            RenderSystem.depthMask(true);
            pose.popPose();
            return true;
        }
    }
    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor event) {
        if(!castle() || event.getCamera().getFluidInCamera()!=FogType.NONE) return;
        event.setRed(.255f);event.setGreen(.035f);event.setBlue(.092f);
    }
    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        if(!castle() || event.getType()!=FogType.NONE || event.getMode()!=FogRenderer.FogMode.FOG_TERRAIN) return;
        event.setNearPlaneDistance(5);
        event.setFarPlaneDistance(54);
        event.setCanceled(true);
    }

    // Camera-facing textured plane in world space. No second world is rendered through the opening.
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(state==null || state.phase()!=Castle.Phase.OPEN || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var pose=event.getPoseStack();
        var delta=state.position().subtract(event.getCamera().getPosition());
        float t=age+event.getPartialTick();
        float width=(float)Castle.CFG.width()*Math.min(1,t/Castle.CFG.fadeTicks())*(1+.035f*Mth.sin(t*.28f));
        float height=(float)Castle.CFG.height();
        pose.pushPose();
        pose.translate(delta.x,delta.y+height/2,delta.z);
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw()));
        quad(pose,state.back()?HOME:GATE,width,height);
        pose.popPose();
    }

    private static void quad(PoseStack pose,ResourceLocation texture,float width,float height) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0,texture);
        var m=pose.last().pose();
        var t=Tesselator.getInstance();
        var b=t.getBuilder();
        float x=width/2,y=height/2;
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
        b.vertex(m,x,y,0).uv(0,0).endVertex();
        b.vertex(m,x,-y,0).uv(0,1).endVertex();
        b.vertex(m,-x,-y,0).uv(1,1).endVertex();
        b.vertex(m,-x,y,0).uv(1,0).endVertex();
        t.end();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static boolean travelling(){return state!=null && state.phase()!=Castle.Phase.OPEN;}
    @SubscribeEvent public static void loading(ScreenEvent.Render.Pre event) {
        if(!travelling() || !(event.getScreen() instanceof ReceivingLevelScreen)) return;
        event.setCanceled(true);
        event.getGuiGraphics().fill(0,0,event.getScreen().width,event.getScreen().height,0xff09020b);
    }
    @SubscribeEvent public static void fade(RenderGuiEvent.Post event) {
        if(!travelling()) return;
        GuiGraphics g=event.getGuiGraphics();
        int w=event.getWindow().getGuiScaledWidth(),h=event.getWindow().getGuiScaledHeight();
        float t=Mth.clamp((age+event.getPartialTick())/Castle.CFG.fadeTicks(),0,1);
        boolean entering=state.phase()==Castle.Phase.ENTER;
        g.pose().pushPose();
        g.pose().translate(0,0,700);
        if(entering && t<1) {
            int size=(int)(w*(.45f+t*t*2.4f));
            RenderSystem.enableBlend();
            g.blit(state.back()?HOME:GATE,(w-size)/2,h/2-size,size,size*2,0,0,128,256,128,256);
            RenderSystem.disableBlend();
        }
        float opacity=entering?t:1-t;
        int red=entering?(int)(100*Mth.sin(t*Mth.PI)):0;
        g.fill(0,0,w,h,((int)(255*opacity)<<24)|((9+red)<<16)|0x020b);
        g.pose().popPose();
    }
}
