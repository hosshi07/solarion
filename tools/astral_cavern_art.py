"""Generate animated textures, .mcmeta, particles, blockstates, 3D models, and previews for solarion:astral_cavern."""
from pathlib import Path
import json
import math
import random
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_BLOCK = ASSETS / "textures/block"
TEX_PART = ASSETS / "textures/particle"
PART_DIR = ASSETS / "particles"
BS_DIR = ASSETS / "blockstates"
BM_DIR = ASSETS / "models/block"
IM_DIR = ASSETS / "models/item"

ART_OUT = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\astral_cavern_previews")
BUILD_OUT = ROOT / "build/astral_cavern_previews"

for d in (TEX_BLOCK, TEX_PART, PART_DIR, BS_DIR, BM_DIR, IM_DIR, ART_OUT, BUILD_OUT):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_rgb(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return (clamp(lerp(c1[0], c2[0], t)),
            clamp(lerp(c1[1], c2[1], t)),
            clamp(lerp(c1[2], c2[2], t)))


def save_anim(name, frames, frametime=2, interpolate=True):
    w, h = frames[0].size
    sheet = Image.new("RGBA", (w, h * len(frames)), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        sheet.paste(f, (0, i * h))
    sheet.save(TEX_BLOCK / f"{name}.png")
    meta = {"animation": {"frametime": frametime, "interpolate": interpolate}}
    (TEX_BLOCK / f"{name}.png.mcmeta").write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")


def write_json(path, obj):
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def periodic_noise(x, y, phase, seed=0.0):
    ax = x * math.tau / 16.0
    ay = y * math.tau / 16.0
    return (
        0.50 * math.sin(ax + phase + seed) * math.cos(ay - phase * 0.5)
        + 0.30 * math.sin(2.0 * ax - ay + phase + seed * 1.7)
        + 0.20 * math.cos(ax + 2.0 * ay - 2.0 * phase + seed * 0.6)
    )


def gen_astral_voidstone():
    """32-frame 16x16 seamless drifting multi-layer stars on textured obsidian-indigo rock."""
    rng = random.Random(101)
    rock = [[rng.random() for _ in range(16)] for _ in range(16)]
    # Two parallax star layers (speeds are integer wraps over 32 frames so seamless!)
    stars = []
    palette = [
        (255, 255, 255),
        (170, 232, 255),
        (255, 226, 148),
        (218, 176, 255),
    ]
    for i in range(18):
        stars.append({
            "x": rng.randrange(16),
            "y": rng.randrange(16),
            "dx": 1 if i % 3 == 0 else (-1 if i % 5 == 0 else 0),
            "dy": 1 if i % 2 == 0 else 0,
            "freq": 1 + (i % 3),
            "phase": rng.random() * math.tau,
            "col": palette[i % len(palette)],
            "bright": 0.72 + rng.random() * 0.28,
        })

    frames = []
    total = 32
    for f in range(total):
        t = f / total
        ph = t * math.tau
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
        px = im.load()
        for y in range(16):
            for x in range(16):
                neb = 0.5 + 0.5 * periodic_noise(x, y, ph, seed=0.4)
                grit = rock[y][x]
                # Deep obsidian-indigo base with subtle violet/cyan nebula shimmer
                base = lerp_rgb((10, 12, 28), (22, 25, 58), grit * 0.7 + neb * 0.3)
                if neb > 0.62:
                    neb_col = lerp_rgb((46, 28, 92), (24, 62, 108), (math.sin(x * 0.4 + ph) * 0.5 + 0.5))
                    base = lerp_rgb(base, neb_col, (neb - 0.62) * 1.4)
                # Subtle carved stone crack shadows
                if (x + y * 3) % 11 == 0 and grit < 0.35:
                    base = lerp_rgb(base, (5, 6, 15), 0.6)
                px[x, y] = base + (255,)

        # Drifting twinkling stars
        for s in stars:
            sx = (s["x"] + int(round(s["dx"] * t * 16))) % 16
            sy = (s["y"] + int(round(s["dy"] * t * 16))) % 16
            twinkle = (0.5 + 0.5 * math.sin(ph * s["freq"] + s["phase"])) ** 1.6
            alpha = s["bright"] * twinkle
            if alpha > 0.14:
                cur = px[sx, sy][:3]
                px[sx, sy] = lerp_rgb(cur, s["col"], min(1.0, alpha * 1.15)) + (255,)
                # Soft cross halo on peak twinkle
                if alpha > 0.72:
                    for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        nx, ny = (sx + ox) % 16, (sy + oy) % 16
                        px[nx, ny] = lerp_rgb(px[nx, ny][:3], s["col"], (alpha - 0.55) * 0.55) + (255,)
        frames.append(im)
    save_anim("astral_voidstone", frames, frametime=2, interpolate=True)
    return frames


def gen_starflow_stone():
    """32-frame 16x16 luminous creeping stardust rivers & pulsing constellation veins."""
    rng = random.Random(202)
    rock = [[rng.random() for _ in range(16)] for _ in range(16)]
    frames = []
    total = 32
    for f in range(total):
        t = f / total
        ph = t * math.tau
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
        px = im.load()
        for y in range(16):
            for x in range(16):
                grit = rock[y][x]
                base = lerp_rgb((12, 13, 34), (28, 24, 62), grit * 0.65)
                # Flowing diagonal river ribbon
                river_d = abs(math.sin((x + y * 0.65) * math.tau / 16.0 - ph * 1.0 + 0.55 * math.sin(y * math.tau / 16.0 + ph)))
                river_d2 = abs(math.cos((x * 0.8 - y * 1.1) * math.tau / 16.0 + ph * 1.0))
                flow = max(0.0, 1.0 - river_d * 3.1)
                flow2 = max(0.0, 1.0 - river_d2 * 4.2) * 0.72
                energy = min(1.0, flow + flow2)
                if energy > 0.08:
                    shimmer = 0.5 + 0.5 * math.sin(x * 0.7 - y * 0.9 - ph * 2.0)
                    vein_col = lerp_rgb((78, 56, 185), (72, 224, 255), shimmer)
                    if energy > 0.72:
                        vein_col = lerp_rgb(vein_col, (255, 244, 198), (energy - 0.72) * 2.6)
                    base = lerp_rgb(base, vein_col, min(1.0, energy * 1.05))
                # Sparkling constellation nodes traveling along rivers
                if energy > 0.65 and ((x * 7 + y * 13 + f) % 19 == 0):
                    base = lerp_rgb(base, (255, 255, 255), 0.9)
                px[x, y] = base + (255,)
        frames.append(im)
    save_anim("starflow_stone", frames, frametime=2, interpolate=True)
    return frames


def gen_nebula_crystal():
    """16-frame 16x16 translucent faceted galaxy crystal block."""
    frames = []
    total = 16
    for f in range(total):
        ph = (f / total) * math.tau
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = im.load()
        for y in range(16):
            for x in range(16):
                n1 = 0.5 + 0.5 * periodic_noise(x, y, ph, seed=1.3)
                n2 = 0.5 + 0.5 * periodic_noise(x + 5, y - 3, -ph, seed=2.8)
                col = lerp_rgb((56, 28, 128), (44, 188, 238), n1)
                col = lerp_rgb(col, (214, 92, 235), n2 * 0.65)
                if n1 * n2 > 0.58:
                    col = lerp_rgb(col, (255, 232, 162), (n1 * n2 - 0.58) * 2.0)
                # Specular crystal frame & diagonal facet sheen
                border = (x == 0 or y == 0 or x == 15 or y == 15)
                bevel = (x == 1 or y == 1 or x == 14 or y == 14)
                diag = (abs(x - y) == 3 or abs(x + y - 15) == 4)
                alpha = 205
                if border:
                    col = lerp_rgb(col, (190, 242, 255), 0.65)
                    alpha = 242
                elif bevel:
                    col = lerp_rgb(col, (132, 206, 255), 0.35)
                    alpha = 222
                elif diag:
                    col = lerp_rgb(col, (255, 255, 255), 0.25)
                    alpha = 228
                # Twinkling trapped star pips
                if ((x * 5 + y * 9) % 17 == 0) and (math.sin(ph + x + y) > 0.35):
                    col = (255, 252, 242)
                    alpha = 250
                px[x, y] = col + (alpha,)
        frames.append(im)
    save_anim("nebula_crystal_block", frames, frametime=3, interpolate=True)
    return frames


def gen_stardust_moss(void_frames):
    """16-frame 16x16 velvety indigo moss top + draping side over voidstone."""
    rng = random.Random(303)
    tuft = [[rng.random() for _ in range(16)] for _ in range(16)]
    top_frames, side_frames = [], []
    total = 16
    for f in range(total):
        ph = (f / total) * math.tau
        top = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
        tpx = top.load()
        for y in range(16):
            for x in range(16):
                pulse = 0.5 + 0.5 * periodic_noise(x, y, ph, seed=4.1)
                g = tuft[y][x]
                c = lerp_rgb((18, 28, 62), (42, 68, 128), g * 0.55 + pulse * 0.45)
                if pulse > 0.66:
                    c = lerp_rgb(c, (130, 232, 255), (pulse - 0.66) * 1.9)
                if ((x * 11 + y * 7) % 13 == 0):
                    tw = 0.5 + 0.5 * math.sin(ph * 2.0 + x * 0.9 + y * 1.1)
                    if tw > 0.55:
                        c = lerp_rgb(c, (255, 240, 178), (tw - 0.55) * 2.1)
                tpx[x, y] = c + (255,)
        top_frames.append(top)

        side = void_frames[(f * 2) % len(void_frames)].copy()
        spx = side.load()
        for x in range(16):
            drop = 2 + int(round(1.6 + 1.4 * math.sin(x * 1.15 + 0.4)))
            for y in range(min(7, drop)):
                pulse = 0.5 + 0.5 * math.sin(ph + x * 0.7 - y * 0.6)
                c = lerp_rgb((22, 34, 72), (56, 94, 158), pulse * 0.7 + tuft[y][x] * 0.3)
                if y == drop - 1 and (x % 3 == 0):
                    c = lerp_rgb(c, (186, 244, 255), 0.7 + 0.25 * pulse)
                spx[x, y] = c + (255,)
        side_frames.append(side)

    save_anim("stardust_moss_top", top_frames, frametime=3, interpolate=True)
    save_anim("stardust_moss_side", side_frames, frametime=3, interpolate=True)
    return top_frames, side_frames


def gen_star_rift():
    """Cutout ornate gilded-indigo frame for parallax endGateway renderer + filled item texture."""
    frame_list, item_list = [], []
    total = 16
    for f in range(total):
        ph = (f / total) * math.tau
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = im.load()
        for y in range(16):
            for x in range(16):
                outer = (x == 0 or y == 0 or x == 15 or y == 15)
                inner = (x == 1 or y == 1 or x == 14 or y == 14)
                corner = (x <= 2 or x >= 13) and (y <= 2 or y >= 13)
                if not (outer or inner or corner):
                    continue
                shimmer = 0.5 + 0.5 * math.sin(ph + (x + y) * 0.45)
                if outer:
                    c = lerp_rgb((18, 16, 38), (44, 38, 86), shimmer)
                elif corner:
                    c = lerp_rgb((196, 158, 72), (255, 232, 146), shimmer)
                else:
                    c = lerp_rgb((76, 142, 224), (178, 132, 255), shimmer)
                px[x, y] = c + (255,)
        frame_list.append(im)

        # Item preview texture: deep-cosmos swirling starfield inside the ornate frame
        it = Image.new("RGBA", (16, 16), (4, 5, 16, 255))
        ipx = it.load()
        for y in range(16):
            for x in range(16):
                n = 0.5 + 0.5 * periodic_noise(x, y, ph, seed=5.5)
                c = lerp_rgb((4, 5, 18), (34, 24, 78), n)
                if n > 0.60:
                    c = lerp_rgb(c, (48, 198, 236), (n - 0.60) * 1.6)
                if ((x * 7 + y * 11 + f) % 13 == 0):
                    c = (255, 252, 242)
                elif ((x * 3 + y * 5) % 19 == 0):
                    c = lerp_rgb(c, (255, 226, 142), 0.85)
                ipx[x, y] = c + (255,)
        it.alpha_composite(im)
        item_list.append(it)

    save_anim("star_rift_frame", frame_list, frametime=3, interpolate=True)
    save_anim("star_rift_item", item_list, frametime=3, interpolate=True)
    return frame_list, item_list


def gen_starlight_cluster():
    """16-frame 16x16 faceted glowing cyan-gold-ivory crystal shards."""
    frames = []
    total = 16
    for f in range(total):
        ph = (f / total) * math.tau
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
        px = im.load()
        for y in range(16):
            for x in range(16):
                grad = 1.0 - y / 15.0
                wave = 0.5 + 0.5 * math.sin(ph - y * 0.55 + x * 0.35)
                c = lerp_rgb((36, 48, 134), (92, 224, 255), grad * 0.65 + wave * 0.35)
                if grad > 0.62:
                    c = lerp_rgb(c, (255, 244, 200), (grad - 0.62) * 2.1)
                if (x + y) % 5 == 0:
                    c = lerp_rgb(c, (255, 255, 255), 0.25 * wave)
                if y >= 13:
                    c = lerp_rgb(c, (22, 20, 52), 0.55)
                px[x, y] = c + (255,)
        frames.append(im)
    save_anim("starlight_cluster", frames, frametime=2, interpolate=True)
    return frames


def gen_celestial_orb():
    """16-frame 16x16 glowing star core + gilded orbital ring texture."""
    cores, rings = [], []
    total = 16
    for f in range(total):
        ph = (f / total) * math.tau
        core = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
        cpx = core.load()
        ring = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
        rpx = ring.load()
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 7.5, y - 7.5) / 10.6
                pulse = 0.5 + 0.5 * math.sin(ph * 2.0 - d * 3.0)
                c = lerp_rgb((255, 255, 248), (255, 214, 108), min(1.0, d * 1.1))
                c = lerp_rgb(c, (108, 224, 255), max(0.0, (d - 0.45) * 1.35))
                c = lerp_rgb(c, (255, 255, 255), 0.25 * pulse)
                cpx[x, y] = c + (255,)

                shimmer = 0.5 + 0.5 * math.sin(ph + x * 0.6 + y * 0.4)
                rc = lerp_rgb((178, 134, 52), (255, 232, 146), shimmer)
                if (x + f) % 7 == 0 and (y % 4 == 1):
                    rc = lerp_rgb(rc, (176, 242, 255), 0.75)
                rpx[x, y] = rc + (255,)
        cores.append(core)
        rings.append(ring)
    save_anim("celestial_orb_core", cores, frametime=2, interpolate=True)
    save_anim("celestial_orb_ring", rings, frametime=2, interpolate=True)
    return cores, rings


def gen_stardust_vine():
    """16-frame 16x16 hanging luminous star beads & radiant 4-point tip pendant."""
    mids, tips = [], []
    total = 16
    for f in range(total):
        ph = (f / total) * math.tau
        mid = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        mpx = mid.load()
        for y in range(16):
            cx = 7 + int(round(math.sin(y * 0.45 + 0.3) * 1.0))
            mpx[cx, y] = (104, 126, 224, 220)
            if cx + 1 < 16:
                mpx[cx + 1, y] = (64, 72, 168, 155)
            # Descending star beads along the vine
            bead_phase = ((y - f) % 16)
            if bead_phase in (2, 9):
                col = (255, 238, 174, 255) if bead_phase == 2 else (142, 236, 255, 255)
                mpx[cx, y] = col
                for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    nx, ny = cx + ox, y + oy
                    if 0 <= nx < 16 and 0 <= ny < 16:
                        mpx[nx, ny] = (col[0], col[1], col[2], 145)
            # Secondary wispy side strand
            if y % 3 != 0:
                sx = 11 if y < 8 else 4
                tw = 0.5 + 0.5 * math.sin(ph + y * 0.9)
                mpx[sx, y] = (168, 198, 255, int(110 + 120 * tw))
        mids.append(mid)

        tip = mid.copy()
        d = ImageDraw.Draw(tip, "RGBA")
        # Clear below pendant center so it ends gracefully
        for y in range(12, 16):
            for x in range(16):
                tip.putpixel((x, y), (0, 0, 0, 0))
        pulse = 0.5 + 0.5 * math.sin(ph * 2.0)
        glow_a = int(125 + 95 * pulse)
        d.ellipse([4, 5, 11, 12], fill=(120, 226, 255, glow_a // 2))
        # Crisp 4-point star pendant
        sc = (255, 246, 204, 255)
        d.polygon([(8, 3), (9, 7), (13, 8), (9, 9), (8, 13), (7, 9), (3, 8), (7, 7)], fill=sc)
        tip.putpixel((8, 8), (255, 255, 255, 255))
        tips.append(tip)

    save_anim("stardust_vine", mids, frametime=2, interpolate=True)
    save_anim("stardust_vine_tip", tips, frametime=2, interpolate=True)
    return mids, tips


def gen_particles():
    """4 crisp 16x16 twinkling 4-point / 8-point starlight particle sprites."""
    for idx in range(4):
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(im, "RGBA")
        r_outer = [4, 6, 7, 5][idx]
        r_inner = [1, 2, 2, 1][idx]
        cx, cy = 8, 8
        d.ellipse([cx - r_outer, cy - r_outer, cx + r_outer, cy + r_outer], fill=(255, 255, 255, 65))
        pts = [
            (cx, cy - r_outer), (cx + r_inner, cy - r_inner),
            (cx + r_outer, cy), (cx + r_inner, cy + r_inner),
            (cx, cy + r_outer), (cx - r_inner, cy + r_inner),
            (cx - r_outer, cy), (cx - r_inner, cy - r_inner),
        ]
        d.polygon(pts, fill=(255, 255, 255, 250))
        if idx == 2:
            d.line([(cx - 4, cy - 4), (cx + 4, cy + 4)], fill=(255, 255, 255, 190), width=1)
            d.line([(cx - 4, cy + 4), (cx + 4, cy - 4)], fill=(255, 255, 255, 190), width=1)
        im.save(TEX_PART / f"astral_star_{idx}.png")

    write_json(PART_DIR / "astral_star.json", {
        "textures": [
            "solarion:astral_star_0",
            "solarion:astral_star_1",
            "solarion:astral_star_2",
            "solarion:astral_star_3",
        ]
    })


def gen_models_and_blockstates():
    # Simple full cubes
    for name in ("astral_voidstone", "starflow_stone", "nebula_crystal_block"):
        write_json(BM_DIR / f"{name}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"solarion:block/{name}"}
        })
        write_json(BS_DIR / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
        write_json(IM_DIR / f"{name}.json", {"parent": f"solarion:block/{name}"})

    # stardust_moss (cube_bottom_top)
    write_json(BM_DIR / "stardust_moss.json", {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "top": "solarion:block/stardust_moss_top",
            "side": "solarion:block/stardust_moss_side",
            "bottom": "solarion:block/astral_voidstone",
        }
    })
    write_json(BS_DIR / "stardust_moss.json", {"variants": {"": {"model": "solarion:block/stardust_moss"}}})
    write_json(IM_DIR / "stardust_moss.json", {"parent": "solarion:block/stardust_moss"})

    # star_rift_block (cutout hollow frame + full starfield item)
    write_json(BM_DIR / "star_rift_block.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "solarion:block/star_rift_frame"}
    })
    write_json(BM_DIR / "star_rift_item.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "solarion:block/star_rift_item"}
    })
    write_json(BS_DIR / "star_rift_block.json", {"variants": {"": {"model": "solarion:block/star_rift_block"}}})
    write_json(IM_DIR / "star_rift_block.json", {"parent": "solarion:block/star_rift_item"})

    # starlight_cluster (sculpted 5-shard 3D cluster, 6-direction blockstate)
    cluster_tex = {"c": "solarion:block/starlight_cluster", "particle": "solarion:block/starlight_cluster"}
    cluster_faces = {f: {"texture": "#c"} for f in ("north", "south", "east", "west", "up", "down")}
    write_json(BM_DIR / "starlight_cluster.json", {
        "textures": cluster_tex,
        "elements": [
            {"from": [5, 0, 5], "to": [11, 2, 11], "faces": cluster_faces},
            {"from": [6.5, 1, 6.5], "to": [9.5, 12.5, 9.5], "faces": cluster_faces},
            {"from": [4.2, 1, 6.0], "to": [6.7, 9.0, 8.5],
             "rotation": {"origin": [5.5, 1, 7.2], "axis": "z", "angle": 22.5}, "faces": cluster_faces},
            {"from": [9.3, 1, 7.2], "to": [11.8, 8.4, 9.7],
             "rotation": {"origin": [10.5, 1, 8.4], "axis": "z", "angle": -22.5}, "faces": cluster_faces},
            {"from": [7.0, 1, 4.0], "to": [9.2, 7.8, 6.2],
             "rotation": {"origin": [8.0, 1, 5.1], "axis": "x", "angle": -22.5}, "faces": cluster_faces},
            {"from": [6.6, 1, 9.8], "to": [8.9, 7.2, 12.1],
             "rotation": {"origin": [7.7, 1, 10.9], "axis": "x", "angle": 22.5}, "faces": cluster_faces},
        ],
        "display": {
            "gui": {"rotation": [28, 45, 0], "translation": [0, 1.5, 0], "scale": [0.82, 0.82, 0.82]},
            "ground": {"translation": [0, 2, 0], "scale": [0.45, 0.45, 0.45]},
            "thirdperson_righthand": {"rotation": [45, 45, 0], "scale": [0.45, 0.45, 0.45]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.55, 0.55, 0.55]},
        }
    })
    write_json(BS_DIR / "starlight_cluster.json", {
        "variants": {
            "facing=up": {"model": "solarion:block/starlight_cluster"},
            "facing=down": {"model": "solarion:block/starlight_cluster", "x": 180},
            "facing=north": {"model": "solarion:block/starlight_cluster", "x": 90},
            "facing=south": {"model": "solarion:block/starlight_cluster", "x": 90, "y": 180},
            "facing=east": {"model": "solarion:block/starlight_cluster", "x": 90, "y": 90},
            "facing=west": {"model": "solarion:block/starlight_cluster", "x": 90, "y": 270},
        }
    })
    write_json(IM_DIR / "starlight_cluster.json", {"parent": "solarion:block/starlight_cluster"})

    # celestial_orb_block (floating glowing core + 2 crossed angled gilded orbital rings)
    orb_faces_core = {f: {"texture": "#core"} for f in ("north", "south", "east", "west", "up", "down")}
    orb_faces_ring = {f: {"texture": "#ring"} for f in ("north", "south", "east", "west", "up", "down")}
    write_json(BM_DIR / "celestial_orb_block.json", {
        "textures": {
            "core": "solarion:block/celestial_orb_core",
            "ring": "solarion:block/celestial_orb_ring",
            "particle": "solarion:block/celestial_orb_core",
        },
        "elements": [
            # Glowing central star core
            {"from": [5.5, 5.5, 5.5], "to": [10.5, 10.5, 10.5], "faces": orb_faces_core},
            # Outer horizontal tilted astrolabe ring
            {"from": [2, 7.5, 2], "to": [14, 8.5, 3.2], "rotation": {"origin": [8, 8, 8], "axis": "z", "angle": 22.5}, "faces": orb_faces_ring},
            {"from": [2, 7.5, 12.8], "to": [14, 8.5, 14], "rotation": {"origin": [8, 8, 8], "axis": "z", "angle": 22.5}, "faces": orb_faces_ring},
            {"from": [2, 7.5, 3.2], "to": [3.2, 8.5, 12.8], "rotation": {"origin": [8, 8, 8], "axis": "z", "angle": 22.5}, "faces": orb_faces_ring},
            {"from": [12.8, 7.5, 3.2], "to": [14, 8.5, 12.8], "rotation": {"origin": [8, 8, 8], "axis": "z", "angle": 22.5}, "faces": orb_faces_ring},
            # Second perpendicular orbital ring
            {"from": [7.5, 2.5, 2.5], "to": [8.5, 3.7, 13.5], "rotation": {"origin": [8, 8, 8], "axis": "x", "angle": 22.5}, "faces": orb_faces_ring},
            {"from": [7.5, 12.3, 2.5], "to": [8.5, 13.5, 13.5], "rotation": {"origin": [8, 8, 8], "axis": "x", "angle": 22.5}, "faces": orb_faces_ring},
            {"from": [7.5, 3.7, 2.5], "to": [8.5, 12.3, 3.7], "rotation": {"origin": [8, 8, 8], "axis": "x", "angle": 22.5}, "faces": orb_faces_ring},
            {"from": [7.5, 3.7, 12.3], "to": [8.5, 12.3, 13.5], "rotation": {"origin": [8, 8, 8], "axis": "x", "angle": 22.5}, "faces": orb_faces_ring},
        ],
        "display": {
            "gui": {"rotation": [28, 45, 0], "scale": [0.85, 0.85, 0.85]},
            "ground": {"translation": [0, 3, 0], "scale": [0.45, 0.45, 0.45]},
            "thirdperson_righthand": {"rotation": [45, 45, 0], "scale": [0.45, 0.45, 0.45]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.55, 0.55, 0.55]},
        }
    })
    write_json(BS_DIR / "celestial_orb_block.json", {"variants": {"": {"model": "solarion:block/celestial_orb_block"}}})
    write_json(IM_DIR / "celestial_orb_block.json", {"parent": "solarion:block/celestial_orb_block"})

    # stardust_vine (cross plant model for body and tip + 2D item icon)
    write_json(BM_DIR / "stardust_vine.json", {
        "parent": "minecraft:block/cross",
        "textures": {"cross": "solarion:block/stardust_vine"}
    })
    write_json(BM_DIR / "stardust_vine_tip.json", {
        "parent": "minecraft:block/cross",
        "textures": {"cross": "solarion:block/stardust_vine_tip"}
    })
    write_json(BS_DIR / "stardust_vine.json", {
        "variants": {
            "tip=false": {"model": "solarion:block/stardust_vine"},
            "tip=true": {"model": "solarion:block/stardust_vine_tip"},
        }
    })
    write_json(IM_DIR / "stardust_vine.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:block/stardust_vine_tip"}
    })


