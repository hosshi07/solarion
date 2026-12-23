package dev.solarion;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
public final class ClientPlayerData {
    private static PlayerData current;
    static MagicState.Display magic;

    public static Optional<PlayerData> current() {
        return Optional.ofNullable(current);
    }

    static void receive(PlayerData data) {
        current = data;
        Solarion.LOGGER.debug("Received Solarion snapshot: {}", data);
    }

    static void journal(net.minecraft.nbt.CompoundTag recipes) {
        PinnedRecipes.update(recipes);
        if (net.minecraft.client.Minecraft.getInstance().screen instanceof GuideScreen screen)
            screen.journal(recipes);
    }

    static void openGuide(net.minecraft.nbt.CompoundTag book) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && mc.screen == null) mc.setScreen(new GuideScreen(book));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        current = null;
        magic = null;
        PinnedRecipes.clear();
    }
}
