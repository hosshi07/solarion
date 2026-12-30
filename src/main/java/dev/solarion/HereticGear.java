package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class HereticGear {
    private static final WeakHashMap<ServerPlayer, Long> WARD_SOUND_COOLDOWN = new WeakHashMap<>();
    private static final UUID CHEST_HP_UUID = UUID.fromString("4b7f82c1-1a6d-4e92-9f0c-2c3a4b5d6e01");
    private static final UUID LEGS_KB_UUID = UUID.fromString("4b7f82c1-1a6d-4e92-9f0c-2c3a4b5d6e02");
    private static final UUID BOOTS_SPD_UUID = UUID.fromString("4b7f82c1-1a6d-4e92-9f0c-2c3a4b5d6e03");
    private static final int[] ARMOR_BASE_DURABILITY = {13, 15, 16, 11};

    static final ArmorMaterial HERETIC_ARMOR_MATERIAL = new ArmorMaterial() {
        private int defenseFor(ArmorItem.Type type) {
            var a = HereticForest.SETTINGS.armor();
            return switch (type) {
                case HELMET -> a.helmetDefense();
                case CHESTPLATE -> a.chestDefense();
                case LEGGINGS -> a.legsDefense();
                case BOOTS -> a.bootsDefense();
            };
        }

        @Override public int getDurabilityForType(ArmorItem.Type type) {
            int mult = HereticForest.SETTINGS.armor().durabilityMultiplier();
            return mult <= 0 ? 0 : ARMOR_BASE_DURABILITY[type.getSlot().getIndex()] * mult;
        }

        @Override public int getDefenseForType(ArmorItem.Type type) {
            return defenseFor(type);
        }

        @Override public int getEnchantmentValue() {
            return HereticForest.SETTINGS.armor().enchantability();
        }

        @Override public SoundEvent getEquipSound() {
            return SoundEvents.ARMOR_EQUIP_IRON;
        }

        @Override public Ingredient getRepairIngredient() {
            return Ingredient.of(HereticForest.SILVER_INGOT.get());
        }

        @Override public String getName() {
            return Solarion.ID + ":heretic_hunter";
        }

        @Override public float getToughness() {
            return HereticForest.SETTINGS.armor().toughness();
        }

        @Override public float getKnockbackResistance() {
            return 0.0f;
        }
    };

    static boolean isUndead(LivingEntity entity) {
        return entity != null && entity.getMobType() == MobType.UNDEAD;
    }

    static boolean hasFullHereticArmor(LivingEntity entity) {
        return entity != null
                && entity.getItemBySlot(EquipmentSlot.HEAD).is(HereticForest.HERETIC_HELMET.get())
                && entity.getItemBySlot(EquipmentSlot.CHEST).is(HereticForest.HERETIC_CHESTPLATE.get())
                && entity.getItemBySlot(EquipmentSlot.LEGS).is(HereticForest.HERETIC_LEGGINGS.get())
                && entity.getItemBySlot(EquipmentSlot.FEET).is(HereticForest.HERETIC_BOOTS.get());
    }

    static void emitSilverSpark(ServerLevel level, Entity target) {
        double cx = target.getX();
        double cy = target.getY() + target.getBbHeight() * 0.55;
        double cz = target.getZ();
        var rand = level.random;
        for (int i = 0; i < 18; i++) {
            double a = (Math.PI * 2 * i) / 18.0;
            double r = 0.25 + rand.nextDouble() * 0.45;
            level.sendParticles(HereticForest.SILVER_SPARK.get(),
                    cx + Math.cos(a) * r, cy + (rand.nextDouble() - 0.5) * 0.6, cz + Math.sin(a) * r,
                    1, Math.cos(a) * 0.14, (rand.nextDouble() - 0.3) * 0.12, Math.sin(a) * 0.14, 0.08);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 16, 0.38, 0.45, 0.38, 0.22);
        level.sendParticles(ParticleTypes.CRIT, cx, cy, cz, 8, 0.28, 0.35, 0.28, 0.12);
        HereticForest.playSound(target, "silver_spark");
    }

    static final class SilverKnifeItem extends Item {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        SilverKnifeItem() {
            super(new Properties().stacksTo(1).durability(HereticForest.SETTINGS.gear().silverKnifeDurability()));
            var cfg = HereticForest.SETTINGS.gear();
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                            "Silver knife damage", cfg.silverKnifeDamage() - baseAttack, AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                            "Silver knife speed", cfg.silverKnifeSpeed() - Attributes.ATTACK_SPEED.getDefaultValue(),
                            AttributeModifier.Operation.ADDITION));
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            stack.hurtAndBreak(1, attacker, e -> e.broadcastBreakEvent(EquipmentSlot.MAINHAND));
            return true;
        }

        @Override public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
            return repair.is(HereticForest.SILVER_INGOT.get()) || super.isValidRepairItem(toRepair, repair);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = HereticForest.SETTINGS.gear();
            lines.add(Component.translatable("tooltip.solarion.silver_knife", cfg.silverKnifeUndeadMultiplier()));
        }
    }

    static final class SilverBulletItem extends Item implements DebugItems.AbilityItem {
        SilverBulletItem() {
            super(new Properties().stacksTo(1));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = HereticForest.SETTINGS.gear();
                var data = Solarion.get(caster);
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",cfg.silverBulletMana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                if (!HereticProjectile.fireSilverBullet(server, player, stack)) return InteractionResultHolder.fail(stack);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                if(!DebugItems.unlimited(player)) player.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"cooldown",cfg.silverBulletCooldownTicks())));
                HereticForest.playSound(player, "silver_bullet_fire");
                var muzzle = player.getEyePosition().add(player.getLookAngle().scale(0.85));
                server.sendParticles(HereticForest.SILVER_SPARK.get(),
                        muzzle.x, muzzle.y - 0.12, muzzle.z, 10, 0.12, 0.12, 0.12, 0.06);
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        muzzle.x, muzzle.y - 0.12, muzzle.z, 8, 0.14, 0.14, 0.14, 0.1);
            }
            player.swing(hand);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = HereticForest.SETTINGS.gear();
            lines.add(Component.translatable("tooltip.solarion.silver_bullet",
                    WeaponTooltip.power(stack,cfg.silverBulletDamage()), cfg.silverBulletUndeadMultiplier()));
            lines.add(Component.translatable("tooltip.solarion.silver_bullet_mana", WeaponTooltip.mana(stack,cfg.silverBulletMana())));
            lines.add(Component.translatable("tooltip.solarion.silver_bullet_cd",
                    WeaponTooltip.cooldown(stack,cfg.silverBulletCooldownTicks())));
            WeaponTooltip.extra(lines,stack,"distance",ForgeGear.number(cfg.silverBulletSpeed()
                    * Math.round(cfg.silverBulletMaxTicks()*ForgeGear.reach(stack))));
        }
    }

    static final class HolyCrossItem extends Item {
        HolyCrossItem() {
            super(new Properties().stacksTo(1));
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            int pct = (int) Math.round(HereticForest.SETTINGS.gear().holyCrossUndeadReduction() * 100.0);
            lines.add(Component.translatable("tooltip.solarion.holy_cross", pct));
        }
    }

    static final class HereticArmorItem extends ArmorItem {
        private final Multimap<Attribute, AttributeModifier> bonusModifiers;

        HereticArmorItem(ArmorItem.Type type) {
            super(HERETIC_ARMOR_MATERIAL, type, new Properties().stacksTo(1));
            var a = HereticForest.SETTINGS.armor();
            var builder = ImmutableMultimap.<Attribute, AttributeModifier>builder();
            builder.putAll(super.getDefaultAttributeModifiers(type.getSlot()));
            switch (type) {
                case CHESTPLATE -> builder.put(Attributes.MAX_HEALTH, new AttributeModifier(
                        CHEST_HP_UUID, "Heretic chest vitality", a.chestBonusHp(), AttributeModifier.Operation.ADDITION));
                case LEGGINGS -> builder.put(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(
                        LEGS_KB_UUID, "Heretic legs steadiness", a.legsBonusKnockbackResistance(), AttributeModifier.Operation.ADDITION));
                case BOOTS -> builder.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(
                        BOOTS_SPD_UUID, "Heretic boots swiftness", a.bootsSpeedBonus(), AttributeModifier.Operation.MULTIPLY_TOTAL));
                default -> {}
            }
            bonusModifiers = builder.build();
        }

        @Override public boolean isDamageable(ItemStack stack) {
            return HereticForest.SETTINGS.armor().durabilityMultiplier() > 0 && super.isDamageable(stack);
        }

        @Override public boolean isBarVisible(ItemStack stack) {
            return HereticForest.SETTINGS.armor().durabilityMultiplier() > 0 && super.isBarVisible(stack);
        }

        @Override public void setDamage(ItemStack stack, int damage) {
            if (HereticForest.SETTINGS.armor().durabilityMultiplier() > 0) super.setDamage(stack, damage);
        }

        @Override public boolean isEnchantable(ItemStack stack) {
            return true;
        }

        @Override public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
            return Solarion.ID + ":textures/models/armor/heretic_hunter_3d.png";
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            consumer.accept(new IClientItemExtensions() {
                @Override public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(
                        LivingEntity living, ItemStack stack, EquipmentSlot slot,
                        net.minecraft.client.model.HumanoidModel<?> original) {
                    return HereticArmorClient.model(living, slot, original);
                }
            });
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == type.getSlot() ? bonusModifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var a = HereticForest.SETTINGS.armor();
            switch (type) {
                case HELMET -> lines.add(Component.translatable("tooltip.solarion.heretic_helmet"));
                case CHESTPLATE -> lines.add(Component.translatable("tooltip.solarion.heretic_chestplate",
                        (int) Math.round(a.chestBonusHp()),
                        (int) Math.round(a.chestUndeadReduction() * 100.0)));
                case LEGGINGS -> lines.add(Component.translatable("tooltip.solarion.heretic_leggings",
                        (int) Math.round(a.legsBonusKnockbackResistance() * 100.0)));
                case BOOTS -> lines.add(Component.translatable("tooltip.solarion.heretic_boots",
                        (int) Math.round(a.bootsSpeedBonus() * 100.0)));
            }
            if (a.durabilityMultiplier() <= 0) {
                lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            }
            lines.add(Component.translatable("tooltip.solarion.heretic_set_bonus",
                    (int) Math.round(a.fullSetUndeadDamageBonus() * 100.0),
                    (int) Math.round(a.fullSetKillHeal())));
        }
    }

    static final class FangClawsItem extends Item {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        FangClawsItem() {
            super(new Properties().stacksTo(1).durability(HereticForest.SETTINGS.extraGear().fangClawsDurability()));
            var cfg = HereticForest.SETTINGS.extraGear();
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                            "Fang claws damage", cfg.fangClawsDamage() - baseAttack, AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                            "Fang claws speed", cfg.fangClawsSpeed() - Attributes.ATTACK_SPEED.getDefaultValue(),
                            AttributeModifier.Operation.ADDITION));
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            stack.hurtAndBreak(1, attacker, e -> e.broadcastBreakEvent(EquipmentSlot.MAINHAND));
            return true;
        }

        @Override public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
            return repair.is(HereticForest.SILVERED_FANG.get()) || super.isValidRepairItem(toRepair, repair);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = HereticForest.SETTINGS.extraGear();
            lines.add(Component.translatable("tooltip.solarion.fang_claws",
                    cfg.fangClawsUndeadMultiplier(),
                    String.format(java.util.Locale.ROOT, "%.1f", cfg.fangClawsSpeedTicks() / 20.0)));
        }
    }

    static final class VoltaicCenserItem extends Item implements DebugItems.AbilityItem {
        VoltaicCenserItem() {
            super(new Properties().stacksTo(1));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = HereticForest.SETTINGS.extraGear();
                var data = Solarion.get(caster);
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"mana_cost",cfg.censerMana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                if(!DebugItems.unlimited(player)) player.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"cooldown",cfg.censerCooldownTicks())));

                caster.removeEffect(MobEffects.WEAKNESS);
                caster.removeEffect(MobEffects.POISON);
                caster.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);

                double radius = cfg.censerRadius() * AffinityScaling.range(data, PlayerData.Affinity.NATURE) * ForgeGear.reach(stack);
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class,
                        caster.getBoundingBox().inflate(radius),
                        e -> FormBehaviors.validTarget(caster, e) && caster.distanceToSqr(e) <= radius * radius)) {
                    double baseDmg = cfg.censerDamage() * (isUndead(target) ? cfg.censerUndeadMultiplier() : 1.0);
                    float dmg = AffinityScaling.damage(caster, target, PlayerData.Affinity.NATURE, baseDmg * ForgeGear.power(stack));
                    if (dmg > 0f) BranchEffects.hurt(caster,PlayerData.Affinity.NATURE,target,caster.damageSources().indirectMagic(caster, caster),dmg);
                    Vec3 push = target.position().subtract(caster.position()).multiply(1, 0, 1);
                    if (push.lengthSqr() > 1e-4) {
                        push = push.normalize();
                        target.knockback(cfg.censerKnockback(), -push.x, -push.z);
                    }
                    if (cfg.censerSlowTicks() > 0) {
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                                BranchEffects.natureDuration(caster,data,cfg.censerSlowTicks()), cfg.censerSlowAmplifier()));
                    }
                }
                for (int i = 0; i < 32; i++) {
                    double a = (Math.PI * 2 * i) / 32.0;
                    double x = caster.getX() + Math.cos(a) * radius * 0.65;
                    double z = caster.getZ() + Math.sin(a) * radius * 0.65;
                    server.sendParticles(HereticForest.SILVER_SPARK.get(), x, caster.getY() + 0.6, z,
                            1, Math.cos(a) * 0.25, 0.08, Math.sin(a) * 0.25, 0.08);
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, caster.getY() + 0.85, z,
                            1, Math.cos(a) * 0.18, 0.12, Math.sin(a) * 0.18, 0.1);
                }
                HereticForest.playSound(caster, "silver_spark");
                HereticForest.playSound(caster, "holy_ward");
            }
            player.swing(hand);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = HereticForest.SETTINGS.extraGear();
            lines.add(Component.translatable("tooltip.solarion.voltaic_censer",
                    WeaponTooltip.reach(stack,cfg.censerRadius()),
                    WeaponTooltip.power(stack,cfg.censerDamage()),
                    cfg.censerUndeadMultiplier()));
            lines.add(Component.translatable("tooltip.solarion.voltaic_censer_cost",
                    WeaponTooltip.mana(stack,cfg.censerMana()),
                    WeaponTooltip.cooldown(stack,cfg.censerCooldownTicks())));
        }
    }

    static final class CrimsonElixirItem extends Item {
        CrimsonElixirItem() {
            super(new Properties().stacksTo(HereticForest.SETTINGS.extraGear().elixirMaxStack()));
        }

        @Override public int getUseDuration(ItemStack stack) {
            return HereticForest.SETTINGS.extraGear().elixirUseTicks();
        }

        @Override public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.DRINK;
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && Form.active(serverPlayer)) {
                return InteractionResultHolder.fail(stack);
            }
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }

        @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            var cfg = HereticForest.SETTINGS.extraGear();
            if (!level.isClientSide && entity instanceof ServerPlayer player) {
                player.heal((float) cfg.elixirHeal());
                var magic = MagicState.get(player);
                magic.recharge(cfg.elixirMana(), MagicState.capacity(player)).commit(player);
                if (cfg.elixirRegenTicks() > 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,
                            cfg.elixirRegenTicks(), cfg.elixirRegenAmplifier()));
                }
                player.getCooldowns().addCooldown(this, cfg.elixirCooldownTicks());
                HereticForest.playSound(player, "noble_blood_refill");
                if (level instanceof ServerLevel server) {
                    server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                            player.getX(), player.getY() + 1.0, player.getZ(),
                            14, 0.35, 0.5, 0.35, 0.05);
                }
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                    var bottle = new ItemStack(Items.GLASS_BOTTLE);
                    if (stack.isEmpty()) return bottle;
                    if (!player.getInventory().add(bottle)) player.drop(bottle, false);
                }
            }
            return stack;
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = HereticForest.SETTINGS.extraGear();
            lines.add(Component.translatable("tooltip.solarion.crimson_elixir",
                    (int) Math.round(cfg.elixirHeal()),
                    cfg.elixirMana(),
                    String.format(java.util.Locale.ROOT, "%.0f", cfg.elixirRegenTicks() / 20.0)));
        }
    }

    @SubscribeEvent public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0f) return;
        var cfg = HereticForest.SETTINGS.gear();
        var extra = HereticForest.SETTINGS.extraGear();
        var armorCfg = HereticForest.SETTINGS.armor();
        var victim = event.getEntity();

        // Silver Knife: 2x damage + crackling sparks & SFX against undead
        if (event.getSource().getEntity() instanceof LivingEntity attacker
                && event.getSource().getDirectEntity() == attacker
                && attacker.getMainHandItem().is(HereticForest.SILVER_KNIFE.get())
                && isUndead(victim)) {
            event.setAmount((float) (event.getAmount() * cfg.silverKnifeUndeadMultiplier()));
            if (victim.level() instanceof ServerLevel server) {
                emitSilverSpark(server, victim);
            }
        }

        // Fang Claws: undead multiplier + sparks + brief speed boost on hit
        if (event.getSource().getEntity() instanceof LivingEntity attacker
                && event.getSource().getDirectEntity() == attacker
                && attacker.getMainHandItem().is(HereticForest.FANG_CLAWS.get())) {
            if (isUndead(victim)) {
                event.setAmount((float) (event.getAmount() * extra.fangClawsUndeadMultiplier()));
                if (victim.level() instanceof ServerLevel server) {
                    emitSilverSpark(server, victim);
                }
            }
            if (extra.fangClawsSpeedTicks() > 0) {
                attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, extra.fangClawsSpeedTicks(), 0));
            }
        }

        // Heretic Hunter full-set bonus: bonus damage vs undead
        if (event.getSource().getEntity() instanceof LivingEntity attacker
                && hasFullHereticArmor(attacker)
                && isUndead(victim)) {
            event.setAmount((float) (event.getAmount() * (1.0 + armorCfg.fullSetUndeadDamageBonus())));
        }

        // Heretic Hunter chestplate: undead damage reduction
        if (victim.getItemBySlot(EquipmentSlot.CHEST).is(HereticForest.HERETIC_CHESTPLATE.get())
                && event.getSource().getEntity() instanceof LivingEntity enemy
                && isUndead(enemy)) {
            event.setAmount((float) (event.getAmount() * (1.0 - armorCfg.chestUndeadReduction())));
        }

        // Holy Cross: offhand damage reduction against undead attackers
        if (victim instanceof ServerPlayer player
                && player.getOffhandItem().is(HereticForest.HOLY_CROSS.get())
                && event.getSource().getEntity() instanceof LivingEntity enemy
                && isUndead(enemy)) {
            float reduced = (float) (event.getAmount() * (1.0 - cfg.holyCrossUndeadReduction()));
            event.setAmount(reduced);
            if (player.level() instanceof ServerLevel server) {
                for (int i = 0; i < 12; i++) {
                    double a = (Math.PI * 2 * i) / 12.0;
                    server.sendParticles(HereticForest.SILVER_SPARK.get(),
                            player.getX() + Math.cos(a) * 0.78, player.getY() + 1.0,
                            player.getZ() + Math.sin(a) * 0.78, 1, 0, 0.04, 0, 0.01);
                }
                long now = server.getGameTime();
                if (now >= WARD_SOUND_COOLDOWN.getOrDefault(player, 0L)) {
                    WARD_SOUND_COOLDOWN.put(player, now + cfg.holyCrossSoundCooldownTicks());
                    HereticForest.playSound(player, "holy_ward");
                }
            }
        }
    }

    @SubscribeEvent public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity killer)) return;
        if (!hasFullHereticArmor(killer)) return;
        double heal = HereticForest.SETTINGS.armor().fullSetKillHeal();
        if (heal <= 0) return;
        killer.heal((float) heal);
        if (killer.level() instanceof ServerLevel server) {
            server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                    killer.getX(), killer.getY() + 1.1, killer.getZ(), 6, 0.3, 0.35, 0.3, 0.03);
            server.sendParticles(HereticForest.SILVER_SPARK.get(),
                    killer.getX(), killer.getY() + 1.1, killer.getZ(), 4, 0.25, 0.3, 0.25, 0.03);
        }
    }

    @SubscribeEvent public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        int interval = HereticForest.SETTINGS.armor().helmetCleanseIntervalTicks();
        if (player.tickCount % interval != 0) return;
        if (player.getItemBySlot(EquipmentSlot.HEAD).is(HereticForest.HERETIC_HELMET.get())
                && player.removeEffect(MobEffects.WEAKNESS)) {
            player.serverLevel().sendParticles(HereticForest.SILVER_SPARK.get(),
                    player.getX(), player.getY() + player.getEyeHeight(), player.getZ(),
                    8, 0.25, 0.2, 0.25, 0.04);
        }
    }
}
