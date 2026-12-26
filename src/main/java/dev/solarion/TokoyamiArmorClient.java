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

/** High-detail 3D obsidian-crimson Tokoyami armor model featuring an open Black Gothic Crown (256x256 UV). */
final class TokoyamiArmorClient {
    static final ResourceLocation GLOW_TEX = HereticForest.id("textures/models/armor/tokoyami_armor_3d_glow.png");
    private static TokoyamiArmorModel cached;

    static TokoyamiArmorModel model(LivingEntity living, EquipmentSlot slot, HumanoidModel<?> original) {
        if (cached == null) cached = new TokoyamiArmorModel();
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
                if (!(player.getItemBySlot(slot).getItem() instanceof CastleRewards.TokoyamiArmorItem)) continue;
                var m = model(player, slot, getParentModel());
                m.renderToBuffer(poseStack, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
        }
    }

    static final class TokoyamiArmorModel extends HumanoidModel<LivingEntity> {
        private final ModelPart chestCoat, capeCenter, capeLeft, capeRight, waistBelt;
        private final ModelPart rightGreave, leftGreave, rightBoot, leftBoot;

        TokoyamiArmorModel() {
            super(bake());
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

            // --- HEAD: Open Black Gothic Crown (NO helmet shell/face cover!) ---
            root.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4.5f, -8.8f, -4.5f, 9, 2, 9)         // circlet band
                            .texOffs(40, 0).addBox(-1.5f, -14.4f, -4.9f, 3, 6, 1)       // tall center obsidian spire
                            .texOffs(94, 0).addBox(-1.0f, -11.4f, -5.3f, 2, 2, 1)       // glowing front crimson jewel
                            .texOffs(52, 0).addBox(-4.1f, -12.4f, -4.8f, 2, 4, 1)       // flanking left spire
                            .texOffs(52, 0).addBox(2.1f, -12.4f, -4.8f, 2, 4, 1)        // flanking right spire
                            .texOffs(62, 0).addBox(-4.9f, -12.2f, -1.5f, 1, 4, 3)       // right wing prong
                            .texOffs(62, 0).addBox(3.9f, -12.2f, -1.5f, 1, 4, 3)        // left wing prong
                            .texOffs(74, 0).addBox(-3.5f, -11.4f, 3.9f, 7, 3, 1)        // rear gothic arch
                            .texOffs(94, 0).addBox(-1.0f, -10.4f, 4.3f, 2, 2, 1),       // rear crimson jewel
                    PartPose.ZERO);

