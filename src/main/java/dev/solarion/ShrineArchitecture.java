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
 * Monumental Ruined Grand Shinto Shrine (~76x86 blocks) installed into Codex's ShrineContent hook.
 * Strictly leaves AbandonedShrine, ShrineSite, ShrineChest, ShrineCycle, and ShrineRules untouched.
 *
 * Build ordering guarantee:
 *   1) Grade ground & fill deep solid stone foundations (up to 24 blocks down, zero holes).
 *   2) Clear generous open air BEFORE placing any walls, pillars, roofs, or props.
 *   3) Construct all buildings, cloisters, bridges, sacred pond, and the enclosed Main Hall sanctum.
 *   4) Never run any post-build clearAir that could damage the Main Hall front wall or reward altar!
 */
final class ShrineArchitecture extends ShrineContent {
    private static final DustParticleOptions FOXFIRE_DUST =
            new DustParticleOptions(new Vector3f(0.45f, 0.88f, 1.0f), 1.6f);
    private static final DustParticleOptions SEAL_DUST =
            new DustParticleOptions(new Vector3f(0.92f, 0.18f, 0.30f), 1.8f);

    private static final int MAX_FOUNDATION_DEPTH = 24;

    @Override
    public void place(ServerLevel world, ShrineSite site) {
        BlockPos c = site.center();
        BlockPos hall = site.hall();
        BlockPos chest = site.chest();
        BlockPos boss = site.boss();
        BlockPos oniAnchor = site.shrines().get(0);
        BlockPos tenguAnchor = site.shrines().get(1);
        BlockPos kappaAnchor = site.shrines().get(2);

        int cx = c.getX(), cz = c.getZ();
        int courtY = boss.getY();
        int sanctumY = chest.getY();
        int oniY = oniAnchor.getY();
        int tenguY = tenguAnchor.getY();
        int kappaY = kappaAnchor.getY();

        // -------------------------------------------------------------------
        // PASS 1: Unified Ground Grading, Deep Foundations & Air Clearing
        // -------------------------------------------------------------------
        // South grand approach (z = +21 .. +44, x = -22 .. +22)
        gradeTerrace(world, cx - 22, cx + 22, cz + 21, cz + 44, courtY, true);
        // Inner grand precinct & boss arena (z = -10 .. +10, x = -20 .. +20)
        gradeTerrace(world, cx - 20, cx + 20, cz - 10, cz + 10, courtY, true);
        // Main Hall elevated terrace (z = -24 .. -11, x = -11 .. +11)
        gradeTerrace(world, cx - 11, cx + 11, cz - 24, cz - 11, sanctumY, false);
        // West Oni wing precinct (x = -36 .. -14, z = -12 .. +6)
        gradeTerrace(world, cx - 36, cx - 14, cz - 12, cz + 6, oniY, false);
        // East Tengu wing precinct (x = +14 .. +36, z = -12 .. +6)
        gradeTerrace(world, cx + 14, cx + 36, cz - 12, cz + 6, tenguY, false);

        // Prepare the pond shoulders too. The hall builds its final stair after paving.
        gradeTerrace(world,cx-22,cx+22,cz+11,cz+20,courtY,true);

        // Pre-clear wide airspace BEFORE building anything (never damages finished walls!)
        clearVolume(world, cx - 20, cx + 20, courtY, courtY + 14, cz - 10, cz + 10);
        clearVolume(world, cx - 12, cx + 12, sanctumY, sanctumY + 18, cz - 24, cz - 11);
        clearVolume(world, cx - 12, cx + 12, courtY, courtY + 16, cz + 21, cz + 44);

        // -------------------------------------------------------------------
        // PASS 2: Ground Paving (Raked Gravel + Central Stone Crossways)
        // -------------------------------------------------------------------
        BlockState gravel = ShrineDungeon.GRAVEL.get().defaultBlockState();
        BlockState slab = ShrineDungeon.MOSSY_SLAB.get().defaultBlockState();

        // Grand processional avenue (z = +21 .. +43)
        for (int z = cz + 21; z <= cz + 43; z++) {
            for (int x = cx - 8; x <= cx + 8; x++) {
                int ax = Math.abs(x - cx);
                BlockPos top = new BlockPos(x, courtY - 1, z);
                fillSolidDown(world, top);
                if (ax <= 2) {
                    world.setBlockAndUpdate(top, stoneVariant(x, z));
                } else if (ax == 3 || ax == 7) {
                    world.setBlockAndUpdate(top, ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
                } else {
                    world.setBlockAndUpdate(top, gravel);
                }
            }
        }

        // Vast inner courtyard (x ∈ [-18..+18], z ∈ [-10..+9])
        for (int z = cz - 10; z <= cz + 9; z++) {
            for (int x = cx - 18; x <= cx + 18; x++) {
                int ax = Math.abs(x - cx);
                int az = Math.abs(z - (cz - 3));
                BlockPos top = new BlockPos(x, courtY - 1, z);
                fillSolidDown(world, top);
                boolean mainAxis = ax <= 3 || az <= 2;
                boolean ringWalk = (ax >= 13 && ax <= 17) || z == cz - 9 || z == cz + 8;
                world.setBlockAndUpdate(top, (mainAxis || ringWalk) ? stoneVariant(x, z) : gravel);
            }
        }

        // Outer embankment rim curbing (zero sheer dirt edges)
        for (int x = cx - 22; x <= cx + 22; x++) {
            if (Math.abs(x - cx) <= 8) continue;
            BlockPos southEdge = new BlockPos(x, courtY, cz + 42);
            if (world.getBlockState(southEdge).isAir()) {
                world.setBlockAndUpdate(southEdge, slab);
            }
        }

        // -------------------------------------------------------------------
        // PASS 3: Grand North-South Monumental Structures
        // -------------------------------------------------------------------
        // Great First Torii (一の鳥居) at z = +42 — 15w x 14h with 2x2 massive pillars!
        buildGreatTorii(world, new BlockPos(cx, courtY, cz + 42));
        placeKomainu(world, new BlockPos(cx - 8, courtY, cz + 41), Direction.SOUTH);
        placeKomainu(world, new BlockPos(cx + 8, courtY, cz + 41), Direction.SOUTH);

        // Approach avenue rhythmic Kasuga lanterns
        for (int dz : new int[]{38, 33, 28}) {
            placeLantern(world, new BlockPos(cx - 5, courtY, cz + dz), 0);
            placeLantern(world, new BlockPos(cx + 5, courtY, cz + dz), 0);
        }

        // West Grand Temizuya (大手水舎) & East Bell / Ema Hall (鐘楼・絵馬殿)
        buildGrandTemizuya(world, new BlockPos(cx - 15, courtY, cz + 33));
        buildBellAndEmaHall(world, new BlockPos(cx + 15, courtY, cz + 33));

        // Towering Two-Story Romon Gatehouse (楼門) at z = +24 (17w x 7d x 14h)
        buildRomonGatehouse(world, new BlockPos(cx, courtY, cz + 24));

        // Sacred Pond & Arched Stone Bridge (神池・反り橋 — Kappa Sanctum at (0, +15))
        buildSacredPondAndKappa(world, cx, cz, courtY, kappaAnchor, kappaY);
        // Ruined Vermilion Cloister Corridors (荒廃した廻廊) framing the vast inner precinct
        buildRuinedCloisters(world, cx, cz, courtY);

        // Ceremonial Boss Arena Braziers, Komainu & Offering Boxes around site.boss()
        int[][] arenaBraziers = {{-5, -4}, {5, -4}, {-6, 1}, {6, 1}};
        for (int[] off : arenaBraziers) {
            placeBrazierPedestal(world, new BlockPos(cx + off[0], courtY, cz + off[1]));
        }
        placeKomainu(world, new BlockPos(cx - 5, courtY, cz - 9), Direction.SOUTH);
        placeKomainu(world, new BlockPos(cx + 5, courtY, cz - 9), Direction.SOUTH);
        world.setBlockAndUpdate(new BlockPos(cx - 3, courtY, cz - 9),
                ShrineDungeon.OFFERING_BOX.get().defaultBlockState()
                        .setValue(ShrineDungeon.ShrineOfferingBoxBlock.FACING, Direction.SOUTH));
        world.setBlockAndUpdate(new BlockPos(cx + 3, courtY, cz - 9),
                ShrineDungeon.OFFERING_BOX.get().defaultBlockState()
                        .setValue(ShrineDungeon.ShrineOfferingBoxBlock.FACING, Direction.SOUTH));

        // Inner precinct lanterns
        int[][] courtLanterns = {
                {-11, 6}, {11, 6}, {-11, 0}, {11, 0},
                {-9, -6}, {9, -6}, {-7, -9}, {7, -9}
        };
        for (int[] off : courtLanterns) {
            placeLantern(world, new BlockPos(cx + off[0], courtY, cz + off[1]), 0);
        }

        // -------------------------------------------------------------------
        // PASS 4: Monumental Grand Main Hall (大本殿) — 100% Solid & Enclosed!
        // -------------------------------------------------------------------
        buildGrandMainHall(world, hall, chest, sanctumY, courtY);

        // -------------------------------------------------------------------
        // PASS 5: West Oni Precinct & East Tengu Precinct
        // -------------------------------------------------------------------
        buildOniPrecinct(world, oniAnchor, oniY);
        buildTenguPrecinct(world, tenguAnchor, tenguY);

        // -------------------------------------------------------------------
        // PASS 6: Towering Ancient Spirit Cedar Trees framing outer ruin
        // -------------------------------------------------------------------
        int[][] treeSpots = {
                {-19, 39}, {19, 39}, {-22, 26}, {22, 26},
                {-22, 12}, {22, 12}, {-14, -19}, {14, -19},
                {-34, -11}, {34, -11}, {-33, 5}, {33, 5}
        };
        for (int[] off : treeSpots) {
            buildAncientTree(world, new BlockPos(cx + off[0],
                    world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            cx + off[0], cz + off[1]), cz + off[1]));
        }

        // -------------------------------------------------------------------
        // PASS 7: Apply initial sealed barrier & dim amber lantern lighting
        // -------------------------------------------------------------------
        applyPrecinctState(world, site, true, false, false);
    }

