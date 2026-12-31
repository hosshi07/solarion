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
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Live 3D hierarchical .geo.json renderers, emissive glow layers, action-aware animations,
 * exact 3D floating Furnace Heart weapon renderers, and hazard VFX for all 6 Volcano Forge entities.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
final class VolcanoClient {
    private static final String[] NAMES = {
            "forge_upper", "forge_middle", "forge_deep",
            "forge_guardian_one", "forge_guardian_two", "furnace_heart"
    };
    private static final String[] STRIKES = {
            "forge_upper_ember", "forge_middle_burst", "forge_deep_eruption",
            "forge_guardian_beast_slam", "forge_guardian_smith_strike", "furnace_heart_eruption"
    };
    private static final String[] SIGILS = {
            "forge_upper_sigil", "forge_middle_sigil", "forge_deep_sigil",
            "forge_guardian_beast", "forge_guardian_smith", "furnace_heart_core"
    };
    private static final float[] SHADOWS = {0.48f, 0.58f, 0.68f, 0.95f, 0.78f, 1.25f};
    private static final float[] SCALES = {1.02f, 1.15f, 1.28f, 1.38f, 1.38f, 1.72f};
    private static final ResourceLocation FURNACE_TEX =
            ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/furnace_heart.png");
    private static final ResourceLocation FURNACE_GLOW =
            ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/furnace_heart_glow.png");
    private static final ResourceLocation WHITE_TEX =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        for (int i = 0; i < VolcanoForge.TYPES_BY_LAYER.size(); i++) {
            final int tier = i;
            final String name = NAMES[i];
            final float shadow = SHADOWS[i];
            final float scale = SCALES[i];
            final EntityType<VolcanoForge.Body> type = VolcanoForge.TYPES_BY_LAYER.get(i).get();
            final ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/" + name + ".png");
            final RenderType glow = RenderType.eyes(
                    ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/" + name + "_glow.png"));
            event.registerEntityRenderer(type, ctx -> {
                var renderer = new MobRenderer<VolcanoForge.Body, VolcanoGeoModel>(ctx, new VolcanoGeoModel(name, tier), shadow) {
                    @Override public ResourceLocation getTextureLocation(VolcanoForge.Body mob) { return tex; }
                    @Override protected void scale(VolcanoForge.Body mob, PoseStack stack, float partial) {
                        if (tier == 5) stack.translate(0.0, -0.68, 0.0);
                        if (scale != 1.0f) stack.scale(scale, scale, scale);
                    }
                };
                renderer.addLayer(new EyesLayer<>(renderer) {
                    @Override public RenderType renderType() { return glow; }
                });
                return renderer;
            });
        }
        event.registerEntityRenderer(VolcanoForge.VOLCANO_WEAPON.get(), VolcanoWeaponRenderer::new);
        event.registerEntityRenderer(VolcanoForge.VOLCANO_HAZARD.get(), VolcanoHazardRenderer::new);
    }

