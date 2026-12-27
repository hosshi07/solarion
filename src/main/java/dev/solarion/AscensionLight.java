package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class AscensionLight {
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || !Atlas.home() || !Atlas.data.contains("ascents"))return;
        var mc=Minecraft.getInstance();
        var pose=e.getPoseStack();
        var eye=e.getCamera().getPosition();
        var beams=Atlas.data.getCompound("ascents");
        var buffers=mc.renderBuffers().bufferSource();
        for(String id:beams.getAllKeys()){
            var b=beams.getCompound(id);
            double start=b.getDouble("start");
            pose.pushPose();
            pose.translate(b.getDouble("x")-eye.x-.5,start-eye.y,b.getDouble("z")-eye.z-.5);
            BeaconRenderer.renderBeaconBeam(pose,buffers,BeaconRenderer.BEAM_LOCATION,e.getPartialTick(),1,
                    mc.level.getGameTime(),0,(int)Math.ceil(b.getInt("top")-start),new float[]{1,.86f,.48f},.43f,.77f);
            pose.popPose();
        }
        buffers.endBatch();
    }
}
