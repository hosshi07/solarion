package dev.solarion;

import com.google.gson.Gson;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/** Pure externalized config & deterministic terrain-destruction geometry for Star-Named Astral Weapons. */
final class AstralWeaponsRules {
    record SiriusSpec(double meleeDamage, double attackSpeed, double damage, int mana, int cooldownTicks,
                      int baseLength, int maxLength, double tunnelRadius) {
        SiriusSpec {
            if (meleeDamage <= 0 || damage <= 0 || mana < 0 || cooldownTicks < 1
                    || baseLength < 2 || maxLength < baseLength || tunnelRadius < 0.6 || tunnelRadius > 3.5)
                throw new IllegalArgumentException("Invalid siriusLance spec");
        }
    }

    record VegaSpec(double meleeDamage, double attackSpeed, double damage, int mana, int cooldownTicks,
                    double castRange, double baseRadius, double maxRadius,
                    int chargeTicks, int descentTicks, double skyHeight, double starMaxRadius) {
        VegaSpec {
            if (meleeDamage <= 0 || damage <= 0 || mana < 0 || cooldownTicks < 1
                    || castRange < 4 || baseRadius < 1.5 || maxRadius < baseRadius
                    || chargeTicks < 20 || descentTicks < 10 || skyHeight < 6.0 || starMaxRadius < 1.0)
                throw new IllegalArgumentException("Invalid vegaBreaker spec");
        }
    }

    record AltairSpec(double meleeDamage, double attackSpeed, double damage, int mana, int cooldownTicks,
                      int baseLength, int maxLength, int halfWidth, int sliceHeight) {
        AltairSpec {
            if (meleeDamage <= 0 || damage <= 0 || mana < 0 || cooldownTicks < 1
                    || baseLength < 2 || maxLength < baseLength || halfWidth < 1 || sliceHeight < 1)
                throw new IllegalArgumentException("Invalid altairCleaver spec");
        }
    }

    record AntaresSpec(double barrierHp, int durationTicks, double orbitDamage, double orbitRadius,
                       int hitIntervalTicks, int weaknessTicks, int weaknessAmplifier,
                       int mana, int cooldownTicks) {
        AntaresSpec {
            if (barrierHp <= 0 || durationTicks < 20 || orbitDamage <= 0 || orbitRadius < 1.2
                    || hitIntervalTicks < 4 || weaknessTicks < 10 || weaknessAmplifier < 0
                    || mana < 0 || cooldownTicks < 1)
                throw new IllegalArgumentException("Invalid antaresCore spec");
        }
    }

    record NebulaSwordSpec(double meleeDamage, double attackSpeed, int durability) {
        NebulaSwordSpec {
            if (meleeDamage <= 0 || durability < 0)
                throw new IllegalArgumentException("Invalid nebulaSword spec");
        }
    }

    record NovaSiriusSpec(double meleeDamage, double attackSpeed, double damage, double explosionDamage,
                          int mana, int cooldownTicks, int chargeTicks, double starRadius,
                          double carveRadius, double maxCarveRadius, double baseRange, double maxRange,
                          double speed, double explosionRadius) {
        NovaSiriusSpec {
            if (meleeDamage <= 0 || damage <= 0 || explosionDamage <= 0 || mana < 0 || cooldownTicks < 1
                    || chargeTicks < 10 || starRadius < 0.25 || carveRadius <= starRadius
                    || maxCarveRadius < carveRadius || baseRange < 6 || maxRange < baseRange
                    || speed < 0.3 || explosionRadius < 1.5)
                throw new IllegalArgumentException("Invalid novaSiriusLance spec");
        }
    }

    record NovaAltairSpec(double meleeDamage, double attackSpeed, double damage, double explosionDamage,
                          int mana, int cooldownTicks, int durationTicks, double starRadius,
                          double baseOrbitRadius, double maxOrbitRadius, double carveRadius, double explosionRadius) {
        NovaAltairSpec {
            if (meleeDamage <= 0 || damage <= 0 || explosionDamage <= 0 || mana < 0 || cooldownTicks < 1
                    || durationTicks < 10 || starRadius < 0.3 || baseOrbitRadius < 2.0
                    || maxOrbitRadius < baseOrbitRadius || carveRadius < 0.8 || explosionRadius < 1.0)
                throw new IllegalArgumentException("Invalid novaAltairCleaver spec");
        }
    }

    record NovaVegaSpec(double meleeDamage, double attackSpeed, double damage, int mana, int cooldownTicks,
                        double castRange, double baseRadius, double maxRadius,
                        int chargeTicks, int descentTicks, double skyHeight, double starMaxRadius) {
        NovaVegaSpec {
            if (meleeDamage <= 0 || damage <= 0 || mana < 0 || cooldownTicks < 1
                    || castRange < 8 || baseRadius < 10.0 || maxRadius < baseRadius
                    || chargeTicks < 40 || descentTicks < 20 || skyHeight < 16.0 || starMaxRadius < 5.0)
                throw new IllegalArgumentException("Invalid novaVegaBreaker spec");
        }
    }

    record NovaAntaresSpec(double barrierHp, int durationTicks, double orbitDamage, double orbitRadius,
                           int hitIntervalTicks, int weaknessTicks, int weaknessAmplifier,
                           int mana, int cooldownTicks, double planetScanRange,
                           int planetCooldownTicks, int planetWindupTicks,
                           double aoeRadius, double aoeDamage, double barrierHealAmount,
                           int buffTicks, double buffDamageMult, double volleyDamage) {
        NovaAntaresSpec {
            if (barrierHp <= 0 || durationTicks < 20 || orbitDamage <= 0 || orbitRadius < 1.2
                    || hitIntervalTicks < 4 || weaknessTicks < 10 || weaknessAmplifier < 0
                    || mana < 0 || cooldownTicks < 1 || planetScanRange < 4.0
                    || planetCooldownTicks < 10 || planetWindupTicks < 4
                    || aoeRadius < 2.0 || aoeDamage <= 0 || barrierHealAmount <= 0
                    || buffTicks < 20 || buffDamageMult < 1.0 || volleyDamage <= 0)
                throw new IllegalArgumentException("Invalid novaAntaresCore spec");
        }
    }

