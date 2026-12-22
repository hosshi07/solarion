package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.solarion.GuideButton.*;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;
import static dev.solarion.GuideData.DATA;

final class CraftPanel {
    private final Minecraft mc = Minecraft.getInstance();
    private final int x, y, w, h;
    private final CompoundTag book;
    private final List<GuideButton> items = new ArrayList<>();
    private final GuideButton layout, supplies, prev, next, all, pins, back, pin;
    private List<GuideData.Recipe> visible;
    private GuideData.Recipe selected;
    private int page, scroll;
    private boolean materials, pinnedOnly;

    CraftPanel(CompoundTag book, int x, int y, int w, int h, Consumer<GuideButton> add) {
        this.book = book;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        int columns = w / 34, rows = Math.max(1,(h-54)/34);
        for (int i=0; i<columns*rows; i++) {
            int slot = i;
            int left = x+(w-columns*34)/2+34*(i%columns);
            var item = new GuideButton(Component.empty(), -1, left, y+29+34*(i/columns), 31, 31,
                    b -> open(visible.get(page*items.size()+slot))).small();
            items.add(item);
            add.accept(item);
        }
        int half = w/2-2, right = x+w/2+2;
        all = new GuideButton(text("all_recipes"),4,x,y,half,22,b -> list(false));
        pins = new GuideButton(text("pinned"),-3,right,y,half,22,b -> list(true));
        prev = new GuideButton(text("back"),14,x,y+h-22,24,22,b -> move(-1)).small();
        next = new GuideButton(text("next"),15,x+w-24,y+h-22,24,22,b -> move(1)).small();
        back = new GuideButton(text("list"),14,x,y,half,22,b -> { selected = null; refresh(); });
        pin = new GuideButton(text("pin"),-3,right,y,half,22,b -> mark(
                flags().getBoolean("pin") ? CraftJournal.Action.UNPIN : CraftJournal.Action.PIN));
        layout = new GuideButton(text("recipe"),20,x,y+29,half,20,b -> materials = false);
        supplies = new GuideButton(text("supplies"),21,right,y+29,half,20,b -> materials = true);
        List.of(all,pins,prev,next,back,pin,layout,supplies).forEach(add);
        list(false);
    }

    private CompoundTag recipes() { return book.getCompound(CraftJournal.RECIPES); }
    private CompoundTag flags() { return recipes().getCompound(selected.item()); }

    void list(boolean pinned) {
        selected = null;
        pinnedOnly = pinned;
        page = 0;
        refresh();
    }

    void refresh() {
        var known = recipes();
        visible = DATA.recipes().stream().filter(r -> r.item().startsWith("solarion:") && known.contains(r.item()))
                .filter(r -> !pinnedOnly || known.getCompound(r.item()).getBoolean("pin"))
                .filter(r -> mc.level.getRecipeManager().byKey(ResourceLocation.tryParse(r.item())).orElse(null)
                        instanceof CraftingRecipe craft && craft.getResultItem(mc.level.registryAccess()).is(stack(r.item()).getItem()))
                .toList();
        move(0);
    }

    private void open(GuideData.Recipe entry) {
        selected = entry;
        scroll = 0;
        materials = false;
        mark(CraftJournal.Action.READ);
    }

    private void mark(CraftJournal.Action action) {
        if (CraftJournal.edit(recipes(),selected.item(),action)) PlayerSync.mark(selected.item(),action);
    }

    private int last() { return Math.max(0,(visible.size()-1)/items.size()); }

    private void move(int step) {
        page = Math.max(0,Math.min(last(),page+step));
        for (int i=0; i<items.size(); i++) {
            var button = items.get(i);
            int index = page*items.size()+i;
            if (index >= visible.size()) {
                button.stack = ItemStack.EMPTY;
                continue;
            }
            String id = visible.get(index).item();
            button.stack = stack(id);
            button.setMessage(button.stack.getHoverName());
            button.hint(button.getMessage());
            var state = recipes().getCompound(id);
            button.fresh = !state.getBoolean("read");
            button.pinned = state.getBoolean("pin");
        }
    }

    void scroll(int step) {
        if (selected == null) move(step);
        else if (materials) scroll = Math.max(0,scroll+step);
    }

    static ItemStack stack(String id) {
        var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
        return item == null ? ItemStack.EMPTY : item.getDefaultInstance();
    }