    @Override
    public void restore(ServerLevel world, ShrineSite site, boolean sealed, boolean entryAllowed) {
        if (world.getBlockState(site.chest()).is(Blocks.BARREL)) {
            place(world, site);
            return;
        }
        applyPrecinctState(world, site, sealed, entryAllowed, false);
    }

    @Override
    public void sealChanged(ServerLevel world, ShrineSite site, boolean sealed, boolean entryAllowed) {
        applyPrecinctState(world, site, sealed, entryAllowed, !sealed && !entryAllowed);
    }

    @Override
    public void emerged(ServerLevel world, ShrineSite site, Mob boss) {
        int sanctumY = site.chest().getY();
        BlockPos start = new BlockPos(site.hall().getX(), sanctumY, site.hall().getZ() + 3);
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
        world.sendParticles(FOXFIRE_DUST, burstPos.x, burstPos.y, burstPos.z, 44, 1.6, 1.2, 1.6, 0.08);
        world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, burstPos.x, burstPos.y, burstPos.z, 32, 1.3, 1.0, 1.3, 0.08);
        world.sendParticles(ParticleTypes.LARGE_SMOKE, burstPos.x, burstPos.y, burstPos.z, 26, 1.4, 0.9, 1.4, 0.05);
        world.playSound(null, start, ShrineDungeon.SFX_FOX_ROAR.get(), SoundSource.HOSTILE, 2.0f, 1.0f);

