package dev.solarion;

import net.minecraftforge.common.ForgeConfigSpec;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Properties;

final class GrowthConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final Properties DEFAULTS = new Properties();
    static {
        try (var stream = GrowthConfig.class.getResourceAsStream("/solarion-growth.properties")) {
            DEFAULTS.load(stream);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final ForgeConfigSpec.IntValue FIRST = positive("stats.firstThrough");
    private static final ForgeConfigSpec.IntValue SECOND = positive("stats.secondThrough");
    private static final ForgeConfigSpec.IntValue LIMIT = positive("stats.limit");
    private static final ForgeConfigSpec.IntValue LOW = positive("stats.firstCost");
    private static final ForgeConfigSpec.IntValue MID = positive("stats.secondCost");
    private static final ForgeConfigSpec.IntValue HIGH = positive("stats.lastCost");
    static final ForgeConfigSpec.IntValue HP = positive("stats.hpPerRank");
    static final ForgeConfigSpec.IntValue MP = positive("stats.mpPerRank");
    private static final ForgeConfigSpec.IntValue TRUNK = positive("passive.trunkCost");
    private static final ForgeConfigSpec.IntValue BRANCH = positive("passive.branchCost");
    private static final ForgeConfigSpec.IntValue REQUIRED = positive("passive.requiredAffinity");
    static final ForgeConfigSpec.IntValue XP = positive("level.experiencePerLevel");
    private static final ForgeConfigSpec.IntValue BASE = positive("level.basePoints");
    private static final ForgeConfigSpec.IntValue INTERVAL = positive("level.bonusInterval");
    static final ForgeConfigSpec.IntValue EVOLUTION = positive("level.evolutionInterval");
    private static final java.util.Map<PlayerData.Affinity, ForgeConfigSpec.IntValue[]> BONUSES =
            new java.util.EnumMap<>(PlayerData.Affinity.class);
    static {
        for (var affinity : PlayerData.Affinity.values()) {
            String key = "evolution." + affinity.name().toLowerCase(java.util.Locale.ROOT);
            BONUSES.put(affinity, new ForgeConfigSpec.IntValue[]{amount(key + ".hp"), amount(key + ".mp")});
        }
    }

    private static ForgeConfigSpec.IntValue amount(String key) {
        return BUILDER.defineInRange(key, Integer.parseInt(DEFAULTS.getProperty(key)), 0, Integer.MAX_VALUE);
    }

    static int bonus(PlayerData.Affinity affinity, boolean health) {
        return BONUSES.get(affinity)[health ? 0 : 1].get();
    }

    static final ForgeConfigSpec SPEC = BUILDER.build();

    private static ForgeConfigSpec.IntValue positive(String key) {
        return BUILDER.defineInRange(key, Integer.parseInt(DEFAULTS.getProperty(key)), 1, Integer.MAX_VALUE);
    }

    static Growth.Rules rules() {
        return new Growth.Rules(FIRST.get(), SECOND.get(), LIMIT.get(), LOW.get(), MID.get(), HIGH.get(),
                TRUNK.get(), BRANCH.get(), REQUIRED.get());
    }

    static PlayerData advance(PlayerData data, int cap) {
        return Growth.advance(data, XP.get(), BASE.get(), INTERVAL.get(), cap);
    }
}
