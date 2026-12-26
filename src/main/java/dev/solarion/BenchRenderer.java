package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

final class BenchRenderer implements BlockEntityRenderer<MagicBench.Station> {
    private static final ResourceLocation WHITE=ResourceLocation.tryParse("minecraft:textures/block/white_concrete.png");
    private static final RenderType INLAY=RenderType.entityCutoutNoCull(WHITE);
    private static final RenderType FLOW=RenderType.entityTranslucentEmissive(WHITE);
    private final ItemRenderer renderer;

    BenchRenderer(BlockEntityRendererProvider.Context context){
        renderer=context.getItemRenderer();
    }

    @Override public void render(MagicBench.Station bench,float partial,PoseStack pose,
                                 MultiBufferSource buffers,int light,int overlay){
        var world=bench.getLevel();
        if(world==null) return;
        float fraction=bench.fraction(partial);
        float burst=bench.finishedAt==Long.MIN_VALUE?1f:Math.min(1f,
                (world.getGameTime()-bench.finishedAt+partial)/MagicConfig.BENCH_BURST.get());
        if(burst>=1 && bench.displayed(1).isEmpty() && bench.displayed(2).isEmpty() && bench.displayed(3).isEmpty()) return;
        float t=(world.getGameTime()%2400+partial)/2400f*(float)(Math.PI*2);
        int ambient=LevelRenderer.getLightColor(world,bench.getBlockPos().above());
        float yaw=Minecraft.getInstance().gameRenderer.getMainCamera().getYRot();
        for(int slot=1;slot<=3;slot++){
            var stack=bench.displayed(slot);
            if(stack.isEmpty()) continue;
            boolean done=slot==3;
            int tint=done?0xffffcf65:slot==1?0xff68e6ff:0xffe1a5ff;
            float radius=done?.215f:.165f;
            pose.pushPose();
            pose.translate(slot==1?.24:slot==2?.76:.5,1.012,done?.30:.68);
            var inlay=buffers.getBuffer(INLAY);
            ring(inlay,pose,radius,tint,0);
            if(done) ring(inlay,pose,radius*.82f,0xfffff1bd,.003f);
            pose.translate(0,altitude(t,slot),0);
            if(done){
                pose.pushPose();
                pose.mulPose(Axis.YP.rotation(t*4));
                ring(inlay,pose,radius,0xffffdb86,-.215f);
                pose.popPose();
            }
            var model=renderer.getModel(stack,world,null,0);
            // Flat sprites keep their readable face, solids turn to show the actual model.
            boolean solid=model.isGui3d();
            pose.mulPose(Axis.YP.rotationDegrees(solid? (float)Math.toDegrees(t*3)+slot*35 : -yaw));
            if(!solid) pose.mulPose(Axis.XP.rotationDegrees(-18));
            float size=(solid?1.02f:.74f)*(done?1.22f:1);
            if(done && burst<1) size*=1+.18f*(float)Math.sin(burst*Math.PI)*(1-burst);
            pose.scale(size,size,size);
            pose.translate(0,-.1875,0);
            renderer.render(stack,ItemDisplayContext.GROUND,false,pose,buffers,
                    done?LightTexture.FULL_BRIGHT:ambient,OverlayTexture.NO_OVERLAY,model);
            pose.popPose();
        }
        if((fraction>=0 || burst<1) && bench.getBlockPos().closerToCenterThan(
                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(),MagicConfig.BENCH_RANGE.get())){
            BenchWeave.draw(bench,pose,buffers.getBuffer(FLOW),t,fraction,burst);
        }
    }

    static double altitude(float t,int slot){
        return (slot==3?.57:.22)+.024*Math.sin(t*20+slot*2);
    }

    // Four gold points interrupt the fine enamel circle like the corners of the workbench UI.
    private static void ring(VertexConsumer b,PoseStack pose,float r,int color,float y){
        for(int i=0;i<32;i++){
            double a=i*Math.PI/16, next=(i+1)*Math.PI/16;
            float x=(float)Math.cos(a),z=(float)Math.sin(a);
            float nx=(float)Math.cos(next),nz=(float)Math.sin(next);
            vertex(b,pose,x*r,y,z*r,color);
            vertex(b,pose,nx*r,y,nz*r,color);
            vertex(b,pose,nx*(r-.012f),y,nz*(r-.012f),color);
            vertex(b,pose,x*(r-.012f),y,z*(r-.012f),color);
            if(i%8!=0) continue;
            int gold=0xffffe4a5;
            vertex(b,pose,x*(r+.038f),y+.002f,z*(r+.038f),gold);
            vertex(b,pose,x*r-z*.018f,y+.002f,z*r+x*.018f,gold);
            vertex(b,pose,x*(r-.038f),y+.002f,z*(r-.038f),gold);
            vertex(b,pose,x*r+z*.018f,y+.002f,z*r-x*.018f,gold);
        }
    }

    static void vertex(VertexConsumer b,PoseStack pose,float x,float y,float z,int color){
        b.vertex(pose.last().pose(),x,y,z).color(color).uv(.5f,.5f)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.last().normal(),0,1,0).endVertex();
    }
}

