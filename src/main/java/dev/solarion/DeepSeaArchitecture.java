package dev.solarion;

import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Typed placement manifest and read-only clearance checks for the Deep Sea Sunken City templates.
 * DeepSeaBuildings validates these coordinates before the server writes any blocks.
 */
final class DeepSeaArchitecture {
    record Placement(
            String id,
            String template,
            int x, int y, int z,
            int sizeX, int sizeY, int sizeZ,
            String facing,
            int floorSupportY,
            String entranceSide,
            boolean fullySubmerged,
            String role
    ) {
        int maxX() { return x + sizeX - 1; }
        int maxY() { return y + sizeY - 1; }
        int maxZ() { return z + sizeZ - 1; }
        BlockPos anchor(BlockPos center) { return center.offset(x, y, z); }
        String resourceLocation() { return "solarion:deep_sea/" + template; }
    }

    static final List<String> ALL_BLOCK_IDS = List.of(
            "deep_sea_abyssal_stone",
            "deep_sea_violet_brick",
            "deep_sea_cracked_brick",
            "deep_sea_violet_brick_stairs",
            "deep_sea_violet_brick_slab",
            "deep_sea_carved_relief",
            "deep_sea_pillar",
            "deep_sea_gilded_cornice",
            "deep_sea_mosaic_tile",
            "deep_sea_canal_marker",
            "deep_sea_shell_roof",
            "deep_sea_shell_roof_stairs",
            "deep_sea_shell_roof_slab",
            "deep_sea_stained_glass",
            "deep_sea_balustrade",
            "deep_sea_violet_lantern",
            "deep_sea_amethyst_brazier",
            "deep_sea_luminous_coral",
            "deep_sea_abyss_anemone",
            "deep_sea_pearl_orb"
    );

    /** Historic central district. */
    static final List<Placement> CORE_PLACEMENTS = List.of(
            new Placement("entry_gate", "grand_triumphal_gate", -21, -7, -8, 9, 21, 17, "east", -8, "west/east", true,
                    "Monumental twin-tower submarine entry arch spanning the main west-east channel"),
            new Placement("central_aqueduct", "aqueduct_arch_span", -6, -7, -8, 7, 21, 17, "east", -8, "west/east", true,
                    "Central ceremonial viaduct arch guiding submarines toward the East Boss Arena"),
            new Placement("north_palace", "sunken_palace_north", -15, -10, -30, 23, 20, 17, "south", -11, "south", true,
                    "Northern royal sunken palace with tiered colonnade, stained glass, and shell dome"),
            new Placement("south_observatory", "tidal_observatory_south", -14, -10, 14, 21, 20, 17, "north", -11, "all_cardinal", true,
                    "Southern circular observatory rotunda with stained-glass cupola and pearl altar"),
            new Placement("west_dock", "submarine_dock_north", -27, -10, -18, 10, 13, 8, "south", -11, "south", true,
                    "Submarine mooring pier and dismount terrace flanking the west channel"),
            new Placement("west_market", "sunken_market_south", -27, -10, 11, 10, 14, 8, "north", -11, "north", true,
                    "Weathered colonnaded sunken arcade with cracked masonry and coral alcoves"),
            new Placement("arena_pylon_north", "arena_sentinel_pylon", 8, -10, -19, 7, 19, 7, "east", -11, "open", true,
                    "Northern threshold obelisk framing the East Boss Arena"),
            new Placement("arena_pylon_south", "arena_sentinel_pylon", 8, -10, 13, 7, 19, 7, "east", -11, "open", true,
                    "Southern threshold obelisk framing the East Boss Arena"),
            new Placement("garden_north", "coral_promenade_garden", 15, -10, -28, 9, 11, 7, "south", -11, "open", true,
                    "Northern terraced bioluminescent coral & anemone flank garden"),
            new Placement("garden_south", "coral_promenade_garden", 15, -10, 22, 9, 11, 7, "north", -11, "open", true,
                    "Southern terraced bioluminescent coral & anemone flank garden")
    );

    /** Cathedral precincts and axial viaducts. */
    static final List<Placement> EXPANDED_OUTER_PLACEMENTS = List.of(
            new Placement("outer_cathedral_nw", "grand_cathedral_nave", -46, -10, -48, 25, 21, 21, "south", -11, "west", true,
                    "Monumental northwest submerged cathedral nave (requires cityRadius >= 76)"),
            new Placement("outer_cathedral_sw", "grand_cathedral_nave", -46, -10, 28, 25, 21, 21, "north", -11, "west", true,
                    "Monumental southwest submerged cathedral nave (requires cityRadius >= 76)"),
            new Placement("outer_viaduct_west", "sunken_canal_viaduct", -58, -7, -5, 19, 19, 11, "east", -8, "west/east", true,
                    "West submarine approach highway viaduct (requires cityRadius >= 76)"),
            new Placement("outer_viaduct_east", "sunken_canal_viaduct", 44, -7, -5, 19, 19, 11, "east", -8, "west/east", true,
                    "East sanctuary promenade viaduct behind the arena (requires cityRadius >= 76)")
    );

    private static Placement district(String id,String source,int x,int y,int z) {
        var p=CORE_PLACEMENTS.stream().filter(b->b.id().equals(source)).findFirst().orElseThrow();
        return new Placement(id,p.template(),x,y,z,p.sizeX(),p.sizeY(),p.sizeZ(),p.facing(),y-1,
                p.entranceSide(),true,p.role());
    }

    static final List<Placement> CITY=java.util.stream.Stream.of(CORE_PLACEMENTS,EXPANDED_OUTER_PLACEMENTS,List.of(
            district("north_port","west_dock",-61,-16,-26),
            district("south_port","west_market",-62,-15,18),
            district("high_temple","north_palace",-14,-7,-65),
            district("lower_rotunda","south_observatory",-9,-19,48),
            district("east_market","west_market",33,-14,27),
            district("east_dock","west_dock",36,-17,-34),
            district("north_grove","garden_north",17,-12,-57),
            district("south_grove","garden_south",19,-16,49),
            district("east_grove","garden_north",53,-13,-26),
            district("east_reef","garden_south",53,-13,19),
            district("watch_north","arena_pylon_north",66,-11,-15),
            district("watch_south","arena_pylon_south",66,-11,9)
    )).flatMap(List::stream).toList();

    static boolean fitsInCity(int relX, int relY, int relZ, DeepSeaRules rules) {
        int r = rules.cityRadius() - 1;
        return Math.abs(relY) <= rules.halfHeight() && relX * relX + relZ * relZ <= r * r;
    }

    static boolean avoidsTrench(int relX, int relZ, DeepSeaRules rules) {
        return outsideShaft(relX + rules.entranceOffset(),relZ,rules);
    }

    static boolean outsideShaft(int dxBlocks,int relZ,DeepSeaRules rules) {
        double dx = dxBlocks / (double) rules.shaftWidth();
        double dz = relZ / (double) rules.shaftLength();
        return dx * dx + dz * dz > 1.0;
    }

    static boolean avoidsBossArena(int relX, int relZ, DeepSeaRules rules) {
        double dx = relX - rules.bossOffset();
        return dx * dx + relZ * relZ > (double) (rules.bossRadius() * rules.bossRadius());
    }

    static boolean preservesSubmarineChannel(int relX, int relY, int relZ, DeepSeaRules rules) {
        boolean alongChannel = relX >= -rules.entranceOffset() && relX <= rules.cityRadius()
                && Math.abs(relZ) <= 3 && relY >= -5 && relY <= 5;
        return !alongChannel;
    }

    private DeepSeaArchitecture() {}
}