        for (ServerPlayer sp : world.players()) {
            if (sp.distanceToSqr(burstPos) <= 72.0 * 72.0) {
                PlayerSync.startCircle(sp, new SigilStart(
                        "shrine_tail_sweep_sigil", world.getGameTime(), boss.getId(),
                        new Vec3(target.getX() + 0.5, target.getY() + 0.15, target.getZ() + 0.5),
                        0f, -90f, world.random.nextLong()));
            }
        }
    }

    // -----------------------------------------------------------------------
    // Seal Barrier & Precinct Lantern State Transitions
    // -----------------------------------------------------------------------
    static void release(ServerLevel world,ShrineSite site,int index,ShrineCycle cycle){
        var a=Vec3.atCenterOf(site.shrines().get(index)).add(0,1,0);
        var b=Vec3.atCenterOf(site.chest()).add(0,cycle.remaining(),4);
        for(int i=0;i<=48;i++){
            double t=i/48.0;
            var p=a.lerp(b,t).add(0,Math.sin(t*Math.PI)*4,0);
            world.sendParticles(FOXFIRE_DUST,p.x,p.y,p.z,2,.06,.06,.06,0);
        }
        world.playSound(null,site.shrines().get(index),ShrineDungeon.SFX_SEAL_BREAK.get(),
                SoundSource.BLOCKS,1f,1.3f-.15f*cycle.remaining());
        for(var player:world.players())if(site.center().closerToCenterThan(player.position(),ShrineRules.DATA.activation()))
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "shrine.solarion.progress",3-cycle.remaining()),true);
    }

    private static void applyPrecinctState(ServerLevel world, ShrineSite site,
                                           boolean sealed, boolean entryAllowed, boolean unsealFx) {
        BlockPos hall = site.hall();
        int sanctumY = site.chest().getY();
        int doorZ = hall.getZ() + 2; // cz - 11: tightly framed inside the Main Hall front wall!
        BlockState barrier = sealed
                ? ShrineDungeon.SEAL_BARRIER.get().defaultBlockState()
                : Blocks.AIR.defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                // Each broken ward removes one horizontal band, leaving the bottom locked until the last.
                var cycle=AbandonedShrine.get(world).cycle;
                world.setBlockAndUpdate(new BlockPos(hall.getX()+dx,sanctumY+dy,doorZ),
                        dy<cycle.remaining()?barrier:Blocks.AIR.defaultBlockState());
            }
        }

        int lightState = sealed ? 0 : (entryAllowed ? 2 : 1);
        BlockPos c = site.center();
        for (int dz = -26; dz <= 46; dz++) {
            for (int dx = -38; dx <= 38; dx++) {
                BlockPos probe = c.offset(dx, 0, dz);
                if (!world.hasChunkAt(probe)) continue;
                for (int dy = -10; dy <= 16; dy++) {
                    BlockPos p = c.offset(dx, dy, dz);
                    BlockState st = world.getBlockState(p);
                    if (st.is(ShrineDungeon.STONE_LANTERN.get())
                            && st.getValue(ShrineDungeon.ShrineStoneLanternBlock.STATE) != lightState) {
                        world.setBlockAndUpdate(p, st.setValue(ShrineDungeon.ShrineStoneLanternBlock.STATE, lightState));
                    }
                }
            }
        }

        var progress=AbandonedShrine.get(world).cycle;
        for(int i=0;i<3;i++){
            var anchor=site.shrines().get(i);
            var lamp=anchor.offset(i==0?-2:i==1?2:3,0,i==2?2:3);
            if(world.hasChunkAt(lamp))world.setBlockAndUpdate(lamp,
                    ShrineDungeon.STONE_LANTERN.get().defaultBlockState()
                        .setValue(ShrineDungeon.ShrineStoneLanternBlock.STATE,progress.pending(i)?0:2));
        }
        if (unsealFx) {
            Vec3 fx = new Vec3(hall.getX() + 0.5, sanctumY + 1.6, doorZ + 0.5);
            world.sendParticles(SEAL_DUST, fx.x, fx.y, fx.z, 48, 1.6, 1.4, 0.8, 0.12);
            world.sendParticles(FOXFIRE_DUST, fx.x, fx.y, fx.z, 36, 1.4, 1.2, 0.8, 0.08);
            world.playSound(null, hall, ShrineDungeon.SFX_SEAL_BREAK.get(), SoundSource.BLOCKS, 1.9f, 1.0f);
            for (ServerPlayer sp : world.players()) {
                if (sp.distanceToSqr(fx) <= 72.0 * 72.0) {
                    PlayerSync.startCircle(sp, new SigilStart(
                            "shrine_seal_break_sigil", world.getGameTime(), -1,
                            fx, 0f, 0f, world.random.nextLong()));
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Grand Main Hall (大本殿) — Solid Enclosed Sanctum + Sweeping Irimoya Roof
    // -----------------------------------------------------------------------
    private static void buildGrandMainHall(ServerLevel world, BlockPos hall, BlockPos chest,
                                           int sanctumY, int courtY) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState ofuda = ShrineDungeon.OFUDA_PILLAR.get().defaultBlockState();
        BlockState beamX = ShrineDungeon.TORII_BEAM.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState plank = ShrineDungeon.WEATHERED_PLANKS.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rStair = ShrineDungeon.ROOF_STAIRS.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();
        BlockState latNS = ShrineDungeon.CEDAR_LATTICE.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineCedarLatticeBlock.FACING, Direction.SOUTH);
        BlockState latEW = ShrineDungeon.CEDAR_LATTICE.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineCedarLatticeBlock.FACING, Direction.EAST);

        int hx = hall.getX(), hz = hall.getZ();
        int doorZ = hz + 2;      // cz - 11: tightly framed inside south wall (4 full blocks north of boss!)
        int backZ = hz - 6;      // cz - 19
        int outerMinX = hx - 9, outerMaxX = hx + 9;
        int innerMinX = hx - 4, innerMaxX = hx + 4;

        // Solid stone foundation plinth under entire grand Main Hall (zero holes!)
        for (int x = outerMinX; x <= outerMaxX; x++) {
            for (int z = backZ - 2; z <= doorZ + 1; z++) {
                BlockPos floor = new BlockPos(x, sanctumY - 1, z);
                fillSolidDown(world, floor);
                boolean insideSanctum = x >= innerMinX && x <= innerMaxX && z >= backZ && z <= doorZ;
                world.setBlockAndUpdate(floor, insideSanctum ? plank : stoneVariant(x, z));
            }
        }

        // Front wide stone step apron linking doorZ -> courtyard
        for (int x = hx - 2; x <= hx + 2; x++) {
            BlockPos stepTop = new BlockPos(x, sanctumY - 1, doorZ + 1);
            fillSolidDown(world, stepTop);
            world.setBlockAndUpdate(stepTop, stone);
            if (sanctumY > courtY) {
                world.setBlockAndUpdate(new BlockPos(x, sanctumY - 1, doorZ + 1),
                        ShrineDungeon.MOSSY_STAIRS.get().defaultBlockState()
                                .setValue(StairBlock.FACING, Direction.NORTH));
            }
        }

        // 1) Completely enclosed 4-walled Inner Sanctum (内陣)
        for (int y = 0; y <= 5; y++) {
            int wy = sanctumY + y;
            // North back wall
            for (int x = innerMinX; x <= innerMaxX; x++) {
                boolean col = (x == innerMinX || x == innerMaxX);
                boolean innerCol = (x == hx - 2 || x == hx + 2);
                world.setBlockAndUpdate(new BlockPos(x, wy, backZ),
                        col ? pillar : (innerCol ? ofuda : plank));
            }
            // West & East sanctum walls (torn shoji windows framed by planks & pillars)
            for (int z = backZ + 1; z < doorZ; z++) {
                boolean win = (z == hz - 2 || z == hz - 1) && (y == 2 || y == 3);
                world.setBlockAndUpdate(new BlockPos(innerMinX, wy, z), win ? latEW : plank);
                world.setBlockAndUpdate(new BlockPos(innerMaxX, wy, z), win ? latEW : plank);
            }
            // South front wall with clean 3x3 sealed doorway (x ∈ [hx-1..hx+1], y ∈ [0..2])
            for (int x = innerMinX; x <= innerMaxX; x++) {
                boolean inDoorway = Math.abs(x - hx) <= 1 && y <= 2;
                if (inDoorway) continue;
                boolean jamb = Math.abs(x - hx) == 2;
                boolean corner = (x == innerMinX || x == innerMaxX);
                boolean win = (Math.abs(x - hx) == 3) && (y == 2 || y == 3);
                BlockState st = corner ? pillar : (jamb ? pillar : (y == 3 && Math.abs(x - hx) <= 2 ? beamX : (win ? latNS : plank)));
                world.setBlockAndUpdate(new BlockPos(x, wy, doorZ), st);
            }
        }
        // Hanging shimenawa & grand crossbeam directly over the doorway
        for (int x = hx - 2; x <= hx + 2; x++) {
            world.setBlockAndUpdate(new BlockPos(x, sanctumY + 4, doorZ + 1), beamX);
            if (Math.abs(x - hx) <= 1) {
                world.setBlockAndUpdate(new BlockPos(x, sanctumY + 3, doorZ + 1),
                        ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                                .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.SOUTH));
            }
        }

        // 2) Grand Outer Vermilion Veranda Colonnade (外陣・縁側)
        for (int x : new int[]{outerMinX, outerMinX + 3, outerMaxX - 3, outerMaxX}) {
            for (int z : new int[]{backZ - 1, backZ + 2, doorZ}) {
                for (int y = 0; y <= 4; y++) {
                    world.setBlockAndUpdate(new BlockPos(x, sanctumY + y, z), pillar);
                }
            }
        }
        // Decorative torn shoji screens connecting inner aisles
        for (int side : new int[]{-1, 1}) {
            int wx = hx + side * 6;
            for (int y = 0; y <= 3; y++) {
                world.setBlockAndUpdate(new BlockPos(wx, sanctumY + y, doorZ), latNS);
            }
        }

        // 3) Soaring Double-Tier Curved Irimoya Kawara Roof + Chigi & Katsuogi Finials!
        // Lower sweeping eaves
        for (int x = outerMinX - 2; x <= outerMaxX + 2; x++) {
            for (int z = backZ - 3; z <= doorZ + 2; z++) {
                if (z == backZ - 3) world.setBlockAndUpdate(new BlockPos(x, sanctumY + 5, z), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
                else if (z == doorZ + 2) world.setBlockAndUpdate(new BlockPos(x, sanctumY + 5, z), rStair.setValue(StairBlock.FACING, Direction.NORTH));
                else world.setBlockAndUpdate(new BlockPos(x, sanctumY + 5, z), rTile);
            }
        }
        // Upper gable tiers (rising majestically to sanctumY + 12)
        int midZ = (backZ + doorZ) / 2;
        for (int tier = 0; tier < 5; tier++) {
            int ry = sanctumY + 6 + tier;
            int halfZ = 5 - tier;
            int xPad = Math.max(0, 10 - tier);
            for (int x = hx - xPad; x <= hx + xPad; x++) {
                if (halfZ <= 0) {
                    world.setBlockAndUpdate(new BlockPos(x, ry, midZ), rTile);
                    world.setBlockAndUpdate(new BlockPos(x, ry + 1, midZ), rSlab);
                } else {
                    for (int dz = -halfZ; dz <= halfZ; dz++) {
                        BlockState bs = dz == -halfZ ? rStair.setValue(StairBlock.FACING, Direction.SOUTH)
                                : (dz == halfZ ? rStair.setValue(StairBlock.FACING, Direction.NORTH) : rTile);
                        world.setBlockAndUpdate(new BlockPos(x, ry, midZ + dz), bs);
                    }
                }
            }
        }
        // Iconic upturned ridge end-caps & Katsuogi roof logs
        for (int x : new int[]{hx - 5, hx - 2, hx, hx + 2, hx + 5}) {
            world.setBlockAndUpdate(new BlockPos(x, sanctumY + 12, midZ), beamX);
        }
        // Crossed golden-trimmed Chigi horns at east & west gable ends
        for (int sx : new int[]{hx - 5, hx + 5}) {
            world.setBlockAndUpdate(new BlockPos(sx, sanctumY + 13, midZ - 1), beamX);
            world.setBlockAndUpdate(new BlockPos(sx, sanctumY + 13, midZ + 1), beamX);
            world.setBlockAndUpdate(new BlockPos(sx, sanctumY + 14, midZ - 2), beamX);
            world.setBlockAndUpdate(new BlockPos(sx, sanctumY + 14, midZ + 2), beamX);
        }

        // 4) Intact Sacred Reward Altar inside Sanctum at EXACT site.chest()!
        BlockPos altarBase = chest.below();
        fillSolidDown(world, altarBase);
        world.setBlockAndUpdate(altarBase, stone);
        world.setBlockAndUpdate(altarBase.west(), stone);
        world.setBlockAndUpdate(altarBase.east(), stone);
        world.setBlockAndUpdate(chest, ShrineDungeon.TREASURE_CHEST.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineTreasureChestBlock.FACING, Direction.SOUTH));
        world.setBlockAndUpdate(chest.offset(-2, 0, 0), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(chest.offset(2, 0, 0), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
        world.setBlockAndUpdate(chest.offset(-2, 1, -1), ofuda);
        world.setBlockAndUpdate(chest.offset(2, 1, -1), ofuda);
    }

    // -----------------------------------------------------------------------
    // Great First Torii (15w x 14h, 2x2 massive seamless pillars!)
    // -----------------------------------------------------------------------
    private static void buildGreatTorii(ServerLevel world, BlockPos base) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState beam = ShrineDungeon.TORII_BEAM.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState roof = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState shimenawa = ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.SOUTH);

        for (int s : new int[]{-5, 5}) {
            for (int dx = 0; dx <= 1; dx++) {
                int px = s < 0 ? s - dx : s + dx;
                for (int dz = -1; dz <= 0; dz++) {
                    fillSolidDown(world, base.offset(px, -1, dz));
                    world.setBlockAndUpdate(base.offset(px, 0, dz), stone);
                    world.setBlockAndUpdate(base.offset(px, 1, dz), stone);
                    for (int y = 2; y <= 10; y++) {
                        world.setBlockAndUpdate(base.offset(px, y, dz), pillar);
                    }
                }
            }
        }
        // Lower thick nuki crossbeam
        for (int x = -8; x <= 8; x++) {
            world.setBlockAndUpdate(base.offset(x, 8, 0), beam);
            world.setBlockAndUpdate(base.offset(x, 8, -1), beam);
        }
        // Center cursed name plaque
        world.setBlockAndUpdate(base.offset(0, 9, 0), ShrineDungeon.OFUDA_PILLAR.get().defaultBlockState());
        world.setBlockAndUpdate(base.offset(0, 10, 0), ShrineDungeon.OFUDA_PILLAR.get().defaultBlockState());
        // Upper sweeping curved kasagi beam + upturned kawara cap
        for (int x = -9; x <= 9; x++) {
            int lift = Math.abs(x) >= 8 ? 1 : 0;
            world.setBlockAndUpdate(base.offset(x, 11 + lift, 0), beam);
            world.setBlockAndUpdate(base.offset(x, 11 + lift, -1), beam);
            world.setBlockAndUpdate(base.offset(x, 12 + lift, 0), lift > 0 ? roof : rSlab);
            world.setBlockAndUpdate(base.offset(x, 12 + lift, -1), lift > 0 ? roof : rSlab);
        }
        // Giant hanging shimenawa spanning the wide grand portal
        for (int x = -4; x <= 4; x++) {
            world.setBlockAndUpdate(base.offset(x, 7, 0), shimenawa);
        }
    }

    // -----------------------------------------------------------------------
    // Towering Two-Story Romon Gatehouse (楼門, 17w x 7d x 14h)
    // -----------------------------------------------------------------------
    private static void buildRomonGatehouse(ServerLevel world, BlockPos base) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState beamX = ShrineDungeon.TORII_BEAM.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState plank = ShrineDungeon.WEATHERED_PLANKS.get().defaultBlockState();
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rStair = ShrineDungeon.ROOF_STAIRS.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();
        BlockState latNS = ShrineDungeon.CEDAR_LATTICE.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineCedarLatticeBlock.FACING, Direction.SOUTH);

        for (int x = -8; x <= 8; x++) {
            for (int z = -3; z <= 3; z++) {
                fillSolidDown(world, base.offset(x, -1, z));
                world.setBlockAndUpdate(base.offset(x, -1, z), stoneVariant(x, z));
            }
        }
        // Lower story with wide 5-block open archway (x ∈ [-2..+2])
        for (int y = 0; y <= 4; y++) {
            for (int x : new int[]{-8, -3, 3, 8}) {
                for (int z : new int[]{-3, 3}) {
                    world.setBlockAndUpdate(base.offset(x, y, z), pillar);
                }
            }
            for (int x = -7; x <= -4; x++) {
                world.setBlockAndUpdate(base.offset(x, y, -3), y == 1 || y == 2 ? latNS : plank);
                world.setBlockAndUpdate(base.offset(x, y, 3), y == 1 || y == 2 ? latNS : plank);
                world.setBlockAndUpdate(base.offset(-x, y, -3), y == 1 || y == 2 ? latNS : plank);
                world.setBlockAndUpdate(base.offset(-x, y, 3), y == 1 || y == 2 ? latNS : plank);
            }
        }
        // Lower overhanging kawara balcony roof
        for (int x = -9; x <= 9; x++) {
            for (int z = -4; z <= 4; z++) {
                BlockState bs = z == -4 ? rStair.setValue(StairBlock.FACING, Direction.SOUTH)
                        : (z == 4 ? rStair.setValue(StairBlock.FACING, Direction.NORTH) : rTile);
                world.setBlockAndUpdate(base.offset(x, 5, z), bs);
            }
        }
        // Upper story sanctuary gallery
        for (int y = 6; y <= 9; y++) {
            for (int x = -7; x <= 7; x++) {
                boolean col = (x == -7 || x == -3 || x == 0 || x == 3 || x == 7);
                BlockState st = col ? pillar : (y == 7 || y == 8 ? latNS : plank);
                world.setBlockAndUpdate(base.offset(x, y, -2), st);
                world.setBlockAndUpdate(base.offset(x, y, 2), st);
            }
            for (int z = -1; z <= 1; z++) {
                world.setBlockAndUpdate(base.offset(-7, y, z), plank);
                world.setBlockAndUpdate(base.offset(7, y, z), plank);
            }
        }
        // Upper soaring kawara roof
        for (int tier = 0; tier < 4; tier++) {
            int ry = 10 + tier;
            int halfZ = 3 - tier;
            int xSpan = 9 - tier;
            for (int x = -xSpan; x <= xSpan; x++) {
                if (halfZ <= 0) {
                    world.setBlockAndUpdate(base.offset(x, ry, 0), beamX);
                    world.setBlockAndUpdate(base.offset(x, ry + 1, 0), rSlab);
                } else {
                    for (int dz = -halfZ; dz <= halfZ; dz++) {
                        BlockState bs = dz == -halfZ ? rStair.setValue(StairBlock.FACING, Direction.SOUTH)
                                : (dz == halfZ ? rStair.setValue(StairBlock.FACING, Direction.NORTH) : rTile);
                        world.setBlockAndUpdate(base.offset(x, ry, dz), bs);
                    }
                }
            }
        }
        // Hanging shimenawa & flanking guardian komainu inside archway
        for (int x = -2; x <= 2; x++) {
            world.setBlockAndUpdate(base.offset(x, 4, 3),
                    ShrineDungeon.SHIMENAWA.get().defaultBlockState()
                            .setValue(ShrineDungeon.ShrineShimenawaBlock.FACING, Direction.SOUTH));
        }
        placeKomainu(world, base.offset(-5, 0, 4), Direction.SOUTH);
        placeKomainu(world, base.offset(5, 0, 4), Direction.SOUTH);
    }

    // -----------------------------------------------------------------------
    // Sacred Pond & Bridge (神池・反り橋 — Kappa Sanctum at shrines[2])
    // -----------------------------------------------------------------------
    private static void buildSacredPondAndKappa(ServerLevel world, int cx, int cz,
                                                int courtY, BlockPos kappaAnchor, int kappaY) {
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState slab = ShrineDungeon.MOSSY_SLAB.get().defaultBlockState();
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();

        // Wide stone-lined pond x ∈ [-15..+15], z ∈ [+10..+20]
        for (int z = cz + 10; z <= cz + 20; z++) {
            for (int x = cx - 15; x <= cx + 15; x++) {
                double dx = (x - cx) / 15.0;
                double dz = (z - (cz + 15)) / 5.5;
                double dist = Math.hypot(dx, dz);
                if (dist > 1.08) continue;

                // Ensure solid stone bed 2 blocks below surface (zero holes!)
                BlockPos bed = new BlockPos(x, kappaY - 3, z);
                fillSolidDown(world, bed);
                world.setBlockAndUpdate(bed, stone);
                world.setBlockAndUpdate(bed.above(), stone);
                clearVolume(world, x, x, kappaY, kappaY + 8, z, z);

                boolean onBridge = Math.abs(x - cx) <= 2;
                boolean onIsland = Math.hypot(x - kappaAnchor.getX(), z - kappaAnchor.getZ()) <= 3.1;
                if (onBridge || onIsland) {
                    world.setBlockAndUpdate(new BlockPos(x, kappaY - 1, z), stoneVariant(x, z));
                    if (onBridge && Math.abs(x - cx) == 2 && (z - cz) % 3 == 0) {
                        world.setBlockAndUpdate(new BlockPos(x, kappaY, z), pillar);
                        world.setBlockAndUpdate(new BlockPos(x, kappaY + 1, z), slab);
                    }
                } else if (dist <= 0.94) {
                    world.setBlockAndUpdate(new BlockPos(x, kappaY - 1, z), Blocks.WATER.defaultBlockState());
                    world.setBlockAndUpdate(new BlockPos(x, kappaY - 2, z), Blocks.WATER.defaultBlockState());
                    if ((x * 7 + z * 13) % 13 == 0) {
                        world.setBlockAndUpdate(new BlockPos(x, kappaY, z), Blocks.LILY_PAD.defaultBlockState());
                    }
                } else {
                    world.setBlockAndUpdate(new BlockPos(x, kappaY - 1, z), stone);
                }
            }
        }
        // Twin water hokora shrines overlooking the sacred pond
        buildHokora(world, new BlockPos(cx - 11, courtY, cz + 15), Direction.EAST, stone);
        buildHokora(world, new BlockPos(cx + 11, courtY, cz + 15), Direction.WEST, stone);
        placeBrazierPedestal(world, new BlockPos(cx - 4, kappaY, cz + 15));
        placeBrazierPedestal(world, new BlockPos(cx + 4, kappaY, cz + 15));
    }

    // -----------------------------------------------------------------------
    // Ruined Vermilion Cloisters (荒廃した廻廊) — unmistakably massive & ruined!
    // -----------------------------------------------------------------------
    private static void buildRuinedCloisters(ServerLevel world, int cx, int cz, int courtY) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();
        BlockState lat = ShrineDungeon.CEDAR_LATTICE.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineCedarLatticeBlock.FACING, Direction.EAST);

        // 4 quadrant corner cloisters with deliberate collapse gaps & moss rubble
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int xBase = cx + sx * 16;
                int zStart = sz < 0 ? cz - 9 : cz + 2;
                int zEnd = sz < 0 ? cz - 6 : cz + 8;
                for (int z = zStart; z <= zEnd; z++) {
                    boolean collapsed = ((z + sx * 3 + sz * 5) & 7) == 0;
                    boolean postSpot = (z == zStart || z == zEnd || z % 3 == 0);
                    if (postSpot && !collapsed) {
                        for (int y = 0; y <= 3; y++) {
                            world.setBlockAndUpdate(new BlockPos(xBase, courtY + y, z), pillar);
                        }
                    } else if (!collapsed && z % 2 == 0) {
                        world.setBlockAndUpdate(new BlockPos(xBase, courtY, z), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
                        world.setBlockAndUpdate(new BlockPos(xBase, courtY + 1, z), lat);
                    }
                    // Sweeping roof with deliberate missing holes showing ruin
                    if (!collapsed) {
                        for (int dx = -1; dx <= 1; dx++) {
                            world.setBlockAndUpdate(new BlockPos(xBase + dx, courtY + 4, z),
                                    dx == 0 ? rTile : rSlab);
                        }
                    } else {
                        // Fallen roof rubble & cobweb
                        world.setBlockAndUpdate(new BlockPos(xBase + sx, courtY, z), rSlab);
                        world.setBlockAndUpdate(new BlockPos(xBase, courtY + 1, z), Blocks.COBWEB.defaultBlockState());
                    }
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // West Grand Temizuya & East Bell / Ema Hall
    // -----------------------------------------------------------------------
    private static void buildGrandTemizuya(ServerLevel world, BlockPos base) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        BlockState rStair = ShrineDungeon.ROOF_STAIRS.get().defaultBlockState();
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();

        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                fillSolidDown(world, base.offset(dx, -1, dz));
                world.setBlockAndUpdate(base.offset(dx, -1, dz), stoneVariant(dx, dz));
                clearVolume(world, base.getX() + dx, base.getX() + dx, base.getY(), base.getY() + 7, base.getZ() + dz, base.getZ() + dz);
            }
        }
        for (int sx : new int[]{-3, 3}) {
            for (int sz : new int[]{-2, 2}) {
                world.setBlockAndUpdate(base.offset(sx, 0, sz), stone);
                for (int y = 1; y <= 3; y++) world.setBlockAndUpdate(base.offset(sx, y, sz), pillar);
            }
        }
        // Large clear stone water basin
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 1;
                world.setBlockAndUpdate(base.offset(dx, 0, dz), rim ? stone : Blocks.WATER.defaultBlockState());
            }
        }
        for (int dx = -4; dx <= 4; dx++) {
            world.setBlockAndUpdate(base.offset(dx, 4, -3), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
            world.setBlockAndUpdate(base.offset(dx, 4, 3), rStair.setValue(StairBlock.FACING, Direction.NORTH));
            for (int dz = -2; dz <= 2; dz++) world.setBlockAndUpdate(base.offset(dx, 4, dz), rTile);
            world.setBlockAndUpdate(base.offset(dx, 5, -1), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
            world.setBlockAndUpdate(base.offset(dx, 5, 1), rStair.setValue(StairBlock.FACING, Direction.NORTH));
            world.setBlockAndUpdate(base.offset(dx, 5, 0), rTile);
            world.setBlockAndUpdate(base.offset(dx, 6, 0), rSlab);
        }
    }

    private static void buildBellAndEmaHall(ServerLevel world, BlockPos base) {
        BlockState pillar = ShrineDungeon.OFUDA_PILLAR.get().defaultBlockState();
        BlockState ema = ShrineDungeon.EMA_RACK.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineEmaRackBlock.FACING, Direction.SOUTH);
        BlockState rStair = ShrineDungeon.ROOF_STAIRS.get().defaultBlockState();
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();

        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                fillSolidDown(world, base.offset(dx, -1, dz));
                world.setBlockAndUpdate(base.offset(dx, -1, dz), stoneVariant(dx, dz));
                clearVolume(world, base.getX() + dx, base.getX() + dx, base.getY(), base.getY() + 7, base.getZ() + dz, base.getZ() + dz);
            }
        }
        for (int sx : new int[]{-3, 3}) {
            for (int sz : new int[]{-2, 2}) {
                for (int y = 0; y <= 3; y++) world.setBlockAndUpdate(base.offset(sx, y, sz), pillar);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            world.setBlockAndUpdate(base.offset(dx, 0, -2), ema);
        }
        world.setBlockAndUpdate(base.offset(0, 2, 0), Blocks.BELL.defaultBlockState());
        for (int dx = -4; dx <= 4; dx++) {
            world.setBlockAndUpdate(base.offset(dx, 4, -3), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
            world.setBlockAndUpdate(base.offset(dx, 4, 3), rStair.setValue(StairBlock.FACING, Direction.NORTH));
            for (int dz = -2; dz <= 2; dz++) world.setBlockAndUpdate(base.offset(dx, 4, dz), rTile);
            world.setBlockAndUpdate(base.offset(dx, 5, -1), rStair.setValue(StairBlock.FACING, Direction.SOUTH));
            world.setBlockAndUpdate(base.offset(dx, 5, 1), rStair.setValue(StairBlock.FACING, Direction.NORTH));
            world.setBlockAndUpdate(base.offset(dx, 5, 0), rTile);
            world.setBlockAndUpdate(base.offset(dx, 6, 0), rSlab);
        }
    }

    // -----------------------------------------------------------------------
    // West Oni Precinct (鬼門社) & East Tengu Precinct (風神堂)
    // -----------------------------------------------------------------------
    private static void buildOniPrecinct(ServerLevel world, BlockPos anchor, int y) {
        buildSubArena(world, anchor, y, 8);
        clearVolume(world, anchor.getX() - 12, anchor.getX() - 2, y, y + 12, anchor.getZ() - 7, anchor.getZ() + 7);
        buildSubHall(world, anchor.offset(-8, 0, 0), Direction.EAST, ShrineDungeon.OFUDA_PILLAR.get().defaultBlockState());
        placeBrazierPedestal(world, anchor.offset(-3, 0, -4));
        placeBrazierPedestal(world, anchor.offset(-3, 0, 4));
        placeKomainu(world, anchor.offset(-4, 0, -3), Direction.EAST);
        placeKomainu(world, anchor.offset(-4, 0, 3), Direction.EAST);
    }

    private static void buildTenguPrecinct(ServerLevel world, BlockPos anchor, int y) {
        buildSubArena(world, anchor, y, 8);
        clearVolume(world, anchor.getX() + 2, anchor.getX() + 12, y, y + 12, anchor.getZ() - 7, anchor.getZ() + 7);
        buildSubHall(world, anchor.offset(8, 0, 0), Direction.WEST, ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState());
        placeBrazierPedestal(world, anchor.offset(3, 0, -4));
        placeBrazierPedestal(world, anchor.offset(3, 0, 4));
        placeKomainu(world, anchor.offset(4, 0, -3), Direction.WEST);
        placeKomainu(world, anchor.offset(4, 0, 3), Direction.WEST);
    }

    private static void buildSubArena(ServerLevel world, BlockPos anchor, int y, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > r + 0.5) continue;
                BlockPos top = new BlockPos(anchor.getX() + dx, y - 1, anchor.getZ() + dz);
                fillSolidDown(world, top);
                world.setBlockAndUpdate(top, d <= r - 2.2
                        ? ShrineDungeon.GRAVEL.get().defaultBlockState()
                        : stoneVariant(dx, dz));
            }
        }
    }

    private static void buildSubHall(ServerLevel world, BlockPos base, Direction facing, BlockState accent) {
        BlockState pillar = ShrineDungeon.VERMILION_PILLAR.get().defaultBlockState();
        BlockState plank = ShrineDungeon.WEATHERED_PLANKS.get().defaultBlockState();
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                fillSolidDown(world, base.offset(dx, -1, dz));
                world.setBlockAndUpdate(base.offset(dx, -1, dz), stoneVariant(dx, dz));
            }
        }
        for (int y = 0; y <= 4; y++) {
            for (int dx : new int[]{-3, 3}) {
                for (int dz : new int[]{-4, 4}) {
                    world.setBlockAndUpdate(base.offset(dx, y, dz), y % 2 == 0 ? pillar : accent);
                }
            }
            for (int dx = -2; dx <= 2; dx++) {
                if (facing == Direction.EAST) world.setBlockAndUpdate(base.offset(-3, y, dx), plank);
                else world.setBlockAndUpdate(base.offset(3, y, dx), plank);
            }
        }
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                world.setBlockAndUpdate(base.offset(dx, 5, dz), rTile);
            }
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                world.setBlockAndUpdate(base.offset(dx, 6, dz), rTile);
            }
        }
        for (int dz = -4; dz <= 4; dz++) {
            world.setBlockAndUpdate(base.offset(0, 7, dz), rSlab);
        }
        placeLantern(world, base.relative(facing, 4), 0);
    }

    private static void buildHokora(ServerLevel world, BlockPos base, Direction facing, BlockState body) {
        BlockState rTile = ShrineDungeon.ROOF_TILE.get().defaultBlockState();
        BlockState rSlab = ShrineDungeon.ROOF_SLAB.get().defaultBlockState();
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                fillSolidDown(world, base.offset(dx, -1, dz));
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

    // -----------------------------------------------------------------------
    // Elevation Bridging, Grading, Trees & Helpers
    // -----------------------------------------------------------------------
    private static void gradeTerrace(ServerLevel world, int x0, int x1, int z0, int z1, int y, boolean clearTop) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                BlockPos floor = new BlockPos(x, y - 1, z);
                fillSolidDown(world, floor);
                clearVolume(world,x,x,y,y+18,z,z);
                if (clearTop) {
                    world.setBlockAndUpdate(floor, ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
                }
            }
        }
    }

    private static void buildAncientTree(ServerLevel world, BlockPos base) {
        BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
        BlockState leaves = Blocks.DARK_OAK_LEAVES.defaultBlockState();
        fillSolidDown(world, base.below());
        for (int y = 0; y <= 7; y++) {
            world.setBlockAndUpdate(base.above(y), log);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.hypot(dx, dz) <= 2.4) {
                    world.setBlockAndUpdate(base.offset(dx, 7, dz), leaves);
                }
                if (Math.hypot(dx, dz) <= 1.5) {
                    world.setBlockAndUpdate(base.offset(dx, 8, dz), leaves);
                }
            }
        }
    }

    private static void placeBrazierPedestal(ServerLevel world, BlockPos p) {
        fillSolidDown(world, p.below());
        world.setBlockAndUpdate(p.below(), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
        world.setBlockAndUpdate(p, ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
        world.setBlockAndUpdate(p.above(), ShrineDungeon.FOXFIRE_BRAZIER.get().defaultBlockState());
    }

    private static void placeLantern(ServerLevel world, BlockPos p, int state) {
        fillSolidDown(world, p.below());
        world.setBlockAndUpdate(p.below(), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
        world.setBlockAndUpdate(p, ShrineDungeon.STONE_LANTERN.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineStoneLanternBlock.STATE, state));
    }

    private static void placeKomainu(ServerLevel world, BlockPos p, Direction facing) {
        fillSolidDown(world, p.below());
        world.setBlockAndUpdate(p.below(), ShrineDungeon.MOSSY_STONE.get().defaultBlockState());
        world.setBlockAndUpdate(p, ShrineDungeon.KOMAINU.get().defaultBlockState()
                .setValue(ShrineDungeon.ShrineKomainuBlock.FACING, facing));
    }

    private static void fillSolidDown(ServerLevel world, BlockPos top) {
        BlockState stone = ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
        for (int i = 0; i < MAX_FOUNDATION_DEPTH; i++) {
            BlockPos p = top.below(i);
            BlockState st = world.getBlockState(p);
            if (i > 0 && st.isSolid() && !st.is(Blocks.WATER) && !st.is(Blocks.AIR)) break;
            if (!st.isSolid()) {
                world.setBlockAndUpdate(p, stone);
            }
        }
    }

    private static void clearVolume(ServerLevel world, int x0, int x1, int y0, int y1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState st = world.getBlockState(p);
                    if (!st.isAir() && !st.is(ShrineDungeon.TREASURE_CHEST.get())) {
                        world.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    private static BlockState stoneVariant(int x, int z) {
        int h = Math.abs(x * 31 + z * 17) % 10;
        if (h == 0) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        if (h == 1) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        return ShrineDungeon.MOSSY_STONE.get().defaultBlockState();
    }
}
