package dev.solarion;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import dev.solarion.SubModules.Kind;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.fluids.FluidType;
import static dev.solarion.SubmarineRules.*;

final class Submarine extends Entity {
    private static final EntityDataAccessor<CompoundTag> PARTS=SynchedEntityData.defineId(Submarine.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Boolean> LIT=SynchedEntityData.defineId(Submarine.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> END=SynchedEntityData.defineId(Submarine.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> READY=SynchedEntityData.defineId(Submarine.class,EntityDataSerializers.LONG);
    private static final String MODULES="SubModules", REUSE="BoostReady";
    private UUID owner, pilot;
    private boolean pendingDash;
    private int controls, timeout, steps;
    private double targetX,targetY,targetZ;
    private float targetYaw;

    Submarine(EntityType<? extends Submarine> type,Level level) {
        super(type,level);
        setNoGravity(true);
    }

    static final class Kit extends Item {
        Kit() { super(new Properties().stacksTo(1)); }
        @Override public void appendHoverText(ItemStack stack,@Nullable Level world,List<Component> lines,TooltipFlag flag) {
            lines.add(Component.translatable("submarine.solarion.tip"));
            lines.add(Component.translatable("submarine.solarion.recovery"));
            lines.add(Component.translatable("submarine.solarion.mount"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
            var stack=p.getItemInHand(hand);
            var hit=getPlayerPOVHitResult(level,p,ClipContext.Fluid.ANY);
            Vec3 at;
            if (p.isUnderWater()) at=p.getEyePosition().add(p.getLookAngle().scale(3)).subtract(0,1,0);
            else if (hit.getType()==HitResult.Type.BLOCK && water(level,hit.getBlockPos()))
                at=Vec3.atBottomCenterOf(hit.getBlockPos()).subtract(0,1,0);
            else return InteractionResultHolder.pass(stack);
            if (!water(level,BlockPos.containing(at)) || !p.mayUseItemAt(BlockPos.containing(at),hit.getDirection(),stack))
                return InteractionResultHolder.fail(stack);
            if (!level.isClientSide) {
                var ship=new Submarine(Magic.SHIP.get(),level);
                ship.moveTo(at.x,at.y,at.z,p.getYRot(),0);
                ship.owner=p.getUUID();
                if (stack.hasTag()) ship.entityData.set(READY,stack.getTag().getLong(REUSE));
                if (!ship.clear(ship.getBoundingBox()) || !level.addFreshEntity(ship)) {
                    p.displayClientMessage(Component.translatable("submarine.solarion.blocked"),true);
                    return InteractionResultHolder.fail(stack);
                }
                if (!p.getAbilities().instabuild) stack.shrink(1);
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }

    private static boolean water(Level world,BlockPos pos) { return world.getFluidState(pos).is(FluidTags.WATER); }
    private boolean clear(AABB box) {
        return level().hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))
                && level().getWorldBorder().isWithinBounds(box) && level().noCollision(this,box)
                && level().getEntitiesOfClass(Submarine.class,box,s->s!=this).isEmpty();
    }
    @Override protected void defineSynchedData() {
        entityData.define(PARTS,new CompoundTag());
        entityData.define(LIT,false);
        entityData.define(END,0L);
        entityData.define(READY,0L);
    }
    SubModules.Spec module(Kind kind) {
        var parts=entityData.get(PARTS);
        if (!parts.contains(kind.name())) return null;
        var s=SubModules.DATA.find(parts.getCompound(kind.name()).getString("id"));
        return s!=null && s.kind()==kind?s:null;
    }
    boolean lit() { return entityData.get(LIT); }
    boolean boosting() { return level().getGameTime()<entityData.get(END); }
    long cooldown() { return Math.max(0,entityData.get(READY)-level().getGameTime()); }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) owner=tag.getUUID("Owner");
        entityData.set(PARTS,tag.getCompound(MODULES).copy());
        entityData.set(LIT,tag.getBoolean("Lit") && module(Kind.LIGHT)!=null);
        entityData.set(READY,tag.getLong(REUSE));
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner!=null) tag.putUUID("Owner",owner);
        tag.put(MODULES,entityData.get(PARTS).copy());
        tag.putBoolean("Lit",lit());
        tag.putLong(REUSE,entityData.get(READY));
    }
    @Override public boolean isPickable() { return isAlive(); }
    @Override public boolean canBeRiddenUnderFluidType(FluidType type,Entity rider) { return true; }
    @Override protected boolean canAddPassenger(Entity rider) {
        return rider instanceof Player && getPassengers().size()<2;
    }
    @Override public InteractionResult interact(Player player,InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (player.isSpectator() || !isAlive() || !(player instanceof ServerPlayer p)) return InteractionResult.FAIL;
        var held=p.getItemInHand(hand);
        if (p.isShiftKeyDown() || held.getItem() instanceof SubModules.Part) {
            if (!p.getUUID().equals(owner) || isVehicle() || p.isPassenger()) {
                p.displayClientMessage(Component.translatable("submarine.solarion.owner_only"),true);
                return InteractionResult.FAIL;
            }
            var parts=entityData.get(PARTS).copy();
            if (p.isShiftKeyDown()) {
                // Unfit in reverse order. Never discard a hull with an installed stack.
                if (parts.contains("last")) {
                    String slot=parts.getString("last");
                    var removed=ItemStack.of(parts.getCompound(slot));
                    if (removed.isEmpty()) return InteractionResult.FAIL;
                    parts.remove(slot);
                    parts.remove("last");
                    for (var kind:Kind.values()) if (parts.contains(kind.name())) parts.putString("last",kind.name());
                    entityData.set(PARTS,parts);
                    if (slot.equals(Kind.LIGHT.name())) entityData.set(LIT,false);
                    p.displayClientMessage(Component.translatable("submarine.solarion.removed",removed.getHoverName()),true);
                    p.getInventory().placeItemBackInInventory(removed);
                } else {
                    var kit=new ItemStack(Magic.SUBMARINE.get());
                    if (cooldown()>0) kit.getOrCreateTag().putLong(REUSE,entityData.get(READY));
                    discard();
                    if (!p.getAbilities().instabuild) p.getInventory().placeItemBackInInventory(kit);
                }
            } else if (held.getItem() instanceof SubModules.Part part) {
                String slot=part.spec.kind().name();
                if (parts.contains(slot)) {
                    p.displayClientMessage(Component.translatable("submarine.solarion.occupied"),true);
                    return InteractionResult.FAIL;
                }
                parts.putString("last",slot);
                parts.put(slot,held.copyWithCount(1).save(new CompoundTag()));
                entityData.set(PARTS,parts);
                p.displayClientMessage(Component.translatable("submarine.solarion.installed",held.getHoverName()),true);
                if (!p.getAbilities().instabuild) held.shrink(1);
            }
        } else if (p.isPassenger() || !p.startRiding(this)) return InteractionResult.FAIL;
        return InteractionResult.CONSUME;
    }

    private boolean aboard(Player p) { return isAlive() && p.isAlive() && !p.isSpectator() && p.getVehicle()==this; }
    private boolean access(Player p) {
        return aboard(p) && getPassengers().stream().anyMatch(e->e.isAlive() && e.getUUID().equals(owner));
    }
    private boolean pay(ServerPlayer p,int cost) {
        if (cost==0) return true;
        var mana=MagicState.get(p);
        if (mana.mana()<cost) {
            p.displayClientMessage(Component.translatable("submarine.solarion.no_power",cost),true);
            return false;
        }
        mana.spendForm(cost).commit(p);
        return true;
    }

    private void activate(ServerPlayer p,int keys) {
        if ((keys&SubModules.TOGGLE)!=0) {
            var lamp=module(Kind.LIGHT);
            if (lamp!=null && (lit() || pay(p,lamp.mana()))) entityData.set(LIT,!lit());
        }
        if ((keys&SubModules.DASH)!=0 && cooldown()==0) pendingDash=true;
    }

    private void beginDash(ServerPlayer p) {
        pendingDash=false;
        var drive=module(Kind.BOOST);
        if (drive==null || cooldown()>0 || !isInWater() || !pay(p,drive.mana())) return;
        long end=level().getGameTime()+drive.duration();
        entityData.set(END,end);
        entityData.set(READY,end+drive.cooldown());
    }

    void input(ServerPlayer p,int keys) {
        if (!aboard(p)) return;
        boolean free=p.containerMenu==p.inventoryMenu;
        if (getFirstPassenger()==p) {
            if (!p.getUUID().equals(pilot)) {
                pendingDash=false;
                entityData.set(END,0L);
            }
            pilot=p.getUUID();
            if (free && (keys&(CARGO|CRAFT))==0) activate(p,keys);
            controls=free && (keys&(CARGO|CRAFT))==0?keys:0;
            timeout=DATA.inputTimeout();
        }
        if (!free) return;
        if ((keys&CARGO)!=0) {
            if (!access(p)) {
                p.displayClientMessage(Component.translatable("submarine.solarion.locked"),true);
                return;
            }
            var box=SubmarineCargo.get(p,owner);
            int rows=box.getContainerSize()/9;
            var type=switch(rows) {
                case 1 -> MenuType.GENERIC_9x1;
                case 2 -> MenuType.GENERIC_9x2;
                case 3 -> MenuType.GENERIC_9x3;
                case 4 -> MenuType.GENERIC_9x4;
                case 5 -> MenuType.GENERIC_9x5;
                default -> MenuType.GENERIC_9x6;
            };
            p.openMenu(new SimpleMenuProvider((id,inv,user)->new ChestMenu(type,id,inv,box,rows) {
                @Override public boolean stillValid(Player user) { return access(user); }
            },Component.translatable("submarine.solarion.hold")));
        } else if ((keys&CRAFT)!=0) {
            p.openMenu(new SimpleMenuProvider((id,inv,user)->new CraftingMenu(id,inv,ContainerLevelAccess.create(level(),blockPosition())) {
                @Override public boolean stillValid(Player user) { return aboard(user); }
            },Component.translatable("container.crafting")));
        }
    }

    // No controlling passenger is exposed to vanilla vehicle movement packets.
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (steps>0) {
                float delta=Mth.wrapDegrees(targetYaw-getYRot())/steps;
                setPos(getX()+(targetX-getX())/steps,getY()+(targetY-getY())/steps,getZ()+(targetZ-getZ())/steps);
                setYRot(getYRot()+delta);
                for (var rider:getPassengers()) if (rider instanceof Player p && p.isLocalPlayer()) {
                    p.setYRot(p.getYRot()+delta);
                    p.yRotO+=delta;
                }
                steps--;
            }
            return;
        }
        for (var rider:getPassengers()) rider.setAirSupply(Math.min(rider.getMaxAirSupply(),rider.getAirSupply()+DATA.airPerTick()));
        if (timeout<=0 || !(getFirstPassenger() instanceof ServerPlayer driver) || !driver.getUUID().equals(pilot)
                || !aboard(driver) || driver.containerMenu!=driver.inventoryMenu) {
            pendingDash=false;
            controls=timeout=0;
            entityData.set(END,0L);
            return;
        }
        if (pendingDash) beginDash(driver);
        timeout--;
        setYRot(Mth.wrapDegrees(getYRot()+DATA.turn(controls)));
        var drive=boosting()?module(Kind.BOOST):null;
        int directions=drive==null?controls:(controls&~BACK)|FORWARD;
        var v=DATA.movement(directions,getYRot());
        if (drive!=null) v=v.multiply(drive.multiplier(),1,drive.multiplier());
        if (v.lengthSqr()==0) return;
        // Resolve depth and horizontal travel separately so the pilot can steer away from a wall.
        travel(new Vec3(0,v.y,0));
        int steps=Math.max(1,Mth.ceil(v.horizontalDistance()));
        var segment=new Vec3(v.x/steps,0,v.z/steps);
        for (int i=0;i<steps;i++) travel(segment);
    }
    private void travel(Vec3 v) {
        if (v.lengthSqr()==0 || !clear(getBoundingBox().move(v))) return;
        var base=position().add(v);
        if (water(level(),BlockPos.containing(base)) && water(level(),BlockPos.containing(base.add(0,1,0))))
            move(MoverType.SELF,v);
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int ticks,boolean teleport) {
        targetX=x; targetY=y; targetZ=z; targetYaw=yaw; steps=Math.max(1,ticks);
    }

