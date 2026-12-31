package dev.solarion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MeadowClient {
    @SubscribeEvent public static void modifyModels(ModelEvent.ModifyBakingResult event) {
        var key = new ModelResourceLocation(Meadow.id("red_flower_blade"), "inventory");
        var original = event.getModels().get(key);
        if (original != null) event.getModels().put(key, new FlowerBladeGeoRenderer.BakedWrapper(original));
    }

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        VolcanoClient.register(event);
        event.registerBlockEntityRenderer(WeaponStand.TYPE.get(),WeaponStandRenderer::new);
        event.registerBlockEntityRenderer(MagicBench.TYPE.get(),BenchRenderer::new);
        event.registerEntityRenderer(FormSummon.TYPE.get(),net.minecraft.client.renderer.entity.WolfRenderer::new);
        event.registerEntityRenderer(Meadow.STORAGE.get(),BloomRenderer::new);
        event.registerEntityRenderer(Meadow.GUARDIAN.get(), FlowerGuardianGeoRenderer::new);
        Meadow.MOBS.forEach((name, type) -> event.registerEntityRenderer(type.get(), context ->
                new MobRenderer<MeadowMob, MeadowModel>(context, new MeadowModel(name), Meadow.SETTINGS.foes().get(name).width()/2) {
                    private final ResourceLocation texture = Meadow.id("textures/entity/" + name + ".png");
                    @Override public ResourceLocation getTextureLocation(MeadowMob entity) { return texture; }
                }));
    }

    @SubscribeEvent public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) {
        e.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(ForgeMenu.TYPE.get(),ForgeScreen::new));
        e.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(FlowerMenu.TYPE.get(),FlowerScreen::new));
        e.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(MagicBench.MENU.get(),BenchScreen::new));
        e.enqueueWork(FormClient::setup);
        e.enqueueWork(()->{
            for(String id:ForgingRules.DATA.coreRecipes())
                net.minecraft.client.renderer.item.ItemProperties.register(ForgeGear.GEAR.get(id).get(),Meadow.id("furnace_core"),
                        (stack,level,entity,seed)->ForgeGear.core(stack)?1f:0f);
        });
    }

    @SubscribeEvent public static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Meadow.BUTTERFLY.get(), sprites ->
                (type, world, x, y, z, dx, dy, dz) -> new Butterfly(world, x, y, z, sprites));
    }

    private static final class Butterfly extends TextureSheetParticle {
        private final SpriteSet sprites;
        private final double phase;
        Butterfly(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z);
            this.sprites = sprites;
            lifetime = Meadow.SETTINGS.butterflyLife();
            phase = random.nextDouble() * Math.PI * 2;
            quadSize = .23f;
            setSprite(sprites.get(0, 3));
        }

        @Override public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (++age >= lifetime) { remove(); return; }
            double turn = age * .075 + phase;
            move(.057 * Math.cos(turn), .025 * Math.sin(turn * 2.5) + .004, .057 * Math.sin(turn));
            oRoll = roll;
            roll = (float) Math.sin(turn) * .3f;
            setSprite(sprites.get((age / 2) % 4, 3));
        }

        @Override public int getLightColor(float partial) { return LightTexture.FULL_BRIGHT; }
        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    }
}
