package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
public final class FormClient {
    private static final Map<UUID, Form.View> VIEWS = new HashMap<>();
    private static boolean ray;
    private static SpiritModel model;

    static void receive(Form.View view) {
        var mc = Minecraft.getInstance();
        if (view.duration() > 0) VIEWS.put(view.id(), view);
        else VIEWS.remove(view.id());
        if (mc.player != null && view.id().equals(mc.player.getUUID())) {
            if (view.duration() == 0) {
                ray = false;
                if (mc.screen instanceof Slots) mc.setScreen(null);
            } else if (mc.screen instanceof AbstractContainerScreen<?> || mc.screen instanceof GuideScreen) {
                mc.player.closeContainer();
            }
        }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        VIEWS.clear();
        ray = false;
    }

    static boolean transformed(UUID id) { return VIEWS.containsKey(id); }

    static boolean active() {
        var p = Minecraft.getInstance().player;
        return p != null && VIEWS.containsKey(p.getUUID());
    }

    @SubscribeEvent
    public static void player(RenderPlayerEvent.Pre e) {
        var p = e.getEntity();
        if (!VIEWS.containsKey(p.getUUID())) return;
        e.setCanceled(true);
        if (p.isInvisibleTo(Minecraft.getInstance().player)) return;
        if (model == null) model = new SpiritModel();
        model.render(e);
    }

    @SubscribeEvent public static void hands(RenderHandEvent e) {
        if (active()) e.setCanceled(true);
    }

    @SubscribeEvent public static void hud(RenderGuiOverlayEvent.Pre e) {
        if (!active()) return;
        if (e.getOverlay() == VanillaGuiOverlay.ITEM_NAME.type()) e.setCanceled(true);
        if (e.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        e.setCanceled(true);
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        var g = e.getGuiGraphics();
        var state = VIEWS.get(mc.player.getUUID());
        long now = mc.level.getGameTime();
        int x = g.guiWidth() / 2;
        int y = g.guiHeight() - 22;
        g.fill(x - 92, y, x + 92, y + 22, 0xe50a1527);
        int bar = Math.round(184f * Math.max(0, Math.min(state.end() - now, state.duration())) / state.duration());
        g.fill(x - 92, y, x - 92 + bar, y + 2, 0xff67ebcd);
        for (int i = 0; i < 2; i++) {
            boolean beam = i == 1;
            int center = x - 46 + 92 * i;
            boolean selected = beam == ray;
            long wait = (beam ? state.rayReady() : state.clawReady()) - now;
            if (selected) g.fill(center - 44, y + 4, center + 44, y + 20, 0xff30536a);
            if (wait > 0) g.fill(center - 44, y + 18, center + 44, y + 20, 0xffe6807a);
            g.drawCenteredString(mc.font, label(i), center, y + 8, selected ? 0xffdc82 : 0xa8bdd2);
        }
        var magic = ClientPlayerData.magic;
        if (magic != null) {
            var line = Component.translatable("form.solarion.status", Math.max(0, state.end() - now + 19) / 20,
                    magic.mana(), magic.capacity());
            g.fill(5, 5, 15 + mc.font.width(line), 22, 0xda0a1527);
            g.drawString(mc.font, line, 10, 10, 0x92ffdf);
        }
    }

    private static Component label(int index) {
        return Component.translatable(index == 0 ? "form.solarion.claw" : "form.solarion.ray",
                Minecraft.getInstance().options.keyHotbarSlots[index].getTranslatedKeyMessage());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.START || mc.level == null) return;
        // Only the server ends a form. Local clocks can drift during lag.
        if (!active()) {
            ray = false;
            if (mc.screen instanceof Slots) mc.setScreen(null);
            return;
        }
        if (mc.screen != null) return;
        var keys = mc.options;
        for (int i = 0; i < keys.keyHotbarSlots.length; i++) {
            while (keys.keyHotbarSlots[i].consumeClick()) if (i < 2) ray = i == 1;
        }
        while (keys.keySwapOffhand.consumeClick()) {}
        while (keys.keyDrop.consumeClick()) {}
    }

    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent e) {
        if (!active()) return;
        e.setCanceled(true);
        if (e.getScrollDelta() != 0) ray = !ray;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void input(InputEvent.InteractionKeyMappingTriggered e) {
        if (!active()) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (!e.isPickBlock() && e.getHand() == InteractionHand.MAIN_HAND) PlayerSync.cast(ray);
    }

    @SubscribeEvent public static void screen(ScreenEvent.Opening e) {
        if (active() && (e.getNewScreen() instanceof AbstractContainerScreen<?> || e.getNewScreen() instanceof GuideScreen))
            e.setNewScreen(new Slots());
    }

    private static class Slots extends Screen {
        Slots() { super(Component.translatable("form.solarion.title")); }
        @Override public boolean isPauseScreen() { return false; }

        @Override public boolean keyPressed(int key, int scan, int modifiers) {
            if (minecraft.options.keyInventory.matches(key, scan)) {
                onClose();
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override public void onClose() {
            minecraft.player.closeContainer();
        }

        @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            renderBackground(g);
            int x = width / 2, y = height / 2;
            g.fill(x - 132, y - 60, x + 132, y + 60, 0xf00a1527);
            g.fill(x - 132, y - 60, x + 132, y - 58, 0xff67ebcd);
            g.drawCenteredString(font, title, x, y - 48, 0xffdc82);
            ClientPlayerData.current().ifPresent(data -> {
                for (int i = 0; i < 2; i++) {
                    int top = y - 30 + i * 27;
                    var skill = FormConfig.skill(i == 1, data);
                    g.fill(x - 122, top, x + 122, top + 24, ray == (i == 1) ? 0xff30536a : 0xff17273e);
                    g.drawString(font, label(i), x - 116, top + 8, 0xffdc82);
                    var stats = Component.translatable(i == 0 ? "form.solarion.nature" : "form.solarion.order",
                            skill.mana(), skill.delay());
                    g.drawString(font, stats, x + 116 - font.width(stats), top + 8, 0x92ffdf);
                }
            });
            g.drawCenteredString(font, Component.translatable("form.solarion.help"), x, y + 36, 0xffffff);
        }
    }
}
