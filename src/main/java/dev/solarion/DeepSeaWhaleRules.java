package dev.solarion;

/** Provisional data-driven config for the Deep Sea Whale Boss 「ザ・アビス」 (solarion:deep_sea_whale). */
record DeepSeaWhaleRules(
        double hp,
        double armor,
        double followRange,
        double knockbackResistance,
        float hitboxWidth,
        float hitboxHeight,
        float renderScale,
        double overhangRadius,
        double arenaMargin,
        double floorClearance,
        double ceilingClearance,
        int defaultArenaRadius,
        int defaultHalfHeight,
        double cruiseSpeed,
        double returnSpeed,
        double maxYawRateDeg,
        double maxPitchRateDeg,
        double turnAnimThresholdDeg,
        double orbitRadiusMin,
        double orbitRadiusMax,
        double returnCompleteDistance,
        Rush rush,
        TailSweep tailSweep,
        Roar roar,
        Pillars pillars,
        Barrage barrage,
        Maelstrom maelstrom,
        double deathSinkSpeed,
        int deathFadeTicks
) {
    static final DeepSeaWhaleRules DATA = FormDefinitions.read("/solarion-deep-sea-whale.json", DeepSeaWhaleRules.class);

    DeepSeaWhaleRules {
        if (hp <= 0 || armor < 0 || hitboxWidth <= 0 || hitboxHeight <= 0 || renderScale <= 0
                || overhangRadius <= 0 || defaultArenaRadius <= 0 || defaultHalfHeight <= 0
                || cruiseSpeed <= 0 || maxYawRateDeg <= 0 || deathFadeTicks <= 0
                || pillars == null || barrage == null || maelstrom == null) {
            throw new IllegalArgumentException("Invalid deep sea whale base rules");
        }
    }

    double safeCenterRadius(int arenaRadius) {
        return Math.max(8.0, arenaRadius - overhangRadius - arenaMargin);
    }

    record Rush(
            double damage, double speed, double knockback,
            int windupTicks, int activeTicks, int recoveryTicks, int cooldownTicks,
            double minRange, double maxRange,
            double checkDistance, double checkHalfWidth, double checkHeight,
            double hitLength, double hitHalfWidth, double hitHeight
    ) {
        int totalTicks() { return windupTicks + activeTicks + recoveryTicks; }
    }

    record TailSweep(
            double damage, double knockback,
            int windupTicks, int activeTicks, int recoveryTicks, int cooldownTicks,
            double minRange, double maxRange,
            double arcRadiusMin, double arcRadiusMax, double arcHalfAngleDeg,
            double hitMinY, double hitMaxY
    ) {
        int totalTicks() { return windupTicks + activeTicks + recoveryTicks; }
    }

    record Roar(
            double damage, double knockback,
            int windupTicks, int activeTicks, int recoveryTicks, int cooldownTicks,
            double minRange, double maxRange,
            double ringStartRadius, double ringEndRadius, double ringThickness,
            double ringVerticalHalfBand, double mouthForwardOffset, double mouthHeightOffset
    ) {
        int totalTicks() { return windupTicks + activeTicks + recoveryTicks; }
    }

    record Pillars(
            double damage, double knockback,
            int windupTicks, int activeTicks, int recoveryTicks, int cooldownTicks,
            double minRange, double maxRange,
            int count, double radius, double height
    ) {
        int totalTicks() { return windupTicks + activeTicks + recoveryTicks; }
    }

    record Barrage(
            double damage, double knockback,
            int windupTicks, int activeTicks, int recoveryTicks, int cooldownTicks,
            double minRange, double maxRange,
            int orbCount, int hoverTicks, double orbSpeed, int orbLifetimeTicks, double burstRadius
    ) {
        int totalTicks() { return windupTicks + activeTicks + recoveryTicks; }
    }

    record Maelstrom(
            double damage, double knockback,
            int windupTicks, int activeTicks, int recoveryTicks, int cooldownTicks,
            double minRange, double maxRange,
            double pullRadius, double burstRadius, double pullStrength, double forwardOffset
    ) {
        int totalTicks() { return windupTicks + activeTicks + recoveryTicks; }
    }
}
