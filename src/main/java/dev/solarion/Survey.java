package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

import static dev.solarion.Growth.Node.*;
import static dev.solarion.PassiveRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class Survey {
    record Result(CompoundTag data) {}
    record Hit(UUID id, float amount, boolean critical) {}
    private static final class State {
        long next;

        UUID vanillaCrit;
        long critTick;
    }
    private static final WeakHashMap<ServerPlayer,State> states = new WeakHashMap<>();
    private static final WeakHashMap<DamageSource,UUID> critical = new WeakHashMap<>();

    static void reset(ServerPlayer player) {
        states.remove(player);
    }

    static boolean boss(LivingEntity target) {
        return target!=null && (BossBars.theme(target)!=null || Encounters.boss(target)!=null
                || GuideData.DATA.bosses().contains(EntityType.getKey(target.getType()).toString()));
    }

    // Only a manual pulse can register nearby enemies. Restoring tracked marks grants no rewards.
    static boolean search(ServerPlayer player, Anna anna, LivingEntity aimed) {
        var data = Solarion.get(player);
        var state = states.computeIfAbsent(player,key->new State());
        long now = player.level().getGameTime();
        if (now<state.next) return false;
        state.next=now+DATA.rescanTicks();
        int range = SCAN.value(data);
        LivingEntity mark = boss(aimed) ? aimed : null;
        if (range==0 && aimed!=null && mark==null) {
            var result=new CompoundTag();
            result.putUUID("nameOnly",aimed.getUUID());
            PlayerSync.survey(player,new Result(result));
        }
        if (range>0) {
            var result = new CompoundTag();
            var targets = new ListTag();
            var tables = new CompoundTag();
            boolean register = SCAN.rank(data) >= 2 && MagicState.get(player).guided();
            var discoveries = new java.util.LinkedHashMap<String,LivingEntity>();
            double best = mark==null ? Double.POSITIVE_INFINITY : 0;
            for (var mob : player.level().getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(range),
                    e->e instanceof Enemy && e.isAlive() && !e.isInvisibleTo(player) && e.distanceToSqr(player)<=range*range)) {
                boolean boss = boss(mob);
                if (boss && mob.distanceToSqr(player)<best) {
                    mark=mob;
                    best=mob.distanceToSqr(player);
                }
                mob.getPersistentData().putBoolean(scanKey(player),true);
                if (register) discoveries.putIfAbsent(EntityType.getKey(mob.getType()).toString(), mob);
                describe(player,mob,boss,tables,targets);
            }
            if (register) Guide.researchNearby(player, discoveries);
            result.put("targets",targets);
            result.put("tables",tables);
            result.putLong("origin",player.blockPosition().asLong());
            result.putInt("range",range);
            result.putInt("treasure",TREASURE.value(data));
            PlayerSync.survey(player,new Result(result));
        }
        if (mark!=null) anna.marking.start(player,mark);
        return true;
    }

    // The marker lives with its mob and survives tracking changes without growing the player save.
    private static String scanKey(ServerPlayer player) {
        return "solarion:survey/"+player.getUUID();
    }

    static boolean known(ServerPlayer player,LivingEntity mob) {
        return mob instanceof Enemy && mob.getPersistentData().getBoolean(scanKey(player));
    }

    @SubscribeEvent public static void tracking(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking event) {
        if(!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof LivingEntity mob)
                || !known(player,mob)) return;
        states.computeIfAbsent(player,key->new State());
        var result=new CompoundTag();
        var targets=new ListTag();
        var tables=new CompoundTag();
        describe(player,mob,boss(mob),tables,targets);
        result.put("targets",targets);
        result.put("tables",tables);
        result.putBoolean("restore",true);
        PlayerSync.survey(player,new Result(result));
    }

    private static void describe(ServerPlayer player,LivingEntity mob,boolean boss,CompoundTag tables,ListTag targets) {
        var entry = new CompoundTag();
        entry.putUUID("id",mob.getUUID());
        entry.putBoolean("boss",boss);
        entry.putInt("level",Encounters.enemyLevel(EntityType.getKey(mob.getType()).toString()));
        if (!boss && FORECAST.owned(Solarion.get(player))) {
            String table = EntityType.getKey(mob.getType())+"/"+mob.getLootTable();
            if (!tables.contains(table)) {
                var desc = Guide.describeTarget(player,mob);
                var items = new CompoundTag();
                items.put("rates",desc.getCompound("rates"));
                items.put("drops",desc.getList("drops",net.minecraft.nbt.Tag.TAG_STRING));
                tables.put(table,items);
            }
            entry.putString("table",table);
        }
        targets.add(entry);
    }

    static void critical(LivingHurtEvent event) {
        critical.put(event.getSource(),event.getEntity().getUUID());
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void vanilla(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var state = states.get(p);
        if (state==null) return;
        boolean crit = event.getResult()==Event.Result.ALLOW ||
                event.getResult()==Event.Result.DEFAULT && event.isVanillaCritical();
        state.vanillaCrit=crit ? event.getTarget().getUUID() : null;
        state.critTick=p.level().getGameTime();
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || event.getAmount()<=0) return;
        var state=states.get(p);
        if(state==null) return;
        var victim = event.getEntity();
        var id = victim.getUUID();
        boolean crit = id.equals(critical.remove(event.getSource()))
                || (id.equals(state.vanillaCrit) && state.critTick==p.level().getGameTime());
        state.vanillaCrit=null;
        if (!known(p,victim) || VITALS.value(Solarion.get(p))<VITALS.limit()) return;
        float dealt = Math.min(event.getAmount(),victim.getHealth());
        if (dealt>0) PlayerSync.hit(p,new Hit(id,dealt,crit));
    }
}
