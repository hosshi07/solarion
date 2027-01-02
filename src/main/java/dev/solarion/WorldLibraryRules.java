package dev.solarion;

import net.minecraft.core.BlockPos;

/** Data-driven configuration and spatial rules for the World Library (世界の図書館). */
record WorldLibraryRules(int originX, int originZ, int spacing, int baseY, int halfExtent,
                         int vaultDepth, int domeApex, int plinthFloorMin,
                         Lights lights, Ambient ambient, Mobs mobs, Weapons weapons) {
    record Lights(int stainedGlass, int domeGlass, int arcaneBookshelf, int lectern,
                  int sigilFloor, int orrery, int runeLamp, int candelabra, int starLantern) {
        Lights {
            checkLight(stainedGlass, "stainedGlass");
            checkLight(domeGlass, "domeGlass");
            checkLight(arcaneBookshelf, "arcaneBookshelf");
            checkLight(lectern, "lectern");
            checkLight(sigilFloor, "sigilFloor");
            checkLight(orrery, "orrery");
            checkLight(runeLamp, "runeLamp");
            checkLight(candelabra, "candelabra");
            checkLight(starLantern, "starLantern");
        }

        private static void checkLight(int v, String name) {
            if (v < 0 || v > 15) throw new IllegalArgumentException("Invalid light level for " + name + ": " + v);
        }
    }

    record Ambient(int renderDistance, int flyingGrimoireCount, int floatingSigilCount, int particleRate) {
        Ambient {
            if (renderDistance < 24 || renderDistance > 256
                    || flyingGrimoireCount < 0 || flyingGrimoireCount > 96
                    || floatingSigilCount < 0 || floatingSigilCount > 32
                    || particleRate < 0 || particleRate > 32) {
                throw new IllegalArgumentException("Invalid World Library ambient parameters");
            }
        }
    }

    record Spawner(int intervalTicks, int maxPerLibrary, int maxAstrolabe,
                   double minPlayerDist, double maxPlayerDist, double activationRange, int attemptsPerTick) {
        Spawner {
            if (intervalTicks < 10 || intervalTicks > 600
                    || maxPerLibrary < 1 || maxPerLibrary > 48
                    || maxAstrolabe < 0 || maxAstrolabe > maxPerLibrary
                    || minPlayerDist < 4 || maxPlayerDist <= minPlayerDist
                    || activationRange < 12 || activationRange > 64
                    || attemptsPerTick < 4 || attemptsPerTick > 128) {
                throw new IllegalArgumentException("Invalid World Library spawner parameters");
            }
        }
    }

    record AutomatonStats(double hp, double armor, double speed, double attackDamage, double thrustDamage,
                          double sealDamage, int thrustCooldownTicks, int sealCooldownTicks,
                          double sealRadius, double knockbackResistance) {
        AutomatonStats {
            if (hp <= 0 || attackDamage <= 0 || thrustDamage <= 0 || sealDamage <= 0
                    || speed <= 0 || speed >= 1 || sealRadius <= 0
                    || thrustCooldownTicks < 10 || sealCooldownTicks < 10
                    || knockbackResistance < 0 || knockbackResistance > 1) {
                throw new IllegalArgumentException("Invalid library automaton stats");
            }
        }
    }

    record WeaverStats(double hp, double armor, double speed, double orbDamage, double orbSpeed,
                       int orbCount, int volleyCooldownTicks, int blinkCooldownTicks,
                       double novaDamage, double novaRadius, double preferredRange, double knockbackResistance) {
        WeaverStats {
            if (hp <= 0 || orbDamage <= 0 || orbSpeed <= 0 || orbCount < 1 || orbCount > 8
                    || volleyCooldownTicks < 10 || blinkCooldownTicks < 20
                    || novaDamage <= 0 || novaRadius <= 0 || preferredRange < 4
                    || speed <= 0 || speed >= 1 || knockbackResistance < 0 || knockbackResistance > 1) {
                throw new IllegalArgumentException("Invalid library weaver stats");
            }
        }
    }

    record AstrolabeStats(double hp, double armor, double speed, double beamDamage, double beamRange,
                          int beamWindupTicks, int beamDurationTicks, int beamCooldownTicks,
                          double orbDamage, double orbSpeed, int barrageCooldownTicks,
                          double gravityDamage, double gravityRadius, int gravityCooldownTicks,
                          double knockbackResistance) {
        AstrolabeStats {
            if (hp <= 0 || beamDamage <= 0 || beamRange < 6 || beamWindupTicks < 6 || beamDurationTicks < 4
                    || beamCooldownTicks < 20 || orbDamage <= 0 || orbSpeed <= 0
                    || barrageCooldownTicks < 20 || gravityDamage <= 0 || gravityRadius <= 1
                    || gravityCooldownTicks < 20 || speed <= 0 || speed >= 1
                    || knockbackResistance < 0 || knockbackResistance > 1) {
                throw new IllegalArgumentException("Invalid library astrolabe stats");
            }
        }
    }

    record ChainedTomeStats(double hp, double armor, double speed, double sweepDamage, double sweepRadius,
                            double shackleDamage, double shackleRadius, double orbDamage, double orbSpeed,
                            double pressDamage, double pressRadius, double knockbackResistance,
                            int respawnTicks, double leashRadius) {
        ChainedTomeStats {
            if (hp <= 0 || sweepDamage <= 0 || sweepRadius <= 1 || shackleDamage <= 0 || shackleRadius <= 0.5
                    || orbDamage <= 0 || orbSpeed <= 0 || pressDamage <= 0 || pressRadius <= 2
                    || speed <= 0 || speed >= 1 || knockbackResistance < 0 || knockbackResistance > 1
                    || respawnTicks < 100 || leashRadius < 8) {
                throw new IllegalArgumentException("Invalid library chained tome stats");
            }
        }
    }

    record DeusExMachinaStats(double hp, double armor, double speed, double knockbackResistance,
                              float width, float height, double orbDamage, double orbSpeed,
                              double beamDamage, double beamRange, int beamWindupTicks, int beamDurationTicks,
                              double sweepSpeed, double mineDamage, double mineRadius,
                              double judgmentDamage, double judgmentRadius, int judgmentCount,
                              int maxMinions, double minionHpScale, int respawnTicks, double leashRadius) {
        DeusExMachinaStats {
            if (hp <= 0 || speed <= 0 || speed >= 1 || width <= 0 || height <= 0
                    || orbDamage <= 0 || orbSpeed <= 0 || beamDamage <= 0 || beamRange < 8
                    || beamWindupTicks < 8 || beamDurationTicks < 6 || mineDamage <= 0 || mineRadius <= 1
                    || judgmentDamage <= 0 || judgmentRadius <= 1 || judgmentCount < 1
                    || maxMinions < 0 || minionHpScale <= 0 || minionHpScale > 1
                    || respawnTicks < 100 || leashRadius < 8) {
                throw new IllegalArgumentException("Invalid library deus ex machina stats");
            }
        }
    }

    record Mobs(Spawner spawner, AutomatonStats automaton, WeaverStats weaver, AstrolabeStats astrolabe,
                ChainedTomeStats chainedTome, DeusExMachinaStats deusExMachina) {
        Mobs {
            if (spawner == null || automaton == null || weaver == null || astrolabe == null
                    || chainedTome == null || deusExMachina == null) {
                throw new IllegalArgumentException("Invalid World Library mobs section");
            }
        }
    }

    record ZapinatorStats(double damage, int mana, int cooldownTicks, double range,
                          double boltSpeed, double hitRadius, double zoomFovMultiplier,
                          double hipSpread, double aimedSpread) {
        ZapinatorStats {
            if (damage <= 0 || mana < 0 || cooldownTicks < 1 || range < 4
                    || boltSpeed <= 0.2 || hitRadius <= 0
                    || zoomFovMultiplier <= 0.1 || zoomFovMultiplier > 1.0
                    || hipSpread < 0 || aimedSpread < 0) {
                throw new IllegalArgumentException("Invalid zapinator stats");
            }
        }
    }

    record SwordGrimoireStats(int ironSwordCount, double ironArcRadius, int ironStaggerTicks, int ironSlashTicks,
                              int goldSwordCount, double goldSearchRange, double goldRingMinRadius, double goldRingMaxRadius,
                              int goldSigilDelayTicks, int goldSummonTicks, int goldLaunchStaggerTicks, double goldSpeed, double goldHitRadius,
                              int diamondSwordCount, int diamondDurationTicks, double diamondOrbitRadius, int diamondHitIntervalTicks,
                              double normalSpeed, double normalHitRadius) {
        SwordGrimoireStats {
            if (ironSwordCount < 1 || ironArcRadius <= 0 || ironStaggerTicks < 1 || ironSlashTicks < 4
                    || goldSwordCount < 1 || goldSearchRange < 4 || goldRingMinRadius <= 0 || goldRingMaxRadius < goldRingMinRadius
                    || goldSigilDelayTicks < 1 || goldSummonTicks < 1 || goldLaunchStaggerTicks < 1 || goldSpeed <= 0.2 || goldHitRadius <= 0
                    || diamondSwordCount < 1 || diamondDurationTicks < 10 || diamondOrbitRadius <= 0.5 || diamondHitIntervalTicks < 1
                    || normalSpeed <= 0.2 || normalHitRadius <= 0) {
                throw new IllegalArgumentException("Invalid sword grimoire stats");
            }
        }
    }

    record Weapons(ZapinatorStats zapinator, SwordGrimoireStats swordGrimoire) {
        Weapons {
            if (zapinator == null || swordGrimoire == null)
                throw new IllegalArgumentException("Invalid World Library weapons section");
        }
    }

    static final WorldLibraryRules DATA = FormDefinitions.read("/solarion-world-library.json", WorldLibraryRules.class);

    WorldLibraryRules {
        if (Math.abs((long) originX) > 29000000 || Math.abs((long) originZ) > 29000000
                || spacing < halfExtent * 6 || spacing > 1000000
                || baseY < 40 || baseY > 180
                || halfExtent < 36 || halfExtent > 80
                || vaultDepth < 8 || vaultDepth > 24
                || domeApex < 44 || domeApex > 96
                || baseY + domeApex > 310
                || plinthFloorMin < -56 || plinthFloorMin >= baseY - vaultDepth
                || lights == null || ambient == null || mobs == null || weapons == null) {
            throw new IllegalArgumentException("Invalid World Library layout configuration");
        }
    }

    BlockPos center(int x, int z) {
        return new BlockPos(
                originX + spacing * Math.floorDiv(x - originX + spacing / 2, spacing),
                baseY,
                originZ + spacing * Math.floorDiv(z - originZ + spacing / 2, spacing));
    }

    BlockPos entrancePos(BlockPos center) {
        return center.offset(0, 1, halfExtent - 4);
    }

    boolean isNear(double x, double z, double margin) {
        BlockPos c = center((int) Math.floor(x), (int) Math.floor(z));
        double dx = x - c.getX();
        double dz = z - c.getZ();
        double limit = halfExtent + margin;
        return Math.abs(dx) <= limit && Math.abs(dz) <= limit;
    }

    boolean inside(BlockPos center, BlockPos pos) {
        return Math.abs(pos.getX() - center.getX()) <= halfExtent
                && Math.abs(pos.getZ() - center.getZ()) <= halfExtent
                && pos.getY() >= center.getY() - vaultDepth
                && pos.getY() <= center.getY() + domeApex + 1;
    }

    int clearRadius() {
        return halfExtent + 18;
    }

    int terrainRadius() {
        return clearRadius() + 28;
    }

    int terrainCeiling(int dx, int dz) {
        double r = Math.hypot(dx, dz);
        int floor = baseY - 3;
        if (r <= clearRadius()) return floor;
        double slope = Math.max(0.0, r - clearRadius());
        return floor + (int) Math.floor(slope * 0.55);
    }

    int maxY() {
        return baseY + domeApex;
    }

    int minVaultY() {
        return baseY - vaultDepth;
    }
}
