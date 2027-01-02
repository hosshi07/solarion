package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;

import java.util.*;
import java.util.function.*;
import static dev.solarion.Growth.Node.*;
import static dev.solarion.PlayerData.Affinity;
import static dev.solarion.BranchRules.DATA;

/** Short-lived server state. No entity references survive world changes. */
@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class BranchRuntime {
    static final DeferredRegister<MobEffect> EFFECTS=DeferredRegister.create(ForgeRegistries.MOB_EFFECTS,Solarion.ID);
    static final RegistryObject<MobEffect> EROSION=EFFECTS.register("erosion",()->new MobEffect(MobEffectCategory.HARMFUL,0x90215a){});
    static final RegistryObject<MobEffect> FORGE_EMPOWER=EFFECTS.register("forge_empower",()->{
        var cfg=VolcanoCoreWeapons.DATA.blade();
        return new MobEffect(MobEffectCategory.BENEFICIAL,0xf0a838){}
                .addAttributeModifier(Attributes.ATTACK_DAMAGE,"c8c3a8d1-5f44-4a2b-9a67-3e72a1c90101",
                        cfg.forgeAttackBonus(),AttributeModifier.Operation.MULTIPLY_TOTAL)
                .addAttributeModifier(Attributes.ARMOR,"c8c3a8d1-5f44-4a2b-9a67-3e72a1c90102",
                        cfg.forgeDefenseBonus(),AttributeModifier.Operation.MULTIPLY_TOTAL);
    });
    static final RegistryObject<MobEffect> WISDOM_INK=EFFECTS.register("wisdom_ink",
            ()->new MobEffect(MobEffectCategory.BENEFICIAL,0x4ce4ff){});
    private static final BranchRules.Nature N=DATA.nature();
    private static final BranchRules.Space S=DATA.space();
    private static final BranchRules.Order O=DATA.order();
    private static final BranchRules.Chaos C=DATA.chaos();
    private static final Map<ServerPlayer,State> states=new WeakHashMap<>();
    private static final Map<LivingEntity,Effects> affected=new WeakHashMap<>();
    private static final class State {
        PlayerData data;
        String climate="";
        Vec3 garden,origin,aim;
        long gardenEnd,nextBloom,echo,charge,heart,guard,judgment;
        final Map<UUID,Long> entered=new HashMap<>();
        boolean charged;
    }
    private record Lease(UUID owner,State session,Growth.Node source,long end){
        ServerPlayer owner(LivingEntity t){
            if(t.level().getGameTime()>=end || !(t.level() instanceof ServerLevel l)) return null;
            var p=l.getServer().getPlayerList().getPlayer(owner);
            return p!=null && states.get(p)==session && p.level()==l && enabled(p,source)?p:null;
        }
    }
    private static final class Effects {
        Lease shield,clean,mist,curse,mark,root;
        long nextHeart,nextCurse,nextHeal,nextDamage;
        float hp;
        int marks;
    }
    private static Effects effects(LivingEntity e){return affected.computeIfAbsent(e,k->new Effects());}
    private static ServerPlayer owner(Lease l,LivingEntity t){return l==null?null:l.owner(t);}
    private static long now(Entity e){return e.level().getGameTime();}
    private static Lease lease(ServerPlayer p,Growth.Node n,int ticks){return new Lease(p.getUUID(),states.get(p),n,now(p)+ticks);}
    static boolean enabled(ServerPlayer p,Growth.Node n){
        var s=states.get(p);
        return s!=null && p.isAlive() && !p.isSpectator() && n.active(s.data);
    }

    static boolean ally(ServerPlayer p,LivingEntity e){
        return e.isAlive() && !e.isSpectator() && friendly(p,e);
    }
    private static boolean friendly(ServerPlayer p,LivingEntity e){
        return (p==e || p.isAlliedTo(e) || e.isAlliedTo(p)
                || e instanceof OwnableEntity pet && p.getUUID().equals(pet.getOwnerUUID()));
    }
    static boolean enemy(ServerPlayer p,LivingEntity e){
        return !(e instanceof Player) && !ally(p,e) && !(e instanceof OwnableEntity pet && pet.getOwnerUUID()!=null)
                && (e instanceof Enemy || e instanceof Mob mob && mob.getTarget()==p || DebugItems.hostile(p,e))
                && FormBehaviors.validTarget(p,e);
    }
    private static List<LivingEntity> near(ServerPlayer p,Vec3 at,double r,boolean friends){
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(r),
                e->e.distanceToSqr(at)<=r*r && (friends?ally(p,e):enemy(p,e)));
    }
    private static void fx(ServerPlayer p,String name,Vec3 at){
        PlayerSync.startCircle(p,new SigilStart("branch_"+name,now(p),p.getId(),at,p.getYRot(),p.getXRot(),now(p)^p.getId()));
    }
    private static void strike(ServerPlayer p,LivingEntity t,Affinity a,double power){
        float hit=AffinityScaling.damage(p,t,a,power);
        if(hit<=0)return;
        // A proc can coincide with its triggering hit. Do not reset the target's immunity timer.
        t.hurt(new ProcDamage(p,false),hit);
    }
    private static final class ProcDamage extends net.minecraft.world.damagesource.DamageSource {
        final boolean erosion;
        ProcDamage(ServerPlayer p,boolean erosion){
            super(p.damageSources().indirectMagic(p,p).typeHolder(),p,p);
            this.erosion=erosion;
        }
        @Override public boolean is(TagKey<net.minecraft.world.damagesource.DamageType> tag){
            return tag==DamageTypeTags.BYPASSES_COOLDOWN || super.is(tag);
        }
    }
    static void refresh(ServerPlayer p,PlayerData d){
        var s=states.computeIfAbsent(p,k->new State());
        if(!SPACE6.active(d) || !SPACE6.active(s.data)){s.charged=false;s.charge=now(p)+S.chargeTicks();}
        if(!NATURE6.active(s.data)) s.heart=now(p)+N.heartTicks();
        if(!NATURE3.active(d)) s.garden=null;
        if(!NATURE4.active(d)) s.entered.clear();
        if(!SPACE5.active(d)) s.origin=null;
        s.data=d;
        if(!NATURE5.active(d) && !s.climate.isEmpty()) climate(p,s,"");
    }
    private static void clear(ServerPlayer p){
        var s=states.remove(p);
        if(s!=null && !s.climate.isEmpty()) climate(p,s,"");
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p) clear(p);
    }
    @SubscribeEvent public static void move(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p){clear(p);refresh(p,Solarion.get(p));}
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e){states.clear();affected.clear();}

    // Bind active nodes to shared impact and periodic triggers.
    private record Impact(Growth.Node node,BiConsumer<ServerPlayer,LivingEntity> action){}
    private static final Map<Affinity,Impact> hits=Map.of(
            Affinity.NATURE,new Impact(NATURE3,BranchRuntime::plant),
            Affinity.SPACE,new Impact(SPACE4,(p,t)->t.knockback(S.push(),p.getX()-t.getX(),p.getZ()-t.getZ())),
            Affinity.CHAOS,new Impact(CHAOS3,BranchRuntime::mark));
    static void hit(ServerPlayer p,Affinity a,LivingEntity t){
        var hook=hits.get(a);
        if(hook==null || !enabled(p,hook.node))return;
        // A finishing hit still has a valid location, but cannot receive a status or knockback.
        if(enemy(p,t) || a==Affinity.NATURE && !t.isAlive() && t instanceof Enemy
                && !(t instanceof OwnableEntity) && !friendly(p,t))hook.action.accept(p,t);
    }
    private static final Map<Growth.Node,BiConsumer<ServerPlayer,State>> periodic=Map.of(
            NATURE3,BranchRuntime::bloom, NATURE5,BranchRuntime::resonate, NATURE6,BranchRuntime::heart,
            SPACE5,BranchRuntime::echo, SPACE6,(p,s)->{if(now(p)>=s.charge)s.charged=true;});
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        var s=states.get(p);
        if(s==null || !p.isAlive())return;
        if(p.isSpectator()){
            if(!s.climate.isEmpty())climate(p,s,"");
            return;
        }
        periodic.forEach((node,action)->{if(node.active(s.data)) action.accept(p,s);});
    }
    private static void plant(ServerPlayer p,LivingEntity t){
        var s=states.get(p);
        if(s.garden==null || s.garden.distanceToSqr(t.position())>N.radius()*N.radius()){
            s.entered.clear();
            s.nextBloom=now(p);
        }
        s.garden=t.position();
        s.gardenEnd=now(p)+N.life();
    }
    private static void bloom(ServerPlayer p,State s){
        long time=now(p);
        if(s.garden==null) return;
        if(time>=s.gardenEnd){s.garden=null;s.entered.clear();return;}
        if(time<s.nextBloom) return;
        s.nextBloom=time+N.pulse();
        fx(p,"garden",s.garden);
        var present=new HashSet<UUID>();
        for(var t:near(p,s.garden,N.radius(),false)){
            var a=effects(t);
            if(time>=a.nextDamage){a.nextDamage=time+N.pulse();strike(p,t,Affinity.NATURE,N.damage());}
            if(!NATURE4.active(s.data) || !t.isAlive()) continue;
            present.add(t.getUUID());
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,N.pulse(),N.slow()-1));
            long start=s.entered.computeIfAbsent(t.getUUID(),k->time);
            if(time-start>=N.rootAfter()){
                a.root=lease(p,NATURE4,N.rootTicks());
                s.entered.put(t.getUUID(),time+N.rootTicks());
                HereticVfxEntity.briar(p.serverLevel(),t,t.getBbWidth(),t.getBbHeight(),N.rootTicks());
            }
        }
        s.entered.keySet().retainAll(present);
        for(var t:near(p,s.garden,N.radius(),true)){
            var a=effects(t);
            if(t.getHealth()<t.getMaxHealth() && time>=a.nextHeal){a.nextHeal=time+N.pulse();heal(p,t,N.heal());}
        }
    }
    private static void heart(ServerPlayer p,State s){
        if(now(p)<s.heart)return;
        s.heart=now(p)+N.heartTicks();
        for(var t:near(p,p.position(),N.heartRadius(),true)){
            if(t.getHealth()>=t.getMaxHealth()) continue;
            var a=effects(t);
            if(now(p)<a.nextHeart) continue;
            a.nextHeart=now(p)+N.heartTicks();
            heal(p,t,t.getMaxHealth()*N.heartRatio());
            HereticVfxEntity.pollen(p.serverLevel(),t);
        }
    }
    private static final UUID RESONANCE=UUID.fromString("4ea92d33-b55f-4530-8d80-a216ec7b0301");
    private static void bonus(ServerPlayer p,Attribute attr,double value){
        var a=p.getAttribute(attr);
        if(a==null)return;
        var old=a.getModifier(RESONANCE);
        if(old!=null && old.getAmount()==value)return;
        if(old!=null)a.removeModifier(RESONANCE);
        if(value>0)a.addTransientModifier(new AttributeModifier(RESONANCE,"Solarion resonance",value,
                attr==Attributes.ARMOR?AttributeModifier.Operation.ADDITION:AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    private static void climate(ServerPlayer p,State s,String key){
        s.climate=key;
        bonus(p,Attributes.ARMOR,key.equals("cave")?N.caveArmor():0);
        bonus(p,ForgeMod.SWIM_SPEED.get(),key.equals("water")?N.swimSpeed():0);
        bonus(p,Attributes.MOVEMENT_SPEED,key.equals("water")?N.waterSpeed():key.equals("sky") && p.isSprinting()?N.airSpeed():0);
    }
    static boolean climate(net.minecraft.world.entity.player.Player p,String key){
        if(p instanceof ServerPlayer sp)return enabled(sp,NATURE5) && states.get(sp).climate.equals(key);
        return environment(p).equals(key);
    }
    private static String environment(Player p){
        var w=p.level();
        var pos=p.blockPosition();
        var biome=w.getBiome(pos);
        String path=biome.unwrapKey().map(k->k.location().getPath()).orElse("");
        boolean sky=w.canSeeSky(pos);
        return N.priority().stream().filter(k->switch(k){
            case "heat" -> w.dimensionType().ultraWarm() || path.contains("desert") || path.contains("volcan");
            case "cold" -> biome.value().coldEnoughToSnow(pos);
            case "water" -> p.isInWaterRainOrBubble() || BlockPos.betweenClosedStream(pos.offset(-N.waterDistance(),-1,-N.waterDistance()),
                    pos.offset(N.waterDistance(),0,N.waterDistance())).anyMatch(b->w.getFluidState(b).is(FluidTags.WATER));
            case "cave" -> pos.getY()<N.underground() || !sky && pos.getY()<w.getSeaLevel() || path.contains("cave");
            case "forest" -> biome.is(BiomeTags.IS_FOREST) || path.matches(".*(flower|plains|meadow|grassland|grove).*");
            case "sky" -> sky || pos.getY()>=N.high();
            default -> false;
        }).findFirst().orElse("");
    }
    @SubscribeEvent public static void mining(PlayerEvent.BreakSpeed e){
        var player=e.getEntity();
        var data=player instanceof ServerPlayer p?Solarion.get(p)
                :player.level().isClientSide?ClientPlayerData.current().orElse(null):null;
        if(NATURE5.active(data) && environment(player).equals("cave"))
            e.setNewSpeed((float)(e.getNewSpeed()*(1+N.miningSpeed())));
    }
    private static void resonate(ServerPlayer p,State s){
        if(p.tickCount%N.terrainTicks()!=0){
            if(s.climate.equals("sky"))bonus(p,Attributes.MOVEMENT_SPEED,p.isSprinting()?N.airSpeed():0);
            return;
        }
        var key=environment(p);
        if(!key.equals(s.climate) || key.equals("sky"))climate(p,s,key);
        if(key.equals("water"))mana(p,N.waterMana());
        if(key.equals("forest")){
            if(p.isHurt()) p.heal(N.forestHeal());
            mana(p,N.forestMana());
        }
    }
    private static void mana(ServerPlayer p,int amount){
        var m=MagicState.get(p);
        int cap=MagicState.capacity(p);
        if(m.mana()<cap)m.recharge(amount,cap).commit(p);
    }

    static void cast(ServerPlayer p){
        if(!enabled(p,SPACE5))return;
        var s=states.get(p);
        if(s.origin!=null)return;
        s.origin=p.getEyePosition();
        s.aim=p.getLookAngle();
        s.echo=now(p)+S.delay();
        fx(p,"rift",s.origin);
    }
    private static void echo(ServerPlayer p,State s){
        if(s.origin==null || now(p)<s.echo)return;
        var from=s.origin;
        s.origin=null;
        var w=p.serverLevel();
        var to=w.clip(new ClipContext(from,from.add(s.aim.scale(S.reach())),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
        for(var t:w.getEntitiesOfClass(LivingEntity.class,new AABB(from,to).inflate(S.width()),e->enemy(p,e))){
            var box=t.getBoundingBox().inflate(S.width());
            if(box.contains(from)||box.clip(from,to).isPresent())strike(p,t,Affinity.SPACE,S.damage());
        }
        HereticVfxEntity.lightArrow(w,from,to,true);
    }
    private static void dodge(ServerPlayer p,LivingEntity attacker,boolean rear){
        var w=p.serverLevel();
        var forward=Vec3.directionFromRotation(0,rear?attacker.getYRot():p.getYRot()+90);
        var base=rear?attacker.position():p.position();
        int sign=p.getRandom().nextBoolean()?1:-1;
        for(int i=0;i<(rear?1:2);i++){
            var to=base.add(forward.scale(rear?-S.behind():sign*S.side()));
            sign=-sign;
            var box=p.getBoundingBox().move(to.subtract(p.position()));
            var pos=BlockPos.containing(to);
            if(!w.hasChunkAt(pos) || !w.getWorldBorder().isWithinBounds(box) || !w.noCollision(p,box)
                    || w.containsAnyLiquid(box) || !w.getBlockState(pos.below()).isFaceSturdy(w,pos.below(),net.minecraft.core.Direction.UP)
                    || BlockPos.betweenClosedStream(box.inflate(0,.01,0)).anyMatch(b->{
                        var state=w.getBlockState(b);
                        return state.is(BlockTags.FIRE)||state.getBlock() instanceof net.minecraft.world.level.block.CactusBlock
                            ||state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)||state.is(BlockTags.CAMPFIRES)
                            ||state.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW);
                    }))continue;
            if(w.clip(new ClipContext(p.getEyePosition(),to.add(0,p.getEyeHeight(),0),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            if(Wards.locked(p,to))continue;
            p.teleportTo(to.x,to.y,to.z);
            p.fallDistance=0;
            break;
        }
        fx(p,"rift",p.position());
    }

    private static void shield(ServerPlayer p,LivingEntity t,Growth.Node source,float hp){
        if(hp<=0)return;
        var a=effects(t);
        if(owner(a.shield,t)!=null && a.hp>hp)return;
        a.shield=lease(p,source,O.shieldTicks());
        a.hp=hp;
        fx(p,"guard",t.position());
    }
    static void heal(ServerPlayer p,LivingEntity t,float amount){
        if(amount<=0 || !ally(p,t))return;
        float before=t.getHealth();
        t.heal(amount);
        float extra=before+amount-t.getMaxHealth();
        if(extra>0 && t.getHealth()>=t.getMaxHealth() && enabled(p,ORDER3))
            shield(p,t,ORDER3,Math.min(O.overflowCap(),extra));
        if(t.getHealth()>before) support(p,t,(t.getHealth()-before)*O.healScale());
    }
    static void bless(ServerPlayer p,LivingEntity t,MobEffectInstance buff){
        if(ally(p,t) && t.addEffect(buff,p))
            support(p,t,(buff.getAmplifier()+1d)*buff.getDuration()*O.buffScale());
    }
    static void support(ServerPlayer p,LivingEntity t,double strength){
        if(!enabled(p,ORDER4))return;
        effects(t).clean=lease(p,ORDER4,O.protectionTicks());
        t.getActiveEffects().stream().filter(x->x.getEffect().getCategory()==MobEffectCategory.HARMFUL)
                .map(MobEffectInstance::getEffect).findFirst().ifPresent(t::removeEffect);
        var s=states.get(p);
        if(!enabled(p,ORDER6) || now(p)<s.judgment)return;
        s.judgment=now(p)+O.judgeCooldown();
        fx(p,"judgment",t.position());
        for(var mob:near(p,t.position(),O.judgeRadius(),false))
            strike(p,mob,Affinity.ORDER,Math.min(O.judgeCap(),O.baseDamage()+strength));
    }
    @SubscribeEvent public static void resist(MobEffectEvent.Applicable e){
        var t=e.getEntity();
        if(t.level().isClientSide || e.getEffectInstance().getEffect().getCategory()!=MobEffectCategory.HARMFUL)return;
        var a=affected.get(t);
        double chance=a!=null && owner(a.clean,t)!=null?O.resist():0;
        if(t instanceof ServerPlayer p && climate(p,"cold") && e.getEffectInstance().getEffect()==MobEffects.MOVEMENT_SLOWDOWN)
            chance=Math.max(chance,N.coldResistance());
        if(chance>0 && t.getRandom().nextDouble()<chance)e.setResult(Event.Result.DENY);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void defend(LivingDamageEvent e){
        var t=e.getEntity();
        if(t.level().isClientSide || e.getAmount()<=0 || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        if(e.getSource() instanceof ProcDamage proc && proc.erosion && Survey.boss(t))
            e.setAmount(Math.min(C.bossCap(),e.getAmount()));
        var a=affected.get(t);
        float protection=a!=null && owner(a.shield,t)!=null?a.hp:0;
        var attacker=e.getSource().getEntity();
        if(t instanceof ServerPlayer p && attacker instanceof LivingEntity mob && mob!=p && enabled(p,SPACE3)){
            var s=states.get(p);
            if(s.charged && enabled(p,SPACE6) && e.getAmount()>=t.getHealth()+protection){
                s.charged=false;
                s.charge=now(p)+S.chargeTicks();
                e.setCanceled(true);
                dodge(p,mob,true);
                return;
            }
            if(p.getRandom().nextDouble()<S.chance()){
                e.setCanceled(true);
                dodge(p,mob,false);
                return;
            }
        }
        if(protection>0){
            float spent=Math.min(a.hp,e.getAmount());
            a.hp-=spent;
            e.setAmount(e.getAmount()-spent);
        }
        if(e.getAmount()<t.getMaxHealth()*O.guardThreshold() || e.getAmount()>=t.getHealth())return;
        for(var p:((ServerLevel)t.level()).players()){
            if(!enabled(p,ORDER5) || !ally(p,t) || p.distanceToSqr(t)>O.guardRadius()*O.guardRadius())continue;
            var s=states.get(p);
            if(now(p)<s.guard)continue;
            s.guard=now(p)+O.guardCooldown();
            shield(p,t,ORDER5,O.guardAmount());
            break;
        }
    }
    static double desperation(ServerPlayer p,double scale){
        return enabled(p,CHAOS5)?1+scale*(1-Math.min(1,p.getHealth()/p.getMaxHealth())):1;
    }
    private static void mark(ServerPlayer p,LivingEntity t){
        var a=effects(t);
        if(owner(a.mark,t)!=p)a.marks=0;
        a.mark=lease(p,CHAOS3,C.markTicks());
        infect(p,t);
        if(++a.marks<C.stacks())return;
        a.marks=0;
        fx(p,"hex",t.position());
        for(var mob:near(p,t.position(),C.blastRadius(),false)){
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,C.debuffTicks(),C.slow()-1),p);
            mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,C.debuffTicks(),C.weakness()-1),p);
            strike(p,mob,Affinity.CHAOS,C.blastDamage());
        }
    }
    private static void infect(ServerPlayer p,LivingEntity t){
        if(!enabled(p,CHAOS6))return;
        var a=effects(t);
        var previous=owner(a.curse,t);
        if(previous!=null && previous!=p)return;
        var debuff=new MobEffectInstance(EROSION.get(),C.curseTicks(),0,false,true,true);
        t.addEffect(debuff,p);
        if(!t.hasEffect(EROSION.get()))return;
        a.curse=lease(p,CHAOS6,C.curseTicks());
        p.serverLevel().getChunkSource().broadcast(t,new net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket(t.getId(),debuff));
        if(previous==null){
            a.nextCurse=now(t)+C.curseInterval();
            fx(p,"hex",t.position());
        }
    }
    private static boolean harmful(LivingEntity t){
        return t.getActiveEffects().stream().anyMatch(x->x.getEffect().getCategory()==MobEffectCategory.HARMFUL);
    }
    private static ServerPlayer fogSource(LivingEntity t,Effects a){
        if(a!=null){
            var caster=owner(a.mark,t);
            if(caster!=null && enabled(caster,CHAOS4) && !friendly(caster,t))return caster;
            caster=owner(a.curse,t);
            if(caster!=null && !friendly(caster,t))return caster;
        }
        if(!(t instanceof Enemy) || t instanceof OwnableEntity)return null;
        return ((ServerLevel)t.level()).players().stream()
                .filter(p->enabled(p,CHAOS4) && !friendly(p,t) && p.distanceToSqr(t)<=C.mistSourceRange()*C.mistSourceRange())
                .min(Comparator.comparingDouble(p->p.distanceToSqr(t))).orElse(null);
    }
    private static void fog(ServerPlayer p,LivingEntity t,boolean spread){
        for(var other:near(p,t.position(),C.mistRadius(),false)){
            if(other==t)continue;
            var a=effects(other);
            var next=lease(p,CHAOS4,spread?C.mistTicks():C.curseInterval());
            if(owner(a.mist,other)==null || a.mist.end<=next.end)a.mist=next;
        }
    }
    @SubscribeEvent public static void living(LivingEvent.LivingTickEvent e){
        var t=e.getEntity();
        if(t.level().isClientSide || !t.isAlive())return;
        var a=affected.get(t);
        if(t.tickCount%C.curseInterval()==0){
            if(a==null && t.hasEffect(EROSION.get()))t.removeEffect(EROSION.get());
            if(!t.getActiveEffects().isEmpty() && harmful(t)){
                var caster=fogSource(t,a);
                if(caster!=null && enemy(caster,t))fog(caster,t,false);
            }
        }
        if(a==null)return;
        var root=owner(a.root,t);
        if(root!=null && enemy(root,t)){
            if(t instanceof Mob mob)mob.getNavigation().stop();
            t.setDeltaMovement(0,t.getDeltaMovement().y,0);
        }
        var p=owner(a.curse,t);
        if(a.curse!=null && (p==null || !enemy(p,t) || !t.hasEffect(EROSION.get()))){
            a.curse=null;
            t.removeEffect(EROSION.get());
            ((ServerLevel)t.level()).getChunkSource().broadcast(t,new net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket(t.getId(),EROSION.get()));
            p=null;
        }
        if(p!=null && now(t)>=a.nextCurse){
            a.nextCurse=now(t)+C.curseInterval();
            float dmg=(float)(t.getMaxHealth()*C.curseRatio()*Encounters.factor(t,Affinity.CHAOS)
                    *desperation(p,C.desperationPower()));
            if(Survey.boss(t))dmg=Math.min(dmg,C.bossCap());
            if(dmg>0)t.hurt(new ProcDamage(p,true),dmg);
        }

    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e){
        var t=e.getEntity();
        if(t.level().isClientSide)return;
        if(t instanceof ServerPlayer player)clear(player);
        var a=affected.remove(t);
        var caster=harmful(t)?fogSource(t,a):null;
        if(caster==null && a!=null)caster=owner(a.mist,t);
        if(caster!=null && !friendly(caster,t))fog(caster,t,true);
        if(a==null)return;
        var p=owner(a.curse,t);
        if(p==null || friendly(p,t) || !t.hasEffect(EROSION.get()))return;
        for(var mob:near(p,t.position(),C.spread(),false))infect(p,mob);
        double ratio=desperation(p,C.desperationDrain());
        p.heal((float)(C.deathHp()*ratio));
        mana(p,(int)Math.round(C.deathMp()*ratio));
    }
    @SubscribeEvent public static void adjust(LivingHurtEvent e){
        var t=e.getEntity();
        if(t.level().isClientSide)return;
        double scale=1;
        if(t instanceof ServerPlayer p){
            if(e.getSource().is(DamageTypeTags.IS_FIRE) && climate(p,"heat"))scale*=1-N.heatResistance();
            if(e.getSource().is(DamageTypeTags.IS_FALL) && climate(p,"sky"))scale*=1-N.fallReduction();
            if(e.getSource().is(DamageTypeTags.IS_FREEZING) && climate(p,"cold"))scale*=1-N.coldResistance();
        }
        if(inFog(t))scale*=1+C.damageTaken();
        if(e.getSource().getEntity() instanceof LivingEntity attacker && inFog(attacker))scale*=1-C.attackReduction();
        e.setAmount((float)Math.max(0,e.getAmount()*scale));
    }
    private static boolean inFog(LivingEntity t){
        var a=affected.get(t);
        var p=a==null?null:owner(a.mist,t);
        return p!=null && enemy(p,t);
    }
}
