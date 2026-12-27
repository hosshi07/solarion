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
            RenderSystem.depthMask(false);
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
            RenderSystem.depthMask(false);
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

            // 2) Obliquely tilted orbiting blue Hymetius ring (visible in BOTH 1st- and 3rd-person)
            float spin = time * AstralWeapons.AntaresWardEntity.RING_SPEED;
            float tilt = AstralWeapons.AntaresWardEntity.RING_TILT_RAD;
            VegaStarRenderer.drawTiltedRing(buf, mat, orbitR * 0.90f, orbitR * 1.12f, spin, tilt, 28, 72, 210, 120);
            VegaStarRenderer.drawTiltedRing(buf, mat, orbitR * 0.96f, orbitR * 1.05f, -spin * 0.7f, tilt, 92, 188, 255, 185);

            // 3) 4 orbiting luminous blue plasma orbs with curved trailing ribbons
            for (int k = 0; k < 4; k++) {
                float orbA = spin + k * Mth.HALF_PI;
                emitOrbitOrb(buf, mat, orbitR, orbA, tilt);
                emitOrbitTrail(buf, mat, orbitR, orbA, tilt);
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
}
