package dev.solarion;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** Six hinged parts with species-specific silhouettes. Textures use eight 64px palette tiles. */
final class MeadowModel extends HierarchicalModel<MeadowMob> {
    private final ModelPart root, head;
    private final boolean ranged;

    private static CubeListBuilder box(CubeListBuilder b, int color, float x, float y, float z, int w, int h, int d) {
        return b.texOffs((color % 4) * 64, (color / 4) * 64).addBox(x, y, z, w, h, d);
    }

    MeadowModel(String name) {
        ranged = name.equals("vesper");
        boolean small = name.equals("sprout");
        boolean heavy = name.equals("briar");
        int legs = small ? 4 : heavy ? 9 : 7;
        int torso = small ? 5 : heavy ? 11 : 9;
        int waist = 24 - legs;
        int shoulders = waist - torso;
        int half = heavy ? 6 : 4;
        var mesh = new MeshDefinition();
        var base = mesh.getRoot();
        var body = box(CubeListBuilder.create(), 0, -half, 0, -3, half*2, torso, 6);
        box(body, 1, -half-.5f, 0, -3.5f, half*2+1, torso/2, 7);
        box(body, 4, -1.5f, 1, -4, 3, 3, 1);
        if (ranged) box(body, 5, -5, torso-3, -4, 10, 4, 8);
        base.addOrReplaceChild("body", body, PartPose.offset(0, shoulders, 0));
        var face = box(CubeListBuilder.create(), 2, -5, -7, -4, 10, 7, 8);
        box(face, 0, -4, -5, -4.5f, 8, 4, 1);
        for (int s : new int[]{-1, 1}) {
            box(face, 4, s*2-1, -4, -5, 2, 2, 1);
            box(face, 3, s*4-1.5f, -9, -2, 3, 3, 5);
            if (heavy) box(face, 6, s*5-1, -11, 0, 2, 5, 2);
            if (ranged) box(face, 5, s*6-1, -6, 0, 2, 7, 3);
            if (small) box(face, 6, s*3-2, -10, -1, 4, 2, 3);
            var leg = box(CubeListBuilder.create(), 0, -1.5f, 0, -1.5f, 3, legs, 3);
            box(leg, 1, -2, legs-2, -3, 4, 2, 5);
            base.addOrReplaceChild("leg" + s, leg, PartPose.offset(s*2.5f, waist, 0));
            var arm = box(CubeListBuilder.create(), 1, -1.5f, -1, -1.5f, 3, torso+1, 3);
            if (heavy) {
                box(arm, 2, -3, -2, -3, 6, 5, 6);
                box(arm, 6, -1, -5, -1, 2, 4, 2);
                box(arm, 3, -2.5f, torso-5, -2.5f, 5, 6, 5);
            } else box(arm, ranged ? 7 : 3, -2, torso-2, -2, 4, 3, 4);
            base.addOrReplaceChild("arm" + s, arm, PartPose.offset(s*(half+1.5f), shoulders+1, 0));
        }
        box(face, 7, -1.5f, -8, -4.5f, 3, 3, 2);
        base.addOrReplaceChild("head", face, PartPose.offset(0, shoulders, 0));
        root = LayerDefinition.create(mesh, 256, 128).bakeRoot();
        head = root.getChild("head");
    }

    @Override public ModelPart root() { return root; }

    @Override public void setupAnim(MeadowMob mob, float swing, float amount, float age, float yaw, float pitch) {
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        head.zRot = Mth.sin(age * .09f) * .05f;
        float stride = Mth.cos(swing * .65f) * amount;
        float strike = Mth.sin(attackTime * Mth.PI);
        root.getChild("leg1").xRot = stride;
        root.getChild("leg-1").xRot = -stride;
        root.getChild("arm1").xRot = ranged && mob.isAggressive() ? -1.4f : -stride - strike;
        root.getChild("arm-1").xRot = stride - strike;
    }
}
