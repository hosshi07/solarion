package dev.solarion;

/** Data-driven provisional stats for the 5 approved Deep Sea surrounding enemies. */
record DeepSeaMobRules(Population population,Squid squid, Shark shark, Angler angler, Jellyfish jellyfish, Isopod isopod) {
    static final DeepSeaMobRules DATA = FormDefinitions.read("/solarion-deep-sea-mobs.json", DeepSeaMobRules.class);

    record Population(int interval,int channelHalfWidth,int attempts,int safeDistance,int limit,java.util.Map<String,Integer> caps) {
        Population {
            if(channelHalfWidth<0 || interval<=0 || attempts<=0 || safeDistance<0 || limit<1 || caps.values().stream().anyMatch(n->n<0))
                throw new IllegalArgumentException("Invalid deep sea population");
        }
    }
    record Squid(
            double hp, double armor, double swimSpeed, double followRange,
            double attackDamage, double knockbackResistance,
            float width, float height, int xp,
            double inkDamage, double inkSpeed, int inkCooldownTicks, int inkBlindTicks, int inkSlowTicks,
            double lashDamage, double lashRadius, int lashCooldownTicks,
            int minWaterDepth, int groupMin, int groupMax
    ) {}

    record Shark(
            double hp, double armor, double swimSpeed, double followRange,
            double attackDamage, double knockbackResistance,
            float width, float height, int xp,
            double biteDamage, int biteCooldownTicks,
            double rushDamage, double rushSpeed, int rushWindupTicks, int rushCooldownTicks, double rushRange,
            int minWaterDepth, int groupMin, int groupMax
    ) {}

    record Angler(
            double hp, double armor, double swimSpeed, double followRange,
            double attackDamage, double knockbackResistance,
            float width, float height, int xp,
            double lureRange, double lurePull, int lureCooldownTicks,
            double chompDamage, int chompCooldownTicks,
            int minWaterDepth, int groupMin, int groupMax
    ) {}

    record Jellyfish(
            double hp, double armor, double swimSpeed, double followRange,
            double attackDamage, double knockbackResistance,
            float width, float height, int xp,
            double stingDamage, double stingRadius, int stingWindupTicks, int stingCooldownTicks, int poisonTicks,
            int minWaterDepth, int groupMin, int groupMax
    ) {}

    record Isopod(
            double hp, double armor, double walkSpeed, double followRange,
            double attackDamage, double knockbackResistance,
            float width, float height, int xp,
            double ramDamage, int ramCooldownTicks,
            double curlSlamDamage, double curlSlamRadius, int curlCooldownTicks, double curlDamageScale,
            int minWaterDepth, int groupMin, int groupMax
    ) {}
}
