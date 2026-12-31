package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Matrix4f;

public final class AstralCavernClient {
    private static float fogBlend = 0f;

    @Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class AstralModBus {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                ItemBlockRenderTypes.setRenderLayer(AstralCavern.NEBULA_CRYSTAL_BLOCK.get(), RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(AstralCavern.STAR_RIFT_BLOCK.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(AstralCavern.STARLIGHT_CLUSTER.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(AstralCavern.CELESTIAL_ORB_BLOCK.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(AstralCavern.STARDUST_VINE.get(), RenderType.cutout());
            });
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(AstralPortal.TYPE.get(), AstralPortalRenderer::new);
            event.registerBlockEntityRenderer(AstralCavern.STAR_RIFT_BE.get(), StarRiftRenderer::new);
            AstralEntitiesClient.registerRenderers(event);
        }

        @SubscribeEvent
        public static void particles(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(AstralCavern.ASTRAL_STAR.get(), sprites ->
                    (type, level, x, y, z, dx, dy, dz) -> new AstralStarParticle(level, x, y, z, dx, dy, dz, sprites));
        }
    }

    @Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class AstralForgeBus {
        @SubscribeEvent
        public static void renderFog(ViewportEvent.RenderFog event) {
            var mc = Minecraft.getInstance();
            var level = mc.level;
            var cameraEntity = event.getCamera().getEntity();
            if (level == null || cameraEntity == null) {
                fogBlend = 0f;
                return;
            }
            boolean inCavern = level.getBiome(cameraEntity.blockPosition()).is(AstralCavern.BIOME);
            var cfg = AstralCavern.SETTINGS.fog();
            float target = inCavern ? 1f : 0f;
            float dt = Math.min(1f, mc.getDeltaFrameTime());
            float step = 1f - (float) Math.pow(1f - cfg.blendSpeed(), dt);
            fogBlend += (target - fogBlend) * step;
            if (fogBlend < 0.005f) {
                fogBlend = 0f;
                return;
            }
            float near = Mth.lerp(fogBlend, event.getNearPlaneDistance(), cfg.nearDistance());
            float far = Mth.lerp(fogBlend, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), cfg.farDistance()));
            event.setNearPlaneDistance(near);
            event.setFarPlaneDistance(far);
            event.setCanceled(true);
        }

        @SubscribeEvent
        public static void fogColor(ViewportEvent.ComputeFogColor event) {
            if (fogBlend <= 0.005f) return;
            var cfg = AstralCavern.SETTINGS.fog();
            event.setRed(Mth.lerp(fogBlend, event.getRed(), cfg.red()));
            event.setGreen(Mth.lerp(fogBlend, event.getGreen(), cfg.green()));
            event.setBlue(Mth.lerp(fogBlend, event.getBlue(), cfg.blue()));
        }
    }

    /** Renders Minecraft's GPU multi-layer parallax moving starfield inside the cutout star_rift_block frame. */
    static final class StarRiftRenderer implements BlockEntityRenderer<AstralCavern.StarRiftBlockEntity> {
        StarRiftRenderer(BlockEntityRendererProvider.Context ctx) {}

        @Override
        public void render(AstralCavern.StarRiftBlockEntity be, float partialTick, PoseStack poseStack,
                           MultiBufferSource buffer, int packedLight, int packedOverlay) {
            Level level = be.getLevel();
            BlockPos pos = be.getBlockPos();
            Matrix4f pose = poseStack.last().pose();
            VertexConsumer vc = buffer.getBuffer(RenderType.endGateway());
            float inset = 0.004f;
            float lo = inset;
            float hi = 1.0f - inset;

            renderFace(level, pos, Direction.SOUTH, pose, vc, lo, hi, lo, hi, hi, hi, hi, hi);
            renderFace(level, pos, Direction.NORTH, pose, vc, lo, hi, hi, lo, lo, lo, lo, lo);
            renderFace(level, pos, Direction.EAST, pose, vc, hi, hi, hi, lo, lo, hi, hi, lo);
            renderFace(level, pos, Direction.WEST, pose, vc, lo, lo, lo, hi, lo, hi, hi, lo);
            renderFace(level, pos, Direction.DOWN, pose, vc, lo, hi, lo, lo, lo, lo, hi, hi);
            renderFace(level, pos, Direction.UP, pose, vc, lo, hi, hi, hi, hi, hi, lo, lo);
        }

        private static void renderFace(Level level, BlockPos pos, Direction dir, Matrix4f pose, VertexConsumer vc,
                                       float x0, float x1, float y0, float y1, float z0, float z1, float z2, float z3) {
            if (level != null) {
                BlockPos adj = pos.relative(dir);
                BlockState adjState = level.getBlockState(adj);
                if (adjState.is(AstralCavern.STAR_RIFT_BLOCK.get()) || adjState.isSolidRender(level, adj)) {
                    return;
                }
            }
            vc.vertex(pose, x0, y0, z0).endVertex();
            vc.vertex(pose, x1, y0, z1).endVertex();
            vc.vertex(pose, x1, y1, z2).endVertex();
            vc.vertex(pose, x0, y1, z3).endVertex();
        }
    }

    private static final class AstralStarParticle extends TextureSheetParticle {
        private final double orbitPhase;
        private final float baseSize;
        private final float twinkleSpeed;

        AstralStarParticle(ClientLevel level, double x, double y, double z,
                           double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z, dx, dy, dz);
            lifetime = 48 + random.nextInt(54);
            baseSize = 0.08f + random.nextFloat() * 0.08f;
            quadSize = baseSize;
            orbitPhase = random.nextDouble() * Math.PI * 2;
            twinkleSpeed = 0.16f + random.nextFloat() * 0.22f;
            xd = dx;
            yd = dy;
            zd = dz;
            hasPhysics = true; // Drifting stars must collide with cavern walls.

            int palette = random.nextInt(4);
            switch (palette) {
                case 0 -> setColor(1.0f, 0.99f, 0.94f); // ivory
                case 1 -> setColor(1.0f, 0.87f, 0.56f); // star gold
                case 2 -> setColor(0.56f, 0.91f, 1.0f); // nebula cyan
                default -> setColor(0.84f, 0.68f, 1.0f); // soft lavender
            }
            setAlpha(0.95f);
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (++age >= lifetime) {
                remove();
                return;
            }
            double swayX = Math.sin(age * 0.07 + orbitPhase) * 0.004;
            double swayZ = Math.cos(age * 0.065 + orbitPhase) * 0.004;
            move(xd + swayX, yd, zd + swayZ);
            float lifeT = (float) age / lifetime;
            float fade = lifeT < 0.18f ? lifeT / 0.18f : (1f - lifeT) / 0.82f;
            float twinkle = 0.65f + 0.35f * Mth.sin(age * twinkleSpeed + (float) orbitPhase);
            quadSize = baseSize * (0.75f + 0.45f * twinkle);
            alpha = Mth.clamp(fade * twinkle, 0f, 1f);
        }

        @Override
        public int getLightColor(float partialTick) {
            return LightTexture.FULL_BRIGHT;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }
}
