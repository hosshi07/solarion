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

class SpellWand extends Item implements SpellUser {
    final String profile;
    final SpellBook book;

    SpellWand(Properties properties,String profile) {
        super(properties);
        this.profile=profile;
        book=Objects.requireNonNull(BOOKS.get(profile),"Unknown wand profile "+profile);
    }

    static SpellUser held(Player p) {
        var main=p.getMainHandItem().getItem();
        if(main instanceof SpellUser wand) return wand;
        if(main==Magic.WAND.get()) return null;
        return p.getOffhandItem().getItem() instanceof SpellUser wand?wand:null;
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
    static Component title(Spell s){return Component.translatable("ability.solarion."+s.id());}
    @Override public String profile(){return profile;}
    @Override public SpellBook book(){return book;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        return useSkill(level,player,hand);
    }
    @Override public boolean executeSkill(ServerPlayer p,Spell s) {return execute(p,s);}
    protected boolean execute(ServerPlayer p,Spell s) {
        return SpellCasting.begin(p,s);
    }
}
