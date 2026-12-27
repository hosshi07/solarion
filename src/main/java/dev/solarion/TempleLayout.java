package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import static dev.solarion.TempleRules.DATA;

/** All geometry is replaceable. Persist the actual anchors, never recompute them for old temples. */
final class TempleLayout {
    final BlockPos center, entry, crystal;
    final List<BlockPos> seals, gate = new ArrayList<>();
    final Map<BlockPos, Block> blocks = new LinkedHashMap<>();

    /** Pure string-key blueprint so unit tests and preview exporters share exact geometry without registries. */
    record Plan(BlockPos center, BlockPos entry, BlockPos crystal, List<BlockPos> seals,
                List<BlockPos> gate, Map<BlockPos, String> materials) {}

    TempleLayout(BlockPos c) {
        var plan = buildPlan(c);
        center = plan.center();
        entry = plan.entry();
        crystal = plan.crystal();
        seals = plan.seals();
        gate.addAll(plan.gate());
        plan.materials().forEach((pos, key) -> {
            if ("warp_crystal".equals(key)) blocks.put(pos, Meadow.WARP.get());
            else blocks.put(pos, LawTemple.block(key));
        });
    }

    static Plan buildPlan(BlockPos c) {
        return new Builder(c).build();
    }

    private static final class Builder {
        final BlockPos c, entry, crystal;
        final List<BlockPos> outer, seals;
        final List<BlockPos> gate = new ArrayList<>();
        final Map<BlockPos, String> m = new LinkedHashMap<>();
        final int s = DATA.spacing();

        Builder(BlockPos center) {
            c = center;
            entry = c.south(s);
            crystal = entry.east(3).above();
            outer = List.of(c.west(s), c.north(s), c.east(s));
            seals = outer.stream().map(p -> p.above(2)).toList();
        }

        Plan build() {
            // 1. Floating island bases with tapering chalk undersides & inlaid gold floor mosaics
            islandBase(entry, DATA.entryRadius(), 0);
            islandBase(outer.get(0), DATA.outerRadius(), 1); // West: 審判の島 (Combat Arena)
            islandBase(outer.get(1), DATA.outerRadius(), 2); // North: 浄化の島 (Purification Mechanism)
            islandBase(outer.get(2), DATA.outerRadius(), 3); // East: 守護の島 (Guardian Bastion)
            islandBase(c, DATA.centerRadius(), 4);           // Center: 法の大神殿

            // 2. Ornate bridges (solid causeways with proper perpendicular width)
            var ring = List.of(entry, outer.get(0), outer.get(1), outer.get(2), entry);
            for (int i = 0; i < 4; i++) bridge(ring.get(i), ring.get(i + 1), false);
            bridge(entry, c, true);

            // 3. Distinct architectural silhouettes per island
            decorateEntry(entry, DATA.entryRadius());
            decorateJudgmentIsland(outer.get(0), DATA.outerRadius());
            decoratePurificationIsland(outer.get(1), DATA.outerRadius());
            decorateGuardianIsland(outer.get(2), DATA.outerRadius());
            decorateCentralSanctum(c);

            // 4. Preserve critical interactive anchors verbatim (never occluded)
            for (var p : outer) {
                put(p.above(), "carved_relief");
                put(p.above(2), "tablet");
                m.remove(p.above(3));
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    var pad = entry.offset(dx, 0, dz);
                    put(pad, (dx == 0 && dz == 0) ? "gold_trim" : "temple_floor");
                    for (int y = 1; y <= 4; y++) m.remove(pad.above(y));
                }
            }
            put(crystal.below(), "carved_relief");
            put(crystal, "warp_crystal");
            m.remove(crystal.above());

            return new Plan(c, entry, crystal, seals, List.copyOf(gate), Collections.unmodifiableMap(m));
        }

        private void put(BlockPos pos, String material) {
            if (Math.abs(pos.getX() - c.getX()) > DATA.extent()
                    || Math.abs(pos.getZ() - c.getZ()) > DATA.extent()) return;
            m.put(pos, material);
        }