    /** Client-only escalating ambient embers & attack visual bursts for all 6 entities. */
    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || mc.isPaused() || mc.player == null) return;
        var playerPos = mc.player.position();
        var rng = level.getRandom();

        for (var entity : level.entitiesForRendering()) {
            if (!(entity instanceof VolcanoForge.Body mob) || !mob.isAlive()) continue;
            if (mob.position().distanceToSqr(playerPos) > 48.0 * 48.0) continue;

            int tier = tierOf(mob.getType());
            if (tier < 0) continue;

            // Ambient tier-escalating embers/souls/lava sparks (intensifies in Phase 2)
            int freq = switch (tier) {
                case 0 -> 14;
                case 1 -> 9;
                case 2 -> 5;
                case 3 -> mob.isEnraged() ? 2 : 4;
                case 4 -> mob.isEnraged() ? 2 : 4;
                default -> mob.isEnraged() ? 1 : 2;
            };
            if ((mob.tickCount + mob.getId()) % freq == 0) {
                double rx = mob.getX() + (rng.nextDouble() - 0.5) * mob.getBbWidth() * 1.4;
                double ry = mob.getY() + 0.4 + rng.nextDouble() * mob.getBbHeight() * 0.9;
                double rz = mob.getZ() + (rng.nextDouble() - 0.5) * mob.getBbWidth() * 1.4;
                var ptype = switch (tier) {
                    case 0 -> ParticleTypes.SMOKE;
                    case 1 -> ParticleTypes.FLAME;
                    case 2 -> ParticleTypes.SMALL_FLAME;
                    case 3 -> ParticleTypes.LAVA;
                    case 4 -> ParticleTypes.SOUL_FIRE_FLAME;
                    default -> ParticleTypes.LAVA;
                };
                level.addParticle(ptype, rx, ry, rz, 0.0, 0.03 + tier * 0.01, 0.0);
                if (tier >= 2 && rng.nextBoolean()) {
                    level.addParticle(ParticleTypes.FLAME, rx, ry, rz,
                            (rng.nextDouble() - 0.5) * 0.04, 0.05, (rng.nextDouble() - 0.5) * 0.04);
                }
            }

            // Distinct attack burst when a plain melee swing begins (skills have dedicated VFX)
            if (mob.swingTime == 1 && mob.actionId() == VolcanoForge.ACT_NONE) {
                var origin = mob.position();
                PixelFx.play(mob, STRIKES[tier], origin, origin.add(0, 1, 0));
                SigilRenderer.start(new SigilStart(SIGILS[tier], level.getGameTime(), mob.getId(),
                        origin, mob.getYRot(), -90, rng.nextLong()));
                double px = mob.getX();
                double py = mob.getY() + mob.getBbHeight() * 0.55;
                double pz = mob.getZ();
                int count = 6 + tier * 3;
                var burst = tier == 4 ? ParticleTypes.SOUL_FIRE_FLAME : (tier >= 3 ? ParticleTypes.LAVA : ParticleTypes.FLAME);
                for (int k = 0; k < count; k++) {
                    double a = (k * Math.PI * 2.0) / count;
                    double spd = 0.08 + tier * 0.025;
                    level.addParticle(burst, px, py, pz,
                            Math.cos(a) * spd, 0.04 + rng.nextDouble() * 0.08, Math.sin(a) * spd);
                }
                if (tier == 5) {
                    level.addParticle(ParticleTypes.EXPLOSION, px, py, pz, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    private static int tierOf(EntityType<?> type) {
        for (int i = 0; i < VolcanoForge.TYPES_BY_LAYER.size(); i++) {
            if (VolcanoForge.TYPES_BY_LAYER.get(i).get() == type) return i;
        }
        return -1;
    }

    private static JsonObject readGeo(String name) {
        String path = "/assets/solarion/models/entity/" + name + ".geo.json";
        try (var in = new InputStreamReader(
                Objects.requireNonNull(VolcanoClient.class.getResourceAsStream(path)),
                StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (Exception e) {
            throw new RuntimeException("Failed to load volcano geo model " + path, e);
        }
    }

    static void addGeoBox(PartDefinition parent, String id, JsonObject bx) {
        JsonArray orig = bx.getAsJsonArray("origin");
        JsonArray sz = bx.getAsJsonArray("size");
        JsonArray uv = bx.getAsJsonArray("uv");
        float ox = orig.get(0).getAsFloat(), oy = orig.get(1).getAsFloat(), oz = orig.get(2).getAsFloat();
        float sx = sz.get(0).getAsFloat(), sy = sz.get(1).getAsFloat(), szD = sz.get(2).getAsFloat();
        int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();

        if (bx.has("rot") && !bx.get("rot").isJsonNull()) {
            JsonArray rot = bx.getAsJsonArray("rot");
            JsonArray piv = bx.getAsJsonArray("rot_pivot");
            float rx0 = piv.get(0).getAsFloat(), ry0 = piv.get(1).getAsFloat(), rz0 = piv.get(2).getAsFloat();
            float rx = rot.get(0).getAsFloat() * Mth.DEG_TO_RAD;
            float ry = rot.get(1).getAsFloat() * Mth.DEG_TO_RAD;
            float rz = rot.get(2).getAsFloat() * Mth.DEG_TO_RAD;
            parent.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox - rx0, oy - ry0, oz - rz0, sx, sy, szD),
                    PartPose.offsetAndRotation(rx0, ry0, rz0, rx, ry, rz));
            return;
        }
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

    // -----------------------------------------------------------------------
    // 1. Hierarchical Mob Model with Action-Aware Animations + Weapon Detach
    // -----------------------------------------------------------------------
    static final class VolcanoGeoModel extends HierarchicalModel<VolcanoForge.Body> {
        private final ModelPart root;
        private final Map<String, ModelPart> bones = new HashMap<>();
        private final Map<String, PartPose> rest = new HashMap<>();
        private final int tier;

        VolcanoGeoModel(String name, int tier) {
            this.tier = tier;
            JsonObject geo = readGeo(name);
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
                float px = piv.get(0).getAsFloat(), py = piv.get(1).getAsFloat(), pz = piv.get(2).getAsFloat();
                PartDefinition parentDef = p.has("parent") && !p.get("parent").isJsonNull()
                        ? defs.getOrDefault(p.get("parent").getAsString(), meshRoot)
                        : meshRoot;
                float rx = 0f, ry = 0f, rz = 0f;
                if (p.has("rotation") && !p.get("rotation").isJsonNull()) {
                    JsonArray rot = p.getAsJsonArray("rotation");
                    rx = rot.get(0).getAsFloat() * Mth.DEG_TO_RAD;
                    ry = rot.get(1).getAsFloat() * Mth.DEG_TO_RAD;
                    rz = rot.get(2).getAsFloat() * Mth.DEG_TO_RAD;
                }
                PartPose pose = PartPose.offsetAndRotation(px, py, pz, rx, ry, rz);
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

        private ModelPart part(String key) { return bones.get(key); }

        private void reset(String key) {
            var p = bones.get(key);
            var r = rest.get(key);
            if (p != null && r != null) p.loadPose(r);
        }

        @Override
        public void setupAnim(VolcanoForge.Body e, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            for (String key : bones.keySet()) reset(key);

            float swing = e.attackAnim;
            float atk = swing > 0 ? Mth.sin(swing * Mth.PI) : 0f;
            float walk = Mth.cos(limbSwing * 0.62f) * limbSwingAmount;
            float yaw = netHeadYaw * Mth.DEG_TO_RAD;
            float pitch = headPitch * Mth.DEG_TO_RAD;
            int act = e.actionId();
            float prog = act > 0 ? 1f - (e.actionTicks() / (float) e.actionMax()) : 0f;
            boolean p2 = e.isEnraged();

            switch (tier) {
                case 0, 1, 2 -> animHumanoid(walk, limbSwingAmount, ageInTicks, yaw, pitch, atk, act, prog);
                case 3 -> animMagmaBeast(walk, limbSwingAmount, ageInTicks, yaw, pitch, atk, act, prog, p2);
                case 4 -> animBlacksmithSpirit(limbSwingAmount, ageInTicks, yaw, pitch, atk, act, prog, p2);
                default -> animFurnaceHeart(ageInTicks, atk, act, prog, p2, e.deployedMask());
            }
        }

        private void animHumanoid(float walk, float amp, float age, float yaw, float pitch, float atk, int act, float prog) {
            var body = part("body");
            var head = part("head");
            var ra = part("right_arm");
            var la = part("left_arm");
            var rl = part("right_leg");
            var ll = part("left_leg");

            float weight = 0.72f + tier * 0.14f;
            float wind = Mth.sin(prog * Mth.PI);
            if (body != null) {
                body.y += Mth.sin(age * 0.08f) * (tier == 0 ? 0.25f : 0.35f);
                body.xRot = (tier == 0 ? 0.12f : 0.05f) + amp * 0.08f + atk * 0.22f;
                body.yRot = -atk * 0.34f;
                if (tier == 2 && act == VolcanoForge.ACT_DEEP_SPIN) {
                    body.yRot = prog * Mth.TWO_PI * 2.0f;
                } else if (tier == 2 && act == VolcanoForge.ACT_DEEP_THRUST) {
                    body.xRot = 0.28f * wind;
                }
            }
            if (head != null) {
                head.yRot = yaw * 0.75f;
                head.xRot = pitch * 0.65f;
            }
            if (ra != null) {
                if (act == 1 && tier == 0) {
                    ra.xRot = -1.6f * wind;
                } else if (act == 1 && tier == 1) {
                    ra.xRot = -2.4f * wind;
                    ra.zRot = 0.25f * wind;
                } else if (act == 1 && tier == 2) {
                    ra.xRot = -2.6f * wind;
                } else if (act == 2 && tier == 2) {
                    ra.xRot = -1.45f;
                    ra.zRot = 0.65f;
                } else if (act == VolcanoForge.ACT_DEEP_THRUST && tier == 2) {
                    ra.xRot = -1.35f * wind;
                    ra.yRot = -0.18f * wind;
                } else {
                    ra.xRot = -0.18f - walk * 0.45f * weight - atk * (tier == 0 ? 1.45f : 1.85f) - wind * 0.9f;
                    ra.zRot = 0.06f + atk * 0.24f;
                }
            }
            if (la != null) {
                la.xRot = -0.10f + walk * 0.45f * weight - atk * 0.45f - (act > 0 ? wind * 0.95f : 0f);
                la.zRot = -0.06f;
            }
            if (rl != null) rl.xRot = walk * 0.68f;
            if (ll != null) ll.xRot = -walk * 0.68f;
        }

        private void animMagmaBeast(float walk, float amp, float age, float yaw, float pitch, float atk, int act, float prog, boolean p2) {
            var body = part("body");
            var neck = part("neck");
            var head = part("head");
            var jaw = part("jaw");
            var fr = part("front_right_leg");
            var fl = part("front_left_leg");
            var br = part("back_right_leg");
            var bl = part("back_left_leg");
            var t1 = part("tail_base");
            var t2 = part("tail_mid");
            var t3 = part("tail_tip");

            float wind = Mth.sin(prog * Mth.PI);
            float rate = p2 ? 0.16f : 0.10f;
            if (body != null) {
                body.y += Mth.sin(age * rate) * 0.32f;
                body.xRot = -atk * 0.16f + amp * 0.04f;
                if (act == VolcanoForge.ACT_BEAST_CHARGE) body.y += 1.2f * wind;
                else if (act == VolcanoForge.ACT_BEAST_STOMP) body.xRot = -0.35f * wind;
            }
            if (neck != null) {
                neck.xRot = -0.06f - atk * 0.22f + Mth.sin(age * rate) * 0.04f;
                if (act == VolcanoForge.ACT_BEAST_CHARGE) neck.xRot = 0.28f;
                else if (act == VolcanoForge.ACT_BEAST_BREATH) neck.xRot = -0.22f * wind;
                neck.yRot = yaw * 0.45f;
            }
            if (head != null) {
                head.yRot = yaw * 0.55f;
                head.xRot = pitch * 0.55f - atk * 0.18f;
            }
            if (jaw != null) {
                float breathJaw = act == VolcanoForge.ACT_BEAST_BREATH ? 0.72f * wind : 0f;
                jaw.xRot = 0.08f + Mth.sin(age * 0.14f) * 0.06f + atk * 0.62f + breathJaw;
            }
            if (fr != null) fr.xRot = walk * 0.65f - atk * 0.55f - (act == VolcanoForge.ACT_BEAST_STOMP ? 0.85f * wind : 0f);
            if (fl != null) fl.xRot = -walk * 0.65f + atk * 0.25f - (act == VolcanoForge.ACT_BEAST_STOMP ? 0.85f * wind : 0f);
            if (br != null) br.xRot = -walk * 0.65f;
            if (bl != null) bl.xRot = walk * 0.65f;
            if (t1 != null) {
                t1.yRot = Mth.sin(age * (p2 ? 0.20f : 0.13f)) * 0.24f;
                t1.xRot = 0.08f + atk * 0.18f;
            }
            if (t2 != null) t2.yRot = Mth.sin(age * 0.13f - 0.65f) * 0.28f;
            if (t3 != null) t3.yRot = Mth.sin(age * 0.13f - 1.3f) * 0.36f;
        }

        private void animBlacksmithSpirit(float amp, float age, float yaw, float pitch, float atk, int act, float prog, boolean p2) {
            var body = part("body");
            var head = part("head");
            var ra = part("right_arm");
            var la = part("left_arm");
            var halo = part("halo");
            var mf = part("mantle_front");
            var mb = part("mantle_back");
            var ml = part("mantle_left");
            var mr = part("mantle_right");

            float wind = Mth.sin(prog * Mth.PI);
            float hover = Mth.sin(age * (p2 ? 0.16f : 0.11f)) * 1.45f;
            if (body != null) {
                body.y += hover - 1.2f;
                body.xRot = 0.08f + amp * 0.16f + atk * 0.18f;
                body.yRot = -atk * 0.28f;
            }
            if (head != null) {
                head.yRot = yaw * 0.8f;
                head.xRot = pitch * 0.65f;
            }
            if (ra != null) {
                if (act == VolcanoForge.ACT_SMITH_ANVIL) ra.xRot = -2.4f * wind;
                else if (act == VolcanoForge.ACT_SMITH_NOVA) { ra.xRot = -1.6f * wind; ra.zRot = 0.85f * wind; }
                else {
                    ra.xRot = -0.22f + Mth.sin(age * 0.09f) * 0.08f - atk * 1.95f - (act == VolcanoForge.ACT_SMITH_WAVE ? 1.2f * wind : 0f);
                    ra.zRot = 0.08f + atk * 0.22f;
                }
            }
            if (la != null) {
                if (act == VolcanoForge.ACT_SMITH_NOVA) { la.xRot = -1.6f * wind; la.zRot = -0.85f * wind; }
                else {
                    la.xRot = -0.28f - Mth.sin(age * 0.09f) * 0.10f - atk * 0.55f - (act == VolcanoForge.ACT_SMITH_ANVIL ? 1.4f * wind : 0f);
                    la.zRot = -0.10f;
                }
            }
            if (halo != null) {
                halo.zRot = age * (p2 ? 0.075f : 0.032f) + atk * 0.45f + (act > 0 ? wind * 0.9f : 0f);
            }
            float sway = Mth.sin(age * 0.14f) * 0.12f;
            if (mf != null) mf.xRot = -0.10f - amp * 0.22f + sway;
            if (mb != null) mb.xRot = 0.14f + amp * 0.34f - sway;
            if (ml != null) ml.zRot = -0.08f - sway * 0.7f;
            if (mr != null) mr.zRot = 0.08f + sway * 0.7f;
        }

        private void animFurnaceHeart(float age, float atk, int act, float prog, boolean p2, int deployedMask) {
            var cruc = part("crucible");
            var core = part("core");
            var outer = part("ring_outer");
            var inner = part("ring_inner");

            float spinBoost = (p2 ? 1.65f : 1.0f) + (act > 0 ? 1.1f * Mth.sin(prog * Mth.PI) : 0f);
            if (cruc != null) {
                cruc.y += Mth.sin(age * 0.09f) * 1.6f;
                cruc.yRot = Mth.sin(age * 0.035f) * 0.12f;
            }
            if (core != null) {
                float beat = 1.0f + Mth.sin(age * (p2 ? 0.32f : 0.22f)) * (p2 ? 0.12f : 0.08f) + atk * 0.18f;
                core.xScale = beat;
                core.yScale = beat;
                core.zScale = beat;
                core.yRot = age * 0.04f * spinBoost;
            }
            if (outer != null) {
                outer.xRot = 0.28f;
                outer.yRot = age * 0.036f * spinBoost;
                outer.zRot = 0.14f;
            }
            if (inner != null) {
                inner.xRot = -0.24f;
                inner.yRot = -age * 0.058f * spinBoost;
                inner.zRot = -0.12f;
            }
            String[] weapons = {"weapon_1", "weapon_2", "weapon_3", "weapon_4"};
            for (int i = 0; i < weapons.length; i++) {
                var w = part(weapons[i]);
                if (w == null) continue;
                // Hide weapons that are currently detached and fighting as live VolcanoWeaponEntity!
                w.visible = (deployedMask & (1 << i)) == 0;
                if (!w.visible) continue;
                float phase = age * 0.11f + i * Mth.HALF_PI;
                w.y += Mth.sin(phase) * 1.8f;
                w.xRot = -0.18f + Mth.cos(phase * 0.8f) * 0.16f - atk * 0.95f;
                w.zRot = (i % 2 == 0 ? -0.14f : 0.14f) * (1.0f + atk * 1.5f);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 2. FLOATING FORGED WEAPON RENDERER — Exact Furnace Heart 3D Weapons!
    // -----------------------------------------------------------------------
    private static final class VolcanoWeaponRenderer extends EntityRenderer<VolcanoForge.VolcanoWeaponEntity> {
        private final ModelPart[] weaponParts = new ModelPart[4];

        VolcanoWeaponRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.4f;
            JsonObject geo = readGeo("furnace_heart");
            int texW = geo.getAsJsonArray("texture_size").get(0).getAsInt();
            int texH = geo.getAsJsonArray("texture_size").get(1).getAsInt();
            String[] names = {"weapon_1", "weapon_2", "weapon_3", "weapon_4"};
            var partsArr = geo.getAsJsonArray("parts");
            for (int i = 0; i < 4; i++) {
                var mesh = new MeshDefinition();
                var root = mesh.getRoot();
                var child = root.addOrReplaceChild("w", CubeListBuilder.create(), PartPose.ZERO);
                int idx = 0;
                for (var el : partsArr) {
                    JsonObject p = el.getAsJsonObject();
                    if (!names[i].equals(p.get("name").getAsString())) continue;
                    for (var bEl : p.getAsJsonArray("boxes")) {
                        addGeoBox(child, "b" + (idx++), bEl.getAsJsonObject());
                    }
                }
                weaponParts[i] = LayerDefinition.create(mesh, texW, texH).bakeRoot().getChild("w");
            }
        }

        @Override public ResourceLocation getTextureLocation(VolcanoForge.VolcanoWeaponEntity e) {
            return FURNACE_TEX;
        }

        @Override public boolean shouldRender(VolcanoForge.VolcanoWeaponEntity e, Frustum cam, double cx, double cy, double cz) {
            return e.distanceToSqr(cx, cy, cz) < 96.0 * 96.0;
        }

        @Override public void render(VolcanoForge.VolcanoWeaponEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            int slot = Mth.clamp(e.slot(), 0, 3);
            ModelPart wp = weaponParts[slot];
            int mode = e.mode();
            float time = e.ageTicks() + partial;
            float wind = e.windupTicks();
            float act = e.activeTicks();

            stack.pushPose();
            // Orient exact sculpted weapon mesh cleanly according to attack mode
            if (mode == VolcanoForge.VolcanoWeaponEntity.MODE_SPEAR_LANCE) {
                Vec3 dir = e.targetPos().subtract(e.startPos());
                if (dir.lengthSqr() < 1e-5) dir = new Vec3(0, 0, 1);
                else dir = dir.normalize();
                // Weapon tip points along local +Y; align +Y cleanly to travel vector!
                Quaternionf q = new Quaternionf().rotationTo(0f, 1f, 0f, (float) dir.x, (float) dir.y, (float) dir.z);
                stack.mulPose(q);
                float spin = time * (time > wind ? 0.45f : 0.12f);
                stack.mulPose(new Quaternionf().rotateY(spin));
                float sc = 1.65f;
                stack.scale(sc, sc, sc);
            } else if (mode == VolcanoForge.VolcanoWeaponEntity.MODE_HAMMER_DROP) {
                float sc = 1.95f;
                // Flip 180 deg around X so the massive anvil hammer head faces downward!
                stack.mulPose(new Quaternionf().rotateX(Mth.PI));
                if (time <= wind) {
                    float wobble = Mth.sin(time * 0.35f) * 0.08f;
                    stack.mulPose(new Quaternionf().rotateZ(wobble));
                }
                stack.scale(sc, sc, sc);
            } else if (mode == VolcanoForge.VolcanoWeaponEntity.MODE_SWORD_SCISSOR) {
                Vec3 dir = e.flankPos().subtract(e.startPos());
                if (dir.lengthSqr() < 1e-5) dir = new Vec3(1, 0, 0);
                else dir = dir.normalize();
                Quaternionf q = new Quaternionf().rotationTo(0f, 1f, 0f, (float) dir.x, (float) dir.y, (float) dir.z);
                stack.mulPose(q);
                float tilt = slot == 0 ? 0.55f : -0.55f;
                float swingSpin = time > wind ? (time - wind) * 0.35f * (slot == 0 ? 1f : -1f) : 0f;
                stack.mulPose(new Quaternionf().rotateZ(tilt + swingSpin));
                float sc = 1.80f;
                stack.scale(sc, sc, sc);
            } else if (mode == VolcanoForge.VolcanoWeaponEntity.MODE_PLAYER_ARMS_RAIN) {
                Vec3 dir = e.flankPos();
                if (dir.lengthSqr() < 1e-5) dir = e.targetPos().subtract(e.startPos());
                if (dir.lengthSqr() < 1e-5) dir = new Vec3(0, 0, 1);
                else dir = dir.normalize();
                Quaternionf q = new Quaternionf().rotationTo(0f, 1f, 0f, (float) dir.x, (float) dir.y, (float) dir.z);
                stack.mulPose(q);
                float spin = time * (time > wind ? 0.36f : 0.08f);
                stack.mulPose(new Quaternionf().rotateY(spin));
                float sc = 1.35f;
                stack.scale(sc, sc, sc);
            } else {
                // MODE_ORBIT_SWEEP — outward radial blades in blazing tempest wheel
                stack.mulPose(new Quaternionf().rotateY(-time * 0.32f + slot * Mth.HALF_PI));
                stack.mulPose(new Quaternionf().rotateX(Mth.HALF_PI * 0.85f));
                float sc = 1.75f;
                stack.scale(sc, sc, sc);
            }

            VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(FURNACE_TEX));
            wp.render(stack, solid, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            VertexConsumer glow = buffers.getBuffer(RenderType.eyes(FURNACE_GLOW));
            wp.render(stack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            stack.popPose();

            if (mode == VolcanoForge.VolcanoWeaponEntity.MODE_PLAYER_ARMS_RAIN) {
                return;
            }

            // Additive world-space telegraphs & impact shockwaves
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

            if (mode == VolcanoForge.VolcanoWeaponEntity.MODE_HAMMER_DROP) {
                float dy = (float) (e.targetPos().y - e.getY()) + 0.14f;
                float r = e.hitRadius();
                if (time <= wind) {
                    float p = Mth.clamp(time / wind, 0f, 1f);
                    drawFlatRing(buf, mat, dy, r * 0.90f, r, 255, 118, 36, (int) (135 + 85 * p));
                    drawFlatRing(buf, mat, dy + 0.02f, r * p * 0.85f, r * p * 0.96f, 255, 224, 128, (int) (140 * p));
                } else if (time > wind + 6f) {
                    float u = Mth.clamp((time - wind - 6f) / Math.max(1f, act - 6f), 0f, 1f);
                    float waveR = Mth.lerp(1f - (1f - u) * (1f - u), 0.8f, r * 1.45f);
                    int al = (int) (220 * (1f - u * u));
                    drawFlatRing(buf, mat, dy, waveR * 0.72f, waveR, 255, 96, 28, al);
                    drawFlatRing(buf, mat, dy + 0.08f, waveR * 0.85f, waveR * 1.04f, 255, 240, 178, al);
                }
            } else if (mode == VolcanoForge.VolcanoWeaponEntity.MODE_SPEAR_LANCE && time <= wind) {
                Vec3 relEnd = e.targetPos().subtract(e.position()).scale(1.65);
                drawBeam(buf, mat, 0f, 0f, 0f, (float) relEnd.x, (float) relEnd.y, (float) relEnd.z,
                        0.09f, 255, 168, 52, (int) (155 * Mth.clamp(time / wind, 0.2f, 1f)));
            } else if (mode == VolcanoForge.VolcanoWeaponEntity.MODE_SWORD_SCISSOR && time <= wind) {
                Vec3 relEnd = e.flankPos().subtract(e.position());
                drawBeam(buf, mat, 0f, 0f, 0f, (float) relEnd.x, (float) relEnd.y, (float) relEnd.z,
                        0.12f, 255, 118, 38, (int) (140 * Mth.clamp(time / wind, 0.2f, 1f)));
            } else if (mode == VolcanoForge.VolcanoWeaponEntity.MODE_ORBIT_SWEEP) {
                drawFlatRing(buf, mat, 0f, 1.35f, 1.72f, 255, 128, 36, 130);
            }

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    // -----------------------------------------------------------------------
    // 3. VOLCANO HAZARD RENDERER — Ember Bolts, Magma/Soul Waves, Spectral Anvils
    // -----------------------------------------------------------------------
    private static final class VolcanoHazardRenderer extends EntityRenderer<VolcanoForge.VolcanoHazardEntity> {
        VolcanoHazardRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(VolcanoForge.VolcanoHazardEntity e) {
            return WHITE_TEX;
        }

        @Override public boolean shouldRender(VolcanoForge.VolcanoHazardEntity e, Frustum cam, double cx, double cy, double cz) {
            return e.distanceToSqr(cx, cy, cz) < 80.0 * 80.0;
        }

        @Override public void render(VolcanoForge.VolcanoHazardEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float time = e.ageTicks() + partial;
            int kind = e.kind();
            boolean soul = e.variant() == 1;
            float r = e.hitRadius();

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

            if (kind == VolcanoForge.VolcanoHazardEntity.KIND_EMBER_BOLT) {
                emitSphere(buf, mat, 0.34f, 8, 6, 255, 240, 172, 235);
                emitSphere(buf, mat, 0.56f, 8, 6, 255, 112, 28, 130);
            } else if (kind == VolcanoForge.VolcanoHazardEntity.KIND_PLAYER_ERUPTION) {
                // Crisp stepped square-cross-section pixel flame pillar (no smooth cones/blur)
                float wind = Math.max(1f, e.windupTicks());
                float life = Math.max(2f, e.lifeTicks());
                if (time <= wind) {
                    float p = Mth.clamp(time / wind, 0f, 1f);
                    float boxW = r * 0.28f * p;
                    emitBox(buf, mat, -boxW, 0.04f, -boxW, boxW, 0.16f + 0.18f * p, boxW, 255, 168, 48, 210);
                } else {
                    float u = Mth.clamp((time - wind) / Math.max(1f, life - wind), 0f, 1f);
                    float fade = u > 0.78f ? Mth.clamp((1f - u) / 0.22f, 0f, 1f) : 1f;
                    float pulse = 0.85f + 0.18f * Mth.sin(time * 0.85f + e.getId());
                    float hOuter = 1.95f * pulse * fade;
                    float hMid = 2.75f * pulse * fade;
                    float hCore = 3.25f * pulse * fade;
                    float wOuter = r * 0.48f;
                    float wMid = r * 0.31f;
                    float wCore = r * 0.15f;
                    emitBox(buf, mat, -wOuter, 0.05f, -wOuter, wOuter, hOuter, wOuter, 218, 48, 32, (int) (185 * fade));
                    emitBox(buf, mat, -wMid, 0.05f, -wMid, wMid, hMid, wMid, 255, 136, 42, (int) (210 * fade));
                    emitBox(buf, mat, -wCore, 0.05f, -wCore, wCore, hCore, wCore, 255, 240, 152, (int) (240 * fade));
                    // 4 crisp rising pixel ember cubes around the pillar
                    for (int i = 0; i < 4; i++) {
                        float ph = ((time * 0.11f + i * 0.25f + (e.getId() & 7) * 0.1f) % 1f);
                        float ang = i * Mth.HALF_PI + time * 0.18f;
                        float ex = Mth.cos(ang) * r * (0.45f + 0.22f * ph);
                        float ez = Mth.sin(ang) * r * (0.45f + 0.22f * ph);
                        float ey = 0.25f + ph * 3.5f * fade;
                        float cs = 0.09f;
                        emitBox(buf, mat, ex - cs, ey - cs, ez - cs, ex + cs, ey + cs, ez + cs,
                                255, i % 2 == 0 ? 228 : 112, i % 2 == 0 ? 118 : 42, (int) (235 * fade * (1f - ph * 0.5f)));
                    }
                }
            } else if (kind == VolcanoForge.VolcanoHazardEntity.KIND_MAGMA_WAVE) {
                int cr = soul ? 92 : 255;
                int cg = soul ? 228 : 112;
                int cb = soul ? 255 : 28;
                float fade = Mth.clamp(1f - time / e.lifeTicks(), 0.25f, 1f);
                drawFlatRing(buf, mat, 0.16f, r * 0.45f, r, cr, cg, cb, (int) (185 * fade));
                emitSpike(buf, mat, r * 0.48f, 1.9f * fade, 255, soul ? 245 : 238, soul ? 255 : 182, cr, cg, cb, (int) (210 * fade));
            } else {
                // KIND_SOUL_ANVIL_RING — glowing blue-gold target ring + spectral descending hammer
                float wind = Math.max(1f, e.windupTicks());
                if (time <= wind) {
                    float p = Mth.clamp(time / wind, 0f, 1f);
                    drawFlatRing(buf, mat, 0.14f, r * 0.88f, r, 72, 224, 240, (int) (135 + 85 * p));
                    drawFlatRing(buf, mat, 0.16f, r * p * 0.82f, r * p * 0.94f, 200, 248, 255, (int) (150 * p));
                    float dropY = Mth.lerp(p * p, 6.2f, 0.4f);
                    emitBox(buf, mat, -0.8f, dropY, -0.5f, 0.8f, dropY + 1.0f, 0.5f, 112, 232, 255, (int) (170 * p));
                    emitBox(buf, mat, -0.18f, dropY + 1.0f, -0.18f, 0.18f, dropY + 3.2f, 0.18f, 255, 224, 150, (int) (150 * p));
                } else {
                    float u = Mth.clamp((time - wind) / Math.max(1f, e.lifeTicks() - wind), 0f, 1f);
                    float waveR = Mth.lerp(1f - (1f - u) * (1f - u), 0.7f, r * 1.4f);
                    int al = (int) (215 * (1f - u * u));
                    drawFlatRing(buf, mat, 0.16f, waveR * 0.72f, waveR, 82, 224, 255, al);
                    emitSpike(buf, mat, r * 0.55f, 3.2f * (1f - u * 0.6f), 220, 252, 255, 62, 198, 240, al);
                }
            }

            tess.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popPose();
        }
    }

    // ---- Shared Additive Geometry Helpers ----
    private static void drawFlatRing(BufferBuilder buf, Matrix4f mat, float y, float rIn, float rOut,
                                     int cr, int cg, int cb, int alpha) {
        if (alpha <= 2) return;
        int segs = 28;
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

    private static void drawBeam(BufferBuilder buf, Matrix4f mat, float x0, float y0, float z0,
                                 float x1, float y1, float z1, float hw, int r, int g, int b, int a) {
        buf.vertex(mat, x0, y0 - hw, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0, y0 + hw, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y1 + hw, z1).color(r, g, b, a / 3).endVertex();
        buf.vertex(mat, x1, y1 - hw, z1).color(r, g, b, a / 3).endVertex();
        buf.vertex(mat, x0 - hw, y0, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0 + hw, y0, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1 + hw, y1, z1).color(r, g, b, a / 3).endVertex();
        buf.vertex(mat, x1 - hw, y1, z1).color(r, g, b, a / 3).endVertex();
    }

    private static void emitSphere(BufferBuilder buf, Matrix4f mat, float rad, int slices, int stacks,
                                   int r, int g, int b, int a) {
        for (int st = 0; st < stacks; st++) {
            float p0 = (float) (-Math.PI * 0.5 + Math.PI * st / stacks);
            float p1 = (float) (-Math.PI * 0.5 + Math.PI * (st + 1) / stacks);
            float cp0 = Mth.cos(p0), sp0 = Mth.sin(p0);
            float cp1 = Mth.cos(p1), sp1 = Mth.sin(p1);
            for (int sl = 0; sl < slices; sl++) {
                float t0 = (float) (Math.PI * 2.0 * sl / slices);
                float t1 = (float) (Math.PI * 2.0 * (sl + 1) / slices);
                buf.vertex(mat, cp0 * Mth.cos(t0) * rad, sp0 * rad, cp0 * Mth.sin(t0) * rad).color(r, g, b, a).endVertex();
                buf.vertex(mat, cp0 * Mth.cos(t1) * rad, sp0 * rad, cp0 * Mth.sin(t1) * rad).color(r, g, b, a).endVertex();
                buf.vertex(mat, cp1 * Mth.cos(t1) * rad, sp1 * rad, cp1 * Mth.sin(t1) * rad).color(r, g, b, a).endVertex();
                buf.vertex(mat, cp1 * Mth.cos(t0) * rad, sp1 * rad, cp1 * Mth.sin(t0) * rad).color(r, g, b, a).endVertex();
            }
        }
    }

    private static void emitSpike(BufferBuilder buf, Matrix4f mat, float r, float h,
                                  int tr, int tg, int tb, int br, int bg, int bb, int a) {
        int sides = 8;
        for (int i = 0; i < sides; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / sides);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / sides);
            float x0 = Mth.cos(a0) * r, z0 = Mth.sin(a0) * r;
            float x1 = Mth.cos(a1) * r, z1 = Mth.sin(a1) * r;
            buf.vertex(mat, x0, 0f, z0).color(br, bg, bb, a).endVertex();
            buf.vertex(mat, x1, 0f, z1).color(br, bg, bb, a).endVertex();
            buf.vertex(mat, x1 * 0.25f, h, z1 * 0.25f).color(tr, tg, tb, 0).endVertex();
            buf.vertex(mat, x0 * 0.25f, h, z0 * 0.25f).color(tr, tg, tb, 0).endVertex();
        }
    }

    private static void emitBox(BufferBuilder buf, Matrix4f mat, float x0, float y0, float z0,
                                float x1, float y1, float z1, int r, int g, int b, int a) {
        buf.vertex(mat, x0, y0, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y0, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y1, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0, y1, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y0, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0, y0, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0, y1, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y1, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0, y0, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0, y0, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0, y1, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0, y1, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y0, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y0, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y1, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y1, z0).color(r, g, b, a).endVertex();
    }
}
