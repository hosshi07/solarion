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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Bespoke 3D models & renderers for Elisabeth's Castle Stage 3 (Part 1):
 * - CastleGreatDoor (512x512 UV): colossal 9x11 pointed Gothic twin-leaf cathedral door
 *   with glowing split Blood-Moon & Bat-Wing emblem and smooth inward swinging animation.
 * - Queen Elisabeth (512x512 UV): faithfully modeled from reference artwork with
 *   voluminous wavy silver-white hair, fixed crimson rose ornament, black Gothic tiara
 *   with glowing red gem, high flared crimson-gold collar, sweeping cloak, long black gloves,
 *   garter stockings & heeled boots, and large articulated obsidian-crimson bat wings.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
final class CastleStage3Client {
    private static final ResourceLocation DOOR_TEX = HereticForest.id("textures/entity/castle_great_door.png");
    private static final ResourceLocation DOOR_GLOW = HereticForest.id("textures/entity/castle_great_door_glow.png");
    private static final ResourceLocation ELISABETH_TEX = HereticForest.id("textures/entity/elisabeth.png");
    private static final ResourceLocation ELISABETH_GLOW = HereticForest.id("textures/entity/elisabeth_glow.png");
    private static final ResourceLocation MIST_TEX = HereticForest.id("textures/entity/vfx_glow.png");

    private static float shakeTrauma;
    private static float shakeAge;

