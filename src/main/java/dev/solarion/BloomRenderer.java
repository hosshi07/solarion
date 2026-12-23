package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class BloomRenderer extends EntityRenderer<StorageBloom> {
    private final ModelPart root;
    private static final ResourceLocation IMAGE=Meadow.id("textures/entity/storage_bloom.png");

    BloomRenderer(EntityRendererProvider.Context context) {
        super(context);
        var mesh=new MeshDefinition();
        var base=mesh.getRoot();
        base.addOrReplaceChild("stem",CubeListBuilder.create().texOffs(0,0).addBox(-2,0,-2,4,13,4)
                .texOffs(0,32).addBox(-5,9,-5,10,4,10)
                .texOffs(64,0).addBox(-4,13,-4,8,3,8)
                .texOffs(96,0).addBox(-3,16,-3,6,4,6).texOffs(64,0).addBox(-2,20,-2,4,1,4),PartPose.ZERO);
        for (int i=0;i<8;i++) {
            float angle=i*Mth.PI/4;
            base.addOrReplaceChild("leaf"+i,CubeListBuilder.create().texOffs(0,32)
                    .addBox(-2,0,1,4,2,7).texOffs(0,0).addBox(-1,0,8,2,2,3),
                    PartPose.offsetAndRotation(0,1,0,-.27f,angle,0));
            base.addOrReplaceChild("petal"+i,CubeListBuilder.create().texOffs(32,0)
                    .addBox(-3,0,2,6,2,7).texOffs(64,32).addBox(-3,.5f,6,6,2,5)
                    .texOffs(96,32).addBox(-2,1,11,4,2,2).texOffs(96,0).addBox(-.5f,2.1f,2,1,1,6),
                    PartPose.offsetAndRotation(0,10,0,-.38f,angle,0));
            base.addOrReplaceChild("bud"+i,CubeListBuilder.create().texOffs(32,32)
                    .addBox(-2,0,3,4,2,4).texOffs(96,32).addBox(-1,0,7,2,2,2),
                    PartPose.offsetAndRotation(0,10,0,-.98f,angle+Mth.PI/8,0));
        }
        root=LayerDefinition.create(mesh,128,64).bakeRoot();
        shadowRadius=.35f;
    }
    @Override public ResourceLocation getTextureLocation(StorageBloom entity) { return IMAGE; }
    @Override public void render(StorageBloom entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        pose.pushPose();
        float time=entity.tickCount+partial;
        float scale=Math.min(1,time/7)*.57f;
        pose.scale(scale,scale,scale);
        for (int i=0;i<8;i++) root.getChild("petal"+i).xRot=(i%2==0?-.35f:-.61f)-.045f*Mth.sin(time*.09f+i);
        root.render(pose,buffers.getBuffer(RenderType.entityCutout(IMAGE)),light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
