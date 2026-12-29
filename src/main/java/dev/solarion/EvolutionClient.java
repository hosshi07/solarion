package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
public final class EvolutionClient {
    private static final Map<UUID, Evolution.Look> LOOKS = new HashMap<>();
    private static final Map<UUID, ChaosTrail> TRAILS = new HashMap<>();

    private static final ResourceLocation PARTS_TEX = new ResourceLocation(Solarion.ID, "textures/entity/evolution_parts.png");
    private static final ResourceLocation PARTS_GLOW = new ResourceLocation(Solarion.ID, "textures/entity/evolution_parts_glow.png");
    private static final ResourceLocation AURA_TEX = new ResourceLocation(Solarion.ID, "textures/entity/evolution_aura.png");
    private static final ResourceLocation AURA_GLOW = new ResourceLocation(Solarion.ID, "textures/entity/evolution_aura_glow.png");
    private static final String GEO_PATH = "/assets/solarion/models/entity/evolution_parts.geo.json";

    private static final float PLAYER_SCALE = 0.9375f;
    private static final float MAX_STACK_BOOST = 0.14f;
    private static final float STACK_BOOST_STEP = 0.045f;
    private static final float ORDER_PULSE_PERIOD = 40f;
    private static final float TRAIL_POS_LERP = 0.18f;
    private static final float TRAIL_YAW_LERP = 0.16f;
    private static final double TRAIL_MAX_HORIZ = 0.85;
    private static final double TRAIL_MAX_VERT = 0.75;
    private static final double AURA_RANGE_SQR = 48.0 * 48.0;
    private static final double AURA_FAR_SQR = 24.0 * 24.0;
    private static final float AURA_ATLAS_SIZE = 64f;
    private static final float AURA_CELL = 16f;
    private static final float AURA_PAD = 4f;
    private static final float AURA_SPRITE_PX = 8f;

    private static ModelPart PARTS;

    private static ModelPart parts() {
        if (PARTS == null) PARTS = loadParts();
        return PARTS;
    }

    private static final class ChaosTrail {
        ResourceLocation dim;
        double prevX, prevY, prevZ;
        double x, y, z;
        float prevYaw, yaw;

        ChaosTrail(Player p) {
            snap(p);
        }

        void snap(Player p) {
            dim = p.level().dimension().location();
            prevX = x = p.getX();
            prevY = y = p.getY();
            prevZ = z = p.getZ();
            prevYaw = yaw = p.yBodyRot;
        }

        void step(Player p) {
            ResourceLocation curDim = p.level().dimension().location();
            double dx = p.getX() - x;
            double dy = p.getY() - y;
            double dz = p.getZ() - z;
            if (!curDim.equals(dim) || dx * dx + dy * dy + dz * dz > 36.0) {
                snap(p);
                return;
            }
            prevX = x;
            prevY = y;
            prevZ = z;
            prevYaw = yaw;
            x += dx * TRAIL_POS_LERP;
            y += dy * TRAIL_POS_LERP;
            z += dz * TRAIL_POS_LERP;
            float[] clamped = clampTrailDelta(x - p.getX(), y - p.getY(), z - p.getZ());
            x = p.getX() + clamped[0];
            y = p.getY() + clamped[1];
            z = p.getZ() + clamped[2];
            yaw = yaw + Mth.wrapDegrees(p.yBodyRot - yaw) * TRAIL_YAW_LERP;
        }

        float[] renderDelta(Player p, float partial) {
            double rx = Mth.lerp(partial, prevX, x) - Mth.lerp(partial, p.xo, p.getX());
            double ry = Mth.lerp(partial, prevY, y) - Mth.lerp(partial, p.yo, p.getY());
            double rz = Mth.lerp(partial, prevZ, z) - Mth.lerp(partial, p.zo, p.getZ());
            return clampTrailDelta(rx, ry, rz);
        }

        float renderYaw(float partial) {
            return prevYaw + Mth.wrapDegrees(yaw - prevYaw) * partial;
        }
    }

    static void receive(Evolution.Look look) {
        LOOKS.put(look.id(), look);
    }

    static boolean visible(UUID id) {
        return LOOKS.containsKey(id) && LOOKS.get(id).visible();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        LOOKS.clear();
        TRAILS.clear();
    }

    static float stackBoost(int stack) {
        if (stack <= 1) return 0f;
        return Math.min(MAX_STACK_BOOST, (stack - 1) * STACK_BOOST_STEP);
    }

    static float orderPulse(float age) {
        float s = 0.5f + 0.5f * Mth.sin(age * (Mth.TWO_PI / ORDER_PULSE_PERIOD));
        return s * s;
    }

