package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.google.gson.Gson;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/** Law Temple content registration, externalized stats, temple spawner, and Order equipment. */
final class LawTempleContent {
    record SpawnerCfg(int intervalTicks, int activeRange, int archangelRespawnTicks, int ambientSigilTicks,
                      int ambientRange, int judgmentIslandMax, int purificationIslandMax, int guardianIslandMax,
                      int angelRespawnTicks, int combatKills, int runeDistance, List<String> runeOrder,
                      double tether, int trialRange, int spawnRadius) {}
    record JudgmentCfg(double hp, double armor, double speed, double attackDamage, double lungeDamage,
                       int lungeCooldownTicks, double lungeSpeed, double minRange, double maxRange, double hitRange, float width, float height, float scale,
                       double knockbackResistance) {}
    record PrayerCfg(double hp, double armor, double speed, double orbDamage, double orbSpeed, int orbCount,
                     double orbSpreadDeg, int castCooldownTicks, double preferredRange, double castRange, float width, float height,
                     float scale, double knockbackResistance) {}
    record SupportCfg(double hp, double armor, double speed, double healAmount, double healRadius,
                      int healCooldownTicks, int orbCooldownTicks, double orbRange, double orbDamage, double orbSpeed, float width, float height,
                      float scale, double knockbackResistance) {}
    record GuardianCfg(double hp, double armor, double speed, double attackDamage, int bashCooldownTicks,
                       double bashKnockback, double bashRange, double bashMultiplier, double guardFrontReduction, float width, float height,
                       float scale, double knockbackResistance) {}
    record ArchangelCfg(double hp, double armor, double speed, double cleaveDamage, double cleaveWaveDamage,
                        double cleaveWaveRange, int cleaveCooldownTicks, double orbDamage, int orbCount,
                        double orbSpreadDeg, int orbCooldownTicks, double pillarDamage, double pillarRadius,
                        int pillarCount, int pillarWarningTicks, int pillarCooldownTicks, double phaseThreshold, int extraPillars,
                        double pillarRate, double orbRate, double cleaveRate, double orbSpeed,
                        double pillarRange, double orbRange, double cleaveRange, double waveSpeed, double waveAngle, float width, float height,
                        float scale, double knockbackResistance) {}
    record SwordCfg(double meleeDamage, double attackSpeed, double sweepReach, double sweepDegrees,
                    double waveDamage, double waveRange, double waveSpeed, int waveManaCost, int waveCooldownTicks) {}
    record ChalkArmorCfg(int[] defense, double toughness, double knockbackResistance,
                         double orderDamageReductionPerPiece, double fullSetOrderPowerBonus,
                         int fullSetRegenIntervalTicks, double fullSetRegenAmount) {}
    record Config(SpawnerCfg spawner, JudgmentCfg judgment, PrayerCfg prayer, SupportCfg support,
                  GuardianCfg guardian, ArchangelCfg archangel, SwordCfg swordOfLight, ChalkArmorCfg chalkArmor,
                  java.util.Map<String,Integer> firstReward) {
        Config {
            if(spawner.intervalTicks()<1 || spawner.combatKills()<1 || spawner.angelRespawnTicks()<0
                    || spawner.archangelRespawnTicks()<0 || spawner.runeDistance()<1 || spawner.runeOrder().isEmpty()
                    || spawner.runeOrder().stream().anyMatch(k->!List.of("north","east","south","west").contains(k))
                    || archangel.phaseThreshold()<=0 || archangel.phaseThreshold()>=1
                    || firstReward.isEmpty() || firstReward.values().stream().anyMatch(n->n<1 || n>64))
                throw new IllegalArgumentException("solarion-law-temple-content.json");
        }
    }

    static final Config CFG = loadConfig();

    static Config loadConfig() {
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(LawTempleContent.class.getResourceAsStream("/solarion-law-temple-content.json")),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Config.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);

