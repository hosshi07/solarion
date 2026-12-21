package dev.solarion;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

import java.util.function.Supplier;
import java.util.function.UnaryOperator;

@Mod(Solarion.ID)
public final class Solarion {
    public static final String ID = "solarion";
    static final Logger LOGGER = LogUtils.getLogger();
    private static final InitialValues INITIAL = new InitialValues();

    public Solarion(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.SERVER, INITIAL.spec);
        PlayerSync.register();
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> sync(e));
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> sync(e));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> sync(e));
    }

    private static void sync(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerData data;
            try {
                data = get(player);
            } catch (IllegalArgumentException e) {
                LOGGER.error("Cannot read Solarion data for {}, leaving save untouched", player.getUUID(), e);
                return;
            }
            PlayerSync.send(player, data);
        }
    }

    // Forge copies PlayerPersisted to the replacement player on respawn.
    private static CompoundTag persisted(ServerPlayer player) {
        if (!player.server.isSameThread()) {
            throw new IllegalStateException("Solarion player data requires the server thread");
        }
        var root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) {
            root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    static PlayerData readOrCreate(CompoundTag persisted, Supplier<PlayerData> initial) {
        if (!persisted.contains(ID)) {
            var data = initial.get();
            persisted.put(ID, data.save());
            return data;
        }
        return PlayerData.load(persisted.getCompound(ID));
    }

    public static PlayerData get(ServerPlayer player) {
        return readOrCreate(persisted(player), INITIAL::create);
    }

    /** Call after server-side validation of a change. */
    public static void update(ServerPlayer player, UnaryOperator<PlayerData> change) {
        var next = change.apply(get(player));
        persisted(player).put(ID, next.save());
        PlayerSync.send(player, next);
    }
}