    static float chaosFlicker(float age, int salt) {
        float wave = 0.5f + 0.25f * Mth.sin(age * 0.37f + salt * 1.7f)
                + 0.25f * Mth.sin(age * 0.89f + salt * 3.1f);
        int bucket = Mth.floor(age * 0.5f) + salt * 13;
        int h = (bucket * 1103515245 + 12345) >>> 16;
        float spike = (h & 31) < 5 ? 1.0f : ((h & 31) > 28 ? 0.18f : wave);
        return Mth.clamp(0.18f + 0.82f * spike, 0.18f, 1.0f);
    }

    static float[] clampTrailDelta(double dx, double dy, double dz) {
        double h = Math.hypot(dx, dz);
        if (h > TRAIL_MAX_HORIZ && h > 1e-6) {
            double s = TRAIL_MAX_HORIZ / h;
            dx *= s;
            dz *= s;
        }
        dy = Mth.clamp(dy, -TRAIL_MAX_VERT, TRAIL_MAX_VERT);
        return new float[]{(float) dx, (float) dy, (float) dz};
    }

    private static ModelPart loadParts() {
        JsonObject geo;
        try (var in = new InputStreamReader(
                Objects.requireNonNull(EvolutionClient.class.getResourceAsStream(GEO_PATH)),
                StandardCharsets.UTF_8)) {
            geo = JsonParser.parseReader(in).getAsJsonObject();
        } catch (Exception e) {
            throw new RuntimeException("Failed to load " + GEO_PATH, e);
        }
        int texW = geo.getAsJsonArray("texture_size").get(0).getAsInt();
        int texH = geo.getAsJsonArray("texture_size").get(1).getAsInt();
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        int idx = 0;
        for (var el : geo.getAsJsonArray("groups")) {
            JsonObject g = el.getAsJsonObject();
            String name = g.get("name").getAsString();
            PartDefinition groupDef = root.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.ZERO);
            for (var bEl : g.getAsJsonArray("boxes")) {
                addBox(groupDef, "b" + (idx++), bEl.getAsJsonObject());
            }
        }
        return LayerDefinition.create(mesh, texW, texH).bakeRoot();
    }

    private static void addBox(PartDefinition parent, String id, JsonObject bx) {
        JsonArray o = bx.getAsJsonArray("origin");
        JsonArray s = bx.getAsJsonArray("size");
        JsonArray uv = bx.getAsJsonArray("uv");
        float ox = o.get(0).getAsFloat(), oy = o.get(1).getAsFloat(), oz = o.get(2).getAsFloat();
        float sx = s.get(0).getAsFloat(), sy = s.get(1).getAsFloat(), sz = s.get(2).getAsFloat();
        int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();
        if (bx.has("rot") && !bx.get("rot").isJsonNull()) {
            JsonArray r = bx.getAsJsonArray("rot");
            JsonArray p = bx.getAsJsonArray("rot_pivot");
            float px = p.get(0).getAsFloat(), py = p.get(1).getAsFloat(), pz = p.get(2).getAsFloat();
            parent.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox - px, oy - py, oz - pz, sx, sy, sz),
                    PartPose.offsetAndRotation(px, py, pz,
                            r.get(0).getAsFloat() * Mth.DEG_TO_RAD,
                            r.get(1).getAsFloat() * Mth.DEG_TO_RAD,
                            r.get(2).getAsFloat() * Mth.DEG_TO_RAD));
        } else {
            parent.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox, oy, oz, sx, sy, sz),
                    PartPose.ZERO);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) return;
        Map<UUID, Player> present = new HashMap<>();
        for (var p : mc.level.players()) {
            var look = LOOKS.get(p.getUUID());
            if (look == null || !look.visible() || look.layers().isEmpty()
                    || !look.layers().contains(PlayerData.Affinity.CHAOS)
                    || FormClient.transformed(p.getUUID()) || !p.isAlive()) continue;
            present.put(p.getUUID(), p);
            TRAILS.computeIfAbsent(p.getUUID(), k -> new ChaosTrail(p)).step(p);
        }
        TRAILS.keySet().retainAll(present.keySet());
    }

    private static void renderGroup(
            String key, PoseStack pose, VertexConsumer solid, VertexConsumer glow,
            int light, float glowMult) {
        var modelParts = parts();
        if (!modelParts.hasChild(key)) return;
        var part = modelParts.getChild(key);
        part.render(pose, solid, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        if (glowMult > 0.02f) {
            part.render(pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    glowMult, glowMult, glowMult, 1f);
        }
    }

    @SubscribeEvent
    public static void render(RenderPlayerEvent.Post event) {
        var p = event.getEntity();
        var look = LOOKS.get(p.getUUID());
        if (look == null || !look.visible() || look.layers().isEmpty()
                || p.isInvisible() || p.isSpectator() || FormClient.transformed(p.getUUID())) return;

        var counts = new LinkedHashMap<PlayerData.Affinity, Integer>();
        for (var a : look.layers()) counts.merge(a, 1, Integer::sum);

        var mc = Minecraft.getInstance();
        var pose = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        var solid = buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS_TEX));
        var glow = buffers.getBuffer(RenderType.eyes(PARTS_GLOW));
        int light = event.getPackedLight();
        float partial = event.getPartialTick();
        float age = p.tickCount + partial;
        float bodyYaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);

        float pulse = orderPulse(age);
        ChaosTrail trail = counts.containsKey(PlayerData.Affinity.CHAOS) ? TRAILS.get(p.getUUID()) : null;
        float[] lag = trail != null ? trail.renderDelta(p, partial) : new float[]{0f, 0f, 0f};
        float trailYaw = trail != null ? trail.renderYaw(partial) : bodyYaw;

        for (var entry : counts.entrySet()) {
            var affinity = entry.getKey();
            int stack = entry.getValue();
            float scale = 1f + stackBoost(stack);

            switch (affinity) {
                case NATURE -> {
                    float sway = Mth.sin(age * 0.045f) * 0.032f;
                    // Shoulder vines, leaves, thorns & buds
                    pose.pushPose();
                    pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
                    pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
                    pose.translate(0.0, -1.501, 0.0);
                    event.getRenderer().getModel().body.translateAndRotate(pose);
                    pose.mulPose(Axis.ZP.rotation(sway));
                    pose.scale(scale, scale, scale);
                    renderGroup("NATURE", pose, solid, glow, light, 0.9f);
                    if (stack >= 2) renderGroup("NATURE_EXTRA", pose, solid, glow, light, 0.95f);
                    pose.popPose();

                    // Grounded feet sprouts, briar & blossoms
                    pose.pushPose();
                    pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
                    pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
                    pose.mulPose(Axis.ZP.rotation(sway * 0.55f));
                    pose.scale(scale, 1f + (scale - 1f) * 0.85f, scale);
                    renderGroup("NATURE_FEET", pose, solid, glow, light, 0.9f);
                    if (stack >= 2) renderGroup("NATURE_FEET_EXTRA", pose, solid, glow, light, 0.95f);
                    pose.popPose();
                }
                case SPACE -> {
                    // Broken ring + glass shards orbiting torso center
                    pose.pushPose();
                    pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
                    pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
                    pose.translate(0.0, -1.05 + Mth.sin(age * 0.055f) * 0.045, 0.0);
                    pose.mulPose(Axis.XP.rotationDegrees(12f));
                    pose.mulPose(Axis.ZP.rotationDegrees(-8f));
                    pose.mulPose(Axis.YP.rotation(age * 0.032f));
                    pose.scale(scale, scale, scale);
                    renderGroup("SPACE", pose, solid, glow, light, 1.0f);
                    pose.popPose();

                    // Counter-orbiting jagged spatial rifts & secondary arc
                    pose.pushPose();
                    pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
                    pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
                    pose.translate(0.0, -1.05 + Mth.sin(age * 0.048f + 1.8f) * 0.04, 0.0);
                    pose.mulPose(Axis.XP.rotationDegrees(-14f));
                    pose.mulPose(Axis.ZP.rotationDegrees(10f));
                    pose.mulPose(Axis.YP.rotation(-age * 0.023f + 1.9f));
                    pose.scale(scale, scale, scale);
                    renderGroup("SPACE_RIFTS", pose, solid, glow, light, 0.95f);
                    pose.popPose();

                    if (stack >= 2) {
                        pose.pushPose();
                        pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
                        pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
                        pose.translate(0.0, -1.05 + Mth.cos(age * 0.062f) * 0.05, 0.0);
                        pose.mulPose(Axis.XP.rotationDegrees(6f));
                        pose.mulPose(Axis.ZP.rotationDegrees(16f));
                        pose.mulPose(Axis.YP.rotation(age * 0.044f + 0.8f));
                        pose.scale(scale, scale, scale);
                        renderGroup("SPACE_EXTRA", pose, solid, glow, light, 1.0f);
                        pose.popPose();
                    }
                }
                case ORDER -> {
                    float glowBeat = 0.55f + 0.45f * pulse;
                    float beatScale = scale * (1f + 0.045f * pulse);
                    // Overhead platinum halo & cross pulsing regularly around halo center
                    pose.pushPose();
                    pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
                    pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
                    pose.translate(0.0, -1.501, 0.0);
                    event.getRenderer().getModel().head.translateAndRotate(pose);
                    pose.translate(0.0, -11.8 / 16.0, 2.2 / 16.0);
                    pose.scale(beatScale, beatScale, beatScale);
                    pose.translate(0.0, 11.8 / 16.0, -2.2 / 16.0);
                    renderGroup("ORDER", pose, solid, glow, light, glowBeat);
                    if (stack >= 2) renderGroup("ORDER_EXTRA", pose, solid, glow, light, glowBeat);
                    pose.popPose();

                    // Neat symmetrical platinum-ivory feathers behind shoulder blades
                    pose.pushPose();
                    pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
                    pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
                    pose.translate(0.0, -1.501, 0.0);
                    event.getRenderer().getModel().body.translateAndRotate(pose);
                    float fScale = scale * (1f + 0.025f * pulse);
                    pose.translate(0.0, 2.2 / 16.0, 3.6 / 16.0);
                    pose.scale(fScale, scale, scale);
                    pose.translate(0.0, -2.2 / 16.0, -3.6 / 16.0);
                    renderGroup("ORDER_FEATHERS", pose, solid, glow, light, glowBeat);
                    if (stack >= 2) renderGroup("ORDER_FEATHERS_EXTRA", pose, solid, glow, light, glowBeat);
                    pose.popPose();
                }
                case CHAOS -> {
                    float fSmoke = chaosFlicker(age, 1);
                    float fOrn = chaosFlicker(age, 7);
                    float fExtra = chaosFlicker(age, 19);
                    float jitterX = Mth.sin(age * 0.93f) * 0.015f;
                    float jitterY = Mth.cos(age * 0.71f) * 0.018f;

                    pose.pushPose();
                    pose.translate(lag[0] + jitterX, lag[1] + jitterY, lag[2]);
                    pose.mulPose(Axis.YP.rotationDegrees(180f - trailYaw));
                    pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
                    pose.translate(0.0, -1.501, 0.0);
                    pose.scale(scale, scale, scale);
                    renderGroup("CHAOS", pose, solid, glow, light, fSmoke);
                    renderGroup("CHAOS_ORNAMENTS", pose, solid, glow, light, fOrn);
                    if (stack >= 2) renderGroup("CHAOS_EXTRA", pose, solid, glow, light, fExtra);
                    pose.popPose();
                }
            }
        }

        // Pixel-art world-space aura sprites (skip own first-person camera to preserve view clarity)
        boolean selfFirstPerson = p == mc.player && mc.options.getCameraType().isFirstPerson();
        if (!selfFirstPerson && mc.player != null) {
            double distSqr = mc.player.distanceToSqr(p);
            if (distSqr <= AURA_RANGE_SQR) {
                renderPixelAura(p, counts, pose, buffers, light, age, bodyYaw, lag, trailYaw, pulse, distSqr > AURA_FAR_SQR);
            }
        }
    }

    private static void renderPixelAura(
            Player p, Map<PlayerData.Affinity, Integer> counts, PoseStack pose,
            net.minecraft.client.renderer.MultiBufferSource buffers, int light,
            float age, float bodyYaw, float[] lag, float trailYaw, float pulse, boolean far) {
        var mc = Minecraft.getInstance();
        Quaternionf cam = mc.getEntityRenderDispatcher().cameraOrientation();
        var solid = buffers.getBuffer(RenderType.entityCutoutNoCull(AURA_TEX));
        var glow = buffers.getBuffer(RenderType.eyes(AURA_GLOW));
        int mixed = counts.size();

        for (var entry : counts.entrySet()) {
            var aff = entry.getKey();
            int stack = entry.getValue();
            int row = aff.ordinal();
            int baseCount = mixed >= 3 ? 4 : (mixed == 2 ? 5 : 6);
            int n = Math.min(9, baseCount + Math.min(3, stack - 1));
            if (far) n = Math.max(2, (n + 1) / 2);

            for (int i = 0; i < n; i++) {
                int spriteCol = i & 3;
                float u0 = (spriteCol * AURA_CELL + AURA_PAD) / AURA_ATLAS_SIZE;
                float v0 = (row * AURA_CELL + AURA_PAD) / AURA_ATLAS_SIZE;
                float u1 = (spriteCol * AURA_CELL + AURA_PAD + AURA_SPRITE_PX) / AURA_ATLAS_SIZE;
                float v1 = (row * AURA_CELL + AURA_PAD + AURA_SPRITE_PX) / AURA_ATLAS_SIZE;

                double px, py, pz;
                float half;
                float glowMult = 1f;
                switch (aff) {
                    case NATURE -> {
                        float phase = age * 0.022f + i * (Mth.TWO_PI / n);
                        double r = 0.56 + 0.14 * Math.sin(age * 0.04f + i * 1.9f);
                        double[] w = rotateLocalXZ(Math.cos(phase) * r, Math.sin(phase) * r, bodyYaw);
                        px = w[0];
                        pz = w[1];
                        py = 0.18 + ((age * 0.012f + i * (1.42f / n)) % 1.42f);
                        half = 0.09f;
                        glowMult = 0.85f;
                    }
                    case SPACE -> {
                        float phase = age * (0.036f + (i & 1) * 0.012f) * (i % 2 == 0 ? 1f : -1f) + i * (Mth.TWO_PI / n);
                        double r = 0.78 + 0.12 * (i & 1);
                        double[] w = rotateLocalXZ(Math.cos(phase) * r, Math.sin(phase) * r, bodyYaw);
                        px = w[0];
                        pz = w[1];
                        py = 0.98 + 0.38 * Math.sin(phase * 1.6f + i);
                        half = 0.095f;
                        glowMult = 0.95f;
                    }
                    case ORDER -> {
                        float ang = i * (Mth.TWO_PI / n) + age * 0.010f;
                        float r = 0.62f;
                        double[] w = rotateLocalXZ(Mth.cos(ang) * r, Mth.sin(ang) * r * 0.55 + 0.16, bodyYaw);
                        px = w[0];
                        pz = w[1];
                        py = (i % 2 == 0 ? 1.92f : 1.24f) + 0.05f * pulse;
                        half = 0.09f * (0.9f + 0.18f * pulse);
                        glowMult = 0.55f + 0.45f * pulse;
                    }
                    case CHAOS -> {
                        float flick = chaosFlicker(age, i * 5 + 3);
                        if (flick < 0.24f) continue;
                        float phase = age * 0.025f + i * (Mth.TWO_PI / n);
                        double r = 0.52 + 0.18 * (i & 1);
                        double[] w = rotateLocalXZ(Mth.cos(phase) * r, 0.38 + Math.abs(Mth.sin(phase)) * 0.42, trailYaw);
                        px = lag[0] + w[0];
                        pz = lag[2] + w[1];
                        py = lag[1] + 0.48 + ((age * 0.014f + i * (1.28f / n)) % 1.28f);
                        half = 0.10f;
                        glowMult = flick;
                    }
                    default -> { continue; }
                }

                pose.pushPose();
                pose.translate(px, py, pz);
                pose.mulPose(cam);
                PoseStack.Pose last = pose.last();
                Matrix4f mat = last.pose();
                Matrix3f nrm = last.normal();
                emitBillboard(solid, mat, nrm, half, u0, v0, u1, v1, 255, 255, 255, 255, light);
                int gi = (int) (255f * Mth.clamp(glowMult, 0f, 1f));
                if (gi > 8) {
                    emitBillboard(glow, mat, nrm, half, u0, v0, u1, v1, gi, gi, gi, 255, LightTexture.FULL_BRIGHT);
                }
                pose.popPose();
            }
        }
    }

    private static double[] rotateLocalXZ(double lx, double lz, float yawDeg) {
        // Matches Axis.YP.rotationDegrees(180f - yawDeg) on (-lx, lz): local -Z faces player forward.
        double rad = Math.toRadians(180.0 - yawDeg);
        double c = Math.cos(rad);
        double s = Math.sin(rad);
        double x = -lx;
        return new double[]{x * c + lz * s, -x * s + lz * c};
    }

    private static void emitBillboard(
            VertexConsumer vc, Matrix4f mat, Matrix3f nrm,
            float half, float u0, float v0, float u1, float v1,
            int r, int g, int b, int a, int light) {
        vc.vertex(mat, -half, -half, 0f).color(r, g, b, a).uv(u0, v1)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nrm, 0f, 0f, 1f).endVertex();
        vc.vertex(mat, half, -half, 0f).color(r, g, b, a).uv(u1, v1)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nrm, 0f, 0f, 1f).endVertex();
        vc.vertex(mat, half, half, 0f).color(r, g, b, a).uv(u1, v0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nrm, 0f, 0f, 1f).endVertex();
        vc.vertex(mat, -half, half, 0f).color(r, g, b, a).uv(u0, v0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nrm, 0f, 0f, 1f).endVertex();
    }
}
