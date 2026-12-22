package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.List;
import java.util.WeakHashMap;
import static dev.solarion.PetalRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class FlowerBlade extends Item {
    private final Multimap<Attribute,AttributeModifier> bonuses;
    private static final WeakHashMap<ServerPlayer,Long> swings=new WeakHashMap<>();
    private static final DustParticleOptions GREEN=new DustParticleOptions(new Vector3f(.21f,1,.44f),1.3f);
    private static final DustParticleOptions RED=new DustParticleOptions(new Vector3f(1,.08f,.22f),1);
    private static final String ROOT="solarion_briar";

    FlowerBlade() {
        super(new Properties().stacksTo(1));
        bonuses=ImmutableMultimap.of(Attributes.ATTACK_DAMAGE,new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                "Flower blade",DATA.attack()-Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE),AttributeModifier.Operation.ADDITION),
                Attributes.ATTACK_SPEED,new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                "Flower blade speed",DATA.speed()-Attributes.ATTACK_SPEED.getDefaultValue(),AttributeModifier.Operation.ADDITION));
    }

    @Override public Multimap<Attribute,AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot==EquipmentSlot.MAINHAND ? bonuses : super.getDefaultAttributeModifiers(slot);
    }
    @Override public boolean isEnchantable(ItemStack stack) { return false; }
    @Override public boolean isBookEnchantable(ItemStack stack,ItemStack book) { return false; }
    @Override public boolean canApplyAtEnchantingTable(ItemStack stack,Enchantment enchantment) { return false; }

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("blade.solarion.sweep"));
        lines.add(Component.translatable("blade.solarion.bind",DATA.mana(),DATA.cooldownTicks()/20.0));
    }

    private static List<LivingEntity> targets(ServerPlayer p,double range) {
        var eye=p.getEyePosition();
        return p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(range),
                e->e instanceof Mob && e.isAlive() && !e.isSpectator() && !e.isInvulnerable()
                        && !p.isAlliedTo(e) && !e.isAlliedTo(p)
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
        for (var mob:targets(p,DATA.reach())) {
            var delta=mob.position().subtract(p.position()).multiply(1,0,1);
            if (delta.lengthSqr()>0 && !DATA.inside(delta.normalize().dot(forward))) continue;
            mob.hurt(p.damageSources().playerAttack(p),(float)DATA.attack());
        }
        Content.play(p,"claw");
        for (int i=0;i<=32;i++) {
            double phase=(i/32.0-.5);
            var point=eye.add(forward.yRot((float)Math.toRadians(phase*DATA.sweepDegrees()))
                    .scale(DATA.reach()*.8)).add(0,-.55+phase*.66,0);
            p.serverLevel().sendParticles(GREEN,point.x,point.y,point.z,1,.02,.02,.02,0);
        }
    }

    private static LivingEntity aim(ServerPlayer p) {
        var look=p.getLookAngle();
        var eye=p.getEyePosition();
        var end=eye.add(look.scale(DATA.bindRange()));
        LivingEntity best=null;
        double score=Math.cos(Math.toRadians(DATA.aimDegrees()));
        for (var mob:targets(p,DATA.bindRange())) {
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
        var mob=aim(p);
        if (mob==null) return InteractionResultHolder.fail(stack);
        var price=MagicState.price(p,DATA.mana());
        var magic=MagicState.get(p);
        if (magic.mana()<price.cost()) {
            p.displayClientMessage(Component.translatable("message.solarion.mana"),true);
            return InteractionResultHolder.fail(stack);
        }
        var data=Solarion.get(p);
        price.apply(p);
        magic.spendForm(price.cost()).commit(p);
        p.getCooldowns().addCooldown(this,MagicState.delay(DATA.cooldownTicks(),data));
        boolean boss=Survey.boss(mob);
        int ticks=DATA.duration(data.nature(),boss);
        Content.play(mob,"vines");
        thorns(p.serverLevel(),mob,0);
        double damage=DATA.damage(data.nature())*Encounters.factor(mob,PlayerData.Affinity.NATURE)*Passives.power(p);
        if (damage>0) mob.hurt(p.damageSources().indirectMagic(p,p),(float)damage);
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
        if (remaining%5==0) thorns(level,mob,remaining*.1);
    }

    private static void thorns(ServerLevel level,LivingEntity mob,double phase) {
        for (int i=0;i<24;i++) {
            double a=i*.55+phase,r=mob.getBbWidth()*.55+.12;
            level.sendParticles(i%5==0?RED:GREEN,mob.getX()+r*Math.cos(a),mob.getY()+mob.getBbHeight()*.75*i/24,
                    mob.getZ()+r*Math.sin(a),1,.02,.02,.02,0);
        }
    }
}
