package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Quaternionf;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static dev.solarion.GuideButton.*;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;

final class BestiaryPanel {
    private final Minecraft mc = Minecraft.getInstance();
    private final int x, y, w, h, split;
    private final GuideButton prev, next;
    private final List<String> ids;
    private final CompoundTag entries;
    private int page, scroll, loaded = -1;
    private float rotation;
    private boolean dragging;
    private LivingEntity preview;
    private List<String> drops = List.of();

    BestiaryPanel(int x, int y, int w, int h, CompoundTag entries, Consumer<GuideButton> add) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.entries = entries;
        ids = entries.getAllKeys().stream().sorted().toList();
        split = x+w*59/100;
        prev = new GuideButton(text("back"), 14, x+w-94, y, 20, 20, b -> turn(-1)).small();
        next = new GuideButton(text("next"), 15, x+w-20, y, 20, 20, b -> turn(1)).small();
        add.accept(prev);
        add.accept(next);
    }

    void turn(int step) {
        page = Math.max(0, Math.min(ids.size()-1, page + step));
        scroll = 0;
    }

    boolean startDrag(double mx, double my) {
        dragging = preview != null && mx>=split && mx<x+w && my>=y+26 && my<y+h;
        return dragging;
    }

    void stopDrag() { dragging = false; }

    boolean drag(double dx) {
        if (dragging) rotation += (float)dx*.025f;
        return dragging;
    }

    void scroll(double mx, int step) {
        if (mx >= split) turn(step);
        else scroll = Math.max(0, scroll+step*12);
    }

    private void load(CompoundTag entry) {
        loaded = page;
        rotation = -.27f;
        drops = entry.getList("drops", Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
        preview = null;
        var type = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse(ids.get(page)));
        if (type == null) return;
        // A disposable client-side instance, never spawned or ticked in the world.
        try {
            if (type.create(mc.level) instanceof LivingEntity living) {
                living.yBodyRot = living.yBodyRotO = living.yHeadRot = living.yHeadRotO = 180;
                living.setYRot(180);
                living.yRotO = 180;
                preview = living;
            }
        } catch (RuntimeException ex) {
            Solarion.LOGGER.warn("Cannot preview {}", ids.get(page), ex);
        }
    }

    void render(GuiGraphics g, boolean show, int mx, int my) {
        prev.visible = next.visible = show && !ids.isEmpty();
        if (!show) return;
        if (ids.isEmpty()) {
            anna(g, x+w/2-36, y+13, 72);
            g.drawCenteredString(mc.font, text("book"), x+w/2, y+73, color("current"));
            g.drawWordWrap(mc.font, text("empty", Component.keybind("key.solarion.research")), x+16, y+96, w-32, color("paper"));
            return;
        }
        var entry = entries.getCompound(ids.get(page));
        if (loaded != page) load(entry);
        prev.active = page > 0;
        next.active = page < ids.size()-1;
        icon(g, 3, x, y+2, 16);
        fit(g, preview == null ? Component.literal(ids.get(page)) : preview.getType().getDescription(),
                x+21, y+6, w-118, color("current"));
        g.drawCenteredString(mc.font, text("page", page+1, ids.size()), x+w-47, y+6, color("paper"));
        portrait(g);
        int width = split-x-8, col = width/2;
        fit(g, text("multipliers"), x, y+28, width, color("mana"));
        for (var a : PlayerData.Affinity.values()) {
            int i = a.ordinal(), left = x+i%2*col, top = y+42+i/2*21;
            double factor = entry.getDouble(a.name());
            g.fill(left, top, left+col-3, top+19, color("well"));
            icon(g, 8+i, left+2, top+2, 14);
            var value = text("factor", factor);
            int end = left+col-5-mc.font.width(value);
            var name = text(a.name().toLowerCase(Locale.ROOT));
            if (mc.font.width(name)<=end-left-18)
                g.drawString(mc.font, name, left+18, top+5, color("paper"));
            else if (mx>=left && mx<left+col && my>=top && my<top+19)
                g.renderTooltip(mc.font, name, mx, my);
            g.drawString(mc.font, value, end, top+5, color(factor > 1 ? "current" : factor < 1 ? "lavender" : "dim"));
        }
        g.drawString(mc.font, text("drops"), x, y+89, color("mana"));
        int columns = Math.max(1, width/21);
        int dropRows = (drops.size()+columns-1)/columns;
        var tip = mc.font.split(text("tip."+entry.getString("tactic")), width-10);
        int extent = (drops.isEmpty() ? 14 : dropRows*21) + tip.size()*12 + 6;
        int height = h-103;
        scroll = Math.min(scroll, Math.max(0, extent-height+4));
        int top = y+103-scroll;
        ItemStack hover = ItemStack.EMPTY;
        g.enableScissor(x, y+101, split-5, y+h);
        if (drops.isEmpty()) {
            g.drawString(mc.font, text("none"), x, top, color("dim"));
            top += 14;
        }
        for (int i=0; i<drops.size(); i++) {
            int left = x+i%columns*21, row = top+i/columns*21;
            if (row+20<y+101 || row>=y+h) continue;
            var stack = CraftPanel.stack(drops.get(i));
            frame(g, left, row, 20, 20, color("rim"), color("button"), color("well"));
            g.renderItem(stack, left+2, row+2);
            if (mx>=left && mx<left+20 && my>=row && my<row+20 && my>=y+101 && my<y+h) hover = stack;
        }
        top += dropRows*21+5;
        g.fill(x, top-2, split-9, top+tip.size()*12+2, color("well"));
        g.fill(x, top-2, x+1, top+tip.size()*12+2, color("lavender"));
        for (var line : tip) {
            g.drawString(mc.font, line, x+5, top, color("paper"));
            top += 12;
        }
        g.disableScissor();
        if (extent > height) {
            int offset = scroll*(height-10)/(extent-height+4);
            g.fill(split-7, y+103+offset, split-5, y+113+offset, color("mana"));
        }
        if (!hover.isEmpty()) g.renderTooltip(mc.font, hover, mx, my);
    }

    private void portrait(GuiGraphics g) {
        int left = split, top = y+26, width = x+w-left, height = h-26;
        int cx = left+width/2, base = top+height-25;
        frame(g, left, top, width, height, color("rim"), color("well"), color("chosenBase"));
        g.blit(GLADE, left+2, top+2, width-4, height-4, 218f, 0f, 150, 112, 384, 112);
        g.fillGradient(left+2, top+2, left+width-2, top+height-2, 0x40161137, 0xA811102A);
        g.blit(SEAL, cx-width/3, base-6, (width/3)*2, 13, 0f, 0f, 72, 72, 72, 72);
        g.fill(left+2, base+8, left+width-2, top+height-2, color("well"));
        if (width >= 120) {
            icon(g, 14, left+6, base+10, 10);
            icon(g, 15, left+width-16, base+10, 10);
        }
        g.drawCenteredString(mc.font, text("rotate"), cx, base+11, color("neighbor"));
        if (preview == null) {
            g.drawCenteredString(mc.font, text("unavailable"), cx, top+height/2, color("dim"));
            return;
        }
        int scale = (int)Math.max(1, Math.min((height-38)/preview.getBbHeight(), (width-14)/(preview.getBbWidth()*1.45f)));
        preview.tickCount = mc.player.tickCount;
        g.enableScissor(left+2, top+2, left+width-2, base+7);
        try {
            InventoryScreen.renderEntityInInventory(g, cx, base, scale,
                    new Quaternionf().rotateZ((float)Math.PI).rotateY(rotation), null, preview);
        } finally {
            g.disableScissor();
        }
    }
}
