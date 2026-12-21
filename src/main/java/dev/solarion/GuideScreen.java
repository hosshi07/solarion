package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.solarion.GuideData.DATA;

final class GuideScreen extends Screen {
    private static final List<String> TABS = List.of("growth", "evolution", "book", "craft", "progress");
    private final CompoundTag book;
    private final List<String> ids;
    private final List<Button> tabs = new ArrayList<>();
    private record Row(FormattedCharSequence text, Item icon, int color) {}
    private final List<Row> lines = new ArrayList<>();
    private Button back, next;
    private GrowthPanel growth;
    private static final int TOP = 58;
    private int x, y, w, h, page, scroll;
    private String tab = "home";

    GuideScreen(CompoundTag book) {
        super(text("home"));
        this.book = book;
        ids = book.getCompound("entries").getAllKeys().stream().sorted().toList();
    }

    static Component text(String key, Object... args) {
        return Component.translatable("guide.solarion." + key, args);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        w = Math.min(464, width - 12);
        h = Math.min(272, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2;
        tabs.clear();
        for (String name : TABS) {
            int top = y + TOP + tabs.size() * 24;
            tabs.add(addRenderableWidget(Button.builder(text(name), b -> {
                tab = name;
                page = scroll = 0;
            }).bounds(x + 8, top, 90, 20).build()));
        }
        growth = new GrowthPanel(x + 112, y + TOP, w - 121, h - TOP, this::addRenderableWidget);
        back = addRenderableWidget(Button.builder(text("back"), b -> { page--; scroll = 0; })
                .bounds(x + 110, y + h - 28, 46, 20).build());
        next = addRenderableWidget(Button.builder(text("next"), b -> { page++; scroll = 0; })
                .bounds(x + w - 54, y + h - 28, 46, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(x + 8, y + h - 28, 90, 20).build());
    }

    private void line(Component message) {
        line(message, null, 0xFFF4EFFF);
    }

    private void heading(Component title) {
        line(title, null, MagicClient.color("current"));
    }

    private void line(Component message, Item icon, int color) {
        var wrapped = font.split(message, w - 126 - (icon == null ? 0 : 21));
        for (var part : wrapped) {
            lines.add(new Row(part, icon, color));
            icon = null;
        }
    }

    private static Item item(String id) {
        return ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
    }

    private void research() {
        if (ids.isEmpty()) {
            line(text("empty", Component.keybind("key.solarion.research")));
            return;
        }
        String id = ids.get(page);
        var entry = book.getCompound("entries").getCompound(id);
        var type = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse(id));
        heading(type == null ? Component.literal(id) : type.getDescription());
        heading(text("multipliers"));
        var factors = Component.empty();
        for (var a : PlayerData.Affinity.values()) {
            factors.append(text(a.name().toLowerCase(Locale.ROOT)))
                    .append(text("factor", entry.getDouble(a.name())));
        }
        line(factors);
        var items = Component.empty();
        var drops = entry.getList("drops", Tag.TAG_STRING);
        for (int i = 0; i < drops.size(); i++) {
            if (i > 0) items.append(text("separator"));
            var drop = item(drops.getString(i));
            items.append(drop == null ? Component.literal(drops.getString(i)) : drop.getDescription());
        }
        heading(text("drops"));
        line(drops.isEmpty() ? text("none") : items);
        line(text("tip." + entry.getString("tactic")));
    }

    private void craft() {
        var recipe = DATA.recipes().get(page);
        var target = item(recipe.item());
        line(text("make", target.getDescription()), target, MagicClient.color("current"));
        boolean complete = true;
        for (var material : recipe.materials().entrySet()) {
            var ingredient = item(material.getKey());
            int have = minecraft.player.getInventory().countItem(ingredient);
            int missing = Math.max(0, material.getValue() - have);
            if (missing > 0) {
                complete = false;
                String key = ResourceLocation.tryParse(material.getKey()).getPath();
                line(text("missing", ingredient.getDescription(), missing), ingredient, MagicClient.color("mana"));
                line(text("source." + key));
            }
        }
        if (complete) line(text("ready"));
    }

    private void content() {
        lines.clear();
        var data = ClientPlayerData.current().orElse(null);
        if (data == null) return;
        switch (tab) {
            case "evolution" -> {
                if (data.evolutions().isEmpty()) line(text("no_evolution"));
                for (var step : data.evolutions()) line(text("step", step.level(),
                        Component.translatable("data.solarion." + step.affinity().name().toLowerCase(Locale.ROOT))));
            }
            case "book" -> research();
            case "craft" -> craft();
            case "progress" -> {
                int goal = book.getInt("goal");
                heading(text("count", ids.size(), goal));
                if (ids.stream().noneMatch(id -> id.startsWith("solarion:"))) line(text("meadow"));
                if (ids.isEmpty()) line(text("empty", Component.keybind("key.solarion.research")));
                else if (ids.size() < goal) line(text("more", goal - ids.size()));
                else line(text(book.getBoolean("boss") ? "explore" : "boss"));
            }
            default -> {
                if (!book.getBoolean("guided")) {
                    heading(Component.translatable("message.solarion.guide"));
                    return;
                }
                heading(text("xp", data.experience(), (long) data.level() * GrowthConfig.XP.get()));
                line(text("welcome", Component.keybind("key.solarion.research")));
                line(text("count", ids.size(), book.getInt("goal")));
            }
        }
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Math.max(0, scroll - (int) Math.signum(delta));
        return true;
    }

    private void header(GuiGraphics g, PlayerData data) {
        if (data == null || minecraft.player == null || ClientPlayerData.magic == null) return;
        var magic = ClientPlayerData.magic;
        var player = minecraft.player;
        var best = Anna.Wing.dominant(data);
        Component affinity = text(best.name().toLowerCase(Locale.ROOT));
        var history = Component.empty();
        boolean first = true;
        for (var step : data.evolutions()) {
            if (!first) history.append(text("separator"));
            first = false;
            history.append(text("step", step.level(), text(step.affinity().name().toLowerCase(Locale.ROOT))));
        }
        var top = text("summary", text("untitled"), data.level(), data.points());
        var bars = text("vitals", (int) Math.ceil(player.getHealth()), (int) player.getMaxHealth(),
                magic.mana(), magic.capacity(), affinity);
        var past = text("history", data.evolutions().isEmpty() ? text("none") : history);
        g.drawString(font, title, x + 10, y + 8, MagicClient.color("current"));
        fit(g, top, x + 104, y + 8, w - 112, MagicClient.color("current"));
        fit(g, bars, x + 10, y + 23, w - 18, MagicClient.color("mana"));
        fit(g, past, x + 10, y + 37, w - 18, MagicClient.color("neighbor"));
    }

    private void fit(GuiGraphics g, Component line, int left, int top, int width, int color) {
        if (font.width(line) <= width) g.drawString(font, line, left, top, color);
        else g.drawString(font, font.plainSubstrByWidth(line.getString(), width - 12)
                + text("ellipsis").getString(), left, top, color);
    }

    private void updateTabs(PlayerData data) {
        for (int i = 0; i < tabs.size(); i++) {
            var name = TABS.get(i);
            var button = tabs.get(i);
            boolean guided = book.getBoolean("guided");
            boolean locked = !guided || data == null || (name.equals("evolution")
                    && data.evolutions().isEmpty() && data.level() < GrowthConfig.EVOLUTION.get());
            button.active = !locked && !tab.equals(name);
            if (locked && button.getTooltip() == null) {
                var hint = guided ? text("unlock_evolution", GrowthConfig.EVOLUTION.get())
                        : Component.translatable("message.solarion.guide");
                button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(hint));
            } else if (!locked) button.setTooltip(null);
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.fill(x, y, x + w, y + h, MagicClient.color("panel"));
        g.fill(x, y, x + w, y + 2, MagicClient.color("border"));
        g.fill(x + 104, y + TOP - 3, x + 105, y + h - 8, MagicClient.color("track"));
        g.fill(x + 8, y + TOP - 7, x + w - 8, y + TOP - 6, MagicClient.color("track"));
        var data = ClientPlayerData.current().orElse(null);
        header(g, data);
        updateTabs(data);
        growth.render(g, tab.equals("growth"), data);
        if (tab.equals("growth")) {
            back.visible = next.visible = false;
            super.render(g, mx, my, partial);
            return;
        }
        g.drawString(font, tab.equals("home") ? text("overview") : text(tab), x + 112, y + TOP + 5, MagicClient.color("mana"));
        int pages = tab.equals("craft") ? DATA.recipes().size() : tab.equals("book") ? ids.size() : 0;
        page = Math.max(0, Math.min(page, pages - 1));
        back.visible = next.visible = pages > 1;
        back.active = page > 0;
        next.active = page + 1 < pages;
        if (pages > 1) g.drawCenteredString(font, text("page", page + 1, pages),
                x + (w + 104) / 2, y + h - 22, 0xFFD7C6FC);
        content();
        int spacing = 18;
        int visible = (h - TOP - 54) / spacing;
        scroll = Math.min(scroll, Math.max(0, lines.size() - visible));
        for (int i = 0; i < visible && i + scroll < lines.size(); i++) {
            var row = lines.get(i + scroll);
            int rowY = y + TOP + 24 + i * spacing;
            if (row.icon() != null) g.renderItem(row.icon().getDefaultInstance(), x + 112, rowY - 4);
            g.drawString(font, row.text(), x + (row.icon() == null ? 112 : 133), rowY, row.color());
        }
        if (lines.size() > visible) {
            int top = y + TOP + 24 + scroll * (visible * spacing - 12) / (lines.size() - visible);
            g.fill(x + w - 6, top, x + w - 4, top + 12, 0xFF82F3EB);
        }
        super.render(g, mx, my, partial);
    }
}
