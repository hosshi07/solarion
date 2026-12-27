package dev.solarion;

import com.google.gson.Gson;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Climate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.BiFunction;

final class AstralCavernRules {
    record ClimateSettings(float temperatureMin, float temperatureMax,
                           float humidityMin, float humidityMax,
                           float continentalnessMin, float continentalnessMax,
                           float erosionMin, float erosionMax,
                           float depthMin, float depthMax,
                           float weirdnessMin, float weirdnessMax,
                           float offset) {
        ClimateSettings {
            checkSpan("temperature", temperatureMin, temperatureMax, -2f, 2f);
            checkSpan("humidity", humidityMin, humidityMax, -2f, 2f);
            checkSpan("continentalness", continentalnessMin, continentalnessMax, -2f, 2f);
            checkSpan("erosion", erosionMin, erosionMax, -2f, 2f);
            checkSpan("depth", depthMin, depthMax, -2f, 2f);
            checkSpan("weirdness", weirdnessMin, weirdnessMax, -2f, 2f);
            if (offset < 0f || offset > 1f) throw new IllegalArgumentException("Invalid climate offset");
        }
    }

    record FogSettings(float nearDistance, float farDistance, float blendSpeed,
                       float red, float green, float blue) {
        FogSettings {
            if (nearDistance < 0 || farDistance <= nearDistance || blendSpeed <= 0 || blendSpeed > 1
                    || red < 0 || red > 1 || green < 0 || green > 1 || blue < 0 || blue > 1)
                throw new IllegalArgumentException("Invalid astral cavern fog settings");
        }
    }

    record LightSettings(int voidstone, int starflow, int nebulaCrystal, int stardustMoss,
                         int starRift, int starlightCluster, int celestialOrb, int stardustVine) {
        LightSettings {
            for (int v : new int[]{voidstone, starflow, nebulaCrystal, stardustMoss,
                    starRift, starlightCluster, celestialOrb, stardustVine}) {
                if (v < 0 || v > 15) throw new IllegalArgumentException("Invalid light level: " + v);
            }
        }
    }

    record ParticleSettings(double voidstoneChance, double starflowChance, double mossChance,
                            double riftChance, double clusterChance, double orbChance, double vineChance) {
        ParticleSettings {
            for (double v : new double[]{voidstoneChance, starflowChance, mossChance,
                    riftChance, clusterChance, orbChance, vineChance}) {
                if (v < 0 || v > 1) throw new IllegalArgumentException("Invalid particle chance: " + v);
            }
        }
    }

    record ScenerySettings(int minY, int maxY, double starflowThreshold, double nebulaVeinChance,
                           double starRiftChance, double mossChance, double clusterChance,
                           double vineChance, int vineMinLen, int vineMaxLen,
                           double floatingRingChance, double pillarChance, double poolChance) {
        ScenerySettings {
            if (minY < -64 || maxY <= minY || maxY > 319)
                throw new IllegalArgumentException("Invalid astral cavern Y range");
            if (vineMinLen < 1 || vineMaxLen < vineMinLen)
                throw new IllegalArgumentException("Invalid vine length range");
            for (double v : new double[]{nebulaVeinChance, starRiftChance, mossChance, clusterChance,
                    vineChance, floatingRingChance, pillarChance, poolChance}) {
                if (v < 0 || v > 1) throw new IllegalArgumentException("Invalid scenery chance: " + v);
            }
        }
    }

    record Portal(int intervalTicks, double chance, int lifetimeTicks, int minRange, int maxRange,
                  int verticalRange, int attempts, int separation, int guaranteeChecks, double accessRange) {
        Portal {
            if (guaranteeChecks < 1 || intervalTicks < 1 || !(chance >= 0 && chance <= 1) || lifetimeTicks < 1 ||
                    minRange < 1 || maxRange <= minRange || maxRange > 64 || verticalRange < 0 ||
                    verticalRange > 32 || attempts < 1 || attempts > 256 ||
                    separation < maxRange * 2 || separation > 128 || !(accessRange > 0 && accessRange <= 8))
                throw new IllegalArgumentException("Invalid wandering portal settings");
        }
    }

    record LayoutSettings(int cellSize, double chamberMinRadius, double chamberMaxRadius,
                          double chamberMinHeight, double chamberMaxHeight,
                          double corridorRadius, double corridorHeight, double diagonalChance) {
        LayoutSettings {
            if (cellSize < 24 || cellSize > 128
                    || chamberMinRadius < 5 || chamberMaxRadius < chamberMinRadius
                    || chamberMinHeight < 4 || chamberMaxHeight < chamberMinHeight
                    || corridorRadius < 2.0 || corridorHeight < 3.0
                    || diagonalChance < 0 || diagonalChance > 1)
                throw new IllegalArgumentException("Invalid astral cavern layout settings");
        }
    }

