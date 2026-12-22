package dev.solarion;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Articulated Gothic horror models (256x256 integer box UV) for Heretic Forest mobs. */
final class HereticModel extends HierarchicalModel<HereticMob> {
    private final String kind;
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm, leftArm;
    private final ModelPart rightForearm, leftForearm;
    private final ModelPart rightLeg, leftLeg;
    private final ModelPart rightShin, leftShin;
    private final ModelPart jaw, leftEar, rightEar;
    private final ModelPart tailBase, tailTip;
    private final ModelPart capeCenter, capeLeft, capeRight;

    HereticModel(String kind) {
        this.kind = kind;
        var mesh = new MeshDefinition();
        var base = mesh.getRoot();
        switch (kind) {
            case "frankenstein" -> buildFrankenstein(base);
            case "werewolf" -> buildWerewolf(base);
            case "vampire" -> buildVampire(base);
            default -> buildGhoul(base);
        }
        root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightForearm = rightArm.hasChild("right_forearm") ? rightArm.getChild("right_forearm") : null;
        leftForearm = leftArm.hasChild("left_forearm") ? leftArm.getChild("left_forearm") : null;
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        rightShin = rightLeg.hasChild("right_shin") ? rightLeg.getChild("right_shin") : null;
        leftShin = leftLeg.hasChild("left_shin") ? leftLeg.getChild("left_shin") : null;
        jaw = head.hasChild("jaw") ? head.getChild("jaw") : null;
        leftEar = head.hasChild("left_ear") ? head.getChild("left_ear") : null;
        rightEar = head.hasChild("right_ear") ? head.getChild("right_ear") : null;
        tailBase = body.hasChild("tail_base") ? body.getChild("tail_base") : null;
        tailTip = tailBase != null && tailBase.hasChild("tail_tip") ? tailBase.getChild("tail_tip") : null;
        capeCenter = body.hasChild("cape_center") ? body.getChild("cape_center") : null;
        capeLeft = capeCenter != null && capeCenter.hasChild("cape_left") ? capeCenter.getChild("cape_left") : null;
        capeRight = capeCenter != null && capeCenter.hasChild("cape_right") ? capeCenter.getChild("cape_right") : null;
    }

