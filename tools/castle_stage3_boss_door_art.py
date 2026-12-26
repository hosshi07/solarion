"""Generate high-craft 512x512 entity textures + emissive _glow.png maps for
Elisabeth's Castle Stage 3 (Part 1):
  - castle_great_door.png / castle_great_door_glow.png
  - elisabeth.png / elisabeth_glow.png

Run from anywhere: python solarion/tools/castle_stage3_boss_door_art.py
"""
from pathlib import Path
import math
import random
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
TEX_DIR = ROOT / "src/main/resources/assets/solarion/textures/entity"
TEX_DIR.mkdir(parents=True, exist_ok=True)


def clamp(v):
    return max(0, min(255, int(round(v))))


def rgba(r, g, b, a=255):
    return (clamp(r), clamp(g), clamp(b), clamp(a))


def lerp_c(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(clamp(c1[i] + (c2[i] - c1[i]) * t) for i in range(len(c1)))


def uv_faces(u, v, w, h, d):
    return {
        "top":    (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "right":  (u, v + d, d, h),
        "front":  (u + d, v + d, w, h),
        "left":   (u + d + w, v + d, d, h),
        "back":   (u + 2 * d + w, v + d, w, h),
    }


def check_no_overlap(name, boxes, size=512):
    used = {}
    for bname, (u, v, w, h, d) in boxes.items():
        rw, rh = 2 * (d + w), d + h
        assert u >= 0 and v >= 0 and u + rw <= size and v + rh <= size, (
            f"{name}.{bname} out of bounds: ({u},{v}) size ({rw},{rh}) > {size}"
        )
        for y in range(v, v + rh):
            for x in range(u, u + rw):
                if (x, y) in used:
                    raise AssertionError(f"{name}: UV overlap between {used[(x, y)]} and {bname} at ({x},{y})")
                used[(x, y)] = bname


def fill_stone(img, rect, base, dark, light, rng, bevel=True, plank_x=0):
    x0, y0, w, h = rect
    px = img.load()
    for dy in range(h):
        for dx in range(w):
            n = (rng.random() - 0.5) * 14
            t = 0.5 + n / 32.0
            # Vertical brushing / obsidian grain
            grain = math.sin(dx * 0.7 + dy * 0.11) * 0.08 + math.cos(dy * 0.43) * 0.05
            t = max(0.0, min(1.0, t + grain))
            c = lerp_c(dark, light, t)
            c = lerp_c(c, base, 0.35)
            if plank_x > 0 and dx % plank_x == 0:
                c = lerp_c(c, (6, 4, 10, 255), 0.72)
            if bevel:
                if dx == 0 or dy == 0:
                    c = lerp_c(c, light, 0.45)
                elif dx == w - 1 or dy == h - 1:
                    c = lerp_c(c, dark, 0.65)
            px[x0 + dx, y0 + dy] = c


def fill_gold(img, rect, rng, ornate=False):
    x0, y0, w, h = rect
    px = img.load()
    gold_d = (98, 60, 14, 255)
    gold_m = (196, 138, 38, 255)
    gold_l = (250, 214, 106, 255)
    for dy in range(h):
        for dx in range(w):
            sh = 0.5 + 0.32 * math.sin(dx * 0.5 + dy * 0.35) + (rng.random() - 0.5) * 0.12
            c = lerp_c(gold_d, gold_l, sh)
            c = lerp_c(c, gold_m, 0.35)
            if dx == 0 or dy == 0:
                c = lerp_c(c, gold_l, 0.55)
            elif dx == w - 1 or dy == h - 1:
                c = lerp_c(c, gold_d, 0.72)
            if ornate and w >= 5 and h >= 5 and (dx % 4 == 2 and dy % 4 == 2):
                c = lerp_c(c, (60, 32, 8, 255), 0.65)
            px[x0 + dx, y0 + dy] = c


def paint_box(img, spec, fn):
    for face, rect in uv_faces(*spec).items():
        if rect[2] > 0 and rect[3] > 0:
            fn(face, rect)


# ===========================================================================
# 1. CASTLE GREAT DOOR (512x512 + emissive _glow.png)
# ===========================================================================
def generate_great_door():
    rng = random.Random(3001)
    boxes = {
        "jamb":          (0, 0, 8, 144, 14),
        "jamb_gold":     (44, 0, 3, 144, 16),
        "lintel_out":    (82, 0, 18, 6, 16),
        "lintel_mid":    (82, 24, 18, 6, 16),
        "keystone":      (82, 48, 10, 12, 18),
        "spike":         (156, 24, 2, 10, 2),
        "threshold":     (156, 0, 144, 2, 14),
        "slab_outer":    (0, 184, 16, 144, 10),
        "slab_mid":      (52, 184, 16, 160, 10),
        "slab_inner":    (104, 184, 40, 176, 10),
        "stile":         (204, 184, 5, 176, 12),
        "rail_h":        (240, 184, 72, 8, 12),
        "hinge":         (240, 206, 26, 6, 14),
        "knocker_plate": (240, 228, 12, 14, 2),
        "knocker_ring":  (272, 228, 10, 10, 2),
        "emblem_wing_l": (240, 250, 30, 28, 2),
        "emblem_moon_l": (308, 250, 16, 32, 3),
        "emblem_wing_r": (350, 250, 30, 28, 2),
        "emblem_moon_r": (418, 250, 16, 32, 3),
        "lower_panel":   (0, 372, 26, 54, 12),
        "upper_panel":   (80, 372, 26, 24, 12),
        "astragal":      (460, 184, 4, 176, 14),
    }
    check_no_overlap("castle_great_door", boxes, 512)

    img = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    glow = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    dimg = ImageDraw.Draw(img)
    dglow = ImageDraw.Draw(glow)
    px = img.load()
    gpx = glow.load()

    obs_b = (26, 20, 34, 255)
    obs_d = (12, 9, 18, 255)
    obs_l = (52, 42, 66, 255)
    gold_b = (210, 152, 44, 255)
    gold_d = (98, 60, 14, 255)
    gold_l = (252, 220, 118, 255)
    crim_b = (118, 14, 30, 255)
    crim_d = (54, 6, 16, 255)
    crim_l = (186, 28, 52, 255)

    # Frame jamb pilasters (fluted obsidian with crimson rune inlay)
    paint_box(img, boxes["jamb"], lambda f, r: fill_stone(img, r, obs_b, obs_d, obs_l, rng))
    for f in ("front", "back"):
        x0, y0, w, h = uv_faces(*boxes["jamb"])[f]
        for y in range(y0 + 8, y0 + h - 8, 16):
            dimg.rectangle([x0 + 2, y, x0 + w - 3, y + 6], fill=gold_d, outline=gold_b)
            dimg.point((x0 + w // 2, y + 3), fill=(255, 64, 92, 255))
            dglow.rectangle([x0 + 3, y + 2, x0 + w - 4, y + 4], fill=(210, 32, 64, 255))

    paint_box(img, boxes["jamb_gold"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["lintel_out"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["lintel_mid"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["spike"], lambda f, r: fill_gold(img, r, rng))
    paint_box(img, boxes["threshold"], lambda f, r: fill_stone(img, r, obs_b, obs_d, obs_l, rng))

    # Glowing crimson keystone crown
    paint_box(img, boxes["keystone"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    for f in ("front", "back"):
        x0, y0, w, h = uv_faces(*boxes["keystone"])[f]
        dimg.polygon([(x0 + 5, y0 + 1), (x0 + 8, y0 + 6), (x0 + 5, y0 + 11), (x0 + 2, y0 + 6)],
                     fill=(220, 20, 52, 255), outline=(255, 224, 130, 255))
        dglow.polygon([(x0 + 5, y0 + 2), (x0 + 7, y0 + 6), (x0 + 5, y0 + 10), (x0 + 3, y0 + 6)],
                      fill=(255, 42, 76, 255))

    # Heavy obsidian-iron ribbed door slabs with dark rivets & carved Gothic arch tracery
    for key in ("slab_outer", "slab_mid", "slab_inner"):
        paint_box(img, boxes[key], lambda f, r: fill_stone(img, r, obs_b, obs_d, obs_l, rng, plank_x=8))
        for f in ("front", "back"):
            x0, y0, w, h = uv_faces(*boxes[key])[f]
            # Gold top edge border following pointed Gothic arch
            dimg.rectangle([x0, y0, x0 + w - 1, y0 + 3], fill=gold_b)
            dimg.rectangle([x0, y0 + 4, x0 + w - 1, y0 + 4], fill=gold_d)
            # Rivet rows along plank seams
            for ry in range(y0 + 12, y0 + h - 8, 22):
                for rx in range(x0 + 4, x0 + w - 2, 8):
                    dimg.rectangle([rx, ry, rx + 1, ry + 1], fill=gold_l)
                    px[rx, ry + 2] = obs_d

    # Gilded stiles, horizontal rails & central seam astragal
    paint_box(img, boxes["stile"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["rail_h"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["astragal"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    for f in ("front", "back"):
        x0, y0, w, h = uv_faces(*boxes["astragal"])[f]
        # Glowing vertical crimson rune seam down center astragal
        for y in range(y0 + 14, y0 + h - 14, 18):
            dglow.rectangle([x0 + 1, y, x0 + 2, y + 6], fill=(255, 36, 68, 255))
            dimg.rectangle([x0 + 1, y, x0 + 2, y + 6], fill=(224, 30, 62, 255))

    # Forged iron strap hinges with gold fleur studs
    paint_box(img, boxes["hinge"], lambda f, r: fill_stone(img, r, (40, 36, 48, 255), (14, 12, 18, 255), (86, 78, 98, 255), rng))
    for f in ("front", "back"):
        x0, y0, w, h = uv_faces(*boxes["hinge"])[f]
        for rx in (x0 + 4, x0 + 11, x0 + 18, x0 + 23):
            dimg.rectangle([rx, y0 + 2, rx + 1, y0 + 3], fill=gold_l)

    # Ornate crimson damask panels with pointed Gothic lancet tracery & subtle glowing runes
    for pkey in ("lower_panel", "upper_panel"):
        paint_box(img, boxes[pkey], lambda f, r: fill_stone(img, r, crim_b, crim_d, crim_l, rng))
        for f in ("front", "back"):
            x0, y0, w, h = uv_faces(*boxes[pkey])[f]
            # Damask diamond lattice
            for dy in range(4, h - 4):
                for dx in range(4, w - 4):
                    if ((dx + dy) % 8 == 0) or ((dx - dy) % 8 == 0):
                        px[x0 + dx, y0 + dy] = lerp_c(crim_b, crim_l, 0.35)
            # Double gilded border
            dimg.rectangle([x0, y0, x0 + w - 1, y0 + h - 1], outline=gold_b)
            dimg.rectangle([x0 + 2, y0 + 2, x0 + w - 3, y0 + h - 3], outline=gold_l)
            # Carved Gothic pointed lancet arch inside panel
            cx = x0 + w // 2
            top_y = y0 + 5
            arch_mid = min(y0 + h - 8, y0 + 16)
            dimg.line([(x0 + 5, y0 + h - 5), (x0 + 5, arch_mid), (cx, top_y),
                       (x0 + w - 6, arch_mid), (x0 + w - 6, y0 + h - 5)], fill=gold_l, width=1)
            # Inner crimson diamond sigil
            my = y0 + h // 2 + 1
            rh = min(8, max(4, h // 4))
            dimg.polygon([(cx, my - rh), (cx + 4, my), (cx, my + rh), (cx - 4, my)],
                         fill=(200, 22, 48, 255), outline=gold_l)
            dglow.polygon([(cx, my - rh + 2), (cx + 2, my), (cx, my + rh - 2), (cx - 2, my)],
                          fill=(230, 34, 62, 255))

    # Gilded door knockers (sculpted crest backplate + open ring)
    paint_box(img, boxes["knocker_plate"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["knocker_ring"], lambda f, r: fill_stone(img, r, (18, 12, 20, 255), (8, 6, 12, 255), (36, 26, 40, 255), rng, bevel=False))
    for f in ("front", "back"):
        x0, y0, w, h = uv_faces(*boxes["knocker_plate"])[f]
        dimg.ellipse([x0 + 3, y0 + 3, x0 + 8, y0 + 8], fill=(220, 26, 56, 255), outline=gold_l)
        dglow.ellipse([x0 + 4, y0 + 4, x0 + 7, y0 + 7], fill=(255, 58, 86, 255))
        rx0, ry0, rw, rh = uv_faces(*boxes["knocker_ring"])[f]
        dimg.ellipse([rx0 + 1, ry0 + 1, rx0 + rw - 2, ry0 + rh - 2], outline=gold_l, width=2)
        dimg.ellipse([rx0 + 3, ry0 + 3, rx0 + rw - 4, ry0 + rh - 4], fill=(16, 10, 18, 255))

    # Split Central Blood-Moon & Bat-Wing Crest (mirrors seamlessly with crisp transparent cutouts!)
    def draw_wing_half(key, mirror_x):
        # Clear all faces transparent so curved bat-wing silhouette floats cleanly over the door panels
        for f, (fx, fy, fw, fh) in uv_faces(*boxes[key]).items():
            for yy in range(fy, fy + fh):
                for xx in range(fx, fx + fw):
                    px[xx, yy] = (0, 0, 0, 0)
                    gpx[xx, yy] = (0, 0, 0, 0)
        for f in ("front", "back"):
            x0, y0, w, h = uv_faces(*boxes[key])[f]
            for dy in range(h):
                for dx in range(w):
                    # u = 0 at outer tip, u = 1 at inner moon seam
                    u = (dx / (w - 1)) if not mirror_x else ((w - 1 - dx) / (w - 1))
                    v = dy / (h - 1)
                    top_edge = 0.08 + (1.0 - u) * 0.22 - 0.12 * math.sin(u * math.pi)
                    bot_edge = 0.88 - 0.22 * abs(math.sin((1.0 - u) * math.pi * 2.5)) * (1.0 - u * 0.40)
                    if top_edge <= v <= bot_edge:
                        is_rib = abs(v - (top_edge + 0.06)) < 0.055 or abs(v - (0.36 + (1.0 - u) * 0.34)) < 0.038
                        is_edge = abs(v - top_edge) < 0.055 or abs(v - bot_edge) < 0.055
                        if is_edge:
                            px[x0 + dx, y0 + dy] = gold_l
                        elif is_rib:
                            px[x0 + dx, y0 + dy] = gold_b
                            gpx[x0 + dx, y0 + dy] = (180, 26, 52, 255)
                        else:
                            shade = lerp_c((78, 8, 22, 255), (168, 20, 44, 255), u * 0.7 + (1.0 - v) * 0.3)
                            px[x0 + dx, y0 + dy] = shade
                            if u > 0.35:
                                gpx[x0 + dx, y0 + dy] = rgba(135 * u, 14, 34, 255)

    def draw_moon_half(key, seam_right):
        for f, (fx, fy, fw, fh) in uv_faces(*boxes[key]).items():
            for yy in range(fy, fy + fh):
                for xx in range(fx, fx + fw):
                    px[xx, yy] = (0, 0, 0, 0)
                    gpx[xx, yy] = (0, 0, 0, 0)
        for f in ("front", "back"):
            x0, y0, w, h = uv_faces(*boxes[key])[f]
            cx = (x0 + w - 0.5) if seam_right else (x0 - 0.5)
            cy = y0 + h / 2.0
            for dy in range(h):
                for dx in range(w):
                    dist = math.hypot((x0 + dx) - cx, (y0 + dy) - cy)
                    if 12.2 <= dist <= 15.2:
                        px[x0 + dx, y0 + dy] = gold_l if dist < 13.8 else gold_d
                        gpx[x0 + dx, y0 + dy] = (255, 110, 74, 255)
                    elif dist < 12.2:
                        t = 1.0 - (dist / 12.2)
                        c = lerp_c((126, 10, 28, 255), (255, 48, 74, 255), t ** 0.85)
                        px[x0 + dx, y0 + dy] = c
                        gpx[x0 + dx, y0 + dy] = lerp_c((165, 14, 38, 255), (255, 92, 108, 255), t)
                        if 6.8 <= dist <= 8.0:
                            px[x0 + dx, y0 + dy] = gold_l
                            gpx[x0 + dx, y0 + dy] = (255, 220, 140, 255)

    draw_wing_half("emblem_wing_l", mirror_x=False)
    draw_moon_half("emblem_moon_l", seam_right=True)
    draw_wing_half("emblem_wing_r", mirror_x=True)
    draw_moon_half("emblem_moon_r", seam_right=False)

    img.save(TEX_DIR / "castle_great_door.png")
    glow.save(TEX_DIR / "castle_great_door_glow.png")
    print("Wrote castle_great_door.png & castle_great_door_glow.png")


# ===========================================================================
# 2. QUEEN ELISABETH (512x512 + emissive _glow.png)
#    Slim-player proportions, NO tiara, straight silver-white long hair,
#    fixed crimson rose hair ornament, floor-length crimson Gothic dress,
#    and compact anatomical scalloped bat wings.
# ===========================================================================
def generate_elisabeth():
    rng = random.Random(3003)
    boxes = {
        "leg_upper":      (0, 0, 4, 10, 4),
        "boot_foot":      (20, 0, 4, 2, 5),
        "torso":          (0, 20, 8, 12, 4),
        "bodice_front":   (28, 20, 6, 4, 1),
        "brooch":         (46, 20, 2, 2, 1),
        "collar_back":    (56, 20, 7, 3, 1),
        "bow_knot":       (78, 20, 4, 3, 2),
        "bow_ribbon":     (94, 20, 2, 7, 1),
        "skirt_upper":    (0, 44, 9, 4, 5),
        "skirt_mid":      (34, 44, 10, 5, 6),
        "skirt_lower":    (72, 44, 11, 5, 7),
        "puff_cap":       (0, 64, 4, 3, 5),
        "u_arm":          (24, 64, 3, 6, 4),
        "forearm":        (44, 64, 3, 6, 4),
        "cuff":           (64, 64, 4, 1, 5),
        "head":           (0, 84, 8, 8, 8),
        "hair_crown":     (36, 84, 9, 2, 9),
        "bangs":          (76, 84, 8, 3, 1),
        "side_lock":      (98, 84, 1, 10, 2),
        "rose_outer":     (110, 84, 3, 3, 2),
        "rose_inner":     (124, 84, 2, 2, 1),
        "rose_leaf":      (134, 84, 2, 1, 1),
        "hair_back_up":   (0, 108, 9, 11, 1),
        "hair_back_lo":   (26, 108, 9, 9, 1),
        "wing_bone_in":   (0, 132, 9, 1, 1),
        "thumb_claw":     (24, 132, 1, 3, 1),
        "wing_bone_out":  (32, 132, 13, 1, 1),
        "wing_mem_in_l":  (0, 144, 9, 11, 1),
        "wing_mem_in_r":  (26, 144, 9, 11, 1),
        "wing_mem_out_l": (52, 144, 14, 14, 1),
        "wing_mem_out_r": (88, 144, 14, 14, 1),
    }
    check_no_overlap("elisabeth", boxes, 512)

    img = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    glow = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    dimg = ImageDraw.Draw(img)
    dglow = ImageDraw.Draw(glow)
    px = img.load()
    gpx = glow.load()

    skin_l = (255, 240, 236, 255)
    skin_m = (246, 218, 214, 255)
    skin_d = (218, 174, 170, 255)
    hair_l = (246, 249, 253, 255)
    hair_m = (218, 226, 235, 255)
    hair_d = (168, 182, 196, 255)
    hair_deep = (132, 148, 164, 255)
    crim_l = (186, 22, 44, 255)
    crim_m = (132, 10, 28, 255)
    crim_d = (72, 4, 14, 255)
    wine_d = (40, 4, 10, 255)
    gold_l = (252, 220, 110, 255)
    gold_m = (206, 148, 40, 255)
    gold_d = (122, 74, 16, 255)
    blk_l = (56, 44, 60, 255)
    blk_m = (26, 18, 30, 255)
    blk_d = (12, 8, 16, 255)

    def paint_straight_hair(rect, fade_tips=False):
        """Smooth vertical silky silver-white hair strands (straight, zero wavy noise)."""
        x0, y0, w, h = rect
        for dy in range(h):
            v = dy / max(1, h - 1)
            for dx in range(w):
                # Subtle vertical silky sheen band across middle-upper hair
                strand = 0.5 + 0.24 * math.sin(dx * 1.45) + 0.22 * math.sin(v * math.pi)
                c = lerp_c(hair_d, hair_l, strand)
                c = lerp_c(c, hair_m, 0.28)
                if fade_tips and dy >= h - 2:
                    c = lerp_c(c, hair_deep, 0.45)
                px[x0 + dx, y0 + dy] = c

    def paint_crimson_dress(rect, lace_front=False, gold_hem=False, gold_waist=False):
        """Rich aristocratic crimson velvet dress folds with delicate gold brocade trim."""
        x0, y0, w, h = rect
        for dy in range(h):
            for dx in range(w):
                fold = 0.5 + 0.35 * math.sin(dx * 1.15)
                c = lerp_c(crim_d, crim_l, fold * 0.88)
                c = lerp_c(c, crim_m, 0.32)
                if gold_waist and dy == 0:
                    c = gold_l if (dx % 2 == 0) else gold_m
                if gold_hem and dy == h - 1:
                    c = gold_l if (dx % 2 == 0) else gold_m
                # Delicate dark lace front underskirt inset
                if lace_front and w >= 7:
                    cx = (w - 1) / 2.0
                    dist = abs(dx - cx)
                    if dist <= 1.5:
                        c = wine_d if ((dx + dy) % 2 == 0) else blk_m
                    elif 1.5 < dist <= 2.3 and dy < h - 1:
                        c = gold_m if (dy % 2 == 0) else gold_d
                px[x0 + dx, y0 + dy] = c

    def paint_inner_bat_membrane(rect, wrist_is_right: bool, flip_for_back: bool):
        """Inner wing bay connecting shoulder bone to wrist — single deep concave bat arch."""
        x0, y0, w, h = rect
        for dy in range(h):
            v = dy / max(1, h - 1)
            for dx in range(w):
                # u = 0 at body shoulder side, u = 1 at wrist
                u = dx / max(1, w - 1)
                if not wrist_is_right:
                    u = 1.0 - u
                if flip_for_back:
                    u = 1.0 - u
                # Deep concave bat arch ending smoothly before waist/skirt
                # Higher cut near body (u=0) dropping down gracefully to wrist rib (u=1)
                arch = 0.38 + 0.56 * (u ** 0.8) - 0.32 * math.sin(u * math.pi)
                if v > arch:
                    px[x0 + dx, y0 + dy] = (0, 0, 0, 0)
                    gpx[x0 + dx, y0 + dy] = (0, 0, 0, 0)
                    continue
                t = v / max(0.05, arch)
                c = lerp_c((58, 16, 28, 255), (20, 12, 22, 255), t ** 0.85)
                if arch - v < 0.12:
                    c = lerp_c(c, (8, 5, 12, 255), 0.78)
                px[x0 + dx, y0 + dy] = c

    def paint_outer_bat_membrane(rect, wrist_is_left: bool, flip_for_back: bool):
        """Anatomical bat wing outer fan: 3 slender radiating finger ribs & 3 deep concave scallops!"""
        x0, y0, w, h = rect
        for dy in range(h):
            v = dy / max(1, h - 1)
            for dx in range(w):
                # u = 0 at wrist corner (top-inner), u = 1 at wingtip (outer)
                u = dx / max(1, w - 1)
                if not wrist_is_left:
                    u = 1.0 - u
                if flip_for_back:
                    u = 1.0 - u
                # Finger ray polar coords from wrist pivot (-0.05, -0.05)
                rx = u + 0.04
                ry = v + 0.04
                r = math.hypot(rx, ry)
                ang = math.atan2(ry, rx)  # 0 = top leading edge, pi/2 = straight down

                # Three finger angles radiating cleanly inside quadrant (0.34, 0.78, 1.24 rad)
                # Leading wingtip extends furthest (along top bone, ang ~ 0)
                if ang > 1.38:
                    px[x0 + dx, y0 + dy] = (0, 0, 0, 0)
                    continue
                # Scalloped concave outer rim between each finger tip
                t_ang = ang / 1.38
                finger_pos = [0.0, 0.31, 0.65, 1.0]
                finger_len = [1.06, 0.94, 0.82, 0.68]
                # Find enclosing segment and carve deep concave scoop!
                max_r = 0.0
                on_rib = False
                for i in range(3):
                    a0, a1 = finger_pos[i], finger_pos[i + 1]
                    if a0 <= t_ang <= a1:
                        seg_t = (t_ang - a0) / max(1e-5, a1 - a0)
                        base_r = finger_len[i] + (finger_len[i + 1] - finger_len[i]) * seg_t
                        scoop = 0.25 * math.sin(seg_t * math.pi)
                        max_r = base_r - scoop
                        break
                if r > max_r:
                    px[x0 + dx, y0 + dy] = (0, 0, 0, 0)
                    gpx[x0 + dx, y0 + dy] = (0, 0, 0, 0)
                    continue

                for fa in (0.43, 0.90, 1.36):
                    if abs(ang - fa) < 0.052:
                        on_rib = True
                if on_rib:
                    px[x0 + dx, y0 + dy] = (64, 46, 70, 255)
                else:
                    # Smooth charcoal-obsidian leather with warm dark-crimson interior gradient
                    warm = max(0.0, 1.0 - r * 1.05)
                    c = lerp_c((30, 18, 32, 255), (92, 20, 38, 255), warm * 0.85)
                    if max_r - r < 0.075:
                        c = lerp_c(c, (10, 6, 14, 255), 0.78)
                    px[x0 + dx, y0 + dy] = c

    # 1. Legs & dainty heeled slippers beneath dress
    paint_box(img, boxes["leg_upper"], lambda f, r: fill_stone(img, r, blk_m, blk_d, blk_l, rng, bevel=False))
    paint_box(img, boxes["boot_foot"], lambda f, r: fill_stone(img, r, crim_d, blk_d, crim_m, rng))

    # 2. Slim-player torso: porcelain upper neckline transitioning into crimson Gothic velvet bodice
    paint_box(img, boxes["torso"], lambda f, r: paint_crimson_dress(r, lace_front=False, gold_hem=False, gold_waist=False))
    tfx, tfy, tfw, tfh = uv_faces(*boxes["torso"])["front"]
    tbx, tby, tbw, tbh = uv_faces(*boxes["torso"])["back"]
    # Upper porcelain chest & gold sweetheart trim on front
    for dy in range(3):
        for dx in range(1, tfw - 1):
            px[tfx + dx, tfy + dy] = skin_m if dy < 2 else gold_l
    # Black velvet corset panel down center front with gold crisscross lacing
    for dy in range(3, tfh):
        for dx in range(2, tfw - 2):
            c = blk_m if (dx in (3, 4)) else blk_d
            if dy in (3, tfh - 1):
                c = gold_l
            elif (dx in (3, 4)) and (dy % 2 == 1):
                c = gold_l
            px[tfx + dx, tfy + dy] = c
    # Small gold waist belt across back & sides
    for sf in ("back", "left", "right"):
        sx, sy, sw, sh = uv_faces(*boxes["torso"])[sf]
        for dx in range(sw):
            px[sx + dx, sy + sh - 1] = gold_l if (dx % 2 == 0) else gold_m
    # Upper bare back neckline trim
    for dx in range(1, tbw - 1):
        px[tbx + dx, tby] = gold_l

    paint_box(img, boxes["bodice_front"], lambda f, r: fill_stone(img, r, blk_m, blk_d, blk_l, rng))
    bfx, bfy, bfw, bfh = uv_faces(*boxes["bodice_front"])["front"]
    dimg.line([(bfx, bfy), (bfx + bfw - 1, bfy)], fill=gold_l)
    for dy in range(1, bfh):
        px[bfx + 2, bfy + dy] = gold_l if (dy % 2 == 1) else gold_d
        px[bfx + 3, bfy + dy] = gold_l if (dy % 2 == 0) else gold_d

    paint_box(img, boxes["brooch"], lambda f, r: fill_gold(img, r, rng))
    brx, bry, _, _ = uv_faces(*boxes["brooch"])["front"]
    px[brx, bry] = (182, 16, 40, 255)
    px[brx + 1, bry] = (224, 34, 60, 255)
    px[brx, bry + 1] = gold_d
    px[brx + 1, bry + 1] = gold_l
    gpx[brx, bry] = (130, 10, 26, 255)
    gpx[brx + 1, bry] = (195, 22, 46, 255)

    paint_box(img, boxes["collar_back"], lambda f, r: paint_crimson_dress(r, gold_hem=False))
    cbx, cby, cbw, cbh = uv_faces(*boxes["collar_back"])["front"]
    dimg.line([(cbx, cby), (cbx + cbw - 1, cby)], fill=gold_l)
    cbx2, cby2, cbw2, cbh2 = uv_faces(*boxes["collar_back"])["back"]
    dimg.line([(cbx2, cby2), (cbx2 + cbw2 - 1, cby2)], fill=gold_l)

    paint_box(img, boxes["bow_knot"], lambda f, r: paint_crimson_dress(r, gold_hem=False))
    paint_box(img, boxes["bow_ribbon"], lambda f, r: paint_crimson_dress(r, gold_hem=True))

    # 3. 3-Tier Floor-Length Crimson Gothic Ball Gown Skirt
    paint_box(img, boxes["skirt_upper"], lambda f, r: paint_crimson_dress(r, lace_front=(f == "front"), gold_hem=False, gold_waist=True))
    paint_box(img, boxes["skirt_mid"], lambda f, r: paint_crimson_dress(r, lace_front=(f == "front"), gold_hem=True, gold_waist=False))
    paint_box(img, boxes["skirt_lower"], lambda f, r: paint_crimson_dress(r, lace_front=(f == "front"), gold_hem=True, gold_waist=False))

    # 4. Slim Arms: puffed crimson shoulders + pale upper arms + sleek black-crimson gloves + gold cuffs
    paint_box(img, boxes["puff_cap"], lambda f, r: paint_crimson_dress(r, gold_hem=False))
    for sf in ("front", "back", "left", "right"):
        px0, py0, pw0, ph0 = uv_faces(*boxes["puff_cap"])[sf]
        for dx in range(pw0):
            px[px0 + dx, py0 + ph0 - 1] = gold_m if (dx % 2 == 0) else gold_l
    paint_box(img, boxes["u_arm"], lambda f, r: fill_stone(img, r, skin_m, skin_d, skin_l, rng, bevel=False))
    paint_box(img, boxes["forearm"], lambda f, r: fill_stone(img, r, blk_m, blk_d, crim_d, rng))
    paint_box(img, boxes["cuff"], lambda f, r: fill_gold(img, r, rng))

    # 5. Head: balanced porcelain face, vivid glowing ruby-crimson eyes, straight silver bangs
    paint_box(img, boxes["head"], lambda f, r: fill_stone(img, r, skin_m, skin_d, skin_l, rng, bevel=False))
    fx0, fy0, fw, fh = uv_faces(*boxes["head"])["front"]
    dimg.rectangle([fx0, fy0, fx0 + fw - 1, fy0 + 1], fill=hair_m)
    px[fx0 + 1, fy0 + 5] = (242, 182, 182, 255)
    px[fx0 + 6, fy0 + 5] = (242, 182, 182, 255)
    for ex in (1, 5):
        dimg.line([(fx0 + ex, fy0 + 3), (fx0 + ex + 1, fy0 + 3)], fill=(18, 10, 18, 255))
        px[fx0 + ex, fy0 + 4] = (224, 24, 48, 255)
        px[fx0 + ex + 1, fy0 + 4] = (255, 58, 78, 255)
        px[fx0 + ex + (1 if ex == 1 else 0), fy0 + 4] = (255, 226, 232, 255)
        gpx[fx0 + ex, fy0 + 4] = (255, 42, 68, 255)
        gpx[fx0 + ex + 1, fy0 + 4] = (255, 76, 98, 255)
    px[fx0 + 3, fy0 + 6] = (226, 152, 156, 255)
    px[fx0 + 4, fy0 + 6] = (232, 166, 170, 255)
    for sf in ("back", "top"):
        paint_straight_hair(uv_faces(*boxes["head"])[sf])
    # Cover back half of head side faces cleanly with straight silver hair (prevents bare ear/nape gap!)
    for sf in ("left", "right"):
        sx, sy, sw, sh = uv_faces(*boxes["head"])[sf]
        for dy in range(sh):
            for dx in range(sw):
                is_hair = (dy <= 1) or (sf == "left" and dx >= 3) or (sf == "right" and dx <= sw - 4)
                if is_hair:
                    strand = 0.5 + 0.22 * math.sin(dx * 1.45) + 0.18 * math.sin((dy / max(1, sh - 1)) * math.pi)
                    px[sx + dx, sy + dy] = lerp_c(hair_d, hair_l, strand)

    # 6. Straight Silver-White Long Hair (clean vertical sheen, NO tiara!)
    for hk in ("hair_crown", "bangs", "side_lock", "hair_back_up", "hair_back_lo"):
        paint_box(img, boxes[hk], lambda f, r: paint_straight_hair(r, fade_tips=(hk == "hair_back_lo")))
    # Feathered straight bang cutout tips so both glowing ruby eyes shine cleanly
    bx0, by0, bw, bh = uv_faces(*boxes["bangs"])["front"]
    for dx in (0, 2, 3, 5, 6):
        px[bx0 + dx, by0 + bh - 1] = (0, 0, 0, 0)
    # Soft straight feathered tips along bottom of back hair curtain
    hlx, hly, hlw, hlh = uv_faces(*boxes["hair_back_lo"])["back"]
    for dx in (0, 2, 4, 6, 8):
        px[hlx + dx, hly + hlh - 1] = (0, 0, 0, 0)
    hlxf, hlyf, hlwf, hlhf = uv_faces(*boxes["hair_back_lo"])["front"]
    for dx in (0, 2, 4, 6, 8):
        px[hlxf + dx, hlyf + hlhf - 1] = (0, 0, 0, 0)

    # 7. Fixed 3D Crimson Rose Hair Ornament (velvety deep ruby petals + dark green leaf)
    def paint_rose(rect):
        x0, y0, w, h = rect
        for dy in range(h):
            for dx in range(w):
                d = math.hypot(dx - (w - 1) / 2.0, dy - (h - 1) / 2.0)
                c = lerp_c((226, 26, 52, 255), (78, 4, 16, 255), d / max(1.0, max(w, h) * 0.65))
                px[x0 + dx, y0 + dy] = c

    paint_box(img, boxes["rose_outer"], lambda f, r: paint_rose(r))
    paint_box(img, boxes["rose_inner"], lambda f, r: paint_rose(r))
    paint_box(img, boxes["rose_leaf"], lambda f, r: fill_stone(img, r, (30, 56, 36, 255), (16, 32, 20, 255), (48, 86, 56, 255), rng))

    # 8. Compact Anatomical Bat Wings (mirror front/back cutouts perfectly!)
    paint_box(img, boxes["wing_bone_in"], lambda f, r: fill_stone(img, r, blk_m, blk_d, blk_l, rng))
    paint_box(img, boxes["wing_bone_out"], lambda f, r: fill_stone(img, r, blk_m, blk_d, blk_l, rng))
    paint_box(img, boxes["thumb_claw"], lambda f, r: fill_stone(img, r, (88, 72, 92, 255), (30, 22, 34, 255), (162, 146, 168, 255), rng))

    paint_box(img, boxes["wing_mem_in_l"], lambda f, r: paint_inner_bat_membrane(r, wrist_is_right=True, flip_for_back=(f == "back")) if f in ("front", "back") else None)
    paint_box(img, boxes["wing_mem_in_r"], lambda f, r: paint_inner_bat_membrane(r, wrist_is_right=False, flip_for_back=(f == "back")) if f in ("front", "back") else None)
    paint_box(img, boxes["wing_mem_out_l"], lambda f, r: paint_outer_bat_membrane(r, wrist_is_left=True, flip_for_back=(f == "back")) if f in ("front", "back") else None)
    paint_box(img, boxes["wing_mem_out_r"], lambda f, r: paint_outer_bat_membrane(r, wrist_is_left=False, flip_for_back=(f == "back")) if f in ("front", "back") else None)

    img.save(TEX_DIR / "elisabeth.png")
    glow.save(TEX_DIR / "elisabeth_glow.png")
    print("Wrote elisabeth.png & elisabeth_glow.png")


if __name__ == "__main__":
    generate_great_door()
    generate_elisabeth()
