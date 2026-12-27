package dev.solarion;

import com.google.gson.Gson;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Climate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

final class HereticForestRules {
    private static final Set<String> CLUSTER_MODES = Set.of("broad", "medium", "cell");

    record FogSettings(float nearDistance, float farDistance, float blendSpeed, float red, float green, float blue) {
        FogSettings {
            if (nearDistance < 0 || farDistance <= nearDistance || blendSpeed <= 0 || blendSpeed > 1
                    || red < 0 || red > 1 || green < 0 || green > 1 || blue < 0 || blue > 1)
                throw new IllegalArgumentException("Invalid heretic forest fog settings");
        }
    }

    record GroundSettings(int soilDepthMin, int soilDepthMax, double cobblePatchChance, double gravelPatchChance) {
        GroundSettings {
            if (soilDepthMin < 1 || soilDepthMax < soilDepthMin
                    || cobblePatchChance < 0 || cobblePatchChance > 1
                    || gravelPatchChance < 0 || gravelPatchChance > 1)
                throw new IllegalArgumentException("Invalid heretic forest ground settings");
        }
    }

    record TreeSettings(int minHeight, int maxHeight, double gnarledChance, int branchMin, int branchMax,
                        double hangingLeafChance, double giantChance, int minSpacing) {
        TreeSettings {
            if (minHeight < 4 || maxHeight < minHeight || gnarledChance < 0 || gnarledChance > 1
                    || branchMin < 1 || branchMax < branchMin || hangingLeafChance < 0 || hangingLeafChance > 1
                    || giantChance < 0 || giantChance > 1 || minSpacing < 0)
                throw new IllegalArgumentException("Invalid heretic forest tree settings");
        }
    }

    record GraveyardSettings(int minGraves, int maxGraves, double crossChance, double fenceChance,
                             double lanternChance, double briarChance, double nightshadeChance) {
        GraveyardSettings {
            if (minGraves < 1 || maxGraves < minGraves
                    || crossChance < 0 || crossChance > 1 || fenceChance < 0 || fenceChance > 1
                    || lanternChance < 0 || lanternChance > 1 || briarChance < 0 || briarChance > 1
                    || nightshadeChance < 0 || nightshadeChance > 1)
                throw new IllegalArgumentException("Invalid heretic forest graveyard settings");
        }
    }

    record PropsSettings(double fallenLogChance, double ruinedPillarChance,
                         double lanternOnPillarChance, double loneGraveChance) {
        PropsSettings {
            if (fallenLogChance < 0 || fallenLogChance > 1
                    || ruinedPillarChance < 0 || ruinedPillarChance > 1
                    || lanternOnPillarChance < 0 || lanternOnPillarChance > 1
                    || loneGraveChance < 0 || loneGraveChance > 1)
                throw new IllegalArgumentException("Invalid heretic forest props settings");
        }
    }

    record MobBehaviorSettings(int daySpawnMaxLight, int vampireShootInterval, float vampireShootRange,
                               float vampireHealAmount, double frankensteinKnockback, int ghoulWeaknessTicks,
                               double sparkChance) {
        MobBehaviorSettings {
            if (daySpawnMaxLight < 0 || daySpawnMaxLight > 15
                    || vampireShootInterval < 5 || vampireShootRange <= 1f
                    || vampireHealAmount < 0 || frankensteinKnockback < 0
                    || ghoulWeaknessTicks < 0 || sparkChance < 0 || sparkChance > 1)
                throw new IllegalArgumentException("Invalid heretic forest mob behavior settings");
        }
    }

