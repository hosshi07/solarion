package dev.solarion;

import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Externalized attack tuning & floating-weapon parameters for all 6 Volcano Forge entities. */
final class VolcanoAttackRules {
    static final int ACT_NONE = 0;
    static final int ACT_UPPER_TOSS = 1, ACT_UPPER_SWEEP = 2;
    static final int ACT_MID_SLAM = 1, ACT_MID_FAN = 2;
    static final int ACT_DEEP_WAVE = 1, ACT_DEEP_SPIN = 2, ACT_DEEP_THRUST = 3;
    static final int ACT_BEAST_CHARGE = 1, ACT_BEAST_BREATH = 2, ACT_BEAST_STOMP = 3;
    static final int ACT_SMITH_ANVIL = 1, ACT_SMITH_WAVE = 2, ACT_SMITH_NOVA = 3;
    static final int ACT_HEART_SPEAR = 1, ACT_HEART_HAMMER = 2, ACT_HEART_SCISSOR = 3, ACT_HEART_TEMPEST = 4;

    /** Pure deterministic rotation so every tier uses all distinct moves even at 100% HP. */
    static int selectAction(int tier, int cycle, boolean enraged) {
        return switch (tier) {
            case 0 -> (cycle & 1) == 0 ? ACT_UPPER_TOSS : ACT_UPPER_SWEEP;
            case 1 -> (cycle & 1) == 0 ? ACT_MID_SLAM : ACT_MID_FAN;
            case 2 -> switch (Math.floorMod(cycle, 3)) {
                case 0 -> ACT_DEEP_WAVE;
                case 1 -> ACT_DEEP_SPIN;
                default -> ACT_DEEP_THRUST;
            };
            case 3 -> switch (Math.floorMod(cycle, 3)) {
                case 0 -> ACT_BEAST_CHARGE;
                case 1 -> ACT_BEAST_BREATH;
                default -> ACT_BEAST_STOMP;
            };
            case 4 -> switch (Math.floorMod(cycle, 3)) {
                case 0 -> ACT_SMITH_ANVIL;
                case 1 -> ACT_SMITH_WAVE;
                default -> ACT_SMITH_NOVA;
            };
            default -> switch (Math.floorMod(cycle, 4)) {
                case 0 -> ACT_HEART_SPEAR;
                case 1 -> ACT_HEART_HAMMER;
                case 2 -> ACT_HEART_SCISSOR;
                default -> ACT_HEART_TEMPEST;
            };
        };
    }

    record UpperSpec(int tossCooldown, int tossWindup, double tossDamageMult,
                     double tossMinRange, double tossMaxRange, double tossSpeed,
                     int sweepCooldown, int sweepWindup, double sweepDamageMult, double sweepRadius) {
        UpperSpec {
            if (tossCooldown < 10 || tossWindup < 4 || tossDamageMult <= 0
                    || tossMinRange < 0 || tossMaxRange <= tossMinRange || tossSpeed <= 0
                    || sweepCooldown < 10 || sweepWindup < 4 || sweepDamageMult <= 0 || sweepRadius <= 1.0)
                throw new IllegalArgumentException("Invalid volcano upper attack spec");
        }
    }

    record MiddleSpec(int slamCooldown, int slamWindup, double slamDamageMult, double slamRadius,
                      int fanCooldown, int fanWindup, double fanDamageMult,
                      int fanCount, double fanSpreadDeg, double fanSpeed) {
        MiddleSpec {
            if (slamCooldown < 10 || slamWindup < 4 || slamDamageMult <= 0 || slamRadius <= 1.0
                    || fanCooldown < 10 || fanWindup < 4 || fanDamageMult <= 0
                    || fanCount < 1 || fanSpreadDeg < 0 || fanSpeed <= 0)
                throw new IllegalArgumentException("Invalid volcano middle attack spec");
        }
    }

