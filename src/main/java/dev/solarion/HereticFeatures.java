package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class HereticFeatures {

    private static boolean isReplaceableSoil(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT);
    }

    private static boolean isShorelineBlock(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.CLAY);
    }

    private static boolean isValidTreeFloor(BlockState state) {
        return state.is(HereticForest.ASHEN_TURF.get()) || state.is(HereticForest.ASHEN_SOIL.get())
                || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT);
    }

    private static boolean canPlaceLeaf(WorldGenLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.isAir() || s.canBeReplaced() || s.is(HereticForest.ASHEN_LEAVES.get());
    }

    private static double waveNoise(int x, int z, double scale, double phase) {
        double a = Math.sin(x * scale + phase) * Math.cos(z * scale - phase * 0.7);
        double b = Math.sin((x + z) * (scale * 0.55) - phase * 0.4) * 0.5;
        return (a + b) / 1.5; // roughly [-1, 1]
    }

    /** Organic grey ashen turf, soil depth, weathered cobble outcrops, and blended shorelines. */
    static final class AshenGroundFeature extends Feature<NoneFeatureConfiguration> {
        AshenGroundFeature() {
            super(NoneFeatureConfiguration.CODEC);
        }

        @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            WorldGenLevel level = context.level();
            BlockPos origin = context.origin();
            RandomSource random = context.random();
            var ground = HereticForest.SETTINGS.ground();
            int chunkX = origin.getX() & ~15;
            int chunkZ = origin.getZ() & ~15;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            boolean placed = false;

            double cobbleThreshold = 1.0 - Math.min(1.0, ground.cobblePatchChance() * 6.5);
            double soilThreshold = 1.0 - Math.min(1.0, (ground.cobblePatchChance() + ground.gravelPatchChance()) * 7.0);

            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    int x = chunkX + dx;
                    int z = chunkZ + dz;
                    int topY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                    if (topY <= level.getMinBuildHeight() + 1) continue;
                    pos.set(x, topY, z);
                    if (!level.getBiome(pos).is(HereticForest.BIOME)) continue;
                    BlockState topState = level.getBlockState(pos);

                    // Blend bright vanilla river/lake beaches into dark gravel & ashen soil
                    if (isShorelineBlock(topState)) {
                        double shoreNoise = waveNoise(x, z, 0.14, 1.3);
                        BlockState bank = shoreNoise > 0.15
                                ? HereticForest.ASHEN_SOIL.get().defaultBlockState()
                                : Blocks.GRAVEL.defaultBlockState();
                        level.setBlock(pos, bank, 2);
                        placed = true;
                        continue;
                    }
                    if (!isReplaceableSoil(topState)) continue;

                    double patch = waveNoise(x, z, 0.11, 0.5);
                    double detail = waveNoise(x, z, 0.27, 2.1);
                    BlockState surface;
                    if (patch > cobbleThreshold && detail > -0.2) {
                        surface = HereticForest.GOTHIC_COBBLE.get().defaultBlockState();
                    } else if (patch > soilThreshold && detail > 0.25) {
                        surface = Blocks.GRAVEL.defaultBlockState();
                    } else if (detail < -0.58) {
                        surface = HereticForest.ASHEN_SOIL.get().defaultBlockState();
                    } else {
                        surface = HereticForest.ASHEN_TURF.get().defaultBlockState();
                    }
                    level.setBlock(pos, surface, 2);
                    placed = true;

                    int depth = ground.soilDepthMin() + random.nextInt(ground.soilDepthMax() - ground.soilDepthMin() + 1);
                    for (int d = 1; d <= depth; d++) {
                        pos.set(x, topY - d, z);
                        if (isReplaceableSoil(level.getBlockState(pos))) {
                            level.setBlock(pos, HereticForest.ASHEN_SOIL.get().defaultBlockState(), 2);
                        } else {
                            break;
                        }
                    }
                }
            }
            return placed;
        }
    }

    /** Tall gnarled grey Gothic trees and occasional ancient 2x2 ashen oaks with proper trunk spacing. */
    static final class AshenTreeFeature extends Feature<NoneFeatureConfiguration> {
        AshenTreeFeature() {
            super(NoneFeatureConfiguration.CODEC);
        }

        @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            WorldGenLevel level = context.level();
            BlockPos base = context.origin();
            RandomSource random = context.random();
            var cfg = HereticForest.SETTINGS.tree();

            if (!level.getBiome(base).is(HereticForest.BIOME)) return false;
            if (!isValidTreeFloor(level.getBlockState(base.below()))) return false;
            if (!level.isEmptyBlock(base)) return false;

            // Avoid fusing trunks into impassable walls
            int spacing = cfg.minSpacing();
            if (spacing > 0) {
                for (int dx = -spacing; dx <= spacing; dx++) {
                    for (int dz = -spacing; dz <= spacing; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        if (level.getBlockState(base.offset(dx, 1, dz)).is(HereticForest.ASHEN_LOG.get())) {
                            return false;
                        }
                    }
                }
            }

            if (random.nextDouble() < cfg.giantChance() && canPlaceGiant(level, base, cfg.maxHeight() + 5)) {
                return placeGiantTree(level, base, random, cfg);
            }
            return placeSingleTree(level, base, random, cfg);
        }

        private boolean canPlaceGiant(WorldGenLevel level, BlockPos base, int height) {
            if (base.getY() + height + 6 >= level.getMaxBuildHeight()) return false;
            for (int ox = 0; ox <= 1; ox++) {
                for (int oz = 0; oz <= 1; oz++) {
                    BlockPos p = base.offset(ox, 0, oz);
                    if (!isValidTreeFloor(level.getBlockState(p.below()))) return false;
                    if (!level.isEmptyBlock(p)) return false;
                }
            }
            for (int y = 1; y <= height; y++) {
                for (int ox = 0; ox <= 1; ox++) {
                    for (int oz = 0; oz <= 1; oz++) {
                        if (!canPlaceLeaf(level, base.offset(ox, y, oz))) return false;
                    }
                }
            }
            return true;
        }

        private boolean placeGiantTree(WorldGenLevel level, BlockPos base, RandomSource random,
                                       HereticForestRules.TreeSettings cfg) {
            BlockState logY = HereticForest.ASHEN_LOG.get().defaultBlockState();
            BlockState leaves = HereticForest.ASHEN_LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, false);
            int height = cfg.maxHeight() + 2 + random.nextInt(4);

            for (int ox = 0; ox <= 1; ox++) {
                for (int oz = 0; oz <= 1; oz++) {
                    level.setBlock(base.offset(ox, -1, oz), HereticForest.ASHEN_SOIL.get().defaultBlockState(), 2);
                }
            }

            // Thick buttress roots flaring in 4 directions
            BlockPos[] roots = {
                    base.offset(-1, 0, 0), base.offset(-1, 0, 1),
                    base.offset(2, 0, 0), base.offset(2, 0, 1),
                    base.offset(0, 0, -1), base.offset(1, 0, -1),
                    base.offset(0, 0, 2), base.offset(1, 0, 2)
            };
            for (BlockPos rp : roots) {
                if (random.nextFloat() < 0.72f && level.getBlockState(rp).canBeReplaced()
                        && level.getBlockState(rp.below()).isSolid()) {
                    level.setBlock(rp, logY, 2);
                    if (random.nextFloat() < 0.45f && level.getBlockState(rp.above()).isAir()) {
                        level.setBlock(rp.above(), logY, 2);
                    }
                }
            }

            // Thick 2x2 trunk
            for (int y = 0; y < height; y++) {
                for (int ox = 0; ox <= 1; ox++) {
                    for (int oz = 0; oz <= 1; oz++) {
                        level.setBlock(base.offset(ox, y, oz), logY, 2);
                    }
                }
            }

            BlockPos topCenter = base.offset(0, height - 1, 0);
            int branches = 4 + random.nextInt(3);
            Direction[] dirs = Direction.Plane.HORIZONTAL.stream().toArray(Direction[]::new);
            for (int b = 0; b < branches; b++) {
                Direction dir = dirs[(b + random.nextInt(dirs.length)) % dirs.length];
                int len = 3 + random.nextInt(3);
                int startDrop = random.nextInt(5);
                BlockPos cur = topCenter.below(startDrop).offset(random.nextInt(2), 0, random.nextInt(2));
                for (int step = 1; step <= len; step++) {
                    cur = cur.relative(dir);
                    if (step >= 2 && random.nextFloat() < 0.6f) cur = cur.above();
                    if (canPlaceLeaf(level, cur)) {
                        level.setBlock(cur, logY.setValue(RotatedPillarBlock.AXIS, dir.getAxis()), 2);
                    }
                }
                placeCanopyCluster(level, cur, 3, leaves, random, cfg.hangingLeafChance() * 1.25, 3);
            }

            // Grand dark canopy crown
            placeCanopyCluster(level, topCenter.above(2), 3, leaves, random, cfg.hangingLeafChance() * 1.2, 3);
            return true;
        }

        private boolean placeSingleTree(WorldGenLevel level, BlockPos base, RandomSource random,
                                        HereticForestRules.TreeSettings cfg) {
            int height = cfg.minHeight() + random.nextInt(cfg.maxHeight() - cfg.minHeight() + 1);
            if (base.getY() + height + 5 >= level.getMaxBuildHeight()) return false;

            for (int y = 1; y <= height; y++) {
                if (!canPlaceLeaf(level, base.above(y))) return false;
            }

            BlockState logY = HereticForest.ASHEN_LOG.get().defaultBlockState();
            BlockState leaves = HereticForest.ASHEN_LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, false);
            level.setBlock(base.below(), HereticForest.ASHEN_SOIL.get().defaultBlockState(), 2);

            // Exposed gnarled roots
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (random.nextFloat() < 0.65f) {
                    BlockPos rootPos = base.relative(dir);
                    if (level.getBlockState(rootPos).canBeReplaced() && level.getBlockState(rootPos.below()).isSolid()) {
                        level.setBlock(rootPos, logY.setValue(RotatedPillarBlock.AXIS, dir.getAxis()), 2);
                    }
                }
            }

            // Trunk with optional Gothic lean
            boolean gnarled = random.nextDouble() < cfg.gnarledChance();
            Direction lean = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            int leanStart = height / 2;
            BlockPos top = base;
            for (int y = 0; y < height; y++) {
                BlockPos p = base.above(y);
                if (gnarled && y >= leanStart) {
                    p = p.relative(lean, y >= height - 2 ? 2 : 1);
                }
                level.setBlock(p, logY, 2);
                top = p;
            }

            // Spreading crooked branches with irregular ashen canopies
            int branches = cfg.branchMin() + random.nextInt(cfg.branchMax() - cfg.branchMin() + 1);
            Direction[] dirs = Direction.Plane.HORIZONTAL.stream().toArray(Direction[]::new);
            for (int b = 0; b < branches; b++) {
                Direction dir = dirs[(b + random.nextInt(dirs.length)) % dirs.length];
                int len = 2 + random.nextInt(3);
                BlockPos cur = top.below(random.nextInt(3));
                for (int step = 1; step <= len; step++) {
                    cur = cur.relative(dir);
                    if (step >= 2 && random.nextBoolean()) cur = cur.above();
                    if (canPlaceLeaf(level, cur)) {
                        level.setBlock(cur, logY.setValue(RotatedPillarBlock.AXIS, dir.getAxis()), 2);
                    }
                }
                placeCanopyCluster(level, cur, 2, leaves, random, cfg.hangingLeafChance(), 2);
            }

            // Crown canopy
            placeCanopyCluster(level, top.above(), 2, leaves, random, cfg.hangingLeafChance(), 2);
            return true;
        }

        private void placeCanopyCluster(WorldGenLevel level, BlockPos center, int radius,
                                        BlockState leaves, RandomSource random, double hangChance, int maxDrop) {
            for (int dy = -1; dy <= 2; dy++) {
                int r = dy == 2 ? Math.max(1, radius - 1) : radius;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        int distSq = dx * dx + dz * dz;
                        if (distSq > r * r + 1) continue;
                        if (distSq == r * r + 1 && random.nextBoolean()) continue;
                        BlockPos p = center.offset(dx, dy, dz);
                        if (level.getBlockState(p).isAir()) {
                            level.setBlock(p, leaves, 2);
                            if (dy == -1 && random.nextDouble() < hangChance) {
                                int drop = 1 + random.nextInt(maxDrop);
                                for (int k = 1; k <= drop; k++) {
                                    BlockPos below = p.below(k);
                                    if (level.getBlockState(below).isAir()) {
                                        level.setBlock(below, leaves, 2);
                                    } else {
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Collision-free Gothic graveyard plots with corner stone pillars, iron fences, and aligned grave rows. */
    static final class HereticGraveyardFeature extends Feature<NoneFeatureConfiguration> {
        HereticGraveyardFeature() {
            super(NoneFeatureConfiguration.CODEC);
        }

        @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            WorldGenLevel level = context.level();
            BlockPos origin = context.origin();
            RandomSource random = context.random();
            var cfg = HereticForest.SETTINGS.graveyard();

            if (!level.getBiome(origin).is(HereticForest.BIOME)) return false;
            int baseY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ());
            if (baseY <= level.getMinBuildHeight() + 2 || baseY >= level.getMaxBuildHeight() - 6) return false;
            BlockPos center = new BlockPos(origin.getX(), baseY, origin.getZ());
            BlockState floor = level.getBlockState(center.below());
            if (!floor.is(HereticForest.ASHEN_TURF.get()) && !floor.is(HereticForest.ASHEN_SOIL.get())
                    && !floor.is(HereticForest.GOTHIC_COBBLE.get())) {
                return false;
            }

            // Ensure relatively flat terrain and avoid colliding with structures or giant trees
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    int x = center.getX() + dx;
                    int z = center.getZ() + dz;
                    int h = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                    if (Math.abs(h - baseY) > 2) return false;
                    BlockState check = level.getBlockState(new BlockPos(x, h, z));
                    if (check.is(HereticForest.ASHEN_PLANKS.get())
                            || check.is(HereticForest.GRAVESTONE.get())
                            || check.is(HereticForest.STONE_CROSS.get())
                            || check.is(HereticForest.ASHEN_LOG.get())) {
                        return false;
                    }
                }
            }

            Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(random);

            // Corner stone pillars, perimeter wrought iron fence, weathered cobble base
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    int x = center.getX() + dx;
                    int z = center.getZ() + dz;
                    int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                    BlockPos groundPos = new BlockPos(x, y - 1, z);
                    boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                    boolean border = Math.abs(dx) == 3 || Math.abs(dz) == 3;

                    if (corner) {
                        level.setBlock(groundPos, HereticForest.GOTHIC_COBBLE.get().defaultBlockState(), 2);
                        BlockPos pillar = groundPos.above();
                        if (level.getBlockState(pillar).canBeReplaced()) {
                            level.setBlock(pillar, HereticForest.GOTHIC_COBBLE.get().defaultBlockState(), 2);
                            if (random.nextDouble() < cfg.lanternChance() && level.getBlockState(pillar.above()).isAir()) {
                                level.setBlock(pillar.above(), HereticForest.GOTHIC_LANTERN.get().defaultBlockState(), 2);
                            }
                        }
                    } else if (border) {
                        if (random.nextDouble() < cfg.fenceChance() && !(dx == 0 && (dz == 3 || dz == -3))) {
                            BlockPos fencePos = groundPos.above();
                            if (level.getBlockState(fencePos).canBeReplaced()) {
                                level.setBlock(groundPos, HereticForest.GOTHIC_COBBLE.get().defaultBlockState(), 2);
                                level.setBlock(fencePos, HereticForest.IRON_FENCE.get().defaultBlockState(), 2);
                            }
                        }
                    } else if (dx == 0 || random.nextFloat() < 0.28f) {
                        level.setBlock(groundPos, HereticForest.GOTHIC_COBBLE.get().defaultBlockState(), 2);
                    }
                }
            }

            // Aligned grave rows facing the same direction
            int targetGraves = cfg.minGraves() + random.nextInt(cfg.maxGraves() - cfg.minGraves() + 1);
            int placed = 0;
            int[][] slots = {
                    {-2, -1}, {0, -1}, {2, -1},
                    {-2, 1}, {0, 1}, {2, 1}
            };
            for (int[] slot : slots) {
                if (placed >= targetGraves) break;
                if (placed > 0 && random.nextFloat() < 0.18f) continue;
                int x = center.getX() + (facing.getAxis() == Direction.Axis.Z ? slot[0] : slot[1]);
                int z = center.getZ() + (facing.getAxis() == Direction.Axis.Z ? slot[1] : slot[0]);
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                BlockPos pos = new BlockPos(x, y, z);
                if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.below()).isSolid()) continue;

                BlockState monument = (random.nextDouble() < cfg.crossChance()
                        ? HereticForest.STONE_CROSS.get()
                        : HereticForest.GRAVESTONE.get())
                        .defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
                level.setBlock(pos, monument, 2);

                BlockPos mound = pos.relative(facing).below();
                if (level.getBlockState(mound).isSolid()) {
                    level.setBlock(mound, HereticForest.ASHEN_SOIL.get().defaultBlockState(), 2);
                    BlockPos plantPos = mound.above();
                    if (level.getBlockState(plantPos).isAir()) {
                        double roll = random.nextDouble();
                        if (roll < cfg.nightshadeChance()) {
                            level.setBlock(plantPos, HereticForest.PALE_NIGHTSHADE.get().defaultBlockState(), 2);
                        } else if (roll < cfg.nightshadeChance() + cfg.briarChance()) {
                            level.setBlock(plantPos, HereticForest.BLOOD_BRIAR.get().defaultBlockState(), 2);
                        }
                    }
                }
                placed++;
            }

            return placed > 0;
        }
    }

    /** Scattered atmospheric Gothic storytelling props: fallen logs, ruined stone pillars, and lone foggy graves. */
    static final class HereticPropsFeature extends Feature<NoneFeatureConfiguration> {
        HereticPropsFeature() {
            super(NoneFeatureConfiguration.CODEC);
        }

        @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            WorldGenLevel level = context.level();
            BlockPos origin = context.origin();
            RandomSource random = context.random();
            var cfg = HereticForest.SETTINGS.props();

            if (!level.getBiome(origin).is(HereticForest.BIOME)) return false;
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ());
            if (y <= level.getMinBuildHeight() + 2 || y >= level.getMaxBuildHeight() - 6) return false;
            BlockPos pos = new BlockPos(origin.getX(), y, origin.getZ());
            if (!isValidTreeFloor(level.getBlockState(pos.below())) || !level.isEmptyBlock(pos)) return false;

            double total = cfg.fallenLogChance() + cfg.ruinedPillarChance() + cfg.loneGraveChance();
            if (total <= 0) return false;
            double roll = random.nextDouble() * total;
            if (roll < cfg.fallenLogChance()) {
                return placeFallenLog(level, pos, random);
            } else if (roll < cfg.fallenLogChance() + cfg.ruinedPillarChance()) {
                return placeRuinedPillar(level, pos, random, cfg.lanternOnPillarChance());
            } else {
                return placeLoneGrave(level, pos, random);
            }
        }

        private boolean placeFallenLog(WorldGenLevel level, BlockPos pos, RandomSource random) {
            Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            BlockState log = HereticForest.ASHEN_LOG.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, dir.getAxis());
            int len = 3 + random.nextInt(3);

            // Stump slightly separated from fallen trunk
            BlockPos stump = pos.relative(dir.getOpposite(), 2);
            if (level.getBlockState(stump.below()).isSolid() && level.isEmptyBlock(stump)) {
                level.setBlock(stump, HereticForest.ASHEN_LOG.get().defaultBlockState(), 2);
            }

            int placed = 0;
            for (int i = 0; i < len; i++) {
                BlockPos cur = pos.relative(dir, i);
                if (!level.getBlockState(cur.below()).isSolid() || !level.isEmptyBlock(cur)) break;
                level.setBlock(cur, log, 2);
                placed++;
                BlockPos above = cur.above();
                if (level.isEmptyBlock(above) && random.nextFloat() < 0.4f) {
                    BlockState flora = random.nextFloat() < 0.35f
                            ? HereticForest.PALE_NIGHTSHADE.get().defaultBlockState()
                            : (random.nextFloat() < 0.5f
                            ? HereticForest.BLOOD_BRIAR.get().defaultBlockState()
                            : HereticForest.WITHERED_GRASS.get().defaultBlockState());
                    level.setBlock(above, flora, 2);
                }
            }
            return placed > 0;
        }

        private boolean placeRuinedPillar(WorldGenLevel level, BlockPos pos, RandomSource random, double lanternChance) {
            BlockState cobble = HereticForest.GOTHIC_COBBLE.get().defaultBlockState();
            int height = 2 + random.nextInt(3);
            for (int i = 0; i < height; i++) {
                if (!level.isEmptyBlock(pos.above(i))) return false;
            }
            level.setBlock(pos.below(), cobble, 2);
            for (int i = 0; i < height; i++) {
                level.setBlock(pos.above(i), cobble, 2);
            }
            if (random.nextDouble() < lanternChance && level.isEmptyBlock(pos.above(height))) {
                level.setBlock(pos.above(height), HereticForest.GOTHIC_LANTERN.get().defaultBlockState(), 2);
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos side = pos.relative(dir);
                if (level.getBlockState(side.below()).isSolid() && level.isEmptyBlock(side)) {
                    if (random.nextFloat() < 0.5f) {
                        level.setBlock(side, HereticForest.IRON_FENCE.get().defaultBlockState(), 2);
                    } else if (random.nextFloat() < 0.45f) {
                        level.setBlock(side, cobble, 2);
                    }
                }
            }
            return true;
        }

        private boolean placeLoneGrave(WorldGenLevel level, BlockPos pos, RandomSource random) {
            Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            BlockState monument = (random.nextFloat() < 0.4f
                    ? HereticForest.STONE_CROSS.get()
                    : HereticForest.GRAVESTONE.get())
                    .defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
            level.setBlock(pos, monument, 2);

            BlockPos mound = pos.relative(facing).below();
            if (level.getBlockState(mound).isSolid()) {
                level.setBlock(mound, HereticForest.ASHEN_SOIL.get().defaultBlockState(), 2);
                BlockPos above = mound.above();
                if (level.isEmptyBlock(above)) {
                    level.setBlock(above, HereticForest.PALE_NIGHTSHADE.get().defaultBlockState(), 2);
                }
            }
            return true;
        }
    }
}
