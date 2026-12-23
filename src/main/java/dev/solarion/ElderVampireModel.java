package dev.solarion;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** Aristocratic Elder Vampire model (256x256 integer box UV) with white slicked-back hair,
 *  gold-trimmed obsidian tailcoat, high Gothic collar, 3-panel crimson-lined cape, and articulated arms. */
final class ElderVampireModel extends HierarchicalModel<ElderVampire> {
    private final ModelPart root, body, head;
    private final ModelPart capeCenter, capeLeft, capeRight;
    private final ModelPart tailLeft, tailRight;
    private final ModelPart rightArm, leftArm, rightForearm, leftForearm;
    private final ModelPart rightLeg, leftLeg;

    ElderVampireModel() {
        var mesh = new MeshDefinition();
        var base = mesh.getRoot();

        // Tall aristocratic legs & buckled boots
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            base.addOrReplaceChild(side + "_leg",
                    CubeListBuilder.create()
                            .texOffs(68, 96).addBox(-2, 0, -2, 4, 13, 4)
                            .texOffs(90, 96).addBox(-2, 10, -3.8f, 4, 4, 6),
                    PartPose.offset(s * 2.15f, 10, 0));
        }

        // Torso: tailored coat, crimson velvet chest vest, white ruffled jabot, crimson gem brooch, sash, gold epaulets
        var bodyDef = base.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -12, -2.5f, 8, 12, 5)
                        .texOffs(30, 0).addBox(-4.5f, -12, -3, 9, 6, 6)
                        .texOffs(64, 0).addBox(-2, -11.5f, -3.5f, 4, 6, 1)
                        .texOffs(78, 0).addBox(-1, -11, -4.1f, 2, 2, 1)
                        .texOffs(88, 0).addBox(-4.5f, -2.2f, -3, 9, 2, 6)
                        .texOffs(122, 0).addBox(-7, -12.6f, -2.5f, 4, 2, 5)
                        .texOffs(122, 0).addBox(3, -12.6f, -2.5f, 4, 2, 5)
                        .texOffs(0, 32).addBox(-5, -18.5f, 2.3f, 10, 7, 1)
                        .texOffs(26, 32).addBox(-5.2f, -17.5f, -2.2f, 1, 6, 5)
                        .texOffs(26, 32).addBox(4.2f, -17.5f, -2.2f, 1, 6, 5),
                PartPose.offset(0, 10, 0));

        // Split swallowtail coat hems
        bodyDef.addOrReplaceChild("tailcoat_left",
                CubeListBuilder.create().texOffs(144, 0).addBox(0.3f, 0, 1.9f, 4, 10, 1),
                PartPose.offsetAndRotation(0, -0.5f, 0, 0.12f, 0, -0.05f));
        bodyDef.addOrReplaceChild("tailcoat_right",
                CubeListBuilder.create().texOffs(158, 0).addBox(-4.3f, 0, 1.9f, 4, 10, 1),
                PartPose.offsetAndRotation(0, -0.5f, 0, 0.12f, 0, 0.05f));

        // 3-panel royal billowing crimson-lined cape
        var capeCenterDef = bodyDef.addOrReplaceChild("cape_center",
                CubeListBuilder.create().texOffs(44, 32).addBox(-5, 0, 0, 10, 22, 1),
                PartPose.offsetAndRotation(0, -12.2f, 3.1f, 0.14f, 0, 0));
        capeCenterDef.addOrReplaceChild("cape_left",
                CubeListBuilder.create().texOffs(72, 32).addBox(0, 0, 0, 9, 21, 1),
                PartPose.offsetAndRotation(4.5f, 0, 0, 0, -0.32f, -0.08f));
        capeCenterDef.addOrReplaceChild("cape_right",
                CubeListBuilder.create().texOffs(98, 32).addBox(-9, 0, 0, 9, 21, 1),
                PartPose.offsetAndRotation(-4.5f, 0, 0, 0, 0.32f, 0.08f));

        // Pale aristocratic head with swept-back silver-white hair & long back locks + fangs
        bodyDef.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 64).addBox(-4, -8, -4, 8, 8, 8)
                        .texOffs(38, 64).addBox(-4, -9.6f, -4.1f, 8, 2, 9)
                        .texOffs(78, 64).addBox(-4, -10.5f, -4.3f, 8, 2, 3)
                        .texOffs(106, 64).addBox(-4.6f, -7.2f, -2.5f, 1, 6, 7)
                        .texOffs(106, 64).addBox(3.6f, -7.2f, -2.5f, 1, 6, 7)
                        .texOffs(128, 64).addBox(-4, -8.2f, 3.1f, 8, 10, 2)
                        .texOffs(154, 64).addBox(-3, 1.5f, 3.4f, 6, 6, 1)
                        .texOffs(174, 64).addBox(-1.7f, -1.6f, -4.3f, 1, 2, 1)
                        .texOffs(174, 64).addBox(0.7f, -1.6f, -4.3f, 1, 2, 1),
                PartPose.offset(0, -12, 0));

        // Articulated arms with elbow joints, lace cuffs, and crimson-tipped claws
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            var arm = bodyDef.addOrReplaceChild(side + "_arm",
                    CubeListBuilder.create().texOffs(0, 96).addBox(-1.5f, -1, -1.5f, 3, 8, 3),
                    PartPose.offset(s * 6.0f, -10.8f, 0));
            arm.addOrReplaceChild(side + "_forearm",
                    CubeListBuilder.create()
                            .texOffs(18, 96).addBox(-1.5f, 0, -1.5f, 3, 7, 3)
                            .texOffs(36, 96).addBox(-2, 5.2f, -2, 4, 2, 4)
                            .texOffs(58, 96).addBox(-1.5f, 6.8f, -1.6f, 1, 3, 1)
                            .texOffs(58, 96).addBox(-0.5f, 7.1f, -1.9f, 1, 3, 1)
                            .texOffs(58, 96).addBox(0.5f, 6.8f, -1.6f, 1, 3, 1),
                    PartPose.offset(0, 6.8f, 0));
        }

        root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
        body = root.getChild("body");
        head = body.getChild("head");
        capeCenter = body.getChild("cape_center");
        capeLeft = capeCenter.getChild("cape_left");
        capeRight = capeCenter.getChild("cape_right");
        tailLeft = body.getChild("tailcoat_left");
        tailRight = body.getChild("tailcoat_right");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightForearm = rightArm.getChild("right_forearm");
        leftForearm = leftArm.getChild("left_forearm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    @Override public ModelPart root() {
        return root;
    }

    @Override public void setupAnim(ElderVampire mob, float swing, float amount, float age, float yaw, float pitch) {
        float walk = Mth.cos(swing * 0.62f) * amount;
        float hover = Mth.sin(age * 0.085f) * 0.35f;
        float t = mob.actionProgress();
        float arc = Mth.sin(t * Mth.PI);
        int action = mob.action();

        // Base regal float & walk
        body.y = 10f + hover;
        body.xRot = amount * 0.14f;
        body.yRot = 0f;
        body.zRot = 0f;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        rightLeg.xRot = walk * 0.55f;
        leftLeg.xRot = -walk * 0.55f;
        tailLeft.xRot = 0.12f + amount * 0.25f + Mth.sin(age * 0.11f) * 0.05f;
        tailRight.xRot = 0.12f + amount * 0.25f + Mth.cos(age * 0.11f) * 0.05f;
        capeCenter.xRot = 0.14f + amount * 0.48f + Mth.sin(age * 0.1f) * 0.07f;
        capeLeft.yRot = -0.32f - amount * 0.22f;
        capeRight.yRot = 0.32f + amount * 0.22f;
        rightArm.xRot = -walk * 0.3f - 0.12f;
        leftArm.xRot = walk * 0.3f - 0.12f;
        rightArm.yRot = 0f;
        leftArm.yRot = 0f;
        rightArm.zRot = 0.1f;
        leftArm.zRot = -0.1f;
        rightForearm.xRot = -0.22f;
        leftForearm.xRot = -0.22f;

        switch (action) {
            case ElderVampire.ACTION_SLASH_RIGHT -> {
                // Coiled torso twist into sweeping right-claw slash
                float slash = t < 0.35f ? -t / 0.35f : Mth.sin((t - 0.35f) / 0.65f * Mth.PI);
                body.yRot = -slash * 0.48f;
                body.xRot = 0.15f + arc * 0.22f;
                head.yRot += slash * 0.32f;
                rightArm.xRot = -1.65f + (t > 0.35f ? (t - 0.35f) * 2.1f : 0f);
                rightArm.yRot = -0.55f + (t > 0.35f ? (t - 0.35f) * 2.0f : 0f);
                rightArm.zRot = 0.42f;
                rightForearm.xRot = -0.45f;
                leftArm.xRot = -0.4f;
                leftArm.zRot = -0.35f;
                capeCenter.xRot += arc * 0.45f;
                capeLeft.yRot -= arc * 0.45f;
                capeRight.yRot += arc * 0.45f;
            }
            case ElderVampire.ACTION_SLASH_LEFT -> {
                float slash = t < 0.35f ? -t / 0.35f : Mth.sin((t - 0.35f) / 0.65f * Mth.PI);
                body.yRot = slash * 0.48f;
                body.xRot = 0.15f + arc * 0.22f;
                head.yRot -= slash * 0.32f;
                leftArm.xRot = -1.65f + (t > 0.35f ? (t - 0.35f) * 2.1f : 0f);
                leftArm.yRot = 0.55f - (t > 0.35f ? (t - 0.35f) * 2.0f : 0f);
                leftArm.zRot = -0.42f;
                leftForearm.xRot = -0.45f;
                rightArm.xRot = -0.4f;
                rightArm.zRot = 0.35f;
                capeCenter.xRot += arc * 0.45f;
                capeLeft.yRot -= arc * 0.45f;
                capeRight.yRot += arc * 0.45f;
            }
            case ElderVampire.ACTION_CAST_LANCE -> {
                // Piercing right-hand command, sweeping left cape flourish
                body.y -= arc * 0.9f;
                body.yRot = -0.22f * arc;
                rightArm.xRot = -1.52f * arc - 0.1f;
                rightForearm.xRot = -0.1f;
                leftArm.xRot = -0.35f * arc;
                leftArm.zRot = -0.78f * arc;
                capeCenter.xRot += arc * 0.52f;
                capeLeft.yRot -= arc * 0.85f;
                capeRight.yRot += arc * 0.65f;
            }
            case ElderVampire.ACTION_CAST_SIGIL -> {
                // Levitating ritual pose calling the Blood Moon sigil from above
                body.y -= arc * 1.9f;
                body.xRot = -0.18f * arc;
                head.xRot -= 0.25f * arc;
                rightArm.xRot = -2.45f * arc;
                leftArm.xRot = -2.45f * arc;
                rightArm.zRot = 0.45f * arc;
                leftArm.zRot = -0.45f * arc;
                rightForearm.xRot = -0.35f * arc;
                leftForearm.xRot = -0.35f * arc;
                capeCenter.xRot += arc * 0.65f;
                capeLeft.yRot -= arc * 0.95f;
                capeRight.yRot += arc * 0.95f;
            }
            case ElderVampire.ACTION_CAST_NOVA -> {
                // Fold tightly during gather phase, then violently burst wings open!
                float open = t < 0.42f ? -t / 0.42f : Mth.sin((t - 0.42f) / 0.58f * Mth.PI) * 1.25f;
                body.y -= Math.max(0f, open) * 1.2f;
                rightArm.xRot = -1.25f + Math.max(0f, open) * 0.2f;
                leftArm.xRot = -1.25f + Math.max(0f, open) * 0.2f;
                rightArm.zRot = open > 0 ? 1.15f * open : -0.35f * (-open);
                leftArm.zRot = open > 0 ? -1.15f * open : 0.35f * (-open);
                capeCenter.xRot += Math.max(0f, open) * 0.72f;
                capeLeft.yRot += open > 0 ? -1.1f * open : 0.28f * (-open);
                capeRight.yRot += open > 0 ? 1.1f * open : -0.28f * (-open);
            }
            default -> {}
        }
    }
}
