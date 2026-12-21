package dev.solarion;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

final class GuardianModel extends HierarchicalModel<FlowerGuardian> {
    private final ModelPart root, crown;

    private static CubeListBuilder box(CubeListBuilder b, int tile, float x, float y, float z, int w, int h, int d) {
        return b.texOffs(tile % 4 * 128, tile / 4 * 128).addBox(x, y, z, w, h, d);
    }

    GuardianModel() {
        var mesh = new MeshDefinition();
        var base = mesh.getRoot();
        var stalk = box(CubeListBuilder.create(), 0, -6, -23, -6, 12, 47, 12);
        box(stalk, 1, -9, 6, -9, 18, 18, 18);
        base.addOrReplaceChild("stem", stalk, PartPose.ZERO);
        for (int i = 0; i < 8; i++) {
            var leaf = box(CubeListBuilder.create(), 0, -5, -2, 5, 10, 6, 18);
            box(leaf, 1, -4, -6, 16, 8, 6, 12);
            box(leaf, 2, -2, -10, 24, 4, 7, 7);
            base.addOrReplaceChild("leaf"+i, leaf, PartPose.offsetAndRotation(0, 19, 0, .22f, i*Mth.PI/4, 0));
        }
        var face = box(CubeListBuilder.create(), 6, -13, -13, -8, 26, 26, 16);
        box(face, 7, -11, -11, -10, 22, 22, 6);
        for (int s : new int[]{-1,1}) {
            box(face, 5, s*5-2, -4, -11, 4, 8, 2);
            box(face, 6, s*5-1, -3, -12, 2, 5, 1);
        }
        box(face, 6, -2, -10, -11, 4, 4, 2);
        var head = base.addOrReplaceChild("crown", face, PartPose.offset(0, -22, -2));
        for (int i = 0; i < 12; i++) {
            var petal = box(CubeListBuilder.create(), 3, -6, -26, -3, 12, 16, 6);
            box(petal, 4, -5, -32, -4, 10, 12, 5);
            box(petal, 5, -3, -35, -4.3f, 6, 6, 4);
            box(petal, 6, -1, -22, -5.2f, 2, 10, 2);
            head.addOrReplaceChild("petal"+i, petal, PartPose.offsetAndRotation(0, 0, i%2 == 0 ? 0 : 5, 0, 0, i*Mth.PI/6));
        }
        root = LayerDefinition.create(mesh, 512, 256).bakeRoot();
        crown = root.getChild("crown");
    }

    @Override public ModelPart root() { return root; }

    @Override public void setupAnim(FlowerGuardian mob, float swing, float amount, float age, float yaw, float pitch) {
        crown.yRot = yaw * Mth.DEG_TO_RAD;
        crown.xRot = pitch * Mth.DEG_TO_RAD * .4f;
        crown.zRot = .08f * Mth.sin(age * .05f);
        for (int i = 0; i < 12; i++)
            crown.getChild("petal"+i).xRot = .12f + .18f * Mth.sin(age * .09f + i);
    }
}
