package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.Locale;
import java.util.function.Consumer;

import static dev.solarion.Growth.*;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;

final class GrowthPanel {
    private final EnumMap<Stat, Button> stats = new EnumMap<>(Stat.class);
    private final EnumMap<Node, Button> nodes = new EnumMap<>(Node.class);
    private final java.util.Map<Button, Component> hints = new java.util.HashMap<>();
    private final GuideButton allocate, tree;
    private final int x, y, w, step;
    private boolean passive;
    private int group;
    private final GuideButton[] groups = new GuideButton[7];
    private final int cellHeight;

    GrowthPanel(int x, int y, int width, int height, Consumer<Button> add) {
        this.x = x;
        this.y = y;
        w = width;
        step = Math.min(29, (height - 32) / Stat.values().length);
        allocate = new GuideButton(text("allocate"), 1, x, y, w/2-2, 20, b -> passive = false);
        tree = new GuideButton(text("passives"), 8, x+w/2+2, y, w/2-2, 20, b -> passive = true);
        add.accept(allocate);
        add.accept(tree);
        for (var stat : Stat.values()) {
            var button = new GuideButton(text("plus"), 19, x+w-26, row(stat), 26, step-2,
                    b -> ClientPlayerData.current().ifPresent(d -> PlayerSync.allocate(stat, stat.rank(d))));
            button.compact = true;
            stats.put(stat, button);
            add.accept(button);
        }
        int[] icons = {3,7,11,9,6,10,8};
        for (int i=0; i<groups.length; i++) {
            int index = i;
            groups[i] = new GuideButton(text("group"+i),icons[i],x+i*w/7,y+24,w/7-3,21,b->group=index).small();
            add.accept(groups[i]);
        }
        cellHeight = Math.min(48,(height-64)/3);
        int[] slots = new int[groups.length];
        for (var node : Node.values()) {
            int slot = slots[node.group]++;
            int left = x+(slot%2)*(w/2+2);
            var button = new GuideButton(label(node), -1, left, y+62+(slot/2)*cellHeight, w/2-3,cellHeight-3,
                    b -> ClientPlayerData.current().ifPresent(d->PlayerSync.learn(node,node.rank(d))));
            button.compact = true;
            nodes.put(node,button);
            add.accept(button);
        }
        show(false);
    }

    private int row(Stat stat) { return y + 28 + step * stat.ordinal(); }
    private Component label(Node node) {
        return text(node.affinity == null ? "node."+node.name() : node.name().toLowerCase(Locale.ROOT));
    }

    private void show(boolean visible) {
        allocate.visible = tree.visible = visible;
        allocate.active = passive;
        tree.active = !passive;
        allocate.selected = !passive;
        tree.selected = passive;
        stats.values().forEach(b -> b.visible = visible && !passive);
        for (int i=0; i<groups.length; i++) {
            groups[i].visible = visible && passive;
            groups[i].selected = i==group;
        }
        nodes.forEach((node,b)->b.visible = visible && passive && node.group==group);
    }

    void render(GuiGraphics g, boolean visible, PlayerData data) {
        show(visible && data != null);
        if (!allocate.visible) return;
        var rules = GrowthConfig.rules();
        if (passive) renderTree(g, data, rules);
        else renderStats(g, data, rules);
    }

