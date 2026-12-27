package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Grand sprawling weathered Japanese horror shrine precinct (~52x58) using all 19 high-res 32x32 shrine blocks.
 * Strictly leaves Codex's AbandonedShrine, ShrineSite, ShrineChest, ShrineCycle, and ShrineRules untouched.
 */
final class ShrineArchitecture extends ShrineContent {
    private static final DustParticleOptions FOXFIRE_DUST =
            new DustParticleOptions(new Vector3f(0.45f, 0.88f, 1.0f), 1.6f);
    private static final DustParticleOptions SEAL_DUST =
            new DustParticleOptions(new Vector3f(0.92f, 0.18f, 0.30f), 1.8f);

    @Override
    public void place(ServerLevel world, ShrineSite site) {
        BlockPos c = site.center();
        BlockPos hall = site.hall();
        BlockPos chest = site.chest();
        BlockPos boss = site.boss();
        int cy = c.getY();

        // 1) Broad stepped approach & grand central combat courtyard (~52x58 footprint)
        for (int dz = -20; dz <= 29; dz++) {
            for (int dx = -24; dx <= 24; dx++) {
                boolean onApproach = Math.abs(dx) <= 4 && dz >= 13 && dz <= 29;
                boolean onCourtyard = Math.abs(dx) <= 15 && dz >= -10 && dz <= 13;
                boolean onWingPath = Math.abs(dz + 3) <= 3 && Math.abs(dx) <= 18;
                boolean onOuterPlaza = Math.hypot(dx * 0.78, (dz - 3) * 0.72) <= 20.5;
                if (!onApproach && !onCourtyard && !onWingPath && !onOuterPlaza) continue;

                BlockPos top = new BlockPos(c.getX() + dx, cy - 1, c.getZ() + dz);
                fillFoundation(world, top);
                boolean edge = (onApproach && Math.abs(dx) == 4) || (onCourtyard && Math.abs(dx) == 15);
                world.setBlockAndUpdate(top, edge
                        ? ShrineDungeon.MOSSY_STONE.get().defaultBlockState()
                        : stoneVariant(dx, dz));
                clearAir(world, top.above(), 9);
            }
        }

        // Low weathered Tamagaki (玉垣) stone boundary walls around central courtyard (leaving wide openings!)
        buildTamagaki(world, c, cy);

        // 2) Grand Outer First Torii (一の鳥居) at south entrance (z = +28) — 11w x 10h
        buildGrandTorii(world, new BlockPos(c.getX(), cy, c.getZ() + 28), 4, 8, true);
        // Twin guardian Komainu statues flanking the entrance
        placeKomainu(world, new BlockPos(c.getX() - 6, cy, c.getZ() + 27), Direction.SOUTH);
        placeKomainu(world, new BlockPos(c.getX() + 6, cy, c.getZ() + 27), Direction.SOUTH);

        // 3) Inner Second Torii (二の鳥居) at z = +19
        buildGrandTorii(world, new BlockPos(c.getX(), cy, c.getZ() + 19), 3, 6, false);

        // 4) Approach Kasuga Stone Lanterns (rhythmic avenue leading north)
        int[][] lanternOffsets = {
                {-5, 25}, {5, 25}, {-5, 21}, {5, 21},
                {-5, 15}, {5, 15}, {-8, 10}, {8, 10},
                {-10, 3}, {10, 3}, {-9, -5}, {9, -5},
                {-6, -9}, {6, -9}
        };
        for (int[] off : lanternOffsets) {
            BlockPos lp = new BlockPos(c.getX() + off[0], cy, c.getZ() + off[1]);
            placeLantern(world, lp, 0);
        }

        // 5) West Grand Temizuya (手水舎) water pavilion & adjacent ema rack
        buildTemizuya(world, new BlockPos(c.getX() - 11, cy, c.getZ() + 16));

        // 6) East Ema Gallery & Ofuda-wrapped cursed pillar alcove
        buildEmaGallery(world, new BlockPos(c.getX() + 11, cy, c.getZ() + 16));

        // 7) Dead gnarled spirit trees framing the outer corners
        buildSpiritTree(world, new BlockPos(c.getX() - 13, cy, c.getZ() + 23));
        buildSpiritTree(world, new BlockPos(c.getX() + 13, cy, c.getZ() + 23));
        buildSpiritTree(world, new BlockPos(c.getX() - 16, cy, c.getZ() + 9));
        buildSpiritTree(world, new BlockPos(c.getX() + 16, cy, c.getZ() + 9));

        // 8) Monumental Honden Main Hall (本殿) + flanking Haiden Worship Wings (拝殿)
        buildMainHall(world, hall, chest);
        buildHaidenWings(world, hall);

        // 9) Grand courtyard Foxfire Braziers & twin inner Komainu guardians framing Nine-Tails boss arena
        int[][] brazierOffsets = {{-5, -4}, {5, -4}, {-6, -1}, {6, -1}, {-4, -9}, {4, -9}};
        for (int[] off : brazierOffsets) {
            BlockPos bp = new BlockPos(c.getX() + off[0], cy, c.getZ() + off[1]);
            fillFoundation(world, bp.below());
            world.setBlockAndUpdate(bp.below(), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
            world.setBlockAndUpdate(bp, ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        }
        placeKomainu(world, new BlockPos(hall.getX() - 4, hall.getY(), hall.getZ() + 5), Direction.SOUTH);
        placeKomainu(world, new BlockPos(hall.getX() + 4, hall.getY(), hall.getZ() + 5), Direction.SOUTH);

        // 10) Three Spacious Sub-Shrine Compounds (Oni / Tengu / Kappa Pond)
        buildOniCompound(world, site.shrines().get(0));
        buildTenguCompound(world, site.shrines().get(1));
        buildKappaSanctum(world, site.shrines().get(2));

        // 11) Guarantee wide unobstructed spawn clearance at every anchor (w.noCollision(mob))
        ensureSpawnClearance(world, boss, 3, 7);
        for (BlockPos sp : site.shrines()) ensureSpawnClearance(world, sp, 2, 6);
        for (BlockPos pp : site.patrol()) ensureSpawnClearance(world, pp, 2, 6);

        // 12) Initial sealed visual & lighting state
        sealChanged(world, site, true, false);
    }

    @Override
    public void restore(ServerLevel world, ShrineSite site, boolean sealed, boolean entryAllowed) {
        if (world.getBlockState(site.chest()).is(Blocks.BARREL)) {
            place(world, site);
        }
        applyPrecinctState(world, site, sealed, entryAllowed, false);
    }

    @Override
    public void sealChanged(ServerLevel world, ShrineSite site, boolean sealed, boolean entryAllowed) {
        applyPrecinctState(world, site, sealed, entryAllowed, !sealed && !entryAllowed);
    }

    @Override
    public void emerged(ServerLevel world, ShrineSite site, Mob boss) {
        BlockPos start = site.hall().offset(0, 1, 3);
        BlockPos target = site.boss();
        double dx = (target.getX() + 0.5) - (start.getX() + 0.5);
        double dz = (target.getZ() + 0.5) - (start.getZ() + 0.5);
        double dist = Math.max(0.01, Math.hypot(dx, dz));
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);

        boss.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, yaw, 0f);
        boss.setDeltaMovement(dx / dist * 0.65, 0.58, dz / dist * 0.65);
        boss.hurtMarked = true;
        boss.fallDistance = 0;

        Vec3 burstPos = new Vec3(start.getX() + 0.5, start.getY() + 1.2, start.getZ() + 0.5);
        world.sendParticles(FOXFIRE_DUST, burstPos.x, burstPos.y, burstPos.z, 40, 1.6, 1.2, 1.6, 0.08);
        world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, burstPos.x, burstPos.y, burstPos.z, 30, 1.2, 0.9, 1.2, 0.08);
        world.sendParticles(ParticleTypes.LARGE_SMOKE, burstPos.x, burstPos.y, burstPos.z, 26, 1.3, 0.9, 1.3, 0.05);
        world.playSound(null, start, ShrineDungeon.SFX_FOX_ROAR.get(), SoundSource.HOSTILE, 2.0f, 1.0f);

