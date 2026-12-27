package dev.solarion;

import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

/** Pure externalized rules & harvest helpers for Light Meadow plants (no registry side effects). */
final class MeadowPlantsRules {
    record PlantSpec(String dropItem, int minYield, int maxYield, int regrowTicks,
                     int matureLight, int immatureLight, double butterflyChance) {
        PlantSpec {
            if (dropItem == null || dropItem.isBlank() || minYield < 1 || maxYield < minYield
                    || regrowTicks < 20 || matureLight < 0 || matureLight > 15
                    || immatureLight < 0 || immatureLight > 15
                    || butterflyChance < 0.0 || butterflyChance > 1.0) {
                throw new IllegalArgumentException("Invalid meadow plant spec: " + dropItem);
            }
        }
    }

    record NectarVialSpec(double healAmount, int useDurationTicks, int cooldownTicks) {
        NectarVialSpec {
            if (healAmount <= 0.0 || useDurationTicks < 1 || cooldownTicks < 0)
                throw new IllegalArgumentException("Invalid nectar vial spec");
        }
    }

    record BerrySpec(int nutrition, float saturation, boolean fastFood) {
        BerrySpec {
            if (nutrition < 1 || saturation < 0f)
                throw new IllegalArgumentException("Invalid rainbow berry spec");
        }
    }

    record JamSpec(int nutrition, float saturation, double healBonus, int useDurationTicks) {
        JamSpec {
            if (nutrition < 1 || saturation < 0f || healBonus < 0.0 || useDurationTicks < 1)
                throw new IllegalArgumentException("Invalid rainbow berry jam spec");
        }
    }

    record LanternSpec(int lightLevel, double particleChance) {
        LanternSpec {
            if (lightLevel < 0 || lightLevel > 15 || particleChance < 0.0 || particleChance > 1.0)
                throw new IllegalArgumentException("Invalid starlight lantern spec");
        }
    }

    record WorldgenSpec(int healingBellflowerTries, int healingBellflowerSpreadXZ,
                        int healingBellflowerCount, int healingBellflowerRarity,
                        int rainbowBerryBushTries, int rainbowBerryBushSpreadXZ,
                        int rainbowBerryBushCount, int rainbowBerryBushRarity,
                        int butterflyGrassTries, int butterflyGrassSpreadXZ,
                        int butterflyGrassCount, int butterflyGrassRarity) {}

    record Config(Map<String, PlantSpec> plants, NectarVialSpec nectarVial,
                  BerrySpec rainbowBerry, JamSpec rainbowBerryJam,
                  LanternSpec starlightLantern, WorldgenSpec worldgen) {
        Config {
            if (plants == null || !plants.keySet().containsAll(
                    java.util.Set.of("light_bloom", "healing_bellflower", "rainbow_berry_bush", "butterfly_grass"))
                    || nectarVial == null || rainbowBerry == null || rainbowBerryJam == null
                    || starlightLantern == null || worldgen == null) {
                throw new IllegalArgumentException("Invalid solarion-meadow-plants.json");
            }
            plants = Map.copyOf(plants);
        }
    }

    static final Config DATA = load();

    static Config load() {
        try (var in = new InputStreamReader(
                Objects.requireNonNull(MeadowPlantsRules.class.getResourceAsStream("/solarion-meadow-plants.json")),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, Config.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static PlantSpec plant(String id) {
        var spec = DATA.plants().get(id);
        if (spec == null) throw new IllegalArgumentException("Unknown meadow plant: " + id);
        return spec;
    }

    static boolean canHarvest(boolean mature) {
        return mature;
    }

    /** Deterministic yield roll in [minYield, maxYield] given random integer roll. */
    static int harvestYield(PlantSpec spec, int randomBoundInt) {
        int span = spec.maxYield() - spec.minYield() + 1;
        return spec.minYield() + Math.floorMod(randomBoundInt, span);
    }
}
