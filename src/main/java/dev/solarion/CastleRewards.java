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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Four unbreakable signature weapons dropped by Elisabeth's 4 Direct Lieutenants. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class CastleRewards {
    private static final List<PendingSigil> PENDING_SIGILS = new ArrayList<>();

    private static final class PendingSigil {
        final ServerLevel level;
        final ServerPlayer owner;
        final Vec3 pos;
        final float radius;
        final float damage;
        final int element;
        int ticks;

        PendingSigil(ServerLevel level, ServerPlayer owner, Vec3 pos, float radius, float damage, int element, int ticks) {
            this.level = level;
            this.owner = owner;
            this.pos = pos;
            this.radius = radius;
            this.damage = damage;
            this.element = element;
            this.ticks = ticks;
        }
    }

    @SubscribeEvent public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING_SIGILS.isEmpty()) return;
        var it = PENDING_SIGILS.iterator();
        while (it.hasNext()) {
            var s = it.next();
            if (--s.ticks > 0) continue;
            it.remove();
            if (!s.owner.isAlive()) continue;
            var box = new AABB(s.pos.x - s.radius, s.pos.y - 1.5, s.pos.z - s.radius,
                    s.pos.x + s.radius, s.pos.y + 4.0, s.pos.z + s.radius);
            for (LivingEntity hit : s.level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> FormBehaviors.validTarget(s.owner, e) && e.position().subtract(s.pos).horizontalDistance() <= s.radius)) {
                hit.hurt(s.owner.damageSources().indirectMagic(s.owner, s.owner), s.damage);
                switch (s.element) {
                    case 1 -> hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                    case 2 -> hit.addEffect(new MobEffectInstance(MobEffects.POISON, 70, 0));
                    case 3 -> hit.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));
                    default -> hit.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
                }
            }
            HereticVfxEntity.spawnCrimsonNova(s.level, s.pos.add(0, 0.35, 0), s.radius, 10);
        }
    }

    @SubscribeEvent public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0f) return;
        if (event.getSource().getEntity() instanceof LivingEntity attacker
                && event.getSource().getDirectEntity() == attacker
                && attacker.getMainHandItem().is(CastleMobs.GUAPAL_SCYTHE.get())) {
            var victim = event.getEntity();
            if (victim.getMobType() == MobType.UNDEAD) {
                event.setAmount((float) (event.getAmount() * CastleMobs.CFG.rewards().guapalScytheUndeadMultiplier()));
            }
            int dt = CastleMobs.CFG.rewards().guapalScytheDebuffTicks();
            if (dt > 0) {
                victim.addEffect(new MobEffectInstance(MobEffects.WITHER, dt, 0));
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dt, 0));
            }
        }
    }

    static final class AgraStaffItem extends Item {
        AgraStaffItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var magic = MagicState.get(caster);
                var price = MagicState.price(caster, cfg.agraStaffMana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                int el = stack.getOrCreateTag().getInt("AgraElement") & 3;
                stack.getOrCreateTag().putInt("AgraElement", (el + 1) & 3);
                double range = cfg.agraStaffRange();
                Vec3 eye = caster.getEyePosition();
                Vec3 look = caster.getLookAngle();
                LivingEntity target = server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range),
                                e -> FormBehaviors.validTarget(caster, e) && caster.distanceToSqr(e) <= range * range && caster.hasLineOfSight(e))
                        .stream()
                        .filter(e -> e.getEyePosition().subtract(eye).normalize().dot(look) >= Math.cos(Math.toRadians(28)))
                        .max(Comparator.comparingDouble(e -> e.getEyePosition().subtract(eye).normalize().dot(look)))
                        .orElse(null);
                Vec3 sigilPos = target != null ? target.position() : caster.pick(Math.min(18.0, range), 1f, false).getLocation();
                HereticVfxEntity.spawnBloodSigil(server, sigilPos, (float) cfg.agraStaffRadius(), 18);
                PENDING_SIGILS.add(new PendingSigil(server, caster, sigilPos, (float) cfg.agraStaffRadius(),
                        (float) cfg.agraStaffDamage(), el, 18));
                CastleProjectile.fire(server, caster, CastleProjectile.KIND_ARCANE_ORB, el,
                        eye.add(look.scale(0.8)), look, (float) (cfg.agraStaffDamage() * 0.75), 1.45, 42, 60, true);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                player.getCooldowns().addCooldown(this, cfg.agraStaffCooldownTicks());
                CastleMobs.playSound(caster, "agra_cast");
            }
            player.swing(hand);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.agra_staff", (int) Math.round(cfg.agraStaffDamage()), cfg.agraStaffMana()));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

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
                CastleProjectile.fire(server, caster, CastleProjectile.KIND_REAPER_SCYTHE, 0,
                        caster.getEyePosition().add(look.scale(0.9)), look,
                        (float) cfg.guapalScytheThrowDamage(), cfg.guapalScytheThrowSpeed(),
                        40, cfg.guapalScytheDebuffTicks(), true);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                player.getCooldowns().addCooldown(this, cfg.guapalScytheCooldownTicks());
                CastleMobs.playSound(caster, "guapal_scythe");
            }
            player.swing(hand);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.guapal_scythe",
                    (int) Math.round(cfg.guapalScytheThrowDamage()), cfg.guapalScytheUndeadMultiplier(), cfg.guapalScytheMana()));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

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
                    target.hurt(caster.damageSources().playerAttack(caster), (float) cfg.demonGreatswordWaveDamage());
                    Vec3 push = target.position().subtract(caster.position()).multiply(1, 0, 1);
                    if (push.lengthSqr() > 1e-4) {
                        push = push.normalize();
                        target.knockback(cfg.demonGreatswordWaveKnockback(), -push.x, -push.z);
                    }
                    target.setSecondsOnFire(4);
                }
                HereticVfxEntity.spawnCrimsonNova(server, caster.position().add(0, 0.35, 0), (float) r, 12);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                player.getCooldowns().addCooldown(this, cfg.demonGreatswordCooldownTicks());
                CastleMobs.playSound(caster, "demon_slam");
            }
            player.swing(hand);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.demon_heart_greatsword",
                    (int) Math.round(cfg.demonGreatswordWaveDamage()), cfg.demonGreatswordMana()));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }
}
