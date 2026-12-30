package dev.solarion;

import net.minecraft.core.Direction;

/**
 * Pure, deterministic, allocation-light architectural evaluator for the World Library (世界の図書館).
 * Coordinate origin (0, 0, 0) is the center of the 1F Grand Rotunda floor.
 *
 * Footprint: 95x95 (dx, dz in [-47, +47]), Vertical range: dy in [-12, +60] (total height 73 blocks).
 * Levels:
 *   B1 Forbidden Vault:          floor dy = -12, ceiling dy = -1
 *   1F Grand Atrium & Wings:     floor dy =   0, ceiling dy = 11 (open central rotunda to dome)
 *   2F Mezzanine & Sky-Bridges:  floor dy =  12, ceiling dy = 23
 *   3F High Restricted Archive:  floor dy =  24, ceiling dy = 35
 *   4F Celestial Star Dome:      floor dy =  36, dome apex dy = 56, lantern cupola dy = 60
 */
final class WorldLibraryLayout {
    enum Kind {
        AIR,
        IVORY_STONE,
        IVORY_BRICK,
        IVORY_STAIRS,
        IVORY_SLAB,
        SLATE_TILE,
        GILDED_PILLAR,
        CARVED_CORNICE,
        CARPET_INDIGO,
        STAINED_GLASS,
        DOME_GLASS,
        BRASS_RAILING,
        WALNUT_PLANKS,
        BOOKSHELF,
        ARCANE_BOOKSHELF,
        STAR_LANTERN,
        CANDELABRA,
        RUNE_FLOOR_LAMP,
        SIGIL_FLOOR,
        GRIMOIRE_LECTERN,
        BOOK_STACK,
        CELESTIAL_ORRERY
    }

    record Placement(Kind kind, Direction facing, Direction.Axis axis, boolean flag) {
        static final Placement AIR = new Placement(Kind.AIR, Direction.NORTH, Direction.Axis.Y, false);

        static Placement of(Kind k) {
            return new Placement(k, Direction.NORTH, Direction.Axis.Y, false);
        }

        static Placement stair(Direction facing) {
            return new Placement(Kind.IVORY_STAIRS, facing, Direction.Axis.Y, false);
        }

        static Placement slab(boolean top) {
            return new Placement(Kind.IVORY_SLAB, Direction.NORTH, Direction.Axis.Y, top);
        }

        static Placement pillar(Direction.Axis axis) {
            return new Placement(Kind.GILDED_PILLAR, Direction.NORTH, axis, false);
        }

        static Placement lantern(boolean hanging) {
            return new Placement(Kind.STAR_LANTERN, Direction.NORTH, Direction.Axis.Y, hanging);
        }

        static Placement facing(Kind k, Direction facing) {
            return new Placement(k, facing, Direction.Axis.Y, false);
        }
    }

    static final int HALF = 47;
    static final int APPROACH_END = WorldLibraryRules.DATA.clearRadius()+48;
    static int approachY(int dz,int start,int target) {
        // Cross the level forecourt, then climb at most one step per block.
        int run=Math.max(0,Math.min(dz,APPROACH_END-2)-WorldLibraryRules.DATA.clearRadius());
        return start+Math.max(-run,Math.min(run,target-start));
    }
    static final int MIN_Y = -12;
    static final int MAX_Y = 60;

    static final int Y_B1 = -12;
    static final int Y_1F = 0;
    static final int Y_2F = 12;
    static final int Y_3F = 24;
    static final int Y_4F = 36;

    static final int TOWER_OFF = 26;
    static final int TOWER_R = 6;
    static final int TOWER_TOP = 46;
    static final int TOWER_SPIRE_TOP = 57;

    private static final Placement[] PLAIN = new Placement[Kind.values().length];
    static {
        for (Kind k : Kind.values()) PLAIN[k.ordinal()] = Placement.of(k);
    }

    private static Placement p(Kind k) {
        return PLAIN[k.ordinal()];
    }

    // -----------------------------------------------------------------------
    // Geometric Envelope Helpers
    // -----------------------------------------------------------------------
    static boolean inCross(int dx, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        return (ax <= 40 && az <= 17) || (az <= 40 && ax <= 17);
    }

    static boolean inOctagon(int dx, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        return ax <= 28 && az <= 28 && (ax + az <= 47);
    }

    static boolean inMainHall(int dx, int dz) {
        return inCross(dx, dz) || inOctagon(dx, dz);
    }

    static boolean inVault(int dx, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        return (ax <= 32 && az <= 15) || (az <= 35 && ax <= 15) || (ax <= 26 && az <= 26 && ax + az <= 46);
    }

    static int nearestTowerDistSq(int dx, int dz) {
        int tx = Math.abs(dx) - TOWER_OFF;
        int tz = Math.abs(dz) - TOWER_OFF;
        return tx * tx + tz * tz;
    }

    static boolean inTower(int dx, int dz) {
        int tx = Math.abs(Math.abs(dx) - TOWER_OFF);
        int tz = Math.abs(Math.abs(dz) - TOWER_OFF);
        return tx <= TOWER_R && tz <= TOWER_R && (tx + tz <= TOWER_R + 3);
    }

    static boolean inTowerInterior(int dx, int dz) {
        int tx = Math.abs(Math.abs(dx) - TOWER_OFF);
        int tz = Math.abs(Math.abs(dz) - TOWER_OFF);
        return tx <= TOWER_R - 1 && tz <= TOWER_R - 1 && (tx + tz <= TOWER_R + 1);
    }

    static boolean isCornerTowerWall(int dx, int dz) {
        return inTower(dx, dz) && !inTowerInterior(dx, dz);
    }

    static boolean inPortico(int dx, int dz) {
        return Math.abs(dx) <= 10 && dz >= 40 && dz <= 47;
    }

    static boolean inBuildingFootprint(int dx, int dz) {
        return inMainHall(dx, dz) || inTower(dx, dz) || inPortico(dx, dz)
                || facadeColumn(Math.max(Math.abs(dx),Math.abs(dz)),Math.min(Math.abs(dx),Math.abs(dz)));
    }

    private static double dist(int dx, int dz) {
        return Math.hypot(dx, dz);
    }

