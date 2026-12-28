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
# 2. QUEEN ELISABETH (512x512 + selective emissive _glow.png)
#    2.71-block tall regal Gothic boss:
#    - 4-tone icy silver-white straight hair (highlight / base / pale violet-grey
#      shadow / dark inner underside), tapered multi-strand curtains.
#    - Asymmetric head ornaments: layered 3D deep crimson rose (right) +
#      dangling gold chain & glowing ruby drop (left). No tiara.
#    - Crimson primary Gothic gown, obsidian-black shadow/contour panels lifted
#      for Throne Room visibility, antique gold strictly on hems/edges/gems.
#    - Dual-sided scalloped bat wings per bone bay: obsidian exterior (+Z back),
#      deep crimson velvet interior (-Z front), black-gold bones & claws.
# ===========================================================================
def generate_elisabeth():
    rng = random.Random(3005)
    boxes = {
        "leg_shaft":    (0, 0, 3, 15, 3),
        "boot":         (16, 0, 3, 4, 4),
        "heel":         (34, 0, 2, 2, 1),
        "waist":        (44, 0, 6, 8, 4),
        "bodice":       (68, 0, 8, 7, 4),
        "corset_ov":    (96, 0, 6, 5, 1),
        "brooch":       (114, 0, 3, 3, 1),
        "neck":         (126, 0, 3, 3, 3),
        "mantle":       (142, 0, 11, 2, 5),
        "epaulette":    (178, 0, 3, 2, 5),
        "belt":         (198, 0, 7, 2, 5),
        "belt_gem":     (226, 0, 2, 2, 1),
        "hip_frill":    (236, 0, 3, 5, 5),
        "collar_c":     (256, 0, 8, 6, 1),
        "collar_s":     (278, 0, 5, 5, 1),
        "bow_knot":     (294, 0, 4, 3, 2),
        "ribbon":       (310, 0, 2, 12, 1),
        "underskirt":   (0, 28, 7, 16, 5),
        "skirt_f":      (28, 28, 5, 17, 1),
        "skirt_f_hem":  (44, 28, 5, 2, 2),
        "skirt_s":      (62, 28, 1, 18, 8),
        "skirt_s_hem":  (84, 28, 2, 3, 9),
        "skirt_bu":     (110, 28, 9, 11, 1),
        "skirt_tr":     (134, 28, 11, 12, 1),
        "skirt_tr_hem": (162, 28, 12, 2, 2),
        "puff":         (0, 60, 4, 4, 4),
        "gold_band":    (20, 60, 3, 1, 3),
        "u_arm":        (36, 60, 3, 5, 3),
        "bell_cuff":    (52, 60, 4, 4, 4),
        "cuff_flare":   (72, 60, 5, 1, 5),
        "glove":        (96, 60, 3, 5, 3),
        "hand":         (112, 60, 3, 3, 3),
        "thumb":        (128, 60, 1, 2, 1),
        "head":         (0, 84, 8, 8, 8),
        "crown":        (36, 84, 9, 2, 9),
        "crest":        (76, 84, 7, 1, 7),
        "bang_c":       (108, 84, 3, 3, 1),
        "bang_r":       (120, 84, 3, 3, 1),
        "bang_l":       (132, 84, 3, 4, 1),
        "rose_out":     (144, 84, 3, 3, 2),
        "rose_in":      (158, 84, 2, 2, 2),
        "rose_core":    (170, 84, 1, 1, 1),
        "rose_leaf1":   (178, 84, 2, 1, 2),
        "rose_leaf2":   (190, 84, 1, 2, 1),
        "chain_clasp":  (198, 84, 2, 2, 1),
        "chain_line":   (208, 84, 1, 5, 1),
        "chain_gem":    (216, 84, 2, 2, 1),
        "side_r1":      (0, 108, 2, 7, 2),
        "side_r2":      (12, 108, 1, 6, 2),
        "side_l1":      (22, 108, 2, 9, 2),
        "side_l2":      (34, 108, 1, 8, 2),
        "hb_c1":        (44, 108, 4, 10, 2),
        "hb_c2":        (60, 108, 3, 10, 2),
        "hb_c3":        (74, 108, 2, 9, 1),
        "hb_i1":        (84, 108, 3, 11, 2),
        "hb_i2":        (98, 108, 2, 11, 1),
        "hb_o1":        (108, 108, 3, 10, 2),
        "hb_o2":        (122, 108, 2, 9, 1),
        "w_mount":      (0, 136, 3, 3, 2),
        "w_bone_up":    (14, 136, 10, 2, 2),
        "w_bone_fa":    (42, 136, 12, 2, 2),
        "w_claw":       (74, 136, 2, 4, 1),
        "w_fin_out":    (84, 136, 14, 1, 1),
        "w_fin_mid":    (118, 136, 13, 1, 1),
        "w_fin_in":     (150, 136, 11, 1, 1),
        "w_mem_in_l":   (0, 152, 10, 14, 1),
        "w_mem_in_r":   (26, 152, 10, 14, 1),
        "w_mem_b1_l":   (52, 152, 12, 15, 1),
        "w_mem_b1_r":   (82, 152, 12, 15, 1),
        "w_mem_out_l":  (112, 152, 14, 14, 1),
        "w_mem_out_r":  (146, 152, 14, 14, 1),
        "w_mem_mid_l":  (180, 152, 12, 13, 1),
        "w_mem_mid_r":  (210, 152, 12, 13, 1),
        "spear_shaft":  (0, 200, 2, 2, 42),
        "spear_grip":   (96, 200, 3, 3, 5),
        "spear_guard":  (120, 200, 9, 2, 2),
        "spear_horn":   (148, 200, 2, 3, 4),
        "spear_core":   (168, 200, 3, 4, 3),
        "spear_blade":  (188, 200, 4, 1, 10),
        "spear_tip":    (224, 200, 2, 1, 6),
        # Non-overlapping GeckoLib articulated sub-segment UVs (legacy UVs above untouched!)
        "ribbon_up":    (0, 260, 2, 6, 1),
        "ribbon_tip":   (12, 260, 2, 6, 1),
        "hb_i_u":       (24, 260, 3, 8, 2),
        "hb_i_m":       (40, 260, 2, 7, 2),
        "hb_i_t":       (54, 260, 2, 7, 1),
    }
    check_no_overlap("elisabeth", boxes, 512)

    img = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    glow = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    dimg = ImageDraw.Draw(img)
    px = img.load()
    gpx = glow.load()

    # Refined Gothic palette (dark tones gently lifted so black contours stay legible in Throne Room!)
    skin_l = (255, 240, 236, 255)
    skin_m = (246, 218, 214, 255)
    skin_d = (212, 166, 166, 255)

    # 4-tone icy silver-white hair with pale violet-grey shadow & dark inner underside
    hair_hi = (248, 250, 254, 255)
    hair_mid = (222, 228, 240, 255)
    hair_lav = (176, 182, 206, 255)
    hair_in = (108, 110, 136, 255)

    # Deep velvety crimson primary
    crim_hi = (196, 30, 54, 255)
    crim_mid = (146, 14, 34, 255)
    crim_dk = (84, 6, 18, 255)

    # Obsidian-charcoal shadow & contour tones (never pitch 0,0,0 void!)
    blk_hi = (66, 54, 78, 255)
    blk_mid = (36, 28, 46, 255)
    blk_dk = (20, 14, 26, 255)

    # Antique gold strictly on hems, edges & gem frames
    gold_hi = (252, 222, 118, 255)
    gold_mid = (206, 150, 44, 255)
    gold_dk = (120, 74, 18, 255)

    def paint_silver_hair(rect, inner_face=False, taper_tip=False):
        x0, y0, w, h = rect
        for dy in range(h):
            v = dy / max(1, h - 1)
            for dx in range(w):
                u = dx / max(1, w - 1)
                if inner_face:
                    c = lerp_c(hair_in, hair_lav, 0.35 + 0.25 * math.sin(dx * 1.3 + v * 2.0))
                else:
                    # Silky vertical highlights + pale violet-grey shadow bands
                    strand = 0.5 + 0.28 * math.sin(dx * 1.55 + dy * 0.14) + 0.22 * math.sin(v * math.pi)
                    c = lerp_c(hair_lav, hair_hi, strand)
                    c = lerp_c(c, hair_mid, 0.26)
                    if dy >= h - 2:
                        c = lerp_c(c, hair_in, 0.42)
                    if w >= 3 and (dx == 0 or dx == w - 1):
                        c = lerp_c(c, hair_lav, 0.35)
                if taper_tip and dy == h - 1 and w >= 2 and (dx == 0 or dx == w - 1) and (u < 0.1 or u > 0.9):
                    c = (0, 0, 0, 0)
                px[x0 + dx, y0 + dy] = c

    def paint_velvet_panel(rect, edge_gold=False, bottom_gold=False, top_gold=False, lace_dark=False):
        x0, y0, w, h = rect
        for dy in range(h):
            v = dy / max(1, h - 1)
            for dx in range(w):
                fold = 0.5 + 0.34 * math.sin(dx * 1.1 + dy * 0.12) + 0.12 * math.cos(v * math.pi)
                if lace_dark:
                    c = lerp_c(blk_dk, (54, 12, 26, 255), fold * 0.85)
                    if (dx + dy) % 2 == 0 and dy >= h - 4:
                        c = lerp_c(c, crim_dk, 0.45)
                else:
                    c = lerp_c(crim_dk, crim_hi, fold * 0.88)
                    c = lerp_c(c, crim_mid, 0.28)
                    if dx == 0 or dx == w - 1:
                        c = lerp_c(c, blk_dk, 0.28)
                if top_gold and dy == 0:
                    c = gold_hi if (dx % 2 == 0) else gold_mid
                if bottom_gold and dy == h - 1:
                    c = gold_hi if (dx % 2 == 0) else gold_mid
                elif bottom_gold and dy == h - 2 and not lace_dark:
                    c = lerp_c(c, gold_dk, 0.45)
                if edge_gold and (dx == 0 or dx == w - 1) and dy % 2 == 0:
                    c = gold_mid
                px[x0 + dx, y0 + dy] = c

    def paint_bone(rect):
        x0, y0, w, h = rect
        for dy in range(h):
            for dx in range(w):
                edge = (dy == 0 or dy == h - 1)
                band = (w >= 6 and dx in (0, 1, w - 2, w - 1))
                if band:
                    px[x0 + dx, y0 + dy] = gold_hi if dy == 0 else gold_mid
                else:
                    px[x0 + dx, y0 + dy] = blk_hi if edge and dy == 0 else (blk_mid if not edge else blk_dk)

    def paint_wing_bay(rect, is_outer_side_wrist: bool, is_front_interior: bool, flip_u: bool, arches: int = 1, depth_cut: float = 0.28):
        """Paint dual-sided scalloped bay membrane:
        - Interior (-Z front): rich deep velvet blood-crimson
        - Exterior (+Z back): deep obsidian-charcoal (lifted slightly for Throne Room silhouette!)
        """
        x0, y0, w, h = rect
        for dy in range(h):
            v = dy / max(1, h - 1)
            for dx in range(w):
                u = dx / max(1, w - 1)
                if flip_u:
                    u = 1.0 - u
                if not is_outer_side_wrist:
                    u = 1.0 - u
                # Deep concave bat-wing scalloped lower arch
                arch_base = 0.86 if arches == 1 else 0.90
                scallop = depth_cut * math.sin(u * math.pi * arches)
                if is_outer_side_wrist:
                    # Slight taper outward toward wingtip bone
                    arch_limit = arch_base - scallop - 0.14 * (1.0 - u)
                else:
                    arch_limit = arch_base - scallop - 0.18 * (1.0 - u)
                if v > arch_limit:
                    px[x0 + dx, y0 + dy] = (0, 0, 0, 0)
                    continue
                t = v / max(0.05, arch_limit)
                fold = 0.5 + 0.5 * math.sin(u * math.pi * 2.0)
                if is_front_interior:
                    c = lerp_c((138, 18, 38, 255), (62, 6, 18, 255), t ** 0.85)
                    c = lerp_c(c, (96, 12, 26, 255), fold * 0.20)
                else:
                    c = lerp_c((48, 36, 58, 255), (22, 16, 30, 255), t ** 0.82)
                    c = lerp_c(c, (34, 24, 42, 255), fold * 0.25)
                if arch_limit - v < 0.08:
                    c = lerp_c(c, blk_dk, 0.72)
                px[x0 + dx, y0 + dy] = c

    # 1. Long Slender Legs & Pointed Black-Crimson Heeled Boots
    paint_box(img, boxes["leg_shaft"], lambda f, r: fill_stone(img, r, blk_mid, blk_dk, blk_hi, rng, bevel=False))
    paint_box(img, boxes["boot"], lambda f, r: fill_stone(img, r, blk_mid, blk_dk, blk_hi, rng))
    paint_box(img, boxes["heel"], lambda f, r: fill_stone(img, r, crim_dk, blk_dk, crim_mid, rng))

    # 2. Elongated Slender Torso, Corset, Neck, Brooch, Mantle, Collar & Waist Bow
    paint_box(img, boxes["waist"], lambda f, r: fill_stone(img, r, blk_mid, blk_dk, blk_hi, rng))
    wfx, wfy, wfw, wfh = uv_faces(*boxes["waist"])["front"]
    for dy in range(wfh):
        px[wfx + 2, wfy + dy] = gold_hi if (dy % 2 == 0) else crim_dk
        px[wfx + 3, wfy + dy] = gold_hi if (dy % 2 == 1) else crim_dk
    paint_box(img, boxes["bodice"], lambda f, r: paint_velvet_panel(r, top_gold=True))
    bfx, bfy, bfw, bfh = uv_faces(*boxes["bodice"])["front"]
    for dy in range(2):
        for dx in range(2, bfw - 2):
            px[bfx + dx, bfy + dy] = skin_m
    paint_box(img, boxes["corset_ov"], lambda f, r: fill_stone(img, r, blk_mid, blk_dk, blk_hi, rng))
    cfx, cfy, cfw, cfh = uv_faces(*boxes["corset_ov"])["front"]
    dimg.line([(cfx, cfy), (cfx + cfw - 1, cfy)], fill=gold_mid)
    for dy in range(1, cfh):
        px[cfx + 2, cfy + dy] = gold_hi if (dy % 2 == 0) else gold_dk
        px[cfx + 3, cfy + dy] = gold_hi if (dy % 2 == 1) else gold_dk

    paint_box(img, boxes["brooch"], lambda f, r: fill_gold(img, r, rng))
    brx, bry, _, _ = uv_faces(*boxes["brooch"])["front"]
    px[brx + 1, bry + 1] = (242, 32, 66, 255)
    gpx[brx + 1, bry + 1] = (255, 58, 92, 255)

    paint_box(img, boxes["neck"], lambda f, r: fill_stone(img, r, skin_m, skin_d, skin_l, rng, bevel=False))
    paint_box(img, boxes["mantle"], lambda f, r: paint_velvet_panel(r, top_gold=True, bottom_gold=True))
    paint_box(img, boxes["epaulette"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["belt"], lambda f, r: fill_stone(img, r, blk_mid, blk_dk, blk_hi, rng))
    for sf in ("front", "back", "left", "right"):
        ex, ey, ew, eh = uv_faces(*boxes["belt"])[sf]
        dimg.line([(ex, ey), (ex + ew - 1, ey)], fill=gold_mid)
    paint_box(img, boxes["belt_gem"], lambda f, r: fill_gold(img, r, rng))
    bgx, bgy, _, _ = uv_faces(*boxes["belt_gem"])["front"]
    px[bgx, bgy] = (232, 28, 60, 255)
    gpx[bgx, bgy] = (255, 54, 84, 255)

    paint_box(img, boxes["hip_frill"], lambda f, r: paint_velvet_panel(r, edge_gold=True, bottom_gold=True))
    paint_box(img, boxes["collar_c"], lambda f, r: paint_velvet_panel(r, top_gold=True, edge_gold=True))
    paint_box(img, boxes["collar_s"], lambda f, r: paint_velvet_panel(r, top_gold=True, edge_gold=True))
    paint_box(img, boxes["bow_knot"], lambda f, r: paint_velvet_panel(r, top_gold=False, bottom_gold=True))
    paint_box(img, boxes["ribbon"], lambda f, r: paint_velvet_panel(r, edge_gold=False, bottom_gold=True))

    # 3. Multi-Panel Split Floor-Length Crimson Skirt & Sweeping Train
    paint_box(img, boxes["underskirt"], lambda f, r: paint_velvet_panel(r, lace_dark=True, bottom_gold=True))
    paint_box(img, boxes["skirt_f"], lambda f, r: paint_velvet_panel(r, edge_gold=True, bottom_gold=True))
    paint_box(img, boxes["skirt_f_hem"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["skirt_s"], lambda f, r: paint_velvet_panel(r, bottom_gold=True))
    paint_box(img, boxes["skirt_s_hem"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["skirt_bu"], lambda f, r: paint_velvet_panel(r, edge_gold=True))
    paint_box(img, boxes["skirt_tr"], lambda f, r: paint_velvet_panel(r, edge_gold=True, bottom_gold=True))
    paint_box(img, boxes["skirt_tr_hem"], lambda f, r: fill_gold(img, r, rng, ornate=True))

    # 4. 4-Stage Sleeves, Satin Opera Gloves & Refined Porcelain Hands
    paint_box(img, boxes["puff"], lambda f, r: paint_velvet_panel(r, top_gold=False, bottom_gold=True))
    paint_box(img, boxes["gold_band"], lambda f, r: fill_gold(img, r, rng))
    paint_box(img, boxes["u_arm"], lambda f, r: fill_stone(img, r, skin_m, skin_d, skin_l, rng, bevel=False))
    paint_box(img, boxes["bell_cuff"], lambda f, r: paint_velvet_panel(r, bottom_gold=True))
    paint_box(img, boxes["cuff_flare"], lambda f, r: fill_gold(img, r, rng, ornate=True))

    def paint_satin_glove(rect):
        x0, y0, w, h = rect
        for dy in range(h):
            for dx in range(w):
                # Subtle vertical silk sheen so glove never looks like a flat black stick
                sheen = 0.75 if (dx == 1) else 0.25
                c = lerp_c(blk_dk, blk_hi, sheen)
                c = lerp_c(c, blk_mid, 0.25)
                if dy == h - 1:
                    c = gold_hi if (dx == 1) else gold_mid
                px[x0 + dx, y0 + dy] = c

    paint_box(img, boxes["glove"], lambda f, r: paint_satin_glove(r))
    paint_box(img, boxes["hand"], lambda f, r: fill_stone(img, r, skin_m, skin_d, skin_l, rng, bevel=False))
    # Delicate fingerless dark-velvet glove strap, finger shading & tiny ruby-gold ring accent
    for sf in ("front", "back", "left", "right"):
        hx0, hy0, hw, hh = uv_faces(*boxes["hand"])[sf]
        # Top edge delicate dark glove band linking smoothly to wrist trim
        px[hx0 + 1, hy0] = blk_mid
        # Subtle finger separation shadows along bottom edge
        if sf in ("left", "right"):
            px[hx0 + 1, hy0 + hh - 1] = skin_d
        # Tiny ruby-gold aristocratic ring on outer/front knuckle
        if sf in ("left", "right", "front"):
            px[hx0 + 1, hy0 + 1] = gold_hi if sf != "front" else (218, 28, 56, 255)
    # Pale porcelain thumb with gentle shading
    paint_box(img, boxes["thumb"], lambda f, r: fill_stone(img, r, skin_m, skin_d, skin_l, rng, bevel=False))

    # 5. Refined Aristocratic Face (tall 2x2 eyes w/ black-to-red vertical gradient, matching brows, NO mouth!)
    paint_box(img, boxes["head"], lambda f, r: fill_stone(img, r, skin_m, skin_d, skin_l, rng, bevel=False))
    fx0, fy0, fw, fh = uv_faces(*boxes["head"])["front"]
    for dy in range(fh):
        for dx in range(fw):
            if dy <= 1:
                px[fx0 + dx, fy0 + dy] = hair_mid
            elif dy == 7:
                px[fx0 + dx, fy0 + dy] = lerp_c(skin_m, skin_d, 0.25)
            else:
                px[fx0 + dx, fy0 + dy] = skin_m
    px[fx0 + 1, fy0 + 6] = (238, 198, 200, 255)
    px[fx0 + 6, fy0 + 6] = (238, 198, 200, 255)
    # Matching dark eyebrows & upper lash framing at dy=3
    px[fx0 + 1, fy0 + 3] = (72, 66, 86, 255)
    px[fx0 + 2, fy0 + 3] = (28, 18, 30, 255)
    px[fx0 + 5, fy0 + 3] = (28, 18, 30, 255)
    px[fx0 + 6, fy0 + 3] = (72, 66, 86, 255)
    # Tall 2x2 anime eyes (dy=4..5): shadowed/crisp sclera + high-contrast black-to-red vertical iris gradient
    px[fx0 + 1, fy0 + 4] = (176, 162, 170, 255)
    px[fx0 + 2, fy0 + 4] = (28, 4, 12, 255)
    px[fx0 + 1, fy0 + 5] = (248, 244, 246, 255)
    px[fx0 + 2, fy0 + 5] = (232, 16, 40, 255)
    px[fx0 + 6, fy0 + 4] = (176, 162, 170, 255)
    px[fx0 + 5, fy0 + 4] = (28, 4, 12, 255)
    px[fx0 + 6, fy0 + 5] = (248, 244, 246, 255)
    px[fx0 + 5, fy0 + 5] = (232, 16, 40, 255)
    # Selective emissive glow preserving black-to-red iris contrast (NO sclera glow!)
    gpx[fx0 + 2, fy0 + 4] = (42, 4, 10, 255)
    gpx[fx0 + 5, fy0 + 4] = (42, 4, 10, 255)
    gpx[fx0 + 2, fy0 + 5] = (255, 24, 48, 255)
    gpx[fx0 + 5, fy0 + 5] = (255, 24, 48, 255)
    for sf in ("back", "top"):
        paint_silver_hair(uv_faces(*boxes["head"])[sf])
    for sf in ("left", "right"):
        sx, sy, sw, sh = uv_faces(*boxes["head"])[sf]
        for dy in range(sh):
            for dx in range(sw):
                if dy <= 1 or (sf == "left" and dx >= 3) or (sf == "right" and dx <= sw - 4):
                    px[sx + dx, sy + dy] = lerp_c(hair_lav, hair_hi, 0.45 + 0.25 * math.sin(dx * 1.4))

    # 6. Multi-Strand Tapered Straight Silver-White Hair
    for hk in ("crown", "crest", "bang_c", "bang_r", "bang_l", "side_r1", "side_r2", "side_l1", "side_l2",
               "hb_c1", "hb_c2", "hb_c3", "hb_i1", "hb_i2", "hb_o1", "hb_o2"):
        is_tip = hk in ("side_r2", "side_l2", "hb_c3", "hb_i2", "hb_o2")
        paint_box(img, boxes[hk], lambda f, r, tip=is_tip: paint_silver_hair(r, inner_face=(f == "front" and hk.startswith("hb_")), taper_tip=tip))
    # Feathered bang tips exposing brows & ruby eyes cleanly
    for bk, cuts in (("bang_c", (0, 2)), ("bang_r", (2,)), ("bang_l", (0,))):
        bx0, by0, bw, bh = uv_faces(*boxes[bk])["front"]
        for cx in cuts:
            if cx < bw:
                px[bx0 + cx, by0 + bh - 1] = (0, 0, 0, 0)

    # 7. Asymmetric Ornaments: Layered Crimson Rose (Right) + Gold Chain & Ruby Drop (Left)
    def paint_rose(rect):
        x0, y0, w, h = rect
        for dy in range(h):
            for dx in range(w):
                d = math.hypot(dx - (w - 1) / 2.0, dy - (h - 1) / 2.0)
                px[x0 + dx, y0 + dy] = lerp_c((226, 26, 54, 255), (78, 4, 16, 255), d / max(1.0, max(w, h) * 0.65))

    paint_box(img, boxes["rose_out"], lambda f, r: paint_rose(r))
    paint_box(img, boxes["rose_in"], lambda f, r: paint_rose(r))
    paint_box(img, boxes["rose_core"], lambda f, r: fill_stone(img, r, (240, 42, 74, 255), (140, 12, 30, 255), (255, 160, 178, 255), rng, bevel=False))
    paint_box(img, boxes["rose_leaf1"], lambda f, r: fill_stone(img, r, (30, 60, 38, 255), (16, 36, 22, 255), (52, 92, 60, 255), rng, bevel=False))
    paint_box(img, boxes["rose_leaf2"], lambda f, r: fill_stone(img, r, (30, 60, 38, 255), (16, 36, 22, 255), (52, 92, 60, 255), rng, bevel=False))

    paint_box(img, boxes["chain_clasp"], lambda f, r: fill_gold(img, r, rng))
    paint_box(img, boxes["chain_line"], lambda f, r: fill_gold(img, r, rng))
    paint_box(img, boxes["chain_gem"], lambda f, r: fill_gold(img, r, rng))
    for f in ("front", "back", "left", "right"):
        gx0, gy0, gw, gh = uv_faces(*boxes["chain_gem"])[f]
        px[gx0, gy0] = (238, 28, 62, 255)
        px[gx0 + gw - 1, gy0] = (255, 110, 134, 255)
        gpx[gx0, gy0] = (255, 42, 74, 255)
        gpx[gx0 + gw - 1, gy0] = (255, 82, 108, 255)

    # 8. Multi-Jointed Dual-Sided Bat Wings (obsidian exterior + crimson velvet interior!)
    for bk in ("w_mount", "w_bone_up", "w_bone_fa", "w_fin_out", "w_fin_mid", "w_fin_in"):
        paint_box(img, boxes[bk], lambda f, r: paint_bone(r))
    paint_box(img, boxes["w_claw"], lambda f, r: fill_gold(img, r, rng))

    paint_box(img, boxes["w_mem_in_l"], lambda f, r: paint_wing_bay(r, True, f == "front", f == "back", arches=1, depth_cut=0.30) if f in ("front", "back") else None)
    paint_box(img, boxes["w_mem_in_r"], lambda f, r: paint_wing_bay(r, False, f == "front", f == "back", arches=1, depth_cut=0.30) if f in ("front", "back") else None)
    paint_box(img, boxes["w_mem_b1_l"], lambda f, r: paint_wing_bay(r, True, f == "front", f == "back", arches=1, depth_cut=0.28) if f in ("front", "back") else None)
    paint_box(img, boxes["w_mem_b1_r"], lambda f, r: paint_wing_bay(r, False, f == "front", f == "back", arches=1, depth_cut=0.28) if f in ("front", "back") else None)
    paint_box(img, boxes["w_mem_out_l"], lambda f, r: paint_wing_bay(r, True, f == "front", f == "back", arches=1, depth_cut=0.26) if f in ("front", "back") else None)
    paint_box(img, boxes["w_mem_out_r"], lambda f, r: paint_wing_bay(r, False, f == "front", f == "back", arches=1, depth_cut=0.26) if f in ("front", "back") else None)
    paint_box(img, boxes["w_mem_mid_l"], lambda f, r: paint_wing_bay(r, True, f == "front", f == "back", arches=1, depth_cut=0.26) if f in ("front", "back") else None)
    paint_box(img, boxes["w_mem_mid_r"], lambda f, r: paint_wing_bay(r, False, f == "front", f == "back", arches=1, depth_cut=0.26) if f in ("front", "back") else None)

    # 9. Red Devil Spear (held in right hand during charge — glowing crimson crystal blade & devil-horn guard!)
    def paint_spear_shaft(rect):
        x0, y0, w, h = rect
        for dy in range(h):
            for dx in range(w):
                c = lerp_c((42, 8, 18, 255), (168, 18, 42, 255), 0.5 + 0.4 * math.sin((dx + dy) * 0.45))
                if (dx + dy) % 7 == 0:
                    c = (255, 52, 82, 255)
                    gpx[x0 + dx, y0 + dy] = (235, 36, 64, 255)
                px[x0 + dx, y0 + dy] = c

    def paint_spear_blade(rect, hot_tip=False):
        x0, y0, w, h = rect
        for dy in range(h):
            for dx in range(w):
                t = (dy / max(1, h - 1)) if h >= w else (dx / max(1, w - 1))
                c = lerp_c((210, 18, 48, 255), (255, 198, 208, 255), t if hot_tip else t * 0.65)
                px[x0 + dx, y0 + dy] = c
                gpx[x0 + dx, y0 + dy] = lerp_c((220, 20, 48, 255), (255, 210, 220, 255), t if hot_tip else t * 0.72)

    paint_box(img, boxes["spear_shaft"], lambda f, r: paint_spear_shaft(r))
    paint_box(img, boxes["spear_grip"], lambda f, r: fill_gold(img, r, rng, ornate=True))
    paint_box(img, boxes["spear_guard"], lambda f, r: fill_gold(img, r, rng))
    paint_box(img, boxes["spear_horn"], lambda f, r: paint_spear_blade(r, hot_tip=False))
    paint_box(img, boxes["spear_core"], lambda f, r: fill_stone(img, r, (255, 42, 76, 255), (168, 12, 34, 255), (255, 228, 236, 255), rng))
    for f, (cx, cy, cw, ch) in uv_faces(*boxes["spear_core"]).items():
        for yy in range(cy, cy + ch):
            for xx in range(cx, cx + cw):
                gpx[xx, yy] = (255, 118, 138, 255)
    paint_box(img, boxes["spear_blade"], lambda f, r: paint_spear_blade(r, hot_tip=False))
    paint_box(img, boxes["spear_tip"], lambda f, r: paint_spear_blade(r, hot_tip=True))

    # 10. Non-overlapping sub-segment UVs for GeckoLib articulated chains
    paint_box(img, boxes["ribbon_up"], lambda f, r: paint_velvet_panel(r, edge_gold=False, bottom_gold=False))
    paint_box(img, boxes["ribbon_tip"], lambda f, r: paint_velvet_panel(r, edge_gold=False, bottom_gold=True))
    for hk, is_tip in (("hb_i_u", False), ("hb_i_m", False), ("hb_i_t", True)):
        paint_box(img, boxes[hk], lambda f, r, tip=is_tip: paint_silver_hair(r, inner_face=(f == "front"), taper_tip=tip))

    img.save(TEX_DIR / "elisabeth.png")
    glow.save(TEX_DIR / "elisabeth_glow.png")
    print("Wrote elisabeth.png & elisabeth_glow.png")


if __name__ == "__main__":
    generate_great_door()
    generate_elisabeth()
