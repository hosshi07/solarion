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
        registerWithGlow(event, CastleMobs.DARK_KNIGHT.get(), new DarkKnightModel(), "dark_knight", 0.5f);
        registerWithGlow(event, CastleMobs.EIMA.get(), new EimaModel(), "eima", 0.4f);
        registerWithGlow(event, CastleMobs.ARCANE_TOME.get(), new ArcaneTomeModel(), "arcane_tome", 0.35f);
        registerWithGlow(event, CastleMobs.AGRA.get(), new AgraModel(), "agra", 0.5f);
        registerWithGlow(event, CastleMobs.SATARAT.get(), new SataratModel(), "satarat", 0.35f);
        registerWithGlow(event, CastleMobs.GUAPAL.get(), new GuapalModel(), "guapal", 0.55f);
        registerWithGlow(event, CastleMobs.ABYSSAL_DEMON.get(), new AbyssalDemonModel(), "abyssal_demon", 0.85f);
        event.registerEntityRenderer(CastleMobs.PROJECTILE.get(), CastleProjectileRenderer::new);
    }

    private static <T extends net.minecraft.world.entity.Mob, M extends HierarchicalModel<T>> void registerWithGlow(
            EntityRenderersEvent.RegisterRenderers event,
            net.minecraft.world.entity.EntityType<T> type,
            M model, String name, float shadow) {
        var tex = HereticForest.id("textures/entity/" + name + ".png");
        var glow = RenderType.eyes(HereticForest.id("textures/entity/" + name + "_glow.png"));
        event.registerEntityRenderer(type, ctx -> {
            var renderer = new MobRenderer<T, M>(ctx, model, shadow) {
                @Override public ResourceLocation getTextureLocation(T entity) { return tex; }
            };
            renderer.addLayer(new EyesLayer<>(renderer) {
                @Override public RenderType renderType() { return glow; }
            });
            return renderer;
        });
    }

    // -----------------------------------------------------------------------
    // 1. DARK KNIGHT (horned black armor, flowing cape, greatsword)
    // -----------------------------------------------------------------------
    static final class DarkKnightModel extends HierarchicalModel<CastleMobEntities.DarkKnight> {
        private final ModelPart root, body, head, cape, rightArm, leftArm, rightLeg, leftLeg;

        DarkKnightModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            for (int s : new int[]{-1, 1}) {
                base.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg",
                        CubeListBuilder.create().texOffs(0, 96).addBox(-2, 0, -2, 4, 12, 4),
                        PartPose.offset(s * 2.1f, 12, 0));
            }
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 24).addBox(-4.5f, -12, -2.5f, 9, 12, 5),
                    PartPose.offset(0, 12, 0));
            bodyDef.addOrReplaceChild("cape",
                    CubeListBuilder.create().texOffs(36, 24).addBox(-4, 0, 0, 8, 18, 1),
                    PartPose.offsetAndRotation(0, -11.5f, 2.8f, 0.14f, 0, 0));
            bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                            .texOffs(36, 0).addBox(-5.5f, -11, -1, 2, 5, 2)
                            .texOffs(36, 0).addBox(3.5f, -11, -1, 2, 5, 2),
                    PartPose.offset(0, -12, 0));
            var rArm = bodyDef.addOrReplaceChild("right_arm",
                    CubeListBuilder.create()
                            .texOffs(24, 56).addBox(-2, -1, -2, 4, 11, 4)
                            .texOffs(0, 56).addBox(-3, -2.5f, -2.5f, 5, 5, 5)
                            .texOffs(60, 56).addBox(-3, 9, -1, 6, 2, 2)
                            .texOffs(44, 56).addBox(-1, 8, -14, 2, 3, 18),
                    PartPose.offset(-6.5f, -10.5f, 0));
            bodyDef.addOrReplaceChild("left_arm",
                    CubeListBuilder.create()
                            .texOffs(24, 56).addBox(-2, -1, -2, 4, 11, 4)
                            .texOffs(0, 56).addBox(-2, -2.5f, -2.5f, 5, 5, 5),
                    PartPose.offset(6.5f, -10.5f, 0));
            rArm.getClass();
            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            cape = body.getChild("cape");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(CastleMobEntities.DarkKnight e, float s, float a, float age, float yaw, float pitch) {
            float w = Mth.cos(s * 0.66f) * a;
            float atk = e.action() == 1 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            rightLeg.xRot = w * 0.7f;
            leftLeg.xRot = -w * 0.7f;
            cape.xRot = 0.14f + a * 0.45f + Mth.sin(age * 0.1f) * 0.06f;
            rightArm.xRot = -0.3f - w * 0.3f - atk * 1.4f;
            leftArm.xRot = w * 0.3f;
        }
    }

    // -----------------------------------------------------------------------
    // 2. EIMA (vampire maid with frilled dress, ribbon bow, twin daggers)
    // -----------------------------------------------------------------------
    static final class EimaModel extends HierarchicalModel<CastleMobEntities.Eima> {
        private final ModelPart root, body, head, rightArm, leftArm, rightLeg, leftLeg;

        EimaModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            for (int s : new int[]{-1, 1}) {
                base.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg",
                        CubeListBuilder.create().texOffs(0, 88).addBox(-1.5f, 0, -1.5f, 3, 9, 3),
                        PartPose.offset(s * 1.8f, 15, 0));
            }
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 24).addBox(-3.5f, -10, -2, 7, 10, 4)
                            .texOffs(30, 24).addBox(-5, -1, -4, 10, 11, 8),
                    PartPose.offset(0, 15, 0));
            bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                            .texOffs(36, 0).addBox(-4, -10, -2, 8, 3, 2)
                            .texOffs(58, 0).addBox(-3, -7, 3.8f, 6, 4, 2),
                    PartPose.offset(0, -10, 0));
            for (int s : new int[]{-1, 1}) {
                bodyDef.addOrReplaceChild(s < 0 ? "right_arm" : "left_arm",
                        CubeListBuilder.create()
                                .texOffs(0, 56).addBox(-1.5f, -1, -1.5f, 3, 10, 3)
                                .texOffs(20, 56).addBox(-0.5f, 7.5f, -8.5f, 1, 2, 9),
                        PartPose.offset(s * 5.0f, -9.0f, 0));
            }
            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(CastleMobEntities.Eima e, float s, float a, float age, float yaw, float pitch) {
            float w = Mth.cos(s * 0.72f) * a;
            float atk = e.action() > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            rightLeg.xRot = w * 0.75f;
            leftLeg.xRot = -w * 0.75f;
            rightArm.xRot = -0.35f - w * 0.4f - atk * 1.1f;
            leftArm.xRot = -0.35f + w * 0.4f - atk * 0.9f;
        }
    }

    // -----------------------------------------------------------------------
    // 3. ARCANE TOME (floating grimoire opening hinged covers & rune pages)
    // -----------------------------------------------------------------------
    static final class ArcaneTomeModel extends HierarchicalModel<CastleMobEntities.ArcaneTome> {
        private final ModelPart root, book, leftCover, rightCover, leftPage, rightPage;

        ArcaneTomeModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            var b = base.addOrReplaceChild("book",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-2, -5, -1.5f, 4, 10, 3),
                    PartPose.offset(0, 14, 0));
            b.addOrReplaceChild("left_cover",
                    CubeListBuilder.create().texOffs(20, 0).addBox(0, -5, -8, 2, 10, 8),
                    PartPose.offset(1.8f, 0, 1.0f));
            b.addOrReplaceChild("right_cover",
                    CubeListBuilder.create().texOffs(20, 0).addBox(-2, -5, -8, 2, 10, 8),
                    PartPose.offset(-1.8f, 0, 1.0f));
            b.addOrReplaceChild("left_page",
                    CubeListBuilder.create().texOffs(44, 0).addBox(0, -4.5f, -7, 1, 9, 7),
                    PartPose.offset(1.0f, 0, 0.5f));
            b.addOrReplaceChild("right_page",
                    CubeListBuilder.create().texOffs(44, 0).addBox(-1, -4.5f, -7, 1, 9, 7),
                    PartPose.offset(-1.0f, 0, 0.5f));
            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            book = root.getChild("book");
            leftCover = book.getChild("left_cover");
            rightCover = book.getChild("right_cover");
            leftPage = book.getChild("left_page");
            rightPage = book.getChild("right_page");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(CastleMobEntities.ArcaneTome e, float s, float a, float age, float yaw, float pitch) {
            float open = e.openAmount();
            float flutter = Mth.sin(age * 0.25f) * 0.14f;
            book.y = 14 + Mth.sin(age * 0.12f) * 1.4f;
            book.xRot = 0.25f + pitch * Mth.DEG_TO_RAD * 0.5f;
            book.yRot = yaw * Mth.DEG_TO_RAD * 0.6f;
            leftCover.yRot = 0.15f + open * 1.15f;
            rightCover.yRot = -0.15f - open * 1.15f;
            leftPage.yRot = 0.08f + open * 0.85f + flutter;
            rightPage.yRot = -0.08f - open * 0.85f - flutter;
        }
    }

    // -----------------------------------------------------------------------
    // 4. AGRA (floating witch with black branch staff coiled around crimson orb)
    // -----------------------------------------------------------------------
    static final class AgraModel extends HierarchicalModel<CastleMobEntities.Agra> {
        private final ModelPart root, body, head, rightArm, leftArm, staffOrb;

        AgraModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 32).addBox(-4, -11, -2.5f, 8, 11, 5)
                            .texOffs(32, 32).addBox(-5, -1, -4, 10, 12, 8),
                    PartPose.offset(0, 12, 0));
            bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                            .texOffs(36, 0).addBox(-7, -9.2f, -7, 14, 2, 14)
                            .texOffs(96, 0).addBox(-4, -18, -4, 8, 10, 8),
                    PartPose.offset(0, -11, 0));
            var rArm = bodyDef.addOrReplaceChild("right_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-1.5f, -1, -1.5f, 3, 11, 3)
                            // Twisted black branch staff
                            .texOffs(24, 64).addBox(-1, -12, -4, 2, 24, 2)
                            // Coiling black branches embracing the crimson orb
                            .texOffs(38, 64).addBox(-3, -16, -4, 2, 5, 2)
                            .texOffs(38, 64).addBox(1, -16, -4, 2, 5, 2)
                            .texOffs(38, 64).addBox(-2, -18, -5, 4, 2, 2),
                    PartPose.offset(-5.5f, -9.5f, 0));
            rArm.addOrReplaceChild("staff_orb",
                    CubeListBuilder.create().texOffs(50, 64).addBox(-2, -2, -2, 4, 4, 4),
                    PartPose.offset(0, -15, -3));
            bodyDef.addOrReplaceChild("left_arm",
                    CubeListBuilder.create().texOffs(0, 64).addBox(-1.5f, -1, -1.5f, 3, 11, 3),
                    PartPose.offset(5.5f, -9.5f, 0));
            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            staffOrb = rightArm.getChild("staff_orb");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(CastleMobEntities.Agra e, float s, float a, float age, float yaw, float pitch) {
            float cast = e.action() > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            body.y = 12 + Mth.sin(age * 0.1f) * 0.9f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            rightArm.xRot = -0.35f - cast * 0.7f;
            leftArm.xRot = -0.2f - cast * 0.85f;
            staffOrb.yRot = age * 0.12f;
        }
    }

    // -----------------------------------------------------------------------
    // 5. SATARAT (sleek small black cat w/ glowing yellow eyes & S-curve tail)
    // -----------------------------------------------------------------------
    static final class SataratModel extends HierarchicalModel<CastleMobEntities.Satarat> {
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
        @Override public void setupAnim(CastleMobEntities.Satarat e, float s, float a, float age, float yaw, float pitch) {
            float w = Mth.cos(s * 0.85f) * a;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            tail.zRot = Mth.sin(age * 0.18f) * 0.35f;
            tail.xRot = -0.45f + a * 0.25f;
            fl.xRot = w * 0.9f;
            br.xRot = w * 0.9f;
            fr.xRot = -w * 0.9f;
            bl.xRot = -w * 0.9f;
        }
    }

    // -----------------------------------------------------------------------
    // 6. GUAPAL (legless floating black Grim Reaper w/ torn hem & purple-eye scythe)
    // -----------------------------------------------------------------------
    static final class GuapalModel extends HierarchicalModel<CastleMobEntities.Guapal> {
        private final ModelPart root, body, head, rightArm, leftArm, tatterL, tatterC, tatterR;

        GuapalModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 32).addBox(-4.5f, -13, -3, 9, 13, 6),
                    PartPose.offset(0, 12, 0));
            // NO LEGS — ragged torn floating cloak strips trailing in midair!
            bodyDef.addOrReplaceChild("tatter_l",
                    CubeListBuilder.create().texOffs(36, 32).addBox(-1.5f, 0, -0.5f, 3, 11, 1),
                    PartPose.offsetAndRotation(-3.0f, -0.5f, 1.5f, 0.28f, 0, 0.1f));
            bodyDef.addOrReplaceChild("tatter_c",
                    CubeListBuilder.create().texOffs(48, 32).addBox(-2, 0, -0.5f, 4, 13, 1),
                    PartPose.offsetAndRotation(0, -0.5f, 2.0f, 0.34f, 0, 0));
            bodyDef.addOrReplaceChild("tatter_r",
                    CubeListBuilder.create().texOffs(64, 32).addBox(-1.5f, 0, -0.5f, 3, 9, 1),
                    PartPose.offsetAndRotation(3.0f, -0.5f, 1.2f, 0.22f, 0, -0.1f));
            // Deep pitch-black pointed hood covering void face
            bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4.5f, -9, -4.5f, 9, 9, 9)
                            .texOffs(40, 0).addBox(-3.5f, -13, -2, 7, 6, 7),
                    PartPose.offset(0, -13, 0));
            // Right arm holding colossal Grim Scythe with glowing purple eye socket!
            bodyDef.addOrReplaceChild("right_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-2, -1, -2, 4, 12, 4)
                            .texOffs(24, 64).addBox(-1, -18, -3, 2, 32, 2)
                            .texOffs(36, 64).addBox(-2, -20, -4.5f, 4, 5, 3)   // Purple-eye scythe collar
                            .texOffs(56, 64).addBox(-0.5f, -19, -9.5f, 1, 16, 5) // Colossal curved blade
                            .texOffs(76, 64).addBox(-0.5f, -14, -12.5f, 1, 10, 3),
                    PartPose.offset(-6.5f, -11.5f, 0));
            bodyDef.addOrReplaceChild("left_arm",
                    CubeListBuilder.create().texOffs(0, 64).addBox(-2, -1, -2, 4, 12, 4),
                    PartPose.offset(6.5f, -11.5f, 0));
            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            tatterL = body.getChild("tatter_l");
            tatterC = body.getChild("tatter_c");
            tatterR = body.getChild("tatter_r");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(CastleMobEntities.Guapal e, float s, float a, float age, float yaw, float pitch) {
            float atk = e.action() > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            body.y = 12 + Mth.sin(age * 0.1f) * 1.1f;
            body.xRot = 0.15f + a * 0.25f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD * 0.7f;
            tatterL.xRot = 0.28f + Mth.sin(age * 0.16f) * 0.18f;
            tatterC.xRot = 0.34f + Mth.cos(age * 0.14f) * 0.22f;
            tatterR.xRot = 0.22f + Mth.sin(age * 0.19f + 1.2f) * 0.18f;
            rightArm.xRot = -0.35f - atk * 1.35f;
            leftArm.xRot = -0.2f - atk * 0.5f;
        }
    }

    // -----------------------------------------------------------------------
    // 7. ABYSSAL DEMON (colossal horned demon w/ veined bat wings & lava core)
    // -----------------------------------------------------------------------
    static final class AbyssalDemonModel extends HierarchicalModel<CastleMobEntities.AbyssalDemon> {
        private final ModelPart root, body, head, leftWing, rightWing, rightArm, leftArm, rightLeg, leftLeg;

        AbyssalDemonModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            for (int s : new int[]{-1, 1}) {
                base.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg",
                        CubeListBuilder.create().texOffs(92, 64).addBox(-2.5f, 0, -2.5f, 5, 15, 5),
                        PartPose.offset(s * 3.5f, 9, 0));
            }
            var bodyDef = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 28).addBox(-6, -15, -4, 12, 15, 8)
                            .texOffs(44, 28).addBox(-5, -2, -3, 10, 6, 6),
                    PartPose.offset(0, 9, 0));
            bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4.5f, -9, -4.5f, 9, 9, 9)
                            .texOffs(40, 0).addBox(-7, -14, -1, 2, 9, 2)
                            .texOffs(40, 0).addBox(5, -14, -1, 2, 9, 2),
                    PartPose.offset(0, -15, 0));
            bodyDef.addOrReplaceChild("left_wing",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(0, -7, 0, 1, 14, 10)
                            .texOffs(28, 64).addBox(0, -6, 10, 1, 12, 12),
                    PartPose.offsetAndRotation(4, -12, 3.5f, 0.1f, -1.1f, 0));
            bodyDef.addOrReplaceChild("right_wing",
                    CubeListBuilder.create()
                            .texOffs(0, 64).addBox(-1, -7, 0, 1, 14, 10)
                            .texOffs(28, 64).addBox(-1, -6, 10, 1, 12, 12),
                    PartPose.offsetAndRotation(-4, -12, 3.5f, 0.1f, 1.1f, 0));
            bodyDef.addOrReplaceChild("right_arm",
                    CubeListBuilder.create().texOffs(64, 64).addBox(-2.5f, -1, -2.5f, 5, 15, 5),
                    PartPose.offset(-8.5f, -13, 0));
            bodyDef.addOrReplaceChild("left_arm",
                    CubeListBuilder.create().texOffs(64, 64).addBox(-2.5f, -1, -2.5f, 5, 15, 5),
                    PartPose.offset(8.5f, -13, 0));
            root = LayerDefinition.create(mesh, 256, 256).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            leftWing = body.getChild("left_wing");
            rightWing = body.getChild("right_wing");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(CastleMobEntities.AbyssalDemon e, float s, float a, float age, float yaw, float pitch) {
            float w = Mth.cos(s * 0.5f) * a;
            float atk = e.action() > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            float flap = Mth.sin(age * 0.14f) * 0.2f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            rightLeg.xRot = w * 0.6f;
            leftLeg.xRot = -w * 0.6f;
            rightArm.xRot = -0.2f - w * 0.3f - atk * 1.45f;
            leftArm.xRot = -0.2f + w * 0.3f - atk * 1.25f;
            leftWing.yRot = -1.1f + flap;
            rightWing.yRot = 1.1f - flap;
        }
    }

    // -----------------------------------------------------------------------
    // Custom emissive projectile renderer (spinning purple-eye scythe, daggers, orbs)
    // -----------------------------------------------------------------------
    static final class CastleProjectileRenderer extends EntityRenderer<CastleProjectile> {
        private static final ResourceLocation VFX_TEX = HereticForest.id("textures/entity/vfx_glow.png");

        CastleProjectileRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
        @Override public ResourceLocation getTextureLocation(CastleProjectile e) { return VFX_TEX; }

        @Override public void render(CastleProjectile e, float yaw, float partial, PoseStack stack,
                                       MultiBufferSource buffer, int light) {
            float age = e.tickCount + partial;
            var vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
            stack.pushPose();
            stack.translate(0, 0.25, 0);
            int k = e.kind();
            if (k == CastleProjectile.KIND_REAPER_SCYTHE) {
                // Spinning purple glowing spectral Grim Scythe blade ring
                stack.mulPose(Axis.YP.rotationDegrees(age * 38f));
                var m = stack.last().pose();
                var n = stack.last().normal();
                for (int arm = 0; arm < 2; arm++) {
                    stack.pushPose();
                    stack.mulPose(Axis.YP.rotationDegrees(arm * 180f));
                    m = stack.last().pose();
                    n = stack.last().normal();
                    quad(vc, m, n, -0.95f, 0f, -0.18f, 0.95f, 0f, 0.18f, 185, 55, 255, 235);
                    quad(vc, m, n, 0.35f, 0f, -0.58f, 1.05f, 0f, 0.12f, 235, 165, 255, 250);
                    stack.popPose();
                }
            } else {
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

        private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                 float x0, float y, float z0, float x1, float y1, float z1,
                                 int r, int g, int b, int a) {
            vc.vertex(m, x0, y, z0).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x1, y, z0).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x1, y1, z1).color(255, 230, 255, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x0, y1, z1).color(255, 230, 255, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        }
    }
}
