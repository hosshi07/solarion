package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Content-side registration and one-time world population for Elisabeth's Castle Step 2. */
final class CastleMobs {
    static final CastleMobsRules.Settings CFG = CastleMobsRules.DATA;

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Solarion.ID);

    static final Map<String, RegistryObject<SoundEvent>> SOUND_MAP = new LinkedHashMap<>();
    private static final String[] CASTLE_SOUNDS = {
            "dark_knight_slash", "eima_dagger", "arcane_tome_cast",
            "agra_cast", "satarat_slash", "satarat_mirage",
            "guapal_scythe", "guapal_curse", "demon_slam", "castle_lieutenant_death",
            "elisabeth_blood_orb", "elisabeth_mist_vanish", "elisabeth_mist_appear",
            "elisabeth_red_devil_charge", "elisabeth_red_devil_throw", "elisabeth_red_devil_impact",
            "elisabeth_blood_sea", "elisabeth_vampire_sword_cast", "elisabeth_vampire_sword_fire",
            "elisabeth_apocalypse_deploy", "elisabeth_apocalypse_pillar",
            "demon_lord_spear_charge", "demon_lord_spear_throw", "demon_lord_spear_impale",
            "demon_lord_spear_drain", "demon_lord_spear_burst",
            "queens_rose_transform", "queens_rose_detransform"
    };

    // Regular Castle Mobs
    static final RegistryObject<EntityType<CastleMobEntities.DarkKnight>> DARK_KNIGHT = TYPES.register("dark_knight", () ->
            EntityType.Builder.of(CastleMobEntities.DarkKnight::new, MobCategory.MONSTER)
                    .sized(CFG.regular().get("dark_knight").width(), CFG.regular().get("dark_knight").height())
                    .build(HereticForest.id("dark_knight").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.Eima>> EIMA = TYPES.register("eima", () ->
            EntityType.Builder.of(CastleMobEntities.Eima::new, MobCategory.MONSTER)
                    .sized(CFG.regular().get("eima").width(), CFG.regular().get("eima").height())
                    .build(HereticForest.id("eima").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.ArcaneTome>> ARCANE_TOME = TYPES.register("arcane_tome", () ->
            EntityType.Builder.of(CastleMobEntities.ArcaneTome::new, MobCategory.MONSTER)
                    .sized(CFG.regular().get("arcane_tome").width(), CFG.regular().get("arcane_tome").height())
                    .build(HereticForest.id("arcane_tome").toString()));

    // 4 Direct Lieutenants
    static final RegistryObject<EntityType<CastleMobEntities.Agra>> AGRA = TYPES.register("agra", () ->
            EntityType.Builder.of(CastleMobEntities.Agra::new, MobCategory.MONSTER)
                    .sized(CFG.agra().width(), CFG.agra().height())
                    .build(HereticForest.id("agra").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.Satarat>> SATARAT = TYPES.register("satarat", () ->
            EntityType.Builder.of(CastleMobEntities.Satarat::new, MobCategory.MONSTER)
                    .sized(CFG.satarat().width(), CFG.satarat().height())
                    .build(HereticForest.id("satarat").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.SataratAlly>> SATARAT_ALLY = TYPES.register("satarat_ally", () ->
            EntityType.Builder.of(CastleMobEntities.SataratAlly::new, MobCategory.CREATURE)
                    .sized(CFG.satarat().width(), CFG.satarat().height())
                    .build(HereticForest.id("satarat_ally").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.AgraAlly>> AGRA_ALLY = TYPES.register("agra_ally", () ->
            EntityType.Builder.of(CastleMobEntities.AgraAlly::new, MobCategory.CREATURE)
                    .sized(CFG.agra().width(), CFG.agra().height())
                    .build(HereticForest.id("agra_ally").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.GuapalAlly>> GUAPAL_ALLY = TYPES.register("guapal_ally", () ->
            EntityType.Builder.of(CastleMobEntities.GuapalAlly::new, MobCategory.CREATURE)
                    .sized(CFG.guapal().width(), CFG.guapal().height())
                    .build(HereticForest.id("guapal_ally").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.AbyssalDemonAlly>> ABYSSAL_DEMON_ALLY = TYPES.register("abyssal_demon_ally", () ->
            EntityType.Builder.of(CastleMobEntities.AbyssalDemonAlly::new, MobCategory.CREATURE)
                    .sized(CFG.abyssalDemon().width(), CFG.abyssalDemon().height())
                    .build(HereticForest.id("abyssal_demon_ally").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.Guapal>> GUAPAL = TYPES.register("guapal", () ->
            EntityType.Builder.of(CastleMobEntities.Guapal::new, MobCategory.MONSTER)
                    .sized(CFG.guapal().width(), CFG.guapal().height())
                    .build(HereticForest.id("guapal").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.AbyssalDemon>> ABYSSAL_DEMON = TYPES.register("abyssal_demon", () ->
            EntityType.Builder.of(CastleMobEntities.AbyssalDemon::new, MobCategory.MONSTER)
                    .sized(CFG.abyssalDemon().width(), CFG.abyssalDemon().height())
                    .build(HereticForest.id("abyssal_demon").toString()));

    // Stage 3 (Part 1): Indestructible 3F Great Door & Queen Elisabeth (model only)
    static final RegistryObject<EntityType<CastleStage3.CastleGreatDoor>> GREAT_DOOR = TYPES.register("castle_great_door", () ->
            EntityType.Builder.<CastleStage3.CastleGreatDoor>of(CastleStage3.CastleGreatDoor::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .clientTrackingRange(128)
                    .updateInterval(2)
                    .fireImmune()
                    .build(HereticForest.id("castle_great_door").toString()));
    static final RegistryObject<EntityType<CastleStage3.Elisabeth>> ELISABETH = TYPES.register("elisabeth", () ->
            EntityType.Builder.of(CastleStage3.Elisabeth::new, MobCategory.MONSTER)
                    .sized(CFG.elisabeth().width(), CFG.elisabeth().height())
                    .clientTrackingRange(96)
                    .updateInterval(1)
                    .build(HereticForest.id("elisabeth").toString()));
    static final RegistryObject<EntityType<CastleStage3.ElisabethAlly>> ELISABETH_ALLY = TYPES.register("elisabeth_ally", () ->
            EntityType.Builder.of(CastleStage3.ElisabethAlly::new, MobCategory.CREATURE)
                    .sized(CFG.elisabeth().width(), CFG.elisabeth().height())
                    .clientTrackingRange(96)
                    .updateInterval(1)
                    .build(HereticForest.id("elisabeth_ally").toString()));

    // Castle Projectile
    static final RegistryObject<EntityType<CastleProjectile>> PROJECTILE = TYPES.register("castle_projectile", () ->
            EntityType.Builder.<CastleProjectile>of(CastleProjectile::new, MobCategory.MISC)
                    .sized(0.65f, 0.65f)
                    .clientTrackingRange(64)
                    .updateInterval(2)
                    .build(HereticForest.id("castle_projectile").toString()));

    // 4 Unbreakable Lieutenant Rewards
    static final RegistryObject<Item> AGRA_STAFF = ITEMS.register("agra_staff", CastleRewards.AgraStaffItem::new);
    static final RegistryObject<Item> SATARAT_BELL = ITEMS.register("satarat_bell", CastleRewards.SataratBellItem::new);
    static final RegistryObject<Item> GUAPAL_SCYTHE = ITEMS.register("guapal_scythe", CastleRewards.GuapalScytheItem::new);
    static final RegistryObject<Item> DEMON_HEART_GREATSWORD = ITEMS.register("demon_heart_greatsword",
            CastleRewards.DemonGreatswordItem::new);

    // Stage 3 Castle Regular Mob Drops
    static final RegistryObject<Item> DARK_KNIGHT_SWORD = ITEMS.register("dark_knight_sword",
            CastleRewards.DarkKnightSwordItem::new);
    static final RegistryObject<Item> TORN_GRIMOIRE = ITEMS.register("torn_grimoire",
            () -> new CastleRewards.CastleMaterialItem("tooltip.solarion.torn_grimoire"));
    static final RegistryObject<Item> VAMPIRE_FANG = ITEMS.register("vampire_fang",
            () -> new CastleRewards.CastleMaterialItem("tooltip.solarion.vampire_fang"));
    static final RegistryObject<Item> NOSFERATU_ORB = ITEMS.register("nosferatu_orb",
            () -> new CastleRewards.CastleMaterialItem("tooltip.solarion.nosferatu_orb",
                    net.minecraft.world.item.Rarity.RARE));
    static final RegistryObject<Item> KURENAI = ITEMS.register("kurenai", CastleRewards.KurenaiItem::new);
    static final RegistryObject<Item> RED_CRYSTAL = ITEMS.register("red_crystal", CastleRewards.RedCrystalItem::new);
    static final RegistryObject<Item> DEMON_GRIMOIRE = ITEMS.register("demon_grimoire", CastleRewards.DemonGrimoireItem::new);
    static final RegistryObject<Item> BELL_OF_MEMORIES = ITEMS.register("bell_of_memories", CastleRewards.BellOfMemoriesItem::new);
    static final RegistryObject<Item> NOSFERATU_PURE_BLOOD = ITEMS.register("nosferatu_pure_blood",
            () -> new CastleRewards.CastleMaterialItem("tooltip.solarion.nosferatu_pure_blood",
                    net.minecraft.world.item.Rarity.EPIC));
    static final RegistryObject<Item> WALPURGIS_NIGHT = ITEMS.register("walpurgis_night", CastleRewards.WalpurgisNightItem::new);
    static final RegistryObject<Item> QUEENS_COFFIN = ITEMS.register("queens_coffin", CastleRewards.QueensCoffinItem::new);

    // Vampire Fang High-Tier Equipment (Tokoyami Armor, Violet Lightning Grimoire, Fang Chalice)
    static final RegistryObject<Item> TOKOYAMI_CROWN = ITEMS.register("tokoyami_crown",
            () -> new CastleRewards.TokoyamiArmorItem(net.minecraft.world.item.ArmorItem.Type.HELMET));
    static final RegistryObject<Item> TOKOYAMI_COAT = ITEMS.register("tokoyami_coat",
            () -> new CastleRewards.TokoyamiArmorItem(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
    static final RegistryObject<Item> TOKOYAMI_GREAVES = ITEMS.register("tokoyami_greaves",
            () -> new CastleRewards.TokoyamiArmorItem(net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
    static final RegistryObject<Item> TOKOYAMI_BOOTS = ITEMS.register("tokoyami_boots",
            () -> new CastleRewards.TokoyamiArmorItem(net.minecraft.world.item.ArmorItem.Type.BOOTS));
    static final RegistryObject<Item> VIOLET_LIGHTNING_GRIMOIRE = ITEMS.register("violet_lightning_grimoire",
            CastleRewards.VioletLightningGrimoireItem::new);
    static final RegistryObject<Item> FANG_CHALICE = ITEMS.register("fang_chalice",
            CastleRewards.FangChaliceItem::new);

    // Stage 3 Queen Elisabeth Boss Rewards
    static final RegistryObject<Item> LUXURIOUS_WINGS = ITEMS.register("luxurious_wings",
            () -> new CastleRewards.CastleMaterialItem("tooltip.solarion.luxurious_wings",
                    net.minecraft.world.item.Rarity.EPIC));
    static final RegistryObject<Item> ELISABETH_HEART = ITEMS.register("elisabeth_heart",
            () -> new CastleRewards.CastleMaterialItem("tooltip.solarion.elisabeth_heart",
                    net.minecraft.world.item.Rarity.EPIC));
    static final RegistryObject<Item> DEMON_LORD_SPEAR = ITEMS.register("demon_lord_spear",
            CastleRewards.DemonLordSpearItem::new);
    static final RegistryObject<Item> QUEENS_ROSE = ITEMS.register("queens_rose",
            QueensRoseForm.QueensRoseItem::new);

    // Evolved Gothic Winged Attire (夜翼礼装) — Tokoyami Evolution using Luxurious Wings
    static final RegistryObject<Item> NOCTURNE_VEIL = ITEMS.register("nocturne_veil",
            () -> new CastleRewards.NocturneArmorItem(net.minecraft.world.item.ArmorItem.Type.HELMET));
    static final RegistryObject<Item> NOCTURNE_COAT = ITEMS.register("nocturne_coat",
            () -> new CastleRewards.NocturneArmorItem(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
    static final RegistryObject<Item> NOCTURNE_SLACKS = ITEMS.register("nocturne_slacks",
            () -> new CastleRewards.NocturneArmorItem(net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
    static final RegistryObject<Item> NOCTURNE_BOOTS = ITEMS.register("nocturne_boots",
            () -> new CastleRewards.NocturneArmorItem(net.minecraft.world.item.ArmorItem.Type.BOOTS));

    // Additional Luxurious Wings Rewards
    static final RegistryObject<Item> NIGHTWING_MANTLE = ITEMS.register("nightwing_mantle",
            CastleRewards.NightwingMantleItem::new);
    static final RegistryObject<Item> CRIMSON_WING_FAN = ITEMS.register("crimson_wing_fan",
            CastleRewards.CrimsonWingFanItem::new);

    static SoundEvent sound(String name) {
        return SOUND_MAP.get(name).get();
    }

    static void playSound(Entity source, String name) {
        source.level().playSound(null, source.getX(), source.getY(), source.getZ(), sound(name),
                source.getSoundSource(), MagicConfig.EFFECT_VOLUME.get().floatValue(), 1.0f);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(DARK_KNIGHT.get(), CastleMobEntities.DarkKnight.attributes());
        event.put(EIMA.get(), CastleMobEntities.Eima.attributes());
        event.put(ARCANE_TOME.get(), CastleMobEntities.ArcaneTome.attributes());
        event.put(AGRA.get(), CastleMobEntities.Agra.attributes());
        event.put(SATARAT.get(), CastleMobEntities.Satarat.attributes());
        event.put(SATARAT_ALLY.get(), CastleMobEntities.SataratAlly.attributes());
        event.put(AGRA_ALLY.get(), CastleMobEntities.AgraAlly.attributes());
        event.put(GUAPAL_ALLY.get(), CastleMobEntities.GuapalAlly.attributes());
        event.put(ABYSSAL_DEMON_ALLY.get(), CastleMobEntities.AbyssalDemonAlly.attributes());
        event.put(GUAPAL.get(), CastleMobEntities.Guapal.attributes());
        event.put(ABYSSAL_DEMON.get(), CastleMobEntities.AbyssalDemon.attributes());
        event.put(ELISABETH.get(), CastleStage3.Elisabeth.attributes());
        event.put(ELISABETH_ALLY.get(), CastleStage3.ElisabethAlly.attributes());
    }

    static void register(IEventBus bus) {
        for (String name : CASTLE_SOUNDS) {
            SOUND_MAP.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(HereticForest.id(name))));
        }
        ITEMS.register("dark_knight_spawn_egg", () -> new ForgeSpawnEggItem(DARK_KNIGHT, 0x16121C, 0xB81D3A, new Item.Properties()));
        ITEMS.register("eima_spawn_egg", () -> new ForgeSpawnEggItem(EIMA, 0x1C1722, 0xE6DDE4, new Item.Properties()));
        ITEMS.register("arcane_tome_spawn_egg", () -> new ForgeSpawnEggItem(ARCANE_TOME, 0x3A163D, 0xE8B949, new Item.Properties()));
        ITEMS.register("agra_spawn_egg", () -> new ForgeSpawnEggItem(AGRA, 0x26122B, 0xD92149, new Item.Properties()));
        ITEMS.register("satarat_spawn_egg", () -> new ForgeSpawnEggItem(SATARAT, 0x0C0A12, 0xFFE347, new Item.Properties()));
        ITEMS.register("guapal_spawn_egg", () -> new ForgeSpawnEggItem(GUAPAL, 0x0D0A14, 0xB24BF3, new Item.Properties()));
        ITEMS.register("abyssal_demon_spawn_egg", () -> new ForgeSpawnEggItem(ABYSSAL_DEMON, 0x1A080E, 0xFF3636, new Item.Properties()));
        ITEMS.register("elisabeth_spawn_egg", () -> new ForgeSpawnEggItem(ELISABETH, 0x180812, 0xE8EEF5, new Item.Properties()));
        SOUNDS.register(bus);
        TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener(CastleMobs::attributes);
    }

    /** Persistent castle cycle shared by all visitors to this dimension. */
    @Mod.EventBusSubscriber(modid = Solarion.ID)
    public static final class CastleContents extends SavedData {
        private static final ResourceLocation GALLERY_LOOT = HereticForest.id("chests/elisabeth_castle_gallery");
        private static final ResourceLocation SANCTUM_LOOT = HereticForest.id("chests/elisabeth_castle_sanctum");

        record Hall(String id, String role, int floor, int[] center, int[] bounds) {}
        record Marker(String id, int floor, String room, int[] pos) {}
        record Layout(int[] origin, int[] dims, List<Hall> lieutenantHalls, List<Marker> chests, List<Marker> mobZones) {}

        private static Layout cachedLayout;
        private boolean populated;
        private boolean defeated, legacy;
        private int cycle;
        private static final String CYCLE="solarion_castle_cycle";

        static CastleContents state(ServerLevel level){
            return level.getDataStorage().computeIfAbsent(CastleContents::new, CastleContents::new, "solarion_castle_stage2");
        }

        @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
        public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent event){
            if(event.getEntity() instanceof CastleStage3.Elisabeth queen && queen.level() instanceof ServerLevel level
                    && level.dimension()==Castle.KEY){
                var data=state(level);
                data.legacy=false;
                data.defeated=true;
                data.setDirty();
            }
        }

        @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent event){
            var mob=event.getEntity();
            if(mob.level() instanceof ServerLevel level && level.dimension()==Castle.KEY && isRegularCastleMob(mob)
                    && level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)
                    && state(level).defeated && level.random.nextDouble()<Castle.CFG.returnChance()){
                event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(level,mob.getX(),mob.getY(),mob.getZ(),
                        Castle.RETURN_SEAL.get().getDefaultInstance()));
            }
        }

        private static boolean resident(Entity e){
            return isRegularCastleMob(e) || e instanceof CastleMobEntities.Agra || e instanceof CastleMobEntities.Satarat
                    || e instanceof CastleMobEntities.Guapal || e instanceof CastleMobEntities.AbyssalDemon
                    || e instanceof CastleStage3.Elisabeth || e instanceof CastleStage3.CastleGreatDoor;
        }

        // Previously unloaded patrols and lieutenants must not reappear beside a fresh population.
        @SubscribeEvent public static void join(net.minecraftforge.event.entity.EntityJoinLevelEvent event){
            if(!(event.getLevel() instanceof ServerLevel level) || level.dimension()!=Castle.KEY || !resident(event.getEntity())) return;
            int cycle=state(level).cycle;
            var tag=event.getEntity().getPersistentData();
            if(event.loadedFromDisk() && tag.getInt(CYCLE)!=cycle) event.setCanceled(true);
            else tag.putInt(CYCLE,cycle);
        }

        static boolean rebuild(ServerLevel level){
            if(level.dimension()!=Castle.KEY) return false;
            var data=state(level);
            if(!data.populated || !data.defeated) return false;
            var entrance=Castle.CFG.entrance();
            if(!level.getEntitiesOfClass(CastleStage3.Elisabeth.class,
                    new net.minecraft.world.phys.AABB(-48,60,-10,48,135,112),Entity::isAlive).isEmpty()) return false;
            for(var player:level.players()) player.closeContainer();
            if(!Castle.Built.place(level)) return false;
            CastleStage3.resetCastleEffects();
            data.defeated=false;
            data.cycle++;
            data.needsRegularReset=false;
            data.setDirty();
            var old=new java.util.ArrayList<Entity>();
            for(var e:level.getAllEntities()) if(resident(e) || e instanceof CastleProjectile) old.add(e);
            old.forEach(Entity::discard);
            for(var player:level.players()){
                player.stopRiding();
                player.teleportTo(entrance.getX()+.5,entrance.getY(),entrance.getZ()+.5);
                player.fallDistance=0;
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.solarion.queen_returned"),true);
            }
            populate(level);
            ensureStage3DoorAndQueen(level);
            return true;
        }

        private boolean occupied;
        private boolean needsRegularReset;
        private boolean stage3DoorAndQueenPlaced;

        private static Layout layout() {
            if (cachedLayout == null) cachedLayout = FormDefinitions.read("/solarion-castle-layout.json", Layout.class);
            return cachedLayout;
        }

        CastleContents() {}
        CastleContents(CompoundTag tag) {
            legacy=!tag.contains("queenDefeated") && tag.getBoolean("stage3DoorAndQueenPlaced");
            defeated=tag.getBoolean("queenDefeated");
            cycle=tag.getInt("cycle");
            populated = tag.getBoolean("populated");
            occupied = tag.getBoolean("occupied");
            needsRegularReset = tag.getBoolean("needsRegularReset");
            stage3DoorAndQueenPlaced = tag.getBoolean("stage3DoorAndQueenPlaced");
        }

        @Override public CompoundTag save(CompoundTag tag) {
            if(!legacy || defeated) tag.putBoolean("queenDefeated",defeated);
            tag.putInt("cycle",cycle);
            tag.putBoolean("populated", populated);
            tag.putBoolean("occupied", occupied);
            tag.putBoolean("needsRegularReset", needsRegularReset);
            tag.putBoolean("stage3DoorAndQueenPlaced", stage3DoorAndQueenPlaced);
            return tag;
        }

        private static void markEmptyIfLast(ServerLevel castleLevel, net.minecraft.world.entity.player.Player leaving) {
            if (castleLevel == null || castleLevel.dimension() != Castle.KEY) return;
            boolean othersPresent = castleLevel.players().stream().anyMatch(other -> other != leaving);
            if (othersPresent) return;
            var data = castleLevel.getDataStorage().get(CastleContents::new, "solarion_castle_stage2");
            if (data != null && data.populated) {
                data.occupied = false;
                data.needsRegularReset = true;
                data.setDirty();
            }
        }

        @SubscribeEvent public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
            if (event.getFrom() != Castle.KEY) return;
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
                markEmptyIfLast(sp.server.getLevel(Castle.KEY), sp);
            }
        }

        @SubscribeEvent public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
            if (event.getEntity().level().dimension() != Castle.KEY) return;
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
                markEmptyIfLast(sp.serverLevel(), sp);
            }
        }

        @SubscribeEvent public static void onLevelTick(TickEvent.LevelTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
            if (level.dimension() != Castle.KEY) return;
            if (level.players().isEmpty()) {
                var existing = level.getDataStorage().get(CastleContents::new, "solarion_castle_stage2");
                if (existing != null && existing.populated && existing.occupied) {
                    existing.occupied = false;
                    existing.needsRegularReset = true;
                    existing.setDirty();
                }
                return;
            }
            // Wait until Castle.Built has placed the castle floor at arrival column (0, 64, 0)
            if (level.isEmptyBlock(new BlockPos(0, 64, 0))) return;
            var data = level.getDataStorage().computeIfAbsent(CastleContents::new, CastleContents::new, "solarion_castle_stage2");
            // Old saves predate the castle flag. Only migrate with both a kill record
            // and a loaded throne room, never infer a victory from an unloaded boss.
            if(data.legacy && level.getGameTime()%20==0 && level.isPositionEntityTicking(new BlockPos(0,95,94))
                    && level.players().stream().anyMatch(player->player.getStats().getValue(
                        net.minecraft.stats.Stats.ENTITY_KILLED.get(ELISABETH.get()))>0)){
                data.legacy=false;
                if(level.getEntitiesOfClass(CastleStage3.Elisabeth.class,new net.minecraft.world.phys.AABB(
                        -48,60,-10,48,135,112),Entity::isAlive).isEmpty()) data.defeated=true;
                data.setDirty();
            }
            if (!data.populated) {
                populate(level);
                ensureStage3DoorAndQueen(level);
                data.populated = true;
                data.occupied = true;
                data.needsRegularReset = false;
                data.stage3DoorAndQueenPlaced = true;
                data.setDirty();
                return;
            }
            if (!data.stage3DoorAndQueenPlaced) {
                ensureStage3DoorAndQueen(level);
                data.stage3DoorAndQueenPlaced = true;
                data.setDirty();
            }
            if (data.needsRegularReset) {
                reviveRegularPatrols(level);
                data.needsRegularReset = false;
                data.occupied = true;
                data.setDirty();
            } else if (!data.occupied) {
                data.occupied = true;
                data.setDirty();
            }
            if (level.getGameTime() % CFG.respawn().intervalTicks() == 0) {
                tickRespawn(level);
            }
        }

        private static boolean isRegularCastleMob(Entity e) {
            return e instanceof CastleMobEntities.DarkKnight
                    || e instanceof CastleMobEntities.Eima
                    || e instanceof CastleMobEntities.ArcaneTome
                    || e.getType() == HereticForest.MOBS.get("vampire").get();
        }

        private static void tickRespawn(ServerLevel level) {
            if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return;
            var players = level.players().stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
            if (players.isEmpty()) return;
            var layout = layout();
            var rc = CFG.respawn();
            var origin = layout.origin();
            var dims = layout.dims();
            var castleBox = new net.minecraft.world.phys.AABB(
                    origin[0], origin[1], origin[2],
                    origin[0] + dims[0], origin[1] + dims[1], origin[2] + dims[2]);
            int total = level.getEntitiesOfClass(Mob.class, castleBox, m -> m.isAlive() && isRegularCastleMob(m)).size();
            if (total >= rc.maxRegularMobs()) return;

            var zones = new java.util.ArrayList<>(layout.mobZones());
            java.util.Collections.shuffle(zones, new java.util.Random(level.random.nextLong()));
            double minSq = rc.minPlayerDistance() * rc.minPlayerDistance();
            double maxSq = rc.maxPlayerDistance() * rc.maxPlayerDistance();
            int spawned = 0;

            for (var z : zones) {
                if (spawned >= rc.spawnsPerCycle() || total >= rc.maxRegularMobs()) break;
                double zx = z.pos()[0] + 0.5;
                double zy = z.pos()[1];
                double zz = z.pos()[2] + 0.5;
                double nearestSq = Double.MAX_VALUE;
                for (var p : players) {
                    nearestSq = Math.min(nearestSq, p.distanceToSqr(zx, zy, zz));
                }
                if (nearestSq < minSq || nearestSq > maxSq) continue;

                double r = rc.zoneCheckRadius();
                var zoneBox = new net.minecraft.world.phys.AABB(zx - r, zy - 4.0, zz - r, zx + r, zy + 5.0, zz + r);
                int local = level.getEntitiesOfClass(Mob.class, zoneBox, m -> m.isAlive() && isRegularCastleMob(m)).size();
                if (local >= rc.perZoneCap()) continue;

                var type = pickZoneMob(z.id(), level.random);
                double ox = (level.random.nextDouble() - 0.5) * 3.0;
                double oz = (level.random.nextDouble() - 0.5) * 3.0;
                double sy = type == ARCANE_TOME.get() ? zy + 1.3 : zy;
                var feetPos = BlockPos.containing(zx + ox, sy, zz + oz);
                if (!level.getBlockState(feetPos).getCollisionShape(level, feetPos).isEmpty()
                        || !level.getBlockState(feetPos.above()).getCollisionShape(level, feetPos.above()).isEmpty()) {
                    ox = 0.0;
                    oz = 0.0;
                    feetPos = BlockPos.containing(zx, sy, zz);
                    if (!level.getBlockState(feetPos).getCollisionShape(level, feetPos).isEmpty()) continue;
                }
                spawnPatrol(level, type, zx + ox, sy, zz + oz);
                spawned++;
                total++;
            }
        }

        private static EntityType<? extends Mob> pickZoneMob(String zoneId, net.minecraft.util.RandomSource random) {
            return switch (zoneId) {
                case "nave_south" -> random.nextBoolean() ? DARK_KNIGHT.get() : EIMA.get();
                case "nave_north" -> switch (random.nextInt(3)) {
                    case 0 -> DARK_KNIGHT.get();
                    case 1 -> ARCANE_TOME.get();
                    default -> HereticForest.MOBS.get("vampire").get();
                };
                case "west_cloister_1f" -> random.nextBoolean() ? ARCANE_TOME.get() : EIMA.get();
                case "east_cloister_1f" -> random.nextBoolean() ? EIMA.get() : HereticForest.MOBS.get("vampire").get();
                case "crypt_west" -> random.nextBoolean() ? DARK_KNIGHT.get() : HereticForest.MOBS.get("vampire").get();
                case "crypt_east" -> random.nextBoolean() ? DARK_KNIGHT.get() : ARCANE_TOME.get();
                case "gallery_west" -> random.nextBoolean() ? EIMA.get() : ARCANE_TOME.get();
                case "gallery_east" -> random.nextBoolean() ? DARK_KNIGHT.get() : HereticForest.MOBS.get("vampire").get();
                default -> DARK_KNIGHT.get();
            };
        }

        private record PatrolEntry(EntityType<? extends Mob> type, double dx, double dy, double dz) {}

        private static List<PatrolEntry> zoneRoster(String zoneId) {
            return switch (zoneId) {
                case "nave_south" -> List.of(
                        new PatrolEntry(DARK_KNIGHT.get(), -2.0, 0.0, 0.0),
                        new PatrolEntry(EIMA.get(), 2.0, 0.0, 0.0));
                case "nave_north" -> List.of(
                        new PatrolEntry(DARK_KNIGHT.get(), 2.0, 0.0, 0.0),
                        new PatrolEntry(ARCANE_TOME.get(), -2.0, 1.3, 0.0),
                        new PatrolEntry(HereticForest.MOBS.get("vampire").get(), 0.0, 0.0, 2.0));
                case "west_cloister_1f" -> List.of(
                        new PatrolEntry(ARCANE_TOME.get(), 0.0, 1.3, -1.5),
                        new PatrolEntry(EIMA.get(), 0.0, 0.0, 1.5));
                case "east_cloister_1f" -> List.of(
                        new PatrolEntry(EIMA.get(), -1.0, 0.0, 0.0),
                        new PatrolEntry(HereticForest.MOBS.get("vampire").get(), 1.0, 0.0, 1.2));
                case "crypt_west" -> List.of(
                        new PatrolEntry(DARK_KNIGHT.get(), 0.0, 0.0, 0.0),
                        new PatrolEntry(HereticForest.MOBS.get("vampire").get(), 2.0, 0.0, 1.5));
                case "crypt_east" -> List.of(
                        new PatrolEntry(DARK_KNIGHT.get(), 0.0, 0.0, 0.0),
                        new PatrolEntry(ARCANE_TOME.get(), -2.0, 1.3, 1.5));
                case "gallery_west" -> List.of(
                        new PatrolEntry(EIMA.get(), 0.0, 0.0, -2.0),
                        new PatrolEntry(ARCANE_TOME.get(), 0.0, 1.3, 2.0));
                case "gallery_east" -> List.of(
                        new PatrolEntry(DARK_KNIGHT.get(), 0.0, 0.0, -2.0),
                        new PatrolEntry(HereticForest.MOBS.get("vampire").get(), 0.0, 0.0, 2.0));
                default -> List.of(new PatrolEntry(DARK_KNIGHT.get(), 0.0, 0.0, 0.0));
            };
        }

        private static void reviveRegularPatrols(ServerLevel level) {
            if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return;
            var layout = layout();
            var rc = CFG.respawn();
            var origin = layout.origin();
            var dims = layout.dims();
            var castleBox = new net.minecraft.world.phys.AABB(
                    origin[0], origin[1], origin[2],
                    origin[0] + dims[0], origin[1] + dims[1], origin[2] + dims[2]);
            int total = level.getEntitiesOfClass(Mob.class, castleBox, m -> m.isAlive() && isRegularCastleMob(m)).size();
            int revived = 0;
            for (var z : layout.mobZones()) {
                if (total >= rc.maxRegularMobs()) break;
                double bx = z.pos()[0] + 0.5;
                double by = z.pos()[1];
                double bz = z.pos()[2] + 0.5;
                double r = rc.zoneCheckRadius();
                var zoneBox = new net.minecraft.world.phys.AABB(bx - r, by - 4.0, bz - r, bx + r, by + 5.0, bz + r);
                int local = level.getEntitiesOfClass(Mob.class, zoneBox, m -> m.isAlive() && isRegularCastleMob(m)).size();
                var roster = zoneRoster(z.id());
                int missing = Math.min(roster.size() - local, rc.maxRegularMobs() - total);
                for (int i = 0; i < missing; i++) {
                    var entry = roster.get((local + i) % roster.size());
                    spawnPatrol(level, entry.type(), bx + entry.dx(), by + entry.dy(), bz + entry.dz());
                    revived++;
                    total++;
                }
            }
            if (revived > 0) {
                Solarion.LOGGER.info("Revived {} regular castle patrol mobs on re-entry to Elisabeth's Castle.", revived);
            }
        }

        private static void populate(ServerLevel level) {
            var layout = layout();

            // 1. Place 8 treasure chests on top of the 8 royal_pedestals (facing toward room center)
            for (var c : layout.chests()) {
                var chestPos = new BlockPos(c.pos()[0], c.pos()[1] + 1, c.pos()[2]);
                Direction facing = chestPos.getX() < -20 ? Direction.EAST
                        : chestPos.getX() > 20 ? Direction.WEST
                        : chestPos.getZ() < 45 ? Direction.SOUTH : Direction.NORTH;
                level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 3);
                if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity be) {
                    boolean sanctum = c.room().equals("staff_scriptorium") || c.room().equals("feline_menagerie")
                            || c.room().equals("reaper_ossuary") || c.room().equals("demon_crucible");
                    be.clearContent();
                    be.setLootTable(sanctum ? SANCTUM_LOOT : GALLERY_LOOT, level.random.nextLong());
                    be.setChanged();
                }
            }

            // 2. Spawn 4 Direct Lieutenants inside their halls
            for (var h : layout.lieutenantHalls()) {
                Mob boss = switch (h.role()) {
                    case "staff_mage" -> AGRA.get().create(level);
                    case "feline" -> SATARAT.get().create(level);
                    case "scythe_reaper" -> GUAPAL.get().create(level);
                    case "great_demon" -> ABYSSAL_DEMON.get().create(level);
                    default -> null;
                };
                if (boss != null) {
                    double y = h.center()[1] + (boss instanceof CastleMobEntities.Guapal ? 1.2 : 0.0);
                    boss.moveTo(h.center()[0] + 0.5, y, h.center()[2] + 0.5, 0f, 0f);
                    boss.setPersistenceRequired();
                    level.addFreshEntity(boss);
                }
            }

            // 3. Spawn regular castle patrols (existing Vampire + 3 new Gothic castle mobs) across all 8 mobZones
            for (var z : layout.mobZones()) {
                double bx = z.pos()[0] + 0.5;
                double by = z.pos()[1];
                double bz = z.pos()[2] + 0.5;
                for (var entry : zoneRoster(z.id())) {
                    spawnPatrol(level, entry.type(), bx + entry.dx(), by + entry.dy(), bz + entry.dz());
                }
            }
            Solarion.LOGGER.info("Populated Elisabeth's Castle Stage 2: 8 chests, 4 lieutenants, and 8 patrol zones.");
        }

        /** Idempotently places the 3F Great Door and Queen Elisabeth without touching chests or lieutenants. */
        private static void ensureStage3DoorAndQueen(ServerLevel level) {
            var doorCenter = new BlockPos(0, CastleStage3.DOOR_BASE_Y, CastleStage3.DOOR_Z);
            var existingDoors = level.getEntitiesOfClass(CastleStage3.CastleGreatDoor.class,
                    new net.minecraft.world.phys.AABB(doorCenter).inflate(4.0));
            if (existingDoors.isEmpty()) {
                CastleStage3.clearArchToAir(level);
                var door = GREAT_DOOR.get().create(level);
                if (door != null) {
                    door.moveTo(0.5, CastleStage3.DOOR_BASE_Y, CastleStage3.DOOR_Z + 0.5, 0f, 0f);
                    level.addFreshEntity(door);
                    door.placeBarriers(level);
                }
            }

            var throneBox = new net.minecraft.world.phys.AABB(-16, 92, 62, 16, 114, 102);
            var existingQueens = level.getEntitiesOfClass(CastleStage3.Elisabeth.class, throneBox);
            if (existingQueens.isEmpty()) {
                var queen = ELISABETH.get().create(level);
                if (queen != null) {
                    queen.moveTo(0.5, 95.0, 94.5, 180f, 0f);
                    queen.setYHeadRot(180f);
                    queen.setYBodyRot(180f);
                    queen.setPersistenceRequired();
                    level.addFreshEntity(queen);
                }
            }
            Solarion.LOGGER.info("Ensured Elisabeth's Castle Stage 3 (Part 1): 3F Great Door and Queen Elisabeth.");
        }

        private static void spawnPatrol(ServerLevel level, EntityType<? extends Mob> type, double x, double y, double z) {
            var mob = type.create(level);
            if (mob == null) return;
            mob.moveTo(x, y, z, level.random.nextFloat() * 360f, 0f);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
        }
    }
}