def load_font(sz):
    for p in [r"C:\Windows\Fonts\meiryo.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\YuGothM.ttc"]:
        if Path(p).exists():
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()


def draw_iso_cube(d, cx, cy, s, top_im, left_im, right_im):
    def sample_face(im, pts, shade):
        # Simple pixelated quad warp via 16x16 polygons
        p0, p1, p2, p3 = pts
        for u in range(16):
            u0, u1 = u / 16.0, (u + 1) / 16.0
            for v in range(16):
                v0, v1 = v / 16.0, (v + 1) / 16.0
                r, g, b, a = im.getpixel((u, v))
                if a < 10:
                    continue
                col = (int(r * shade), int(g * shade), int(b * shade), a)

                def bilerp(uu, vv):
                    ax = lerp(p0[0], p1[0], uu)
                    ay = lerp(p0[1], p1[1], uu)
                    bx = lerp(p3[0], p2[0], uu)
                    by = lerp(p3[1], p2[1], uu)
                    return (lerp(ax, bx, vv), lerp(ay, by, vv))

                d.polygon([bilerp(u0, v0), bilerp(u1, v0), bilerp(u1, v1), bilerp(u0, v1)], fill=col)

    hw = s * 0.866
    hh = s * 0.5
    top = (cx, cy - s)
    left = (cx - hw, cy - hh)
    right = (cx + hw, cy - hh)
    mid = (cx, cy)
    bleft = (cx - hw, cy + hh)
    bright = (cx + hw, cy + hh)
    bot = (cx, cy + s)
    sample_face(top_im, [top, right, mid, left], 1.0)
    sample_face(left_im, [left, mid, bot, bleft], 0.86)
    sample_face(right_im, [mid, right, bright, bot], 0.72)


