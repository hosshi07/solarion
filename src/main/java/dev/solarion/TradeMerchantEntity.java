package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Invulnerable anchored NPC merchant representing one of the 4 Trade Town stalls.
 * Right-clicking delegates strictly to Codex's TradeTown.open(serverPlayer, role).
 */
final class TradeMerchantEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> ROLE =
            SynchedEntityData.defineId(TradeMerchantEntity.class, EntityDataSerializers.STRING);

    private BlockPos home;

    TradeMerchantEntity(EntityType<? extends TradeMerchantEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCustomNameVisible(true);
    }

    static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ROLE, "consumables");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 7.0f));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    void setup(String role, BlockPos homePos) {
        entityData.set(ROLE, role);
        this.home = homePos.immutable();
        setCustomName(Component.translatable("entity.solarion.trade_merchant." + role));
    }

    String getRole() {
        return entityData.get(ROLE);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("entity.solarion.trade_merchant." + getRole());
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && home != null && tickCount % 20 == 0) {
            if (distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 2.25) {
                teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                setDeltaMovement(0, 0, 0);
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer serverPlayer) {
            boolean opened = TradeTown.open(serverPlayer, getRole());
            if (opened) {
                playSound(SoundEvents.VILLAGER_TRADE, 0.85f, 1.05f);
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity other) {}

    @Override
    public boolean removeWhenFarAway(double distanceSq) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("TradeRole", getRole());
        if (home != null) tag.putLong("TradeHome", home.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TradeRole")) {
            String r = tag.getString("TradeRole");
            entityData.set(ROLE, r);
            setCustomName(Component.translatable("entity.solarion.trade_merchant." + r));
        }
        if (tag.contains("TradeHome")) {
            home = BlockPos.of(tag.getLong("TradeHome"));
        }
    }
}
