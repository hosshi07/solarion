package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Immutable snapshot. Allocations are independent of vanilla attributes. */
public record PlayerData(int level, long experience, int points, int hp, int mp,
                         int nature, int space, int order, int chaos,
                         Map<String, Integer> passives, List<Evolution> evolutions) {
    private static final int VERSION = 1;

    public enum Affinity { NATURE, SPACE, ORDER, CHAOS }
    public record Evolution(int level, Affinity affinity) {}

    public PlayerData {
        passives = Map.copyOf(passives);
        evolutions = List.copyOf(evolutions);
    }

    PlayerData addPoints(int amount) {
        return new PlayerData(level, experience, Math.addExact(points, amount), hp, mp, nature, space,
                order, chaos, passives, evolutions);
    }

    PlayerData limitBank(int cap,int step) {
        long limit=(long)Math.max(level,cap)*step-1;
        return experience<=limit?this:new PlayerData(level,limit,points,hp,mp,nature,space,order,chaos,passives,evolutions);
    }

    PlayerData awardResearch(int reward) { return gainExperience(reward); }

    PlayerData gainExperience(int reward) {
        long total = experience > Long.MAX_VALUE - reward ? Long.MAX_VALUE : experience + reward;
        return new PlayerData(level, total, points, hp, mp, nature, space, order, chaos, passives, evolutions);
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("version", VERSION);
        tag.putInt("level", level);
        tag.putLong("experience", experience);
        tag.putInt("points", points);
        tag.putInt("hp", hp);
        tag.putInt("mp", mp);
        tag.putInt("nature", nature);
        tag.putInt("space", space);
        tag.putInt("order", order);
        tag.putInt("chaos", chaos);
        var ranks = new CompoundTag();
        passives.forEach(ranks::putInt);
        tag.put("passives", ranks);
        var history = new ListTag();
        for (var evolution : evolutions) {
            var entry = new CompoundTag();
            entry.putInt("level", evolution.level());
            entry.putString("affinity", evolution.affinity().name());
            history.add(entry);
        }
        tag.put("evolutions", history);
        return tag;
    }

    static PlayerData load(CompoundTag tag) {
        // Add migrations here before changing the format. Never overwrite newer data.
        if (tag.getInt("version") != VERSION) {
            throw new IllegalArgumentException("Unsupported Solarion data version " + tag.getInt("version"));
        }
        var ranks = tag.getCompound("passives");
        var passives = new HashMap<String, Integer>();
        ranks.getAllKeys().forEach(id -> passives.put(id, ranks.getInt(id)));
        var history = tag.getList("evolutions", Tag.TAG_COMPOUND);
        var evolutions = new ArrayList<Evolution>();
        for (int i = 0; i < history.size(); i++) {
            var entry = history.getCompound(i);
            evolutions.add(new Evolution(entry.getInt("level"), Affinity.valueOf(entry.getString("affinity"))));
        }
        return new PlayerData(tag.getInt("level"), tag.getLong("experience"), tag.getInt("points"),
                tag.getInt("hp"), tag.getInt("mp"), tag.getInt("nature"), tag.getInt("space"),
                tag.getInt("order"), tag.getInt("chaos"), passives, evolutions);
    }
}
