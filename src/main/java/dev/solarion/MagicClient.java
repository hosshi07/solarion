package dev.solarion;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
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
    static final KeyMapping LIGHT=key("sub_light",SubModules.DATA.lightKey());
    static final KeyMapping BOOST=key("sub_boost",SubModules.DATA.boostKey());
    static final KeyMapping DIVE=key("sub_dive",SubmarineRules.DATA.diveKey());
    static final KeyMapping HOLD=key("sub_cargo",SubmarineRules.DATA.cargoKey());
    static final KeyMapping BENCH=key("sub_craft",SubmarineRules.DATA.craftKey());
    static final KeyMapping NEXT = key("next", GLFW.GLFW_KEY_R);
    private static final KeyMapping PREVIOUS = key("previous", GLFW.GLFW_KEY_UNKNOWN);
    static final KeyMapping REFILL = key("form_refill", GLFW.GLFW_KEY_B);
    static final KeyMapping DISMISS = key("dismiss", GLFW.GLFW_KEY_K);
    static final KeyMapping END_FORM = key("form_end", GLFW.GLFW_KEY_X);
    static final KeyMapping MAP = key("map", GLFW.GLFW_KEY_M);
    static final KeyMapping GUIDE = key("guide", GLFW.GLFW_KEY_G);
    private static final KeyMapping RESEARCH = key("research", GLFW.GLFW_KEY_V);
    private static boolean researchDown, refillDown;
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
        event.registerEntityRenderer(Magic.SHIP.get(),SubmarineRenderer::new);
        event.registerEntityRenderer(Magic.ANNA.get(), AnnaRenderer::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(LIGHT);
        event.register(BOOST);
        event.register(DIVE);
        event.register(HOLD);
        event.register(BENCH);
        event.register(MAP);
        event.register(GUIDE);
        event.register(RESEARCH);
        MinecraftForge.EVENT_BUS.addListener(MagicClient::inventory);
        MinecraftForge.EVENT_BUS.addListener(MagicClient::menuKey);
        MinecraftForge.EVENT_BUS.addListener(MagicClient::menuMouse);
        MinecraftForge.EVENT_BUS.addListener(MagicClient::use);
        event.register(NEXT);
        event.register(PREVIOUS);
        event.register(REFILL);
        event.register(END_FORM);
        event.register(DISMISS);
        MinecraftForge.EVENT_BUS.addListener(MagicClient::tick);
    }

    private static void menuKey(ScreenEvent.KeyPressed.Pre event) {
        if (switchMenu(event.getScreen(),key->key.matches(event.getKeyCode(),event.getScanCode()))) event.setCanceled(true);
    }

    private static void menuMouse(ScreenEvent.MouseButtonPressed.Pre event) {
        if (switchMenu(event.getScreen(),key->key.matchesMouse(event.getButton()))) event.setCanceled(true);
    }

    static boolean switchMenu(net.minecraft.client.gui.screens.Screen screen,java.util.function.Predicate<KeyMapping> match) {
        var mc=Minecraft.getInstance();
        boolean inventory=screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen;
        if (!inventory && !(screen instanceof GuideScreen) && !(screen instanceof AtlasScreen)) return false;
        if (mc.player==null || mc.player.isSpectator() || !mc.player.containerMenu.getCarried().isEmpty()) return false;
        if (screen.children().stream().anyMatch(child->child instanceof net.minecraft.client.gui.components.EditBox box
                && box.canConsumeInput())) return false;
        if (match.test(mc.options.keyInventory)) {
            if (inventory) return false;
            mc.setScreen(new InventoryScreen(mc.player));
        } else if (match.test(MAP)) {
            if (inventory) screen.onClose();
            mc.setScreen(screen instanceof AtlasScreen?null:new AtlasScreen());
        } else if (match.test(GUIDE)) {
            screen.onClose();
            if (!(screen instanceof GuideScreen)) PlayerSync.request(Guide.Action.OPEN);
        } else return false;
        return true;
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
        event.addListener(new GuideButton(Component.translatable("guide.solarion.home"), creative ? -1 : -2, x, y, width, 19, button -> {
            var player = Minecraft.getInstance().player;
            if (player == null || !player.containerMenu.getCarried().isEmpty()) return;
            screen.onClose();
            PlayerSync.request(Guide.Action.OPEN);
        }));
    }

    private static void use(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (event.isAttack() && mc.player!=null && !FormClient.active() && mc.screen==null
                && mc.player.getMainHandItem().is(WorldLibraryWeapons.ZAPINATOR.get())) {
            event.setCanceled(true);
            event.setSwingHand(false);
            WorldLibraryWeaponsClient.requestShot();
            return;
        }
        if (event.isAttack() && mc.player!=null && !FormClient.active() && mc.screen==null
                && mc.player.getMainHandItem().is(WorldLibraryArsenal.ASTROLABE_STAFF.get())) {
            event.setCanceled(true);
            event.setSwingHand(true);
            PlayerSync.slash();
            return;
        }
        if (event.isAttack() && mc.player!=null && !FormClient.active() && mc.screen==null
                && (mc.player.getMainHandItem().is(Meadow.BLADE.get())
                    || CastleRewards.isCustomSwing(mc.player.getMainHandItem())
                    || SpellWand.normal(mc.player))) {
            event.setCanceled(true);
            event.setSwingHand(true);
            if(SpellWand.normal(mc.player)) {
                PlayerSync.attackSpell();
                if (mc.player.getMainHandItem().is(CastleMobs.AGRA_STAFF.get())) {
                    CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_STAFF_CAST, 9);
                }
            } else {
                if (mc.player.getMainHandItem().is(CastleMobs.GUAPAL_SCYTHE.get())) {
                    CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_SCYTHE_CLEAVE, 9);
                } else if (mc.player.getMainHandItem().is(CastleMobs.DEMON_HEART_GREATSWORD.get())) {
                    CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_SWORD_SLAM, 14);
                } else if (mc.player.getMainHandItem().is(CastleMobs.CRIMSON_WING_FAN.get())) {
                    CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_FAN_SWEEP, 8);
                } else if (mc.player.getMainHandItem().is(StoneCave.CRYSTAL_GOLEM_GAUNTLET.get())) {
                    CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_GAUNTLET_PUNCH, 10);
                }
                PlayerSync.slash();
            }
            mc.player.resetAttackStrengthTicker();
            return;
        }
        if (!event.isUseItem() || FormClient.active() || MarkingClient.target() != null || mc.player == null || mc.level == null || mc.screen != null) return;
        var player = mc.player;
        if(player.isHolding(Castle.INVITATION.get())) return;
        if(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                && SummonOrders.handles(player,hit.getEntity()))return;
        var nearby = player.getBoundingBox().inflate(MagicConfig.REACH.get());
        if (mc.level.getEntitiesOfClass(Anna.class, nearby, anna -> anna.lookingAt(player)).isEmpty()) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) PlayerSync.request(Guide.Action.TALK);
    }

    static void scan(Minecraft mc){
        CombatHud.scan();
        mc.player.playSound(Content.sound("scan"), MagicConfig.EFFECT_VOLUME.get().floatValue(), 1);
        PlayerSync.request(Guide.Action.RESEARCH);
    }

    private static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        boolean inGame = mc.screen == null && mc.player != null;
        boolean lamp=LIGHT.consumeClick(), dash=BOOST.consumeClick();
        boolean hold=HOLD.consumeClick(), bench=BENCH.consumeClick();
        if (mc.player!=null && mc.player.getVehicle() instanceof Submarine sub) {
            int keys=0;
            if (inGame) {
                if (mc.options.keyUp.isDown()) keys|=SubmarineRules.FORWARD;
                if (mc.options.keyDown.isDown()) keys|=SubmarineRules.BACK;
                if (mc.options.keyLeft.isDown()) keys|=SubmarineRules.LEFT;
                if (mc.options.keyRight.isDown()) keys|=SubmarineRules.RIGHT;
                if (mc.options.keyJump.isDown()) keys|=SubmarineRules.RISE;
                if (DIVE.isDown()) keys|=SubmarineRules.DIVE;
                if (lamp) keys|=SubModules.TOGGLE;
                if (dash) keys|=SubModules.DASH;
                if (hold) keys|=SubmarineRules.CARGO;
                if (bench) keys|=SubmarineRules.CRAFT;
            }
            if (sub.getFirstPassenger()==mc.player || hold || bench) PlayerSync.helm(sub.getId(),keys);
        }
        EffectHud.update(mc.player);
        Atlas.tick(mc);
        while (MAP.consumeClick()) if (mc.screen==null && mc.player!=null) mc.setScreen(new AtlasScreen());
        while (GUIDE.consumeClick()) if (inGame) PlayerSync.request(Guide.Action.OPEN);
        while (RESEARCH.consumeClick()) if (inGame && !researchDown) {
            researchDown=true;
            scan(mc);
        }
        researchDown=inGame && RESEARCH.isDown();
        boolean enabled = inGame && !FormClient.active() && Magic.holding(mc.player);
        boolean form=mc.screen==null && FormClient.active();
        while (NEXT.consumeClick()) {if(form) FormClient.cycle(1);else if(enabled) PlayerSync.cycle(false);}
        while (PREVIOUS.consumeClick()) {if(form) FormClient.cycle(-1);else if(enabled) PlayerSync.cycle(true);}
        while(REFILL.consumeClick()) if(form && !refillDown) {
            refillDown=true;
            FormClient.request(Form.REFILL);
        }
        refillDown=form && REFILL.isDown();
        while(DISMISS.consumeClick()) if(inGame && !FormClient.active()) PlayerSync.dismiss(mc.player);
        while(END_FORM.consumeClick()) if(form) FormClient.request(Form.END);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), "deep_pressure", PressureHud::draw);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "submarine_console", SubmarineHud::draw);
        event.registerAbove(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), "atlas", Atlas::mini);
        event.registerAbove(VanillaGuiOverlay.POTION_ICONS.id(), "status_effects", EffectHud::draw);
        event.registerAbove(VanillaGuiOverlay.PLAYER_HEALTH.id(), "vitality", CombatHud::health);
        event.registerAbove(VanillaGuiOverlay.FOOD_LEVEL.id(), "mana", CombatHud::mana);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "spirit_bar", CombatHud::spiritBar);
        event.registerAbove(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), "marked_enemy", MarkingClient::draw);
        event.registerBelow(VanillaGuiOverlay.CHAT_PANEL.id(), "butterfly_wand", CombatHud::abilities);
    }

    static int color(String key) {
        return Integer.parseUnsignedInt(HUD.getProperty(key), 16);
    }

    static int setting(String key) { return Integer.parseInt(HUD.getProperty(key)); }
}
