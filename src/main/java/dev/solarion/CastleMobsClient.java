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
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Bespoke 3D models, glowing EyesLayers, and custom projectile renderer for Elisabeth's Castle Step 2. */
final class CastleMobsClient {
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        registerWithGlow(event, CastleMobs.DARK_KNIGHT.get(), new DarkKnightModel(), "dark_knight", 0.55f, 1.10f);
        registerWithGlow(event, CastleMobs.EIMA.get(), new EimaModel(), "eima", 0.42f, 1.00f);
        registerWithGlow(event, CastleMobs.ARCANE_TOME.get(), new ArcaneTomeModel(), "arcane_tome", 0.38f, 1.10f);
        registerWithGlow(event, CastleMobs.AGRA.get(), new AgraModel<>(), "agra", 0.52f, 1.08f);
        registerWithGlow(event, CastleMobs.AGRA_ALLY.get(), new AgraModel<>(), "agra", 0.52f, 1.08f);
        registerWithGlow(event, CastleMobs.SATARAT.get(), new SataratModel<>(), "satarat", 0.35f, 1.00f);
        registerWithGlow(event, CastleMobs.SATARAT_ALLY.get(), new SataratModel<>(), "satarat", 0.35f, 1.00f);
        registerWithGlow(event, CastleMobs.GUAPAL.get(), new GuapalModel<>(), "guapal", 0.58f, 1.12f);
        registerWithGlow(event, CastleMobs.GUAPAL_ALLY.get(), new GuapalModel<>(), "guapal", 0.58f, 1.12f);
        registerWithGlow(event, CastleMobs.ABYSSAL_DEMON.get(), new AbyssalDemonModel<>(), "abyssal_demon", 0.95f, 1.32f);
        registerWithGlow(event, CastleMobs.ABYSSAL_DEMON_ALLY.get(), new AbyssalDemonModel<>(), "abyssal_demon", 0.95f, 1.32f);
        event.registerEntityRenderer(CastleMobs.PROJECTILE.get(), CastleProjectileRenderer::new);
        CastleStage3Client.registerRenderers(event);
    }

    private static <T extends net.minecraft.world.entity.Mob, M extends HierarchicalModel<T>> void registerWithGlow(
            EntityRenderersEvent.RegisterRenderers event,
            net.minecraft.world.entity.EntityType<T> type,
            M model, String name, float shadow, float scale) {
        var tex = HereticForest.id("textures/entity/" + name + ".png");
        var glow = RenderType.eyes(HereticForest.id("textures/entity/" + name + "_glow.png"));
        event.registerEntityRenderer(type, ctx -> {
            var renderer = new MobRenderer<T, M>(ctx, model, shadow) {
                @Override public ResourceLocation getTextureLocation(T entity) { return tex; }
                @Override protected void scale(T entity, PoseStack stack, float partial) {
                    if (scale != 1.0f) stack.scale(scale, scale, scale);
                }
            };
            renderer.addLayer(new EyesLayer<>(renderer) {
                @Override public RenderType renderType() { return glow; }
            });
            return renderer;
        });
    }

    // -----------------------------------------------------------------------
    // 1. DARK KNIGHT (broad horned dread-knight, layered pauldrons/tassets,
    //    3-panel crimson-lined cape, armet plume, colossal obsidian greatsword)
    // -----------------------------------------------------------------------
    static final class DarkKnightModel extends HierarchicalModel<CastleMobEntities.DarkKnight> {
        private final ModelPart root, body, head, plume;
        private final ModelPart capeCenter, capeLeft, capeRight;
        private final ModelPart rightArm, leftArm, rightForearm, leftForearm;
        private final ModelPart rightLeg, leftLeg;

        DarkKnightModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            // Row 5 (y=128): thigh(4,7,4)@(0,128), knee(5,3,5)@(20,128), greave(4,6,5)@(44,128), sabaton(5,3,7)@(66,128)
            for (int s : new int[]{-1, 1}) {
                base.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg",
                        CubeListBuilder.create()
                                .texOffs(0, 128).addBox(-2, 0, -2, 4, 7, 4)
                                .texOffs(20, 128).addBox(-2.5f, 5.2f, -2.8f, 5, 3, 5)
                                .texOffs(44, 128).addBox(-2, 7, -2.5f, 4, 6, 5)
                                .texOffs(66, 128).addBox(-2.5f, 11, -4.2f, 5, 3, 7),
                        PartPose.offset(s * 2.5f, 10, 0));
            }

            // Row 1 (y=0): torso(10,13,6)@(0,0), breastplate(11,7,7)@(36,0), ridge(3,8,1)@(76,0),
            //              spine(4,10,1)@(88,0), gorget(7,3,6)@(102,0), belt(11,3,7)@(132,0),
            //              tasset_f(4,6,1)@(172,0), tasset_b(4,6,1)@(186,0), hip(2,5,6)@(200,0)
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-5, -13, -3, 10, 13, 6)
                            .texOffs(36, 0).addBox(-5.5f, -13, -3.5f, 11, 7, 7)
                            .texOffs(76, 0).addBox(-1.5f, -12.5f, -4.3f, 3, 8, 1)
                            .texOffs(88, 0).addBox(-2, -12, 3.1f, 4, 10, 1)
                            .texOffs(102, 0).addBox(-3.5f, -15.5f, -3, 7, 3, 6)
                            .texOffs(132, 0).addBox(-5.5f, -2.2f, -3.5f, 11, 3, 7)
                            .texOffs(172, 0).addBox(-4.8f, 0.5f, -3.7f, 4, 6, 1)
                            .texOffs(172, 0).addBox(0.8f, 0.5f, -3.7f, 4, 6, 1)
                            .texOffs(186, 0).addBox(-4.8f, 0.5f, 2.7f, 4, 6, 1)
                            .texOffs(186, 0).addBox(0.8f, 0.5f, 2.7f, 4, 6, 1)
                            .texOffs(200, 0).addBox(-6.5f, -0.5f, -3, 2, 5, 6)
                            .texOffs(200, 0).addBox(4.5f, -0.5f, -3, 2, 5, 6),
                    PartPose.offset(0, 10, 0));

            // Row 2 (y=32): cape_c(10,20,1)@(0,32), cape_l(8,19,1)@(26,32), cape_r(8,19,1)@(48,32)
            var capeC = bodyDef.addOrReplaceChild("cape_center",
                    CubeListBuilder.create().texOffs(0, 32).addBox(-5, 0, 0, 10, 20, 1),
                    PartPose.offsetAndRotation(0, -12.5f, 3.8f, 0.14f, 0, 0));
            capeC.addOrReplaceChild("cape_left",
                    CubeListBuilder.create().texOffs(26, 32).addBox(0, 0, 0, 8, 19, 1),
                    PartPose.offsetAndRotation(4.5f, 0, 0, 0, -0.32f, -0.08f));
            capeC.addOrReplaceChild("cape_right",
                    CubeListBuilder.create().texOffs(48, 32).addBox(-8, 0, 0, 8, 19, 1),
                    PartPose.offsetAndRotation(-4.5f, 0, 0, 0, 0.32f, 0.08f));

            // Row 3 (y=64): helm(8,8,8)@(0,64), visor(9,4,5)@(36,64), crest(2,3,9)@(68,64),
            //               horn_b(2,4,2)@(94,64), horn_t(2,5,2)@(106,64), plume(2,8,4)@(118,64)
            var headDef = bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-4, -8, -4, 8, 8, 8)
                            .texOffs(36, 64).addBox(-4.5f, -5.5f, -4.8f, 9, 4, 5)
                            .texOffs(68, 64).addBox(-1, -10.2f, -4.4f, 2, 3, 9),
                    PartPose.offset(0, -14, 0));
            for (int s : new int[]{-1, 1}) {
                var hb = headDef.addOrReplaceChild(s < 0 ? "horn_r" : "horn_l",
                        CubeListBuilder.create().texOffs(94, 64).addBox(-1, -4, -1, 2, 4, 2),
                        PartPose.offsetAndRotation(s * 4.4f, -6.2f, -0.5f, 0.25f, 0, s * 0.58f));
                hb.addOrReplaceChild(s < 0 ? "horn_rt" : "horn_lt",
                        CubeListBuilder.create().texOffs(106, 64).addBox(-1, -5, -1, 2, 5, 2),
                        PartPose.offsetAndRotation(0, -3.5f, 0, 0.45f, 0, -s * 0.32f));
            }
            headDef.addOrReplaceChild("plume",
                    CubeListBuilder.create().texOffs(118, 64).addBox(-1, -1, 0, 2, 8, 4),
                    PartPose.offsetAndRotation(0, -9.2f, 3.0f, 0.35f, 0, 0));

            // Row 4 (y=96): pauldron_lo(6,5,6)@(0,96), pauldron_hi(7,3,7)@(28,96), p_spike(2,4,2)@(60,96),
            //               u_arm(4,6,4)@(72,96), forearm(4,7,4)@(92,96), vambrace(5,4,5)@(112,96),
            //               gauntlet(5,3,5)@(136,96), buckler(2,7,6)@(160,96)
            // Row 6 (y=160): pommel(3,3,3)@(0,160), hilt(2,2,6)@(16,160), guard_v(3,7,2)@(36,160),
            //                guard_h(7,2,2)@(50,160), blade(2,4,18)@(72,160), blade_tip(1,2,6)@(116,160)
            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var arm = bodyDef.addOrReplaceChild(side + "_arm",
                        CubeListBuilder.create()
                                .texOffs(0, 96).addBox(s < 0 ? -4.0f : -2.0f, -2.5f, -3.0f, 6, 5, 6)
                                .texOffs(28, 96).addBox(s < 0 ? -4.8f : -2.2f, -4.0f, -3.5f, 7, 3, 7)
                                .texOffs(60, 96).addBox(s < 0 ? -2.8f : 0.8f, -7.2f, -1.0f, 2, 4, 2)
                                .texOffs(72, 96).addBox(-2, 0, -2, 4, 6, 4),
                        PartPose.offset(s * 7.5f, -11.5f, 0));
                if (s < 0) {
                    arm.addOrReplaceChild("right_forearm",
                            CubeListBuilder.create()
                                    .texOffs(92, 96).addBox(-2, 0, -2, 4, 7, 4)
                                    .texOffs(112, 96).addBox(-2.5f, 2.2f, -2.5f, 5, 4, 5)
                                    .texOffs(136, 96).addBox(-2.5f, 6.0f, -2.5f, 5, 3, 5)
                                    // Colossal obsidian & gold greatsword
                                    .texOffs(0, 160).addBox(-1.5f, 6.0f, 2.8f, 3, 3, 3)
                                    .texOffs(16, 160).addBox(-1.0f, 6.5f, -3.2f, 2, 2, 6)
                                    .texOffs(36, 160).addBox(-1.5f, 4.0f, -5.0f, 3, 7, 2)
                                    .texOffs(50, 160).addBox(-3.5f, 6.5f, -5.0f, 7, 2, 2)
                                    .texOffs(72, 160).addBox(-1.0f, 5.5f, -23.0f, 2, 4, 18)
                                    .texOffs(116, 160).addBox(-0.5f, 6.5f, -29.0f, 1, 2, 6),
                            PartPose.offset(0, 5.8f, 0));
                } else {
                    arm.addOrReplaceChild("left_forearm",
                            CubeListBuilder.create()
                                    .texOffs(92, 96).addBox(-2, 0, -2, 4, 7, 4)
                                    .texOffs(112, 96).addBox(-2.5f, 2.2f, -2.5f, 5, 4, 5)
                                    .texOffs(136, 96).addBox(-2.5f, 6.0f, -2.5f, 5, 3, 5)
                                    .texOffs(160, 96).addBox(2.0f, 1.5f, -3.0f, 2, 7, 6),
                            PartPose.offset(0, 5.8f, 0));
                }
            }

            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            plume = head.getChild("plume");
            capeCenter = body.getChild("cape_center");
            capeLeft = capeCenter.getChild("cape_left");
            capeRight = capeCenter.getChild("cape_right");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightForearm = rightArm.getChild("right_forearm");
            leftForearm = leftArm.getChild("left_forearm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(CastleMobEntities.DarkKnight e, float s, float a, float age, float yaw, float pitch) {
            float w = Mth.cos(s * 0.62f) * a;
            float atk = e.action() == 1 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            body.y = 10f + Mth.sin(age * 0.08f) * 0.22f;
            body.yRot = atk * 0.28f;
            body.xRot = 0.04f + atk * 0.16f;
            head.yRot = yaw * Mth.DEG_TO_RAD - atk * 0.18f;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            plume.xRot = 0.35f + a * 0.45f + Mth.sin(age * 0.14f) * 0.12f;
            rightLeg.xRot = w * 0.66f;
            leftLeg.xRot = -w * 0.66f;
            capeCenter.xRot = 0.14f + a * 0.46f + Mth.sin(age * 0.10f) * 0.07f;
            capeLeft.yRot = -0.32f - a * 0.18f - atk * 0.25f;
            capeRight.yRot = 0.32f + a * 0.18f + atk * 0.25f;
            rightArm.xRot = -0.28f - w * 0.32f - atk * 1.45f;
            rightArm.zRot = 0.06f + atk * 0.18f;
            rightForearm.xRot = -0.22f - atk * 0.28f;
            leftArm.xRot = -0.10f + w * 0.30f - atk * 0.35f;
            leftArm.zRot = -0.08f;
            leftForearm.xRot = -0.32f;
        }
    }

    // -----------------------------------------------------------------------
    // 2. EIMA (vampire maid, sculpted 3D short bob hair, lace headband,
    //    multi-tier bell dress, crimson back bustle bow, twin silver daggers)
    // -----------------------------------------------------------------------
    static final class EimaModel extends HierarchicalModel<CastleMobEntities.Eima> {
        private final ModelPart root, body, head;
        private final ModelPart ribbonLeft, ribbonRight;
        private final ModelPart rightArm, leftArm, rightForearm, leftForearm;
        private final ModelPart rightLeg, leftLeg;

        EimaModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            // Row 5 (y=128): stocking_leg(3,6,3)@(0,128), boot(3,4,5)@(16,128)
            for (int s : new int[]{-1, 1}) {
                base.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg",
                        CubeListBuilder.create()
                                .texOffs(0, 128).addBox(-1.5f, 0, -1.5f, 3, 6, 3)
                                .texOffs(16, 128).addBox(-1.5f, 6, -2.8f, 3, 4, 5),
                        PartPose.offset(s * 1.9f, 14, 0));
            }

            // Row 1 (y=0): bodice(7,9,4)@(0,0), bib(5,6,1)@(26,0), collar(8,2,5)@(42,0),
            //              neck_bow(4,2,1)@(72,0), sash(8,2,5)@(86,0),
            //              apron(6,8,1)@(116,0), bow_knot(2,2,2)@(134,0), bow_loop(4,3,2)@(146,0),
            //              ribbon_t(2,8,1)@(162,0)
            // Row 2 (y=32): skirt_up(10,4,8)@(0,32), skirt_lo(12,5,10)@(40,32), petticoat(11,2,9)@(88,32)
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-3.5f, -9, -2, 7, 9, 4)
                            .texOffs(26, 0).addBox(-2.5f, -8.5f, -2.5f, 5, 6, 1)
                            .texOffs(42, 0).addBox(-4, -9.5f, -2.5f, 8, 2, 5)
                            .texOffs(72, 0).addBox(-2, -8.2f, -3.1f, 4, 2, 1)
                            .texOffs(86, 0).addBox(-4, -1.5f, -2.5f, 8, 2, 5)
                            .texOffs(0, 32).addBox(-5, -0.2f, -4, 10, 4, 8)
                            .texOffs(40, 32).addBox(-6, 2.8f, -5, 12, 5, 10)
                            .texOffs(88, 32).addBox(-5.5f, 6.8f, -4.5f, 11, 2, 9)
                            .texOffs(116, 0).addBox(-3, 0, -4.7f, 6, 8, 1)
                            // Sculpted 3D crimson back bustle bow
                            .texOffs(134, 0).addBox(-1, -1.6f, 3.6f, 2, 2, 2)
                            .texOffs(146, 0).addBox(-4.5f, -2.2f, 3.9f, 4, 3, 2)
                            .texOffs(146, 0).addBox(0.5f, -2.2f, 3.9f, 4, 3, 2),
                    PartPose.offset(0, 14, 0));

            bodyDef.addOrReplaceChild("ribbon_left",
                    CubeListBuilder.create().texOffs(162, 0).addBox(-1, 0, 0, 2, 8, 1),
                    PartPose.offsetAndRotation(1.6f, 0.2f, 4.6f, 0.24f, 0, -0.18f));
            bodyDef.addOrReplaceChild("ribbon_right",
                    CubeListBuilder.create().texOffs(162, 0).addBox(-1, 0, 0, 2, 8, 1),
                    PartPose.offsetAndRotation(-1.6f, 0.2f, 4.6f, 0.24f, 0, 0.18f));

            // Row 3 (y=64): head(8,8,8)@(0,64), fang(1,1,1)@(36,64), hair_crown(9,3,9)@(44,64),
            //               bangs(8,3,1)@(84,64), bob_side(2,8,7)@(106,64), bob_curl(2,2,5)@(128,64),
            //               bob_back(9,8,3)@(146,64), headband(10,3,2)@(174,64), hb_flap(2,3,2)@(202,64)
            bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-4, -8, -4, 8, 8, 8)
                            .texOffs(36, 64).addBox(-1.6f, -1.6f, -4.2f, 1, 1, 1)
                            .texOffs(36, 64).addBox(0.6f, -1.6f, -4.2f, 1, 1, 1)
                            // Sculpted 3D short bob haircut
                            .texOffs(44, 64).addBox(-4.5f, -9.5f, -4.5f, 9, 3, 9)
                            .texOffs(84, 64).addBox(-4, -8.2f, -4.7f, 8, 3, 1)
                            .texOffs(106, 64).addBox(-5.0f, -7.8f, -3.5f, 2, 8, 7)
                            .texOffs(106, 64).addBox(3.0f, -7.8f, -3.5f, 2, 8, 7)
                            .texOffs(128, 64).addBox(-4.5f, -0.5f, -2.5f, 2, 2, 5)
                            .texOffs(128, 64).addBox(2.5f, -0.5f, -2.5f, 2, 2, 5)
                            .texOffs(146, 64).addBox(-4.5f, -8.0f, 2.5f, 9, 8, 3)
                            // Ruffled white lace maid headband
                            .texOffs(174, 64).addBox(-5, -11.0f, -1.5f, 10, 3, 2)
                            .texOffs(202, 64).addBox(-5.8f, -9.2f, -1.2f, 2, 3, 2)
                            .texOffs(202, 64).addBox(3.8f, -9.2f, -1.2f, 2, 3, 2),
                    PartPose.offset(0, -9.5f, 0));

            // Row 4 (y=96): puff(4,4,4)@(0,96), u_arm(3,4,3)@(20,96), forearm(3,5,3)@(36,96),
            //               cuff(4,2,4)@(52,96), d_pommel(1,2,2)@(72,96), d_guard(3,2,1)@(82,96),
            //               d_blade(1,2,9)@(94,96)
            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var arm = bodyDef.addOrReplaceChild(side + "_arm",
                        CubeListBuilder.create()
                                .texOffs(0, 96).addBox(-2, -1.2f, -2, 4, 4, 4)
                                .texOffs(20, 96).addBox(-1.5f, 2.2f, -1.5f, 3, 4, 3),
                        PartPose.offset(s * 5.0f, -8.5f, 0));
                arm.addOrReplaceChild(side + "_forearm",
                        CubeListBuilder.create()
                                .texOffs(36, 96).addBox(-1.5f, 0, -1.5f, 3, 5, 3)
                                .texOffs(52, 96).addBox(-2, 3.4f, -2, 4, 2, 4)
                                // Sculpted silver & crimson vampire dagger
                                .texOffs(72, 96).addBox(-0.5f, 4.2f, 1.2f, 1, 2, 2)
                                .texOffs(82, 96).addBox(-1.5f, 4.2f, -2.2f, 3, 2, 1)
                                .texOffs(94, 96).addBox(-0.5f, 4.2f, -11.2f, 1, 2, 9),
                        PartPose.offset(0, 5.2f, 0));
            }

            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            ribbonLeft = body.getChild("ribbon_left");
            ribbonRight = body.getChild("ribbon_right");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightForearm = rightArm.getChild("right_forearm");
            leftForearm = leftArm.getChild("left_forearm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(CastleMobEntities.Eima e, float s, float a, float age, float yaw, float pitch) {
            float w = Mth.cos(s * 0.72f) * a;
            float atk = e.action() > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            float throwPose = e.action() == 2 ? atk : 0f;
            body.y = 14f + Mth.sin(age * 0.10f) * 0.2f;
            body.xRot = a * 0.10f + atk * 0.10f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            ribbonLeft.xRot = 0.24f + a * 0.35f + Mth.sin(age * 0.14f) * 0.12f;
            ribbonRight.xRot = 0.24f + a * 0.35f + Mth.cos(age * 0.14f) * 0.12f;
            rightLeg.xRot = w * 0.72f;
            leftLeg.xRot = -w * 0.72f;
            rightArm.xRot = -0.30f - w * 0.38f - atk * 1.15f;
            rightArm.zRot = 0.08f + throwPose * 0.22f;
            rightForearm.xRot = -0.24f - atk * 0.22f;
            leftArm.xRot = -0.30f + w * 0.38f - atk * 0.95f;
            leftArm.zRot = -0.08f - throwPose * 0.22f;
            leftForearm.xRot = -0.24f - atk * 0.22f;
        }
    }

    // -----------------------------------------------------------------------
    // 3. ARCANE TOME (ornate floating grimoire, corner filigree, ruby seal,
    //    gold chains, bookmark ribbons, 3 fluttering rune pages, floating crystal)
    // -----------------------------------------------------------------------
    static final class ArcaneTomeModel extends HierarchicalModel<CastleMobEntities.ArcaneTome> {
        private final ModelPart root, book, leftCover, rightCover, leftPage, rightPage, midPage;
        private final ModelPart ribbonL, ribbonR, halo;

        ArcaneTomeModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            // Row 1 (y=0): spine(4,12,3)@(0,0), rib(5,1,4)@(18,0), ribbon_l(1,8,1)@(40,0),
            //              ribbon_r(1,6,1)@(48,0), tassel(2,2,1)@(56,0), crystal(3,3,3)@(66,0), halo_ring(5,1,5)@(82,0)
            var b = base.addOrReplaceChild("book",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-2, -6, -1.5f, 4, 12, 3)
                            .texOffs(18, 0).addBox(-2.5f, -4.5f, -2.0f, 5, 1, 4)
                            .texOffs(18, 0).addBox(-2.5f, -0.5f, -2.0f, 5, 1, 4)
                            .texOffs(18, 0).addBox(-2.5f, 3.5f, -2.0f, 5, 1, 4),
                    PartPose.offset(0, 13, 0));

            b.addOrReplaceChild("ribbon_l",
                    CubeListBuilder.create()
                            .texOffs(40, 0).addBox(-0.5f, 0, -0.5f, 1, 8, 1)
                            .texOffs(56, 0).addBox(-1.0f, 7.2f, -0.5f, 2, 2, 1),
                    PartPose.offsetAndRotation(-0.9f, 5.5f, 0.2f, 0.12f, 0, 0.08f));
            b.addOrReplaceChild("ribbon_r",
                    CubeListBuilder.create()
                            .texOffs(48, 0).addBox(-0.5f, 0, -0.5f, 1, 6, 1)
                            .texOffs(56, 0).addBox(-1.0f, 5.2f, -0.5f, 2, 2, 1),
                    PartPose.offsetAndRotation(0.9f, 5.5f, -0.2f, 0.18f, 0, -0.10f));
            b.addOrReplaceChild("halo",
                    CubeListBuilder.create()
                            .texOffs(66, 0).addBox(-1.5f, -1.5f, -1.5f, 3, 3, 3)
                            .texOffs(82, 0).addBox(-2.5f, -0.5f, -2.5f, 5, 1, 5),
                    PartPose.offset(0, -9.8f, -2.5f));

            // Row 2 (y=32): cover(2,12,9)@(0,32), corner(3,3,3)@(26,32), seal(1,5,5)@(42,32), chain(1,1,7)@(58,32)
            b.addOrReplaceChild("left_cover",
                    CubeListBuilder.create()
                            .texOffs(0, 32).addBox(0, -6, -9, 2, 12, 9)
                            .texOffs(26, 32).addBox(-0.3f, -6.4f, -9.4f, 3, 3, 3)
                            .texOffs(26, 32).addBox(-0.3f, 3.4f, -9.4f, 3, 3, 3)
                            .texOffs(26, 32).addBox(-0.3f, -6.4f, -2.6f, 3, 3, 3)
                            .texOffs(26, 32).addBox(-0.3f, 3.4f, -2.6f, 3, 3, 3)
                            .texOffs(42, 32).addBox(1.5f, -2.5f, -7.0f, 1, 5, 5)
                            .texOffs(58, 32).addBox(1.6f, 1.5f, -8.5f, 1, 1, 7),
                    PartPose.offset(1.8f, 0, 1.0f));
            b.addOrReplaceChild("right_cover",
                    CubeListBuilder.create()
                            .texOffs(0, 32).addBox(-2, -6, -9, 2, 12, 9)
                            .texOffs(26, 32).addBox(-2.7f, -6.4f, -9.4f, 3, 3, 3)
                            .texOffs(26, 32).addBox(-2.7f, 3.4f, -9.4f, 3, 3, 3)
                            .texOffs(26, 32).addBox(-2.7f, -6.4f, -2.6f, 3, 3, 3)
                            .texOffs(26, 32).addBox(-2.7f, 3.4f, -2.6f, 3, 3, 3)
                            .texOffs(42, 32).addBox(-2.5f, -2.5f, -7.0f, 1, 5, 5)
                            .texOffs(58, 32).addBox(-2.6f, -2.5f, -8.5f, 1, 1, 7),
                    PartPose.offset(-1.8f, 0, 1.0f));

            // Row 3 (y=64): page_l(1,10,8)@(0,64), page_r(1,10,8)@(22,64), page_m(1,10,8)@(44,64)
            b.addOrReplaceChild("left_page",
                    CubeListBuilder.create().texOffs(0, 64).addBox(0, -5, -8, 1, 10, 8),
                    PartPose.offset(1.0f, 0, 0.5f));
            b.addOrReplaceChild("right_page",
                    CubeListBuilder.create().texOffs(22, 64).addBox(-1, -5, -8, 1, 10, 8),
                    PartPose.offset(-1.0f, 0, 0.5f));
            b.addOrReplaceChild("mid_page",
                    CubeListBuilder.create().texOffs(44, 64).addBox(-0.5f, -5, -8, 1, 10, 8),
                    PartPose.offset(0, 0, 0.4f));

            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            book = root.getChild("book");
            leftCover = book.getChild("left_cover");
            rightCover = book.getChild("right_cover");
            leftPage = book.getChild("left_page");
            rightPage = book.getChild("right_page");
            midPage = book.getChild("mid_page");
            ribbonL = book.getChild("ribbon_l");
            ribbonR = book.getChild("ribbon_r");
            halo = book.getChild("halo");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(CastleMobEntities.ArcaneTome e, float s, float a, float age, float yaw, float pitch) {
            float open = e.openAmount();
            float flutter = Mth.sin(age * 0.25f) * 0.14f;
            book.y = 13f + Mth.sin(age * 0.12f) * 1.4f;
            book.xRot = 0.26f + pitch * Mth.DEG_TO_RAD * 0.45f;
            book.yRot = yaw * Mth.DEG_TO_RAD * 0.6f;
            leftCover.yRot = -0.28f - open * 1.05f;
            rightCover.yRot = 0.28f + open * 1.05f;
            leftPage.yRot = -0.14f - open * 0.80f - flutter;
            rightPage.yRot = 0.14f + open * 0.80f + flutter;
            midPage.yRot = Mth.sin(age * 0.19f) * (0.22f + open * 0.45f);
            ribbonL.xRot = 0.12f + Mth.sin(age * 0.16f) * 0.18f;
            ribbonR.xRot = 0.18f + Mth.cos(age * 0.15f) * 0.18f;
            halo.y = -9.8f + Mth.sin(age * 0.18f) * 0.7f;
            halo.yRot = age * 0.08f;
        }
    }

    // -----------------------------------------------------------------------
    // 4. AGRA (floating Gothic witch, sculpted 3D cascading long hair, wide crooked
    //    witch hat, laced corset & tiered robe, twisted black-branch crimson-orb staff)
    // -----------------------------------------------------------------------
    static final class AgraModel<T extends net.minecraft.world.entity.Mob & CastleMobEntities.CastleActionMob> extends HierarchicalModel<T> {
        private final ModelPart root, body, head, hairBack, hairTip, cloakBack;
        private final ModelPart rightArm, leftArm, rightForearm, leftForearm, staffOrb;

        AgraModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            // Row 1 (y=0): bodice(8,10,5)@(0,0), capelet(12,4,7)@(30,0), brooch(2,2,1)@(72,0),
            //              sash(9,2,6)@(82,0), stole(4,10,1)@(116,0), boot_tip(3,3,5)@(130,0), cloak(10,16,1)@(150,0)
            // Row 2 (y=32): skirt_up(10,6,8)@(0,32), skirt_lo(12,7,10)@(40,32)
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4, -10, -2.5f, 8, 10, 5)
                            .texOffs(30, 0).addBox(-6, -10.5f, -3.5f, 12, 4, 7)
                            .texOffs(72, 0).addBox(-1, -9.5f, -3.9f, 2, 2, 1)
                            .texOffs(82, 0).addBox(-4.5f, -1.5f, -3, 9, 2, 6)
                            .texOffs(116, 0).addBox(-2, 0, -4.6f, 4, 10, 1)
                            .texOffs(0, 32).addBox(-5, -0.2f, -4, 10, 6, 8)
                            .texOffs(40, 32).addBox(-6, 4.2f, -5, 12, 7, 10)
                            .texOffs(130, 0).addBox(-3.6f, 9.6f, -2.8f, 3, 3, 5)
                            .texOffs(130, 0).addBox(0.6f, 9.6f, -2.8f, 3, 3, 5),
                    PartPose.offset(0, 11.5f, 0));

            bodyDef.addOrReplaceChild("cloak_back",
                    CubeListBuilder.create().texOffs(150, 0).addBox(-5, 0, 0, 10, 16, 1),
                    PartPose.offsetAndRotation(0, -10.0f, 3.6f, 0.16f, 0, 0));

            // Row 3 (y=64): head(8,8,8)@(0,64), hair_crown(9,2,9)@(36,64), bangs(8,3,1)@(76,64),
            //               lock_front(2,13,3)@(98,64), lock_side(2,10,4)@(112,64),
            //               hair_back(9,12,3)@(128,64), hair_tip(8,10,2)@(156,64)
            // Row 4 (y=96): brim(15,2,15)@(0,96), hatband(9,2,9)@(64,96), hat_lo(8,5,8)@(104,96),
            //               hat_mid(6,6,6)@(140,96), hat_tip(4,6,4)@(168,96), hat_ribbon(2,8,1)@(188,96)
            var headDef = bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-4, -8, -4, 8, 8, 8)
                            // Sculpted 3D flowing long hair
                            .texOffs(36, 64).addBox(-4.5f, -8.8f, -4.5f, 9, 2, 9)
                            .texOffs(76, 64).addBox(-4, -8.0f, -4.5f, 8, 3, 1)
                            .texOffs(98, 64).addBox(-4.9f, -7.5f, -3.2f, 2, 13, 3)
                            .texOffs(98, 64).addBox(2.9f, -7.5f, -3.2f, 2, 13, 3)
                            .texOffs(112, 64).addBox(-4.8f, -7.5f, -0.5f, 2, 10, 4)
                            .texOffs(112, 64).addBox(2.8f, -7.5f, -0.5f, 2, 10, 4)
                            // Dramatic wide-brimmed Gothic witch hat
                            .texOffs(0, 96).addBox(-7.5f, -9.8f, -7.5f, 15, 2, 15)
                            .texOffs(64, 96).addBox(-4.5f, -11.5f, -4.5f, 9, 2, 9)
                            .texOffs(104, 96).addBox(-4, -15.2f, -4, 8, 5, 8),
                    PartPose.offset(0, -10.5f, 0));

            headDef.addOrReplaceChild("hat_tip",
                    CubeListBuilder.create()
                            .texOffs(140, 96).addBox(-3, -5.5f, -3, 6, 6, 6)
                            .texOffs(168, 96).addBox(-2, -10.8f, -1.5f, 4, 6, 4)
                            .texOffs(188, 96).addBox(2.8f, -1.0f, 1.8f, 2, 8, 1),
                    PartPose.offsetAndRotation(0, -14.8f, 0.4f, -0.32f, 0, 0.14f));

            var hBack = headDef.addOrReplaceChild("hair_back",
                    CubeListBuilder.create().texOffs(128, 64).addBox(-4.5f, 0, -0.8f, 9, 12, 3),
                    PartPose.offsetAndRotation(0, -7.8f, 3.2f, 0.10f, 0, 0));
            hBack.addOrReplaceChild("hair_tip",
                    CubeListBuilder.create().texOffs(156, 64).addBox(-4, 0, -0.5f, 8, 10, 2),
                    PartPose.offsetAndRotation(0, 11.2f, 0.2f, 0.12f, 0, 0));

            // Row 5 (y=128): u_sleeve(3,5,3)@(0,128), forearm(3,5,3)@(16,128), bell_cuff(5,5,5)@(32,128),
            //                staff_lo(2,16,2)@(56,128), staff_grip(3,4,3)@(68,128), staff_mid(2,10,2)@(84,128),
            //                staff_neck(2,6,2)@(96,128), prong_v(2,6,2)@(108,128), prong_h(3,2,2)@(120,128),
            //                cradle(4,2,2)@(134,128), orb(4,4,4)@(150,128)
            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var arm = bodyDef.addOrReplaceChild(side + "_arm",
                        CubeListBuilder.create().texOffs(0, 128).addBox(-1.5f, -1, -1.5f, 3, 5, 3),
                        PartPose.offset(s * 5.8f, -9.0f, 0));
                if (s < 0) {
                    var fa = arm.addOrReplaceChild("right_forearm",
                            CubeListBuilder.create()
                                    .texOffs(16, 128).addBox(-1.5f, 0, -1.5f, 3, 5, 3)
                                    .texOffs(32, 128).addBox(-2.5f, 2.5f, -2.5f, 5, 5, 5)
                                    // Gnarled twisted black-branch staff coiling around crimson orb
                                    .texOffs(56, 128).addBox(-1.0f, -4.0f, -4.5f, 2, 16, 2)
                                    .texOffs(68, 128).addBox(-1.5f, 2.0f, -5.0f, 3, 4, 3)
                                    .texOffs(84, 128).addBox(-1.4f, -13.0f, -4.8f, 2, 10, 2)
                                    .texOffs(96, 128).addBox(-0.6f, -18.0f, -4.2f, 2, 6, 2)
                                    .texOffs(134, 128).addBox(-2.0f, -18.5f, -5.2f, 4, 2, 2)
                                    .texOffs(108, 128).addBox(-3.2f, -22.5f, -4.5f, 2, 6, 2)
                                    .texOffs(120, 128).addBox(-3.0f, -24.2f, -4.5f, 3, 2, 2)
                                    .texOffs(108, 128).addBox(1.2f, -23.0f, -4.2f, 2, 6, 2)
                                    .texOffs(120, 128).addBox(0.0f, -24.6f, -4.4f, 3, 2, 2)
                                    .texOffs(108, 128).addBox(-1.0f, -23.5f, -2.3f, 2, 6, 2),
                            PartPose.offset(0, 4.2f, 0));
                    fa.addOrReplaceChild("staff_orb",
                            CubeListBuilder.create().texOffs(150, 128).addBox(-2, -2, -2, 4, 4, 4),
                            PartPose.offset(0, -21.2f, -4.2f));
                } else {
                    arm.addOrReplaceChild("left_forearm",
                            CubeListBuilder.create()
                                    .texOffs(16, 128).addBox(-1.5f, 0, -1.5f, 3, 5, 3)
                                    .texOffs(32, 128).addBox(-2.5f, 2.5f, -2.5f, 5, 5, 5),
                            PartPose.offset(0, 4.2f, 0));
                }
            }

            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            hairBack = head.getChild("hair_back");
            hairTip = hairBack.getChild("hair_tip");
            cloakBack = body.getChild("cloak_back");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightForearm = rightArm.getChild("right_forearm");
            leftForearm = leftArm.getChild("left_forearm");
            staffOrb = rightForearm.getChild("staff_orb");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(T e, float s, float a, float age, float yaw, float pitch) {
            int act = e.action();
            float p = act > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            float grand = (act == 2 || act == 3) ? p : 0f;
            float sway = Mth.sin(age * 0.09f);
            body.y = 11.5f + sway * 0.85f - grand * 0.9f;
            body.xRot = 0.05f + a * 0.08f - grand * 0.08f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD * 0.85f;
            hairBack.xRot = 0.12f + a * 0.25f + sway * 0.06f + grand * 0.18f;
            hairTip.xRot = 0.14f + Mth.cos(age * 0.11f) * 0.10f;
            cloakBack.xRot = 0.16f + a * 0.35f + Mth.sin(age * 0.12f) * 0.08f + grand * 0.20f;
            rightArm.xRot = -0.26f - p * (act == 3 ? 1.15f : 0.65f);
            rightArm.zRot = 0.08f + p * (act == 2 ? 0.32f : 0.12f);
            rightForearm.xRot = -0.20f - p * 0.22f;
            leftArm.xRot = -0.22f - p * (act >= 2 ? 1.15f : 0.65f);
            leftArm.zRot = -0.10f - p * (act == 2 ? 0.42f : 0.20f);
            leftForearm.xRot = -0.28f - p * 0.22f;
            staffOrb.yRot = age * (0.14f + grand * 0.26f);
        }
    }

    // -----------------------------------------------------------------------
    // 5. SATARAT (sleek small black cat w/ glowing yellow eyes & S-curve tail)
    // -----------------------------------------------------------------------
    static final class SataratModel<T extends net.minecraft.world.entity.Mob> extends HierarchicalModel<T> {
        private final ModelPart root, body, head, tail, fl, fr, bl, br;

        SataratModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 20).addBox(-3, -2.5f, -5.5f, 6, 5, 11),
                    PartPose.offset(0, 17, 0));
            bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-3, -4, -5, 6, 5, 5)
                            .texOffs(26, 0).addBox(-2.8f, -6.5f, -3, 2, 3, 1)
                            .texOffs(26, 0).addBox(0.8f, -6.5f, -3, 2, 3, 1)
                            .texOffs(36, 0).addBox(-2.5f, 0.5f, -4.5f, 5, 2, 5),
                    PartPose.offset(0, -1, -5));
            bodyDef.addOrReplaceChild("tail",
                    CubeListBuilder.create().texOffs(56, 20).addBox(-1, -10, -1, 2, 10, 2),
                    PartPose.offsetAndRotation(0, -1, 5.2f, -0.45f, 0, 0));
            base.addOrReplaceChild("fl", CubeListBuilder.create().texOffs(40, 20).addBox(-1, 0, -1, 2, 6, 2), PartPose.offset(-2, 18, -4));
            base.addOrReplaceChild("fr", CubeListBuilder.create().texOffs(40, 20).addBox(-1, 0, -1, 2, 6, 2), PartPose.offset(2, 18, -4));
            base.addOrReplaceChild("bl", CubeListBuilder.create().texOffs(40, 20).addBox(-1, 0, -1, 2, 6, 2), PartPose.offset(-2, 18, 4));
            base.addOrReplaceChild("br", CubeListBuilder.create().texOffs(40, 20).addBox(-1, 0, -1, 2, 6, 2), PartPose.offset(2, 18, 4));
            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            tail = body.getChild("tail");
            fl = root.getChild("fl");
            fr = root.getChild("fr");
            bl = root.getChild("bl");
            br = root.getChild("br");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(T e, float s, float a, float age, float yaw, float pitch) {
            float w = Mth.cos(s * 0.85f) * a;
            float pounce = 0f;
            float slash = 0f;
            if (e instanceof CastleMobEntities.CastleActionMob am) {
                if (am.action() == 3) pounce = Mth.sin(am.actionProgress() * Mth.PI);
                else if (am.action() == 1) slash = Mth.sin(am.actionProgress() * Mth.PI);
            }
            body.y = 17.0f + pounce * 1.4f - slash * 0.6f;
            body.xRot = pounce * -0.22f + slash * 0.16f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD - pounce * 0.18f;
            tail.zRot = Mth.sin(age * 0.18f) * 0.35f;
            tail.xRot = -0.45f + a * 0.25f + pounce * 0.45f;
            fl.xRot = w * 0.9f - pounce * 0.75f - slash * 0.65f;
            fr.xRot = -w * 0.9f - pounce * 0.75f + slash * 0.40f;
            bl.xRot = -w * 0.9f + pounce * 0.65f;
            br.xRot = w * 0.9f + pounce * 0.65f;
        }
    }

    // -----------------------------------------------------------------------
    // 6. GUAPAL (legless floating black Grim Reaper, hollow deep cathedral hood,
    //    6 staggered ragged floating cloak tatters, colossal purple-eye scythe)
    // -----------------------------------------------------------------------
    static final class GuapalModel<T extends net.minecraft.world.entity.Mob & CastleMobEntities.CastleActionMob> extends HierarchicalModel<T> {
        private final ModelPart root, body, head, hoodTail;
        private final ModelPart tFL, tFC, tFR, tBL, tBC, tBR;
        private final ModelPart rightArm, leftArm, rightForearm, leftForearm, scytheChain;

        GuapalModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            // Row 1 (y=0): torso(10,13,6)@(0,0), mantle(14,5,8)@(36,0), shawl(4,6,1)@(84,0),
            //              belt(10,2,7)@(98,0), wraith_core(7,5,4)@(136,0)
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-5, -13, -3, 10, 13, 6)
                            .texOffs(36, 0).addBox(-7, -13.5f, -4, 14, 5, 8)
                            .texOffs(84, 0).addBox(-5.2f, -9.2f, -4.3f, 4, 6, 1)
                            .texOffs(84, 0).addBox(1.2f, -9.2f, -4.3f, 4, 6, 1)
                            .texOffs(98, 0).addBox(-5, -2.0f, -3.5f, 10, 2, 7)
                            .texOffs(136, 0).addBox(-3.5f, 0, -2, 7, 5, 4),
                    PartPose.offset(0, 10.5f, 0));

            // Row 2 (y=32): 6 staggered legless floating cloak tatters
            tatterPart(bodyDef, "tatter_fl", 0, 32, 3, 10, -3.4f, -0.5f, -2.0f, -0.10f, 0.08f);
            tatterPart(bodyDef, "tatter_fc", 12, 32, 4, 12, 0.0f, -0.5f, -2.3f, -0.06f, 0.0f);
            tatterPart(bodyDef, "tatter_fr", 26, 32, 3, 9, 3.4f, -0.5f, -2.0f, -0.12f, -0.08f);
            tatterPart(bodyDef, "tatter_bl", 38, 32, 4, 15, -3.6f, -0.5f, 2.2f, 0.28f, 0.12f);
            tatterPart(bodyDef, "tatter_bc", 52, 32, 5, 17, 0.0f, -0.5f, 2.5f, 0.34f, 0.0f);
            tatterPart(bodyDef, "tatter_br", 68, 32, 4, 13, 3.6f, -0.5f, 2.2f, 0.24f, -0.12f);

            // Row 3 (y=64): hood_wall(2,10,10)@(0,64), hood_top(10,2,10)@(28,64), hood_back(10,10,3)@(72,64),
            //               hood_lip(12,3,3)@(102,64), void_face(7,8,6)@(136,64),
            //               hood_tail(7,6,8)@(166,64), hood_tip(4,4,6)@(200,64)
            var headDef = bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            // Hollow 3D deep cathedral hood walls framing recessed abyssal face
                            .texOffs(0, 64).addBox(-5.2f, -10, -5.2f, 2, 10, 10)
                            .texOffs(0, 64).addBox(3.2f, -10, -5.2f, 2, 10, 10)
                            .texOffs(28, 64).addBox(-5, -10.5f, -5.2f, 10, 2, 10)
                            .texOffs(72, 64).addBox(-5, -10, 2.2f, 10, 10, 3)
                            .texOffs(102, 64).addBox(-6, -10.8f, -6.5f, 12, 3, 3)
                            .texOffs(136, 64).addBox(-3.5f, -8.5f, -3.2f, 7, 8, 6),
                    PartPose.offset(0, -13.0f, 0));

            headDef.addOrReplaceChild("hood_tail",
                    CubeListBuilder.create()
                            .texOffs(166, 64).addBox(-3.0f, -2.0f, 0, 6, 4, 7)
                            .texOffs(200, 64).addBox(-1.5f, -1.2f, 5.5f, 3, 3, 5),
                    PartPose.offsetAndRotation(0, -8.8f, 3.8f, -0.78f, 0, 0));

            // Row 4 (y=96): u_sleeve(4,7,4)@(0,96), forearm(4,6,4)@(20,96), bell_sleeve(5,7,6)@(40,96),
            //               bone_claw(1,3,1)@(66,96)
            // Row 5 (y=128): shaft(2,34,2)@(0,128), pommel(3,4,3)@(14,128), eye_collar(5,6,4)@(30,128),
            //                blade_1(1,6,10)@(52,128), blade_2(1,5,9)@(78,128), blade_3(1,6,4)@(102,128),
            //                chain(1,8,1)@(116,128), chain_wt(2,2,2)@(126,128)
            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var arm = bodyDef.addOrReplaceChild(side + "_arm",
                        CubeListBuilder.create().texOffs(0, 96).addBox(-2, -1, -2, 4, 7, 4),
                        PartPose.offset(s * 7.4f, -11.0f, 0));
                var fa = arm.addOrReplaceChild(side + "_forearm",
                        CubeListBuilder.create()
                                .texOffs(20, 96).addBox(-2, 0, -2, 4, 6, 4)
                                .texOffs(40, 96).addBox(-2.5f, 2.2f, -3.0f, 5, 7, 6)
                                .texOffs(66, 96).addBox(-1.6f, 5.8f, -2.0f, 1, 3, 1)
                                .texOffs(66, 96).addBox(-0.4f, 6.2f, -2.3f, 1, 3, 1)
                                .texOffs(66, 96).addBox(0.8f, 5.8f, -2.0f, 1, 3, 1),
                        PartPose.offset(0, 5.5f, 0));
                if (s < 0) {
                    fa.addOrReplaceChild("scythe_shaft",
                            CubeListBuilder.create()
                                    .texOffs(0, 128).addBox(-1.0f, -19.0f, -4.2f, 2, 34, 2)
                                    .texOffs(14, 128).addBox(-1.5f, 14.2f, -4.7f, 3, 4, 3)
                                    // Ornate bracket housing the vivid glowing PURPLE EYE
                                    .texOffs(30, 128).addBox(-2.5f, -23.5f, -5.2f, 5, 6, 4)
                                    // Colossal 3-segment sweeping curved crescent blade
                                    .texOffs(52, 128).addBox(-0.5f, -23.0f, -14.2f, 1, 6, 10)
                                    .texOffs(78, 128).addBox(-0.5f, -20.2f, -21.2f, 1, 5, 9)
                                    .texOffs(102, 128).addBox(-0.5f, -16.4f, -24.2f, 1, 6, 4),
                            PartPose.ZERO);
                    fa.addOrReplaceChild("scythe_chain",
                            CubeListBuilder.create()
                                    .texOffs(116, 128).addBox(-0.5f, 0, -0.5f, 1, 8, 1)
                                    .texOffs(126, 128).addBox(-1.0f, 7.2f, -1.0f, 2, 2, 2),
                            PartPose.offset(0, -17.5f, -3.5f));
                }
            }

            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            hoodTail = head.getChild("hood_tail");
            tFL = body.getChild("tatter_fl");
            tFC = body.getChild("tatter_fc");
            tFR = body.getChild("tatter_fr");
            tBL = body.getChild("tatter_bl");
            tBC = body.getChild("tatter_bc");
            tBR = body.getChild("tatter_br");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightForearm = rightArm.getChild("right_forearm");
            leftForearm = leftArm.getChild("left_forearm");
            scytheChain = rightForearm.getChild("scythe_chain");
        }

        private static void tatterPart(net.minecraft.client.model.geom.builders.PartDefinition bodyDef,
                                       String name, int u, int v, int w, int h,
                                       float x, float y, float z, float xRot, float zRot) {
            bodyDef.addOrReplaceChild(name,
                    CubeListBuilder.create().texOffs(u, v).addBox(-w * 0.5f, 0, -0.5f, w, h, 1),
                    PartPose.offsetAndRotation(x, y, z, xRot, 0, zRot));
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(T e, float s, float a, float age, float yaw, float pitch) {
            int act = e.action();
            float atk = act > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            float cleave = act == 1 ? atk : 0f;
            float throwTwist = act == 2 ? atk : 0f;
            float blink = act == 3 ? atk : 0f;
            body.y = 10.5f + Mth.sin(age * 0.095f) * 1.1f;
            body.yRot = cleave * -0.42f + throwTwist * 0.36f;
            body.xRot = 0.12f + a * 0.22f + atk * 0.14f + blink * 0.16f;
            head.yRot = yaw * Mth.DEG_TO_RAD - body.yRot * 0.5f;
            head.xRot = pitch * Mth.DEG_TO_RAD * 0.7f - 0.08f;
            hoodTail.xRot = -0.78f + Mth.sin(age * 0.11f) * 0.08f;
            tFL.xRot = -0.10f + Mth.sin(age * 0.17f + 0.4f) * 0.14f;
            tFC.xRot = -0.06f + Mth.cos(age * 0.15f) * 0.16f;
            tFR.xRot = -0.12f + Mth.sin(age * 0.18f + 1.5f) * 0.14f;
            tBL.xRot = 0.28f + a * 0.25f + Mth.sin(age * 0.16f) * 0.18f;
            tBC.xRot = 0.34f + a * 0.28f + Mth.cos(age * 0.14f) * 0.22f;
            tBR.xRot = 0.24f + a * 0.25f + Mth.sin(age * 0.19f + 1.2f) * 0.18f;
            rightArm.xRot = -0.28f - cleave * 1.15f - throwTwist * 1.55f - blink * 1.35f;
            rightArm.zRot = 0.10f + cleave * 0.78f + throwTwist * 0.32f + blink * 0.48f;
            rightForearm.xRot = -0.24f - atk * 0.25f;
            leftArm.xRot = -0.20f - atk * 0.55f - blink * 0.50f;
            leftArm.zRot = -0.10f - blink * 0.35f;
            leftForearm.xRot = -0.30f;
            scytheChain.xRot = 0.12f + a * 0.35f + Mth.sin(age * 0.19f) * 0.20f;
            scytheChain.zRot = Mth.cos(age * 0.13f) * 0.16f;
        }
    }

    // -----------------------------------------------------------------------
    // 7. ABYSSAL DEMON (colossal horned archdemon, articulated fanged jaw,
    //    magma heart core, spiked bone ridges, 2-segment bat wings, spiked tail)
    // -----------------------------------------------------------------------
    static final class AbyssalDemonModel<T extends net.minecraft.world.entity.Mob & CastleMobEntities.CastleActionMob> extends HierarchicalModel<T> {
        private final ModelPart root, body, head, jaw, tailBase, tailTip;
        private final ModelPart leftWing, rightWing, leftWingTip, rightWingTip;
        private final ModelPart rightArm, leftArm, rightForearm, leftForearm;
        private final ModelPart rightLeg, leftLeg, rightShin, leftShin;

        AbyssalDemonModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();

            // Row 5 (y=128): thigh(6,8,6)@(0,128), shin(5,7,5)@(28,128), ankle(6,2,6)@(52,128), hoof(6,3,7)@(80,128)
            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var leg = base.addOrReplaceChild(side + "_leg",
                        CubeListBuilder.create().texOffs(0, 128).addBox(-3, -0.5f, -3, 6, 8, 6),
                        PartPose.offsetAndRotation(s * 4.4f, 9.0f, 0, -0.22f, 0, 0));
                leg.addOrReplaceChild(side + "_shin",
                        CubeListBuilder.create()
                                .texOffs(28, 128).addBox(-2.5f, 0, -2.5f, 5, 7, 5)
                                .texOffs(52, 128).addBox(-3, 4.2f, -3, 6, 2, 6)
                                .texOffs(80, 128).addBox(-3, 5.5f, -4.0f, 6, 3, 7),
                        PartPose.offsetAndRotation(0, 6.5f, 0.8f, 0.22f, 0, 0));
            }

            // Row 1 (y=0): chest(14,14,9)@(0,0), heart_core(6,6,2)@(52,0), pec(5,6,1)@(72,0),
            //              spine_spike(2,4,3)@(88,0), pelvis(11,6,7)@(102,0), belt(12,3,8)@(142,0),
            //              loin_f(5,7,1)@(186,0), sh_ridge(5,4,6)@(202,0)
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-7, -14, -4.5f, 14, 14, 9)
                            .texOffs(52, 0).addBox(-3, -10.5f, -5.3f, 6, 6, 2)
                            .texOffs(72, 0).addBox(-6.5f, -12.5f, -5.0f, 5, 6, 1)
                            .texOffs(72, 0).addBox(1.5f, -12.5f, -5.0f, 5, 6, 1)
                            .texOffs(88, 0).addBox(-1, -13.0f, 4.0f, 2, 4, 3)
                            .texOffs(88, 0).addBox(-1, -8.5f, 4.2f, 2, 4, 3)
                            .texOffs(88, 0).addBox(-1, -4.0f, 4.0f, 2, 4, 3)
                            .texOffs(102, 0).addBox(-5.5f, -1.5f, -3.5f, 11, 6, 7)
                            .texOffs(142, 0).addBox(-6, -1.0f, -4, 12, 3, 8)
                            .texOffs(186, 0).addBox(-2.5f, 1.5f, -4.3f, 5, 7, 1)
                            .texOffs(186, 0).addBox(-2.5f, 1.5f, 3.3f, 5, 7, 1)
                            .texOffs(202, 0).addBox(-9.3f, -15.8f, -3, 5, 4, 6)
                            .texOffs(202, 0).addBox(4.3f, -15.8f, -3, 5, 4, 6),
                    PartPose.offset(0, 9.0f, 0));

            // Row 2 (y=32): tail_b(3,3,8)@(0,32), tail_t(2,2,8)@(26,32), barb(5,1,5)@(50,32),
            //               u_arm(6,9,6)@(74,32), forearm(5,8,5)@(102,32), bracer(6,5,6)@(126,32),
            //               fist(6,4,6)@(154,32), d_claw(1,4,1)@(182,32), b_spike(2,3,2)@(192,32)
            var tBase = bodyDef.addOrReplaceChild("tail_base",
                    CubeListBuilder.create().texOffs(0, 32).addBox(-1.5f, -1.5f, 0, 3, 3, 8),
                    PartPose.offsetAndRotation(0, 1.0f, 3.8f, -0.45f, 0, 0));
            tBase.addOrReplaceChild("tail_tip",
                    CubeListBuilder.create()
                            .texOffs(26, 32).addBox(-1, -1, 0, 2, 2, 8)
                            .texOffs(50, 32).addBox(-2.5f, -0.5f, 7.0f, 5, 1, 5),
                    PartPose.offsetAndRotation(0, 0, 7.5f, 0.28f, 0, 0));

            // Row 3 (y=64): head(9,7,9)@(0,64), brow(10,2,4)@(40,64), ear(2,3,2)@(72,64),
            //               jaw(7,3,7)@(84,64), fang(1,2,1)@(116,64), horn_b(3,6,3)@(126,64), horn_t(2,8,2)@(142,64)
            var headDef = bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-4.5f, -8.5f, -4.5f, 9, 7, 9)
                            .texOffs(40, 64).addBox(-5, -6.8f, -5.2f, 10, 2, 4)
                            .texOffs(72, 64).addBox(-6.0f, -6.2f, -0.5f, 2, 3, 2)
                            .texOffs(72, 64).addBox(4.0f, -6.2f, -0.5f, 2, 3, 2),
                    PartPose.offset(0, -14.0f, -1.5f));
            headDef.addOrReplaceChild("jaw",
                    CubeListBuilder.create()
                            .texOffs(84, 64).addBox(-3.5f, 0, -4.5f, 7, 3, 7)
                            .texOffs(116, 64).addBox(-2.6f, -1.6f, -4.2f, 1, 2, 1)
                            .texOffs(116, 64).addBox(1.6f, -1.6f, -4.2f, 1, 2, 1),
                    PartPose.offset(0, -1.8f, -0.5f));
            for (int s : new int[]{-1, 1}) {
                var hb = headDef.addOrReplaceChild(s < 0 ? "horn_r" : "horn_l",
                        CubeListBuilder.create().texOffs(126, 64).addBox(-1.5f, -6, -1.5f, 3, 6, 3),
                        PartPose.offsetAndRotation(s * 4.5f, -7.2f, -0.5f, 0.25f, 0, s * 0.65f));
                hb.addOrReplaceChild(s < 0 ? "horn_rt" : "horn_lt",
                        CubeListBuilder.create().texOffs(142, 64).addBox(-1, -8, -1, 2, 8, 2),
                        PartPose.offsetAndRotation(0, -5.2f, 0, 0.55f, 0, -s * 0.35f));
            }

            // Row 4 (y=96): w_spar1(2,2,12)@(0,96), w_thumb(2,4,2)@(32,96), w_mem1(1,15,11)@(44,96),
            //               w_spar2(2,2,15)@(72,96), w_rib(1,14,2)@(110,96), w_mem2(1,16,14)@(120,96)
            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var w1 = bodyDef.addOrReplaceChild(side + "_wing",
                        CubeListBuilder.create()
                                .texOffs(0, 96).addBox(-1.0f, -8.0f, 0, 2, 2, 12)
                                .texOffs(32, 96).addBox(-1.0f, -11.5f, 9.5f, 2, 4, 2)
                                .texOffs(44, 96).addBox(s < 0 ? -1.0f : 0.0f, -6.5f, 0, 1, 15, 11),
                        PartPose.offsetAndRotation(s * 4.8f, -11.5f, 4.2f, 0.08f, s * 1.08f, -s * 0.22f));
                w1.addOrReplaceChild(side + "_wing_tip",
                        CubeListBuilder.create()
                                .texOffs(72, 96).addBox(-1.0f, -8.0f, 0, 2, 2, 15)
                                .texOffs(110, 96).addBox(-0.5f, -6.5f, 6.0f, 1, 14, 2)
                                .texOffs(120, 96).addBox(s < 0 ? -1.0f : 0.0f, -6.5f, 0, 1, 16, 14),
                        PartPose.offsetAndRotation(0, 0, 11.0f, 0, -s * 0.28f, 0));
            }

            // Huge muscular arms with spiked bracers & giant clawed fists
            for (int s : new int[]{-1, 1}) {
                String side = s < 0 ? "right" : "left";
                var arm = bodyDef.addOrReplaceChild(side + "_arm",
                        CubeListBuilder.create().texOffs(74, 32).addBox(-3, -1, -3, 6, 9, 6),
                        PartPose.offset(s * 10.0f, -12.0f, 0));
                arm.addOrReplaceChild(side + "_forearm",
                        CubeListBuilder.create()
                                .texOffs(102, 32).addBox(-2.5f, 0, -2.5f, 5, 8, 5)
                                .texOffs(126, 32).addBox(-3, 2.5f, -3, 6, 5, 6)
                                .texOffs(192, 32).addBox(s < 0 ? -4.5f : 2.5f, 3.0f, -1, 2, 3, 2)
                                .texOffs(154, 32).addBox(-3, 7.2f, -3, 6, 4, 6)
                                .texOffs(182, 32).addBox(-2.4f, 10.2f, -3.2f, 1, 4, 1)
                                .texOffs(182, 32).addBox(-0.5f, 10.6f, -3.6f, 1, 4, 1)
                                .texOffs(182, 32).addBox(1.4f, 10.2f, -3.2f, 1, 4, 1),
                        PartPose.offset(0, 7.5f, 0));
            }

            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            jaw = head.getChild("jaw");
            tailBase = body.getChild("tail_base");
            tailTip = tailBase.getChild("tail_tip");
            leftWing = body.getChild("left_wing");
            rightWing = body.getChild("right_wing");
            leftWingTip = leftWing.getChild("left_wing_tip");
            rightWingTip = rightWing.getChild("right_wing_tip");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightForearm = rightArm.getChild("right_forearm");
            leftForearm = leftArm.getChild("left_forearm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
            rightShin = rightLeg.getChild("right_shin");
            leftShin = leftLeg.getChild("left_shin");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(T e, float s, float a, float age, float yaw, float pitch) {
            int act = e.action();
            float w = Mth.cos(s * 0.5f) * a;
            float atk = act > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            float fissure = act == 2 ? atk : 0f;
            float leap = act == 3 ? atk : 0f;
            float flap = Mth.sin(age * 0.13f) * 0.20f;
            float flapLag = Mth.sin(age * 0.13f - 0.7f) * 0.16f;
            body.y = 9.0f + Mth.sin(age * 0.08f) * 0.30f - leap * 1.4f;
            body.xRot = 0.06f + atk * 0.18f + fissure * 0.26f - leap * 0.24f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            jaw.xRot = 0.12f + Mth.abs(Mth.sin(age * 0.10f)) * 0.10f + atk * 0.45f;
            rightLeg.xRot = -0.22f + w * 0.58f - leap * 0.35f;
            leftLeg.xRot = -0.22f - w * 0.58f - leap * 0.35f;
            rightShin.xRot = 0.22f + Math.max(0f, w) * 0.28f;
            leftShin.xRot = 0.22f + Math.max(0f, -w) * 0.28f;
            rightArm.xRot = -0.22f - w * 0.28f - atk * 1.40f - fissure * 0.45f;
            rightArm.zRot = 0.10f + leap * 0.58f + fissure * 0.18f;
            rightForearm.xRot = -0.28f - atk * 0.25f;
            leftArm.xRot = -0.22f + w * 0.28f - atk * 1.25f - fissure * 0.60f;
            leftArm.zRot = -0.10f - leap * 0.58f - fissure * 0.18f;
            leftForearm.xRot = -0.28f - atk * 0.25f;
            leftWing.yRot = 1.08f - flap - leap * 0.45f - fissure * 0.15f;
            rightWing.yRot = -1.08f + flap + leap * 0.45f + fissure * 0.15f;
            leftWingTip.yRot = -0.28f - flapLag;
            rightWingTip.yRot = 0.28f + flapLag;
            tailBase.yRot = Mth.sin(age * 0.18f) * 0.25f;
            tailTip.yRot = Mth.sin(age * 0.18f - 0.8f) * 0.35f;
        }
    }

    // -----------------------------------------------------------------------
    // Custom 3D first-person attack motions for Stage 2 Castle weapons
    // -----------------------------------------------------------------------
    static final int MOTION_NONE = 0;
    static final int MOTION_SCYTHE_CLEAVE = 1;
    static final int MOTION_SCYTHE_THROW = 2;
    static final int MOTION_SWORD_SLAM = 3;
    static final int MOTION_SWORD_PLUNGE = 4;
    static final int MOTION_STAFF_CAST = 5;
    static final int MOTION_FAN_SWEEP = 6;
    static final int MOTION_FAN_GUST = 7;
    static final int MOTION_GAUNTLET_PUNCH = 8;
    static final int MOTION_GAUNTLET_SLAM = 9;
    static final int MOTION_LIGHT_SLASH = 10;
    static final int MOTION_LIGHT_WAVE = 11;
    static final int MOTION_BELL_RING = 12;
    static final int MOTION_LANCE_THRUST = 13;

    private static int activeMotion = MOTION_NONE;
    private static long motionStartTick = -1000;
    private static int motionDuration = 1;

    static void triggerMotion(int kind, int durationTicks) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null) return;
        activeMotion = kind;
        motionStartTick = player.level().getGameTime();
        motionDuration = Math.max(1, durationTicks);
    }

    static Object createWeaponHandExtension() {
        return new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            @Override public boolean applyForgeHandTransform(
                    PoseStack stack,
                    net.minecraft.client.player.LocalPlayer player,
                    net.minecraft.world.entity.HumanoidArm arm,
                    net.minecraft.world.item.ItemStack item,
                    float partialTick,
                    float equipProcess,
                    float swingProcess) {
                int side = arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
                long now = player.level().getGameTime();
                float elapsed = (now - motionStartTick) + partialTick;
                if (activeMotion != MOTION_NONE && elapsed >= motionDuration) {
                    activeMotion = MOTION_NONE;
                }
                // Base vanilla hand anchor (keeps JSON firstperson display transforms crisp when idle)
                stack.translate(side * 0.56f, -0.52f + equipProcess * -0.6f, -0.72f);

                if (activeMotion == MOTION_NONE || arm != player.getMainArm()) {
                    return true;
                }
                float t = Mth.clamp(elapsed / motionDuration, 0f, 1f);
                boolean isScythe = item.is(CastleMobs.GUAPAL_SCYTHE.get());
                boolean isSword = item.is(CastleMobs.DEMON_HEART_GREATSWORD.get());
                boolean isStaff = item.is(CastleMobs.AGRA_STAFF.get()) || item.is(LawTempleAngelGear.ANGELIC_STAFF.get());
                boolean isFan = item.is(CastleMobs.CRIMSON_WING_FAN.get());
                boolean isGauntlet = item.is(StoneCave.CRYSTAL_GOLEM_GAUNTLET.get());
                boolean isLightSword = item.is(LawTempleContent.SWORD_OF_LIGHT.get());
                boolean isBell = item.is(LawTempleContent.JUDGMENT_BELL.get());
                boolean isLance = item.is(LawTempleAngelGear.ANGELIC_LANCE.get());

                if (isScythe && activeMotion == MOTION_SCYTHE_CLEAVE) {
                    // Horizontal 3D reaper cleave: grounded hilt pivot, angled arc sweeping right -> left
                    float p = t < 0.25f ? -(t / 0.25f) : (t < 0.62f ? Mth.lerp((t - 0.25f) / 0.37f, -1f, 1f) : Mth.lerp((t - 0.62f) / 0.38f, 1f, 0f));
                    float env = t < 0.25f ? (t / 0.25f) : (t < 0.65f ? 1f : (1f - (t - 0.65f) / 0.35f));
                    stack.translate(side * (-0.28f * p - 0.12f * env), 0.18f * env - 0.04f * Math.abs(p), -0.18f * env);
                    stack.mulPose(Axis.YP.rotationDegrees(side * (54f * p)));
                    stack.mulPose(Axis.ZP.rotationDegrees(side * (62f * env)));
                    stack.mulPose(Axis.XP.rotationDegrees(-28f * env));
                } else if (isScythe && activeMotion == MOTION_SCYTHE_THROW) {
                    // Crisp horizontal disc-throw flick forward
                    float arc = Mth.sin(t * Mth.PI);
                    stack.translate(side * (-0.14f * arc), 0.06f * arc, -0.24f * arc);
                    stack.mulPose(Axis.ZP.rotationDegrees(side * (58f * arc)));
                    stack.mulPose(Axis.YP.rotationDegrees(side * (42f * arc)));
                } else if (isSword && activeMotion == MOTION_SWORD_SLAM) {
                    // Colossal overhead vertical slam: restrained hilt pivot, crisp forward strike
                    if (t < 0.30f) {
                        float u = t / 0.30f;
                        float e = u * u;
                        stack.translate(side * 0.03f * e, 0.30f * e, 0.08f * e);
                        stack.mulPose(Axis.XP.rotationDegrees(32f * e));
                    } else if (t < 0.56f) {
                        float u = (t - 0.30f) / 0.26f;
                        float e = u * u;
                        stack.translate(side * (-0.06f * e), Mth.lerp(e, 0.30f, -0.24f), Mth.lerp(e, 0.08f, -0.26f));
                        stack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(e, 32f, -72f)));
                    } else {
                        float u = (t - 0.56f) / 0.44f;
                        float e = 1f - (1f - u) * (1f - u);
                        stack.translate(side * (-0.06f * (1f - e)), Mth.lerp(e, -0.24f, 0f), Mth.lerp(e, -0.26f, 0f));
                        stack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(e, -72f, 0f)));
                    }
                } else if (isSword && activeMotion == MOTION_SWORD_PLUNGE) {
                    // Reverse-grip downward earth plunge with subtle seismic shake at bottom
                    if (t < 0.28f) {
                        float u = t / 0.28f;
                        stack.translate(side * (-0.16f * u), 0.28f * u, -0.14f * u);
                        stack.mulPose(Axis.XP.rotationDegrees(-142f * u));
                    } else if (t < 0.52f) {
                        float u = (t - 0.28f) / 0.24f;
                        stack.translate(side * -0.16f, Mth.lerp(u * u, 0.28f, -0.34f), -0.22f);
                        stack.mulPose(Axis.XP.rotationDegrees(-148f));
                    } else if (t < 0.72f) {
                        float shake = Mth.sin((t - 0.52f) * 65f) * 0.020f;
                        stack.translate(side * -0.16f + shake, -0.34f + shake * 0.5f, -0.22f);
                        stack.mulPose(Axis.XP.rotationDegrees(-148f));
                    } else {
                        float u = (t - 0.72f) / 0.28f;
                        float e = 1f - (1f - u) * (1f - u);
                        stack.translate(side * (-0.16f * (1f - e)), Mth.lerp(e, -0.34f, 0f), Mth.lerp(e, -0.22f, 0f));
                        stack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(e, -148f, 0f)));
                    }
                } else if (isStaff && activeMotion == MOTION_STAFF_CAST) {
                    // Crisp forward arcane thrust recoil
                    float arc = Mth.sin(t * Mth.PI);
                    stack.translate(side * (-0.06f * arc), 0.08f * arc, -0.26f * arc);
                    stack.mulPose(Axis.XP.rotationDegrees(-24f * arc));
                } else if (isFan && activeMotion == MOTION_FAN_SWEEP) {
                    // Graceful horizontal war-fan crescent slash
                    float p = t < 0.25f ? -(t / 0.25f) : (t < 0.65f ? Mth.lerp((t - 0.25f) / 0.40f, -1f, 1f) : Mth.lerp((t - 0.65f) / 0.35f, 1f, 0f));
                    float env = Mth.sin(t * Mth.PI);
                    stack.translate(side * (-0.26f * p - 0.06f * env), 0.12f * env, -0.18f * env);
                    stack.mulPose(Axis.YP.rotationDegrees(side * (64f * p)));
                    stack.mulPose(Axis.ZP.rotationDegrees(side * (36f * env)));
                } else if (isFan && activeMotion == MOTION_FAN_GUST) {
                    // Dramatic sweeping gale-fan flourish forward + upward lift
                    float env = Mth.sin(t * Mth.PI);
                    stack.translate(side * (-0.18f * env), 0.20f * env, -0.24f * env);
                    stack.mulPose(Axis.XP.rotationDegrees(-34f * env));
                    stack.mulPose(Axis.YP.rotationDegrees(side * (42f * env)));
                } else if (isLance && activeMotion == MOTION_LANCE_THRUST) {
                    // Crisp forward horizontal lance lunge thrust
                    float thrust = t < 0.25f ? -(t / 0.25f) * 0.3f
                            : (t < 0.55f ? Mth.lerp((t - 0.25f) / 0.30f, -0.3f, 1.0f)
                            : Mth.lerp((t - 0.55f) / 0.45f, 1.0f, 0.0f));
                    stack.translate(side * (-0.06f * Math.max(0f, thrust)), 0.05f * thrust, -0.34f * thrust);
                    stack.mulPose(Axis.XP.rotationDegrees(-28f * Math.max(0f, thrust)));
                } else if (isBell && activeMotion == MOTION_BELL_RING) {
                    // Rhythmic ceremonial handbell chime shake
                    float env = Mth.sin(t * Mth.PI);
                    float shake = Mth.sin(t * Mth.PI * 5.0f) * env;
                    stack.translate(side * (-0.06f * env), 0.14f * env, -0.14f * env);
                    stack.mulPose(Axis.ZP.rotationDegrees(side * (24f * shake)));
                    stack.mulPose(Axis.XP.rotationDegrees(-16f * env + 10f * shake));
                } else if (isLightSword && activeMotion == MOTION_LIGHT_SLASH) {
                    // Crisp vertical radiant slash matching Sword of Light's tall vertical blade orientation
                    if (t < 0.25f) {
                        float u = t / 0.25f;
                        stack.translate(side * 0.04f * u, 0.24f * u, 0.05f * u);
                        stack.mulPose(Axis.XP.rotationDegrees(26f * u));
                    } else if (t < 0.58f) {
                        float u = (t - 0.25f) / 0.33f;
                        float e = u * u;
                        stack.translate(side * (-0.12f * e), Mth.lerp(e, 0.24f, -0.22f), Mth.lerp(e, 0.05f, -0.24f));
                        stack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(e, 26f, -64f)));
                    } else {
                        float u = (t - 0.58f) / 0.42f;
                        float e = 1f - (1f - u) * (1f - u);
                        stack.translate(side * (-0.12f * (1f - e)), Mth.lerp(e, -0.22f, 0f), Mth.lerp(e, -0.24f, 0f));
                        stack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(e, -64f, 0f)));
                    }
                } else if (isLightSword && activeMotion == MOTION_LIGHT_WAVE) {
                    // Radiant raised sword release sending the golden Order crescent wave forward
                    float arc = Mth.sin(t * Mth.PI);
                    stack.translate(side * (-0.08f * arc), 0.26f * arc, -0.26f * arc);
                    stack.mulPose(Axis.XP.rotationDegrees(-42f * arc));
                } else if (isGauntlet && activeMotion == MOTION_GAUNTLET_PUNCH) {
                    // Heavy colossal crystal fist jab: brief pullback -> explosive forward punch -> smooth return
                    float thrust = t < 0.25f ? -(t / 0.25f) * 0.45f
                            : (t < 0.52f ? Mth.lerp((t - 0.25f) / 0.27f, -0.45f, 1.0f)
                            : Mth.lerp((t - 0.52f) / 0.48f, 1.0f, 0.0f));
                    float twist = Math.max(0f, thrust);
                    stack.translate(side * (-0.14f * twist), 0.04f * twist, -0.34f * thrust);
                    stack.mulPose(Axis.XP.rotationDegrees(-18f * thrust));
                    stack.mulPose(Axis.ZP.rotationDegrees(side * (26f * twist)));
                    stack.mulPose(Axis.YP.rotationDegrees(side * (16f * twist)));
                } else if (isGauntlet && activeMotion == MOTION_GAUNTLET_SLAM) {
                    // High windup overhead -> crushing ground slam with impact tremor
                    if (t < 0.30f) {
                        float u = t / 0.30f;
                        float e = u * u;
                        stack.translate(side * (-0.06f * e), 0.32f * e, 0.08f * e);
                        stack.mulPose(Axis.XP.rotationDegrees(38f * e));
                        stack.mulPose(Axis.ZP.rotationDegrees(side * (16f * e)));
                    } else if (t < 0.54f) {
                        float u = (t - 0.30f) / 0.24f;
                        float e = u * u;
                        stack.translate(side * (-0.14f * e), Mth.lerp(e, 0.32f, -0.30f), Mth.lerp(e, 0.08f, -0.28f));
                        stack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(e, 38f, -76f)));
                    } else if (t < 0.72f) {
                        float shake = Mth.sin((t - 0.54f) * 70f) * 0.022f;
                        stack.translate(side * -0.14f + shake, -0.30f + shake * 0.5f, -0.28f);
                        stack.mulPose(Axis.XP.rotationDegrees(-76f));
                    } else {
                        float u = (t - 0.72f) / 0.28f;
                        float e = 1f - (1f - u) * (1f - u);
                        stack.translate(side * (-0.14f * (1f - e)), Mth.lerp(e, -0.30f, 0f), Mth.lerp(e, -0.28f, 0f));
                        stack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(e, -76f, 0f)));
                    }
                }
                return true;
            }
        };
    }

    // -----------------------------------------------------------------------
    // Custom emissive projectile renderer (spinning 3D purple-eye scythe, daggers, orbs)
    // -----------------------------------------------------------------------
    static final class CastleProjectileRenderer extends EntityRenderer<CastleProjectile> {
        private static final ResourceLocation VFX_TEX = HereticForest.id("textures/entity/vfx_glow.png");

        CastleProjectileRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
        @Override public ResourceLocation getTextureLocation(CastleProjectile e) { return VFX_TEX; }

        @Override public void render(CastleProjectile e, float yaw, float partial, PoseStack stack,
                                       MultiBufferSource buffer, int light) {
            float age = e.tickCount + partial;
            stack.pushPose();
            stack.translate(0, 0.28, 0);
            int k = e.kind();
            if (k == CastleProjectile.KIND_BLOOD_ORB) {
                var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                float pulse = 0.92f + 0.14f * Mth.sin(age * 0.55f);
                // Multi-layer glowing crimson blood orb + orbiting droplets
                stack.pushPose();
                stack.mulPose(Axis.YP.rotationDegrees(age * 8f));
                stack.mulPose(Axis.XP.rotationDegrees(age * 5f));
                drawProjCube(vc, stack.last().pose(), stack.last().normal(), 0.24f * pulse, 255, 196, 206, 255);
                drawProjCube(vc, stack.last().pose(), stack.last().normal(), 0.40f * pulse, 224, 16, 44, 210);
                drawProjCube(vc, stack.last().pose(), stack.last().normal(), 0.54f * pulse, 118, 6, 22, 130);
                stack.popPose();
                for (int i = 0; i < 4; i++) {
                    double ang = age * 0.28 + i * (Math.PI * 0.5);
                    stack.pushPose();
                    stack.translate(Math.cos(ang) * 0.62, Math.sin(ang * 1.4) * 0.22, Math.sin(ang) * 0.62);
                    drawProjCube(vc, stack.last().pose(), stack.last().normal(), 0.09f, 255, 42, 72, 235);
                    stack.popPose();
                }
            } else if (k == CastleProjectile.KIND_RED_DEVIL_SPEAR) {
                // Colossal blazing 3D Red Devil spear flying straight along velocity + shock cone!
                var vel = e.getDeltaMovement();
                float hLen = (float) vel.horizontalDistance();
                float rotY = (float) Math.toDegrees(Math.atan2(vel.x, vel.z));
                float rotX = (float) Math.toDegrees(Math.atan2(vel.y, hLen));
                stack.mulPose(Axis.YP.rotationDegrees(rotY));
                stack.mulPose(Axis.XP.rotationDegrees(-rotX));
                var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                var m = stack.last().pose();
                var n = stack.last().normal();
                // Long dark-crimson shaft (-1.9 .. +1.25)
                triQuad(vc, m, n, -0.075f, 0f, -1.9f, 0.075f, 0f, -1.9f, 0.075f, 0f, 1.25f, -0.075f, 0f, 1.25f,
                        112, 8, 24, 245, 255, 54, 82, 255);
                triQuad(vc, m, n, 0f, -0.075f, -1.9f, 0f, 0.075f, -1.9f, 0f, 0.075f, 1.25f, 0f, -0.075f, 1.25f,
                        148, 12, 32, 245, 255, 76, 102, 255);
                // Twin curved devil-horn crossguard
                for (float side : new float[]{-1f, 1f}) {
                    triQuad(vc, m, n, 0f, 0f, 0.85f, side * 0.56f, 0f, 0.92f, side * 0.72f, 0f, 1.38f, side * 0.14f, 0f, 1.15f,
                            232, 26, 52, 248, 255, 204, 124, 255);
                }
                // Blazing ruby core gem
                stack.pushPose();
                stack.translate(0f, 0f, 1.10f);
                drawProjCube(vc, stack.last().pose(), stack.last().normal(), 0.22f, 255, 212, 224, 255);
                stack.popPose();
                // Barbed colossal crimson crystal spearhead (+1.10 .. +2.75)
                triQuad(vc, m, n, -0.32f, 0f, 1.15f, 0.32f, 0f, 1.15f, 0f, 0f, 2.75f, 0f, 0f, 2.75f,
                        236, 18, 48, 250, 255, 228, 234, 255);
                triQuad(vc, m, n, 0f, -0.26f, 1.15f, 0f, 0.26f, 1.15f, 0f, 0f, 2.75f, 0f, 0f, 2.75f,
                        255, 36, 68, 245, 255, 228, 234, 255);
                // Supersonic crimson shock-ring cone trailing behind head
                for (int arm = 0; arm < 8; arm++) {
                    stack.pushPose();
                    stack.mulPose(Axis.ZP.rotationDegrees(arm * 45f + age * 26f));
                    var rm = stack.last().pose();
                    var rn = stack.last().normal();
                    triQuad(vc, rm, rn, 0.20f, 0f, 1.35f, 0.72f, 0f, -0.25f, 0.42f, 0f, -0.45f, 0.14f, 0f, 1.10f,
                            255, 42, 72, 165, 255, 196, 208, 225);
                    stack.popPose();
                }
            } else if (k == CastleProjectile.KIND_DEMON_LORD_SPEAR) {
                // Actual 3D Demon Lord's Spear model oriented straight along flight/impale axis
                boolean embedded = e.embeddedTargetId() >= 0;
                float rotY = e.spearYaw();
                float rotX = e.spearPitch();
                stack.mulPose(Axis.YP.rotationDegrees(rotY));
                stack.mulPose(Axis.XP.rotationDegrees(-rotX));

                stack.pushPose();
                // Align item Y+ spear tip along forward +Z flight axis
                stack.mulPose(Axis.XP.rotationDegrees(90f));
                stack.translate(0.0, embedded ? 0.25 : 0.0, 0.0);
                stack.scale(1.42f, 1.42f, 1.42f);
                var mc = net.minecraft.client.Minecraft.getInstance();
                mc.getItemRenderer().renderStatic(
                        new net.minecraft.world.item.ItemStack(CastleMobs.DEMON_LORD_SPEAR.get()),
                        net.minecraft.world.item.ItemDisplayContext.FIXED,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        stack, buffer, e.level(), e.getId());
                stack.popPose();

                var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                if (!embedded) {
                    // Flying: blazing 8-fin crimson-gold supersonic shock cone + glowing comet tail
                    for (int arm = 0; arm < 8; arm++) {
                        stack.pushPose();
                        stack.mulPose(Axis.ZP.rotationDegrees(arm * 45f + age * 28f));
                        var rm = stack.last().pose();
                        var rn = stack.last().normal();
                        triQuad(vc, rm, rn, 0.16f, 0f, 1.25f, 0.68f, 0f, -0.35f, 0.36f, 0f, -0.58f, 0.12f, 0f, 0.95f,
                                255, 38, 72, 165, 255, 214, 142, 235);
                        stack.popPose();
                    }
                    var tm = stack.last().pose();
                    var tn = stack.last().normal();
                    triQuad(vc, tm, tn, -0.10f, 0f, -2.55f, 0.10f, 0f, -2.55f, 0.03f, 0f, -0.35f, -0.03f, 0f, -0.35f,
                            255, 16, 44, 24, 255, 198, 128, 200);
                } else {
                    // Embedded: rotating crimson-gold blood seal pulsing harder with each tick (1..3)
                    int pLevel = Math.min(3, e.embedPulse() + 1);
                    float pulse = 0.85f + 0.22f * pLevel + 0.16f * Mth.sin(age * 0.45f);
                    stack.pushPose();
                    stack.translate(0.0, 0.0, -0.15);
                    stack.mulPose(Axis.ZP.rotationDegrees(age * 16f));
                    float rr = 0.72f * pulse;
                    for (int i = 0; i < 6; i++) {
                        stack.pushPose();
                        stack.mulPose(Axis.ZP.rotationDegrees(i * 60f));
                        var rm = stack.last().pose();
                        var rn = stack.last().normal();
                        triQuad(vc, rm, rn, -0.08f, rr, 0f, 0.08f, rr, 0f, 0.05f, rr * 1.25f, 0f, -0.05f, rr * 1.25f, 0f,
                                255, 32, 62, 210, 255, 224, 148, 240);
                        stack.popPose();
                    }
                    stack.popPose();
                }
            } else if (k == CastleProjectile.KIND_VAMPIRE_SWORD) {
                // Sleek glowing crimson-light 3D Gothic sword launching from overhead magic circles
                var vel = e.getDeltaMovement();
                float hLen = (float) vel.horizontalDistance();
                float rotY = (float) Math.toDegrees(Math.atan2(vel.x, vel.z));
                float rotX = (float) Math.toDegrees(Math.atan2(vel.y, hLen));
                stack.mulPose(Axis.YP.rotationDegrees(rotY));
                stack.mulPose(Axis.XP.rotationDegrees(-rotX));
                stack.mulPose(Axis.ZP.rotationDegrees(age * 4.5f));
                var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                var m = stack.last().pose();
                var n = stack.last().normal();
                // 1) Radiant translucent scarlet outer aura blade (-0.65 .. +1.55)
                triQuad(vc, m, n, -0.18f, 0f, -0.55f, 0.18f, 0f, -0.55f, 0.08f, 0f, 1.15f, -0.08f, 0f, 1.15f,
                        235, 16, 48, 205, 255, 62, 92, 220);
                triQuad(vc, m, n, -0.08f, 0f, 1.15f, 0.08f, 0f, 1.15f, 0f, 0f, 1.62f, 0f, 0f, 1.62f,
                        255, 62, 92, 220, 255, 232, 238, 255);
                triQuad(vc, m, n, 0f, -0.13f, -0.55f, 0f, 0.13f, -0.55f, 0f, 0.05f, 1.15f, 0f, -0.05f, 1.15f,
                        215, 14, 44, 185, 255, 86, 112, 210);
                triQuad(vc, m, n, 0f, -0.05f, 1.15f, 0f, 0.05f, 1.15f, 0f, 0f, 1.62f, 0f, 0f, 1.62f,
                        255, 86, 112, 210, 255, 240, 244, 255);
                // 2) Crisp white-pink luminous inner diamond spine
                triQuad(vc, m, n, -0.055f, 0f, -0.52f, 0.055f, 0f, -0.52f, 0f, 0f, 1.56f, 0f, 0f, 1.56f,
                        255, 168, 184, 255, 255, 248, 250, 255);
                triQuad(vc, m, n, 0f, -0.045f, -0.52f, 0f, 0.045f, -0.52f, 0f, 0f, 1.56f, 0f, 0f, 1.56f,
                        255, 186, 198, 255, 255, 252, 254, 255);
                // 3) Gothic bat-wing swept crimson-gold crossguard (-0.58 .. -0.35)
                for (float side : new float[]{-1f, 1f}) {
                    triQuad(vc, m, n, 0f, 0f, -0.56f, side * 0.42f, 0f, -0.44f, side * 0.48f, 0f, -0.26f, side * 0.12f, 0f, -0.38f,
                            245, 200, 128, 250, 255, 42, 74, 238);
                }
                // 4) Glowing hilt & ruby pommel (-1.05 .. -0.55)
                triQuad(vc, m, n, -0.04f, 0f, -1.02f, 0.04f, 0f, -1.02f, 0.04f, 0f, -0.54f, -0.04f, 0f, -0.54f,
                        148, 12, 34, 240, 255, 182, 118, 255);
                stack.pushPose();
                stack.translate(0f, 0f, -1.04f);
                drawProjCube(vc, stack.last().pose(), stack.last().normal(), 0.085f, 255, 62, 92, 250);
                stack.popPose();
                // 5) Trailing crimson energy ribbon behind pommel
                triQuad(vc, m, n, -0.07f, 0f, -1.85f, 0.07f, 0f, -1.85f, 0.02f, 0f, -0.60f, -0.02f, 0f, -0.60f,
                        255, 14, 44, 25, 255, 88, 114, 185);
            } else if (k == CastleProjectile.KIND_REAPER_SCYTHE) {
                // Horizontal spinning 3D Reaper's Scythe model + glowing purple crescent energy ring!
                stack.mulPose(Axis.YP.rotationDegrees(age * (e.wallPiercing() ? 44f : 36f)));
                float modelScale = e.wallPiercing() ? 1.55f : 1.05f;
                stack.pushPose();
                stack.scale(modelScale, modelScale, modelScale);
                stack.mulPose(Axis.XP.rotationDegrees(90f));
                var mc = net.minecraft.client.Minecraft.getInstance();
                mc.getItemRenderer().renderStatic(
                        new net.minecraft.world.item.ItemStack(CastleMobs.GUAPAL_SCYTHE.get()),
                        net.minecraft.world.item.ItemDisplayContext.FIXED,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        stack, buffer, e.level(), e.getId());
                stack.popPose();

                // Emissive violet vortex ring halo around spinning scythe
                var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                float r = e.wallPiercing() ? 1.45f : 0.98f;
                for (int arm = 0; arm < 2; arm++) {
                    stack.pushPose();
                    stack.mulPose(Axis.YP.rotationDegrees(arm * 180f));
                    var m = stack.last().pose();
                    var n = stack.last().normal();
                    quad(vc, m, n, -r, 0f, -0.22f, r, 0f, 0.22f, 185, 55, 255, 195);
                    quad(vc, m, n, r * 0.35f, 0f, -r * 0.55f, r * 1.05f, 0f, 0.14f, 232, 168, 255, 235);
                    stack.popPose();
                }
            } else if (k == CastleProjectile.KIND_DARK_SLASH || k == CastleProjectile.KIND_LIGHT_WAVE) {
                    boolean isLight = k == CastleProjectile.KIND_LIGHT_WAVE;
                    var vel = e.getDeltaMovement();
                    float hLen = (float) vel.horizontalDistance();
                    float rotY = (float) Math.toDegrees(Math.atan2(vel.x, vel.z));
                    float rotX = (float) Math.toDegrees(Math.atan2(vel.y, hLen));
                    stack.mulPose(Axis.YP.rotationDegrees(rotY));
                    stack.mulPose(Axis.XP.rotationDegrees(-rotX));
                    stack.mulPose(Axis.ZP.rotationDegrees(isLight ? -6f : -14f));
                    var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                    var m = stack.last().pose();
                    var n = stack.last().normal();
                    int segs = 12;
                    float rOuter = isLight ? 1.85f : 1.45f;
                    float halfArc = 1.15f;
                    int r0 = isLight ? 245 : 118, g0 = isLight ? 202 : 22, b0 = isLight ? 84 : 92;
                    int r1 = isLight ? 255 : 232, g1 = isLight ? 244 : 66, b1 = isLight ? 168 : 178;
                    int rc = isLight ? 255 : 255, gc = isLight ? 255 : 224, bc = isLight ? 245 : 246;
                    for (int i = 0; i < segs; i++) {
                        float t0 = (float) i / segs;
                        float t1 = (float) (i + 1) / segs;
                        float a0 = Mth.lerp(t0, -halfArc, halfArc);
                        float a1 = Mth.lerp(t1, -halfArc, halfArc);
                        float w0 = 0.58f * Mth.sin(t0 * Mth.PI);
                        float w1 = 0.58f * Mth.sin(t1 * Mth.PI);
                        float x0o = Mth.sin(a0) * rOuter, z0o = Mth.cos(a0) * rOuter - rOuter * 0.55f;
                        float x1o = Mth.sin(a1) * rOuter, z1o = Mth.cos(a1) * rOuter - rOuter * 0.55f;
                        float x0i = Mth.sin(a0) * (rOuter - w0), z0i = Mth.cos(a0) * (rOuter - w0) - rOuter * 0.55f;
                        float x1i = Mth.sin(a1) * (rOuter - w1), z1i = Mth.cos(a1) * (rOuter - w1) - rOuter * 0.55f;
                        vc.vertex(m, x0i, -0.02f, z0i).color(r0, g0, b0, 200).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                        vc.vertex(m, x1i, -0.02f, z1i).color(r0, g0, b0, 200).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                        vc.vertex(m, x1o, 0.02f, z1o).color(r1, g1, b1, 242).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                        vc.vertex(m, x0o, 0.02f, z0o).color(r1, g1, b1, 242).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                        float x0c = Mth.sin(a0) * (rOuter - w0 * 0.28f), z0c = Mth.cos(a0) * (rOuter - w0 * 0.28f) - rOuter * 0.55f;
                        float x1c = Mth.sin(a1) * (rOuter - w1 * 0.28f), z1c = Mth.cos(a1) * (rOuter - w1 * 0.28f) - rOuter * 0.55f;
                        vc.vertex(m, x0c, 0.04f, z0c).color(r1, g1, b1, 248).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                        vc.vertex(m, x1c, 0.04f, z1c).color(r1, g1, b1, 248).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                        vc.vertex(m, x1o, 0.05f, z1o).color(rc, gc, bc, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                        vc.vertex(m, x0o, 0.05f, z0o).color(rc, gc, bc, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                    }
                } else if (k == CastleProjectile.KIND_LAW_ORB) {
                    var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                    float size = 0.44f;
                    stack.mulPose(entityRenderDispatcher.cameraOrientation());
                    stack.mulPose(Axis.YP.rotationDegrees(180f));
                    var m = stack.last().pose();
                    var n = stack.last().normal();
                    vc.vertex(m, -size, -size, 0).color(250, 214, 98, 220).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                    vc.vertex(m, size, -size, 0).color(178, 238, 255, 220).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                    vc.vertex(m, size, size, 0).color(255, 253, 240, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                    vc.vertex(m, -size, size, 0).color(255, 253, 240, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                } else if (k == CastleProjectile.KIND_FEATHER_BLADE) {
                // Sleek glowing crimson-gold feathered blade dart
                var vel = e.getDeltaMovement();
                float hLen = (float) vel.horizontalDistance();
                float rotY = (float) Math.toDegrees(Math.atan2(vel.x, vel.z));
                float rotX = (float) Math.toDegrees(Math.atan2(vel.y, hLen));
                stack.mulPose(Axis.YP.rotationDegrees(rotY));
                stack.mulPose(Axis.XP.rotationDegrees(-rotX));
                var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                var m = stack.last().pose();
                var n = stack.last().normal();
                // Crossed tapered crimson-gold wing-feather blades
                triQuad(vc, m, n,
                        0f, 0f, 0.72f, -0.26f, 0f, -0.18f, 0f, 0f, -0.68f, 0.26f, 0f, -0.18f,
                        255, 224, 152, 255, 228, 22, 58, 245);
                triQuad(vc, m, n,
                        0f, 0f, 0.72f, 0f, -0.14f, -0.16f, 0f, 0f, -0.62f, 0f, 0.14f, -0.16f,
                        255, 242, 248, 255, 255, 58, 92, 238);
                triQuad(vc, m, n,
                        -0.03f, 0f, 0.68f, 0.03f, 0f, 0.68f, 0.05f, 0f, -0.78f, -0.05f, 0f, -0.78f,
                        255, 248, 224, 255, 236, 178, 84, 240);
            } else if (k == CastleProjectile.KIND_BLOOD_ARROW) {
                // High-detail 3D crimson blood arrow: V-fletching, slender shaft, barbed spearhead, glowing white-hot tip
                var vel = e.getDeltaMovement();
                float hLen = (float) vel.horizontalDistance();
                float rotY = (float) Math.toDegrees(Math.atan2(vel.x, vel.z));
                float rotX = (float) Math.toDegrees(Math.atan2(vel.y, hLen));
                stack.mulPose(Axis.YP.rotationDegrees(rotY));
                stack.mulPose(Axis.XP.rotationDegrees(-rotX));
                var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                var m = stack.last().pose();
                var n = stack.last().normal();
                // 1) Slender crimson shaft (crossed planes)
                triQuad(vc, m, n,
                        -0.032f, 0f, -0.78f, 0.032f, 0f, -0.78f, 0.038f, 0f, 0.56f, -0.038f, 0f, 0.56f,
                        168, 12, 36, 240, 255, 68, 96, 255);
                triQuad(vc, m, n,
                        0f, -0.032f, -0.78f, 0f, 0.032f, -0.78f, 0f, 0.038f, 0.56f, 0f, -0.038f, 0.56f,
                        196, 18, 44, 245, 255, 92, 118, 255);
                // 2) Swept V-shaped crimson fletching fins at rear (-0.96 .. -0.52)
                for (float side : new float[]{-1f, 1f}) {
                    triQuad(vc, m, n,
                            0f, 0f, -0.52f, side * 0.22f, 0f, -0.96f, side * 0.14f, 0f, -1.04f, 0f, 0f, -0.74f,
                            215, 24, 52, 230, 108, 6, 22, 180);
                    triQuad(vc, m, n,
                            0f, 0f, -0.52f, 0f, side * 0.22f, -0.96f, 0f, side * 0.14f, -1.04f, 0f, 0f, -0.74f,
                            235, 34, 64, 230, 124, 8, 26, 180);
                }
                // 3) Barbed diamond spearhead (+0.42 .. +0.96)
                for (float side : new float[]{-1f, 1f}) {
                    triQuad(vc, m, n,
                            0f, 0f, 0.96f, side * 0.20f, 0f, 0.44f, side * 0.05f, 0f, 0.52f, 0f, 0f, 0.52f,
                            255, 248, 250, 255, 228, 28, 62, 248);
                    triQuad(vc, m, n,
                            0f, 0f, 0.96f, 0f, side * 0.20f, 0.44f, 0f, side * 0.05f, 0.52f, 0f, 0f, 0.52f,
                            255, 248, 250, 255, 255, 62, 92, 248);
                }
                // 4) Luminous white-hot glowing tip core + compact radiant halo billboard
                stack.translate(0f, 0f, 0.88f);
                stack.mulPose(Axis.XP.rotationDegrees(rotX));
                stack.mulPose(Axis.YP.rotationDegrees(-rotY));
                stack.mulPose(entityRenderDispatcher.cameraOrientation());
                stack.mulPose(Axis.YP.rotationDegrees(180f));
                var tm = stack.last().pose();
                var tn = stack.last().normal();
                float halo = 0.36f;
                vc.vertex(tm, -halo, -halo, 0).color(255, 48, 86, 120).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(tn, 0, 1, 0).endVertex();
                vc.vertex(tm, halo, -halo, 0).color(255, 48, 86, 120).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(tn, 0, 1, 0).endVertex();
                vc.vertex(tm, halo, halo, 0).color(255, 168, 188, 150).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(tn, 0, 1, 0).endVertex();
                vc.vertex(tm, -halo, halo, 0).color(255, 168, 188, 150).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(tn, 0, 1, 0).endVertex();
                float core = 0.14f;
                vc.vertex(tm, -core, -core, 0.01f).color(255, 240, 246, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(tn, 0, 1, 0).endVertex();
                vc.vertex(tm, core, -core, 0.01f).color(255, 240, 246, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(tn, 0, 1, 0).endVertex();
                vc.vertex(tm, core, core, 0.01f).color(255, 255, 255, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(tn, 0, 1, 0).endVertex();
                vc.vertex(tm, -core, core, 0.01f).color(255, 255, 255, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(tn, 0, 1, 0).endVertex();
            } else {
                var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
                int[] rgb = switch (k) {
                    case CastleProjectile.KIND_DEMON_ORB -> new int[]{255, 65, 30};
                    case CastleProjectile.KIND_EIMA_DAGGER -> new int[]{255, 140, 165};
                    default -> switch (e.element()) {
                        case 1 -> new int[]{170, 80, 255};
                        case 2 -> new int[]{60, 240, 130};
                        case 3 -> new int[]{255, 225, 90};
                        default -> new int[]{255, 40, 85};
                    };
                };
                float size = k == CastleProjectile.KIND_DEMON_ORB ? 0.55f : 0.36f;
                stack.mulPose(entityRenderDispatcher.cameraOrientation());
                stack.mulPose(Axis.YP.rotationDegrees(180f));
                var m = stack.last().pose();
                var n = stack.last().normal();
                vc.vertex(m, -size, -size, 0).color(rgb[0], rgb[1], rgb[2], 240).uv(0, 1)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                vc.vertex(m, size, -size, 0).color(rgb[0], rgb[1], rgb[2], 240).uv(1, 1)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                vc.vertex(m, size, size, 0).color(255, 245, 250, 255).uv(1, 0)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                vc.vertex(m, -size, size, 0).color(255, 245, 250, 255).uv(0, 0)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            }
            stack.popPose();
        }

        private static void drawProjCube(VertexConsumer vc, Matrix4f m, Matrix3f n, float s,
                                         int r, int g, int b, int a) {
            vc.vertex(m, -s, -s, s).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 0, 1).endVertex();
            vc.vertex(m, s, -s, s).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 0, 1).endVertex();
            vc.vertex(m, s, s, s).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 0, 1).endVertex();
            vc.vertex(m, -s, s, s).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 0, 1).endVertex();
            vc.vertex(m, s, -s, -s).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 0, -1).endVertex();
            vc.vertex(m, -s, -s, -s).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 0, -1).endVertex();
            vc.vertex(m, -s, s, -s).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 0, -1).endVertex();
            vc.vertex(m, s, s, -s).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 0, -1).endVertex();
            vc.vertex(m, -s, -s, -s).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -1, 0, 0).endVertex();
            vc.vertex(m, -s, -s, s).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -1, 0, 0).endVertex();
            vc.vertex(m, -s, s, s).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -1, 0, 0).endVertex();
            vc.vertex(m, -s, s, -s).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -1, 0, 0).endVertex();
            vc.vertex(m, s, -s, s).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 1, 0, 0).endVertex();
            vc.vertex(m, s, -s, -s).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 1, 0, 0).endVertex();
            vc.vertex(m, s, s, -s).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 1, 0, 0).endVertex();
            vc.vertex(m, s, s, s).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 1, 0, 0).endVertex();
            vc.vertex(m, -s, s, s).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, s, s, s).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, s, s, -s).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, -s, s, -s).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, -s, -s, -s).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
            vc.vertex(m, s, -s, -s).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
            vc.vertex(m, s, -s, s).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
            vc.vertex(m, -s, -s, s).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
        }

        private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                 float x0, float y, float z0, float x1, float y1, float z1,
                                 int r, int g, int b, int a) {
            vc.vertex(m, x0, y, z0).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x1, y, z0).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x1, y1, z1).color(255, 230, 255, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x0, y1, z1).color(255, 230, 255, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        }

        private static void triQuad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                    float x0, float y0, float z0, float x1, float y1, float z1,
                                    float x2, float y2, float z2, float x3, float y3, float z3,
                                    int r0, int g0, int b0, int a0, int r1, int g1, int b1, int a1) {
            vc.vertex(m, x0, y0, z0).color(r0, g0, b0, a0).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x1, y1, z1).color(r1, g1, b1, a1).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x2, y2, z2).color(r1, g1, b1, a1).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x3, y3, z3).color(r0, g0, b0, a0).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        }
    }

    // -----------------------------------------------------------------------
    // Kurenai (紅) — Bow ItemProperties, asymmetric offhand twin-blade (1st & 3rd person)
    // -----------------------------------------------------------------------
    private static final net.minecraft.client.resources.model.ModelResourceLocation KURENAI_OFFHAND_MODEL =
            new net.minecraft.client.resources.model.ModelResourceLocation(HereticForest.id("kurenai_offhand"), "inventory");
    private static final net.minecraft.client.resources.model.ModelResourceLocation MAIN_BLADE =
            new net.minecraft.client.resources.model.ModelResourceLocation(HereticForest.id("kurenai_hand"), "inventory");
    private static long kurenaiOffhandSwingStart = -1000;

    static void triggerKurenaiOffhandSwing() {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        if (p != null) kurenaiOffhandSwingStart = p.level().getGameTime();
    }

    static void setupClient() {
        net.minecraft.client.renderer.item.ItemProperties.register(
                CastleMobs.KURENAI.get(), HereticForest.id("pull"),
                (stack, level, entity, seed) -> entity == null || entity.getUseItem() != stack
                        ? 0.0f : (stack.getUseDuration() - entity.getUseItemRemainingTicks()) / 16.0f);
        net.minecraft.client.renderer.item.ItemProperties.register(
                CastleMobs.KURENAI.get(), HereticForest.id("pulling"),
                (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0f : 0.0f);
        net.minecraft.client.renderer.item.ItemProperties.register(
                LawTempleAngelGear.CHALK_AEGIS.get(), new ResourceLocation("blocking"),
                (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0f : 0.0f);
    }

    static void registerAdditionalModels(net.minecraftforge.client.event.ModelEvent.RegisterAdditional event) {
        event.register(KURENAI_OFFHAND_MODEL);
        event.register(MAIN_BLADE);
    }

    static void addKurenaiOffhandLayer(EntityRenderersEvent.AddLayers event) {
        for (String skin : new String[]{"default", "slim"}) {
            var renderer = event.getSkin(skin);
            if (!(renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr)) continue;
            pr.addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<>(pr) {
                @Override public void render(PoseStack stack, MultiBufferSource buffer, int light,
                                             net.minecraft.client.player.AbstractClientPlayer player,
                                             float limbSwing, float limbSwingAmount, float partialTick,
                                             float ageInTicks, float netHeadYaw, float headPitch) {
                    if (FormClient.active() || player.isUsingItem()
                            || !player.getMainHandItem().is(CastleMobs.KURENAI.get())
                            || !player.getOffhandItem().isEmpty()) return;
                    var mc = net.minecraft.client.Minecraft.getInstance();
                    var model = mc.getModelManager().getModel(KURENAI_OFFHAND_MODEL);
                    var offArm = player.getMainArm().getOpposite();
                    stack.pushPose();
                    getParentModel().translateToHand(offArm, stack);
                    stack.mulPose(Axis.XP.rotationDegrees(-90f));
                    stack.mulPose(Axis.YP.rotationDegrees(180f));
                    stack.translate((offArm == net.minecraft.world.entity.HumanoidArm.LEFT ? -1 : 1) / 16.0f, 0.125f, -0.625f);
                    float swing=player.getAttackAnim(partialTick);
                    float cut=Mth.sin(Mth.PI*Mth.clamp((swing-.30f)/.70f,0,1));
                    int direction=offArm==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
                    stack.translate(-direction*.29f*cut,.1f*cut,-.23f*cut);
                    stack.mulPose(Axis.ZP.rotationDegrees(direction*76*cut));
                    stack.mulPose(Axis.XP.rotationDegrees(-64*cut));
                    mc.getItemRenderer().render(player.getMainHandItem(),
                            offArm == net.minecraft.world.entity.HumanoidArm.LEFT
                                    ? net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                                    : net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                            offArm == net.minecraft.world.entity.HumanoidArm.LEFT,
                            stack, buffer, light, OverlayTexture.NO_OVERLAY, model);
                    stack.popPose();
                }
            });
        }
    }

    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = Solarion.ID, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
    static final class HandHooks {
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void renderOffhand(net.minecraftforge.client.event.RenderHandEvent event) {
            var mc=net.minecraft.client.Minecraft.getInstance();
            var p=mc.player;
            if (p==null || FormClient.active() || event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND
                    || !event.getItemStack().is(CastleMobs.KURENAI.get())
                    || !p.getMainHandItem().is(CastleMobs.KURENAI.get())
                    || (p.isUsingItem() && p.getUsedItemHand()!=event.getHand())) return;
            event.setCanceled(true);
            int side=p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
            float partial=event.getPartialTick();
            float pull=p.isUsingItem()?Math.max(0,p.getTicksUsingItem()+partial):0;
            float flow=Math.min(1,pull/6f);
            flow=flow*flow*(3-2*flow);
            var poses=event.getPoseStack();
            var renderer=mc.getItemRenderer();
            var item=p.getMainHandItem();
            var model=renderer.getModel(item,p.level(),p,p.getId());
            if (flow<1) {
                float swing=p.getAttackAnim(partial);
                float elapsed=p.level().getGameTime()-kurenaiOffhandSwingStart+partial;
                if (elapsed>=0 && elapsed<6 && swing==0) swing=elapsed/6f;
                var blade=mc.getModelManager().getModel(MAIN_BLADE);
                blade(event,side,blade,swing,flow,false);
                if (p.getOffhandItem().isEmpty())
                    blade(event,-side,blade,swing,flow,true);
            }
            if (flow>0 && flow<1) {
                // Draw the two liquid streams into the riser before the string straightens.
                var v=event.getMultiBufferSource().getBuffer(RenderType.entityTranslucentEmissive(
                        Meadow.id("textures/entity/spell_ribbon.png")));
                for (int arm : new int[]{-1,1}) {
                    if (arm<0 && !p.getOffhandItem().isEmpty()) continue;
                    for (int k=0;k<16;k++) {
                        float a=k/16f,b=(k+1)/16f;
                        float start=arm*.405f*(1-flow);
                        float x=side*Mth.lerp(a,start,.44f),z=side*Mth.lerp(b,start,.44f);
                        float y=-.335f+.21f*flow+arm*.21f*Mth.sin(a*Mth.PI);
                        float h=-.335f+.21f*flow+arm*.21f*Mth.sin(b*Mth.PI);
                        float w=.027f*Mth.sin(flow*Mth.PI);
                        float depth=-.79f-.26f*flow;
                        HereticVfxClient.quad(v,poses.last(),x,y-w,depth,z,h-w,depth,z,h+w,depth,x,y+w,depth,
                                255,12,47,220);
                    }
                }
            }
            if (flow>0) {
                poses.pushPose();
                // The scythe's upright grip, with arrow depth along the viewing direction.
                poses.translate(side*(.54-.075*flow),-.22-.18*(1-flow),-1.10+.065*Math.min(1,pull/16));
                poses.mulPose(Axis.XP.rotationDegrees(-6));
                poses.mulPose(Axis.YP.rotationDegrees(-side*84));
                poses.mulPose(Axis.ZP.rotationDegrees(side*5));
                poses.scale(-side*.69f*flow,1.32f*flow,.55f);
                renderer.render(item,net.minecraft.world.item.ItemDisplayContext.NONE,false,poses,
                        event.getMultiBufferSource(),event.getPackedLight(),OverlayTexture.NO_OVERLAY,model);
                poses.popPose();
            }
        }

        private static void blade(net.minecraftforge.client.event.RenderHandEvent e,int side,
                net.minecraft.client.resources.model.BakedModel model,float swing,float flow,boolean secondary) {
            float phase=Mth.clamp((swing-(secondary?.32f:0))/(secondary?.68f:.76f),0,1);
            float cut=Mth.sin(Mth.PI*phase);
            float lift=Mth.sin(2*Mth.PI*phase);
            var stack=e.getPoseStack();
            stack.pushPose();
            // Pivot at the grip, then roll the blade around its own long axis.
            stack.translate(side*(.405-.085*cut-.40*flow),-.335+.035*lift+.21*flow-.34*e.getEquipProgress(),
                    -.79-.095*cut);
            stack.mulPose(Axis.ZP.rotationDegrees(side*(9+48*cut-9*lift+35*flow)));
            stack.mulPose(Axis.XP.rotationDegrees(-28-22*cut));
            stack.mulPose(Axis.YP.rotationDegrees(side*(31+6*cut)));
            stack.scale(.73f,1.08f,.50f);
            stack.mulPose(Axis.ZP.rotationDegrees(side*43));
            stack.scale(side*(1-flow),1-flow,1-flow);
            stack.translate(.22,-.21,0);
            net.minecraft.client.Minecraft.getInstance().getItemRenderer().render(e.getItemStack(),
                    net.minecraft.world.item.ItemDisplayContext.NONE,false,stack,e.getMultiBufferSource(),
                    e.getPackedLight(),OverlayTexture.NO_OVERLAY,model);
            stack.popPose();
        }
    }
}
