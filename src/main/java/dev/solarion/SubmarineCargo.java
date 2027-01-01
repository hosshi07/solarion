package dev.solarion;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** One live hold per owner, shared by every menu. No inventory copies on the hull or kit. */
final class SubmarineCargo extends SavedData {
    private final CompoundTag saved;
    private final Map<UUID,SimpleContainer> live=new HashMap<>();

    SubmarineCargo(CompoundTag saved) { this.saved=saved; }

    static SimpleContainer get(ServerPlayer player,UUID owner) {
        return player.serverLevel().getServer().overworld().getDataStorage().computeIfAbsent(
                SubmarineCargo::new,()->new SubmarineCargo(new CompoundTag()),"solarion_submarine_cargo").hold(owner);
    }

    SimpleContainer hold(UUID owner) {
        return live.computeIfAbsent(owner,id->{
            var tag=saved.getCompound(id.toString());
            // Preserve occupied rows when the configured capacity is reduced.
            int rows=Math.max(SubmarineRules.DATA.storageRows(),Math.min(6,tag.getInt("rows")));
            var stacks=NonNullList.withSize(rows*9,ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag,stacks);
            var box=new SimpleContainer(stacks.toArray(ItemStack[]::new));
            box.addListener(c->setDirty());
            return box;
        });
    }

    @Override public CompoundTag save(CompoundTag out) {
        out.merge(saved);
        live.forEach((id,box)->{
            var items=NonNullList.withSize(box.getContainerSize(),ItemStack.EMPTY);
            for (int i=0;i<items.size();i++) items.set(i,box.getItem(i));
            var tag=ContainerHelper.saveAllItems(new CompoundTag(),items);
            tag.putInt("rows",items.size()/9);
            out.put(id.toString(),tag);
        });
        return out;
    }
}
