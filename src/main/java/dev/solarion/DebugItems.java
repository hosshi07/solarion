package dev.solarion;

import java.util.*;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;

/** Server sessions only. No teams, capability data, or global glowing flags. */
@Mod.EventBusSubscriber(modid=Solarion.ID)
final class DebugItems {
    private static final Map<LivingEntity,ServerPlayer> members=new IdentityHashMap<>();
    private static final Set<ServerPlayer> cores=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final DustParticleOptions mark=new DustParticleOptions(new Vector3f(1,.18f,.7f),.85f);
    interface AbilityItem {}

    static boolean unlimited(Player player){
        return player instanceof ServerPlayer p && p.isCreative() && p.isAlive() && cores.contains(p);
    }

    static void toggle(ServerPlayer p){
        if(!p.isCreative() || !p.isAlive()) return;
        if(cores.contains(p)) {disable(p);notifyUser(p,"off");return;}
        cores.add(p);
        for(Item item:ForgeRegistries.ITEMS.getValues())
            if(item instanceof AbilityItem && p.getCooldowns().isOnCooldown(item)) p.getCooldowns().removeCooldown(item);
        var root=SpellWand.state(p);
        SpellBook.BOOKS.forEach((key,book)->{
            var state=root.getCompound(key);
            for(var skill:book.skills()){
                state.remove(skill.id());
                state.remove("swift_"+skill.id());
            }
            if(book.normal()!=null) state.remove(book.normal().id());
        });
        PlayerSync.spells(p);
        Form.clearDebugDelay(p);
        MagicState.get(p).commit(p);
        notifyUser(p,"on");
    }

    private static void disable(ServerPlayer p){
        if(cores.remove(p)) MagicState.get(p).commit(p);
    }

    static boolean hostile(Entity a,Entity b){
        if(a==null || b==null || a==b || a.level().isClientSide || a.level()!=b.level()) return false;
        var owner=members.get(a);
        return owner!=null && owner==members.get(b) && owner.isCreative() && a.isAlive() && b.isAlive();
    }
    static boolean combatTarget(Entity owner,LivingEntity target){
        return target.isAlive() && !target.isSpectator() &&
                (hostile(owner,target) || target instanceof Player player && !player.isCreative());
    }
    static List<LivingEntity> opponents(LivingEntity e){
        if(e.level().isClientSide || !members.containsKey(e)) return List.of();
        return members.keySet().stream().filter(other->hostile(e,other)).toList();
    }
    private static void forget(LivingEntity a,LivingEntity b){
        if(a instanceof Mob mob && mob.getTarget()==b) mob.setTarget(null);
        if(a.getLastHurtByMob()==b) a.setLastHurtByMob(null);
    }
    private static void remove(LivingEntity target){
        var owner=members.remove(target);
        if(owner==null) return;
        members.forEach((other,user)->{
            if(user==owner){forget(other,target);forget(target,other);}
        });
    }
    private static void clear(ServerPlayer p){
        for(var e:List.copyOf(members.keySet())) if(members.get(e)==p) remove(e);
    }
    static void select(ServerPlayer p,LivingEntity target,boolean exclude){
        if(!p.isCreative() || !p.isAlive() || !target.isAlive() || target.isSpectator() || target.level()!=p.level()) return;
        if(exclude){
            if(members.get(target)!=p) return;
            remove(target);
            notifyUser(p,"removed",target.getDisplayName());
        }else{
            if(members.get(target)!=p){remove(target);members.put(target,p);}
            notifyUser(p,"added",target.getDisplayName());
        }
    }
    private static void notifyUser(ServerPlayer p,String key,Object... args){
        p.displayClientMessage(Component.translatable("debug.solarion."+key,args),true);
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.START) return;
        DebugJournal.tick();
        DebugAccess.tick();
        for(var p:List.copyOf(cores)) if(!p.isCreative() || !p.isAlive()) disable(p);
        for(var e:List.copyOf(members.keySet())){
            var p=members.get(e);
            if(!p.isCreative() || !p.isAlive() || !e.isAlive() || e.level()!=p.level() || e.isSpectator()){
                remove(e);
                continue;
            }
            if(e.tickCount%5==0)
                p.serverLevel().sendParticles(p,mark,true,e.getX(),e.getY()+e.getBbHeight()+.35,e.getZ(),3,.09,.04,.09,0);
            if(!(e instanceof Mob mob) || mob.isNoAi() || hostile(e,mob.getTarget())) continue;
            if(!(mob instanceof Enemy || mob instanceof RangedAttackMob || mob.getAttribute(Attributes.ATTACK_DAMAGE)!=null)) continue;
            opponents(e).stream().min(Comparator.comparingDouble(other->e.distanceToSqr(other))).ifPresent(mob::setTarget);
        }
    }

    // Target goals can immediately overwrite the duel opponent set at tick start.
    @SubscribeEvent public static void retainOpponent(net.minecraftforge.event.entity.living.LivingChangeTargetEvent event){
        if(!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide || mob.isNoAi())return;
        var current=mob.getTarget();
        if(hostile(mob,current) && !hostile(mob,event.getNewTarget()))event.setNewTarget(current);
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event){
        if(event.getLevel().isClientSide) return;
        if(event.getEntity() instanceof LivingEntity e) remove(e);
        if(event.getEntity() instanceof ServerPlayer p) clear(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent event){
        var e=event.getEntity();
        if(e.level().isClientSide) return;
        remove(e);
        if(e instanceof ServerPlayer p){clear(p);disable(p);DebugAccess.clear(p,true);DebugJournal.clear(p,true);}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){remove(p);clear(p);disable(p);DebugAccess.clear(p,false);DebugJournal.clear(p,false);}
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){members.clear();cores.clear();DebugAccess.stop();DebugJournal.stop();}

    static final class Core extends Item {
        Core(){super(new Properties().stacksTo(1));}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(!player.isCreative()) return InteractionResultHolder.fail(stack);
            if(player instanceof ServerPlayer p) toggle(p);
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }
    static final class Wand extends Item {
        Wand(){super(new Properties().stacksTo(1));}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(!player.isCreative()) return InteractionResultHolder.fail(stack);
            if(player instanceof ServerPlayer p && p.isShiftKeyDown() && p.pick(p.getBlockReach(),1,false).getType()==HitResult.Type.MISS){
                clear(p);
                notifyUser(p,"cleared");
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }
    // Handle before vanilla interactions such as trading or mounting.
    @SubscribeEvent public static void interact(PlayerInteractEvent event){
        var player=event.getEntity();
        if(!(event.getItemStack().getItem() instanceof Wand) || !player.isCreative()) return;
        LivingEntity target;
        boolean exclude=player.isShiftKeyDown();
        if(event instanceof PlayerInteractEvent.EntityInteractSpecific hit && hit.getTarget() instanceof LivingEntity living)
            target=living;
        else if(event instanceof PlayerInteractEvent.EntityInteract hit && hit.getTarget() instanceof LivingEntity living)
            target=living;
        else if(event instanceof PlayerInteractEvent.RightClickBlock && exclude){
            target=player;
            exclude=false;
        }else return;
        if(player instanceof ServerPlayer p) select(p,target,exclude);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