    static void triggerCameraShake(Vec3 impactPos, float intensity) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        double dist = mc.player.position().distanceTo(impactPos);
        if (dist > 52.0) return;
        float falloff = (float) Math.pow(Math.max(0.0, 1.0 - dist / 52.0), 1.5);
        shakeTrauma = Math.min(3.5f, Math.max(shakeTrauma, intensity * falloff));
    }

    @SubscribeEvent public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        shakeAge += 1.0f;
        if (shakeTrauma > 0.0f) {
            shakeTrauma = Math.max(0.0f, shakeTrauma - 0.14f);
        }
    }

    @SubscribeEvent public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeTrauma <= 0.01f) return;
        float t = shakeAge + (float) event.getPartialTick();
        float amt = shakeTrauma * (shakeTrauma * 0.45f + 0.55f);
        event.setPitch(event.getPitch() + Mth.sin(t * 2.9f) * 1.35f * amt);
        event.setYaw(event.getYaw() + Mth.cos(t * 3.4f) * 1.15f * amt);
        event.setRoll(event.getRoll() + Mth.sin(t * 4.1f + 0.8f) * 0.85f * amt);
    }

    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CastleMobs.GREAT_DOOR.get(), CastleGreatDoorRenderer::new);
        event.registerEntityRenderer(CastleMobs.ELISABETH.get(), ctx ->
                new ElisabethGeoRenderer<CastleStage3.Elisabeth>(ctx, legacyElisabeth(ctx)));
        event.registerEntityRenderer(CastleMobs.ELISABETH_ALLY.get(), ctx ->
                new ElisabethGeoRenderer<CastleStage3.ElisabethAlly>(ctx, legacyElisabeth(ctx)));
    }

    private static <T extends net.minecraft.world.entity.Mob & CastleStage3.ElisabethVisualMob> MobRenderer<T, ElisabethModel<T>> legacyElisabeth(
            net.minecraft.client.renderer.entity.EntityRendererProvider.Context ctx) {
        var model = new ElisabethModel<T>();
        var renderer = new MobRenderer<T, ElisabethModel<T>>(ctx, model, 0.85f) {
            @Override public ResourceLocation getTextureLocation(T entity) {
                return ELISABETH_TEX;
            }
            @Override public void render(T entity, float yaw, float partial,
                                         PoseStack stack, MultiBufferSource buffers, int light) {
                if (entity.isInMistForm()) {
                    this.shadowRadius = 0f;
                    renderMistBody(stack, buffers, entity.tickCount + partial);
                    return;
                }
                this.shadowRadius = 0.85f;
                super.render(entity, yaw, partial, stack, buffers, light);
            }
            @Override protected void scale(T entity, PoseStack stack, float partial) {
                stack.scale(0.98f, 0.98f, 0.98f);
            }
        };
        renderer.addLayer(new EyesLayer<>(renderer) {
            @Override public RenderType renderType() { return RenderType.eyes(ELISABETH_GLOW); }
        });
        return renderer;
    }

    /** Volumetric swirling crimson mist cloud enveloping Elisabeth's moving body (NO floor glow ring). */
    private static void renderElisabethMistBody(PoseStack stack, MultiBufferSource buffers,
                                                CastleStage3.Elisabeth entity, float partial) {
        renderMistBody(stack, buffers, entity.tickCount + partial);
    }

    static void renderMistBody(PoseStack stack, MultiBufferSource buffers, float age) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(MIST_TEX));
        stack.pushPose();
        stack.translate(0.0, 1.38, 0.0);

        // 1) Multi-layer dark-crimson billowing ovoid body shells (2.75m tall silhouette)
        drawMistOvoid(vc, stack.last(), 0.72f, 1.36f, 12, 8, 138, 8, 24, 152, age * 0.14f);
        drawMistOvoid(vc, stack.last(), 0.50f, 1.08f, 10, 7, 226, 22, 48, 185, -age * 0.22f);
        drawMistOvoid(vc, stack.last(), 0.26f, 0.62f, 8, 5, 255, 118, 136, 175, age * 0.31f);

        // 2) 6 counter-spiraling 3D mist ribbons wrapping around her traveling silhouette
        for (int i = 0; i < 6; i++) {
            float baseAng = i * Mth.TWO_PI / 6f + age * (i % 2 == 0 ? 0.24f : -0.20f);
            float dir = i % 2 == 0 ? 1f : -1f;
            int steps = 10;
            for (int s = 0; s < steps; s++) {
                float u0 = s / (float) steps;
                float u1 = (s + 1) / (float) steps;
                float y0 = Mth.lerp(u0, -1.25f, 1.25f);
                float y1 = Mth.lerp(u1, -1.25f, 1.25f);
                float r0 = (0.48f + 0.34f * Mth.sin(u0 * Mth.PI)) + 0.08f * Mth.sin(age * 0.3f + i);
                float r1 = (0.48f + 0.34f * Mth.sin(u1 * Mth.PI)) + 0.08f * Mth.sin(age * 0.3f + i);
                float a0 = baseAng + u0 * 3.8f * dir;
                float a1 = baseAng + u1 * 3.8f * dir;
                int a = (int) (185 * Mth.sin(u0 * Mth.PI));
                HereticVfxClient.quad(vc, stack.last(),
                        Mth.cos(a0) * r0, y0 - 0.16f, Mth.sin(a0) * r0,
                        Mth.cos(a1) * r1, y1 - 0.16f, Mth.sin(a1) * r1,
                        Mth.cos(a1) * r1, y1 + 0.16f, Mth.sin(a1) * r1,
                        Mth.cos(a0) * r0, y0 + 0.16f, Mth.sin(a0) * r0,
                        i % 2 == 0 ? 220 : 122, i % 2 == 0 ? 26 : 8, i % 2 == 0 ? 52 : 22, a);
            }
        }

        // 3) 8 orbiting turbulent dark-crimson mist puffs
        for (int i = 0; i < 8; i++) {
            double ang = age * (0.18 + (i % 3) * 0.05) + i * (Math.PI * 2 / 8);
            double rad = 0.52 + 0.24 * Math.sin(age * 0.24 + i * 1.1);
            float py = -1.05f + (i / 7.0f) * 2.15f + 0.16f * Mth.sin(age * 0.28f + i);
            stack.pushPose();
            stack.translate(Math.cos(ang) * rad, py, Math.sin(ang) * rad);
            drawMistOvoid(vc, stack.last(), 0.28f, 0.34f, 6, 4,
                    i % 2 == 0 ? 156 : 84, i % 2 == 0 ? 12 : 4, i % 2 == 0 ? 32 : 16, 130, 0f);
            stack.popPose();
        }
        stack.popPose();
    }

    private static void drawMistOvoid(VertexConsumer vc, PoseStack.Pose pose, float rx, float ry,
                                      int slices, int stacks, int r, int g, int b, int a, float twist) {
        for (int j = 0; j < stacks; j++) {
            float p0 = (float) (-Math.PI * 0.5 + Math.PI * j / stacks);
            float p1 = (float) (-Math.PI * 0.5 + Math.PI * (j + 1) / stacks);
            float y0 = Mth.sin(p0) * ry, c0 = Mth.cos(p0) * rx;
            float y1 = Mth.sin(p1) * ry, c1 = Mth.cos(p1) * rx;
            for (int i = 0; i < slices; i++) {
                float t0 = (float) (Math.PI * 2 * i / slices) + twist * p0;
                float t1 = (float) (Math.PI * 2 * (i + 1) / slices) + twist * p0;
                float u0 = (float) (Math.PI * 2 * i / slices) + twist * p1;
                float u1 = (float) (Math.PI * 2 * (i + 1) / slices) + twist * p1;
                HereticVfxClient.quad(vc, pose,
                        Mth.cos(t0) * c0, y0, Mth.sin(t0) * c0,
                        Mth.cos(t1) * c0, y0, Mth.sin(t1) * c0,
                        Mth.cos(u1) * c1, y1, Mth.sin(u1) * c1,
                        Mth.cos(u0) * c1, y1, Mth.sin(u0) * c1,
                        r, g, b, a);
            }
        }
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
    // 2. QUEEN ELISABETH (512x512 UV, ~2.71 blocks tall regal Gothic boss)
    //    Inspired by modular layered character craft (no external deps/assets):
    //    - Tall slender proportions (44.2 model units x 0.98 / 16 = 2.707 blocks)
    //    - Multi-strand tapered straight silver-white hair (3 bangs, 2 asymmetric
    //      side locks, 5 staggered back hair strands reaching waist to mid-thigh)
    //    - Asymmetric ornaments: layered 3D crimson rose (right) + dangling gold
    //      chain & glowing ruby drop (left). No tiara.
    //    - Layered crimson-and-black Gothic gown: 3-panel collar, shoulder mantle
    //      & epaulettes, corset bodice, ruby brooch, hip frills, back bustle bow
    //      & ribbons, split front/side/back-train skirt panels, stepped gold lace
    //      hems, 4-stage sleeves (puff -> slim arm -> bell cuff -> long glove).
    //    - Multi-jointed dual-sided bat wings (shoulder -> upper -> forearm ->
    //      3 articulated finger bones, separate scalloped cutout bay membranes:
    //      obsidian exterior, deep velvet crimson interior, black-gold bones).
    //    - Desynchronized secondary motion & clamped head tracking.
    // -----------------------------------------------------------------------
    static final class ElisabethModel<T extends net.minecraft.world.entity.Mob & CastleStage3.ElisabethVisualMob> extends HierarchicalModel<T> {
        private final ModelPart root, body, head;
        private final ModelPart sideHairRight, sideHairRightTip, sideHairLeft, sideHairLeftTip;
        private final ModelPart hairBackCenter, hairBackCenterMid, hairBackCenterTip;
        private final ModelPart hairBackInnerR, hairBackInnerRTip, hairBackInnerL, hairBackInnerLTip;
        private final ModelPart hairBackOuterR, hairBackOuterRTip, hairBackOuterL, hairBackOuterLTip;
        private final ModelPart ornamentChain;
        private final ModelPart skirtFrontR, skirtFrontL, skirtSideR, skirtSideL;
        private final ModelPart skirtBackUpper, skirtTrain;
        private final ModelPart ribbonR, ribbonL;
        private final ModelPart wingUpperR, wingUpperL, wingForearmR, wingForearmL;
        private final ModelPart wingFingerOutR, wingFingerMidR, wingFingerInR;
        private final ModelPart wingFingerOutL, wingFingerMidL, wingFingerInL;
        private final ModelPart rightArm, leftArm, rightForearm, leftForearm;
        private final ModelPart redDevilSpear;
        private final ModelPart rightLeg, leftLeg;

        ElisabethModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            for (int s : new int[]{-1, 1}) {
                base.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg",
                        CubeListBuilder.create()
                                .texOffs(0, 0).addBox(-1.5f, 0.0f, -1.5f, 3, 15, 3)
                                .texOffs(16, 0).addBox(-1.5f, 15.0f, -2.0f, 3, 4, 4)
                                .texOffs(34, 0).addBox(-1.0f, 17.0f, 1.1f, 2, 2, 1),
                        PartPose.offset(s * 1.8f, 5.0f, 0.0f));
            }

            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(44, 0).addBox(-3.0f, -6.5f, -2.0f, 6, 8, 4)
                            .texOffs(68, 0).addBox(-4.0f, -12.2f, -2.0f, 8, 7, 4)
                            .texOffs(96, 0).addBox(-3.0f, -10.8f, -2.45f, 6, 5, 1)
                            .texOffs(114, 0).addBox(-1.5f, -11.4f, -2.75f, 3, 3, 1)
                            .texOffs(126, 0).addBox(-1.5f, -14.8f, -1.5f, 3, 3, 3)
                            .texOffs(142, 0).addBox(-5.5f, -12.6f, -2.5f, 11, 2, 5)
                            .texOffs(178, 0).addBox(-6.0f, -13.2f, -2.5f, 3, 2, 5)
                            .texOffs(178, 0).addBox(3.0f, -13.2f, -2.5f, 3, 2, 5)
                            .texOffs(198, 0).addBox(-3.5f, -1.2f, -2.5f, 7, 2, 5)
                            .texOffs(226, 0).addBox(-1.0f, -1.2f, -2.85f, 2, 2, 1)
                            .texOffs(294, 0).addBox(-2.0f, -1.8f, 2.2f, 4, 3, 2)
                            .texOffs(0, 28).addBox(-3.5f, 0.5f, -2.5f, 7, 16, 5),
                    PartPose.offset(0.0f, 5.0f, 0.0f));

            bodyDef.addOrReplaceChild("hip_frill_right",
                    CubeListBuilder.create().texOffs(236, 0).addBox(-3.0f, 0.0f, -2.5f, 3, 5, 5),
                    PartPose.offsetAndRotation(-3.4f, -0.4f, 0.0f, 0.0f, 0.0f, 0.28f));
            bodyDef.addOrReplaceChild("hip_frill_left",
                    CubeListBuilder.create().texOffs(236, 0).addBox(0.0f, 0.0f, -2.5f, 3, 5, 5),
                    PartPose.offsetAndRotation(3.4f, -0.4f, 0.0f, 0.0f, 0.0f, -0.28f));

            bodyDef.addOrReplaceChild("collar_center",
                    CubeListBuilder.create().texOffs(256, 0).addBox(-4.0f, -5.8f, -0.5f, 8, 6, 1),
                    PartPose.offsetAndRotation(0.0f, -11.6f, 2.2f, -0.26f, 0.0f, 0.0f));
            bodyDef.addOrReplaceChild("collar_right",
                    CubeListBuilder.create().texOffs(278, 0).addBox(-5.0f, -5.0f, -0.5f, 5, 5, 1),
                    PartPose.offsetAndRotation(-3.2f, -11.6f, 1.9f, -0.20f, 0.34f, 0.48f));
            bodyDef.addOrReplaceChild("collar_left",
                    CubeListBuilder.create().texOffs(278, 0).addBox(0.0f, -5.0f, -0.5f, 5, 5, 1),
                    PartPose.offsetAndRotation(3.2f, -11.6f, 1.9f, -0.20f, -0.34f, -0.48f));

            bodyDef.addOrReplaceChild("ribbon_right",
                    CubeListBuilder.create().texOffs(310, 0).addBox(-1.0f, 0.0f, -0.5f, 2, 12, 1),
                    PartPose.offsetAndRotation(-1.5f, -0.2f, 3.25f, 0.24f, 0.0f, 0.18f));
            bodyDef.addOrReplaceChild("ribbon_left",
                    CubeListBuilder.create().texOffs(310, 0).addBox(-1.0f, 0.0f, -0.5f, 2, 12, 1),
                    PartPose.offsetAndRotation(1.5f, -0.2f, 3.25f, 0.24f, 0.0f, -0.18f));

            bodyDef.addOrReplaceChild("skirt_front_right",
                    CubeListBuilder.create()
                            .texOffs(28, 28).addBox(-3.6f, 0.0f, -0.5f, 5, 17, 1)
                            .texOffs(44, 28).addBox(-3.6f, 15.8f, -1.0f, 5, 2, 2),
                    PartPose.offsetAndRotation(-1.6f, -0.2f, -2.35f, -0.11f, -0.06f, 0.07f));
            bodyDef.addOrReplaceChild("skirt_front_left",
                    CubeListBuilder.create()
                            .texOffs(28, 28).addBox(-1.4f, 0.0f, -0.5f, 5, 17, 1)
                            .texOffs(44, 28).addBox(-1.4f, 15.8f, -1.0f, 5, 2, 2),
                    PartPose.offsetAndRotation(1.6f, -0.2f, -2.35f, -0.11f, 0.06f, -0.07f));

            bodyDef.addOrReplaceChild("skirt_side_right",
                    CubeListBuilder.create()
                            .texOffs(62, 28).addBox(-0.5f, 0.0f, -4.0f, 1, 18, 8)
                            .texOffs(84, 28).addBox(-1.2f, 15.4f, -4.5f, 2, 3, 9),
                    PartPose.offsetAndRotation(-3.6f, -0.2f, 0.4f, 0.08f, 0.0f, 0.20f));
            bodyDef.addOrReplaceChild("skirt_side_left",
                    CubeListBuilder.create()
                            .texOffs(62, 28).addBox(-0.5f, 0.0f, -4.0f, 1, 18, 8)
                            .texOffs(84, 28).addBox(-0.8f, 15.4f, -4.5f, 2, 3, 9),
                    PartPose.offsetAndRotation(3.6f, -0.2f, 0.4f, 0.08f, 0.0f, -0.20f));

            var backSkirt = bodyDef.addOrReplaceChild("skirt_back_upper",
                    CubeListBuilder.create().texOffs(110, 28).addBox(-4.5f, 0.0f, -0.5f, 9, 11, 1),
                    PartPose.offsetAndRotation(0.0f, -0.2f, 2.35f, 0.18f, 0.0f, 0.0f));
            backSkirt.addOrReplaceChild("skirt_train",
                    CubeListBuilder.create()
                            .texOffs(134, 28).addBox(-5.5f, 0.0f, -0.5f, 11, 12, 1)
                            .texOffs(162, 28).addBox(-6.0f, 10.6f, -1.0f, 12, 2, 2),
                    PartPose.offsetAndRotation(0.0f, 10.0f, 0.0f, 0.16f, 0.0f, 0.0f));

            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var arm = bodyDef.addOrReplaceChild(side + "_arm",
                        CubeListBuilder.create()
                                .texOffs(0, 60).addBox(-2.0f, -1.6f, -2.0f, 4, 4, 4)
                                .texOffs(20, 60).addBox(-1.5f, 2.2f, -1.5f, 3, 1, 3)
                                .texOffs(36, 60).addBox(-1.5f, 2.0f, -1.5f, 3, 5, 3),
                        PartPose.offset(s * 5.8f, -11.4f, 0.0f));
                var fa = arm.addOrReplaceChild(side + "_forearm",
                        CubeListBuilder.create()
                                .texOffs(52, 60).addBox(-2.0f, -0.2f, -2.0f, 4, 4, 4)
                                .texOffs(72, 60).addBox(-2.5f, 3.0f, -2.5f, 5, 1, 5)
                                .texOffs(96, 60).addBox(-1.5f, 3.2f, -1.5f, 3, 5, 3)
                                .texOffs(112, 60).addBox(-1.5f, 7.6f, -1.5f, 3, 3, 3)
                                .texOffs(128, 60).addBox(s < 0 ? 1.1f : -2.1f, 7.8f, -1.6f, 1, 2, 1),
                        PartPose.offset(0.0f, 6.2f, 0.0f));
                if (s < 0) {
                    fa.addOrReplaceChild("red_devil_spear",
                            CubeListBuilder.create()
                                    .texOffs(0, 200).addBox(-1.0f, 7.8f, -22.0f, 2, 2, 42)
                                    .texOffs(96, 200).addBox(-1.5f, 7.3f, -2.5f, 3, 3, 5)
                                    .texOffs(96, 200).addBox(-1.5f, 7.3f, 18.0f, 3, 3, 4)
                                    .texOffs(120, 200).addBox(-4.5f, 7.8f, -24.0f, 9, 2, 2)
                                    .texOffs(148, 200).addBox(-5.5f, 7.3f, -27.0f, 2, 3, 4)
                                    .texOffs(148, 200).addBox(3.5f, 7.3f, -27.0f, 2, 3, 4)
                                    .texOffs(168, 200).addBox(-1.5f, 6.8f, -25.0f, 3, 4, 3)
                                    .texOffs(188, 200).addBox(-2.0f, 8.3f, -33.0f, 4, 1, 10)
                                    .texOffs(224, 200).addBox(-1.0f, 8.3f, -38.0f, 2, 1, 6),
                            PartPose.offset(0.0f, 0.0f, 0.0f));
                }
            }

            var headDef = bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 84).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8)
                            .texOffs(36, 84).addBox(-4.5f, -9.2f, -4.5f, 9, 2, 9)
                            .texOffs(76, 84).addBox(-3.5f, -10.0f, -3.5f, 7, 1, 7)
                            .texOffs(108, 84).addBox(-1.5f, -8.0f, -4.55f, 3, 3, 1)
                            .texOffs(120, 84).addBox(-4.2f, -8.0f, -4.45f, 3, 3, 1)
                            .texOffs(132, 84).addBox(1.2f, -8.0f, -4.45f, 3, 4, 1)
                            .texOffs(144, 84).addBox(-5.2f, -9.2f, -3.7f, 3, 3, 2)
                            .texOffs(158, 84).addBox(-5.0f, -8.9f, -4.35f, 2, 2, 2)
                            .texOffs(170, 84).addBox(-4.5f, -8.4f, -4.75f, 1, 1, 1)
                            .texOffs(178, 84).addBox(-4.8f, -6.2f, -3.4f, 2, 1, 2)
                            .texOffs(190, 84).addBox(-5.5f, -7.8f, -2.1f, 1, 2, 1),
                    PartPose.offset(0.0f, -15.2f, 0.0f));

            headDef.addOrReplaceChild("ornament_chain",
                    CubeListBuilder.create()
                            .texOffs(198, 84).addBox(-1.0f, 0.0f, -0.5f, 2, 2, 1)
                            .texOffs(208, 84).addBox(-0.5f, 1.8f, -0.5f, 1, 5, 1)
                            .texOffs(216, 84).addBox(-1.0f, 6.2f, -0.5f, 2, 2, 1),
                    PartPose.offsetAndRotation(4.5f, -6.2f, -3.5f, -0.02f, 0.0f, -0.10f));

            var sr1 = headDef.addOrReplaceChild("side_hair_right",
                    CubeListBuilder.create().texOffs(0, 108).addBox(-1.0f, 0.0f, -1.0f, 2, 7, 2),
                    PartPose.offsetAndRotation(-4.2f, -7.2f, -2.4f, -0.04f, 0.08f, 0.08f));
            sr1.addOrReplaceChild("side_hair_right_tip",
                    CubeListBuilder.create().texOffs(12, 108).addBox(-0.5f, 0.0f, -1.0f, 1, 6, 2),
                    PartPose.offsetAndRotation(-0.1f, 6.4f, 0.0f, 0.06f, 0.0f, -0.04f));

            var sl1 = headDef.addOrReplaceChild("side_hair_left",
                    CubeListBuilder.create().texOffs(22, 108).addBox(-1.0f, 0.0f, -1.0f, 2, 9, 2),
                    PartPose.offsetAndRotation(4.2f, -7.2f, -2.3f, -0.04f, -0.08f, -0.08f));
            sl1.addOrReplaceChild("side_hair_left_tip",
                    CubeListBuilder.create().texOffs(34, 108).addBox(-0.5f, 0.0f, -1.0f, 1, 8, 2),
                    PartPose.offsetAndRotation(0.1f, 8.4f, 0.0f, 0.06f, 0.0f, 0.04f));

            var hc1 = headDef.addOrReplaceChild("hair_back_center",
                    CubeListBuilder.create().texOffs(44, 108).addBox(-2.0f, 0.0f, -1.0f, 4, 10, 2),
                    PartPose.offsetAndRotation(0.0f, -8.0f, 3.6f, 0.14f, 0.0f, 0.0f));
            var hc2 = hc1.addOrReplaceChild("hair_back_center_mid",
                    CubeListBuilder.create().texOffs(60, 108).addBox(-1.5f, 0.0f, -1.0f, 3, 10, 2),
                    PartPose.offsetAndRotation(0.0f, 9.2f, 0.1f, 0.08f, 0.0f, 0.0f));
            hc2.addOrReplaceChild("hair_back_center_tip",
                    CubeListBuilder.create().texOffs(74, 108).addBox(-1.0f, 0.0f, -0.5f, 2, 9, 1),
                    PartPose.offsetAndRotation(0.0f, 9.2f, 0.0f, 0.08f, 0.0f, 0.0f));

            var hir = headDef.addOrReplaceChild("hair_back_inner_r",
                    CubeListBuilder.create().texOffs(84, 108).addBox(-1.5f, 0.0f, -1.0f, 3, 11, 2),
                    PartPose.offsetAndRotation(-2.9f, -7.8f, 3.3f, 0.12f, 0.10f, 0.08f));
            hir.addOrReplaceChild("hair_back_inner_r_tip",
                    CubeListBuilder.create().texOffs(98, 108).addBox(-1.0f, 0.0f, -0.5f, 2, 11, 1),
                    PartPose.offsetAndRotation(0.0f, 10.2f, 0.0f, 0.08f, 0.0f, 0.04f));

            var hil = headDef.addOrReplaceChild("hair_back_inner_l",
                    CubeListBuilder.create().texOffs(84, 108).addBox(-1.5f, 0.0f, -1.0f, 3, 11, 2),
                    PartPose.offsetAndRotation(2.9f, -7.8f, 3.3f, 0.12f, -0.10f, -0.08f));
            hil.addOrReplaceChild("hair_back_inner_l_tip",
                    CubeListBuilder.create().texOffs(98, 108).addBox(-1.0f, 0.0f, -0.5f, 2, 11, 1),
                    PartPose.offsetAndRotation(0.0f, 10.2f, 0.0f, 0.08f, 0.0f, -0.04f));

            var hor = headDef.addOrReplaceChild("hair_back_outer_r",
                    CubeListBuilder.create().texOffs(108, 108).addBox(-1.5f, 0.0f, -1.0f, 3, 10, 2),
                    PartPose.offsetAndRotation(-4.6f, -7.6f, 2.2f, 0.10f, 0.22f, 0.16f));
            hor.addOrReplaceChild("hair_back_outer_r_tip",
                    CubeListBuilder.create().texOffs(122, 108).addBox(-1.0f, 0.0f, -0.5f, 2, 9, 1),
                    PartPose.offsetAndRotation(0.0f, 9.2f, 0.0f, 0.08f, 0.0f, 0.06f));

            var hol = headDef.addOrReplaceChild("hair_back_outer_l",
                    CubeListBuilder.create().texOffs(108, 108).addBox(-1.5f, 0.0f, -1.0f, 3, 10, 2),
                    PartPose.offsetAndRotation(4.6f, -7.6f, 2.2f, 0.10f, -0.22f, -0.16f));
            hol.addOrReplaceChild("hair_back_outer_l_tip",
                    CubeListBuilder.create().texOffs(122, 108).addBox(-1.0f, 0.0f, -0.5f, 2, 9, 1),
                    PartPose.offsetAndRotation(0.0f, 9.2f, 0.0f, 0.08f, 0.0f, -0.06f));

            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var wUp = bodyDef.addOrReplaceChild("wing_upper_" + side,
                        CubeListBuilder.create()
                                .texOffs(0, 136).addBox(s < 0 ? -2.0f : -1.0f, -1.5f, -1.0f, 3, 3, 2)
                                .texOffs(14, 136).addBox(s < 0 ? -10.0f : 0.0f, -1.0f, -1.0f, 10, 2, 2)
                                .texOffs(s < 0 ? 26 : 0, 152).addBox(s < 0 ? -10.0f : 0.0f, 0.4f, -0.5f, 10, 14, 1),
                        PartPose.offsetAndRotation(s * 1.6f, -10.4f, 2.5f, 0.08f, -s * 0.42f, -s * 0.48f));
                var wFa = wUp.addOrReplaceChild("wing_forearm_" + side,
                        CubeListBuilder.create()
                                .texOffs(42, 136).addBox(s < 0 ? -12.0f : 0.0f, -1.0f, -1.0f, 12, 2, 2)
                                .texOffs(74, 136).addBox(s < 0 ? -12.2f : 10.2f, -4.0f, -0.5f, 2, 4, 1)
                                .texOffs(s < 0 ? 82 : 52, 152).addBox(s < 0 ? -12.0f : 0.0f, 0.4f, -0.5f, 12, 15, 1),
                        PartPose.offsetAndRotation(s * 9.5f, 0.0f, 0.0f, 0.0f, -s * 0.16f, s * 0.56f));
                wFa.addOrReplaceChild("wing_finger_out_" + side,
                        CubeListBuilder.create()
                                .texOffs(84, 136).addBox(s < 0 ? -14.0f : 0.0f, -0.5f, -0.5f, 14, 1, 1)
                                .texOffs(s < 0 ? 146 : 112, 152).addBox(s < 0 ? -14.0f : 0.0f, 0.2f, -0.5f, 14, 14, 1),
                        PartPose.offsetAndRotation(s * 11.4f, 0.0f, 0.0f, 0.0f, -s * 0.10f, s * 0.22f));
                wFa.addOrReplaceChild("wing_finger_mid_" + side,
                        CubeListBuilder.create()
                                .texOffs(118, 136).addBox(s < 0 ? -13.0f : 0.0f, -0.5f, -0.5f, 13, 1, 1)
                                .texOffs(s < 0 ? 210 : 180, 152).addBox(s < 0 ? -12.0f : 0.0f, 0.2f, -0.5f, 12, 13, 1),
                        PartPose.offsetAndRotation(s * 11.4f, 0.2f, 0.0f, 0.0f, -s * 0.06f, s * 0.72f));
                wFa.addOrReplaceChild("wing_finger_in_" + side,
                        CubeListBuilder.create()
                                .texOffs(150, 136).addBox(s < 0 ? -11.0f : 0.0f, -0.5f, -0.5f, 11, 1, 1),
                        PartPose.offsetAndRotation(s * 11.4f, 0.4f, 0.0f, 0.0f, -s * 0.04f, s * 1.18f));
            }

            root = LayerDefinition.create(mesh, 512, 512).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            sideHairRight = head.getChild("side_hair_right");
            sideHairRightTip = sideHairRight.getChild("side_hair_right_tip");
            sideHairLeft = head.getChild("side_hair_left");
            sideHairLeftTip = sideHairLeft.getChild("side_hair_left_tip");
            hairBackCenter = head.getChild("hair_back_center");
            hairBackCenterMid = hairBackCenter.getChild("hair_back_center_mid");
            hairBackCenterTip = hairBackCenterMid.getChild("hair_back_center_tip");
            hairBackInnerR = head.getChild("hair_back_inner_r");
            hairBackInnerRTip = hairBackInnerR.getChild("hair_back_inner_r_tip");
            hairBackInnerL = head.getChild("hair_back_inner_l");
            hairBackInnerLTip = hairBackInnerL.getChild("hair_back_inner_l_tip");
            hairBackOuterR = head.getChild("hair_back_outer_r");
            hairBackOuterRTip = hairBackOuterR.getChild("hair_back_outer_r_tip");
            hairBackOuterL = head.getChild("hair_back_outer_l");
            hairBackOuterLTip = hairBackOuterL.getChild("hair_back_outer_l_tip");
            ornamentChain = head.getChild("ornament_chain");
            skirtFrontR = body.getChild("skirt_front_right");
            skirtFrontL = body.getChild("skirt_front_left");
            skirtSideR = body.getChild("skirt_side_right");
            skirtSideL = body.getChild("skirt_side_left");
            skirtBackUpper = body.getChild("skirt_back_upper");
            skirtTrain = skirtBackUpper.getChild("skirt_train");
            ribbonR = body.getChild("ribbon_right");
            ribbonL = body.getChild("ribbon_left");
            wingUpperR = body.getChild("wing_upper_right");
            wingUpperL = body.getChild("wing_upper_left");
            wingForearmR = wingUpperR.getChild("wing_forearm_right");
            wingForearmL = wingUpperL.getChild("wing_forearm_left");
            wingFingerOutR = wingForearmR.getChild("wing_finger_out_right");
            wingFingerMidR = wingForearmR.getChild("wing_finger_mid_right");
            wingFingerInR = wingForearmR.getChild("wing_finger_in_right");
            wingFingerOutL = wingForearmL.getChild("wing_finger_out_left");
            wingFingerMidL = wingForearmL.getChild("wing_finger_mid_left");
            wingFingerInL = wingForearmL.getChild("wing_finger_in_left");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightForearm = rightArm.getChild("right_forearm");
            leftForearm = leftArm.getChild("left_forearm");
            redDevilSpear = rightForearm.getChild("red_devil_spear");
            redDevilSpear.visible = false;
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        /** Ready-made wing pose blending idle framing (0.0) and wide-open commanding boss spread (1.0). */
        void applyWingPose(float spread, float flap, float forearmLag, float fingerLag) {
            float upY = Mth.lerp(spread, 0.42f, 0.14f);
            float upZ = Mth.lerp(spread, 0.48f, 0.68f);
            float faY = Mth.lerp(spread, 0.16f, 0.04f);
            float faZ = Mth.lerp(spread, 0.56f, 0.24f);
            float fOutZ = Mth.lerp(spread, 0.22f, 0.06f);
            float fMidZ = Mth.lerp(spread, 0.72f, 0.56f);
            float fInZ = Mth.lerp(spread, 1.18f, 1.04f);

            wingUpperL.yRot = -upY + flap * 0.11f;
            wingUpperR.yRot = upY - flap * 0.11f;
            wingUpperL.zRot = -upZ - flap * 0.05f;
            wingUpperR.zRot = upZ + flap * 0.05f;

            wingForearmL.yRot = -faY + forearmLag * 0.12f;
            wingForearmR.yRot = faY - forearmLag * 0.12f;
            wingForearmL.zRot = faZ - forearmLag * 0.04f;
            wingForearmR.zRot = -faZ + forearmLag * 0.04f;

            wingFingerOutL.zRot = fOutZ - fingerLag * 0.05f;
            wingFingerMidL.zRot = fMidZ - fingerLag * 0.04f;
            wingFingerInL.zRot = fInZ - fingerLag * 0.03f;
            wingFingerOutR.zRot = -fOutZ + fingerLag * 0.05f;
            wingFingerMidR.zRot = -fMidZ + fingerLag * 0.04f;
            wingFingerInR.zRot = -fInZ + fingerLag * 0.03f;
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(T entity, float s, float a, float age, float yaw, float pitch) {
            float clampedYaw = Mth.clamp(yaw, -48.0f, 48.0f) * Mth.DEG_TO_RAD;
            float clampedPitch = Mth.clamp(pitch, -28.0f, 32.0f) * Mth.DEG_TO_RAD;
            float w = Mth.cos(s * 0.58f) * a;
            float breath = Mth.sin(age * 0.055f);
            float flap = Mth.sin(age * 0.072f);
            float forearmLag = Mth.sin(age * 0.072f - 0.75f);
            float fingerLag = Mth.sin(age * 0.072f - 1.35f);
            float walkTrail = a * 0.22f;

            // Queenly gliding walk: minimal vertical bob, subtle upper-body turn share
            body.y = 5.0f + breath * 0.22f + Math.abs(w) * 0.18f;
            body.yRot = clampedYaw * 0.14f;
            body.xRot = a * 0.05f + breath * 0.015f;
            head.yRot = clampedYaw * 0.86f;
            head.xRot = clampedPitch - breath * 0.018f;

            // Desynchronized multi-strand straight silver hair with trailing lag
            sideHairRight.xRot = -0.04f + walkTrail * 0.45f + Mth.sin(age * 0.088f + 0.4f) * 0.025f;
            sideHairRightTip.xRot = 0.06f + Mth.sin(age * 0.088f - 0.5f) * 0.035f;
            sideHairLeft.xRot = -0.04f + walkTrail * 0.48f + Mth.sin(age * 0.082f + 1.4f) * 0.025f;
            sideHairLeftTip.xRot = 0.06f + Mth.sin(age * 0.082f + 0.5f) * 0.04f;
            ornamentChain.zRot = -0.10f + Mth.sin(age * 0.105f + 0.8f) * 0.07f;
            ornamentChain.xRot = -0.04f + walkTrail * 0.55f + Mth.cos(age * 0.095f) * 0.035f;

            hairBackCenter.xRot = 0.14f + walkTrail * 0.85f + Mth.sin(age * 0.078f) * 0.03f;
            hairBackCenterMid.xRot = 0.08f + walkTrail * 0.45f + Mth.sin(age * 0.078f - 0.7f) * 0.045f;
            hairBackCenterTip.xRot = 0.08f + Mth.sin(age * 0.078f - 1.4f) * 0.06f;

            hairBackInnerR.xRot = 0.12f + walkTrail * 0.75f + Mth.sin(age * 0.084f + 0.9f) * 0.03f;
            hairBackInnerRTip.xRot = 0.08f + Mth.sin(age * 0.084f + 0.1f) * 0.05f;
            hairBackInnerL.xRot = 0.12f + walkTrail * 0.75f + Mth.sin(age * 0.084f + 1.8f) * 0.03f;
            hairBackInnerLTip.xRot = 0.08f + Mth.sin(age * 0.084f + 1.0f) * 0.05f;

            hairBackOuterR.xRot = 0.10f + walkTrail * 0.65f + Mth.sin(age * 0.091f + 2.3f) * 0.03f;
            hairBackOuterRTip.xRot = 0.08f + Mth.sin(age * 0.091f + 1.5f) * 0.045f;
            hairBackOuterL.xRot = 0.10f + walkTrail * 0.65f + Mth.sin(age * 0.091f + 3.1f) * 0.03f;
            hairBackOuterLTip.xRot = 0.08f + Mth.sin(age * 0.091f + 2.3f) * 0.045f;

            // Independent skirt panels & sweeping rear train
            skirtFrontR.xRot = -0.11f - Math.max(0.0f, -w) * 0.36f + Mth.sin(age * 0.064f) * 0.02f;
            skirtFrontL.xRot = -0.11f - Math.max(0.0f, w) * 0.36f + Mth.sin(age * 0.064f + 0.7f) * 0.02f;
            skirtSideR.zRot = 0.20f + a * 0.06f + Mth.sin(age * 0.060f + 1.1f) * 0.025f;
            skirtSideL.zRot = -0.20f - a * 0.06f + Mth.sin(age * 0.060f + 2.2f) * 0.025f;
            skirtBackUpper.xRot = 0.18f + walkTrail * 0.72f + Mth.sin(age * 0.062f) * 0.025f;
            skirtTrain.xRot = 0.16f + walkTrail * 0.45f + Mth.sin(age * 0.062f - 0.85f) * 0.04f;

            ribbonR.xRot = 0.24f + walkTrail * 0.90f + Mth.sin(age * 0.095f + 0.3f) * 0.04f;
            ribbonL.xRot = 0.24f + walkTrail * 0.90f + Mth.sin(age * 0.095f + 1.7f) * 0.04f;

            int act = entity.action();
            float actProg = entity.actionProgress();

            float targetSpread = Mth.clamp(a * 0.14f, 0.0f, 0.2f);
            float hoverLift = 0.0f;
            if (act == CastleStage3.Elisabeth.ACTION_RED_DEVIL_CHARGE) {
                targetSpread = Mth.lerp(Mth.clamp(actProg * 2.2f, 0f, 1f), 0.1f, 1.0f);
                hoverLift = -2.2f * Mth.sin(Mth.clamp(actProg * 1.4f, 0f, 1f) * Mth.HALF_PI);
            } else if (act == CastleStage3.Elisabeth.ACTION_RED_DEVIL_THROW) {
                targetSpread = 1.0f - actProg * 0.65f;
                hoverLift = -2.2f * (1f - actProg);
            } else if (act == CastleStage3.Elisabeth.ACTION_BLOOD_SEA) {
                float env = Mth.sin(actProg * Mth.PI);
                targetSpread = Mth.lerp(env, 0.15f, 0.68f);
                hoverLift = -1.1f * env;
            } else if (act == CastleStage3.Elisabeth.ACTION_VAMPIRE_SWORD) {
                float env = Mth.sin(Mth.clamp(actProg * 1.25f, 0f, 1f) * Mth.PI);
                targetSpread = Mth.lerp(env, 0.20f, 0.78f);
                hoverLift = -1.5f * env;
            } else if (act == CastleStage3.Elisabeth.ACTION_APOCALYPSE_DEPLOY
                    || act == CastleStage3.Elisabeth.ACTION_APOCALYPSE_RAIN) {
                targetSpread = 1.0f;
                hoverLift = -1.6f + Mth.sin(age * 0.08f) * 0.55f;
            } else if (act == CastleStage3.Elisabeth.ACTION_RIFT_DESCENT) {
                targetSpread = 0.92f;
                hoverLift = -1.8f + Mth.sin(age * 0.10f) * 0.35f;
            }

            body.y = 5.0f + hoverLift + breath * 0.22f + Math.abs(w) * 0.18f;
            applyWingPose(targetSpread, flap, forearmLag, fingerLag);

            redDevilSpear.visible = (act == CastleStage3.Elisabeth.ACTION_RED_DEVIL_CHARGE);
            if (redDevilSpear.visible) {
                float pulse = 0.94f + 0.08f * Mth.sin(age * 0.55f);
                redDevilSpear.xScale = pulse;
                redDevilSpear.yScale = pulse;
                redDevilSpear.zScale = Mth.lerp(Mth.clamp(actProg * 2.5f, 0f, 1f), 0.55f, 1.06f);
            }

            if (act == CastleStage3.Elisabeth.ACTION_BLOOD_ORB) {
                float cast = Mth.sin(actProg * Mth.PI);
                rightArm.xRot = -1.25f * cast;
                rightArm.zRot = 0.16f + cast * 0.14f;
                rightForearm.xRot = -0.35f + cast * 0.25f;
                leftArm.xRot = -0.18f;
                leftArm.zRot = -0.22f;
                leftForearm.xRot = -0.32f;
            } else if (act == CastleStage3.Elisabeth.ACTION_RED_DEVIL_CHARGE) {
                float pull = Mth.clamp(actProg * 1.35f, 0f, 1f);
                body.yRot = clampedYaw * 0.14f + pull * 0.24f;
                head.yRot = clampedYaw * 0.86f - pull * 0.20f;
                rightArm.xRot = -1.85f * pull - 0.18f;
                rightArm.zRot = 0.34f + pull * 0.16f;
                rightForearm.xRot = 0.24f * pull;
                leftArm.xRot = -1.32f * pull;
                leftArm.zRot = -0.22f;
                leftForearm.xRot = -0.18f;
            } else if (act == CastleStage3.Elisabeth.ACTION_RED_DEVIL_THROW) {
                float thrust = 1f - (1f - actProg) * (1f - actProg);
                body.yRot = clampedYaw * 0.14f + Mth.lerp(thrust, 0.24f, -0.32f);
                rightArm.xRot = Mth.lerp(thrust, -2.03f, -0.95f);
                rightArm.zRot = Mth.lerp(thrust, 0.50f, 0.08f);
                rightForearm.xRot = Mth.lerp(thrust, 0.24f, -0.15f);
                leftArm.xRot = Mth.lerp(thrust, -1.32f, -0.25f);
                leftArm.zRot = -0.28f;
                leftForearm.xRot = -0.28f;
            } else if (act == CastleStage3.Elisabeth.ACTION_BLOOD_SEA) {
                float wave = Mth.sin(actProg * Mth.PI);
                body.xRot = 0.08f * wave;
                rightArm.xRot = -0.78f * wave;
                rightArm.zRot = 0.48f * wave + 0.14f;
                rightForearm.xRot = -0.35f;
                leftArm.xRot = -0.78f * wave;
                leftArm.zRot = -0.48f * wave - 0.14f;
                leftForearm.xRot = -0.35f;
            } else if (act == CastleStage3.Elisabeth.ACTION_VAMPIRE_SWORD) {
                float lift = Mth.sin(Mth.clamp(actProg * 1.4f, 0f, 1f) * Mth.HALF_PI);
                rightArm.xRot = -1.78f * lift;
                rightArm.zRot = 0.26f + 0.10f * Mth.sin(age * 0.25f);
                rightForearm.xRot = -0.18f;
                leftArm.xRot = -0.58f * lift;
                leftArm.zRot = -0.36f;
                leftForearm.xRot = -0.32f;
            } else if (act == CastleStage3.Elisabeth.ACTION_APOCALYPSE_DEPLOY
                    || act == CastleStage3.Elisabeth.ACTION_APOCALYPSE_RAIN) {
                float sway = Mth.sin(age * 0.09f) * 0.08f;
                body.xRot = -0.10f + sway * 0.4f;
                rightArm.xRot = -2.25f + sway;
                rightArm.zRot = 0.62f;
                rightForearm.xRot = -0.22f;
                leftArm.xRot = -2.25f - sway;
                leftArm.zRot = -0.62f;
                leftForearm.xRot = -0.22f;
            } else {
                // Regal slender arms
                rightArm.xRot = -0.06f - w * 0.22f;
                rightArm.zRot = 0.14f + breath * 0.025f;
                rightForearm.xRot = -0.28f - a * 0.06f;
                leftArm.xRot = -0.06f + w * 0.22f;
                leftArm.zRot = -0.14f - breath * 0.025f;
                leftForearm.xRot = -0.28f - a * 0.06f;
            }

            if (act == CastleStage3.Elisabeth.ACTION_APOCALYPSE_DEPLOY
                    || act == CastleStage3.Elisabeth.ACTION_APOCALYPSE_RAIN) {
                rightLeg.xRot = 0.26f + Mth.sin(age * 0.09f) * 0.06f;
                leftLeg.xRot = 0.12f - Mth.sin(age * 0.09f) * 0.06f;
            } else {
                rightLeg.xRot = w * 0.38f;
                leftLeg.xRot = -w * 0.38f;
            }
        }

        void renderForPlayer(net.minecraftforge.client.event.RenderPlayerEvent.Pre event,
                             ResourceLocation texture, boolean wingFlying, float flightSpeedRatio,
                             int castAction, float castProgress) {
            var p = event.getEntity();
            float partial = event.getPartialTick();
            float age = p.tickCount + partial;
            float bodyYaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
            float headYaw = Mth.wrapDegrees(Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot) - bodyYaw);
            float headPitch = p.getViewXRot(partial);
            float swing = p.walkAnimation.position(partial);
            float speed = p.walkAnimation.speed(partial);
            float attack = Mth.sin(p.getAttackAnim(partial) * Mth.PI);

            float clampedYaw = Mth.clamp(headYaw, -48.0f, 48.0f) * Mth.DEG_TO_RAD;
            float clampedPitch = Mth.clamp(headPitch, -32.0f, 36.0f) * Mth.DEG_TO_RAD;
            float w = Mth.cos(swing * 0.62f) * speed;
            float breath = Mth.sin(age * 0.055f);
            float flapFreq = wingFlying ? (0.14f + flightSpeedRatio * 0.20f) : 0.072f;
            float flap = Mth.sin(age * flapFreq);
            float forearmLag = Mth.sin(age * flapFreq - 0.75f);
            float fingerLag = Mth.sin(age * flapFreq - 1.35f);
            float walkTrail = wingFlying ? (0.48f + flightSpeedRatio * 0.55f) : (speed * 0.24f);

            body.y = 5.0f + (wingFlying ? -1.4f : breath * 0.22f + Math.abs(w) * 0.16f);
            body.yRot = clampedYaw * 0.14f - attack * 0.24f;
            body.xRot = wingFlying ? (0.28f + flightSpeedRatio * 0.42f) : (speed * 0.08f + breath * 0.015f);
            head.yRot = clampedYaw * 0.86f;
            head.xRot = clampedPitch - (wingFlying ? body.xRot * 0.55f : breath * 0.018f);

            sideHairRight.xRot = -0.04f + walkTrail * 0.48f + Mth.sin(age * 0.088f + 0.4f) * 0.025f;
            sideHairRightTip.xRot = 0.06f + Mth.sin(age * 0.088f - 0.5f) * 0.035f;
            sideHairLeft.xRot = -0.04f + walkTrail * 0.50f + Mth.sin(age * 0.082f + 1.4f) * 0.025f;
            sideHairLeftTip.xRot = 0.06f + Mth.sin(age * 0.082f + 0.5f) * 0.04f;
            ornamentChain.zRot = -0.10f + Mth.sin(age * 0.105f + 0.8f) * 0.07f;
            ornamentChain.xRot = -0.04f + walkTrail * 0.55f;

            hairBackCenter.xRot = 0.14f + walkTrail * 0.78f + Mth.sin(age * 0.078f) * 0.03f;
            hairBackCenterMid.xRot = 0.08f + walkTrail * 0.35f;
            hairBackCenterTip.xRot = 0.08f + Mth.sin(age * 0.078f - 1.4f) * 0.06f;
            hairBackInnerR.xRot = 0.12f + walkTrail * 0.70f;
            hairBackInnerRTip.xRot = 0.08f;
            hairBackInnerL.xRot = 0.12f + walkTrail * 0.70f;
            hairBackInnerLTip.xRot = 0.08f;
            hairBackOuterR.xRot = 0.10f + walkTrail * 0.62f;
            hairBackOuterRTip.xRot = 0.08f;
            hairBackOuterL.xRot = 0.10f + walkTrail * 0.62f;
            hairBackOuterLTip.xRot = 0.08f;

            skirtFrontR.xRot = -0.11f - (wingFlying ? -0.18f : Math.max(0.0f, -w) * 0.38f);
            skirtFrontL.xRot = -0.11f - (wingFlying ? -0.18f : Math.max(0.0f, w) * 0.38f);
            skirtSideR.zRot = 0.20f + walkTrail * 0.12f;
            skirtSideL.zRot = -0.20f - walkTrail * 0.12f;
            skirtBackUpper.xRot = 0.18f + walkTrail * 0.68f;
            skirtTrain.xRot = 0.16f + walkTrail * 0.42f;
            ribbonR.xRot = 0.24f + walkTrail * 0.85f;
            ribbonL.xRot = 0.24f + walkTrail * 0.85f;

            float targetSpread = wingFlying ? Mth.lerp(flightSpeedRatio, 0.84f, 1.0f) : Mth.clamp(speed * 0.18f, 0.05f, 0.25f);
            if (castAction == CastleStage3.Elisabeth.ACTION_RED_DEVIL_CHARGE) {
                targetSpread = Math.max(targetSpread, Mth.lerp(Mth.clamp(castProgress * 2.2f, 0f, 1f), 0.15f, 1.0f));
            } else if (castAction == CastleStage3.Elisabeth.ACTION_RED_DEVIL_THROW) {
                targetSpread = Math.max(targetSpread, 1.0f - castProgress * 0.6f);
            } else if (castAction == CastleStage3.Elisabeth.ACTION_BLOOD_SEA) {
                targetSpread = Math.max(targetSpread, Mth.lerp(Mth.sin(castProgress * Mth.PI), 0.2f, 0.72f));
            } else if (castAction == CastleStage3.Elisabeth.ACTION_VAMPIRE_SWORD) {
                targetSpread = Math.max(targetSpread, Mth.lerp(Mth.sin(castProgress * Mth.PI), 0.2f, 0.82f));
            } else if (castAction == CastleStage3.Elisabeth.ACTION_APOCALYPSE_DEPLOY) {
                targetSpread = 1.0f;
            }
            applyWingPose(targetSpread, flap, forearmLag, fingerLag);
            redDevilSpear.visible = (castAction == CastleStage3.Elisabeth.ACTION_RED_DEVIL_CHARGE);
            if (redDevilSpear.visible) {
                float pulse = 0.94f + 0.08f * Mth.sin(age * 0.55f);
                redDevilSpear.xScale = pulse;
                redDevilSpear.yScale = pulse;
                redDevilSpear.zScale = Mth.lerp(Mth.clamp(castProgress * 2.5f, 0f, 1f), 0.55f, 1.06f);
            }

            if (castAction == CastleStage3.Elisabeth.ACTION_RED_DEVIL_CHARGE) {
                float pull = Mth.clamp(castProgress * 1.35f, 0f, 1f);
                body.yRot = clampedYaw * 0.14f + pull * 0.24f;
                head.yRot = clampedYaw * 0.86f - pull * 0.20f;
                rightArm.xRot = -1.85f * pull - 0.18f;
                rightArm.zRot = 0.34f + pull * 0.16f;
                rightForearm.xRot = 0.24f * pull;
                leftArm.xRot = -1.32f * pull;
                leftArm.zRot = -0.22f;
                leftForearm.xRot = -0.18f;
            } else if (castAction == CastleStage3.Elisabeth.ACTION_RED_DEVIL_THROW) {
                float thrust = 1f - (1f - castProgress) * (1f - castProgress);
                body.yRot = clampedYaw * 0.14f + Mth.lerp(thrust, 0.24f, -0.32f);
                rightArm.xRot = Mth.lerp(thrust, -2.03f, -0.95f);
                rightArm.zRot = Mth.lerp(thrust, 0.50f, 0.08f);
                rightForearm.xRot = Mth.lerp(thrust, 0.24f, -0.15f);
                leftArm.xRot = Mth.lerp(thrust, -1.32f, -0.25f);
                leftArm.zRot = -0.28f;
                leftForearm.xRot = -0.28f;
            } else if (castAction == CastleStage3.Elisabeth.ACTION_BLOOD_ORB || attack > 0.05f) {
                float c = castAction == CastleStage3.Elisabeth.ACTION_BLOOD_ORB ? Mth.sin(castProgress * Mth.PI) : attack;
                rightArm.xRot = -1.25f * c;
                rightArm.zRot = 0.16f + c * 0.14f;
                rightForearm.xRot = -0.35f + c * 0.25f;
                leftArm.xRot = -0.18f;
                leftArm.zRot = -0.22f;
                leftForearm.xRot = -0.32f;
            } else if (castAction == CastleStage3.Elisabeth.ACTION_BLOOD_SEA) {
                float wave = Mth.sin(castProgress * Mth.PI);
                rightArm.xRot = -0.78f * wave;
                rightArm.zRot = 0.48f * wave + 0.14f;
                rightForearm.xRot = -0.35f;
                leftArm.xRot = -0.78f * wave;
                leftArm.zRot = -0.48f * wave - 0.14f;
                leftForearm.xRot = -0.35f;
            } else if (castAction == CastleStage3.Elisabeth.ACTION_VAMPIRE_SWORD) {
                float lift = Mth.sin(Mth.clamp(castProgress * 1.4f, 0f, 1f) * Mth.HALF_PI);
                rightArm.xRot = -1.78f * lift;
                rightArm.zRot = 0.26f;
                rightForearm.xRot = -0.18f;
                leftArm.xRot = -0.58f * lift;
                leftArm.zRot = -0.36f;
                leftForearm.xRot = -0.32f;
            } else if (castAction == CastleStage3.Elisabeth.ACTION_APOCALYPSE_DEPLOY) {
                float env = Mth.sin(castProgress * Mth.PI);
                rightArm.xRot = -2.15f * env;
                rightArm.zRot = 0.58f * env + 0.14f;
                rightForearm.xRot = -0.22f;
                leftArm.xRot = -2.15f * env;
                leftArm.zRot = -0.58f * env - 0.14f;
                leftForearm.xRot = -0.22f;
            } else if (wingFlying) {
                rightArm.xRot = 0.35f + flightSpeedRatio * 0.25f;
                rightArm.zRot = 0.28f;
                rightForearm.xRot = -0.18f;
                leftArm.xRot = 0.35f + flightSpeedRatio * 0.25f;
                leftArm.zRot = -0.28f;
                leftForearm.xRot = -0.18f;
            } else {
                rightArm.xRot = -0.06f - w * 0.22f;
                rightArm.zRot = 0.14f + breath * 0.025f;
                rightForearm.xRot = -0.28f - speed * 0.06f;
                leftArm.xRot = -0.06f + w * 0.22f;
                leftArm.zRot = -0.14f - breath * 0.025f;
                leftForearm.xRot = -0.28f - speed * 0.06f;
            }

            if (wingFlying) {
                rightLeg.xRot = 0.26f + flightSpeedRatio * 0.35f;
                leftLeg.xRot = 0.18f + flightSpeedRatio * 0.35f;
            } else {
                rightLeg.xRot = w * 0.38f;
                leftLeg.xRot = -w * 0.38f;
            }

            var pose = event.getPoseStack();
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
            pose.scale(-0.98f, -0.98f, 0.98f);
            pose.translate(0f, -1.5f, 0f);
            root.render(pose, event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(texture)),
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY);
            root.render(pose, event.getMultiBufferSource().getBuffer(RenderType.eyes(ELISABETH_GLOW)),
                    net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
