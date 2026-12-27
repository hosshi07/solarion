package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import static dev.solarion.TempleRules.DATA;

/** A fixed vertical trip. No flight permission, gravity or movement attributes are changed. */
final class AscensionBeacon extends Item {
    private static final String LIFT="solarion_ascent";
    AscensionBeacon(){super(new Properties().stacksTo(1));}

    @Override public InteractionResultHolder<ItemStack> use(Level w,Player user,InteractionHand hand){
        var stack=user.getItemInHand(hand);
        if(!(user instanceof ServerPlayer p))return InteractionResultHolder.success(stack);
        if(!begin(p))return InteractionResultHolder.fail(stack);
        if(DATA.consume() && !p.getAbilities().instabuild)stack.shrink(1);
        return InteractionResultHolder.consume(stack);
    }
    private static boolean begin(ServerPlayer p){
        if(!p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSleeping() || active(p))return false;
        var site=LawTemple.get(p.serverLevel());
        if(site.center==null){
            site.retry();
            LawTemple.message(p,"temple_search");
            return false;
        }
        if(p.level().dimension()!=Level.OVERWORLD || !DATA.below(site.center,p.getX(),p.getY(),p.getZ())){
            LawTemple.message(p,"temple_range");
            return false;
        }
        if(landing(p,site.entry)==null){LawTemple.message(p,"unsafe");return false;}
        var lift=new CompoundTag();
        lift.putDouble("x",p.getX());
        lift.putDouble("z",p.getZ());
        lift.putDouble("start",p.getY());
        lift.putDouble("y",p.getY());
        lift.putInt("top",site.entry.getY());
        Solarion.persisted(p).put(LIFT,lift);
        Navigation.send(p);
        return true;
    }
    static boolean active(ServerPlayer p){return Solarion.persisted(p).contains(LIFT);}
    static void beams(ServerPlayer viewer,CompoundTag chart){
        if(viewer.level().dimension()!=Level.OVERWORLD)return;
        var list=new CompoundTag();
        for(var p:viewer.serverLevel().players())
            if(active(p) && (viewer==p || viewer.distanceToSqr(p)<AtlasRules.DATA.peerRange()*AtlasRules.DATA.peerRange()))
                list.put(p.getStringUUID(),Solarion.persisted(p).getCompound(LIFT).copy());
        if(!list.isEmpty())chart.put("ascents",list);
    }
    private static Vec3 landing(ServerPlayer p,BlockPos entry){
        var w=p.serverLevel();
        for(var at:BlockPos.spiralAround(entry,AtlasRules.DATA.landingRadius(),net.minecraft.core.Direction.NORTH,net.minecraft.core.Direction.EAST)){
            var to=Vec3.atBottomCenterOf(at);
            var floor=w.getBlockState(at.below());
            if((floor.is(LawTemple.block("temple_floor")) || floor.is(LawTemple.block("gold_trim")))
                    && w.isEmptyBlock(at) && w.isEmptyBlock(at.above()) && clear(p,to))return to;
        }
        return null;
    }
    private static boolean clear(ServerPlayer p,Vec3 to){
        var box=p.getBoundingBox().move(to.subtract(p.position()));
        var w=p.serverLevel();
        return w.getWorldBorder().isWithinBounds(box) && w.noCollision(p,box) && !w.containsAnyLiquid(box);
    }
    static void tick(ServerPlayer p,LawTemple site){
        var root=Solarion.persisted(p);
        if(!root.contains(LIFT))return;
        var ride=root.getCompound(LIFT);
        double x=ride.getDouble("x"),z=ride.getDouble("z"),y=ride.getDouble("y")+DATA.speed();
        if(site.center==null || p.level().dimension()!=Level.OVERWORLD || !p.isAlive() || p.isSpectator()
                || p.isPassenger() || p.isSleeping() || Math.hypot(p.getX()-x,p.getZ()-z)>2){
            root.remove(LIFT);
            return;
        }
        ride.putDouble("y",y);
        var to=new Vec3(x,y,z);
        boolean done=y>=site.entry.getY();
        if(done){
            root.remove(LIFT);
            to=landing(p,site.entry);
            if(to==null){
                LawTemple.message(p,"unsafe");
                to=new Vec3(x,ride.getDouble("start"),z);
                if(!clear(p,to))return;
            }else Navigation.arriveTemple(p);
        }
        // A roof or island underside can intersect the beam. Never teleport inside a solid block.
        if(done || clear(p,to))p.connection.teleport(to.x,to.y,to.z,done?180:p.getYRot(),done?-8:p.getXRot());
        p.fallDistance=0;
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked=true;
        p.serverLevel().sendParticles(ParticleTypes.END_ROD,to.x,to.y+.3,to.z,done?32:3,.55,.2,.55,.04);
        if(done)Navigation.send(p);
    }
}
