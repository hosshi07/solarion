package dev.solarion;

import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderPlayerEvent;

final class SpiritModel {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Solarion.ID, "textures/entity/star_spirit.png");
    private final ModelPart root;

    private static CubeListBuilder box(CubeListBuilder b, int tile, float x, float y, float z, int w, int h, int d) {
        return b.texOffs(tile % 4 * 64, tile / 4 * 64).addBox(x, y, z, w, h, d);
    }

    SpiritModel() {
        var mesh = new MeshDefinition();
        var base = mesh.getRoot();
        var body = box(CubeListBuilder.create(), 0, -4, -5, -4, 8, 10, 8);
        box(body, 1, -5, -5, -5, 10, 4, 10);
        box(body, 2, -3, -2, -5, 6, 4, 2);
        box(body, 3, -1, -4, -6, 2, 3, 1);
        base.addOrReplaceChild("body", body, PartPose.offset(0, 12, 0));
        var face = box(CubeListBuilder.create(), 2, -5, -7, -5, 10, 8, 9);
        box(face, 0, -5, -5, -5.5f, 10, 4, 1);
        box(face, 3, -1, -7, -6, 2, 3, 1);
        box(face, 2, -2, -2, -7, 4, 3, 2);
        box(face, 0, -1, -2, -7.5f, 2, 1, 1);
        for (int s : new int[]{-1, 1}) {
            box(face, 4, s*3-1, -4, -6, 2, 2, 1);
            box(face, 1, s*4-2, -10, -2, 4, 5, 3);
            box(face, 3, s*5-1, -12, -2, 2, 3, 3);
            var wing = box(CubeListBuilder.create(), 3, -1, -10, 0, 2, 12, 2);
            for (int i = 0; i < 3; i++)
                box(wing, 4+i, -1, -13 + 3*i, 2+3*i, 2, 14-2*i, 3);
            base.addOrReplaceChild("wing"+s, wing, PartPose.offset(s*4, 10, 4));
            var paw = box(CubeListBuilder.create(), 0, -2, 0, -2, 4, 6, 4);
            box(paw, 3, -2, 5, -2, 4, 1, 4);
            box(paw, 2, -2, 6, -3, 4, 2, 5);
            base.addOrReplaceChild("leg"+s, paw, PartPose.offset(s*2.2f, 16, 0));
            base.addOrReplaceChild("arm"+s, paw, PartPose.offset(s*5.6f, 10, 0));
        }
        base.addOrReplaceChild("head", face, PartPose.offset(0, 7, -2));
        var tail = box(CubeListBuilder.create(), 1, -2, -2, 0, 4, 4, 6);
        box(tail, 5, -3, -3, 5, 6, 6, 6);
        box(tail, 2, -2, -2, 11, 4, 4, 4);
        base.addOrReplaceChild("tail", tail, PartPose.offset(0, 15, 3));
        root = LayerDefinition.create(mesh, 256, 128).bakeRoot();
    }

    void render(RenderPlayerEvent.Pre event,ResourceLocation texture) {
        var p = event.getEntity();
        float t = event.getPartialTick(), age = p.tickCount + t;
        float yaw = Mth.rotLerp(t, p.yBodyRotO, p.yBodyRot);
        root.getChild("head").yRot = Mth.wrapDegrees(Mth.rotLerp(t, p.yHeadRotO, p.yHeadRot) - yaw) * Mth.DEG_TO_RAD;
        root.getChild("head").xRot = p.getViewXRot(t) * Mth.DEG_TO_RAD;
        root.getChild("tail").yRot = Mth.sin(age * .12f) * .35f;
        root.getChild("tail").xRot = .24f;
        float stride = Mth.cos(p.walkAnimation.position(t) * .75f) * p.walkAnimation.speed(t);
        for (int s : new int[]{-1, 1}) {
            root.getChild("wing"+s).zRot = s * (.78f + .21f * Mth.sin(age * .25f));
            root.getChild("wing"+s).yRot = s * .48f;
            root.getChild("leg"+s).xRot = s * stride;
            root.getChild("arm"+s).xRot = -s * stride - .35f;
        }
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.5f + .05f * Mth.sin(age * .16f), 0);
        root.render(pose, event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(texture)),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
