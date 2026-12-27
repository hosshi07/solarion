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
                           double floatingRingChance, double pillarChance, double poolChance,
                           double grottoFallbackChance, int grottoAirThreshold) {
        ScenerySettings {
            if (minY < -64 || maxY <= minY || maxY > 319)
                throw new IllegalArgumentException("Invalid astral cavern Y range");
            if (vineMinLen < 1 || vineMaxLen < vineMinLen)
                throw new IllegalArgumentException("Invalid vine length range");
            if (grottoAirThreshold < 0)
                throw new IllegalArgumentException("Invalid grottoAirThreshold");
            for (double v : new double[]{nebulaVeinChance, starRiftChance, mossChance, clusterChance,
                    vineChance, floatingRingChance, pillarChance, poolChance, grottoFallbackChance}) {
                if (v < 0 || v > 1) throw new IllegalArgumentException("Invalid scenery chance: " + v);
            }
        }
    }

    record Portal(int intervalTicks, double chance, int lifetimeTicks, int minRange, int maxRange,
                  int verticalRange, int attempts, int separation, double accessRange) {
        Portal {
            if (intervalTicks < 1 || !(chance >= 0 && chance <= 1) || lifetimeTicks < 1 ||
                    minRange < 1 || maxRange <= minRange || maxRange > 64 || verticalRange < 0 ||
                    verticalRange > 32 || attempts < 1 || attempts > 256 ||
                    separation < maxRange * 2 || separation > 128 || !(accessRange > 0 && accessRange <= 8))
                throw new IllegalArgumentException("Invalid wandering portal settings");
        }
    }

    record Settings(double gravityFactor, Portal portal, ClimateSettings climate, FogSettings fog, LightSettings lights,
                    ParticleSettings particles, ScenerySettings scenery) {
        Settings {
            if (!(gravityFactor > 0 && gravityFactor <= 1) || portal == null || climate == null || fog == null || lights == null || particles == null || scenery == null)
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
