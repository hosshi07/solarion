package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static dev.solarion.GuideButton.*;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;


final class CraftPanel extends JournalGrid<GuideData.Recipe> {
    private record Page(GuideData.Recipe recipe, boolean materials, int scroll) {}
    private record Link(int x, int y, int size, GuideData.Recipe recipe) {}
    private final ArrayDeque<Page> history = new ArrayDeque<>();
    private final List<Link> links = new ArrayList<>();
    private final Map<Item,List<GuideData.Recipe>> routes = new HashMap<>();
    private final GuideButton layout, supplies, alternative;
    private boolean materials;

    CraftPanel(CompoundTag book, int x, int y, int w, int h, Consumer<net.minecraft.client.gui.components.AbstractWidget> add) {
        super(false,book,x,y,w,h,add);
        layout = new GuideButton(text("recipe"),20,x,y+29,w/2-2,20,b -> materials = false);
        supplies = new GuideButton(text("supplies"),21,x+w/2+2,y+29,w/2-2,20,b -> materials = true);
        alternative = new GuideButton(text("other_recipe"),15,x+w-89,y+51,89,20,b -> {
            var choices = routes.get(stack(selected.item()).getItem());
            openRecipe(choices.get((choices.indexOf(selected)+1)%choices.size()));
        });
        add.accept(alternative);
        add.accept(layout);
        add.accept(supplies);
        list(false);
    }

    @Override List<GuideData.Recipe> available() {
        var known = book.getCompound(CraftJournal.RECIPES);
        // Index all unlocked routes, even when the list shows only pins or bench recipes.
        routes.clear();
        var catalog = new ArrayList<>(CraftJournal.ALL);
        if(book.getBoolean("debugJournal")){
            for(String key:known.getAllKeys().stream().sorted().toList()){
                if(CraftJournal.BY_ID.containsKey(key))continue;
                var id=ResourceLocation.tryParse(key);
                if(id==null || !Solarion.ID.equals(id.getNamespace()) ||
                        !(mc.level.getRecipeManager().byKey(id).orElse(null) instanceof CraftingRecipe recipe))continue;
                var materials=new java.util.LinkedHashMap<String,Integer>();
                for(var ingredient:recipe.getIngredients()){
                    var choices=ingredient.getItems();
                    if(choices.length>0)materials.merge(ForgeRegistries.ITEMS.getKey(choices[0].getItem()).toString(),1,Integer::sum);
                }
                catalog.add(new GuideData.Recipe(key,materials));
            }
        }
        var all = catalog.stream().filter(r -> known.contains(r.journalKey()))
                .filter(r -> r.process()!=null || mc.level.getRecipeManager().byKey(ResourceLocation.tryParse(r.item())).orElse(null)
                        instanceof CraftingRecipe craft && craft.getResultItem(mc.level.registryAccess()).is(stack(r.item()).getItem()))
                .filter(r -> !stack(r.item()).isEmpty())
                .toList();
        for (var r : all) routes.computeIfAbsent(stack(r.item()).getItem(), k -> new ArrayList<>()).add(r);
        return benchOnly ? all.stream().filter(r -> r.process()!=null).toList() : all;
    }

    @Override String areaId(GuideData.Recipe entry){return entry.item();}
    @Override String displayName(GuideData.Recipe entry){return stack(entry.item()).getHoverName().getString();}
    @Override int metric(GuideData.Recipe entry,ViewPreferences.Order order){
        if(order==ViewPreferences.Order.MATERIALS)return entry.materials().size();
        if(order!=ViewPreferences.Order.MISSING)return 0;
        int missing=0;
        for(var material:entry.materials().entrySet()){
            int have=mc.player.getInventory().countItem(stack(material.getKey()).getItem());
            missing+=Math.max(0,material.getValue()-have);
        }
        return missing;
    }
    @Override String id(GuideData.Recipe entry) { return entry.journalKey(); }
    @Override void opened(GuideData.Recipe entry) {
        links.clear();
        materials = false;
    }

    @Override void list(boolean pinned) {
        history.clear();
        links.clear();
        super.list(pinned);
    }

    @Override Component backLabel() {
        return text(history.isEmpty() ? "list" : "previous_recipe");
    }

    @Override void goBack() {
        links.clear();
        if (history.isEmpty()) {
            super.goBack();
            return;
        }
        var page = history.pop();
        selected = page.recipe();
        materials = page.materials();
        scroll = page.scroll();
    }

    private void openRecipe(GuideData.Recipe recipe) {
        open(recipe,stack(recipe.item()).getHoverName());
    }

    boolean follow(double mx, double my) {
        if (selected==null) return false;
        for (var link : links) {
            if (!inside((int)mx,(int)my,link.x(),link.y(),link.size())) continue;
            history.push(new Page(selected,materials,scroll));
            openRecipe(link.recipe());
            return true;
        }
        return false;
    }

    // Record the exact icon drawn, including rotating ingredient alternatives.
    boolean link(GuiGraphics g, ItemStack item, int left, int top, int size) {
        var choices = routes.get(item.getItem());
        if (choices==null || selected.item().equals(choices.get(0).item())) return false;
        links.add(new Link(left,top,size,choices.get(0)));
        g.pose().pushPose();
        g.pose().translate(0,0,220);
        diamond(g,left+size-2,top+2,color("mana"));
        g.pose().popPose();
        return true;
    }

    private void ingredientTooltip(GuiGraphics g,ItemStack item,int mx,int my) {
        if (links.stream().anyMatch(link -> inside(mx,my,link.x(),link.y(),link.size()))) {
            var lines = new ArrayList<>(net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc,item));
            lines.add(text("open_recipe").copy().withStyle(net.minecraft.ChatFormatting.AQUA));
            g.renderComponentTooltip(mc.font,lines,mx,my);
        } else g.renderTooltip(mc.font,item,mx,my);
    }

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
        links.clear();
        alternative.visible = false;
        layout.visible = supplies.visible = detail(g,show);
        if (!layout.visible) return;
        layout.selected = supplies.active = !materials;
        supplies.selected = layout.active = materials;
        var entry = selected;
        var id = ResourceLocation.tryParse(entry.item());
        var output = stack(entry.item());
        g.renderItem(output,x+2,y+54);
        alternative.visible = routes.getOrDefault(output.getItem(),List.of()).size()>1;
        fit(g, output.getHoverName(), x+24, y+59, w-(alternative.visible ? 116 : 26), color("current"));
        if (materials) {
            supplies(g, entry, mx, my);
            return;
        }
        if (entry.process()!=null) {
            BenchGuide.detail(g,entry.process(),x,y+74,w,h-74,mx,my,this);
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
            link(g,ingredient,left,ty,size);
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
        if (!hover.isEmpty()) ingredientTooltip(g,hover,mx,my);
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
            int iconY = top+(row-18)/2-2;
            link(g,ingredient,x+2,iconY,20);
            if (inside(mx,my,x+2,iconY,20)) ingredientTooltip(g,ingredient,mx,my);
            else if (mc.font.width(source)>w-30 && mx>=x && mx<x+w && my>=top && my<top+row)
                g.renderTooltip(mc.font, source, mx, my);
        }
    }
}
