package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.solarion.VolcanoRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class ForgeSealClient {
    @SubscribeEvent public static void draw(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS || !Atlas.home())return;
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.player.isSpectator())return;
        var eye=event.getCamera().getPosition();
        var center=DATA.center(mc.player.getBlockX(),mc.player.getBlockZ());
        var pose=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        boolean drawn=false;
        for(int layer=Atlas.data.getInt("forgeStage");layer<2;layer++){
            BlockPos gate=DATA.guardian(center,layer).offset(0,0,DATA.gateZ());
            if(!gate.closerToCenterThan(eye,DATA.shaft()+DATA.activation()))continue;
            for(int x=DATA.shaft()-DATA.width();x<DATA.shaft();x++)for(int h=1;h<=5;h++){
                var pos=new BlockPos(center.getX()+x,gate.getY()+h,gate.getZ());
                if(!mc.level.getBlockState(pos).is(VolcanoBlocks.SEAL.get()))continue;
                int distance=Math.abs(pos.getX()-gate.getX())+Math.abs(h-3);
                var block=distance==2?VolcanoBlocks.CORE:distance==1?VolcanoBlocks.CASING:VolcanoBlocks.GRATE;
                pose.pushPose();
                pose.translate(pos.getX()-eye.x,pos.getY()-eye.y,pos.getZ()-eye.z);
                mc.getBlockRenderer().renderSingleBlock(block.get().defaultBlockState(),pose,buffers,
                        LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
                pose.popPose();
                drawn=true;
            }
        }
        if(drawn)buffers.endBatch();
    }
}
