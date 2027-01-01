package dev.solarion;

import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

final class HorizontalFlash implements Katana.Style {
    private static final DustParticleOptions EDGE = new DustParticleOptions(new Vector3f(.92f,.99f,1),.58f);
    private static final DustParticleOptions STEEL = new DustParticleOptions(new Vector3f(.32f,.56f,.78f),.65f);
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1,.74f,.27f),.55f);

    private static Vec3 forward(Player p) {
        return Vec3.directionFromRotation(0,p.getYRot()).normalize();
    }
    private static void play(ServerPlayer p, SoundEvent sound, float pitch) {
        p.serverLevel().playSound(null,p.getX(),p.getY(),p.getZ(),sound,SoundSource.PLAYERS,.75f,pitch);
    }
    private static void dot(ServerPlayer p, Vec3 v, DustParticleOptions color) {
        p.serverLevel().sendParticles(color,v.x,v.y,v.z,1,0,0,0,0);
    }
    private static void arc(ServerPlayer p, double radius, double angle, int steps, double tilt) {
        arc(p,forward(p),radius,angle,steps,tilt);
    }
    private static void arc(ServerPlayer p, Vec3 f, double radius, double angle, int steps, double tilt) {
        Vec3 right = new Vec3(-f.z,0,f.x);
        var origin = p.position().add(0,p.getBbHeight()*.56,0);
        for (int i=-steps; i<=steps; i++) {
            double t = (double)i/steps;
            double a = t*angle;
            Vec3 dir = f.scale(Math.cos(a)).add(right.scale(Math.sin(a)));
            Vec3 v = origin.add(dir.scale(radius)).add(0,t*tilt,0);
            if (!clear(p,origin,v)) continue;
            dot(p,v,EDGE);
            if (Math.abs(t)<.85) dot(p,v.subtract(dir.scale(.14*(1-t*t))),STEEL);
        }
    }
    private static boolean clear(ServerPlayer p, Vec3 a, Vec3 b) {
        return p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                .getType()==HitResult.Type.MISS;
    }
    public void draw(ServerPlayer p) {
        play(p,Magic.DRAW.get(),1);
        arc(p,1.45,1.05,10,.38);
    }
    public void cut(ServerPlayer p) {
        play(p,Magic.CUT.get(),1);
        arc(p,1.25,.62,6,-.44);
    }
    public void sheathe(ServerPlayer p) { play(p,Magic.SHEATHE.get(),1); }
    public void charged(ServerPlayer p,int stage) {
        play(p,Magic.CHARGE.get(),.72f+.22f*stage);
    }
    public void stance(ServerPlayer p,int stage) {
        if (p.tickCount%5!=0) return;
        var f=forward(p);
        var hand=p.position().add(f.z*.36,.88,-f.x*.36);
        for(int i=0;i<stage;i++) dot(p,hand.add(f.scale(.34+i*.18)),i==2?GOLD:EDGE);
    }
    static boolean enemy(ServerPlayer p, LivingEntity e) {
        return !(e instanceof Player || e instanceof OwnableEntity || e instanceof FormSummon)
                && !CastleMobEntities.isRetainerAlly(e) && !p.isAlliedTo(e) && !e.isAlliedTo(p)
                && FormBehaviors.validTarget(p,e)
                && (e instanceof Enemy || e instanceof Mob mob && mob.getTarget()==p || DebugItems.hostile(p,e));
    }
    static double travel(Player p, Vec3 dir, double distance, double gap) {
        var world=p.level();
        var body=p.getBoundingBox();
        var sweep=body.expandTowards(dir.scale(distance+gap));
        double wall=distance+gap;
        for (var shape:world.getBlockCollisions(p,sweep))
            for (var box:shape.toAabbs()) wall=KatanaRules.limit(body,dir,wall,box);
        distance=Math.min(distance,wall);
        for (var e:world.getEntities(p,sweep,e->e.isAlive() && !e.isSpectator() && e.isPickable())) {
            var box=e.getBoundingBox();
            if (e instanceof LivingEntity && KatanaRules.limit(body,dir,wall,box)<wall)
                distance=KatanaRules.approach(body,dir,distance,gap,box);
            else distance=KatanaRules.limit(body,dir,distance,box);
        }
        var border=world.getWorldBorder();
        if (sweep.minX<border.getMinX() || sweep.maxX>border.getMaxX()
                || sweep.minZ<border.getMinZ() || sweep.maxZ>border.getMaxZ()) {
            for (var box:border.getCollisionShape().toAabbs())
                distance=KatanaRules.limit(body,dir,distance,box);
        }
        return distance;
    }
    // The owner predicts the same short movement as the server. Other players use
    // vanilla entity interpolation. Only the server resolves hits and the endpoint.
    static final class Dash {
        final Vec3 dir;
        final KatanaRules.Stage stage;
        final double range, gap;
        private int tick;
        private Vec3 previous;
        private final net.minecraft.world.level.Level level;

        Dash(Player p, Katana blade, ItemStack stack, KatanaRules.Stage stage) {
            dir=forward(p);
            previous=p.position();
            level=p.level();
            this.stage=stage;
            range=blade.distance(stack,stage);
            gap=blade.rules.standOff();
        }

        boolean interrupted(Player p) {
            return level!=p.level() || p.position().distanceToSqr(previous)>4;
        }

        boolean advance(Player p) {
            // Movement packets from the controlling client can be a tick ahead or behind.
            // Never accumulate them on top of the distance already resolved here.
            double step=range*(stage.fraction(tick+1)-stage.fraction(tick));
            tick++;
            p.setSprinting(false);
            p.setDeltaMovement(0,p.getDeltaMovement().y,0);
            p.setPos(previous.x,p.getY(),previous.z);
            double allowed=travel(p,dir,step,gap);
            p.move(MoverType.SELF,dir.scale(allowed));
            previous=p.position();
            return allowed<step || p.horizontalCollision || tick>=stage.dashTicks();
        }
    }

    public Katana.Flash flash(ServerPlayer p, Katana blade, ItemStack stack, KatanaRules.Stage stage) {
        var dash=new Dash(p,blade,stack,stage);
        return player -> {
            if (dash.interrupted(player)) return Katana.Outcome.CANCELLED;
            boolean finished=dash.advance(player);
            if (finished) {
                // Reconcile once at the stop, without resetting the camera on every step.
                var end=dash.previous;
                player.connection.teleport(end.x,end.y,end.z,player.getYRot(),player.getXRot());
                player.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
                strike(player,dash.dir,blade,stack,stage);
            }
            return finished ? Katana.Outcome.STRUCK : Katana.Outcome.MOVING;
        };
    }

    private void strike(ServerPlayer p,Vec3 dir,Katana blade,ItemStack stack,KatanaRules.Stage stage) {
        var end=p.position();
        play(p,Magic.FLASH.get(),1);
        double r=blade.rules.radius();
        var origin=end.add(0,p.getBbHeight()*.56,0);
        boolean hit=false;
        for (var e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(r,0,r),e->enemy(p,e))) {
            var point=KatanaRules.closestPoint(origin,e.getBoundingBox());
            var delta=point.subtract(origin).multiply(1,0,1);
            if (delta.dot(dir)<0 || delta.lengthSqr()>r*r || !clear(p,origin,point)) continue;
            float damage=AffinityScaling.damage(p,e,blade.rules.affinity(),blade.power(stack,stage));
            if (damage>0 && e.hurt(new ForgeGear.SkillHit(p),damage)) {
                hit=true;
                p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,point.x,point.y,point.z,12,.15,.09,.15,.13);
            }
        }
        if (hit) play(p,Magic.HIT.get(),1);
    }
}
