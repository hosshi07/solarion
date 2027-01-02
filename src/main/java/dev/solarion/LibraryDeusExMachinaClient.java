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
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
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
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * GeckoLib renderer, death-fading emissive layer, live broom thruster wake / halo aura,
 * and depth-tested additive 3D VFX renderers for 「デウス・エクス・マキナ」.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
final class LibraryDeusExMachinaClient {
    private static final ResourceLocation WHITE_TEX =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");
    private static final ResourceLocation GLOW_TEX =
            ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/library_deus_ex_machina_glow.png");

    // Clockwork ice-cyan & gilded-gold palette
    private static final int[] GOLD_DEEP  = {192, 138, 42};
    private static final int[] GOLD_LIGHT = {255, 224, 132};
    private static final int[] CYAN_DEEP  = {58, 178, 232};
    private static final int[] CYAN_CORE  = {138, 240, 255};
    private static final int[] SILVER_ICE = {212, 244, 255};
    private static final int[] WHITE_CORE = {255, 253, 246};

    private static float shakeTrauma;
    private static float shakeAge;

    static void triggerCameraShake(Vec3 pos, float intensity) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        double dist = mc.player.position().distanceTo(pos);
        if (dist > 56.0) return;
        float falloff = (float) Math.pow(Math.max(0.0, 1.0 - dist / 56.0), 1.4);
        shakeTrauma = Math.min(2.6f, Math.max(shakeTrauma, intensity * falloff));
    }

    @SubscribeEvent public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        shakeAge += 1.0f;
        if (shakeTrauma > 0.0f) shakeTrauma = Math.max(0.0f, shakeTrauma - 0.12f);
    }

    @SubscribeEvent public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeTrauma <= 0.01f) return;
        float t = shakeAge + (float) event.getPartialTick();
        float amt = shakeTrauma * (shakeTrauma * 0.36f + 0.48f);
        event.setPitch(event.getPitch() + Mth.sin(t * 2.9f) * 0.95f * amt);
        event.setYaw(event.getYaw() + Mth.cos(t * 3.3f) * 0.80f * amt);
        event.setRoll(event.getRoll() + Mth.sin(t * 4.1f + 0.5f) * 0.55f * amt);
    }

    // -----------------------------------------------------------------------
    // 1. GeckoLib Boss Renderer (with emissive death fade & live broom aura)
    // -----------------------------------------------------------------------
    static final class DeusExMachinaGeoRenderer extends GeoEntityRenderer<LibraryDeusExMachinaEntity> {
        DeusExMachinaGeoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new GeoModel<>() {
                private final ResourceLocation geo = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "geo/library_deus_ex_machina.geo.json");
                private final ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/library_deus_ex_machina.png");
                private final ResourceLocation anim = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "animations/library_deus_ex_machina.animation.json");
                @Override public ResourceLocation getModelResource(LibraryDeusExMachinaEntity e) { return geo; }
                @Override public ResourceLocation getTextureResource(LibraryDeusExMachinaEntity e) { return tex; }
                @Override public ResourceLocation getAnimationResource(LibraryDeusExMachinaEntity e) { return anim; }

                @Override public void setCustomAnimations(LibraryDeusExMachinaEntity entity, long id,
                                                          AnimationState<LibraryDeusExMachinaEntity> state) {
                    super.setCustomAnimations(entity, id, state);
                    var look = state.getData(DataTickets.ENTITY_MODEL_DATA);
                    var head = getAnimationProcessor().getBone("head");
                    if (look == null || head == null || entity.isDeadOrDying()) return;
                    head.setRotY(head.getRotY() + Mth.clamp(look.netHeadYaw(), -28.0f, 28.0f) * Mth.DEG_TO_RAD);
                    head.setRotX(head.getRotX() + Mth.clamp(look.headPitch(), -16.0f, 18.0f) * Mth.DEG_TO_RAD);
                }
            });
            this.shadowRadius = 0.85f;
            addRenderLayer(new GeoRenderLayer<>(this) {
                @Override public void render(PoseStack pose, LibraryDeusExMachinaEntity entity, BakedGeoModel model, RenderType base,
                                             MultiBufferSource buffers, VertexConsumer vertices, float partial, int light, int overlay) {
                    if (entity.isInvisible()) return;
                    float alpha = entity.isEnraged() ? 1.0f : 0.90f;
                    if (entity.isDeadOrDying()) {
                        float fade = 1.0f - (entity.deathTicksSynced() + partial) / 48.0f;
                        alpha = Math.max(0.0f, Math.min(1.0f, fade));
                        if (alpha <= 0.01f) return;
                    } else if (entity.deusAction() != LibraryDeusExMachinaEntity.ACT_NONE) {
                        alpha = 1.0f;
                    }
                    // Depth-tested emissive layer so cyan core & gold filigree never glow through walls.
                    var glowType = RenderType.entityTranslucentEmissive(GLOW_TEX);
                    getRenderer().reRender(model, pose, buffers, entity, glowType, buffers.getBuffer(glowType), partial,
                            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, alpha);
                }
            });
        }

        @Override protected float getDeathMaxRotation(LibraryDeusExMachinaEntity animatable) {
            return 0.0f;
        }

        @Override public RenderType getRenderType(LibraryDeusExMachinaEntity animatable, ResourceLocation texture,
                                                  MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityCutoutNoCull(texture);
        }

        @Override public void render(LibraryDeusExMachinaEntity entity, float yaw, float partial,
                                     PoseStack pose, MultiBufferSource buffers, int packedLight) {
            super.render(entity, yaw, partial, pose, buffers, packedLight);
            if (!entity.isInvisible() && !entity.isDeadOrDying()) {
                renderBroomAndHaloAura(entity, partial, pose, entityRenderDispatcher.cameraOrientation());
            }
        }
    }

    private static void renderBroomAndHaloAura(LibraryDeusExMachinaEntity e, float partial,
                                               PoseStack stack, Quaternionf camRot) {
        float t = e.tickCount + partial;
        boolean enraged = e.isEnraged();
        boolean sweeping = e.deusAction() == LibraryDeusExMachinaEntity.ACT_BROOM_SWEEP;
        double bodyYawRad = Math.toRadians(Mth.lerp(partial, e.yBodyRotO, e.yBodyRot));
        Vec3 fwd = new Vec3(-Math.sin(bodyYawRad), 0, Math.cos(bodyYawRad));
        Vec3 back = fwd.scale(-1.0);

        stack.pushPose();
        beginAdditive();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f mat = stack.last().pose();

        // 1) Twin cyan/gold plasma thruster ribbons streaming behind the mechanical broom tail
        Vec3 tail = back.scale(1.85).add(0, 0.72, 0);
        double trailLen = sweeping ? 4.4 : (enraged ? 2.6 : 1.8);
        for (int r = 0; r < 3; r++) {
            int[] col = (r == 1) ? GOLD_LIGHT : (r == 2 ? SILVER_ICE : CYAN_CORE);
            float phase = r * 2.1f;
            Vec3 prev = tail;
            for (int s = 1; s <= 5; s++) {
                float f = s / 5f;
                float sway = Mth.sin(t * 0.34f - f * 4.2f + phase) * (0.20f + 0.18f * f);
                float lift = Mth.cos(t * 0.28f - f * 3.8f + phase) * 0.12f * f;
                Vec3 side = new Vec3(-back.z, 0, back.x);
                Vec3 curr = tail.add(back.scale(trailLen * f)).add(side.scale(sway)).add(0, lift, 0);
                int al0 = (int) ((sweeping ? 225 : 145) * (1f - (s - 1) / 5f));
                int al1 = (int) ((sweeping ? 210 : 125) * (1f - f));
                emitRibbon(buf, mat, prev, curr, (sweeping ? 0.18f : 0.12f) * (1f - f * 0.65f),
                        col, al0, WHITE_CORE, al1);
                prev = curr;
            }
        }
        emitStar(buf, stack, camRot, (float) tail.x, (float) tail.y, (float) tail.z,
                sweeping ? 1.05f : 0.68f, enraged ? GOLD_LIGHT : CYAN_CORE, sweeping ? 240 : 195);

        // 2) Subtle ground hover clockwork ring strictly below boots (never pierces body)
        emitRing(buf, mat, -0.22f, 1.48f, 1.54f, 32, GOLD_DEEP, enraged ? 90 : 48, CYAN_CORE, enraged ? 115 : 62);

        tess.end();
        endAdditive();
        stack.popPose();
    }

    // -----------------------------------------------------------------------
    // 2. Transient 3D VFX Renderer (all 5 attack/phase effects)
    // -----------------------------------------------------------------------
    static final class DeusVfxRenderer extends EntityRenderer<LibraryDeusVfxEntity> {
        DeusVfxRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(LibraryDeusVfxEntity e) { return WHITE_TEX; }

        @Override public boolean shouldRender(LibraryDeusVfxEntity e, Frustum cam, double cx, double cy, double cz) {
            return e.distanceToSqr(cx, cy, cz) < 160.0 * 160.0;
        }

        @Override public void render(LibraryDeusVfxEntity e, float yaw, float partial,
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
            Matrix4f mat = stack.last().pose();

            switch (type) {
                case LibraryDeusVfxEntity.TYPE_ORBITAL_BEAM -> renderOrbitalBeam(buf, stack, mat, e, t, dur, windup, camRot);
                case LibraryDeusVfxEntity.TYPE_JUDGMENT_PILLAR -> renderJudgmentPillar(buf, stack, mat, e, t, dur, windup, camRot);
                case LibraryDeusVfxEntity.TYPE_STAR_MINE -> renderStarMine(buf, stack, mat, e, t, dur, windup, camRot);
                case LibraryDeusVfxEntity.TYPE_SUMMON_BEAM -> renderSummonBeam(buf, stack, mat, e, t, dur, camRot);
                case LibraryDeusVfxEntity.TYPE_PHASE_BURST -> renderPhaseBurst(buf, stack, mat, e, t, dur, windup, camRot);
            }

            tess.end();
            endAdditive();
            stack.popPose();
        }
    }

    // --- 1) Orbital Beam: prism laser telegraph -> gilded cyan-white lance + travelling clockwork collars ---
    private static void renderOrbitalBeam(BufferBuilder buf, PoseStack stack, Matrix4f mat, LibraryDeusVfxEntity e,
                                          float t, float dur, float windup, Quaternionf camRot) {
        Vec3 end = e.endPos().subtract(e.position());
        double len = Math.max(0.5, end.length());
        Vec3 dir = end.scale(1.0 / len);
        Vec3 side = dir.cross(Math.abs(dir.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = dir.cross(side).normalize();

        if (t < windup) {
            float p = Mth.clamp(t / windup, 0f, 1f);
            emitQuadBeam(buf, mat, Vec3.ZERO, end, side, up, 0.06f + 0.08f * p, CYAN_CORE, (int) (110 + 115 * p));
            emitQuadBeam(buf, mat, Vec3.ZERO, end, side, up, 0.03f, GOLD_LIGHT, (int) (175 * p));
            emitStar(buf, stack, camRot, 0f, 0f, 0f, 1.1f + 1.1f * p, CYAN_CORE, (int) (220 * p));
            return;
        }

        float fireDur = Math.max(1f, dur - windup);
        float u = Mth.clamp((t - windup) / fireDur, 0f, 1f);
        float fade = u < 0.12f ? u / 0.12f : (1f - (u - 0.12f) / 0.88f);
        fade = Mth.clamp(fade, 0f, 1f);

        emitQuadBeam(buf, mat, Vec3.ZERO, end, side, up, 0.72f * fade, GOLD_DEEP, (int) (130 * fade));
        emitQuadBeam(buf, mat, Vec3.ZERO, end, side, up, 0.42f * fade, CYAN_CORE, (int) (215 * fade));
        emitQuadBeam(buf, mat, Vec3.ZERO, end, side, up, 0.18f * fade, WHITE_CORE, (int) (252 * fade));

        int rings = (int) Math.min(10, len / 2.8);
        for (int i = 0; i < rings; i++) {
            double dist = ((i * 2.8) + (t * 0.75)) % len;
            Vec3 c = dir.scale(dist);
            float hr = 0.92f * (0.7f + 0.3f * fade);
            emitCollar(buf, mat, c, side, up, hr, 0.12f, i % 2 == 0 ? GOLD_LIGHT : CYAN_CORE, (int) (235 * fade));
        }
        emitStar(buf, stack, camRot, 0f, 0f, 0f, 2.2f * fade, WHITE_CORE, (int) (245 * fade));
        emitStar(buf, stack, camRot, (float) end.x, (float) end.y, (float) end.z, 2.4f * fade, GOLD_LIGHT, (int) (240 * fade));
    }

    // --- 2) Clockwork Judgment Pillar: magic ring telegraph -> 20b hexagonal gilded light column ---
    private static void renderJudgmentPillar(BufferBuilder buf, PoseStack stack, Matrix4f mat, LibraryDeusVfxEntity e,
                                             float t, float dur, float windup, Quaternionf camRot) {
        float r = e.radius();
        float h = 20.0f;

        if (t < windup) {
            float p = Mth.clamp(t / windup, 0f, 1f);
            int al = (int) (200 * (0.35f + 0.65f * p));
            emitRing(buf, mat, 0.18f, r - 0.14f, r + 0.04f, 32, GOLD_LIGHT, al, GOLD_DEEP, al);
            emitRing(buf, mat, 0.22f, r * (0.95f - 0.65f * p), r * (0.95f - 0.65f * p) + 0.08f, 24, CYAN_CORE, al, SILVER_ICE, al / 2);
            // 6 slender converging vertical thread guides
            for (int i = 0; i < 6; i++) {
                float a = i * Mth.TWO_PI / 6f + t * 0.08f;
                Vec3 p0 = new Vec3(Mth.cos(a) * r, 0.1, Mth.sin(a) * r);
                Vec3 p1 = new Vec3(Mth.cos(a) * r, h * (0.4f + 0.6f * p), Mth.sin(a) * r);
                emitRibbon(buf, mat, p0, p1, 0.045f, CYAN_CORE, (int) (130 * p), GOLD_LIGHT, (int) (80 * p));
            }
            return;
        }

        float activeDur = Math.max(1f, dur - windup);
        float u = Mth.clamp((t - windup) / activeDur, 0f, 1f);
        float env = u < 0.15f ? u / 0.15f : (1f - (u - 0.15f) / 0.85f);
        float fade = Mth.clamp(env, 0f, 1f);
        float rad = r * (0.85f + 0.15f * Mth.sin(u * Mth.PI));

        // Inner hexagonal white-cyan shaft + outer gilded cylinder
        emitCylinder(buf, mat, rad * 0.42f, -0.2f, h, 6, WHITE_CORE, (int) (245 * fade), CYAN_CORE, (int) (125 * fade));
        emitCylinder(buf, mat, rad * 0.82f, -0.2f, h, 12, CYAN_DEEP, (int) (165 * fade), GOLD_DEEP, (int) (55 * fade));
        emitRing(buf, mat, 0.25f, rad * 0.72f, rad * 1.38f, 24, GOLD_LIGHT, (int) (240 * fade), CYAN_CORE, (int) (135 * fade));
        emitRing(buf, mat, h * (0.12f + 0.72f * u), rad * 0.88f, rad * 1.32f, 24, GOLD_LIGHT, (int) (215 * fade), WHITE_CORE, (int) (95 * fade));
        for (int i = 0; i < 10; i++) {
            float a = i * 2.3f + t * 0.18f;
            float rr = rad * (0.45f + 0.65f * ((i * 5) % 9) / 9f);
            float yy = (t * 0.75f + i * 2.0f) % h;
            emitStar(buf, stack, camRot, Mth.cos(a) * rr, yy, Mth.sin(a) * rr, 0.65f,
                    i % 2 == 0 ? GOLD_LIGHT : CYAN_CORE, (int) (235 * fade));
        }
    }

    // --- 3) Star Mine: spinning gilded-cyan crystal -> crisp geometric detonation ---
    private static void renderStarMine(BufferBuilder buf, PoseStack stack, Matrix4f mat, LibraryDeusVfxEntity e,
                                       float t, float dur, float windup, Quaternionf camRot) {
        float r = e.radius();
        if (t < windup) {
            float p = Mth.clamp(t / windup, 0f, 1f);
            float pulse = 0.85f + 0.30f * Mth.sin(t * (0.45f + p * 0.55f));
            emitSphere(buf, mat, 0.36f * pulse, 8, 6, WHITE_CORE, 245);
            emitSphere(buf, mat, 0.62f * pulse, 10, 6, CYAN_CORE, 185);
            emitTiltedRing(buf, mat, 0.72f * pulse, 0.92f * pulse, t * 0.22f, 0.6f, GOLD_LIGHT, 230);
            emitTiltedRing(buf, mat, r * 0.90f, r, -t * 0.08f, 0.0f, p > 0.7f ? GOLD_LIGHT : CYAN_DEEP, (int) (130 + 95 * p));
            emitStar(buf, stack, camRot, 0f, 0f, 0f, 1.45f * pulse, GOLD_LIGHT, 240);
            return;
        }
        float u = Mth.clamp((t - windup) / Math.max(1f, dur - windup), 0f, 1f);
        float ease = 1f - (1f - u) * (1f - u);
        float fade = 1f - u * u;
        float br = Mth.lerp(ease, 0.6f, r * 1.15f);
        emitSphere(buf, mat, br * 0.42f, 10, 6, WHITE_CORE, (int) (245 * fade));
        emitSphere(buf, mat, br * 0.86f, 10, 6, CYAN_CORE, (int) (175 * fade));
        emitTiltedRing(buf, mat, br * 0.82f, br * 1.08f, t * 0.16f, 0.42f, GOLD_LIGHT, (int) (230 * fade));
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8f + t * 0.06f;
            float rr = br * 0.9f;
            emitStar(buf, stack, camRot, Mth.cos(a) * rr, Mth.sin(i * 1.7f) * rr * 0.45f, Mth.sin(a) * rr,
                    0.75f, i % 2 == 0 ? GOLD_LIGHT : SILVER_ICE, (int) (240 * fade));
        }
    }

    // --- 4) Summon Beam: descending golden-cyan shaft illuminating newly summoned minion ---
    private static void renderSummonBeam(BufferBuilder buf, PoseStack stack, Matrix4f mat, LibraryDeusVfxEntity e,
                                         float t, float dur, Quaternionf camRot) {
        float u = Mth.clamp(t / dur, 0f, 1f);
        float fade = 1f - u * u;
        float r = e.radius() * (1f - 0.35f * u);
        float h = 14.0f;
        emitCylinder(buf, mat, r * 0.45f, 0f, h, 8, CYAN_CORE, (int) (210 * fade), WHITE_CORE, (int) (45 * fade));
        emitCylinder(buf, mat, r * 0.85f, 0f, h, 10, GOLD_LIGHT, (int) (135 * fade), GOLD_DEEP, (int) (20 * fade));
        emitRing(buf, mat, 0.18f, r * 0.7f, r * 1.45f, 20, GOLD_LIGHT, (int) (235 * fade), CYAN_CORE, (int) (120 * fade));
        for (int i = 0; i < 6; i++) {
            float a = i * Mth.TWO_PI / 6f + t * 0.22f;
            emitStar(buf, stack, camRot, Mth.cos(a) * r, (1f - u) * h * 0.75f, Mth.sin(a) * r,
                    0.65f, GOLD_LIGHT, (int) (235 * fade));
        }
    }

    // --- 5) Phase 2 Overdrive Burst: expanding clockwork dome + tilted gilded rings + star motes ---
    private static void renderPhaseBurst(BufferBuilder buf, PoseStack stack, Matrix4f mat, LibraryDeusVfxEntity e,
                                         float t, float dur, float windup, Quaternionf camRot) {
        float maxR = e.radius();
        if (t < windup) {
            float p = Mth.clamp(t / windup, 0f, 1f);
            float cr = 0.8f + 2.2f * p;
            emitSphere(buf, mat, cr * 0.5f, 10, 6, WHITE_CORE, (int) (230 * p));
            emitSphere(buf, mat, cr, 12, 8, CYAN_CORE, (int) (185 * p));
            emitTiltedRing(buf, mat, cr * 1.4f, cr * 1.7f, t * 0.18f, 0.4f, GOLD_LIGHT, (int) (225 * p));
            return;
        }
        float u = Mth.clamp((t - windup) / Math.max(1f, dur - windup), 0f, 1f);
        float ease = 1f - (1f - u) * (1f - u);
        float fade = 1f - u * u;
        float domeR = Mth.lerp(ease, 1.4f, maxR * 1.15f);

        emitSphere(buf, mat, domeR * 0.32f, 12, 8, WHITE_CORE, (int) (245 * fade));
        emitSphere(buf, mat, domeR * 0.68f, 14, 10, CYAN_CORE, (int) (165 * fade));
        emitSphere(buf, mat, domeR, 14, 10, GOLD_DEEP, (int) (110 * fade));
        emitTiltedRing(buf, mat, domeR * 0.82f, domeR * 1.04f, t * 0.08f, 0.38f, GOLD_LIGHT, (int) (235 * fade));
        emitTiltedRing(buf, mat, domeR * 0.66f, domeR * 0.84f, -t * 0.10f, -0.46f, CYAN_CORE, (int) (220 * fade));
        emitRing(buf, mat, 0.15f, domeR * 0.78f, domeR * 1.18f, 32, GOLD_LIGHT, (int) (220 * fade), CYAN_CORE, (int) (120 * fade));

        for (int i = 0; i < 24; i++) {
            double phi = Math.acos(1.0 - 2.0 * ((i + 0.5) / 24.0));
            double theta = Math.PI * (1.0 + Math.sqrt(5.0)) * i + t * 0.02;
            double dist = maxR * (0.28 + 0.90 * ease);
            int[] col = i % 3 == 0 ? GOLD_LIGHT : (i % 3 == 1 ? CYAN_CORE : WHITE_CORE);
            emitStar(buf, stack, camRot,
                    (float) (Math.sin(phi) * Math.cos(theta) * dist),
                    (float) (Math.cos(phi) * dist * 0.8),
                    (float) (Math.sin(phi) * Math.sin(theta) * dist),
                    0.75f + 0.30f * (i % 3), col, (int) (245 * fade));
        }
    }

    // -----------------------------------------------------------------------
    // Additive Geometry Helpers (strictly depth-tested)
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

    private static void emitQuadBeam(BufferBuilder buf, Matrix4f mat, Vec3 a, Vec3 b,
                                     Vec3 side, Vec3 up, float hw, int[] col, int al) {
        if (al <= 2) return;
        Vec3[] dirs = {side.scale(hw), up.scale(hw)};
        for (Vec3 off : dirs) {
            Vec3 a1 = a.add(off), a2 = a.subtract(off);
            Vec3 b1 = b.add(off), b2 = b.subtract(off);
            buf.vertex(mat, (float) a1.x, (float) a1.y, (float) a1.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) a2.x, (float) a2.y, (float) a2.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) b2.x, (float) b2.y, (float) b2.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) b1.x, (float) b1.y, (float) b1.z).color(col[0], col[1], col[2], al).endVertex();
        }
    }

    private static void emitCollar(BufferBuilder buf, Matrix4f mat, Vec3 c,
                                   Vec3 side, Vec3 up, float r, float th, int[] col, int al) {
        Vec3[] corners = {
                c.add(side.scale(r)).add(up.scale(r)),
                c.subtract(side.scale(r)).add(up.scale(r)),
                c.subtract(side.scale(r)).subtract(up.scale(r)),
                c.add(side.scale(r)).subtract(up.scale(r))
        };
        for (int i = 0; i < 4; i++) {
            Vec3 p0 = corners[i];
            Vec3 p1 = corners[(i + 1) & 3];
            Vec3 in0 = c.lerp(p0, (r - th) / r);
            Vec3 in1 = c.lerp(p1, (r - th) / r);
            buf.vertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) in1.x, (float) in1.y, (float) in1.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) in0.x, (float) in0.y, (float) in0.z).color(col[0], col[1], col[2], al).endVertex();
        }
    }

    private static void emitRibbon(BufferBuilder buf, Matrix4f mat, Vec3 a, Vec3 b, float hw,
                                   int[] c0, int a0, int[] c1, int a1) {
        Vec3 d = b.subtract(a);
        Vec3 side = new Vec3(-d.z, 0, d.x);
        if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
        else side = side.normalize();
        Vec3 s = side.scale(hw);
        buf.vertex(mat, (float) (a.x - s.x), (float) (a.y - s.y), (float) (a.z - s.z)).color(c0[0], c0[1], c0[2], a0).endVertex();
        buf.vertex(mat, (float) (a.x + s.x), (float) (a.y + s.y), (float) (a.z + s.z)).color(c0[0], c0[1], c0[2], a0).endVertex();
        buf.vertex(mat, (float) (b.x + s.x), (float) (b.y + s.y), (float) (b.z + s.z)).color(c1[0], c1[1], c1[2], a1).endVertex();
        buf.vertex(mat, (float) (b.x - s.x), (float) (b.y - s.y), (float) (b.z - s.z)).color(c1[0], c1[1], c1[2], a1).endVertex();
    }

    private static void emitRing(BufferBuilder buf, Matrix4f mat, float y, float rIn, float rOut, int segs,
                                 int[] cIn, int aIn, int[] cOut, int aOut) {
        for (int i = 0; i < segs; i++) {
            float a0 = i * Mth.TWO_PI / segs;
            float a1 = (i + 1) * Mth.TWO_PI / segs;
            float x0 = Mth.cos(a0), z0 = Mth.sin(a0);
            float x1 = Mth.cos(a1), z1 = Mth.sin(a1);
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

    private static void emitCylinder(BufferBuilder buf, Matrix4f mat, float r, float yBot, float yTop,
                                     int segs, int[] cBot, int aBot, int[] cTop, int aTop) {
        for (int i = 0; i < segs; i++) {
            float a0 = i * Mth.TWO_PI / segs;
            float a1 = (i + 1) * Mth.TWO_PI / segs;
            buf.vertex(mat, Mth.cos(a0) * r, yBot, Mth.sin(a0) * r).color(cBot[0], cBot[1], cBot[2], aBot).endVertex();
            buf.vertex(mat, Mth.cos(a1) * r, yBot, Mth.sin(a1) * r).color(cBot[0], cBot[1], cBot[2], aBot).endVertex();
            buf.vertex(mat, Mth.cos(a1) * r, yTop, Mth.sin(a1) * r).color(cTop[0], cTop[1], cTop[2], aTop).endVertex();
            buf.vertex(mat, Mth.cos(a0) * r, yTop, Mth.sin(a0) * r).color(cTop[0], cTop[1], cTop[2], aTop).endVertex();
        }
    }

    private static void emitSphere(BufferBuilder buf, Matrix4f mat, float r, int slices, int stacks, int[] col, int alpha) {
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
        buf.vertex(bm, -len, 0, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, 0, -w, 0).color(WHITE_CORE[0], WHITE_CORE[1], WHITE_CORE[2], alpha).endVertex();
        buf.vertex(bm, len, 0, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, 0, w, 0).color(WHITE_CORE[0], WHITE_CORE[1], WHITE_CORE[2], alpha).endVertex();

        buf.vertex(bm, -w, 0, 0).color(WHITE_CORE[0], WHITE_CORE[1], WHITE_CORE[2], alpha).endVertex();
        buf.vertex(bm, 0, -len, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, w, 0, 0).color(WHITE_CORE[0], WHITE_CORE[1], WHITE_CORE[2], alpha).endVertex();
        buf.vertex(bm, 0, len, 0).color(col[0], col[1], col[2], 0).endVertex();
        stack.popPose();
    }

    private LibraryDeusExMachinaClient() {}
}
