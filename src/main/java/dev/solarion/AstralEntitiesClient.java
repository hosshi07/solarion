package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.joml.Matrix4f;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.EntityRenderersEvent;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** High-detail 3D models & emissive starfield layers for the 3 Astral Cavern entities. */
final class AstralEntitiesClient {
    private static final ResourceLocation STARMAN_TEX = AstralCavern.id("textures/entity/starman.png");
    private static final ResourceLocation[] STARMAN_GLOW = {
            AstralCavern.id("textures/entity/starman_glow_0.png"),
            AstralCavern.id("textures/entity/starman_glow_1.png"),
            AstralCavern.id("textures/entity/starman_glow_2.png"),
            AstralCavern.id("textures/entity/starman_glow_3.png")
    };
    private static final ResourceLocation OUTER_FISH_TEX = AstralCavern.id("textures/entity/outer_fish.png");
    private static final ResourceLocation OUTER_FISH_GLOW = AstralCavern.id("textures/entity/outer_fish_glow.png");
    private static final ResourceLocation GITO_TEX = AstralCavern.id("textures/entity/gitogremitok.png");
    private static final ResourceLocation GITO_GLOW = AstralCavern.id("textures/entity/gitogremitok_glow.png");
    private static final ResourceLocation[] GITO_BLADE_STARS = new ResourceLocation[12];
    static {
        for (int i = 0; i < GITO_BLADE_STARS.length; i++) {
            GITO_BLADE_STARS[i] = AstralCavern.id("textures/entity/gitogremitok_blade_stars_" + i + ".png");
        }
    }
    private static final float GITO_SCALE = 1.32f; // 4.04 blocks to helm crown (~4.66 blocks w/ flame crest)
    private static final ResourceLocation TZITZI_TEX = AstralCavern.id("textures/entity/tzitzimitl.png");
    private static final ResourceLocation TZITZI_GLOW = AstralCavern.id("textures/entity/tzitzimitl_glow.png");
    private static final float TZITZI_SCALE = 1.24f; // ~3.88B body / ~4.29B w/ crown halo spike

    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AstralEntities.STARMAN.get(), ctx -> {
            var r = new MobRenderer<AstralEntities.StarmanEntity, StarmanModel>(ctx, new StarmanModel(), 0.36f) {
                @Override public ResourceLocation getTextureLocation(AstralEntities.StarmanEntity e) {
                    return STARMAN_TEX;
                }
            };
            r.addLayer(new AnimatedStarfieldLayer(r));
            return r;
        });
        event.registerEntityRenderer(AstralEntities.OUTER_FISH.get(), ctx -> {
            var r = new MobRenderer<AstralEntities.OuterFishEntity, OuterFishModel>(ctx, new OuterFishModel(), 0.42f) {
                @Override public ResourceLocation getTextureLocation(AstralEntities.OuterFishEntity e) {
                    return OUTER_FISH_TEX;
                }
            };
            r.addLayer(new EyesLayer<>(r) {
                private final RenderType glow = RenderType.eyes(OUTER_FISH_GLOW);
                @Override public RenderType renderType() { return glow; }
            });
            return r;
        });
        event.registerEntityRenderer(AstralEntities.GITOGREMITOK.get(), ctx -> {
            var r = new MobRenderer<AstralEntities.GitogremitokEntity, GitogremitokModel>(ctx, new GitogremitokModel(), 1.05f) {
                @Override public ResourceLocation getTextureLocation(AstralEntities.GitogremitokEntity e) {
                    return GITO_TEX;
                }
                @Override protected void scale(AstralEntities.GitogremitokEntity e, PoseStack stack, float partial) {
                    stack.scale(GITO_SCALE, GITO_SCALE, GITO_SCALE);
                }
            };
            r.addLayer(new EyesLayer<>(r) {
                private final RenderType glow = RenderType.eyes(GITO_GLOW);
                @Override public RenderType renderType() { return glow; }
            });
            r.addLayer(new AnimatedBladeStarlightLayer(r));
            return r;
        });
        event.registerEntityRenderer(AstralWeapons.VEGA_STAR.get(), VegaStarRenderer::new);
        event.registerEntityRenderer(AstralWeapons.ANTARES_WARD.get(), AntaresWardRenderer::new);
        event.registerEntityRenderer(AstralWeapons.POCKET_STAR.get(), PocketStarRenderer::new);
        event.registerEntityRenderer(AstralWeapons.NOVA_SIRIUS_STAR.get(), NovaSiriusStarRenderer::new);
        event.registerEntityRenderer(AstralWeapons.NOVA_ALTAIR_STAR.get(), NovaAltairStarRenderer::new);
        event.registerEntityRenderer(AstralWeapons.NOVA_VEGA_STAR.get(), NovaVegaStarRenderer::new);
        event.registerEntityRenderer(AstralWeapons.DARK_NEBULA.get(), DarkNebulaRenderer::new);
        event.registerEntityRenderer(AstralEntities.TZITZIMITL.get(), ctx -> {
            var r = new MobRenderer<AstralEntities.TzitzimitlEntity, TzitzimitlModel>(ctx, new TzitzimitlModel(), 1.05f) {
                @Override public ResourceLocation getTextureLocation(AstralEntities.TzitzimitlEntity e) {
                    return TZITZI_TEX;
                }
                @Override protected void scale(AstralEntities.TzitzimitlEntity e, PoseStack stack, float partial) {
                    stack.scale(TZITZI_SCALE, TZITZI_SCALE, TZITZI_SCALE);
                }
                @Override public void render(AstralEntities.TzitzimitlEntity e, float yaw, float partial,
                                             PoseStack stack, MultiBufferSource buffers, int packedLight) {
                    super.render(e, yaw, partial, stack, buffers, packedLight);
                    renderTzitzimitlOrbitals(e, partial, stack, this.entityRenderDispatcher.cameraOrientation());
                }
            };
            r.addLayer(new EyesLayer<>(r) {
                private final RenderType glow = RenderType.eyes(TZITZI_GLOW);
                @Override public RenderType renderType() { return glow; }
            });
            return r;
        });
        event.registerEntityRenderer(AstralEntities.TZITZIMITL_SUMMON.get(), TzitzimitlSummonRenderer::new);
        event.registerEntityRenderer(AstralEntities.TZITZIMITL_SUPERNOVA.get(), TzitzimitlSupernovaRenderer::new);
    }

    private static void renderTzitzimitlOrbitals(AstralEntities.TzitzimitlEntity e, float partial,
                                                 PoseStack stack, org.joml.Quaternionf camRot) {
        float t = e.tickCount + partial;
        float speed = e.buffTicks() > 0 ? 0.068f : 0.036f;
        int active = e.activePlanet();
        float orbitR = 2.15f;
        float orbitY = 2.05f;

        // Idle colors (subdued glow) -> Flare colors (bright skill telegraph)
        int[][] idleRgb = {
                {184, 72, 48},   // 0: Crimson-Orange (AoE)
                {44, 138, 120},  // 1: Emerald-Teal (Barrier)
                {180, 138, 52},  // 2: Golden-Amber (Buff)
                {76, 66, 168}    // 3: Violet-Sapphire (Volley)
        };
        int[][] flareRgb = {
                {255, 106, 50},
                {90, 242, 220},
                {255, 226, 104},
                {160, 142, 255}
        };

        stack.pushPose();
        Matrix4f mat = stack.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.disableCull();
        WorldEffectDepth.beginTranslucent();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        // Faint horizontal orbital guide trace
        VegaStarRenderer.drawFlatRing(buf, mat, orbitY, orbitR - 0.03f, orbitR + 0.03f, 124, 152, 210, 48);

        // 4 horizontally orbiting color-coded planets (subdued at rest, bright flare when casting)
        for (int i = 0; i < 4; i++) {
            float a = t * speed + i * Mth.HALF_PI;
            float px = Mth.cos(a) * orbitR;
            float pz = Mth.sin(a) * orbitR;
            float py = orbitY + Mth.sin(t * 0.08f + i * 1.6f) * 0.10f;
            boolean flaring = (active == i);

            mat.translate(px, py, pz);
            if (flaring) {
                float pulse = 0.92f + 0.18f * Mth.sin(t * 0.55f);
                float r = 0.42f * pulse;
                VegaStarRenderer.emitSphere(buf, mat, r * 0.55f, 10, 6, 255, 255, 255, 250, t * 0.08f);
                VegaStarRenderer.emitSphere(buf, mat, r, 12, 8, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 235, -t * 0.06f);
                VegaStarRenderer.emitSphere(buf, mat, r * 1.55f, 10, 6, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 95, 0f);
                VegaStarRenderer.drawFlatRing(buf, mat, 0f, r * 1.35f, r * 1.62f, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 185);
            } else {
                // Subdued calm glow so idle planets stay distinct & tasteful
                VegaStarRenderer.emitSphere(buf, mat, 0.22f, 10, 6, idleRgb[i][0], idleRgb[i][1], idleRgb[i][2], 135, t * 0.02f);
                VegaStarRenderer.emitSphere(buf, mat, 0.30f, 8, 5, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 42, 0f);
            }
            mat.translate(-px, -py, -pz);

            if (flaring) {
                stack.pushPose();
                stack.translate(px, py, pz);
                stack.mulPose(camRot);
                Matrix4f bm = stack.last().pose();
                PocketStarRenderer.emitSpike(buf, bm, 1.35f, 0.09f, 255, 255, 255, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 235);
                stack.popPose();
            }
        }

        // Emerald-teal polygonal barrier shell while barrierHp > 0
        if (e.barrierHp() > 0f) {
            float pulse = 0.96f + 0.04f * Mth.sin(t * 0.16f);
            stack.pushPose();
            stack.translate(0.0, 2.0, 0.0);
            AntaresWardRenderer.emitEllipsoidShell(buf, stack.last().pose(),
                    1.55f * pulse, 2.30f * pulse, 1.55f * pulse,
                    10, 6, t * 0.015f, 52, 188, 172, 34, 118, 248, 232, 130);
            stack.popPose();
        }

        // Golden empowerment aura ring while buffTicks > 0
        if (e.buffTicks() > 0) {
            VegaStarRenderer.drawFlatRing(buf, mat, 0.28f, 1.65f, 1.98f, 255, 224, 108, 145);
        }

        // Expanding crimson-orange AoE shockwave ring
        int pulseAge = e.aoePulse();
        if (pulseAge > 0) {
            float u = 1f - pulseAge / 16f;
            float rad = Mth.lerp(1f - (1f - u) * (1f - u), 1.4f, (float) AstralCavern.SETTINGS.mobs().tzitzimitl().aoeRadius() * 1.1f);
            int al = (int) (220 * (1f - u * u));
            VegaStarRenderer.drawFlatRing(buf, mat, 0.45f, rad * 0.80f, rad, 255, 106, 50, al);
            VegaStarRenderer.drawFlatRing(buf, mat, 0.52f, rad * 0.90f, rad * 1.04f, 255, 236, 176, al);
        }

        tess.end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        stack.popPose();
    }

    private static final class AnimatedStarfieldLayer extends RenderLayer<AstralEntities.StarmanEntity, StarmanModel> {
        AnimatedStarfieldLayer(RenderLayerParent<AstralEntities.StarmanEntity, StarmanModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                           AstralEntities.StarmanEntity entity, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            int frame = Math.floorMod(entity.tickCount / 4, STARMAN_GLOW.length);
            VertexConsumer vc = buffers.getBuffer(RenderType.eyes(STARMAN_GLOW[frame]));
            getParentModel().renderToBuffer(poseStack, vc, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
        }
    }

    // -----------------------------------------------------------------------
    // 1. STARMAN — Featureless cosmic nebula humanoid silhouette
    // -----------------------------------------------------------------------
    static final class StarmanModel extends HierarchicalModel<AstralEntities.StarmanEntity> {
        private final ModelPart root, body, head, rightArm, leftArm, rightLeg, leftLeg;

        StarmanModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            var torso = base.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 32).addBox(-4.0f, -12.0f, -2.2f, 8.0f, 12.0f, 4.4f),
                    PartPose.offset(0, 12, 0));
            torso.addOrReplaceChild("head",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f),
                    PartPose.offset(0, -12.0f, 0));
            torso.addOrReplaceChild("right_arm",
                    CubeListBuilder.create().texOffs(32, 32).addBox(-3.5f, -1.0f, -1.8f, 3.5f, 13.0f, 3.6f),
                    PartPose.offset(-4.0f, -10.5f, 0));
            torso.addOrReplaceChild("left_arm",
                    CubeListBuilder.create().texOffs(48, 32).addBox(0.0f, -1.0f, -1.8f, 3.5f, 13.0f, 3.6f),
                    PartPose.offset(4.0f, -10.5f, 0));
            base.addOrReplaceChild("right_leg",
                    CubeListBuilder.create().texOffs(0, 64).addBox(-1.9f, 0.0f, -1.9f, 3.8f, 12.0f, 3.8f),
                    PartPose.offset(-2.1f, 12.0f, 0));
            base.addOrReplaceChild("left_leg",
                    CubeListBuilder.create().texOffs(20, 64).addBox(-1.9f, 0.0f, -1.9f, 3.8f, 12.0f, 3.8f),
                    PartPose.offset(2.1f, 12.0f, 0));
            root = LayerDefinition.create(mesh, 128, 128).bakeRoot();
            body = root.getChild("body");
            head = body.getChild("head");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(AstralEntities.StarmanEntity e, float s, float a, float age, float yaw, float pitch) {
            float atk = e.action() == 1 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            float bob = Mth.sin(age * 0.09f) * 1.1f;
            body.y = 11.2f + bob;
            body.xRot = 0.06f + a * 0.14f + atk * 0.18f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD * 0.7f;
            rightArm.xRot = -0.18f + Mth.sin(age * 0.08f) * 0.12f - atk * 1.35f;
            leftArm.xRot = -0.18f - Mth.sin(age * 0.08f) * 0.12f - atk * 1.15f;
            rightArm.zRot = 0.08f;
            leftArm.zRot = -0.08f;
            rightLeg.y = 11.2f + bob;
            leftLeg.y = 11.2f + bob;
            rightLeg.xRot = 0.22f + Mth.sin(age * 0.07f) * 0.10f;
            leftLeg.xRot = 0.16f - Mth.sin(age * 0.07f) * 0.10f;
        }
    }

    // -----------------------------------------------------------------------
    // 2. OUTER FISH — Luminous 3D floating cosmic fish
    // -----------------------------------------------------------------------
    static final class OuterFishModel extends HierarchicalModel<AstralEntities.OuterFishEntity> {
        private final ModelPart root, body, tailBase, tailFin, leftFin, rightFin, dorsal;

        OuterFishModel() {
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            var b = base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-3.0f, -3.5f, -5.5f, 6.0f, 7.0f, 11.0f)
                            .texOffs(36, 0).addBox(-2.2f, -2.5f, -8.5f, 4.4f, 5.0f, 3.0f)
                            .texOffs(54, 0).addBox(-1.4f, -1.6f, -10.2f, 2.8f, 3.2f, 1.8f),
                    PartPose.offset(0, 18.0f, 0));
            b.addOrReplaceChild("dorsal",
                    CubeListBuilder.create()
                            .texOffs(0, 26).addBox(-0.5f, -3.8f, -3.2f, 1.0f, 3.8f, 7.5f)
                            .texOffs(0, 26).addBox(-0.4f, -6.2f, -0.5f, 0.8f, 2.6f, 5.5f),
                    PartPose.offset(0, -3.2f, 1.2f));
            b.addOrReplaceChild("left_fin",
                    CubeListBuilder.create()
                            .texOffs(24, 26).addBox(0.0f, -0.5f, -2.4f, 5.0f, 1.0f, 4.8f)
                            .texOffs(24, 26).addBox(4.8f, -0.4f, -1.5f, 3.2f, 0.8f, 3.2f),
                    PartPose.offset(2.8f, 1.0f, -1.5f));
            b.addOrReplaceChild("right_fin",
                    CubeListBuilder.create()
                            .texOffs(24, 36).addBox(-5.0f, -0.5f, -2.4f, 5.0f, 1.0f, 4.8f)
                            .texOffs(24, 36).addBox(-8.0f, -0.4f, -1.5f, 3.2f, 0.8f, 3.2f),
                    PartPose.offset(-2.8f, 1.0f, -1.5f));
            var tb = b.addOrReplaceChild("tail_base",
                    CubeListBuilder.create().texOffs(0, 44).addBox(-1.8f, -2.2f, 0.0f, 3.6f, 4.4f, 5.5f),
                    PartPose.offset(0, 0, 5.5f));
            tb.addOrReplaceChild("tail_fin",
                    CubeListBuilder.create()
                            .texOffs(24, 44).addBox(-0.55f, -4.5f, 0.0f, 1.1f, 4.2f, 5.0f)
                            .texOffs(24, 44).addBox(-0.45f, -7.2f, 3.2f, 0.9f, 3.2f, 4.6f)
                            .texOffs(44, 44).addBox(-0.55f, 0.3f, 0.0f, 1.1f, 4.2f, 5.0f)
                            .texOffs(44, 44).addBox(-0.45f, 4.0f, 3.2f, 0.9f, 3.2f, 4.6f),
                    PartPose.offset(0, 0, 5.2f));
            root = LayerDefinition.create(mesh, 128, 128).bakeRoot();
            body = root.getChild("body");
            dorsal = body.getChild("dorsal");
            leftFin = body.getChild("left_fin");
            rightFin = body.getChild("right_fin");
            tailBase = body.getChild("tail_base");
            tailFin = tailBase.getChild("tail_fin");
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(AstralEntities.OuterFishEntity e, float s, float a, float age, float yaw, float pitch) {
            float wave = age * 0.24f;
            body.y = 18.0f + Mth.sin(age * 0.11f) * 1.15f;
            body.xRot = pitch * Mth.DEG_TO_RAD * 0.85f;
            body.yRot = Mth.sin(wave) * 0.06f;
            tailBase.yRot = Mth.sin(wave - 0.6f) * 0.28f;
            tailFin.yRot = Mth.sin(wave - 1.3f) * 0.36f;
            dorsal.zRot = Mth.sin(wave - 0.4f) * 0.14f;
            leftFin.zRot = 0.22f + Mth.sin(age * 0.19f) * 0.30f;
            rightFin.zRot = -0.22f - Mth.sin(age * 0.19f) * 0.30f;
        }
    }

    /** Smoothly cross-fades 12 seamless starlight frames strictly masked to Gitogremitok's sword blade. */
    private static final class AnimatedBladeStarlightLayer extends RenderLayer<AstralEntities.GitogremitokEntity, GitogremitokModel> {
        AnimatedBladeStarlightLayer(RenderLayerParent<AstralEntities.GitogremitokEntity, GitogremitokModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                           AstralEntities.GitogremitokEntity entity, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            int n = GITO_BLADE_STARS.length;
            float t = ((entity.tickCount + partialTick) / 5.5f) % n;
            if (t < 0f) t += n;
            int frameA = ((int) Math.floor(t)) % n;
            int frameB = (frameA + 1) % n;
            float frac = t - (float) Math.floor(t);
            float wA = 1.0f - frac;
            float wB = frac;

            VertexConsumer vcA = buffers.getBuffer(RenderType.eyes(GITO_BLADE_STARS[frameA]));
            getParentModel().renderToBuffer(poseStack, vcA, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, wA, wA, wA, 1.0f);
            if (wB > 0.02f) {
                VertexConsumer vcB = buffers.getBuffer(RenderType.eyes(GITO_BLADE_STARS[frameB]));
                getParentModel().renderToBuffer(poseStack, vcB, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, wB, wB, wB, 1.0f);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 3. GITOGREMITOK — ~4-block sculpted navy knight w/ vertical colossal cosmic greatsword
    // -----------------------------------------------------------------------
    static final class GitogremitokModel extends HierarchicalModel<AstralEntities.GitogremitokEntity> {
        private final ModelPart root;
        private final Map<String, ModelPart> bones = new HashMap<>();
        private final Map<String, PartPose> rest = new HashMap<>();

        GitogremitokModel() {
            JsonObject geo = readGeo("/assets/solarion/models/entity/gitogremitok.geo.json");
            int texW = geo.getAsJsonArray("texture_size").get(0).getAsInt();
            int texH = geo.getAsJsonArray("texture_size").get(1).getAsInt();

            var mesh = new MeshDefinition();
            var meshRoot = mesh.getRoot();
            Map<String, PartDefinition> defs = new HashMap<>();
            var partsArr = geo.getAsJsonArray("parts");

            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                String pname = p.get("name").getAsString();
                JsonArray piv = p.getAsJsonArray("pivot");
                PartPose pose = PartPose.offset(piv.get(0).getAsFloat(), piv.get(1).getAsFloat(), piv.get(2).getAsFloat());
                PartDefinition parentDef = p.has("parent") && !p.get("parent").isJsonNull()
                        ? defs.getOrDefault(p.get("parent").getAsString(), meshRoot)
                        : meshRoot;
                defs.put(pname, parentDef.addOrReplaceChild(pname, CubeListBuilder.create(), pose));
                rest.put(pname, pose);
            }

            int idx = 0;
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                PartDefinition dst = defs.get(p.get("name").getAsString());
                for (var bEl : p.getAsJsonArray("boxes")) {
                    addGeoBox(dst, "b" + (idx++), bEl.getAsJsonObject());
                }
            }

            this.root = LayerDefinition.create(mesh, texW, texH).bakeRoot();
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                String pname = p.get("name").getAsString();
                bones.put(pname, resolve(root, p, partsArr));
            }
        }

        private static JsonObject readGeo(String path) {
            try (var in = new InputStreamReader(
                    Objects.requireNonNull(AstralEntitiesClient.class.getResourceAsStream(path)),
                    StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(in).getAsJsonObject();
            } catch (Exception e) {
                throw new RuntimeException("Failed to load geo model " + path, e);
            }
        }

        private static void addGeoBox(PartDefinition parent, String id, JsonObject bx) {
            JsonArray orig = bx.getAsJsonArray("origin");
            JsonArray sz = bx.getAsJsonArray("size");
            JsonArray uv = bx.getAsJsonArray("uv");
            float ox = orig.get(0).getAsFloat(), oy = orig.get(1).getAsFloat(), oz = orig.get(2).getAsFloat();
            float sx = sz.get(0).getAsFloat(), sy = sz.get(1).getAsFloat(), szD = sz.get(2).getAsFloat();
            int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();

            if (!bx.has("rotation") || bx.get("rotation").isJsonNull()) {
                parent.addOrReplaceChild(id,
                        CubeListBuilder.create().texOffs(u, v).addBox(ox, oy, oz, sx, sy, szD),
                        PartPose.ZERO);
                return;
            }
            JsonArray rotArr = bx.getAsJsonArray("rotation");
            JsonArray piv = rotArr.get(0).getAsJsonArray();
            float rx0 = piv.get(0).getAsFloat(), ry0 = piv.get(1).getAsFloat(), rz0 = piv.get(2).getAsFloat();
            String axis = rotArr.get(1).getAsString();
            float angRad = (float) Math.toRadians(rotArr.get(2).getAsFloat());
            float rx = "x".equals(axis) ? angRad : 0f;
            float ry = "y".equals(axis) ? angRad : 0f;
            float rz = "z".equals(axis) ? angRad : 0f;
            parent.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox - rx0, oy - ry0, oz - rz0, sx, sy, szD),
                    PartPose.offsetAndRotation(rx0, ry0, rz0, rx, ry, rz));
        }

        private static ModelPart resolve(ModelPart root, JsonObject target, JsonArray all) {
            if (!target.has("parent") || target.get("parent").isJsonNull()) {
                return root.getChild(target.get("name").getAsString());
            }
            String parentName = target.get("parent").getAsString();
            for (var el : all) {
                JsonObject cand = el.getAsJsonObject();
                if (parentName.equals(cand.get("name").getAsString())) {
                    return resolve(root, cand, all).getChild(target.get("name").getAsString());
                }
            }
            return root.getChild(target.get("name").getAsString());
        }

        @Override public ModelPart root() { return root; }

        private void reset(String key) {
            var p = bones.get(key);
            var r = rest.get(key);
            if (p != null && r != null) p.loadPose(r);
        }

        @Override public void setupAnim(AstralEntities.GitogremitokEntity e, float s, float a, float age, float yaw, float pitch) {
            for (String key : bones.keySet()) reset(key);

            float w = Mth.cos(s * 0.48f) * a;
            int act = e.action();
            float p = act > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            float cleave = act == 1 ? p : 0f;
            float wave = act == 2 ? p : 0f;

            var body = bones.get("body");
            var head = bones.get("head");
            var cape = bones.get("cape");
            var ra = bones.get("right_arm");
            var la = bones.get("left_arm");
            var rl = bones.get("right_leg");
            var ll = bones.get("left_leg");
            var hilt = bones.get("sword_hilt");

            if (body != null) {
                body.y += Mth.sin(age * 0.065f) * 0.28f;
                body.yRot = cleave * -0.36f + wave * 0.28f;
                body.xRot = 0.04f + cleave * 0.16f + wave * 0.20f;
            }
            if (head != null) {
                head.yRot = yaw * Mth.DEG_TO_RAD - (body != null ? body.yRot * 0.5f : 0f);
                head.xRot = pitch * Mth.DEG_TO_RAD;
            }
            if (cape != null) {
                cape.xRot = 0.14f + a * 0.42f + Mth.sin(age * 0.10f) * 0.05f;
            }
            if (rl != null) rl.xRot = w * 0.58f;
            if (ll != null) ll.xRot = -w * 0.58f;
            if (ra != null) {
                ra.xRot = -0.31f - w * 0.26f - cleave * 1.48f - wave * 1.62f;
                ra.zRot = 0.10f + cleave * 0.28f;
            }
            if (hilt != null) {
                // Heroic angled vertical carry in idle; full follow-through on cleave & cosmic wave
                hilt.xRot = 0.45f - cleave * 0.22f - wave * 0.18f;
            }
            if (la != null) {
                la.xRot = -0.14f + w * 0.26f - wave * 0.55f;
                la.zRot = -0.08f;
            }
        }
    }

    // -----------------------------------------------------------------------
    // 4. VEGA STAR RENDERER — Giant glowing blue star, helical streams & blast
    // -----------------------------------------------------------------------
    private static final class VegaStarRenderer extends EntityRenderer<AstralWeapons.VegaStarEntity> {
        private static final ResourceLocation WHITE_TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

        VegaStarRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(AstralWeapons.VegaStarEntity entity) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(AstralWeapons.VegaStarEntity entity, Frustum camera,
                                              double camX, double camY, double camZ) {
            return entity.distanceToSqr(camX, camY, camZ) < 160.0 * 160.0;
        }

        @Override public void render(AstralWeapons.VegaStarEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float time = e.ageTicks() + partial;
            int ph = e.phase();
            int charge = e.chargeTicks();
            float maxR = e.maxStarRadius();
            float blastR = e.blastRadius();

            stack.pushPose();
            Matrix4f mat = stack.last().pose();

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            if (ph == AstralWeapons.VegaStarEntity.PHASE_CHARGE) {
                float p = Mth.clamp(time / charge, 0f, 1f);
                float ease = 1f - (1f - p) * (1f - p) * (1f - p);
                float pulse = 0.96f + 0.06f * Mth.sin(time * 0.28f);
                float curR = maxR * (0.08f + 0.92f * ease) * pulse;

                // 8 wide-area 3D helical light ribbons converging into the star center
                drawConvergenceStreams(buf, mat, time, p, curR);
                // Multi-layered radiant blue star sphere ("Vega")
                drawStarSphere(buf, mat, curR, time, 0.85f + 0.15f * p);
                // Twin orbital plasma corona arcs hugging the forming star
                drawTiltedRing(buf, mat, curR * 1.24f, curR * 1.33f, time * 0.08f, 0.42f, 134, 221, 255, (int) (135 * p));
                drawTiltedRing(buf, mat, curR * 1.38f, curR * 1.45f, -time * 0.06f, -0.56f, 244, 251, 255, (int) (95 * p));
            } else if (ph == AstralWeapons.VegaStarEntity.PHASE_DESCENT) {
                float pulse = 0.98f + 0.05f * Mth.sin(time * 0.42f);
                float curR = maxR * pulse;
                drawDescentPlume(buf, mat, curR, time);
                drawStarSphere(buf, mat, curR, time, 1.0f);
                drawTiltedRing(buf, mat, curR * 1.22f, curR * 1.36f, time * 0.12f, 0.25f, 134, 221, 255, 165);
                // Subtle descending pressure halo below star
                drawFlatRing(buf, mat, -curR * 1.05f, curR * 1.15f, curR * 1.65f, 58, 166, 255, 130);
            } else {
                float t = Mth.clamp((time - e.impactAge()) / AstralWeapons.VegaStarEntity.BLAST_DURATION, 0f, 1f);
                float easeOut = 1f - (1f - t) * (1f - t);
                float alphaScale = 1f - t * t;
                // Supernova expanding white-blue blast dome
                float domeR = Mth.lerp(easeOut, maxR * 0.85f, blastR * 1.45f);
                emitSphere(buf, mat, domeR, 14, 10, 58, 166, 255, (int) (115 * alphaScale), 0f);
                emitSphere(buf, mat, domeR * 0.68f, 12, 8, 182, 236, 255, (int) (165 * alphaScale), 0f);
                emitSphere(buf, mat, domeR * 0.40f, 10, 6, 255, 255, 255, (int) (220 * alphaScale), 0f);
                // Wide horizontal blue + white ground shockwave rings
                float waveR = Mth.lerp(easeOut, maxR, blastR * 2.25f);
                drawFlatRing(buf, mat, 0.25f, waveR * 0.78f, waveR, 58, 166, 255, (int) (210 * alphaScale));
                drawFlatRing(buf, mat, 0.35f, waveR * 0.90f, waveR * 1.04f, 244, 251, 255, (int) (235 * alphaScale));
                // Counter-tilted sapphire supernova rings
                drawTiltedRing(buf, mat, waveR * 0.62f, waveR * 0.74f, time * 0.05f, 0.58f, 134, 221, 255, (int) (180 * alphaScale));
                drawTiltedRing(buf, mat, waveR * 0.54f, waveR * 0.64f, -time * 0.06f, -0.52f, 23, 66, 168, (int) (165 * alphaScale));
            }

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popPose();
        }

        private static void drawStarSphere(BufferBuilder buf, Matrix4f mat, float r, float time, float intensity) {
            // 1) Brilliant white-cyan incandescent core
            emitSphere(buf, mat, r * 0.58f, 14, 10, 248, 253, 255, (int) (235 * intensity), time * 0.04f);
            // 2) Rotating vivid sapphire-cobalt photosphere with plasma shimmer
            emitSphere(buf, mat, r * 0.84f, 18, 12, 52, 152, 255, (int) (175 * intensity), -time * 0.055f);
            // 3) Luminous pale-blue outer corona
            emitSphere(buf, mat, r * 1.04f, 16, 10, 124, 212, 255, (int) (82 * intensity), time * 0.03f);
            // 4) Soft wide celestial glow shell
            emitSphere(buf, mat, r * 1.26f, 12, 8, 23, 76, 198, (int) (42 * intensity), -time * 0.02f);
        }

        private static void emitSphere(BufferBuilder buf, Matrix4f mat, float radius,
                                       int slices, int stacks, int r, int g, int b, int a, float yawSpin) {
            if (a <= 2 || radius <= 0.02f) return;
            for (int st = 0; st < stacks; st++) {
                float p0 = (float) (-Math.PI * 0.5 + Math.PI * st / stacks);
                float p1 = (float) (-Math.PI * 0.5 + Math.PI * (st + 1) / stacks);
                float cp0 = Mth.cos(p0), sp0 = Mth.sin(p0);
                float cp1 = Mth.cos(p1), sp1 = Mth.sin(p1);
                for (int sl = 0; sl < slices; sl++) {
                    float t0 = yawSpin + (float) (Math.PI * 2.0 * sl / slices);
                    float t1 = yawSpin + (float) (Math.PI * 2.0 * (sl + 1) / slices);
                    float x00 = cp0 * Mth.cos(t0) * radius, y00 = sp0 * radius, z00 = cp0 * Mth.sin(t0) * radius;
                    float x10 = cp0 * Mth.cos(t1) * radius, y10 = sp0 * radius, z10 = cp0 * Mth.sin(t1) * radius;
                    float x11 = cp1 * Mth.cos(t1) * radius, y11 = sp1 * radius, z11 = cp1 * Mth.sin(t1) * radius;
                    float x01 = cp1 * Mth.cos(t0) * radius, y01 = sp1 * radius, z01 = cp1 * Mth.sin(t0) * radius;
                    buf.vertex(mat, x00, y00, z00).color(r, g, b, a).endVertex();
                    buf.vertex(mat, x10, y10, z10).color(r, g, b, a).endVertex();
                    buf.vertex(mat, x11, y11, z11).color(r, g, b, a).endVertex();
                    buf.vertex(mat, x01, y01, z01).color(r, g, b, a).endVertex();
                }
            }
        }

        private static void drawConvergenceStreams(BufferBuilder buf, Matrix4f mat, float time, float p, float curR) {
            int streams = 8;
            int segs = 16;
            float outer = 16.5f + (1f - p) * 4.0f;
            float spinRate = 0.045f + p * 0.065f;
            for (int s = 0; s < streams; s++) {
                float baseA = (float) (s * Math.PI * 2.0 / streams) + time * spinRate;
                float yAmp = ((s % 2 == 0) ? 1f : -1f) * (3.2f + (s % 3) * 1.4f);
                boolean pale = (s % 2 == 0);
                int cr = pale ? 210 : 62;
                int cg = pale ? 242 : 168;
                int cb = 255;
                for (int i = 0; i < segs; i++) {
                    float u0 = i / (float) segs;
                    float u1 = (i + 1) / (float) segs;
                    float r0 = Mth.lerp(u0, outer, curR * 0.6f);
                    float r1 = Mth.lerp(u1, outer, curR * 0.6f);
                    float a0 = baseA + u0 * 2.4f;
                    float a1 = baseA + u1 * 2.4f;
                    float y0 = yAmp * (1f - u0) * Mth.sin(u0 * Mth.PI + s * 0.7f);
                    float y1 = yAmp * (1f - u1) * Mth.sin(u1 * Mth.PI + s * 0.7f);
                    float hw0 = 0.14f + 0.16f * (1f - u0) * (0.4f + 0.6f * p);
                    float hw1 = 0.14f + 0.16f * (1f - u1) * (0.4f + 0.6f * p);
                    int al0 = (int) (Math.sin(u0 * Math.PI) * (95 + 115 * p));
                    int al1 = (int) (Math.sin(u1 * Math.PI) * (95 + 115 * p));
                    float x0 = Mth.cos(a0) * r0, z0 = Mth.sin(a0) * r0;
                    float x1 = Mth.cos(a1) * r1, z1 = Mth.sin(a1) * r1;
                    buf.vertex(mat, x0, y0 - hw0, z0).color(cr, cg, cb, al0).endVertex();
                    buf.vertex(mat, x0, y0 + hw0, z0).color(cr, cg, cb, al0).endVertex();
                    buf.vertex(mat, x1, y1 + hw1, z1).color(cr, cg, cb, al1).endVertex();
                    buf.vertex(mat, x1, y1 - hw1, z1).color(cr, cg, cb, al1).endVertex();
                }
            }
        }

        private static void drawDescentPlume(BufferBuilder buf, Matrix4f mat, float r, float time) {
            int segs = 14;
            float height = r * 4.2f;
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / segs) + time * 0.14f;
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs) + time * 0.14f;
                float rb = r * 0.88f;
                float rt = r * 0.16f;
                buf.vertex(mat, Mth.cos(a0) * rb, 0f, Mth.sin(a0) * rb).color(134, 221, 255, 165).endVertex();
                buf.vertex(mat, Mth.cos(a1) * rb, 0f, Mth.sin(a1) * rb).color(134, 221, 255, 165).endVertex();
                buf.vertex(mat, Mth.cos(a1) * rt, height, Mth.sin(a1) * rt).color(24, 88, 220, 0).endVertex();
                buf.vertex(mat, Mth.cos(a0) * rt, height, Mth.sin(a0) * rt).color(24, 88, 220, 0).endVertex();
            }
        }

        private static void drawFlatRing(BufferBuilder buf, Matrix4f mat, float y,
                                         float rIn, float rOut, int cr, int cg, int cb, int alpha) {
            if (alpha <= 2) return;
            int segs = 32;
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / segs);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                buf.vertex(mat, c0 * rIn, y, s0 * rIn).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, c1 * rIn, y, s1 * rIn).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, c1 * rOut, y, s1 * rOut).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, c0 * rOut, y, s0 * rOut).color(cr, cg, cb, alpha).endVertex();
            }
        }

        private static void drawTiltedRing(BufferBuilder buf, Matrix4f mat, float rIn, float rOut,
                                           float spin, float tiltX, int cr, int cg, int cb, int alpha) {
            if (alpha <= 2) return;
            int segs = 28;
            float ct = Mth.cos(tiltX), st = Mth.sin(tiltX);
            for (int i = 0; i < segs; i++) {
                float a0 = spin + (float) (i * Math.PI * 2.0 / segs);
                float a1 = spin + (float) ((i + 1) * Math.PI * 2.0 / segs);
                float lx0 = Mth.cos(a0), lz0 = Mth.sin(a0);
                float lx1 = Mth.cos(a1), lz1 = Mth.sin(a1);
                float yi0 = -lz0 * st * rIn, zi0 = lz0 * ct * rIn;
                float yi1 = -lz1 * st * rIn, zi1 = lz1 * ct * rIn;
                float yo0 = -lz0 * st * rOut, zo0 = lz0 * ct * rOut;
                float yo1 = -lz1 * st * rOut, zo1 = lz1 * ct * rOut;
                buf.vertex(mat, lx0 * rIn, yi0, zi0).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, lx1 * rIn, yi1, zi1).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, lx1 * rOut, yo1, zo1).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, lx0 * rOut, yo0, zo0).color(cr, cg, cb, alpha).endVertex();
            }
        }
    }

    // -----------------------------------------------------------------------
    // 5. ANTARES WARD RENDERER — Orange Stellar Barrier & Tilted Blue Hymetius Ring
    // -----------------------------------------------------------------------
    private static final class AntaresWardRenderer extends EntityRenderer<AstralWeapons.AntaresWardEntity> {
        private static final ResourceLocation WHITE_TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

        AntaresWardRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(AstralWeapons.AntaresWardEntity entity) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(AstralWeapons.AntaresWardEntity entity, Frustum camera,
                                              double camX, double camY, double camZ) {
            return entity.distanceToSqr(camX, camY, camZ) < 96.0 * 96.0;
        }

        @Override public void render(AstralWeapons.AntaresWardEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            var owner = e.level().getEntity(e.ownerEntityId());
            boolean firstPersonOwner = owner != null && owner == mc.player
                    && mc.options.getCameraType().isFirstPerson();
            float time = e.ageTicks() + partial;
            float baseH = owner != null ? owner.getBbHeight() * 0.55f : 1.0f;
            float orbitR = e.orbitRadius();
            float hpRatio = Mth.clamp(e.hp() / e.capacity(), 0f, 1f);
            float pulse = 0.94f + 0.06f * Mth.sin(time * 0.14f);

            stack.pushPose();
            stack.translate(0.0, baseH, 0.0);
            Matrix4f mat = stack.last().pose();

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            // 1) Orange supergiant barrier shell (3rd-person / other players only so 1st-person stays unobstructed)
            if (!firstPersonOwner) {
                float rx = 1.08f * pulse;
                float ry = 1.32f * pulse;
                float rz = 1.08f * pulse;
                int panelA = (int) (36 + 24 * (1f - hpRatio));
                int frameA = (int) (140 + 40 * Mth.sin(time * 0.18f));
                emitEllipsoidShell(buf, mat, rx, ry, rz, 10, 6, time * 0.015f,
                        255, 118, 36, panelA, 255, 186, 82, frameA);
                // Soft warm orange-crimson corona halo
                VegaStarRenderer.emitSphere(buf, mat, 1.38f * pulse, 12, 8, 235, 68, 24, 24, -time * 0.02f);
                // Subtle golden inner stellar shimmer
                VegaStarRenderer.emitSphere(buf, mat, 0.96f * pulse, 10, 6, 255, 186, 82, 22, time * 0.03f);
            }

            // 2-3) Base Antares ONLY: obliquely tilted blue Hymetius ring & 4 blue plasma orbs.
            // Nova Antares displays exclusively the 4 colored Tzitzimitl orbiting planets.
            if (!e.isNovaMode()) {
                float spin = time * AstralWeapons.AntaresWardEntity.RING_SPEED;
                float tilt = AstralWeapons.AntaresWardEntity.RING_TILT_RAD;
                VegaStarRenderer.drawTiltedRing(buf, mat, orbitR * 0.90f, orbitR * 1.12f, spin, tilt, 28, 72, 210, 120);
                VegaStarRenderer.drawTiltedRing(buf, mat, orbitR * 0.96f, orbitR * 1.05f, -spin * 0.7f, tilt, 92, 188, 255, 185);

                for (int k = 0; k < 4; k++) {
                    float orbA = spin + k * Mth.HALF_PI;
                    emitOrbitOrb(buf, mat, orbitR, orbA, tilt);
                    emitOrbitTrail(buf, mat, orbitR, orbA, tilt);
                }
            }

            // 4) Nova Antares: 4 autonomous Tzitzimitl color-coded orbiting planets + telegraphs!
            if (e.isNovaMode()) {
                float pOrbitR = 2.45f;
                float pOrbitY = 0.45f;
                float pSpeed = 0.042f;
                int active = e.activePlanet();
                int[][] idleRgb = {
                        {194, 78, 46},   // 0: Crimson-Orange (AoE)
                        {44, 138, 176},  // 1: Cyan-Blue (Barrier Heal)
                        {186, 144, 52},  // 2: Gold (Buff)
                        {86, 70, 178}    // 3: Violet (Star Volley)
                };
                int[][] flareRgb = {
                        {255, 106, 50},
                        {82, 226, 255},
                        {255, 226, 104},
                        {172, 138, 255}
                };
                VegaStarRenderer.drawFlatRing(buf, mat, pOrbitY, pOrbitR - 0.03f, pOrbitR + 0.03f, 128, 162, 224, 52);
                var camRot = this.entityRenderDispatcher.cameraOrientation();
                for (int i = 0; i < 4; i++) {
                    float a = time * pSpeed + i * Mth.HALF_PI;
                    float px = Mth.cos(a) * pOrbitR;
                    float pz = Mth.sin(a) * pOrbitR;
                    float py = pOrbitY + Mth.sin(time * 0.09f + i * 1.5f) * 0.12f;
                    boolean flaring = (active == i);
                    mat.translate(px, py, pz);
                    if (flaring) {
                        float fp = 0.92f + 0.16f * Mth.sin(time * 0.55f);
                        float pr = 0.36f * fp;
                        VegaStarRenderer.emitSphere(buf, mat, pr * 0.55f, 10, 6, 255, 255, 255, 250, time * 0.08f);
                        VegaStarRenderer.emitSphere(buf, mat, pr, 12, 8, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 235, -time * 0.06f);
                        VegaStarRenderer.emitSphere(buf, mat, pr * 1.55f, 10, 6, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 95, 0f);
                        VegaStarRenderer.drawFlatRing(buf, mat, 0f, pr * 1.32f, pr * 1.62f, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 190);
                    } else {
                        VegaStarRenderer.emitSphere(buf, mat, 0.20f, 10, 6, idleRgb[i][0], idleRgb[i][1], idleRgb[i][2], 150, time * 0.02f);
                        VegaStarRenderer.emitSphere(buf, mat, 0.28f, 8, 5, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 46, 0f);
                    }
                    mat.translate(-px, -py, -pz);
                    if (flaring) {
                        stack.pushPose();
                        stack.translate(px, py, pz);
                        stack.mulPose(camRot);
                        PocketStarRenderer.emitSpike(buf, stack.last().pose(), 1.15f, 0.08f,
                                255, 255, 255, flareRgb[i][0], flareRgb[i][1], flareRgb[i][2], 230);
                        stack.popPose();
                    }
                }
                if (e.buffTicks() > 0) {
                    VegaStarRenderer.drawFlatRing(buf, mat, -baseH + 0.16f, 1.55f, 1.88f, 255, 224, 108, 145);
                }
                int pulseAge = e.aoePulse();
                if (pulseAge > 0) {
                    float u = 1f - pulseAge / 16f;
                    float rad = Mth.lerp(1f - (1f - u) * (1f - u), 1.4f,
                            (float) AstralWeaponsRules.DATA.novaAntaresCore().aoeRadius() * 1.05f);
                    int al = (int) (215 * (1f - u * u));
                    VegaStarRenderer.drawFlatRing(buf, mat, -baseH + 0.35f, rad * 0.80f, rad, 255, 106, 50, al);
                    VegaStarRenderer.drawFlatRing(buf, mat, -baseH + 0.42f, rad * 0.90f, rad * 1.04f, 255, 236, 176, al);
                }
            }

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popPose();
        }

        private static void emitEllipsoidShell(BufferBuilder buf, Matrix4f mat,
                                               float rx, float ry, float rz, int slices, int stacks, float spin,
                                               int pr, int pg, int pb, int pa,
                                               int lr, int lg, int lb, int la) {
            for (int st = 0; st < stacks; st++) {
                float p0 = (float) (-Math.PI * 0.48 + Math.PI * 0.96 * st / stacks);
                float p1 = (float) (-Math.PI * 0.48 + Math.PI * 0.96 * (st + 1) / stacks);
                float cp0 = Mth.cos(p0), sp0 = Mth.sin(p0);
                float cp1 = Mth.cos(p1), sp1 = Mth.sin(p1);
                for (int sl = 0; sl < slices; sl++) {
                    float off = (st % 2) * (Mth.PI / slices);
                    float t0 = spin + off + (float) (Math.PI * 2.0 * sl / slices);
                    float t1 = spin + off + (float) (Math.PI * 2.0 * (sl + 1) / slices);
                    float x00 = cp0 * Mth.cos(t0) * rx, y00 = sp0 * ry, z00 = cp0 * Mth.sin(t0) * rz;
                    float x10 = cp0 * Mth.cos(t1) * rx, y10 = sp0 * ry, z10 = cp0 * Mth.sin(t1) * rz;
                    float x11 = cp1 * Mth.cos(t1) * rx, y11 = sp1 * ry, z11 = cp1 * Mth.sin(t1) * rz;
                    float x01 = cp1 * Mth.cos(t0) * rx, y01 = sp1 * ry, z01 = cp1 * Mth.sin(t0) * rz;
                    int cellA = pa + ((sl + st) % 2 == 0 ? 10 : 0);
                    buf.vertex(mat, x00, y00, z00).color(pr, pg, pb, cellA).endVertex();
                    buf.vertex(mat, x10, y10, z10).color(pr, pg, pb, cellA).endVertex();
                    buf.vertex(mat, x11, y11, z11).color(pr, pg, pb, cellA).endVertex();
                    buf.vertex(mat, x01, y01, z01).color(pr, pg, pb, cellA).endVertex();
                    // Facet wireframe edge bands
                    float w = 0.028f;
                    buf.vertex(mat, x00, y00 - w, z00).color(lr, lg, lb, la).endVertex();
                    buf.vertex(mat, x10, y10 - w, z10).color(lr, lg, lb, la).endVertex();
                    buf.vertex(mat, x10, y10 + w, z10).color(lr, lg, lb, la).endVertex();
                    buf.vertex(mat, x00, y00 + w, z00).color(lr, lg, lb, la).endVertex();
                    buf.vertex(mat, x00 - w, y00, z00).color(lr, lg, lb, la).endVertex();
                    buf.vertex(mat, x00 + w, y00, z00).color(lr, lg, lb, la).endVertex();
                    buf.vertex(mat, x01 + w, y01, z01).color(lr, lg, lb, la).endVertex();
                    buf.vertex(mat, x01 - w, y01, z01).color(lr, lg, lb, la).endVertex();
                }
            }
        }

        private static void emitOrbitOrb(BufferBuilder buf, Matrix4f mat, float r, float angle, float tilt) {
            float ct = Mth.cos(tilt), st = Mth.sin(tilt);
            float lx = Mth.cos(angle) * r;
            float lz = Mth.sin(angle) * r;
            float ox = lx;
            float oy = -lz * st;
            float oz = lz * ct;
            mat.translate(ox, oy, oz);
            VegaStarRenderer.emitSphere(buf, mat, 0.24f, 8, 5, 196, 238, 255, 225, 0f);
            VegaStarRenderer.emitSphere(buf, mat, 0.40f, 8, 5, 48, 148, 255, 120, 0f);
            mat.translate(-ox, -oy, -oz);
        }

        private static void emitOrbitTrail(BufferBuilder buf, Matrix4f mat, float r, float headAngle, float tilt) {
            float ct = Mth.cos(tilt), st = Mth.sin(tilt);
            int segs = 10;
            float arc = 0.85f;
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float a0 = headAngle - arc * (1f - u0);
                float a1 = headAngle - arc * (1f - u1);
                float x0 = Mth.cos(a0) * r, zl0 = Mth.sin(a0) * r;
                float y0 = -zl0 * st, z0 = zl0 * ct;
                float x1 = Mth.cos(a1) * r, zl1 = Mth.sin(a1) * r;
                float y1 = -zl1 * st, z1 = zl1 * ct;
                float hw0 = 0.06f + 0.12f * u0;
                float hw1 = 0.06f + 0.12f * u1;
                int al0 = (int) (185 * u0);
                int al1 = (int) (185 * u1);
                buf.vertex(mat, x0, y0 - hw0, z0).color(72, 178, 255, al0).endVertex();
                buf.vertex(mat, x0, y0 + hw0, z0).color(72, 178, 255, al0).endVertex();
                buf.vertex(mat, x1, y1 + hw1, z1).color(162, 228, 255, al1).endVertex();
                buf.vertex(mat, x1, y1 - hw1, z1).color(162, 228, 255, al1).endVertex();
            }
        }
    }

    // -----------------------------------------------------------------------
    // 6. POCKET STAR RENDERER — Pure Astronomical Stars in Pocket Space Sky
    // -----------------------------------------------------------------------
    private static final class PocketStarRenderer extends EntityRenderer<AstralWeapons.PocketStarEntity> {
        private static final ResourceLocation WHITE_TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

        PocketStarRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(AstralWeapons.PocketStarEntity entity) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(AstralWeapons.PocketStarEntity entity, Frustum camera,
                                              double camX, double camY, double camZ) {
            return entity.distanceToSqr(camX, camY, camZ) < 180.0 * 180.0;
        }

        @Override public void render(AstralWeapons.PocketStarEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            int kind = e.starKind();
            float t = e.tickCount + partial + (e.seed() % 360) * 0.25f;

            // Spectral class palettes & sizes (A1V Sirius, A0V Vega, A7V oblate Altair, M1.5Iab Antares)
            float radius, yScale, spikeMult, speed;
            int coreR, coreG, coreB, midR, midG, midB, corR, corG, corB;
            switch (kind) {
                case AstralWeapons.PocketStarEntity.STAR_VEGA -> {
                    radius = 1.18f; yScale = 1.0f; spikeMult = 4.6f; speed = 0.06f;
                    coreR = 246; coreG = 252; coreB = 255;
                    midR = 124; midG = 206; midB = 255;
                    corR = 40; corG = 114; corB = 255;
                }
                case AstralWeapons.PocketStarEntity.STAR_ALTAIR -> {
                    radius = 1.06f; yScale = 0.86f; spikeMult = 4.0f; speed = 0.075f;
                    coreR = 255; coreG = 254; coreB = 238;
                    midR = 255; midG = 232; midB = 160;
                    corR = 232; corG = 178; corB = 76;
                }
                case AstralWeapons.PocketStarEntity.STAR_ANTARES -> {
                    radius = 1.75f; yScale = 1.0f; spikeMult = 3.6f; speed = 0.032f;
                    coreR = 255; coreG = 226; coreB = 174;
                    midR = 255; midG = 112; midB = 44;
                    corR = 206; corG = 36; corB = 24;
                }
                default -> { // STAR_SIRIUS — brightest blue-white star
                    radius = 1.30f; yScale = 1.0f; spikeMult = 5.4f; speed = 0.085f;
                    coreR = 255; coreG = 255; coreB = 255;
                    midR = 188; midG = 234; midB = 255;
                    corR = 88; corG = 180; corB = 255;
                }
            }

            float scint = 0.90f + 0.12f * Mth.sin(t * speed) + 0.04f * Mth.sin(t * speed * 2.3f);
            float r = radius * (0.96f + 0.05f * scint);

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            // 1) Pure luminous 3D star sphere (oblate for rapid-rotating Altair)
            stack.pushPose();
            stack.scale(1.0f, yScale, 1.0f);
            Matrix4f sm = stack.last().pose();
            VegaStarRenderer.emitSphere(buf, sm, r * 0.56f, 14, 10, coreR, coreG, coreB, 250, t * 0.01f);
            VegaStarRenderer.emitSphere(buf, sm, r * 0.88f, 14, 10, midR, midG, midB, (int) (185 * scint), -t * 0.015f);
            VegaStarRenderer.emitSphere(buf, sm, r * 1.38f, 12, 8, corR, corG, corB, (int) (72 * scint), t * 0.008f);
            stack.popPose();

            // 2) Camera-facing crisp diffraction spikes & soft circular atmospheric bloom
            stack.pushPose();
            stack.mulPose(this.entityRenderDispatcher.cameraOrientation());
            Matrix4f bm = stack.last().pose();
            float bloom = r * 2.45f * scint;
            emitBillboardHalo(buf, bm, bloom, corR, corG, corB, 56);
            emitBillboardHalo(buf, bm, bloom * 0.55f, midR, midG, midB, 96);
            float spikeLen = r * spikeMult * scint;
            float spikeW = r * 0.14f;
            emitSpike(buf, bm, spikeLen, spikeW, coreR, coreG, coreB, midR, midG, midB, 225);
            emitSpike(buf, bm, spikeLen * 0.48f, spikeW * 0.72f, coreR, coreG, coreB, corR, corG, corB, 140, Mth.PI * 0.25f);
            stack.popPose();

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }

        private static void emitBillboardHalo(BufferBuilder buf, Matrix4f m, float rad, int r, int g, int b, int a) {
            int segs = 16;
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / segs);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
                buf.vertex(m, 0, 0, 0).color(r, g, b, a).endVertex();
                buf.vertex(m, Mth.cos(a0) * rad, Mth.sin(a0) * rad, 0).color(r, g, b, 0).endVertex();
                buf.vertex(m, Mth.cos(a1) * rad, Mth.sin(a1) * rad, 0).color(r, g, b, 0).endVertex();
                buf.vertex(m, 0, 0, 0).color(r, g, b, a).endVertex();
            }
        }

        private static void emitSpike(BufferBuilder buf, Matrix4f m, float len, float halfW,
                                      int cr, int cg, int cb, int tr, int tg, int tb, int alpha) {
            emitSpike(buf, m, len, halfW, cr, cg, cb, tr, tg, tb, alpha, 0f);
        }

        private static void emitSpike(BufferBuilder buf, Matrix4f m, float len, float halfW,
                                      int cr, int cg, int cb, int tr, int tg, int tb, int alpha, float rot) {
            for (int i = 0; i < 4; i++) {
                float a = rot + i * Mth.HALF_PI;
                float dx = Mth.cos(a), dy = Mth.sin(a);
                float nx = -dy * halfW, ny = dx * halfW;
                buf.vertex(m, nx, ny, 0).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(m, -nx, -ny, 0).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(m, dx * len, dy * len, 0).color(tr, tg, tb, 0).endVertex();
                buf.vertex(m, dx * len, dy * len, 0).color(tr, tg, tb, 0).endVertex();
            }
        }
    }

    // -----------------------------------------------------------------------
    // 7. TZITZIMITL — Sculpted Mesoamerican Eclipse-Skeleton Star Deity Model
    // -----------------------------------------------------------------------
    static final class TzitzimitlModel extends HierarchicalModel<AstralEntities.TzitzimitlEntity> {
        private final ModelPart root;
        private final Map<String, ModelPart> bones = new HashMap<>();
        private final Map<String, PartPose> rest = new HashMap<>();

        TzitzimitlModel() {
            JsonObject geo = GitogremitokModel.readGeo("/assets/solarion/models/entity/tzitzimitl.geo.json");
            int texW = geo.getAsJsonArray("texture_size").get(0).getAsInt();
            int texH = geo.getAsJsonArray("texture_size").get(1).getAsInt();
            var mesh = new MeshDefinition();
            var meshRoot = mesh.getRoot();
            Map<String, PartDefinition> defs = new HashMap<>();
            var partsArr = geo.getAsJsonArray("parts");

            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                String pname = p.get("name").getAsString();
                JsonArray piv = p.getAsJsonArray("pivot");
                PartPose pose = PartPose.offset(piv.get(0).getAsFloat(), piv.get(1).getAsFloat(), piv.get(2).getAsFloat());
                PartDefinition parentDef = p.has("parent") && !p.get("parent").isJsonNull()
                        ? defs.getOrDefault(p.get("parent").getAsString(), meshRoot)
                        : meshRoot;
                defs.put(pname, parentDef.addOrReplaceChild(pname, CubeListBuilder.create(), pose));
                rest.put(pname, pose);
            }
            int idx = 0;
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                PartDefinition dst = defs.get(p.get("name").getAsString());
                for (var bEl : p.getAsJsonArray("boxes")) {
                    GitogremitokModel.addGeoBox(dst, "t" + (idx++), bEl.getAsJsonObject());
                }
            }
            this.root = LayerDefinition.create(mesh, texW, texH).bakeRoot();
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                String pname = p.get("name").getAsString();
                bones.put(pname, GitogremitokModel.resolve(root, p, partsArr));
            }
        }

        @Override public ModelPart root() { return root; }

        private void reset(String key) {
            var p = bones.get(key);
            var r = rest.get(key);
            if (p != null && r != null) p.loadPose(r);
        }

        @Override public void setupAnim(AstralEntities.TzitzimitlEntity e, float s, float a, float age, float yaw, float pitch) {
            for (String key : bones.keySet()) reset(key);
            int act = e.action();
            float p = act > 0 ? Mth.sin(e.actionProgress() * Mth.PI) : 0f;
            float claw = act == 1 ? p : 0f;
            float cast = act == 2 ? p : 0f;

            var body = bones.get("body");
            var head = bones.get("head");
            var halo = bones.get("crown_halo");
            var ra = bones.get("right_arm");
            var la = bones.get("left_arm");
            var cb = bones.get("cloak_back");
            var cl = bones.get("cloak_left");
            var cr = bones.get("cloak_right");
            var spine = bones.get("lower_spine");

            float hover = Mth.sin(age * 0.08f) * 1.15f;
            if (body != null) {
                body.y += hover;
                body.xRot = 0.06f + a * 0.14f + claw * 0.18f - cast * 0.12f;
                body.yRot = claw * -0.32f;
            }
            if (head != null) {
                head.yRot = yaw * Mth.DEG_TO_RAD * 0.8f;
                head.xRot = pitch * Mth.DEG_TO_RAD * 0.7f;
            }
            if (halo != null) {
                halo.zRot = age * 0.028f + cast * 0.35f;
            }
            if (ra != null) {
                ra.xRot = -0.22f + Mth.sin(age * 0.07f) * 0.08f - claw * 1.45f - cast * 1.15f;
                ra.zRot = 0.14f + claw * 0.28f + cast * 0.32f;
            }
            if (la != null) {
                la.xRot = -0.22f - Mth.sin(age * 0.07f) * 0.08f - claw * 0.55f - cast * 1.15f;
                la.zRot = -0.14f - cast * 0.32f;
            }
            float sway = Mth.sin(age * 0.10f) * 0.10f;
            if (cb != null) cb.xRot = 0.16f + a * 0.35f + sway;
            if (cl != null) cl.zRot = -0.08f - sway * 0.6f;
            if (cr != null) cr.zRot = 0.08f + sway * 0.6f;
            if (spine != null) spine.zRot = Mth.sin(age * 0.09f) * 0.05f;
        }
    }

    // -----------------------------------------------------------------------
    // 8. TZITZIMITL SUMMON RENDERER — Eclipse Core, Rings & Arrival Flash
    // -----------------------------------------------------------------------
    private static final class TzitzimitlSummonRenderer extends EntityRenderer<AstralEntities.TzitzimitlSummonEntity> {
        private static final ResourceLocation WHITE_TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

        TzitzimitlSummonRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(AstralEntities.TzitzimitlSummonEntity entity) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(AstralEntities.TzitzimitlSummonEntity entity, Frustum camera,
                                              double camX, double camY, double camZ) {
            return entity.distanceToSqr(camX, camY, camZ) < 140.0 * 140.0;
        }

        @Override public void render(AstralEntities.TzitzimitlSummonEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float time = e.ageTicks() + partial;
            float dur = e.durationTicks();
            boolean done = e.manifested();

            stack.pushPose();
            stack.translate(0.0, 1.9, 0.0);
            Matrix4f mat = stack.last().pose();

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            if (!done) {
                float p = Mth.clamp(time / dur, 0f, 1f);
                float ease = 1f - (1f - p) * (1f - p);
                float pulse = 0.95f + 0.08f * Mth.sin(time * 0.35f);
                float r = (0.35f + 1.65f * ease) * pulse;
                // Eclipsed solar-core sphere (indigo void core + bright turquoise + gilded corona)
                VegaStarRenderer.emitSphere(buf, mat, r * 0.56f, 14, 10, 26, 22, 74, (int) (240 * (0.4f + 0.6f * p)), time * 0.04f);
                VegaStarRenderer.emitSphere(buf, mat, r * 0.85f, 14, 10, 136, 232, 255, (int) (140 * p), -time * 0.06f);
                VegaStarRenderer.emitSphere(buf, mat, r * 1.15f, 12, 8, 255, 216, 120, (int) (85 * p), time * 0.03f);
                // Counter-rotating gilded & cyan astrolabe rings
                VegaStarRenderer.drawTiltedRing(buf, mat, r * 1.25f, r * 1.42f, time * 0.09f, 0.45f, 255, 216, 120, (int) (190 * p));
                VegaStarRenderer.drawTiltedRing(buf, mat, r * 1.48f, r * 1.64f, -time * 0.07f, -0.52f, 136, 232, 255, (int) (175 * p));
                // Ascending thin pillar of eclipse light
                emitBeamColumn(buf, mat, 0.45f + 0.65f * p, -1.9f, 12.0f, 136, 232, 255, (int) (95 * p));
            } else {
                float t = Mth.clamp((time - dur) / AstralEntities.TzitzimitlSummonEntity.AFTERMATH_TICKS, 0f, 1f);
                float alpha = 1f - t * t;
                float dome = Mth.lerp(1f - (1f - t) * (1f - t), 1.6f, 7.5f);
                VegaStarRenderer.emitSphere(buf, mat, dome, 14, 10, 136, 232, 255, (int) (120 * alpha), 0f);
                VegaStarRenderer.emitSphere(buf, mat, dome * 0.58f, 12, 8, 255, 216, 120, (int) (160 * alpha), 0f);
                VegaStarRenderer.drawFlatRing(buf, mat, -1.6f, dome * 0.72f, dome * 1.25f, 136, 232, 255, (int) (200 * alpha));
            }

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popPose();
        }

        private static void emitBeamColumn(BufferBuilder buf, Matrix4f mat, float r, float yBot, float yTop,
                                           int cr, int cg, int cb, int alpha) {
            int segs = 12;
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / segs);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
                float x0 = Mth.cos(a0) * r, z0 = Mth.sin(a0) * r;
                float x1 = Mth.cos(a1) * r, z1 = Mth.sin(a1) * r;
                buf.vertex(mat, x0, yBot, z0).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, x1, yBot, z1).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, x1, yTop, z1).color(cr, cg, cb, 0).endVertex();
                buf.vertex(mat, x0, yTop, z0).color(cr, cg, cb, 0).endVertex();
            }
        }
    }

    // -----------------------------------------------------------------------
    // 9. TZITZIMITL SUPERNOVA RENDERER — Sparkling Heavy-Element Starlight Burst
    // -----------------------------------------------------------------------
    private static final class TzitzimitlSupernovaRenderer extends EntityRenderer<AstralEntities.TzitzimitlSupernovaEntity> {
        private static final ResourceLocation WHITE_TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");
        private static final int[][] SPARK_COLS = {
                {255, 216, 120}, // gold
                {124, 232, 255}, // cyan
                {242, 250, 255}, // platinum white
                {216, 136, 255}  // nebula violet
        };

        TzitzimitlSupernovaRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(AstralEntities.TzitzimitlSupernovaEntity entity) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(AstralEntities.TzitzimitlSupernovaEntity entity, Frustum camera,
                                              double camX, double camY, double camZ) {
            return entity.distanceToSqr(camX, camY, camZ) < 140.0 * 140.0;
        }

        @Override public void render(AstralEntities.TzitzimitlSupernovaEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float time = e.ageTicks() + partial;
            float dur = e.durationTicks();
            float p = Mth.clamp(time / dur, 0f, 1f);
            float fade = 1f - p * p;
            float maxR = e.radius();

            stack.pushPose();
            Matrix4f mat = stack.last().pose();

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            // 1) Initial iridescent flash dome (fades smoothly over first 28 ticks)
            if (time < 28f) {
                float u = time / 28f;
                float flashA = 1f - u * u;
                float domeR = Mth.lerp(1f - (1f - u) * (1f - u), 0.8f, maxR * 1.15f);
                VegaStarRenderer.emitSphere(buf, mat, domeR, 14, 10, 124, 232, 255, (int) (115 * flashA), 0f);
                VegaStarRenderer.emitSphere(buf, mat, domeR * 0.64f, 12, 8, 255, 216, 120, (int) (160 * flashA), 0f);
                VegaStarRenderer.emitSphere(buf, mat, domeR * 0.35f, 10, 6, 255, 255, 255, (int) (235 * flashA), 0f);
            }

            // 2) Counter-tilted multi-hue heavy-element nebula rings
            float ringR = maxR * (0.45f + 0.72f * (1f - (1f - p) * (1f - p)));
            VegaStarRenderer.drawTiltedRing(buf, mat, ringR * 0.86f, ringR, time * 0.045f, 0.35f, 124, 232, 255, (int) (175 * fade));
            VegaStarRenderer.drawTiltedRing(buf, mat, ringR * 0.72f, ringR * 0.84f, -time * 0.055f, -0.44f, 255, 216, 120, (int) (165 * fade));

            // 3) 36 twinkling heavy-element 4-point diamond sparkles drifting outward
            var camRot = this.entityRenderDispatcher.cameraOrientation();
            for (int i = 0; i < 36; i++) {
                double phi = Math.acos(1.0 - 2.0 * ((i + 0.5) / 36.0));
                double theta = Math.PI * (1.0 + Math.sqrt(5.0)) * i + time * 0.008;
                double dist = maxR * (0.28 + 0.78 * (1.0 - Math.pow(1.0 - p, 1.6))) * (0.65 + 0.35 * ((i * 37) % 11) / 10.0);
                double sx = Math.sin(phi) * Math.cos(theta) * dist;
                double sy = Math.cos(phi) * dist * 0.72;
                double sz = Math.sin(phi) * Math.sin(theta) * dist;
                float twinkle = 0.45f + 0.55f * Math.abs(Mth.sin(time * (0.14f + (i % 5) * 0.03f) + i * 1.9f));
                int[] col = SPARK_COLS[i % SPARK_COLS.length];
                int al = (int) (245 * fade * twinkle);
                if (al <= 4) continue;
                stack.pushPose();
                stack.translate(sx, sy, sz);
                stack.mulPose(camRot);
                float len = (0.22f + 0.18f * (i % 3)) * twinkle;
                PocketStarRenderer.emitSpike(buf, stack.last().pose(), len, len * 0.22f,
                        255, 255, 255, col[0], col[1], col[2], al);
                stack.popPose();
            }

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popPose();
        }
    }

    // -----------------------------------------------------------------------
    // 7. NOVA SIRIUS STAR RENDERER — 1B Pure-White Star + Small Nova Explosion
    // -----------------------------------------------------------------------
    private static final class NovaSiriusStarRenderer extends EntityRenderer<AstralWeapons.NovaSiriusStarEntity> {
        private static final ResourceLocation WHITE_TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

        NovaSiriusStarRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(AstralWeapons.NovaSiriusStarEntity entity) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(AstralWeapons.NovaSiriusStarEntity e, Frustum c, double x, double y, double z) {
            return e.distanceToSqr(x, y, z) < 160.0 * 160.0;
        }

        @Override public void render(AstralWeapons.NovaSiriusStarEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            int ph = e.phase();
            float age = e.ageTicks() + partial;
            float baseR = e.starRadius(); // 0.5f => exact 1-block diameter!

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Matrix4f mat = stack.last().pose();

            if (ph == AstralWeapons.NovaSiriusStarEntity.PHASE_BLAST) {
                float u = Mth.clamp((age - e.impactAge()) / (float) AstralWeapons.NovaSiriusStarEntity.BLAST_DURATION, 0f, 1f);
                float fade = 1f - u;
                float br = e.blastRadius() * (0.28f + 0.92f * (float) Math.sqrt(u));
                VegaStarRenderer.emitSphere(buf, mat, br * 0.55f, 14, 10, 255, 255, 255, (int) (245 * fade), age * 0.08f);
                VegaStarRenderer.emitSphere(buf, mat, br, 14, 10, 178, 234, 255, (int) (185 * fade), -age * 0.05f);
                VegaStarRenderer.drawTiltedRing(buf, mat, br * 0.92f, br * 1.15f, age * 0.12f, 0.25f, 224, 248, 255, (int) (210 * fade));
                VegaStarRenderer.drawTiltedRing(buf, mat, br * 0.72f, br * 0.88f, -age * 0.16f, -0.55f, 128, 212, 255, (int) (180 * fade));
            } else {
                float grow = ph == AstralWeapons.NovaSiriusStarEntity.PHASE_CHARGE
                        ? Mth.clamp(age / e.chargeTicks(), 0.15f, 1.0f) : 1.0f;
                float r = baseR * (0.25f + 0.75f * grow) * (0.96f + 0.06f * Mth.sin(age * 0.45f));
                VegaStarRenderer.emitSphere(buf, mat, r * 0.62f, 14, 10, 255, 255, 255, 252, age * 0.06f);
                VegaStarRenderer.emitSphere(buf, mat, r, 14, 10, 222, 244, 255, 220, -age * 0.04f);
                VegaStarRenderer.emitSphere(buf, mat, r * 1.48f, 12, 8, 128, 206, 255, 88, age * 0.03f);
                stack.pushPose();
                stack.mulPose(this.entityRenderDispatcher.cameraOrientation());
                Matrix4f bm = stack.last().pose();
                PocketStarRenderer.emitBillboardHalo(buf, bm, r * 2.5f, 152, 224, 255, 85);
                PocketStarRenderer.emitSpike(buf, bm, r * 3.8f, r * 0.14f, 255, 255, 255, 168, 228, 255, 220);
                PocketStarRenderer.emitSpike(buf, bm, r * 2.1f, r * 0.10f, 255, 255, 255, 128, 206, 255, 150, Mth.PI * 0.25f);
                stack.popPose();
            }

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    // -----------------------------------------------------------------------
    // 8. NOVA ALTAIR STAR RENDERER — Medium Oblate Gold-White Orbiting Star
    // -----------------------------------------------------------------------
    private static final class NovaAltairStarRenderer extends EntityRenderer<AstralWeapons.NovaAltairStarEntity> {
        private static final ResourceLocation WHITE_TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

        NovaAltairStarRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(AstralWeapons.NovaAltairStarEntity entity) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(AstralWeapons.NovaAltairStarEntity e, Frustum c, double x, double y, double z) {
            return e.distanceToSqr(x, y, z) < 160.0 * 160.0;
        }

        @Override public void render(AstralWeapons.NovaAltairStarEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            int ph = e.phase();
            float age = e.ageTicks() + partial;
            float baseR = e.starRadius();

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Matrix4f mat = stack.last().pose();

            if (ph == AstralWeapons.NovaAltairStarEntity.PHASE_BLAST) {
                float u = Mth.clamp((age - e.impactAge()) / (float) AstralWeapons.NovaAltairStarEntity.BLAST_DURATION, 0f, 1f);
                float fade = 1f - u;
                float br = e.blastRadius() * (0.30f + 0.85f * (float) Math.sqrt(u));
                VegaStarRenderer.emitSphere(buf, mat, br * 0.50f, 12, 8, 255, 254, 240, (int) (240 * fade), age * 0.09f);
                VegaStarRenderer.emitSphere(buf, mat, br, 12, 8, 255, 214, 118, (int) (175 * fade), -age * 0.06f);
                VegaStarRenderer.drawTiltedRing(buf, mat, br * 0.86f, br * 1.12f, age * 0.14f, 0.22f, 255, 234, 148, (int) (200 * fade));
            } else {
                float r = baseR * (0.95f + 0.06f * Mth.sin(age * 0.52f));
                stack.pushPose();
                stack.scale(1.0f, 0.86f, 1.0f);
                Matrix4f sm = stack.last().pose();
                VegaStarRenderer.emitSphere(buf, sm, r * 0.60f, 14, 10, 255, 254, 238, 250, age * 0.08f);
                VegaStarRenderer.emitSphere(buf, sm, r, 14, 10, 255, 224, 134, 215, -age * 0.06f);
                VegaStarRenderer.emitSphere(buf, sm, r * 1.42f, 12, 8, 242, 184, 72, 82, age * 0.04f);
                stack.popPose();
                VegaStarRenderer.drawTiltedRing(buf, mat, r * 1.25f, r * 1.72f, age * 0.28f, 0.14f, 255, 236, 152, 190);
                VegaStarRenderer.drawTiltedRing(buf, mat, r * 1.40f, r * 1.56f, -age * 0.22f, -0.45f, 255, 254, 224, 150);
                stack.pushPose();
                stack.mulPose(this.entityRenderDispatcher.cameraOrientation());
                Matrix4f bm = stack.last().pose();
                PocketStarRenderer.emitSpike(buf, bm, r * 3.1f, r * 0.13f, 255, 254, 240, 255, 216, 118, 210);
                stack.popPose();
            }

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    // -----------------------------------------------------------------------
    // 9. NOVA VEGA STAR RENDERER — 3x Colossal Blue Star, Fierce Suction & Supernova
    // -----------------------------------------------------------------------
    private static final class NovaVegaStarRenderer extends EntityRenderer<AstralWeapons.NovaVegaStarEntity> {
        private static final ResourceLocation WHITE_TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

        NovaVegaStarRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(AstralWeapons.NovaVegaStarEntity entity) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(AstralWeapons.NovaVegaStarEntity e, Frustum c, double x, double y, double z) {
            return e.distanceToSqr(x, y, z) < 240.0 * 240.0;
        }

        @Override public void render(AstralWeapons.NovaVegaStarEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float time = e.ageTicks() + partial;
            int ph = e.phase();
            int charge = e.chargeTicks();
            float maxR = e.maxStarRadius();
            float blastR = e.blastRadius();

            stack.pushPose();
            Matrix4f mat = stack.last().pose();

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            if (ph == AstralWeapons.NovaVegaStarEntity.PHASE_CHARGE) {
                float p = Mth.clamp(time / charge, 0f, 1f);
                float ease = 1f - (1f - p) * (1f - p) * (1f - p);
                float pulse = 0.96f + 0.06f * Mth.sin(time * 0.34f);
                float curR = maxR * (0.06f + 0.94f * ease) * pulse;

                // 16 fierce wide-area 3D spiraling light-suction ribbons violently feeding the forming 3x Vega!
                drawIntenseSuctionStreams(buf, mat, time, p, curR);
                // Multi-layered colossal sapphire-white star sphere
                VegaStarRenderer.drawStarSphere(buf, mat, curR, time, 0.90f + 0.10f * p);
                // Deep navy gravitational lensing ring + twin plasma coronas
                VegaStarRenderer.drawTiltedRing(buf, mat, curR * 1.18f, curR * 1.32f, time * 0.05f, 0.36f, 28, 72, 198, (int) (135 * p));
                VegaStarRenderer.drawTiltedRing(buf, mat, curR * 1.30f, curR * 1.40f, -time * 0.04f, -0.48f, 148, 226, 255, (int) (125 * p));
            } else if (ph == AstralWeapons.NovaVegaStarEntity.PHASE_DESCENT) {
                // Silent, ominous, serene descent of the colossal star
                float curR = maxR * (0.98f + 0.03f * Mth.sin(time * 0.25f));
                VegaStarRenderer.drawStarSphere(buf, mat, curR, time, 1.0f);
                VegaStarRenderer.drawTiltedRing(buf, mat, curR * 1.24f, curR * 1.32f, time * 0.03f, 0.18f, 180, 232, 255, 110);
                VegaStarRenderer.drawFlatRing(buf, mat, -curR * 0.95f, curR * 1.10f, curR * 1.55f, 52, 148, 255, 95);
            } else {
                float t = Mth.clamp((time - e.impactAge()) / AstralWeapons.NovaVegaStarEntity.BLAST_DURATION, 0f, 1f);
                float easeOut = 1f - (1f - t) * (1f - t);
                float alphaScale = 1f - t * t;
                // Blinding 3x supernova dome
                float domeR = Mth.lerp(easeOut, maxR * 0.90f, blastR * 1.52f);
                VegaStarRenderer.emitSphere(buf, mat, domeR, 16, 12, 52, 152, 255, (int) (115 * alphaScale), 0f);
                VegaStarRenderer.emitSphere(buf, mat, domeR * 0.68f, 14, 10, 182, 236, 255, (int) (175 * alphaScale), 0f);
                VegaStarRenderer.emitSphere(buf, mat, domeR * 0.42f, 12, 8, 255, 255, 255, (int) (240 * alphaScale), 0f);
                // Vertical pillar of blinding white-blue starlight shooting skyward
                drawLightPillar(buf, mat, blastR * 0.36f * (1f - t * 0.45f), 58f, (int) (220 * alphaScale));
                // 3 massive expanding horizontal & counter-tilted shockwave rings
                float waveR = Mth.lerp(easeOut, maxR, blastR * 2.35f);
                VegaStarRenderer.drawFlatRing(buf, mat, 0.35f, waveR * 0.78f, waveR, 52, 152, 255, (int) (215 * alphaScale));
                VegaStarRenderer.drawFlatRing(buf, mat, 0.50f, waveR * 0.90f, waveR * 1.05f, 244, 251, 255, (int) (240 * alphaScale));
                VegaStarRenderer.drawTiltedRing(buf, mat, waveR * 0.60f, waveR * 0.74f, time * 0.04f, 0.52f, 134, 221, 255, (int) (185 * alphaScale));
                VegaStarRenderer.drawTiltedRing(buf, mat, waveR * 0.50f, waveR * 0.62f, -time * 0.05f, -0.48f, 23, 66, 168, (int) (170 * alphaScale));
            }

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popPose();
        }

        private static void drawIntenseSuctionStreams(BufferBuilder buf, Matrix4f mat, float time, float p, float curR) {
            int streams = 16;
            int segs = 14;
            float outer = 38.0f + (1f - p) * 10.0f;
            float spinRate = 0.065f + p * 0.095f;
            for (int s = 0; s < streams; s++) {
                float baseA = (float) (s * Math.PI * 2.0 / streams) + time * spinRate;
                float yAmp = ((s % 2 == 0) ? 1f : -1f) * (6.5f + (s % 4) * 3.2f);
                boolean pale = (s % 2 == 0);
                int cr = pale ? 224 : 58;
                int cg = pale ? 246 : 162;
                int cb = 255;
                for (int i = 0; i < segs; i++) {
                    float u0 = i / (float) segs;
                    float u1 = (i + 1) / (float) segs;
                    float r0 = Mth.lerp(u0 * u0, outer, curR * 0.85f);
                    float r1 = Mth.lerp(u1 * u1, outer, curR * 0.85f);
                    float a0 = baseA + u0 * 2.3f;
                    float a1 = baseA + u1 * 2.3f;
                    float y0 = yAmp * (1f - u0) * Mth.sin(u0 * Mth.PI + time * 0.04f);
                    float y1 = yAmp * (1f - u1) * Mth.sin(u1 * Mth.PI + time * 0.04f);
                    float hw0 = (0.18f + 0.55f * u0) * (0.5f + 0.5f * p);
                    float hw1 = (0.18f + 0.55f * u1) * (0.5f + 0.5f * p);
                    int al0 = (int) (u0 * 195 * (0.35f + 0.65f * p));
                    int al1 = (int) (u1 * 195 * (0.35f + 0.65f * p));
                    float x0 = Mth.cos(a0) * r0, z0 = Mth.sin(a0) * r0;
                    float x1 = Mth.cos(a1) * r1, z1 = Mth.sin(a1) * r1;
                    buf.vertex(mat, x0, y0 - hw0, z0).color(cr, cg, cb, al0).endVertex();
                    buf.vertex(mat, x0, y0 + hw0, z0).color(cr, cg, cb, al0).endVertex();
                    buf.vertex(mat, x1, y1 + hw1, z1).color(255, 255, 255, al1).endVertex();
                    buf.vertex(mat, x1, y1 - hw1, z1).color(255, 255, 255, al1).endVertex();
                }
            }
        }

        private static void drawLightPillar(BufferBuilder buf, Matrix4f mat, float r, float h, int alpha) {
            if (alpha <= 2 || r <= 0.1f) return;
            int sides = 12;
            for (int i = 0; i < sides; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / sides);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / sides);
                float x0 = Mth.cos(a0) * r, z0 = Mth.sin(a0) * r;
                float x1 = Mth.cos(a1) * r, z1 = Mth.sin(a1) * r;
                buf.vertex(mat, x0, 0f, z0).color(255, 255, 255, alpha).endVertex();
                buf.vertex(mat, x1, 0f, z1).color(255, 255, 255, alpha).endVertex();
                buf.vertex(mat, x1, h, z1).color(142, 222, 255, 0).endVertex();
                buf.vertex(mat, x0, h, z0).color(142, 222, 255, 0).endVertex();
            }
        }
    }

    // -----------------------------------------------------------------------
    // 10. DARK NEBULA RENDERER — Dark Vortex Absorb -> Galaxia Textured Nebula Hypernova
    // -----------------------------------------------------------------------
    private static final class DarkNebulaRenderer extends EntityRenderer<AstralWeapons.DarkNebulaEntity> {
        private static final ResourceLocation WHITE_TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");
        private static final ResourceLocation GALAXIA_NEBULA_TEX =
                AstralCavern.id("textures/item/galaxia_nebula.png");
        private static final int[][] GALAXIA_STAR_COLS = {
                {224, 244, 255}, // starlight white-cyan
                {96, 208, 255},  // sapphire-cyan
                {82, 224, 186},  // emerald-teal aurora
                {128, 148, 248}, // cosmic indigo
                {42, 146, 232}   // royal sapphire
        };

        DarkNebulaRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(AstralWeapons.DarkNebulaEntity entity) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(AstralWeapons.DarkNebulaEntity entity, Frustum camera,
                                              double camX, double camY, double camZ) {
            return entity.distanceToSqr(camX, camY, camZ) < 128.0 * 128.0;
        }

        @Override public void render(AstralWeapons.DarkNebulaEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float time = e.ageTicks() + partial;
            int ph = e.phase();
            float absorb = e.absorbTicks();
            float novaR = e.novaRadius();

            stack.pushPose();
            Matrix4f mat = stack.last().pose();

            RenderSystem.enableBlend();
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();

            if (ph == AstralWeapons.DarkNebulaEntity.PHASE_ABSORB) {
                float p = Mth.clamp(time / absorb, 0f, 1f);
                // Normal alpha blend for dark shadowy vortex ribbons pulling inward!
                RenderSystem.defaultBlendFunc();
                buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                int streams = 12;
                int segs = 12;
                float outer = 6.2f * (1f - 0.35f * p);
                float spinRate = 0.14f + p * 0.24f;
                for (int s = 0; s < streams; s++) {
                    float baseA = (float) (s * Math.PI * 2.0 / streams) + time * spinRate;
                    float yAmp = ((s % 2 == 0) ? 1f : -1f) * (1.2f + (s % 3) * 0.6f) * (1f - p * 0.4f);
                    boolean indigo = (s % 2 == 0);
                    int cr = indigo ? 18 : 10;
                    int cg = indigo ? 34 : 16;
                    int cb = indigo ? 102 : 44;
                    for (int i = 0; i < segs; i++) {
                        float u0 = i / (float) segs;
                        float u1 = (i + 1) / (float) segs;
                        float r0 = Mth.lerp(u0 * u0, outer, 0.35f);
                        float r1 = Mth.lerp(u1 * u1, outer, 0.35f);
                        float a0 = baseA + u0 * 2.6f;
                        float a1 = baseA + u1 * 2.6f;
                        float y0 = yAmp * (1f - u0) * Mth.sin(u0 * Mth.PI + time * 0.10f);
                        float y1 = yAmp * (1f - u1) * Mth.sin(u1 * Mth.PI + time * 0.10f);
                        float hw0 = 0.08f + 0.18f * u0;
                        float hw1 = 0.08f + 0.18f * u1;
                        int al0 = (int) (180 * u0 * (0.4f + 0.6f * p));
                        int al1 = (int) (180 * u1 * (0.4f + 0.6f * p));
                        float x0 = Mth.cos(a0) * r0, z0 = Mth.sin(a0) * r0;
                        float x1 = Mth.cos(a1) * r1, z1 = Mth.sin(a1) * r1;
                        buf.vertex(mat, x0, y0 - hw0, z0).color(cr, cg, cb, al0).endVertex();
                        buf.vertex(mat, x0, y0 + hw0, z0).color(cr, cg, cb, al0).endVertex();
                        buf.vertex(mat, x1, y1 + hw1, z1).color(8, 12, 34, al1).endVertex();
                        buf.vertex(mat, x1, y1 - hw1, z1).color(8, 12, 34, al1).endVertex();
                    }
                }
                // Growing compact void singularity ring around caster
                float coreR = 0.35f + 0.95f * p * p;
                VegaStarRenderer.drawTiltedRing(buf, mat, coreR * 1.1f, coreR * 1.45f, -time * 0.18f, 0.32f, 22, 56, 168, (int) (145 * p));
                VegaStarRenderer.emitSphere(buf, mat, coreR * 0.85f, 10, 6, 8, 12, 38, (int) (170 * p), 0f);
                tess.end();
            } else {
                float t = Mth.clamp((time - absorb) / AstralWeapons.DarkNebulaEntity.NOVA_DURATION, 0f, 1f);
                float ease = 1f - (1f - t) * (1f - t) * (1f - t);
                float fade = 1f - t * t;
                float domeR = Mth.lerp(ease, 1.0f, novaR * 1.12f);
                int fi0 = ((int) (time * 0.5f)) & 15;
                int fi1 = (fi0 + 5) & 15;
                int fi2 = (fi0 + 10) & 15;

                // Layer 1: Textured swirling dark-navy nebula cloud shell & 6 3D spiral arms (normal alpha blend!)
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, GALAXIA_NEBULA_TEX);
                buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                emitTexturedNebulaDome(buf, mat, domeR * 1.04f, 16, 10, fi0, 120, 148, 224, (int) (175 * fade), time * 0.025f);
                emitTexturedSpiralArms(buf, mat, domeR * 1.24f, 6, 14, fi0, time, fade);
                tess.end();

                // Layer 2: Additive counter-tilted textured aurora nebula veil disks
                RenderSystem.blendFuncSeparate(
                        GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                        GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, GALAXIA_NEBULA_TEX);
                buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                emitTexturedNebulaDisk(buf, mat, domeR * 0.16f, domeR * 1.18f, 24, fi1,
                        time * 0.06f, 0.38f, 96, 245, 205, (int) (150 * fade));
                emitTexturedNebulaDisk(buf, mat, domeR * 0.14f, domeR * 1.08f, 24, fi2,
                        -time * 0.07f, -0.46f, 100, 196, 255, (int) (145 * fade));
                tess.end();

                // Layer 3 & 4: Crisp shockwave rings, compact star flash & 48 twinkling 4-point stars
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                float waveR = Mth.lerp(ease, 1.2f, novaR * 1.38f);
                VegaStarRenderer.drawFlatRing(buf, mat, -0.25f, waveR * 0.86f, waveR, 28, 72, 196, (int) (185 * fade));
                VegaStarRenderer.drawTiltedRing(buf, mat, waveR * 0.72f, waveR * 0.84f, time * 0.07f, 0.44f, 64, 224, 182, (int) (190 * fade));
                VegaStarRenderer.drawTiltedRing(buf, mat, waveR * 0.60f, waveR * 0.70f, -time * 0.08f, -0.52f, 96, 222, 255, (int) (180 * fade));

                if (t < 0.35f) {
                    float flash = 1f - t / 0.35f;
                    VegaStarRenderer.emitSphere(buf, mat, domeR * 0.26f, 10, 6, 92, 228, 255, (int) (165 * flash), 0f);
                    VegaStarRenderer.emitSphere(buf, mat, domeR * 0.14f, 8, 6, 232, 252, 255, (int) (225 * flash), 0f);
                }

                var camRot = this.entityRenderDispatcher.cameraOrientation();
                for (int i = 0; i < 48; i++) {
                    double phi = Math.acos(1.0 - 2.0 * ((i + 0.5) / 48.0));
                    double theta = Math.PI * (1.0 + Math.sqrt(5.0)) * i + time * 0.012;
                    double dist = novaR * (0.24 + 0.96 * (1.0 - Math.pow(1.0 - t, 1.55)))
                            * (0.62 + 0.38 * ((i * 37) % 11) / 10.0);
                    double sx = Math.sin(phi) * Math.cos(theta) * dist;
                    double sy = Math.cos(phi) * dist * 0.68;
                    double sz = Math.sin(phi) * Math.sin(theta) * dist;
                    float twinkle = 0.42f + 0.58f * Math.abs(Mth.sin(time * (0.16f + (i % 5) * 0.03f) + i * 1.7f));
                    int[] col = GALAXIA_STAR_COLS[i % GALAXIA_STAR_COLS.length];
                    int al = (int) (245 * fade * twinkle);
                    if (al <= 4) continue;
                    stack.pushPose();
                    stack.translate(sx, sy, sz);
                    stack.mulPose(camRot);
                    float len = (0.20f + 0.18f * (i % 3)) * twinkle;
                    PocketStarRenderer.emitSpike(buf, stack.last().pose(), len, len * 0.22f,
                            255, 255, 255, col[0], col[1], col[2], al);
                    stack.popPose();
                }
                tess.end();
            }

            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popPose();
        }

        private static void emitTexturedNebulaDome(BufferBuilder buf, Matrix4f mat, float radius,
                                                   int slices, int stacks, int frameIdx,
                                                   int cr, int cg, int cb, int alpha, float rotY) {
            if (alpha <= 2) return;
            float pad = 0.002f;
            float vf0 = frameIdx / 16.0f + pad;
            float vf1 = (frameIdx + 1) / 16.0f - pad;
            for (int st = 0; st < stacks; st++) {
                float p0 = (float) (-Math.PI * 0.5 + Math.PI * st / stacks);
                float p1 = (float) (-Math.PI * 0.5 + Math.PI * (st + 1) / stacks);
                float v0 = Mth.lerp(st / (float) stacks, vf0, vf1);
                float v1 = Mth.lerp((st + 1) / (float) stacks, vf0, vf1);
                float cp0 = Mth.cos(p0), sp0 = Mth.sin(p0);
                float cp1 = Mth.cos(p1), sp1 = Mth.sin(p1);
                for (int sl = 0; sl < slices; sl++) {
                    float t0 = (float) (Math.PI * 2.0 * sl / slices) + rotY;
                    float t1 = (float) (Math.PI * 2.0 * (sl + 1) / slices) + rotY;
                    float u0 = sl / (float) slices;
                    float u1 = (sl + 1) / (float) slices;
                    buf.vertex(mat, cp0 * Mth.cos(t0) * radius, sp0 * radius, cp0 * Mth.sin(t0) * radius)
                            .uv(u0, v0).color(cr, cg, cb, alpha).endVertex();
                    buf.vertex(mat, cp0 * Mth.cos(t1) * radius, sp0 * radius, cp0 * Mth.sin(t1) * radius)
                            .uv(u1, v0).color(cr, cg, cb, alpha).endVertex();
                    buf.vertex(mat, cp1 * Mth.cos(t1) * radius, sp1 * radius, cp1 * Mth.sin(t1) * radius)
                            .uv(u1, v1).color(cr, cg, cb, alpha).endVertex();
                    buf.vertex(mat, cp1 * Mth.cos(t0) * radius, sp1 * radius, cp1 * Mth.sin(t0) * radius)
                            .uv(u0, v1).color(cr, cg, cb, alpha).endVertex();
                }
            }
        }

        private static void emitTexturedSpiralArms(BufferBuilder buf, Matrix4f mat, float maxR,
                                                   int arms, int segs, int frameIdx, float time, float fade) {
            float pad = 0.002f;
            float vf0 = frameIdx / 16.0f + pad;
            float vf1 = (frameIdx + 1) / 16.0f - pad;
            for (int arm = 0; arm < arms; arm++) {
                float baseA = (float) (arm * Math.PI * 2.0 / arms) + time * 0.055f;
                float ySign = (arm % 2 == 0) ? 1.0f : -1.0f;
                boolean emerald = (arm % 2 == 1);
                int cr = emerald ? 96 : 108;
                int cg = emerald ? 236 : 168;
                int cb = emerald ? 196 : 255;
                for (int i = 0; i < segs; i++) {
                    float u0 = i / (float) segs;
                    float u1 = (i + 1) / (float) segs;
                    float r0 = Mth.lerp(u0, 0.35f, maxR);
                    float r1 = Mth.lerp(u1, 0.35f, maxR);
                    float a0 = baseA + u0 * 2.35f;
                    float a1 = baseA + u1 * 2.35f;
                    float y0 = ySign * Mth.sin(u0 * Mth.PI * 1.4f + arm) * (0.45f + maxR * 0.14f);
                    float y1 = ySign * Mth.sin(u1 * Mth.PI * 1.4f + arm) * (0.45f + maxR * 0.14f);
                    float hw0 = (0.38f + 0.95f * Mth.sin(u0 * Mth.PI));
                    float hw1 = (0.38f + 0.95f * Mth.sin(u1 * Mth.PI));
                    int al0 = (int) (205 * fade * (1.0f - u0 * 0.65f));
                    int al1 = (int) (205 * fade * (1.0f - u1 * 0.65f));
                    float x0 = Mth.cos(a0) * r0, z0 = Mth.sin(a0) * r0;
                    float x1 = Mth.cos(a1) * r1, z1 = Mth.sin(a1) * r1;
                    float v0 = Mth.lerp(u0, vf0, vf1);
                    float v1 = Mth.lerp(u1, vf0, vf1);
                    buf.vertex(mat, x0, y0 - hw0, z0).uv(0.05f, v0).color(cr, cg, cb, al0).endVertex();
                    buf.vertex(mat, x0, y0 + hw0, z0).uv(0.95f, v0).color(cr, cg, cb, al0).endVertex();
                    buf.vertex(mat, x1, y1 + hw1, z1).uv(0.95f, v1).color(cr, cg, cb, al1).endVertex();
                    buf.vertex(mat, x1, y1 - hw1, z1).uv(0.05f, v1).color(cr, cg, cb, al1).endVertex();
                }
            }
        }

        private static void emitTexturedNebulaDisk(BufferBuilder buf, Matrix4f mat, float rIn, float rOut,
                                                   int segs, int frameIdx, float spin, float tiltX,
                                                   int cr, int cg, int cb, int alpha) {
            if (alpha <= 2) return;
            float pad = 0.002f;
            float vf0 = frameIdx / 16.0f + pad;
            float vf1 = (frameIdx + 1) / 16.0f - pad;
            float cx = Mth.cos(tiltX), sx = Mth.sin(tiltX);
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / segs) + spin;
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs) + spin;
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float xi0 = Mth.cos(a0) * rIn, zi0 = Mth.sin(a0) * rIn;
                float xo0 = Mth.cos(a0) * rOut, zo0 = Mth.sin(a0) * rOut;
                float xi1 = Mth.cos(a1) * rIn, zi1 = Mth.sin(a1) * rIn;
                float xo1 = Mth.cos(a1) * rOut, zo1 = Mth.sin(a1) * rOut;
                buf.vertex(mat, xi0, -zi0 * sx, zi0 * cx).uv(u0, vf0).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, xi1, -zi1 * sx, zi1 * cx).uv(u1, vf0).color(cr, cg, cb, alpha).endVertex();
                buf.vertex(mat, xo1, -zo1 * sx, zo1 * cx).uv(u1, vf1).color(cr, cg, cb, alpha / 3).endVertex();
                buf.vertex(mat, xo0, -zo0 * sx, zo0 * cx).uv(u0, vf1).color(cr, cg, cb, alpha / 3).endVertex();
            }
        }
    }
}
