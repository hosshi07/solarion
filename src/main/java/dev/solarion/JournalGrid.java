package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.solarion.GuideButton.*;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;


abstract class JournalGrid<T> {
    final Minecraft mc = Minecraft.getInstance();
    final int x, y, w, h;
    final CompoundTag book;
    private final boolean enemies;
    private final List<GuideButton> items = new ArrayList<>();
    private final GuideButton prev, next, all, pins, back, pin, sort;
    private List<T> visible;
    T selected;
    private Component title;
    private int page;
    int scroll;
    private boolean pinnedOnly;
    private final GuideButton bench;
    boolean benchOnly;

    JournalGrid(boolean enemies, CompoundTag book, int x, int y, int w, int h, Consumer<GuideButton> add) {
        this.enemies = enemies;
        this.book = book;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        int pitch = enemies ? 40 : 34;
        int columns = Math.max(1,w/pitch), rows = Math.max(1,(h-54)/pitch);
        for (int i=0; i<columns*rows; i++) {
            int slot = i;
            int left = x+(w-columns*pitch)/2+pitch*(i%columns);
            var item = new GuideButton(Component.empty(), -1, left, y+29+pitch*(i/columns), pitch-3, pitch-3,
                    b -> open(visible.get(page*items.size()+slot), b.getMessage())).small();
            items.add(item);
            add.accept(item);
        }
        int half = w/2-2, right = x+w/2+2;
        int width = enemies ? half : (w-8)/3;
        bench = enemies ? null : new GuideButton(text("bench"),-1,x+width+4,y,w-2*width-8,22,b -> list(false,true));
        if (bench!=null) add.accept(bench);
        all = new GuideButton(text(enemies ? "all_enemies" : "all_recipes"),enemies ? 3 : 4,x,y,width,22,b -> list(false));
        pins = new GuideButton(text("pinned"),-3,x+w-width,y,width,22,b -> list(true));
        prev = new GuideButton(text("back"),14,x,y+h-22,24,22,b -> move(-1)).small();
        next = new GuideButton(text("next"),15,x+w-24,y+h-22,24,22,b -> move(1)).small();
        if (enemies) {
            half = Math.min(93, w/3);
            right = x+w-half;
        }
        back = new GuideButton(text("list"),14,x,y,half,22,b -> goBack());
        pin = new GuideButton(text(enemies ? "pin_enemy" : "pin"),-3,right,y,half,22,b -> mark(
                flags().getBoolean("pin") ? CraftJournal.Action.UNPIN : CraftJournal.Action.PIN));
        sort=new GuideButton(Component.empty(),-1,x+28,y+h-22,w-114,22,b->{
            var options=enemies?ViewPreferences.ENEMIES:ViewPreferences.RECIPES;
            var setting=enemies?ViewPreferences.BESTIARY:ViewPreferences.CRAFT;
            int step=net.minecraft.client.gui.screens.Screen.hasShiftDown()?-1:1;
            setting.set(options.get(Math.floorMod(options.indexOf(setting.get())+step,options.size())));
            ViewPreferences.SPEC.save();
            page=0;
            refresh();
        });
        sort.hint(text("sort_hint"));
        List.of(all,pins,prev,next,back,pin,sort).forEach(add);
    }

    abstract List<T> available();
    abstract String id(T entry);
    abstract String displayName(T entry);
    abstract int metric(T entry,ViewPreferences.Order order);
    abstract void bind(GuideButton button, T entry);
    abstract void opened(T entry);

    private CompoundTag records() { return book.getCompound(enemies ? "enemyMarks" : CraftJournal.RECIPES); }
    private CompoundTag flags() { return records().getCompound(id(selected)); }

    void list(boolean pinned) {
        list(pinned,false);
    }

    private void list(boolean pinned, boolean processing) {
        benchOnly = processing;
        selected = null;
        pinnedOnly = pinned;
        page = 0;
        refresh();
    }

