package dev.solarion;

import net.minecraftforge.common.ForgeConfigSpec;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.Properties;

final class InitialValues {
    private final ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
    private final Properties defaults = new Properties();
    final ForgeConfigSpec spec;

    private final ForgeConfigSpec.IntValue level, points, hp, mp, nature, space, order, chaos;
    private final ForgeConfigSpec.LongValue experience;

    InitialValues() {
        try (var input = InitialValues.class.getResourceAsStream("/solarion-defaults.properties")) {
            defaults.load(input);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        builder.comment("Provisional stage 0 defaults for new players only.").push("initial");
        level = number("level");
        experience = builder.defineInRange("experience", Long.parseLong(defaults.getProperty("experience")),
                0L, Long.MAX_VALUE);
        points = number("points");
        hp = number("hp");
        mp = number("mp");
        nature = number("nature");
        space = number("space");
        order = number("order");
        chaos = number("chaos");
        builder.pop();
        spec = builder.build();
    }

    private ForgeConfigSpec.IntValue number(String key) {
        return builder.defineInRange(key, Integer.parseInt(defaults.getProperty(key)), 0, Integer.MAX_VALUE);
    }

    PlayerData create() {
        return new PlayerData(level.get(), experience.get(), points.get(), hp.get(), mp.get(),
                nature.get(), space.get(), order.get(), chaos.get(), Map.of(), List.of());
    }
}
