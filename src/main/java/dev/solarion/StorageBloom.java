package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class StorageBloom extends Entity {
    private static final Map<UUID,StorageBloom> ACTIVE=new HashMap<>();
    private UUID owner;
    private long expires;

    StorageBloom(EntityType<? extends StorageBloom> type,Level level) {
        super(type,level);
        setInvulnerable(true);
        noPhysics=true;
    }

    boolean inRange(Player p) {
        return p.level()==level() && distanceToSqr(p)<=PetalRules.DATA.openRange()*PetalRules.DATA.openRange();
    }

    boolean valid(Player p) {
        return isAlive() && p.isAlive() && !p.isSpectator() && p.getUUID().equals(owner)
                && inRange(p) && level().getGameTime()<expires && ACTIVE.get(owner)==this;
    }

    boolean place(ServerPlayer p) {
        owner=p.getUUID();
        expires=level().getGameTime()+PetalRules.DATA.bloomTicks();
        if (!level().addFreshEntity(this)) return false;
        var old=ACTIVE.put(owner,this);
        if (old!=null) old.discard();
        open(p);
        return true;
    }

    private void open(ServerPlayer p) {
        p.openMenu(new SimpleMenuProvider((id,inventory,player)->new FlowerMenu(id,inventory,this),
                Meadow.BOX.get().getDescription()));
    }

    @Override public InteractionResult interact(Player player,InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!valid(p) || (Form.active(p) && p.isShiftKeyDown())) return InteractionResult.FAIL;
        if (p.isShiftKeyDown()) FlowerMenu.deposit(p,p.getMainHandItem().is(Meadow.BOX.get())
                ?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
        else open(p);
        return InteractionResult.CONSUME;
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && (level().getGameTime()>=expires || ACTIVE.get(owner)!=this)) discard();
    }

    @Override public void onRemovedFromWorld() {
        if (owner!=null) ACTIVE.remove(owner,this);
        super.onRemovedFromWorld();
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            var bloom=ACTIVE.remove(p.getUUID());
            if (bloom!=null) bloom.discard();
        }
    }

    @Override public boolean isPickable() { return isAlive(); }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
