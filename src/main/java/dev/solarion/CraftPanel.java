package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.function.Consumer;

import static dev.solarion.GuideButton.*;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;


final class CraftPanel extends JournalGrid<GuideData.Recipe> {
    private final GuideButton layout, supplies;
    private boolean materials;

    CraftPanel(CompoundTag book, int x, int y, int w, int h, Consumer<GuideButton> add) {
        super(false,book,x,y,w,h,add);
        layout = new GuideButton(text("recipe"),20,x,y+29,w/2-2,20,b -> materials = false);
        supplies = new GuideButton(text("supplies"),21,x+w/2+2,y+29,w/2-2,20,b -> materials = true);
        add.accept(layout);
        add.accept(supplies);
        list(false);
    }

    @Override List<GuideData.Recipe> available() {
        var known = book.getCompound(CraftJournal.RECIPES);
        return CraftJournal.ALL.stream().filter(r -> known.contains(r.journalKey()))
                .filter(r -> r.process()!=null || !benchOnly && mc.level.getRecipeManager().byKey(ResourceLocation.tryParse(r.item())).orElse(null)
                        instanceof CraftingRecipe craft && craft.getResultItem(mc.level.registryAccess()).is(stack(r.item()).getItem()))
                .toList();
    }

    @Override String id(GuideData.Recipe entry) { return entry.journalKey(); }
    @Override void opened(GuideData.Recipe entry) { materials = false; }
    @Override void bind(GuideButton button, GuideData.Recipe entry) {
        button.material = entry.process()==null ? ItemStack.EMPTY : stack(entry.process().input());
        button.stack = stack(entry.item());
        button.setMessage(entry.process()==null ? button.stack.getHoverName()
                : text("bench_entry",button.stack.getHoverName(),stack(entry.process().input()).getHoverName()));
    }

    void scroll(int step) {
        if (selected == null) movePage(step);
        else if (materials) scroll = Math.max(0,scroll+step);
    }

    static ItemStack stack(String id) {
        var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
        return item == null ? ItemStack.EMPTY : item.getDefaultInstance();
    }

    void render(GuiGraphics g, boolean show, int mx, int my) {
        layout.visible = supplies.visible = detail(g,show);
        if (!layout.visible) return;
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
        if (entry.process()!=null) {
            BenchGuide.detail(g,entry.process(),x,y+74,w,h-74,mx,my);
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
        ItemStack hover = ItemStack.EMPTY;
        for (int i=0; i<9; i++) {
            int col = i%3, row = i/3;
            int left = x+2+col*size, ty = top+row*size;
            frame(g, left, ty, size-1, size-1, color("rim"), color("ink"), color("well"));
            var ingredient = ingredient(craft,i,mc.level.getGameTime());
            if (ingredient.isEmpty()) continue;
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

    static ItemStack ingredient(CraftingRecipe craft,int cell,long tick) {
        int stride=craft instanceof ShapedRecipe shaped?shaped.getWidth():3;
        int slot=cell/3*stride+cell%3;
        if(cell%3>=stride || slot>=craft.getIngredients().size()) return ItemStack.EMPTY;
        var options=craft.getIngredients().get(slot).getItems();
        return options.length==0?ItemStack.EMPTY:options[(int)(tick/30%options.length)];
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
