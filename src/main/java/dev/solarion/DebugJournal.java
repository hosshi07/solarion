package dev.solarion;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/** Temporary, per-connection journal. Never use this copy for progression checks or XP. */
final class DebugJournal extends Item {
    private static final Map<ServerPlayer,CompoundTag> sessions=new IdentityHashMap<>();

    DebugJournal(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC));}

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(!player.isCreative() || !player.isAlive() || player.isSpectator())return InteractionResultHolder.fail(stack);
        if(player instanceof ServerPlayer p){
            if(sessions.containsKey(p)){
                clear(p,true);
                p.displayClientMessage(Component.translatable("debug.solarion.journal_off"),true);
            }else{
                var preview=build(p);
                sessions.put(p,preview);
                var recipes=preview.getCompound(CraftJournal.RECIPES);
                PlayerSync.journal(p,recipes);
                p.displayClientMessage(Component.translatable("debug.solarion.journal_on",
                        recipes.size(),preview.getCompound("entries").size()),true);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }

    static CompoundTag build(ServerPlayer p){
        var normal=Guide.book(Solarion.persisted(p));
        var preview=new CompoundTag();
        var recipes=normal.getCompound(CraftJournal.RECIPES).copy();
        for(var recipe:CraftJournal.ALL)reveal(recipes,recipe.journalKey());
        // Include registered Solarion crafting recipes that have no curated guide page yet.
        for(var recipe:p.server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)){
            var id=recipe.getId();
            if(Solarion.ID.equals(id.getNamespace()) && id.equals(ForgeRegistries.ITEMS.getKey(
                    recipe.getResultItem(p.level().registryAccess()).getItem())))reveal(recipes,id.toString());
        }
        preview.put(CraftJournal.RECIPES,recipes);
        var entries=normal.getCompound("entries").copy();
        var flags=normal.getCompound("enemyMarks").copy();
        for(var type:ForgeRegistries.ENTITY_TYPES.getValues()){
            String id=ForgeRegistries.ENTITY_TYPES.getKey(type).toString();
            if(entries.contains(id) || !DefaultAttributes.hasSupplier(type))continue;
            // Only construct an unspawned example. No finalization, world insertion or death events.
            try{
                if(type.create(p.serverLevel()) instanceof LivingEntity mob && mob instanceof Enemy){
                    entries.put(id,Guide.describeTarget(p,mob));
                    reveal(flags,id);
                }
            }catch(RuntimeException ex){
                Solarion.LOGGER.warn("Unable to preview enemy {}",id,ex);
            }
        }
        preview.put("entries",entries);
        preview.put("enemyMarks",flags);
        preview.putBoolean("debugJournal",true);
        return preview;
    }

    static void reveal(CompoundTag records,String id){
        if(records.contains(id))return;
        var flag=new CompoundTag();
        flag.putBoolean("read",true);
        records.put(id,flag);
    }

    static CompoundTag preview(ServerPlayer p){
        return p.isCreative() && p.isAlive() && !p.isSpectator()?sessions.get(p):null;
    }
    static void clear(ServerPlayer p,boolean sync){
        var preview=sessions.remove(p);
        if(preview==null || !sync)return;
        var restored=Guide.book(Solarion.persisted(p)).getCompound(CraftJournal.RECIPES).copy();
        // The client consumes deltas, so explicitly remove temporary pins.
        for(var id:preview.getCompound(CraftJournal.RECIPES).getAllKeys())reveal(restored,id);
        PlayerSync.journal(p,restored);
    }
    static void tick(){
        for(var p:java.util.List.copyOf(sessions.keySet()))if(preview(p)==null)clear(p,true);
    }
    static void stop(){sessions.clear();}
}
