package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;

final class GuideScreen extends Screen {
    private static final List<String> TABS = List.of("overview", "growth", "evolution", "book", "craft", "progress", "navigation", "abilities");
    private final CompoundTag book;
    private final List<String> ids;
    private final List<GuideButton> tabs = new ArrayList<>(), choices = new ArrayList<>();
    private GuideButton parts, confirm;
    private Evolution.Choice pending;
    private GrowthPanel growth;
    private CraftPanel craft;
    private BestiaryPanel bestiary;
    private AbilityGuide abilities;
    private int x, y, w, h, left, top, body, heightInside, scroll;
    private int tab;
    private Component tooltip;
    private NavigationPanel navigation;

    GuideScreen(CompoundTag book) {
        super(text("home"));
        this.book = book;
        if (book.getBoolean("navigation")) tab=6;
        ids = book.getCompound("entries").getAllKeys().stream().sorted().toList();
    }

    static Component text(String key, Object... args) {
        if(Gamepad.icons()){
            if(key.equals("controls"))return GamepadScreen.label("learn",PadHints.icon(0),PadHints.icon(2));
            if(key.equals("open_recipe"))return GamepadScreen.label("recipe",PadHints.icon(0));
        }
        var message=Component.translatable("guide.solarion." + key, args);
        return key.startsWith("about.") || key.startsWith("source.")?PadHints.controls(message):message;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        super.tick();
        if(tab==3)bestiary.tick();
        if(tab==4)craft.tick();
        if(book.getBoolean("debugJournal") && (minecraft.player==null || !minecraft.player.isCreative()
                || !minecraft.player.isAlive()))onClose();
    }

    @Override protected void init() {
        w = Math.min(512, width-12);
        h = Math.min(300, height-12);
        x = (width-w)/2;
        y = (height-h)/2;
        boolean small = w < 402;
        left = x+(small ? 50 : 124);
        top = y+47;
        body = x+w-left-13;
        heightInside = y+h-top-12;
        tabs.clear();
        int step = heightInside / TABS.size();
        for (int i=0; i<TABS.size(); i++) {
            int index = i;
            var button = new GuideButton(text(TABS.get(i)), i, x+10, top+i*step, left-x-21, step-4, b -> {
                pending = null;
                scroll = 0;
                if (index == 7) abilities.list();
                if (index == 3) bestiary.list(false);
                if (index == 4) craft.list(false);
                tab = index;
            });
            button.navigation = true;
            button.compact = small;
            tabs.add(addRenderableWidget(button));
        }
        addRenderableWidget(new GuideButton(Component.translatable("gui.done"), 16,
                x+w-33, y+11, 21, 21, b -> onClose()).small());
        navigation=new NavigationPanel(left,top,body,heightInside,this::addRenderableWidget);
        growth = new GrowthPanel(left, top, body, heightInside, this::addRenderableWidget);
        craft = new CraftPanel(book, left, top, body, heightInside, this::addRenderableWidget);
        bestiary = new BestiaryPanel(book, left, top, body, heightInside, this::addRenderableWidget);
        abilities=new AbilityGuide(book,left,top,body,heightInside,this::addRenderableWidget);
        choices.clear();
        int cell = (body-4)/2;
        for (var affinity : PlayerData.Affinity.values()) {
            int i = affinity.ordinal();
            var name = text(affinity.name().toLowerCase(Locale.ROOT));
            var full = text("selection", name, benefit(affinity));
            boolean compact = font.width(full) > cell-28;
            var button = new GuideButton(compact ? name : full, 8+i, left+i%2*(cell+4), top+38+i/2*25,
                    cell, 22, b -> ClientPlayerData.current().ifPresent(d -> pending = new Evolution.Choice(
                            Evolution.next(d, GrowthConfig.EVOLUTION.get()), affinity)));
            if (compact) button.hint(benefit(affinity));
            choices.add(addRenderableWidget(button));
        }
        confirm = addRenderableWidget(new GuideButton(text("confirm"), 17, left, top+107, cell, 21, b -> {
            if (pending != null) PlayerSync.choose(pending);
            pending = null;
        }));
        parts = addRenderableWidget(new GuideButton(text("parts_on"), 18, left+cell+4, top+107, cell, 21,
                b -> PlayerSync.parts(!EvolutionClient.visible(minecraft.player.getUUID()))));
    }

