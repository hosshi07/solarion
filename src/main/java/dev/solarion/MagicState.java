package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

import static dev.solarion.MagicConfig.CAPACITY;

/** Separate from stage 0 MP allocations. Absent on old saves until first login. */
record MagicState(boolean guided, int mana, Ability selected, long arrowReady, long healReady) {
    private static final String KEY = "solarion_magic";

    static MagicState load(CompoundTag root, int capacity) {
        if (!root.contains(KEY)) return new MagicState(false, capacity, Ability.LIGHT_ARROW, 0, 0);
        var tag = root.getCompound(KEY);
        return new MagicState(tag.getBoolean("guided"), Math.max(0, Math.min(capacity, tag.getInt("mana"))),
                Ability.POLLEN_HEAL.name().equals(tag.getString("selected")) ? Ability.POLLEN_HEAL : Ability.LIGHT_ARROW,
                tag.getLong("arrowReady"), tag.getLong("healReady"));
    }

    void save(CompoundTag root) {
        var tag = new CompoundTag();
        tag.putBoolean("guided", guided);
        tag.putInt("mana", mana);
        tag.putString("selected", selected.name());
        tag.putLong("arrowReady", arrowReady);
        tag.putLong("healReady", healReady);
        root.put(KEY, tag);
    }

    static int capacity(ServerPlayer player) {
        var data = Solarion.get(player);
        long bonus = (long) data.mp() * GrowthConfig.MP.get() + Evolution.bonus(data, false);
        return (int) Math.min(Integer.MAX_VALUE, CAPACITY.get() + bonus);
    }

    static MagicState get(ServerPlayer player) {
        return load(Solarion.persisted(player), capacity(player));
    }

    void commit(ServerPlayer player) {
        save(Solarion.persisted(player));
        PlayerSync.sendMagic(player, new Display(selected, mana, capacity(player), arrowReady, healReady));
    }

    MagicState start() {
        return new MagicState(true, mana, selected, arrowReady, healReady);
    }

    MagicState cycle(boolean previous) {
        return new MagicState(guided, mana, selected.cycle(previous), arrowReady, healReady);
    }

    MagicState recharge(int amount, int capacity) {
        return new MagicState(guided, (int) Math.min(capacity, (long) mana + amount), selected, arrowReady, healReady);
    }

    boolean coolingDown(long now) {
        return now < (selected == Ability.LIGHT_ARROW ? arrowReady : healReady);
    }

    MagicState spendForm(int cost) {
        if (cost < 0 || mana < cost) throw new IllegalStateException("Invalid form cost");
        return new MagicState(guided, mana - cost, selected, arrowReady, healReady);
    }

    MagicState spend(long now, int cost, int delay) {
        if (!guided || mana < cost || coolingDown(now)) throw new IllegalStateException("Invalid cast");
        return new MagicState(true, mana - cost, selected,
                selected == Ability.LIGHT_ARROW ? now + delay : arrowReady,
                selected == Ability.POLLEN_HEAL ? now + delay : healReady);
    }

    record Display(Ability selected, int mana, int capacity, long arrowReady, long healReady) {
        long ready(Ability ability) {
            return ability == Ability.LIGHT_ARROW ? arrowReady : healReady;
        }
    }
}
