package dev.solarion;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;
import static dev.solarion.ShrineRules.DATA;

/** Optional integration points. Install during common setup, before any levels start ticking. */
public class ShrineContent {
    private static ShrineContent active=new ShrineContent();
    public static void install(ShrineContent content){active=Objects.requireNonNull(content);}
    static ShrineContent get(){return active;}
    public enum Role { GUARDIAN, BOSS, ORDINARY }

    // Called once with all anchor chunks available. The base has only a vanilla container marker.
    public void place(ServerLevel world,ShrineSite site){
        world.setBlockAndUpdate(site.chest(),Blocks.BARREL.defaultBlockState());
    }
    // Existing saves may still have only the marker. Implement migrations idempotently.
    public void restore(ServerLevel world,ShrineSite site,boolean sealed,boolean entryAllowed){}
    public void sealChanged(ServerLevel world,ShrineSite site,boolean sealed,boolean entryAllowed){}
    public void emerged(ServerLevel world,ShrineSite site,Mob boss){}

    public Mob create(ServerLevel world,Role role,int index){
        String id=switch(role){
            case GUARDIAN->DATA.guardians().get(index);
            case BOSS->DATA.bossType();
            case ORDINARY->index<DATA.ordinary().size()?DATA.ordinary().get(index):null;
        };
        if(id==null)return null;
        var key=ResourceLocation.tryParse(id);
        if(!ForgeRegistries.ENTITY_TYPES.containsKey(key))return null;
        var type=ForgeRegistries.ENTITY_TYPES.getValue(key);
        return type!=null && type.create(world) instanceof Mob mob?mob:null;
    }
    public ItemStack reward(boolean first){
        var rule=first?DATA.first():DATA.repeat();
        var id=ResourceLocation.tryParse(rule.item());
        if(!ForgeRegistries.ITEMS.containsKey(id))return ItemStack.EMPTY;
        var item=ForgeRegistries.ITEMS.getValue(id);
        if(item==null)return ItemStack.EMPTY;
        var result=new ItemStack(item,rule.count());
        return result.getCount()<=result.getMaxStackSize()?result:ItemStack.EMPTY;
    }
}
