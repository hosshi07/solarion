package dev.solarion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.HashMap;
import java.util.UUID;
import java.util.function.ToIntFunction;

final class Growth {
    private static final UUID HEALTH_ID = UUID.fromString("6b1288f7-6489-48d1-a98e-635e9673986f");

    enum Stat {
        HP(PlayerData::hp), MP(PlayerData::mp),
        NATURE(PlayerData::nature), SPACE(PlayerData::space), ORDER(PlayerData::order), CHAOS(PlayerData::chaos);

        private final ToIntFunction<PlayerData> value;
        Stat(ToIntFunction<PlayerData> value) { this.value = value; }
        int rank(PlayerData data) { return value.applyAsInt(data); }
    }

    enum Node {
        TRUNK("solarion:trunk", null),
        NATURE("solarion:nature", Stat.NATURE), SPACE("solarion:space", Stat.SPACE),
        ORDER("solarion:order", Stat.ORDER), CHAOS("solarion:chaos", Stat.CHAOS);

        final String id;
        final Stat affinity;
        Node(String id, Stat affinity) {
            this.id = id;
            this.affinity = affinity;
        }
        boolean owned(PlayerData data) { return data.passives().getOrDefault(id, 0) > 0; }
    }

    record Rules(int first, int second, int limit, int low, int mid, int high, int trunk, int branch, int required) {
        int cost(int current) { return current < first ? low : current < second ? mid : high; }
        int cost(Node node) { return node == Node.TRUNK ? trunk : branch; }

        boolean unlocked(PlayerData data, Node node) {
            return node == Node.TRUNK || Node.TRUNK.owned(data) && node.affinity.rank(data) >= required;
        }

        PlayerData allocate(PlayerData d, Stat stat, int expectedRank) {
            int rank = stat.rank(d);
            if (rank != expectedRank || rank < 0 || rank >= limit || d.points() < cost(rank)) return d;
            return new PlayerData(d.level(), d.experience(), d.points() - cost(rank),
                    stat == Stat.HP ? rank + 1 : d.hp(), stat == Stat.MP ? rank + 1 : d.mp(),
                    stat == Stat.NATURE ? rank + 1 : d.nature(), stat == Stat.SPACE ? rank + 1 : d.space(),
                    stat == Stat.ORDER ? rank + 1 : d.order(), stat == Stat.CHAOS ? rank + 1 : d.chaos(),
                    d.passives(), d.evolutions());
        }

        PlayerData learn(PlayerData d, Node node) {
            if (node.owned(d) || !unlocked(d, node) || d.points() < cost(node)) return d;
            var learned = new HashMap<>(d.passives());
            learned.put(node.id, 1);
            return new PlayerData(d.level(), d.experience(), d.points() - cost(node), d.hp(), d.mp(),
                    d.nature(), d.space(), d.order(), d.chaos(), learned, d.evolutions());
        }
    }

    // Cumulative XP stays intact. Count only levels above the saved level, including on old saves.
    static PlayerData advance(PlayerData d, int xpPerLevel, int base, int interval) {
        return advance(d, xpPerLevel, base, interval, Integer.MAX_VALUE);
    }

    static PlayerData advance(PlayerData d, int xpPerLevel, int base, int interval, int cap) {
        int level = (int) Math.min(cap - 1L, d.experience() / xpPerLevel) + 1;
        if (level <= d.level()) return d;
        long gain = total(level, base, interval) - total(Math.max(1, d.level()), base, interval);
        int points = (int) Math.min(Integer.MAX_VALUE, gain + d.points());
        return new PlayerData(level, d.experience(), points, d.hp(), d.mp(), d.nature(), d.space(),
                d.order(), d.chaos(), d.passives(), d.evolutions());
    }

    private static long total(int level, int base, int interval) {
        long bands = level / interval;
        return (level - 1L) * base + bands * (bands - 1) / 2 * interval + bands * (level % interval);
    }

    static void applyHealth(ServerPlayer player, PlayerData data) {
        var health = player.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        health.removeModifier(HEALTH_ID);
        double bonus = (double) data.hp() * GrowthConfig.HP.get() + Evolution.bonus(data, true);
        if (bonus > 0) health.addTransientModifier(new AttributeModifier(HEALTH_ID,
                "solarion.hp", bonus, AttributeModifier.Operation.ADDITION));
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    static boolean allowed(ServerPlayer player) {
        return player != null && !Form.active(player) && player.isAlive() && !player.isSpectator() && MagicState.get(player).guided();
    }
}
