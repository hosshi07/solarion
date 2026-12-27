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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Weathered Japanese horror shrine builder installed into Codex's ShrineContent hook.
 * Never modifies AbandonedShrine, ShrineSite, ShrineChest, ShrineCycle, or ShrineRules.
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

        // 1) Approach & mossy stone courtyard (leaving generous headroom for all spawns)
        int cy = c.getY();
        for (int dz = -18; dz <= 22; dz++) {
            for (int dx = -19; dx <= 19; dx++) {
                double dist = Math.hypot(dx * 0.92, dz * 0.82);
                if (dist > 23.0) continue;
                BlockPos top = new BlockPos(c.getX() + dx, cy - 1, c.getZ() + dz);
                // Central approach stone path & broad courtyard paving
                boolean onPath = Math.abs(dx) <= 2 && dz >= -10 && dz <= 21;
                boolean onCourtyard = Math.abs(dx) <= 10 && dz >= -10 && dz <= 8;
                boolean onSideWing = Math.abs(dz + 3) <= 2 && Math.abs(dx) <= 14;
                if (onPath || onCourtyard || onSideWing) {
                    fillFoundation(world, top);
                    world.setBlockAndUpdate(top, stoneVariant(world, dx, dz));
                    // Clear air above walking surfaces (high enough for Oni/Tengu/Nine-Tails)
                    clearAir(world, top.above(), 6);
                }
            }
        }

        // 2) Southern Torii Gate (鳥居) at center + (0, 0, +21)
        buildTorii(world, new BlockPos(c.getX(), cy, c.getZ() + 21));

        // 3) Stone Lanterns flanking the approach & courtyard
        int[][] lanternOffsets = {
                {-4, 19}, {4, 19}, {-4, 12}, {4, 12},
                {-4, 4}, {4, 4}, {-6, -4}, {6, -4},
                {-5, -10}, {5, -10}
        };
        for (int[] off : lanternOffsets) {
            BlockPos lp = new BlockPos(c.getX() + off[0], cy, c.getZ() + off[1]);
            fillFoundation(world, lp.below());
            world.setBlockAndUpdate(lp.below(), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
            world.setBlockAndUpdate(lp, ShrineDungeon.STONE_LANTERN.get().defaultBlockState()
                    .setValue(ShrineDungeon.ShrineStoneLanternBlock.STATE, 0));
            clearAir(world, lp.above(), 3);
        }

        // 4) Temizuya (手水舎) water pavilion at west side of approach
        buildTemizuya(world, new BlockPos(c.getX() - 8, cy, c.getZ() + 13));

        // 5) Haiden (拝殿) open worship frame just south of Main Hall
        buildHaiden(world, new BlockPos(hall.getX(), hall.getY(), hall.getZ() + 3));

        // 6) Honden (本殿) Main Hall housing the sealed special treasure chest
        buildMainHall(world, hall, chest);

        // 7) Three distinct sub-shrines behind spawn anchors (keeping anchors 3x5x3 clear!)
        buildOniShrine(world, site.shrines().get(0));
        buildTenguShrine(world, site.shrines().get(1));
        buildKappaShrine(world, site.shrines().get(2));

        // 8) Atmospheric foxfire braziers framing boss courtyard & main hall
        int[][] brazierOffsets = {{-4, -7}, {4, -7}, {-3, -10}, {3, -10}};
        for (int[] off : brazierOffsets) {
            BlockPos bp = new BlockPos(c.getX() + off[0], hall.getY(), c.getZ() + off[1]);
            fillFoundation(world, bp.below());
            world.setBlockAndUpdate(bp.below(), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
            world.setBlockAndUpdate(bp, ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        }

        // 9) Guarantee generous spawn clearance at EVERY anchor so w.noCollision(mob) always succeeds!
        ensureSpawnClearance(world, boss, 2, 6);
        for (BlockPos sp : site.shrines()) ensureSpawnClearance(world, sp, 1, 5);
        for (BlockPos pp : site.patrol()) ensureSpawnClearance(world, pp, 1, 5);

        // 10) Apply initial weathered sealed look
        sealChanged(world, site, true, false);
    }

    @Override
    public void restore(ServerLevel world, ShrineSite site, boolean sealed, boolean entryAllowed) {
        // Idempotent migration if an older world still has the vanilla BARREL marker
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
        // Place boss at the Main Hall threshold and launch a dramatic leap into the courtyard!
        BlockPos start = site.hall().offset(0, 1, 2);
        BlockPos target = site.boss();
        double dx = (target.getX() + 0.5) - (start.getX() + 0.5);
        double dz = (target.getZ() + 0.5) - (start.getZ() + 0.5);
        double dist = Math.max(0.01, Math.hypot(dx, dz));
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);

        boss.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, yaw, 0f);
        boss.setDeltaMovement(dx / dist * 0.65, 0.55, dz / dist * 0.65);
        boss.hurtMarked = true;
        boss.fallDistance = 0;

        Vec3 burstPos = new Vec3(start.getX() + 0.5, start.getY() + 1.2, start.getZ() + 0.5);
        world.sendParticles(FOXFIRE_DUST, burstPos.x, burstPos.y, burstPos.z, 36, 1.4, 1.1, 1.4, 0.08);
        world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, burstPos.x, burstPos.y, burstPos.z, 26, 1.1, 0.9, 1.1, 0.08);
        world.sendParticles(ParticleTypes.LARGE_SMOKE, burstPos.x, burstPos.y, burstPos.z, 22, 1.2, 0.8, 1.2, 0.05);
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
    // Building Helpers
    // -----------------------------------------------------------------------
    private static void applyPrecinctState(ServerLevel world, ShrineSite site,
                                           boolean sealed, boolean entryAllowed, boolean unsealFx) {
        BlockPos hall = site.hall();
        int doorZ = hall.getZ() + 2;
        BlockState barrier = sealed
                ? ShrineDungeon.SEAL_BARRIER.get().defaultBlockState()
                : Blocks.AIR.defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                world.setBlockAndUpdate(new BlockPos(hall.getX() + dx, hall.getY() + dy, doorZ), barrier);
            }
        }

        // Lantern light state: 0 = dim amber (sealed), 1 = eerie foxfire blue (boss unsealed), 2 = purified gold (cleared)
        int lightState = sealed ? 0 : (entryAllowed ? 2 : 1);
        BlockPos c = site.center();
        for (int dz = -20; dz <= 24; dz++) {
            for (int dx = -20; dx <= 20; dx++) {
                for (int dy = -6; dy <= 10; dy++) {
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
            world.sendParticles(SEAL_DUST, fx.x, fx.y, fx.z, 40, 1.5, 1.3, 0.8, 0.12);
            world.sendParticles(FOXFIRE_DUST, fx.x, fx.y, fx.z, 28, 1.3, 1.0, 0.8, 0.08);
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

    private static void buildTorii(ServerLevel world, BlockPos base) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState roof = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState shimenawa = ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.SOUTH);

        for (int s : new int[]{-3, 3}) {
            BlockPos foot = base.offset(s, -1, 0);
            fillFoundation(world, foot);
            world.setBlockAndUpdate(foot, ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
            world.setBlockAndUpdate(base.offset(s, 0, 0), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
            for (int y = 1; y <= 6; y++) {
                world.setBlockAndUpdate(base.offset(s, y, 0), pillar);
            }
        }
        // Lower crossbeam (nuki)
        for (int x = -4; x <= 4; x++) {
            world.setBlockAndUpdate(base.offset(x, 5, 0), pillar);
        }
        // Upper dark kawara kasagi beam with upturned wing tips
        for (int x = -5; x <= 5; x++) {
            int lift = Math.abs(x) >= 5 ? 1 : 0;
            world.setBlockAndUpdate(base.offset(x, 7 + lift, 0), roof);
            if (Math.abs(x) <= 4) world.setBlockAndUpdate(base.offset(x, 6, 0), pillar);
        }
        // Torn shimenawa hanging across the opening
        for (int x = -2; x <= 2; x++) {
            world.setBlockAndUpdate(base.offset(x, 4, 0), shimenawa);
        }
        // Moss accent on one weathered pillar base
        world.setBlockAndUpdate(base.offset(-2, 0, 0), Blocks.MOSS_CARPET.defaultBlockState());
    }

    private static void buildTemizuya(ServerLevel world, BlockPos base) {
        BlockState plank = ShrineDungeon.WEATHERED_PLANKS.get().defaultBlockState();
        BlockState roof = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                fillFoundation(world, base.offset(dx, -1, dz));
                world.setBlockAndUpdate(base.offset(dx, -1, dz), stone);
                clearAir(world, base.offset(dx, 0, dz), 4);
            }
        }
        for (int dx : new int[]{-2, 2}) {
            for (int dz : new int[]{-1, 1}) {
                for (int y = 0; y <= 2; y++) {
                    world.setBlockAndUpdate(base.offset(dx, y, dz), plank);
                }
            }
        }
        // Stone water trough
        world.setBlockAndUpdate(base.offset(-1, 0, 0), stone);
        world.setBlockAndUpdate(base.offset(1, 0, 0), stone);
        world.setBlockAndUpdate(base.offset(0, 0, 0), Blocks.WATER.defaultBlockState());
        // Hip roof
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                world.setBlockAndUpdate(base.offset(dx, 3, dz), roof);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            world.setBlockAndUpdate(base.offset(dx, 4, 0), roof);
        }
    }

    private static void buildHaiden(ServerLevel world, BlockPos front) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState roof = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState shimenawa = ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.SOUTH);

        for (int sx : new int[]{-3, 3}) {
            fillFoundation(world, front.offset(sx, -1, 0));
            world.setBlockAndUpdate(front.offset(sx, -1, 0), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
            for (int y = 0; y <= 3; y++) {
                world.setBlockAndUpdate(front.offset(sx, y, 0), pillar);
            }
        }
        for (int x = -3; x <= 3; x++) {
            world.setBlockAndUpdate(front.offset(x, 4, 0), roof);
            if (Math.abs(x) <= 2) {
                world.setBlockAndUpdate(front.offset(x, 3, 0), shimenawa);
            }
        }
    }

    private static void buildMainHall(ServerLevel world, BlockPos hall, BlockPos chest) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState plank = ShrineDungeon.WEATHERED_PLANKS.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState roof = ShrineDungeon.ROOF_TILE.get().defaultBlockState();

        int hx = hall.getX(), hy = hall.getY(), hz = hall.getZ();
        int minZ = chest.getZ() - 1;
        int maxZ = hz + 2;

        // Raised stone platform + weathered cedar floor
        for (int x = hx - 3; x <= hx + 3; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                fillFoundation(world, new BlockPos(x, hy - 1, z));
                boolean rim = (x == hx - 3 || x == hx + 3 || z == minZ || z == maxZ);
                world.setBlockAndUpdate(new BlockPos(x, hy - 1, z), rim ? stone : plank);
                clearAir(world, new BlockPos(x, hy, z), 5);
            }
        }
        // Walls & vermilion corner pillars
        for (int y = 0; y <= 3; y++) {
            for (int x = hx - 3; x <= hx + 3; x++) {
                boolean corner = (x == hx - 3 || x == hx + 3);
                world.setBlockAndUpdate(new BlockPos(x, hy + y, minZ), corner ? pillar : plank);
                boolean doorOpening = (Math.abs(x - hx) <= 1 && y <= 2);
                if (!doorOpening) {
                    world.setBlockAndUpdate(new BlockPos(x, hy + y, maxZ), corner ? pillar : plank);
                }
            }
            for (int z = minZ + 1; z < maxZ; z++) {
                world.setBlockAndUpdate(new BlockPos(hx - 3, hy + y, z), plank);
                world.setBlockAndUpdate(new BlockPos(hx + 3, hy + y, z), plank);
            }
        }
        // Tiered dark Japanese kawara roof
        for (int x = hx - 4; x <= hx + 4; x++) {
            for (int z = minZ - 1; z <= maxZ + 1; z++) {
                world.setBlockAndUpdate(new BlockPos(x, hy + 4, z), roof);
            }
        }
        for (int x = hx - 3; x <= hx + 3; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                world.setBlockAndUpdate(new BlockPos(x, hy + 5, z), roof);
            }
        }
        for (int x = hx - 2; x <= hx + 2; x++) {
            world.setBlockAndUpdate(new BlockPos(x, hy + 6, (minZ + maxZ) / 2), roof);
        }

        // Special ornate treasure chest facing south at EXACT site.chest()
        world.setBlockAndUpdate(chest, ShrineDungeon.TREASURE_CHEST.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineTreasureChestBlock.FACING, Direction.SOUTH));
        world.setBlockAndUpdate(chest.offset(-2, 0, 0), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(chest.offset(2, 0, 0), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        // Torn shimenawa hanging above doorway
        world.setBlockAndUpdate(new BlockPos(hx, hy + 3, maxZ + 1),
                ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                        .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.SOUTH));
    }

    private static void buildOniShrine(ServerLevel world, BlockPos anchor) {
        BlockPos hokora = anchor.offset(-3, 0, 0);
        buildSubShrinePlatform(world, anchor, 3);
        buildHokora(world, hokora, Direction.EAST, ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState());
        // Jagged dark basalt horns framing the Oni shrine
        world.setBlockAndUpdate(hokora.offset(0, 3, -2), Blocks.BASALT.defaultBlockState());
        world.setBlockAndUpdate(hokora.offset(0, 4, -2), Blocks.BASALT.defaultBlockState());
        world.setBlockAndUpdate(hokora.offset(0, 3, 2), Blocks.BASALT.defaultBlockState());
        world.setBlockAndUpdate(hokora.offset(0, 4, 2), Blocks.BASALT.defaultBlockState());
        world.setBlockAndUpdate(anchor.offset(-1, 0, -2), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(anchor.offset(-1, 0, 2), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
    }

    private static void buildTenguShrine(ServerLevel world, BlockPos anchor) {
        BlockPos hokora = anchor.offset(3, 0, 0);
        buildSubShrinePlatform(world, anchor, 3);
        buildHokora(world, hokora, Direction.WEST, ShrineDungeon.WEATHERED_PLANKS.get().defaultBlockState());
        // High wooden perch & shimenawa for the winged Tengu
        world.setBlockAndUpdate(hokora.offset(0, 4, -1), ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState());
        world.setBlockAndUpdate(hokora.offset(0, 4, 1), ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState());
        world.setBlockAndUpdate(hokora.offset(-1, 3, 0),
                ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                        .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.WEST));
        world.setBlockAndUpdate(anchor.offset(1, 0, -2), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(anchor.offset(1, 0, 2), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
    }

    private static void buildKappaShrine(ServerLevel world, BlockPos anchor) {
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        // Misty water pond surrounding the southern Kappa shrine, with sturdy stepping stones at anchor!
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -3; dz <= 4; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 4.4) continue;
                BlockPos floor = anchor.offset(dx, -1, dz);
                fillFoundation(world, floor.below());
                world.setBlockAndUpdate(floor.below(), stone);
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    world.setBlockAndUpdate(floor, stone); // dry standing stone at spawn anchor
                } else if (d <= 3.6) {
                    world.setBlockAndUpdate(floor, Blocks.WATER.defaultBlockState());
                } else {
                    world.setBlockAndUpdate(floor, stone);
                }
                clearAir(world, floor.above(), 5);
            }
        }
        buildHokora(world, anchor.offset(0, 0, 3), Direction.NORTH, stone);
        world.setBlockAndUpdate(anchor.offset(-2, 0, 2), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(anchor.offset(2, 0, 2), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
    }

    private static void buildSubShrinePlatform(ServerLevel world, BlockPos anchor, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (Math.hypot(dx, dz) > radius + 0.5) continue;
                BlockPos f = anchor.offset(dx, -1, dz);
                fillFoundation(world, f);
                world.setBlockAndUpdate(f, stoneVariant(world, dx, dz));
                clearAir(world, f.above(), 5);
            }
        }
    }

    private static void buildHokora(ServerLevel world, BlockPos base, Direction facing, BlockState body) {
        BlockState roof = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        fillFoundation(world, base.below());
        world.setBlockAndUpdate(base.below(), stone);
        world.setBlockAndUpdate(base, body);
        world.setBlockAndUpdate(base.above(), body);
        world.setBlockAndUpdate(base.above(2), roof);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (d != facing) {
                world.setBlockAndUpdate(base.above(2).relative(d), roof);
            }
        }
        world.setBlockAndUpdate(base.above(3), roof);
        world.setBlockAndUpdate(base.relative(facing),
                ShrineDungeon.STONE_LANTERN.get().defaultBlockState()
                        .setValue(ShrineDungeon.ShrineStoneLanternBlock.STATE, 0));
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
        for (int i = 1; i <= 6; i++) {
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
                    && !st.is(ShrineDungeon.STONE_LANTERN.get())) {
                world.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static BlockState stoneVariant(ServerLevel world, int x, int z) {
        int h = Math.abs(x * 31 + z * 17) % 10;
        if (h == 0) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        if (h == 1) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        return ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
    }
}