    void journal(CompoundTag recipes) {
        if (!book.contains(CraftJournal.RECIPES)) book.put(CraftJournal.RECIPES, recipes);
        else {
            var known = book.getCompound(CraftJournal.RECIPES);
            for (var id : recipes.getAllKeys()) known.put(id, recipes.getCompound(id));
        }
        craft.refresh();
    }

    private Component benefit(PlayerData.Affinity a) {
        return text("benefit", GrowthConfig.bonus(a, true), GrowthConfig.bonus(a, false), Evolution.style(a).bonus(), Component.translatable(Evolution.style(a).title()));
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(tab==7 && abilities.keyPressed(key))return true;
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && (tab==3 && bestiary.dismiss() || tab==4 && craft.dismiss()))return true;
        return super.keyPressed(key,scan,modifiers);
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        int step = -(int)Math.signum(delta);
        if (tab == 7) abilities.page(step);
        else if (tab == 6) navigation.scroll(step);
        else if (tab == 3) bestiary.scroll(step);
        else if (tab == 4) craft.scroll(step);
        else scroll = Math.max(0, scroll + step);
        return true;
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (tab==4 && button==0 && craft.follow(mx,my)) return true;
        if (tab==6 && button==0 && navigation.openMap(mx,my)) return true;
        if (tab == 1 && button == 1 && growth.toggle(mx,my)) return true;
        if (tab == 7 && button == 0 && abilities.startDrag(mx,my)) return true;
        if (tab == 3 && button == 0 && bestiary.startDrag(mx, my)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (tab == 7 && button == 0 && abilities.drag(dx)) return true;
        if (tab == 3 && button == 0 && bestiary.drag(dx)) return true;
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override public boolean mouseReleased(double mx, double my, int button) {
        abilities.release();
        bestiary.stopDrag();
        return super.mouseReleased(mx, my, button);
    }

    private void chrome(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0x9b0c0820, 0xcb08061c);
        frame(g, x-2, y-2, w+4, h+4, color("ink"), color("ink"), color("ink"));
        frame(g, x, y, w, h, color("gold"), color("button"), color("ink"));
        frame(g, x+3, y+3, w-6, h-6, color("rim"), color("well"), color("ink"));
        g.fillGradient(x+5, y+5, x+w-5, y+39, color("chosenBase"), color("well"));
        g.fill(x+7, y+39, x+w-7, y+40, color("rim"));
        g.fill(left-6, y+40, left-5, y+h-8, color("track"));
        diamond(g, left-6, y+39, color("gold"));
        diamond(g, left-6, y+h-9, color("gold"));
        if (tab != 0 && tab != 3) {
            int scene = Math.min(66, Math.max(25, heightInside-154));
            int sample = Math.min(68, Math.round(scene*384f/(body+12)));
            int bottom = y+h-5;
            g.blit(MEADOW, left-4, bottom-scene, body+12, scene, 0f, 68f-sample, 384, sample, 384, 68);
            g.fillGradient(left-4, bottom-scene, x+w-5, bottom, 0xaa131127, 0x11131127);
        }
        for (int i=0; i<4; i++) {
            int size = 29;
            g.blit(CORNERS, i%2==0 ? x-1 : x+w-size+1, i<2 ? y-1 : y+h-size+1,
                    size, size, (i%2)*40f, (i/2)*40f, 40, 40, 80, 80);
        }
        g.blit(JEWEL, x+w/2-22, y-6, 44, 17, 0f, 0f, 48, 20, 48, 20);
        g.blit(JEWEL, x+w/2-13, y+h-7, 26, 11, 0f, 0f, 48, 20, 48, 20);
    }

    private void gauge(GuiGraphics g, int x, int y, int width, int glyph, int value, int max, String tint) {
        icon(g, glyph, x, y-3, 14);
        var label = text("rank", value, max);
        fit(g, label, x+17, y, width-17, color("paper"));
        g.fill(x+2, y+13, x+width, y+17, color("ink"));
        int length = (int)((width-4)*Math.min(1, value/(double)Math.max(1,max)));
        g.fill(x+3, y+14, x+3+length, y+16, color(tint));
    }

