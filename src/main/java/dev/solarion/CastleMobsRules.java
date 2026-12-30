package dev.solarion;

import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Pure-Java configuration loader and validator for Elisabeth's Castle regular mobs, 4 lieutenants, and rewards. */
final class CastleMobsRules {
    record RegularSpec(double hp, double damage, double armor, double knockbackResistance,
                       double speed, double follow, float width, float height, float eyeHeight) {
        RegularSpec {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0
                    || eyeHeight <= 0 || eyeHeight >= height)
                throw new IllegalArgumentException("Invalid castle regular mob spec");
        }
    }

    record AgraSpec(double hp, double damage, double armor, double knockbackResistance,
                    double speed, double follow, float width, float height, float eyeHeight,
                    int castCooldownTicks, double sigilDamage, double sigilRadius,
                    int sigilWarningTicks, double orbDamage, double orbSpeed,
                    int barrageCooldownTicks, int sigilCooldownTicks) {
        int boltDelay(){return Math.max(20,castCooldownTicks-14);}

        AgraSpec {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0
                    || eyeHeight <= 0 || eyeHeight >= height || castCooldownTicks < 10
                    || sigilDamage < 0 || sigilRadius <= 0.5 || sigilWarningTicks < 5
                    || orbDamage < 0 || orbSpeed <= 0.1
                    || barrageCooldownTicks < 20 || sigilCooldownTicks < 20)
                throw new IllegalArgumentException("Invalid Agra spec");
        }
    }

    record SataratSpec(double hp, double damage, double armor, double knockbackResistance,
                       double speed, double follow, float width, float height, float eyeHeight,
                       double cloneHp, double cloneDamage, int maxClones,
                       int illusionCooldownTicks, int slashCooldownTicks,
                       int pounceCooldownTicks, double pounceDamage) {
        SataratSpec {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0
                    || eyeHeight <= 0 || eyeHeight >= height || cloneHp <= 0 || cloneDamage < 0
                    || maxClones < 1 || maxClones > 8 || illusionCooldownTicks < 20 || slashCooldownTicks < 5
                    || pounceCooldownTicks < 15 || pounceDamage < 0)
                throw new IllegalArgumentException("Invalid Satarat spec");
        }
    }

    record GuapalSpec(double hp, double damage, double armor, double knockbackResistance,
                      double speed, double follow, float width, float height, float eyeHeight,
                      int meleeCooldownTicks, int scytheCooldownTicks, double scytheDamage,
                      double scytheSpeed, int debuffTicks,
                      int blinkCooldownTicks, int boomerangOutTicks) {
        float blinkDamage(){return (float)(damage*0.85);}

        GuapalSpec {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0
                    || eyeHeight <= 0 || eyeHeight >= height || meleeCooldownTicks < 5
                    || scytheCooldownTicks < 10 || scytheDamage < 0 || scytheSpeed <= 0.1 || debuffTicks < 0
                    || blinkCooldownTicks < 20 || boomerangOutTicks < 6)
                throw new IllegalArgumentException("Invalid Guapal spec");
        }
    }

    record DemonSpec(double hp, double damage, double armor, double knockbackResistance,
                     double speed, double follow, float width, float height, float eyeHeight,
                     int slamCooldownTicks, int novaCooldownTicks, double novaDamage,
                     double novaRadius, double orbDamage, double orbSpeed,
                     int fissureCooldownTicks, double fissureDamage, double fissureLength) {
        DemonSpec {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0
                    || eyeHeight <= 0 || eyeHeight >= height || slamCooldownTicks < 5
                    || novaCooldownTicks < 15 || novaDamage < 0 || novaRadius <= 0.5
                    || orbDamage < 0 || orbSpeed <= 0.1
                    || fissureCooldownTicks < 20 || fissureDamage < 0 || fissureLength <= 2.0)
                throw new IllegalArgumentException("Invalid Abyssal Demon spec");
        }
    }

    record RewardSpec(int agraStaffMana, int agraStaffCooldownTicks, double agraStaffDamage,
                      double agraStaffRange, double agraStaffRadius,
                      int sataratBellMana, int sataratBellCooldownTicks, double sataratBellDashSpeed,
                      int sataratBellInvisTicks, int sataratBellSpeedTicks,
                      double sataratBellSlashDamage, double sataratBellSlashRadius,
                      double guapalScytheDamage, double guapalScytheSpeed,
                      double guapalScytheReach, double guapalScytheSweepDegrees,
                      double guapalScytheUndeadMultiplier,
                      int guapalScytheMana, int guapalScytheCooldownTicks,
                      double guapalScytheThrowDamage, double guapalScytheThrowRange,
                      double guapalScytheThrowSpeed, int guapalScytheDebuffTicks,
                      double demonGreatswordDamage, double demonGreatswordSpeed,
                      double demonGreatswordLineRange, double demonGreatswordLineWidth,
                      int demonGreatswordMana, int demonGreatswordCooldownTicks,
                      double demonGreatswordWaveDamage, double demonGreatswordWaveRadius,
                      double demonGreatswordWaveKnockback,
                      double darkKnightSwordDamage, double darkKnightSwordSpeed,
                      int darkKnightSwordDurability, int darkKnightSwordMana,
                      int darkKnightSwordCooldownTicks, double darkKnightSwordWaveDamage,
                      double darkKnightSwordWaveRange, double darkKnightSwordWaveSpeed,
                      double kurenaiMeleeDamage, double kurenaiSpeed,
                      int kurenaiBowMana, double kurenaiBowDamage,
                      int kurenaiBowCooldownTicks, double kurenaiBowRadius,
                      double kurenaiBowSpeed, double kurenaiBowRange,
                      int redCrystalMana, int redCrystalCooldownTicks,
                      double redCrystalRadius, int redCrystalDelayTicks,
                      double redCrystalDamage, int redCrystalFreezeTicks,
                      double redCrystalArmorReduction, double redCrystalDamageTakenMultiplier,
                      int demonGrimoireMana, double demonGrimoireDamage,
                      int demonGrimoireCooldownTicks, double demonGrimoireRange,
                      double demonGrimoireAimDegrees, int demonGrimoireDelayTicks,
                      double demonGrimoireSkyHeight, double demonGrimoirePillarRadius,
                      int bellOfMemoriesMana, int bellOfMemoriesDelayTicks,
                      int walpurgisMana, int walpurgisDelayTicks, double walpurgisRingRadius,
                      int queensCoffinMana, int queensCoffinDelayTicks, double queensCoffinSkyHeight, double queensCoffinAimRange,
                      int violetLightningMana, int violetLightningCooldownTicks,
                      double violetLightningRange, double violetLightningAimDegrees,
                      double violetLightningDamage, double violetLightningChainDamage,
                      double violetLightningChainRadius, int violetLightningMaxTargets,
                      int violetLightningSlowTicks, int violetLightningSlowAmplifier,
                      int violetLightningShockTicks, int violetLightningShockIntervalTicks,
                      double violetLightningShockDamage,
                      double fangChaliceLifesteal, int fangChaliceManaSteal,
                      int fangChaliceDrainCooldownTicks, double fangChaliceDamageReduction,
                      double demonLordSpearMeleeDamage, double demonLordSpearSpeed,
                      int demonLordSpearCooldownTicks, double demonLordSpearRange,
                      double demonLordSpearAimDegrees, double demonLordSpearThrowSpeed,
                      double demonLordSpearImpactDamage, double demonLordSpearDotDamage,
                      double demonLordSpearFinalDamage, int demonLordSpearDotIntervalTicks,
                      double demonLordSpearHealRatio, int demonLordSpearDebuffTicks,
                      double demonLordSpearArmorReduction, double demonLordSpearDamageTakenMultiplier,
                      int nightwingMantleMana, int nightwingMantleCooldownTicks,
                      double nightwingMantleDashSpeed, double nightwingMantleUpwardBoost,
                      int nightwingMantleGlideTicks, double nightwingMantleDamage,
                      double nightwingMantleRadius, double nightwingMantleKnockback,
                      double crimsonFanMeleeDamage, double crimsonFanSpeed,
                      double crimsonFanSweepReach, double crimsonFanSweepDegrees,
                      int crimsonFanMana, int crimsonFanCooldownTicks,
                      double crimsonFanGustDamage, double crimsonFanGustRange,
                      double crimsonFanGustKnockback, int crimsonFanFeatherCount,
                      double crimsonFanFeatherDamage, double crimsonFanFeatherSpeed,
                      double crimsonFanFeatherRange, double crimsonFanBleedDamage,
                      int crimsonFanBleedTicks, int crimsonFanBleedIntervalTicks,
                      double crimsonFanBackstepSpeed, double crimsonFanBackstepUp) {
        RewardSpec {
            if (agraStaffMana < 0 || agraStaffCooldownTicks < 0 || agraStaffDamage < 0 || agraStaffRange <= 1 || agraStaffRadius <= 0.5
                    || sataratBellMana < 0 || sataratBellCooldownTicks < 0 || sataratBellDashSpeed <= 0
                    || sataratBellInvisTicks < 0 || sataratBellSpeedTicks < 0
                    || sataratBellSlashDamage < 0 || sataratBellSlashRadius <= 0.5
                    || guapalScytheDamage <= 0 || guapalScytheSpeed <= 0
                    || guapalScytheReach <= 1.0 || guapalScytheSweepDegrees <= 0 || guapalScytheSweepDegrees > 360
                    || guapalScytheUndeadMultiplier < 1.0
                    || guapalScytheMana < 0 || guapalScytheCooldownTicks < 0
                    || guapalScytheThrowDamage < 0 || guapalScytheThrowRange <= 1.0
                    || guapalScytheThrowSpeed <= 0.1 || guapalScytheDebuffTicks < 0
                    || demonGreatswordDamage <= 0 || demonGreatswordSpeed <= 0
                    || demonGreatswordLineRange <= 1.0 || demonGreatswordLineWidth <= 0.5
                    || demonGreatswordMana < 0 || demonGreatswordCooldownTicks < 0
                    || demonGreatswordWaveDamage < 0 || demonGreatswordWaveRadius <= 0.5 || demonGreatswordWaveKnockback < 0
                    || darkKnightSwordDamage <= 0 || darkKnightSwordSpeed <= 0
                    || darkKnightSwordDurability < 1 || darkKnightSwordMana < 0
                    || darkKnightSwordCooldownTicks < 0 || darkKnightSwordWaveDamage < 0
                    || darkKnightSwordWaveRange <= 1.0 || darkKnightSwordWaveSpeed <= 0.1
                    || kurenaiMeleeDamage <= 0 || kurenaiSpeed <= 0
                    || kurenaiBowMana < 0 || kurenaiBowDamage < 0
                    || kurenaiBowCooldownTicks < 0 || kurenaiBowRadius <= 0.5
                    || kurenaiBowSpeed <= 0.1 || kurenaiBowRange <= 1.0
                    || redCrystalMana < 0 || redCrystalCooldownTicks < 0
                    || redCrystalRadius <= 0.5 || redCrystalDelayTicks < 1
                    || redCrystalDamage < 0 || redCrystalFreezeTicks < 1
                    || redCrystalArmorReduction < 0 || redCrystalArmorReduction > 1.0
                    || redCrystalDamageTakenMultiplier < 1.0
                    || demonGrimoireMana < 0 || demonGrimoireDamage < 0
                    || demonGrimoireCooldownTicks < 0 || demonGrimoireRange <= 1.0
                    || demonGrimoireAimDegrees <= 0 || demonGrimoireAimDegrees > 90
                    || demonGrimoireDelayTicks < 1 || demonGrimoireSkyHeight <= 2.0
                    || demonGrimoirePillarRadius <= 0.5
                    || bellOfMemoriesMana < 0 || bellOfMemoriesDelayTicks < 1
                    || walpurgisMana < 0 || walpurgisDelayTicks < 1 || walpurgisRingRadius <= 1.0
                    || queensCoffinMana < 0 || queensCoffinDelayTicks < 1 || queensCoffinSkyHeight <= 2.0 || queensCoffinAimRange <= 4.0
                    || violetLightningMana < 0 || violetLightningCooldownTicks < 0
                    || violetLightningRange <= 1.0 || violetLightningAimDegrees <= 0 || violetLightningAimDegrees > 90
                    || violetLightningDamage < 0 || violetLightningChainDamage < 0
                    || violetLightningChainRadius <= 0.5 || violetLightningMaxTargets < 1
                    || violetLightningSlowTicks < 0 || violetLightningSlowAmplifier < 0
                    || violetLightningShockTicks < 0 || violetLightningShockIntervalTicks < 1
                    || violetLightningShockDamage < 0
                    || fangChaliceLifesteal < 0 || fangChaliceManaSteal < 0
                    || fangChaliceDrainCooldownTicks < 0
                    || fangChaliceDamageReduction < 0 || fangChaliceDamageReduction > 0.9
                    || demonLordSpearMeleeDamage <= 0 || demonLordSpearSpeed <= 0
                    || demonLordSpearCooldownTicks < 0 || demonLordSpearRange <= 4.0
                    || demonLordSpearAimDegrees <= 0 || demonLordSpearAimDegrees > 90.0
                    || demonLordSpearThrowSpeed <= 0.3
                    || demonLordSpearImpactDamage <= demonLordSpearMeleeDamage
                    || demonLordSpearDotDamage < 0 || demonLordSpearFinalDamage <= demonLordSpearDotDamage
                    || demonLordSpearDotIntervalTicks < 4 || demonLordSpearHealRatio < 0
                    || demonLordSpearDebuffTicks < 20
                    || demonLordSpearArmorReduction < 0 || demonLordSpearArmorReduction > 0.95
                    || demonLordSpearDamageTakenMultiplier < 1.0
                    || nightwingMantleMana < 0 || nightwingMantleCooldownTicks < 0
                    || nightwingMantleDashSpeed <= 0 || nightwingMantleUpwardBoost < 0
                    || nightwingMantleGlideTicks < 0 || nightwingMantleDamage < 0
                    || nightwingMantleRadius <= 0.5 || nightwingMantleKnockback < 0
                    || crimsonFanMeleeDamage <= 0 || crimsonFanSpeed <= 0
                    || crimsonFanSweepReach <= 1.0 || crimsonFanSweepDegrees <= 0 || crimsonFanSweepDegrees > 360
                    || crimsonFanMana < 0 || crimsonFanCooldownTicks < 0
                    || crimsonFanGustDamage < 0 || crimsonFanGustRange <= 1.0 || crimsonFanGustKnockback < 0
                    || crimsonFanFeatherCount < 1 || crimsonFanFeatherCount > 15
                    || crimsonFanFeatherDamage < 0 || crimsonFanFeatherSpeed <= 0.3 || crimsonFanFeatherRange <= 2.0
                    || crimsonFanBleedDamage < 0 || crimsonFanBleedTicks < 0 || crimsonFanBleedIntervalTicks < 2
                    || crimsonFanBackstepSpeed < 0 || crimsonFanBackstepUp < 0)
                throw new IllegalArgumentException("Invalid castle reward spec");
        }
    }

    record TokoyamiSpec(int durabilityMultiplier, int crownDefense, int coatDefense, int greavesDefense,
                        int bootsDefense, float toughness, int enchantability,
                        double crownManaRegenMultiplier, int crownCleanseIntervalTicks,
                        double coatBonusHp, double coatChaosResistance,
                        double coatCounterDamage, double coatCounterHeal, int coatCounterCooldownTicks,
                        double greavesKnockbackResistance, double greavesRangedResistance,
                        double bootsSpeedBonus, double bootsFallReduction,
                        double fullSetChaosDamageBonus, double fullSetKillHeal, int fullSetKillMana) {
        TokoyamiSpec {
            if (durabilityMultiplier < 0 || crownDefense < 0 || coatDefense < 0 || greavesDefense < 0 || bootsDefense < 0
                    || toughness < 0 || enchantability < 0
                    || crownManaRegenMultiplier < 1.0 || crownCleanseIntervalTicks < 1
                    || coatBonusHp < 0 || coatChaosResistance < 0 || coatChaosResistance > 2.0
                    || coatCounterDamage < 0 || coatCounterHeal < 0 || coatCounterCooldownTicks < 0
                    || greavesKnockbackResistance < 0 || greavesKnockbackResistance > 1.0
                    || greavesRangedResistance < 0 || greavesRangedResistance > 2.0
                    || bootsSpeedBonus < 0 || bootsFallReduction < 0 || bootsFallReduction > 1.0
                    || fullSetChaosDamageBonus < 0 || fullSetKillHeal < 0 || fullSetKillMana < 0)
                throw new IllegalArgumentException("Invalid tokoyami armor spec");
        }
    }

    record NocturneSpec(int durabilityMultiplier, int veilDefense, int coatDefense, int slacksDefense,
                        int bootsDefense, float toughness, int enchantability,
                        double veilManaRegenMultiplier, int veilCleanseIntervalTicks,
                        double coatBonusHp, double coatChaosResistance,
                        double coatCounterDamage, double coatCounterHeal, int coatCounterCooldownTicks,
                        double coatFlightSpeed,
                        double slacksKnockbackResistance, double slacksRangedResistance,
                        double bootsSpeedBonus, double bootsFallReduction,
                        double fullSetChaosDamageBonus, double fullSetKillHeal, int fullSetKillMana) {
        NocturneSpec {
            if (durabilityMultiplier < 0 || veilDefense < 0 || coatDefense < 0 || slacksDefense < 0 || bootsDefense < 0
                    || toughness < 0 || enchantability < 0
                    || veilManaRegenMultiplier < 1.0 || veilCleanseIntervalTicks < 1
                    || coatBonusHp < 0 || coatChaosResistance < 0 || coatChaosResistance > 2.0
                    || coatCounterDamage < 0 || coatCounterHeal < 0 || coatCounterCooldownTicks < 0
                    || coatFlightSpeed <= 0.0 || coatFlightSpeed > 2.0
                    || slacksKnockbackResistance < 0 || slacksKnockbackResistance > 1.0
                    || slacksRangedResistance < 0 || slacksRangedResistance > 2.0
                    || bootsSpeedBonus < 0 || bootsFallReduction < 0 || bootsFallReduction > 1.0
                    || fullSetChaosDamageBonus < 0 || fullSetKillHeal < 0 || fullSetKillMana < 0)
                throw new IllegalArgumentException("Invalid nocturne armor spec");
        }
    }

    record RespawnSpec(int intervalTicks, int maxRegularMobs, int perZoneCap, double zoneCheckRadius,
                       double minPlayerDistance, double maxPlayerDistance, int spawnsPerCycle) {
        RespawnSpec {
            if (intervalTicks < 20 || maxRegularMobs < 1 || perZoneCap < 1
                    || zoneCheckRadius < 2.0 || minPlayerDistance < 0
                    || maxPlayerDistance <= minPlayerDistance || spawnsPerCycle < 1)
                throw new IllegalArgumentException("Invalid castle respawn spec");
        }
    }

    record ElisabethSpec(double hp, double damage, double armor, double knockbackResistance,
                         double speed, double follow, float width, float height, float eyeHeight,
                         int bloodOrbCooldownTicks, double bloodOrbDamage, double bloodOrbSpeed, double bloodOrbRange,
                         int mistCooldownTicks, int mistTravelTicks, double mistBodyRadius,
                         double mistTouchDamage, int mistDamageIntervalTicks,
                         double mistTeleportMinDist, double mistTeleportMaxDist,
                         int redDevilCooldownTicks, int redDevilChargeTicks, int redDevilGateCount,
                         double redDevilSpearSpeed, double redDevilRange, double redDevilDamage,
                         double redDevilBlastRadius, double redDevilWaveRadius, double redDevilCameraShake,
                         int bloodSeaCooldownTicks, int bloodSeaWindupTicks, int bloodSeaDurationTicks,
                         double bloodSeaRadius, double bloodSeaDamage, int bloodSeaIntervalTicks, double bloodSeaHealRatio,
                         int vampireSwordCooldownTicks, int vampireSwordWindupTicks, int vampireSwordCount,
                         int vampireSwordCircleIntervalTicks, int vampireSwordDeployDelayTicks,
                         double vampireSwordDamage, double vampireSwordSpeed, double vampireSwordRange,
                         double apocalypseHpThreshold, int apocalypseCooldownTicks, int apocalypseDeployTicks,
                         int apocalypseDurationTicks, double apocalypseSkyHeight, double apocalypseAreaRadius,
                         int apocalypsePillarIntervalTicks, int apocalypsePillarWarningTicks,
                         double apocalypsePillarRadius, double apocalypsePillarDamage) {
        ElisabethSpec {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0
                    || eyeHeight <= 0 || eyeHeight >= height
                    || bloodOrbCooldownTicks < 10 || bloodOrbDamage < 0 || bloodOrbSpeed <= 0.1 || bloodOrbRange <= 1.0
                    || mistCooldownTicks < 20 || mistTravelTicks < 8 || mistBodyRadius <= 0.5
                    || mistTouchDamage < 0 || mistDamageIntervalTicks < 2
                    || mistTeleportMinDist < 1.0 || mistTeleportMaxDist <= mistTeleportMinDist
                    || redDevilCooldownTicks < 40 || redDevilChargeTicks < 15 || redDevilGateCount < 1 || redDevilGateCount > 10
                    || redDevilSpearSpeed <= 0.3 || redDevilRange <= 4.0 || redDevilDamage < 0
                    || redDevilBlastRadius <= 1.0 || redDevilWaveRadius <= redDevilBlastRadius || redDevilCameraShake < 0
                    || bloodSeaCooldownTicks < 40 || bloodSeaWindupTicks < 6 || bloodSeaDurationTicks < 20
                    || bloodSeaRadius <= 1.5 || bloodSeaDamage < 0 || bloodSeaIntervalTicks < 2 || bloodSeaHealRatio < 0
                    || vampireSwordCooldownTicks < 40 || vampireSwordWindupTicks < 6 || vampireSwordCount < 1 || vampireSwordCount > 10
                    || vampireSwordCircleIntervalTicks < 2 || vampireSwordDeployDelayTicks < 4
                    || vampireSwordDamage < 0 || vampireSwordSpeed <= 0.3 || vampireSwordRange <= 4.0
                    || apocalypseHpThreshold <= 0.05 || apocalypseHpThreshold >= 1.0
                    || apocalypseCooldownTicks < 120 || apocalypseDeployTicks < 16 || apocalypseDurationTicks < 40
                    || apocalypseSkyHeight < 2.0 || apocalypseAreaRadius < 4.0
                    || apocalypsePillarIntervalTicks < 2 || apocalypsePillarWarningTicks < 4
                    || apocalypsePillarRadius < 0.3 || apocalypsePillarDamage < 0)
                throw new IllegalArgumentException("Invalid Elisabeth spec");
        }
    }

    record Settings(Map<String, RegularSpec> regular, AgraSpec agra, SataratSpec satarat,
                    GuapalSpec guapal, DemonSpec abyssalDemon, ElisabethSpec elisabeth,
                    RewardSpec rewards, TokoyamiSpec tokoyami, NocturneSpec nocturne, RespawnSpec respawn) {
        Settings {
            if (regular == null || regular.isEmpty() || agra == null || satarat == null
                    || guapal == null || abyssalDemon == null || elisabeth == null
                    || rewards == null || tokoyami == null || nocturne == null || respawn == null)
                throw new IllegalArgumentException("Invalid castle mob settings");
            regular = Map.copyOf(regular);
        }
    }

    static final Settings DATA = load();

    static Settings load() {
        try (var in = new InputStreamReader(CastleMobsRules.class.getResourceAsStream("/solarion-castle-mobs.json"),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, Settings.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
