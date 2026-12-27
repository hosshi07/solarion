package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
}
