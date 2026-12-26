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
public final class PurpleBoxEntity extends Entity {
    private static final Map<UUID, PurpleBoxEntity> ACTIVE = new HashMap<>();
    private static final DustParticleOptions VIOLET_DUST =
            new DustParticleOptions(new Vector3f(0.76f, 0.44f, 1.0f), 0.80f);

    private UUID owner;
    private long expires;

    PurpleBoxEntity(EntityType<? extends PurpleBoxEntity> type, Level level) {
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
        p.openMenu(new SimpleMenuProvider((id, inventory, player) -> new PurpleBoxMenu(id, inventory, this),
                PurpleBox.ITEM.get().getDescription()));
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!valid(p) || (Form.active(p) && p.isShiftKeyDown())) return InteractionResult.FAIL;
        if (p.isShiftKeyDown()) {
            PurpleBoxMenu.deposit(p, p.getMainHandItem().is(PurpleBox.ITEM.get())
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
        if (tickCount % 4 == 0) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double rad = 0.44 + random.nextDouble() * 0.28;
            double px = getX() + Math.cos(ang) * rad;
            double py = getY() + 0.36 + random.nextDouble() * 0.58;
            double pz = getZ() + Math.sin(ang) * rad;
            level().addParticle(VIOLET_DUST, px, py, pz, 0.0, 0.017, 0.0);
        }
        if (tickCount % 8 == 0) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double rad = 0.38 + random.nextDouble() * 0.30;
            level().addParticle(ParticleTypes.END_ROD,
                    getX() + Math.cos(ang) * rad,
                    getY() + 0.44 + random.nextDouble() * 0.48,
                    getZ() + Math.sin(ang) * rad,
                    0.0, 0.020, 0.0);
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
