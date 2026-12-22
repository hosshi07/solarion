package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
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
        if (mc.player != null && view.id().equals(mc.player.getUUID()) && view.duration() == 0) ray = false;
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

    static Form.View state() {
        var p = Minecraft.getInstance().player;
        return p == null ? null : VIEWS.get(p.getUUID());
    }

    static boolean raySelected() { return ray; }

    static Component label(int index) {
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
        if (!active() || Minecraft.getInstance().screen != null) return;
        e.setCanceled(true);
        if (e.getScrollDelta() != 0) ray = !ray;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void input(InputEvent.InteractionKeyMappingTriggered e) {
        if (!active() || Minecraft.getInstance().screen != null) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (!e.isPickBlock() && e.getHand() == InteractionHand.MAIN_HAND) PlayerSync.cast(ray);
    }
}
