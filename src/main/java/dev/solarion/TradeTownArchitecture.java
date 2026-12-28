package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Map;

/**
 * One-time architectural builder for the fixed Emerald Trade Town.
 * Supports both Full Town Mode (spaced anchors, e.g. +-9, +-8) and Compact Bazaar Mode
 * (automatic fallback if an older save already locked anchors at +-4, +-4).
 */
final class TradeTownArchitecture {
    private TradeTownArchitecture() {}

    static void build(ServerLevel world, BlockPos center, Map<String, BlockPos> positions) {
        int minSpacing = Integer.MAX_VALUE;
        var list = positions.values().stream().toList();
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                int dist = Math.abs(list.get(i).getX() - list.get(j).getX())
                        + Math.abs(list.get(i).getZ() - list.get(j).getZ());
                minSpacing = Math.min(minSpacing, dist);
            }
        }
        if (minSpacing >= 12) {
            buildFullTown(world, center, positions);
        } else {
            buildCompactBazaar(world, center, positions);
        }
    }

    private static void buildFullTown(ServerLevel w, BlockPos c, Map<String, BlockPos> positions) {
        int cy = c.getY();
        var cobble = TradeTownContent.COBBLE.get().defaultBlockState();
        var mosaic = TradeTownContent.COBBLE_MOSAIC.get().defaultBlockState();
        var plinth = TradeTownContent.STONE_PLINTH.get().defaultBlockState();
        var beam = TradeTownContent.TIMBER_BEAM.get().defaultBlockState();
        var roof = TradeTownContent.ROOF_TILE.get().defaultBlockState();
        var lamp = TradeTownContent.STREETLAMP.get().defaultBlockState();

        // Clear the complete roof and doorway envelope before furnishing the shops.
        for(int dx=-15;dx<=15;dx++)for(int dz=-13;dz<=13;dz++){
            int x=c.getX()+dx,z=c.getZ()+dz;
            clearColumn(w,x,cy,z,12);
            setAndFillDown(w,x,cy-1,z,Blocks.GRASS_BLOCK.defaultBlockState(),plinth);
        }
        // 1. Cobblestone avenues & gentle foundation grading
        for (int dz = -15; dz <= 16; dz++) {
            for (int dx = -3; dx <= 3; dx++) {
                int x = c.getX() + dx, z = c.getZ() + dz;
                clearColumn(w, x, cy, z, 7);
                setAndFillDown(w, x, cy - 1, z, (Math.abs(dx) == 3) ? plinth : cobble, plinth);
            }
        }
        for (int dx = -17; dx <= 17; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int x = c.getX() + dx, z = c.getZ() + dz;
                clearColumn(w, x, cy, z, 7);
                setAndFillDown(w, x, cy - 1, z, (Math.abs(dz) == 3) ? plinth : cobble, plinth);
            }
        }

        // 2. Central ornate mosaic plaza & tiered stone fountain
        for (int dz = -5; dz <= 5; dz++) {
            for (int dx = -5; dx <= 5; dx++) {
                double d = Math.hypot(dx, dz);
                if (d > 5.4) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                clearColumn(w, x, cy, z, 8);
                BlockState floor = (d <= 4.3 && (Math.abs(dx) == Math.abs(dz) || d >= 3.2)) ? mosaic : cobble;
                setAndFillDown(w, x, cy - 1, z, floor, plinth);
            }
        }
        // Fountain basin
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                int x = c.getX() + dx, z = c.getZ() + dz;
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (corner) {
                    place(w,new BlockPos(x, cy, z), plinth, 3);
                    place(w,new BlockPos(x, cy + 1, z), Blocks.POPPY.defaultBlockState(), 3);
                } else if (rim) {
                    place(w,new BlockPos(x, cy, z), plinth, 3);
                } else if (dx == 0 && dz == 0) {
                    place(w,new BlockPos(x, cy, z), plinth, 3);
                    place(w,new BlockPos(x, cy + 1, z), plinth, 3);
                    place(w,new BlockPos(x, cy + 2, z), lamp, 3);
                } else {
                    place(w,new BlockPos(x, cy, z), Blocks.WATER.defaultBlockState(), 3);
                }
            }
        }
        // 4 corner plaza wrought-iron streetlamps on timber pedestals
        for (int[] off : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            BlockPos lp = c.offset(off[0], 0, off[1]);
            place(w,lp, plinth, 3);
            place(w,lp.above(), beam, 3);
            place(w,lp.above(2), lamp, 3);
        }

        // 3. Southern Entrance Archway (town front view!)
        int archZ = c.getZ() + 15;
        for (int dy = 0; dy <= 5; dy++) {
            place(w,new BlockPos(c.getX() - 3, cy + dy, archZ), beam, 3);
            place(w,new BlockPos(c.getX() + 3, cy + dy, archZ), beam, 3);
        }
        for (int dx = -4; dx <= 4; dx++) {
            place(w,new BlockPos(c.getX() + dx, cy + 5, archZ), beam, 3);
            place(w,new BlockPos(c.getX() + dx, cy + 6, archZ), roof, 3);
            if (Math.abs(dx) <= 2) {
                place(w,new BlockPos(c.getX() + dx, cy + 7, archZ),
                        TradeTownContent.ROOF_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), 3);
            }
        }
        place(w,new BlockPos(c.getX() - 2, cy + 4, archZ), lamp, 3);
        place(w,new BlockPos(c.getX() + 2, cy + 4, archZ), lamp, 3);
        place(w,new BlockPos(c.getX(), cy + 5, archZ + 1),
                TradeTownContent.SIGN_CONSUMABLES.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH), 3);

        // Pocket gardens between the shops frame the crossroads without narrowing the paths.
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            for(int dz=6;dz<=11;dz++){
                var bed=c.offset(sx*4,0,sz*dz);
                place(w,bed.below(),Blocks.GRASS_BLOCK.defaultBlockState(),3);
                place(w,bed,(dz%2==0?Blocks.AZURE_BLUET:Blocks.ALLIUM).defaultBlockState(),3);
            }
            for(int dx=7;dx<=12;dx++){
                var edge=c.offset(sx*dx,0,sz*12);
                place(w,edge,Blocks.OAK_LEAVES.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true),3);
            }
        }
        // 4. Build the 4 Distinct Themed Shop Buildings anchored at exact merchant positions!
        for (var entry : positions.entrySet()) {
            String role = entry.getKey();
            BlockPos mPos = entry.getValue();
            Direction faceTowardPlaza = (mPos.getZ() < c.getZ()) ? Direction.SOUTH : Direction.NORTH;
            buildShop(w, mPos, faceTowardPlaza, role);
            // Smooth stepped walkway connecting shop doorway to nearest avenue
            connectPath(w, mPos.relative(faceTowardPlaza, 4), c, cy);
        }
    }

    private static void buildShop(ServerLevel w, BlockPos anchor, Direction front, String role) {
        // Anchor is the EXACT standing BlockPos of the merchant (floor at my - 1).
        int ax = anchor.getX(), ay = anchor.getY(), az = anchor.getZ();
        int fz = front == Direction.SOUTH ? 1 : -1;

        var plaster = TradeTownContent.PLASTER_WALL.get().defaultBlockState();
        var beam = TradeTownContent.TIMBER_BEAM.get().defaultBlockState();
        var plinth = TradeTownContent.STONE_PLINTH.get().defaultBlockState();
        var cobble = TradeTownContent.COBBLE.get().defaultBlockState();
        var roof = TradeTownContent.ROOF_TILE.get().defaultBlockState();
        var counter = TradeTownContent.COUNTER.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, front);
        var lamp = TradeTownContent.STREETLAMP.get().defaultBlockState();

        BlockState awning;
        BlockState sign;
        BlockState interiorFloor;
        switch (role) {
            case "consumables" -> {
                awning = TradeTownContent.AWNING_EMERALD.get().defaultBlockState();
                sign = TradeTownContent.SIGN_CONSUMABLES.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, front);
                interiorFloor = Blocks.SPRUCE_PLANKS.defaultBlockState();
            }
            case "materials" -> {
                awning = TradeTownContent.AWNING_COBALT.get().defaultBlockState();
                sign = TradeTownContent.SIGN_MATERIALS.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, front);
                interiorFloor = cobble;
            }
            case "books" -> {
                awning = TradeTownContent.AWNING_PLUM.get().defaultBlockState();
                sign = TradeTownContent.SIGN_BOOKS.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, front);
                interiorFloor = Blocks.DARK_OAK_PLANKS.defaultBlockState();
            }
            default -> {
                awning = TradeTownContent.AWNING_OCHRE.get().defaultBlockState();
                sign = TradeTownContent.SIGN_UTILITIES.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, front);
                interiorFloor = Blocks.OAK_PLANKS.defaultBlockState();
            }
        }

        // Building footprint: x in [-4..+4], zBack = -3*fz, zFront = +2*fz, awning overhangs to +3*fz
        for (int dx = -4; dx <= 4; dx++) {
            for (int lz = -3; lz <= 3; lz++) {
                int x = ax + dx, z = az + lz * fz;
                clearColumn(w, x, ay, z, 8);
                boolean porch = (lz == 3);
                setAndFillDown(w, x, ay - 1, z, porch ? cobble : (Math.abs(dx) == 4 || lz == -3 ? plinth : interiorFloor), plinth);
            }
        }

        // Corner timber beams & plaster walls (open front shopfront!)
        for (int dy = 0; dy <= 3; dy++) {
            int y = ay + dy;
            for (int dx = -4; dx <= 4; dx++) {
                boolean corner = Math.abs(dx) == 4;
                // Back wall
                place(w,new BlockPos(ax + dx, y, az - 3 * fz), corner ? beam : plaster, 3);
                // Side walls with warm glass windows
                if (corner) {
                    for (int lz = -2; lz <= 2; lz++) {
                        boolean post = (lz == 2);
                        boolean win = (!post && dy >= 1 && dy <= 2 && lz == 0);
                        place(w,new BlockPos(ax + dx, y, az + lz * fz),
                                post ? beam : (win ? Blocks.GLASS_PANE.defaultBlockState() : plaster), 3);
                    }
                }
            }
            // Top beam lintel across front
            if (dy == 3) {
                for (int dx = -4; dx <= 4; dx++) {
                    place(w,new BlockPos(ax + dx, y, az + 2 * fz), beam, 3);
                }
            }
        }

        // Striped merchant awning overhanging front porch
        for (int dx = -4; dx <= 4; dx++) {
            place(w,new BlockPos(ax + dx, ay + 3, az + 3 * fz), awning, 3);
            place(w,new BlockPos(ax + dx, ay + 4, az + 2 * fz), awning, 3);
        }

        // Pitched terracotta-slate tiled gable roof
        for (int dx = -4; dx <= 4; dx++) {
            for (int lz = -3; lz <= 2; lz++) {
                int distFromRidge = Math.abs(lz + 0); // ridge runs along X at lz=-1..0
                int ry = ay + 6 - Math.min(2, distFromRidge);
                if (lz == -3) ry = ay + 4;
                if (lz == 2) ry = ay + 4;
                place(w,new BlockPos(ax + dx, ry, az + lz * fz), roof, 3);
                // Solid gable filler under side edges
                if (Math.abs(dx) == 4) {
                    for (int fy = ay + 4; fy < ry; fy++) {
                        place(w,new BlockPos(ax + dx, fy, az + lz * fz), plaster, 3);
                    }
                }
            }
            // Crisp stair ridge cap
            Direction upDir = front;
            place(w,new BlockPos(ax + dx, ay + 6, az - fz),
                    TradeTownContent.ROOF_STAIRS.get().defaultBlockState()
                            .setValue(StairBlock.FACING, upDir).setValue(StairBlock.HALF, Half.BOTTOM), 3);
        }

        // Hanging double-sided shop sign mounted under front awning center
        place(w,new BlockPos(ax, ay + 2, az + 3 * fz), sign, 3);
        // Porch streetlamps flanking entrance
        place(w,new BlockPos(ax - 3, ay, az + 3 * fz), lamp, 3);
        place(w,new BlockPos(ax + 3, ay, az + 3 * fz), lamp, 3);

        // Carved wooden shop counter (keeps merchant at (ax, ay, az) unobstructed!)
        for (int dx = -2; dx <= 2; dx++) {
            if (Math.abs(dx) == 2 && role.equals("materials")) continue;
            place(w,new BlockPos(ax + dx, ay, az + 2 * fz), counter, 3);
        }
        // Leave side entry gap at x = ax + 3 so players can walk right up if desired

        // Role-specific interior furnishings (zero monochrome empty rooms!)
        switch (role) {
            case "consumables" -> {
                place(w,new BlockPos(ax - 2, ay + 1, az + 2 * fz), Blocks.BREWING_STAND.defaultBlockState(), 3);
                place(w,new BlockPos(ax - 3, ay, az - 2 * fz), Blocks.BARREL.defaultBlockState(), 3);
                place(w,new BlockPos(ax - 2, ay, az - 2 * fz), Blocks.CAULDRON.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 2, ay, az - 2 * fz), Blocks.BARREL.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 3, ay, az - 2 * fz), Blocks.FLOWER_POT.defaultBlockState(), 3);
                place(w,new BlockPos(ax, ay + 1, az - 2 * fz), Blocks.POTTED_POPPY.defaultBlockState(), 3);
                place(w,new BlockPos(ax - 1, ay, az - 2 * fz), Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 1, ay, az - 2 * fz), Blocks.BARREL.defaultBlockState(), 3);
            }
            case "materials" -> {
                place(w,new BlockPos(ax - 3, ay, az - 2 * fz), Blocks.ANVIL.defaultBlockState(), 3);
                place(w,new BlockPos(ax - 2, ay, az - 2 * fz), Blocks.SMITHING_TABLE.defaultBlockState(), 3);
                place(w,new BlockPos(ax - 1, ay, az - 2 * fz), Blocks.BLAST_FURNACE.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 1, ay, az - 2 * fz), Blocks.AMETHYST_BLOCK.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 2, ay, az - 2 * fz), Blocks.RAW_IRON_BLOCK.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 3, ay, az - 2 * fz), Blocks.BARREL.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 1, ay + 1, az - 2 * fz), Blocks.AMETHYST_CLUSTER.defaultBlockState(), 3);
            }
            case "books" -> {
                for (int dx = -3; dx <= 3; dx++) {
                    if (dx == 0) continue;
                    place(w,new BlockPos(ax + dx, ay, az - 2 * fz), Blocks.BOOKSHELF.defaultBlockState(), 3);
                    place(w,new BlockPos(ax + dx, ay + 1, az - 2 * fz), Blocks.BOOKSHELF.defaultBlockState(), 3);
                }
                place(w,new BlockPos(ax, ay, az - 2 * fz),
                        Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, front), 3);
                place(w,new BlockPos(ax + 2, ay + 1, az + 2 * fz), Blocks.LANTERN.defaultBlockState(), 3);
                place(w,new BlockPos(ax, ay, az + fz), Blocks.PURPLE_CARPET.defaultBlockState(), 3);
            }
            default -> {
                place(w,new BlockPos(ax - 3, ay, az - 2 * fz), Blocks.CHEST.defaultBlockState(), 3);
                place(w,new BlockPos(ax - 2, ay, az - 2 * fz), Blocks.BARREL.defaultBlockState(), 3);
                place(w,new BlockPos(ax - 1, ay, az - 2 * fz), Blocks.CARTOGRAPHY_TABLE.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 1, ay, az - 2 * fz), Blocks.FLETCHING_TABLE.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 2, ay, az - 2 * fz), Blocks.CHEST.defaultBlockState(), 3);
                place(w,new BlockPos(ax + 3, ay, az - 2 * fz), Blocks.BARREL.defaultBlockState(), 3);
                place(w,new BlockPos(ax - 2, ay + 1, az + 2 * fz), lamp, 3);
            }
        }

        // Guaranteed clear 2x3 breathing/standing clearance at exact merchant anchor
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (w.getBlockState(new BlockPos(ax + dx, ay + dy, az)).blocksMotion()) {
                    place(w,new BlockPos(ax + dx, ay + dy, az), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        // Subtle warm interior ceiling lamp
        place(w,new BlockPos(ax, ay + 3, az - fz), lamp, 3);
    }

    /** Fallback compact open-air market pavilions for old saves whose anchors are at (+-4, +-4). */
    private static void buildCompactBazaar(ServerLevel w, BlockPos c, Map<String, BlockPos> positions) {
        int cy = c.getY();
        var cobble = TradeTownContent.COBBLE.get().defaultBlockState();
        var mosaic = TradeTownContent.COBBLE_MOSAIC.get().defaultBlockState();
        var plinth = TradeTownContent.STONE_PLINTH.get().defaultBlockState();
        var beam = TradeTownContent.TIMBER_BEAM.get().defaultBlockState();
        var lamp = TradeTownContent.STREETLAMP.get().defaultBlockState();

        for (int dz = -7; dz <= 7; dz++) {
            for (int dx = -7; dx <= 7; dx++) {
                int x = c.getX() + dx, z = c.getZ() + dz;
                clearColumn(w, x, cy, z, 6);
                setAndFillDown(w, x, cy - 1, z, (dx == 0 || dz == 0) ? mosaic : cobble, plinth);
            }
        }
        place(w,c, plinth, 3);
        place(w,c.above(), beam, 3);
        place(w,c.above(2), lamp, 3);

        for (var entry : positions.entrySet()) {
            String role = entry.getKey();
            BlockPos mPos = entry.getValue();
            Direction front = mPos.getZ() < c.getZ() ? Direction.SOUTH : Direction.NORTH;
            BlockState awning = switch (role) {
                case "consumables" -> TradeTownContent.AWNING_EMERALD.get().defaultBlockState();
                case "materials" -> TradeTownContent.AWNING_COBALT.get().defaultBlockState();
                case "books" -> TradeTownContent.AWNING_PLUM.get().defaultBlockState();
                default -> TradeTownContent.AWNING_OCHRE.get().defaultBlockState();
            };
            BlockState sign = switch (role) {
                case "consumables" -> TradeTownContent.SIGN_CONSUMABLES.get().defaultBlockState();
                case "materials" -> TradeTownContent.SIGN_MATERIALS.get().defaultBlockState();
                case "books" -> TradeTownContent.SIGN_BOOKS.get().defaultBlockState();
                default -> TradeTownContent.SIGN_UTILITIES.get().defaultBlockState();
            };
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    place(w,mPos.offset(dx, 3, dz), awning, 3);
                }
            }
            place(w,mPos.relative(front, 1),
                    TradeTownContent.COUNTER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, front), 3);
            place(w,mPos.relative(front, 1).above(2),
                    sign.setValue(HorizontalDirectionalBlock.FACING, front), 3);
            for (int dy = 0; dy <= 2; dy++) {
                place(w,mPos.offset(-1, dy, front == Direction.SOUTH ? -1 : 1), beam, 3);
                place(w,mPos.offset(1, dy, front == Direction.SOUTH ? -1 : 1), beam, 3);
            }
            place(w,mPos, Blocks.AIR.defaultBlockState(), 3);
            place(w,mPos.above(), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private static void connectPath(ServerLevel w, BlockPos from, BlockPos to, int targetY) {
        var cobble = TradeTownContent.COBBLE.get().defaultBlockState();
        var plinth = TradeTownContent.STONE_PLINTH.get().defaultBlockState();
        int x = from.getX(), z = from.getZ();
        int tx = to.getX();
        int stepX = Integer.compare(tx, x);
        while (x != tx && Math.abs(x - tx) > 2) {
            setAndFillDown(w, x, targetY - 1, z, cobble, plinth);
            setAndFillDown(w, x, targetY - 1, z + 1, cobble, plinth);
            x += stepX;
        }
    }

    // Legacy town markers can predate construction. Never replace stored inventories.
    private static void place(ServerLevel w, BlockPos p, BlockState state, int flags) {
        if (!w.getBlockState(p).hasBlockEntity()) w.setBlock(p,state,flags);
    }

    private static void clearColumn(ServerLevel w, int x, int baseY, int z, int height) {
        for (int dy = 0; dy < height; dy++) {
            BlockPos p = new BlockPos(x, baseY + dy, z);
            if (!w.getBlockState(p).isAir()) {
                place(w,p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    private static void setAndFillDown(ServerLevel w, int x, int y, int z, BlockState top, BlockState fill) {
        place(w,new BlockPos(x, y, z), top, 3);
        for (int dy = 1; dy <= 24; dy++) {
            BlockPos p = new BlockPos(x, y - dy, z);
            if (w.getBlockState(p).isSolidRender(w, p)) break;
            place(w,p, fill, 3);
        }
    }
}
