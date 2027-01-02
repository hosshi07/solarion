package dev.solarion;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Client closed->open grimoire overrides and depth-tested additive 3D VFX
 * for all 7 World Library Arsenal items.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
final class WorldLibraryArsenalClient {
    private static final ResourceLocation WHITE_TEX =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var item : new net.minecraft.world.item.Item[]{
                    WorldLibraryArsenal.STAR_CHART_GRIMOIRE.get(),
                    WorldLibraryArsenal.CHAIN_GRIMOIRE.get(),
                    WorldLibraryArsenal.CODEX_GRIMOIRE.get()
            }) {
                ItemProperties.register(item, Meadow.id("open"), (stack, level, entity, seed) -> {
                    if (entity == null || level == null || !stack.hasTag()) return 0.0f;
                    if (entity.getMainHandItem() != stack && entity.getOffhandItem() != stack) return 0.0f;
                    long until = stack.getTag().getLong(WorldLibraryArsenal.OpenableGrimoireItem.TAG_OPEN_UNTIL);
                    return level.getGameTime() < until ? 1.0f : 0.0f;
                });
            }
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WorldLibraryArsenal.EFFECT_ENTITY.get(), ArsenalEffectRenderer::new);
    }

    private static int[] rgb(int hex) {
        return new int[]{(hex >> 16) & 255, (hex >> 8) & 255, hex & 255};
    }

    private static final class ArsenalEffectRenderer extends EntityRenderer<WorldLibraryArsenal.ArsenalEffectEntity> {
        ArsenalEffectRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(WorldLibraryArsenal.ArsenalEffectEntity e) { return WHITE_TEX; }

        @Override public boolean shouldRender(WorldLibraryArsenal.ArsenalEffectEntity e, Frustum cam, double cx, double cy, double cz) {
            return e.distanceToSqr(cx, cy, cz) < 160.0 * 160.0;
        }

        @Override public void render(WorldLibraryArsenal.ArsenalEffectEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            int kind = e.kind();
            float t = e.ageTicks() + partial;
            float dur = e.durationTicks();
            float u = Mth.clamp(t / dur, 0f, 1f);
            float fade = u > 0.8f ? Mth.clamp((1f - u) / 0.2f, 0f, 1f) : 1f;
            int[] cA = rgb(e.colA());
            int[] cB = rgb(e.colB());
            int[] white = {255, 253, 246};
            Quaternionf camRot = entityRenderDispatcher.cameraOrientation();

            stack.pushPose();
            beginAdditive();
            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Matrix4f mat = stack.last().pose();

            switch (kind) {
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_BOLT -> {
                    Vec3 dir = e.extraVec().normalize();
                    Vec3 side = dir.cross(Math.abs(dir.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
                    Vec3 up = dir.cross(side).normalize();
                    emitBeam(buf, mat, dir.scale(-2.2), Vec3.ZERO, side, up, 0.16f, cA, 195);
                    emitBeam(buf, mat, dir.scale(-1.5), Vec3.ZERO, side, up, 0.07f, white, 245);
                    emitStar(buf, stack, camRot, 0, 0, 0, 0.62f, cB, 235);
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_BEAM -> {
                    Vec3 relEnd = e.extraVec().subtract(e.position());
                    Vec3 dir = relEnd.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : relEnd.normalize();
                    Vec3 side = dir.cross(Math.abs(dir.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
                    Vec3 up = dir.cross(side).normalize();
                    float hw = e.radius() * (1f - u * 0.55f);
                    emitBeam(buf, mat, Vec3.ZERO, relEnd, side, up, hw * 1.45f, cB, (int) (130 * fade));
                    emitBeam(buf, mat, Vec3.ZERO, relEnd, side, up, hw, cA, (int) (220 * fade));
                    emitBeam(buf, mat, Vec3.ZERO, relEnd, side, up, hw * 0.42f, white, (int) (255 * fade));
                    emitStar(buf, stack, camRot, 0, 0, 0, hw * 2.2f, cA, (int) (235 * fade));
                    emitStar(buf, stack, camRot, (float) relEnd.x, (float) relEnd.y, (float) relEnd.z, hw * 2.4f, cB, (int) (240 * fade));
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_CONSTELLATION -> {
                    float r = e.radius();
                    emitRing(buf, mat, r * (1f - u * 0.55f), r * (1f - u * 0.55f) + 0.14f, t * 0.08, 0.0, cA, (int) (210 * fade));
                    emitRing(buf, mat, r * 0.55f, r * 0.55f + 0.10f, -t * 0.12, 0.35, cB, (int) (190 * fade));
                    for (int i = 0; i < 6; i++) {
                        float a = i * Mth.TWO_PI / 6f + t * 0.05f;
                        float rr = r * (0.9f - u * 0.5f);
                        emitStar(buf, stack, camRot, Mth.cos(a) * rr, 0.8f, Mth.sin(a) * rr, 0.58f, i % 2 == 0 ? cA : cB, (int) (235 * fade));
                    }
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_TURRET -> {
                    // Spinning dual-ring brass & cyan 3D miniature astrolabe turret
                    emitRing(buf, mat, 0.72f, 0.86f, t * 0.14, 0.55, cA, (int) (235 * fade));
                    emitRing(buf, mat, 0.58f, 0.70f, -t * 0.19, -0.68, cB, (int) (230 * fade));
                    emitRing(buf, mat, 0.44f, 0.54f, t * 0.24, 1.1, cA, (int) (210 * fade));
                    emitStar(buf, stack, camRot, 0, 0, 0, 0.65f, cB, (int) (245 * fade));
                    emitStar(buf, stack, camRot, 0, 0, 0, 0.38f, white, (int) (255 * fade));
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_AFTERIMAGE -> {
                    float pulse = 0.85f + 0.25f * Mth.sin(t * 0.6f);
                    emitStar(buf, stack, camRot, 0, 0.2f, 0, 1.15f * pulse, cA, (int) (235 * fade));
                    emitRing(buf, mat, 0.75f, 0.88f, t * 0.22, 0.32, cB, (int) (205 * fade));
                    emitRing(buf, mat, 0.5f, 0.62f, -t * 0.28, -0.45, cA, (int) (195 * fade));
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_CHAIN_BIND -> {
                    float r = e.radius();
                    emitRing(buf, mat, r * 0.88f, r * 0.94f, t * 0.06, 0.0, cA, (int) (195 * fade));
                    emitRing(buf, mat, r * 0.50f, r * 0.58f, -t * 0.10, 0.28, cB, (int) (185 * fade));
                    emitRing(buf, mat, 0.75f, 0.92f, t * 0.16, 0.0, cB, (int) (220 * fade));
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_PAGE_PRESS -> {
                    int windup = Math.max(1, e.flag());
                    float dropU = Mth.clamp(t / windup, 0f, 1f);
                    float y = Mth.lerp(dropU * dropU, 10.5f, 0.25f);
                    float r = e.radius();
                    emitRing(buf, mat, r * 0.88f, r, t * 0.08, 0.0, cB, (int) (215 * fade));
                    // Falling colossal glowing Forbidden Tome slab
                    emitSlab(buf, mat, -r * 0.65f, y, -r * 0.8f, r * 0.65f, y + 0.85f, r * 0.8f, new int[]{38, 34, 52}, (int) (225 * fade));
                    emitSlab(buf, mat, -r * 0.68f, y + 0.1f, -r * 0.83f, r * 0.68f, y + 0.22f, r * 0.83f, cA, (int) (235 * fade));
                    emitSlab(buf, mat, -r * 0.68f, y + 0.62f, -r * 0.83f, r * 0.68f, y + 0.74f, r * 0.83f, cB, (int) (225 * fade));
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_CHAIN_SWEEP -> {
                    float r = e.radius() * Mth.clamp(u * 1.4f, 0.15f, 1.0f);
                    emitRing(buf, mat, r * 0.78f, r, t * 0.45, 0.08, cA, (int) (235 * fade));
                    emitRing(buf, mat, r * 0.60f, r * 0.75f, -t * 0.35, -0.14, cB, (int) (210 * fade));
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_MANA_CIRCLE -> {
                    float r = e.radius();
                    emitRing(buf, mat, r * 0.92f, r, t * 0.06, 0.0, cA, (int) (210 * fade));
                    emitRing(buf, mat, r * 0.70f, r * 0.78f, -t * 0.08, 0.0, cB, (int) (185 * fade));
                    for (int i = 0; i < 6; i++) {
                        float a = i * Mth.TWO_PI / 6f + t * 0.04f;
                        emitStar(buf, stack, camRot, Mth.cos(a) * r * 0.72f, 0.5f + Mth.sin(t * 0.12f + i) * 0.4f, Mth.sin(a) * r * 0.72f,
                                0.48f, i % 2 == 0 ? cA : cB, (int) (220 * fade));
                    }
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_STAR_RING -> {
                    float r = e.radius() * Mth.lerp(u, 1.35f, 0.35f);
                    emitRing(buf, mat, r, r + 0.14f, t * 0.24, 0.42, cA, (int) (240 * fade));
                    emitRing(buf, mat, r * 0.92f, r * 1.06f, -t * 0.28, -0.46, cB, (int) (235 * fade));
                }
                case WorldLibraryArsenal.ArsenalEffectEntity.KIND_BURST -> {
                    float r = Mth.lerp(1f - (1f - u) * (1f - u), 0.25f, e.radius());
                    emitRing(buf, mat, r * 0.72f, r * 0.90f, t * 0.20, 0.38, cA, (int) (235 * fade));
                    emitRing(buf, mat, r * 0.58f, r * 0.74f, -t * 0.24, -0.48, cB, (int) (225 * fade));
                    emitStar(buf, stack, camRot, 0, 0, 0, r * 0.85f, cA, (int) (240 * fade));
                    emitStar(buf, stack, camRot, 0, 0, 0, r * 0.52f, white, (int) (255 * fade));
                }
            }

            tess.end();
            endAdditive();
            stack.popPose();
        }
    }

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

    private static void emitBeam(BufferBuilder buf, Matrix4f mat, Vec3 a, Vec3 b,
                                 Vec3 side, Vec3 up, float hw, int[] col, int al) {
        if (al <= 2) return;
        for (Vec3 off : new Vec3[]{side.scale(hw), up.scale(hw)}) {
            Vec3 a1 = a.add(off), a2 = a.subtract(off);
            Vec3 b1 = b.add(off), b2 = b.subtract(off);
            buf.vertex(mat, (float) a1.x, (float) a1.y, (float) a1.z).color(col[0], col[1], col[2], al / 2).endVertex();
            buf.vertex(mat, (float) a2.x, (float) a2.y, (float) a2.z).color(col[0], col[1], col[2], al / 2).endVertex();
            buf.vertex(mat, (float) b2.x, (float) b2.y, (float) b2.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) b1.x, (float) b1.y, (float) b1.z).color(col[0], col[1], col[2], al).endVertex();
        }
    }

    private static void emitRing(BufferBuilder buf, Matrix4f mat, float rIn, float rOut,
                                 double yawRad, double tiltRad, int[] col, int alpha) {
        if (alpha <= 2) return;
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
        return new float[]{x * cy - z * ct * sy, z * st, x * sy + z * ct * cy};
    }

    private static void emitSlab(BufferBuilder buf, Matrix4f mat,
                                 float x0, float y0, float z0, float x1, float y1, float z1, int[] col, int al) {
        if (al <= 2) return;
        int r = col[0], g = col[1], b = col[2];
        buf.vertex(mat, x0, y0, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y0, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y1, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x0, y1, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y0, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x0, y0, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x0, y1, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y1, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x0, y1, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y1, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y1, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x0, y1, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x0, y0, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y0, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y0, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x0, y0, z1).color(r, g, b, al).endVertex();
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
        buf.vertex(bm, 0, -w, 0).color(255, 253, 246, alpha).endVertex();
        buf.vertex(bm, len, 0, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, 0, w, 0).color(255, 253, 246, alpha).endVertex();
        buf.vertex(bm, -w, 0, 0).color(255, 253, 246, alpha).endVertex();
        buf.vertex(bm, 0, -len, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, w, 0, 0).color(255, 253, 246, alpha).endVertex();
        buf.vertex(bm, 0, len, 0).color(col[0], col[1], col[2], 0).endVertex();
        stack.popPose();
    }

    private WorldLibraryArsenalClient() {}
}
