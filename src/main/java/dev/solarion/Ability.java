package dev.solarion;

import net.minecraft.network.chat.Component;

enum Ability {
    LIGHT_ARROW("arrow"), POLLEN_HEAL("heal");

    private final String id;

    Ability(String id) {
        this.id = id;
    }

    String id() { return id; }

    Component title() {
        return Component.translatable("ability.solarion." + id);
    }

    Ability cycle(boolean previous) {
        var all = values();
        return all[Math.floorMod(ordinal() + (previous ? -1 : 1), all.length)];
    }

    int cost() {
        return (this == LIGHT_ARROW ? MagicConfig.ARROW_COST : MagicConfig.HEAL_COST).get();
    }

    int cooldown() {
        return (this == LIGHT_ARROW ? MagicConfig.ARROW_DELAY : MagicConfig.HEAL_DELAY).get();
    }

    PlayerData.Affinity affinity() {
        return this == LIGHT_ARROW ? PlayerData.Affinity.ORDER : PlayerData.Affinity.NATURE;
    }
}