    // Structural layers take precedence over rooms. Only the vault is hollow below ground.
    static Placement sample(int dx, int dy, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        if (ax > HALF || az > HALF || dy < MIN_Y - 1 || dy > MAX_Y) return Placement.AIR;

        // 0. Check foundation slab under B1 vault
        if (dy < 0 && !inVault(dx, dz) && !inPortico(dx, dz) && inBuildingFootprint(dx, dz))
            return p(Kind.IVORY_STONE);
        if (dy == MIN_Y - 1) {
            if (inBuildingFootprint(dx,dz) || inVault(dx, dz)) return p(Kind.SLATE_TILE);
            return Placement.AIR;
        }

        // 1. South Grand Portico (dz = 40..47, |dx| <= 10)
        if (dz == 40 && dy >= 0 && dy <= Y_4F && ax <= 10)
            return dy == Y_4F ? p(Kind.CARVED_CORNICE) : sampleMainWall(dx, dy, dz);
        int along=Math.max(ax,az), across=Math.min(ax,az);
        if(dy>Y_4F && along>=26 && along<=42 && across<=18 && !(along>40 && across>=16))
            return wingRoof(along,across,dy-Y_4F);
        if (inPortico(dx, dz) && dy<=17) {
            if(dy>13 && dz<=42 && ax%6==0)return Placement.pillar(Direction.Axis.Y);
            Placement port = samplePortico(dx, dy, dz);
            if (port != null) return port;
        }

        // 2. Corner spire towers — overwrite overlapping outer hall corners cleanly
        if (inTower(dx, dz) && dy >= 0) {
            Placement tw = sampleTower(dx, dy, dz);
            if (tw != null) return tw;
        }

        // 3. Crowning Central Celestial Dome (dy >= 37, r <= 19)
        if (dy>=0 && !inMainHall(dx,dz) && facadeColumn(along,across))
            return facade(along,across,dy);
        if (dy >= Y_4F + 1) {
            Placement dm = sampleDome(dx, dy, dz);
            if (dm != null) return dm;
        }

        // 4. B1 Forbidden Subterranean Vault (dy in [-12, -1])
        if (dy < Y_1F) {
            return sampleVault(dx, dy, dz);
        }

        // 5. Exterior terrace base skirt for main hall if dy == 0..0 (floors handled inside)
        if (!inMainHall(dx, dz)) {
            // Subtle flying buttresses on cardinal wings
            return Placement.AIR;
        }

        // 6. Main Hall (1F dy=0..11, 2F dy=12..23, 3F dy=24..35, 4F dy=36)
        if (dy == Y_4F) {
            return sample4FFloor(dx, dz);
        }

        // Check exterior walls of main hall (dy = 0..35)
        if (isMainHallWall(dx, dz)) {
            return sampleMainWall(dx, dy, dz);
        }

        // Floor slabs at 1F (0), 2F (12), 3F (24)
        if (dy == Y_1F) return sample1FFloor(dx, dz);
        if (dy == Y_2F) {
            Placement f2 = sample2FFloor(dx, dz);
            if (f2 != null) return f2;
        }
        if (dy == Y_3F) {
            Placement f3 = sample3FFloor(dx, dz);
            if (f3 != null) return f3;
        }

        // Interior features per floor band
        if (dy > Y_1F && dy < Y_2F) return sample1FInterior(dx, dy, dz);
        if (dy > Y_2F && dy < Y_3F) return sample2FInterior(dx, dy, dz);
        if (dy > Y_3F && dy < Y_4F) return sample3FInterior(dx, dy, dz);

        return Placement.AIR;
    }

    // -----------------------------------------------------------------------
    // South Grand Portico
    // -----------------------------------------------------------------------
    private static Placement samplePortico(int dx, int dy, int dz) {
        int ax = Math.abs(dx);
        // Solid stone plinth underneath entrance landing
        if (dy < 0) {
            if (dz == 47 && ax <= 5) return dy == -2 ? Placement.stair(Direction.NORTH) : (dy < -2 ? p(Kind.IVORY_STONE) : Placement.AIR);
            if (dz == 46 && ax <= 5) return dy == -1 ? Placement.stair(Direction.NORTH) : (dy < -1 ? p(Kind.IVORY_STONE) : Placement.AIR);
            return p(Kind.IVORY_STONE);
        }
        if (dy == 0) {
            if (dz == 47 && ax <= 5) return Placement.AIR;
            if (dz == 46 && ax <= 5) return Placement.AIR;
            if (dz == 45 && ax <= 5) return Placement.stair(Direction.NORTH);
            if (ax <= 3) return p(Kind.SLATE_TILE);
            if (ax <= 5 && dz <= 44) return p(Kind.SLATE_TILE);
            if (ax == 4 || ax == 5) return p(Kind.RUNE_FLOOR_LAMP);
            return p(Kind.IVORY_STONE);
        }
        // Grand gilded colonnade supporting pediment
        if (dy >= 1 && dy <= 11) {
            if(dz==45 && ax<=6 && dy>=12-Math.max(0,ax-2))return p(Kind.CARVED_CORNICE);
            if (dz == 45 && (ax == 7 || ax == 10)) return Placement.pillar(Direction.Axis.Y);
            if (dz == 42 && (ax == 7 || ax == 10)) return Placement.pillar(Direction.Axis.Y);
            if (dy == 11 && dz >= 40 && dz <= 45 && ax == 7) return Placement.lantern(true);
            if (dy == 1 && (ax == 6 || ax == 9) && dz == 44) return p(Kind.CANDELABRA);
            // Wide open entry portal airspace
            if (dz >= 40 && dz <= 47 && ax <= 6) return Placement.AIR;
        }
        // Carved cornice pediment & stepped roof (dy = 12..17)
        if (dy == 12 && dz >= 40 && dz <= 46 && ax <= 10) return p(Kind.CARVED_CORNICE);
        if (dy == 13 && dz >= 40 && dz <= 46 && ax <= 10) return p(Kind.SLATE_TILE);
        if (dy >= 14 && dy <= 17 && dz >= 40 && dz <= 45) {
            int maxW = 10 - (dy - 13) * 2;
            if (ax <= maxW) {
                if(ax==maxW)return p(Kind.CARVED_CORNICE);
                if(dz==45)return p(ax+Math.abs(dy-15)<=1?Kind.RUNE_FLOOR_LAMP:Kind.IVORY_BRICK);
                return p(Kind.SLATE_TILE);
            }
        }
        return Placement.AIR;
    }