    record GalaxiaSpec(double meleeDamage, double attackSpeed, int durability,
                       double hitSplashDamage, double hitSplashRadius, int hitWeaknessTicks,
                       double critSplashDamage, double critSplashRadius, int critWeaknessTicks, int critSlowTicks,
                       double skillDamage, int mana, int cooldownTicks, int absorbTicks,
                       double baseHypernovaRadius, double maxHypernovaRadius, int skillSlowTicks) {
        GalaxiaSpec {
            if (meleeDamage <= 0 || durability < 0
                    || hitSplashDamage <= 0 || hitSplashRadius < 1.0 || hitWeaknessTicks < 10
                    || critSplashDamage <= 0 || critSplashRadius < hitSplashRadius
                    || critWeaknessTicks < 10 || critSlowTicks < 10
                    || skillDamage <= 0 || mana < 0 || cooldownTicks < 1 || absorbTicks < 8
                    || baseHypernovaRadius < 3.0 || maxHypernovaRadius < baseHypernovaRadius
                    || skillSlowTicks < 20)
                throw new IllegalArgumentException("Invalid galaxia spec");
        }
    }

    record Config(SiriusSpec siriusLance, VegaSpec vegaBreaker, AltairSpec altairCleaver,
                  AntaresSpec antaresCore, NebulaSwordSpec nebulaSword,
                  NovaSiriusSpec novaSiriusLance, NovaAltairSpec novaAltairCleaver,
                  NovaVegaSpec novaVegaBreaker, NovaAntaresSpec novaAntaresCore,
                  GalaxiaSpec galaxia) {
        Config {
            if (siriusLance == null || vegaBreaker == null || altairCleaver == null
                    || antaresCore == null || nebulaSword == null
                    || novaSiriusLance == null || novaAltairCleaver == null
                    || novaVegaBreaker == null || novaAntaresCore == null
                    || galaxia == null)
                throw new IllegalArgumentException("Invalid solarion-astral-weapons.json");
        }
    }

    static final Config DATA = load();

    static Config load() {
        try (var in = new InputStreamReader(
                Objects.requireNonNull(AstralWeaponsRules.class.getResourceAsStream("/solarion-astral-weapons.json")),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, Config.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Straight cylindrical starlight piercing tunnel (~3x3 when radius ~1.35). */
    static List<BlockPos> collectTunnel(Vec3 start, Vec3 dir, int length, double radius) {
        Vec3 norm = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        int rCeil = (int) Math.ceil(radius);
        double rSq = radius * radius;
        var out = new LinkedHashSet<BlockPos>();
        for (double d = 1.0; d <= length; d += 0.75) {
            Vec3 c = start.add(norm.scale(d));
            int cx = (int) Math.floor(c.x), cy = (int) Math.floor(c.y), cz = (int) Math.floor(c.z);
            for (int dx = -rCeil; dx <= rCeil; dx++) {
                for (int dy = -rCeil; dy <= rCeil; dy++) {
                    for (int dz = -rCeil; dz <= rCeil; dz++) {
                        if (dx * dx + dy * dy + dz * dz <= rSq) {
                            out.add(new BlockPos(cx + dx, cy + dy, cz + dz));
                        }
                    }
                }
            }
        }
        return List.copyOf(out);
    }

    /** Spherical crater centered at impact point. */
    static List<BlockPos> collectCrater(BlockPos center, double radius) {
        int rCeil = (int) Math.ceil(radius);
        double rSq = radius * radius;
        var out = new LinkedHashSet<BlockPos>();
        for (int dx = -rCeil; dx <= rCeil; dx++) {
            for (int dy = -rCeil; dy <= rCeil; dy++) {
                for (int dz = -rCeil; dz <= rCeil; dz++) {
                    if (dx * dx + dy * dy + dz * dz <= rSq) {
                        out.add(center.offset(dx, dy, dz));
                    }
                }
            }
        }
        return List.copyOf(out);
    }

    /** Flat horizontal fan sweep carving a clean level floor starting at origin.getY(). */
    static List<BlockPos> collectFlatSlice(BlockPos origin, Vec3 forward, int length, int halfWidth, int height) {
        Vec3 hFwd = new Vec3(forward.x, 0, forward.z);
        if (hFwd.lengthSqr() < 1e-6) hFwd = new Vec3(0, 0, 1);
        hFwd = hFwd.normalize();
        Vec3 right = new Vec3(-hFwd.z, 0, hFwd.x);
        var out = new LinkedHashSet<BlockPos>();
        for (int step = 1; step <= length; step++) {
            double t = (double) step / Math.max(1, length);
            int curW = Math.max(1, (int) Math.round(1.0 + t * (halfWidth - 1)));
            for (int lat = -curW; lat <= curW; lat++) {
                double wx = origin.getX() + 0.5 + hFwd.x * step + right.x * lat;
                double wz = origin.getZ() + 0.5 + hFwd.z * step + right.z * lat;
                int bx = (int) Math.floor(wx);
                int bz = (int) Math.floor(wz);
                for (int dy = 0; dy < height; dy++) {
                    out.add(new BlockPos(bx, origin.getY() + dy, bz));
                }
            }
        }
        return List.copyOf(out);
    }
}
