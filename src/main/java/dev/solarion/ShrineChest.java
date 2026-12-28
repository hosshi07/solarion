package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.solarion.ShrineRules.DATA;

/** The marker is empty. Only the server menu can issue a reward, even with simultaneous viewers. */
@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class ShrineChest extends ChestMenu {
    static final String RECEIVED="solarion_shrine_reward";
    private final AbandonedShrine shrine;
    private final int round;
    private final BlockPos pos;
    private final ServerPlayer owner;
    private final ItemStack prize;

    private ShrineChest(int id,ServerPlayer p,BlockPos pos,AbandonedShrine shrine,ItemStack prize){
        super(MenuType.GENERIC_9x1,id,p.getInventory(),new SimpleContainer(9),1);
        this.owner=p;
        this.shrine=shrine;
        this.round=shrine.cycle.round();
        this.pos=pos;
        this.prize=prize;
        getSlot(4).set(prize.copy());
    }
    private static boolean marker(ServerLevel w,BlockPos pos){
        return w.dimension()==Level.OVERWORLD && AbandonedShrine.location(w).map(s->s.chest().equals(pos)).orElse(false);
    }
    @SubscribeEvent public static void protect(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel w && marker(w,e.getPos()))e.setCanceled(true);
    }
    @SubscribeEvent public static void protect(ExplosionEvent.Detonate e){
        if(e.getLevel() instanceof ServerLevel w && w.dimension()==Level.OVERWORLD)
            AbandonedShrine.location(w).ifPresent(site->e.getAffectedBlocks().removeIf(site.chest()::equals));
    }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p) || !marker(p.serverLevel(),e.getPos()))return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.CONSUME);
        if(e.getHand()!=InteractionHand.MAIN_HAND || !p.isAlive() || p.isSpectator()
                || !e.getPos().closerToCenterThan(p.position(),DATA.reach()))return;
        var shrine=AbandonedShrine.get(p.serverLevel());
        var cycle=shrine.cycle;
        if(cycle.enter() && !cycle.available()){
            // New rounds are settled at victory. This view is decorative and cannot store items.
            p.openMenu(new SimpleMenuProvider((id,inv,user)->new ShrineChest(id,p,e.getPos(),shrine,ItemStack.EMPTY),
                    Component.translatable("shrine.solarion.chest")));
            return;
        }
        // Legacy saves can still contain a won but unclaimed chest.
        if(!cycle.available()){
            p.displayClientMessage(Component.translatable(cycle.enter()?"shrine.solarion.empty":
                    cycle.sealed()?"shrine.solarion.sealed":"shrine.solarion.fighting"),true);
            return;
        }
        boolean first=!Solarion.persisted(p).getBoolean(RECEIVED);
        var prize=ShrineContent.get().reward(first);
        if(prize.isEmpty()){
            p.displayClientMessage(Component.translatable("shrine.solarion.unbound"),true);
            return;
        }
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new ShrineChest(id,p,e.getPos(),shrine,prize),
                Component.translatable("shrine.solarion.chest")));
    }
    @Override public boolean stillValid(Player p){
        return p==owner && p.isAlive() && !p.isSpectator() && p.level().dimension()==Level.OVERWORLD
                && pos.closerToCenterThan(p.position(),DATA.reach()) && shrine.cycle.enter() && round==shrine.cycle.round();
    }
    @Override public ItemStack quickMoveStack(Player p,int index){return ItemStack.EMPTY;}
    @Override public void clicked(int slot,int button,ClickType type,Player p){
        if(prize.isEmpty() || slot!=4 || type!=ClickType.PICKUP && type!=ClickType.QUICK_MOVE || !stillValid(p))return;
        if(p.getInventory().getFreeSlot()<0){
            p.displayClientMessage(Component.translatable("shrine.solarion.full"),true);
            return;
        }
        if(!shrine.cycle.claim(round,p.level().getGameTime()))return;
        shrine.setDirty();
        Solarion.persisted(owner).putBoolean(RECEIVED,true);
        getSlot(4).set(ItemStack.EMPTY);
        owner.getInventory().add(prize.copy());
        owner.closeContainer();
    }
}