    private static void buildFrankenstein(PartDefinition base) {
        // Legs: heavy boots touching y=24
        base.addOrReplaceChild("right_leg",
                CubeListBuilder.create()
                        .texOffs(0, 96).addBox(-3, 0, -3, 6, 11, 6)
                        .texOffs(30, 96).addBox(-3.5f, 10, -5, 7, 4, 9),
                PartPose.offset(-4.2f, 10, 0));
        base.addOrReplaceChild("left_leg",
                CubeListBuilder.create()
                        .texOffs(0, 96).addBox(-3, 0, -3, 6, 11, 6)
                        .texOffs(30, 96).addBox(-3.5f, 10, -5, 7, 4, 9),
                PartPose.offset(4.2f, 10, 0));

        // Massive hunched torso + shoulder pads + restraint belt + tattered coat hem
        var body = base.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-7, -14, -4, 14, 14, 8)
                        .texOffs(48, 0).addBox(-8, -15, -4, 16, 6, 8)
                        .texOffs(100, 0).addBox(-7.5f, -3, -4.5f, 15, 3, 9)
                        .texOffs(152, 0).addBox(-7.5f, 0, -4.5f, 15, 7, 9),
                PartPose.offset(0, 10, 0));

        // Flat-topped bolted skull head
        body.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-5, -10, -5, 10, 10, 10)
                        .texOffs(44, 32).addBox(-5, -7, -5.8f, 10, 2, 1)
                        .texOffs(72, 32).addBox(-4.5f, -3, -4.8f, 9, 3, 9)
                        .texOffs(116, 32).addBox(-8, -3, -1, 3, 2, 2)
                        .texOffs(132, 32).addBox(-9, -4, -2, 2, 4, 4)
                        .texOffs(116, 32).addBox(5, -3, -1, 3, 2, 2)
                        .texOffs(132, 32).addBox(7, -4, -2, 2, 4, 4)
                        .texOffs(150, 32).addBox(-1, -10.4f, -4.5f, 2, 1, 1),
                PartPose.offset(0, -15, -0.5f));

        // Articulated heavy arms with iron shackles, dangling chains, and giant fists
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            var arm = body.addOrReplaceChild(side + "_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-3, -1, -3, 6, 10, 6),
                    PartPose.offset(s * 11, -13, 0));
            arm.addOrReplaceChild(side + "_forearm",
                    CubeListBuilder.create()
                            .texOffs(30, 64).addBox(-3, 0, -3, 6, 9, 6)
                            .texOffs(60, 64).addBox(-3.5f, 5.5f, -3.5f, 7, 2, 7)
                            .texOffs(128, 64).addBox(s * 3.2f, 7.5f, -1, 1, 3, 2)
                            .texOffs(94, 64).addBox(-3.5f, 8.5f, -3.5f, 7, 5, 7),
                    PartPose.offset(0, 8.5f, 0));
        }
    }

    private static void buildWerewolf(PartDefinition base) {
        // Digitigrade beast legs
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            var leg = base.addOrReplaceChild(side + "_leg",
                    CubeListBuilder.create()
                            .texOffs(58, 64).addBox(-2.5f, -1, -3, 5, 9, 6),
                    PartPose.offsetAndRotation(s * 3.5f, 9, 1.5f, -0.35f, 0, 0));
            leg.addOrReplaceChild(side + "_shin",
                    CubeListBuilder.create()
                            .texOffs(86, 64).addBox(-2, 0, -2, 4, 8, 4)
                            .texOffs(108, 64).addBox(-2.5f, 7, -4.5f, 5, 2, 7)
                            .texOffs(48, 64).addBox(-2.2f, 6, -5.2f, 1, 4, 1)
                            .texOffs(48, 64).addBox(1.2f, 6, -5.2f, 1, 4, 1),
                    PartPose.offsetAndRotation(0, 7, 1, 0.35f, 0, 0));
        }

        // Forward-leaning muscular torso + ruff mane + jagged dorsal fur spines
        var body = base.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5, -11, -4, 10, 11, 8)
                        .texOffs(40, 0).addBox(-4, -2, -3.5f, 8, 6, 7)
                        .texOffs(76, 0).addBox(-6, -13, -4.5f, 12, 6, 9)
                        .texOffs(124, 0).addBox(-1, -12, 3.2f, 2, 4, 3)
                        .texOffs(124, 0).addBox(-1, -7, 3.5f, 2, 4, 3),
                PartPose.offsetAndRotation(0, 8, 0, 0.38f, 0, 0));

        // 2-segment whip/bushy wolf tail
        var tailBase = body.addOrReplaceChild("tail_base",
                CubeListBuilder.create()
                        .texOffs(0, 96).addBox(-1.5f, -1.5f, 0, 3, 3, 7),
                PartPose.offsetAndRotation(0, 1, 3.5f, -0.55f, 0, 0));
        tailBase.addOrReplaceChild("tail_tip",
                CubeListBuilder.create()
                        .texOffs(28, 96).addBox(-2, -2, 0, 4, 4, 7),
                PartPose.offsetAndRotation(0, 0, 6.5f, 0.25f, 0, 0));

        // Snarling wolf head with articulated jaw, fangs, and twitching ears
        var head = body.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-4.5f, -8, -4.5f, 9, 8, 9)
                        .texOffs(42, 32).addBox(-2.5f, -4.5f, -9, 5, 3, 5)
                        .texOffs(94, 32).addBox(-2.1f, -1.8f, -8.5f, 1, 2, 1)
                        .texOffs(94, 32).addBox(1.1f, -1.8f, -8.5f, 1, 2, 1),
                PartPose.offsetAndRotation(0, -12, -2, -0.32f, 0, 0));
        head.addOrReplaceChild("jaw",
                CubeListBuilder.create()
                        .texOffs(68, 32).addBox(-2.5f, 0, -5, 5, 2, 5)
                        .texOffs(94, 32).addBox(-2, -1.5f, -4.6f, 1, 2, 1)
                        .texOffs(94, 32).addBox(1, -1.5f, -4.6f, 1, 2, 1),
                PartPose.offset(0, -1.5f, -4));
        head.addOrReplaceChild("left_ear",
                CubeListBuilder.create()
                        .texOffs(104, 32).addBox(-1, -5, -1, 2, 5, 2),
                PartPose.offsetAndRotation(3.2f, -7.5f, 0, 0.15f, 0, 0.28f));
        head.addOrReplaceChild("right_ear",
                CubeListBuilder.create()
                        .texOffs(104, 32).addBox(-1, -5, -1, 2, 5, 2),
                PartPose.offsetAndRotation(-3.2f, -7.5f, 0, 0.15f, 0, -0.28f));

        // Long clawed beast arms
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            var arm = body.addOrReplaceChild(side + "_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-2.5f, -1, -2.5f, 5, 9, 5),
                    PartPose.offsetAndRotation(s * 7.5f, -10.5f, -1, -0.25f, 0, s * 0.1f));
            arm.addOrReplaceChild(side + "_forearm",
                    CubeListBuilder.create()
                            .texOffs(26, 64).addBox(-2, 0, -2, 4, 9, 4)
                            .texOffs(48, 64).addBox(-1.8f, 8.2f, -2.3f, 1, 4, 1)
                            .texOffs(48, 64).addBox(-0.5f, 8.5f, -2.6f, 1, 4, 1)
                            .texOffs(48, 64).addBox(0.8f, 8.2f, -2.3f, 1, 4, 1),
                    PartPose.offsetAndRotation(0, 7.5f, 0, -0.35f, 0, 0));
        }
    }

    private static void buildVampire(PartDefinition base) {
        // Tall slender legs & aristocratic boots
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            base.addOrReplaceChild(side + "_leg",
                    CubeListBuilder.create()
                            .texOffs(50, 96).addBox(-2, 0, -2, 4, 12, 4)
                            .texOffs(72, 96).addBox(-2, 10, -4, 4, 3, 6),
                    PartPose.offset(s * 2.1f, 11, 0));
        }

        // Tailcoat body, ruffled jabot, crimson brooch, towering Gothic collar
        var body = base.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -12, -2.5f, 8, 12, 5)
                        .texOffs(32, 0).addBox(-4, 0, 2, 8, 8, 1)
                        .texOffs(56, 0).addBox(-2, -11.5f, -3.2f, 4, 5, 1)
                        .texOffs(72, 0).addBox(-1, -11, -3.8f, 2, 2, 1)
                        .texOffs(84, 0).addBox(-5, -18, 2.2f, 10, 6, 1)
                        .texOffs(112, 0).addBox(-5.2f, -17, -2.2f, 1, 5, 5)
                        .texOffs(112, 0).addBox(4.2f, -17, -2.2f, 1, 5, 5),
                PartPose.offset(0, 11, 0));

        // 3-panel billowing crimson-lined cape
        var capeCenter = body.addOrReplaceChild("cape_center",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-5, 0, 0, 10, 20, 1),
                PartPose.offsetAndRotation(0, -12, 3.0f, 0.14f, 0, 0));
        capeCenter.addOrReplaceChild("cape_left",
                CubeListBuilder.create()
                        .texOffs(28, 32).addBox(0, 0, 0, 8, 19, 1),
                PartPose.offsetAndRotation(4.5f, 0, 0, 0, -0.35f, -0.1f));
        capeCenter.addOrReplaceChild("cape_right",
                CubeListBuilder.create()
                        .texOffs(28, 32).addBox(-8, 0, 0, 8, 19, 1),
                PartPose.offsetAndRotation(-4.5f, 0, 0, 0, 0.35f, 0.1f));

        // Aristocratic pale head with swept-back dark hair and fangs
        body.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 64).addBox(-4, -8, -4, 8, 8, 8)
                        .texOffs(38, 64).addBox(-4, -9.5f, -4.2f, 8, 2, 9)
                        .texOffs(78, 64).addBox(-4, -7, 3.2f, 8, 5, 2)
                        .texOffs(104, 64).addBox(-1.8f, -1.5f, -4.4f, 1, 2, 1)
                        .texOffs(104, 64).addBox(0.8f, -1.5f, -4.4f, 1, 2, 1),
                PartPose.offset(0, -12, 0));

        // Slender arms with laced cuffs and sharp fingernails
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            body.addOrReplaceChild(side + "_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 96).addBox(-1.5f, -1, -1.5f, 3, 12, 3)
                            .texOffs(18, 96).addBox(-2, 9, -2, 4, 2, 4)
                            .texOffs(40, 96).addBox(-1.3f, 10.5f, -1.5f, 1, 3, 1)
                            .texOffs(40, 96).addBox(0.3f, 10.5f, -1.5f, 1, 3, 1),
                    PartPose.offset(s * 5.6f, -10.5f, 0));
        }
    }

    private static void buildGhoul(PartDefinition base) {
        // Bent bony legs
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            base.addOrReplaceChild(side + "_leg",
                    CubeListBuilder.create()
                            .texOffs(0, 96).addBox(-1.5f, 0, -1.5f, 3, 10, 3)
                            .texOffs(18, 96).addBox(-2, 9, -3.5f, 4, 2, 5),
                    PartPose.offset(s * 2.4f, 13, 0.5f));
        }

        // Severely hunched emaciated torso with exposed ribcage, spine knobs & funeral rags
        var body = base.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -10, -3, 8, 10, 6)
                        .texOffs(34, 0).addBox(-4.5f, -9, -3.4f, 9, 5, 6)
                        .texOffs(70, 0).addBox(-1, -10.5f, 2.5f, 2, 3, 2)
                        .texOffs(70, 0).addBox(-1, -6.5f, 2.8f, 2, 3, 2)
                        .texOffs(84, 0).addBox(-4, -1, -3, 8, 7, 6),
                PartPose.offsetAndRotation(0, 13, 0, 0.48f, 0, 0));

        // Forward-thrust gaunt skull with articulated gaping jaw
        var head = body.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-3.5f, -7, -3.5f, 7, 7, 7)
                        .texOffs(64, 32).addBox(-2, -1.2f, -3.8f, 1, 2, 1)
                        .texOffs(64, 32).addBox(1, -1.2f, -3.8f, 1, 2, 1),
                PartPose.offsetAndRotation(0, -10, -2, -0.42f, 0, 0));
        head.addOrReplaceChild("jaw",
                CubeListBuilder.create()
                        .texOffs(34, 32).addBox(-3, 0, -5.2f, 6, 3, 6)
                        .texOffs(64, 32).addBox(-2, -1, -4.9f, 1, 2, 1)
                        .texOffs(64, 32).addBox(1, -1, -4.9f, 1, 2, 1),
                PartPose.offset(0, -1.5f, 1.4f));

        // Unnaturally long scraping arms with jagged bone claws
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            var arm = body.addOrReplaceChild(side + "_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-1.5f, -1, -1.5f, 3, 10, 3),
                    PartPose.offsetAndRotation(s * 5.2f, -9, -1, -0.35f, 0, s * 0.12f));
            arm.addOrReplaceChild(side + "_forearm",
                    CubeListBuilder.create()
                            .texOffs(18, 64).addBox(-1.5f, 0, -1.5f, 3, 11, 3)
                            .texOffs(36, 64).addBox(-1.3f, 10.5f, -1.8f, 1, 4, 1)
                            .texOffs(36, 64).addBox(-0.2f, 10.8f, -2.1f, 1, 4, 1)
                            .texOffs(36, 64).addBox(0.9f, 10.5f, -1.8f, 1, 4, 1),
                    PartPose.offsetAndRotation(0, 8.5f, 0, -0.4f, 0, 0));
        }
    }

    @Override public ModelPart root() {
        return root;
    }

    @Override public void setupAnim(HereticMob mob, float swing, float amount, float age, float yaw, float pitch) {
        float atk = mob.attackAnimTicks() > 0 ? Mth.sin((12 - mob.attackAnimTicks()) / 12f * Mth.PI) : 0f;
        float cast = mob.castAnimTicks() > 0 ? Mth.sin((16 - mob.castAnimTicks()) / 16f * Mth.PI) : 0f;
        float walk = Mth.cos(swing * 0.6662f) * amount;
        float headYaw = yaw * Mth.DEG_TO_RAD;
        float headPitch = pitch * Mth.DEG_TO_RAD;

        switch (kind) {
            case "frankenstein" -> {
                body.y = 10f + Mth.sin(age * 0.08f) * 0.25f;
                body.zRot = Mth.cos(swing * 0.6662f) * amount * 0.12f;
                body.xRot = 0.06f + atk * 0.28f;
                head.yRot = headYaw * 0.85f;
                head.xRot = headPitch * 0.85f - 0.05f;
                head.zRot = Mth.sin(age * 0.05f) * 0.06f + (age % 65 < 5 ? 0.12f : 0f);
                rightLeg.xRot = walk * 0.68f;
                leftLeg.xRot = -walk * 0.68f;
                // Heavy two-handed slam on attack
                rightArm.xRot = -0.35f - walk * 0.45f - atk * 1.45f;
                leftArm.xRot = -0.35f + walk * 0.45f - atk * 1.45f;
                rightArm.zRot = 0.08f + atk * 0.22f;
                leftArm.zRot = -0.08f - atk * 0.22f;
                if (rightForearm != null) rightForearm.xRot = -0.25f - atk * 0.25f;
                if (leftForearm != null) leftForearm.xRot = -0.25f - atk * 0.25f;
            }
            case "werewolf" -> {
                body.y = 8f + Mth.abs(Mth.sin(swing * 0.6662f)) * amount * -0.9f + Mth.sin(age * 0.14f) * 0.18f;
                body.xRot = 0.38f + amount * 0.18f + atk * 0.15f;
                body.yRot = Mth.sin(age * 0.08f) * 0.03f + atk * 0.38f;
                head.yRot = headYaw * 0.9f - atk * 0.22f;
                head.xRot = -0.32f + headPitch * 0.85f;
                if (jaw != null) jaw.xRot = 0.12f + Mth.abs(Mth.sin(age * 0.15f)) * 0.18f + (mob.isAggressive() ? 0.25f : 0f) + atk * 0.35f;
                if (leftEar != null) leftEar.xRot = 0.15f + (age % 50 < 4 ? 0.28f : 0f);
                if (rightEar != null) rightEar.xRot = 0.15f + (age % 73 < 4 ? 0.25f : 0f);
                rightLeg.xRot = -0.35f + walk * 0.92f;
                leftLeg.xRot = -0.35f - walk * 0.92f;
                if (rightShin != null) rightShin.xRot = 0.35f + Math.max(0f, walk) * 0.4f;
                if (leftShin != null) leftShin.xRot = 0.35f + Math.max(0f, -walk) * 0.4f;
                // Wide claw slash combo
                rightArm.xRot = -0.25f - walk * 0.72f - atk * 1.55f;
                leftArm.xRot = -0.25f + walk * 0.72f - atk * 0.85f;
                rightArm.zRot = 0.1f + atk * 0.45f;
                leftArm.zRot = -0.1f - atk * 0.3f;
                if (rightForearm != null) rightForearm.xRot = -0.35f - atk * 0.35f;
                if (leftForearm != null) leftForearm.xRot = -0.35f - atk * 0.2f;
                if (tailBase != null) {
                    tailBase.yRot = Mth.sin(age * 0.24f + swing * 0.4f) * (0.28f + amount * 0.25f);
                    tailBase.xRot = -0.55f + amount * 0.2f;
                }
                if (tailTip != null) tailTip.yRot = Mth.sin(age * 0.24f - 0.8f) * 0.35f;
            }
            case "vampire" -> {
                float hover = Mth.sin(age * 0.1f) * 0.32f;
                body.y = 11f + hover - cast * 0.7f;
                body.xRot = amount * 0.14f - cast * 0.18f;
                head.yRot = headYaw;
                head.xRot = headPitch + cast * 0.1f;
                rightLeg.xRot = walk * 0.52f;
                leftLeg.xRot = -walk * 0.52f;
                // Dramatic cape flaring while gliding or casting crimson magic
                if (capeCenter != null) {
                    capeCenter.xRot = 0.14f + amount * 0.48f + Mth.sin(age * 0.12f) * 0.08f + cast * 0.52f;
                }
                if (capeLeft != null) capeLeft.yRot = -0.35f - amount * 0.25f - cast * 0.78f;
                if (capeRight != null) capeRight.yRot = 0.35f + amount * 0.25f + cast * 0.78f;
                rightArm.xRot = -walk * 0.32f - cast * 1.65f;
                leftArm.xRot = walk * 0.32f - cast * 1.65f;
                rightArm.zRot = 0.08f + cast * 0.48f;
                leftArm.zRot = -0.08f - cast * 0.48f;
            }
            default -> {
                // Ghoul twitching hunched stalk & lunge scratch
                body.y = 13f + Mth.sin(age * 0.22f) * 0.18f;
                body.xRot = 0.48f + atk * 0.38f;
                body.zRot = Mth.sin(swing * 0.9f) * amount * 0.16f + (age % 38 < 3 ? 0.09f : 0f);
                head.yRot = headYaw * 0.9f;
                head.xRot = -0.42f + headPitch * 0.8f;
                head.zRot = Mth.sin(age * 0.17f) * 0.12f + 0.14f;
                if (jaw != null) jaw.xRot = 0.25f + Mth.abs(Mth.sin(age * 0.2f)) * 0.2f + atk * 0.4f;
                rightLeg.xRot = walk * 0.78f;
                leftLeg.xRot = -walk * 0.78f;
                rightArm.xRot = -0.35f - walk * 0.55f - atk * 1.35f;
                leftArm.xRot = -0.35f + walk * 0.55f - atk * 1.15f;
                rightArm.zRot = 0.12f + Mth.sin(age * 0.3f) * 0.04f;
                leftArm.zRot = -0.12f - Mth.sin(age * 0.3f) * 0.04f;
                if (rightForearm != null) rightForearm.xRot = -0.4f - atk * 0.25f;
                if (leftForearm != null) leftForearm.xRot = -0.4f - atk * 0.25f;
            }
        }
    }
}
