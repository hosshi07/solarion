package dev.solarion;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class PocketFx {
    private static final Minecraft MC=Minecraft.getInstance();
    private static String phase;
    private static int age;
    private static Drift drift;
    private static int scene=-1, width,height;

    static boolean matches(SigilStart packet){
        return packet.definition().equals(PocketSpace.FOLD) || packet.definition().equals(PocketSpace.UNFOLD);
    }

    static int duration(String id){
        return (id.equals(PocketSpace.FOLD)?MagicConfig.POCKET_TICKS:MagicConfig.POCKET_ARRIVAL).get();
    }

    static void begin(SigilStart packet){
        if(MC.player==null || packet.anchor()!=MC.player.getId()) return;
        phase=packet.definition();
        age=0;
    }

    @SubscribeEvent public static void highlight(RenderHighlightEvent.Block e){
        if(!inside()) return;
        var state=MC.level.getBlockState(e.getTarget().getBlockPos());
        if(state.is(PocketSpace.SEAL.get()) || state.is(PocketSpace.WALL.get()) &&
                !MC.player.isHolding(s->s.getItem() instanceof net.minecraft.world.item.BlockItem))
            e.setCanceled(true);
    }

    private static boolean inside(){
        return MC.level!=null && MC.player!=null && MC.level.dimension()==PocketSpace.KEY;
    }

    private static final class Drift extends AbstractTickableSoundInstance {
        Drift(){
            super(Content.sound("pocket_drift"),SoundSource.AMBIENT,SoundInstance.createUnseededRandom());
            looping=true;
            relative=true;
            attenuation=Attenuation.NONE;
            volume=.001f;
        }
        @Override public void tick(){
            if(!inside()){stop();return;}
            float target=(float)(MagicConfig.POCKET_AMBIENCE.get()*MagicConfig.EFFECT_VOLUME.get());
            if(PocketSpace.FOLD.equals(phase)) target=0;
            volume+=(target-volume)*.085f;
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END || MC.isPaused()) return;
        // Keep the folded frame through the last server tick. If travel fails, unwind locally.
        if(phase!=null && !(MC.screen instanceof ReceivingLevelScreen)
                && ++age>=duration(phase)+(PocketSpace.FOLD.equals(phase)?duration(PocketSpace.UNFOLD):0)){
            phase=null;
            release();
        }
        var manager=MC.getSoundManager();
        if(!inside() || MC.options.getSoundSourceVolume(SoundSource.AMBIENT)<=0
                || MC.options.getSoundSourceVolume(SoundSource.MASTER)<=0
                || MagicConfig.POCKET_AMBIENCE.get()*MagicConfig.EFFECT_VOLUME.get()<=0){
            if(drift!=null) manager.stop(drift);
            drift=null;
        }else if(drift==null || drift.isStopped() || !manager.isActive(drift)){
            drift=new Drift();
            manager.play(drift);
        }
    }

    private static void release(){
        if(scene!=-1) TextureUtil.releaseTextureId(scene);
        scene=-1;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        if(drift!=null) MC.getSoundManager().stop(drift);
        drift=null;
        phase=null;
        release();
    }

    @SubscribeEvent public static void loading(ScreenEvent.Render.Pre e){
        if(phase==null || !(e.getScreen() instanceof ReceivingLevelScreen)) return;
        e.setCanceled(true);
        e.getGuiGraphics().fill(0,0,e.getScreen().width,e.getScreen().height,0xff191531);
    }

    // Copy only the scene before the HUD. Sampling from a separate texture avoids framebuffer feedback.
    @SubscribeEvent public static void warp(RenderGuiEvent.Pre event){
        if(phase==null || MC.level==null || MC.screen instanceof ReceivingLevelScreen) return;
        float power=(float)Math.min(1,MagicConfig.POCKET_WARP.get());
        if(power<=0) return;
        float elapsed=age+event.getPartialTick();
        float t=Mth.clamp(elapsed/duration(phase),0,1);
        boolean in=phase.equals(PocketSpace.FOLD);
        float amount=in?t:1-t;
        if(in && elapsed>duration(phase)){
            float extra=(elapsed-duration(phase))/duration(PocketSpace.UNFOLD);
            amount=1-Mth.clamp((extra-.25f)/.75f,0,1);
        }
        float intensity=power*amount*amount;
        var target=MC.getMainRenderTarget();
        var g=event.getGuiGraphics();
        int w=g.guiWidth(),h=g.guiHeight();
        if(target.width<=0 || target.height<=0) return;
        g.flush();
        if(scene==-1 || width!=target.width || height!=target.height){
            release();
            scene=TextureUtil.generateTextureId();
            width=target.width;
            height=target.height;
            TextureUtil.prepareImage(scene,width,height);
            GlStateManager._bindTexture(scene);
            for(int param:new int[]{GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_TEXTURE_MIN_FILTER})
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D,param,GL11.GL_LINEAR);
        }
        GlStateManager._bindTexture(scene);
        GlStateManager._glCopyTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,0,0,width,height);
        RenderSystem.setShaderTexture(0,scene);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        var mesh=Tesselator.getInstance().getBuilder();
        mesh.begin(VertexFormat.Mode.TRIANGLE_STRIP,DefaultVertexFormat.POSITION_TEX);
        // Alternate rows, joining at a repeated edge vertex. The contracting wave twists most near the centre.
        int cols=64,rows=40;
        for(int row=0;row<rows;row++) for(int j=0;j<=cols;j++){
            float u=(float)(row%2==0?j:cols-j)/cols;
            for(int k=0;k<2;k++){
                float v=(float)(row+k)/rows;
                double aspect=(double)w/h;
                double x=(u-.5)*aspect,y=v-.5,r=Math.sqrt(x*x+y*y);
                double weight=Math.max(0,1-r*1.52);
                double wave=Math.sin(r*22-amount*12);
                double angle=intensity*weight*weight*(in?.95:-.95);
                double zoom=1-intensity*(.14+weight*(.5+.24*wave));
                double a=Math.cos(angle)*zoom,b=Math.sin(angle)*zoom;
                float sx=(float)(.5+(x*a-y*b)/aspect),sy=(float)(.5-y*a-x*b);
                mesh.vertex(g.pose().last().pose(),u*w,v*h,0).uv(sx,sy).endVertex();
            }
        }
        BufferUploader.drawWithShader(mesh.end());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        int alpha=(int)(255*Math.min(1,power*1.2f)*Math.pow(amount,6));
        if(alpha>0) g.fill(0,0,w,h,(alpha<<24)|0x191531);
    }
}

