package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.util.UUID;
import java.util.WeakHashMap;

import static dev.solarion.Growth.Node.*;
import static dev.solarion.PassiveRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class Passives {
    private static final UUID RUN = UUID.fromString("93e6ed79-3a54-42ad-a5ea-30e3640be7ba");
    private static final UUID RESIST = UUID.fromString("fd06ffab-468e-405d-b236-191b6db48b3f");
    private static final WeakHashMap<ServerPlayer,State> states = new WeakHashMap<>();
    private static final class State {
        boolean jumped;
        float exhaustion = -1;
        int recovery;
        UUID preview;
        PlayerData data;
    }

    static void refresh(ServerPlayer player, PlayerData data) {
        states.computeIfAbsent(player,p->new State()).data = data;
    }

    static int increased(CompoundTag tag, String key, int amount, int percent) {
        if (percent==0) return amount;
        long extra = (long)amount*percent+tag.getInt(key);
        tag.putInt(key,(int)(extra%100));
        return (int)Math.min(Integer.MAX_VALUE,amount+extra/100);
    }

    private static void modifier(ServerPlayer p, Attribute attribute, UUID key, double amount, AttributeModifier.Operation op) {
        var instance = p.getAttribute(attribute);
        if (instance==null) return;
        var old = instance.getModifier(key);
        if (old!=null && old.getAmount()==amount) return;
        if (old!=null) instance.removeModifier(key);
        if (amount>0) instance.addTransientModifier(new AttributeModifier(key,"Solarion passive",amount,op));
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        var state = states.get(p);
        if (state==null) return;
        var data = state.data;
        if (p.onGround()) state.jumped=false;
        modifier(p,Attributes.MOVEMENT_SPEED,RUN,p.isSprinting()?SPRINT.fraction(data):0,AttributeModifier.Operation.MULTIPLY_TOTAL);
        modifier(p,Attributes.KNOCKBACK_RESISTANCE,RESIST,STEADY.fraction(data),AttributeModifier.Operation.ADDITION);
        if (p.tickCount%DATA.previewTicks()==0 && (FORECAST.owned(data) || state.preview!=null)) {
            var target = p.isAlive() && !p.isSpectator() && FORECAST.owned(data) ? Guide.aim(p,DATA.previewRange()) : null;
            var uuid = target==null ? null : target.getUUID();
            if (!java.util.Objects.equals(uuid,state.preview)) {
                state.preview=uuid;
                PlayerSync.preview(p,target==null ? new PlayerSync.Preview(-1,new CompoundTag())
                        : new PlayerSync.Preview(target.getId(),Guide.describeTarget(p,target)));
            }
        }
        if (!p.isAlive() || p.isSpectator()) return;
        var food = p.getFoodData();
        if (SATIETY.owned(data)) {
            float current = food.getExhaustionLevel();
            float added = current-state.exhaustion;
            // FoodData consumes four exhaustion per saturation/food unit.
            if (added<0) added+=4;
            if (added>0 && state.exhaustion>=0)
                food.setExhaustion(Math.max(0,current-(float)(added*SATIETY.fraction(data))));
            state.exhaustion = food.getExhaustionLevel();
        }
        if (MEND.owned(data) && food.getFoodLevel()>=18 && p.isHurt()
                && p.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION)) {
            state.recovery+=MEND.value(data);
            if (state.recovery>=100) {
                // Advance the vanilla food timer, preserving healing events and hunger costs.
                int timer = ObfuscationReflectionHelper.getPrivateValue(FoodData.class,food,"f_38699_");
                ObfuscationReflectionHelper.setPrivateValue(FoodData.class,food,timer+state.recovery/100,"f_38699_");
                state.recovery%=100;
            }
        }
    }

    static void jump(ServerPlayer p) {
        var state = states.get(p);
        if (state==null || state.jumped || !JUMP.owned(state.data) || !p.isAlive() || p.isSpectator()
                || p.onGround() || p.getAbilities().flying || p.isPassenger() || p.isInWaterOrBubble()
                || p.isInLava() || p.onClimbable() || p.isFallFlying() || p.isSleeping()) return;
        var v = p.getDeltaMovement();
        p.setDeltaMovement(v.x,DATA.jumpVelocity()*JUMP.fraction(state.data),v.z);
        p.hurtMarked=true;
        p.fallDistance=0;
        state.jumped=true;
    }

    @SubscribeEvent public static void harvest(PlayerEvent.BreakSpeed e) {
        var data = e.getEntity() instanceof ServerPlayer p ? Solarion.get(p)
                : e.getEntity().level().isClientSide ? ClientPlayerData.current().orElse(null) : null;
        e.setNewSpeed((float)(e.getNewSpeed()*(1+HARVEST.fraction(data))));
    }

    @SubscribeEvent public static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            e.setDamageMultiplier((float)(e.getDamageMultiplier()*(1-FALL.fraction(Solarion.get(p)))));
    }

    static double power(ServerPlayer p) {
        return p.getHealth()<=p.getMaxHealth()*DATA.lowHp() ? 1+LAST.fraction(Solarion.get(p)) : 1;
    }

    @SubscribeEvent public static void hurt(LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && p!=e.getEntity()) {
            double chance = CRITICAL.fraction(Solarion.get(p));
            if (chance>0 && p.getRandom().nextDouble()<chance) e.setAmount((float)(e.getAmount()*DATA.criticalMultiplier()));
        }
    }

    @SubscribeEvent public static void effect(MobEffectEvent.Added e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var effect = e.getEffectInstance();
        if (effect.getEffect().getCategory()!=MobEffectCategory.HARMFUL || effect.getDuration()<=1) return;
        double reduction = WARD.fraction(Solarion.get(p));
        if (reduction>0) ObfuscationReflectionHelper.setPrivateValue(MobEffectInstance.class,effect,
                Math.max(1,(int)Math.round(effect.getDuration()*(1-reduction))),"f_19503_");
    }
}