    // 4 Regular Angels + Archangel Boss
    static final RegistryObject<EntityType<LawTempleEntities.JudgmentAngel>> ANGEL_JUDGMENT = TYPES.register("angel_judgment", () ->
            EntityType.Builder.of(LawTempleEntities.JudgmentAngel::new, MobCategory.MONSTER)
                    .sized(CFG.judgment().width(), CFG.judgment().height())
                    .clientTrackingRange(64)
                    .build(HereticForest.id("angel_judgment").toString()));
    static final RegistryObject<EntityType<LawTempleEntities.PrayerAngel>> ANGEL_PRAYER = TYPES.register("angel_prayer", () ->
            EntityType.Builder.of(LawTempleEntities.PrayerAngel::new, MobCategory.MONSTER)
                    .sized(CFG.prayer().width(), CFG.prayer().height())
                    .clientTrackingRange(64)
                    .build(HereticForest.id("angel_prayer").toString()));
    static final RegistryObject<EntityType<LawTempleEntities.SupportAngel>> ANGEL_SUPPORT = TYPES.register("angel_support", () ->
            EntityType.Builder.of(LawTempleEntities.SupportAngel::new, MobCategory.MONSTER)
                    .sized(CFG.support().width(), CFG.support().height())
                    .clientTrackingRange(64)
                    .build(HereticForest.id("angel_support").toString()));
    static final RegistryObject<EntityType<LawTempleEntities.GuardianAngel>> ANGEL_GUARDIAN = TYPES.register("angel_guardian", () ->
            EntityType.Builder.of(LawTempleEntities.GuardianAngel::new, MobCategory.MONSTER)
                    .sized(CFG.guardian().width(), CFG.guardian().height())
                    .clientTrackingRange(64)
                    .build(HereticForest.id("angel_guardian").toString()));
    static final RegistryObject<EntityType<LawTempleEntities.ArchangelBoss>> ARCHANGEL = TYPES.register("archangel", () ->
            EntityType.Builder.of(LawTempleEntities.ArchangelBoss::new, MobCategory.MONSTER)
                    .sized(CFG.archangel().width(), CFG.archangel().height())
                    .clientTrackingRange(96)
                    .updateInterval(1)
                    .fireImmune()
                    .build(HereticForest.id("archangel").toString()));

    // Spawn Eggs
    static final RegistryObject<Item> ANGEL_JUDGMENT_EGG = ITEMS.register("angel_judgment_spawn_egg",
            () -> new ForgeSpawnEggItem(ANGEL_JUDGMENT, 0xECE8DE, 0xE6B84C, new Item.Properties()));
    static final RegistryObject<Item> ANGEL_PRAYER_EGG = ITEMS.register("angel_prayer_spawn_egg",
            () -> new ForgeSpawnEggItem(ANGEL_PRAYER, 0xE5E9F0, 0x7FD6FF, new Item.Properties()));
    static final RegistryObject<Item> ANGEL_SUPPORT_EGG = ITEMS.register("angel_support_spawn_egg",
            () -> new ForgeSpawnEggItem(ANGEL_SUPPORT, 0xE2EEEA, 0x62E0B8, new Item.Properties()));
    static final RegistryObject<Item> ANGEL_GUARDIAN_EGG = ITEMS.register("angel_guardian_spawn_egg",
            () -> new ForgeSpawnEggItem(ANGEL_GUARDIAN, 0xDCD7CC, 0xC8962E, new Item.Properties()));
    static final RegistryObject<Item> ARCHANGEL_EGG = ITEMS.register("archangel_spawn_egg",
            () -> new ForgeSpawnEggItem(ARCHANGEL, 0xF8F3E0, 0xFFD95A, new Item.Properties()));

    // 5 Temple Materials
    static final RegistryObject<Item> LAW_CHALK_FRAGMENT = ITEMS.register("law_chalk_fragment",
            () -> new SimpleLawMaterial("tooltip.solarion.law_chalk_fragment", Rarity.UNCOMMON));
    static final RegistryObject<Item> ANGEL_FEATHER = ITEMS.register("angel_feather",
            () -> new SimpleLawMaterial("tooltip.solarion.angel_feather", Rarity.UNCOMMON));
    static final RegistryObject<Item> SEAL_OF_LAW = ITEMS.register("seal_of_law",
            () -> new SimpleLawMaterial("tooltip.solarion.seal_of_law", Rarity.RARE));
    static final RegistryObject<Item> ARCHANGEL_HALO_FRAGMENT = ITEMS.register("archangel_halo_fragment",
            () -> new SimpleLawMaterial("tooltip.solarion.archangel_halo_fragment", Rarity.EPIC));
    static final RegistryObject<Item> ARCHANGEL_CORE = ITEMS.register("archangel_core",
            () -> new SimpleLawMaterial("tooltip.solarion.archangel_core", Rarity.EPIC));

