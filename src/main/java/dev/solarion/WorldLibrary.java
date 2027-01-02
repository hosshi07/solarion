package dev.solarion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Registers the World Library (世界の図書館) blocks, Overworld feature, and final generation pass. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
final class WorldLibrary {
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, Solarion.ID);

    static void register(IEventBus bus) {
        WorldLibraryBlocks.register(bus);
        WorldLibraryEntities.register(bus);
        WorldLibraryWeapons.register(bus);
        WorldLibraryArsenal.register(bus);
        FEATURES.register("world_library", WorldLibraryFeature::new);
        FEATURES.register(bus);
    }

    @SubscribeEvent
    public static void freshChunk(ChunkEvent.Load event) {
        if (event.isNewChunk() && event.getLevel() instanceof ServerLevel w && w.dimension() == Level.OVERWORLD) {
            WorldLibraryFeature.finishGeneration(w,event.getChunk());
        }
    }
}
