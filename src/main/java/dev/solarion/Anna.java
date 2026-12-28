package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import static dev.solarion.MagicConfig.*;

final class Anna extends Entity {
    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(Anna.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WING =
            SynchedEntityData.defineId(Anna.class, EntityDataSerializers.INT);
    final Marking marking = new Marking();
    private Vec3 anchor;
    private Vec3 lastPosition;

    private static final EntityDataAccessor<Boolean> GUIDED =
            SynchedEntityData.defineId(Anna.class, EntityDataSerializers.BOOLEAN);

    enum Wing {
        NEUTRAL, NATURE, SPACE, ORDER, CHAOS;

        static Wing dominant(PlayerData data) {
            int[] scores = {AffinityScaling.points(data, PlayerData.Affinity.NATURE), AffinityScaling.points(data, PlayerData.Affinity.SPACE), AffinityScaling.points(data, PlayerData.Affinity.ORDER), AffinityScaling.points(data, PlayerData.Affinity.CHAOS)};
            Wing result = NEUTRAL;
            int best = 0;
            for (int i = 0; i < scores.length; i++) {
                if (scores[i] == best) result = NEUTRAL;
                if (scores[i] > best) {
                    best = scores[i];
                    result = values()[i + 1];
                }
            }
            return result;
        }
    }

    Anna(EntityType<? extends Anna> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
        noPhysics = true;
    }

    @Override protected void defineSynchedData() {
        entityData.define(OWNER, -1);
        entityData.define(GUIDED, false);
        entityData.define(WING, Wing.NEUTRAL.ordinal());
    }

    void refresh(PlayerData data) { entityData.set(WING, Wing.dominant(data).ordinal()); }
    Wing wing() { return Wing.values()[entityData.get(WING)]; }
    boolean belongsTo(Player player) { return entityData.get(OWNER) == player.getId(); }

    void placeNear(ServerPlayer player) {
        entityData.set(OWNER, player.getId());
        refresh(Solarion.get(player));
        entityData.set(GUIDED, MagicState.get(player).guided());
        lastPosition = player.position();
        anchor = chooseAnchor(player);
        setPos(anchor);
    }

    private Vec3 chooseAnchor(ServerPlayer player) {
        // Keep the player's work surface clear inside the personal room.
        if(player.level().dimension()==PocketSpace.KEY) {
            var rooms=PocketSpace.Rooms.of(player.serverLevel());
            var room=new PocketSpace.Room(rooms.center(player.getUUID()),rooms.side(player.getUUID()));
            return Vec3.atBottomCenterOf(room.anchor()).add(room.high(),2.55,room.high());
        }
        var forward = Vec3.directionFromRotation(0, player.getYRot());
        var origin = player.position().add(0, Math.min(player.getEyeHeight(), HEIGHT.get()), 0);
        boolean beside=entityData.get(GUIDED) || player.isHolding(Castle.INVITATION.get()) || player.level().dimension()==Castle.KEY;
        for (int i = 0; i < 8; i++) {
            var offset = forward.yRot((float) ((i + (beside ? 2 : 0)) * Math.PI / 4)).scale(DISTANCE.get());
            var candidate = origin.add(offset);
            if (level().noCollision(this, getBoundingBox().move(candidate.subtract(position())))
                    && clear(player, candidate)) return candidate;
        }
        return origin.add(forward.scale(player.getBbWidth()));
    }

    private boolean clear(Player player, Vec3 point) {
        return level().clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), point,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType()
                == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    void follow(ServerPlayer player) {
        // Keep a stable bearing while stationary, so turning toward Anna is possible.
        if (!lastPosition.equals(player.position()) || tickCount % CHECK_TICKS.get() == 0 && !clear(player, anchor)) {
            lastPosition = player.position();
            anchor = chooseAnchor(player);
        }
        double t = tickCount * HOVER_RATE.get();
        var orbit = new Vec3(Math.sin(t), Math.sin(t * 2) * .45, Math.cos(t)).scale(HOVER_RADIUS.get());
        var target = anchor.add(orbit);
        if (distanceTo(player) > RETURN_DISTANCE.get()) setPos(target);
        else setPos(position().lerp(target, Math.min(1, FOLLOW_SPEED.get())));
    }

    void warn(ServerPlayer player) {
        var book = Guide.book(Solarion.persisted(player));
        if (book.getBoolean("warned")) return;
        double radius = WARNING_RANGE.get();
        for (var mob : level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                e -> e instanceof Enemy && e.isAlive() && e.getMaxHealth() >= WARNING_HEALTH.get()
                        && e.distanceTo(player) <= radius && player.hasLineOfSight(e))) {
            Guide.say(player, "warning", mob.getName());
            book.putBoolean("warned", true);
            break;
        }
    }

    @Override public boolean broadcastToPlayer(ServerPlayer player) {
        return belongsTo(player) || VISIBLE_TO_OTHERS.get();
    }

    @Override public boolean isPickable() { return false; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    // Interaction uses a separate sight check. Anna never intercepts attacks or projectiles.
    boolean lookingAt(Player player) {
        if (entityData.get(GUIDED) || !belongsTo(player) || isRemoved() || distanceTo(player) > REACH.get()) return false;
        var eye = player.getEyePosition();
        var end = eye.add(player.getLookAngle().scale(REACH.get()));
        var intersection = getBoundingBox().clip(eye, end);
        return intersection.isPresent() && clear(player, intersection.get());
    }

    void talk(ServerPlayer player) {
        if (marking.active() || !lookingAt(player)) return;
        var state = MagicState.get(player);
        if (state.guided()) return;
        if (player.getInventory().getFreeSlot() < 0 || !player.addItem(new ItemStack(Magic.WAND.get()))) {
            player.displayClientMessage(Component.translatable("message.solarion.full"),true);
            return;
        }
        state.start().commit(player);
        entityData.set(GUIDED, true);
        anchor = chooseAnchor(player);
        Guide.say(player, "welcome",
                Component.keybind("key.solarion.next"), Component.keybind("key.use"));
        Guide.say(player, "intro", Component.keybind("key.solarion.research"), Component.keybind("key.solarion.guide"));
    }
}
