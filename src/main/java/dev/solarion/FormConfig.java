package dev.solarion;

import net.minecraftforge.common.ForgeConfigSpec;
import java.io.IOException;
import java.util.Properties;

final class FormConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final Properties DEFAULTS = new Properties();
    static {
        try (var in = FormConfig.class.getResourceAsStream("/solarion-form.properties")) {
            DEFAULTS.load(in);
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static ForgeConfigSpec.IntValue number(String key, int min) {
        return BUILDER.defineInRange(key, Integer.parseInt(DEFAULTS.getProperty(key)), min, Integer.MAX_VALUE);
    }

    private static ForgeConfigSpec.DoubleValue decimal(String key, double maximum) {
        return BUILDER.defineInRange(key, Double.parseDouble(DEFAULTS.getProperty(key)), 0, maximum);
    }

    static final ForgeConfigSpec.IntValue CAPACITY = number("capacity", 1);
    static final ForgeConfigSpec.BooleanValue HELD = BUILDER.define("heldOnly", Boolean.parseBoolean(DEFAULTS.getProperty("heldOnly")));
    static final ForgeConfigSpec.IntValue INTERVAL = number("interval", 1);
    static final ForgeConfigSpec.IntValue CHARGE = number("charge", 0);
    static final ForgeConfigSpec.IntValue COST = number("cost", 1);
    static final ForgeConfigSpec.IntValue DURATION = number("duration", 1);
    private static final ForgeConfigSpec.DoubleValue POWER = decimal("powerPerPoint", 10);
    private static final ForgeConfigSpec.DoubleValue RANGE = decimal("rangePerPoint", 10);
    private static final ForgeConfigSpec.DoubleValue EFFICIENCY = decimal("efficiencyPerPoint", 10);
    private static final ForgeConfigSpec.DoubleValue LIMIT = decimal("maxBonus", 10);

    record Skill(double damage, double range, int mana, int delay) {
        Skill scale(int points, double power, double reach, double efficiency, double limit) {
            double divisor = 1 + Math.min(limit, points * efficiency);
            return new Skill(damage * (1 + Math.min(limit, points * power)),
                    range * (1 + Math.min(limit, points * reach)),
                    (int) Math.ceil(mana / divisor), (int) Math.ceil(delay / divisor));
        }
    }

    private record Settings(ForgeConfigSpec.DoubleValue damage, ForgeConfigSpec.DoubleValue range,
                            ForgeConfigSpec.IntValue mana, ForgeConfigSpec.IntValue delay) {
        Settings(String key) {
            this(decimal(key + ".damage", Float.MAX_VALUE), decimal(key + ".range", 128),
                    number(key + ".mana", 0), number(key + ".delay", 1));
        }

        Skill get(int points) {
            return new Skill(damage.get(), range.get(), mana.get(), delay.get())
                    .scale(points, POWER.get(), RANGE.get(), EFFICIENCY.get(), LIMIT.get());
        }
    }

    private static final Settings CLAW = new Settings("claw");
    private static final Settings RAY = new Settings("ray");
    static final ForgeConfigSpec SPEC = BUILDER.build();

    static Skill base(boolean ray) {
        return (ray?RAY:CLAW).get(0);
    }

    static Skill skill(boolean ray, PlayerData data) {
        var base = ray ? RAY.get(AffinityScaling.points(data, PlayerData.Affinity.ORDER)) : CLAW.get(AffinityScaling.points(data, PlayerData.Affinity.NATURE));
        return new Skill(base.damage()*(1+Growth.Node.POWER.fraction(data)),base.range(),base.mana(),
                MagicState.delay(base.delay(),data));
    }

    static int cost() {
        return Math.min(CAPACITY.get(), COST.get());
    }
}
