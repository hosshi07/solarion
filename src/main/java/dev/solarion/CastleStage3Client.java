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
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.EntityRenderersEvent;

/**
 * Bespoke 3D models & renderers for Elisabeth's Castle Stage 3 (Part 1):
 * - CastleGreatDoor (512x512 UV): colossal 9x11 pointed Gothic twin-leaf cathedral door
 *   with glowing split Blood-Moon & Bat-Wing emblem and smooth inward swinging animation.
 * - Queen Elisabeth (512x512 UV): faithfully modeled from reference artwork with
 *   voluminous wavy silver-white hair, fixed crimson rose ornament, black Gothic tiara
 *   with glowing red gem, high flared crimson-gold collar, sweeping cloak, long black gloves,
 *   garter stockings & heeled boots, and large articulated obsidian-crimson bat wings.
 */
final class CastleStage3Client {
    private static final ResourceLocation DOOR_TEX = HereticForest.id("textures/entity/castle_great_door.png");
    private static final ResourceLocation DOOR_GLOW = HereticForest.id("textures/entity/castle_great_door_glow.png");
    private static final ResourceLocation ELISABETH_TEX = HereticForest.id("textures/entity/elisabeth.png");
    private static final ResourceLocation ELISABETH_GLOW = HereticForest.id("textures/entity/elisabeth_glow.png");

    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CastleMobs.GREAT_DOOR.get(), CastleGreatDoorRenderer::new);
        event.registerEntityRenderer(CastleMobs.ELISABETH.get(), ctx -> {
            var model = new ElisabethModel();
            var renderer = new MobRenderer<CastleStage3.Elisabeth, ElisabethModel>(ctx, model, 0.72f) {
                @Override public ResourceLocation getTextureLocation(CastleStage3.Elisabeth entity) {
                    return ELISABETH_TEX;
                }
                @Override protected void scale(CastleStage3.Elisabeth entity, PoseStack stack, float partial) {
                    stack.scale(1.02f, 1.02f, 1.02f);
                }
            };
            renderer.addLayer(new EyesLayer<>(renderer) {
                @Override public RenderType renderType() { return RenderType.eyes(ELISABETH_GLOW); }
            });
            return renderer;
        });
    }

    // -----------------------------------------------------------------------
    // 1. 3F GREAT DOOR (9 blocks wide x 11-block pointed Gothic arch)
    //    Pivot base y=24 aligns with world Y=93.0 (floor).
    // -----------------------------------------------------------------------
    static final class CastleGreatDoorModel extends HierarchicalModel<CastleStage3.CastleGreatDoor> {
        private final ModelPart root;
        private final ModelPart leftLeaf;
        private final ModelPart rightLeaf;

        CastleGreatDoorModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            // Static monumental frame anchored inside the Z=61 archway (Row 0: y=0..180)
            base.addOrReplaceChild("frame",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-80, -120, -7, 8, 144, 14)
                            .texOffs(0, 0).addBox(72, -120, -7, 8, 144, 14)
                            .texOffs(44, 0).addBox(-74, -120, -8, 3, 144, 16)
                            .texOffs(44, 0).addBox(71, -120, -8, 3, 144, 16)
                            .texOffs(82, 0).addBox(-76, -126, -8, 22, 6, 16)
                            .texOffs(82, 0).addBox(54, -126, -8, 22, 6, 16)
                            .texOffs(82, 24).addBox(-60, -142, -8, 22, 6, 16)
                            .texOffs(82, 24).addBox(38, -142, -8, 22, 6, 16)
                            // Upper arch bridge beam linking step lintels smoothly into central keystone crown
                            .texOffs(82, 24).addBox(-40, -158, -8, 80, 6, 16)
                            .texOffs(82, 48).addBox(-5, -162, -9, 10, 12, 18)
                            .texOffs(156, 24).addBox(-1, -172, -1, 2, 10, 2)
                            .texOffs(156, 0).addBox(-72, 23, -7, 144, 2, 14),
                    PartPose.offset(0, 0, 0));

            // Left articulated door leaf (hinged at x=-72, spans 0..72 -> meets at center x=0)
            // Uses Row 1 (y=184): slab_outer(16,144,10)@(0,184), slab_mid(16,160,10)@(52,184),
            //                     slab_inner(40,176,10)@(104,184), stile(5,176,12)@(204,184),
            //                     rail_h(72,8,12)@(240,184), hinge(26,6,14)@(240,206),
            //                     knocker_plate(12,14,2)@(240,228), knocker_ring(10,10,2)@(272,228),
            //                     emblem_wing(30,28,2)@(240,250), emblem_moon(16,32,3)@(308,250)
            // Row 2 (y=372): inner_panel(26,54,12)@(0,372), upper_panel(26,56,12)@(80,372),
            //                seam_astragal(4,176,14)@(160,372)
            base.addOrReplaceChild("left_leaf",
                    CubeListBuilder.create()
                            .texOffs(0, 184).addBox(0, -144, -5, 16, 144, 10)
                            .texOffs(52, 184).addBox(16, -160, -5, 16, 160, 10)
                            .texOffs(104, 184).addBox(32, -176, -5, 40, 176, 10)
                            // Protruding gilded vertical stile & horizontal lock-rails (visible from both sides!)
                            .texOffs(204, 184).addBox(67, -176, -6, 5, 176, 12)
                            .texOffs(204, 184).addBox(1, -144, -6, 5, 144, 12)
                            .texOffs(240, 184).addBox(0, -14, -6, 72, 8, 12)
                            .texOffs(240, 184).addBox(0, -86, -6, 72, 8, 12)
                            .texOffs(240, 184).addBox(0, -140, -6, 72, 8, 12)
                            // Recessed ornate crimson damask lower & upper panels (upper trimmed to stay crisp above emblem)
                            .texOffs(0, 372).addBox(14, -74, -6, 26, 54, 12)
                            .texOffs(80, 372).addBox(24, -134, -6, 26, 24, 12)
                            // Heavy forged iron strap hinges with gold rivets
                            .texOffs(240, 206).addBox(0, -24, -7, 26, 6, 14)
                            .texOffs(240, 206).addBox(0, -78, -7, 26, 6, 14)
                            .texOffs(240, 206).addBox(0, -126, -7, 26, 6, 14)
                            // Twin sculpted 3D gilded ring knocker (front & back)
                            .texOffs(240, 228).addBox(46, -56, -7, 12, 14, 2)
                            .texOffs(272, 228).addBox(47, -48, -9, 10, 10, 2)
                            .texOffs(240, 228).addBox(46, -56, 5, 12, 14, 2)
                            .texOffs(272, 228).addBox(47, -48, 7, 10, 10, 2)
                            // Split central Blood-Moon & Bat-Wing crest (meets right_leaf seamlessly at seam x=72!)
                            .texOffs(240, 250).addBox(26, -110, -7, 30, 28, 2)
                            .texOffs(308, 250).addBox(56, -112, -8, 16, 32, 3)
                            .texOffs(240, 250).addBox(26, -110, 5, 30, 28, 2)
                            .texOffs(308, 250).addBox(56, -112, 5, 16, 32, 3)
                            // Central gilded seam astragal bar
                            .texOffs(460, 184).addBox(69, -176, -7, 3, 176, 14),
                    PartPose.offset(-72, 24, 0));

            // Right articulated door leaf (hinged at x=+72, spans -72..0 -> meets at center x=0)
            // Separate crest UVs (right_emblem_wing@(350,250), right_emblem_moon@(418,250)) so the
            // split Blood-Moon and Bat-Wings mirror crisply across the vertical seam!
            base.addOrReplaceChild("right_leaf",
                    CubeListBuilder.create()
                            .texOffs(0, 184).addBox(-16, -144, -5, 16, 144, 10)
                            .texOffs(52, 184).addBox(-32, -160, -5, 16, 160, 10)
                            .texOffs(104, 184).addBox(-72, -176, -5, 40, 176, 10)
                            .texOffs(204, 184).addBox(-72, -176, -6, 5, 176, 12)
                            .texOffs(204, 184).addBox(-6, -144, -6, 5, 144, 12)
                            .texOffs(240, 184).addBox(-72, -14, -6, 72, 8, 12)
                            .texOffs(240, 184).addBox(-72, -86, -6, 72, 8, 12)
                            .texOffs(240, 184).addBox(-72, -140, -6, 72, 8, 12)
                            .texOffs(0, 372).addBox(-40, -74, -6, 26, 54, 12)
                            .texOffs(80, 372).addBox(-50, -134, -6, 26, 24, 12)
                            .texOffs(240, 206).addBox(-26, -24, -7, 26, 6, 14)
                            .texOffs(240, 206).addBox(-26, -78, -7, 26, 6, 14)
                            .texOffs(240, 206).addBox(-26, -126, -7, 26, 6, 14)
                            .texOffs(240, 228).addBox(-58, -56, -7, 12, 14, 2)
                            .texOffs(272, 228).addBox(-57, -48, -9, 10, 10, 2)
                            .texOffs(240, 228).addBox(-58, -56, 5, 12, 14, 2)
                            .texOffs(272, 228).addBox(-57, -48, 7, 10, 10, 2)
                            .texOffs(350, 250).addBox(-56, -110, -7, 30, 28, 2)
                            .texOffs(418, 250).addBox(-72, -112, -8, 16, 32, 3)
                            .texOffs(350, 250).addBox(-56, -110, 5, 30, 28, 2)
                            .texOffs(418, 250).addBox(-72, -112, 5, 16, 32, 3)
                            .texOffs(460, 184).addBox(-72, -176, -7, 3, 176, 14),
                    PartPose.offset(72, 24, 0));

            root = LayerDefinition.create(mesh, 512, 512).bakeRoot();
            leftLeaf = root.getChild("left_leaf");
            rightLeaf = root.getChild("right_leaf");
        }

        void setOpenDegrees(float deg) {
            float rad = deg * Mth.DEG_TO_RAD;
            leftLeaf.yRot = -rad;
            rightLeaf.yRot = rad;
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(CastleStage3.CastleGreatDoor entity, float s, float a, float age, float yaw, float pitch) {
            setOpenDegrees(entity.openAngleDeg(0f));
        }
    }

    static final class CastleGreatDoorRenderer extends EntityRenderer<CastleStage3.CastleGreatDoor> {
        private final CastleGreatDoorModel model = new CastleGreatDoorModel();

        CastleGreatDoorRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0f;
        }

        @Override public void render(CastleStage3.CastleGreatDoor entity, float yaw, float partialTick,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float shake = entity.rumbleShake(partialTick);
            float deg = entity.openAngleDeg(partialTick);
            float glow = entity.sealGlow(partialTick);

            stack.pushPose();
            stack.translate(shake, 0.0, shake * 0.5);
            stack.scale(-1.0f, -1.0f, 1.0f);
            stack.translate(0.0, -1.5, 0.0);

            model.setOpenDegrees(deg);
            VertexConsumer baseVc = buffers.getBuffer(RenderType.entityCutoutNoCull(DOOR_TEX));
            model.renderToBuffer(stack, baseVc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);

            float g = Mth.clamp(glow * 0.55f, 0.45f, 1.0f);
            float gb = Mth.clamp(glow * 0.25f, 0.15f, 0.85f);
            VertexConsumer glowVc = buffers.getBuffer(RenderType.eyes(DOOR_GLOW));
            model.renderToBuffer(stack, glowVc, 0x00F000F0, OverlayTexture.NO_OVERLAY,
                    Mth.clamp(glow, 0.55f, 1.0f), gb, g * 0.35f + gb * 0.55f, 1f);

            stack.popPose();
            super.render(entity, yaw, partialTick, stack, buffers, packedLight);
        }

        @Override public ResourceLocation getTextureLocation(CastleStage3.CastleGreatDoor entity) {
            return DOOR_TEX;
        }
    }

    // -----------------------------------------------------------------------
    // 2. QUEEN ELISABETH (512x512 UV)
    //    Standard Minecraft Slim-Player (Alex) proportions (scale 1.02f):
    //    - NO tiara; fixed crimson rose hair ornament on upper-right temple.
    //    - Sleek, natural straight silver-white long hair & feathered bangs.
    //    - Floor-length crimson Gothic velvet dress (laced black corset panel,
    //      ruby brooch, low standing collar, puffed sleeves, black-crimson gloves,
    //      gold brocade 3-tier skirt, back waist bow & ribbons).
    //    - Compact anatomical Gothic bat wings swept cleanly backward behind
    //      the shoulders with radiating finger bones & deep scalloped cutouts.
    // -----------------------------------------------------------------------
    static final class ElisabethModel extends HierarchicalModel<CastleStage3.Elisabeth> {
        private final ModelPart root, body, head;
        private final ModelPart hairBackUpper, hairBackLower;
        private final ModelPart wingLeftInner, wingRightInner;
        private final ModelPart wingLeftOuter, wingRightOuter;
        private final ModelPart ribbonLeft, ribbonRight;
        private final ModelPart rightArm, leftArm, rightForearm, leftForearm;
        private final ModelPart rightLeg, leftLeg;

        ElisabethModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            // Row 0 (y=0): Slim-player legs under floor-length dress
            //              leg_upper(4,10,4)@(0,0), boot_foot(4,2,5)@(20,0)
            for (int s : new int[]{-1, 1}) {
                base.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg",
                        CubeListBuilder.create()
                                .texOffs(0, 0).addBox(-2.0f, 0.0f, -2.0f, 4, 10, 4)
                                .texOffs(20, 0).addBox(-2.0f, 10.0f, -2.5f, 4, 2, 5),
                        PartPose.offset(s * 2.0f, 12.0f, 0.0f));
            }

            // Row 1 (y=20): Standard MC torso (8x12x4) — crimson Gothic bodice + laced black corset
            //               torso(8,12,4)@(0,20), bodice_front(6,4,1)@(28,20), brooch(2,2,1)@(46,20),
            //               collar_back(8,3,1)@(56,20), bow_knot(4,3,2)@(78,20), bow_ribbon(2,7,1)@(94,20)
            // Row 2 (y=44): 3-tier floor-length crimson velvet gown skirt
            //               skirt_upper(9,4,5)@(0,44), skirt_mid(10,5,6)@(34,44), skirt_lower(11,5,7)@(72,44)
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 20).addBox(-4.0f, 0.0f, -2.0f, 8, 12, 4)
                            .texOffs(28, 20).addBox(-3.0f, 2.0f, -2.35f, 6, 4, 1)
                            .texOffs(46, 20).addBox(-1.0f, 0.6f, -2.45f, 2, 2, 1)
                            // 3-tier crimson velvet skirt (compact depth so wings never clip!)
                            .texOffs(0, 44).addBox(-4.5f, 10.5f, -2.5f, 9, 4, 5)
                            .texOffs(34, 44).addBox(-5.0f, 14.2f, -3.0f, 10, 5, 6)
                            .texOffs(72, 44).addBox(-5.5f, 18.4f, -3.5f, 11, 5, 7)
                            // Small aristocratic crimson back waist bow
                            .texOffs(78, 20).addBox(-2.0f, 10.8f, 2.1f, 4, 3, 2),
                    PartPose.offset(0.0f, 0.0f, 0.0f));

            // Delicate low royal standing lace collar (clears head bottom, hair & wings with zero Z-fighting!)
            bodyDef.addOrReplaceChild("collar_back",
                    CubeListBuilder.create().texOffs(56, 20).addBox(-3.5f, -1.6f, -0.5f, 7, 3, 1),
                    PartPose.offsetAndRotation(0.0f, 1.6f, 2.2f, -0.22f, 0.0f, 0.0f));

            // Trailing back bow ribbons tucked cleanly against the lower skirt
            bodyDef.addOrReplaceChild("ribbon_right",
                    CubeListBuilder.create().texOffs(94, 20).addBox(-1.0f, 0.0f, -0.5f, 2, 7, 1),
                    PartPose.offsetAndRotation(-1.4f, 12.6f, 3.05f, 0.14f, 0.0f, 0.16f));
            bodyDef.addOrReplaceChild("ribbon_left",
                    CubeListBuilder.create().texOffs(94, 20).addBox(-1.0f, 0.0f, -0.5f, 2, 7, 1),
                    PartPose.offsetAndRotation(1.4f, 12.6f, 3.05f, 0.14f, 0.0f, -0.16f));

            // Row 3 (y=64): Slim MC Alex Arms (3x12x4) — puffed crimson shoulders + black-crimson gloves
            //               puff_cap(4,3,5)@(0,64), u_arm(3,6,4)@(24,64), forearm(3,6,4)@(44,64), cuff(4,1,5)@(64,64)
            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var arm = bodyDef.addOrReplaceChild(side + "_arm",
                        CubeListBuilder.create()
                                .texOffs(0, 64).addBox(-2.0f, -1.2f, -2.5f, 4, 3, 5)
                                .texOffs(24, 64).addBox(-1.5f, -1.0f, -2.0f, 3, 6, 4),
                        PartPose.offset(s * 5.5f, 1.5f, 0.0f));
                arm.addOrReplaceChild(side + "_forearm",
                        CubeListBuilder.create()
                                .texOffs(44, 64).addBox(-1.5f, 0.0f, -2.0f, 3, 6, 4)
                                .texOffs(64, 64).addBox(-2.0f, 0.0f, -2.5f, 4, 1, 5),
                        PartPose.offset(0.0f, 5.0f, 0.0f));
            }

            // Row 4 (y=84): Standard MC Head (8x8x8) — NO tiara, straight hair, fixed crimson rose!
            //               head(8,8,8)@(0,84), hair_crown(9,2,9)@(36,84), bangs(8,3,1)@(76,84),
            //               side_lock(1,10,2)@(98,84), rose_outer(3,3,2)@(110,84),
            //               rose_inner(2,2,1)@(124,84), rose_leaf(2,1,1)@(134,84)
            var headDef = bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 84).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8)
                            .texOffs(36, 84).addBox(-4.5f, -8.7f, -4.5f, 9, 2, 9)
                            .texOffs(76, 84).addBox(-4.0f, -7.8f, -4.45f, 8, 3, 1)
                            .texOffs(98, 84).addBox(-4.45f, -7.4f, -3.1f, 1, 10, 2)
                            .texOffs(98, 84).addBox(3.45f, -7.4f, -3.1f, 1, 10, 2)
                            .texOffs(110, 84).addBox(-4.9f, -8.8f, -3.6f, 3, 3, 2)
                            .texOffs(124, 84).addBox(-4.7f, -8.3f, -4.1f, 2, 2, 1)
                            .texOffs(134, 84).addBox(-4.5f, -5.8f, -3.4f, 2, 1, 1),
                    PartPose.offset(0.0f, 0.0f, 0.0f));

            // Row 5 (y=108): Straight, natural silver-white cascading long back hair
            //                hair_back_up(9,11,1)@(0,108), hair_back_lo(9,9,1)@(26,108)
            var hUp = headDef.addOrReplaceChild("hair_back_upper",
                    CubeListBuilder.create().texOffs(0, 108).addBox(-4.5f, 0.0f, -0.5f, 9, 11, 1),
                    PartPose.offsetAndRotation(0.0f, -7.6f, 3.85f, 0.06f, 0.0f, 0.0f));
            hUp.addOrReplaceChild("hair_back_lower",
                    CubeListBuilder.create().texOffs(26, 108).addBox(-4.5f, 0.0f, -0.5f, 9, 9, 1),
                    PartPose.offsetAndRotation(0.0f, 10.6f, 0.0f, 0.04f, 0.0f, 0.0f));

            // Row 6 (y=132 & 144): Compact anatomical Gothic bat wings swept cleanly backward
            //                      wing_bone_in(9,1,1)@(0,132), thumb_claw(1,3,1)@(24,132),
            //                      wing_bone_out(13,1,1)@(32,132),
            //                      wing_mem_in_l(9,11,1)@(0,144), wing_mem_in_r(9,11,1)@(26,144),
            //                      wing_mem_out_l(14,14,1)@(52,144), wing_mem_out_r(14,14,1)@(88,144)
            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var wIn = bodyDef.addOrReplaceChild("wing_" + side + "_inner",
                        CubeListBuilder.create()
                                .texOffs(0, 132).addBox(s < 0 ? -9.0f : 0.0f, -0.5f, -0.5f, 9, 1, 1)
                                .texOffs(24, 132).addBox(s < 0 ? -9.0f : 8.0f, -2.8f, -0.5f, 1, 3, 1)
                                .texOffs(s < 0 ? 26 : 0, 144).addBox(s < 0 ? -9.0f : 0.0f, 0.2f, -0.5f, 9, 11, 1),
                        PartPose.offsetAndRotation(s * 1.8f, 2.8f, 3.3f, 0.06f, -s * 0.42f, -s * 0.48f));
                wIn.addOrReplaceChild("wing_" + side + "_outer",
                        CubeListBuilder.create()
                                .texOffs(32, 132).addBox(s < 0 ? -13.0f : 0.0f, -0.5f, -0.5f, 13, 1, 1)
                                .texOffs(s < 0 ? 88 : 52, 144).addBox(s < 0 ? -14.0f : 0.0f, 0.2f, -0.5f, 14, 14, 1),
                        PartPose.offsetAndRotation(s * 8.6f, 0.0f, 0.0f, 0.0f, -s * 0.16f, s * 0.72f));
            }

            root = LayerDefinition.create(mesh, 512, 512).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            hairBackUpper = head.getChild("hair_back_upper");
            hairBackLower = hairBackUpper.getChild("hair_back_lower");
            ribbonLeft = body.getChild("ribbon_left");
            ribbonRight = body.getChild("ribbon_right");
            wingLeftInner = body.getChild("wing_left_inner");
            wingRightInner = body.getChild("wing_right_inner");
            wingLeftOuter = wingLeftInner.getChild("wing_left_outer");
            wingRightOuter = wingRightInner.getChild("wing_right_outer");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightForearm = rightArm.getChild("right_forearm");
            leftForearm = leftArm.getChild("left_forearm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(CastleStage3.Elisabeth entity, float s, float a, float age, float yaw, float pitch) {
            float w = Mth.cos(s * 0.65f) * a;
            float breath = Mth.sin(age * 0.06f);
            float flap = Mth.sin(age * 0.085f);

            body.y = breath * 0.25f;
            body.xRot = a * 0.04f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD - breath * 0.02f;

            // Gentle natural straight hair sway
            hairBackUpper.xRot = 0.06f + a * 0.18f + breath * 0.025f;
            hairBackLower.xRot = 0.04f + Mth.sin(age * 0.07f - 0.5f) * 0.035f;

            // Delicate trailing bow ribbons
            ribbonLeft.xRot = 0.14f + a * 0.22f + breath * 0.03f;
            ribbonRight.xRot = 0.14f + a * 0.22f - breath * 0.03f;

            // Compact Gothic bat wings breathing slowly behind the dress (zero overlap!)
            wingLeftInner.yRot = -0.42f + flap * 0.12f;
            wingRightInner.yRot = 0.42f - flap * 0.12f;
            wingLeftInner.zRot = -0.48f - flap * 0.05f;
            wingRightInner.zRot = 0.48f + flap * 0.05f;
            wingLeftOuter.yRot = -0.16f + Mth.sin(age * 0.085f - 0.6f) * 0.14f;
            wingRightOuter.yRot = 0.16f - Mth.sin(age * 0.085f - 0.6f) * 0.14f;

            // Graceful aristocratic stance
            rightArm.xRot = -0.08f - w * 0.28f;
            rightArm.zRot = 0.10f + breath * 0.025f;
            rightForearm.xRot = -0.22f;
            leftArm.xRot = -0.08f + w * 0.28f;
            leftArm.zRot = -0.10f - breath * 0.025f;
            leftForearm.xRot = -0.22f;

            rightLeg.xRot = w * 0.42f;
            leftLeg.xRot = -w * 0.42f;
        }
    }
}
