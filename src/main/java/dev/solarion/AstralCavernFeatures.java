package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayList;
import java.util.List;

final class AstralCavernFeatures {
    private static boolean isHostRock(BlockState state) {
        return state.is(Blocks.STONE)
                || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.TUFF)
                || state.is(Blocks.ANDESITE)
                || state.is(Blocks.DIORITE)
                || state.is(Blocks.GRANITE)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.DRIPSTONE_BLOCK);
    }

    private static double waveNoise(int x, int y, int z) {
        return Math.sin(x * 0.23 + y * 0.17) * Math.cos(z * 0.21 - y * 0.19)
                + 0.5 * Math.sin((x + z) * 0.11 + y * 0.31);
    }

    static final class AstralCavernFeature extends Feature<NoneFeatureConfiguration> {
        AstralCavernFeature() {
            super(NoneFeatureConfiguration.CODEC);
        }

        @Override
        public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
            WorldGenLevel level = ctx.level();
            RandomSource random = ctx.random();
            var cfg = AstralCavern.SETTINGS.scenery();

            int baseX = ctx.origin().getX() & ~15;
            int baseZ = ctx.origin().getZ() & ~15;
            if (AstralCavern.isInsideMagicStoneCave(level.getLevel(), baseX + 8, baseZ + 8)) return false;
            int minY = Math.max(level.getMinBuildHeight() + 2, cfg.minY());
            int maxY = Math.min(level.getMaxBuildHeight() - 2, cfg.maxY());
            if (maxY <= minY + 4) return false;

            // Fast 4x4x4 biome quart cache (64x fewer biome lookups)
            int qMinY = minY >> 2;
            int qMaxY = maxY >> 2;
            int qHeight = qMaxY - qMinY + 1;
            boolean[][][] inBiome = new boolean[4][qHeight][4];
            boolean[][][] passage = new boolean[4][qHeight][4];
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int qx = 0; qx < 4; qx++) {
                for (int qz = 0; qz < 4; qz++) {
                    for (int qy = 0; qy < qHeight; qy++) {
                        cursor.set(baseX + qx * 4 + 2, (qMinY + qy) * 4 + 2, baseZ + qz * 4 + 2);
                        boolean hit = level.getBiome(cursor).is(AstralCavern.BIOME);
                        inBiome[qx][qy][qz] = hit;
                    }
                }
            }

            // Carve interconnected wide chambers & winding corridors within Astral Cavern biome quarts
            var layout = AstralCavern.SETTINGS.layout();
            long seed = level.getSeed();
            int cellSize = layout.cellSize();
            int centerGx = Math.floorDiv(baseX + 8, cellSize);
            int centerGz = Math.floorDiv(baseZ + 8, cellSize);
            AstralCavernRules.ChamberNode[][] nodes = new AstralCavernRules.ChamberNode[3][3];
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    nodes[dx + 1][dz + 1] = AstralCavern.room(level.getLevel(), centerGx + dx, centerGz + dz);
                }
            }
            record CorridorEdge(AstralCavernRules.ChamberNode a, AstralCavernRules.ChamberNode b, long edgeSeed) {}
            List<CorridorEdge> edges = new ArrayList<>();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int gx1 = centerGx + dx, gz1 = centerGz + dz;
                    var na = nodes[dx + 1][dz + 1];
                    int[][] steps = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
                    for (int[] st : steps) {
                        int nx = dx + st[0], nz = dz + st[1];
                        if (nx < -1 || nx > 1 || nz < -1 || nz > 1) continue;
                        int gx2 = centerGx + nx, gz2 = centerGz + nz;
                        if (AstralCavernRules.hasCorridor(seed, gx1, gz1, gx2, gz2, layout)) {
                            var nb = nodes[nx + 1][nz + 1];
                            if (na == null || nb == null) continue;
                            double minEx = Math.min(na.cx(), nb.cx()) - 10.0;
                            double maxEx = Math.max(na.cx(), nb.cx()) + 10.0;
                            double minEz = Math.min(na.cz(), nb.cz()) - 10.0;
                            double maxEz = Math.max(na.cz(), nb.cz()) + 10.0;
                            if (baseX + 16 >= minEx && baseX <= maxEx && baseZ + 16 >= minEz && baseZ <= maxEz) {
                                edges.add(new CorridorEdge(na, nb, AstralCavernRules.edgeSeed(seed, gx1, gz1, gx2, gz2)));
                            }
                        }
                    }
                }
            }

            List<AstralCavernRules.ChamberNode> nearbyChambers = new ArrayList<>();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    var n = nodes[dx + 1][dz + 1];
                    if (n == null) continue;
                    if (baseX + 16 >= n.cx() - n.rx() - 2 && baseX <= n.cx() + n.rx() + 2
                            && baseZ + 16 >= n.cz() - n.rz() - 2 && baseZ <= n.cz() + n.rz() + 2) {
                        nearbyChambers.add(n);
                    }
                }
            }

            if (nearbyChambers.isEmpty() && edges.isEmpty()) return false;
            int carvedCount = 0;
            int[][] walkingY = new int[16][16];
            for (var row : walkingY) java.util.Arrays.fill(row, minY-2);
            for (int lx = 0; lx < 16; lx++) {
                int wx = baseX + lx;
                int qx = lx >> 2;
                for (int lz = 0; lz < 16; lz++) {
                    int wz = baseZ + lz;
                    int qz = lz >> 2;
                    boolean belowOpen = false;
                    for (int y = minY + 1; y <= maxY - 1; y++) {
                        int qy = (y >> 2) - qMinY;
                        boolean open = false;
                        for (var n : nearbyChambers) {
                            if (AstralCavernRules.insideChamber(wx, y, wz, n)) {
                                open = true;
                                break;
                            }
                        }
                        if (!open) {
                            for (var edge : edges) {
                                if (AstralCavernRules.insideCorridor(wx, y, wz, edge.a(), edge.b(), edge.edgeSeed(), layout)) {
                                    open = true;
                                    break;
                                }
                            }
                        }
                        if (!open) {
                            belowOpen = false;
                            continue;
                        }
                        cursor.set(wx, y, wz);
                        inBiome[qx][qy][qz] = true;
                        passage[qx][qy][qz] = true;
                        if (!belowOpen) {
                            // Bridge pre-existing ravines and aquifers at the same height as the tunnel.
                            walkingY[lx][lz] = y;
                            var floor = cursor.below();
                            var support = level.getBlockState(floor);
                            if (support.isAir() || support.liquid())
                                level.setBlock(floor, Blocks.DEEPSLATE.defaultBlockState(), 2);
                            inBiome[qx][((y-1)>>2)-qMinY][qz] = true;
                            passage[qx][((y-1)>>2)-qMinY][qz] = true;
                        }
                        belowOpen = true;
                        BlockState cur = level.getBlockState(cursor);
                        if (cur.isAir() || cur.is(Blocks.BEDROCK) || cur.hasBlockEntity()) continue;
                        level.setBlock(cursor, Blocks.CAVE_AIR.defaultBlockState(), 2);
                        carvedCount++;
                    }
                }
            }

            // Keep gravity, spawning and fog in sync with the carved rooms, including their floors.
            var chunk = level.getChunk(ctx.origin());
            var biome = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME)
                    .getHolderOrThrow(AstralCavern.BIOME);
            for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                var section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
                var original = section.getBiomes();
                section.fillBiomesFromNoise((qx, qy, qz, sampler) ->
                        qy >= qMinY && qy <= qMaxY && passage[qx & 3][qy - qMinY][qz & 3]
                                ? biome : original.get(qx & 3, qy & 3, qz & 3),
                        level.getLevel().getChunkSource().randomState().sampler(), baseX >> 2, sy * 4, baseZ >> 2);
            }

            BlockState voidstone = AstralCavern.ASTRAL_VOIDSTONE.get().defaultBlockState();
            BlockState starflow = AstralCavern.STARFLOW_STONE.get().defaultBlockState();
            BlockState nebula = AstralCavern.NEBULA_CRYSTAL_BLOCK.get().defaultBlockState();
            BlockState moss = AstralCavern.STARDUST_MOSS.get().defaultBlockState();
            BlockState rift = AstralCavern.STAR_RIFT_BLOCK.get().defaultBlockState();
            BlockState cluster = AstralCavern.STARLIGHT_CLUSTER.get().defaultBlockState();
            BlockState orb = AstralCavern.CELESTIAL_ORB_BLOCK.get().defaultBlockState();
            BlockState vineMid = AstralCavern.STARDUST_VINE.get().defaultBlockState()
                    .setValue(AstralCavern.StardustVineBlock.TIP, false);
            BlockState vineTip = AstralCavern.STARDUST_VINE.get().defaultBlockState()
                    .setValue(AstralCavern.StardustVineBlock.TIP, true);

            List<BlockPos> flatFloors = new ArrayList<>();
            List<BlockPos> vaultCenters = new ArrayList<>();
            int placed = 0;

            for (int lx = 0; lx < 16; lx++) {
                int wx = baseX + lx;
                int qx = lx >> 2;
                for (int lz = 0; lz < 16; lz++) {
                    int wz = baseZ + lz;
                    int qz = lz >> 2;
                    for (int y = minY; y <= maxY; y++) {
                        int qy = (y >> 2) - qMinY;
                        if (!inBiome[qx][qy][qz]) continue;

                        cursor.set(wx, y, wz);
                        BlockState cur = level.getBlockState(cursor);
                        if (!isHostRock(cur)) continue;

                        boolean airUp = y + 1 <= maxY && level.getBlockState(cursor.above()).isAir();
                        boolean airDown = y - 1 >= minY && level.getBlockState(cursor.below()).isAir();
                        boolean airN = lz > 0 && level.getBlockState(cursor.north()).isAir();
                        boolean airS = lz < 15 && level.getBlockState(cursor.south()).isAir();
                        boolean airW = lx > 0 && level.getBlockState(cursor.west()).isAir();
                        boolean airE = lx < 15 && level.getBlockState(cursor.east()).isAir();
                        boolean airHoriz = airN || airS || airW || airE;
                        if (!airUp && !airDown && !airHoriz) continue;

                        double n = waveNoise(wx, y, wz);
                        BlockState chosen;
                        if (airUp && !airDown && random.nextDouble() < cfg.mossChance()) {
                            chosen = n > cfg.starflowThreshold() ? starflow : moss;
                        } else if (n > cfg.starflowThreshold()) {
                            chosen = starflow;
                        } else if (random.nextDouble() < cfg.nebulaVeinChance()) {
                            chosen = nebula;
                        } else if ((airHoriz || airDown) && random.nextDouble() < cfg.starRiftChance()
                                && isBackedBySolid(level, cursor, airUp, airDown, airN, airS, airW, airE)) {
                            chosen = rift;
                        } else {
                            chosen = voidstone;
                        }

                        BlockPos pos = cursor.immutable();
                        level.setBlock(pos, chosen, 2);
                        placed++;

                        // Keep the walking surface clear of crystals, pools and pillars.
                        if (airUp && walkingY[lx][lz] == y + 1) {
                            boolean lane = false;
                            for (var edge : edges) {
                                if (AstralCavernRules.insideCorridor(wx, y+1, wz, edge.a(), edge.b(), edge.edgeSeed(), layout)) {
                                    lane = true;
                                    break;
                                }
                            }
                            for (var room : nearbyChambers)
                                if (Math.hypot(wx-room.cx(), wz-room.cz()) <= layout.corridorRadius()) lane = true;
                            if (lane) continue;
                        }

                        // Candidate landmark spots strictly inside chunk interior
                        if (airUp && lx >= 3 && lx <= 12 && lz >= 3 && lz <= 12) {
                            flatFloors.add(pos);
                            int clear = airClearanceUp(level, pos.above(), Math.min(maxY, y + 12));
                            if (clear >= 8) vaultCenters.add(pos.above(clear / 2));
                        }

                        // Upward crystal clusters
                        if (airUp && random.nextDouble() < cfg.clusterChance() && level.isEmptyBlock(pos.above())) {
                            level.setBlock(pos.above(), cluster.setValue(AstralCavern.StarlightClusterBlock.FACING, Direction.UP), 2);
                        }
                        // Wall crystal clusters
                        if (airHoriz && random.nextDouble() < cfg.clusterChance() * 0.65) {
                            Direction dir = airN ? Direction.NORTH : airS ? Direction.SOUTH : airW ? Direction.WEST : Direction.EAST;
                            BlockPos target = pos.relative(dir);
                            if (level.isEmptyBlock(target)) {
                                level.setBlock(target, cluster.setValue(AstralCavern.StarlightClusterBlock.FACING, dir), 2);
                            }
                        }
                        // Ceiling crystal clusters & hanging stardust vines
                        if (airDown) {
                            BlockPos below = pos.below();
                            if (level.isEmptyBlock(below)) {
                                if (random.nextDouble() < cfg.vineChance()) {
                                    int maxLen = cfg.vineMinLen() + random.nextInt(cfg.vineMaxLen() - cfg.vineMinLen() + 1);
                                    int actual = 0;
                                    while (actual < maxLen && y - 1 - actual > minY + 1
                                            && y - 1 - actual >= walkingY[lx][lz] + 3
                                            && level.isEmptyBlock(pos.below(actual + 1))) {
                                        actual++;
                                    }
                                    for (int i = 1; i <= actual; i++) {
                                        level.setBlock(pos.below(i), i == actual ? vineTip : vineMid, 2);
                                    }
                                } else if (random.nextDouble() < cfg.clusterChance() * 0.9) {
                                    level.setBlock(below, cluster.setValue(AstralCavern.StarlightClusterBlock.FACING, Direction.DOWN), 2);
                                }
                            }
                        }
                    }
                }
            }

            // Star-mirror pool landmark
            if (!flatFloors.isEmpty() && random.nextDouble() < cfg.poolChance()) {
                BlockPos center = flatFloors.get(random.nextInt(flatFloors.size()));
                placeStarPool(level, center, baseX, baseZ, rift, nebula);
            }

            // Floating celestial ring landmark
            if (!vaultCenters.isEmpty() && random.nextDouble() < cfg.floatingRingChance()) {
                BlockPos center = vaultCenters.get(random.nextInt(vaultCenters.size()));
                placeFloatingRing(level, center, baseX, baseZ, random.nextBoolean(), nebula, starflow, orb);
            }

            // Constellation spire/pillar landmark
            if (!flatFloors.isEmpty() && random.nextDouble() < cfg.pillarChance()) {
                BlockPos base = flatFloors.get(random.nextInt(flatFloors.size()));
                int clear = airClearanceUp(level, base.above(), Math.min(maxY, base.getY() + 11));
                if (clear >= 6) {
                    int h = Math.min(clear - 1, 5 + random.nextInt(5));
                    for (int i = 1; i <= h; i++) {
                        BlockPos p = base.above(i);
                        BlockState s = (i % 3 == 0) ? starflow : (i == h - 1 ? nebula : voidstone);
                        level.setBlock(p, s, 2);
                    }
                    level.setBlock(base.above(h + 1), orb, 2);
                }
            }

            return placed > 0 || carvedCount > 0;
        }

        private static boolean isBackedBySolid(WorldGenLevel level, BlockPos pos,
                                               boolean airUp, boolean airDown, boolean airN, boolean airS, boolean airW, boolean airE) {
            int airSides = (airUp ? 1 : 0) + (airDown ? 1 : 0) + (airN ? 1 : 0)
                    + (airS ? 1 : 0) + (airW ? 1 : 0) + (airE ? 1 : 0);
            if (airSides >= 4) return false;
            return !level.getBlockState(pos.above()).isAir() || !level.getBlockState(pos.below()).isAir();
        }

        private static int airClearanceUp(WorldGenLevel level, BlockPos start, int maxY) {
            int count = 0;
            BlockPos.MutableBlockPos p = start.mutable();
            while (p.getY() <= maxY && level.getBlockState(p).isAir()) {
                count++;
                p.move(Direction.UP);
            }
            return count;
        }

        private static void placeStarPool(WorldGenLevel level, BlockPos center, int baseX, int baseZ,
                                          BlockState rift, BlockState nebula) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 > 5) continue;
                    int wx = center.getX() + dx;
                    int wz = center.getZ() + dz;
                    if (wx < baseX + 1 || wx > baseX + 14 || wz < baseZ + 1 || wz > baseZ + 14) continue;
                    BlockPos floor = new BlockPos(wx, center.getY(), wz);
                    BlockPos below = floor.below();
                    if (!level.getBlockState(floor).isSolidRender(level, floor)) continue;
                    if (!level.getBlockState(floor.above()).isAir()) continue;
                    if (d2 <= 2) {
                        level.setBlock(floor, Blocks.WATER.defaultBlockState(), 2);
                        level.setBlock(below, rift, 2);
                    } else {
                        level.setBlock(floor, nebula, 2);
                    }
                }
            }
        }

        private static void placeFloatingRing(WorldGenLevel level, BlockPos center, int baseX, int baseZ,
                                              boolean alongX, BlockState nebula, BlockState starflow, BlockState orb) {
            if (center.getX() < baseX + 3 || center.getX() > baseX + 12
                    || center.getZ() < baseZ + 3 || center.getZ() > baseZ + 12) return;
            for (int dy = -2; dy <= 2; dy++) {
                for (int d = -2; d <= 2; d++) {
                    int dist = Math.abs(dy) + Math.abs(d);
                    if (dist != 2 && !(Math.abs(dy) == 2 && Math.abs(d) == 1) && !(Math.abs(d) == 2 && Math.abs(dy) == 1)) {
                        continue;
                    }
                    BlockPos p = alongX ? center.offset(d, dy, 0) : center.offset(0, dy, d);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, dist == 2 ? starflow : nebula, 2);
                    }
                }
            }
            if (level.getBlockState(center).isAir()) {
                level.setBlock(center, orb, 2);
            }
        }
    }
}