    private void header(GuiGraphics g, PlayerData data, int mx, int my) {
        var player = minecraft.player;
        var magic = ClientPlayerData.magic;
        boolean compact = w < 402;
        anna(g, x+11, y+11, 30);
        if (!compact) g.drawString(font, title, x+46, y+17, color("current"));
        if (mx>=x+8 && mx<left-5 && my>=y+7 && my<y+38) tooltip = text("summary", text("untitled"), data.level(), data.points(), book.getInt("cap"));
        int area = x+w-41-left;
        int bar = (area-68)/2;
        fit(g, text("level_limit", data.level(), book.getInt("cap")), left, y+10, 60, color("current"));
        icon(g, 13, left, y+21, 12);
        fit(g, text("cost", data.points()), left+15, y+23, 46, color("mana"));
        if (mx>=left && mx<left+62 && my>y+7 && my<y+38) tooltip = Component.translatable("data.solarion.points");
        if (player == null || magic == null) return;
        gauge(g, left+62, y+14, bar-4, 6, (int)Math.ceil(player.getHealth()), (int)player.getMaxHealth(), "rose");
        gauge(g, left+68+bar, y+14, bar-4, 7, magic.mana(), magic.capacity(), "mana");
    }

    private void updateTabs(PlayerData data) {
        for (int i = 0; i < tabs.size(); i++) {
            var button = tabs.get(i);
            boolean guided = book.getBoolean("guided") || (i==3 || i==4) && book.getBoolean("debugJournal");
            boolean locked = i != 0 && i != 6 && (!guided || data == null || i == 2
                    && data.evolutions().isEmpty() && data.level() < GrowthConfig.EVOLUTION.get());
            button.selected = i == tab;
            button.active = !locked && !button.selected;
            button.icon = locked ? 12 : i==7 ? ABILITY_BOOK : i==6 ? COMPASS : i==5 ? PROGRESS : i;
            Component hint = button.compact ? button.getMessage() : null;
            if (locked) hint = text("locked", button.getMessage(), guided ? text("unlock_evolution", GrowthConfig.EVOLUTION.get())
                    : Component.translatable("message.solarion.guide"));
            button.hint(hint);
        }
    }

    private void cover(GuiGraphics g, PlayerData data, int mx, int my, float time) {
        int height = heightInside-67;
        frame(g, left, top, body, height, color("rim"), color("well"), color("well"));
        g.blit(GLADE, left+1, top+1, body-2, height-2, 0f, 0f, 384, 112, 384, 112);
        int cx = left+body*294/384, cy = top+height/2;
        int wing = (int)(Math.min(body*.35, height*1.12)*(.94+.06*Math.sin(time*.14)));
        anna(g, cx-wing/2, cy-wing/3+(int)(2*Math.sin(time*.07)), wing);
        for (int i=0; i<9; i++) {
            int sx = (int)(cx+Math.cos(i*2.4+time*.01)*wing*.53);
            int sy = (int)(cy+Math.sin(i*2.4+time*.01)*height*.38);
            if (Math.sin(time*.09+i*4)>.35) diamond(g, sx, sy, color(i%2==0 ? "mana" : "gold"));
        }
        int tx = left+12, ty = top+Math.max(10,(height-(height>=135 ? 112 : 76))/2);
        int tw = body*54/100-14;
        g.pose().pushPose();
        g.pose().translate(tx, ty, 0);
        g.pose().scale(1.35f, 1.35f, 1);
        g.drawString(font, text("journal"), 0, 0, color("current"));
        g.pose().popPose();
        g.fill(tx, ty+18, tx+tw, ty+19, color("rim"));
        diamond(g, tx+tw-2, ty+18, color("gold"));
        var message = book.getBoolean("guided") ? text("greeting", PadHints.key("key.solarion.research"))
                : Component.translatable("message.solarion.guide");
        g.drawWordWrap(font, message, tx, ty+27, tw, color("paper"));
        if (height >= 135) {
            int line = top+height-21;
            int limit = book.getInt("cap");
            float progress = data.level() >= limit ? 1 : (float)(data.experience()%GrowthConfig.XP.get()) / GrowthConfig.XP.get();
            g.fill(tx, line, tx+tw, line+4, color("track"));
            g.fill(tx, line, tx+(int)(tw*progress), line+4, color("lavender"));
            diamond(g, tx+(int)(tw*progress), line+1, color("gold"));
            var next = data.level()>=limit ? text("max") : text("level", data.level()+1);
            fit(g, text("level_limit", data.level(), limit), tx, line-12, tw-font.width(next)-4, color("neighbor"));
            g.drawString(font, next, tx+tw-font.width(next), line-12, color("neighbor"));
        }
        int sy = top+height+6;
        int cell = (body-8)/3;
        var best = Anna.Wing.dominant(data);
        var bestName = text(best.name().toLowerCase(Locale.ROOT));
        var experience = data.level() >= book.getInt("cap") ? text("cap", data.level(), book.getInt("cap"), data.experience())
                : text("xp", data.experience(), (long)data.level()*GrowthConfig.XP.get());
        var values = List.of(text("total_xp", data.experience()), text("count_short", ids.size()), bestName);
        int bestIcon = switch (best) {
            case NATURE -> 8;
            case SPACE -> 9;
            case ORDER -> 10;
            case CHAOS -> 11;
            case NEUTRAL -> 13;
        };
        var hints = List.of(experience, text("count", ids.size(), book.getInt("goal")),
                text("history", history(data)));
        for (int i=0; i<3; i++) {
            int a = left+i*(cell+4);
            frame(g, a, sy, cell, 59, color("track"), color("chosenBase"), color("well"));
            icon(g, i==0 ? 10 : i==1 ? 3 : bestIcon, a+cell/2-8, sy+5, 16);
            var label = text(i==0 ? "total" : i==1 ? "recorded" : "dominant");
            g.drawCenteredString(font, label, a+cell/2, sy+25, color("neighbor"));
            var value = values.get(i);
            fit(g, value, a+Math.max(4,(cell-font.width(value))/2), sy+41, cell-8, color("current"));
            if (mx>=a && mx<a+cell && my>=sy && my<sy+59) tooltip = hints.get(i);
        }
    }