def make_previews(void_f, flow_f, neb_f, moss_top, moss_side, rift_f, rift_item, clust_f, orb_core, orb_ring, vine_m, vine_t):
    f_t, f_l, f_s = load_font(22), load_font(15), load_font(13)

    # 1. Blocks & animation strips showcase
    sheet = Image.new("RGBA", (1320, 740), (10, 12, 26, 255))
    d = ImageDraw.Draw(sheet, "RGBA")
    d.text((24, 14), "星海の洞窟 (solarion:astral_cavern) — 実験ブロック・アニメーション・立体構成", font=f_t, fill=(224, 238, 255, 255))

    rows = [
        ("astral_voidstone / 星淵岩", "32f 流星・点滅 (光量5)", void_f, [0, 8, 16, 24]),
        ("starflow_stone / 星流の壁石", "32f 星屑の脈流 (光量9)", flow_f, [0, 8, 16, 24]),
        ("nebula_crystal_block / 星雲晶", "16f 透過星雲結晶 (光量12)", neb_f, [0, 4, 8, 12]),
        ("stardust_moss / 星屑の苔石", "16f 呼吸する星光苔 (光量6)", moss_top, [0, 4, 8, 12]),
        ("star_rift_block / 星窓の虚空", "実時間視差EndGateway (光量14)", rift_item, [0, 4, 8, 12]),
        ("starlight_cluster / 星明りの結晶", "6方向3D多結晶 (光量14)", clust_f, [0, 4, 8, 12]),
        ("celestial_orb_block / 浮遊星核", "二重金環アストロラーベ (光量15)", orb_core, [0, 4, 8, 12]),
        ("stardust_vine / 星屑の垂れ糸", "垂れ下がる星粒・先端星 (光量10)", vine_t, [0, 4, 8, 12]),
    ]
    for i, (title, sub, frames, idxs) in enumerate(rows):
        col = i // 4
        row = i % 4
        px = 24 + col * 642
        py = 62 + row * 164
        d.rounded_rectangle([px, py, px + 622, py + 148], radius=8, fill=(18, 22, 44, 255), outline=(88, 118, 200, 180), width=2)
        d.text((px + 14, py + 8), title, font=f_l, fill=(238, 246, 255, 255))
        d.text((px + 14, py + 28), sub, font=f_s, fill=(154, 198, 248, 255))
        for k, fi in enumerate(idxs):
            fr = frames[fi % len(frames)].resize((72, 72), Image.Resampling.NEAREST)
            bx = px + 14 + k * 82
            by = py + 58
            d.rectangle([bx - 2, by - 2, bx + 74, by + 74], fill=(6, 7, 18, 255), outline=(66, 86, 148, 180))
            sheet.alpha_composite(fr, (bx, by))
            d.text((bx + 2, by + 74), f"f{fi}", font=f_s, fill=(140, 162, 206, 255))
        # Right-side isometric / stylized preview
        icx, icy = px + 516, py + 88
        if i == 0:
            draw_iso_cube(d, icx, icy, 42, void_f[4], void_f[4], void_f[4])
        elif i == 1:
            draw_iso_cube(d, icx, icy, 42, flow_f[4], flow_f[4], flow_f[4])
        elif i == 2:
            draw_iso_cube(d, icx, icy, 42, neb_f[2], neb_f[2], neb_f[2])
        elif i == 3:
            draw_iso_cube(d, icx, icy, 42, moss_top[2], moss_side[2], moss_side[2])
        elif i == 4:
            draw_iso_cube(d, icx, icy, 42, rift_item[2], rift_item[2], rift_item[2])
        elif i == 5:
            # Stylized multi-shard 3D crystal silhouette
            d.polygon([(icx, icy - 44), (icx + 12, icy + 12), (icx, icy + 26), (icx - 12, icy + 12)], fill=(116, 232, 255, 255), outline=(255, 252, 232, 255))
            d.polygon([(icx - 24, icy - 26), (icx - 6, icy + 18), (icx - 20, icy + 26)], fill=(76, 176, 238, 240), outline=(204, 244, 255, 240))
            d.polygon([(icx + 26, icy - 22), (icx + 22, icy + 26), (icx + 8, icy + 18)], fill=(168, 128, 248, 240), outline=(244, 224, 255, 240))
            d.polygon([(icx - 24, icy + 24), (icx + 24, icy + 24), (icx, icy + 38)], fill=(38, 42, 92, 255))
        elif i == 6:
            # Stylized orb + 2 orbital gold rings
            d.arc([icx - 44, icy - 20, icx + 44, icy + 20], 0, 360, fill=(246, 206, 98, 255), width=5)
            d.ellipse([icx - 18, icy - 18, icx + 18, icy + 18], fill=(255, 246, 198, 255), outline=(112, 228, 255, 255), width=3)
            d.arc([icx - 18, icy - 42, icx + 18, icy + 42], 0, 360, fill=(255, 226, 138, 245), width=4)
        elif i == 7:
            mid_big = vine_m[2].resize((48, 48), Image.Resampling.NEAREST)
            tip_big = vine_t[2].resize((48, 48), Image.Resampling.NEAREST)
            sheet.alpha_composite(mid_big, (icx - 24, icy - 44))
            sheet.alpha_composite(tip_big, (icx - 24, icy + 4))

    sheet.save(ART_OUT / "astral_cavern_blocks_preview.png")
    sheet.save(BUILD_OUT / "astral_cavern_blocks_preview.png")

    # 2. Atmospheric cavern scene mockup
    sw, sh = 1120, 620
    scene = Image.new("RGBA", (sw, sh), (6, 7, 20, 255))
    sd = ImageDraw.Draw(scene, "RGBA")
    for y in range(sh):
        t = y / sh
        sd.line([(0, y), (sw, y)], fill=(int(8 + 14 * t), int(10 + 16 * t), int(28 + 38 * t), 255))

    rng = random.Random(777)
    bs = 44  # tile display size
    cols, rws = sw // bs + 1, sh // bs + 1
    for r in range(rws):
        for c in range(cols):
            dx = (c - cols * 0.5) / (cols * 0.44)
            dy = (r - rws * 0.48) / (rws * 0.40)
            dist = dx * dx + dy * dy + 0.14 * math.sin(c * 0.9 + r * 0.5)
            x0, y0 = c * bs, r * bs
            if dist > 0.92:
                # Cavern rock walls/ceiling/floor
                if r > rws * 0.72 and dist < 1.32:
                    tile = moss_top[(c + r) % len(moss_top)]
                elif (math.sin(c * 0.6 + r * 0.45) > 0.55):
                    tile = flow_f[(c * 3 + r) % len(flow_f)]
                elif rng.random() < 0.08:
                    tile = neb_f[(c + r) % len(neb_f)]
                elif rng.random() < 0.08:
                    tile = rift_item[(c + r) % len(rift_item)]
                else:
                    tile = void_f[(c * 5 + r * 3) % len(void_f)]
                scene.alpha_composite(tile.resize((bs, bs), Image.Resampling.NEAREST), (x0, y0))

    # Hanging stardust vines from ceiling
    for c in (6, 9, 13, 16, 19):
        top_r = 3 if c in (9, 13, 16) else 4
        length = rng.randint(2, 5)
        for k in range(length):
            tile = vine_t[k % len(vine_t)] if k == length - 1 else vine_m[k % len(vine_m)]
            scene.alpha_composite(tile.resize((bs, bs), Image.Resampling.NEAREST), (c * bs, (top_r + k) * bs))

    # Star-mirror pool at bottom center
    for c in range(9, 17):
        x0 = c * bs
        y0 = 11 * bs
        tile = rift_item[c % len(rift_item)] if 10 <= c <= 15 else neb_f[c % len(neb_f)]
        scene.alpha_composite(tile.resize((bs, bs), Image.Resampling.NEAREST), (x0, y0))
        sd.rectangle([x0, y0 - 12, x0 + bs, y0 + 2], fill=(42, 74, 178, 128))

    # Floating celestial ring + central orb
    ox, oy = int(sw * 0.5), int(sh * 0.47)
    for ang_deg in range(0, 360, 45):
        ang = math.radians(ang_deg)
        rx = int(ox + math.cos(ang) * 116)
        ry = int(oy + math.sin(ang) * 86)
        tile = flow_f[0] if ang_deg % 90 == 0 else neb_f[0]
        scene.alpha_composite(tile.resize((36, 36), Image.Resampling.NEAREST), (rx - 18, ry - 18))
    # Central glowing orb glow (alpha-composited overlay so it stays soft & translucent!)
    glow = Image.new("RGBA", (sw, sh), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow, "RGBA")
    for rad, alp in ((94, 28), (64, 48), (40, 72)):
        gd.ellipse([ox - rad, oy - rad, ox + rad, oy + rad], fill=(162, 224, 255, alp))
    scene.alpha_composite(glow)
    sd = ImageDraw.Draw(scene, "RGBA")
    sd.arc([ox - 46, oy - 18, ox + 46, oy + 18], 0, 360, fill=(255, 214, 108, 255), width=5)
    sd.arc([ox - 20, oy - 44, ox + 20, oy + 44], 0, 360, fill=(255, 236, 152, 240), width=4)
    sd.ellipse([ox - 19, oy - 19, ox + 19, oy + 19], fill=(255, 252, 224, 255), outline=(112, 230, 255, 255), width=3)

    # Drifting twinkling astral_star particles across cavern air
    star_cols = [(255, 255, 255, 235), (255, 232, 148, 230), (138, 232, 255, 230), (218, 174, 255, 225)]
    for _ in range(52):
        sx = rng.randint(80, sw - 80)
        sy = rng.randint(60, sh - 80)
        r = rng.choice((3, 4, 6, 8))
        sc = rng.choice(star_cols)
        sd.polygon([(sx, sy - r), (sx + 1, sy - 1), (sx + r, sy), (sx + 1, sy + 1),
                    (sx, sy + r), (sx - 1, sy + 1), (sx - r, sy), (sx - 1, sy - 1)], fill=sc)

    title_overlay = Image.new("RGBA", (sw, sh), (0, 0, 0, 0))
    td = ImageDraw.Draw(title_overlay, "RGBA")
    td.rectangle([18, 14, 735, 56], fill=(8, 10, 28, 215), outline=(112, 146, 238, 200), width=2)
    td.text((30, 23), "星海の洞窟 (solarion:astral_cavern) — 情景イメージ（視差星窓・浮遊星環・星屑垂れ糸・星鏡池）", font=f_l, fill=(236, 244, 255, 255))
    scene.alpha_composite(title_overlay)

    scene.save(ART_OUT / "astral_cavern_scene_preview.png")
    scene.save(BUILD_OUT / "astral_cavern_scene_preview.png")


def main():
    void_f = gen_astral_voidstone()
    flow_f = gen_starflow_stone()
    neb_f = gen_nebula_crystal()
    moss_top, moss_side = gen_stardust_moss(void_f)
    rift_f, rift_item = gen_star_rift()
    clust_f = gen_starlight_cluster()
    orb_core, orb_ring = gen_celestial_orb()
    vine_m, vine_t = gen_stardust_vine()
    gen_particles()
    gen_models_and_blockstates()
    make_previews(void_f, flow_f, neb_f, moss_top, moss_side, rift_f, rift_item, clust_f, orb_core, orb_ring, vine_m, vine_t)
    print("Generated Astral Cavern assets and previews in", ART_OUT)


if __name__ == "__main__":
    main()
