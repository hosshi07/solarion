package dev.solarion;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

record PetalRules(boolean participateByAttack,boolean participateByInjury,boolean boostRepeatCrystal,
                  int emeralds,double boxChance,int bloomTicks,double openRange,
                  double attack,double speed,double sweepDegrees,double reach,double bindRange,double aimDegrees,
                  int mana,int cooldownTicks,int bindTicks,double natureDamage,double damagePerNature,
                  double durationPerNature,double bossDurationFactor,int bossSlowness) {
    static final PetalRules DATA=load();

    PetalRules {
        if (emeralds<0 || boxChance<0 || boxChance>1 || bloomTicks<=0 || openRange<=0 || attack<0
                || speed<=0 || sweepDegrees<=0 || sweepDegrees>360 || reach<=0 || bindRange<=0
                || aimDegrees<=0 || aimDegrees>90 || mana<0 || cooldownTicks<=0 || bindTicks<=0
                || natureDamage<0 || damagePerNature<0 || durationPerNature<0 || bossDurationFactor<0
                || bossSlowness<1) throw new IllegalArgumentException("Invalid solarion-petals.json");
    }

    int duration(int nature,boolean boss) {
        return (int)Math.round(bindTicks*(1+nature*durationPerNature)*(boss?bossDurationFactor:1));
    }

    double damage(int nature) { return natureDamage*(1+nature*damagePerNature); }
    boolean inside(double cosine) { return cosine>=Math.cos(Math.toRadians(sweepDegrees*.5)); }

    private static PetalRules load() {
        try (var reader=new InputStreamReader(PetalRules.class.getResourceAsStream("/solarion-petals.json"),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader,PetalRules.class);
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }
}
