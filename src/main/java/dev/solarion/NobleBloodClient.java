package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderPlayerEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Client-side renderers for the Noble Vampire transformation, swirling crimson aura, and Ghoul familiar. */
final class NobleBloodClient {
    private static final ResourceLocation GLOW_TEX = HereticForest.id("textures/entity/elder_vampire_glow.png");
    private static final ResourceLocation VFX_TEX = HereticForest.id("textures/entity/vfx_glow.png");
    private static final java.util.concurrent.atomic.AtomicBoolean SETUP_DONE = new java.util.concurrent.atomic.AtomicBoolean();
    private static VampirePlayerModel vampireModel;

    static void setup() {
        if (!SETUP_DONE.compareAndSet(false, true)) return;
        FormClient.registerRenderer("solarion:noble_vampire", (event, texture) -> {
            if (vampireModel == null) vampireModel = new VampirePlayerModel();
            vampireModel.render(event, texture);
        });
        FormClient.registerAura("solarion:crimson_aura", NobleBloodClient::renderCrimsonAura);
        FormClient.registerMovement("solarion:vampire_dash_float", (p, part, original) -> {
            if (!p.isSprinting() || p.isInWaterOrBubble() || p.isInLava() || p.isFallFlying()
                    || p.isPassenger() || p.getAbilities().flying) return;
            p.setMaxUpStep(Math.max(original, (float) part.tertiary()));
            if (!p.onGround()) {
                if (p.input != null && (p.input.leftImpulse != 0f || p.input.forwardImpulse != 0f)) {
                    p.moveRelative((float) (0.026 * Math.max(0.0, part.value())),
                            new Vec3(p.input.leftImpulse, 0.0, p.input.forwardImpulse));
                }
                var velocity = p.getDeltaMovement();
                var clamped = NobleBloodForm.clampFallVelocity(velocity, part.secondary());
                if (clamped != velocity) {
                    p.setDeltaMovement(clamped);
                    p.fallDistance = 0f;
                }
            }
        });
    }

