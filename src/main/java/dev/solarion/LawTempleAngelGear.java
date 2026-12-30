package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.google.gson.Gson;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 5 Angel-material items (crafted solely from regular Angel drops + vanilla / mana_concentrate)
 * plus server-side Undead -> Angel mutual hostility injection.
 * None of these items grant free flight or gliding (docs/21-sky-ruins.md).
 */
final class LawTempleAngelGear {
    record LanceCfg(double meleeDamage, double attackSpeed, double reachBonus,
                    double dashDamage, double dashSpeed, double dashRange, int dashMana, int dashCooldownTicks) {}
    record AegisCfg(double knockbackResistance, double counterDamage, double counterRadius,
                    double counterKnockback, int counterMana, int counterCooldownTicks) {}
    record StaffCfg(double healAmount, double healRadius, int absorptionTicks, int mana, int cooldownTicks) {}
    record ElixirCfg(double healAmount, int resistanceTicks, int fallImmuneTicks) {}
    record CharmCfg(int durationTicks, int speedAmplifier, double angelDamageReduction, int mana, int cooldownTicks) {}
    record Rules(LanceCfg lance, AegisCfg aegis, StaffCfg staff, ElixirCfg elixir, CharmCfg charm) {}

    static final Rules CFG = loadRules();

    static Rules loadRules() {
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(LawTempleAngelGear.class.getResourceAsStream("/solarion-angel-gear.json")),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Rules.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static RegistryObject<Item> ANGELIC_LANCE;
    static RegistryObject<Item> CHALK_AEGIS;
    static RegistryObject<Item> ANGELIC_STAFF;
    static RegistryObject<Item> SANCTUARY_ELIXIR;
    static RegistryObject<Item> ANGEL_FEATHER_CHARM;

    private static final UUID LANCE_DMG_UUID = UUID.fromString("b1e4c9a2-3f7d-48e1-9a2b-5c8d1f3e6a01");
    private static final UUID LANCE_SPD_UUID = UUID.fromString("b1e4c9a2-3f7d-48e1-9a2b-5c8d1f3e6a02");
    private static final UUID LANCE_REACH_UUID = UUID.fromString("b1e4c9a2-3f7d-48e1-9a2b-5c8d1f3e6a03");
    private static final UUID AEGIS_KB_UUID = UUID.fromString("b1e4c9a2-3f7d-48e1-9a2b-5c8d1f3e6a04");

    private static final class ActiveDash {
        final float damage;
        final double range;
        int ticks;
        final Set<UUID> hit = new HashSet<>();
        ActiveDash(float damage, double range, int ticks) {
            this.damage = damage;
            this.range = range;
            this.ticks = ticks;
        }
    }

    private static final Map<UUID, ActiveDash> DASHES = new HashMap<>();
    private static final Map<UUID, Long> FALL_IMMUNE_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> CHARM_WARD_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> AEGIS_COUNTER_READY = new HashMap<>();

    static void register(DeferredRegister<Item> items) {
        ANGELIC_LANCE = items.register("angelic_lance", AngelicLanceItem::new);
        CHALK_AEGIS = items.register("chalk_aegis", ChalkAegisItem::new);
        ANGELIC_STAFF = items.register("angelic_staff", AngelicStaffItem::new);
        SANCTUARY_ELIXIR = items.register("sanctuary_elixir", SanctuaryElixirItem::new);
        ANGEL_FEATHER_CHARM = items.register("angel_feather_charm", AngelFeatherCharmItem::new);
    }

    // -----------------------------------------------------------------------
    // 1. 審判の聖槍 (Order piercing dash lance with extended reach)
    // -----------------------------------------------------------------------
    static final class AngelicLanceItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        AngelicLanceItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.RARE));
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(LANCE_DMG_UUID, "Angelic lance damage",
                            CFG.lance().meleeDamage() - baseAttack, AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(LANCE_SPD_UUID, "Angelic lance speed",
                            CFG.lance().attackSpeed(), AttributeModifier.Operation.ADDITION),
                    ForgeMod.ENTITY_REACH.get(), new AttributeModifier(LANCE_REACH_UUID, "Angelic lance reach",
                            CFG.lance().reachBonus(), AttributeModifier.Operation.ADDITION));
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
                    int base = CFG.lance().dashMana();
                    int cost = magic == null ? base : magic.cost(AffinityScaling.mana(pd, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",base)), pd);
                    if (magic == null || magic.mana() >= cost) {
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_LANCE_THRUST, 9);
                    }
                }
                return InteractionResultHolder.success(stack);
            }
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel server)) {
                return InteractionResultHolder.fail(stack);
            }
            if (!sp.isAlive() || sp.isSpectator() || Form.active(sp)) return InteractionResultHolder.fail(stack);
            var data = Solarion.get(sp);
            var magic = MagicState.get(sp);
            var price = AffinityScaling.price(sp, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",CFG.lance().dashMana()));
            if (magic.mana() < price.cost()) {
                sp.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                return InteractionResultHolder.fail(stack);
            }
            price.apply(sp);
            magic.spendForm(price.cost()).commit(sp);

            // Grounded horizontal piercing lunge (NO flight or glide)
            Vec3 horiz = Vec3.directionFromRotation(0f, sp.getYRot()).normalize();
            sp.setDeltaMovement(horiz.scale(CFG.lance().dashSpeed()).add(0, 0.14, 0));
            sp.hurtMarked = true;
            double scaledRange = CFG.lance().dashRange() * AffinityScaling.range(data, PlayerData.Affinity.ORDER) * ForgeGear.reach(stack);
            DASHES.put(sp.getUUID(), new ActiveDash((float) (CFG.lance().dashDamage() * ForgeGear.power(stack)), scaledRange, 10));
            HereticVfxEntity.spawnLawSlash(server, sp.getEyePosition().add(0, -0.25, 0), sp.getYRot(), 3.6f);
            server.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.9f, 1.35f);
            if (!DebugItems.unlimited(sp)) {
                sp.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"cooldown",CFG.lance().dashCooldownTicks())));
            }
            sp.swing(hand, true);
            return InteractionResultHolder.consume(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var l = CFG.lance();
            lines.add(Component.translatable("tooltip.solarion.angelic_lance",
                    WeaponTooltip.power(stack,l.dashDamage()), WeaponTooltip.mana(stack,l.dashMana()),
                    WeaponTooltip.cooldown(stack,l.dashCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"distance",
                    WeaponTooltip.reach(stack,l.dashRange()));
        }
    }

    // -----------------------------------------------------------------------
    // 2. 守護の白亜盾 (Order tower shield with radiant counter wave on block)
    // -----------------------------------------------------------------------
    static final class ChalkAegisItem extends ShieldItem {
        private final Multimap<Attribute, AttributeModifier> mainMod;
        private final Multimap<Attribute, AttributeModifier> offMod;

        ChalkAegisItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.RARE));
            double kb = CFG.aegis().knockbackResistance();
            mainMod = ImmutableMultimap.of(Attributes.KNOCKBACK_RESISTANCE,
                    new AttributeModifier(AEGIS_KB_UUID, "Chalk aegis stability", kb, AttributeModifier.Operation.ADDITION));
            offMod = ImmutableMultimap.of(Attributes.KNOCKBACK_RESISTANCE,
                    new AttributeModifier(AEGIS_KB_UUID, "Chalk aegis stability off", kb, AttributeModifier.Operation.ADDITION));
        }

        @Override public boolean isDamageable(ItemStack stack) { return false; }
        @Override public boolean isBarVisible(ItemStack stack) { return false; }
        @Override public void setDamage(ItemStack stack, int damage) {}
        @Override public boolean isEnchantable(ItemStack stack) { return true; }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            if (slot == EquipmentSlot.MAINHAND) return mainMod;
            if (slot == EquipmentSlot.OFFHAND) return offMod;
            return super.getDefaultAttributeModifiers(slot);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var a = CFG.aegis();
            lines.add(Component.translatable("tooltip.solarion.chalk_aegis",
                    WeaponTooltip.power(stack,a.counterDamage()), WeaponTooltip.mana(stack,a.counterMana())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // -----------------------------------------------------------------------
    // 3. 慈愛の錫杖 (Order support staff: heal + cleanse 1 debuff + absorption)
    // -----------------------------------------------------------------------
    static final class AngelicStaffItem extends Item implements DebugItems.AbilityItem {
        AngelicStaffItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.RARE));
        }

        @Override public boolean isDamageable(ItemStack stack) { return false; }
        @Override public boolean isBarVisible(ItemStack stack) { return false; }
        @Override public void setDamage(ItemStack stack, int damage) {}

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
                    int base = CFG.staff().mana();
                    int cost = magic == null ? base : magic.cost(AffinityScaling.mana(pd, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",base)), pd);
                    if (magic == null || magic.mana() >= cost) {
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_STAFF_CAST, 10);
                    }
                }
                return InteractionResultHolder.success(stack);
            }
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel server)) {
                return InteractionResultHolder.fail(stack);
            }
            if (!sp.isAlive() || sp.isSpectator() || Form.active(sp)) return InteractionResultHolder.fail(stack);
            var data = Solarion.get(sp);
            var magic = MagicState.get(sp);
            var price = AffinityScaling.price(sp, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",CFG.staff().mana()));
            if (magic.mana() < price.cost()) {
                sp.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                return InteractionResultHolder.fail(stack);
            }
            price.apply(sp);
            magic.spendForm(price.cost()).commit(sp);

            double radius = BranchEffects.support(data, CFG.staff().healRadius() * AffinityScaling.range(data, PlayerData.Affinity.ORDER) * ForgeGear.reach(stack));
            float healAmt = (float) (CFG.staff().healAmount() * AffinityScaling.power(data, PlayerData.Affinity.ORDER));
            int absTicks = BranchEffects.buff(data, CFG.staff().absorptionTicks());

            var allies = server.getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(radius),
                    e -> e.isAlive() && (e == sp || (e instanceof Player other && sp.isAlliedTo(other))
                            || (e instanceof OwnableEntity own && sp.getUUID().equals(own.getOwnerUUID()))));
            for (var ally : allies) {
                if (ally.position().distanceToSqr(sp.position()) > radius * radius) continue;
                BranchRuntime.heal(sp, ally, healAmt);
                BranchRuntime.bless(sp, ally, new MobEffectInstance(MobEffects.ABSORPTION, absTicks, 0));
                cleanseOneDebuff(ally);
                server.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + 1.0, ally.getZ(),
                        12, 0.4, 0.6, 0.4, 0.03);
            }
            HereticVfxEntity.spawnLawHeal(server, sp.position().add(0, 0.1, 0), (float) Math.min(4.5, radius * 0.55));
            PlayerSync.startCircle(sp, new SigilStart("law_halo_ambient", server.getGameTime(),
                    -1, sp.position().add(0, 0.12, 0), 0f, -90f, server.random.nextInt()));
            server.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.9f, 1.55f);
            server.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.35f);
            if (!DebugItems.unlimited(sp)) {
                sp.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"cooldown",CFG.staff().cooldownTicks())));
            }
            sp.swing(hand, true);
            return InteractionResultHolder.consume(stack);
        }

        private static void cleanseOneDebuff(LivingEntity target) {
            for (var inst : List.copyOf(target.getActiveEffects())) {
                MobEffect eff = inst.getEffect();
                if (!eff.isBeneficial()) {
                    target.removeEffect(eff);
                    break;
                }
            }
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var s = CFG.staff();
            lines.add(Component.translatable("tooltip.solarion.angelic_staff",
                    (int) Math.round(s.healAmount()), WeaponTooltip.mana(stack,s.mana()),
                    WeaponTooltip.cooldown(stack,s.cooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"radius",
                    WeaponTooltip.reach(stack,s.healRadius()));
        }
    }

    // -----------------------------------------------------------------------
    // 4. 聖域の霊薬 (Consumable brewed with mana_concentrate)
    // -----------------------------------------------------------------------
    static final class SanctuaryElixirItem extends Item {
        SanctuaryElixirItem() {
            super(new Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
        }

        @Override public int getUseDuration(ItemStack stack) { return 24; }
        @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(player.getItemInHand(hand));
        }

        @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity living) {
            if (!level.isClientSide && living instanceof ServerPlayer sp && level instanceof ServerLevel server) {
                var e = CFG.elixir();
                sp.heal((float) e.healAmount());
                sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, e.resistanceTicks(), 0));
                long until = server.getGameTime() + e.fallImmuneTicks();
                FALL_IMMUNE_UNTIL.merge(sp.getUUID(), until, Math::max);
                sp.fallDistance = 0f;
                server.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                        16, 0.4, 0.7, 0.4, 0.04);
                server.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.45f);
                if (!sp.getAbilities().instabuild) stack.shrink(1);
            }
            return stack;
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.sanctuary_elixir",
                    (int) Math.round(CFG.elixir().healAmount())));
        }
    }

    // -----------------------------------------------------------------------
    // 5. 天使の羽守り (Reusable fall-immunity + Angel-ward talisman, NO flight)
    // -----------------------------------------------------------------------
    static final class AngelFeatherCharmItem extends Item implements DebugItems.AbilityItem {
        AngelFeatherCharmItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.RARE));
        }

        @Override public boolean isDamageable(ItemStack stack) { return false; }
        @Override public boolean isBarVisible(ItemStack stack) { return false; }
        @Override public void setDamage(ItemStack stack, int damage) {}

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel server)) {
                return InteractionResultHolder.fail(stack);
            }
            if (!sp.isAlive() || sp.isSpectator() || Form.active(sp)) return InteractionResultHolder.fail(stack);
            var data = Solarion.get(sp);
            var magic = MagicState.get(sp);
            var price = AffinityScaling.price(sp, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",CFG.charm().mana()));
            if (magic.mana() < price.cost()) {
                sp.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                return InteractionResultHolder.fail(stack);
            }
            price.apply(sp);
            magic.spendForm(price.cost()).commit(sp);

            int dur = BranchEffects.buff(data, CFG.charm().durationTicks());
            long until = server.getGameTime() + dur;
            FALL_IMMUNE_UNTIL.merge(sp.getUUID(), until, Math::max);
            CHARM_WARD_UNTIL.merge(sp.getUUID(), until, Math::max);
            sp.fallDistance = 0f;
            BranchRuntime.bless(sp, sp, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, CFG.charm().speedAmplifier()));
            HereticVfxEntity.spawnLawHeal(server, sp.position().add(0, 0.12, 0), 2.0f);
            server.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    18, 0.5, 0.8, 0.5, 0.04);
            server.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.85f, 1.7f);
            if (!DebugItems.unlimited(sp)) {
                sp.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"cooldown",CFG.charm().cooldownTicks())));
            }
            return InteractionResultHolder.consume(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var c = CFG.charm();
            lines.add(Component.translatable("tooltip.solarion.angel_feather_charm",
                    (int) Math.round(c.angelDamageReduction() * 100.0),
                    c.durationTicks() / 20, c.mana()));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // Marker subclass so Undead hostility goal is injected at most once per Mob
    private static final class AngelHostilityGoal extends NearestAttackableTargetGoal<LawTempleEntities.LawAngelMob> {
        AngelHostilityGoal(Mob mob) {
            super(mob, LawTempleEntities.LawAngelMob.class, true);
        }
    }

    @Mod.EventBusSubscriber(modid = Solarion.ID)
    public static final class Events {
        @SubscribeEvent public static void onEntityJoin(EntityJoinLevelEvent event) {
            if (event.getLevel().isClientSide) return;
            if (event.getEntity() instanceof Mob mob && mob.getMobType() == MobType.UNDEAD
                    && !(mob instanceof LawTempleEntities.LawAngelMob)) {
                boolean has = mob.targetSelector.getAvailableGoals().stream()
                        .anyMatch(w -> w.getGoal() instanceof AngelHostilityGoal);
                if (!has) {
                    mob.targetSelector.addGoal(3, new AngelHostilityGoal(mob));
                }
            }
        }

        @SubscribeEvent public static void onAttackEntity(AttackEntityEvent event) {
            var p = event.getEntity();
            if (!p.getMainHandItem().is(ANGELIC_LANCE.get())) return;
            if (p.level().isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_LANCE_THRUST, 7));
            } else if (p instanceof ServerPlayer sp && sp.level() instanceof ServerLevel server) {
                HereticVfxEntity.spawnLawSlash(server, sp.getEyePosition().add(0, -0.35, 0), sp.getYRot(), 3.2f);
            }
        }

        @SubscribeEvent public static void onShieldBlock(ShieldBlockEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel server)) return;
            if (!sp.getUseItem().is(CHALK_AEGIS.get())) return;
            long now = server.getGameTime();
            if (now < AEGIS_COUNTER_READY.getOrDefault(sp.getUUID(), 0L)) return;
            var a = CFG.aegis();
            var data = Solarion.get(sp);
            var magic = MagicState.get(sp);
            var price = AffinityScaling.price(sp, PlayerData.Affinity.ORDER, a.counterMana());
            if (magic.mana() < price.cost()) return;
            price.apply(sp);
            magic.spendForm(price.cost()).commit(sp);
            AEGIS_COUNTER_READY.put(sp.getUUID(), now + AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.ORDER, a.counterCooldownTicks()));

            double r = a.counterRadius() * AffinityScaling.range(data, PlayerData.Affinity.ORDER);
            var src = sp.damageSources().indirectMagic(sp, sp);
            for (var mob : server.getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(r),
                    e -> FormBehaviors.validTarget(sp, e) && e.distanceToSqr(sp) <= r * r)) {
                float dmg = AffinityScaling.damage(sp, mob, PlayerData.Affinity.ORDER, a.counterDamage());
                if (dmg > 0f) BranchEffects.hurt(sp, PlayerData.Affinity.ORDER, mob, src, dmg);
                Vec3 push = mob.position().subtract(sp.position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    mob.knockback(a.counterKnockback(), -push.x, -push.z);
                }
            }
            HereticVfxEntity.spawnLawHeal(server, sp.position().add(0, 0.15, 0), (float) Math.min(4.0, r * 0.72));
            server.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.95f, 1.35f);
        }

        @SubscribeEvent public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) return;
            var dash = DASHES.get(sp.getUUID());
            if (dash == null) return;
            if (!sp.isAlive() || sp.isSpectator() || !(sp.level() instanceof ServerLevel server)) {
                DASHES.remove(sp.getUUID());
                return;
            }
            var src = new ForgeGear.SkillHit(sp);
            for (var target : server.getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(1.5, 0.9, 1.5),
                    e -> FormBehaviors.validTarget(sp, e))) {
                if (!dash.hit.add(target.getUUID())) continue;
                float dmg = AffinityScaling.damage(sp, target, PlayerData.Affinity.ORDER, dash.damage);
                if (dmg > 0f) BranchEffects.hurt(sp, PlayerData.Affinity.ORDER, target, src, dmg);
                Vec3 push = Vec3.directionFromRotation(0f, sp.getYRot()).normalize();
                target.knockback(0.65, -push.x, -push.z);
                server.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 1.0, target.getZ(),
                        8, 0.3, 0.4, 0.3, 0.05);
            }
            if (--dash.ticks <= 0) DASHES.remove(sp.getUUID());
        }

        @SubscribeEvent public static void onLivingHurt(LivingHurtEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel server)) return;
            long now = server.getGameTime();
            if (event.getSource().is(DamageTypeTags.IS_FALL)
                    && now < FALL_IMMUNE_UNTIL.getOrDefault(sp.getUUID(), 0L)) {
                event.setCanceled(true);
                return;
            }
            if (event.getSource().getEntity() instanceof LawTempleEntities.LawAngelMob
                    && now < CHARM_WARD_UNTIL.getOrDefault(sp.getUUID(), 0L)) {
                event.setAmount((float) (event.getAmount() * (1.0 - CFG.charm().angelDamageReduction())));
            }
        }

        @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
            UUID id = event.getEntity().getUUID();
            DASHES.remove(id);
            FALL_IMMUNE_UNTIL.remove(id);
            CHARM_WARD_UNTIL.remove(id);
            AEGIS_COUNTER_READY.remove(id);
        }

        @SubscribeEvent public static void onServerStop(ServerStoppedEvent event) {
            DASHES.clear();
            FALL_IMMUNE_UNTIL.clear();
            CHARM_WARD_UNTIL.clear();
            AEGIS_COUNTER_READY.clear();
        }
    }
}
