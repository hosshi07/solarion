"""Generate the B1 Forbidden Vault Mid-Boss 3D model, 256x256 textures + _glow.png,
custom Boss Bar GUI sprites (chains/eye/pages), spawn egg model, and multi-angle preview.

Entity: solarion:library_chained_tome (禁書鎖のガーディアン, Lv.41) — non-humanoid sealed tome guardian.
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw

import sys
sys.path.insert(0, str(Path(__file__).resolve().parent))
import world_library_entities_art as base

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources" / "assets" / "solarion"
GEO_DIR = RES / "models" / "entity"
TEX_DIR = RES / "textures" / "entity"
ITEM_DIR = RES / "models" / "item"
BOSS_GUI_DIR = RES / "textures" / "gui" / "boss" / "library"
SCRATCH = Path(r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be\scratch")

for d in (GEO_DIR, TEX_DIR, ITEM_DIR, BOSS_GUI_DIR, SCRATCH):
    d.mkdir(parents=True, exist_ok=True)

h = base.h
rot = base.rot

def build_chained_tome():
    ab = base.AtlasBuilder(seed=4101, size=256)
    parts = []

    # 1. Spine Core — Armored indigo/brass spine + recessed star-crystal single eye + golden locking fangs
    spine_boxes = [
        # Heavy leather-and-brass curved spine column
        ab.add_box([-3.6, -12.0, -2.5], [7.2, 24.0, 6.2], "void", rune=True, trim="brass"),
        ab.add_box([-4.2, -12.8, -1.8], [8.4, 2.8, 6.0], "brass"),
        ab.add_box([-4.2, 10.0, -1.8], [8.4, 2.8, 6.0], "brass"),
        ab.add_box([-4.0, -2.0, -1.8], [8.0, 4.0, 5.8], "brass"),
        # Recessed arcane eye cavity framed in dark void + crimson-amethyst iris + starlight core
        ab.add_box([-3.2, -4.8, -4.2], [6.4, 9.6, 2.4], "indigo", trim="brass"),
        ab.add_box([-2.2, -3.2, -4.8], [4.4, 6.4, 1.4], "amethyst", emissive=True),
        ab.add_box([-1.1, -2.2, -5.2], [2.2, 4.4, 1.0], "cyan", emissive=True),
        # Golden sealing fangs / clasp ribs guarding the eye
        ab.add_box([-3.8, -5.4, -5.0], [1.4, 3.0, 1.8], "brass", rotation=rot([-3.1, -4.0, -4.2], "z", -22)),
        ab.add_box([2.4, -5.4, -5.0], [1.4, 3.0, 1.8], "brass", rotation=rot([3.1, -4.0, -4.2], "z", 22)),
        ab.add_box([-3.8, 2.4, -5.0], [1.4, 3.0, 1.8], "brass", rotation=rot([-3.1, 4.0, -4.2], "z", 22)),
        ab.add_box([2.4, 2.4, -5.0], [1.4, 3.0, 1.8], "brass", rotation=rot([3.1, 4.0, -4.2], "z", -22)),
    ]
    parts.append({"name": "spine_core", "pivot": [0, 0, 0], "boxes": spine_boxes})

    # 2. Colossal Open Book-Wing Carapaces (left & right — slam shut on ACT_PAGE_PRESS!)
    for sname, sgn in [("cover_left", -1), ("cover_right", 1)]:
        # Hinge sits cleanly at the spine edge (x = sgn * 3.4)
        x_base = 0.0 if sgn > 0 else -15.5
        cboxes = [
            # Giant armored leather board
            ab.add_box([x_base, -13.0, -0.8], [15.5, 26.0, 2.4], "indigo", rune=True, trim="brass"),
            # Ornate brass corner lock plates
            ab.add_box([x_base if sgn < 0 else 11.5, -13.6, -1.2], [4.0, 4.0, 3.2], "brass"),
            ab.add_box([x_base if sgn < 0 else 11.5, 9.6, -1.2], [4.0, 4.0, 3.2], "brass"),
            # Heavy gold band ribs across outer cover
            ab.add_box([x_base + 1.0, -8.2, 1.4], [13.5, 2.2, 1.0], "brass"),
            ab.add_box([x_base + 1.0, 6.0, 1.4], [13.5, 2.2, 1.0], "brass"),
            # Luminous amethyst-crimson seal emblem inlaid in outer cover
            ab.add_box([sgn * 7.8 - 2.2, -3.2, 1.5], [4.4, 6.4, 1.0], "crimson" if sgn > 0 else "amethyst", emissive=True),
            ab.add_box([sgn * 7.8 - 1.2, -1.8, 1.9], [2.4, 3.6, 0.7], "cyan", emissive=True),
            # Outer gold clasp claws curving forward
            ab.add_box([sgn * 15.2 - (1.8 if sgn < 0 else 0), -5.0, -2.6], [1.8, 2.8, 3.0], "brass"),
            ab.add_box([sgn * 15.2 - (1.8 if sgn < 0 else 0), 2.2, -2.6], [1.8, 2.8, 3.0], "brass"),
        ]
        parts.append({"name": sname, "parent": "spine_core", "pivot": [sgn * 3.4, 0, 0.2], "boxes": cboxes})

    # 3. Fanning Rune-Etched Parchment Page Stacks (attached to covers for rippling flutter)
    for pname, parent_name, sgn in [("pages_left", "cover_left", -1), ("pages_right", "cover_right", 1)]:
        pboxes = []
        for layer in range(3):
            ox = (-13.2 + layer * 0.8) if sgn < 0 else (0.2 + layer * 0.2)
            pw = 13.0 - layer * 1.1
            oz = -2.2 - layer * 1.1
            pboxes.append(ab.add_box([ox, -11.4 + layer * 0.6, oz], [pw, 22.8 - layer * 1.2, 1.0],
                                     "parchment", rune=(layer == 2),
                                     rotation=rot([0, 0, oz], "y", sgn * (layer * 8))))
        parts.append({"name": pname, "parent": parent_name, "pivot": [sgn * 0.2, 0, -1.2], "boxes": pboxes})

    # 4. Four Articulated Golden Sealing-Chain Arms with Glowing Rune Shackles
    chain_specs = [
        ("chain_ul", -1, -10.0, 3.0),
        ("chain_ur",  1, -10.0, 3.0),
        ("chain_ll", -1,   7.5, 2.6),
        ("chain_lr",  1,   7.5, 2.6),
    ]
    for cname, sgn, py, pz in chain_specs:
        ch_boxes = []
        # 6 interlocking brass chain links curving dramatically outward and forward
        for i in range(6):
            lx = sgn * (2.5 + i * 3.8) - (2.6 if sgn < 0 else 0.0)
            ly = math.sin(i * 0.7) * 2.4 + (i * -0.5 if py < 0 else i * 0.4)
            lz = -i * 2.8
            if i % 2 == 0:
                ch_boxes.append(ab.add_box([lx, ly - 1.1, lz - 1.1], [3.2, 2.2, 2.2], "brass"))
            else:
                ch_boxes.append(ab.add_box([lx, ly - 1.5, lz - 0.7], [3.2, 3.0, 1.4], "brass"))
        # Heavy glowing rune shackle cuff at chain tip
        tx = sgn * 25.0 - (3.8 if sgn < 0 else 0.0)
        ty = -3.0 if py < 0 else 2.2
        tz = -16.8
        ch_boxes.append(ab.add_box([tx, ty - 2.2, tz - 2.0], [3.8, 4.4, 4.0], "indigo", trim="brass"))
        ch_boxes.append(ab.add_box([tx + 0.7, ty - 1.2, tz - 2.5], [2.4, 2.4, 0.9], "cyan" if py < 0 else "amethyst", emissive=True))
        parts.append({"name": cname, "parent": "spine_core", "pivot": [sgn * 6.0, py, pz], "boxes": ch_boxes})

    # 5. Six Fluttering Torn Bookmark & Page Streamer Ribbons underneath
    rib_boxes = []
    for i in range(6):
        rx = -7.5 + i * 3.0
        rl = 11.0 + (i % 3) * 3.8
        mat = "crimson" if i in (2, 3) else ("parchment" if i % 2 == 0 else "indigo")
        rib_boxes.append(ab.add_box([rx - 1.0, 0.0, (i % 2) * 0.9 - 0.5], [2.0, rl, 0.7], mat,
                                    rune=(mat != "crimson"), trim="brass"))
        if i in (2, 3):
            rib_boxes.append(ab.add_box([rx - 0.6, rl - 1.4, -0.7], [1.2, 1.8, 1.0], "brass"))
    parts.append({"name": "ribbons", "parent": "spine_core", "pivot": [0, 12.2, 0.5], "boxes": rib_boxes})

    # 6. Fractured Rotating Brass & Amethyst Sealing Halo towering behind spine & wings
    halo_boxes = []
    hr = 21.0
    for i in range(10):
        if i in (2, 7):  # Intentional dramatic fracture gaps!
            continue
        a = i * math.pi * 2.0 / 10.0
        hx = math.cos(a) * hr
        hy = math.sin(a) * hr
        halo_boxes.append(ab.add_box([hx - 1.2, hy - 4.8, -0.9], [2.4, 9.6, 1.8], "brass",
                                     rotation=rot([hx, hy, 0], "z", math.degrees(a))))
        if i % 2 == 0:
            gx = math.cos(a) * (hr + 2.0)
            gy = math.sin(a) * (hr + 2.0)
            halo_boxes.append(ab.add_box([gx - 0.9, gy - 0.9, -0.8], [1.8, 1.8, 1.6], "amethyst" if i % 4 == 0 else "cyan", emissive=True))
    parts.append({"name": "seal_halo", "parent": "spine_core", "pivot": [0, -1.0, 6.4], "boxes": halo_boxes})

    geo = {"texture_size": [256, 256], "parts": parts}
    (GEO_DIR / "library_chained_tome.geo.json").write_text(json.dumps(geo, indent=2), encoding="utf-8")
    ab.img.save(TEX_DIR / "library_chained_tome.png")
    ab.glow.save(TEX_DIR / "library_chained_tome_glow.png")
    print(f"Built library_chained_tome ({sum(len(p['boxes']) for p in parts)} boxes)")

def build_boss_bar_sprites():
    """Exact BossBars sprite sizes: chains.png (80x40), eye.png (28x13), pages.png (192x10)."""
    # 1. chains.png (80x40) — ornate brass shackles & indigo corner crest flanking the bar
    chains = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    dc = ImageDraw.Draw(chains)
    gold_hi, gold, gold_dk = h("#FFF0B5"), h("#E2BC5E"), h("#8A6724")
    indigo, cyan, am = h("#232F5C"), h("#74E6FF"), h("#C58BFF")
    # Left & right symmetrical shackle horns
    for mirror in (False, True):
        def px_(x, y, col):
            chains.putpixel((79 - x if mirror else x, y), col)
        def r_(x0, y0, x1, y1, col):
            for yy in range(y0, y1 + 1):
                for xx in range(x0, x1 + 1):
                    px_(xx, yy, col)
        # Winged chain link loop at outer ends
        r_(6, 11, 20, 14, gold_dk)
        r_(7, 12, 19, 13, gold)
        r_(4, 15, 16, 25, indigo)
        dc.rectangle([4 if not mirror else 63, 15, 16 if not mirror else 75, 25], outline=gold)
        r_(8, 18, 12, 22, cyan)
        r_(9, 19, 11, 21, h("#FFFFFF"))
        # Curving brass sealing chain links toward center
        for lx, ly in [(17, 17), (22, 19), (27, 20)]:
            r_(lx, ly, lx + 4, ly + 3, gold_dk)
            r_(lx + 1, ly + 1, lx + 3, ly + 2, gold_hi)
        # Upper & lower ornate corner spikes
        r_(12, 7, 14, 11, gold)
        r_(13, 6, 13, 8, am)
        r_(12, 26, 14, 30, gold)
    chains.save(BOSS_GUI_DIR / "chains.png")

    # 2. eye.png (28x13) — recessed open book crest with glowing cyan/amethyst vertical eye
    eye = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    de = ImageDraw.Draw(eye)
    de.polygon([(2, 6), (8, 1), (19, 1), (25, 6), (19, 11), (8, 11)], fill=indigo, outline=gold)
    de.ellipse([9, 2, 18, 10], fill=h("#11162B"), outline=am)
    de.rectangle([12, 3, 15, 9], fill=cyan)
    de.rectangle([13, 4, 14, 8], fill=h("#F2FDFF"))
    eye.putpixel((5, 6), gold_hi)
    eye.putpixel((22, 6), gold_hi)
    eye.save(BOSS_GUI_DIR / "eye.png")

    # 3. pages.png (192x10) — shimmering indigo->amethyst->cyan arcane rune fill bar
    pages = Image.new("RGBA", (192, 10), (0, 0, 0, 0))
    for x in range(192):
        t = x / 191.0
        # Crisp stepped gradient feel (4 discrete arcane bands + shimmer notches)
        if t < 0.25:
            col = h("#6A3BB5")
        elif t < 0.55:
            col = h("#9E5EE8")
        elif t < 0.82:
            col = h("#4BA8E8")
        else:
            col = h("#74E6FF")
        for y in range(10):
            if y == 0:
                c = h("#FFF2C2")
            elif y == 1:
                c = gold if x % 8 == 0 else col
            elif y == 9:
                c = h("#161B38")
            elif y == 8:
                c = h("#26305E")
            else:
                c = col
                if (x + y) % 12 == 0 and y in (3, 5):
                    c = h("#F2FDFF")
            pages.putpixel((x, y), c)
    pages.save(BOSS_GUI_DIR / "pages.png")
    print("Built boss bar sprites: chains.png (80x40), eye.png (28x13), pages.png (192x10)")

def build_spawn_egg():
    (ITEM_DIR / "library_chained_tome_spawn_egg.json").write_text(
        json.dumps({"parent": "minecraft:item/template_spawn_egg"}, indent=2) + "\n", encoding="utf-8")

def render_preview():
    boxes = base.collect_world_boxes("library_chained_tome")
    views = [("Front", 180, 0), ("Side", 90, 0), ("Back", 0, 0), ("3/4 Iso", 148, 16)]
    tw, th = 260, 270
    W = len(views) * tw + 24
    H = 54 + th + 120
    img = Image.new("RGBA", (W, H), (14, 17, 30, 255))
    d = ImageDraw.Draw(img)
    d.text((16, 16), "B1 MID-BOSS: Chained Tome Guardian (禁書鎖のガーディアン, Lv.41) — 3D .geo.json + Boss Bar Sprites", fill=(242, 213, 126, 255))
    for ci, (vname, yaw, pitch) in enumerate(views):
        x0 = 12 + ci * tw
        d.rectangle([x0 + 4, 48, x0 + tw - 4, 48 + th - 6], fill=(22, 26, 44, 255), outline=(74, 88, 132, 255))
        base.render_view(d, boxes, x0 + tw * 0.5, 48 + th * 0.50, 3.2, yaw, pitch)
        d.text((x0 + 12, 48 + th - 24), vname, fill=(215, 205, 180, 255))

    # Bottom strip: zoomed Boss Bar sprites
    by = 48 + th + 18
    d.text((18, by - 4), "Custom Boss Bar Sprites (3x zoom): chains.png (80x40), eye.png (28x13), pages.png (192x10)", fill=(116, 228, 255, 255))
    ch = Image.open(BOSS_GUI_DIR / "chains.png").resize((80 * 2, 40 * 2), Image.NEAREST)
    ey = Image.open(BOSS_GUI_DIR / "eye.png").resize((28 * 3, 13 * 3), Image.NEAREST)
    pg = Image.open(BOSS_GUI_DIR / "pages.png").resize((192 * 3, 10 * 3), Image.NEAREST)
    img.alpha_composite(ch, (20, by + 16))
    img.alpha_composite(ey, (210, by + 34))
    img.alpha_composite(pg, (320, by + 40))

    out = SCRATCH / "world_library_chained_tome_preview.png"
    img.save(out)
    print(f"Saved preview: {out}")

def main():
    build_chained_tome()
    build_boss_bar_sprites()
    build_spawn_egg()
    render_preview()

if __name__ == "__main__":
    main()
