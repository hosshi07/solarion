package dev.solarion;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
import static dev.solarion.SpellBook.*;

@Mod.EventBusSubscriber(modid=Solarion.ID)
final class SpellCasting {
    // Only transient casts live here. Save selection and cooldowns separately on the player.
    private static final Map<ServerPlayer,SpellCasting> ACTIVE=new HashMap<>();
    private final List<Cast> casts=new ArrayList<>();
    private Spell ward;
    private float hp;
    private float capacity;
    private long expires;

    record Shape(Kind kind,Vec3 start,Vec3 end,float radius,int color,String visual,boolean impact) {
        void write(FriendlyByteBuf buf) {
            buf.writeEnum(kind);
            for(var v:List.of(start,end)) buf.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);
            buf.writeFloat(radius).writeInt(color);
            buf.writeUtf(visual==null?"":visual).writeBoolean(impact);
        }
        static Vec3 point(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
        static Shape read(FriendlyByteBuf b){return new Shape(b.readEnum(Kind.class),point(b),point(b),b.readFloat(),b.readInt(),b.readUtf(),b.readBoolean());}
    }
    record Frame(int owner,float hp,float capacity,int tint,List<Shape> shapes) {
        void write(FriendlyByteBuf b){
            b.writeVarInt(owner);
            b.writeFloat(hp).writeFloat(capacity).writeInt(tint);
            b.writeCollection(shapes,(buf,s)->s.write(buf));
        }
        static Frame read(FriendlyByteBuf b){
            return new Frame(b.readVarInt(),b.readFloat(),b.readFloat(),b.readInt(),b.readList(Shape::read));
        }
    }

