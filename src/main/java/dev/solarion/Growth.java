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
        int effective(PlayerData data) {
            return this == HP || this == MP ? rank(data) : AffinityScaling.points(data, PlayerData.Affinity.valueOf(name()));
        }
    }

    enum Node {
        SCAN(0),
        VITALS(0),
        TREASURE(0),
        FORECAST(0),
        HARVEST(0),
        VISION(0),
        REGEN(1),
        ECONOMY(1),
        HASTE(1),
        SWIFT(1),
        CRITICAL(2),
        STEADY(2),
        LAST(2),
        SPRINT(3),
        FALL(3),
        JUMP(3),
        MEND(4),
        SATIETY(4),
        LOOT(4),
        CHARGE(5),
        POWER(5),
        WARD(5),
        NATURE(Stat.NATURE, 1), SPACE(Stat.SPACE, 1), ORDER(Stat.ORDER, 1), CHAOS(Stat.CHAOS, 1),
        NATURE2(Stat.NATURE, 2), SPACE2(Stat.SPACE, 2), ORDER2(Stat.ORDER, 2), CHAOS2(Stat.CHAOS, 2),
        NATURE3(Stat.NATURE, 3), SPACE3(Stat.SPACE, 3), ORDER3(Stat.ORDER, 3), CHAOS3(Stat.CHAOS, 3),
        NATURE4(Stat.NATURE, 4), SPACE4(Stat.SPACE, 4), ORDER4(Stat.ORDER, 4), CHAOS4(Stat.CHAOS, 4),
        NATURE5(Stat.NATURE, 5), SPACE5(Stat.SPACE, 5), ORDER5(Stat.ORDER, 5), CHAOS5(Stat.CHAOS, 5),
        NATURE6(Stat.NATURE, 6), SPACE6(Stat.SPACE, 6), ORDER6(Stat.ORDER, 6), CHAOS6(Stat.CHAOS, 6);

        final int tier;
        final String id;
        final Stat affinity;
        final String disabledKey;
        final int group;
        Node(int group) {
            tier=0;
            this.group = group;
            id = "solarion:" + name().toLowerCase(java.util.Locale.ROOT);
            disabledKey = id+"/off";
            affinity = null;
        }
        Node(Stat affinity,int tier) {
            group = 6;
            this.tier=tier;
            id = "solarion:"+affinity.name().toLowerCase(java.util.Locale.ROOT)+"/"+tier;
            disabledKey = id+"/off";
            this.affinity = affinity;
        }
        private static final Node[] ALL=values();
        Node previous(){return tier<=1?null:ALL[ordinal()-4];}
        int branchIndex(){return affinity.ordinal()-Stat.NATURE.ordinal();}
        int limit() { return affinity == null ? 3 : 1; }
        int rank(PlayerData data) {
            return data == null ? 0 : Math.max(0,Math.min(limit(),data.passives().getOrDefault(id,0)));
        }
        boolean owned(PlayerData data) { return rank(data)>0; }
        int at(int rank) { return rank<=0 || affinity!=null ? 0 : PassiveRules.DATA.values().get(name()).get(rank-1); }
        boolean needsScan() { return this==VITALS || this==TREASURE || this==FORECAST; }
        // Separate flags keep ranks and points intact and default old saves to enabled.
        boolean enabled(PlayerData data) { return owned(data) && !data.passives().containsKey(disabledKey); }
        boolean active(PlayerData data) { return enabled(data) && (!needsScan() || SCAN.enabled(data)) && (previous()==null || previous().active(data)); }
        int value(PlayerData data) { return active(data) ? at(rank(data)) : 0; }

        PlayerData setEnabled(PlayerData d,boolean on) {
            if (!owned(d) || enabled(d)==on) return d;
            var flags = new HashMap<>(d.passives());
            if (on) flags.remove(disabledKey);
            else flags.put(disabledKey,1);
            return new PlayerData(d.level(),d.experience(),d.points(),d.hp(),d.mp(),d.nature(),d.space(),
                    d.order(),d.chaos(),flags,d.evolutions());
        }
        double fraction(PlayerData data) { return value(data)/100d; }
    }

    record Rules(int first, int second, int limit, int low, int mid, int high, int trunk, int branch) {
        int cost(int current) { return current < first ? low : current < second ? mid : high; }
        int cost(Stat stat,int rank) { return stat==Stat.MP ? low : cost(rank); }
        int cost(Node node, int rank) {
            return node.affinity == null ? PassiveRules.DATA.costs().get(rank) : BranchRules.DATA.costs().get(node.tier-1);
        }

        boolean unlocked(PlayerData data, Node node) {
            if (node.affinity == null) return !node.needsScan() || Node.SCAN.owned(data);
            return node.affinity.effective(data)>=requirement(node)
                    && (node.previous()==null || node.previous().owned(data));
        }

        int requirement(Node node){
            return (int)((BranchRules.DATA.affinity().get(node.tier-1)*(long)limit+99)/100);
        }

        PlayerData migrate(PlayerData d) {
            var ranks = new HashMap<>(d.passives());
            long refund = ranks.getOrDefault("solarion:trunk",0)>0 ? trunk : 0;
            ranks.remove("solarion:trunk");
            for(var node:Node.values()){
                if(node.tier!=1) continue;
                String old=node.id.substring(0,node.id.lastIndexOf('/'));
                var rank=ranks.remove(old);
                if(rank==null || rank<=0) continue;
                ranks.put(node.id,1);
                if(ranks.remove(old+"/off")!=null) ranks.put(node.disabledKey,1);
                refund+=Math.max(0,branch-cost(node,0));
            }
            if(ranks.equals(d.passives())) return d;
            return new PlayerData(d.level(),d.experience(),(int)Math.min(Integer.MAX_VALUE,d.points()+refund),
                    d.hp(),d.mp(),d.nature(),d.space(),d.order(),d.chaos(),ranks,d.evolutions());
        }

        PlayerData allocate(PlayerData d, Stat stat, int expectedRank) {
            int rank = stat.rank(d);
            if (rank != expectedRank || rank < 0 || rank >= limit || d.points() < cost(stat,rank)) return d;
            return new PlayerData(d.level(), d.experience(), d.points() - cost(stat,rank),
                    stat == Stat.HP ? rank + 1 : d.hp(), stat == Stat.MP ? rank + 1 : d.mp(),
                    stat == Stat.NATURE ? rank + 1 : d.nature(), stat == Stat.SPACE ? rank + 1 : d.space(),
                    stat == Stat.ORDER ? rank + 1 : d.order(), stat == Stat.CHAOS ? rank + 1 : d.chaos(),
                    d.passives(), d.evolutions());
        }

        PlayerData learn(PlayerData d, Node node, int expected) {
            int rank = node.rank(d);
            if (rank != expected || rank >= node.limit() || !unlocked(d,node) || d.points()<cost(node,rank)) return d;
            var learned = new HashMap<>(d.passives());
            learned.put(node.id,rank+1);
            return new PlayerData(d.level(), d.experience(), d.points() - cost(node,rank), d.hp(), d.mp(),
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
        // Vanilla loads saved attributes before clamping Health. Replace by UUID on every recalculation.
        if (bonus > 0) {
            var modifier=new AttributeModifier(HEALTH_ID,"solarion.hp",bonus,AttributeModifier.Operation.ADDITION);
            if(DebugAccess.building(player))health.addTransientModifier(modifier);
            else health.addPermanentModifier(modifier);
        }
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    static void loginHealth(ServerPlayer player,PlayerData data) {
        var health=player.getAttribute(Attributes.MAX_HEALTH);
        boolean legacy=health!=null && health.getModifier(HEALTH_ID)==null
                && player.getHealth()==player.getMaxHealth();
        float before=player.getHealth();
        applyHealth(player,data);
        if(!legacy || before>=player.getMaxHealth()) return;
        // Only old saves with a transient bonus need the original, pre-clamp Health value.
        var server=player.server;
        var tag=server.isSingleplayerOwner(player.getGameProfile())?server.getWorldData().getLoadedPlayerTag():null;
        if(tag==null) {
            var file=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR)
                    .resolve(player.getUUID()+".dat").toFile();
            if(!file.isFile()) return;
            try {
                tag=net.minecraft.nbt.NbtIo.readCompressed(file);
            } catch(java.io.IOException ex) {
                Solarion.LOGGER.warn("Could not migrate health for {}",player.getUUID(),ex);
                return;
            }
        }
        float saved=tag.getFloat("Health");
        if(Float.isFinite(saved) && saved>before) player.setHealth(Math.min(saved,player.getMaxHealth()));
    }

    static boolean allowed(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator() && !DebugAccess.building(player) && MagicState.get(player).guided();
    }
}