    record FoeSettings(double hp, double damage, double armor, double knockbackResistance,
                       double speed, double follow, float width, float height, float eyeHeight) {
        FoeSettings {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0
                    || eyeHeight <= 0 || eyeHeight >= height)
                throw new IllegalArgumentException("Invalid heretic forest foe settings");
        }
    }

    record GearSettings(double silverKnifeDamage, double silverKnifeSpeed, int silverKnifeDurability,
                        double silverKnifeUndeadMultiplier, double silverBulletDamage,
                        double silverBulletUndeadMultiplier, int silverBulletMana, int silverBulletCooldownTicks,
                        double silverBulletSpeed, int silverBulletMaxTicks,
                        double holyCrossUndeadReduction, int holyCrossSoundCooldownTicks) {
        GearSettings {
            if (silverKnifeDamage <= 0 || silverKnifeSpeed <= 0 || silverKnifeDurability < 1
                    || silverKnifeUndeadMultiplier < 1.0 || silverBulletDamage <= 0
                    || silverBulletUndeadMultiplier < 1.0 || silverBulletMana < 0 || silverBulletCooldownTicks < 0
                    || silverBulletSpeed <= 0.1 || silverBulletMaxTicks < 5
                    || holyCrossUndeadReduction < 0 || holyCrossUndeadReduction >= 1.0
                    || holyCrossSoundCooldownTicks < 0)
                throw new IllegalArgumentException("Invalid heretic forest gear settings");
        }
    }

    record ElderVampireSettings(double hp, double damage, double armor, double knockbackResistance,
                                double speed, double follow, float width, float height, float eyeHeight,
                                double meleeReach, int slashCooldownTicks, int magicCooldownTicks,
                                double lanceDamage, int lanceCount, double lanceSpeed, double lanceHeal,
                                double sigilDamage, double sigilRadius, int sigilWarningTicks,
                                double novaDamage, double novaRadius, double novaKnockback,
                                int biomePresenceRadius, int spawnMinDistance, int spawnMaxDistance,
                                long respawnCooldownTicks) {
        ElderVampireSettings {
            if (hp <= 0 || damage < 0 || armor < 0 || knockbackResistance < 0 || knockbackResistance > 1
                    || speed <= 0 || follow <= 0 || width <= 0 || height <= 0
                    || eyeHeight <= 0 || eyeHeight >= height || meleeReach <= 0
                    || slashCooldownTicks < 5 || magicCooldownTicks < 10
                    || lanceDamage < 0 || lanceCount < 1 || lanceSpeed <= 0.1 || lanceHeal < 0
                    || sigilDamage < 0 || sigilRadius <= 0.5 || sigilWarningTicks < 5
                    || novaDamage < 0 || novaRadius <= 0.5 || novaKnockback < 0
                    || biomePresenceRadius < 16 || spawnMinDistance < 8 || spawnMaxDistance < spawnMinDistance
                    || respawnCooldownTicks < 20)
                throw new IllegalArgumentException("Invalid elder vampire settings");
        }
    }

    record ArmorSettings(int durabilityMultiplier, int helmetDefense, int chestDefense, int legsDefense,
                         int bootsDefense, float toughness, int enchantability,
                         double chestBonusHp, double chestUndeadReduction,
                         double legsBonusKnockbackResistance, double bootsSpeedBonus,
                         int helmetCleanseIntervalTicks,
                         double fullSetUndeadDamageBonus, double fullSetKillHeal) {
        ArmorSettings {
            if (durabilityMultiplier < 0 || helmetDefense < 0 || chestDefense < 0 || legsDefense < 0
                    || bootsDefense < 0 || toughness < 0 || enchantability < 0
                    || chestBonusHp < 0 || chestUndeadReduction < 0 || chestUndeadReduction >= 1.0
                    || legsBonusKnockbackResistance < 0 || legsBonusKnockbackResistance > 1.0
                    || bootsSpeedBonus < 0 || helmetCleanseIntervalTicks < 1
                    || fullSetUndeadDamageBonus < 0 || fullSetKillHeal < 0)
                throw new IllegalArgumentException("Invalid heretic forest armor settings");
        }
    }

    record ExtraGearSettings(double fangClawsDamage, double fangClawsSpeed, int fangClawsDurability,
                             double fangClawsUndeadMultiplier, int fangClawsSpeedTicks,
                             double censerRadius, double censerDamage, double censerUndeadMultiplier,
                             double censerKnockback, int censerSlowTicks, int censerSlowAmplifier,
                             int censerMana, int censerCooldownTicks,
                             double elixirHeal, int elixirMana, int elixirRegenTicks,
                             int elixirRegenAmplifier, int elixirUseTicks, int elixirCooldownTicks,
                             int elixirMaxStack) {
        ExtraGearSettings {
            if (fangClawsDamage <= 0 || fangClawsSpeed <= 0 || fangClawsDurability < 1
                    || fangClawsUndeadMultiplier < 1.0 || fangClawsSpeedTicks < 0
                    || censerRadius <= 0.5 || censerDamage < 0 || censerUndeadMultiplier < 1.0
                    || censerKnockback < 0 || censerSlowTicks < 0 || censerSlowAmplifier < 0
                    || censerMana < 0 || censerCooldownTicks < 0
                    || elixirHeal < 0 || elixirMana < 0 || elixirRegenTicks < 0
                    || elixirRegenAmplifier < 0 || elixirUseTicks < 1 || elixirCooldownTicks < 0
                    || elixirMaxStack < 1 || elixirMaxStack > 64)
                throw new IllegalArgumentException("Invalid heretic forest extra gear settings");
        }
    }

    record Settings(List<String> sourceBiomes, double biomeShare, int biomeHashSalt, String climateCluster,
                    int lanternLightLevel, int nightshadeLightLevel,
                    double ashParticleChance, double mistParticleChance, double briarSlowFactor,
                    FogSettings fog, GroundSettings ground, TreeSettings tree, GraveyardSettings graveyard,
                    PropsSettings props, MobBehaviorSettings mobBehavior, Map<String, FoeSettings> foes,
                    GearSettings gear, ElderVampireSettings elderVampire,
                    ArmorSettings armor, ExtraGearSettings extraGear) {
        Settings {
            if (sourceBiomes == null || sourceBiomes.isEmpty() || biomeShare < 0 || biomeShare > 1
                    || climateCluster == null || !CLUSTER_MODES.contains(climateCluster)
                    || lanternLightLevel < 0 || lanternLightLevel > 15
                    || nightshadeLightLevel < 0 || nightshadeLightLevel > 15
                    || ashParticleChance < 0 || ashParticleChance > 1
                    || mistParticleChance < 0 || mistParticleChance > 1
                    || briarSlowFactor <= 0 || briarSlowFactor > 1
                    || fog == null || ground == null || tree == null || graveyard == null
                    || props == null || mobBehavior == null || foes == null || foes.isEmpty()
                    || gear == null || elderVampire == null || armor == null || extraGear == null)
                throw new IllegalArgumentException("Invalid heretic forest settings");
            sourceBiomes = List.copyOf(sourceBiomes);
            foes = Map.copyOf(foes);
        }
    }

    static final Settings DATA = load();

    /** Returns true iff there are exactly 8 non-empty items and all match the predicate. */
    static <T> boolean isAllAshen(java.util.List<T> items,
                                  java.util.function.Predicate<T> isEmpty,
                                  java.util.function.Predicate<T> isAshen) {
        int count = 0;
        for (T item : items) {
            if (item == null || isEmpty.test(item)) continue;
            if (!isAshen.test(item)) return false;
            count++;
        }
        return count == 8;
    }

    static Settings load() {
        try (var in = new InputStreamReader(HereticForestRules.class.getResourceAsStream("/solarion-heretic-forest.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, Settings.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static boolean matchesSourceBiome(ResourceLocation biomeId, Settings settings) {
        return biomeId != null && settings.sourceBiomes().contains(biomeId.toString());
    }

    static boolean shouldReplaceClimate(Climate.ParameterPoint p, Settings settings) {
        int hash = switch (settings.climateCluster()) {
            case "broad" -> Objects.hash(settings.biomeHashSalt(), p.temperature(), p.humidity(),
                    p.weirdness().min() >= 0);
            case "medium" -> Objects.hash(settings.biomeHashSalt(), p.temperature(), p.humidity(),
                    p.continentalness(), p.weirdness().min() >= 0);
            default -> Objects.hash(settings.biomeHashSalt(), p.temperature(), p.humidity(),
                    p.continentalness(), p.erosion(), p.weirdness());
        };
        return new Random(hash).nextDouble() < settings.biomeShare();
    }
}