        for (ServerPlayer sp : world.players()) {
            if (sp.distanceToSqr(burstPos) <= 64.0 * 64.0) {
                PlayerSync.startCircle(sp, new SigilStart(
                        "shrine_tail_sweep_sigil", world.getGameTime(), boss.getId(),
                        new Vec3(target.getX() + 0.5, target.getY() + 0.15, target.getZ() + 0.5),
                        0f, -90f, world.random.nextLong()));
            }
        }
    }

    // -----------------------------------------------------------------------
    // Precinct State Updates
    // -----------------------------------------------------------------------
    private static void applyPrecinctState(ServerLevel world, ShrineSite site,
                                           boolean sealed, boolean entryAllowed, boolean unsealFx) {
        BlockPos hall = site.hall();
        int doorZ = hall.getZ() + 3;
        BlockState barrier = sealed
                ? ShrineDungeon.SEAL_BARRIER.get().defaultBlockState()
                : Blocks.AIR.defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                world.setBlockAndUpdate(new BlockPos(hall.getX() + dx, hall.getY() + dy, doorZ), barrier);
            }
        }

        int lightState = sealed ? 0 : (entryAllowed ? 2 : 1);
        BlockPos c = site.center();
        for (int dz = -24; dz <= 32; dz++) {
            for (int dx = -26; dx <= 26; dx++) {
                BlockPos probe = c.offset(dx, 0, dz);
                if (!world.hasChunkAt(probe)) continue;
                for (int dy = -8; dy <= 14; dy++) {
                    BlockPos p = c.offset(dx, dy, dz);
                    BlockState st = world.getBlockState(p);
                    if (st.is(ShrineDungeon.STONE_LANTERN.get())
                            && st.getValue(ShrineDungeon.ShrineStoneLanternBlock.STATE) != lightState) {
                        world.setBlockAndUpdate(p, st.setValue(ShrineDungeon.ShrineStoneLanternBlock.STATE, lightState));
                    }
                }
            }
        }

        if (unsealFx) {
            Vec3 fx = new Vec3(hall.getX() + 0.5, hall.getY() + 1.6, doorZ + 0.5);
            world.sendParticles(SEAL_DUST, fx.x, fx.y, fx.z, 44, 1.6, 1.4, 0.8, 0.12);
            world.sendParticles(FOXFIRE_DUST, fx.x, fx.y, fx.z, 32, 1.4, 1.1, 0.8, 0.08);
            world.playSound(null, hall, ShrineDungeon.SFX_SEAL_BREAK.get(), SoundSource.BLOCKS, 1.9f, 1.0f);
            for (ServerPlayer sp : world.players()) {
                if (sp.distanceToSqr(fx) <= 64.0 * 64.0) {
                    PlayerSync.startCircle(sp, new SigilStart(
                            "shrine_seal_break_sigil", world.getGameTime(), -1,
                            fx, 0f, 0f, world.random.nextLong()));
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Grand Architectural Builders
    // -----------------------------------------------------------------------
    private static void buildGrandTorii(ServerLevel world, BlockPos base, int halfSpan, int height, boolean grand) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState beam = ShrineDungeon.TORII_BEAM.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState roof = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState roofSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();
        BlockState shimenawa = ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.SOUTH);

        for (int s : new int[]{-halfSpan, halfSpan}) {
            BlockPos foot = base.offset(s, -1, 0);
            fillFoundation(world, foot);
            world.setBlockAndUpdate(foot, ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
            world.setBlockAndUpdate(base.offset(s, 0, 0), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
            for (int y = 1; y <= height; y++) {
                world.setBlockAndUpdate(base.offset(s, y, 0), pillar);
            }
        }
        // Lower nuki crossbeam extending beyond pillars
        for (int x = -(halfSpan + 1); x <= halfSpan + 1; x++) {
            world.setBlockAndUpdate(base.offset(x, height - 2, 0), beam);
        }
        // Center gakuzuka name plaque block
        world.setBlockAndUpdate(base.offset(0, height - 1, 0), ShrineDungeon.OFUDA_PILLAR.get().defaultBlockState());
        // Upper kasagi curved roof cap with upturned wing tips
        for (int x = -(halfSpan + 2); x <= halfSpan + 2; x++) {
            boolean tip = Math.abs(x) == halfSpan + 2;
            world.setBlockAndUpdate(base.offset(x, height, 0), beam);
            world.setBlockAndUpdate(base.offset(x, height + 1, 0), tip ? roof : roofSlab);
            if (grand && Math.abs(x) <= halfSpan + 1) {
                world.setBlockAndUpdate(base.offset(x, height + 1, -1), roofSlab);
                world.setBlockAndUpdate(base.offset(x, height + 1, 1), roofSlab);
            }
        }
        // Torn shimenawa hanging across opening
        for (int x = -(halfSpan - 1); x <= halfSpan - 1; x++) {
            world.setBlockAndUpdate(base.offset(x, height - 3, 0), shimenawa);
        }
    }

    private static void buildTamagaki(ServerLevel world, BlockPos c, int cy) {
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState slab = ShrineDungeon.MOSSY_SLAB.get().defaultBlockState();
        BlockState post = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        // North/south perimeter fences with wide open central approach & path to Kappa/Oni/Tengu shrines
        for (int dx = -15; dx <= 15; dx++) {
            if (Math.abs(dx) <= 4) continue;
            BlockPos sp = new BlockPos(c.getX() + dx, cy, c.getZ() + 13);
            boolean pillarSpot = (Math.abs(dx) % 5 == 0);
            world.setBlockAndUpdate(sp, pillarSpot ? post : stone);
            world.setBlockAndUpdate(sp.above(), pillarSpot ? slab : ShrineDungeon.CEDAR_LATTICE.get().defaultBlockState()
                    .setValue(ShrineDungeon.ShrineCedarLatticeBlock.FACING, Direction.SOUTH));
        }
        // West & east low perimeter walls (opening cleanly toward Oni/Tengu arenas at z = -3)
        for (int dz = -9; dz <= 12; dz++) {
            if (Math.abs(dz + 3) <= 3) continue;
            for (int sx : new int[]{-15, 15}) {
                BlockPos wp = new BlockPos(c.getX() + sx, cy, c.getZ() + dz);
                boolean pillarSpot = (Math.abs(dz) % 5 == 0);
                world.setBlockAndUpdate(wp, pillarSpot ? post : stone);
                if (pillarSpot) world.setBlockAndUpdate(wp.above(), slab);
            }
        }
    }

    private static void buildTemizuya(ServerLevel world, BlockPos base) {
        BlockState plank = ShrineDungeon.WEATHERED_PLANKS.get().defaultBlockState();
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState rStair = ShrineDungeon.ROOF_STAIRS.get().defaultBlockState();
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                fillFoundation(world, base.offset(dx, -1, dz));
                world.setBlockAndUpdate(base.offset(dx, -1, dz), stone);
                clearAir(world, base.offset(dx, 0, dz), 6);
            }
        }
        for (int sx : new int[]{-2, 2}) {
            for (int sz : new int[]{-1, 1}) {
                for (int y = 0; y <= 2; y++) {
                    world.setBlockAndUpdate(base.offset(sx, y, sz), y == 0 ? stone : pillar);
                }
            }
        }
        // Larger mossy stone water basin
        for (int dx = -1; dx <= 1; dx++) {
            world.setBlockAndUpdate(base.offset(dx, 0, 0), dx == 0 ? Blocks.WATER.defaultBlockState() : stone);
        }
        world.setBlockAndUpdate(base.offset(0, 0, -1), Blocks.WATER.defaultBlockState());
        world.setBlockAndUpdate(base.offset(0, 0, 1), stone);
        // Sweeping gabled kawara roof
        for (int dx = -3; dx <= 3; dx++) {
            world.setBlockAndUpdate(base.offset(dx, 3, -2), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
            world.setBlockAndUpdate(base.offset(dx, 3, 2), rStair.setValue(StairBlock.FACING, Direction.NORTH));
            for (int dz = -1; dz <= 1; dz++) world.setBlockAndUpdate(base.offset(dx, 3, dz), plank);
            world.setBlockAndUpdate(base.offset(dx, 4, -1), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
            world.setBlockAndUpdate(base.offset(dx, 4, 1), rStair.setValue(StairBlock.FACING, Direction.NORTH));
            world.setBlockAndUpdate(base.offset(dx, 4, 0), rTile);
            world.setBlockAndUpdate(base.offset(dx, 5, 0), rSlab);
        }
    }

    private static void buildEmaGallery(ServerLevel world, BlockPos base) {
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState pillar = ShrineDungeon.OFUDA_PILLAR.get().defaultBlockState();
        BlockState ema = ShrineDungeon.EMA_RACK.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineEmaRackBlock.FACING, Direction.SOUTH);
        BlockState rStair = ShrineDungeon.ROOF_STAIRS.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                fillFoundation(world, base.offset(dx, -1, dz));
                world.setBlockAndUpdate(base.offset(dx, -1, dz), stone);
                clearAir(world, base.offset(dx, 0, dz), 5);
            }
        }
        world.setBlockAndUpdate(base.offset(-3, 0, 0), pillar);
        world.setBlockAndUpdate(base.offset(-3, 1, 0), pillar);
        world.setBlockAndUpdate(base.offset(-3, 2, 0), pillar);
        world.setBlockAndUpdate(base.offset(3, 0, 0), pillar);
        world.setBlockAndUpdate(base.offset(3, 1, 0), pillar);
        world.setBlockAndUpdate(base.offset(3, 2, 0), pillar);
        for (int dx = -2; dx <= 2; dx++) {
            world.setBlockAndUpdate(base.offset(dx, 0, 0), ema);
        }
        for (int dx = -3; dx <= 3; dx++) {
            world.setBlockAndUpdate(base.offset(dx, 3, -1), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
            world.setBlockAndUpdate(base.offset(dx, 3, 1), rStair.setValue(StairBlock.FACING, Direction.NORTH));
            world.setBlockAndUpdate(base.offset(dx, 3, 0), ShrineDungeon.ROOF_TILE.get().defaultBlockState());
            world.setBlockAndUpdate(base.offset(dx, 4, 0), rSlab);
        }
    }

    private static void buildHaidenWings(ServerLevel world, BlockPos hall) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState lattice = ShrineDungeon.CEDAR_LATTICE.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineCedarLatticeBlock.FACING, Direction.SOUTH);
        BlockState rStair = ShrineDungeon.ROOF_STAIRS.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();
        BlockState offering = ShrineDungeon.OFFERING_BOX.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineOfferingBoxBlock.FACING, Direction.SOUTH);

        int z = hall.getZ() + 4;
        for (int side : new int[]{-1, 1}) {
            int baseX = hall.getX() + side * 5;
            for (int y = 0; y <= 3; y++) {
                world.setBlockAndUpdate(new BlockPos(baseX - 1, hall.getY() + y, z), pillar);
                world.setBlockAndUpdate(new BlockPos(baseX + 1, hall.getY() + y, z), pillar);
                if (y <= 2) {
                    world.setBlockAndUpdate(new BlockPos(baseX, hall.getY() + y, z), lattice);
                }
            }
            for (int dx = -2; dx <= 2; dx++) {
                world.setBlockAndUpdate(new BlockPos(baseX + dx, hall.getY() + 4, z + 1),
                        rStair.setValue(StairBlock.FACING, Direction.NORTH));
                world.setBlockAndUpdate(new BlockPos(baseX + dx, hall.getY() + 4, z - 1),
                        rStair.setValue(StairBlock.FACING, Direction.SOUTH));
                world.setBlockAndUpdate(new BlockPos(baseX + dx, hall.getY() + 4, z),
                        ShrineDungeon.ROOF_TILE.get().defaultBlockState());
                world.setBlockAndUpdate(new BlockPos(baseX + dx, hall.getY() + 5, z), rSlab);
            }
        }
        // Weathered offering boxes flanking the central entrance stairs
        world.setBlockAndUpdate(new BlockPos(hall.getX() - 2, hall.getY(), z + 1), offering);
        world.setBlockAndUpdate(new BlockPos(hall.getX() + 2, hall.getY(), z + 1), offering);
    }

    private static void buildMainHall(ServerLevel world, BlockPos hall, BlockPos chest) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState ofuda = ShrineDungeon.OFUDA_PILLAR.get().defaultBlockState();
        BlockState plank = ShrineDungeon.WEATHERED_PLANKS.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rStair = ShrineDungeon.ROOF_STAIRS.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();
        BlockState latNS = ShrineDungeon.CEDAR_LATTICE.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineCedarLatticeBlock.FACING, Direction.SOUTH);
        BlockState latEW = ShrineDungeon.CEDAR_LATTICE.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineCedarLatticeBlock.FACING, Direction.EAST);

        int hx = hall.getX(), hy = hall.getY(), hz = hall.getZ();
        int minZ = chest.getZ() - 2; // roomy sanctuary behind chest
        int maxZ = hz + 3;           // strictly inside hallRadius=4

        // Elevated foundation & weathered cedar floor
        for (int x = hx - 4; x <= hx + 4; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                fillFoundation(world, new BlockPos(x, hy - 1, z));
                boolean rim = (x == hx - 4 || x == hx + 4 || z == minZ || z == maxZ);
                world.setBlockAndUpdate(new BlockPos(x, hy - 1, z), rim ? stone : plank);
                clearAir(world, new BlockPos(x, hy, z), 9);
            }
        }
        // Monumental walls combining vermilion pillars, ofuda-wrapped pillars & torn shoji lattice windows
        for (int y = 0; y <= 4; y++) {
            for (int x = hx - 4; x <= hx + 4; x++) {
                boolean corner = (x == hx - 4 || x == hx + 4);
                boolean midCol = (x == hx - 2 || x == hx + 2);
                world.setBlockAndUpdate(new BlockPos(x, hy + y, minZ), corner ? pillar : (midCol ? ofuda : plank));

                boolean doorOpening = (Math.abs(x - hx) <= 1 && y <= 2);
                if (!doorOpening) {
                    BlockState front = corner ? pillar : (midCol ? ofuda : (y == 1 || y == 2 ? latNS : plank));
                    world.setBlockAndUpdate(new BlockPos(x, hy + y, maxZ), front);
                }
            }
            for (int z = minZ + 1; z < maxZ; z++) {
                boolean sideWin = (z == hz && (y == 1 || y == 2));
                world.setBlockAndUpdate(new BlockPos(hx - 4, hy + y, z), sideWin ? latEW : plank);
                world.setBlockAndUpdate(new BlockPos(hx + 4, hy + y, z), sideWin ? latEW : plank);
            }
        }
        // Wide sweeping double-tiered gabled kawara roof
        for (int x = hx - 6; x <= hx + 6; x++) {
            for (int z = minZ - 2; z <= maxZ + 2; z++) {
                boolean nEave = (z == minZ - 2);
                boolean sEave = (z == maxZ + 2);
                if (nEave) world.setBlockAndUpdate(new BlockPos(x, hy + 5, z), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
                else if (sEave) world.setBlockAndUpdate(new BlockPos(x, hy + 5, z), rStair.setValue(StairBlock.FACING, Direction.NORTH));
                else world.setBlockAndUpdate(new BlockPos(x, hy + 5, z), rTile);
            }
        }
        for (int x = hx - 5; x <= hx + 5; x++) {
            for (int z = minZ - 1; z <= maxZ + 1; z++) {
                world.setBlockAndUpdate(new BlockPos(x, hy + 6, z), rTile);
            }
        }
        int ridgeZ = (minZ + maxZ) / 2;
        for (int x = hx - 5; x <= hx + 5; x++) {
            world.setBlockAndUpdate(new BlockPos(x, hy + 7, ridgeZ - 1), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
            world.setBlockAndUpdate(new BlockPos(x, hy + 7, ridgeZ + 1), rStair.setValue(StairBlock.FACING, Direction.NORTH));
            world.setBlockAndUpdate(new BlockPos(x, hy + 7, ridgeZ), rTile);
            boolean capTip = Math.abs(x - hx) == 5;
            world.setBlockAndUpdate(new BlockPos(x, hy + 8, ridgeZ), capTip ? rTile : rSlab);
        }

        // Special ornate treasure coffer facing south at exact site.chest()
        world.setBlockAndUpdate(chest, ShrineDungeon.TREASURE_CHEST.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineTreasureChestBlock.FACING, Direction.SOUTH));
        world.setBlockAndUpdate(chest.offset(-2, 0, 0), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(chest.offset(2, 0, 0), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        // Hanging torn shimenawa over main doorway
        for (int dx = -1; dx <= 1; dx++) {
            world.setBlockAndUpdate(new BlockPos(hx + dx, hy + 3, maxZ + 1),
                    ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                            .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.SOUTH));
        }
    }

    private static void buildOniCompound(ServerLevel world, BlockPos anchor) {
        buildSubArena(world, anchor, 6);
        BlockPos hokora = anchor.offset(-5, 0, 0);
        buildHokora(world, hokora, Direction.EAST, ShrineDungeon.OFUDA_PILLAR.get().defaultBlockState());
        // Horned basalt demon pillars flanking Oni hokora
        for (int sz : new int[]{-3, 3}) {
            for (int y = 0; y <= 4; y++) {
                world.setBlockAndUpdate(hokora.offset(0, y, sz), y == 4 ? Blocks.BASALT.defaultBlockState() : ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState());
            }
        }
        world.setBlockAndUpdate(anchor.offset(-2, 0, -3), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(anchor.offset(-2, 0, 3), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        placeKomainu(world, anchor.offset(-3, 0, -2), Direction.EAST);
        placeKomainu(world, anchor.offset(-3, 0, 2), Direction.EAST);
    }

    private static void buildTenguCompound(ServerLevel world, BlockPos anchor) {
        buildSubArena(world, anchor, 6);
        BlockPos hokora = anchor.offset(5, 0, 0);
        buildHokora(world, hokora, Direction.WEST, ShrineDungeon.WEATHERED_PLANKS.get().defaultBlockState());
        // Tall crimson wind-torii perch overlooking arena
        for (int sz : new int[]{-3, 3}) {
            for (int y = 0; y <= 5; y++) {
                world.setBlockAndUpdate(hokora.offset(-1, y, sz), ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState());
            }
        }
        for (int sz = -4; sz <= 4; sz++) {
            world.setBlockAndUpdate(hokora.offset(-1, 5, sz), ShrineDungeon.TORII_BEAM.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        }
        for (int sz = -2; sz <= 2; sz++) {
            world.setBlockAndUpdate(hokora.offset(-1, 4, sz), ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                    .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.WEST));
        }
        world.setBlockAndUpdate(anchor.offset(2, 0, -3), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(anchor.offset(2, 0, 3), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
    }

    private static void buildKappaSanctum(ServerLevel world, BlockPos anchor) {
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState slab = ShrineDungeon.MOSSY_SLAB.get().defaultBlockState();
        // Expansive misty sacred pond (r=7) with dry stepping island at exact anchor
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -6; dz <= 7; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 7.2) continue;
                BlockPos floor = anchor.offset(dx, -1, dz);
                fillFoundation(world, floor.below());
                world.setBlockAndUpdate(floor.below(), stone);
                if (d <= 2.3 || (Math.abs(dx) <= 1 && dz < 0)) {
                    world.setBlockAndUpdate(floor, stone); // dry standing combat island + north bridge
                } else if (d <= 5.8) {
                    world.setBlockAndUpdate(floor, Blocks.WATER.defaultBlockState());
                    if ((dx * 7 + dz * 13) % 11 == 0) {
                        world.setBlockAndUpdate(floor.above(), Blocks.LILY_PAD.defaultBlockState());
                    }
                } else {
                    world.setBlockAndUpdate(floor, stone);
                    if (d > 6.6 && (dx + dz) % 3 == 0) {
                        world.setBlockAndUpdate(floor.above(), slab.setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                    }
                }
                clearAir(world, floor.above(), 6);
            }
        }
        buildHokora(world, anchor.offset(0, 0, 5), Direction.NORTH, stone);
        world.setBlockAndUpdate(anchor.offset(-3, 0, 3), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(anchor.offset(3, 0, 3), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        placeKomainu(world, anchor.offset(-2, 0, -4), Direction.SOUTH);
        placeKomainu(world, anchor.offset(2, 0, -4), Direction.SOUTH);
    }

    private static void buildSubArena(ServerLevel world, BlockPos anchor, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > radius + 0.4) continue;
                BlockPos f = anchor.offset(dx, -1, dz);
                fillFoundation(world, f);
                world.setBlockAndUpdate(f, stoneVariant(dx, dz));
                clearAir(world, f.above(), 7);
            }
        }
    }

    private static void buildHokora(ServerLevel world, BlockPos base, Direction facing, BlockState body) {
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        fillFoundation(world, base.below());
        world.setBlockAndUpdate(base.below(), stone);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.setBlockAndUpdate(base.offset(dx, -1, dz), stone);
            }
        }
        world.setBlockAndUpdate(base, body);
        world.setBlockAndUpdate(base.above(), body);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.setBlockAndUpdate(base.offset(dx, 2, dz), rTile);
            }
        }
        world.setBlockAndUpdate(base.above(3), rSlab);
        placeLantern(world, base.relative(facing, 2), 0);
    }

    private static void buildSpiritTree(ServerLevel world, BlockPos base) {
        BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
        BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
        fillFoundation(world, base.below());
        for (int y = 0; y <= 5; y++) {
            world.setBlockAndUpdate(base.above(y), log);
        }
        world.setBlockAndUpdate(base.offset(1, 4, 0), log);
        world.setBlockAndUpdate(base.offset(-1, 5, 1), log);
        world.setBlockAndUpdate(base.offset(0, 6, 0), moss);
        world.setBlockAndUpdate(base.offset(1, 5, 0), moss);
        world.setBlockAndUpdate(base.offset(-1, 6, 1), moss);
    }

    private static void placeLantern(ServerLevel world, BlockPos p, int state) {
        fillFoundation(world, p.below());
        world.setBlockAndUpdate(p.below(), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
        world.setBlockAndUpdate(p, ShrineDungeon.STONE_LANTERN.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineStoneLanternBlock.STATE, state));
        clearAir(world, p.above(), 3);
    }

    private static void placeKomainu(ServerLevel world, BlockPos p, Direction facing) {
        fillFoundation(world, p.below());
        world.setBlockAndUpdate(p.below(), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
        world.setBlockAndUpdate(p, ShrineDungeon.KOMAINU.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineKomainuBlock.FACING, facing));
    }

    private static void ensureSpawnClearance(ServerLevel world, BlockPos anchor, int r, int height) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                BlockPos floor = anchor.offset(dx, -1, dz);
                if (!world.getBlockState(floor).isSolid()) {
                    world.setBlockAndUpdate(floor, ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
                }
                clearAir(world, anchor.offset(dx, 0, dz), height);
            }
        }
    }

    private static void fillFoundation(ServerLevel world, BlockPos top) {
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        for (int i = 1; i <= 8; i++) {
            BlockPos p = top.below(i);
            if (world.getBlockState(p).isSolid()) break;
            world.setBlockAndUpdate(p, stone);
        }
    }

    private static void clearAir(ServerLevel world, BlockPos start, int height) {
        for (int y = 0; y < height; y++) {
            BlockPos p = start.above(y);
            BlockState st = world.getBlockState(p);
            if (!st.isAir() && !st.is(ShrineDungeon.TREASURE_CHEST.get())
                    && !st.is(ShrineDungeon.SEAL_BARRIER.get())
                    && !st.is(ShrineDungeon.FOXFIRE_BRAZIER.get())
                    && !st.is(ShrineDungeon.STONE_LANTERN.get())
                    && !st.is(ShrineDungeon.KOMAINU.get())
                    && !st.is(ShrineDungeon.OFFERING_BOX.get())
                    && !st.is(ShrineDungeon.EMA_RACK.get())) {
                world.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static BlockState stoneVariant(int x, int z) {
        int h = Math.abs(x * 31 + z * 17) % 12;
        if (h == 0) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        if (h == 1) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (h == 2) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        return ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
    }
}