    // -----------------------------------------------------------------------
    // Flying Buttresses on Cardinal Wings
    // -----------------------------------------------------------------------
    // Fold the same facade around all four wings. The structural wall stays watertight.
    private static boolean facadeColumn(int along,int across){
        return along>=41 && along<=42 && across<=18
                || along>=29 && along<=40 && across>=18 && across<=19
                || along>=43 && along<=45 && (across==12 || across>=16 && across<=18);
    }

    private static Placement facade(int along,int across,int y){
        int depth=along>40?along-40:across-17;
        int bay=along>40?across:along;
        int phase=bay%6, floor=y%12;
        boolean corner=along>=41 && across>=16;
        if(corner){
            // Faceted turrets flank the gable and step down to the forecourt.
            int distance=Math.abs(along-42)+Math.abs(across-17);
            int height=distance<=1?41:distance<=2?35:distance==3?23:11;
            if(y<=height){
                if(floor==0 || floor==11 || y==height)return p(Kind.CARVED_CORNICE);
                if(distance==1 && floor>=3 && floor<=8)return p(Kind.STAINED_GLASS);
                return p(distance>=3?Kind.IVORY_BRICK:Kind.GILDED_PILLAR);
            }
            if(distance<=1 && y<=46-distance*3)return p(Kind.SLATE_TILE);
            if(distance==0 && y==47)return Placement.lantern(false);
            return Placement.AIR;
        }
        if(y>36)return Placement.AIR;
        if(y==0)return p(Kind.IVORY_BRICK);
        if(depth>2){
            int height=12*(5-depth)+3;
            if(y<height)return p(floor==0?Kind.CARVED_CORNICE:Kind.IVORY_BRICK);
            return y==height?Placement.slab(false):Placement.AIR;
        }
        if(floor==0 || y==35)return p(Kind.CARVED_CORNICE);
        if(phase==0)return p(floor==2 || floor==10?Kind.CARVED_CORNICE:Kind.GILDED_PILLAR);
        if(depth==2)return floor==1?Placement.slab(false):Placement.AIR;
        // Recessed lancets with stepped arches, illuminated keystones and deep sills.
        if(floor==2 || (phase==1 || phase==5) && floor<=9)return p(Kind.IVORY_BRICK);
        int arch=11-Math.abs(phase-3);
        if(floor==arch)return p(phase==3?Kind.RUNE_FLOOR_LAMP:Kind.CARVED_CORNICE);
        return Placement.AIR;
    }

    private static Placement wingRoof(int along,int across,int h){
        int pitch=1+(18-across)*2/3;
        if(h>pitch)return Placement.AIR;
        if(h==pitch){
            if(across==0 || along==42 || along==27)return p(Kind.CARVED_CORNICE);
            return p(along%6==0?Kind.GILDED_PILLAR:Kind.SLATE_TILE);
        }
        if(along==40 || along==26){
            int r=across*across+(h-5)*(h-5);
            if(r<=16)return p(across==0 || h==5 || r>=13?Kind.GILDED_PILLAR:Kind.STAINED_GLASS);
            return p(Kind.IVORY_BRICK);
        }
        if(along==41 && (h==1 || h==pitch-1))return p(Kind.CARVED_CORNICE);
        if(across==17 && along>=26 && along<=40)return p(Kind.IVORY_STONE);
        return Placement.AIR;
    }

    private static Placement sampleTower(int dx, int dy, int dz) {
        int lx = dx - (dx >= 0 ? TOWER_OFF : -TOWER_OFF);
        int lz = dz - (dz >= 0 ? TOWER_OFF : -TOWER_OFF);
        int ax = Math.abs(lx), az = Math.abs(lz);

        // Keep roof solid beneath floor levels outside
        if (dy > TOWER_SPIRE_TOP) return Placement.AIR;

        // Pitched octagonal spire roof (dy = 47..57)
        if (dy > TOWER_TOP) {
            int step = dy - TOWER_TOP;
            int r = Math.max(0, TOWER_R - (step / 2));
            if (step == 9 && ax + az <= 2) return p(Kind.CARVED_CORNICE);
            if (step >= 10) {
                return (ax == 0 && az == 0) ? p(Kind.STAR_LANTERN) : Placement.AIR;
            }
            if (ax <= r && az <= r && ax + az <= r + Math.max(1, r / 2)) {
                boolean rim = (ax == r || az == r || ax + az == r + Math.max(1, r / 2));
                return rim ? (step % 3 == 0 ? p(Kind.CARVED_CORNICE) : p(Kind.SLATE_TILE)) : Placement.AIR;
            }
            return Placement.AIR;
        }

        // Open arched connector doorway into main hall at 1F (dy=1..5), 2F (13..17), 3F (25..29), 4F (37..40)
        // Towards origin (lx towards 0, lz towards 0)
        int signX = dx >= 0 ? -1 : 1;
        int signZ = dz >= 0 ? -1 : 1;
        boolean hallSide = (lx == signX * TOWER_R && az <= 2) || (lz == signZ * TOWER_R && ax <= 2);
        if (isCornerTowerWall(dx, dz)) {
            // Allow doorways facing inward toward main hall on each above-ground floor
            boolean doorY = (dy >= 1 && dy <= 5) || (dy >= 13 && dy <= 17) || (dy >= 25 && dy <= 29)
                    || (dy >= 37 && dy <= 40);
            if (hallSide && doorY && ((lx == signX * TOWER_R && az <= 1) || (lz == signZ * TOWER_R && ax <= 1))) {
                return Placement.AIR;
            }
            // Also keep doorway floor solid beneath opening
            boolean floorDoorY = dy == 0 || dy == 12 || dy == 24 || dy == 36;
            if (hallSide && floorDoorY && ((lx == signX * TOWER_R && az <= 1) || (lz == signZ * TOWER_R && ax <= 1))) {
                return p(Kind.SLATE_TILE);
            }
            // Tall vertical stained-glass lancets on outer tower faces
            boolean outerFace = (lx == -signX * TOWER_R && az == 0) || (lz == -signZ * TOWER_R && ax == 0);
            if (outerFace && ((dy >= 3 && dy <= 10) || (dy >= 15 && dy <= 22) || (dy >= 27 && dy <= 34) || (dy >= 39 && dy <= 43))) {
                return p(Kind.STAINED_GLASS);
            }
            if (dy == 12 || dy == 24 || dy == 36 || dy == TOWER_TOP) return p(Kind.CARVED_CORNICE);
            if (dy >= 0 && dy <= 3) return p(Kind.IVORY_BRICK);
            if (ax == TOWER_R && az == 3 || az == TOWER_R && ax == 3) return Placement.pillar(Direction.Axis.Y);
            return (dy % 12 == 0) ? p(Kind.SLATE_TILE) : p(Kind.IVORY_STONE);
        }

        // Each tower landing has a reading room surrounding its central column.
        if (dy % 12 == 0 || dy == TOWER_TOP) return p(Kind.SLATE_TILE);
        int height = dy % 12;
        if (ax == 0 && az == 0) return Placement.pillar(Direction.Axis.Y);
        if (ax == 3 && az == 3 && height <= 5) return p(Kind.ARCANE_BOOKSHELF);
        if (ax == 2 && az == 2 && height == 1) return p(Kind.WALNUT_PLANKS);
        if (ax == 2 && az == 2 && height == 2)
            return lx > 0 ? p(Kind.CANDELABRA) : Placement.facing(Kind.BOOK_STACK,Direction.EAST);
        if ((height == 11 || dy == TOWER_TOP - 1) && ax == 2 && az == 2) return Placement.lantern(true);
        return Placement.AIR;
    }

