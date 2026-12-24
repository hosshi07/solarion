package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/** Four unbreakable signature weapons dropped by Elisabeth's 4 Direct Lieutenants. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class CastleRewards {
    private static final WeakHashMap<ServerPlayer, Long> SWINGS = new WeakHashMap<>();

    static boolean isCustomSwing(ItemStack stack) {
        return stack.is(CastleMobs.GUAPAL_SCYTHE.get()) || stack.is(CastleMobs.DEMON_HEART_GREATSWORD.get());
    }

    @SubscribeEvent public static void onAttackEntity(AttackEntityEvent event) {
        var stack = event.getEntity().getMainHandItem();
        if (!isCustomSwing(stack)) return;
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer player) swing(player);
    }

    static void swing(ServerPlayer p) {
        if (p == null || !p.isAlive() || p.isSpectator() || Form.active(p)) return;
        var main = p.getMainHandItem();
        if (!isCustomSwing(main)) return;
        long now = p.level().getGameTime();
        if (now < SWINGS.getOrDefault(p, 0L)) return;

        var cfg = CastleMobs.CFG.rewards();
        if (main.is(CastleMobs.GUAPAL_SCYTHE.get())) {
            SWINGS.put(p, now + (long) Math.ceil(20.0 / cfg.guapalScytheSpeed()));
            p.resetAttackStrengthTicker();
            p.swing(InteractionHand.MAIN_HAND, true);
            reaperCleave(p, cfg);
        } else if (main.is(CastleMobs.DEMON_HEART_GREATSWORD.get())) {
            SWINGS.put(p, now + (long) Math.ceil(20.0 / cfg.demonGreatswordSpeed()));
            p.resetAttackStrengthTicker();
            p.swing(InteractionHand.MAIN_HAND, true);
            hellfireSlam(p, cfg);
        }
    }

    private static void reaperCleave(ServerPlayer p, CastleMobsRules.RewardSpec cfg) {
        double reach = cfg.guapalScytheReach();
        double minDot = Math.cos(Math.toRadians(cfg.guapalScytheSweepDegrees() * 0.5));
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 eye = p.getEyePosition();
        ServerLevel server = p.serverLevel();
        for (LivingEntity mob : server.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach),
                e -> FormBehaviors.validTarget(p, e)
                        && e.getBoundingBox().distanceToSqr(eye) <= reach * reach
                        && p.hasLineOfSight(e))) {
            Vec3 delta = mob.position().subtract(p.position()).multiply(1, 0, 1);
            if (delta.lengthSqr() > 1e-4 && delta.normalize().dot(forward) < minDot) continue;
            float dmg = (float) (cfg.guapalScytheDamage()
                    * Encounters.factor(mob, PlayerData.Affinity.CHAOS)
                    * Passives.power(p)
                    * (mob.getMobType() == MobType.UNDEAD ? cfg.guapalScytheUndeadMultiplier() : 1.0));
            if (mob.hurt(p.damageSources().playerAttack(p), dmg) && cfg.guapalScytheDebuffTicks() > 0) {
                mob.addEffect(new MobEffectInstance(MobEffects.WITHER, cfg.guapalScytheDebuffTicks(), 0));
                mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, cfg.guapalScytheDebuffTicks(), 0));
            }
        }
        HereticVfxEntity.reaperSweep(server, eye.add(0, -0.35, 0), p.getYRot(),
                (float) reach, (float) cfg.guapalScytheSweepDegrees());
        CastleMobs.playSound(p, "guapal_scythe");
    }

    private static void hellfireSlam(ServerPlayer p, CastleMobsRules.RewardSpec cfg) {
        double range = cfg.demonGreatswordLineRange();
        double halfWidth = cfg.demonGreatswordLineWidth() * 0.5;
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot()).normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        ServerLevel server = p.serverLevel();
        for (LivingEntity mob : server.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range + 1.0),
                e -> FormBehaviors.validTarget(p, e))) {
            Vec3 delta = mob.position().subtract(p.position());
            if (delta.y < -1.8 || delta.y > 2.8) continue;
            Vec3 horiz = new Vec3(delta.x, 0, delta.z);
            double along = horiz.dot(forward);
            double side = Math.abs(horiz.dot(right));
            if (along < -0.4 || along > range || side > halfWidth) continue;
            float dmg = (float) (cfg.demonGreatswordDamage()
                    * Encounters.factor(mob, PlayerData.Affinity.NATURE)
                    * Passives.power(p));
            if (mob.hurt(p.damageSources().playerAttack(p), dmg)) {
                mob.knockback(0.65, -forward.x, -forward.z);
                mob.setSecondsOnFire(2);
            }
        }
        HereticVfxEntity.hellfireLine(server, p.position(), p.getYRot(),
                (float) range, (float) cfg.demonGreatswordLineWidth());
        CastleMobs.playSound(p, "demon_slam");
    }

    private static void wireHandClient(Consumer<IClientItemExtensions> consumer) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                consumer.accept((IClientItemExtensions) CastleMobsClient.createWeaponHandExtension()));
    }

    // -----------------------------------------------------------------------
    // 1. アグラの黒枝杖 — SpellWand("black_branch") with R-key cycling & 4 abilities
    // -----------------------------------------------------------------------
    static final class AgraStaffItem extends SpellWand {
        AgraStaffItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC), "black_branch");
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var result = super.use(level, player, hand);
            if (result.getResult().consumesAction()) {
                if (!level.isClientSide && player instanceof ServerPlayer sp) {
                    CastleMobs.playSound(sp, "agra_cast");
                } else {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                            CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_STAFF_CAST, 9));
                }
            }
            return result;
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            wireHandClient(consumer);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var normal = book.normal();
            lines.add(Component.translatable("tooltip.solarion.agra_staff",
                    Math.round(normal.damage()), normal.mana()));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // -----------------------------------------------------------------------
    // 2. サタラトの幻影鈴 (unchanged in Stage 2)
    // -----------------------------------------------------------------------
    static final class SataratBellItem extends Item {
        SataratBellItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var magic = MagicState.get(caster);
                var price = MagicState.price(caster, cfg.sataratBellMana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                player.getCooldowns().addCooldown(this, cfg.sataratBellCooldownTicks());
                caster.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, cfg.sataratBellInvisTicks(), 0));
                caster.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, cfg.sataratBellSpeedTicks(), 1));
                server.sendParticles(ParticleTypes.LARGE_SMOKE, caster.getX(), caster.getY() + 0.8, caster.getZ(), 18, 0.4, 0.5, 0.4, 0.04);
                double r = cfg.sataratBellSlashRadius();
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(r),
                        e -> FormBehaviors.validTarget(caster, e) && caster.distanceToSqr(e) <= r * r)) {
                    target.hurt(caster.damageSources().playerAttack(caster), (float) cfg.sataratBellSlashDamage());
                }
                HereticVfxEntity.spawnSlashArc(server, caster.getEyePosition().add(0, -0.3, 0), caster.getYRot(), 0f, 3.0f);
                CastleMobs.playSound(caster, "satarat_mirage");
            }
            if (level.isClientSide) {
                Vec3 dir = player.getLookAngle().multiply(1, 0, 1).normalize();
                player.setDeltaMovement(dir.scale(CastleMobs.CFG.rewards().sataratBellDashSpeed()).add(0, 0.16, 0));
            }
            player.swing(hand);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.satarat_bell", (int) Math.round(cfg.sataratBellSlashDamage()), cfg.sataratBellMana()));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // -----------------------------------------------------------------------
    // 3. 死神の鎌 (Chaos) — horizontal cleave + wall-piercing 3D spinning scythe
    // -----------------------------------------------------------------------
    static final class GuapalScytheItem extends Item {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        GuapalScytheItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
            var cfg = CastleMobs.CFG.rewards();
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                            "Guapal scythe damage", cfg.guapalScytheDamage() - baseAttack, AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                            "Guapal scythe speed", cfg.guapalScytheSpeed() - Attributes.ATTACK_SPEED.getDefaultValue(),
                            AttributeModifier.Operation.ADDITION));
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            wireHandClient(consumer);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var magic = MagicState.get(caster);
                var price = MagicState.price(caster, cfg.guapalScytheMana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                Vec3 look = caster.getLookAngle().normalize();
                int maxTicks = Math.max(40, (int) Math.ceil(cfg.guapalScytheThrowRange() / cfg.guapalScytheThrowSpeed()) + 12);
                CastleProjectile.fire(server, caster, CastleProjectile.KIND_REAPER_SCYTHE, 0,
                        caster.getEyePosition().add(look.scale(0.95)), look,
                        (float) cfg.guapalScytheThrowDamage(), cfg.guapalScytheThrowSpeed(),
                        maxTicks, cfg.guapalScytheDebuffTicks(), true, cfg.guapalScytheThrowRange());
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                player.getCooldowns().addCooldown(this, cfg.guapalScytheCooldownTicks());
                CastleMobs.playSound(caster, "guapal_scythe");
            }
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_SCYTHE_THROW, 10));
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.guapal_scythe",
                    (int) Math.round(cfg.guapalScytheThrowDamage()),
                    (int) Math.round(cfg.guapalScytheThrowRange()),
                    cfg.guapalScytheMana(),
                    cfg.guapalScytheCooldownTicks() / 20));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // -----------------------------------------------------------------------
    // 4. 地獄の豪剣 (Nature) — overhead 5-block wave + downward radial plunge (60 dmg)
    // -----------------------------------------------------------------------
    static final class DemonGreatswordItem extends Item {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        DemonGreatswordItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
            var cfg = CastleMobs.CFG.rewards();
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                            "Demon greatsword damage", cfg.demonGreatswordDamage() - baseAttack, AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                            "Demon greatsword speed", cfg.demonGreatswordSpeed() - Attributes.ATTACK_SPEED.getDefaultValue(),
                            AttributeModifier.Operation.ADDITION));
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            wireHandClient(consumer);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var magic = MagicState.get(caster);
                var price = MagicState.price(caster, cfg.demonGreatswordMana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                double r = cfg.demonGreatswordWaveRadius();
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(r),
                        e -> FormBehaviors.validTarget(caster, e) && caster.distanceToSqr(e) <= r * r)) {
                    float dmg = (float) (cfg.demonGreatswordWaveDamage()
                            * Encounters.factor(target, PlayerData.Affinity.NATURE)
                            * Passives.power(caster));
                    target.hurt(caster.damageSources().playerAttack(caster), dmg);
                    Vec3 push = target.position().subtract(caster.position()).multiply(1, 0, 1);
                    if (push.lengthSqr() > 1e-4) {
                        push = push.normalize();
                        target.knockback(cfg.demonGreatswordWaveKnockback(), -push.x, -push.z);
                        target.setDeltaMovement(target.getDeltaMovement().add(0, 0.32, 0));
                    }
                    target.setSecondsOnFire(5);
                }
                HereticVfxEntity.hellfireRadial(server, caster.position(), (float) r);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                player.getCooldowns().addCooldown(this, cfg.demonGreatswordCooldownTicks());
                CastleMobs.playSound(caster, "demon_slam");
            }
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_SWORD_PLUNGE, 16));
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.demon_heart_greatsword",
                    (int) Math.round(cfg.demonGreatswordLineRange()),
                    (int) Math.round(cfg.demonGreatswordWaveDamage()),
                    cfg.demonGreatswordMana(),
                    cfg.demonGreatswordCooldownTicks() / 20));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // -----------------------------------------------------------------------
    // 5. Stage 3 Material Drop Items (破れた魔導書 / ヴァンパイアの牙)
    // -----------------------------------------------------------------------
    static final class CastleMaterialItem extends Item {
        private final String tooltipKey;

        CastleMaterialItem(String tooltipKey) {
            super(new Properties().rarity(Rarity.UNCOMMON));
            this.tooltipKey = tooltipKey;
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(tooltipKey));
        }
    }

    // -----------------------------------------------------------------------
    // 6. 黒騎士の剣 — Vanilla left-click sword (10 dmg, durability) + Right-click purple Chaos wave
    // -----------------------------------------------------------------------
    static final class DarkKnightSwordItem extends net.minecraft.world.item.SwordItem {
        private static final net.minecraft.world.item.Tier TIER = new net.minecraft.world.item.Tier() {
            @Override public int getUses() { return CastleMobs.CFG.rewards().darkKnightSwordDurability(); }
            @Override public float getSpeed() { return 8.0f; }
            @Override public float getAttackDamageBonus() { return 0.0f; }
            @Override public int getLevel() { return 3; }
            @Override public int getEnchantmentValue() { return 14; }
            @Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() {
                return net.minecraft.world.item.crafting.Ingredient.of(HereticForest.SILVER_INGOT.get());
            }
        };

        DarkKnightSwordItem() {
            super(TIER,
                    (int) Math.round(CastleMobs.CFG.rewards().darkKnightSwordDamage()) - 1,
                    (float) (CastleMobs.CFG.rewards().darkKnightSwordSpeed() - 4.0),
                    new Properties().rarity(Rarity.RARE));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var magic = MagicState.get(caster);
                var price = MagicState.price(caster, cfg.darkKnightSwordMana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                Vec3 look = caster.getLookAngle().normalize();
                int maxTicks = Math.max(20, (int) Math.ceil(cfg.darkKnightSwordWaveRange() / cfg.darkKnightSwordWaveSpeed()) + 6);
                CastleProjectile.fire(server, caster, CastleProjectile.KIND_DARK_SLASH, 0,
                        caster.getEyePosition().add(look.scale(0.85)), look,
                        (float) cfg.darkKnightSwordWaveDamage(), cfg.darkKnightSwordWaveSpeed(),
                        maxTicks, 0, true, cfg.darkKnightSwordWaveRange());
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                player.getCooldowns().addCooldown(this, cfg.darkKnightSwordCooldownTicks());
                stack.hurtAndBreak(1, caster, p -> p.broadcastBreakEvent(hand));
                CastleMobs.playSound(caster, "dark_knight_slash");
            }
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HereticVfxClient.playDarkKnightSlash(player));
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.dark_knight_sword",
                    (int) Math.round(cfg.darkKnightSwordWaveDamage()),
                    cfg.darkKnightSwordMana(),
                    cfg.darkKnightSwordCooldownTicks() / 20));
        }
    }
}
