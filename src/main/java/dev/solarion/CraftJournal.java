package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Stored in the player's guide. Only possession, never proximity or chest contents, discovers materials. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class CraftJournal {
    enum Action { READ, PIN, UNPIN }
    static final String RECIPES = "craftRecipes";
    static final List<GuideData.Recipe> ALL = java.util.stream.Stream.concat(
            GuideData.DATA.recipes().stream(),
            BenchRules.DATA.recipes().stream().map(GuideData.Recipe::processing))
            .filter(r -> r.item().startsWith("solarion:")).toList();
    static final Map<String,GuideData.Recipe> BY_ID = ALL.stream().collect(
            java.util.stream.Collectors.toUnmodifiableMap(GuideData.Recipe::journalKey, r -> r));
    private static final Map<String,List<GuideData.Recipe>> BY_MATERIAL = new HashMap<>();
    static {
        for (var recipe : ALL) {
            for (String id : recipe.materials().keySet()) if (id.startsWith("solarion:"))
                BY_MATERIAL.computeIfAbsent(id, ignored -> new ArrayList<>()).add(recipe);
        }
    }

    private static CompoundTag section(CompoundTag root, String key) {
        if (!root.contains(key)) root.put(key, new CompoundTag());
        return root.getCompound(key);
    }

    static boolean discover(CompoundTag book, String id) {
        if (!id.startsWith("solarion:")) return false;
        var found = section(book, "materials");
        if (found.contains(id)) return false;
        found.putBoolean(id, true);
        var candidates = BY_MATERIAL.get(id);
        return candidates != null && unlock(book, candidates);
    }

    // Also re-evaluate on login when an update adds recipes using previously collected items.
    static boolean unlock(CompoundTag book, List<GuideData.Recipe> candidates) {
        var found = book.getCompound("materials");
        var recipes = section(book, RECIPES);
        boolean unlocked = false;
        for (var recipe : candidates) {
            if (!recipe.item().startsWith("solarion:") || recipes.contains(recipe.journalKey())
                    || TradeCatalog.DATA.requiresBook(recipe.journalKey())
                    || recipe.materials().isEmpty() || recipe.materials().keySet().stream()
                    .anyMatch(id -> id.startsWith("solarion:") && !found.contains(id))) continue;
            recipes.put(recipe.journalKey(), new CompoundTag());
            unlocked = true;
        }
        return unlocked;
    }

    static boolean edit(CompoundTag recipes, String id, Action action) {
        if (!recipes.contains(id) || !id.startsWith("solarion:")) return false;
        return setFlag(recipes.getCompound(id), action);
    }

    static boolean editEnemy(CompoundTag book, String id, Action action) {
        if (!book.getCompound("entries").contains(id)) return false;
        var marks = section(book, "enemyMarks");
        // Entries from saves before unread tracking are treated as already read.
        if (!marks.contains(id)) section(marks, id).putBoolean("read", true);
        return setFlag(marks.getCompound(id), action);
    }

    static void newEnemy(CompoundTag book, String id) {
        section(book, "enemyMarks").put(id, new CompoundTag());
    }

    private static boolean setFlag(CompoundTag entry, Action action) {
        String key = action == Action.READ ? "read" : "pin";
        boolean value = action != Action.UNPIN;
        if (entry.getBoolean(key) == value) return false;
        entry.putBoolean(key, value);
        return true;
    }

    static void handle(ServerPlayer player, String id, Action action, boolean enemy) {
        if (player == null || !player.isAlive() || player.isSpectator()) return;
        var preview=DebugJournal.preview(player);
        var book = preview!=null ? preview : Guide.book(Solarion.persisted(player));
        if (enemy) {
            editEnemy(book, id, action);
            return;
        }
        var recipes = book.getCompound(RECIPES);
        if (edit(recipes, id, action)) {
            var delta = new CompoundTag();
            delta.put(id, recipes.getCompound(id));
            PlayerSync.journal(player, delta);
        }
    }

    private static boolean observe(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || player.isSpectator() || stack.getItem() instanceof DebugJournal) return false;
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && discover(Guide.book(Solarion.persisted(player)), id.toString());
    }

    static void notifyPlayer(ServerPlayer player) {
        if(DebugJournal.preview(player)!=null)return;
        Guide.say(player, "new_recipe");
        PlayerSync.journal(player, Guide.book(Solarion.persisted(player)).getCompound(RECIPES));
    }

    static void scan(ServerPlayer player) {
        boolean unlocked = false;
        var inventory = player.getInventory();
        for (int i=0; i<inventory.getContainerSize(); i++) unlocked |= observe(player, inventory.getItem(i));
        if (unlocked) notifyPlayer(player);
    }

    private static void watch(ServerPlayer player, AbstractContainerMenu menu) {
        menu.addSlotListener(new ContainerListener() {
            @Override public void slotChanged(AbstractContainerMenu source, int slot, ItemStack stack) {
                if (source.getSlot(slot).container == player.getInventory() && observe(player, stack))
                    notifyPlayer(player);
            }
            @Override public void dataChanged(AbstractContainerMenu source, int index, int value) {}
        });
    }

    static void join(ServerPlayer player) {
        var book = Guide.book(Solarion.persisted(player));
        if (unlock(book, ALL)) notifyPlayer(player);
        scan(player);
        PlayerSync.journal(player,book.getCompound(RECIPES));
        watch(player, player.inventoryMenu);
    }

    @SubscribeEvent public static void open(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getContainer() != player.inventoryMenu)
            watch(player, event.getContainer());
    }

    @SubscribeEvent public static void pickup(PlayerEvent.ItemPickupEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && observe(player, event.getStack())) notifyPlayer(player);
    }
}