            root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);

            // --- BODY: Noble obsidian coat + towering crimson collar + animated 3-panel cape ---
            var body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
            body.addOrReplaceChild("chest_coat",
                    CubeListBuilder.create()
                            .texOffs(0, 32).addBox(-4.5f, -0.3f, -2.5f, 9, 12, 5)
                            .texOffs(32, 32).addBox(-4.0f, 0.4f, -3.2f, 8, 7, 1)
                            .texOffs(54, 32).addBox(-1.5f, 1.8f, -3.8f, 3, 3, 1)
                            .texOffs(66, 32).addBox(-5.0f, 7.6f, -3.0f, 10, 2, 6)
                            .texOffs(102, 32).addBox(-5.0f, -0.8f, -3.0f, 10, 3, 6)
                            .texOffs(140, 32).addBox(-5.0f, -5.6f, 2.2f, 10, 6, 1)
                            .texOffs(166, 32).addBox(-5.2f, -4.6f, -2.0f, 1, 5, 5)
                            .texOffs(166, 32).addBox(4.2f, -4.6f, -2.0f, 1, 5, 5),
                    PartPose.ZERO);

            var capeCenter = body.addOrReplaceChild("cape_center",
                    CubeListBuilder.create().texOffs(0, 54).addBox(-4.5f, 0f, 0f, 9, 18, 1),
                    PartPose.offsetAndRotation(0f, 0.2f, 2.7f, 0.14f, 0f, 0f));
            capeCenter.addOrReplaceChild("cape_left",
                    CubeListBuilder.create().texOffs(24, 54).addBox(0f, 0f, 0f, 5, 17, 1),
                    PartPose.offsetAndRotation(4.2f, 0.2f, 0f, 0f, -0.26f, -0.08f));
            capeCenter.addOrReplaceChild("cape_right",
                    CubeListBuilder.create().texOffs(24, 54).addBox(-5f, 0f, 0f, 5, 17, 1),
                    PartPose.offsetAndRotation(-4.2f, 0.2f, 0f, 0f, 0.26f, 0.08f));

            var waist = body.addOrReplaceChild("waist_belt",
                    CubeListBuilder.create()
                            .texOffs(0, 112).addBox(-4.5f, 9.6f, -3.0f, 9, 3, 6)
                            .texOffs(34, 112).addBox(-1.5f, 9.4f, -3.4f, 3, 3, 1),
                    PartPose.ZERO);
            waist.addOrReplaceChild("tasset_left",
                    CubeListBuilder.create().texOffs(46, 112).addBox(-0.5f, 0f, -2.5f, 1, 7, 5),
                    PartPose.offsetAndRotation(4.5f, 11.4f, 0f, 0f, 0f, -0.16f));
            waist.addOrReplaceChild("tasset_right",
                    CubeListBuilder.create().texOffs(46, 112).addBox(-0.5f, 0f, -2.5f, 1, 7, 5),
                    PartPose.offsetAndRotation(-4.5f, 11.4f, 0f, 0f, 0f, 0.16f));
            waist.addOrReplaceChild("coat_tail_back",
                    CubeListBuilder.create().texOffs(62, 112).addBox(-4.0f, 0f, 0f, 8, 8, 1),
                    PartPose.offsetAndRotation(0f, 11.4f, 2.4f, 0.14f, 0f, 0f));

            // --- ARMS: Obsidian pauldrons w/ ivory vampire-fang clasps & crimson cuffs ---
            var rightArm = root.addOrReplaceChild("right_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 80).addBox(-3.5f, -2.4f, -2.5f, 5, 12, 5)
                            .texOffs(24, 80).addBox(-4.5f, -3.2f, -3.0f, 6, 4, 6)
                            .texOffs(122, 80).addBox(-2.0f, -3.0f, -3.6f, 1, 3, 2)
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
                            .texOffs(122, 80).mirror().addBox(1.0f, -3.0f, -3.6f, 1, 3, 2).mirror(false)
                            .texOffs(72, 80).mirror().addBox(-1.3f, 4.4f, -2.5f, 5, 5, 5).mirror(false)
                            .texOffs(96, 80).mirror().addBox(-1.2f, 7.6f, -3.0f, 5, 2, 6).mirror(false),
                    PartPose.offset(5f, 2f, 0f));
            leftArm.addOrReplaceChild("left_pauldron_wing",
                    CubeListBuilder.create().texOffs(52, 80).mirror().addBox(-1.0f, 0f, -3.0f, 2, 4, 6).mirror(false),
                    PartPose.offsetAndRotation(4.3f, -1.6f, 0f, 0f, 0f, -0.26f));

            // --- LEGS: Shadow greaves (LEGS) + swift obsidian sabaton boots (FEET) ---
            var rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12f, 0f));
            rightLeg.addOrReplaceChild("right_greave",
                    CubeListBuilder.create()
                            .texOffs(84, 112).addBox(-2.5f, -0.2f, -2.5f, 5, 9, 5)
                            .texOffs(108, 112).addBox(-2.0f, 3.4f, -3.1f, 4, 3, 1)
                            .texOffs(122, 112).addBox(-3.1f, 1.0f, -1.0f, 1, 7, 2),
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
                            .texOffs(122, 112).mirror().addBox(2.1f, 1.0f, -1.0f, 1, 7, 2).mirror(false),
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

            float age = living != null ? living.tickCount : 0f;
            float walk = living != null ? Math.min(1f, living.walkAnimation.speed()) : 0f;
            boolean sprint = living != null && living.isSprinting();
            boolean crouch = living != null && living.isCrouching();
            capeCenter.xRot = 0.14f + walk * 0.50f + (sprint ? 0.38f : 0f) + (crouch ? 0.18f : 0f)
                    + Mth.sin(age * 0.12f) * 0.06f;
            capeLeft.yRot = -0.26f - walk * 0.22f - (sprint ? 0.16f : 0f);
            capeRight.yRot = 0.26f + walk * 0.22f + (sprint ? 0.16f : 0f);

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
