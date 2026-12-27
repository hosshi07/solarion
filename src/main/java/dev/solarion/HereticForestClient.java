package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class HereticForestClient {
    private static float fogBlend = 0f;

    @Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        private static final java.util.concurrent.atomic.AtomicBoolean SETUP_QUEUED = new java.util.concurrent.atomic.AtomicBoolean();

        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            HereticForest.MOBS.forEach((name, type) -> {
                var spec = HereticForest.SETTINGS.foes().get(name);
                event.registerEntityRenderer(type.get(), context ->
                        new MobRenderer<HereticMob, HereticModel>(context, new HereticModel(name), spec.width() * 0.5f) {
                            private final ResourceLocation texture = HereticForest.id("textures/entity/" + name + ".png");
                            @Override public ResourceLocation getTextureLocation(HereticMob entity) { return texture; }
                        });
            });
            event.registerEntityRenderer(HereticForest.ELDER_VAMPIRE.get(), context -> {
                var renderer = new MobRenderer<ElderVampire, ElderVampireModel>(context, new ElderVampireModel(),
                        HereticForest.SETTINGS.elderVampire().width() * 0.55f) {
                    private final ResourceLocation texture = HereticForest.id("textures/entity/elder_vampire.png");
                    @Override public ResourceLocation getTextureLocation(ElderVampire entity) { return texture; }
                };
                renderer.addLayer(new EyesLayer<>(renderer) {
                    private final RenderType glow = RenderType.eyes(HereticForest.id("textures/entity/elder_vampire_glow.png"));
                    @Override public RenderType renderType() { return glow; }
                });
                return renderer;
            });
            event.registerEntityRenderer(HereticForest.PROJECTILE.get(), HereticVfxClient.ProjectileRenderer::new);
            event.registerEntityRenderer(HereticForest.VFX.get(), HereticVfxClient.VfxRenderer::new);
            event.registerEntityRenderer(HereticForest.GHOUL_FAMILIAR.get(), context ->
                    new MobRenderer<NobleBloodForm.GhoulFamiliar, NobleBloodClient.GhoulFamiliarModel>(
                            context, new NobleBloodClient.GhoulFamiliarModel(), 0.37f) {
                        private final ResourceLocation texture = HereticForest.id("textures/entity/ghoul.png");
                        @Override public ResourceLocation getTextureLocation(NobleBloodForm.GhoulFamiliar entity) { return texture; }
                    });
            CastleMobsClient.registerRenderers(event);
            LawTempleClient.registerRenderers(event);
            event.registerBlockEntityRenderer(AshenWood.ASHEN_CHEST_BE.get(), AshenWoodClient.AshenChestRenderer::new);
        }

        @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
            if (!SETUP_QUEUED.compareAndSet(false, true)) return;
            event.enqueueWork(() -> {
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(AshenWood.ASHEN_DOOR.get(), RenderType.cutout());
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(AshenWood.ASHEN_TRAPDOOR.get(), RenderType.cutout());
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(AshenWood.ASHEN_FENCE.get(), RenderType.cutout());
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(AshenWood.ASHEN_FENCE_GATE.get(), RenderType.cutout());
                NobleBloodClient.setup();
                QueensRoseClient.setup();
                CastleMobsClient.setupClient();
            });
        }

        @SubscribeEvent public static void registerModels(net.minecraftforge.client.event.ModelEvent.RegisterAdditional event) {
            CastleMobsClient.registerAdditionalModels(event);
        }

        @SubscribeEvent public static void addLayers(EntityRenderersEvent.AddLayers event) {
            HereticArmorClient.addGlowLayers(event);
            TokoyamiArmorClient.addGlowLayers(event);
            NocturneArmorClient.addGlowLayers(event);
            LawTempleClient.addGlowLayers(event);
            VolcanoArmor.addLayers(event);
            CastleMobsClient.addKurenaiOffhandLayer(event);
        }

        @SubscribeEvent public static void particles(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(HereticForest.HERETIC_ASH.get(), sprites ->
                    (type, level, x, y, z, dx, dy, dz) -> new AshParticle(level, x, y, z, sprites));
            event.registerSpriteSet(HereticForest.HERETIC_MIST.get(), sprites ->
                    (type, level, x, y, z, dx, dy, dz) -> new MistParticle(level, x, y, z, sprites));
            event.registerSpriteSet(HereticForest.CRIMSON_GLYPH.get(), sprites ->
                    (type, level, x, y, z, dx, dy, dz) -> new HereticVfxClient.CrimsonGlyphParticle(level, x, y, z, dx, dy, dz, sprites));
            event.registerSpriteSet(HereticForest.SILVER_SPARK.get(), sprites ->
                    (type, level, x, y, z, dx, dy, dz) -> new HereticVfxClient.SilverSparkParticle(level, x, y, z, dx, dy, dz, sprites));
        }
    }

    @Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent public static void renderFog(ViewportEvent.RenderFog event) {
            var mc = Minecraft.getInstance();
            var level = mc.level;
            var cameraEntity = event.getCamera().getEntity();
            if (level == null || cameraEntity == null) {
                fogBlend = 0f;
                return;
            }

            boolean inForest = level.getBiome(cameraEntity.blockPosition()).is(HereticForest.BIOME);
            var cfg = HereticForest.SETTINGS.fog();
            float target = inForest ? 1f : 0f;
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

        @SubscribeEvent public static void fogColor(ViewportEvent.ComputeFogColor event) {
            if (fogBlend <= 0.005f) return;
            var cfg = HereticForest.SETTINGS.fog();
            event.setRed(Mth.lerp(fogBlend, event.getRed(), cfg.red()));
            event.setGreen(Mth.lerp(fogBlend, event.getGreen(), cfg.green()));
            event.setBlue(Mth.lerp(fogBlend, event.getBlue(), cfg.blue()));
        }
    }

    private static final class AshParticle extends TextureSheetParticle {
        private final double swayPhase;

        AshParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z);
            lifetime = 90 + random.nextInt(70);
            quadSize = 0.07f + random.nextFloat() * 0.05f;
            swayPhase = random.nextDouble() * Math.PI * 2;
            xd = (random.nextDouble() - 0.5) * 0.01;
            yd = -0.018 - random.nextDouble() * 0.012;
            zd = (random.nextDouble() - 0.5) * 0.01;
            float shade = 0.58f + random.nextFloat() * 0.24f;
            setColor(shade, shade, shade + 0.03f);
            setAlpha(0.85f);
            pickSprite(sprites);
        }

        @Override public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (++age >= lifetime || onGround) {
                remove();
                return;
            }
            double drift = Math.sin(age * 0.08 + swayPhase) * 0.008;
            move(xd + drift, yd, zd + Math.cos(age * 0.07 + swayPhase) * 0.008);
            alpha = 0.85f * (1f - (float) age / lifetime);
        }

        @Override public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    private static final class MistParticle extends TextureSheetParticle {
        private final double swayPhase;

        MistParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z);
            lifetime = 55 + random.nextInt(40);
            quadSize = 0.14f + random.nextFloat() * 0.08f;
            swayPhase = random.nextDouble() * Math.PI * 2;
            yd = 0.012 + random.nextDouble() * 0.008;
            setColor(0.68f, 0.82f, 0.92f);
            setAlpha(0.65f);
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
            move(Math.sin(age * 0.09 + swayPhase) * 0.006, yd, Math.cos(age * 0.09 + swayPhase) * 0.006);
            float t = (float) age / lifetime;
            alpha = 0.65f * Mth.sin(t * Mth.PI);
        }

        @Override public int getLightColor(float partial) {
            return LightTexture.FULL_BRIGHT;
        }

        @Override public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }
}