    @Override protected void positionRider(Entity rider,MoveFunction move) {
        if (!hasPassenger(rider)) return;
        double offset=getFirstPassenger()==rider?DATA.seatOffset():-DATA.seatOffset();
        double a=Math.toRadians(getYRot());
        move.accept(rider,getX()-Math.sin(a)*offset,getY()+.28,getZ()+Math.cos(a)*offset);
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
        var size=rider.getDimensions(Pose.STANDING);
        for (int h=0;h<=DATA.exitHeight();h++) for (int sign:new int[]{1,-1}) {
            if (h==0 && sign<0) continue;
            for (int r=2;r<=DATA.exitRadius();r++) for (int i=0;i<8;i++) {
                double angle=Math.toRadians(getYRot()+i*45);
                var at=position().add(Math.cos(angle)*r,sign*h,Math.sin(angle)*r);
                var box=size.makeBoundingBox(at);
                if (!water(level(),BlockPos.containing(at)) || !clear(box)
                        || !level().getEntities(rider,box,e->e instanceof LivingEntity).isEmpty()) continue;
                if (level().clip(new ClipContext(rider.position(),at,ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,rider)).getType()==HitResult.Type.MISS) return at;
            }
        }
        // Hull is non-solid. Both standing seats are inside the checked clearance volume.
        return rider.position();
    }
}
