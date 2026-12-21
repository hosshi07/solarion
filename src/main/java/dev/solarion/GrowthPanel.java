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
        for (var node : Node.values()) {
            boolean trunk = node == Node.TRUNK;
            int size = trunk ? w / 2 : w / 4 - 4;
            var button = new GuideButton(label(node), trunk ? 1 : 7 + node.ordinal(),
                    center(node)-size/2, y+(trunk ? 31 : 86), size, 20, b -> PlayerSync.learn(node));
            nodes.put(node, button);
            add.accept(button);
        }
        show(false);
    }

    private int row(Stat stat) { return y + 28 + step * stat.ordinal(); }
    private int center(Node node) {
        return x + (node == Node.TRUNK ? w / 2 : (2 * node.ordinal() - 1) * w / 8);
    }

    private Component label(Node node) {
        return text(node.name().toLowerCase(Locale.ROOT));
    }

    private void show(boolean visible) {
        allocate.visible = tree.visible = visible;
        allocate.active = passive;
        tree.active = !passive;
        allocate.selected = !passive;
        tree.selected = passive;
        stats.values().forEach(b -> b.visible = visible && !passive);
        nodes.values().forEach(b -> b.visible = visible && passive);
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
        boolean root = Node.TRUNK.owned(data);
        int line = root ? color("border") : color("track");
        g.vLine(center(Node.TRUNK), y + 50, y + 72, line);
        g.hLine(center(Node.NATURE), center(Node.CHAOS), y + 72, line);
        for (var node : Node.values()) {
            int cx = center(node);
            var button = nodes.get(node);
            boolean owned = node.owned(data);
            boolean unlocked = rules.unlocked(data, node);
            button.active = !owned && unlocked && data.points() >= rules.cost(node);
            if (node != Node.TRUNK) {
                g.vLine(cx, y + 72, y + 86, unlocked ? color("mana") : color("track"));
                g.drawCenteredString(font, text("rank", node.affinity.rank(data), rules.required()),
                        cx, y + 122, node.affinity.rank(data) >= rules.required() ? color("mana") : color("dim"));
            }
            var status = owned ? text("owned") : text("cost", rules.cost(node));
            int top = node == Node.TRUNK ? y + 54 : y + 109;
            g.fill(cx - font.width(status) / 2 - 2, top - 1,
                    cx + font.width(status) / 2 + 2, top + 10, color("panel"));
            g.drawCenteredString(font, status, cx, top, owned ? color("mana") : color("current"));
            Component reason = owned ? text("owned") : !unlocked
                    ? (!root ? text("need_trunk") : text("need_affinity", label(node), rules.required()))
                    : !button.active ? text("short", rules.cost(node) - data.points()) : text("placeholder");
            setHint(button, reason);
        }
        g.drawWordWrap(font, text("tree_hint", rules.required()), x, y + 139, w, color("neighbor"));
    }
}
