package dev.solarion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

/** Reusable stack-local gauge. Keeps the original SolarionCharge tag for old mantles. */
class FormItem extends Item {
    private static final String KEY="SolarionCharge";
    private final String definitionId;
    FormItem(String definitionId) {super(new Properties().stacksTo(1));this.definitionId=definitionId;}
    FormDefinitions.Definition definition() {return FormDefinitions.get(definitionId);}
    static int charge(ItemStack stack,FormDefinitions.Gauge gauge) {
        return stack.hasTag()?Math.max(0,Math.min(gauge.capacity(),stack.getTag().getInt(KEY))):0;
    }
    static void setCharge(ItemStack stack,int count,FormDefinitions.Gauge gauge) {
        stack.getOrCreateTag().putInt(KEY,Math.max(0,Math.min(gauge.capacity(),count)));
    }
    static int charge(ItemStack stack) {
        return stack.getItem() instanceof FormItem item?charge(stack,item.definition().gauge().get()):0;
    }
    @Override public void inventoryTick(ItemStack stack,Level level,Entity owner,int slot,boolean selected) {
        if(!(owner instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator() || Form.active(player)) return;
        var gauge=definition().gauge().get();
        if(gauge.heldOnly()&&!selected || player.tickCount%gauge.interval()!=0) return;
        FormBehaviors.gauge(gauge.chargeAction()).apply(player,stack,gauge);
    }
    @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack,ItemStack newStack,boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }
    @Override public boolean isBarVisible(ItemStack stack) {return true;}
    @Override public int getBarWidth(ItemStack stack) {var gauge=definition().gauge().get();return Math.round(13f*charge(stack,gauge)/gauge.capacity());}
    @Override public int getBarColor(ItemStack stack) {
        var def=definition();
        return charge(stack)>=def.gauge().get().cost()?def.theme().selected():def.theme().accent();
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        if(AbilityCatalog.entry(this)!=null)return;
        var gauge=definition().gauge().get();
        lines.add(Component.translatable("form.solarion.charge",charge(stack,gauge),gauge.capacity(),gauge.cost()));
        if(gauge.charge()>0) lines.add(Component.translatable(gauge.heldOnly()?"form.solarion.held":"form.solarion.carried"));
        if(!gauge.consumable().isEmpty()) lines.add(Component.translatable("form.solarion.refill_hint",
                CraftPanelText.name(gauge.consumable())));
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(level.isClientSide) return InteractionResultHolder.success(stack);
        if(!(player instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || Form.active(p)) return InteractionResultHolder.fail(stack);
        var def=definition();var gauge=def.gauge().get();
        if(charge(stack,gauge)<gauge.capacity() && Form.refill(p,stack,def)) return InteractionResultHolder.consume(stack);
        if(Form.start(p,stack,def)) return InteractionResultHolder.consume(stack);
        p.displayClientMessage(Component.translatable("form.solarion.charge",charge(stack,gauge),gauge.capacity(),gauge.cost()),true);
        return InteractionResultHolder.fail(stack);
    }
    static Component consumableName(String id){return CraftPanelText.name(id);}

    private static final class CraftPanelText {
        static Component name(String id) {
            var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation.tryParse(id));
            return item==null?Component.literal(id):item.getDescription();
        }
    }
}