    private Component history(PlayerData data) {
        if (data.evolutions().isEmpty()) return text("none");
        var history = Component.empty();
        for (var step : data.evolutions()) {
            if (!history.getSiblings().isEmpty()) history.append(text("separator"));
            history.append(text("step", step.level(), text(step.affinity().name().toLowerCase(Locale.ROOT))));
        }
        return history;
    }

    private record Row(FormattedCharSequence line, int icon, int tint, int height) {}

    private void note(List<Row> rows, Component label, int glyph) {
        var parts = font.split(label, body-34);
        for (int i=0; i<parts.size(); i++) {
            boolean heading = glyph>=0;
            rows.add(new Row(parts.get(i), i==0 ? glyph : -1, color(heading ? "current" : "paper"),
                    heading ? 22 : i==parts.size()-1 ? 17 : 12));
        }
    }

    private void progress(GuiGraphics g, PlayerData data) {
        var rows = new ArrayList<Row>();
        if (Atlas.data.getBoolean("meadowFound")) note(rows,Atlas.text("visited"),17);
        if (Atlas.data.getBoolean("arrived")) note(rows,Atlas.text("complete"),17);
        if(Atlas.data.getBoolean("templeGoal")){
            var chart=Atlas.data;
            note(rows,!chart.getBoolean("templeVisited")?Atlas.text("temple_hint"):
                    chart.getInt("seals")==3?Atlas.text("temple_open"):Atlas.text("temple_seals",chart.getInt("seals")),17);
        }
        if(Atlas.data.getBoolean("templeVisited") && Atlas.data.getInt("seals")<3){
            var sc=LawTempleContent.CFG.spawner();
            if(!Atlas.data.getBoolean("law0"))note(rows,Atlas.text("law_west",Atlas.data.getInt("lawKills"),sc.combatKills()),-1);
            if(!Atlas.data.getBoolean("law1"))note(rows,Atlas.text("law_north",Atlas.data.getInt("lawRunes"),sc.runeOrder().size()),-1);
            if(!Atlas.data.getBoolean("law2"))note(rows,Atlas.text("law_east"),-1);
        }
        note(rows, text("cap", data.level(), book.getInt("cap"), data.experience()), 5);
        if (data.level() < book.getInt("cap"))
            note(rows, text("remaining", data.level()+1, Math.max(0L, (long)data.level()*GrowthConfig.XP.get()-data.experience())), -1);
        int milestone = Evolution.next(data, GrowthConfig.EVOLUTION.get());
        if (milestone <= book.getInt("cap"))
            note(rows, text(milestone <= data.level() ? "available" : "next_evolution", milestone), 2);
        if (book.contains("nextBoss")) {
            var boss = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse(book.getString("nextBoss")));
            if (boss != null) note(rows, text("unlock_cap", boss.getDescription(), book.getInt("nextCap")), 12);
            if (book.getString("nextBoss").equals("solarion:flower_guardian")) note(rows, text("summon"), -1);
        } else note(rows, text("unlocked"), 17);
        int goal = book.getInt("goal");
        note(rows, text("count", ids.size(), goal), 3);
        if (ids.stream().noneMatch(id -> id.startsWith("solarion:"))) note(rows, text("meadow"), -1);
        if (ids.isEmpty()) note(rows, text("empty", PadHints.key("key.solarion.research")), -1);
        else if (ids.size()<goal) note(rows, text("more", goal-ids.size()), -1);
        else note(rows, text(book.getBoolean("boss") ? "explore" : "boss"), -1);
        int count = 0;
        for (int i=rows.size()-1, height=0; i>=0 && (height+=rows.get(i).height())<=heightInside; i--) count++;
        scroll = Math.min(scroll, rows.size()-count);
        int rowY = top;

