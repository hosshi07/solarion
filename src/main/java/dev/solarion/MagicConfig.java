package dev.solarion;

import net.minecraftforge.common.ForgeConfigSpec;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Properties;

final class MagicConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final Properties DEFAULTS = new Properties();
    static {
        try (var stream = MagicConfig.class.getResourceAsStream("/solarion-magic.properties")) {
            DEFAULTS.load(stream);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static final ForgeConfigSpec.IntValue DEBUG_MP = positive("debug.mana");
    static final ForgeConfigSpec.IntValue CAPACITY = positive("mana.capacity");
    static final ForgeConfigSpec.IntValue REGEN_AMOUNT = number("mana.regenAmount");
    static final ForgeConfigSpec.IntValue REGEN_TICKS = positive("mana.regenTicks");
    static final ForgeConfigSpec.DoubleValue DAMAGE = decimal("arrow.damage");
    static final ForgeConfigSpec.DoubleValue RANGE = decimal("arrow.range");
    static final ForgeConfigSpec.IntValue ARROW_COST = number("arrow.cost");
    static final ForgeConfigSpec.IntValue ARROW_DELAY = number("arrow.cooldown");
    static final ForgeConfigSpec.DoubleValue HEAL = decimal("heal.amount");
    static final ForgeConfigSpec.IntValue HEAL_COST = number("heal.cost");
    static final ForgeConfigSpec.IntValue HEAL_DELAY = number("heal.cooldown");
    static final ForgeConfigSpec.DoubleValue DISTANCE = decimal("anna.distance");
    static final ForgeConfigSpec.DoubleValue HEIGHT = decimal("anna.height");
    static final ForgeConfigSpec.DoubleValue REACH = decimal("anna.reach");
    static final ForgeConfigSpec.DoubleValue RETURN_DISTANCE = decimal("anna.returnDistance");
    static final ForgeConfigSpec.IntValue CHECK_TICKS = positive("anna.checkTicks");
    static final ForgeConfigSpec.BooleanValue VISIBLE_TO_OTHERS = BUILDER.define("anna.visibleToOthers",
            Boolean.parseBoolean(DEFAULTS.getProperty("anna.visibleToOthers")));
    static final ForgeConfigSpec.DoubleValue VOLUME = decimal("switch.volume");
    static final ForgeConfigSpec.DoubleValue PITCH = decimal("switch.pitch");
    static final ForgeConfigSpec.DoubleValue FOLLOW_SPEED = decimal("anna.followSpeed");
    static final ForgeConfigSpec.DoubleValue HOVER_RADIUS = decimal("anna.hoverRadius");
    static final ForgeConfigSpec.DoubleValue HOVER_RATE = decimal("anna.hoverRate");
    static final ForgeConfigSpec.DoubleValue WARNING_RANGE = decimal("anna.warningRange");
    static final ForgeConfigSpec.DoubleValue WARNING_HEALTH = decimal("anna.warningHealth");
    static final ForgeConfigSpec.DoubleValue BENCH_START = decimal("effects.benchStartVolume");
    static final ForgeConfigSpec.DoubleValue BENCH_FLOW = decimal("effects.benchFlowVolume");
    static final ForgeConfigSpec.DoubleValue BENCH_FINISH = decimal("effects.benchFinishVolume");
    static final ForgeConfigSpec.IntValue BENCH_BURST = positive("effects.benchBurstTicks");
    static final ForgeConfigSpec.IntValue BENCH_RANGE = positive("effects.benchRange");
    static final ForgeConfigSpec.IntValue POCKET_STEP = positive("pocket.affinityPerBlock");
    static final ForgeConfigSpec.IntValue POCKET_TICKS = positive("effects.pocketCastTicks");
    static final ForgeConfigSpec.IntValue POCKET_ARRIVAL = positive("effects.pocketArrivalTicks");
    static final ForgeConfigSpec.DoubleValue POCKET_WARP = decimal("effects.pocketWarp");
    static final ForgeConfigSpec.DoubleValue POCKET_FOLD = decimal("effects.pocketFoldVolume");
    static final ForgeConfigSpec.DoubleValue POCKET_UNFOLD = decimal("effects.pocketUnfoldVolume");
    static final ForgeConfigSpec.IntValue POCKET_CRYSTAL_PERIOD = positive("effects.pocketCrystalPeriodTicks");
    static final ForgeConfigSpec.IntValue POCKET_SKY_PERIOD = positive("effects.pocketSkyPeriodTicks");
    static final ForgeConfigSpec.DoubleValue POCKET_SHIMMER = decimal("effects.pocketSkyShimmer");
    static final ForgeConfigSpec.DoubleValue POCKET_AMBIENCE = decimal("effects.pocketAmbienceVolume");
    static final ForgeConfigSpec.DoubleValue EFFECT_VOLUME = decimal("effects.volume");
    static final ForgeConfigSpec.DoubleValue RESEARCH_RANGE = decimal("anna.researchRange");
    static final ForgeConfigSpec.IntValue RESEARCH_XP = number("anna.researchXp");
    static final ForgeConfigSpec.IntValue RESEARCH_GOAL = positive("anna.researchGoal");
    static final ForgeConfigSpec.DoubleValue MARK_RANGE = decimal("anna.markRange");
    static final ForgeConfigSpec.IntValue MARK_TICKS = positive("anna.markTicks");
    static final ForgeConfigSpec.DoubleValue MARK_HEIGHT = decimal("anna.markBarHeight");
    static final ForgeConfigSpec.DoubleValue MARK_WIDTH = decimal("anna.markBarWidth");
    static final ForgeConfigSpec.DoubleValue MARK_RADIUS = decimal("anna.markOrbitMargin");
    static final ForgeConfigSpec.DoubleValue MARK_RATE = decimal("anna.markOrbitRate");
    static final ForgeConfigSpec.IntValue MARK_LEAD = positive("anna.markLeadTicks");
    static final ForgeConfigSpec.DoubleValue MARK_MELEE = decimal("anna.markMeleeRange");
    static final ForgeConfigSpec.IntValue MARK_PULSE = positive("anna.markPulseTicks");
    static final ForgeConfigSpec SPEC = BUILDER.build();

    private static ForgeConfigSpec.IntValue positive(String key) {
        return BUILDER.defineInRange(key, Integer.parseInt(DEFAULTS.getProperty(key)), 1, Integer.MAX_VALUE);
    }

    private static ForgeConfigSpec.IntValue number(String key) {
        return BUILDER.defineInRange(key, Integer.parseInt(DEFAULTS.getProperty(key)), 0, Integer.MAX_VALUE);
    }

    private static ForgeConfigSpec.DoubleValue decimal(String key) {
        return BUILDER.defineInRange(key, Double.parseDouble(DEFAULTS.getProperty(key)), 0, Double.MAX_VALUE);
    }
}
