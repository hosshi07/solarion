package dev.solarion;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Transient (noSave) swaying deep-sea violet light orb projectile launched along
 * 「ザ・アビス」's dorsal spine ridge during the Spine Orb Barrage attack.
 */
final class DeepSeaAbyssOrbEntity extends Entity {
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(DeepSeaAbyssOrbEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOVER_TICKS =
            SynchedEntityData.defineId(DeepSeaAbyssOrbEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> PHASE =
            SynchedEntityData.defineId(DeepSeaAbyssOrbEntity.class, EntityDataSerializers.FLOAT);

    private UUID ownerId;
    private UUID targetId;
    private float damage;
    private float knockback;
    private float speed;
    private float burstRadius;
    private int lifetime;
    private Vec3 driftVel = Vec3.ZERO;

    DeepSeaAbyssOrbEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void launch(ServerLevel sl, LivingEntity owner, LivingEntity target,
                       Vec3 spawnPos, Vec3 initialDrift, float phase,
                       DeepSeaWhaleRules.Barrage cfg) {
        DeepSeaAbyssOrbEntity orb = DeepSeaEntities.DEEP_SEA_ABYSS_ORB.get().create(sl);
        if (orb == null) return;
        orb.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        orb.ownerId = owner.getUUID();
        orb.targetId = target != null ? target.getUUID() : null;
        orb.damage = (float) cfg.damage();
        orb.knockback = (float) cfg.knockback();
        orb.speed = (float) cfg.orbSpeed();
        orb.burstRadius = (float) cfg.burstRadius();
        orb.lifetime = Math.max(cfg.hoverTicks() + 10, cfg.orbLifetimeTicks());
        orb.driftVel = initialDrift;
        orb.entityData.set(AGE, 0);
        orb.entityData.set(HOVER_TICKS, cfg.hoverTicks());
        orb.entityData.set(PHASE, phase);
        sl.addFreshEntity(orb);
    }

    int ageTicks() { return entityData.get(AGE); }
    int hoverTicks() { return entityData.get(HOVER_TICKS); }
    float phase() { return entityData.get(PHASE); }

    @Override protected void defineSynchedData() {
        entityData.define(AGE, 0);
        entityData.define(HOVER_TICKS, 16);
        entityData.define(PHASE, 0.0f);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.0, 4.0, 4.0);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;

        int age = ageTicks();
        int hover = hoverTicks();

        if (age < hover) {
            // Gently rise and sway outward before locking on and surging
            double sway = Math.sin((age + phase() * 10.0) * 0.35) * 0.03;
            setDeltaMovement(driftVel.scale(0.88).add(sway, 0.015, -sway));
            driftVel = driftVel.scale(0.90);
            setPos(position().add(getDeltaMovement()));
        } else if (age == hover) {
            LivingEntity tgt = targetId != null && sl.getEntity(targetId) instanceof LivingEntity le && le.isAlive() ? le : null;
            Vec3 aim = tgt != null
                    ? tgt.getEyePosition().subtract(position()).normalize()
                    : (getDeltaMovement().lengthSqr() > 1e-4 ? getDeltaMovement().normalize() : new Vec3(0, 0, -1));
            setDeltaMovement(aim.scale(speed));
            sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5f, 0.78f + phase() * 0.12f);
        } else {
            Vec3 next = position().add(getDeltaMovement());
            BlockPos bp = BlockPos.containing(next);
            if (!sl.hasChunkAt(bp) || !sl.getBlockState(bp).getCollisionShape(sl, bp).isEmpty()) {
                detonate(sl);
                return;
            }
            setPos(next.x, next.y, next.z);
            var owner=ownerId==null?null:sl.getEntity(ownerId);
            for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.95), e -> DebugItems.combatTarget(owner,e))) {
                detonate(sl);
                return;
            }
        }

        if (age + 1 >= lifetime) {
            detonate(sl);
            return;
        }
        entityData.set(AGE, age + 1);
    }

    private void detonate(ServerLevel sl) {
        LivingEntity owner = ownerId != null && sl.getEntity(ownerId) instanceof LivingEntity le ? le : null;
        DeepSeaWhaleVfxEntity.spawn(sl, DeepSeaWhaleVfxEntity.TYPE_ORB_BURST, position(), owner,
                0, 8, 12, burstRadius, 0f, 0f, new Vec3(0, 1, 0), 0f, 0f, 0f, 0f, 0f);
        sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.4f, 0.68f);
        AABB box = getBoundingBox().inflate(burstRadius);
        for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, box, e -> DebugItems.combatTarget(owner,e))) {
            if (p.position().distanceTo(position()) <= burstRadius) {
                p.hurt(owner != null ? damageSources().indirectMagic(this, owner) : damageSources().magic(), damage);
                Vec3 out = p.position().subtract(position());
                if (out.lengthSqr() > 1e-4) out = out.normalize().scale(knockback);
                p.setDeltaMovement(p.getDeltaMovement().add(out.x, 0.28, out.z));
                p.hurtMarked = true;
            }
        }
        discard();
    }
}
