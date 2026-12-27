package dev.solarion;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

import static dev.solarion.FormBehaviors.Event;

/** Server-thread sessions. Every request is checked against its player's current session. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class Form {
    static final int NORMAL=-1, REFILL=-2, END=-3;
    private static final String TOKEN="SolarionFormOwner";
    record Slot(String label,int icon,int mana,int delay,long ready) {}
    record View(UUID id,UUID session,String definition,long end,int duration,List<Slot> slots,
                int charge,int capacity,String consumable,int supplies,int summons,boolean removable) {
        View { slots=List.copyOf(slots); }
        boolean active() {return !definition.isEmpty();}
        View observer() {
            return new View(id,session,definition,end,duration,List.of(),0,0,"",0,0,removable);
        }
        static View closed(UUID id) {
            return new View(id,new UUID(0,0),"",0,0,List.of(),0,0,"",0,0,false);
        }
    }
    private static final Map<UUID,Session> ACTIVE=new HashMap<>();

    static final class Session {
        final ServerPlayer player;
        final FormDefinitions.Definition definition;
        final UUID session=UUID.randomUUID();
        final UUID source;
        final net.minecraft.world.item.Item sourceItem;
        long end;
        final FormFood food;
        final int duration;
        final long[] ready;
        long normalReady;
        long lastRequest=Long.MIN_VALUE;
        final float originalStep;
        final List<Bolt> bolts=new ArrayList<>();
        final List<FormSummon> summons=new ArrayList<>();
        LivingEntity striking;
        FormDefinitions.Skill eventSkill;
        float damage;

        Session(ServerPlayer player,FormDefinitions.Definition definition,UUID source,net.minecraft.world.item.Item sourceItem,int duration) {
            this.player=player;this.definition=definition;this.source=source;this.sourceItem=sourceItem;this.duration=duration;
            end=duration<0?Long.MAX_VALUE:player.level().getGameTime()+duration;
            ready=new long[definition.skills().size()];
            originalStep=player.maxUpStep();
            food=new FormFood(player);
        }
        ItemStack item() {
            var inventory=player.getInventory();
            for(int i=0;i<inventory.getContainerSize();i++) {
                var stack=inventory.getItem(i);
                if(stack.is(sourceItem) && stack.hasTag() && stack.getTag().hasUUID(TOKEN)
                        && source.equals(stack.getTag().getUUID(TOKEN))) return stack;
            }
            return ItemStack.EMPTY;
        }
        void fire(Event event,LivingEntity target,float amount) {
            fire(event,target,amount,null);
        }
        void fire(Event event,LivingEntity target,float amount,FormDefinitions.Skill skill) {
            var previous=eventSkill;
            eventSkill=skill;
            try {
                for(var part:definition.parts()) {
                    if(part.skill()!=null && !part.skill().isEmpty()
                            && (skill==null || !part.skill().equals(skill.label()))) continue;
                    FormBehaviors.part(part.id()).call(this,part,event,target,amount);
                }
            } finally {eventSkill=previous;}
        }
        void hit(LivingEntity target,FormDefinitions.Skill skill,FormConfig.Skill stats,boolean magical) {
            hit(target,skill,stats,magical?player.damageSources().indirectMagic(player,player):player.damageSources().playerAttack(player));
        }
        boolean hit(LivingEntity target,FormDefinitions.Skill skill,FormConfig.Skill stats,net.minecraft.world.damagesource.DamageSource source) {
            if(!FormBehaviors.validTarget(player,target)) return false;
            float hit=(float)(stats.damage()*Encounters.factor(target,skill.affinity())*Passives.power(player));
            if(hit<=0) return false;
            striking=target; damage=0;
            boolean hurt;
            try {
                hurt=!source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)?BranchEffects.hurt(player,skill.affinity(),target,source,hit):target.hurt(source,hit);
            } finally { striking=null; }
            if(hurt && damage>0) {
                fire(Event.HIT,target,damage,skill);
                if(!target.isAlive()) fire(Event.KILL,target,damage,skill);
                return true;
            }
            return false;
        }
        boolean current() { return ACTIVE.get(player.getUUID())==this && player.isAlive() && player.level().getGameTime()<end; }
        View view() {
            var data=Solarion.get(player);
            var gauge=definition.gauge().get();
            var slots=new ArrayList<Slot>();
            for(int i=0;i<ready.length;i++) {
                var skill=definition.skills().get(i);
                var stats=skill.stats().apply(data);
                slots.add(new Slot(skill.label(),skill.icon(),stats.mana(),stats.delay(),ready[i]));
            }
            var ingredient=consumable(gauge);
            int count=ingredient==null?0:player.getInventory().countItem(ingredient);
            return new View(player.getUUID(),session,definition.id(),end,duration,slots,
                    FormItem.charge(item(),gauge),gauge.capacity(),gauge.consumable(),count,summons.size(),definition.removable());
        }
    }

    static final class Bolt {
        Vec3 pos;
        final LivingEntity target;
        final FormDefinitions.Skill skill;
        final FormConfig.Skill stats;
        int ticks;
        Bolt(Vec3 pos,LivingEntity target,FormDefinitions.Skill skill,FormConfig.Skill stats,int ticks) {
            this.pos=pos;this.target=target;this.skill=skill;this.stats=stats;this.ticks=ticks;
        }
        boolean tick(Session s) {
            if(--ticks<0 || target.level()!=s.player.level() || !FormBehaviors.validTarget(s.player,target)) return false;
            var dest=target.getBoundingBox().getCenter();
            var delta=dest.subtract(pos);
            var next=delta.length()<=skill.speed()?dest:pos.add(delta.normalize().scale(skill.speed()));
            var block=s.player.level().clip(new net.minecraft.world.level.ClipContext(pos,next,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,s.player));
            if(block.getType()!=net.minecraft.world.phys.HitResult.Type.MISS) {
                HereticVfxEntity.lightArrow(s.player.serverLevel(),pos,block.getLocation(),true);
                return false;
            }
            var hit=ProjectileUtil.getEntityHitResult(s.player,pos,next,
                    new net.minecraft.world.phys.AABB(pos,next).inflate(.25),
                    entity->entity instanceof LivingEntity living && FormBehaviors.validTarget(s.player,living),pos.distanceToSqr(next));
            if(hit!=null) {
                s.hit((LivingEntity)hit.getEntity(),skill,stats,true);
                HereticVfxEntity.lightArrow(s.player.serverLevel(),pos,hit.getLocation(),true);
                return false;
            }
            boolean reached=delta.length()<=skill.speed();
            HereticVfxEntity.lightArrow(s.player.serverLevel(),pos,next,reached);
            if(reached) {s.hit(target,skill,stats,true);return false;}
            pos=next;
            return true;
        }
    }

    static boolean active(Player player) { return player instanceof ServerPlayer && ACTIVE.containsKey(player.getUUID()); }
    static boolean owns(ServerPlayer player,FormSummon mob) {
        var session=ACTIVE.get(player.getUUID());
        return session!=null && session.summons.contains(mob);
    }

    static boolean start(ServerPlayer player,ItemStack stack,FormDefinitions.Definition definition) {
        if(!player.isAlive() || player.isSpectator() || active(player) || stack.isEmpty()) return false;
        var gauge=definition.gauge().get();
        int charge=FormItem.charge(stack,gauge);
        if(charge<gauge.cost()) return false;
        int duration=definition.duration().getAsInt();
        if(duration==0 || duration < -1) return false;
        UUID source=UUID.randomUUID();
        stack.getOrCreateTag().putUUID(TOKEN,source);
        FormItem.setCharge(stack,charge-gauge.cost(),gauge);
        player.stopUsingItem();
        var session=new Session(player,definition,source,stack.getItem(),duration);
        ACTIVE.put(player.getUUID(),session);
        if(!QueensRoseForm.ID.equals(definition.id())) Content.play(player,"form");
        session.fire(Event.START,null,0);
        publish(session);
        return true;
    }
    static void publish(Session session) { PlayerSync.broadcast(session.player,session.view()); }

    static void end(Player player) {
        var s=ACTIVE.remove(player.getUUID());
        if(s==null) return;
        s.food.restore(s.player);
        s.fire(Event.END,null,0);
        for(var mob:s.summons) {
            if(mob.isAlive()) {
                if(mob.level() instanceof net.minecraft.server.level.ServerLevel level)
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,mob.getX(),mob.getY()+.4,mob.getZ(),16,.3,.4,.3,.04);
                mob.discard();
            }
            s.fire(Event.DESPAWN,mob,0);
        }
        s.summons.clear();s.bolts.clear();
        PlayerSync.broadcast(s.player,View.closed(player.getUUID()));
    }

    private static net.minecraft.world.item.Item consumable(FormDefinitions.Gauge gauge) {
        if(gauge.consumable().isEmpty()) return null;
        return ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(gauge.consumable()));
    }
    static boolean canRefresh(long now,long end,int duration) {
        // The HUD rounds up. Do not spend a vial while it still shows full seconds.
        return duration>0 && now<end && end-now<=duration-20;
    }
    static boolean refill(ServerPlayer p,ItemStack stack,FormDefinitions.Definition definition) {
        var gauge=definition.gauge().get();
        var s=ACTIVE.get(p.getUUID());
        long now=p.level().getGameTime();
        if(stack.isEmpty()) return false;
        if(s==null) {
            if(FormItem.charge(stack,gauge)>=gauge.capacity()) return false;
        } else if(s.definition!=definition || s.item()!=stack || !canRefresh(now,s.end,s.duration)
                || gauge.consumable().isEmpty()) return false;
        if(!FormBehaviors.gauge(gauge.refillAction()).apply(p,stack,gauge)) return false;
        if(s!=null) {
            s.end=now+s.duration;
            s.fire(Event.REFILL,null,0);
            publish(s);
        }
        return true;
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if(event.phase!=TickEvent.Phase.START || !(event.player instanceof ServerPlayer p)) return;
        var s=ACTIVE.get(p.getUUID());
        if(s==null) return;
        if(!p.isAlive() || p.isSpectator() || p.level().getGameTime()>=s.end || s.item().isEmpty()) {end(p);return;}
        s.fire(Event.MOVE,null,0);
        s.bolts.removeIf(b->!b.tick(s));
        var iterator=s.summons.iterator();
        while(iterator.hasNext()) {
            var summon=iterator.next();
            if(!summon.isAlive() || summon.isRemoved()) {iterator.remove();s.fire(Event.DESPAWN,summon,0);}
        }
        if(p.tickCount%10==0) publish(s);
    }

    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if(event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof Player target && active(target))
            PlayerSync.show(viewer,ACTIVE.get(target.getUUID()).view().observer());
    }
    @SubscribeEvent public static void untrack(PlayerEvent.StopTracking event) {
        if(event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof Player target && active(target))
            PlayerSync.show(viewer,View.closed(target.getUUID()));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e) {if(e.getEntity() instanceof Player p) end(p);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {end(e.getEntity());}
    @SubscribeEvent public static void travel(PlayerEvent.PlayerChangedDimensionEvent e) {end(e.getEntity());}
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) {end(e.getEntity());}
    @SubscribeEvent public static void stop(ServerStoppedEvent e) {ACTIVE.clear();}

    @SubscribeEvent public static void testCommand(net.minecraftforge.event.RegisterCommandsEvent e) {
        if(net.minecraftforge.fml.loading.FMLEnvironment.production && !Boolean.getBoolean("solarion.formTests")) return;
        var command=net.minecraft.commands.Commands.literal("solarion_form_test").requires(source->source.hasPermission(2));
        for(int count:new int[]{1,3,5,12}) {
            command.then(net.minecraft.commands.Commands.literal(Integer.toString(count)).executes(ctx->{
                var player=ctx.getSource().getPlayerOrException();
                if(active(player)) return 0;
                var stack=player.getMainHandItem();
                if(!(stack.getItem() instanceof FormItem)) return 0;
                var definition=FormDefinitions.get("solarion:test_"+count);
                FormItem.setCharge(stack,definition.gauge().get().capacity(),definition.gauge().get());
                return start(player,stack,definition)?1:0;
            }));
        }
        e.getDispatcher().register(command);
    }
    @SubscribeEvent public static void attack(AttackEntityEvent e) {if(active(e.getEntity())) e.setCanceled(true);}
    @SubscribeEvent public static void use(LivingEntityUseItemEvent.Start e) {if(e.getEntity() instanceof Player p && active(p)) e.setCanceled(true);}
    static boolean canOpen(Player player,net.minecraft.core.BlockPos pos) {
        var level=player.level();
        var state=level.getBlockState(pos);
        var block=state.getBlock();
        return block instanceof WeaponStand || block instanceof TravelCrystal || block instanceof Castle.Mirror || block instanceof ChestBlock || block instanceof EnderChestBlock || state.getMenuProvider(level,pos)!=null
                || block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock
                || block instanceof ButtonBlock || block instanceof LeverBlock || block instanceof BedBlock
                || block instanceof BellBlock || block instanceof RepeaterBlock || block instanceof ComparatorBlock;
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent e) {
        if(!e.isCancelable() || !active(e.getEntity())) return;
        if(e instanceof PlayerInteractEvent.RightClickBlock click && canOpen(e.getEntity(),e.getPos())) {
            click.setUseItem(net.minecraftforge.eventbus.api.Event.Result.DENY);
            return;
        }
        if(e instanceof PlayerInteractEvent.EntityInteract click && (click.getTarget() instanceof StorageBloom || click.getTarget() instanceof WhiteBoxEntity || click.getTarget() instanceof PurpleBoxEntity)) return;
        e.setCanceled(true);
    }
    @SubscribeEvent public static void mine(BlockEvent.BreakEvent e) {if(active(e.getPlayer())) e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void damage(LivingDamageEvent e) {
        if(e.getEntity().level().isClientSide || e.isCanceled() || e.getAmount()<=0) return;
        if(e.getSource().getEntity() instanceof ServerPlayer p) {
            var s=ACTIVE.get(p.getUUID());
            if(s!=null && s.striking==e.getEntity()) s.damage=Math.min(e.getAmount(),e.getEntity().getHealth());
        }
        if(e.getEntity() instanceof ServerPlayer p) {
            var s=ACTIVE.get(p.getUUID());
            if(s!=null) s.fire(Event.HURT,null,e.getAmount());
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGH) public static void friendlyFire(LivingAttackEvent e) {
        if(e.getEntity().level().isClientSide || !(e.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if(DebugItems.hostile(attacker,e.getEntity())) return;
        if(e.getEntity() instanceof FormSummon companion && companion.getOwner() instanceof Player owner
                && (attacker==owner || owner.isAlliedTo(attacker) || attacker.isAlliedTo(owner))) e.setCanceled(true);
        if(attacker instanceof FormSummon companion && companion.getOwner() instanceof Player owner
                && (e.getEntity()==owner || owner.isAlliedTo(e.getEntity()) || e.getEntity().isAlliedTo(owner))) e.setCanceled(true);
        if(CastleMobEntities.isRetainerAlly(e.getEntity())) {
            UUID ownerId = CastleMobEntities.retainerOwner(e.getEntity());
            if(ownerId != null && (ownerId.equals(attacker.getUUID())
                    || (attacker instanceof Player op && (op.isAlliedTo(e.getEntity()) || e.getEntity().isAlliedTo(op)))
                    || (CastleMobEntities.isRetainerAlly(attacker) && ownerId.equals(CastleMobEntities.retainerOwner(attacker)))
                    || (attacker instanceof FormSummon fs && ownerId.equals(fs.getOwnerUUID())))) e.setCanceled(true);
        }
        if(CastleMobEntities.isRetainerAlly(attacker)) {
            UUID ownerId = CastleMobEntities.retainerOwner(attacker);
            if(ownerId != null && (ownerId.equals(e.getEntity().getUUID())
                    || (e.getEntity() instanceof Player op && (op.isAlliedTo(attacker) || attacker.isAlliedTo(op)))
                    || (CastleMobEntities.isRetainerAlly(e.getEntity()) && ownerId.equals(CastleMobEntities.retainerOwner(e.getEntity())))
                    || (e.getEntity() instanceof FormSummon fs && ownerId.equals(fs.getOwnerUUID())))) e.setCanceled(true);
        }
    }

    static void clearDebugDelay(ServerPlayer player) {
        var s=ACTIVE.get(player.getUUID());
        if(s==null) return;
        java.util.Arrays.fill(s.ready,0);
        s.normalReady=0;
        publish(s);
    }

    static void cast(ServerPlayer player, UUID token,int slot) {
        if(player==null || !player.isAlive() || player.isSpectator()) return;
        var s=ACTIVE.get(player.getUUID());
        if(s==null || !s.session.equals(token) || s.item().isEmpty()) return;
        long now=player.level().getGameTime();
        if(now>=s.end || s.lastRequest==now) return;
        s.lastRequest=now;
        if(slot==END) {if(s.definition.removable()) end(player);return;}
        if(slot==REFILL) {refill(player,s.item(),s.definition);return;}
        if(slot<NORMAL || slot>=s.ready.length) return;
        boolean normal=slot==NORMAL;
        var skill=normal?s.definition.normal():s.definition.skills().get(slot);
        if(skill==null || now<(normal?s.normalReady:s.ready[slot])) return;
        var data=Solarion.get(player);
        var stats=skill.stats().apply(data);
        double reach=BranchEffects.reach(data,skill.affinity());
        if(!normal && reach>1)
            stats=new FormConfig.Skill(stats.damage(),Math.min(128,stats.range()*reach),stats.mana(),stats.delay());
        var magic=MagicState.get(player);
        var price=MagicState.price(player,stats.mana());
        if(magic.mana()<price.cost()) {
            player.displayClientMessage(Component.translatable("message.solarion.mana"),true);return;
        }
        // Charge before execution so per-hit MP restoration cannot be overwritten.
        int oldCredit=MagicState.credit(player);
        price.apply(player);
        magic.spendForm(price.cost()).commit(player);
        if(!FormBehaviors.action(skill.action()).execute(s,skill,stats)) {
            new MagicState.Price(0,oldCredit).apply(player);
            magic.commit(player);
            return;
        }
        long ready=DebugItems.unlimited(player)?0:now+stats.delay();
        if(normal) s.normalReady=ready; else s.ready[slot]=ready;
        if(!normal) PlayerSync.castTitle(player,s.session,slot);
        if(skill.affinity()==PlayerData.Affinity.SPACE) Passives.spaceCast(player);
        s.fire(normal?Event.ATTACK:Event.CAST,null,0,skill);
        if(!skill.sound().isEmpty()) {
            var soundId=skill.sound().contains(":")?ResourceLocation.tryParse(skill.sound()):Meadow.id(skill.sound());
            var sound=ForgeRegistries.SOUND_EVENTS.getValue(soundId);
            if(sound!=null) player.serverLevel().playSound(null,player.getX(),player.getY(),player.getZ(),
                    sound,player.getSoundSource(),MagicConfig.EFFECT_VOLUME.get().floatValue(),1);
        }
        publish(s);
    }
}
