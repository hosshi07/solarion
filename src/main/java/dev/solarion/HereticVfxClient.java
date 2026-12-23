package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Fullbright emissive 3D VFX & glowing projectile renderers (crimson magic & radiant silver). */
final class HereticVfxClient {
    private static final ResourceLocation VFX_TEX = HereticForest.id("textures/entity/vfx_glow.png");

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float x4, float y4, float z4,
                             int r, int g, int b, int a) {
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        vc.vertex(m, x1, y1, z1).color(r, g, b, a).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, x2, y2, z2).color(r, g, b, a).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, x3, y3, z3).color(r, g, b, a).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, x4, y4, z4).color(r, g, b, a).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
    }

    private static void ribbonRing(VertexConsumer vc, PoseStack.Pose pose, float innerR, float outerR,
                                   float y, int segments, int r, int g, int b, int a) {
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2 * i / segments);
            float a1 = (float) (Math.PI * 2 * (i + 1) / segments);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            quad(vc, pose,
                    c0 * innerR, y, s0 * innerR,
                    c1 * innerR, y, s1 * innerR,
                    c1 * outerR, y, s1 * outerR,
                    c0 * outerR, y, s0 * outerR,
                    r, g, b, a);
        }
    }

    private static void wallRing(VertexConsumer vc, PoseStack.Pose pose, float radius,
                                 float yBot, float yTop, int segments, int r, int g, int b, int aBot, int aTop) {
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2 * i / segments);
            float a1 = (float) (Math.PI * 2 * (i + 1) / segments);
            float x0 = Mth.cos(a0) * radius, z0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius, z1 = Mth.sin(a1) * radius;
            vc.vertex(m, x0, yBot, z0).color(r, g, b, aBot).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
            vc.vertex(m, x1, yBot, z1).color(r, g, b, aBot).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
            vc.vertex(m, x1, yTop, z1).color(r, g, b, aTop).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
            vc.vertex(m, x0, yTop, z0).color(r, g, b, aTop).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        }
    }

    private static void lineQuad(VertexConsumer vc, PoseStack.Pose pose, float x1, float z1, float x2, float z2,
                                 float width, float y, int r, int g, int b, int a) {
        float dx = x2 - x1, dz = z2 - z1;
        float len = Mth.sqrt(dx * dx + dz * dz);
        if (len < 1e-4f) return;
        float nx = -dz / len * width * 0.5f;
        float nz = dx / len * width * 0.5f;
        quad(vc, pose,
                x1 + nx, y, z1 + nz,
                x2 + nx, y, z2 + nz,
                x2 - nx, y, z2 - nz,
                x1 - nx, y, z1 - nz,
                r, g, b, a);
    }

    static final class ProjectileRenderer extends EntityRenderer<HereticProjectile> {
        ProjectileRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override public ResourceLocation getTextureLocation(HereticProjectile entity) {
            return VFX_TEX;
        }

        @Override public void render(HereticProjectile entity, float yaw, float partial, PoseStack stack,
                                       MultiBufferSource buffers, int packedLight) {
            stack.pushPose();
            var vel = entity.getDeltaMovement();
            float hLen = (float) vel.horizontalDistance();
            float rotY = (float) Math.toDegrees(Math.atan2(vel.x, vel.z));
            float rotX = (float) Math.toDegrees(Math.atan2(vel.y, hLen));
            stack.mulPose(Axis.YP.rotationDegrees(rotY));
            stack.mulPose(Axis.XP.rotationDegrees(-rotX));

            float age = entity.tickCount + partial;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));
            PoseStack.Pose pose = stack.last();

            if (entity.kind() == HereticProjectile.KIND_SILVER_BULLET) {
                // Radiant silver core + crossed celestial blades + spinning halo
                stack.mulPose(Axis.ZP.rotationDegrees(age * 24f));
                pose = stack.last();
                quad(vc, pose, -0.14f, 0f, -0.42f, 0.14f, 0f, -0.42f, 0.08f, 0f, 0.62f, -0.08f, 0f, 0.62f, 220, 245, 255, 255);
                quad(vc, pose, 0f, -0.14f, -0.42f, 0f, 0.14f, -0.42f, 0f, 0.08f, 0.62f, 0f, -0.08f, 0.62f, 200, 238, 255, 255);
                quad(vc, pose, -0.06f, 0f, -0.22f, 0.06f, 0f, -0.22f, 0.04f, 0f, 0.56f, -0.04f, 0f, 0.56f, 255, 255, 255, 255);
                stack.mulPose(Axis.XP.rotationDegrees(90f));
                ribbonRing(vc, stack.last(), 0.18f, 0.28f, 0.05f, 10, 175, 230, 255, 220);
            } else {
                // Sinister elongated glowing crimson magic lance + orbiting red sigil ring
                stack.mulPose(Axis.ZP.rotationDegrees(age * 18f));
                pose = stack.last();
                for (int i = 0; i < 3; i++) {
                    stack.pushPose();
                    stack.mulPose(Axis.ZP.rotationDegrees(i * 60f));
                    PoseStack.Pose p = stack.last();
                    quad(vc, p, -0.16f, 0f, -0.85f, 0.16f, 0f, -0.85f, 0.05f, 0f, 0.95f, -0.05f, 0f, 0.95f, 255, 28, 56, 235);
                    quad(vc, p, -0.06f, 0f, -0.55f, 0.06f, 0f, -0.55f, 0.02f, 0f, 0.88f, -0.02f, 0f, 0.88f, 255, 195, 205, 255);
                    stack.popPose();
                }
                stack.mulPose(Axis.XP.rotationDegrees(90f));
                ribbonRing(vc, stack.last(), 0.26f, 0.36f, -0.18f, 12, 255, 20, 50, 210);
            }
            stack.popPose();
            super.render(entity, yaw, partial, stack, buffers, packedLight);
        }
    }

    static final class VfxRenderer extends EntityRenderer<HereticVfxEntity> {
        VfxRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override public ResourceLocation getTextureLocation(HereticVfxEntity entity) {
            return VFX_TEX;
        }

        @Override public void render(HereticVfxEntity entity, float yaw, float partial, PoseStack stack,
                                       MultiBufferSource buffers, int packedLight) {
            float dur = Math.max(1f, entity.duration());
            float progress = Mth.clamp((entity.tickCount + partial) / dur, 0f, 1f);
            float radius = entity.radius();
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(VFX_TEX));

            stack.pushPose();
            switch (entity.vfxType()) {
                case HereticVfxEntity.TYPE_SLASH_ARC -> renderSlashArc(stack, vc, progress, radius, entity.angleYaw(), entity.angleRoll());
                case HereticVfxEntity.TYPE_BLOOD_SIGIL -> renderBloodSigil(stack, vc, progress, radius, entity.tickCount + partial);
                case HereticVfxEntity.TYPE_CRIMSON_NOVA -> renderCrimsonNova(stack, vc, progress, radius);
                default -> renderPillar(stack, vc, progress, radius, entity.tickCount + partial);
            }
            stack.popPose();
            super.render(entity, yaw, partial, stack, buffers, packedLight);
        }

        private void renderSlashArc(PoseStack stack, VertexConsumer vc, float progress, float radius, float yaw, float roll) {
            stack.mulPose(Axis.YP.rotationDegrees(-yaw));
            stack.mulPose(Axis.ZP.rotationDegrees(roll));
            PoseStack.Pose pose = stack.last();

            float alphaF = (1f - progress) * Math.min(1f, progress * 5f);
            int aOuter = (int) (235 * alphaF);
            int aCore = (int) (255 * alphaF);
            float r = radius * (0.78f + progress * 0.32f);

            int segs = 12;
            float sweepStart = -1.25f;
            float sweepEnd = 1.25f;
            for (int lane = -1; lane <= 1; lane++) {
                float yOff = lane * 0.24f;
                float rLane = r - Math.abs(lane) * 0.16f;
                float w = (lane == 0 ? 0.56f : 0.32f) * (1f - progress * 0.45f);
                for (int i = 0; i < segs; i++) {
                    float t0 = (float) i / segs;
                    float t1 = (float) (i + 1) / segs;
                    float ang0 = Mth.lerp(t0, sweepStart, sweepEnd);
                    float ang1 = Mth.lerp(t1, sweepStart, sweepEnd);
                    float taper0 = Mth.sin(t0 * Mth.PI);
                    float taper1 = Mth.sin(t1 * Mth.PI);
                    float in0 = rLane - w * taper0;
                    float in1 = rLane - w * taper1;
                    quad(vc, pose,
                            Mth.sin(ang0) * in0, yOff, Mth.cos(ang0) * in0,
                            Mth.sin(ang1) * in1, yOff, Mth.cos(ang1) * in1,
                            Mth.sin(ang1) * rLane, yOff, Mth.cos(ang1) * rLane,
                            Mth.sin(ang0) * rLane, yOff, Mth.cos(ang0) * rLane,
                            255, 22, 54, aOuter);
                    if (lane == 0) {
                        float coreIn0 = rLane - w * 0.38f * taper0;
                        float coreIn1 = rLane - w * 0.38f * taper1;
                        quad(vc, pose,
                                Mth.sin(ang0) * coreIn0, yOff + 0.02f, Mth.cos(ang0) * coreIn0,
                                Mth.sin(ang1) * coreIn1, yOff + 0.02f, Mth.cos(ang1) * coreIn1,
                                Mth.sin(ang1) * rLane, yOff + 0.02f, Mth.cos(ang1) * rLane,
                                Mth.sin(ang0) * rLane, yOff + 0.02f, Mth.cos(ang0) * rLane,
                                255, 210, 220, aCore);
                    }
                }
            }
        }

        private void renderBloodSigil(PoseStack stack, VertexConsumer vc, float progress, float radius, float age) {
            boolean burst = progress >= 0.63f;
            float fade = progress < 0.15f ? progress / 0.15f : (progress > 0.85f ? (1f - progress) / 0.15f : 1f);
            int alpha = (int) (230 * fade);

            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(age * 4.5f));
            PoseStack.Pose p = stack.last();
            ribbonRing(vc, p, radius * 0.86f, radius, 0.08f, 24, 255, 16, 44, alpha);
            ribbonRing(vc, p, radius * 0.56f, radius * 0.64f, 0.10f, 24, 255, 95, 120, alpha);

            // Inscribed hexagram star lines
            for (int tri = 0; tri < 2; tri++) {
                float base = tri * Mth.PI / 3f;
                for (int i = 0; i < 3; i++) {
                    float a0 = base + i * Mth.TWO_PI / 3f;
                    float a1 = base + (i + 1) * Mth.TWO_PI / 3f;
                    lineQuad(vc, p,
                            Mth.cos(a0) * radius * 0.88f, Mth.sin(a0) * radius * 0.88f,
                            Mth.cos(a1) * radius * 0.88f, Mth.sin(a1) * radius * 0.88f,
                            0.18f, 0.09f, 255, 36, 68, alpha);
                }
            }
            stack.popPose();

            // Erupting towering crimson light pillar on detonation!
            if (burst) {
                float bProg = (progress - 0.63f) / 0.37f;
                float pillarAlpha = (1f - bProg);
                float pr = radius * (0.68f + bProg * 0.35f);
                wallRing(vc, stack.last(), pr, 0f, 11.5f, 16, 255, 22, 54, (int) (220 * pillarAlpha), (int) (20 * pillarAlpha));
                wallRing(vc, stack.last(), pr * 0.42f, 0f, 12.5f, 12, 255, 200, 215, (int) (255 * pillarAlpha), (int) (40 * pillarAlpha));
            }
        }

        private void renderCrimsonNova(PoseStack stack, VertexConsumer vc, float progress, float radius) {
            float ease = 1f - (1f - progress) * (1f - progress);
            float r = Math.max(0.2f, radius * ease);
            float alphaF = (1f - progress);
            int aMain = (int) (235 * alphaF);
            int aCore = (int) (255 * alphaF);
            PoseStack.Pose p = stack.last();

            ribbonRing(vc, p, Math.max(0.05f, r - 0.72f), r, 0.06f, 24, 255, 18, 48, aMain);
            ribbonRing(vc, p, Math.max(0.05f, r - 0.25f), r, 0.10f, 24, 255, 195, 210, aCore);
            wallRing(vc, p, r * 0.96f, 0f, 1.35f * (1f - progress * 0.5f), 20, 255, 28, 60, (int) (180 * alphaF), 0);
        }

        private void renderPillar(PoseStack stack, VertexConsumer vc, float progress, float radius, float age) {
            float alphaF = progress < 0.2f ? progress / 0.2f : (1f - progress) / 0.8f;
            stack.mulPose(Axis.YP.rotationDegrees(age * 6f));
            PoseStack.Pose p = stack.last();
            ribbonRing(vc, p, radius * 0.7f, radius, 0.08f, 20, 255, 22, 52, (int) (230 * alphaF));
            wallRing(vc, p, radius * 0.65f, 0f, 14f, 16, 255, 18, 48, (int) (210 * alphaF), 0);
            wallRing(vc, p, radius * 0.28f, 0f, 15f, 10, 255, 210, 220, (int) (255 * alphaF), 0);
        }
    }

    static final class CrimsonGlyphParticle extends TextureSheetParticle {
        private final double phase;

        CrimsonGlyphParticle(ClientLevel level, double x, double y, double z,
                             double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, vx, vy, vz);
            lifetime = 18 + random.nextInt(16);
            quadSize = 0.12f + random.nextFloat() * 0.08f;
            phase = random.nextDouble() * Math.PI * 2;
            xd = vx;
            yd = vy;
            zd = vz;
            setColor(1.0f, 0.16f + random.nextFloat() * 0.16f, 0.28f + random.nextFloat() * 0.14f);
            setAlpha(0.95f);
            pickSprite(sprites);
        }

        @Override public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (++age >= lifetime) {
                remove();
                return;
            }
            move(xd + Math.sin(age * 0.35 + phase) * 0.008, yd, zd + Math.cos(age * 0.35 + phase) * 0.008);
            alpha = 0.95f * (1f - (float) age / lifetime);
            quadSize *= 0.97f;
        }

        @Override public int getLightColor(float partial) {
            return LightTexture.FULL_BRIGHT;
        }

        @Override public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    static final class SilverSparkParticle extends TextureSheetParticle {
        SilverSparkParticle(ClientLevel level, double x, double y, double z,
                            double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, vx, vy, vz);
            lifetime = 12 + random.nextInt(12);
            quadSize = 0.11f + random.nextFloat() * 0.07f;
            xd = vx;
            yd = vy;
            zd = vz;
            setColor(0.84f, 0.95f, 1.0f);
            setAlpha(1.0f);
            pickSprite(sprites);
        }

        @Override public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (++age >= lifetime) {
                remove();
                return;
            }
            move(xd, yd, zd);
            xd *= 0.88;
            yd *= 0.88;
            zd *= 0.88;
            alpha = 1.0f * (1f - (float) age / lifetime);
            quadSize *= 0.94f;
        }

        @Override public int getLightColor(float partial) {
            return LightTexture.FULL_BRIGHT;
        }

        @Override public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }
}
