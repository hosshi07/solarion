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
    private static final ResourceLocation MOON=Meadow.id("textures/environment/castle_moon.png");
    private static final ResourceLocation GATE=Meadow.id("textures/environment/castle_rift.png");
    private static final ResourceLocation HOME=Meadow.id("textures/environment/return_rift.png");
    private static Castle.Signal state;
    private static int age,waiting;

    private static Hum hum;
    private static class Hum extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance {
        private int ticks;
        Hum(Vec3 pos, float pitch) {
            super(Content.sound("rift_loop"),net.minecraft.sounds.SoundSource.PLAYERS,
                    net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom());
            x=pos.x; y=pos.y; z=pos.z;
            looping=true;
            this.pitch=pitch;
            tick();
        }
        @Override public void tick() {
            volume=MagicConfig.EFFECT_VOLUME.get().floatValue()*Castle.CFG.loopVolume()
                    *Math.min(1f,++ticks/(float)Castle.CFG.splitTicks());
        }
        void finish(){stop();}
    }
    private static void silence() {
        if(hum!=null) {
            hum.finish();
            Minecraft.getInstance().getSoundManager().stop(hum);
            hum=null;
        }
    }

    static void receive(Castle.Signal signal) {
        var mc=Minecraft.getInstance();
        silence();
        boolean closing=signal.phase()==Castle.Phase.EXPIRE;
        boolean opening=signal.phase()==Castle.Phase.OPEN;
        if(mc.level!=null && mc.player!=null && (opening || closing || signal.phase()==Castle.Phase.ENTER)) {
            var pos=opening || closing?signal.position().add(0,Castle.CFG.height()/2,0):mc.player.getEyePosition();
            var sound=Content.sound(closing?"rift_close":opening?"rift_open":"rift_enter");
            float volume=closing?Castle.CFG.closeVolume():opening?Castle.CFG.openVolume():Castle.CFG.enterVolume();
            if(opening && Castle.CFG.loopVolume()>0) {
                hum=new Hum(pos,signal.back()?Castle.CFG.returnPitch():1);
                mc.getSoundManager().play(hum);
            }
            mc.level.playLocalSound(pos.x,pos.y,pos.z,sound,net.minecraft.sounds.SoundSource.PLAYERS,
                    volume*MagicConfig.EFFECT_VOLUME.get().floatValue(),signal.back()?Castle.CFG.returnPitch():1,false);
        }
        state=signal.phase()==Castle.Phase.CLOSE?null:signal;
        age=waiting=0;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){silence();state=null;}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        var mc=Minecraft.getInstance();
        if(event.phase!=TickEvent.Phase.END || state==null || mc.isPaused()) return;
        if(state.phase()==Castle.Phase.ARRIVE && (mc.screen instanceof ReceivingLevelScreen || mc.level==null
                || mc.player==null || !mc.level.hasChunkAt(mc.player.blockPosition()))
                && ++waiting<Castle.CFG.loadTimeoutTicks()) return;
        if(++age>switch(state.phase()) {
            case EXPIRE -> Castle.CFG.closeTicks();
            case ARRIVE -> Castle.CFG.fadeTicks();
            case OPEN -> Castle.CFG.durationTicks()+Castle.CFG.loadTimeoutTicks();
            default -> Castle.CFG.loadTimeoutTicks()+Castle.CFG.fadeTicks();
        }) {silence();state=null;}
    }

    private static boolean castle() {
        var level=Minecraft.getInstance().level;
        return level!=null && level.dimension().equals(Castle.KEY);
    }

    @Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static class Sky extends DimensionSpecialEffects {
        private static final ResourceLocation NIGHT=Meadow.id("textures/environment/castle_night.png");
        private static final int SIDES=48, RINGS=24;
        private static final Vec3[][] DOME=makeDome();

        private static Vec3[][] makeDome() {
            var points=new Vec3[RINGS+1][SIDES+1];
            for(int row=0;row<=RINGS;row++) {
                double latitude=Math.PI*(.5-(double)row/RINGS);
                double radius=24*Math.cos(latitude);
                for(int col=0;col<=SIDES;col++) {
                    double angle=2*Math.PI*col/SIDES;
                    points[row][col]=new Vec3(radius*Math.sin(angle),24*Math.sin(latitude),radius*Math.cos(angle));
                }
            }
            return points;
        }

        private static void vertex(BufferBuilder b,Matrix4f m,int col,int row,float drift) {
            var p=DOME[row][col];
            b.vertex(m,(float)p.x,(float)p.y,(float)p.z).uv((float)col/SIDES+drift,(float)row/RINGS).endVertex();
        }

        private static void night(PoseStack pose,float drift) {
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0,NIGHT);
            var m=pose.last().pose();
            var tess=Tesselator.getInstance();
            var b=tess.getBuilder();
            b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
            for(int y=0;y<RINGS;y++) for(int x=0;x<SIDES;x++) {
                vertex(b,m,x,y,drift);vertex(b,m,x,y+1,drift);
                vertex(b,m,x+1,y+1,drift);vertex(b,m,x+1,y,drift);
            }
            tess.end();
            RenderSystem.enableCull();
        }

        public Sky(){super(Float.NaN,false,SkyType.NONE,false,false);}
        @SubscribeEvent public static void register(RegisterDimensionSpecialEffectsEvent e){e.register(Castle.ID,new Sky());}
        @Override public Vec3 getBrightnessDependentFogColor(Vec3 rgb,float daylight){return new Vec3(.23,.025,.065);}
        @Override public boolean isFoggyAt(int x,int z){return false;}
        @Override public boolean renderSky(net.minecraft.client.multiplayer.ClientLevel level,int ticks,float partial,
                                            PoseStack pose,net.minecraft.client.Camera camera,Matrix4f projection,
                                            boolean thick,Runnable setup) {
            setup.run();
            RenderSystem.depthMask(false);
            int period=Castle.CFG.cloudPeriodTicks();
            night(pose,((level.getGameTime()%period)+partial)/period);
            // Draw the opaque lunar disc last so clouds never cross its face.
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(-Castle.CFG.moonElevation()));
            pose.translate(0,0,20);
            quad(pose,MOON,16,16);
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

    // Stationary tear in world space. No second world is rendered through the opening.
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(state==null || travelling() || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var pose=event.getPoseStack();
        var delta=state.position().subtract(event.getCamera().getPosition());
        float t=age+event.getPartialTick();
        float height=(float)Castle.CFG.height();
        pose.pushPose();
        pose.translate(delta.x,delta.y+height/2,delta.z);
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw()));
        pose.scale((float)Castle.CFG.width(),height,1);
        WorldEffectDepth.enable();
        RiftMesh.draw(pose,state.back()?HOME:GATE,t,state.back(),false,state.phase()==Castle.Phase.EXPIRE);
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

    private static boolean travelling(){return state!=null && (state.phase()==Castle.Phase.ENTER || state.phase()==Castle.Phase.ARRIVE);}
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
            float size=w*(.52f+t*t*2.9f);
            g.flush();
            g.pose().pushPose();
            g.pose().translate(w/2f,h/2f,0);
            g.pose().scale(-size,-size*2,1);
            RiftMesh.draw(g.pose(),state.back()?HOME:GATE,age+event.getPartialTick(),state.back(),true,false);
            g.pose().popPose();
        }
        float opacity=entering?t:1-t;
        int red=entering?(int)(100*Mth.sin(t*Mth.PI)):0;
        g.fill(0,0,w,h,((int)(255*opacity)<<24)|((9+red)<<16)|0x020b);
        g.pose().popPose();
    }
}