    void render(GuiGraphics g, boolean show, int mx, int my) {
        boolean grid = show && selected == null;
        all.visible = pins.visible = grid;
        prev.visible = next.visible = grid && last()>0;
        layout.visible = supplies.visible = back.visible = pin.visible = show && selected != null;
        for (var item : items) item.visible = grid && !item.stack.isEmpty();
        if (!show) return;
        if (grid) {
            all.selected = pins.active = !pinnedOnly;
            pins.selected = all.active = pinnedOnly;
            prev.active = page>0;
            next.active = page<last();
            if (last()>0) g.drawCenteredString(mc.font,text("page",page+1,last()+1),x+w/2,y+h-15,color("current"));
            if (visible.isEmpty()) {
                anna(g,x+w/2-27,y+h/2-24,54);
                var lines = mc.font.split(text(pinnedOnly ? "empty_pins" : "empty_recipes"),w-20);
                int ty = y+h/2+20;
                for (var line : lines) {
                    g.drawString(mc.font,line,x+(w-mc.font.width(line))/2,ty,color("neighbor"));
                    ty += 11;
                }
            }
            return;
        }
        pin.selected = flags().getBoolean("pin");
        pin.setMessage(text(pin.selected ? "unpin" : "pin"));
        layout.selected = supplies.active = !materials;
        supplies.selected = layout.active = materials;
        var entry = selected;
        var id = ResourceLocation.tryParse(entry.item());
        var output = stack(entry.item());
        g.renderItem(output,x+2,y+54);
        fit(g, output.getHoverName(), x+24, y+59, w-26, color("current"));
        if (materials) {
            supplies(g, entry, mx, my);
            return;
        }
        var recipe = mc.level.getRecipeManager().byKey(id).orElse(null);
        if (!(recipe instanceof CraftingRecipe craft) || !craft.getResultItem(mc.level.registryAccess()).is(output.getItem())) {
            g.drawWordWrap(mc.font, text("unavailable"), x, y+82, w, color("dim"));
            return;
        }
        boolean wide = w >= 314 && h >= 202;
        int top = y+(wide ? 94 : 80), size = wide ? 28 : Math.min(25, (h-86)/3);
        if (wide) {
            g.fill(x+2, y+78, x+w-2, y+79, color("rim"));
            diamond(g, x+w/2, y+78, color("gold"));
        }
        int stride = craft instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        var ingredients = craft.getIngredients();
        ItemStack hover = ItemStack.EMPTY;
        for (int i=0; i<9; i++) {
            int col = i%3, row = i/3;
            int slot = row*stride+col;
            int left = x+2+col*size, ty = top+row*size;
            frame(g, left, ty, size-1, size-1, color("rim"), color("ink"), color("well"));
            if (col >= stride || slot >= ingredients.size()) continue;
            var options = ingredients.get(slot).getItems();
            if (options.length == 0) continue;
            var ingredient = options[(int)((mc.level.getGameTime()/30) % options.length)];
            g.renderItem(ingredient, left+(size-16)/2, ty+(size-16)/2);
            if (inside(mx,my,left,ty,size)) hover = ingredient;
        }
        int left = x+3*size+24, cy = top+size*3/2;
        icon(g, 15, left-20, cy-8, 16);
        int diameter = wide ? 62 : 34;
        int center = left+diameter/2;
        g.blit(SEAL, left, cy-diameter/2, diameter, diameter, 0f, 0f, 72, 72, 72, 72);
        var result = craft.getResultItem(mc.level.registryAccess());
        g.pose().pushPose();
        g.pose().translate(center, cy, 0);
        if (wide) g.pose().scale(2,2,1);
        g.renderItem(result, -8, -8);
        g.renderItemDecorations(mc.font, result, -8, -8);
        g.pose().popPose();
        if (inside(mx,my,left,cy-diameter/2,diameter)) hover = result;
        int info = left + diameter + (wide ? 14 : 7);
        var method = text(craft instanceof ShapedRecipe ? "shaped" : "shapeless");
        g.drawString(mc.font, method, info, top+2, color("mana"));
        var description = mc.font.split(text("about."+id.getPath()), x+w-info);
        for (int i=0; i<description.size(); i++)
            g.drawString(mc.font, description.get(i), info, top+18+i*11, color("paper"));
        if (wide) {
            int missing = 0;
            for (var material : entry.materials().entrySet()) {
                var ingredient = stack(material.getKey());
                missing += Math.max(0, material.getValue()-mc.player.getInventory().countItem(ingredient.getItem()));
            }
            int baseline = top+size*3-12;
            icon(g, missing>0 ? 21 : 17, info, baseline-3, 14);
            fit(g, text(missing>0 ? "need_items" : "all_ready", missing), info+18, baseline, x+w-info-18,
                    color(missing>0 ? "rose" : "mana"));
        }
        if (!hover.isEmpty()) g.renderTooltip(mc.font, hover, mx, my);
    }

    private static boolean inside(int mx, int my, int x, int y, int size) {
        return mx>=x && my>=y && mx<x+size && my<y+size;
    }

    private void supplies(GuiGraphics g, GuideData.Recipe recipe, int mx, int my) {
        int row = Math.max(1, Math.min(40, (h-78)/3));
        int rows = (h-78)/row;
        scroll = Math.min(scroll, Math.max(0, recipe.materials().size()-rows));
        int i = -scroll;
        for (var material : recipe.materials().entrySet()) {
            int top = y+76+i*row;
            if (i++ < 0 || i > rows) continue;
            var ingredient = stack(material.getKey());
            int have = mc.player.getInventory().countItem(ingredient.getItem());
            int missing = Math.max(0, material.getValue()-have);
            g.fill(x, top, x+w, top+row-2, color("well"));
            g.renderItem(ingredient, x+4, top+(row-18)/2);
            fit(g, ingredient.getHoverName(), x+25, top+row/2-12, w-130, color("paper"));
            var amount = text(missing > 0 ? "shortage" : "stock", have, material.getValue(), missing);
            g.drawString(mc.font, amount, x+w-5-mc.font.width(amount), top+row/2-12, color(missing>0 ? "rose" : "mana"));
            var source = text("source."+ResourceLocation.tryParse(material.getKey()).getPath());
            fit(g, source, x+25, top+row/2+1, w-30, color("neighbor"));
            if (inside(mx,my,x+3,top+3,20)) g.renderTooltip(mc.font, ingredient, mx, my);
            else if (mc.font.width(source)>w-30 && mx>=x && mx<x+w && my>=top && my<top+row)
                g.renderTooltip(mc.font, source, mx, my);
        }
    }
}
