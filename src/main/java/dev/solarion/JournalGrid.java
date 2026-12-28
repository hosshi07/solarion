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
    private final net.minecraft.client.gui.components.EditBox search;
    private final GuideButton area,clear;
    private final List<GuideButton> popup=new ArrayList<>();
    private final List<String> filters=new ArrayList<>(List.of("all"));
    private String filter="all";
    private int menu;
    private List<T> visible;
    T selected;
    private Component title;
    private int page;
    int scroll;
    private boolean pinnedOnly;
    private final GuideButton bench;
    boolean benchOnly;

    JournalGrid(boolean enemies, CompoundTag book, int x, int y, int w, int h, Consumer<net.minecraft.client.gui.components.AbstractWidget> add) {
        this.enemies = enemies;
        this.book = book;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        int pitch = enemies ? 40 : 34;
        int columns = Math.max(1,w/pitch), rows = Math.max(1,(h-76)/pitch);
        for (int i=0; i<columns*rows; i++) {
            int slot = i;
            int left = x+(w-columns*pitch)/2+pitch*(i%columns);
            var item = new GuideButton(Component.empty(), -1, left, y+51+pitch*(i/columns), pitch-3, pitch-3,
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
        sort=new GuideButton(Component.empty(),-1,x+28,y+h-22,w-114,22,b->menu=menu!=0?0:1);
        area=new GuideButton(text("area_all"),-1,x+w-92,y+26,92,20,b->menu=2);
        search=new net.minecraft.client.gui.components.EditBox(mc.font,x+2,y+27,w-122,18,text("search"));
        search.setHint(text("search"));
        search.setMaxLength(64);
        search.setResponder(value->{page=0;refresh();});
        clear=new GuideButton(text("clear_search"),16,x+w-117,y+26,21,20,b->search.setValue("")).small();
        add.accept(search);
        List.of(all,pins,prev,next,back,pin,sort,area,clear).forEach(add);
        if(enemies)filters.addAll(List.of("boss","regular"));
        for(var key:JournalArea.LOCATIONS)if(enemies || !key.equals("vanilla"))filters.add(key);
        int count=Math.max(filters.size(),orders().size());
        int menuColumns=count>12?3:2;
        int rowHeight=Math.min(25,(h-52)/((count+menuColumns-1)/menuColumns));
        for(int i=0;i<count;i++){
            int slot=i;
            var option=new GuideButton(Component.empty(),-1,x+(i%menuColumns)*w/menuColumns,y+27+i/menuColumns*rowHeight,
                    w/menuColumns-3,rowHeight-2,b->choose(slot));
            popup.add(option);
            add.accept(option);
        }
    }

    private List<ViewPreferences.Order> orders(){return enemies?ViewPreferences.ENEMIES:ViewPreferences.RECIPES;}
    private static Component orderName(ViewPreferences.Order value){
        return text("sort_"+value.name().toLowerCase(java.util.Locale.ROOT));
    }
    private void choose(int index){
        if(menu==1){
            (enemies?ViewPreferences.BESTIARY:ViewPreferences.CRAFT).set(orders().get(index));
            ViewPreferences.SPEC.save();
        }else if(menu==2)filter=filters.get(index);
        menu=page=0;
        refresh();
    }
    boolean dismiss(){
        if(menu!=0){menu=0;return true;}
        if(search.isFocused()){search.setFocused(false);return true;}
        return false;
    }
    void tick(){if(search.visible)search.tick();}
    String areaId(T entry){return id(entry);}
    private boolean boss(T entry){return enemies && book.getCompound("entries").getCompound(id(entry)).getBoolean("boss");}
    private boolean matches(T entry){
        return switch(filter){
            case "all"->true;
            case "boss"->boss(entry);
            case "regular"->!boss(entry);
            default->filter.equals(JournalArea.of(areaId(entry)));
        };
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
        menu=0;
        benchOnly = processing;
        selected = null;
        pinnedOnly = pinned;
        page = 0;
        refresh();
    }

    void refresh() {
        var known = records();
        var order=(enemies?ViewPreferences.BESTIARY:ViewPreferences.CRAFT).get();
        sort.setMessage(text("sort",orderName(order)));
        area.setMessage(text("area_"+filter));
        String query=JournalArea.normalize(search.getValue());
        var entries=available().stream().filter(this::matches)
                .filter(r->query.isEmpty() || JournalArea.normalize(displayName(r)).contains(query))
                .filter(r -> !pinnedOnly || known.getCompound(id(r)).getBoolean("pin"));
        if(order!=ViewPreferences.Order.DEFAULT){
            var locale=java.util.Locale.forLanguageTag(mc.getLanguageManager().getSelected().replace('_','-'));
            var collator=java.text.Collator.getInstance(locale);
            var names=new java.util.HashMap<String,java.text.CollationKey>();
            var values=new java.util.HashMap<String,Integer>();
            java.util.Comparator<T> byName=java.util.Comparator.comparing(r->names.computeIfAbsent(id(r),
                    k->collator.getCollationKey(displayName(r))));
            java.util.Comparator<T> byValue=java.util.Comparator.comparingInt(r->values.computeIfAbsent(id(r),k->switch(order){
                case AREA->JournalArea.LOCATIONS.indexOf(JournalArea.of(areaId(r)));
                case BOSS->boss(r)?0:1;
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
            var hint=button.getMessage().copy().append("\n").append(text("area_"+JournalArea.of(areaId(entry))));
            if(boss(entry))hint.append(" • ").append(text("boss_tag"));
            button.hint(hint);
            var state = records().getCompound(id(entry));
            button.fresh = records().contains(id(entry)) && !state.getBoolean("read");
            button.pinned = state.getBoolean("pin");
        }
    }

    void movePage(int step) { if (selected == null && menu==0) move(step); }

    boolean detail(GuiGraphics g, boolean show) {
        boolean grid = show && selected == null;
        if(!grid)menu=0;
        search.visible=area.visible=clear.visible=grid && menu==0;
        if(!search.visible)search.setFocused(false);
        clear.active=!search.getValue().isEmpty();
        for(int i=0;i<popup.size();i++){
            var button=popup.get(i);
            button.visible=menu!=0 && i<(menu==1?orders().size():filters.size());
            if(!button.visible)continue;
            button.setMessage(menu==1?orderName(orders().get(i)):text("area_"+filters.get(i)));
            button.selected=menu==1?orders().get(i)==(enemies?ViewPreferences.BESTIARY:ViewPreferences.CRAFT).get()
                    :filter.equals(filters.get(i));
            button.hint(button.getMessage());
        }
        sort.visible = all.visible = pins.visible = grid;
        sort.selected=menu==1;
        if (bench!=null) bench.visible = grid;
        prev.visible = next.visible = grid && menu==0 && last()>0;
        back.visible = pin.visible = show && selected != null;
        for (int i=0; i<items.size(); i++) items.get(i).visible = grid && menu==0 && page*items.size()+i<visible.size();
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
            if(menu!=0){
                sort.setMessage(text("close_menu"));
                return false;
            }
            sort.setMessage(text("sort",orderName((enemies?ViewPreferences.BESTIARY:ViewPreferences.CRAFT).get())));
            prev.active = page>0;
            next.active = page<last();
            frame(g,x+w-82,y+h-22,54,22,color("rim"),color("well"),color("ink"));
            g.drawCenteredString(mc.font,text("page",page+1,last()+1),x+w-57,y+h-15,color("current"));
            if (visible.isEmpty()) {
                if(!search.getValue().isBlank() || !filter.equals("all")){
                    g.drawCenteredString(mc.font,text("no_match"),x+w/2,y+h/2,color("neighbor"));
                    return false;
                }
                anna(g,x+w/2-27,y+h/2-17,44);
                var empty = enemies ? (pinnedOnly ? text("empty_enemy_pins") : text("empty", PadHints.key("key.solarion.research")))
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
