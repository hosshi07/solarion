package dev.solarion;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID)
final class SummonOrders extends Item {
    static final String ID="summon_baton";
    private static final String KEY="solarion_summon_order";

    enum Order {
        FOLLOW("follow"), WAIT("wait"), PASSIVE("passive");
        final String id;
        Order(String id){this.id=id;}
        Order next(){return switch(this){case FOLLOW -> WAIT; case WAIT -> PASSIVE; case PASSIVE -> FOLLOW;};}
        static Order read(String id){
            return switch(id){case "wait" -> WAIT; case "passive" -> PASSIVE; default -> FOLLOW;};
        }
    }

    SummonOrders(){super(new Properties().stacksTo(1));}

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("tooltip.solarion.summon_baton").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.solarion.summon_baton.check").withStyle(ChatFormatting.GRAY));
    }

    static boolean handles(Player player,Entity target){
        return (target instanceof FormSummon || CastleMobEntities.isRetainerAlly(target))
                && player.isHolding(stack->stack.getItem() instanceof SummonOrders);
    }

    static Order order(TamableAnimal mob){return Order.read(mob.getPersistentData().getString(KEY));}
    static boolean waiting(TamableAnimal mob){return order(mob)==Order.WAIT;}
    static boolean fights(TamableAnimal mob){return order(mob)==Order.FOLLOW;}

    // The click is handled before transformation controls, including a baton in the off hand.
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void interact(PlayerInteractEvent.EntityInteract e){
        var player=e.getEntity();
        if(!(e.getTarget() instanceof TamableAnimal mob) || !handles(player,mob))return;
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        e.setCanceled(true);
        if(!(player instanceof ServerPlayer owner) || !owner.isAlive() || owner.isSpectator() || !mob.isAlive())return;
        if(!mob.isOwnedBy(owner) || mob instanceof CastleMobEntities.SataratAlly s && s.isIllusion()){
            owner.displayClientMessage(Component.translatable("message.solarion.summon_baton.denied"),true);
            return;
        }
        var mode=order(mob);
        if(!owner.isShiftKeyDown()){
            if(mob instanceof CastleStage3.ElisabethAlly queen && queen.entering()){
                owner.displayClientMessage(Component.translatable("message.solarion.summon_baton.busy"),true);
                return;
            }
            mode=mode.next();
            apply(mob,mode);
        }
        var label=Component.translatable("order.solarion."+mode.id).withStyle(ChatFormatting.AQUA);
        owner.displayClientMessage(Component.translatable("message.solarion.summon_baton",mob.getDisplayName(),label),true);
    }

    static void apply(TamableAnimal mob,Order mode){
        if(mode==Order.FOLLOW)mob.getPersistentData().remove(KEY);
        else mob.getPersistentData().putString(KEY,mode.id);
        mob.setTarget(null);
        mob.setLastHurtByMob(null);
        mob.getNavigation().stop();
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setOrderedToSit(mode==Order.WAIT);
        mob.setInSittingPose(mode==Order.WAIT);
        mob.setNoAi(mode==Order.WAIT);
        if(mode!=Order.FOLLOW){
            if(mob instanceof CastleMobEntities.SataratAlly sat)sat.cancelOrderAttack();
            if(mob instanceof CastleMobEntities.RetainerAlly ally)ally.cancelOrderAttack();
        }
    }
}
