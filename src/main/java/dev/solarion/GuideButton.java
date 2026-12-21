package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import static dev.solarion.MagicClient.color;

/** Shared cut-corner controls. Keep translated names even on icon-only buttons for narration. */
final class GuideButton extends Button {
    private static final ResourceLocation SIGILS = Meadow.id("textures/gui/sigils.png");
    private static final ResourceLocation ANNA = Meadow.id("textures/gui/anna.png");
    static final ResourceLocation GLADE = Meadow.id("textures/gui/glade.png");
    static final ResourceLocation SEAL = Meadow.id("textures/gui/seal.png");
    static final ResourceLocation JEWEL = Meadow.id("textures/gui/jewel.png");
    static final ResourceLocation MEADOW = Meadow.id("textures/gui/meadow.png");
    static final ResourceLocation CORNERS = Meadow.id("textures/gui/corners.png");
    int icon;
    boolean selected, compact, navigation;
    ItemStack stack = ItemStack.EMPTY;
    private Component hint;

    GuideButton(Component label, int icon, int x, int y, int w, int h, OnPress press) {
        super(x, y, w, h, label, press, DEFAULT_NARRATION);
        this.icon = icon;
    }

    GuideButton small() {
        compact = true;
        hint(getMessage());
        return this;
    }

    void hint(Component value) {
        if (!java.util.Objects.equals(hint, value)) {
            hint = value;
            setTooltip(value == null ? null : Tooltip.create(value));
        }
    }

    static void icon(GuiGraphics g, int index, int x, int y, int size) {
        if (index < 0) return;
        g.blit(SIGILS, x, y, size, size, index % 8 * 16f, index / 8 * 16f, 16, 16, 128, 48);
    }

    static void anna(GuiGraphics g, int x, int y, int width) {
        var wing = ClientPlayerData.current().map(Anna.Wing::dominant).orElse(Anna.Wing.NEUTRAL);
        g.blit(ANNA, x, y, width, width * 2 / 3, 0f, wing.ordinal()*64f, 96, 64, 96, 320);
    }

    static void diamond(GuiGraphics g, int x, int y, int c) {
        g.fill(x-1, y-1, x+2, y+2, c);
        g.fill(x - 2, y, x + 3, y + 1, c);
        g.fill(x, y - 2, x + 1, y + 3, c);
        g.fill(x, y, x + 1, y + 1, 0xfffff4cf);
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h, int edge, int top, int bottom) {
        g.fill(x + 3, y, x + w - 3, y + h, edge);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, edge);
        g.fill(x, y + 3, x + w, y + h - 3, edge);
        g.fillGradient(x + 1, y + 3, x + w - 1, y + h - 3, top, bottom);
        g.fill(x + 3, y + 1, x + w - 3, y + 3, top);
        g.fill(x + 3, y + h - 3, x + w - 3, y + h - 1, bottom);
    }

    static void fit(GuiGraphics g, Component label, int x, int y, int width, int tint) {
        var font = Minecraft.getInstance().font;
        if (font.width(label) <= width) g.drawString(font, label, x, y, tint);
        else g.drawString(font, font.plainSubstrByWidth(label.getString(), width - 10)
                + GuideScreen.text("ellipsis").getString(), x, y, tint);
    }

    @Override public void renderWidget(GuiGraphics g, int mx, int my, float partial) {
        var font = Minecraft.getInstance().font;
        boolean hover = active && (isHovered() || (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()));
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        int edge = color(selected ? "gold" : hover ? "mana" : active ? "rim" : "track");
        int top = color(selected ? "chosen" : hover ? "hover" : active ? "button" : "well");
        int bottom = color(selected ? "chosenBase" : hover ? "button" : "well");
        frame(g, x, y, w, h, edge, top, bottom);
        int size = Math.min(16, h - 4);
        int tint = color(hover ? "mana" : selected ? "current" : active ? "paper" : "dim");
        int cy = y + h / 2;
        if (selected && navigation) {
            g.fill(x+1, y+4, x+3, y+h-4, color("gold"));
            if (!compact && font.width(getMessage()) < w-42) diamond(g, x+w-10, cy, color("gold"));
        }
        if (navigation && !compact) {
            g.fill(x+26, y+5, x+27, y+h-5, color(selected ? "rim" : "track"));
        }
        if (!stack.isEmpty()) {
            g.renderItem(stack, x + (w - 16)/2, cy - 8);
            return;
        }
        int pad = icon == -2 ? 22 : icon < 0 ? 0 : size + (navigation ? 10 : 4);
        int left = navigation ? x + 6 : Math.max(x + 3, x + (w - font.width(getMessage()) - pad)/2);
        if (compact) left = x + (w-size)/2;
        if (icon == -2) anna(g, left - 2, cy - 7, 21);
        else icon(g, icon, left, cy - size/2, size);
        if (!compact) fit(g, getMessage(), left + pad, cy - 4,
                x + w - left - pad - 3, tint);
    }
}