    // -----------------------------------------------------------------------
    // Crowning Central Celestial Dome (4F Roof, dy = 37..60, r <= 19)
    // -----------------------------------------------------------------------
    private static Placement sampleDome(int dx, int dy, int dz) {
        double r = dist(dx, dz);
        // Solid walkway edge parapet around the octagonal roof terrace at dy=37
        if (dy == Y_4F + 1 && inOctagon(dx, dz) && r > 19.2) {
            boolean edge = !inOctagon(dx + 1, dz) || !inOctagon(dx - 1, dz)
                    || !inOctagon(dx, dz + 1) || !inOctagon(dx, dz - 1);
            if (edge && sample4FFloor(dx,dz).kind()!=Kind.AIR) return p(Kind.BRASS_RAILING);
        }
        // Upper wing flat roofs at dy=36 handled in main floor; here only dome, clerestory drum & 4F Sanctum props
        if (dy >= 37 && dy <= 41) {
            // 4F Celestial Star Dome Boss-Ready Sanctum interior props
            int ax = Math.abs(dx), az = Math.abs(dz);
            if (r < 17.8) {
                // 8 tall radial gilded cover pillars around the boss arena
                if ((ax == 10 && az == 10) || (ax == 14 && az == 0) || (ax == 0 && az == 14)) {
                    return Placement.pillar(Direction.Axis.Y);
                }
                if (dy == 37) {
                    if (ax == 7 && az == 7) {
                        return Placement.facing(Kind.GRIMOIRE_LECTERN,
                                Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST)
                                        : (dz > 0 ? Direction.NORTH : Direction.SOUTH));
                    }
                    if ((ax == 11 && az == 0) || (ax == 0 && az == 11)) return p(Kind.CANDELABRA);
                }
            }
            if (r >= 18.1 && r <= 19.5) {
                // Open arched doorways where the twin 3F->4F stairs enter the Celestial Star Dome!
                if (dz < 0 && az >= 11 && az <= 13 && dy >= 37 && dy <= 40) return Placement.AIR;
                if (dy == 41) return p(Kind.CARVED_CORNICE);
                // Clerestory stained-glass drum windows
                boolean rib = ax <= 1 || az <= 1 || Math.abs(ax - az) <= 1;
                return rib ? Placement.pillar(Direction.Axis.Y) : p(Kind.STAINED_GLASS);
            }
            return Placement.AIR;
        }
        // Suspended star lanterns below dome ring
        if (dy == 45 && ((Math.abs(dx) == 10 && dz == 0) || (dx == 0 && Math.abs(dz) == 10))) {
            return Placement.lantern(true);
        }
        if (dy > 45 && dy <= 51 && ((Math.abs(dx) == 10 && dz == 0) || (dx == 0 && Math.abs(dz) == 10)))
            return Placement.pillar(Direction.Axis.Y);
        // Spherical ribbed dome: dy from 42 to 56 (radius shrinks from 19.0 to 2.5)
        if (dy >= 42 && dy <= 56) {
            double h = (dy - 42.0) / 14.0;
            double shellR = Math.max(2.5, 19.0 * Math.cos(h * Math.PI * 0.48));
            // Overlap the next ring even where the dome steepens near its apex.
            double next = Math.max(2.5, 19.0 * Math.cos((h + 1.0/14) * Math.PI * .48));
            if (r <= shellR + .92 && r >= Math.min(shellR - .92, next)) {
                double ang = Math.atan2(dz, dx);
                // 8 major gilded meridian ribs + horizontal brass ring bands
                double ribWave = Math.abs(Math.sin(ang * 4.0));
                boolean meridian = ribWave < 0.14;
                boolean ring = (dy == 46 || dy == 51 || dy == 55);
                if (meridian || ring) return p(Kind.IVORY_STONE);
                if (dy == 56) return p(Kind.CARVED_CORNICE);
                return p(Kind.DOME_GLASS);
            }
            return Placement.AIR;
        }
        // Crown lantern cupola (dy = 57..60)
        if (dy >= 57 && dy <= 60) {
            if (dy == 60 && Math.abs(dx) <= 1 && Math.abs(dz) <= 1) return p(Kind.STAR_LANTERN);
            if (r >= 1.8 && r <= 3.0 && dy <= 59) {
                boolean pillar = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                return pillar ? Placement.pillar(Direction.Axis.Y) : p(Kind.DOME_GLASS);
            }
            if (dy == 59 && r <= 3.2) return p(Kind.CARVED_CORNICE);
        }
        return Placement.AIR;
    }

    // -----------------------------------------------------------------------
    // Main Hall Exterior Envelope Walls
    // -----------------------------------------------------------------------
    private static boolean isMainHallWall(int dx, int dz) {
        if (!inMainHall(dx, dz)) return false;
        return !inMainHall(dx + 1, dz) || !inMainHall(dx - 1, dz)
                || !inMainHall(dx, dz + 1) || !inMainHall(dx, dz - 1);
    }

    private static Placement sampleMainWall(int dx, int dy, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        // Grand South Entrance Portal opening (dz=40, |dx|<=3, dy=1..9)
        if (dz == 40 && ax <= 3 && dy >= 1 && dy <= 9) {
            int archTop = 9 - (ax >= 3 ? 2 : (ax == 2 ? 1 : 0));
            if (dy <= archTop) return Placement.AIR;
        }
        // Keep floor slabs solid along walls
        if (dy == 0) {
            if (dz == 40 && ax <= 3) return p(Kind.SLATE_TILE);
            return p(Kind.IVORY_BRICK);
        }
        if (dy == 12 || dy == 24) return p(Kind.CARVED_CORNICE);
        if (dy == 35) return p(Kind.CARVED_CORNICE);

        // Tall corner pilasters & rhythm bays
        boolean bayPillar = (ax % 6 == 0 || az % 6 == 0) && (ax == 40 || az == 40 || ax == 28 || az == 28 || ax == 17 || az == 17);
        if (bayPillar) return Placement.pillar(Direction.Axis.Y);

        // Arched stained-glass cathedral windows on every floor band!
        int fy = Math.floorMod(dy, 12);
        if (fy >= 3 && fy <= 9) {
            boolean winX = (az == 40 || az == 17) && (ax % 6 >= 2 && ax % 6 <= 4);
            boolean winZ = (ax == 40 || ax == 17) && (az % 6 >= 2 && az % 6 <= 4);
            boolean winDiag = (ax + az == 47) && (ax % 4 != 0);
            if ((winX || winZ || winDiag) && !(dz == 40 && ax <= 4 && dy <= 10)) {
                return p(Kind.STAINED_GLASS);
            }
        }
        // Interior-facing dado band at bottom of each floor
        if (fy == 1 || fy == 2) return p(Kind.IVORY_BRICK);
        return p(Kind.IVORY_STONE);
    }

    // -----------------------------------------------------------------------
    // B1 Forbidden Subterranean Vault (dy in [-12, -1])
    // -----------------------------------------------------------------------
    private static Placement sampleVault(int dx, int dy, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        if (!inVault(dx, dz)) return Placement.AIR;
        boolean wall = !inVault(dx + 1, dz) || !inVault(dx - 1, dz)
                || !inVault(dx, dz + 1) || !inVault(dx, dz - 1);

        // Twin descending North flank stairs (|dx| = 12..14, dz = -18..-29, dy = -1..-12)
        if (ax >= 12 && ax <= 14 && dz <= -18 && dz >= -29) {
            int stepY = -1 - (-18 - dz); // dz=-18 -> -1, dz=-29 -> -12
            if (dy == stepY) return Placement.stair(Direction.SOUTH);
            if (dy == stepY - 1) return p(Kind.SLATE_TILE);
            if (dy > stepY && dy <= stepY + 5) return Placement.AIR;
        }

        // Ceiling slab of B1 (also serves as underside of 1F)
        if (ax >= 12 && ax <= 14 && dz <= -18 && dz >= -29 && dy < dz + 17) return p(Kind.SLATE_TILE);
        if (dy == -1) {
            if (ax >= 12 && ax <= 14 && dz <= -18 && dz >= -23) return Placement.AIR; // stairwell opening
            return p(Kind.SLATE_TILE);
        }
        if (wall) {
            if (dy == -2 || dy == -7) return p(Kind.CARVED_CORNICE);
            if ((ax % 5 == 0) || (az % 5 == 0)) return Placement.pillar(Direction.Axis.Y);
            return p(Kind.SLATE_TILE);
        }
        // Floor of B1 (dy = -12)
        if (dy == Y_B1) {
            if (ax == 13 && dz <= -30 && dz >= -33) return p(Kind.RUNE_FLOOR_LAMP);
            double r = dist(dx, dz);
            if (r <= 2.3) return p(Kind.SIGIL_FLOOR);
            if (ax == 0 || az == 0) return (ax % 3 == 0 && az % 3 == 0) ? p(Kind.RUNE_FLOOR_LAMP) : p(Kind.SLATE_TILE);
            if (Math.abs(r - 10.0) < 0.7) return p(Kind.RUNE_FLOOR_LAMP);
            return p(Kind.SLATE_TILE);
        }
        // Forbidden Reliquary pillars around central sigil
        if ((ax == 6 && az == 6) || (ax == 10 && az == 0) || (ax == 0 && az == 10)) {
            return Placement.pillar(Direction.Axis.Y);
        }
        // 4 Arcane research lecterns & candelabras in reliquary corners
        // Vault reading alcoves frame the stair exits and the central aisle.
        if (az >= 19 && az <= 32 && ax <= 10) {
            if (ax == 10 && az % 6 >= 2 && dy <= Y_B1 + 5) return p(Kind.ARCANE_BOOKSHELF);
            if (az == 24 || az == 30) {
                if (ax >= 4 && ax <= 7 && dy == Y_B1 + 1) return p(Kind.WALNUT_PLANKS);
                if (ax == 4 && dy == Y_B1 + 2) return p(Kind.CANDELABRA);
                if (ax == 6 && dy == Y_B1 + 2) return Placement.facing(Kind.BOOK_STACK,Direction.SOUTH);
            }
            if (ax == 2 && az % 4 == 0 && dy == -2) return Placement.lantern(true);
        }
        if (dy == Y_B1 + 1 && ax == 4 && az == 4) {
            return Placement.facing(Kind.GRIMOIRE_LECTERN, dz > 0 ? Direction.NORTH : Direction.SOUTH);
        }
        if (dy == Y_B1 + 1 && ax == 8 && az == 8) return p(Kind.CANDELABRA);
        if (dy == Y_B1 + 1 && ax == 2 && az == 8) return p(Kind.CELESTIAL_ORRERY);

        // Vault restricted archive aisles in East/West wings
        if (ax >= 17 && ax <= 28 && az <= 12) {
            if (dy >= Y_B1 + 1 && dy <= Y_B1 + 6) {
                if (az % 4 == 0 && az != 0 && ax % 7 != 0) {
                    return (dy == Y_B1 + 6) ? p(Kind.WALNUT_PLANKS) : p(Kind.ARCANE_BOOKSHELF);
                }
            }
            if (dy == -2 && ax % 6 == 0 && az % 4 == 2) return Placement.lantern(true);
        }
        // Hanging star lanterns in central reliquary
        if (dy == -2 && ((ax == 6 && az == 0) || (ax == 0 && az == 6) || (ax == 0 && az == 0))) {
            return Placement.lantern(true);
        }
        return Placement.AIR;
    }

    // -----------------------------------------------------------------------
    // Floor Slabs (1F, 2F, 3F, 4F)
    // -----------------------------------------------------------------------
    private static Placement sample1FFloor(int dx, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        // Carve stairwell opening down to B1 (|dx|=12..14, dz=-18..-23)
        if (ax == 13 && dz == -16) return p(Kind.RUNE_FLOOR_LAMP);
        if (ax >= 12 && ax <= 14 && dz == -17) return Placement.stair(Direction.SOUTH);
        if (ax >= 12 && ax <= 14 && dz <= -18 && dz >= -23) return Placement.AIR;

        double r = dist(dx, dz);
        if (r <= 2.4) return p(Kind.SIGIL_FLOOR);
        if (Math.abs(r - 9.0) < 0.65 || Math.abs(r - 15.5) < 0.65) return p(Kind.RUNE_FLOOR_LAMP);
        if (ax == 0 || az == 0) {
            if (r > 3.0 && r < 14.5 && ((ax + az) % 3 == 0)) return p(Kind.RUNE_FLOOR_LAMP);
            return p(Kind.SLATE_TILE);
        }
        if (ax == az && r > 3.5 && r < 14.5) return p(Kind.RUNE_FLOOR_LAMP);
        if (ax <= 3 && dz >= 16 && dz <= 39) return p(Kind.SLATE_TILE); // carpet placed at dy=1
        if (ax >= 18 && ax <= 36 && az <= 14) {
            return ((ax + az) % 6 == 0) ? p(Kind.WALNUT_PLANKS) : p(Kind.SLATE_TILE);
        }
        return p(Kind.SLATE_TILE);
    }

    private static Placement sample2FFloor(int dx, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        double r = dist(dx, dz);
        // Central suspended viewing ring (r = 5.5..8.5) + orrery dais (r <= 3.0) + 4 cardinal sky-bridges
        boolean onDais = r <= 3.2;
        boolean onRing = r >= 5.2 && r <= 8.5;
        boolean onBridge = (ax <= 2 && r <= 16.5) || (az <= 2 && r <= 16.5);
        // Leave central rotunda void open outside bridges/ring/dais!
        if (r < 16.0 && !onDais && !onRing && !onBridge) return Placement.AIR;
        // Open stairwell slot for 1F->2F North Imperial Staircase!
        if (dz <= -18 && dz >= -28 && ax <= 9) {
            if (dz == -18 && ax >= 5 && ax <= 8) return Placement.stair(Direction.SOUTH);
            if (dz <= -18 && dz >= -23 && ax <= 3) return Placement.AIR;
            if (dz <= -24 && dz >= -28 && ax <= 9) return Placement.AIR;
            if (dz >= -23 && dz <= -19 && ax >= 5 && ax <= 8) return Placement.AIR;
        }
        if (r <= 1.8) return p(Kind.SIGIL_FLOOR);
        if (onBridge && (ax == 0 || az == 0)) return p(Kind.RUNE_FLOOR_LAMP);
        if (onRing && (ax == 0 || az == 0 || ax == az)) return p(Kind.RUNE_FLOOR_LAMP);
        return p(Kind.SLATE_TILE);
    }

    private static Placement sample3FFloor(int dx, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        double r = dist(dx, dz);
        // Leave soaring central atrium open inside catwalk ring (r < 13.5)
        if (r < 13.5) return Placement.AIR;
        // Open 2F->3F twin stairwell slots (|dx|=20..22, dz=1..12) with top step at dz=1
        if (ax >= 20 && ax <= 22 && dz >= 1 && dz <= 12) {
            return dz == 1 ? Placement.stair(Direction.NORTH) : Placement.AIR;
        }
        // Keep floor on the entire main hall so outer wings are properly enclosed on 3F
        if (!inMainHall(dx, dz)) return Placement.AIR;
        if (r >= 13.5 && r <= 15.2) return (ax % 4 == 0 || az % 4 == 0) ? p(Kind.RUNE_FLOOR_LAMP) : p(Kind.SLATE_TILE);
        if ((ax == 0 || az == 0) && ((ax + az) % 4 == 0)) return p(Kind.RUNE_FLOOR_LAMP);
        return p(Kind.SLATE_TILE);
    }

    private static Placement sample4FFloor(int dx, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        double r = dist(dx, dz);
        // Open 3F->4F twin stairwell slots at |dx|=14..24, dz=-13..-11 with top step at |dx|=13
        if (az >= 11 && az <= 13 && dz < 0 && ax >= 13 && ax <= 24) {
            return ax == 13 ? Placement.stair(dx < 0 ? Direction.EAST : Direction.WEST) : Placement.AIR;
        }
        // Solid roof over outer wings + monumental circular arena inside r<=19
        if (r <= 1.8) return p(Kind.SIGIL_FLOOR);
        if (r <= 18.8) {
            if (Math.abs(r - 8.5) < 0.65 || Math.abs(r - 15.0) < 0.65) return p(Kind.RUNE_FLOOR_LAMP);
            if (ax == 0 || az == 0) return p(Kind.SLATE_TILE);
            return p(Kind.SLATE_TILE);
        }
        // Flat outer wing roofs (accessible viewing parapet)
        if (!inMainHall(dx, dz)) return Placement.AIR;
        return isMainHallWall(dx, dz) ? p(Kind.CARVED_CORNICE) : p(Kind.SLATE_TILE);
    }

    // -----------------------------------------------------------------------
    // 1F Grand Atrium, South Entry Nave, E/W Stack Labyrinth & North Imperial Stairs
    // -----------------------------------------------------------------------
    private static Placement sample1FInterior(int dx, int dy, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        double r = dist(dx, dz);

        // 12-pillar gilded rotunda arcade (r ≈ 16)
        if (Math.abs(r - 16.0) < 0.65) {
            double ang = Math.atan2(dz, dx);
            double sector = Math.abs(((ang / (Math.PI / 6.0)) % 1.0 + 1.0) % 1.0);
            if ((sector < 0.08 || sector > 0.92) && !(ax <= 2 && Math.abs(dz) >= 14)) {
                return Placement.pillar(Direction.Axis.Y);
            }
        }

        // Guard railing around B1 descending stairwells
        if (dy == 1 && ((ax == 11 || ax == 15) && dz <= -17 && dz >= -24)) {
            return p(Kind.BRASS_RAILING);
        }

        // North Ceremonial Imperial Double-Return Staircase (1F dy=0 -> mid dy=6 -> 2F dy=12)
        if (dz <= -18 && dz >= -28 && ax <= 9) {
            // Lower central flight: dz=-18 (dy=1) -> dz=-23 (dy=6), |dx|<=3
            if (ax <= 3 && dz >= -23) {
                int stepY = -17 - dz; // 1..6
                if (dy == stepY) return Placement.stair(Direction.NORTH);
                if (dy < stepY) return p(Kind.IVORY_STONE);
            }
            // Grand Mid-landing (dz=-24..-28, |dx|<=9, dy=6)
            if (dz <= -24 && dz >= -28) {
                if (dy == 6) return (ax <= 3 && dz == -26) ? p(Kind.SIGIL_FLOOR) : p(Kind.SLATE_TILE);
                if (dy == 7 && ax == 0 && dz == -26) return Placement.facing(Kind.GRIMOIRE_LECTERN, Direction.SOUTH);
                if (dy == 7 && ax == 9 && (dz == -24 || dz == -28)) return p(Kind.CANDELABRA);
                if (dy < 6) return p(Kind.IVORY_BRICK);
            }
            // Upper twin flanking return flights (|dx|=5..8, dz=-23 (dy=7) -> dz=-18 (dy=12))
            if (ax >= 5 && ax <= 8 && dz >= -23) {
                int stepY = 7 + (dz + 23); // dz=-23 -> 7, dz=-18 -> 12
                if (dy == stepY) return Placement.stair(Direction.SOUTH);
                if (dy < stepY) return p(Kind.IVORY_STONE);
            }
        }

        // South Entry Nave (dz = 17..39)
        if (dz >= 17 && dz <= 39 && ax <= 15) {
            if (dy == 1 && ax <= 2) return p(Kind.CARPET_INDIGO);
            // Flanking study desks with book stacks & candelabras
            if (dy == 1 && ax >= 7 && ax <= 10 && (dz == 24 || dz == 32)) return p(Kind.WALNUT_PLANKS);
            if (dy == 2 && (ax == 8 || ax == 9) && (dz == 24 || dz == 32)) {
                return Placement.facing(Kind.BOOK_STACK, dz < 28 ? Direction.SOUTH : Direction.NORTH);
            }
            if (dy == 2 && ax == 7 && (dz == 24 || dz == 32)) return p(Kind.CANDELABRA);
            // Twin ceremonial grimoire lecterns flanking entry
            if (dy == 1 && ax == 5 && (dz == 20 || dz == 34)) {
                return Placement.facing(Kind.GRIMOIRE_LECTERN, dx > 0 ? Direction.WEST : Direction.EAST);
            }
            // Nave colonnade & hanging star lanterns
            if ((ax == 12) && (dz == 22 || dz == 29 || dz == 36)) return Placement.pillar(Direction.Axis.Y);
            if (dy == 11 && ax == 4 && (dz == 22 || dz == 30 || dz == 37)) return Placement.lantern(true);
            return Placement.AIR;
        }

        // East & West Reading Stack Wings (|dx| = 18..38, |dz| <= 15)
        if (ax >= 18 && ax <= 38 && az <= 15) {
            // West central court: Celestial Orrery showcase! East central court: Arcane Lectern circle
            if (ax >= 25 && ax <= 31 && az <= 4) {
                if (dy == 1 && ax == 28 && az == 0) {
                    return dx < 0 ? p(Kind.CELESTIAL_ORRERY) : Placement.facing(Kind.GRIMOIRE_LECTERN, Direction.WEST);
                }
                if (dy == 1 && (ax == 26 || ax == 30) && az == 3) return p(Kind.CANDELABRA);
                if (dy == 11 && ax == 28 && az == 0) return Placement.lantern(true);
                return Placement.AIR;
            }
            // Double-sided multi-aisle bookcase labyrinth with 3-wide clear corridors
            if (dy >= 1 && dy <= 7) {
                boolean stackRow = (az == 5 || az == 10 || az == 14) && (ax >= 20 && ax <= 36) && (ax != 24 && ax != 28 && ax != 32);
                if (stackRow) {
                    if (dy == 7) return p(Kind.CARVED_CORNICE);
                    return (ax % 3 == 0 || dy >= 5) ? p(Kind.ARCANE_BOOKSHELF) : p(Kind.BOOKSHELF);
                }
            }
            if (dy == 1 && (ax == 24 || ax == 32) && az == 7) return p(Kind.CANDELABRA);
            if (dy == 11 && (ax == 23 || ax == 30 || ax == 36) && (az == 7 || az == 12)) return Placement.lantern(true);
            return Placement.AIR;
        }

        // Diagonal Corner Alcoves (|dx|, |dz| = 17..26): tall bookshelves against outer diagonals
        if (ax >= 17 && az >= 17 && ax + az >= 43 && ax + az <= 45) {
            if (dy >= 1 && dy <= 8) return p(Kind.BOOKSHELF);
        }
        return Placement.AIR;
    }

    // -----------------------------------------------------------------------
    // 2F Mezzanine Galleries, 4 Cardinal Sky-Bridges & Suspended Orrery Ring
    // -----------------------------------------------------------------------
    private static Placement sample2FInterior(int dx, int dy, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        double r = dist(dx, dz);

        // Continue 12-pillar gilded rotunda arcade through 2F
        if (Math.abs(r - 16.0) < 0.65) {
            double ang = Math.atan2(dz, dx);
            double sector = Math.abs(((ang / (Math.PI / 6.0)) % 1.0 + 1.0) % 1.0);
            if ((sector < 0.08 || sector > 0.92) && !(ax <= 2 || az <= 2) && !(dz < 0 && ax <= 9)
                    && sample2FFloor(dx,dz).kind()!=Kind.AIR) {
                return Placement.pillar(Direction.Axis.Y);
            }
        }

        // Central Celestial Orrery centerpiece on suspended dais!
        if (dy == Y_2F + 1 && ax == 0 && az == 0) return p(Kind.CELESTIAL_ORRERY);
        if (dy == Y_2F + 1 && ((ax == 2 && az == 0) || (ax == 0 && az == 2))) {
            return Placement.facing(Kind.GRIMOIRE_LECTERN, ax == 0 ? (dz > 0 ? Direction.NORTH : Direction.SOUTH) : (dx > 0 ? Direction.WEST : Direction.EAST));
        }

        // Brass railings lining all 4 sky-bridges and inner rotunda edge
        if (dy == Y_2F + 1) {
            boolean bridgeRail = (ax == 2 && r > 3.5 && r < 15.8 && !(r >= 5.2 && r <= 8.5))
                    || (az == 2 && r > 3.5 && r < 15.8 && !(r >= 5.2 && r <= 8.5));
            boolean rotundaRim = (r >= 15.8 && r <= 16.8 && !(ax <= 1 || az <= 1) && !(dz < 0 && ax <= 9));
            if ((bridgeRail || rotundaRim) && sample2FFloor(dx,dz).kind() != Kind.AIR) return p(Kind.BRASS_RAILING);
        }

        // Twin East & West grand stairs ascending 2F (12) -> 3F (24) at |dx|=20..22, dz=12..1
        if (ax >= 20 && ax <= 22 && dz >= 1 && dz <= 12) {
            int stepY = 13 + (12 - dz); // dz=12 -> 13, dz=1 -> 24
            if (dy == stepY) return Placement.stair(Direction.NORTH);
            if (dy < stepY) return p(Kind.IVORY_STONE);
            return Placement.AIR;
        }

        if (dz <= -18 && dz >= -28 && ax <= 9) return Placement.AIR;
        // 2F Scriptorium study halls in 4 cardinal wings
        if (dy == Y_2F + 1) {
            // Study tables & book stacks in South & North galleries
            if (az >= 22 && az <= 30 && ax == 7 && (az == 24 || az == 28)) return p(Kind.WALNUT_PLANKS);
            if (az >= 22 && az <= 30 && ax == 7 && az == 26) return p(Kind.CANDELABRA);
        }
        if (dy == Y_2F + 2 && az >= 22 && az <= 30 && ax == 7 && (az == 24 || az == 28)) {
            return Placement.facing(Kind.BOOK_STACK, dx > 0 ? Direction.WEST : Direction.EAST);
        }

        // High bookshelves lining E/W outer mezzanines
        if (ax >= 28 && ax <= 36 && az <= 12 && dy >= Y_2F + 1 && dy <= Y_2F + 7) {
            if (az == 4 || az == 9) return (dy % 2 == 0) ? p(Kind.ARCANE_BOOKSHELF) : p(Kind.BOOKSHELF);
        }

        // Hanging star lanterns under 3F slab
        if (dy == Y_3F - 1 && ((ax == 18 && az == 0) || (ax == 0 && az == 18) || (ax == 20 && az == 20))) {
            return Placement.lantern(true);
        }
        return Placement.AIR;
    }

    // -----------------------------------------------------------------------
    // 3F High Restricted Archive & Overhanging Rotunda Catwalks
    // -----------------------------------------------------------------------
    private static Placement sample3FInterior(int dx, int dy, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        double r = dist(dx, dz);

        // Twin East & West stairs ascending 3F (24) -> 4F Celestial Star Dome (36) at dz=-13..-11, |dx|=24..13
        if (az >= 11 && az <= 13 && dz < 0 && ax >= 13 && ax <= 24) {
            int stepY = 25 + (24 - ax); // |dx|=24 -> 25, |dx|=13 -> 36
            if (dy == stepY) return Placement.stair(dx < 0 ? Direction.EAST : Direction.WEST);
            if (dy < stepY) return p(Kind.IVORY_STONE);
            return Placement.AIR;
        }

        // Narrow overhanging catwalk brass railings (r ≈ 13.8)
        if (dy == Y_3F + 1 && r >= 13.5 && r <= 14.4) {
            return p(Kind.BRASS_RAILING);
        }

        // Triple-height restricted arcane bookshelves in outer octagon
        if (r >= 19.5 && r <= 26.0 && inOctagon(dx, dz) && !(az >= 10 && az <= 14 && dz < 0 && ax <= 25)) {
            if (dy >= Y_3F + 1 && dy <= Y_3F + 8) {
                boolean shelf = (ax == 22 || az == 22) && ((ax % 4 != 0) && (az % 4 != 0));
                if (shelf && !(ax >= 20 && ax <= 22 && dz >= 0 && dz <= 13)) return p(Kind.ARCANE_BOOKSHELF);
            }
        }

        // Corner arcane lecterns & candelabras
        if (dy == Y_3F + 1 && ax == 18 && az == 18) {
            return Placement.facing(Kind.GRIMOIRE_LECTERN, dz > 0 ? Direction.NORTH : Direction.SOUTH);
        }
        if (dy == Y_3F + 1 && ax == 16 && az == 0) return p(Kind.CANDELABRA);
        if (dy == Y_3F + 1 && ax == 0 && az == 16) return p(Kind.CANDELABRA);

        // Hanging star lanterns beneath 4F dome floor
        if (dy == Y_4F - 1 && ((ax == 16 && az == 8) || (ax == 8 && az == 16))) {
            return Placement.lantern(true);
        }
        return Placement.AIR;
    }

    // -----------------------------------------------------------------------
    // 4F Celestial Star Dome / Upper Sanctum (boss-ready arena floor at dy = 36)
    // -----------------------------------------------------------------------
    // (Floor already generated by sample4FFloor; interior objects live at dy = 37..44 via sampleDome?
    //  Wait: sample() calls sampleDome() for dy >= 37, so let's add 4F arena props right inside sampleDome or here!)
}
