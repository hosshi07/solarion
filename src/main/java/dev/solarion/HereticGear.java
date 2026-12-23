package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class HereticGear {
    private static final WeakHashMap<ServerPlayer, Long> WARD_SOUND_COOLDOWN = new WeakHashMap<>();

    static boolean isUndead(LivingEntity entity) {
        return entity != null && entity.getMobType() == MobType.UNDEAD;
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

    static final class SilverBulletItem extends Item {
        SilverBulletItem() {
            super(new Properties().stacksTo(1));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = HereticForest.SETTINGS.gear();
                var magic = MagicState.get(caster);
                var price = MagicState.price(caster, cfg.silverBulletMana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                if (!HereticProjectile.fireSilverBullet(server, player)) return InteractionResultHolder.fail(stack);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                player.getCooldowns().addCooldown(this, cfg.silverBulletCooldownTicks());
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
                    (int) Math.round(cfg.silverBulletDamage()), cfg.silverBulletUndeadMultiplier()));
            lines.add(Component.translatable("tooltip.solarion.silver_bullet_mana", cfg.silverBulletMana()));
            lines.add(Component.translatable("tooltip.solarion.silver_bullet_cd",
                    String.format(java.util.Locale.ROOT, "%.1f", cfg.silverBulletCooldownTicks() / 20.0)));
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

    @SubscribeEvent public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0f) return;
        var cfg = HereticForest.SETTINGS.gear();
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
}
