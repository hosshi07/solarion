package dev.solarion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class WhiteBoxEntity extends Entity {
    private static final Map<UUID, WhiteBoxEntity> ACTIVE = new HashMap<>();
    private static final DustParticleOptions PEARL_DUST =
            new DustParticleOptions(new Vector3f(0.92f, 0.96f, 1.0f), 0.75f);

    private UUID owner;
    private long expires;

    WhiteBoxEntity(EntityType<? extends WhiteBoxEntity> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        noPhysics = true;
    }

    boolean inRange(Player p) {
        double r = WhiteBox.DATA.openRange();
        return p.level() == level() && distanceToSqr(p) <= r * r;
    }

    boolean valid(Player p) {
        return isAlive() && p.isAlive() && !p.isSpectator() && p.getUUID().equals(owner)
                && inRange(p) && level().getGameTime() < expires && ACTIVE.get(owner) == this;
    }

    boolean place(ServerPlayer p) {
        owner = p.getUUID();
        expires = level().getGameTime() + WhiteBox.DATA.durationTicks();
        if (!level().addFreshEntity(this)) return false;
        var old = ACTIVE.put(owner, this);
        if (old != null) old.discard();
        open(p);
        return true;
    }

    private void open(ServerPlayer p) {
        p.openMenu(new SimpleMenuProvider((id, inventory, player) -> new WhiteBoxMenu(id, inventory, this),
                WhiteBox.ITEM.get().getDescription()));
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!valid(p) || (Form.active(p) && p.isShiftKeyDown())) return InteractionResult.FAIL;
        if (p.isShiftKeyDown()) {
            WhiteBoxMenu.deposit(p, p.getMainHandItem().is(WhiteBox.ITEM.get())
                    ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        } else {
            open(p);
        }
        return InteractionResult.CONSUME;
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (level().getGameTime() >= expires || ACTIVE.get(owner) != this) discard();
            return;
        }
        if (tickCount % 5 == 0) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double rad = 0.42 + random.nextDouble() * 0.25;
            double px = getX() + Math.cos(ang) * rad;
            double py = getY() + 0.35 + random.nextDouble() * 0.55;
            double pz = getZ() + Math.sin(ang) * rad;
            level().addParticle(PEARL_DUST, px, py, pz, 0.0, 0.015, 0.0);
        }
        if (tickCount % 9 == 0) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double rad = 0.36 + random.nextDouble() * 0.28;
            level().addParticle(ParticleTypes.END_ROD,
                    getX() + Math.cos(ang) * rad,
                    getY() + 0.42 + random.nextDouble() * 0.45,
                    getZ() + Math.sin(ang) * rad,
                    0.0, 0.018, 0.0);
        }
    }

    @Override public void onRemovedFromWorld() {
        if (owner != null) ACTIVE.remove(owner, this);
        super.onRemovedFromWorld();
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            var entity = ACTIVE.remove(p.getUUID());
            if (entity != null) entity.discard();
        }
    }

    @Override public boolean isPickable() { return isAlive(); }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
