package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class AstralPortalRenderer extends EntityRenderer<AstralPortal> {
    private static final ResourceLocation CORE=Meadow.id("textures/entity/wandering_portal.png");
    private static final ResourceLocation RIM=Meadow.id("textures/entity/portal_orbit.png");
    private static final ResourceLocation STAR=Meadow.id("textures/entity/portal_spark.png");

    AstralPortalRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(AstralPortal portal) { return CORE; }

    @Override public void render(AstralPortal portal,float yaw,float partial,PoseStack pose,
                                 MultiBufferSource buffers,int light) {
        float t=portal.tickCount+partial;
        pose.pushPose();
        pose.translate(0,0.85+0.07*Math.sin(t*0.065),0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        float open=Math.min(1,t/10f);
        pose.scale(open*.78f,open,open);
        layer(pose,buffers,CORE,t*.46f,1,0,255);
        layer(pose,buffers,RIM,-t*1.1f,1,.012f,242);
        layer(pose,buffers,RIM,t*.72f,.86f,.024f,140);
        for(int i=0;i<7;i++){
            double a=i*Math.PI*2/7+t*.019;
            pose.pushPose();
            pose.translate(.90*Math.cos(a),.90*Math.sin(a),.14*Math.sin(a*2));
            layer(pose,buffers,STAR,-t*.7f,.085f+.04f*(float)Math.sin(t*.09+i),0,245);
            pose.popPose();
        }
        pose.popPose();
        super.render(portal,yaw,partial,pose,buffers,light);
    }

    private static void layer(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,
                              float degrees,float size,float z,int alpha) {
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        var v=buffers.getBuffer(RenderType.entityTranslucentEmissive(texture));
        var m=pose.last();
        for(int i=0;i<4;i++){
            int u=i==1 || i==2 ? 1 : 0, y=i>=2 ? 1 : 0;
            v.vertex(m.pose(),(2*u-1)*size,(2*y-1)*size,z).color(255,255,255,alpha)
                    .uv(u,1-y).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                    .normal(m.normal(),0,0,1).endVertex();
        }
        pose.popPose();
    }
}