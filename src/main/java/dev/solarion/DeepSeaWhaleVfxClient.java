package dev.solarion;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Elisabeth / Tzitzimitl–caliber custom 3D additive VFX renderers for 「ザ・アビス」
 * centered on swaying deep-sea violet light (深海に揺らめく紫の光).
 * Always depth-tested via WorldEffectDepth.beginTranslucent() so light never bleeds through walls.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
final class DeepSeaWhaleVfxClient {
    private static final ResourceLocation WHITE_TEX =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

    // Deep-sea swaying violet light palette
    private static final int[] DEEP_INDIGO = {48, 20, 118};
    private static final int[] ROYAL_VIO   = {128, 54, 228};
    private static final int[] ORCHID      = {198, 108, 255};
    private static final int[] MAG_VIO     = {242, 128, 255};
    private static final int[] SEA_CYAN    = {148, 242, 255};
    private static final int[] CORE_WHITE  = {244, 248, 255};

    private static float shakeTrauma;
    private static float shakeAge;

    static void triggerCameraShake(Vec3 pos, float intensity) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        double dist = mc.player.position().distanceTo(pos);
        if (dist > 64.0) return;
        float falloff = (float) Math.pow(Math.max(0.0, 1.0 - dist / 64.0), 1.45);
        shakeTrauma = Math.min(3.2f, Math.max(shakeTrauma, intensity * falloff));
    }

    @SubscribeEvent public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        shakeAge += 1.0f;
        if (shakeTrauma > 0.0f) shakeTrauma = Math.max(0.0f, shakeTrauma - 0.12f);
    }

    @SubscribeEvent public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeTrauma <= 0.01f) return;
        float t = shakeAge + (float) event.getPartialTick();
        float amt = shakeTrauma * (shakeTrauma * 0.42f + 0.52f);
        event.setPitch(event.getPitch() + Mth.sin(t * 2.7f) * 1.15f * amt);
        event.setYaw(event.getYaw() + Mth.cos(t * 3.1f) * 0.95f * amt);
        event.setRoll(event.getRoll() + Mth.sin(t * 3.8f + 0.6f) * 0.72f * amt);
    }

    // -----------------------------------------------------------------------
    // 1. Transient World VFX Renderer (6 attack visuals)
    // -----------------------------------------------------------------------
    static final class WhaleVfxRenderer extends EntityRenderer<DeepSeaWhaleVfxEntity> {
        WhaleVfxRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(DeepSeaWhaleVfxEntity e) { return WHITE_TEX; }

        @Override public boolean shouldRender(DeepSeaWhaleVfxEntity e, Frustum cam, double cx, double cy, double cz) {
            return e.distanceToSqr(cx, cy, cz) < 160.0 * 160.0;
        }

        @Override public void render(DeepSeaWhaleVfxEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float t = e.ageTicks() + partial;
            float dur = e.durationTicks();
            float windup = Math.max(0.001f, e.windupTicks());
            int type = e.vfxType();
            Quaternionf camRot = entityRenderDispatcher.cameraOrientation();

            stack.pushPose();
            beginAdditive();
            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            switch (type) {
                case DeepSeaWhaleVfxEntity.TYPE_RUSH_CORRIDOR -> renderRushCorridor(buf, stack, e, t, dur, windup);
                case DeepSeaWhaleVfxEntity.TYPE_TAIL_ARC -> renderTailArc(buf, stack, e, t, dur, windup);
                case DeepSeaWhaleVfxEntity.TYPE_ROAR_WAVE -> renderRoarWave(buf, stack, e, t, dur, windup, camRot);
                case DeepSeaWhaleVfxEntity.TYPE_LIGHT_PILLAR -> renderLightPillar(buf, stack, e, t, dur, windup, camRot);
                case DeepSeaWhaleVfxEntity.TYPE_MAELSTROM -> renderMaelstrom(buf, stack, e, t, dur, windup, camRot);
                case DeepSeaWhaleVfxEntity.TYPE_ORB_BURST -> renderOrbBurst(buf, stack, e, t, dur, camRot);
            }

            tess.end();
            endAdditive();
            stack.popPose();
        }
    }

    // --- 1) Rush Corridor: twin swaying violet curtains + pulsing chevron arrows ---
    private static void renderRushCorridor(BufferBuilder buf, PoseStack stack, DeepSeaWhaleVfxEntity e,
                                           float t, float dur, float windup) {
        float halfW = e.radius();
        float len = e.length();
        Vec3 fwd = e.dir().normalize();
        Vec3 side = new Vec3(-fwd.z, 0.0, fwd.x);
        if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
        else side = side.normalize();

        float env = t < windup ? Mth.clamp(t / Math.min(8f, windup), 0f, 1f)
                : 1f - Mth.clamp((t - windup) / Math.max(1f, dur - windup), 0f, 1f);
        float intensity = t < windup ? (0.65f + 0.35f * (t / windup)) : env;
        Matrix4f mat = stack.last().pose();

        // Twin swaying vertical violet light curtains lining the rush lane
        int segs = 14;
        for (int sideSign : new int[]{-1, 1}) {
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float d0 = 2.0f + u0 * len;
                float d1 = 2.0f + u1 * len;
                float sway0 = Mth.sin(t * 0.16f + u0 * 6.5f + sideSign) * 0.38f;
                float sway1 = Mth.sin(t * 0.16f + u1 * 6.5f + sideSign) * 0.38f;
                float yBot = 0.2f;
                float yTop = 5.4f + Mth.sin(t * 0.12f + u0 * 5.0f) * 0.7f;
                Vec3 p0 = fwd.scale(d0).add(side.scale(sideSign * (halfW + sway0)));
                Vec3 p1 = fwd.scale(d1).add(side.scale(sideSign * (halfW + sway1)));
                int aBot = (int) (145 * intensity);
                int aTop = (int) (24 * intensity);
                emitQuadGrad(buf, mat,
                        (float) p0.x, (float) p0.y + yBot, (float) p0.z,
                        (float) p1.x, (float) p1.y + yBot, (float) p1.z,
                        (float) p1.x, (float) p1.y + yTop, (float) p1.z,
                        (float) p0.x, (float) p0.y + yTop, (float) p0.z,
                        ROYAL_VIO, aBot, ORCHID, aTop);
                // Bright lower guide rail ribbon
                emitQuadGrad(buf, mat,
                        (float) p0.x, (float) p0.y + 0.1f, (float) p0.z,
                        (float) p1.x, (float) p1.y + 0.1f, (float) p1.z,
                        (float) p1.x, (float) p1.y + 0.85f, (float) p1.z,
                        (float) p0.x, (float) p0.y + 0.85f, (float) p0.z,
                        SEA_CYAN, (int) (160 * intensity), MAG_VIO, (int) (80 * intensity));
            }
        }

        // Flowing forward chevron arrows pulsing down the center
        int chevrons = 5;
        float scroll = (t * 0.085f) % 1.0f;
        for (int i = 0; i < chevrons; i++) {
            float u = (i / (float) chevrons + scroll) % 1.0f;
            float d = 3.0f + u * (len - 4.0f);
            float fade = Mth.sin(u * Mth.PI);
            int al = (int) (210 * intensity * fade);
            if (al < 6) continue;
            Vec3 tip = fwd.scale(d + 2.2).add(0, 2.2, 0);
            Vec3 wl = fwd.scale(d).add(side.scale(-halfW * 0.62)).add(0, 2.2, 0);
            Vec3 wr = fwd.scale(d).add(side.scale(halfW * 0.62)).add(0, 2.2, 0);
            emitRibbonSegment(buf, mat, wl, tip, 0.55f, ORCHID, al, SEA_CYAN, al);
            emitRibbonSegment(buf, mat, tip, wr, 0.55f, SEA_CYAN, al, ORCHID, al);
        }
    }

    // --- 2) Tail Sweep Arc: swaying violet telegraph + crisp crescent slash ribbon ---
    private static void renderTailArc(BufferBuilder buf, PoseStack stack, DeepSeaWhaleVfxEntity e,
                                      float t, float dur, float windup) {
        float rMin = e.length();
        float rMax = e.radius();
        float centerRad = (float) Math.toRadians(e.yawDeg() + 90.0);
        float halfRad = (float) Math.toRadians(68.0);
        Matrix4f mat = stack.last().pose();
        float y = 2.6f;

        if (t < windup) {
            float p = Mth.clamp(t / windup, 0f, 1f);
            int al = (int) (135 * (0.4f + 0.6f * p));
            emitArcBand(buf, mat, y, rMin, rMax, centerRad - halfRad, centerRad + halfRad, 24, DEEP_INDIGO, al / 2, ROYAL_VIO, al);
            emitArcBand(buf, mat, y + 0.1f, rMax - 0.55f, rMax + 0.25f, centerRad - halfRad, centerRad + halfRad, 24, ORCHID, (int) (al * 1.4f), MAG_VIO, al);
        } else {
            float activeDur = Math.max(1f, dur - windup);
            float u = Mth.clamp((t - windup) / activeDur, 0f, 1f);
            float fade = 1f - u * u;
            float headAng = Mth.lerp(Math.min(1f, u * 1.25f), centerRad - halfRad, centerRad + halfRad);
            float tailAng = Math.max(centerRad - halfRad, headAng - halfRad * 1.35f);
            emitArcBand(buf, mat, y, rMin, rMax + 0.8f, tailAng, headAng, 22, ROYAL_VIO, (int) (150 * fade), ORCHID, (int) (235 * fade));
            emitArcBand(buf, mat, y + 0.18f, rMax - 1.4f, rMax + 1.0f, tailAng, headAng, 22, MAG_VIO, (int) (210 * fade), CORE_WHITE, (int) (250 * fade));
            // Subtle swaying vertical curtain trailing the tail fluke
            emitVerticalArcWall(buf, mat, rMax, y - 1.8f, y + 2.4f, tailAng, headAng, 18, ROYAL_VIO, (int) (120 * fade), t);
        }
    }

    // --- 3) Pressure Roar Wave: converging tendrils -> colossal double-ring violet aurora wave ---
    private static void renderRoarWave(BufferBuilder buf, PoseStack stack, DeepSeaWhaleVfxEntity e,
                                       float t, float dur, float windup, Quaternionf camRot) {
        Matrix4f mat = stack.last().pose();
        float maxR = e.radius();
        float halfBand = e.height();

        if (t < windup) {
            float p = Mth.clamp(t / windup, 0f, 1f);
            float coreR = 0.6f + 2.4f * p;
            emitLightSphere(buf, mat, coreR * 0.52f, 12, 8, CORE_WHITE, (int) (230 * p));
            emitLightSphere(buf, mat, coreR, 14, 10, ORCHID, (int) (165 * p));
            emitLightSphere(buf, mat, coreR * 1.45f, 12, 8, DEEP_INDIGO, (int) (95 * p));
            // 8 swaying violet-cyan tendrils spiraling inward toward the whale's maw
            for (int i = 0; i < 8; i++) {
                float aBase = i * Mth.TWO_PI / 8f + t * 0.12f;
                float rOuter = (1.0f - p * 0.65f) * 9.5f;
                for (int s = 0; s < 6; s++) {
                    float f0 = s / 6f, f1 = (s + 1) / 6f;
                    float a0 = aBase + f0 * 1.1f;
                    float a1 = aBase + f1 * 1.1f;
                    float rr0 = Mth.lerp(f0, rOuter, coreR * 0.4f);
                    float rr1 = Mth.lerp(f1, rOuter, coreR * 0.4f);
                    float yy0 = Mth.sin(t * 0.18f + i + f0 * 4f) * 1.8f;
                    float yy1 = Mth.sin(t * 0.18f + i + f1 * 4f) * 1.8f;
                    emitRibbonSegment(buf, mat,
                            new Vec3(Mth.cos(a0) * rr0, yy0, Mth.sin(a0) * rr0),
                            new Vec3(Mth.cos(a1) * rr1, yy1, Mth.sin(a1) * rr1),
                            0.35f, i % 2 == 0 ? ORCHID : SEA_CYAN, (int) (190 * p * (1f - f0 * 0.4f)),
                            CORE_WHITE, (int) (160 * p));
                }
            }
            return;
        }

        float activeDur = Math.max(1f, dur - windup);
        float u = Mth.clamp((t - windup) / activeDur, 0f, 1f);
        float ease = 1f - (1f - u) * (1f - u);
        float fade = 1f - u * u;
        float ringR = Mth.lerp(ease, 3.8f, maxR);

        // Twin horizontal glowing rings clearly showing the ±3.5b vertical dodge band
        emitRing(buf, mat, 0.0f, ringR - 2.6f, ringR + 0.4f, 36, ROYAL_VIO, (int) (195 * fade), ORCHID, (int) (245 * fade));
        emitRing(buf, mat, halfBand * 0.68f, ringR - 1.1f, ringR + 0.2f, 36, SEA_CYAN, (int) (150 * fade), MAG_VIO, (int) (100 * fade));
        emitRing(buf, mat, -halfBand * 0.68f, ringR - 1.1f, ringR + 0.2f, 36, DEEP_INDIGO, (int) (150 * fade), ROYAL_VIO, (int) (100 * fade));
        // Undulating vertical deep-sea violet light curtain
        emitVerticalArcWall(buf, mat, ringR, -halfBand * 0.85f, halfBand * 0.85f, 0f, Mth.TWO_PI, 36, ORCHID, (int) (175 * fade), t);

        // Scattered twinkling star motes riding the wave crest
        for (int i = 0; i < 16; i++) {
            float a = i * Mth.TWO_PI / 16f + t * 0.02f;
            float yy = Mth.sin(t * 0.18f + i * 1.4f) * (halfBand * 0.55f);
            emitStar(buf, stack, camRot, Mth.cos(a) * ringR, yy, Mth.sin(a) * ringR, 0.72f, i % 3 == 0 ? SEA_CYAN : MAG_VIO, (int) (235 * fade));
        }
    }

    // --- 4) Abyssal Light Pillar: magic circle -> 26b swaying violet aurora column ---
    private static void renderLightPillar(BufferBuilder buf, PoseStack stack, DeepSeaWhaleVfxEntity e,
                                          float t, float dur, float windup, Quaternionf camRot) {
        Matrix4f mat = stack.last().pose();
        float r = e.radius();
        float h = e.height();

        if (t < windup) {
            float p = Mth.clamp(t / windup, 0f, 1f);
            int al = (int) (185 * (0.35f + 0.65f * p));
            emitRing(buf, mat, 0.25f, r - 0.55f, r + 0.25f, 28, ROYAL_VIO, al, ORCHID, al);
            emitRing(buf, mat, 0.32f, r * 0.55f, r * 0.68f, 24, SEA_CYAN, (int) (al * 0.85f), MAG_VIO, (int) (al * 0.5f));
            // 6 faint rising swaying light threads telegraphing the exact pillar column
            for (int i = 0; i < 6; i++) {
                float a = i * Mth.TWO_PI / 6f + t * 0.08f;
                emitSwayingColumnRibbon(buf, mat, a, r * 0.85f, 0.2f, h * (0.35f + 0.65f * p), 0.35f, ORCHID, (int) (110 * p), t, i);
            }
            return;
        }

        float activeDur = Math.max(1f, dur - windup);
        float u = Mth.clamp((t - windup) / activeDur, 0f, 1f);
        float env = u < 0.14f ? u / 0.14f : (1f - (u - 0.14f) / 0.86f);
        float fade = Mth.clamp(env, 0f, 1f);
        float rad = r * (0.88f + 0.20f * Mth.sin(u * Mth.PI));

        // 1) Brilliant inner white-cyan-violet cylinder core
        emitCylinderColumn(buf, mat, rad * 0.36f, -1.0f, h, 14, CORE_WHITE, (int) (240 * fade), SEA_CYAN, (int) (95 * fade));
        emitCylinderColumn(buf, mat, rad * 0.72f, -1.0f, h, 18, ORCHID, (int) (185 * fade), ROYAL_VIO, (int) (35 * fade));
        // 2) 6 spiraling undulating deep-sea violet light curtains
        for (int i = 0; i < 6; i++) {
            float a = i * Mth.TWO_PI / 6f + t * 0.11f;
            emitSwayingColumnRibbon(buf, mat, a, rad * 0.96f, -0.5f, h, 1.35f, i % 2 == 0 ? MAG_VIO : ORCHID, (int) (220 * fade), t * 1.4f, i * 1.2f);
        }
        // 3) Ground & mid surging rings
        emitRing(buf, mat, 0.35f, rad * 0.7f, rad * 1.45f, 28, ORCHID, (int) (230 * fade), MAG_VIO, (int) (120 * fade));
        emitRing(buf, mat, h * (0.15f + 0.55f * u), rad * 0.85f, rad * 1.35f, 24, SEA_CYAN, (int) (200 * fade), ROYAL_VIO, (int) (60 * fade));
        // 4) Rising twinkling abyssal motes
        for (int i = 0; i < 12; i++) {
            float a = i * 2.1f + t * 0.16f;
            float rr = rad * (0.4f + 0.75f * ((i * 7) % 10) / 10f);
            float yy = ((t * 0.65f + i * 2.3f) % h);
            emitStar(buf, stack, camRot, Mth.cos(a) * rr, yy, Mth.sin(a) * rr, 0.58f, i % 2 == 0 ? CORE_WHITE : MAG_VIO, (int) (235 * fade));
        }
    }

    // --- 5) Abyssal Light Maelstrom: inward spiral curtains -> massive Tzitzimitl-style burst ---
    private static void renderMaelstrom(BufferBuilder buf, PoseStack stack, DeepSeaWhaleVfxEntity e,
                                        float t, float dur, float windup, Quaternionf camRot) {
        Matrix4f mat = stack.last().pose();
        float maxR = e.radius();

        if (t < windup) {
            float p = Mth.clamp(t / windup, 0f, 1f);
            float coreR = 0.8f + 3.2f * p;
            // Pulsing dark-indigo & violet abyssal singularity core
            emitLightSphere(buf, mat, coreR * 0.55f, 14, 10, DEEP_INDIGO, (int) (235 * (0.5f + 0.5f * p)));
            emitLightSphere(buf, mat, coreR * 0.88f, 14, 10, ROYAL_VIO, (int) (180 * p));
            emitLightSphere(buf, mat, coreR * 1.32f, 12, 8, ORCHID, (int) (105 * p));
            // Counter-tilted magic rings contracting toward burst radius
            emitTiltedRing(buf, mat, maxR * 0.90f, maxR, t * 0.06f, 0.36f, ROYAL_VIO, (int) (175 * p));
            emitTiltedRing(buf, mat, maxR * 0.62f, maxR * 0.72f, -t * 0.08f, -0.45f, SEA_CYAN, (int) (165 * p));
            emitTiltedRing(buf, mat, coreR * 1.45f, coreR * 1.75f, t * 0.14f, 0.25f, MAG_VIO, (int) (220 * p));
            // 8 helical swaying violet light curtains swirling inward
            for (int i = 0; i < 8; i++) {
                float aBase = i * Mth.TWO_PI / 8f + t * 0.10f;
                for (int s = 0; s < 8; s++) {
                    float f0 = s / 8f, f1 = (s + 1) / 8f;
                    float rr0 = Mth.lerp(f0, maxR * 1.1f, coreR * 0.6f);
                    float rr1 = Mth.lerp(f1, maxR * 1.1f, coreR * 0.6f);
                    float a0 = aBase + f0 * 2.4f;
                    float a1 = aBase + f1 * 2.4f;
                    float yy0 = Mth.sin(t * 0.12f + i + f0 * 3.5f) * 3.2f * (1f - f0 * 0.5f);
                    float yy1 = Mth.sin(t * 0.12f + i + f1 * 3.5f) * 3.2f * (1f - f1 * 0.5f);
                    emitRibbonSegment(buf, mat,
                            new Vec3(Mth.cos(a0) * rr0, yy0, Mth.sin(a0) * rr0),
                            new Vec3(Mth.cos(a1) * rr1, yy1, Mth.sin(a1) * rr1),
                            0.65f, i % 2 == 0 ? ORCHID : ROYAL_VIO, (int) (195 * p * (0.3f + 0.7f * f0)),
                            i % 2 == 0 ? SEA_CYAN : MAG_VIO, (int) (195 * p));
                }
            }
            return;
        }

        // Colossal implosion burst (Tzitzimitl Supernova–inspired deep-sea violet light bloom!)
        float activeDur = Math.max(1f, dur - windup);
        float u = Mth.clamp((t - windup) / activeDur, 0f, 1f);
        float ease = 1f - (1f - u) * (1f - u);
        float fade = 1f - u * u;
        float domeR = Mth.lerp(ease, 1.8f, maxR * 1.15f);

        emitLightSphere(buf, mat, domeR * 0.36f, 12, 8, CORE_WHITE, (int) (245 * fade));
        emitLightSphere(buf, mat, domeR * 0.68f, 14, 10, MAG_VIO, (int) (175 * fade));
        emitLightSphere(buf, mat, domeR, 14, 10, ROYAL_VIO, (int) (120 * fade));
        emitTiltedRing(buf, mat, domeR * 0.84f, domeR * 1.04f, t * 0.05f, 0.38f, SEA_CYAN, (int) (210 * fade));
        emitTiltedRing(buf, mat, domeR * 0.68f, domeR * 0.86f, -t * 0.06f, -0.46f, ORCHID, (int) (200 * fade));

        for (int i = 0; i < 32; i++) {
            double phi = Math.acos(1.0 - 2.0 * ((i + 0.5) / 32.0));
            double theta = Math.PI * (1.0 + Math.sqrt(5.0)) * i + t * 0.015;
            double dist = maxR * (0.25 + 0.90 * ease) * (0.65 + 0.35 * ((i * 37) % 11) / 10.0);
            float twinkle = 0.5f + 0.5f * Math.abs(Mth.sin(t * 0.22f + i * 1.7f));
            int[] col = i % 3 == 0 ? SEA_CYAN : (i % 3 == 1 ? MAG_VIO : CORE_WHITE);
            emitStar(buf, stack, camRot,
                    (float) (Math.sin(phi) * Math.cos(theta) * dist),
                    (float) (Math.cos(phi) * dist * 0.78),
                    (float) (Math.sin(phi) * Math.sin(theta) * dist),
                    (0.55f + 0.35f * (i % 3)) * twinkle, col, (int) (245 * fade * twinkle));
        }
    }

    // --- 6) Orb Burst: crisp violet light bloom + tilted ring + sparkles ---
    private static void renderOrbBurst(BufferBuilder buf, PoseStack stack, DeepSeaWhaleVfxEntity e,
                                       float t, float dur, Quaternionf camRot) {
        Matrix4f mat = stack.last().pose();
        float u = Mth.clamp(t / dur, 0f, 1f);
        float ease = 1f - (1f - u) * (1f - u);
        float fade = 1f - u * u;
        float r = Mth.lerp(ease, 0.45f, e.radius());
        emitLightSphere(buf, mat, r * 0.45f, 10, 6, CORE_WHITE, (int) (240 * fade));
        emitLightSphere(buf, mat, r * 0.92f, 10, 6, ORCHID, (int) (165 * fade));
        emitTiltedRing(buf, mat, r * 0.85f, r * 1.15f, t * 0.14f, 0.5f, SEA_CYAN, (int) (210 * fade));
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8f + t * 0.08f;
            float rr = r * (0.6f + 0.45f * ease);
            emitStar(buf, stack, camRot, Mth.cos(a) * rr, Mth.sin(i * 1.7f) * rr * 0.5f, Mth.sin(a) * rr, 0.55f, MAG_VIO, (int) (235 * fade));
        }
    }

    // -----------------------------------------------------------------------
    // 2. Swaying Deep-Sea Violet Light Orb Projectile Renderer
    // -----------------------------------------------------------------------
    static final class AbyssOrbRenderer extends EntityRenderer<DeepSeaAbyssOrbEntity> {
        AbyssOrbRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(DeepSeaAbyssOrbEntity e) { return WHITE_TEX; }

        @Override public boolean shouldRender(DeepSeaAbyssOrbEntity e, Frustum cam, double cx, double cy, double cz) {
            return e.distanceToSqr(cx, cy, cz) < 160.0 * 160.0;
        }

        @Override public void render(DeepSeaAbyssOrbEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float t = e.ageTicks() + partial;
            float ph = e.phase();
            float pulse = 0.90f + 0.16f * Mth.sin(t * 0.35f + ph);
            Quaternionf camRot = entityRenderDispatcher.cameraOrientation();
            Matrix4f mat = stack.last().pose();

            stack.pushPose();
            beginAdditive();
            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            // Inner pale-cyan star core + royal-violet halo + rotating tilted ring
            emitLightSphere(buf, mat, 0.38f * pulse, 10, 6, CORE_WHITE, 250);
            emitLightSphere(buf, mat, 0.68f * pulse, 12, 8, ORCHID, 195);
            emitLightSphere(buf, mat, 1.05f * pulse, 10, 6, ROYAL_VIO, 88);
            emitTiltedRing(buf, mat, 0.85f * pulse, 1.08f * pulse, t * 0.18f + ph, 0.55f, SEA_CYAN, 200);
            emitStar(buf, stack, camRot, 0f, 0f, 0f, 1.45f * pulse, MAG_VIO, 235);

            // 4 undulating swaying violet ribbons trailing behind the orb
            Vec3 vel = e.getDeltaMovement();
            Vec3 back = vel.lengthSqr() > 1e-4 ? vel.normalize().scale(-1.0) : new Vec3(0, 0, 1);
            Vec3 side = new Vec3(-back.z, 0, back.x);
            if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
            else side = side.normalize();
            Vec3 up = new Vec3(0, 1, 0);

            for (int r = 0; r < 4; r++) {
                float ang = r * Mth.HALF_PI + t * 0.14f + ph;
                Vec3 prev = Vec3.ZERO;
                for (int s = 1; s <= 5; s++) {
                    float f = s / 5f;
                    float sway = Mth.sin(t * 0.32f - f * 4.5f + r * 1.3f) * 0.45f * f;
                    Vec3 off = side.scale(Mth.cos(ang) * 0.42f * f + sway).add(up.scale(Mth.sin(ang) * 0.42f * f));
                    Vec3 curr = back.scale(f * 3.0f).add(off);
                    emitRibbonSegment(buf, mat, prev, curr, 0.24f * (1f - f * 0.65f),
                            r % 2 == 0 ? ORCHID : SEA_CYAN, (int) (195 * (1f - f * 0.6f)),
                            ROYAL_VIO, (int) (140 * (1f - f)));
                    prev = curr;
                }
            }

            tess.end();
            endAdditive();
            stack.popPose();
        }
    }

    // -----------------------------------------------------------------------
    // 3. Subtle Live Whale-Body Violet Aura During Attacks
    // -----------------------------------------------------------------------
    static void renderWhaleCombatAura(DeepSeaWhaleEntity e, float partial, PoseStack stack, Quaternionf camRot) {
        int act = e.actionId();
        if (act == DeepSeaWhaleEntity.ACT_NONE || e.isDeadOrDying()) return;
        float t = e.actionTick() + partial;
        float dur = e.actionDuration();
        float env = Mth.sin(Mth.clamp(t / dur, 0f, 1f) * Mth.PI);
        if (env < 0.04f) return;

        stack.pushPose();
        Matrix4f mat = stack.last().pose();
        beginAdditive();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        // Luminous swaying violet motes rising along the dorsal spine crest during major skills
        double yawRad = Math.toRadians(e.getYRot());
        Vec3 fwd = new Vec3(-Math.sin(yawRad), 0, Math.cos(yawRad));
        int count = act == DeepSeaWhaleEntity.ACT_RUSH ? 8 : 6;
        for (int i = 0; i < count; i++) {
            double frac = (i / (double) Math.max(1, count - 1)) * 2.0 - 1.0;
            float sway = Mth.sin(t * 0.22f + i * 1.1f) * 1.1f;
            Vec3 p = fwd.scale(frac * 10.0).add(sway, 8.2 + Mth.sin(t * 0.18f + i) * 0.9, 0);
            int[] col = i % 2 == 0 ? MAG_VIO : SEA_CYAN;
            emitStar(buf, stack, camRot, (float) p.x, (float) p.y, (float) p.z, 1.35f * env, col, (int) (220 * env));
        }

        // Sleek glowing bow-wake ring around snout during active Rush
        if (act == DeepSeaWhaleEntity.ACT_RUSH && t >= DeepSeaWhaleRules.DATA.rush().windupTicks()) {
            Vec3 nose = fwd.scale(10.5).add(0, 3.6, 0);
            stack.pushPose();
            stack.translate(nose.x, nose.y, nose.z);
            emitTiltedRing(buf, stack.last().pose(), 4.2f, 5.4f, yawRad, 1.35f, SEA_CYAN, (int) (185 * env));
            stack.popPose();
        }

        tess.end();
        endAdditive();
        stack.popPose();
    }

    // -----------------------------------------------------------------------
    // Additive Geometry Primitives
    // -----------------------------------------------------------------------
    private static void beginAdditive() {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.disableCull();
        WorldEffectDepth.beginTranslucent();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
    }

    private static void endAdditive() {
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void emitQuadGrad(BufferBuilder buf, Matrix4f mat,
                                     float x0, float y0, float z0, float x1, float y1, float z1,
                                     float x2, float y2, float z2, float x3, float y3, float z3,
                                     int[] cBot, int aBot, int[] cTop, int aTop) {
        buf.vertex(mat, x0, y0, z0).color(cBot[0], cBot[1], cBot[2], aBot).endVertex();
        buf.vertex(mat, x1, y1, z1).color(cBot[0], cBot[1], cBot[2], aBot).endVertex();
        buf.vertex(mat, x2, y2, z2).color(cTop[0], cTop[1], cTop[2], aTop).endVertex();
        buf.vertex(mat, x3, y3, z3).color(cTop[0], cTop[1], cTop[2], aTop).endVertex();
    }

    private static void emitRibbonSegment(BufferBuilder buf, Matrix4f mat, Vec3 a, Vec3 b, float halfW,
                                          int[] c0, int a0, int[] c1, int a1) {
        Vec3 d = b.subtract(a);
        Vec3 side = new Vec3(-d.z, 0, d.x);
        if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
        else side = side.normalize();
        Vec3 s = side.scale(halfW);
        emitQuadGrad(buf, mat,
                (float) (a.x - s.x), (float) (a.y - s.y), (float) (a.z - s.z),
                (float) (a.x + s.x), (float) (a.y + s.y), (float) (a.z + s.z),
                (float) (b.x + s.x), (float) (b.y + s.y), (float) (b.z + s.z),
                (float) (b.x - s.x), (float) (b.y - s.y), (float) (b.z - s.z),
                c0, a0, c1, a1);
    }

    private static void emitRing(BufferBuilder buf, Matrix4f mat, float y, float rIn, float rOut, int segs,
                                 int[] cIn, int aIn, int[] cOut, int aOut) {
        emitArcBand(buf, mat, y, rIn, rOut, 0f, Mth.TWO_PI, segs, cIn, aIn, cOut, aOut);
    }

    private static void emitArcBand(BufferBuilder buf, Matrix4f mat, float y, float rIn, float rOut,
                                    float aStart, float aEnd, int segs,
                                    int[] cIn, int aIn, int[] cOut, int aOut) {
        for (int i = 0; i < segs; i++) {
            float t0 = Mth.lerp(i / (float) segs, aStart, aEnd);
            float t1 = Mth.lerp((i + 1) / (float) segs, aStart, aEnd);
            float x0 = Mth.cos(t0), z0 = Mth.sin(t0);
            float x1 = Mth.cos(t1), z1 = Mth.sin(t1);
            buf.vertex(mat, x0 * rIn, y, z0 * rIn).color(cIn[0], cIn[1], cIn[2], aIn).endVertex();
            buf.vertex(mat, x1 * rIn, y, z1 * rIn).color(cIn[0], cIn[1], cIn[2], aIn).endVertex();
            buf.vertex(mat, x1 * rOut, y, z1 * rOut).color(cOut[0], cOut[1], cOut[2], aOut).endVertex();
            buf.vertex(mat, x0 * rOut, y, z0 * rOut).color(cOut[0], cOut[1], cOut[2], aOut).endVertex();
        }
    }

    private static void emitTiltedRing(BufferBuilder buf, Matrix4f mat, float rIn, float rOut,
                                       double yawRad, double tiltRad, int[] col, int alpha) {
        int segs = 28;
        float cy = (float) Math.cos(yawRad), sy = (float) Math.sin(yawRad);
        float ct = (float) Math.cos(tiltRad), st = (float) Math.sin(tiltRad);
        for (int i = 0; i < segs; i++) {
            float a0 = i * Mth.TWO_PI / segs;
            float a1 = (i + 1) * Mth.TWO_PI / segs;
            float[] p0i = tiltPt(Mth.cos(a0) * rIn, Mth.sin(a0) * rIn, cy, sy, ct, st);
            float[] p1i = tiltPt(Mth.cos(a1) * rIn, Mth.sin(a1) * rIn, cy, sy, ct, st);
            float[] p1o = tiltPt(Mth.cos(a1) * rOut, Mth.sin(a1) * rOut, cy, sy, ct, st);
            float[] p0o = tiltPt(Mth.cos(a0) * rOut, Mth.sin(a0) * rOut, cy, sy, ct, st);
            buf.vertex(mat, p0i[0], p0i[1], p0i[2]).color(col[0], col[1], col[2], alpha / 3).endVertex();
            buf.vertex(mat, p1i[0], p1i[1], p1i[2]).color(col[0], col[1], col[2], alpha / 3).endVertex();
            buf.vertex(mat, p1o[0], p1o[1], p1o[2]).color(col[0], col[1], col[2], alpha).endVertex();
            buf.vertex(mat, p0o[0], p0o[1], p0o[2]).color(col[0], col[1], col[2], alpha).endVertex();
        }
    }

    private static float[] tiltPt(float x, float z, float cy, float sy, float ct, float st) {
        float y = z * st;
        float zt = z * ct;
        return new float[]{x * cy - zt * sy, y, x * sy + zt * cy};
    }

    private static void emitVerticalArcWall(BufferBuilder buf, Matrix4f mat, float r, float yBot, float yTop,
                                            float aStart, float aEnd, int segs, int[] col, int alpha, float time) {
        for (int i = 0; i < segs; i++) {
            float t0 = Mth.lerp(i / (float) segs, aStart, aEnd);
            float t1 = Mth.lerp((i + 1) / (float) segs, aStart, aEnd);
            float sway0 = Mth.sin(time * 0.16f + t0 * 5.0f) * 0.45f;
            float sway1 = Mth.sin(time * 0.16f + t1 * 5.0f) * 0.45f;
            float x0 = Mth.cos(t0) * (r + sway0), z0 = Mth.sin(t0) * (r + sway0);
            float x1 = Mth.cos(t1) * (r + sway1), z1 = Mth.sin(t1) * (r + sway1);
            emitQuadGrad(buf, mat, x0, yBot, z0, x1, yBot, z1, x1, yTop, z1, x0, yTop, z0,
                    col, alpha / 4, col, alpha);
        }
    }

    private static void emitCylinderColumn(BufferBuilder buf, Matrix4f mat, float r, float yBot, float yTop,
                                           int segs, int[] cBot, int aBot, int[] cTop, int aTop) {
        for (int i = 0; i < segs; i++) {
            float a0 = i * Mth.TWO_PI / segs;
            float a1 = (i + 1) * Mth.TWO_PI / segs;
            emitQuadGrad(buf, mat,
                    Mth.cos(a0) * r, yBot, Mth.sin(a0) * r,
                    Mth.cos(a1) * r, yBot, Mth.sin(a1) * r,
                    Mth.cos(a1) * r, yTop, Mth.sin(a1) * r,
                    Mth.cos(a0) * r, yTop, Mth.sin(a0) * r,
                    cBot, aBot, cTop, aTop);
        }
    }

    private static void emitSwayingColumnRibbon(BufferBuilder buf, Matrix4f mat, float baseAngle, float radius,
                                                float yBot, float yTop, float width, int[] col, int alpha,
                                                float time, float phase) {
        int steps = 10;
        for (int s = 0; s < steps; s++) {
            float u0 = s / (float) steps;
            float u1 = (s + 1) / (float) steps;
            float y0 = Mth.lerp(u0, yBot, yTop);
            float y1 = Mth.lerp(u1, yBot, yTop);
            float a0 = baseAngle + u0 * 1.6f + Mth.sin(time * 0.14f + u0 * 5.0f + phase) * 0.22f;
            float a1 = baseAngle + u1 * 1.6f + Mth.sin(time * 0.14f + u1 * 5.0f + phase) * 0.22f;
            float r0 = radius + Mth.sin(time * 0.18f + u0 * 6.0f + phase) * 0.35f;
            float r1 = radius + Mth.sin(time * 0.18f + u1 * 6.0f + phase) * 0.35f;
            float nx0 = -Mth.sin(a0) * width * 0.5f, nz0 = Mth.cos(a0) * width * 0.5f;
            float nx1 = -Mth.sin(a1) * width * 0.5f, nz1 = Mth.cos(a1) * width * 0.5f;
            float cx0 = Mth.cos(a0) * r0, cz0 = Mth.sin(a0) * r0;
            float cx1 = Mth.cos(a1) * r1, cz1 = Mth.sin(a1) * r1;
            int al0 = (int) (alpha * (1f - u0 * 0.65f));
            int al1 = (int) (alpha * (1f - u1 * 0.65f));
            emitQuadGrad(buf, mat,
                    cx0 - nx0, y0, cz0 - nz0, cx0 + nx0, y0, cz0 + nz0,
                    cx1 + nx1, y1, cz1 + nz1, cx1 - nx1, y1, cz1 - nz1,
                    col, al0, SEA_CYAN, al1);
        }
    }

    private static void emitLightSphere(BufferBuilder buf, Matrix4f mat, float r, int slices, int stacks, int[] col, int alpha) {
        for (int j = 0; j < stacks; j++) {
            float p0 = (float) (-Math.PI * 0.5 + Math.PI * j / stacks);
            float p1 = (float) (-Math.PI * 0.5 + Math.PI * (j + 1) / stacks);
            float y0 = Mth.sin(p0) * r, c0 = Mth.cos(p0) * r;
            float y1 = Mth.sin(p1) * r, c1 = Mth.cos(p1) * r;
            for (int i = 0; i < slices; i++) {
                float t0 = i * Mth.TWO_PI / slices;
                float t1 = (i + 1) * Mth.TWO_PI / slices;
                buf.vertex(mat, Mth.cos(t0) * c0, y0, Mth.sin(t0) * c0).color(col[0], col[1], col[2], alpha).endVertex();
                buf.vertex(mat, Mth.cos(t1) * c0, y0, Mth.sin(t1) * c0).color(col[0], col[1], col[2], alpha).endVertex();
                buf.vertex(mat, Mth.cos(t1) * c1, y1, Mth.sin(t1) * c1).color(col[0], col[1], col[2], alpha).endVertex();
                buf.vertex(mat, Mth.cos(t0) * c1, y1, Mth.sin(t0) * c1).color(col[0], col[1], col[2], alpha).endVertex();
            }
        }
    }

    private static void emitStar(BufferBuilder buf, PoseStack stack, Quaternionf camRot,
                                 float x, float y, float z, float len, int[] col, int alpha) {
        if (alpha <= 4) return;
        stack.pushPose();
        stack.translate(x, y, z);
        stack.mulPose(camRot);
        Matrix4f bm = stack.last().pose();
        float w = len * 0.22f;
        // 4-point diamond flare (horizontal + vertical tapered needles)
        buf.vertex(bm, -len, 0, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, 0, -w, 0).color(CORE_WHITE[0], CORE_WHITE[1], CORE_WHITE[2], alpha).endVertex();
        buf.vertex(bm, len, 0, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, 0, w, 0).color(CORE_WHITE[0], CORE_WHITE[1], CORE_WHITE[2], alpha).endVertex();

        buf.vertex(bm, -w, 0, 0).color(CORE_WHITE[0], CORE_WHITE[1], CORE_WHITE[2], alpha).endVertex();
        buf.vertex(bm, 0, -len, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, w, 0, 0).color(CORE_WHITE[0], CORE_WHITE[1], CORE_WHITE[2], alpha).endVertex();
        buf.vertex(bm, 0, len, 0).color(col[0], col[1], col[2], 0).endVertex();
        stack.popPose();
    }

    private DeepSeaWhaleVfxClient() {}
}
