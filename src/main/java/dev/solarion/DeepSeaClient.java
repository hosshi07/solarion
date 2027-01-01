package dev.solarion;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Client-only render layers for translucent palace glass and cutout deep-sea fixtures/flora. */
@Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
final class DeepSeaClient {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(DeepSeaBlocks.STAINED_GLASS.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(DeepSeaBlocks.BALUSTRADE.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(DeepSeaBlocks.VIOLET_LANTERN.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(DeepSeaBlocks.AMETHYST_BRAZIER.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(DeepSeaBlocks.LUMINOUS_CORAL.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(DeepSeaBlocks.ABYSS_ANEMONE.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(DeepSeaBlocks.PEARL_ORB.get(), RenderType.cutout());
        });
    }

    private DeepSeaClient() {}
}