    private static void renderCrimsonAura(RenderPlayerEvent.Pre event, FormDefinitions.Definition def) {
        var player = event.getEntity();
        float partial = event.getPartialTick();
        float age = player.tickCount + partial;
        PoseStack stack = event.getPoseStack();
        VertexConsumer vc = event.getMultiBufferSource().getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));

        stack.pushPose();
        Matrix4f m = stack.last().pose();
        Matrix3f n = stack.last().normal();

        // Ground crimson sigil ring gently pulsing around the vampire's feet
        float pulse = 0.85f + 0.15f * Mth.sin(age * 0.18f);
        float ringR = 0.72f * pulse;
        int segs = 20;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (Math.PI * 2 * i / segs) + age * 0.06f;
            float a1 = (float) (Math.PI * 2 * (i + 1) / segs) + age * 0.06f;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float inner = ringR * 0.78f;
            vc.vertex(m, c0 * inner, 0.06f, s0 * inner).color(255, 22, 52, 165).uv(0f, 0f)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
            vc.vertex(m, c1 * inner, 0.06f, s1 * inner).color(255, 22, 52, 165).uv(1f, 0f)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
            vc.vertex(m, c1 * ringR, 0.06f, s1 * ringR).color(255, 95, 120, 45).uv(1f, 1f)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
            vc.vertex(m, c0 * ringR, 0.06f, s0 * ringR).color(255, 95, 120, 45).uv(0f, 1f)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        }

        // Three spiraling translucent crimson energy ribbons swirling around the body
        for (int strand = 0; strand < 3; strand++) {
            float baseAngle = strand * Mth.TWO_PI / 3f + age * 0.14f;
            int steps = 14;
            for (int i = 0; i < steps; i++) {
                float t0 = (float) i / steps;
                float t1 = (float) (i + 1) / steps;
                float y0 = 0.15f + t0 * 2.05f;
                float y1 = 0.15f + t1 * 2.05f;
                float ang0 = baseAngle + t0 * 4.2f;
                float ang1 = baseAngle + t1 * 4.2f;
                float r0 = 0.56f + 0.18f * Mth.sin(t0 * Mth.PI + age * 0.2f);
                float r1 = 0.56f + 0.18f * Mth.sin(t1 * Mth.PI + age * 0.2f);
                float fade0 = Mth.sin(t0 * Mth.PI);
                float fade1 = Mth.sin(t1 * Mth.PI);
                float w = 0.11f;
                int a0 = (int) (185 * fade0);
                int a1 = (int) (185 * fade1);

                float x0 = Mth.cos(ang0) * r0, z0 = Mth.sin(ang0) * r0;
                float x1 = Mth.cos(ang1) * r1, z1 = Mth.sin(ang1) * r1;
                vc.vertex(m, x0, y0 - w, z0).color(255, 18, 48, a0).uv(0f, 1f)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                vc.vertex(m, x1, y1 - w, z1).color(255, 18, 48, a1).uv(1f, 1f)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                vc.vertex(m, x1, y1 + w, z1).color(255, 160, 180, a1).uv(1f, 0f)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                vc.vertex(m, x0, y0 + w, z0).color(255, 160, 180, a0).uv(0f, 0f)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
            }
        }
        stack.popPose();

        // Ambient rising crimson motes
        if (player.level() != null && player.getRandom().nextFloat() < 0.25f) {
            double a = player.getRandom().nextDouble() * Math.PI * 2;
            player.level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                    player.getX() + Math.cos(a) * 0.55,
                    player.getY() + 0.15 + player.getRandom().nextDouble() * 1.6,
                    player.getZ() + Math.sin(a) * 0.55,
                    0, 0.04, 0);
        }
    }

    /** Aristocratic white-haired vampire form reusing the exact 256x256 integer box UV of ElderVampireModel. */
    private static final class VampirePlayerModel {
        private final ModelPart root, body, head;
        private final ModelPart capeCenter, capeLeft, capeRight;
        private final ModelPart tailLeft, tailRight;
        private final ModelPart rightArm, leftArm, rightForearm, leftForearm;
        private final ModelPart rightLeg, leftLeg;

        VampirePlayerModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                base.addOrReplaceChild(side + "_leg",
                        CubeListBuilder.create()
                                .texOffs(68, 96).addBox(-2, 0, -2, 4, 13, 4)
                                .texOffs(90, 96).addBox(-2, 10, -3.8f, 4, 4, 6),
                        PartPose.offset(s * 2.15f, 10, 0));
            }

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

            bodyDef.addOrReplaceChild("tailcoat_left",
                    CubeListBuilder.create().texOffs(144, 0).addBox(0.3f, 0, 1.9f, 4, 10, 1),
                    PartPose.offsetAndRotation(0, -0.5f, 0, 0.12f, 0, -0.05f));
            bodyDef.addOrReplaceChild("tailcoat_right",
                    CubeListBuilder.create().texOffs(158, 0).addBox(-4.3f, 0, 1.9f, 4, 10, 1),
                    PartPose.offsetAndRotation(0, -0.5f, 0, 0.12f, 0, 0.05f));

            var capeCenterDef = bodyDef.addOrReplaceChild("cape_center",
                    CubeListBuilder.create().texOffs(44, 32).addBox(-5, 0, 0, 10, 22, 1),
                    PartPose.offsetAndRotation(0, -12.2f, 3.1f, 0.14f, 0, 0));
            capeCenterDef.addOrReplaceChild("cape_left",
                    CubeListBuilder.create().texOffs(72, 32).addBox(0, 0, 0, 9, 21, 1),
                    PartPose.offsetAndRotation(4.5f, 0, 0, 0, -0.32f, -0.08f));
            capeCenterDef.addOrReplaceChild("cape_right",
                    CubeListBuilder.create().texOffs(98, 32).addBox(-9, 0, 0, 9, 21, 1),
                    PartPose.offsetAndRotation(-4.5f, 0, 0, 0, 0.32f, 0.08f));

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

        void render(RenderPlayerEvent.Pre event, ResourceLocation texture) {
            var p = event.getEntity();
            float t = event.getPartialTick();
            float age = p.tickCount + t;
            float yaw = Mth.rotLerp(t, p.yBodyRotO, p.yBodyRot);
            float headYaw = Mth.wrapDegrees(Mth.rotLerp(t, p.yHeadRotO, p.yHeadRot) - yaw) * Mth.DEG_TO_RAD;
            float pitch = p.getViewXRot(t) * Mth.DEG_TO_RAD;
            float walkSpeed = p.walkAnimation.speed(t);
            float walk = Mth.cos(p.walkAnimation.position(t) * 0.65f) * walkSpeed;
            float swing = Mth.sin(p.getAttackAnim(t) * Mth.PI);
            boolean sprinting = p.isSprinting();

            float floatY = sprinting ? -2.4f : Mth.sin(age * 0.1f) * 0.35f;
            body.y = 10f + floatY;
            body.xRot = (sprinting ? 0.36f : walkSpeed * 0.14f) + swing * 0.18f;
            body.yRot = -swing * 0.35f;
            head.yRot = headYaw;
            head.xRot = pitch - (sprinting ? 0.25f : 0f);
            rightLeg.xRot = sprinting ? 0.32f : walk * 0.55f;
            leftLeg.xRot = sprinting ? 0.16f : -walk * 0.55f;
            tailLeft.xRot = 0.12f + walkSpeed * 0.35f + (sprinting ? 0.45f : 0f);
            tailRight.xRot = 0.12f + walkSpeed * 0.35f + (sprinting ? 0.45f : 0f);
            capeCenter.xRot = 0.14f + walkSpeed * 0.55f + (sprinting ? 0.65f : 0f) + Mth.sin(age * 0.14f) * 0.08f;
            capeLeft.yRot = -0.32f - walkSpeed * 0.28f - (sprinting ? 0.32f : 0f);
            capeRight.yRot = 0.32f + walkSpeed * 0.28f + (sprinting ? 0.32f : 0f);
            rightArm.xRot = -walk * 0.3f - 0.15f - swing * 1.35f;
            leftArm.xRot = walk * 0.3f - 0.15f;
            rightArm.zRot = 0.1f + swing * 0.35f;
            leftArm.zRot = -0.1f - (sprinting ? 0.2f : 0f);
            rightForearm.xRot = -0.22f - swing * 0.3f;
            leftForearm.xRot = -0.22f;

            var pose = event.getPoseStack();
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180f - yaw));
            pose.scale(-1f, -1f, 1f);
            pose.translate(0f, -1.5f, 0f);
            root.render(pose, event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(texture)),
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY);
            root.render(pose, event.getMultiBufferSource().getBuffer(RenderType.eyes(GLOW_TEX)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    /** Ghoul familiar 3D model reusing the exact 256x256 integer box UV of ghoul.png. */
    static final class GhoulFamiliarModel extends HierarchicalModel<NobleBloodForm.GhoulFamiliar> {
        private final ModelPart root, body, head, jaw;
        private final ModelPart rightArm, leftArm, rightForearm, leftForearm, rightLeg, leftLeg;

        GhoulFamiliarModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                base.addOrReplaceChild(side + "_leg",
                        CubeListBuilder.create()
                                .texOffs(0, 96).addBox(-1.5f, 0, -1.5f, 3, 10, 3)
                                .texOffs(18, 96).addBox(-2, 9, -3.5f, 4, 2, 5),
                        PartPose.offset(s * 2.4f, 13, 0.5f));
            }

            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4, -10, -3, 8, 10, 6)
                            .texOffs(34, 0).addBox(-4.5f, -9, -3.4f, 9, 5, 6)
                            .texOffs(70, 0).addBox(-1, -10.5f, 2.5f, 2, 3, 2)
                            .texOffs(70, 0).addBox(-1, -6.5f, 2.8f, 2, 3, 2)
                            .texOffs(84, 0).addBox(-4, -1, -3, 8, 7, 6),
                    PartPose.offsetAndRotation(0, 13, 0, 0.48f, 0, 0));

            var headDef = bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 32).addBox(-3.5f, -7, -3.5f, 7, 7, 7)
                            .texOffs(64, 32).addBox(-2, -1.2f, -3.8f, 1, 2, 1)
                            .texOffs(64, 32).addBox(1, -1.2f, -3.8f, 1, 2, 1),
                    PartPose.offsetAndRotation(0, -10, -2, -0.42f, 0, 0));
            headDef.addOrReplaceChild("jaw",
                    CubeListBuilder.create()
                            .texOffs(34, 32).addBox(-3, 0, -5.2f, 6, 3, 6)
                            .texOffs(64, 32).addBox(-2, -1, -4.9f, 1, 2, 1)
                            .texOffs(64, 32).addBox(1, -1, -4.9f, 1, 2, 1),
                    PartPose.offset(0, -1.5f, 1.4f));

            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var arm = bodyDef.addOrReplaceChild(side + "_arm",
                        CubeListBuilder.create().texOffs(0, 64).addBox(-1.5f, -1, -1.5f, 3, 10, 3),
                        PartPose.offsetAndRotation(s * 5.2f, -9, -1, -0.35f, 0, s * 0.12f));
                arm.addOrReplaceChild(side + "_forearm",
                        CubeListBuilder.create()
                                .texOffs(18, 64).addBox(-1.5f, 0, -1.5f, 3, 11, 3)
                                .texOffs(36, 64).addBox(-1.3f, 10.5f, -1.8f, 1, 4, 1)
                                .texOffs(36, 64).addBox(-0.2f, 10.8f, -2.1f, 1, 4, 1)
                                .texOffs(36, 64).addBox(0.9f, 10.5f, -1.8f, 1, 4, 1),
                        PartPose.offsetAndRotation(0, 8.5f, 0, -0.4f, 0, 0));
            }

            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            jaw = head.getChild("jaw");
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

        @Override public void setupAnim(NobleBloodForm.GhoulFamiliar mob, float swing, float amount, float age, float yaw, float pitch) {
            float walk = Mth.cos(swing * 0.6662f) * amount;
            float atk = Mth.sin(attackTime * Mth.PI);
            body.y = 13f + Mth.sin(age * 0.22f) * 0.18f;
            body.xRot = 0.48f + atk * 0.35f;
            body.zRot = Mth.sin(swing * 0.9f) * amount * 0.15f;
            head.yRot = yaw * Mth.DEG_TO_RAD * 0.9f;
            head.xRot = -0.42f + pitch * Mth.DEG_TO_RAD * 0.8f;
            jaw.xRot = 0.22f + Mth.abs(Mth.sin(age * 0.2f)) * 0.18f + atk * 0.35f;
            rightLeg.xRot = walk * 0.78f;
            leftLeg.xRot = -walk * 0.78f;
            rightArm.xRot = -0.35f - walk * 0.55f - atk * 1.25f;
            leftArm.xRot = -0.35f + walk * 0.55f - atk * 1.1f;
            rightForearm.xRot = -0.4f - atk * 0.25f;
            leftForearm.xRot = -0.4f - atk * 0.25f;
        }
    }
}
