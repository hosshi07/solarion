package dev.solarion;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static dev.solarion.MagicConfig.*;

final class Magic {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Solarion.ID);
    static final RegistryObject<Item> PEARL = ITEMS.register("tide_pearl",()->new Item(new Item.Properties()));
    static final RegistryObject<Item> ELIXIR = ITEMS.register("tide_elixir",Underwater.Elixir::new);
    static final RegistryObject<Item> HELM = ITEMS.register("tide_helm",()->new Underwater.TideArmor(net.minecraft.world.item.ArmorItem.Type.HELMET));
    static final RegistryObject<Item> MAIL = ITEMS.register("tide_mail",()->new Underwater.TideArmor(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
    static final RegistryObject<Item> LEGS = ITEMS.register("tide_leggings",()->new Underwater.TideArmor(net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
    static final RegistryObject<Item> FINS = ITEMS.register("tide_fins",()->new Underwater.TideArmor(net.minecraft.world.item.ArmorItem.Type.BOOTS));
    static final RegistryObject<Item> TIDE_BLADE = ITEMS.register("tide_blade",Underwater::blade);
    static final RegistryObject<Item> SUBMARINE = ITEMS.register("submarine",Submarine.Kit::new);
    static final RegistryObject<EntityType<Submarine>> SHIP = ENTITIES.register("submarine", () ->
            EntityType.Builder.<Submarine>of(Submarine::new,MobCategory.MISC).sized(3.2f,2.35f)
                    .updateInterval(1).clientTrackingRange(10).noSummon().build("solarion:submarine"));
    static final RegistryObject<Item> IRON_KATANA = ITEMS.register("iron_katana",
            () -> new Katana(KatanaRules.IRON, new HorizontalFlash()));
    static final RegistryObject<Item> TRADE_BOOK = ITEMS.register("trade_recipe_book",TradeCatalog.Book::new);
    static final RegistryObject<Item> MANTLE = ITEMS.register("star_mantle", StarMantle::new);
    static final RegistryObject<Item> DEBUG_MAX = ITEMS.register("debug_max",()->new DebugAccess(DebugAccess.Mode.MAX));
    static final RegistryObject<Item> DEBUG_AFFINITY = ITEMS.register("debug_affinity",()->new DebugAccess(DebugAccess.Mode.AFFINITY));
    static final RegistryObject<Item> DEBUG_WARP = ITEMS.register("debug_warp",()->new DebugAccess(DebugAccess.Mode.WARP));
    static final RegistryObject<Item> DEBUG_WAND = ITEMS.register("debug_wand",DebugItems.Wand::new);
    static final RegistryObject<Item> DEBUG_JOURNAL = ITEMS.register("debug_journal",DebugJournal::new);
    static final RegistryObject<Item> DEBUG_CORE = ITEMS.register("debug_core",DebugItems.Core::new);
    static final RegistryObject<Item> WAND = ITEMS.register("butterfly_wand", ButterflyWand::new);
    static final RegistryObject<EntityType<Anna>> ANNA = ENTITIES.register("anna", () ->
            EntityType.Builder.<Anna>of(Anna::new, MobCategory.MISC).sized(.75f, .65f)
                    .updateInterval(1).noSave().noSummon().fireImmune().build("solarion:anna"));
    static RegistryObject<SoundEvent> bladeSound(String id) {
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(Meadow.id(id)));
    }
    static final RegistryObject<SoundEvent> DRAW = bladeSound("katana_draw"), CUT = bladeSound("katana_cut"),
            SHEATHE = bladeSound("katana_sheathe"), CHARGE = bladeSound("katana_charge"),
            FLASH = bladeSound("katana_flash"), HIT = bladeSound("katana_hit");
    static final RegistryObject<SoundEvent> LEVEL_UP = SOUNDS.register("level_up", () ->
            SoundEvent.createVariableRangeEvent(Meadow.id("level_up")));
    private static final RegistryObject<SoundEvent> SWITCH = SOUNDS.register("switch", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Solarion.ID, "switch")));
    private static final Map<UUID, Anna> GUIDES = new HashMap<>();

    static void register(IEventBus bus) {
        SubModules.register(ITEMS);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        MinecraftForge.EVENT_BUS.addListener(Magic::tick);
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) removeGuide(player);
        });
    }

    static void removeGuide(ServerPlayer player) {
        var old = GUIDES.remove(player.getUUID());
        if (old != null) old.discard();
    }

    static void join(ServerPlayer player) {
        removeGuide(player);
        var state = MagicState.get(player);
        state.commit(player);
        PlayerSync.target(player, Marking.View.NONE);
        if (!player.isSpectator()) summon(player);
    }

    static Anna guide(ServerPlayer player) {
        return GUIDES.get(player.getUUID());
    }

    private static void summon(ServerPlayer player) {
        var anna = new Anna(ANNA.get(), player.level());
        anna.placeNear(player);
        if (player.serverLevel().addFreshEntity(anna)) GUIDES.put(player.getUUID(), anna);
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        var anna = guide(player);
        if (anna != null) anna.marking.tick(player, anna);
        if (!player.isAlive() || player.isSpectator()) return;
        boolean check = player.tickCount % CHECK_TICKS.get() == 0;
        boolean regen = REGEN_AMOUNT.get() > 0 && player.tickCount % REGEN_TICKS.get() == 0;
        if (anna == null || anna.isRemoved() || anna.level() != player.level()) {
            removeGuide(player);
            summon(player);
            return;
        }
        anna.follow(player);
        if (!check && !regen) return;
        var state = MagicState.get(player);
        if (check && state.guided()) anna.warn(player);
        if (regen && !DeepPressure.exposed(player)) {
            int capacity = MagicState.capacity(player);
            int gain = Passives.increased(Solarion.persisted(player),"solarion_regen",REGEN_AMOUNT.get(),Growth.Node.REGEN.value(Solarion.get(player)));
            gain = Passives.increased(Solarion.persisted(player),"solarion_forge_regen",gain,(int)Math.round(100*ForgeGear.worn(player,"regen")));
            gain = CastleRewards.scaleManaRegen(player, gain);
            gain = WorldLibraryArsenal.scaleManaRegen(player, gain);
            if (state.mana() < capacity) state.recharge(gain, capacity).commit(player);
        }
    }

    static boolean holding(Player player) {
        return player.isHolding(WAND.get()) || SpellWand.held(player)!=null;
    }

    static void cycle(ServerPlayer player, boolean previous) {
        if (!player.isAlive() || player.isSpectator() || Form.active(player) || !holding(player)) return;
        var state = MagicState.get(player);
        if (!state.guided()) return;
        var wand=SpellWand.held(player);
        if(wand!=null){wand.cycle(player,previous);return;}
        var next = state.cycle(previous).onSwitch(player);
        next.commit(player);
        switched(player,next.selected().title());
    }

    static void switched(ServerPlayer player,Component title) {
        player.playNotifySound(SWITCH.get(), SoundSource.PLAYERS, VOLUME.get().floatValue(), PITCH.get().floatValue());
        player.displayClientMessage(Component.translatable("message.solarion.switched", title), true);
    }
}