    record StarmanSpec(double hp, double damage, double armor, double knockbackResistance,
                       double speed, double follow, float width, float height, float eyeHeight) {
        StarmanSpec {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0 || eyeHeight <= 0 || eyeHeight >= height)
                throw new IllegalArgumentException("Invalid starman spec");
        }
    }

    record OuterFishSpec(double hp, double speed, float width, float height, float eyeHeight) {
        OuterFishSpec {
            if (hp <= 0 || speed <= 0 || width <= 0 || height <= 0 || eyeHeight <= 0 || eyeHeight >= height)
                throw new IllegalArgumentException("Invalid outer fish spec");
        }
    }

    record GitogremitokSpec(double hp, double damage, double armor, double knockbackResistance,
                            double speed, double follow, float width, float height, float eyeHeight,
                            int waveCooldownTicks, double waveDamage, double waveRange) {
        GitogremitokSpec {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0 || eyeHeight <= 0 || eyeHeight >= height
                    || waveCooldownTicks < 15 || waveDamage < 0 || waveRange < 2.0)
                throw new IllegalArgumentException("Invalid gitogremitok spec");
        }
    }

    record TzitzimitlSpec(double hp, double damage, double armor, double knockbackResistance,
                          double speed, double follow, float width, float height, float eyeHeight,
                          int summonTicks, int boltCooldownTicks, double boltDamage, double boltRange,
                          int planetCooldownTicks, int planetWindupTicks,
                          double aoeRadius, double aoeDamage,
                          double barrierHp, int barrierTicks,
                          int buffTicks, double buffDamageMult,
                          int supernovaTicks, double supernovaRadius,
                          double supernovaHealAmount, double supernovaMaxHeal,
                          double supernovaEnemyDamage, double supernovaBurstDamage) {
        TzitzimitlSpec {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0 || eyeHeight <= 0 || eyeHeight >= height
                    || summonTicks < 20 || boltCooldownTicks < 10 || boltDamage < 0 || boltRange < 4.0
                    || planetCooldownTicks < 20 || planetWindupTicks < 8
                    || aoeRadius < 2.0 || aoeDamage < 0
                    || barrierHp <= 0 || barrierTicks < 20
                    || buffTicks < 20 || buffDamageMult < 1.0
                    || supernovaTicks < 20 || supernovaRadius < 2.0
                    || supernovaHealAmount < 0 || supernovaMaxHeal < 0
                    || supernovaEnemyDamage < 0 || supernovaBurstDamage < 0)
                throw new IllegalArgumentException("Invalid tzitzimitl spec");
        }
    }

    record MobsSettings(StarmanSpec starman, OuterFishSpec outerFish, GitogremitokSpec gitogremitok,
                        TzitzimitlSpec tzitzimitl) {
        MobsSettings {
            if (starman == null || outerFish == null || gitogremitok == null || tzitzimitl == null)
                throw new IllegalArgumentException("Invalid astral cavern mob settings");
        }
    }

    record ChamberNode(int cx, int cy, int cz, double rx, double ry, double rz) {}

    record Settings(double gravityFactor, Portal portal, ClimateSettings climate, FogSettings fog, LightSettings lights,
                    ParticleSettings particles, ScenerySettings scenery, LayoutSettings layout, MobsSettings mobs) {
        Settings {
            if (!(gravityFactor > 0 && gravityFactor <= 1) || portal == null || climate == null || fog == null
                    || lights == null || particles == null || scenery == null || layout == null || mobs == null)
                throw new IllegalArgumentException("Invalid astral cavern settings");
        }
    }

    private static void checkSpan(String name, float min, float max, float lo, float hi) {
        if (min < lo || max > hi || min > max)
            throw new IllegalArgumentException("Invalid climate span for " + name);
    }

    static final Settings DATA = load();

    static Settings load() {
        try (var in = new InputStreamReader(
                AstralCavernRules.class.getResourceAsStream("/solarion-astral-cavern.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, Settings.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static final int CAVERN_EXCLUSION_MARGIN = 28;

    static BlockPos nearestCave(int spacing, int landing, BlockPos from,
                                BiFunction<Integer, Integer, BlockPos> centerFn) {
        int baseGx = Math.floorDiv(from.getX(), spacing);
        int baseGz = Math.floorDiv(from.getZ(), spacing);
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos c = centerFn.apply(baseGx + dx, baseGz + dz);
                double ox = c.getX() - from.getX();
                double oz = c.getZ() - from.getZ();
                double dSq = ox * ox + oz * oz;
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    best = c;
                }
            }
        }
        return new BlockPos(best.getX(), landing, best.getZ());
    }

    static boolean insideCave(int spacing, int radius, int x, int z,
                              BiFunction<Integer, Integer, BlockPos> centerFn) {
        double limit = radius + CAVERN_EXCLUSION_MARGIN;
        int baseGx = Math.floorDiv(x, spacing);
        int baseGz = Math.floorDiv(z, spacing);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos c = centerFn.apply(baseGx + dx, baseGz + dz);
                if (Math.hypot(x - c.getX(), z - c.getZ()) <= limit) return true;
            }
        }
        return false;
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    private static double unitHash(long h) {
        return ((h >>> 11) & ((1L << 53) - 1)) * 0x1.0p-53;
    }

    static ChamberNode chamberAt(long seed, int gx, int gz, int minY, int maxY, LayoutSettings layout) {
        long h = mix64(seed ^ (gx * 0x9e3779b97f4a7c15L) ^ (gz * 0xc2b2ae3d27d4eb4fL));
        int cell = layout.cellSize();
        double jitter = cell * 0.13;
        int cx = (int) Math.round(gx * cell + cell * 0.5 + (unitHash(h) * 2.0 - 1.0) * jitter);
        int cz = (int) Math.round(gz * cell + cell * 0.5 + (unitHash(mix64(h + 1)) * 2.0 - 1.0) * jitter);
        int loY = Math.min(maxY - 6, minY + 12);
        int hiY = Math.max(loY, maxY - 14);
        int cy = loY + (int) Math.round(unitHash(mix64(h + 2)) * (hiY - loY));
        double rx = layout.chamberMinRadius() + unitHash(mix64(h + 3)) * (layout.chamberMaxRadius() - layout.chamberMinRadius());
        double rz = layout.chamberMinRadius() + unitHash(mix64(h + 4)) * (layout.chamberMaxRadius() - layout.chamberMinRadius());
        double ry = layout.chamberMinHeight() + unitHash(mix64(h + 5)) * (layout.chamberMaxHeight() - layout.chamberMinHeight());
        return new ChamberNode(cx, cy, cz, rx, ry, rz);
    }

    static boolean hasCorridor(long seed, int gx1, int gz1, int gx2, int gz2, LayoutSettings layout) {
        int dx = Math.abs(gx1 - gx2);
        int dz = Math.abs(gz1 - gz2);
        if (dx + dz == 1) return true;
        if (dx == 1 && dz == 1) {
            return unitHash(edgeSeed(seed, gx1, gz1, gx2, gz2)) < layout.diagonalChance();
        }
        return false;
    }

    static long edgeSeed(long seed, int gx1, int gz1, int gx2, int gz2) {
        int ax = Math.min(gx1, gx2), az = Math.min(gz1, gz2);
        int bx = Math.max(gx1, gx2), bz = Math.max(gz1, gz2);
        if (gx1 == gx2) { az = Math.min(gz1, gz2); bz = Math.max(gz1, gz2); }
        else if (gx1 > gx2) { ax = gx2; az = gz2; bx = gx1; bz = gz1; }
        else { ax = gx1; az = gz1; bx = gx2; bz = gz2; }
        return mix64(seed ^ (ax * 0x517cc1b727220a95L) ^ (az * 0x6c62272e07bb0142L)
                ^ (bx * 0x9e3779b97f4a7c15L) ^ (bz * 0xbf58476d1ce4e5b9L));
    }

    static boolean insideChamber(double x, double y, double z, ChamberNode n) {
        double floorY = n.cy() - 2;
        if (y < floorY) return false;
        double dx = (x - n.cx()) / n.rx();
        double dy = Math.max(0, y - n.cy()) / n.ry();
        double dz = (z - n.cz()) / n.rz();
        double wave = 0.08 * Math.sin(x * 0.21 + z * 0.19) * Math.cos(y * 0.27);
        return (dx * dx + dy * dy + dz * dz) < (1.0 + wave);
    }

    static boolean insideCorridor(double x, double y, double z, ChamberNode a, ChamberNode b,
                                  long eSeed, LayoutSettings layout) {
        double vx = b.cx() - a.cx();
        double vy = b.cy() - a.cy();
        double vz = b.cz() - a.cz();
        double lenSq = vx * vx + vz * vz;
        if (lenSq < 1e-4) return false;
        double t = ((x - a.cx()) * vx + (z - a.cz()) * vz) / lenSq;
        if (t < 0.0 || t > 1.0) return false;
        double hLen = Math.hypot(vx, vz);
        double bend = (unitHash(eSeed) * 2.0 - 1.0) * 6.5 * Math.sin(Math.PI * t);
        double px = hLen > 1e-3 ? -vz / hLen : 0.0;
        double pz = hLen > 1e-3 ? vx / hLen : 0.0;
        double cx = a.cx() + vx * t + px * bend;
        double cy = Math.round(a.cy() + vy * t);
        double cz = a.cz() + vz * t + pz * bend;
        if (y < cy - 2) return false;
        double dH = Math.hypot(x - cx, z - cz);
        double dY = Math.max(0.0, y - cy);
        double r = layout.corridorRadius() + 0.45 * Math.sin(x * 0.31 + z * 0.29);
        double h = layout.corridorHeight();
        return (dH * dH) / (r * r) + (dY * dY) / (h * h) < 1.0;
    }

    static Climate.ParameterPoint toParameterPoint(ClimateSettings c) {
        return Climate.parameters(
                Climate.Parameter.span(c.temperatureMin(), c.temperatureMax()),
                Climate.Parameter.span(c.humidityMin(), c.humidityMax()),
                Climate.Parameter.span(c.continentalnessMin(), c.continentalnessMax()),
                Climate.Parameter.span(c.erosionMin(), c.erosionMax()),
                Climate.Parameter.span(c.depthMin(), c.depthMax()),
                Climate.Parameter.span(c.weirdnessMin(), c.weirdnessMax()),
                c.offset()
        );
    }
}
