package dev.solarion;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class WhiteBox {
    record Rules(int durationTicks, double openRange) {
        Rules {
            if (durationTicks < 20 || openRange < 2.0) {
                throw new IllegalArgumentException("Invalid solarion-white-box.json");
            }
        }
    }

    static final Rules DATA = FormDefinitions.read("/solarion-white-box.json", Rules.class);

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, Solarion.ID);

    static final RegistryObject<Item> ITEM = ITEMS.register("white_box", WhiteBoxItem::new);
    static final RegistryObject<EntityType<WhiteBoxEntity>> ENTITY = ENTITIES.register("white_box", () ->
            EntityType.Builder.<WhiteBoxEntity>of(WhiteBoxEntity::new, MobCategory.MISC)
                    .sized(0.90f, 1.15f)
                    .clientTrackingRange(8)
                    .build("solarion:white_box"));
    static final RegistryObject<MenuType<WhiteBoxMenu>> MENU = MENUS.register("white_box", () ->
            new MenuType<>((id, inv) -> new WhiteBoxMenu(id, inv, null), FeatureFlags.DEFAULT_FLAGS));

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
    }

    private static void quick(PlayerInteractEvent e) {
        var p = e.getEntity();
        if (p.isSpectator() || !p.isShiftKeyDown() || e.getHand() != InteractionHand.MAIN_HAND) return;
        boolean main = p.getMainHandItem().is(ITEM.get());
        if (!main && !p.getOffhandItem().is(ITEM.get())) return;
        if (p instanceof ServerPlayer server && !Form.active(server)) {
            WhiteBoxMenu.deposit(server, main ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        }
        e.setCancellationResult(InteractionResult.sidedSuccess(p.level().isClientSide));
        e.setCanceled(true);
    }

    @SubscribeEvent public static void onBlock(PlayerInteractEvent.RightClickBlock e) { quick(e); }
    @SubscribeEvent public static void onAir(PlayerInteractEvent.RightClickItem e) { quick(e); }

    static final class WhiteBoxItem extends Item {
        WhiteBoxItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("white_box.solarion.place", DATA.durationTicks() / 20));
            lines.add(Component.translatable("white_box.solarion.quick"));
        }

        @Override public InteractionResult useOn(UseOnContext ctx) {
            var level = ctx.getLevel();
            var pos = ctx.getClickedPos().relative(ctx.getClickedFace());
            Player player = ctx.getPlayer();
            if (player == null || player.isSpectator() || player.isShiftKeyDown() || !level.isInWorldBounds(pos)
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                return InteractionResult.FAIL;
            }
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            if (Form.active(p) || !level.mayInteract(p, pos)) return InteractionResult.FAIL;
            var box = ENTITY.get().create(level);
            if (box == null) return InteractionResult.FAIL;
            box.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
            if (!box.inRange(p) || !level.noCollision(box) || !level.getWorldBorder().isWithinBounds(box.getBoundingBox())) {
                return InteractionResult.FAIL;
            }
            return box.place(p) ? InteractionResult.CONSUME : InteractionResult.FAIL;
        }
    }
}
