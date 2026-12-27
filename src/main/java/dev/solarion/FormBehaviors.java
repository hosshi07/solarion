package dev.solarion;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Reusable server-side actions and lifecycle hooks. Content registers behavior IDs. */
final class FormBehaviors {
    enum Event { START, END, ATTACK, CAST, HIT, KILL, HURT, DASH, MOVE, REFILL, SUMMON, DESPAWN }
    @FunctionalInterface interface Action {
        boolean execute(Form.Session session, FormDefinitions.Skill skill, FormConfig.Skill stats);
    }
    @FunctionalInterface interface Hook {
        void call(Form.Session session, FormDefinitions.Part part, Event event, LivingEntity target,float amount);
    }
    @FunctionalInterface interface GaugeAction {
        boolean apply(ServerPlayer player,net.minecraft.world.item.ItemStack stack,FormDefinitions.Gauge gauge);
    }
    private static final Map<String,Action> ACTIONS=new HashMap<>();
    private static final Map<String,Hook> PARTS=new HashMap<>();
    private static final Map<String,GaugeAction> GAUGES=new HashMap<>();
    private static final UUID DASH_MOD=UUID.fromString("11231518-fdae-4df8-aa98-1a5a3c9f7934");

    static void registerAction(String id,Action action) {
        if(ACTIONS.putIfAbsent(id,action)!=null) throw new IllegalArgumentException("Duplicate action "+id);
    }
    static void registerPart(String id,Hook hook) {
        if(PARTS.putIfAbsent(id,hook)!=null) throw new IllegalArgumentException("Duplicate part "+id);
    }
    static Action action(String id) { return Objects.requireNonNull(ACTIONS.get(id),"Unknown action "+id); }
    static Hook part(String id) { return Objects.requireNonNull(PARTS.get(id),"Unknown part "+id); }
    static void registerGauge(String id,GaugeAction action) {
        if(GAUGES.putIfAbsent(id,action)!=null) throw new IllegalArgumentException("Duplicate gauge action "+id);
    }
    static GaugeAction gauge(String id) {return Objects.requireNonNull(GAUGES.get(id),"Unknown gauge action "+id);}

