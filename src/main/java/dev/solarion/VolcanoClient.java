package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Live 3D hierarchical .geo.json renderers, emissive glow layers, bespoke idle/walk/attack
 * animations, and escalating tier-specific particle VFX for all 6 Volcano Forge entities.
 * Does NOT touch generation, progression saving, networking, drop logic, or combat numbers.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
final class VolcanoClient {
    private static final String[] NAMES = {
            "forge_upper", "forge_middle", "forge_deep",
            "forge_guardian_one", "forge_guardian_two", "furnace_heart"
    };
    private static final String[] STRIKES={"forge_upper_ember","forge_middle_burst","forge_deep_eruption",
            "forge_guardian_beast_slam","forge_guardian_smith_strike","furnace_heart_eruption"};
    private static final String[] SIGILS={"forge_upper_sigil","forge_middle_sigil","forge_deep_sigil",
            "forge_guardian_beast","forge_guardian_smith","furnace_heart_core"};
    private static final float[] SHADOWS = {0.48f, 0.58f, 0.68f, 0.95f, 0.78f, 1.25f};
    private static final float[] SCALES = {1.02f, 1.15f, 1.28f, 1.38f, 1.38f, 1.72f};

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

            // Ambient tier-escalating embers/souls/lava sparks
            int freq = switch (tier) {
                case 0 -> 14;
                case 1 -> 9;
                case 2 -> 5;
                case 3 -> 4;
                case 4 -> 4;
                default -> 2;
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
                    level.addParticle(ParticleTypes.FLAME, rx, ry, rz, (rng.nextDouble() - 0.5) * 0.04, 0.05, (rng.nextDouble() - 0.5) * 0.04);
                }
            }

            // Distinct attack burst when swing begins
            if (mob.swingTime == 1) {
                var origin=mob.position();
                PixelFx.play(mob,STRIKES[tier],origin,origin.add(0,1,0));
                SigilRenderer.start(new SigilStart(SIGILS[tier],level.getGameTime(),mob.getId(),
                        origin,mob.getYRot(),-90,rng.nextLong()));
                double px = mob.getX();
                double py = mob.getY() + mob.getBbHeight() * 0.55;
                double pz = mob.getZ();
                int count = 6 + tier * 3;
                var burst = tier == 4 ? ParticleTypes.SOUL_FIRE_FLAME : (tier >= 3 ? ParticleTypes.LAVA : ParticleTypes.FLAME);
                for (int k = 0; k < count; k++) {
                    double a = (k * Math.PI * 2.0) / count;
                    double spd = 0.08 + tier * 0.025;
                    level.addParticle(burst, px, py, pz, Math.cos(a) * spd, 0.04 + rng.nextDouble() * 0.08, Math.sin(a) * spd);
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

            // Pass 1: register all bones respecting parent hierarchy
            var partsArr = geo.getAsJsonArray("parts");
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                String pname = p.get("name").getAsString();
                JsonArray piv = p.getAsJsonArray("pivot");
                float px = piv.get(0).getAsFloat(), py = piv.get(1).getAsFloat(), pz = piv.get(2).getAsFloat();
                PartDefinition parentDef = p.has("parent") && !p.get("parent").isJsonNull()
                        ? defs.getOrDefault(p.get("parent").getAsString(), meshRoot)
                        : meshRoot;
                PartPose pose = PartPose.offset(px, py, pz);
                defs.put(pname, parentDef.addOrReplaceChild(pname, CubeListBuilder.create(), pose));
                rest.put(pname, pose);
            }

            // Pass 2: attach boxes with exact Minecraft box UV coordinates
            int idx = 0;
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                PartDefinition dst = defs.get(p.get("name").getAsString());
                for (var bEl : p.getAsJsonArray("boxes")) {
                    addGeoBox(dst, "b" + (idx++), bEl.getAsJsonObject());
                }
            }

            this.root = LayerDefinition.create(mesh, texW, texH).bakeRoot();
            // Resolve runtime ModelPart handles by walking parent chains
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

            switch (tier) {
                case 0, 1, 2 -> animHumanoid(walk, limbSwingAmount, ageInTicks, yaw, pitch, atk);
                case 3 -> animMagmaBeast(walk, limbSwingAmount, ageInTicks, yaw, pitch, atk);
                case 4 -> animBlacksmithSpirit(limbSwingAmount, ageInTicks, yaw, pitch, atk);
                default -> animFurnaceHeart(ageInTicks, atk);
            }
        }

        private void animHumanoid(float walk, float amp, float age, float yaw, float pitch, float atk) {
            var body = part("body");
            var head = part("head");
            var ra = part("right_arm");
            var la = part("left_arm");
            var rl = part("right_leg");
            var ll = part("left_leg");

            float weight = 0.72f + tier * 0.14f;
            if (body != null) {
                body.y += Mth.sin(age * 0.08f) * (tier == 0 ? 0.25f : 0.35f);
                body.xRot = (tier == 0 ? 0.12f : 0.05f) + amp * 0.08f + atk * 0.22f;
                body.yRot = -atk * 0.34f;
            }
            if (head != null) {
                head.yRot = yaw * 0.75f;
                head.xRot = pitch * 0.65f;
            }
            if (ra != null) {
                ra.xRot = -0.18f - walk * 0.45f * weight - atk * (tier == 0 ? 1.45f : 1.85f);
                ra.zRot = 0.06f + atk * 0.24f;
            }
            if (la != null) {
                la.xRot = -0.10f + walk * 0.45f * weight - atk * 0.45f;
                la.zRot = -0.06f;
            }
            if (rl != null) rl.xRot = walk * 0.68f;
            if (ll != null) ll.xRot = -walk * 0.68f;
        }

        private void animMagmaBeast(float walk, float amp, float age, float yaw, float pitch, float atk) {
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

            if (body != null) {
                body.y += Mth.sin(age * 0.10f) * 0.32f;
                body.xRot = -atk * 0.16f + amp * 0.04f;
            }
            if (neck != null) {
                neck.xRot = -0.06f - atk * 0.22f + Mth.sin(age * 0.10f) * 0.04f;
                neck.yRot = yaw * 0.45f;
            }
            if (head != null) {
                head.yRot = yaw * 0.55f;
                head.xRot = pitch * 0.55f - atk * 0.18f;
            }
            if (jaw != null) {
                jaw.xRot = 0.08f + Mth.sin(age * 0.14f) * 0.06f + atk * 0.62f;
            }
            if (fr != null) fr.xRot = walk * 0.65f - atk * 0.55f;
            if (fl != null) fl.xRot = -walk * 0.65f + atk * 0.25f;
            if (br != null) br.xRot = -walk * 0.65f;
            if (bl != null) bl.xRot = walk * 0.65f;
            if (t1 != null) {
                t1.yRot = Mth.sin(age * 0.13f) * 0.20f;
                t1.xRot = 0.08f + atk * 0.18f;
            }
            if (t2 != null) t2.yRot = Mth.sin(age * 0.13f - 0.65f) * 0.26f;
            if (t3 != null) t3.yRot = Mth.sin(age * 0.13f - 1.3f) * 0.34f;
        }

        private void animBlacksmithSpirit(float amp, float age, float yaw, float pitch, float atk) {
            var body = part("body");
            var head = part("head");
            var ra = part("right_arm");
            var la = part("left_arm");
            var halo = part("halo");
            var mf = part("mantle_front");
            var mb = part("mantle_back");
            var ml = part("mantle_left");
            var mr = part("mantle_right");

            float hover = Mth.sin(age * 0.11f) * 1.45f;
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
                ra.xRot = -0.22f + Mth.sin(age * 0.09f) * 0.08f - atk * 1.95f;
                ra.zRot = 0.08f + atk * 0.22f;
            }
            if (la != null) {
                la.xRot = -0.28f - Mth.sin(age * 0.09f) * 0.10f - atk * 0.55f;
                la.zRot = -0.10f;
            }
            if (halo != null) {
                halo.zRot = age * 0.032f + atk * 0.45f;
            }
            float sway = Mth.sin(age * 0.14f) * 0.12f;
            if (mf != null) mf.xRot = -0.10f - amp * 0.22f + sway;
            if (mb != null) mb.xRot = 0.14f + amp * 0.34f - sway;
            if (ml != null) ml.zRot = -0.08f - sway * 0.7f;
            if (mr != null) mr.zRot = 0.08f + sway * 0.7f;
        }

        private void animFurnaceHeart(float age, float atk) {
            var cruc = part("crucible");
            var core = part("core");
            var outer = part("ring_outer");
            var inner = part("ring_inner");

            if (cruc != null) {
                cruc.y += Mth.sin(age * 0.09f) * 1.6f;
                cruc.yRot = Mth.sin(age * 0.035f) * 0.12f;
            }
            if (core != null) {
                float beat = 1.0f + Mth.sin(age * 0.22f) * 0.08f + atk * 0.18f;
                core.xScale = beat;
                core.yScale = beat;
                core.zScale = beat;
                core.yRot = age * 0.04f;
            }
            if (outer != null) {
                outer.xRot = 0.28f;
                outer.yRot = age * 0.036f;
                outer.zRot = 0.14f;
            }
            if (inner != null) {
                inner.xRot = -0.24f;
                inner.yRot = -age * 0.058f;
                inner.zRot = -0.12f;
            }
            String[] weapons = {"weapon_1", "weapon_2", "weapon_3", "weapon_4"};
            for (int i = 0; i < weapons.length; i++) {
                var w = part(weapons[i]);
                if (w == null) continue;
                float phase = age * 0.11f + i * Mth.HALF_PI;
                w.y += Mth.sin(phase) * 1.8f;
                w.xRot = -0.18f + Mth.cos(phase * 0.8f) * 0.16f - atk * 0.95f;
                w.zRot = (i % 2 == 0 ? -0.14f : 0.14f) * (1.0f + atk * 1.5f);
            }
        }
    }
}
