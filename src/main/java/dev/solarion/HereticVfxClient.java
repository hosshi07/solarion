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
    private static final ResourceLocation SPELL_RIBBON=Meadow.id("textures/entity/spell_ribbon.png");
    private static final ResourceLocation SPELL_FLARE=Meadow.id("textures/entity/spell_flare.png");

    static void quad(VertexConsumer vc, PoseStack.Pose pose,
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

    static void playPixelVfx(HereticVfxEntity entity) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        int t = entity.vfxType();
        var forward = net.minecraft.world.phys.Vec3.directionFromRotation(0, entity.angleYaw()).normalize();
        if (t == HereticVfxEntity.TYPE_REAPER_SWEEP) {
            var from = entity.position().add(forward.scale(1.15));
            var to = from.add(forward.scale(0.34)).add(0, 0.94, 0);
            PixelFx.play(entity, "scythe_slash", from, to);
        } else if (t == HereticVfxEntity.TYPE_HELLFIRE_LINE) {
            var right = new net.minecraft.world.phys.Vec3(-forward.z, 0, forward.x);
            boolean isCaster = mc.player != null
                    && entity.distanceToSqr(mc.player) < 1.44
                    && mc.player.getMainHandItem().is(CastleMobs.DEMON_HEART_GREATSWORD.get());
            net.minecraft.world.entity.Entity fxOwner = isCaster ? mc.player : entity;
            var slashPos = entity.position().add(0, 1.35, 0).add(forward.scale(1.75));
            PixelFx.play(fxOwner, "hellfire_slam", slashPos, slashPos.add(right));
            double len = Math.max(3.0, entity.radius());
            for (double d = 2.4; d <= len - 0.3; d += 2.4) {
                var wp = entity.position().add(forward.scale(d)).add(0, 0.04, 0);
                PixelFx.play(entity, "hellfire_line_wave", wp, wp.add(0, 1, 0));
            }
        } else if (t == HereticVfxEntity.TYPE_HELLFIRE_RADIAL) {
            boolean isCaster = mc.player != null
                    && entity.distanceToSqr(mc.player) < 1.44
                    && mc.player.getMainHandItem().is(CastleMobs.DEMON_HEART_GREATSWORD.get());
            net.minecraft.world.entity.Entity fxOwner = isCaster ? mc.player : entity;
            PixelFx.play(fxOwner, "hellfire_plunge",
                    entity.position().add(0, 0.05, 0),
                    entity.position().add(0, 1.05, 0));
        } else if (t == HereticVfxEntity.TYPE_LAW_SLASH) {
            var from = entity.position().add(forward.scale(1.1));
            var to = from.add(forward.scale(0.32)).add(0, 0.94, 0);
            PixelFx.play(entity, "law_sword_slash", from, to);
        } else if (t == HereticVfxEntity.TYPE_LAW_HEAL) {
            var p = entity.position().add(0, 0.08, 0);
            PixelFx.play(entity, "law_heal_pulse", p, p.add(0, 1, 0));
        } else if (t == HereticVfxEntity.TYPE_LAW_PILLAR) {
            var p = entity.position().add(0, 0.06, 0);
            PixelFx.play(entity, "law_judgment_strike", p, p.add(0, 1, 0));
        }
    }

    static void playDarkKnightSlash(CastleProjectile proj) {
        var vel = proj.getDeltaMovement();
        var forward = vel.lengthSqr() > 1e-6 ? vel.normalize() : new net.minecraft.world.phys.Vec3(0, 0, 1);
        var from = proj.position();
        var to = from.add(forward.scale(0.32)).add(0, 0.94, 0);
        PixelFx.play(proj, "dark_knight_slash", from, to);
    }

    static void playDemonPillarImpact(HereticVfxEntity entity) {
        var pos = entity.position().add(0, 0.08, 0);
        PixelFx.play(entity, "kurenai_shockwave", pos, pos.add(0, 1.0, 0));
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
            } else if (entity.kind() == HereticProjectile.KIND_VAMPIRE_KNIFE) {
                // Sleek glowing crimson throwing dagger with silver edge & blazing red tail
                quad(vc, pose, -0.09f, 0f, -0.58f, 0.09f, 0f, -0.58f, 0.02f, 0f, 0.62f, -0.02f, 0f, 0.62f, 255, 24, 56, 245);
                quad(vc, pose, 0f, -0.09f, -0.58f, 0f, 0.09f, -0.58f, 0f, 0.02f, 0.62f, 0f, -0.02f, 0.62f, 255, 195, 208, 255);
                quad(vc, pose, -0.18f, 0f, -0.26f, 0.18f, 0f, -0.26f, 0.14f, 0f, -0.16f, -0.14f, 0f, -0.16f, 235, 210, 220, 240);
                quad(vc, pose, -0.05f, 0f, -0.95f, 0.05f, 0f, -0.95f, 0.02f, 0f, -0.22f, -0.02f, 0f, -0.22f, 255, 18, 48, 170);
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

    // A pressure wave peels into tapered sheets, then breaks up into falling drops.
    private static void bloodCrown(PoseStack stack,VertexConsumer v,float t,float radius) {
        float front=radius*(1-(1-t)*(1-t)*(1-t));
        float rise=4*t*(1-t);
        int alpha=(int)(245*(1-t*t));
        ribbonRing(v,stack.last(),front*.88f,front,.09f,64,222,3,31,alpha);
        ribbonRing(v,stack.last(),front*.94f,front*.97f,.10f,64,255,177,157,alpha);
        for (int i=0;i<19;i++) {
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(i*360f/19+t*13));
            float height=radius*(.24f+.42f*((i*13)%19)/19f)*rise;
            float x=front*(.35f+.42f*((i*7)%19)/19f);
            float w=radius*.09f*(1-t);
            for (int k=0;k<5;k++) {
                float a=k*.2f,b=a+.2f;
                float l=x*(.64f+.36f*a*a),r=x*(.64f+.36f*b*b);
                float y=.08f+height*a,h=.08f+height*b;
                float u=w*(1-a),z=w*(1-b);
                quad(v,stack.last(),l,y,-u,r,h,-z,r,h,z,l,y,u,211,4,39,alpha);
                quad(v,stack.last(),l-u,y,0,r-z,h,0,r+z,h,0,l+u,y,0,255,41,62,alpha);
            }
            float y=.1f+height*1.28f, dx=x*(1+.37f*t), d=.03f*radius*(1-t);
            quad(v,stack.last(),dx,y-d,0,dx,y,d,dx,y+3*d,0,dx,y,-d,255,99,120,alpha);
            stack.popPose();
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
            int t = entity.vfxType();
            if (t == HereticVfxEntity.TYPE_REAPER_SWEEP
                    || t == HereticVfxEntity.TYPE_HELLFIRE_LINE
                    || t == HereticVfxEntity.TYPE_HELLFIRE_RADIAL
                    || t == HereticVfxEntity.TYPE_LAW_SLASH
                    || t == HereticVfxEntity.TYPE_LAW_HEAL) {
                return;
            }
            float dur = Math.max(1f, entity.duration());
            float age=entity.tickCount+partial;
            if(entity.vfxType()==HereticVfxEntity.TYPE_LIGHT_IMPACT && age<2) return;
            float progress = Mth.clamp(entity.vfxType()==HereticVfxEntity.TYPE_LIGHT_IMPACT
                    ?(age-2)/(dur-2):age/dur, 0f, 1f);
            float radius = entity.radius();
            boolean useRibbon = entity.vfxType() >= HereticVfxEntity.TYPE_LIGHT_ARROW
                    && entity.vfxType() <= HereticVfxEntity.TYPE_BRIAR_CAST;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(
                    useRibbon ? SPELL_RIBBON : VFX_TEX));

            stack.pushPose();
            switch (entity.vfxType()) {
                case HereticVfxEntity.TYPE_KURENAI_SHOCKWAVE -> bloodCrown(stack,vc,progress,radius);
                case HereticVfxEntity.TYPE_SLASH_ARC -> renderSlashArc(stack, vc, progress, radius, entity.angleYaw(), entity.angleRoll());
                case HereticVfxEntity.TYPE_BLOOD_SIGIL -> renderBloodSigil(stack, vc, progress, radius, entity.tickCount + partial);
                case HereticVfxEntity.TYPE_CRIMSON_NOVA -> renderCrimsonNova(stack, vc, progress, radius);
                case HereticVfxEntity.TYPE_LIGHT_ARROW -> lightArrow(stack,vc,progress,radius,entity.angleYaw(),entity.angleRoll());
                case HereticVfxEntity.TYPE_LIGHT_IMPACT -> blossom(stack,vc,buffers,progress,radius,false);
                case HereticVfxEntity.TYPE_POLLEN_BLOOM -> blossom(stack,vc,buffers,progress,radius,true);
                case HereticVfxEntity.TYPE_FLOWER_SWEEP -> flowerSweep(stack,vc,progress,radius,entity.angleYaw(),entity.angleRoll());
                case HereticVfxEntity.TYPE_BRIAR -> briar(stack,vc,progress,radius,entity.angleRoll());
                case HereticVfxEntity.TYPE_BRIAR_CAST -> briarCast(stack,vc,progress,radius,entity.angleYaw(),entity.angleRoll());
                case HereticVfxEntity.TYPE_RED_CRYSTAL_PRISON -> renderRedCrystalPrison(stack, vc, progress, radius, entity.angleRoll(), entity.tickCount + partial);
                case HereticVfxEntity.TYPE_DEMON_PILLAR -> renderDemonPillar(stack, vc, progress, radius, entity.angleRoll(), entity.tickCount + partial);
                case HereticVfxEntity.TYPE_VIOLET_LIGHTNING -> renderVioletLightning(stack, vc, progress, radius, entity.angleYaw(), entity.angleRoll(), entity.getId(), entity.tickCount);
                case HereticVfxEntity.TYPE_CRIMSON_MIST -> renderCrimsonMist(stack, vc, progress, radius, entity.tickCount + partial);
                case HereticVfxEntity.TYPE_RED_DEVIL_EXPLOSION -> renderRedDevilExplosion(stack, vc, progress, radius, entity.angleRoll(), entity.tickCount + partial);
                case HereticVfxEntity.TYPE_BLOOD_SEA -> renderBloodSea(stack, vc, progress, radius, entity.tickCount + partial);
                case HereticVfxEntity.TYPE_APOCALYPSE_PILLAR -> renderApocalypsePillar(stack, vc, progress, radius, entity.angleYaw(), entity.angleRoll(), entity.tickCount + partial);
                case HereticVfxEntity.TYPE_SPEAR_FINAL_BURST -> renderSpearFinalBurst(stack, vc, progress, radius, entity.tickCount + partial);
                case HereticVfxEntity.TYPE_BLOOD_SIPHON -> renderBloodSiphon(stack, vc, progress, radius, entity.angleYaw(), entity.angleRoll(), entity.tickCount + partial);
                case HereticVfxEntity.TYPE_WING_SURGE -> renderWingSurge(stack, vc, progress, radius, entity.angleYaw());
                case HereticVfxEntity.TYPE_FAN_SWEEP -> renderFanSweep(stack, vc, progress, radius, entity.angleYaw(), entity.angleRoll());
                case HereticVfxEntity.TYPE_LAW_PILLAR -> renderLawPillar(stack, vc, progress, radius, entity.angleYaw(), entity.angleRoll(), entity.tickCount + partial);
                case HereticVfxEntity.TYPE_SPACE_RIFT -> renderSpaceRift(stack, vc, progress, radius, entity.tickCount + partial);
                default -> renderPillar(stack, vc, progress, radius, entity.tickCount + partial);
            }
            stack.popPose();
            super.render(entity, yaw, partial, stack, buffers, packedLight);
        }

        private void renderSpaceRift(PoseStack s, VertexConsumer vc, float progress, float radius, float age) {
            // Smooth open-hold-close dimensional crack suspended under the sky magic circle
            float env = progress < 0.22f ? progress / 0.22f
                    : (progress > 0.78f ? (1f - progress) / 0.22f : 1f);
            env = env * env * (3f - 2f * env);
            float pulse = 0.92f + 0.08f * Mth.sin(age * 0.42f);
            float r = radius * env * pulse;
            if (r < 0.08f) return;
            int a = (int) (245 * env);

            // Swirling concentric distortion rings lying horizontally around the tear
            s.pushPose();
            s.mulPose(Axis.YP.rotationDegrees(age * 4.2f));
            ribbonRing(vc, s.last(), r * 0.58f, r * 0.95f, 0.08f, 24, 178, 52, 255, (int) (a * 0.65f));
            ribbonRing(vc, s.last(), r * 0.30f, r * 0.62f, -0.06f, 20, 255, 28, 72, (int) (a * 0.80f));
            s.popPose();

            // Crossed jagged vertical/angled spatial tear planes (visible from all 360 angles)
            float halfH = r * 1.15f;
            float halfW = r * 0.46f;
            for (int plane = 0; plane < 3; plane++) {
                s.pushPose();
                s.mulPose(Axis.YP.rotationDegrees(plane * 60f + age * 1.2f));
                PoseStack.Pose p = s.last();
                // Abyssal void tear core
                quad(vc, p,
                        0f, -halfH, 0f,
                        halfW * 0.55f, -halfH * 0.12f, 0f,
                        0f, halfH, 0f,
                        -halfW * 0.55f, halfH * 0.12f, 0f,
                        18, 4, 30, Math.min(255, a + 10));
                // Glowing violet jagged outer crack rim
                float jag = 0.14f * r * Mth.sin(age * 0.55f + plane);
                quad(vc, p,
                        -halfW * 0.72f, 0.12f * r + jag, 0f,
                        -halfW * 0.18f, -halfH * 0.88f, 0f,
                        halfW * 0.18f, -halfH * 0.88f, 0f,
                        -halfW * 0.42f, 0.08f * r, 0f,
                        196, 72, 255, a);
                quad(vc, p,
                        halfW * 0.72f, -0.10f * r - jag, 0f,
                        halfW * 0.18f, halfH * 0.88f, 0f,
                        -halfW * 0.18f, halfH * 0.88f, 0f,
                        halfW * 0.42f, -0.08f * r, 0f,
                        196, 72, 255, a);
                // Bright crimson inner energy fissure
                quad(vc, p,
                        0f, -halfH * 0.92f, 0.02f,
                        halfW * 0.24f, 0f, 0.02f,
                        0f, halfH * 0.92f, 0.02f,
                        -halfW * 0.24f, 0f, 0.02f,
                        255, 28, 72, a);
                // Radiating fracture lightning shards
                for (int sh = 0; sh < 4; sh++) {
                    float dir = (sh % 2 == 0) ? 1f : -1f;
                    float yOff = (sh < 2 ? 0.35f : -0.35f) * r;
                    quad(vc, p,
                            dir * halfW * 0.4f, yOff, 0f,
                            dir * r * 1.15f, yOff + dir * 0.28f * r, 0f,
                            dir * r * 1.05f, yOff + dir * 0.42f * r, 0f,
                            dir * halfW * 0.3f, yOff + 0.14f * r, 0f,
                            255, 165, 224, (int) (a * 0.85f));
                }
                s.popPose();
            }
        }

        private void renderLawPillar(PoseStack s, VertexConsumer vc, float progress, float radius, float warnTicks, float height, float age) {
            int warn = Math.max(8, Math.round(warnTicks));
            if (age < warn) {
                float u = Mth.clamp(age / warn, 0f, 1f);
                ribbonRing(vc, s.last(), radius * 0.85f, radius, 0.08f, 24, 248, 214, 108, (int) (185 * (0.45f + 0.55f * u)));
                ribbonRing(vc, s.last(), radius * (0.2f + 0.65f * u) - 0.12f, radius * (0.2f + 0.65f * u), 0.12f, 24, 255, 250, 224, (int) (210 * u));
            } else {
                float b = Mth.clamp((age - warn) / 18f, 0f, 1f);
                float alpha = 1f - b;
                float r = radius * (0.65f + 0.35f * b);
                wallRing(vc, s.last(), r, 0f, height, 18, 248, 214, 108, (int) (215 * alpha), (int) (25 * alpha));
                wallRing(vc, s.last(), r * 0.42f, 0f, height, 14, 255, 253, 236, (int) (250 * alpha), (int) (45 * alpha));
                ribbonRing(vc, s.last(), r * 0.55f, r * 1.35f, 0.10f, 24, 182, 238, 255, (int) (200 * alpha));
            }
        }

        private void renderWingSurge(PoseStack s, VertexConsumer vc, float t, float radius, float yaw) {
            float ease = 1f - (1f - t) * (1f - t);
            float r = Math.max(1.2f, radius) * (0.28f + ease * 0.92f);
            int alpha = (int) (235 * (1f - t));
            int coreA = (int) (210 * (1f - t));
            s.mulPose(Axis.YP.rotationDegrees(-yaw));
            var pose = s.last();
            // Expanding takeoff crimson-black shock ring
            int segs = 28;
            for (int i = 0; i < segs; i++) {
                float a0 = i * Mth.TWO_PI / segs;
                float a1 = (i + 1) * Mth.TWO_PI / segs;
                float rin = r * 0.78f;
                quad(vc, pose,
                        Mth.cos(a0) * rin, 0.14f, Mth.sin(a0) * rin,
                        Mth.cos(a1) * rin, 0.14f, Mth.sin(a1) * rin,
                        Mth.cos(a1) * r, 0.18f, Mth.sin(a1) * r,
                        Mth.cos(a0) * r, 0.18f, Mth.sin(a0) * r,
                        238, 36, 72, alpha);
            }
            // Twin swept crimson-gold wing gust ribbons rising from shoulders
            for (float side : new float[]{-1f, 1f}) {
                for (int i = 0; i < 10; i++) {
                    float u0 = i / 10f, u1 = (i + 1) / 10f;
                    float x0 = side * (0.4f + u0 * r * 0.85f);
                    float x1 = side * (0.4f + u1 * r * 0.85f);
                    float y0 = 0.8f + Mth.sin(u0 * Mth.PI) * 1.45f * (0.6f + 0.5f * ease);
                    float y1 = 0.8f + Mth.sin(u1 * Mth.PI) * 1.45f * (0.6f + 0.5f * ease);
                    float z0 = -u0 * r * 0.42f;
                    float z1 = -u1 * r * 0.42f;
                    float h = 0.28f * (1f - u0 * 0.45f);
                    quad(vc, pose,
                            x0, y0 - h, z0, x1, y1 - h, z1,
                            x1, y1 + h, z1, x0, y0 + h, z0,
                            255, 198, 112, coreA);
                }
            }
        }

        private void renderFanSweep(PoseStack s, VertexConsumer vc, float t, float radius, float yaw, float degrees) {
            float ease = 1f - (1f - t) * (1f - t);
            float rOuter = Math.max(1.8f, radius) * (0.55f + ease * 0.55f);
            float rInner = rOuter * 0.48f;
            float half = (float) Math.toRadians(Math.max(40f, degrees) * 0.5f);
            int alpha = (int) (240 * (1f - t));
            int goldA = (int) (220 * (1f - t));
            s.mulPose(Axis.YP.rotationDegrees(-yaw));
            var pose = s.last();
            int segs = 22;
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float a0 = Mth.lerp(u0, -half, half);
                float a1 = Mth.lerp(u1, -half, half);
                float s0 = Mth.sin(a0), c0 = Mth.cos(a0);
                float s1 = Mth.sin(a1), c1 = Mth.cos(a1);
                quad(vc, pose,
                        s0 * rInner, 0.95f, c0 * rInner,
                        s1 * rInner, 0.95f, c1 * rInner,
                        s1 * rOuter, 1.05f, c1 * rOuter,
                        s0 * rOuter, 1.05f, c0 * rOuter,
                        228, 22, 58, alpha);
                float rg = rOuter * 1.05f;
                quad(vc, pose,
                        s0 * rOuter, 1.05f, c0 * rOuter,
                        s1 * rOuter, 1.05f, c1 * rOuter,
                        s1 * rg, 1.08f, c1 * rg,
                        s0 * rg, 1.08f, c0 * rg,
                        255, 208, 118, goldA);
            }
        }

        private void briarCast(PoseStack s,VertexConsumer vc,float t,float length,float yaw,float pitch) {
            s.mulPose(Axis.YP.rotationDegrees(yaw));
            s.mulPose(Axis.XP.rotationDegrees(-pitch));
            float head=Math.min(1,t*5+.2f)*length;
            int alpha=(int)(220*(1-t));
            for(int lane=0;lane<2;lane++) {
                s.pushPose();
                s.mulPose(Axis.ZP.rotationDegrees(lane*90+t*55));
                for(int i=0;i<24;i++) {
                    float a=i/24f,b=(i+1)/24f;
                    float x=Mth.sin(a*Mth.TWO_PI*2)*.17f,y=Mth.sin(b*Mth.TWO_PI*2)*.17f;
                    float w=.055f*Mth.sin((a+.04f)*Mth.PI);
                    quad(vc,s.last(),x-w,0,head*a,y-w,0,head*b,y+w,0,head*b,x+w,0,head*a,
                            94,229,112,alpha);
                }
                s.popPose();
            }
        }

        private void lightArrow(PoseStack s,VertexConsumer vc,float t,float length,float yaw,float pitch) {
            s.mulPose(Axis.YP.rotationDegrees(yaw));
            s.mulPose(Axis.XP.rotationDegrees(-pitch));
            float head=length*Math.min(1,t*5+.24f);
            int alpha=(int)(255*(1-t));
            for (int i=0;i<3;i++) {
                s.pushPose();
                s.mulPose(Axis.ZP.rotationDegrees(i*60+t*100));
                var p=s.last();
                quad(vc,p,0,0,0,-.16f,0,head*.68f,0,0,head,.16f,0,head*.68f,85,208,255,alpha/2);
                quad(vc,p,-.035f,0,0,.035f,0,0,.065f,0,head,-.065f,0,head,255,247,190,alpha);
                float z=Math.max(0,head-.3f);
                for (int side:new int[]{-1,1}) {
                    quad(vc,p,0,0,z,side*.47f,0,z-.34f,side*.31f,0,z-.68f,0,0,z-.43f,180,244,255,alpha);
                    quad(vc,p,0,0,z,side*.24f,0,z-.44f,side*.28f,0,z-.75f,0,0,z-.43f,255,216,127,alpha);
                }
                s.popPose();
            }
        }

        private void blossom(PoseStack s,VertexConsumer vc,MultiBufferSource buffers,float t,float radius,boolean heal) {
            float r=radius*(.35f+.65f*Math.min(1,t*3));
            int alpha=(int)(240*(1-t));
            ribbonRing(vc,s.last(),r*.91f,r,.05f,36,255,223,120,alpha);
            ribbonRing(vc,s.last(),r*.64f,r*.69f,.06f,36,heal?150:190,255,heal?170:255,alpha);
            if(heal) ribbonRing(vc,s.last(),r*.94f,r,1.0f+t*.65f,36,182,255,183,alpha/2);
            for (int i=0;i<12;i++) {
                s.pushPose();
                s.mulPose(Axis.YP.rotationDegrees(i*30+t*65));
                float h=heal?.95f+t*1.45f+(i%3)*.15f:t*.55f-.2f;
                var p=s.last();
                petal(vc,p,r*.77f,h,r*.35f,r*.10f,heal?229:246,heal?148:190,alpha);
                s.popPose();
            }
            var flare=buffers.getBuffer(RenderType.entityTranslucentEmissive(SPELL_FLARE));
            for(int i=0;i<(heal?12:6);i++) {
                s.pushPose();
                s.mulPose(Axis.YP.rotationDegrees(i*360f/(heal?12:6)+t*100));
                float h=heal?.8f+1.3f*t+(i%3)*.18f:(i%3-1)*r*.55f;
                float z=r*(heal?.8f+.15f*(i%2):.85f);
                float size=(heal?.18f:.23f)*(1-t*.45f);
                quad(flare,s.last(),-size,h-size,z,size,h-size,z,size,h+size,z,-size,h+size,z,
                        255,240,171,alpha);
                s.popPose();
            }
        }

        /** Curved petal ribbon, tapered at both ends rather than a single flat quad. */
        private void petal(VertexConsumer vc,PoseStack.Pose pose,float radius,float height,float length,float width,
                           int green,int blue,int alpha) {
            for(int i=0;i<8;i++) {
                float a=i/8f,b=(i+1)/8f;
                float w0=width*Mth.sin(a*Mth.PI),w1=width*Mth.sin(b*Mth.PI);
                float z0=radius+length*a,z1=radius+length*b;
                float y0=height+length*(a*a-.3f*a),y1=height+length*(b*b-.3f*b);
                quad(vc,pose,-w0,y0,z0,-w1,y1,z1,w1,y1,z1,w0,y0,z0,255,green,blue,alpha);
            }
        }

        private void flowerSweep(PoseStack s,VertexConsumer vc,float t,float reach,float yaw,float degrees) {
            s.mulPose(Axis.YP.rotationDegrees(-yaw));
            float r=reach*(.63f+t*.35f), angle=degrees*(float)Math.PI/180;
            int alpha=(int)(240*(1-t));
            var p=s.last();
            for(int i=0;i<32;i++) {
                float a=(i/32f-.5f)*angle,b=((i+1)/32f-.5f)*angle;
                float ra=r-.55f*Mth.sin(i* Mth.PI/32), rb=r-.55f*Mth.sin((i+1)*Mth.PI/32);
                quad(vc,p,Mth.sin(a)*ra,0,Mth.cos(a)*ra,Mth.sin(b)*rb,0,Mth.cos(b)*rb,
                        Mth.sin(b)*r,.12f,Mth.cos(b)*r,Mth.sin(a)*r,.12f,Mth.cos(a)*r,56,228,127,alpha);
                lineQuad(vc,p,Mth.sin(a)*r,Mth.cos(a)*r,Mth.sin(b)*r,Mth.cos(b)*r,.06f,.13f,255,247,169,alpha);
                if(i%4==0) {
                    s.pushPose();
                    s.mulPose(Axis.YP.rotation(a));
                    petal(vc,s.last(),ra-.12f,.2f+t*.22f,.28f,.105f,54,94,alpha);
                    s.popPose();
                }
            }
        }

        private void briar(PoseStack s,VertexConsumer vc,float t,float radius,float height) {
            float grow=Math.min(1,t*5),fade=Math.min(1,(1-t)*5);
            int alpha=(int)(235*fade);
            ribbonRing(vc,s.last(),radius*.8f,radius,.04f,32,220,182,75,alpha);
            for(int strand=0;strand<3;strand++) {
                float phase=strand*Mth.TWO_PI/3;
                for(int i=0;i<24*grow;i++) {
                    float f=i/24f,n=(i+1)/24f;
                    float a=phase+f*7,b=phase+n*7;
                    float r=radius*(1-.22f*f);
                    float x=Mth.cos(a)*r,z=Mth.sin(a)*r;
                    float u=Mth.cos(b)*r,v=Mth.sin(b)*r;
                    quad(vc,s.last(),x-.055f,height*f,z,u-.055f,height*n,v,u+.055f,height*n,v,x+.055f,height*f,z,49,165,88,alpha);
                    quad(vc,s.last(),x,height*f,z-.055f,u,height*n,v-.055f,u,height*n,v+.055f,x,height*f,z+.055f,137,237,103,alpha);
                    if(i%5==0) quad(vc,s.last(),x,height*f,z,x+.23f*Mth.cos(a),height*f+.09f,z+.23f*Mth.sin(a),
                            x,height*f+.18f,z,x-.04f,height*f+.06f,z,239,61,97,alpha);
                }
            }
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

        /** Multi-faceted translucent 3D crimson crystal cluster encasing a frozen target. */
        private void renderRedCrystalPrison(PoseStack stack, VertexConsumer vc, float progress, float radius, float height, float age) {
            float appear = Math.min(1f, progress * 10f);
            float vanish = progress > 0.90f ? (1f - progress) / 0.10f : 1f;
            float env = appear * vanish;
            if (env <= 0.01f) return;
            float grow = 0.25f + 0.75f * (1f - (1f - appear) * (1f - appear));
            float pulse = 0.85f + 0.15f * Mth.sin(age * 0.28f);

            // Base crimson glow ring on ground
            ribbonRing(vc, stack.last(), radius * 0.65f, radius * 1.48f, 0.05f, 18, 255, 28, 62, (int) (185 * env));
            ribbonRing(vc, stack.last(), radius * 1.15f, radius * 1.32f, 0.08f, 18, 255, 168, 186, (int) (210 * env));

            // Central tall translucent hexagonal crystal prism encasing the entity
            drawCrystalSpike(stack, vc, 0f, 0f, radius * 1.05f, height * 1.12f * grow, 0f, 0f, 0f, env, pulse, 138);

            // 5 angled jagged satellite crystal shards jutting outward from the base
            for (int i = 0; i < 5; i++) {
                float a = i * Mth.TWO_PI / 5f + 0.35f;
                float dist = radius * 0.68f;
                float tilt = 0.42f + (i % 2) * 0.14f;
                float sh = height * (0.48f + (i % 3) * 0.14f) * grow;
                drawCrystalSpike(stack, vc, Mth.cos(a) * dist, Mth.sin(a) * dist,
                        radius * 0.38f, sh, a, tilt, 0.1f, env, pulse, 168);
            }
        }

        private void drawCrystalSpike(PoseStack stack, VertexConsumer vc, float ox, float oz,
                                      float r, float h, float yawRad, float tiltRad, float yBase,
                                      float env, float pulse, int baseAlpha) {
            stack.pushPose();
            stack.translate(ox, yBase, oz);
            stack.mulPose(Axis.YP.rotation(-yawRad));
            stack.mulPose(Axis.ZP.rotation(tiltRad));
            PoseStack.Pose p = stack.last();
            int sides = 6;
            float yMid = h * 0.72f;
            float yTip = h;
            int aFace = (int) (baseAlpha * env);
            int aEdge = (int) (235 * env * pulse);
            for (int i = 0; i < sides; i++) {
                float a0 = i * Mth.TWO_PI / sides;
                float a1 = (i + 1) * Mth.TWO_PI / sides;
                float x0 = Mth.cos(a0) * r, z0 = Mth.sin(a0) * r;
                float x1 = Mth.cos(a1) * r, z1 = Mth.sin(a1) * r;
                float shade = (i % 2 == 0) ? 1.0f : 0.76f;
                int cr = (int) (232 * shade);
                int cg = (int) ((i % 2 == 0 ? 42 : 18) * pulse);
                int cb = (int) (78 * shade);
                // Side prism face (semi-transparent ruby)
                quad(vc, p, x0, 0f, z0, x1, 0f, z1, x1 * 0.90f, yMid, z1 * 0.90f, x0 * 0.90f, yMid, z0 * 0.90f,
                        cr, cg, cb, aFace);
                // Tapered pyramid cap facet reaching apex
                quad(vc, p, x0 * 0.90f, yMid, z0 * 0.90f, x1 * 0.90f, yMid, z1 * 0.90f, 0f, yTip, 0f, 0f, yTip, 0f,
                        Math.min(255, (int) (255 * shade)), Math.min(255, cg + 38), Math.min(255, cb + 36), (int) (aFace * 1.15f));
                // Glowing bright crimson edge ridge
                quad(vc, p, x0 - 0.025f, 0f, z0, x0 + 0.025f, 0f, z0,
                        x0 * 0.90f + 0.02f, yMid, z0 * 0.90f, x0 * 0.90f - 0.02f, yMid, z0 * 0.90f,
                        255, 165, 185, aEdge);
            }
            stack.popPose();
        }

        /** 4-layer descending crimson light pillar pouring down from the overhead magic circle stack. */
        private void renderDemonPillar(PoseStack stack, VertexConsumer vc, float progress, float radius, float height, float age) {
            float fade = progress < 0.12f ? 1.0f : Mth.clamp((1.0f - progress) / 0.88f, 0f, 1f);
            float alphaEnv = fade * fade;
            if (alphaEnv <= 0.01f) return;
            float plunge = Mth.clamp(progress / 0.14f, 0f, 1f);
            float headY = height * (1f - plunge);
            float topY = height + 2.5f;
            float rScale = 0.85f + 0.35f * (1f - fade);

            PoseStack.Pose p = stack.last();
            // 1) Outer deep crimson aura cylinder
            wallRing(vc, p, radius * 1.05f * rScale, headY, topY, 20, 196, 12, 36, (int) (115 * alphaEnv), (int) (60 * alphaEnv));
            // 2) Main vivid crimson plasma beam
            wallRing(vc, p, radius * 0.68f * rScale, headY, topY, 18, 255, 22, 54, (int) (230 * alphaEnv), (int) (165 * alphaEnv));
            // 3) 3 counter-spiraling luminous rose-crimson energy ribbons twisting downward
            for (int strand = 0; strand < 3; strand++) {
                float baseAng = strand * Mth.TWO_PI / 3f - age * 0.34f;
                int steps = 16;
                for (int i = 0; i < steps; i++) {
                    float t0 = i / (float) steps;
                    float t1 = (i + 1) / (float) steps;
                    float y0 = Mth.lerp(t0, headY, topY);
                    float y1 = Mth.lerp(t1, headY, topY);
                    float a0 = baseAng + t0 * 5.2f;
                    float a1 = baseAng + t1 * 5.2f;
                    float sr = radius * 0.84f * rScale;
                    float x0 = Mth.cos(a0) * sr, z0 = Mth.sin(a0) * sr;
                    float x1 = Mth.cos(a1) * sr, z1 = Mth.sin(a1) * sr;
                    float w = 0.28f;
                    int sa = (int) (210 * alphaEnv * Mth.sin(t0 * Mth.PI));
                    quad(vc, p, x0, y0 - w, z0, x1, y1 - w, z1, x1, y1 + w, z1, x0, y0 + w, z0,
                            255, 132, 156, sa);
                }
            }
            // 4) Dazzling near-white hot inner core
            wallRing(vc, p, radius * 0.26f * rScale, headY, topY, 14, 255, 232, 240, (int) (255 * alphaEnv), (int) (220 * alphaEnv));

            // Ground impact shockwave rings once the descending column strikes earth
            if (headY <= 0.1f) {
                float imp = Mth.clamp((progress - 0.14f) / 0.86f, 0f, 1f);
                float ir = radius * (0.7f + imp * 1.45f);
                int ia = (int) (240 * (1f - imp));
                ribbonRing(vc, p, Math.max(0.1f, ir - 0.65f), ir, 0.08f, 24, 255, 28, 62, ia);
                ribbonRing(vc, p, Math.max(0.1f, ir - 0.22f), ir, 0.14f, 24, 255, 224, 234, ia);
                wallRing(vc, p, ir * 0.94f, 0f, 1.85f * (1f - imp * 0.6f), 20, 255, 42, 76, (int) (185 * (1f - imp)), 0);
            }
        }

        /** Multi-segment jagged 3D violet lightning bolt + side forks with outer violet glow & white-hot core. */
        private void renderVioletLightning(PoseStack stack, VertexConsumer vc, float progress, float length,
                                           float yaw, float pitch, int id, int ageTicks) {
            float alphaEnv = Mth.clamp(1f - progress * progress, 0f, 1f);
            if (alphaEnv <= 0.02f) return;
            stack.mulPose(Axis.YP.rotationDegrees(yaw));
            stack.mulPose(Axis.XP.rotationDegrees(-pitch));
            int segs = Mth.clamp((int) Math.ceil(length * 1.4f), 6, 16);
            int seed = id * 31 + (ageTicks / 2) * 17;
            java.util.Random rng = new java.util.Random(seed);
            float[] xs = new float[segs + 1];
            float[] ys = new float[segs + 1];
            float[] zs = new float[segs + 1];
            for (int i = 0; i <= segs; i++) {
                float u = i / (float) segs;
                float amp = (i == 0 || i == segs) ? 0f : 0.48f * Mth.sin(u * Mth.PI);
                xs[i] = (rng.nextFloat() - 0.5f) * 2f * amp;
                ys[i] = (rng.nextFloat() - 0.5f) * 2f * amp;
                zs[i] = length * u;
            }
            PoseStack.Pose p = stack.last();
            int aOut = (int) (130 * alphaEnv);
            int aMid = (int) (225 * alphaEnv);
            int aCore = (int) (255 * alphaEnv);
            for (int i = 0; i < segs; i++) {
                drawBoltSegment(vc, p, xs[i], ys[i], zs[i], xs[i + 1], ys[i + 1], zs[i + 1], 0.24f, 152, 42, 255, aOut);
                drawBoltSegment(vc, p, xs[i], ys[i], zs[i], xs[i + 1], ys[i + 1], zs[i + 1], 0.12f, 218, 156, 255, aMid);
                drawBoltSegment(vc, p, xs[i], ys[i], zs[i], xs[i + 1], ys[i + 1], zs[i + 1], 0.05f, 255, 248, 255, aCore);
            }
            // 2 short crackling side fork branches
            for (int f = 0; f < 2; f++) {
                int idx = Math.max(1, Math.min(segs - 2, segs / 3 + f * (segs / 3)));
                float fx = xs[idx], fy = ys[idx], fz = zs[idx];
                float dx = (rng.nextFloat() - 0.5f) * 1.4f;
                float dy = (rng.nextFloat() - 0.5f) * 1.4f;
                float dz = 0.8f + rng.nextFloat() * 0.9f;
                drawBoltSegment(vc, p, fx, fy, fz, fx + dx * 0.5f, fy + dy * 0.5f, fz + dz * 0.5f, 0.11f, 178, 72, 255, aMid);
                drawBoltSegment(vc, p, fx + dx * 0.5f, fy + dy * 0.5f, fz + dz * 0.5f,
                        fx + dx + (rng.nextFloat() - 0.5f) * 0.5f, fy + dy + (rng.nextFloat() - 0.5f) * 0.5f, fz + dz,
                        0.06f, 240, 218, 255, aCore);
            }
        }

        private void drawBoltSegment(VertexConsumer vc, PoseStack.Pose p,
                                     float x0, float y0, float z0, float x1, float y1, float z1,
                                     float w, int r, int g, int b, int a) {
            quad(vc, p, x0 - w, y0, z0, x0 + w, y0, z0, x1 + w, y1, z1, x1 - w, y1, z1, r, g, b, a);
            quad(vc, p, x0, y0 - w, z0, x0, y0 + w, z0, x1, y1 + w, z1, x1, y1 - w, z1, r, g, b, a);
        }

        private void renderCrimsonMist(PoseStack stack, VertexConsumer vc, float progress, float radius, float age) {
            float env = progress < 0.14f ? progress / 0.14f : (progress > 0.80f ? (1f - progress) / 0.20f : 1f);
            PoseStack.Pose p = stack.last();
            int aOuter = (int) (135 * env);
            int aInner = (int) (165 * env);
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(age * 2.4f));
            ribbonRing(vc, p, 0.25f, radius, 0.10f, 32, 140, 12, 28, aOuter);
            ribbonRing(vc, p, radius * 0.72f, radius * 1.04f, 0.22f, 32, 220, 22, 48, aInner);
            wallRing(vc, p, radius * 0.96f, 0.0f, 1.85f + Mth.sin(age * 0.12f) * 0.25f, 24, 148, 12, 28, aOuter, 0);
            stack.popPose();
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(-age * 3.8f));
            wallRing(vc, p, radius * 0.56f, 0.05f, 2.35f + Mth.cos(age * 0.16f) * 0.25f, 20, 196, 18, 42, (int) (115 * env), 0);
            stack.popPose();
        }

        private void renderRedDevilExplosion(PoseStack stack, VertexConsumer vc, float progress,
                                             float blastRadius, float waveRadius, float age) {
            // 1) 3-shell smooth tessellated 3D crimson sphere explosion expanding to blastRadius
            float sCurve = 1f - (float) Math.pow(1f - Mth.clamp(progress * 1.55f, 0f, 1f), 3);
            float sphereAlpha = progress < 0.12f ? 1f : Math.max(0f, 1f - (progress - 0.12f) / 0.62f);
            if (sphereAlpha > 0.01f) {
                PoseStack.Pose p = stack.last();
                // Blinding pink-white inner flash core
                drawSphereShell(vc, p, blastRadius * 0.36f * sCurve, 14, 9,
                        255, 228, 232, (int) (245 * sphereAlpha * sphereAlpha));
                // Vibrant molten crimson energy sphere
                drawSphereShell(vc, p, blastRadius * 0.72f * sCurve, 20, 12,
                        255, 34, 62, (int) (215 * sphereAlpha));
                // Outer deep ruby-obsidian shock shell
                drawSphereShell(vc, p, blastRadius * 1.02f * sCurve, 22, 13,
                        152, 8, 26, (int) (170 * sphereAlpha));

                // 16 erupting 3D radial crimson lance streaks
                for (int i = 0; i < 16; i++) {
                    stack.pushPose();
                    stack.mulPose(Axis.YP.rotationDegrees(i * 22.5f + age * 4.5f));
                    stack.mulPose(Axis.XP.rotationDegrees(((i % 3) - 1) * 32f));
                    float len = blastRadius * (0.65f + 0.85f * sCurve);
                    float w = 0.22f * sphereAlpha;
                    PoseStack.Pose lp = stack.last();
                    quad(vc, lp, -w, 0f, blastRadius * 0.25f * sCurve, w, 0f, blastRadius * 0.25f * sCurve,
                            0f, 0f, len, 0f, 0f, len, 255, 92, 118, (int) (220 * sphereAlpha));
                    quad(vc, lp, 0f, -w, blastRadius * 0.25f * sCurve, 0f, w, blastRadius * 0.25f * sCurve,
                            0f, 0f, len, 0f, 0f, len, 255, 210, 222, (int) (200 * sphereAlpha));
                    stack.popPose();
                }
            }

            // 2) Visual-only wider circular horizontal shockwave radiating from the EXACT sphere center!
            float wCurve = 1f - (float) Math.pow(1f - Mth.clamp(progress, 0f, 1f), 2.6);
            float waveAlpha = progress < 0.08f ? progress / 0.08f : Math.max(0f, 1f - (progress - 0.08f) / 0.92f);
            if (waveAlpha > 0.01f) {
                float outerR = Math.max(blastRadius + 0.5f, waveRadius * (0.14f + 0.86f * wCurve));
                float thick = Math.max(0.55f, 1.85f * waveAlpha);
                PoseStack.Pose p = stack.last();
                // Bright razor-sharp crimson-white leading shock ring
                ribbonRing(vc, p, Math.max(0.1f, outerR - thick * 0.35f), outerR, 0.0f, 48,
                        255, 214, 222, (int) (245 * waveAlpha));
                // Wide glowing ruby trailing band
                ribbonRing(vc, p, Math.max(0.1f, outerR - thick * 1.45f), outerR - thick * 0.30f, 0.0f, 48,
                        240, 26, 56, (int) (195 * waveAlpha));
                // Vertical billowing crown rim on leading edge for strong 3D volume
                wallRing(vc, p, outerR, -0.35f * waveAlpha, 1.15f * waveAlpha, 44,
                        255, 42, 72, (int) (185 * waveAlpha), 0);

                // Secondary delayed counter-rotating inner shockwave ring
                float r2 = Math.max(0.5f, waveRadius * 0.72f * wCurve);
                ribbonRing(vc, p, Math.max(0.1f, r2 - 0.55f), r2, 0.05f, 40,
                        255, 118, 140, (int) (185 * waveAlpha));
            }
        }

        private void drawSphereShell(VertexConsumer vc, PoseStack.Pose p, float radius,
                                     int slices, int stacks, int r, int g, int b, int a) {
            if (radius < 0.08f || a <= 2) return;
            Matrix4f m = p.pose();
            Matrix3f n = p.normal();
            for (int j = 0; j < stacks; j++) {
                float p0 = (float) (-Math.PI * 0.5 + Math.PI * j / stacks);
                float p1 = (float) (-Math.PI * 0.5 + Math.PI * (j + 1) / stacks);
                float y0 = Mth.sin(p0) * radius, c0 = Mth.cos(p0) * radius;
                float y1 = Mth.sin(p1) * radius, c1 = Mth.cos(p1) * radius;
                for (int i = 0; i < slices; i++) {
                    float t0 = (float) (Math.PI * 2 * i / slices);
                    float t1 = (float) (Math.PI * 2 * (i + 1) / slices);
                    float x00 = Mth.cos(t0) * c0, z00 = Mth.sin(t0) * c0;
                    float x10 = Mth.cos(t1) * c0, z10 = Mth.sin(t1) * c0;
                    float x11 = Mth.cos(t1) * c1, z11 = Mth.sin(t1) * c1;
                    float x01 = Mth.cos(t0) * c1, z01 = Mth.sin(t0) * c1;
                    vc.vertex(m, x00, y0, z00).color(r, g, b, a).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                    vc.vertex(m, x10, y0, z10).color(r, g, b, a).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                    vc.vertex(m, x11, y1, z11).color(r, g, b, a).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                    vc.vertex(m, x01, y1, z01).color(r, g, b, a).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                }
            }
        }

        private void renderBloodSea(PoseStack stack, VertexConsumer vc, float progress, float radius, float age) {
            float grow = progress < 0.16f ? 1f - (float) Math.pow(1f - progress / 0.16f, 2.5) : 1f;
            float fade = progress > 0.78f ? Mth.clamp((1f - progress) / 0.22f, 0f, 1f) : 1f;
            float env = grow * fade;
            if (env <= 0.01f) return;

            float maxR = Math.max(1.0f, radius * grow);
            int rings = 10;
            int segs = 36;
            PoseStack.Pose p = stack.last();
            Matrix4f m = p.pose();
            Matrix3f n = p.normal();

            // 1) Polar-grid undulating 3D blood surface with sinusoidal wave interference
            for (int ri = 0; ri < rings; ri++) {
                float u0 = ri / (float) rings;
                float u1 = (ri + 1) / (float) rings;
                float r0 = Math.max(0.05f, maxR * u0);
                float r1 = maxR * u1;
                float edge0 = ri == rings - 1 ? 0.45f : 1.0f;
                for (int si = 0; si < segs; si++) {
                    float a0 = si * Mth.TWO_PI / segs;
                    float a1 = (si + 1) * Mth.TWO_PI / segs;
                    float h00 = bloodWaveHeight(r0, a0, age, maxR);
                    float h10 = bloodWaveHeight(r1, a0, age, maxR);
                    float h11 = bloodWaveHeight(r1, a1, age, maxR);
                    float h01 = bloodWaveHeight(r0, a1, age, maxR);

                    float c00 = Mth.clamp(h00 / 1.15f, 0f, 1f);
                    float c11 = Mth.clamp(h11 / 1.15f, 0f, 1f);
                    int rA = (int) Mth.lerp(c00, 96, 232);
                    int gA = (int) Mth.lerp(c00, 4, 34);
                    int bA = (int) Mth.lerp(c00, 18, 62);
                    int rB = (int) Mth.lerp(c11, 108, 255);
                    int gB = (int) Mth.lerp(c11, 6, 98);
                    int bB = (int) Mth.lerp(c11, 22, 120);
                    int aIn = (int) ((195 - u0 * 28) * fade);
                    int aOut = (int) ((195 - u1 * 72 * edge0) * fade);

                    float x00 = Mth.cos(a0) * r0, z00 = Mth.sin(a0) * r0;
                    float x10 = Mth.cos(a0) * r1, z10 = Mth.sin(a0) * r1;
                    float x11 = Mth.cos(a1) * r1, z11 = Mth.sin(a1) * r1;
                    float x01 = Mth.cos(a1) * r0, z01 = Mth.sin(a1) * r0;

                    vc.vertex(m, x00, h00, z00).color(rA, gA, bA, aIn).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                    vc.vertex(m, x10, h10, z10).color(rB, gB, bB, aOut).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                    vc.vertex(m, x11, h11, z11).color(rB, gB, bB, aOut).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                    vc.vertex(m, x01, h01, z01).color(rA, gA, bA, aIn).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
                }
            }

            // 2) 3 concentric surging wave crests rippling outward from center
            for (int w = 0; w < 3; w++) {
                float phase = (age * 0.045f + w / 3.0f) % 1.0f;
                float wr = maxR * (0.14f + 0.86f * phase);
                float wh = (0.48f + 0.92f * Mth.sin(phase * Mth.PI)) * env;
                int wa = (int) (220 * Mth.sin(phase * Mth.PI) * fade);
                if (wa > 6) {
                    ribbonRing(vc, p, Math.max(0.1f, wr - 0.55f), wr, 0.14f + wh * 0.25f, 36, 255, 68, 92, wa);
                    wallRing(vc, p, wr, 0.04f, 0.08f + wh, 32, 224, 18, 44, wa, 0);
                }
            }

            // 3) 16 leaping undulating blood-wave tendrils/splashes across the sea
            for (int i = 0; i < 16; i++) {
                float ang = i * Mth.TWO_PI / 16f + age * 0.025f;
                float pulse = 0.5f + 0.5f * Mth.sin(age * 0.22f + i * 1.3f);
                float rr = maxR * (0.28f + 0.62f * ((i * 7 % 16) / 16f));
                float bh = (0.55f + 1.15f * pulse) * env;
                float bw = 0.42f * (0.7f + 0.3f * pulse);
                stack.pushPose();
                stack.translate(Mth.cos(ang) * rr, 0.08f, Mth.sin(ang) * rr);
                stack.mulPose(Axis.YP.rotation(-ang));
                PoseStack.Pose lp = stack.last();
                quad(vc, lp, -bw, 0f, 0f, bw, 0f, 0f, bw * 0.22f, bh, 0.35f, -bw * 0.22f, bh, 0.35f,
                        215, 14, 42, (int) (210 * fade));
                quad(vc, lp, 0f, 0f, -bw, 0f, 0f, bw, 0.35f, bh, bw * 0.22f, 0.35f, bh, -bw * 0.22f,
                        255, 78, 102, (int) (200 * fade));
                stack.popPose();
            }
        }

        private static float bloodWaveHeight(float r, float angle, float age, float maxR) {
            float norm = Mth.clamp(r / Math.max(0.5f, maxR), 0f, 1f);
            float swell = Mth.sin(r * 1.05f - age * 0.34f) * 0.28f;
            float cross = Mth.cos(angle * 4.0f + age * 0.21f) * 0.14f;
            float centerLift = (1f - norm) * 0.22f;
            return Math.max(0.03f, 0.14f + (swell + cross + 0.36f) * (1f - norm * 0.38f) + centerLift);
        }

        /** Crisp ~1-block-wide sky-to-earth Apocalypse crimson light pillar with lock-on warning phase. */
        private void renderApocalypsePillar(PoseStack stack, VertexConsumer vc, float progress,
                                            float radius, float warningTicks, float height, float age) {
            int warn = Math.max(4, Math.round(warningTicks));
            PoseStack.Pose p = stack.last();
            if (age < warn) {
                float u = Mth.clamp(age / warn, 0f, 1f);
                float ringR = radius * (1.55f - 0.55f * u);
                int aWarn = (int) (190 * (0.35f + 0.65f * u));
                ribbonRing(vc, p, Math.max(0.08f, ringR - 0.18f), ringR, 0.06f, 20, 255, 24, 54, aWarn);
                ribbonRing(vc, p, Math.max(0.04f, radius * 0.42f * u), radius * 0.58f * u + 0.06f, 0.07f, 16, 255, 196, 208, (int) (aWarn * 0.85f));
                // Thin crimson laser sightline dropping from the overhead sky circle
                wallRing(vc, p, 0.065f, 0.0f, height, 8, 255, 42, 74, (int) (150 * u), (int) (90 * u));
                return;
            }
            float strikeAge = age - warn;
            float strikeT = Mth.clamp(strikeAge / 16f, 0f, 1f);
            float env = strikeT < 0.12f ? 1.0f : Mth.clamp((1f - strikeT) / 0.88f, 0f, 1f);
            if (env <= 0.02f) return;
            float beamScale = 0.90f + 0.35f * (1f - env);
            float r = radius * beamScale;

            // 1) Outer deep crimson glow cylinder
            wallRing(vc, p, r * 1.18f, 0.0f, height + 1.0f, 16, 208, 12, 38, (int) (135 * env), (int) (72 * env));
            // 2) Main vivid scarlet plasma column
            wallRing(vc, p, r * 0.78f, 0.0f, height + 1.0f, 14, 255, 28, 58, (int) (235 * env), (int) (185 * env));
            // 3) Blinding white-pink hot core
            wallRing(vc, p, r * 0.34f, 0.0f, height + 1.0f, 10, 255, 232, 240, (int) (255 * env), (int) (230 * env));

            // 2 spiraling energy ribbons racing down the column
            for (int strand = 0; strand < 2; strand++) {
                float baseAng = strand * Mth.PI - strikeAge * 0.55f;
                int steps = 10;
                for (int i = 0; i < steps; i++) {
                    float t0 = i / (float) steps;
                    float t1 = (i + 1) / (float) steps;
                    float y0 = t0 * height;
                    float y1 = t1 * height;
                    float a0 = baseAng + t0 * 6.0f;
                    float a1 = baseAng + t1 * 6.0f;
                    float sr = r * 0.96f;
                    quad(vc, p, Mth.cos(a0) * sr, y0 - 0.2f, Mth.sin(a0) * sr,
                            Mth.cos(a1) * sr, y1 - 0.2f, Mth.sin(a1) * sr,
                            Mth.cos(a1) * sr, y1 + 0.2f, Mth.sin(a1) * sr,
                            Mth.cos(a0) * sr, y0 + 0.2f, Mth.sin(a0) * sr,
                            255, 148, 168, (int) (215 * env));
                }
            }

            // Compact crisp ground impact burst crown
            float impR = radius * (1.0f + strikeT * 1.45f);
            int ia = (int) (235 * (1f - strikeT));
            ribbonRing(vc, p, Math.max(0.08f, impR - 0.36f), impR, 0.08f, 20, 255, 36, 68, ia);
            ribbonRing(vc, p, Math.max(0.06f, impR - 0.16f), impR, 0.12f, 20, 255, 224, 232, ia);
            wallRing(vc, p, impR * 0.92f, 0.0f, 1.35f * (1f - strikeT * 0.6f), 16, 255, 48, 82, (int) (185 * (1f - strikeT)), 0);
        }

        /** Demon Lord's Spear 3rd-pulse curse burst: crimson-gold sphere, 12 jagged spikes, double shockwaves. */
        private void renderSpearFinalBurst(PoseStack stack, VertexConsumer vc, float progress, float radius, float age) {
            float sCurve = 1f - (float) Math.pow(1f - Mth.clamp(progress * 1.7f, 0f, 1f), 3);
            float sphereAlpha = progress < 0.14f ? 1f : Math.max(0f, 1f - (progress - 0.14f) / 0.72f);
            PoseStack.Pose p = stack.last();
            if (sphereAlpha > 0.02f) {
                drawSphereShell(vc, p, radius * 0.34f * sCurve, 12, 8,
                        255, 232, 188, (int) (245 * sphereAlpha * sphereAlpha));
                drawSphereShell(vc, p, radius * 0.66f * sCurve, 16, 10,
                        255, 28, 62, (int) (215 * sphereAlpha));
                drawSphereShell(vc, p, radius * 0.94f * sCurve, 16, 10,
                        142, 8, 28, (int) (155 * sphereAlpha));
                for (int i = 0; i < 12; i++) {
                    stack.pushPose();
                    stack.mulPose(Axis.YP.rotationDegrees(i * 30f + age * 3.8f));
                    stack.mulPose(Axis.XP.rotationDegrees(((i % 3) - 1) * 34f));
                    float len = radius * (0.75f + 0.85f * sCurve);
                    float w = 0.24f * sphereAlpha;
                    PoseStack.Pose lp = stack.last();
                    quad(vc, lp, -w, 0f, radius * 0.2f * sCurve, w, 0f, radius * 0.2f * sCurve,
                            0f, 0f, len, 0f, 0f, len, 255, 62, 92, (int) (225 * sphereAlpha));
                    quad(vc, lp, 0f, -w, radius * 0.2f * sCurve, 0f, w, radius * 0.2f * sCurve,
                            0f, 0f, len, 0f, 0f, len, 255, 214, 138, (int) (210 * sphereAlpha));
                    stack.popPose();
                }
            }
            float wCurve = 1f - (float) Math.pow(1f - progress, 2.4);
            float wa = Math.max(0f, 1f - progress);
            if (wa > 0.02f) {
                float r1 = radius * (0.35f + 1.35f * wCurve);
                ribbonRing(vc, p, Math.max(0.1f, r1 - 0.55f), r1, 0.0f, 36, 255, 42, 74, (int) (220 * wa));
                ribbonRing(vc, p, Math.max(0.1f, r1 - 0.22f), r1, 0.04f, 36, 255, 224, 152, (int) (245 * wa));
                float r2 = radius * (0.25f + 0.95f * wCurve);
                ribbonRing(vc, p, Math.max(0.1f, r2 - 0.35f), r2, 0.12f, 28, 255, 118, 148, (int) (185 * wa));
                wallRing(vc, p, r1, -0.25f * wa, 1.15f * wa, 32, 255, 36, 68, (int) (175 * wa), 0);
            }
        }

        /** Curved luminous crimson-gold lifesteal ribbon connecting impaled target back to thrower. */
        private void renderBloodSiphon(PoseStack stack, VertexConsumer vc, float progress, float length,
                                       float yaw, float pitch, float age) {
            float alphaEnv = Mth.sin(progress * Mth.PI);
            if (alphaEnv <= 0.02f) return;
            stack.mulPose(Axis.YP.rotationDegrees(yaw));
            stack.mulPose(Axis.XP.rotationDegrees(-pitch));
            int segs = 14;
            int aOuter = (int) (170 * alphaEnv);
            int aCore = (int) (240 * alphaEnv);
            PoseStack.Pose p = stack.last();
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float y0 = Mth.sin(u0 * Mth.PI) * 0.55f + Mth.sin(u0 * 10f - age * 0.9f) * 0.08f;
                float y1 = Mth.sin(u1 * Mth.PI) * 0.55f + Mth.sin(u1 * 10f - age * 0.9f) * 0.08f;
                float x0 = Mth.cos(u0 * 8f - age * 0.8f) * 0.12f * Mth.sin(u0 * Mth.PI);
                float x1 = Mth.cos(u1 * 8f - age * 0.8f) * 0.12f * Mth.sin(u1 * Mth.PI);
                float z0 = length * u0;
                float z1 = length * u1;
                float w = 0.13f * (0.5f + 0.5f * Mth.sin(u0 * Mth.PI));
                quad(vc, p, x0 - w, y0, z0, x0 + w, y0, z0, x1 + w, y1, z1, x1 - w, y1, z1,
                        235, 18, 52, aOuter);
                quad(vc, p, x0 - w * 0.4f, y0 + 0.01f, z0, x0 + w * 0.4f, y0 + 0.01f, z0,
                        x1 + w * 0.4f, y1 + 0.01f, z1, x1 - w * 0.4f, y1 + 0.01f, z1,
                        255, 212, 168, aCore);
            }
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
