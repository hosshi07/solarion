package dev.solarion;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

final class PlayerSync {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(Solarion.ID, "player"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    static void register() {
        CHANNEL.messageBuilder(PlayerData.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((data, buf) -> buf.writeNbt(data.save()))
                .decoder(buf -> PlayerData.load(buf.readNbt()))
                .consumerMainThread((data, context) -> ClientPlayerData.receive(data))
                .add();
    }

    static void send(ServerPlayer player, PlayerData data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), data);
        Solarion.LOGGER.debug("Sent Solarion snapshot to {}: {}", player.getUUID(), data);
    }
}