    void refresh() {
        var known = records();
        var order=(enemies?ViewPreferences.BESTIARY:ViewPreferences.CRAFT).get();
        sort.setMessage(text("sort",text("sort_"+order.name().toLowerCase(java.util.Locale.ROOT))));
        var entries=available().stream().filter(r -> !pinnedOnly || known.getCompound(id(r)).getBoolean("pin"));
        if(order!=ViewPreferences.Order.DEFAULT){
            var locale=java.util.Locale.forLanguageTag(mc.getLanguageManager().getSelected().replace('_','-'));
            var collator=java.text.Collator.getInstance(locale);
            var names=new java.util.HashMap<String,java.text.CollationKey>();
            var values=new java.util.HashMap<String,Integer>();
            java.util.Comparator<T> byName=java.util.Comparator.comparing(r->names.computeIfAbsent(id(r),
                    k->collator.getCollationKey(displayName(r))));
            java.util.Comparator<T> byValue=java.util.Comparator.comparingInt(r->values.computeIfAbsent(id(r),k->switch(order){
                case PINNED->known.getCompound(k).getBoolean("pin")?0:1;
                case UNREAD->known.contains(k) && !known.getCompound(k).getBoolean("read")?0:1;
                default->metric(r,order);
            }));
            var comparator=switch(order){
                case NAME->byName;
                case REVERSE->byName.reversed();
                default->byValue.thenComparing(byName);
            };
            entries=entries.sorted(comparator.thenComparing(this::id));
        }
        visible=entries.toList();
        move(0);
    }

    void goBack() {
        selected = null;
        refresh();
    }

    Component backLabel() { return text("list"); }

    final void open(T entry, Component name) {
        title = name;
        selected = entry;
        scroll = 0;
        opened(entry);
        mark(CraftJournal.Action.READ);
    }

    private void mark(CraftJournal.Action action) {
        String key = id(selected);
        boolean changed = enemies ? CraftJournal.editEnemy(book,key,action) : CraftJournal.edit(records(),key,action);
        if (changed) PlayerSync.mark(key,action,enemies);
    }

    private int last() { return Math.max(0,(visible.size()-1)/items.size()); }

    private void move(int step) {
        page = Math.max(0,Math.min(last(),page+step));
        for (int i=0; i<items.size(); i++) {
            var button = items.get(i);
            int index = page*items.size()+i;
            if (index >= visible.size()) continue;
            var entry = visible.get(index);
            bind(button,entry);
            button.hint(button.getMessage());
            var state = records().getCompound(id(entry));
            button.fresh = records().contains(id(entry)) && !state.getBoolean("read");
            button.pinned = state.getBoolean("pin");
        }
    }

    void movePage(int step) { if (selected == null) move(step); }

    boolean detail(GuiGraphics g, boolean show) {
        boolean grid = show && selected == null;
        sort.visible = all.visible = pins.visible = grid;
        if (bench!=null) bench.visible = grid;
        prev.visible = next.visible = grid && last()>0;
        back.visible = pin.visible = show && selected != null;
        for (int i=0; i<items.size(); i++) items.get(i).visible = grid && page*items.size()+i<visible.size();
        if (!show) return false;
        if (grid) {
            all.selected = !pinnedOnly && !benchOnly;
            all.active = !all.selected;
            pins.selected = pinnedOnly;
            pins.active = !pinnedOnly;
            if (bench!=null) {
                bench.selected = benchOnly;
                bench.active = !benchOnly;
            }
            prev.active = page>0;
            next.active = page<last();
            frame(g,x+w-82,y+h-22,54,22,color("rim"),color("well"),color("ink"));
            g.drawCenteredString(mc.font,text("page",page+1,last()+1),x+w-57,y+h-15,color("current"));
            if (visible.isEmpty()) {
                anna(g,x+w/2-27,y+h/2-24,54);
                var empty = enemies ? (pinnedOnly ? text("empty_enemy_pins") : text("empty", Component.keybind("key.solarion.research")))
                        : text(pinnedOnly ? "empty_pins" : benchOnly ? "empty_bench" : "empty_recipes");
                var lines = mc.font.split(empty,w-20);
                int ty = y+h/2+20;
                for (var line : lines) {
                    g.drawString(mc.font,line,x+(w-mc.font.width(line))/2,ty,color("neighbor"));
                    ty += 11;
                }
            }
            return false;
        }
        back.setMessage(backLabel());
        pin.selected = flags().getBoolean("pin");
        pin.setMessage(text(pin.selected ? "unpin" : enemies ? "pin_enemy" : "pin"));
        if (enemies) {
            int space = pin.getX()-back.getX()-back.getWidth()-8;
            int start = back.getX()+back.getWidth()+4;
            float scale = Math.min(1f,space/(float)Math.max(1,mc.font.width(title)));
            g.pose().pushPose();
            g.pose().translate(start+space/2,y+11,0);
            g.pose().scale(scale,scale,1);
            g.drawCenteredString(mc.font,title,0,-4,color("current"));
            g.pose().popPose();
        }
        return true;
    }
}
