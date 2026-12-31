package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import static dev.solarion.PetalRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class FlowerBlade extends Item implements DebugItems.AbilityItem, GeoItem {
    private final Multimap<Attribute,AttributeModifier> bonuses;
    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private static final WeakHashMap<ServerPlayer,Long> swings=new WeakHashMap<>();
    private static final String ROOT="solarion_briar";

    FlowerBlade() {
        super(new Properties().stacksTo(1));
        bonuses=ImmutableMultimap.of(Attributes.ATTACK_DAMAGE,new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                "Flower blade",DATA.attack()-Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE),AttributeModifier.Operation.ADDITION),
                Attributes.ATTACK_SPEED,new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                "Flower blade speed",DATA.speed()-Attributes.ATTACK_SPEED.getDefaultValue(),AttributeModifier.Operation.ADDITION));
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private FlowerBladeGeoRenderer renderer;
            @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new FlowerBladeGeoRenderer();
                return renderer;
            }
        });
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, FlowerBladeMotion.CONTROLLER, 2,
                state -> state.setAndContinue(FlowerBladeMotion.IDLE))
                .triggerableAnim(FlowerBladeMotion.TRIG_SLASH, FlowerBladeMotion.SLASH)
                .triggerableAnim(FlowerBladeMotion.TRIG_BIND, FlowerBladeMotion.BIND));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    @Override public Multimap<Attribute,AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot==EquipmentSlot.MAINHAND ? bonuses : super.getDefaultAttributeModifiers(slot);
    }
    @Override public boolean isEnchantable(ItemStack stack) { return false; }
    @Override public boolean isBookEnchantable(ItemStack stack,ItemStack book) { return false; }
    @Override public boolean canApplyAtEnchantingTable(ItemStack stack,Enchantment enchantment) { return false; }

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("blade.solarion.sweep"));
        lines.add(Component.translatable("blade.solarion.bind",WeaponTooltip.mana(stack,DATA.mana()),WeaponTooltip.cooldown(stack,DATA.cooldownTicks())));
        WeaponTooltip.extra(lines,stack,"damage_range",WeaponTooltip.power(stack,DATA.damage(0)),WeaponTooltip.reach(stack,DATA.bindRange()));
    }

    private static List<LivingEntity> targets(ServerPlayer p,double range) {
        var eye=p.getEyePosition();
        return p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(range),
                e->e instanceof Mob && e.isAlive() && !e.isSpectator() && !e.isInvulnerable()
                        && (DebugItems.hostile(p,e) || !p.isAlliedTo(e) && !e.isAlliedTo(p))
                        && e.getBoundingBox().distanceToSqr(eye)<=range*range && p.hasLineOfSight(e));
    }

    @SubscribeEvent public static void attack(AttackEntityEvent e) {
        if (!e.getEntity().getMainHandItem().is(Meadow.BLADE.get())) return;
        e.setCanceled(true);
        if (e.getEntity() instanceof ServerPlayer p) slash(p);
    }

    static void slash(ServerPlayer p) {
        if (p==null || p.isSpectator() || !p.isAlive() || Form.active(p) ||
                !p.getMainHandItem().is(Meadow.BLADE.get())) return;
        long now=p.level().getGameTime();
        if (now<swings.getOrDefault(p,0L)) return;
        swings.put(p,now+(long)Math.ceil(20/DATA.speed()));
        p.resetAttackStrengthTicker();
        var forward=Vec3.directionFromRotation(0,p.getYRot());
        var eye=p.getEyePosition();
        Content.play(p,"blade_sweep");
        if (p.getMainHandItem().getItem() instanceof FlowerBlade blade) {
            blade.triggerAnim(p, GeoItem.getOrAssignId(p.getMainHandItem(), p.serverLevel()),
                    FlowerBladeMotion.CONTROLLER, FlowerBladeMotion.TRIG_SLASH);
        }
        double reach=DATA.reach()*ForgeGear.reach(p.getMainHandItem());
        for (var mob:targets(p,reach)) {
            var delta=mob.position().subtract(p.position()).multiply(1,0,1);
            if (delta.lengthSqr()>0 && !DATA.inside(delta.normalize().dot(forward))) continue;
            if (mob.hurt(p.damageSources().playerAttack(p),(float)DATA.attack()))
                Content.play(mob,"blade_hit");
        }
        HereticVfxEntity.flowerSweep(p.serverLevel(),eye.add(0,-.45,0),p.getYRot(),
                (float)reach,(float)DATA.sweepDegrees());
    }

    private static LivingEntity aim(ServerPlayer p, double bindRange) {
        var look=p.getLookAngle();
        var eye=p.getEyePosition();
        var end=eye.add(look.scale(bindRange));
        LivingEntity best=null;
        double score=Math.cos(Math.toRadians(DATA.aimDegrees()));
        for (var mob:targets(p,bindRange)) {
            var box=mob.getBoundingBox();
            var direction=box.getCenter().subtract(eye);
            double cosine=box.clip(eye,end).isPresent() || box.contains(eye) ? 1 : direction.normalize().dot(look);
            if (cosine>score || cosine==score && best!=null && p.distanceToSqr(mob)<p.distanceToSqr(best)) {
                best=mob;
                score=cosine;
            }
        }
        return best;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(player instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || Form.active(p)
                || p.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        var data=Solarion.get(p);
        var mob=aim(p, DATA.bindRange() * AffinityScaling.range(data, PlayerData.Affinity.NATURE) * ForgeGear.reach(stack));
        if (mob==null) return InteractionResultHolder.fail(stack);
        var price=AffinityScaling.price(p,PlayerData.Affinity.NATURE,ForgeGear.reduce(stack,"mana_cost",DATA.mana()));
        var magic=MagicState.get(p);
        if (magic.mana()<price.cost()) {
            p.displayClientMessage(Component.translatable("message.solarion.mana"),true);
            return InteractionResultHolder.fail(stack);
        }
        price.apply(p);
        magic.spendForm(price.cost()).commit(p);
        if(!DebugItems.unlimited(p)) p.getCooldowns().addCooldown(this,AffinityScaling.cooldownWithPassives(data,PlayerData.Affinity.NATURE,ForgeGear.reduce(stack,"cooldown",DATA.cooldownTicks())));
        boolean boss=Survey.boss(mob);
        int ticks=BranchEffects.natureDuration(p,data,DATA.duration(AffinityScaling.points(data, PlayerData.Affinity.NATURE),boss));
        Content.play(p,"blade_briar");
        triggerAnim(p, GeoItem.getOrAssignId(stack, p.serverLevel()),
                FlowerBladeMotion.CONTROLLER, FlowerBladeMotion.TRIG_BIND);
        HereticVfxEntity.briarCast(p.serverLevel(),p.getEyePosition().add(0,-.35,0),mob.getBoundingBox().getCenter());
        HereticVfxEntity.briar(p.serverLevel(),mob,mob.getBbWidth()*.7f+.15f,
                mob.getBbHeight(),ticks);
        double damage=ForgeGear.power(stack)*DATA.damage(AffinityScaling.points(data, PlayerData.Affinity.NATURE))*Encounters.factor(mob,PlayerData.Affinity.NATURE)*Passives.power(p);
        if (damage>0 && BranchEffects.hurt(p,PlayerData.Affinity.NATURE,mob,p.damageSources().indirectMagic(p,p),(float)damage)) Content.play(mob,"blade_hit");
        if (mob.isAlive() && ticks>0) {
            if (boss) mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,ticks,DATA.bossSlowness()-1));
            else {
                var root=new net.minecraft.nbt.CompoundTag();
                root.putLong("end",level.getGameTime()+ticks);
                root.putDouble("x",mob.getX());
                root.putDouble("y",mob.getY());
                root.putDouble("z",mob.getZ());
                root.putString("world",level.dimension().location().toString());
                mob.getPersistentData().put(ROOT,root);
            }
        }
        return InteractionResultHolder.consume(stack);
    }

    @SubscribeEvent public static void hold(LivingEvent.LivingTickEvent event) {
        var mob=event.getEntity();
        if (!(mob instanceof Mob) || !(mob.level() instanceof ServerLevel level)) return;
        var tag=mob.getPersistentData();
        if (!tag.contains(ROOT)) return;
        var root=tag.getCompound(ROOT);
        long remaining=root.getLong("end")-level.getGameTime();
        if (remaining<=0 || !root.getString("world").equals(level.dimension().location().toString())) {
            tag.remove(ROOT);
            return;
        }
        if (mob instanceof Mob enemy) enemy.getNavigation().stop();
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setPos(root.getDouble("x"),root.getDouble("y"),root.getDouble("z"));
    }
}