    private void renderStats(GuiGraphics g, PlayerData data, Rules rules) {
        var font = Minecraft.getInstance().font;
        for (var stat : Stat.values()) {
            int top = row(stat);
            var button = stats.get(stat);
            int rank = stat.rank(data);
            int cost = rules.cost(rank);
            boolean capped = rank >= rules.limit();
            button.active = !capped && data.points() >= cost;
            var name = text(stat.name().toLowerCase(Locale.ROOT));
            int baseline = top + (step - font.lineHeight) / 2 - 1;
            g.fill(x, top, x + w - 30, top + step - 2, color("row"));
            GuideButton.icon(g, 6 + stat.ordinal(), x+3, baseline-3, 14);
            g.drawString(font, name, x + 21, baseline, color("paper"));
            g.drawString(font, text("rank", rank, rules.limit()), x + w / 3, baseline, color("current"));
            var price = capped ? text("max") : text("cost", cost);
            int start = x + w/3 + 54, end = x + w - 82;
            if (end > start) {
                g.fill(start, baseline+2, end, baseline+6, color("track"));
                g.fill(start, baseline+2, start + (int)((end-start)*Math.min(1, rank/(double)rules.limit())), baseline+6, color("mana"));
            }
            g.drawString(font, price, x + w - 36 - font.width(price), baseline,
                    button.active ? color("mana") : color("dim"));
            Component effect = switch (stat) {
                case HP -> text("hp_effect", GrowthConfig.HP.get());
                case MP -> text("mp_effect", GrowthConfig.MP.get());
                default -> text("affinity_effect", name);
            };
            setHint(button, capped ? text("max") : !button.active ? text("short", cost - data.points()) : effect);
        }
    }

    private void setHint(Button button, Component message) {
        if (!message.equals(hints.put(button, message)))
            button.setTooltip(Tooltip.create(message));
    }

    private void renderTree(GuiGraphics g, PlayerData data, Rules rules) {
        var font = Minecraft.getInstance().font;
        var heading = text("group"+group);
        g.drawCenteredString(font,heading,x+w/2,y+49,color("current"));
        for (var node : Node.values()) {
            if (node.group!=group) continue;
            var button = (GuideButton)nodes.get(node);
            int rank = node.rank(data);
            boolean full = rank>=node.limit();
            boolean unlocked = rules.unlocked(data,node);
            int price = full ? 0 : rules.cost(node,rank);
            button.active = !full && unlocked && data.points()>=price;
            button.selected = full;
            int left = button.getX()+5, top = button.getY()+4, right = button.getX()+button.getWidth()-5;
            var cost = full ? text("max") : text("cost",price);
            int end = right-font.width(cost);
            Component effect = node.affinity==null ? text("effect."+node.name(),node.at(Math.min(3,rank+1)))
                    : text("placeholder");
            var info = label(node).copy().append("  ").append(text("rank",rank,node.limit()));
            if (rank>0 && node.affinity==null && node!=Node.FORECAST && node!=Node.VITALS)
                info.append("\n").append(text("effect."+node.name(),node.value(data)));
            if (!full || node.affinity!=null || node==Node.VITALS || node==Node.FORECAST)
                info.append("\n").append(node.affinity==null && !full ? text("next_rank",effect) : effect);
            if (!unlocked) info.append("\n").append(node == Node.VITALS ? text("need_scan")
                    : node.affinity.rank(data)<rules.required() ? text("need_affinity",label(node),rules.required()) : text("need_trunk"));
            else if (!full && !button.active) info.append("\n").append(text("short",price-data.points()));
            setHint(button,info);
            g.pose().pushPose();
            g.pose().translate(0,0,10);
            if (!unlocked) GuideButton.icon(g,12,left,top,10);
            int start = left+(unlocked?0:12);
            GuideButton.fit(g,label(node),start,top,end-start-3,color(unlocked?"paper":"dim"));
            g.drawString(font,cost,end,top,color(full?"current":button.active?"mana":"dim"));
            int bar = button.getY()+button.getHeight()-7;
            int length = (right-left+2)/node.limit();
            for (int i=0;i<node.limit();i++)
                g.fill(left+i*length,bar,left+(i+1)*length-2,bar+3,color(i<rank?"gold":"track"));
            if (cellHeight>=37) {
                var hint = node.affinity==null ? effect : text("rank",node.affinity.rank(data),rules.required());
                GuideButton.fit(g,hint,left,top+13,right-left,color("neighbor"));
            }
            g.pose().popPose();
        }
    }
}