    // Order Equipment (Unbreakable, NO free flight / gliding)
    static final RegistryObject<Item> SWORD_OF_LIGHT = ITEMS.register("sword_of_light", SwordOfLightItem::new);
    static final RegistryObject<Item> JUDGMENT_BELL = ITEMS.register("judgment_bell", JudgmentBellItem::new);
    static final RegistryObject<Item> CHALK_HELMET = ITEMS.register("chalk_helmet",
            () -> new ChalkArmorItem(ArmorItem.Type.HELMET));
    static final RegistryObject<Item> CHALK_CHESTPLATE = ITEMS.register("chalk_chestplate",
            () -> new ChalkArmorItem(ArmorItem.Type.CHESTPLATE));
    static final RegistryObject<Item> CHALK_LEGGINGS = ITEMS.register("chalk_leggings",
            () -> new ChalkArmorItem(ArmorItem.Type.LEGGINGS));
    static final RegistryObject<Item> CHALK_BOOTS = ITEMS.register("chalk_boots",
            () -> new ChalkArmorItem(ArmorItem.Type.BOOTS));

    static final ArmorMaterial CHALK_ARMOR_MATERIAL = new ArmorMaterial() {
        @Override public int getDurabilityForType(ArmorItem.Type type) { return 0; }
        @Override public int getDefenseForType(ArmorItem.Type type) {
            int[] def = CFG.chalkArmor().defense();
            return switch (type) {
                case HELMET -> def[0];
                case CHESTPLATE -> def[1];
                case LEGGINGS -> def[2];
                case BOOTS -> def[3];
            };
        }
        @Override public int getEnchantmentValue() { return 22; }
        @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_GOLD; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(SEAL_OF_LAW.get()); }
        @Override public String getName() { return Solarion.ID + ":chalk_armor"; }
        @Override public float getToughness() { return (float) CFG.chalkArmor().toughness(); }
        @Override public float getKnockbackResistance() { return (float) CFG.chalkArmor().knockbackResistance(); }
    };

    private static final UUID LIGHT_DAMAGE_UUID = UUID.fromString("a2d5e8c1-7b4f-41d9-9e3c-6f8b2a1c4d70");
    private static final UUID LIGHT_SPEED_UUID = UUID.fromString("a2d5e8c1-7b4f-41d9-9e3c-6f8b2a1c4d71");

    static void register(IEventBus bus) {
        LawTempleAngelGear.register(ITEMS);
        TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener(LawTempleContent::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(ANGEL_JUDGMENT.get(), LawTempleEntities.angelAttributes(
                CFG.judgment().hp(), CFG.judgment().armor(), CFG.judgment().speed(),
                CFG.judgment().attackDamage(), CFG.judgment().knockbackResistance()).build());
        e.put(ANGEL_PRAYER.get(), LawTempleEntities.angelAttributes(
                CFG.prayer().hp(), CFG.prayer().armor(), CFG.prayer().speed(),
                CFG.prayer().orbDamage(), CFG.prayer().knockbackResistance()).build());
        e.put(ANGEL_SUPPORT.get(), LawTempleEntities.angelAttributes(
                CFG.support().hp(), CFG.support().armor(), CFG.support().speed(),
                CFG.support().orbDamage(), CFG.support().knockbackResistance()).build());
        e.put(ANGEL_GUARDIAN.get(), LawTempleEntities.angelAttributes(
                CFG.guardian().hp(), CFG.guardian().armor(), CFG.guardian().speed(),
                CFG.guardian().attackDamage(), CFG.guardian().knockbackResistance()).build());
        e.put(ARCHANGEL.get(), LawTempleEntities.angelAttributes(
                CFG.archangel().hp(), CFG.archangel().armor(), CFG.archangel().speed(),
                CFG.archangel().cleaveDamage(), CFG.archangel().knockbackResistance()).build());
    }

    static boolean hasFullChalkArmor(LivingEntity entity) {
        if (entity == null) return false;
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(CHALK_HELMET.get())
                && entity.getItemBySlot(EquipmentSlot.CHEST).is(CHALK_CHESTPLATE.get())
                && entity.getItemBySlot(EquipmentSlot.LEGS).is(CHALK_LEGGINGS.get())
                && entity.getItemBySlot(EquipmentSlot.FEET).is(CHALK_BOOTS.get());
    }

    static int countChalkPieces(LivingEntity entity) {
        if (entity == null) return 0;
        int n = 0;
        for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (entity.getItemBySlot(slot).getItem() instanceof ChalkArmorItem) n++;
        }
        return n;
    }

    static double orderSetDamageMultiplier(LivingEntity entity) {
        return hasFullChalkArmor(entity) ? 1.0 + CFG.chalkArmor().fullSetOrderPowerBonus() : 1.0;
    }

    private static final class SimpleLawMaterial extends Item {
        private final String tooltipKey;
        SimpleLawMaterial(String tooltipKey, Rarity rarity) {
            super(new Properties().rarity(rarity));
            this.tooltipKey = tooltipKey;
        }
        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(tooltipKey));
        }
    }

    static final class JudgmentBellItem extends SpellWand {
        static final int PILLARS=4;
        static final int WINDUP=20;
        JudgmentBellItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC), "judgment_bell");
        }

        @Override public boolean isDamageable(ItemStack stack) { return false; }
        @Override public boolean isBarVisible(ItemStack stack) { return false; }
        @Override public void setDamage(ItemStack stack, int damage) {}

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            CastleRewards.wireHandClient(consumer);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var res = super.use(level, player, hand);
            if (level.isClientSide && res.getResult().consumesAction()) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_BELL_RING, 12));
            }
            return res;
        }

        @Override protected boolean execute(ServerPlayer p, SpellBook.Spell s) {
            var server = p.serverLevel();
            var data = Solarion.get(p);
            var gear = ForgeGear.wand(p);
            double rangeScale = AbilityNumbers.spellReach(data,gear,s);
            return switch (s.id()) {
                case "bell_chime" -> {
                    server.playSound(null, p.getX(), p.getY() + 1.2, p.getZ(),
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.55f);
                    yield super.execute(p, s);
                }
                case "seraph_orbs" -> {
                    Vec3 origin = p.getEyePosition().add(p.getLookAngle().scale(0.95));
                    Vec3 baseDir = p.getLookAngle().normalize();
                    PlayerSync.startCircle(p, new SigilStart("law_prayer_sigil", server.getGameTime(),
                            p.getId(), origin.add(0, 0.2, 0), p.getYRot(), p.getXRot(), server.random.nextInt()));
                    int count = Math.max(1, s.shots());
                    float spread = 52.0f;
                    double maxRange = s.range() * rangeScale;
                    int maxTicks = Math.max(40, (int) Math.ceil(maxRange / s.speed()) + 12);
                    for (int i = 0; i < count; i++) {
                        float yawOff = count == 1 ? 0f : -spread * 0.5f + spread * i / (count - 1);
                        Vec3 d = baseDir.yRot((float) Math.toRadians(yawOff)).normalize();
                        CastleProjectile.fire(server, p, CastleProjectile.KIND_LAW_ORB, 3,
                                origin, d, (float)(s.damage()*ForgeGear.power(gear)), s.speed(), maxTicks, 0, true, maxRange, 0.0);
                    }
                    server.playSound(null, p.getX(), p.getY() + 1.2, p.getZ(),
                            SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.9f, 1.45f);
                    server.playSound(null, p.getX(), p.getY() + 1.2, p.getZ(),
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.05f);
                    yield true;
                }
                case "sacred_pillars" -> {
                    Vec3 eye = p.getEyePosition();
                    Vec3 look = p.getLookAngle().normalize();
                    double maxRange = s.range() * rangeScale;
                    var hit = server.clip(new net.minecraft.world.level.ClipContext(
                            eye, eye.add(look.scale(maxRange)),
                            net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, p));
                    Vec3 aimCenter = hit.getLocation();
                    for (int i = 0; i < PILLARS; i++) {
                        double ox = i == 0 ? 0.0 : Math.cos((i - 1) * (Math.PI * 2.0 / 3.0)) * 3.4;
                        double oz = i == 0 ? 0.0 : Math.sin((i - 1) * (Math.PI * 2.0 / 3.0)) * 3.4;
                        Vec3 ground = new Vec3(aimCenter.x + ox, aimCenter.y + 0.05, aimCenter.z + oz);
                        var pkt = new SigilStart("law_judgment_pillar", server.getGameTime(),
                                -1, ground.add(0, HereticVfxEntity.LAW_PILLAR_HEIGHT, 0), 0f, -90f, server.random.nextInt());
                        var basePkt = new SigilStart("law_judgment_pillar_base", server.getGameTime(),
                                -1, ground.add(0, 0.08, 0), 0f, -90f, server.random.nextInt());
                        for (var viewer : server.players()) {
                            if (viewer.position().closerThan(ground, 64)) {
                                PlayerSync.startCircle(viewer, pkt);
                                PlayerSync.startCircle(viewer, basePkt);
                            }
                        }
                        HereticVfxEntity.spawnLawPillar(server, ground, (float) s.width(),
                                WINDUP, (float)(s.damage()*ForgeGear.power(gear)), p.getUUID());
                    }
                    server.playSound(null, p.getX(), p.getY() + 1.2, p.getZ(),
                            SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.15f, 0.85f);
                    server.playSound(null, p.getX(), p.getY() + 1.2, p.getZ(),
                            SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9f, 1.35f);
                    yield true;
                }
                default -> super.execute(p, s);
            };
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    static final class SwordOfLightItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        SwordOfLightItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(LIGHT_DAMAGE_UUID,
                            "Sword of Light damage", CFG.swordOfLight().meleeDamage() - baseAttack,
                            AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(LIGHT_SPEED_UUID,
                            "Sword of Light speed", CFG.swordOfLight().attackSpeed(),
                            AttributeModifier.Operation.ADDITION));
        }

        @Override public boolean isDamageable(ItemStack stack) { return false; }
        @Override public boolean isBarVisible(ItemStack stack) { return false; }
        @Override public void setDamage(ItemStack stack, int damage) {}
        @Override public boolean isEnchantable(ItemStack stack) { return true; }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            CastleRewards.wireHandClient(consumer);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (level.isClientSide) {
                if (!FormClient.active() && player.isAlive() && !player.isSpectator()) {
                    var magic = ClientPlayerData.magic;
                    var pd = ClientPlayerData.current().orElse(null);
                    int base = CFG.swordOfLight().waveManaCost();
                    int cost = magic == null ? base : magic.cost(AffinityScaling.mana(pd, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",base)), pd);
                    if (magic == null || magic.mana() >= cost) {
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_LIGHT_WAVE, 10);
                    }
                }
                return InteractionResultHolder.success(stack);
            }
            if (!(player instanceof ServerPlayer caster) || !(level instanceof ServerLevel server)) {
                return InteractionResultHolder.fail(stack);
            }
            if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
            var data = Solarion.get(caster);
            var magic = MagicState.get(caster);
            var price = AffinityScaling.price(caster, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",CFG.swordOfLight().waveManaCost()));
            if (magic.mana() < price.cost()) {
                caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                return InteractionResultHolder.fail(stack);
            }
            price.apply(caster);
            magic.spendForm(price.cost()).commit(caster);
            Vec3 look = caster.getLookAngle().normalize();
            double range = CFG.swordOfLight().waveRange() * AffinityScaling.range(data, PlayerData.Affinity.ORDER) * ForgeGear.reach(stack);
            float dmg = (float) (CFG.swordOfLight().waveDamage() * AffinityScaling.power(data, PlayerData.Affinity.ORDER) * ForgeGear.power(stack)
                    * orderSetDamageMultiplier(caster));
            int maxTicks = Math.max(24, (int) Math.ceil(range / CFG.swordOfLight().waveSpeed()) + 6);
            CastleProjectile.fire(server, caster, CastleProjectile.KIND_LIGHT_WAVE, 3,
                    caster.getEyePosition().add(look.scale(0.95)).add(0, -0.15, 0), look,
                    dmg, CFG.swordOfLight().waveSpeed(), maxTicks, 0, true, range, 0.0);
            HereticVfxEntity.spawnLawSlash(server, caster.getEyePosition().add(0, -0.25, 0),
                    caster.getYRot(), (float) CFG.swordOfLight().sweepReach());
            server.playSound(null, caster.getX(), caster.getY() + 1.0, caster.getZ(),
                    SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.85f, 1.6f);
            if (!DebugItems.unlimited(caster)) {
                caster.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"cooldown",CFG.swordOfLight().waveCooldownTicks())));
            }
            caster.swing(hand, true);
            return InteractionResultHolder.consume(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var s = CFG.swordOfLight();
            lines.add(Component.translatable("tooltip.solarion.sword_of_light",
                    WeaponTooltip.power(stack,s.waveDamage()),
                    WeaponTooltip.mana(stack,s.waveManaCost()),
                    WeaponTooltip.cooldown(stack,s.waveCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"distance",
                    WeaponTooltip.reach(stack,s.waveRange()));
        }
    }

    static final class ChalkArmorItem extends ArmorItem {
        ChalkArmorItem(ArmorItem.Type type) {
            super(CHALK_ARMOR_MATERIAL, type, new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public boolean isDamageable(ItemStack stack) { return false; }
        @Override public boolean isBarVisible(ItemStack stack) { return false; }
        @Override public void setDamage(ItemStack stack, int damage) {}
        @Override public boolean isEnchantable(ItemStack stack) { return true; }

        @Override public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
            return Solarion.ID + ":textures/models/armor/chalk_armor_3d.png";
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            consumer.accept(new IClientItemExtensions() {
                @Override public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(
                        LivingEntity living, ItemStack stack, EquipmentSlot slot,
                        net.minecraft.client.model.HumanoidModel<?> original) {
                    return LawTempleClient.chalkArmorModel(living, slot, original);
                }
            });
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var c = CFG.chalkArmor();
            lines.add(Component.translatable("tooltip.solarion.chalk_armor",
                    (int) Math.round(c.orderDamageReductionPerPiece() * 100.0)));
            lines.add(Component.translatable("tooltip.solarion.chalk_armor_set",
                    (int) Math.round(c.fullSetOrderPowerBonus() * 100.0)));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    @Mod.EventBusSubscriber(modid = Solarion.ID)
    public static final class Events {
        @SubscribeEvent public static void onAttackEntity(AttackEntityEvent event) {
            var player = event.getEntity();
            var stack = player.getMainHandItem();
            if (!stack.is(SWORD_OF_LIGHT.get())) return;
            if (player.level().isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_LIGHT_SLASH, 7));
            } else if (player instanceof ServerPlayer sp && sp.level() instanceof ServerLevel server) {
                HereticVfxEntity.spawnLawSlash(server, sp.getEyePosition().add(0, -0.35, 0),
                        sp.getYRot(), (float) CFG.swordOfLight().sweepReach());
                server.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.75f, 1.45f);
            }
        }

        @SubscribeEvent public static void onLivingHurt(LivingHurtEvent event) {
            var victim = event.getEntity();
            if(victim.level().isClientSide)return;
            int pieces = countChalkPieces(victim);
            if (pieces > 0 && event.getSource().getEntity() instanceof LawTempleEntities.LawAngelMob) {
                double red = Math.min(0.65, pieces * CFG.chalkArmor().orderDamageReductionPerPiece());
                event.setAmount((float) (event.getAmount() * (1.0 - red)));
            }
        }

        @SubscribeEvent public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) return;
            if (!sp.isAlive() || sp.isSpectator()) return;
            var cfg = CFG.chalkArmor();
            if (cfg.fullSetRegenIntervalTicks() > 0 && sp.tickCount % cfg.fullSetRegenIntervalTicks() == 0
                    && hasFullChalkArmor(sp) && sp.getHealth() < sp.getMaxHealth()) {
                sp.heal((float) cfg.fullSetRegenAmount());
            }
        }

        @SubscribeEvent public static void onLevelTick(TickEvent.LevelTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
            if (level.dimension() != Level.OVERWORLD) return;
            long now = level.getGameTime();
            var sc = CFG.spawner();
            if (now % sc.intervalTicks() != 0) return;

            var temple = LawTemple.get(level);
            BlockPos center = temple.center;
            if (center == null) return;

            boolean anyNear = level.players().stream().anyMatch(p ->
                    !p.isSpectator() && p.position().closerThan(Vec3.atCenterOf(center), sc.activeRange()));
            if (!anyNear) return;

            if(now-temple.lastAmbient>=sc.ambientSigilTicks()){
                temple.lastAmbient=now;
                for(var seal:temple.seals())sendAmbientSigil(level,seal,sc.ambientRange());
                sendAmbientSigil(level,center.above(),sc.ambientRange());
            }
            TempleTrials.populate(level,temple);
        }

        private static void sendAmbientSigil(ServerLevel level, BlockPos pos, int range) {
            Vec3 at = Vec3.atCenterOf(pos).add(0, -0.35, 0);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.8, at.z, 3, 0.9, 0.5, 0.9, 0.01);
            var nearPlayers = level.players().stream()
                    .filter(p -> p.position().closerThan(at, range))
                    .toList();
            if (nearPlayers.isEmpty()) return;
            var pkt = new SigilStart("law_halo_ambient", level.getGameTime(), -1, at, 0f, -90f, pos.hashCode());
            for (var p : nearPlayers) {
                PlayerSync.startCircle(p, pkt);
            }
        }

    }
}