    static void registerBuiltins() {
        registerAction("solarion:melee",(s,k,v)->ray(s,k,v,false));
        registerAction("solarion:ray",(s,k,v)->ray(s,k,v,true));
        registerAction("solarion:target",FormBehaviors::targetAttack);
        registerAction("solarion:homing",FormBehaviors::homing);
        registerAction("solarion:summon",FormBehaviors::summon);
        registerGauge("solarion:none",(p,stack,g)->false);
        registerGauge("solarion:passive_charge",(p,stack,g)->{
            int current=FormItem.charge(stack,g);
            if(current>=g.capacity() || g.charge()==0) return false;
            FormItem.setCharge(stack,(int)Math.min(g.capacity(),(long)current+
                    Passives.increased(stack.getOrCreateTag(),"SolarionCarry",g.charge(),Growth.Node.CHARGE.value(Solarion.get(p)))),g);
            return true;
        });
        registerGauge("solarion:consumable_full",(p,stack,g)->{
            if(g.consumable().isEmpty() || (!Form.active(p) && FormItem.charge(stack,g)>=g.capacity())) return false;
            var ingredient=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation.tryParse(g.consumable()));
            if(ingredient==null) return false;
            var inventory=p.getInventory();
            for(int i=0;i<inventory.getContainerSize();i++) {
                var supply=inventory.getItem(i);
                if(!supply.is(ingredient) || supply==stack) continue;
                supply.shrink(1);
                if(!Form.active(p)) FormItem.setCharge(stack,g.capacity(),g);
                inventory.setChanged();
                return true;
            }
            return false;
        });
        registerPart("solarion:lifesteal",(s,p,event,target,amount)->{
            if(event==Event.HIT && amount>0) s.player.heal((float)(amount*Math.max(0,p.value())));
        });
        registerPart("solarion:mana_on_hit",(s,p,event,target,amount)->{
            if(event==Event.HIT && amount>0) {
                var magic=MagicState.get(s.player);
                magic.recharge((int)Math.max(0,p.value()),MagicState.capacity(s.player)).commit(s.player);
            }
        });
        registerPart("solarion:dash_float",FormBehaviors::dash);
    }

    static boolean validTarget(ServerPlayer player, LivingEntity target) {
        if(DebugItems.hostile(player,target)) return target.isPickable() && !target.isSpectator();
        if(target==player || !target.isAlive() || !target.isPickable() || target.isSpectator() || target.isInvulnerable()
                || player.isAlliedTo(target) || target.isAlliedTo(player)) return false;
        if(target instanceof FormSummon summon && summon.isOwnedBy(player)) return false;
        if(CastleMobEntities.isRetainerAlly(target) && player.getUUID().equals(CastleMobEntities.retainerOwner(target))) return false;
        return !(target instanceof Player other) || player.canHarmPlayer(other);
    }

    private static boolean ray(Form.Session s,FormDefinitions.Skill k,FormConfig.Skill stats,boolean magical) {
        var p=s.player;
        var level=p.serverLevel();
        var start=p.getEyePosition();
        var end=p.pick(stats.range(),1,false).getLocation();
        var bounds=p.getBoundingBox().expandTowards(end.subtract(start)).inflate(1);
        var hit=ProjectileUtil.getEntityHitResult(p,start,end,bounds,
                e->e instanceof LivingEntity living && validTarget(p,living),start.distanceToSqr(end));
        if(hit!=null) {
            end=hit.getLocation();
            s.hit((LivingEntity)hit.getEntity(),k,stats,magical);
        }
        if(magical) {
            Vec3 delta=end.subtract(start);
            int count=(int)Math.ceil(delta.length()*2);
            for(int i=2;i<=count;i++){
                var point=start.add(delta.scale((double)i/count));
                level.sendParticles(ParticleTypes.END_ROD,point.x,point.y,point.z,1,0,0,0,0);
            }
        } else level.sendParticles(ParticleTypes.SWEEP_ATTACK,end.x,end.y,end.z,1,0,0,0,0);
        return true;
    }

    private static List<LivingEntity> targets(Form.Session s,double range) {
        var p=s.player;
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(range),
                e->validTarget(p,e) && p.distanceToSqr(e)<=range*range && p.hasLineOfSight(e)).stream()
                .sorted(Comparator.comparingDouble(e->-e.getEyePosition().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle())))
                .toList();
    }
    private static boolean targetAttack(Form.Session s,FormDefinitions.Skill k,FormConfig.Skill stats) {
        var p=s.player;
        var best=targets(s,stats.range()).stream().filter(e->e.getEyePosition().subtract(p.getEyePosition())
                .normalize().dot(p.getLookAngle())>=Math.cos(Math.toRadians(k.aimDegrees()))).findFirst().orElse(null);
        if(best==null) return false;
        s.hit(best,k,stats,true);
        HereticVfxEntity.lightArrow(p.serverLevel(),p.getEyePosition(),best.getEyePosition(),true);
        return true;
    }
    private static boolean homing(Form.Session s,FormDefinitions.Skill k,FormConfig.Skill stats) {
        var targets=targets(s,stats.range());
        if(targets.isEmpty() || s.bolts.size()+k.count()>64) return false;
        for(int i=0;i<k.count();i++) {
            var target=targets.get(i%targets.size());
            var start=s.player.getEyePosition().add(Vec3.directionFromRotation(0,s.player.getYRot()+90)
                    .scale((i-(k.count()-1)*.5)*.23));
            s.bolts.add(new Form.Bolt(start,target,k,stats,Math.max(1,(int)Math.ceil(stats.range()/k.speed())+10)));
        }
        return true;
    }

    private static boolean summon(Form.Session s,FormDefinitions.Skill k,FormConfig.Skill stats) {
        if(s.summons.size()+k.count()>16) return false;
        boolean spawned=false;
        for(int i=0;i<k.count();i++) {
            var type=net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(
                    net.minecraft.resources.ResourceLocation.tryParse(k.summonType()));
            if(type==null || !(type.create(s.player.serverLevel()) instanceof FormSummon mob)) continue;
            double angle=i*Math.PI*2/k.count();
            var position=s.player.position().add(1.7*Math.cos(angle),0,1.7*Math.sin(angle));
            mob.moveTo(position.x,position.y,position.z,0,0);
            if(!mob.level().noCollision(mob)) continue;
            mob.setTame(true);
            mob.setOwnerUUID(s.player.getUUID());
            mob.setOrderedToSit(false);
            var damage=mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if(damage!=null) damage.setBaseValue(stats.damage());
            if(!s.player.serverLevel().addFreshEntity(mob)) continue;
            s.summons.add(mob);
            s.fire(Event.SUMMON,mob,0);
            spawned=true;
        }
        return spawned;
    }

    private static void dash(Form.Session s,FormDefinitions.Part part,Event event,LivingEntity target,float amount) {
        if(event!=Event.MOVE && event!=Event.END) return;
        var p=s.player;
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed==null) return;
        boolean running=event==Event.MOVE && p.isSprinting() && !p.isInWaterOrBubble() && !p.isInLava()
                && !p.isFallFlying() && !p.isPassenger() && !p.getAbilities().flying;
        if(running) {
            if(speed.getModifier(DASH_MOD)==null) {
                speed.addTransientModifier(new AttributeModifier(DASH_MOD,"form dash",Math.max(0,part.value()),
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
            p.setMaxUpStep(Math.max(s.originalStep,(float)part.tertiary()));
            var velocity=p.getDeltaMovement();
            if(!p.onGround() && velocity.y<part.secondary()) {
                p.setDeltaMovement(velocity.x,part.secondary(),velocity.z);
                p.fallDistance=0;
                p.hurtMarked=true;
            }
            s.fire(Event.DASH,null,0);
        } else {
            speed.removeModifier(DASH_MOD);
            p.setMaxUpStep(s.originalStep);
        }
    }
}
