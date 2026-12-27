package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.Objects;
import static dev.solarion.SpellBook.*;

class SpellWand extends Item {
    final String profile;
    final SpellBook book;

    SpellWand(Properties properties,String profile) {
        super(properties);
        this.profile=profile;
        book=Objects.requireNonNull(BOOKS.get(profile),"Unknown wand profile "+profile);
    }

    static SpellWand held(Player p) {
        var main=p.getMainHandItem().getItem();
        if(main instanceof SpellWand wand) return wand;
        if(main==Magic.WAND.get()) return null;
        return p.getOffhandItem().getItem() instanceof SpellWand wand?wand:null;
    }
    static boolean normal(Player p) {
        return p.getMainHandItem().getItem() instanceof SpellWand wand && wand.book.normal()!=null;
    }
    static void attack(ServerPlayer p) {
        if(p!=null && normal(p)) {
            var wand=(SpellWand)p.getMainHandItem().getItem();
            wand.cast(p,wand.book.normal());
        }
    }

    static CompoundTag state(ServerPlayer p) {
        var root=Solarion.persisted(p);
        if(!root.contains("solarion_spells")) root.put("solarion_spells",new CompoundTag());
        return root.getCompound("solarion_spells");
    }
    CompoundTag settings(CompoundTag state){return state.getCompound(profile);}
    private CompoundTag settings(ServerPlayer p){
        var root=state(p);
        if(!root.contains(profile)) root.put(profile,new CompoundTag());
        return settings(root);
    }
    static Component title(Spell s){return Component.translatable("ability.solarion."+s.id());}
    void cycle(ServerPlayer p,boolean previous) {
        var tag=settings(p);
        int index=Math.floorMod(tag.getInt("selected")+(previous?-1:1),book.skills().size());
        tag.putInt("selected",index);
        var s=book.slot(index);
        long now=p.level().getGameTime();
        long left=tag.getLong(s.id())-now;
        if(tag.getBoolean("swift_"+s.id()) && left>0) {
            tag.putLong(s.id(),now+Math.round(left*(1-Growth.Node.SWIFT.fraction(Solarion.get(p)))));
            tag.remove("swift_"+s.id());
        }
        PlayerSync.spells(p);
        Magic.switched(p,title(s));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(level.isClientSide) return InteractionResultHolder.success(stack);
        if(player instanceof ServerPlayer p && stack.is(this) && held(p)==this
                && cast(p,book.slot(settings(p).getInt("selected")))) return InteractionResultHolder.consume(stack);
        return InteractionResultHolder.fail(stack);
    }
    protected boolean execute(ServerPlayer p,Spell s) {
        return SpellCasting.begin(p,s);
    }
    private boolean cast(ServerPlayer p,Spell s) {
        if(!p.isAlive() || p.isSpectator() || Form.active(p) || held(p)!=this) return false;
        var magic=MagicState.get(p);
        var tag=settings(p);
        var data=Solarion.get(p);
        long now=p.level().getGameTime();
        var gear=ForgeGear.wand(p);
        var price=AffinityScaling.price(p,s.affinity(),ForgeGear.reduce(gear,"mana_cost",s.mana()));
        String error=!magic.guided()?"guide":now<tag.getLong(s.id())?"cooldown":magic.mana()<price.cost()?"mana":null;
        if(error!=null) {
            p.displayClientMessage(Component.translatable("message.solarion."+error),true);
            return false;
        }
        if(!execute(p,s)) return false;
        price.apply(p);
        tag.putLong(s.id(),DebugItems.unlimited(p)?0:now+AffinityScaling.cooldownWithPassives(data,s.affinity(),ForgeGear.reduce(gear,"cooldown",s.cooldown())));
        if(s!=book.normal()) tag.putBoolean("swift_"+s.id(),true);
        magic.spendForm(price.cost()).commit(p);
        PlayerSync.spells(p);
        return true;
    }
}
