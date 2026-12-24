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
        }
    }

    static void playDarkKnightSlash(net.minecraft.world.entity.player.Player player) {
        var forward = player.getLookAngle().normalize();
        var from = player.getEyePosition().add(0, -0.22, 0).add(forward.scale(1.05));
        var to = from.add(forward.scale(0.32)).add(0, 0.94, 0);
        PixelFx.play(player, "dark_knight_slash", from, to);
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
                    || t == HereticVfxEntity.TYPE_HELLFIRE_RADIAL) {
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
                case HereticVfxEntity.TYPE_SLASH_ARC -> renderSlashArc(stack, vc, progress, radius, entity.angleYaw(), entity.angleRoll());
                case HereticVfxEntity.TYPE_BLOOD_SIGIL -> renderBloodSigil(stack, vc, progress, radius, entity.tickCount + partial);
                case HereticVfxEntity.TYPE_CRIMSON_NOVA -> renderCrimsonNova(stack, vc, progress, radius);
                case HereticVfxEntity.TYPE_LIGHT_ARROW -> lightArrow(stack,vc,progress,radius,entity.angleYaw(),entity.angleRoll());
                case HereticVfxEntity.TYPE_LIGHT_IMPACT -> blossom(stack,vc,buffers,progress,radius,false);
                case HereticVfxEntity.TYPE_POLLEN_BLOOM -> blossom(stack,vc,buffers,progress,radius,true);
                case HereticVfxEntity.TYPE_FLOWER_SWEEP -> flowerSweep(stack,vc,progress,radius,entity.angleYaw(),entity.angleRoll());
                case HereticVfxEntity.TYPE_BRIAR -> briar(stack,vc,progress,radius,entity.angleRoll());
                case HereticVfxEntity.TYPE_BRIAR_CAST -> briarCast(stack,vc,progress,radius,entity.angleYaw(),entity.angleRoll());
                default -> renderPillar(stack, vc, progress, radius, entity.tickCount + partial);
            }
            stack.popPose();
            super.render(entity, yaw, partial, stack, buffers, packedLight);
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
