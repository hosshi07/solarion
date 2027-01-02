package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

import static dev.solarion.SpellBook.*;

/** Shared per-player selection and casting for wands and melee weapons. */
interface SpellUser {
    String profile();
    default SpellBook book(){return BOOKS.get(profile());}
    boolean executeSkill(ServerPlayer player,Spell spell);

    default CompoundTag settings(CompoundTag state){return state.getCompound(profile());}
    private CompoundTag settings(ServerPlayer p){
        var root=SpellWand.state(p);
        if(!root.contains(profile())) root.put(profile(),new CompoundTag());
        return settings(root);
    }
    default void cycle(ServerPlayer p,boolean previous) {
        var tag=settings(p);
        int index=Math.floorMod(tag.getInt("selected")+(previous?-1:1),book().skills().size());
        tag.putInt("selected",index);
        var s=book().slot(index);
        long now=p.level().getGameTime();
        long left=tag.getLong(s.id())-now;
        if(tag.getBoolean("swift_"+s.id()) && left>0) {
            tag.putLong(s.id(),now+Math.round(left*(1-Growth.Node.SWIFT.fraction(Solarion.get(p)))));
            tag.remove("swift_"+s.id());
        }
        PlayerSync.spells(p);
        Magic.switched(p,SpellWand.title(s));
    }

    default InteractionResultHolder<ItemStack> useSkill(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(level.isClientSide) return InteractionResultHolder.success(stack);
        if(player instanceof ServerPlayer p && stack.getItem()==this && SpellWand.held(p)==this
                && cast(p,book().slot(settings(p).getInt("selected")))) return InteractionResultHolder.consume(stack);
        return InteractionResultHolder.fail(stack);
    }
    default boolean cast(ServerPlayer p,Spell s) {
        if(!p.isAlive() || p.isSpectator() || Form.active(p) || SpellWand.held(p)!=this) return false;
        var magic=MagicState.get(p);
        var tag=settings(p);
        var data=Solarion.get(p);
        long now=p.level().getGameTime();
        var gear=ForgeGear.wand(p);
        var price=AbilityNumbers.price(data,MagicState.credit(p),gear,s.affinity(),s.mana());
        String error=!magic.guided()?"guide":now<tag.getLong(s.id())?"cooldown":magic.mana()<price.cost()?"mana":null;
        if(error!=null) {
            p.displayClientMessage(Component.translatable("message.solarion."+error),true);
            return false;
        }
        if(!executeSkill(p,s)) return false;
        price.apply(p);
        int cd=WorldLibraryArsenal.scaleCooldown(p,AbilityNumbers.cooldown(data,gear,s.affinity(),s.cooldown()));
        tag.putLong(s.id(),DebugItems.unlimited(p)?0:now+cd);
        WorldLibraryArsenal.recordLastAffinity(p,s.affinity());
        if(s!=book().normal()) tag.putBoolean("swift_"+s.id(),true);
        magic.spendForm(price.cost()).commit(p);
        PlayerSync.spells(p);
        return true;
    }
}
