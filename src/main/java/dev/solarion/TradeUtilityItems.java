package dev.solarion;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Five non-craftable utility items sold exclusively by the Trade Town Utilities merchant.
 * Zero crafting recipes and zero edits to Solarion's core storage/save/networking foundations.
 */
final class TradeUtilityItems {
    private TradeUtilityItems() {}

    // -----------------------------------------------------------------------
    // 1. Merchant Satchel (旅商の革袋) — Bundle-like 1x9 portable quick pouch
    // -----------------------------------------------------------------------
    static final class MerchantSatchelItem extends Item {
        static final String TAG_ITEMS = "SatchelItems";
        static final int SIZE = 9;

        MerchantSatchelItem(Properties props) {
            super(props);
        }

        private static boolean isNestedContainer(ItemStack stack) {
            if (stack.getItem() instanceof MerchantSatchelItem) return true;
            if (stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof ShulkerBoxBlock) return true;
            var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (key != null) {
                String path = key.getPath();
                if (path.equals("flower_box") || path.equals("white_box") || path.equals("purple_box")) return true;
            }
            return false;
        }

        static NonNullList<ItemStack> readContents(ItemStack satchel) {
            NonNullList<ItemStack> list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
            if (satchel.hasTag() && satchel.getTag().contains(TAG_ITEMS, Tag.TAG_LIST)) {
                ListTag items = satchel.getTag().getList(TAG_ITEMS, Tag.TAG_COMPOUND);
                for (int i = 0; i < items.size(); i++) {
                    CompoundTag entry = items.getCompound(i);
                    int slot = entry.getByte("Slot") & 255;
                    if (slot < SIZE) list.set(slot, ItemStack.of(entry));
                }
            }
            return list;
        }

