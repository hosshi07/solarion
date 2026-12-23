package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.EntityRenderersEvent;

/** High-detail 3D Gothic hunter armor model (256x256 integer box UV) with animated cape & emissive glow overlay. */
final class HereticArmorClient {
    static final ResourceLocation GLOW_TEX = HereticForest.id("textures/models/armor/heretic_hunter_3d_glow.png");
    private static HereticArmorModel cached;

    static HereticArmorModel model(LivingEntity living, EquipmentSlot slot, HumanoidModel<?> original) {
        if (cached == null) cached = new HereticArmorModel();
        cached.syncFrom(living, slot, original);
        return cached;
    }

    static void addGlowLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : new String[]{"default", "slim"}) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new GlowLayer(renderer));
            }
        }
    }

    private static final class GlowLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        private static final EquipmentSlot[] ARMOR_SLOTS = {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };

        GlowLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (player.isInvisible()) return;
            var vc = buffer.getBuffer(RenderType.eyes(GLOW_TEX));
            for (var slot : ARMOR_SLOTS) {
                if (!(player.getItemBySlot(slot).getItem() instanceof HereticGear.HereticArmorItem)) continue;
                var m = model(player, slot, getParentModel());
                m.renderToBuffer(poseStack, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
        }
    }

    static final class HereticArmorModel extends HumanoidModel<LivingEntity> {
        private final ModelPart hatPlume;
        private final ModelPart chestCoat, capeCenter, capeLeft, capeRight, waistBelt;
        private final ModelPart rightGreave, leftGreave, rightBoot, leftBoot;

        HereticArmorModel() {
            super(bake());
            hatPlume = head.getChild("hat_plume");
            chestCoat = body.getChild("chest_coat");
            capeCenter = body.getChild("cape_center");
            capeLeft = capeCenter.getChild("cape_left");
            capeRight = capeCenter.getChild("cape_right");
            waistBelt = body.getChild("waist_belt");
            rightGreave = rightLeg.getChild("right_greave");
            leftGreave = leftLeg.getChild("left_greave");
            rightBoot = rightLeg.getChild("right_boot");
            leftBoot = leftLeg.getChild("left_boot");
        }

        private static ModelPart bake() {
            var mesh = new MeshDefinition();
            var root = mesh.getRoot();

            // --- HEAD: Gothic masked tricorn hunter helm ---
            var head = root.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4.5f, -8.5f, -4.5f, 9, 9, 9)
                            .texOffs(40, 0).addBox(-4.0f, -3.6f, -5.0f, 8, 4, 1)
                            .texOffs(64, 0).addBox(-4.8f, -5.0f, -4.6f, 1, 5, 5)
                            .texOffs(64, 0).addBox(3.8f, -5.0f, -4.6f, 1, 5, 5)
                            .texOffs(80, 0).addBox(-4.5f, -6.2f, -5.1f, 9, 2, 1)
                            .texOffs(104, 0).addBox(-1.0f, -5.0f, -5.3f, 2, 2, 1)
                            .texOffs(116, 0).addBox(-6.5f, -7.8f, -6.5f, 13, 1, 13)
                            .texOffs(204, 0).addBox(-4.0f, -11.6f, -4.0f, 8, 4, 8)
                            .texOffs(40, 14).addBox(-4.5f, -8.8f, -4.5f, 9, 1, 9)
                            .texOffs(80, 14).addBox(-1.5f, -9.6f, -4.9f, 3, 2, 1),
                    PartPose.ZERO);
            head.addOrReplaceChild("brim_left",
                    CubeListBuilder.create().texOffs(172, 0).addBox(-1.0f, -1.5f, -5.5f, 2, 2, 11),
                    PartPose.offsetAndRotation(5.6f, -8.2f, 0f, 0f, 0f, -0.42f));
            head.addOrReplaceChild("brim_right",
                    CubeListBuilder.create().texOffs(172, 0).addBox(-1.0f, -1.5f, -5.5f, 2, 2, 11),
                    PartPose.offsetAndRotation(-5.6f, -8.2f, 0f, 0f, 0f, 0.42f));
            head.addOrReplaceChild("hat_plume",
                    CubeListBuilder.create().texOffs(92, 14).addBox(-1.5f, 0f, 0f, 3, 7, 1),
                    PartPose.offsetAndRotation(0f, -9.4f, 4.3f, 0.24f, 0f, 0f));

            root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);

            // --- BODY: chest coat + animated cape (CHEST), buckled belt + tassets (LEGS) ---
            var body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
            body.addOrReplaceChild("chest_coat",
                    CubeListBuilder.create()
                            .texOffs(0, 32).addBox(-4.5f, -0.3f, -2.5f, 9, 12, 5)
                            .texOffs(32, 32).addBox(-4.0f, 0.4f, -3.2f, 8, 7, 1)
                            .texOffs(54, 32).addBox(-1.5f, 1.8f, -3.8f, 3, 3, 1)
                            .texOffs(66, 32).addBox(-5.0f, 7.6f, -3.0f, 10, 2, 6)
                            .texOffs(102, 32).addBox(-5.0f, -0.8f, -3.0f, 10, 3, 6)
                            .texOffs(140, 32).addBox(-5.0f, -4.6f, 2.2f, 10, 5, 1)
                            .texOffs(166, 32).addBox(-5.2f, -4.0f, -2.0f, 1, 4, 5)
                            .texOffs(166, 32).addBox(4.2f, -4.0f, -2.0f, 1, 4, 5),
                    PartPose.ZERO);

            var capeCenter = body.addOrReplaceChild("cape_center",
                    CubeListBuilder.create().texOffs(0, 54).addBox(-4.5f, 0f, 0f, 9, 17, 1),
                    PartPose.offsetAndRotation(0f, 0.2f, 2.7f, 0.14f, 0f, 0f));
            capeCenter.addOrReplaceChild("cape_left",
                    CubeListBuilder.create().texOffs(24, 54).addBox(0f, 0f, 0f, 5, 16, 1),
                    PartPose.offsetAndRotation(4.2f, 0.2f, 0f, 0f, -0.26f, -0.08f));
            capeCenter.addOrReplaceChild("cape_right",
                    CubeListBuilder.create().texOffs(24, 54).addBox(-5f, 0f, 0f, 5, 16, 1),
                    PartPose.offsetAndRotation(-4.2f, 0.2f, 0f, 0f, 0.26f, 0.08f));

            var waist = body.addOrReplaceChild("waist_belt",
                    CubeListBuilder.create()
                            .texOffs(0, 112).addBox(-4.5f, 9.6f, -3.0f, 9, 3, 6)
                            .texOffs(34, 112).addBox(-1.5f, 9.4f, -3.4f, 3, 3, 1),
                    PartPose.ZERO);
            waist.addOrReplaceChild("tasset_left",
                    CubeListBuilder.create().texOffs(46, 112).addBox(-0.5f, 0f, -2.5f, 1, 6, 5),
                    PartPose.offsetAndRotation(4.5f, 11.4f, 0f, 0f, 0f, -0.16f));
            waist.addOrReplaceChild("tasset_right",
                    CubeListBuilder.create().texOffs(46, 112).addBox(-0.5f, 0f, -2.5f, 1, 6, 5),
                    PartPose.offsetAndRotation(-4.5f, 11.4f, 0f, 0f, 0f, 0.16f));
            waist.addOrReplaceChild("coat_tail_back",
                    CubeListBuilder.create().texOffs(62, 112).addBox(-4.0f, 0f, 0f, 8, 7, 1),
                    PartPose.offsetAndRotation(0f, 11.4f, 2.4f, 0.14f, 0f, 0f));

            // --- ARMS: multi-tier silver pauldrons, armored sleeves, flared gauntlet cuffs ---
            var rightArm = root.addOrReplaceChild("right_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 80).addBox(-3.5f, -2.4f, -2.5f, 5, 12, 5)
                            .texOffs(24, 80).addBox(-4.5f, -3.2f, -3.0f, 6, 4, 6)
                            .texOffs(72, 80).addBox(-3.7f, 4.4f, -2.5f, 5, 5, 5)
                            .texOffs(96, 80).addBox(-3.8f, 7.6f, -3.0f, 5, 2, 6),
                    PartPose.offset(-5f, 2f, 0f));
            rightArm.addOrReplaceChild("right_pauldron_wing",
                    CubeListBuilder.create().texOffs(52, 80).addBox(-1.0f, 0f, -3.0f, 2, 4, 6),
                    PartPose.offsetAndRotation(-4.3f, -1.6f, 0f, 0f, 0f, 0.26f));

            var leftArm = root.addOrReplaceChild("left_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 80).mirror().addBox(-1.5f, -2.4f, -2.5f, 5, 12, 5).mirror(false)
                            .texOffs(24, 80).mirror().addBox(-1.5f, -3.2f, -3.0f, 6, 4, 6).mirror(false)
                            .texOffs(72, 80).mirror().addBox(-1.3f, 4.4f, -2.5f, 5, 5, 5).mirror(false)
                            .texOffs(96, 80).mirror().addBox(-1.2f, 7.6f, -3.0f, 5, 2, 6).mirror(false),
                    PartPose.offset(5f, 2f, 0f));
            leftArm.addOrReplaceChild("left_pauldron_wing",
                    CubeListBuilder.create().texOffs(52, 80).mirror().addBox(-1.0f, 0f, -3.0f, 2, 4, 6).mirror(false),
                    PartPose.offsetAndRotation(4.3f, -1.6f, 0f, 0f, 0f, -0.26f));

            // --- LEGS: voltaic greaves (LEGS) + wolf-fang sabaton boots (FEET) ---
            var rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12f, 0f));
            rightLeg.addOrReplaceChild("right_greave",
                    CubeListBuilder.create()
                            .texOffs(84, 112).addBox(-2.5f, -0.2f, -2.5f, 5, 9, 5)
                            .texOffs(108, 112).addBox(-2.0f, 3.4f, -3.1f, 4, 3, 1)
                            .texOffs(122, 112).addBox(-3.1f, 1.0f, -1.0f, 1, 7, 2)
                            .texOffs(132, 112).addBox(-3.4f, 1.4f, -1.5f, 2, 1, 3)
                            .texOffs(132, 112).addBox(-3.4f, 6.2f, -1.5f, 2, 1, 3),
                    PartPose.ZERO);
            var rightBoot = rightLeg.addOrReplaceChild("right_boot",
                    CubeListBuilder.create()
                            .texOffs(0, 144).addBox(-2.5f, 6.8f, -2.5f, 5, 5, 5)
                            .texOffs(24, 144).addBox(-3.0f, 6.4f, -3.0f, 6, 2, 6)
                            .texOffs(52, 144).addBox(-2.5f, 9.5f, -3.8f, 5, 3, 7),
                    PartPose.ZERO);
            rightBoot.addOrReplaceChild("right_spur",
                    CubeListBuilder.create().texOffs(80, 144).addBox(-0.5f, -1.0f, 0f, 1, 2, 3),
                    PartPose.offsetAndRotation(-3.0f, 9.2f, 0.8f, 0.32f, -0.22f, 0f));

            var leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12f, 0f));
            leftLeg.addOrReplaceChild("left_greave",
                    CubeListBuilder.create()
                            .texOffs(84, 112).mirror().addBox(-2.5f, -0.2f, -2.5f, 5, 9, 5).mirror(false)
                            .texOffs(108, 112).mirror().addBox(-2.0f, 3.4f, -3.1f, 4, 3, 1).mirror(false)
                            .texOffs(122, 112).mirror().addBox(2.1f, 1.0f, -1.0f, 1, 7, 2).mirror(false)
                            .texOffs(132, 112).mirror().addBox(1.4f, 1.4f, -1.5f, 2, 1, 3).mirror(false)
                            .texOffs(132, 112).mirror().addBox(1.4f, 6.2f, -1.5f, 2, 1, 3).mirror(false),
                    PartPose.ZERO);
            var leftBoot = leftLeg.addOrReplaceChild("left_boot",
                    CubeListBuilder.create()
                            .texOffs(0, 144).mirror().addBox(-2.5f, 6.8f, -2.5f, 5, 5, 5).mirror(false)
                            .texOffs(24, 144).mirror().addBox(-3.0f, 6.4f, -3.0f, 6, 2, 6).mirror(false)
                            .texOffs(52, 144).mirror().addBox(-2.5f, 9.5f, -3.8f, 5, 3, 7).mirror(false),
                    PartPose.ZERO);
            leftBoot.addOrReplaceChild("left_spur",
                    CubeListBuilder.create().texOffs(80, 144).mirror().addBox(-0.5f, -1.0f, 0f, 1, 2, 3).mirror(false),
                    PartPose.offsetAndRotation(3.0f, 9.2f, 0.8f, 0.32f, 0.22f, 0f));

            return LayerDefinition.create(mesh, 256, 256).bakeRoot();
        }

        void syncFrom(LivingEntity living, EquipmentSlot slot, HumanoidModel<?> src) {
            young = src.young;
            riding = src.riding;
            crouching = src.crouching;
            head.copyFrom(src.head);
            hat.copyFrom(src.hat);
            body.copyFrom(src.body);
            rightArm.copyFrom(src.rightArm);
            leftArm.copyFrom(src.leftArm);
            rightLeg.copyFrom(src.rightLeg);
            leftLeg.copyFrom(src.leftLeg);

            // Animated cape & hat plume sway
            float age = living != null ? living.tickCount : 0f;
            float walk = living != null ? Math.min(1f, living.walkAnimation.speed()) : 0f;
            boolean sprint = living != null && living.isSprinting();
            boolean crouch = living != null && living.isCrouching();
            float billow = 0.14f + walk * 0.48f + (sprint ? 0.36f : 0f) + (crouch ? 0.18f : 0f)
                    + Mth.sin(age * 0.12f) * 0.06f;
            capeCenter.xRot = billow;
            capeLeft.yRot = -0.26f - walk * 0.22f - (sprint ? 0.16f : 0f);
            capeRight.yRot = 0.26f + walk * 0.22f + (sprint ? 0.16f : 0f);
            hatPlume.xRot = 0.24f + walk * 0.35f + (sprint ? 0.25f : 0f) + Mth.sin(age * 0.16f) * 0.08f;

            // Strict per-slot part visibility
            setAllVisible(false);
            chestCoat.visible = false;
            capeCenter.visible = false;
            waistBelt.visible = false;
            rightGreave.visible = false;
            leftGreave.visible = false;
            rightBoot.visible = false;
            leftBoot.visible = false;

            switch (slot) {
                case HEAD -> head.visible = true;
                case CHEST -> {
                    body.visible = true;
                    chestCoat.visible = true;
                    capeCenter.visible = true;
                    rightArm.visible = true;
                    leftArm.visible = true;
                }
                case LEGS -> {
                    body.visible = true;
                    waistBelt.visible = true;
                    rightLeg.visible = true;
                    leftLeg.visible = true;
                    rightGreave.visible = true;
                    leftGreave.visible = true;
                }
                case FEET -> {
                    rightLeg.visible = true;
                    leftLeg.visible = true;
                    rightBoot.visible = true;
                    leftBoot.visible = true;
                }
                default -> {}
            }
        }
    }
}