    record DeepSpec(int waveCooldown, int waveWindup, double waveDamageMult, double waveRange, double waveSpeed,
                    int spinCooldown, int spinWindup, double spinDamageMult, double spinRadius,
                    int thrustCooldown, int thrustWindup, int thrustDashTicks, double thrustSpeed, double thrustDamageMult) {
        DeepSpec {
            if (waveCooldown < 10 || waveWindup < 4 || waveDamageMult <= 0 || waveRange < 3.0 || waveSpeed <= 0
                    || spinCooldown < 10 || spinWindup < 4 || spinDamageMult <= 0 || spinRadius <= 1.0
                    || thrustCooldown < 10 || thrustWindup < 4 || thrustDashTicks < 4 || thrustSpeed <= 0 || thrustDamageMult <= 0)
                throw new IllegalArgumentException("Invalid volcano deep attack spec");
        }
    }

    record GuardianOneSpec(int chargeCooldown, int chargeWindup, int chargeDashTicks, double chargeSpeed, double chargeDamageMult,
                           int breathCooldown, int breathWindup, int breathActiveTicks, double breathRange,
                           double breathHalfAngleDeg, double breathTickDamageMult) {
        GuardianOneSpec {
            if (chargeCooldown < 10 || chargeWindup < 4 || chargeDashTicks < 4 || chargeSpeed <= 0 || chargeDamageMult <= 0
                    || breathCooldown < 10 || breathWindup < 4 || breathActiveTicks < 4 || breathRange < 3.0
                    || breathHalfAngleDeg <= 0 || breathTickDamageMult <= 0)
                throw new IllegalArgumentException("Invalid volcano guardianOne attack spec");
        }
    }

    record GuardianTwoSpec(int waveCooldown, int waveWindup, double waveDamageMult, int waveCount,
                           double waveSpreadDeg, double waveRange,
                           int novaCooldown, int novaWindup, double novaDamageMult, double novaRadius, double novaBackstep) {
        GuardianTwoSpec {
            if (waveCooldown < 10 || waveWindup < 4 || waveDamageMult <= 0 || waveCount < 1
                    || waveSpreadDeg < 0 || waveRange < 4.0
                    || novaCooldown < 10 || novaWindup < 4 || novaDamageMult <= 0 || novaRadius < 2.0 || novaBackstep < 0)
                throw new IllegalArgumentException("Invalid volcano guardianTwo attack spec");
        }
    }

    record FurnaceHeartSpec(int spearCooldown, int spearWindup, int spearFastWindup, double spearSpeed, double spearDamageMult,
                            int hammerCooldown, int hammerWindup, int hammerFastWindup, double hammerDropHeight, double hammerDamageMult,
                            int scissorCooldown, int scissorWindup, int scissorFastWindup, double scissorFlankDist, double scissorDamageMult,
                            int tempestCooldown, int tempestWindup, int tempestActiveTicks, double tempestMaxRadius,
                            double tempestDamageMult, double tempestWaveDamageMult) {
        FurnaceHeartSpec {
            if (spearCooldown < 10 || spearWindup < 4 || spearFastWindup < 4 || spearSpeed <= 0 || spearDamageMult <= 0
                    || hammerCooldown < 10 || hammerWindup < 4 || hammerFastWindup < 4 || hammerDropHeight < 2.0 || hammerDamageMult <= 0
                    || scissorCooldown < 10 || scissorWindup < 4 || scissorFastWindup < 4 || scissorFlankDist < 2.0 || scissorDamageMult <= 0
                    || tempestCooldown < 10 || tempestWindup < 4 || tempestActiveTicks < 10
                    || tempestMaxRadius < 4.0 || tempestDamageMult <= 0 || tempestWaveDamageMult <= 0)
                throw new IllegalArgumentException("Invalid volcano furnaceHeart attack spec");
        }
    }

    record Config(UpperSpec upper, MiddleSpec middle, DeepSpec deep,
                  GuardianOneSpec guardianOne, GuardianTwoSpec guardianTwo, FurnaceHeartSpec furnaceHeart) {
        Config {
            if (upper == null || middle == null || deep == null
                    || guardianOne == null || guardianTwo == null || furnaceHeart == null)
                throw new IllegalArgumentException("Invalid solarion-volcano-attacks.json");
        }
    }

    static final Config DATA = load();

    static Config load() {
        try (var in = new InputStreamReader(
                Objects.requireNonNull(VolcanoAttackRules.class.getResourceAsStream("/solarion-volcano-attacks.json")),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, Config.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