        static void writeContents(ItemStack satchel, SimpleContainer container) {
            ListTag items = new ListTag();
            for (int i = 0; i < SIZE; i++) {
                ItemStack s = container.getItem(i);
                if (!s.isEmpty()) {
                    CompoundTag entry = new CompoundTag();
                    entry.putByte("Slot", (byte) i);
                    s.save(entry);
                    items.add(entry);
                }
            }
            satchel.getOrCreateTag().put(TAG_ITEMS, items);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                int lockedSlot = hand == InteractionHand.MAIN_HAND ? sp.getInventory().selected : -1;
                sp.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new SatchelMenu(id, inv, stack, lockedSlot, hand),
                        stack.getHoverName()));
                level.playSound(null, sp.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.8f, 1.15f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("tooltip.solarion.merchant_satchel").withStyle(ChatFormatting.GRAY));
            var list = readContents(stack);
            int used = 0;
            for (var s : list) {
                if (!s.isEmpty()) used++;
            }
            tip.add(Component.translatable("tooltip.solarion.merchant_satchel.slots", used, SIZE)
                    .withStyle(ChatFormatting.GOLD));
        }

        private static final class SatchelMenu extends ChestMenu {
            private final ItemStack satchel;
            private final SimpleContainer box;
            private final int lockedSlot;
            private final InteractionHand hand;

            SatchelMenu(int id, Inventory inv, ItemStack satchel, int lockedSlot, InteractionHand hand) {
                super(MenuType.GENERIC_9x1, id, inv, makeContainer(satchel), 1);
                this.satchel = satchel;
                this.box = (SimpleContainer) getContainer();
                this.lockedSlot = lockedSlot;
                this.hand = hand;
            }

            private static SimpleContainer makeContainer(ItemStack satchel) {
                SimpleContainer c = new SimpleContainer(SIZE) {
                    @Override
                    public boolean canPlaceItem(int index, ItemStack stack) {
                        return !isNestedContainer(stack);
                    }
                };
                var items = readContents(satchel);
                for (int i = 0; i < SIZE; i++) c.setItem(i, items.get(i));
                return c;
            }

            @Override
            public boolean stillValid(Player player) {
                return player.isAlive() && player.getItemInHand(hand) == satchel;
            }

            @Override
            public void clicked(int slotId, int button, ClickType type, Player player) {
                if (slotId >= 0 && slotId < slots.size()) {
                    Slot s = slots.get(slotId);
                    if (s.container == player.getInventory() && s.getContainerSlot() == lockedSlot && lockedSlot >= 0) {
                        return;
                    }
                    if (slotId < SIZE && isNestedContainer(getCarried())) {
                        return;
                    }
                }
                super.clicked(slotId, button, type, player);
                if (!player.level().isClientSide) {
                    writeContents(satchel, box);
                }
            }

            @Override
            public ItemStack quickMoveStack(Player player, int index) {
                if (index >= SIZE && isNestedContainer(slots.get(index).getItem())) {
                    return ItemStack.EMPTY;
                }
                ItemStack res = super.quickMoveStack(player, index);
                if (!player.level().isClientSide) {
                    writeContents(satchel, box);
                }
                return res;
            }

            @Override
            public void removed(Player player) {
                if (!player.level().isClientSide) {
                    writeContents(satchel, box);
                }
                super.removed(player);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 2. Wayfarer Lantern (常夜の携行灯) — Places floating spirit light orbs
    // -----------------------------------------------------------------------
    static final class WayfarerLanternItem extends Item {
        WayfarerLanternItem(Properties props) {
            super(props);
        }

        private boolean placeOrb(Level level, Player player, BlockPos pos) {
            if (!level.getBlockState(pos).canBeReplaced()) return false;
            if (!level.isClientSide) {
                level.setBlock(pos, TradeTownContent.SPIRIT_LIGHT.get().defaultBlockState(), 3);
                level.playSound(null, pos, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 0.75f, 1.35f);
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.END_ROD,
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
                }
            }
            player.getCooldowns().addCooldown(this, 12);
            return true;
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            var player = ctx.getPlayer();
            if (player == null) return InteractionResult.PASS;
            BlockPos target = ctx.getClickedPos().relative(ctx.getClickedFace());
            return placeOrb(ctx.getLevel(), player, target) ? InteractionResult.sidedSuccess(ctx.getLevel().isClientSide) : InteractionResult.PASS;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.pass(stack);
            Vec3 ahead = player.getEyePosition().add(player.getLookAngle().scale(2.0));
            BlockPos target = BlockPos.containing(ahead);
            return placeOrb(level, player, target)
                    ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
                    : InteractionResultHolder.pass(stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("tooltip.solarion.wayfarer_lantern").withStyle(ChatFormatting.GRAY));
        }
    }

    // -----------------------------------------------------------------------
    // 3. Town Compass (町の導き羅針盤) — Points & guides back to the Trade Town
    // -----------------------------------------------------------------------
    static final class TownCompassItem extends Item {
        TownCompassItem(Properties props) {
            super(props);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                if (level.dimension() != Level.OVERWORLD) {
                    sp.displayClientMessage(Component.translatable("message.solarion.town_compass.wrong_dim"), true);
                    return InteractionResultHolder.fail(stack);
                }
                BlockPos center = TradeTown.get(sp.serverLevel()).center();
                if (center == null) {
                    sp.displayClientMessage(Component.translatable("message.solarion.town_compass.searching"), true);
                    return InteractionResultHolder.fail(stack);
                }
                double dx = center.getX() + 0.5 - sp.getX();
                double dz = center.getZ() + 0.5 - sp.getZ();
                int dist = (int) Math.round(Math.hypot(dx, dz));
                sp.displayClientMessage(Component.translatable("message.solarion.town_compass.found",
                        center.getX(), center.getY(), center.getZ(), dist), true);
                Vec3 dir = new Vec3(dx, 0, dz).normalize();
                ServerLevel sl = sp.serverLevel();
                for (int i = 1; i <= 10; i++) {
                    Vec3 pt = sp.getEyePosition().add(dir.scale(i * 0.7)).add(0, -0.3, 0);
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pt.x, pt.y, pt.z, 2, 0.08, 0.08, 0.08, 0.01);
                }
                sl.playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.3f);
                sp.getCooldowns().addCooldown(this, 20);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("tooltip.solarion.town_compass").withStyle(ChatFormatting.GRAY));
        }
    }

    // -----------------------------------------------------------------------
    // 4. Miner Charm (採掘師の護符) — Temporary Haste II + Night Vision
    // -----------------------------------------------------------------------
    static final class MinerCharmItem extends Item {
        MinerCharmItem(Properties props) {
            super(props);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide) {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 3600, 1, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 3600, 0, false, true));
                player.getCooldowns().addCooldown(this, 1800);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                            player.getX(), player.getY() + 1.0, player.getZ(), 14, 0.4, 0.5, 0.4, 0.08);
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("tooltip.solarion.miner_charm").withStyle(ChatFormatting.GRAY));
        }
    }

    // -----------------------------------------------------------------------
    // 5. Collector Magnet (収集家の磁石) — Toggleable item & XP orb pull
    // -----------------------------------------------------------------------
    static final class CollectorMagnetItem extends Item {
        static final String TAG_ACTIVE = "Active";

        CollectorMagnetItem(Properties props) {
            super(props);
        }

        static boolean isActive(ItemStack stack) {
            return stack.hasTag() && stack.getTag().getBoolean(TAG_ACTIVE);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide) {
                boolean next = !isActive(stack);
                stack.getOrCreateTag().putBoolean(TAG_ACTIVE, next);
                player.displayClientMessage(Component.translatable(
                        next ? "message.solarion.collector_magnet.on" : "message.solarion.collector_magnet.off"), true);
                level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                        SoundSource.PLAYERS, 0.6f, next ? 1.45f : 0.75f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
            if (level.isClientSide || !isActive(stack) || !(entity instanceof Player player) || player.isSpectator()) return;
            if (player.tickCount % 4 != 0) return;

            AABB box = player.getBoundingBox().inflate(7.0);
            Vec3 target = player.position().add(0, 0.85, 0);
            for (var item : level.getEntitiesOfClass(ItemEntity.class, box, e -> e.isAlive() && !e.hasPickUpDelay())) {
                Vec3 pull = target.subtract(item.position());
                double dist = pull.length();
                if (dist > 0.25 && dist <= 7.5) {
                    item.setDeltaMovement(item.getDeltaMovement().add(pull.normalize().scale(0.18)));
                }
            }
            for (var orb : level.getEntitiesOfClass(ExperienceOrb.class, box, Entity::isAlive)) {
                Vec3 pull = target.subtract(orb.position());
                double dist = pull.length();
                if (dist > 0.25 && dist <= 7.5) {
                    orb.setDeltaMovement(orb.getDeltaMovement().add(pull.normalize().scale(0.22)));
                }
            }
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("tooltip.solarion.collector_magnet").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable(
                    isActive(stack) ? "tooltip.solarion.collector_magnet.on" : "tooltip.solarion.collector_magnet.off")
                    .withStyle(isActive(stack) ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
        }
    }
}