        private void islandBase(BlockPos p, int radius, int style) {
            int maxDrop = style == 4 ? DATA.depth() : Math.max(6, DATA.depth() - 1);
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    double dist = Math.hypot(x, z);
                    if (dist > radius + 0.25) continue;
                    var floor = p.offset(x, 0, z);
                    double norm = dist / (radius + 1.0);
                    int drop = (int) Math.round(maxDrop * Math.pow(Math.max(0.0, 1.0 - norm), 0.72));
                    boolean cardinal = Math.abs(x) <= 0 || Math.abs(z) <= 0;
                    boolean diag = Math.abs(Math.abs(x) - Math.abs(z)) == 0;
                    for (int i = 1; i <= drop; i++) {
                        String under;
                        if (i == 1 && dist > radius - 1.3) under = "gold_trim";
                        else if (i == 1) under = "chalk_ashlar";
                        else if (i == 2 && dist > radius - 2.6) under = "gold_trim";
                        else if ((cardinal || diag) && i <= drop - 1 && dist > 1.5) under = "chalk_ashlar";
                        else if (i == drop && dist < 1.3) under = "carved_relief";
                        else under = "chalk_stone";
                        put(floor.below(i), under);
                    }
                    // Floor mosaic pattern unique to each island role
                    String top = floorMaterial(x, z, dist, radius, style);
                    put(floor, top);
                }
            }
            // Suspended glowing finial crystal beneath each island
            int finialY = maxDrop + 1;
            if (finialY <= DATA.depth()) {
                put(p.below(finialY), "sanctum_lantern");
            } else {
                put(p.below(DATA.depth()), "sanctum_lantern");
            }
        }

        private String floorMaterial(int x, int z, double dist, int radius, int style) {
            boolean outerRim = dist > radius - 0.85;
            boolean axis = x == 0 || z == 0;
            boolean diag = Math.abs(x) == Math.abs(z);
            if (outerRim) {
                return (Math.abs(x) <= 1 || Math.abs(z) <= 1) ? "gold_trim" : "chalk_ashlar";
            }
            return switch (style) {
                case 0 -> { // Entry: clean beacon ring with cardinal inlays
                    if (Math.abs(dist - 2.2) < 0.55 || Math.abs(dist - radius * 0.72) < 0.45) yield "gold_trim";
                    if (axis && dist > 2.2 && dist < radius - 1.2) yield "gold_trim";
                    yield "temple_floor";
                }
                case 1 -> { // West (審判の島): sharp crossed-spear octagon arena mosaic
                    int oct = Math.max(Math.abs(x), Math.abs(z));
                    if (Math.abs(dist - radius * 0.62) < 0.5) yield "gold_trim";
                    if ((axis || diag) && dist >= 1.5 && dist < radius - 1.2) yield "gold_trim";
                    if (oct == 3 && (Math.abs(x) == 3 || Math.abs(z) == 3)) yield "carved_relief";
                    yield (Math.abs(x + z) % 2 == 0) ? "temple_floor" : "chalk_ashlar";
                }
                case 2 -> { // North (浄化の島): nested concentric purification magic circles
                    if (Math.abs(dist - 2.5) < 0.48 || Math.abs(dist - 5.1) < 0.48 || Math.abs(dist - 7.3) < 0.45)
                        yield "gold_trim";
                    if ((axis && dist >= 2.5 && dist <= 7.3) && Math.round(dist) % 2 == 0) yield "carved_relief";
                    yield "temple_floor";
                }
                case 3 -> { // East (守護の島): fortified shield-diamond floor inlay
                    int manh = Math.abs(x) + Math.abs(z);
                    if (manh == 4 || manh == 8) yield "gold_trim";
                    if (dist < 2.2) yield "carved_relief";
                    if (axis && dist > 2.2 && dist < 6.0) yield "chalk_ashlar";
                    yield "temple_floor";
                }
                default -> { // Central Sanctum: grand celestial sun-wheel floor
                    if (Math.abs(dist - 3.2) < 0.5 || Math.abs(dist - 6.2) < 0.5 || Math.abs(dist - 9.6) < 0.5)
                        yield "gold_trim";
                    if ((axis || diag) && dist > 1.8 && dist < radius - 1.0) yield "gold_trim";
                    if (dist > 8.2 && dist < 9.2 && (Math.abs(x) % 3 == 0 && Math.abs(z) % 3 == 0))
                        yield "carved_relief";
                    yield "temple_floor";
                }
            };
        }

        private void pillar(BlockPos p, int height) {
            for (int i = 1; i <= height; i++) {
                String mat = (i == 1 || i == height) ? "carved_relief"
                        : (i == height - 1 || i == 2 && height >= 7) ? "gold_trim"
                        : "chalk_pillar";
                put(p.above(i), mat);
            }
        }

        private void floatingTablet(BlockPos base, int yOffset, boolean alongX) {
            var pos = base.above(yOffset);
            put(pos, "tablet");
            if (alongX) {
                put(pos.east(), "gold_trim");
                put(pos.west(), "gold_trim");
                put(pos.above(), "gold_trim");
            } else {
                put(pos.north(), "gold_trim");
                put(pos.south(), "gold_trim");
                put(pos.above(), "gold_trim");
            }
        }

        private void haloRing(BlockPos centerPos, int radius, boolean verticalSouthFace) {
            int steps = Math.max(12, radius * 8);
            for (int i = 0; i < steps; i++) {
                double a = Math.PI * 2.0 * i / steps;
                int u = (int) Math.round(Math.cos(a) * radius);
                int v = (int) Math.round(Math.sin(a) * radius);
                var at = verticalSouthFace ? centerPos.offset(u, v, 0) : centerPos.offset(u, 0, v);
                put(at, (i % (steps / 4) == 0) ? "sanctum_lantern" : "gold_trim");
            }
        }

        private void decorateEntry(BlockPos p, int r) {
            // South Ceremonial Ascension Arch (kept strictly within radius 8!)
            int zArch = Math.min(r - 1, 6);
            pillar(p.offset(-3, 0, zArch), 6);
            pillar(p.offset(3, 0, zArch), 6);
            for (int x = -3; x <= 3; x++) {
                put(p.offset(x, 7, zArch), Math.abs(x) == 0 ? "carved_relief" : "gold_trim");
            }
            put(p.offset(-2, 6, zArch), "gold_trim");
            put(p.offset(2, 6, zArch), "gold_trim");
            put(p.offset(-3, 7, zArch), "sanctum_lantern");
            put(p.offset(3, 7, zArch), "sanctum_lantern");
            // Open halo crown floating over the arrival gate
            for (int x = -2; x <= 2; x++) {
                int yArc = (Math.abs(x) == 0) ? 10 : (Math.abs(x) == 1 ? 9 : 8);
                put(p.offset(x, yArc, zArch), x == 0 ? "sanctum_lantern" : "gold_trim");
            }

            // North causeway threshold pylons flanking the road to Central Sanctum
            pillar(p.offset(-3, 0, -r + 2), 4);
            put(p.offset(-3, 5, -r + 2), "sanctum_lantern");
            pillar(p.offset(3, 0, -r + 2), 4);
            put(p.offset(3, 5, -r + 2), "sanctum_lantern");

            // Warp Crystal framing bollards (crystal itself sits at entry.east(3).above())
            for (int dz : new int[]{-2, 2}) {
                put(p.offset(3, 1, dz), "chalk_pillar");
                put(p.offset(3, 2, dz), "sanctum_lantern");
            }
            // Flanking west welcoming lanterns
            for (int dz : new int[]{-3, 3}) {
                put(p.offset(-5, 1, dz), "chalk_pillar");
                put(p.offset(-5, 2, dz), "gold_trim");
                put(p.offset(-5, 3, dz), "sanctum_lantern");
            }
        }

        private void decorateJudgmentIsland(BlockPos p, int r) {
            // 審判の島 (Combat Arena): 8-pillar octagonal colonnade + western triumphal arch + floating spear monoliths
            double ringR = r - 1.7;
            for (int i = 0; i < 8; i++) {
                double a = Math.toRadians(22.5 + i * 45.0);
                int px = (int) Math.round(Math.cos(a) * ringR);
                int pz = (int) Math.round(Math.sin(a) * ringR);
                int h = (px < 0) ? 6 : 4;
                pillar(p.offset(px, 0, pz), h);
                put(p.offset(px, h + 1, pz), "sanctum_lantern");
            }
            // Western triumphal lintel behind the seal
            for (int z = -4; z <= 4; z++) {
                if (Math.abs(z) == 4) pillar(p.offset(-7, 0, z), 7);
                put(p.offset(-7, 8, z), z == 0 ? "sanctum_lantern" : (Math.abs(z) % 2 == 0 ? "carved_relief" : "gold_trim"));
            }
            put(p.offset(-7, 9, 0), "gold_trim");
            // Two hovering golden spear-monoliths flanking the arena
            for (int sz : new int[]{-4, 4}) {
                var mono = p.offset(-2, 0, sz);
                put(mono.above(4), "gold_trim");
                put(mono.above(5), "chalk_pillar");
                put(mono.above(6), "chalk_pillar");
                put(mono.above(7), "sanctum_lantern");
                put(mono.above(8), "gold_trim");
            }
        }

        private void decoratePurificationIsland(BlockPos p, int r) {
            // 浄化の島 (Purification Mechanism): 4 slender light spires + floating halo ring + 4 floating tablets
            int d = 5;
            for (int sx : new int[]{-1, 1}) {
                for (int sz : new int[]{-1, 1}) {
                    var base = p.offset(sx * d, 0, sz * d);
                    pillar(base, 6);
                    put(base.above(7), "sanctum_lantern");
                    put(base.above(8), "gold_trim");
                    // Inward-pointing mirror/lens crossbar
                    put(base.offset(-sx, 6, 0), "gold_trim");
                    put(base.offset(0, 6, -sz), "gold_trim");
                }
            }
            // Elevated Floating Celestial Halo Ring centered over the purification seal
            haloRing(p.above(9), 4, false);
            // Floating perimeter stone tablets hovering around the ring
            floatingTablet(p.offset(0, 0, -r + 2), 4, true);
            floatingTablet(p.offset(-r + 2, 0, 0), 4, false);
            floatingTablet(p.offset(r - 2, 0, 0), 4, false);
            floatingTablet(p.offset(0, 0, r - 2), 4, true);
        }

        private void decorateGuardianIsland(BlockPos p, int r) {
            // 守護の島 (Guardian Bastion): heavy buttressed battlements + twin sculpted wing arches behind seal
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2.0 * i / 16.0;
                // Leave generous openings toward bridges (north-west, south-west, west)
                double deg = Math.toDegrees(a);
                if (deg > 110 && deg < 250) continue;
                int bx = (int) Math.round(Math.cos(a) * (r - 0.8));
                int bz = (int) Math.round(Math.sin(a) * (r - 0.8));
                put(p.offset(bx, 1, bz), "chalk_ashlar");
                if (i % 2 == 0) {
                    put(p.offset(bx, 2, bz), "carved_relief");
                    put(p.offset(bx, 3, bz), "gold_trim");
                }
            }
            // Heavy twin bastion towers guarding the eastern side
            for (int sz : new int[]{-4, 4}) {
                var tower = p.offset(5, 0, sz);
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        if (Math.abs(x) == 1 && Math.abs(z) == 1) continue;
                        put(tower.offset(x, 1, z), "chalk_ashlar");
                    }
                }
                pillar(tower, 7);
                put(tower.above(8), "sanctum_lantern");
            }
            // Sweeping twin wing-like arches curving skyward behind the seal
            for (int side : new int[]{-1, 1}) {
                for (int k = 0; k <= 5; k++) {
                    int wy = 3 + k;
                    int wz = side * (1 + k);
                    int wx = 7 - (k / 3);
                    put(p.offset(wx, wy, wz), k == 5 ? "sanctum_lantern" : (k % 2 == 0 ? "gold_trim" : "chalk_stone"));
                    if (k >= 1 && k <= 4) {
                        put(p.offset(wx, wy - 1, wz), "chalk_ashlar");
                    }
                }
            }
        }

        private void decorateCentralSanctum(BlockPos c) {
            int cr = DATA.centerRadius(); // 12
            int r = 7;                    // tall cathedral interior wall radius (13x13 arena inside!)

            // Outer floating Law Tablets orbiting the cathedral terrace
            for (int i = 0; i < 8; i++) {
                double a = Math.toRadians(22.5 + i * 45.0);
                int tx = (int) Math.round(Math.cos(a) * (cr - 1.5));
                int tz = (int) Math.round(Math.sin(a) * (cr - 1.5));
                // Avoid blocking south main entrance causeway
                if (tz > r && Math.abs(tx) <= 3) continue;
                var base = c.offset(tx, 0, tz);
                put(base.above(4), "tablet");
                put(base.above(5), "gold_trim");
                if (i % 2 == 0) put(base.above(6), "sanctum_lantern");
            }

            // Cathedral walls (height 10) with fluted pilasters, gold cornices, and high clerestory windows
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    int edge = Math.max(Math.abs(x), Math.abs(z));
                    if (edge != r) continue;
                    var at = c.offset(x, 0, z);
                    boolean isCorner = Math.abs(x) == r && Math.abs(z) == r;
                    boolean isPilaster = isCorner || (Math.abs(x) == r && z % 3 == 0) || (Math.abs(z) == r && x % 3 == 0);
                    for (int y = 1; y <= 10; y++) {
                        var pos = at.above(y);
                        if (z == r && Math.abs(x) <= 1 && y <= 5) {
                            gate.add(pos);
                            put(pos, "gate");
                            continue;
                        }
                        // High airy clerestory openings along side/rear walls (mystical daylight/sky)
                        if (!isPilaster && z != r && y >= 5 && y <= 7 && (edge == r) && (Math.abs(x) == 2 || Math.abs(x) == 5 || Math.abs(z) == 2 || Math.abs(z) == 5)) {
                            continue;
                        }
                        if (isPilaster) {
                            put(pos, (y == 1 || y == 10) ? "carved_relief" : (y == 2 || y == 9 ? "gold_trim" : "chalk_pillar"));
                        } else {
                            put(pos, (y == 9) ? "gold_trim" : (y == 2 || y == 8 ? "carved_relief" : "chalk_ashlar"));
                        }
                    }
                    if (isCorner) put(at.above(11), "sanctum_lantern");
                }
            }

            // Grand South Entrance Facade: twin light towers + gilded pediment + hollow Golden Halo Emblem
            for (int sx : new int[]{-1, 1}) {
                var tower = c.offset(sx * 3, 0, r + 1);
                pillar(tower, 11);
                put(tower.above(12), "sanctum_lantern");
                put(tower.above(13), "gold_trim");
            }
            for (int x = -r; x <= r; x++) {
                put(c.offset(x, 10, r + 1), Math.abs(x) % 2 == 0 ? "gold_trim" : "carved_relief");
            }
            haloRing(c.offset(0, 12, r + 1), 3, true);
            put(c.offset(0, 12, r + 1), "sanctum_lantern");

            // Multi-tiered stepped chalk & gold dome (y = 11..16)
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    int edge = Math.max(Math.abs(x), Math.abs(z));
                    int tier = r - edge; // 0 at wall, 7 at center
                    int roofY = 11 + (int) Math.round(tier * 0.78);
                    String mat;
                    if (edge == r || edge == 4 || edge == 2) mat = "gold_trim";
                    else if (edge == 0) mat = "sanctum_lantern";
                    else if ((x == 0 || z == 0)) mat = "chalk_ashlar";
                    else mat = "chalk_stone";
                    put(c.offset(x, roofY, z), mat);
                    if (edge == 1) put(c.offset(x, roofY + 1, z), "gold_trim");
                }
            }
            // Central lantern cupola & soaring Floating Celestial Halo Ring (y = 19)
            put(c.above(17), "gold_trim");
            put(c.above(18), "sanctum_lantern");
            haloRing(c.above(19), 4, false);

            // Spacious Interior Boss Arena: 4 slender sanctuary columns + North Dais + sculpted Wing Reliefs
            for (int sx : new int[]{-1, 1}) {
                for (int sz : new int[]{-1, 1}) {
                    var col = c.offset(sx * 5, 0, sz * 5);
                    pillar(col, 8);
                    put(col.above(9), "sanctum_lantern");
                }
            }
            // North Sanctuary Dais (subtle 1-step dais framing the Archangel boss spawn)
            for (int x = -3; x <= 3; x++) {
                for (int z = -5; z <= -3; z++) {
                    put(c.offset(x, 1, z), (Math.abs(x) == 3 || z == -3) ? "gold_trim" : "temple_floor");
                }
            }
            // Twin golden wing-reliefs mounted on the inner north cathedral wall
            for (int sx : new int[]{-1, 1}) {
                for (int k = 0; k < 5; k++) {
                    put(c.offset(sx * (1 + k), 4 + k / 2, -r + 1), k == 4 ? "sanctum_lantern" : "gold_trim");
                    put(c.offset(sx * (1 + k), 5 + k / 2, -r + 1), "carved_relief");
                }
            }
        }

        private void bridge(BlockPos a, BlockPos b, boolean grandCauseway) {
            double totalX = b.getX() - a.getX();
            double totalZ = b.getZ() - a.getZ();
            double len = Math.hypot(totalX, totalZ);
            if (len < 1.0) return;
            double ux = totalX / len;
            double uz = totalZ / len;
            double px = -uz;
            double pz = ux;
            int steps = (int) Math.ceil(len * 1.4);
            int halfW = 2;

            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                double cx = a.getX() + totalX * t;
                double cz = a.getZ() + totalZ * t;
                boolean rib = (i % Math.max(6, steps / 5) == 0) && t > 0.22 && t < 0.78;
                boolean arch = grandCauseway && (i == steps / 2);

                for (double j = -halfW; j <= halfW; j += 0.5) {
                    int bx = (int) Math.round(cx + px * j);
                    int bz = (int) Math.round(cz + pz * j);
                    var at = new BlockPos(bx, a.getY(), bz);
                    boolean isEdge = Math.abs(j) >= halfW - 0.1;
                    // Never overwrite existing island floors or fixtures
                    if (!m.containsKey(at)) {
                        put(at, isEdge ? "gold_trim" : (Math.abs(j) < 0.3 && grandCauseway ? "gold_trim" : "temple_floor"));
                    }
                    // Tapered chalk underside support slab for solid architectural feel
                    if (t > 0.22 && t < 0.78 && !m.containsKey(at.below())) {
                        put(at.below(), isEdge ? "chalk_ashlar" : "chalk_stone");
                    }
                    // Periodic gilded lantern bollards along bridge rails
                    if (isEdge && rib && !m.containsKey(at.above())) {
                        put(at.above(), "chalk_pillar");
                        put(at.above(2), "sanctum_lantern");
                    }
                    // Ornate midway arch across the main Entry -> Central Sanctum causeway
                    if (arch && isEdge) {
                        pillar(at, 5);
                        put(at.above(6), "sanctum_lantern");
                    }
                }
                if (arch) {
                    for (double j = -halfW; j <= halfW; j += 0.5) {
                        int bx = (int) Math.round(cx + px * j);
                        int bz = (int) Math.round(cz + pz * j);
                        var top = new BlockPos(bx, a.getY() + 6, bz);
                        if (!m.containsKey(top)) {
                            put(top, Math.abs(j) < 0.4 ? "carved_relief" : "gold_trim");
                        }
                    }
                }
            }
        }
    }
}
