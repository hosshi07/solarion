package dev.solarion;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Externalized numeric configuration for all 7 Abandoned Shrine yokai entities. */
final class ShrineMobsRules {
    record Resist(double nature, double space, double order, double chaos) {
        double multiplier(PlayerData.Affinity affinity) {
            return switch (affinity) {
                case NATURE -> nature;
                case SPACE -> space;
                case ORDER -> order;
                case CHAOS -> chaos;
            };
        }
    }

    record Oni(double hp, double armor, double speed, double followRange, double attackDamage,
               double knockbackResistance, float width, float height, float eyeHeight, int xp,
               Resist resist, double slamDamage, double slamRadius, int slamCooldownTicks, int slamWindupTicks) {}

    record Tengu(double hp, double armor, double speed, double flySpeed, double followRange, double attackDamage,
                 double knockbackResistance, float width, float height, float eyeHeight, int xp,
                 Resist resist, double swoopDamage, int swoopCooldownTicks, double gustDamage,
                 double gustRange, int gustCooldownTicks) {}

    record Kappa(double hp, double armor, double speed, double followRange, double attackDamage,
                 double knockbackResistance, float width, float height, float eyeHeight, int xp,
                 Resist resist, double pullDamage, double pullRange, double pullStrength,
                 int pullCooldownTicks, double waterSpeedBonus) {}

    record Lantern(double hp, double armor, double speed, double flySpeed, double followRange, double attackDamage,
                   double knockbackResistance, float width, float height, float eyeHeight, int xp,
                   Resist resist, double fireDamage, double fireSpeed, int fireCooldownTicks) {}

    record Umbrella(double hp, double armor, double speed, double followRange, double attackDamage,
                    double knockbackResistance, float width, float height, float eyeHeight, int xp,
                    Resist resist, int hopCooldownTicks, double hopVertical, double hopHorizontal) {}

    record OneEye(double hp, double armor, double speed, double followRange, double attackDamage,
                  double knockbackResistance, float width, float height, float eyeHeight, int xp,
                  Resist resist, int dashCooldownTicks, double dashSpeed) {}

    record NineTails(double hp, double armor, double speed, double followRange, double attackDamage,
                     double knockbackResistance, float width, float height, float eyeHeight, int xp,
                     float scale, Resist resist,
                     double foxfireDamage, int foxfireCount, double foxfireSpeed, int foxfireCooldownTicks,
                     double cloneHp, double cloneDamage, int cloneMax, int cloneLifeTicks, int cloneCooldownTicks,
                     double illusionDamage, double illusionRadius, int illusionDurationTicks, int illusionCooldownTicks,
                     double tailDamage, double tailRadius, double tailKnockback, int tailCooldownTicks) {}

    record Config(Oni oni, Tengu tengu, Kappa kappa, Lantern lantern, Umbrella umbrella,
                  OneEye oneEye, NineTails nineTails) {}

    static final Config DATA = load();

    private static Config load() {
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(ShrineMobsRules.class.getResourceAsStream("/solarion-shrine-mobs.json")),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Config.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private ShrineMobsRules() {}
}
