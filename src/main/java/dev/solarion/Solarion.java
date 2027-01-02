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
        context.registerConfig(ModConfig.Type.CLIENT, PadConfig.SPEC, "solarion-controller.toml");
        context.registerConfig(ModConfig.Type.CLIENT, ViewPreferences.SPEC, "solarion-view.toml");
        context.registerConfig(ModConfig.Type.SERVER, INITIAL.spec);
        context.registerConfig(ModConfig.Type.SERVER, MagicConfig.SPEC, "solarion-magic.toml");
        context.registerConfig(ModConfig.Type.SERVER, GrowthConfig.SPEC, "solarion-growth.toml");
        context.registerConfig(ModConfig.Type.SERVER, FormConfig.SPEC, "solarion-form.toml");
        VolcanoForge.register(context.getModEventBus());
        WorldLibrary.register(context.getModEventBus());
        DeepSeaBlocks.register(context.getModEventBus());
        DeepSeaEntities.register(context.getModEventBus());
        Progression.register(context.getModEventBus());
        StoneCave.register(context.getModEventBus());
        Meadow.register(context.getModEventBus());
        Castle.register(context.getModEventBus());
        PocketSpace.register(context.getModEventBus());
        HereticForest.register(context.getModEventBus());
        AstralCavern.register(context.getModEventBus());
        LawTempleContent.register(context.getModEventBus());
        ShrineDungeon.register(context.getModEventBus());
        TradeTownContent.register(context.getModEventBus());
        Magic.register(context.getModEventBus());
        BranchRuntime.EFFECTS.register(context.getModEventBus());
        FormDefinitions.registerBuiltins();
        ShrineFoxForm.register();
        FormSummon.register(context.getModEventBus());
        Content.register(context.getModEventBus());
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
                data = base(player);
            } catch (IllegalArgumentException e) {
                LOGGER.error("Cannot read Solarion data for {}, leaving save untouched", player.getUUID(), e);
                return;
            }
            Encounters.syncAbyssVictory(player);
            int cap=Encounters.cap(player);
            var bounded=data.limitBank(cap,GrowthConfig.XP.get());
            if(bounded!=data)persisted(player).putLong("solarionXpBeforeLimit",data.experience());
            var advanced = GrowthConfig.advance(GrowthConfig.rules().migrate(bounded), cap);
            if (advanced != data) persisted(player).put(ID, advanced.save());
            Progression.migrate(player, advanced);
            advanced=DebugAccess.display(player,advanced);
            if(event instanceof PlayerEvent.PlayerLoggedInEvent) Growth.loginHealth(player,advanced);
            else Growth.applyHealth(player, advanced);
            Passives.refresh(player,advanced);
            PlayerSync.send(player, advanced);
            Survey.reset(player);
            Magic.join(player);
            PlayerSync.spells(player);
            Navigation.welcome(player);
            if (!(event instanceof PlayerEvent.PlayerChangedDimensionEvent)) CraftJournal.join(player);
            GuardianRewards.join(player);
            GolemRewards.join(player);
            Evolution.sync(player);
        }
    }

    // Forge copies PlayerPersisted to the replacement player on respawn.
    static CompoundTag persisted(ServerPlayer player) {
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

    static PlayerData startingRanks() { return INITIAL.create(); }

    public static PlayerData get(ServerPlayer player) {
        return DebugAccess.display(player,base(player));
    }

    static PlayerData base(ServerPlayer player) {
        return readOrCreate(persisted(player), INITIAL::create);
    }

    /** Call after server-side validation of a change. */
    public static void update(ServerPlayer player, UnaryOperator<PlayerData> change) {
        var old = base(player);
        var next = change.apply(old);
        if (next == old) return;
        if (next.experience() > old.experience()) {
            int cap=Encounters.cap(player);
            next=GrowthConfig.advance(next.limitBank(cap,GrowthConfig.XP.get()),cap);
        }
        Progression.track(player, old, next);
        persisted(player).put(ID, next.save());
        if(AffinityScaling.points(next, PlayerData.Affinity.SPACE)>AffinityScaling.points(old, PlayerData.Affinity.SPACE)) PocketSpace.growInside(player);
        boolean evolved = !next.evolutions().equals(old.evolutions());
        if (evolved) Evolution.sync(player);
        if (evolved || next.hp() != old.hp()) Growth.applyHealth(player, DebugAccess.display(player,next));
        if (evolved || next.mp() != old.mp()) MagicState.get(player).commit(player);
        next=DebugAccess.display(player,next);
        Passives.refresh(player,next);
        PlayerSync.send(player, next);
        if (next.level() > old.level())
            player.playNotifySound(Magic.LEVEL_UP.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);
        var anna = Magic.guide(player);
        if (anna != null) anna.refresh(next);
        if (next.evolutions().size() > old.evolutions().size() && MagicState.get(player).guided())
            Guide.say(player, "evolved");
    }
}
