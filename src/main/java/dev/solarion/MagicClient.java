package dev.solarion;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Properties;

@Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MagicClient {
    private static final KeyMapping NEXT = key("next", GLFW.GLFW_KEY_R);
    private static final KeyMapping PREVIOUS = key("previous", GLFW.GLFW_KEY_UNKNOWN);
    private static final KeyMapping GUIDE = key("guide", GLFW.GLFW_KEY_G);
    private static final KeyMapping RESEARCH = key("research", GLFW.GLFW_KEY_V);
    private static final Properties HUD = new Properties();

    static {
        try (var in = MagicClient.class.getResourceAsStream("/solarion-hud.properties")) {
            HUD.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.solarion." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, code, "key.categories.solarion");
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Magic.ANNA.get(), AnnaRenderer::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(GUIDE);
        event.register(RESEARCH);
        MinecraftForge.EVENT_BUS.addListener(MagicClient::inventory);
        MinecraftForge.EVENT_BUS.addListener(MagicClient::use);
        event.register(NEXT);
        event.register(PREVIOUS);
        MinecraftForge.EVENT_BUS.addListener(MagicClient::tick);
    }

    private static void inventory(ScreenEvent.Init.Post event) {
        var screen = event.getScreen();
        if (!(screen instanceof InventoryScreen) && !(screen instanceof CreativeModeInventoryScreen)) return;
        boolean creative = screen instanceof CreativeModeInventoryScreen;
        int width = creative ? 54 : 80;
        int x = creative ? ((CreativeModeInventoryScreen) screen).getGuiLeft() - width - 4
                : (screen.width - width) / 2;
        int y = creative ? ((CreativeModeInventoryScreen) screen).getGuiTop() + 8
                : ((InventoryScreen) screen).getGuiTop() - 23;
        event.addListener(Button.builder(Component.translatable("guide.solarion.home"), button -> {
            var player = Minecraft.getInstance().player;
            if (player == null || !player.containerMenu.getCarried().isEmpty()) return;
            screen.onClose();
            PlayerSync.request(Guide.Action.OPEN);
        }).bounds(x, y, width, 19).build());
    }

    private static void use(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (!event.isUseItem() || mc.player == null || mc.level == null || mc.screen != null) return;
        var player = mc.player;
        var nearby = player.getBoundingBox().inflate(MagicConfig.REACH.get());
        if (mc.level.getEntitiesOfClass(Anna.class, nearby, anna -> anna.lookingAt(player)).isEmpty()) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) PlayerSync.request(Guide.Action.TALK);
    }

    private static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        boolean inGame = !FormClient.active() && mc.screen == null && mc.player != null;
        while (GUIDE.consumeClick()) if (inGame) PlayerSync.request(Guide.Action.OPEN);
        while (RESEARCH.consumeClick()) if (inGame) PlayerSync.request(Guide.Action.RESEARCH);
        boolean enabled = inGame && Magic.holding(mc.player);
        while (NEXT.consumeClick()) if (enabled) PlayerSync.cycle(false);
        while (PREVIOUS.consumeClick()) if (enabled) PlayerSync.cycle(true);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("butterfly_wand", (gui, g, partial, width, height) -> draw(g, width));
    }

    static int color(String key) {
        return Integer.parseUnsignedInt(HUD.getProperty(key), 16);
    }

    private static void draw(GuiGraphics g, int width) {
        var mc = Minecraft.getInstance();
        if (FormClient.active() || mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
        var data = ClientPlayerData.magic;
        if (data == null || !Magic.holding(mc.player)) return;
        var font = mc.font;
        var current = data.selected().title();
        var left = Component.translatable("hud.solarion.previous", data.selected().cycle(true).title());
        var right = Component.translatable("hud.solarion.next", data.selected().cycle(false).title());
        var mana = Component.translatable("hud.solarion.mana", data.mana(), data.capacity());
        int side = Math.max(font.width(left), font.width(right));
        int w = Math.max(2 * side + font.width(current) + 32, font.width(mana) + 68);
        int x = Integer.parseInt(HUD.getProperty("x"));
        int y = Integer.parseInt(HUD.getProperty("y"));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        float scale = Math.min(1f, (float) (width - 2 * x) / w);
        g.pose().scale(scale, scale, 1);
        g.fill(0, 0, w, 32, color("background"));
        g.fill(0, 0, 2, 32, color("border"));
        g.drawString(font, left, 7, 5, color("neighbor"));
        g.drawCenteredString(font, current, w / 2, 5, color("current"));
        g.drawString(font, right, w - font.width(right) - 7, 5, color("neighbor"));
        g.drawString(font, mana, 7, 19, color("mana"));
        int start = 14 + font.width(mana);
        g.fill(start, 21, w - 7, 25, color("track"));
        g.fill(start, 21, start + Math.round((w - 7 - start) * (float) data.mana() / data.capacity()), 25, color("mana"));
        g.pose().popPose();
    }
}
