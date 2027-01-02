package dev.solarion;

import java.util.HashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class Progression {
    private static final String SPENT = "solarionSpentPoints";
    private static final String BASE = "solarionStartingRanks";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);

    static void register(IEventBus bus) {
        ITEMS.register("renewal_dew", Reset::new);
        Revival.register(ITEMS);
        ITEMS.register(bus);
    }

    // Older saves record only ranks. Price those once, then record actual purchases even across config changes.
    static long estimate(PlayerData data, PlayerData base, Growth.Rules rules) {
        long spent = 0;
        for (var stat : Growth.Stat.values()) {
            int rank = stat.rank(data);
            int start = Math.min(rank, stat.rank(base));
            if (stat == Growth.Stat.MP) spent += (long)(rank-start)*rules.low();
            else {
                for (int boundary : new int[]{rules.first(),rules.second(),rank}) {
                    int end = Math.min(boundary,rank);
                    if (end > start) {
                        spent += (long)(end-start)*rules.cost(stat,start);
                        start = end;
                    }
                }
            }
        }
        for (var node : Growth.Node.values())
            for (int i=0; i<node.rank(data); i++) spent += rules.cost(node,i);
        return spent;
    }

    static void migrate(ServerPlayer p, PlayerData data) {
        var tag = Solarion.persisted(p);
        if (tag.contains(BASE)) return;
        var base = Solarion.startingRanks();
        tag.put(BASE, base.save());
        tag.putLong(SPENT, estimate(data,base,GrowthConfig.rules()));
    }

    static void track(ServerPlayer p, PlayerData old, PlayerData next) {
        if (old.points() <= next.points()) return;
        migrate(p,old);
        var tag = Solarion.persisted(p);
        tag.putLong(SPENT, tag.getLong(SPENT) + old.points() - next.points());
    }

    static PlayerData refund(PlayerData d, PlayerData base, long spent) {
        if (spent <= 0 || spent > Integer.MAX_VALUE-d.points()) return d;
        var remaining = new HashMap<>(d.passives());
        for (var node : Growth.Node.values()) {
            remaining.remove(node.id);
            remaining.remove(node.disabledKey);
        }
        return new PlayerData(d.level(),d.experience(),d.points()+(int)spent,
                Math.min(d.hp(),base.hp()),Math.min(d.mp(),base.mp()),
                Math.min(d.nature(),base.nature()),Math.min(d.space(),base.space()),
                Math.min(d.order(),base.order()),Math.min(d.chaos(),base.chaos()),remaining,d.evolutions());
    }

    private static final class Reset extends Item {
        Reset() { super(new Properties().rarity(Rarity.RARE)); }
        @Override public void appendHoverText(ItemStack stack, Level level, java.util.List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.renewal_dew"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer p) {
                if (!p.isAlive() || p.isSpectator() || DebugAccess.building(p) || stack.isEmpty() || !stack.is(this))
                    return InteractionResultHolder.fail(stack);
                var data = Solarion.get(p);
                migrate(p,data);
                var tag = Solarion.persisted(p);
                var spent = tag.getLong(SPENT);
                var next = refund(data,PlayerData.load(tag.getCompound(BASE)),spent);
                if (next == data) {
                    p.displayClientMessage(Component.translatable("message.solarion.no_refund"),true);
                    return InteractionResultHolder.fail(stack);
                }
                Solarion.update(p, old -> next);
                tag.putLong(SPENT,0);
                stack.shrink(1);
                p.displayClientMessage(Component.translatable("message.solarion.refunded",spent),true);
            }
            return InteractionResultHolder.sidedSuccess(stack,world.isClientSide);
        }
    }
}
