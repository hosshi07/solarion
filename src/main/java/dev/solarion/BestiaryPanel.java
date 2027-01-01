package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static dev.solarion.GuideButton.*;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;

final class BestiaryPanel extends JournalGrid<String> {
    private final int split;
    private final CompoundTag entries;
    private float rotation;
    private boolean dragging;
    private LivingEntity preview;
    private List<String> drops = List.of();

    BestiaryPanel(CompoundTag book, int x, int y, int w, int h, Consumer<net.minecraft.client.gui.components.AbstractWidget> add) {
        super(true,book,x,y,w,h,add);
        entries = book.getCompound("entries");
        split = x+w*59/100;
        list(false);
    }

    @Override List<String> available() { return entries.getAllKeys().stream().sorted().toList(); }
    @Override String displayName(String id){return new BestiaryFace(id).name().getString();}
    @Override int metric(String id,ViewPreferences.Order order){
        var entry=entries.getCompound(id);
        return switch(order){
            case LEVEL->-entry.getInt("enemyLevel");
            case LOW_LEVEL->entry.getInt("enemyLevel");
            case XP->-entry.getInt("defeatXp");
            default->0;
        };
    }
    @Override String id(String entry) { return entry; }
    @Override void bind(GuideButton button, String id) {
        if (button.face == null || !button.face.id.equals(id)) button.face = new BestiaryFace(id);
        button.setMessage(button.face.name());
    }

    boolean startDrag(double mx, double my) {
        dragging = selected != null && preview != null && mx>=split && mx<x+w && my>=y+26 && my<y+h;
        return dragging;
    }

    void stopDrag() { dragging = false; }

    boolean drag(double dx) {
        if (dragging) rotation += (float)dx*.025f;
        return dragging;
    }

    void scroll(int step) {
        if (selected == null) movePage(step);
        else scroll = Math.max(0, scroll+step*12);
    }

    @Override void opened(String id) {
        rotation = -.27f;
        drops = entries.getCompound(id).getList("drops", Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
        preview = new BestiaryFace(id).model();
    }

    void render(GuiGraphics g, boolean show, int mx, int my) {
        if (!detail(g,show)) return;
        var entry = entries.getCompound(selected);
        portrait(g);
        int width = split-x-8, col = width/2;
        fit(g, text("enemy_level", entry.getInt("enemyLevel")), x, y+27, width, color("gold"));
        fit(g, text("multipliers"), x, y+39, width, color("mana"));
        for (var a : PlayerData.Affinity.values()) {
            int i = a.ordinal(), left = x+i%2*col, top = y+52+i/2*21;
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
        g.drawString(mc.font, text("drops"), x, y+99, color("mana"));
        int columns = Math.max(1, width/21);
        int dropRows = (drops.size()+columns-1)/columns;
        var tip = mc.font.split(text("tip."+entry.getString("tactic")), width-10);
        var xp = mc.font.split(text("defeat_xp", entry.getInt("defeatXp")), width);
        int xpHeight = xp.size()*12 + 5;
        int extent = (drops.isEmpty() ? 14 : dropRows*21) + xpHeight + tip.size()*12 + 6;
        int height = h-113;
        scroll = Math.min(scroll, Math.max(0, extent-height+4));
        int top = y+113-scroll;
        ItemStack hover = ItemStack.EMPTY;
        String hovered = null;
        g.enableScissor(x, y+111, split-5, y+h);
        if (drops.isEmpty()) {
            g.drawString(mc.font, text("none"), x, top, color("dim"));
            top += 14;
        }
        for (int i=0; i<drops.size(); i++) {
            int left = x+i%columns*21, row = top+i/columns*21;
            if (row+20<y+111 || row>=y+h) continue;
            var stack = CraftPanel.stack(drops.get(i));
            frame(g, left, row, 20, 20, color("rim"), color("button"), color("well"));
            g.renderItem(stack, left+2, row+2);
            if (mx>=left && mx<left+20 && my>=row && my<row+20 && my>=y+111 && my<y+h) { hover = stack; hovered = drops.get(i); }
        }
        top += dropRows*21+5;
        for (var line : xp) {
            g.drawString(mc.font, line, x, top, color("gold"));
            top += 12;
        }
        top += 5;
        g.fill(x, top-2, split-9, top+tip.size()*12+2, color("well"));
        g.fill(x, top-2, x+1, top+tip.size()*12+2, color("lavender"));
        for (var line : tip) {
            g.drawString(mc.font, line, x+5, top, color("paper"));
            top += 12;
        }
        g.disableScissor();
        if (extent > height) {
            int offset = scroll*(height-10)/(extent-height+4);
            g.fill(split-7, y+113+offset, split-5, y+123+offset, color("mana"));
        }
        if (!hover.isEmpty()) {
            var lines = new java.util.ArrayList<>(net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc,hover));
            var rates = entry.getCompound("rates");
            if (rates.contains(hovered)) {
                var format = new java.text.DecimalFormat("0.####");
                double base = rates.getDouble(hovered);
                String large=Meadow.LARGE.getId().toString();
                boolean repeat=(entry.getBoolean("guardian") && hovered.equals(large))
                        || (entry.getBoolean("golem") && (hovered.equals(large) || hovered.equals(StoneCave.RADIANT_VIOLET_CORE.getId().toString())));
                lines.add(text(repeat?"repeat_rate":"rate",format.format(100*base)));
                double boost = Growth.Node.LOOT.fraction(ClientPlayerData.current().orElse(null));
                if (boost>0 && base<1 && entry.getCompound("boostable").getBoolean(hovered))
                    lines.add(text("boosted_rate",format.format(100*Math.min(1,base*(1+boost))))
                            .copy().withStyle(net.minecraft.ChatFormatting.GOLD));
            } else lines.add(text("conditional"));
            g.renderComponentTooltip(mc.font,lines,mx,my);
        }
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
        float[] fit = BestiaryFace.portraitFit(selected, preview);
        int scale = (int)Math.max(1, Math.min((height-42)/fit[1], (width-18)/fit[0]));
        int anchorY = base - Math.round(scale * fit[2]);
        preview.tickCount = mc.player.tickCount;
        g.enableScissor(left+2, top+2, left+width-2, base+7);
        try {
            InventoryScreen.renderEntityInInventory(g, cx, anchorY, scale,
                    new Quaternionf().rotateZ((float)Math.PI).rotateY(rotation), null, preview);
        } finally {
            g.disableScissor();
        }
    }
}