        for (int i=scroll; i<rows.size(); i++) {
            var row = rows.get(i);
            if (rowY+row.height()>top+heightInside) break;
            g.fill(left+9, rowY, left+10, rowY+row.height(), color("rim"));
            if (row.icon()>=0) {
                g.fillGradient(left+20, rowY, left+body-6, rowY+19, color("chosenBase"), color("well"));
                icon(g, row.icon(), left+1, rowY+2, 16);
            }
            g.drawString(font, row.line(), left+24, rowY+(row.height()>=22 ? 5 : 1), row.tint());
            rowY += row.height();
        }
        if (count<rows.size()) {
            int bar = top+scroll*(heightInside-18)/(rows.size()-count);
            g.fill(left+body-2, bar, left+body, bar+18, color("mana"));
        }
    }

    private void evolution(GuiGraphics g, PlayerData data) {
        boolean show = tab==2 && data!=null;
        parts.visible = confirm.visible = show;
        for (var choice : choices) choice.visible = show;
        if (!show) return;
        int milestone = Evolution.next(data, GrowthConfig.EVOLUTION.get());
        if (pending != null && pending.level()!=milestone) pending = null;
        boolean ready = milestone<=data.level();
        icon(g, 2, left, top, 16);
        fit(g, milestone>book.getInt("cap") ? text("unlocked") :
                text(ready ? "available" : "next_evolution", milestone), left+21, top+4, body-21, color("current"));
        fit(g, text("mix"), left, top+22, body, color("neighbor"));
        for (var button : choices) {
            button.active = ready;
            button.selected = pending != null && button.icon==8+pending.affinity().ordinal();
        }
        confirm.active = ready && pending != null;
        parts.active = !data.evolutions().isEmpty();
        parts.selected = EvolutionClient.visible(minecraft.player.getUUID());
        parts.setMessage(text(parts.selected ? "parts_on" : "parts_off"));
        if (pending != null) {
            var a = pending.affinity();
            fit(g, text("selection", text(a.name().toLowerCase(Locale.ROOT)), benefit(a)),
                    left, top+91, body, color("mana"));
        }
        int rows = Math.max(0, (heightInside-134)/17);
        var history = data.evolutions();
        scroll = Math.min(scroll, Math.max(0, history.size()-rows));
        for (int i=0; i<rows && i+scroll<history.size(); i++) {
            var step = history.get(history.size()-1-i-scroll);
            icon(g, 8+step.affinity().ordinal(), left, top+134+i*17, 14);
            fit(g, text("step", step.level(), text(step.affinity().name().toLowerCase(Locale.ROOT))),
                    left+20, top+137+i*17, body-20, color("neighbor"));
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        tooltip = null;
        chrome(g);
        var data = ClientPlayerData.current().orElse(null);
        updateTabs(data);
        if (data != null && minecraft.player != null) {
            header(g, data, mx, my);
            if (tab==0) cover(g, data, mx, my, minecraft.player.tickCount + partial);
            if (tab==5) progress(g, data);
        }
        navigation.render(g,tab==6,mx,my);
        growth.render(g, tab==1, data);
        evolution(g, data);
        craft.render(g, tab==4, mx, my);
        bestiary.render(g, tab==3, mx, my);
        abilities.render(g,tab==7);
        super.render(g, mx, my, partial);
        if (tooltip != null) g.renderTooltip(font, tooltip, mx, my);
    }
}