    static boolean begin(ServerPlayer p,Spell s) {
        var state=ACTIVE.computeIfAbsent(p,k->new SpellCasting());
        var data=Solarion.get(p);
        if(s.kind()==Kind.BARRIER) {
            long now=p.level().getGameTime();
            if(state.hp>0 && state.expires>now && !s.replace()) return false;
            float cap=(float)(s.hp()*AbilityNumbers.spellPower(data,ForgeGear.wand(p),s));
            state.ward=s;
            state.capacity=cap;
            state.hp=cap;
            int ticks=AbilityNumbers.duration(p,data,s);
            state.expires=now+ticks;
            BranchRuntime.support(p,p,ticks*BranchRules.DATA.order().buffScale());
        } else {
            var gear=ForgeGear.wand(p);
            state.casts.add(new Cast(s,AbilityNumbers.spellPower(data,gear,s),
                    AbilityNumbers.spellReach(data,gear,s),data,p));
        }
        if(s.affinity()==PlayerData.Affinity.SPACE) Passives.spaceCast(p);
        return true;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void protect(LivingDamageEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer p)) return;
        var state=ACTIVE.get(p);
        if(state==null || state.hp<=0 || p.level().getGameTime()>=state.expires || event.getAmount()<=0) return;
        var key=p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getKey(event.getSource().type());
        if(key==null || !state.ward.shields(key.toString())) return;
        float incoming=event.getAmount();
        event.setAmount(state.ward.remainingDamage(state.hp,incoming));
        state.hp=Math.max(0,state.hp-incoming);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){ACTIVE.remove(e.getEntity());}
    @SubscribeEvent public static void move(PlayerEvent.PlayerChangedDimensionEvent e){ACTIVE.remove(e.getEntity());}
    @SubscribeEvent public static void death(LivingDeathEvent e){ACTIVE.remove(e.getEntity());}
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppedEvent e){ACTIVE.clear();}
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        var state=ACTIVE.get(p);
        if(state==null) return;
        if(!p.isAlive() || p.isSpectator()){ACTIVE.remove(p);return;}
        if(p.level().getGameTime()>=state.expires) state.hp=0;
        var shapes=new ArrayList<Shape>();
        state.casts.removeIf(c->!c.tick(p,shapes));
        var w=state.ward;
        PlayerSync.effects(p,new Frame(p.getId(),state.hp,w==null?0:state.capacity,w==null?0:w.color(0),shapes));
        if(state.hp<=0 && state.casts.isEmpty() && shapes.isEmpty()) ACTIVE.remove(p);
    }

    static final double CIRCLE_FORWARD = 1.15;

    static Vec3 circleAnchor(Vec3 origin, float yaw, float pitch, double orbit, int index, int total, double forward) {
        var axis = Vec3.directionFromRotation(pitch, yaw);
        var right = Vec3.directionFromRotation(0, yaw + 90);
        var down = axis.cross(right);
        if (down.lengthSqr() < 1e-6) down = new Vec3(0, -1, 0);
        else down = down.normalize();
        double angle = SigilArt.TAU * (index + 0.5) / total;
        return origin.add(axis.scale(forward))
                .add(right.scale(orbit * Math.cos(angle)))
                .add(down.scale(orbit * Math.sin(angle)));
    }

    private static HitResult clip(ServerPlayer p,Vec3 from,Vec3 to) {
        return p.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
    }
    private static LivingEntity lock(ServerPlayer p,Spell s,double range) {
        if(!s.homing()) return null;
        double best=Math.cos(Math.toRadians(s.cone()));
        LivingEntity selected=null;
        for(var mob:p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(range),
                e->(e instanceof Enemy || DebugItems.hostile(p,e)) && FormBehaviors.validTarget(p,e) && !e.isInvisibleTo(p)
                        && p.distanceToSqr(e)<=range*range && p.hasLineOfSight(e))) {
            double dot=mob.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle());
            if(dot>best){selected=mob;best=dot;}
        }
        return selected;
    }
    private record Contact(LivingEntity target,Vec3 point) {}
    private static List<Contact> contacts(ServerPlayer p,Vec3 from,Vec3 to,double radius) {
        var hits=new ArrayList<Contact>();
        for(var target:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(from,to).inflate(radius),
                e->FormBehaviors.validTarget(p,e))) {
            var box=target.getBoundingBox().inflate(radius);
            var point=box.contains(from)?from:box.clip(from,to).orElse(null);
            if(point==null) continue;
            // A thick ray may graze a hitbox across the wall even after clipping the central axis.
            var closest=target.getBoundingBox().getCenter();
            if(clip(p,point,closest).getType()==HitResult.Type.MISS) hits.add(new Contact(target,point));
        }
        hits.sort(Comparator.comparingDouble(h->from.distanceToSqr(h.point)));
        return hits;
    }

    private static final class Cast {
        final Spell s;
        final double powerScale;
        final double rangeScale;
        final double range;
        final double laserWidth;
        final Set<UUID> damaged=new HashSet<>();
        final List<Bolt> bolts=new ArrayList<>();
        Vec3[] fixedAnchors;
        Vec3 slashStart,slashEnd;
        int age;
        final int duration;
        final double boltWidth;
        Cast(Spell s,double powerScale,double rangeScale,PlayerData data,ServerPlayer p){
            duration=AbilityNumbers.duration(p,data,s);
            boltWidth=AbilityNumbers.boltWidth(data,s);
            this.s=s;
            this.powerScale=powerScale;
            this.rangeScale=rangeScale;
            this.range=s.range()*rangeScale;
            this.laserWidth=AbilityNumbers.laserWidth(data,s,rangeScale);
        }

        void damage(ServerPlayer p,LivingEntity target) {
            boolean again=damaged.contains(target.getUUID());
            if(again && !s.repeat() && s.kind()!=Kind.LASER) return;
            var base=p.damageSources().indirectMagic(p,p);
            // Bypass only this cast's subsequent hits, never clear global invulnerability.
            var source=again?new DamageSource(base.typeHolder(),p,p) {
                @Override public boolean is(TagKey<DamageType> tag){
                    return tag==DamageTypeTags.BYPASSES_COOLDOWN || super.is(tag);
                }
            }:base;
            float amount=AbilityNumbers.hit(s.damage()*powerScale,Encounters.factor(target,s.affinity()),Passives.power(p));
            if(amount>0 && BranchEffects.hurt(p,s.affinity(),target,source,amount)) damaged.add(target.getUUID());
        }

        boolean tick(ServerPlayer p,List<Shape> shapes) {
            var eye=p.getEyePosition();
            var look=p.getLookAngle();
            boolean pending=false;
            if(s.kind()==Kind.RIFT) {
                if(age==0) {
                    slashStart=eye;
                    slashEnd=clip(p,eye,eye.add(look.scale(range))).getLocation();
                    p.swing(ForgeGear.wand(p)==p.getMainHandItem()?net.minecraft.world.InteractionHand.MAIN_HAND:
                            net.minecraft.world.InteractionHand.OFF_HAND,true);
                    for(var hit:contacts(p,eye,slashEnd,laserWidth/2)) {
                        if(hit.target.getBoundingBox().getCenter().subtract(eye).dot(look)>0) damage(p,hit.target);
                    }
                }
                // Lock the cut to the initial aim. Later frames only animate its afterglow.
                shapes.add(new Shape(Kind.RIFT,slashStart,slashEnd,(age+1f)/duration,s.color(0),s.visual(),false));
                pending=age+1<duration;
            } else if(s.kind()==Kind.LASER) {
                if(age==0 && s.circle()!=null) PlayerSync.startCircle(p,SigilStart.of(p,s));
                var block=clip(p,eye,eye.add(look.scale(range)));
                var end=block.getLocation();
                boolean impact=block.getType()!=HitResult.Type.MISS;
                if(!s.pierce() || age%s.interval()==0) {
                    for(var hit:contacts(p,eye,end,laserWidth/2)) {
                        if(age%s.interval()==0) damage(p,hit.target);
                        if(!s.pierce()){end=hit.point;impact=true;break;}
                    }
                }
                shapes.add(new Shape(Kind.LASER,eye,end,(float)laserWidth/2,s.color(0),s.visual(),impact && age%s.interval()==0));
                pending=age+1<duration;
            } else if(s.kind()==Kind.BOLT && age==0) {
                bolts.add(new Bolt(p,eye,look,s.color(0)));
            } else if(s.kind()==Kind.CIRCLES && age<=s.windup()+((long)s.circles()*s.shots()-1)*s.interval()) {
                int windup=s.windup();
                int fireAge=age-windup;
                if(age==0) {
                    fixedAnchors=new Vec3[s.circles()];
                    for(int i=0;i<s.circles();i++){
                        var candidate=circleAnchor(eye,p.getYRot(),p.getXRot(),s.orbit(),i,s.circles(),CIRCLE_FORWARD);
                        var hit=clip(p,eye,candidate);
                        if(hit.getType()!=HitResult.Type.MISS){
                            var backed=eye.lerp(hit.getLocation(),0.85);
                            fixedAnchors[i]=backed.distanceToSqr(eye)>=0.35*0.35?backed:null;
                        } else fixedAnchors[i]=candidate;
                    }
                    if(s.circle()!=null) PlayerSync.startCircle(p,SigilStart.of(p,s));
                }
                var aim=clip(p,eye,eye.add(look.scale(range))).getLocation();
                for(int i=0;i<s.circles();i++) {
                    var origin=fixedAnchors==null?null:fixedAnchors[i];
                    if(origin==null) continue;
                    var aimDir=aim.subtract(origin);
                    if(aimDir.lengthSqr()<1e-6) aimDir=look;
                    else aimDir=aimDir.normalize();
                    if(s.circle()==null) shapes.add(new Shape(Kind.CIRCLES,origin,origin.add(aimDir),(float)s.radius(),s.color(i),s.visual(),false));
                    if(fireAge>=0 && s.firing(fireAge) && fireAge/s.interval()%s.circles()==i)
                        bolts.add(new Bolt(p,origin,aimDir,s.color(s.circles()==1?fireAge/s.interval():i)));
                }
                pending=age<windup+((long)s.circles()*s.shots()-1)*s.interval();
            }
            bolts.removeIf(b->!b.tick(p,shapes));
            age++;
            return pending || !bolts.isEmpty();
        }

        private final class Bolt {
            final LivingEntity target;
            final int color;
            Vec3 position,direction;
            double left=range;
            Bolt(ServerPlayer p,Vec3 origin,Vec3 direction,int color){
                this.position=origin;this.direction=direction;this.color=color;target=lock(p,s,range);
            }
            boolean tick(ServerPlayer p,List<Shape> shapes) {
                if(target!=null && target.level()==p.level() && FormBehaviors.validTarget(p,target)){
                    var desired=target.getBoundingBox().getCenter().subtract(position).normalize();
                    direction=direction.lerp(desired,s.turn()).normalize();
                }
                double distance=Math.min(left,s.speed());
                var block=clip(p,position,position.add(direction.scale(distance)));
                var end=block.getLocation();
                var hits=contacts(p,position,end,boltWidth/2);
                if(!hits.isEmpty()) {
                    var hit=hits.get(0);
                    end=hit.point;
                    damage(p,hit.target);
                }
                shapes.add(new Shape(Kind.BOLT,position,end,(float)boltWidth/2,color,s.visual(),!hits.isEmpty() || block.getType()!=HitResult.Type.MISS));
                left-=distance;
                position=end;
                return left>0 && hits.isEmpty() && block.getType()==HitResult.Type.MISS;
            }
        }
    }
}
