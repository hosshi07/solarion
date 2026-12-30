"""Generate bespoke 3D .geo.json models, 256x256 pixel-art textures + emissive _glow.png,
spawn egg models, and multi-angle studio previews for the 3 World Library entities:
  1. library_automaton  (司書人形「アルカナ・オートマタ」)
  2. library_weaver     (編纂の司書霊「グリモワール・ウィーバー」)
  3. library_astrolabe  (星穹の渾天守護者「アストラル・アストロラーベ」)

Uses exact ShrineClient/VolcanoClient .geo.json schema:
  { "texture_size": [256, 256], "parts": [ { "name": ..., "parent": ..., "pivot": [x,y,z], "boxes": [...] } ] }
Coordinate convention: Minecraft entity model space (Y=0 at +24px above ground, Y=24 at feet; -Z is front).
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources" / "assets" / "solarion"
GEO_DIR = RES / "models" / "entity"
TEX_DIR = RES / "textures" / "entity"
ITEM_DIR = RES / "models" / "item"
SCRATCH = Path(r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be\scratch")

for d in (GEO_DIR, TEX_DIR, ITEM_DIR, SCRATCH):
    d.mkdir(parents=True, exist_ok=True)

def h(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)

# Shared World Library palette (Astral Ivory, Midnight Indigo, Antique Brass, Walnut, Parchment, Arcane Cyan/Amethyst)
PALETTES = {
    "ivory":     (h("#F6F0E4"), h("#E2D8C4"), h("#C7B99F"), h("#968870")),
    "indigo":    (h("#4A5D96"), h("#2D3A66"), h("#1D2545"), h("#11152B")),
    "void":      (h("#29366E"), h("#182147"), h("#0E132B"), h("#070A1A")),
    "brass":     (h("#FFE8A0"), h("#E2BC5E"), h("#B48C36"), h("#73551D")),
    "walnut":    (h("#78503B"), h("#543526"), h("#3A2217"), h("#24130D")),
    "parchment": (h("#FCF4DF"), h("#E8DAB8"), h("#C8B48A"), h("#947F59")),
    "cyan":      (h("#E8FCFF"), h("#74E6FF"), h("#2DB4E6"), h("#176E9E")),
    "amethyst":  (h("#F3E0FF"), h("#C58BFF"), h("#8C4BD9"), h("#4F258A")),
    "crimson":   (h("#E66378"), h("#A83045"), h("#731D2D"), h("#470E1A")),
    "emerald":   (h("#73E8C8"), h("#36B08E"), h("#1F785F"), h("#124A3A")),
    "dark":      (h("#3B4258"), h("#252B3D"), h("#171B29"), h("#0E101A")),
}
GLOW_MATS = {
    "cyan":     (h("#F2FDFF"), h("#74E6FF")),
    "amethyst": (h("#F9EBFF"), h("#C58BFF")),
    "brass":    (h("#FFF6CC"), h("#F2C95E")),
    "void":     (h("#9BE4FF"), h("#4A8CFF")),
}

class AtlasBuilder:
    """Packs standard Minecraft box-UV nets (w*2+d*2 wide, d+h tall) onto a 256x256 canvas."""
    def __init__(self, seed: int, size: int = 256):
        self.size = size
        self.rng = random.Random(seed)
        self.img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        self.cx = 0
        self.cy = 0
        self.row_h = 0

    def alloc(self, w: int, ht: int) -> tuple[int, int]:
        pw = max(2, w)
        ph = max(2, ht)
        if self.cx + pw + 1 > self.size:
            self.cx = 0
            self.cy += self.row_h + 1
            self.row_h = 0
        if self.cy + ph > self.size:
            raise RuntimeError(f"Atlas overflow at ({self.cx}, {self.cy}) requesting {pw}x{ph}")
        u, v = self.cx, self.cy
        self.cx += pw + 1
        self.row_h = max(self.row_h, ph)
        return u, v

    def paint_face(self, x0: int, y0: int, w: int, ht: int, mat: str, emissive: bool = False,
                   rune: bool = False, trim: str | None = None):
        if w <= 0 or ht <= 0:
            return
        hi, mid, sh, dk = PALETTES[mat]
        d = ImageDraw.Draw(self.img)
        dg = ImageDraw.Draw(self.glow)
        d.rectangle([x0, y0, x0 + w - 1, y0 + ht - 1], fill=mid)
        # Beveled discrete pixel rim
        if w >= 2 and ht >= 2:
            d.line([x0, y0, x0 + w - 1, y0], fill=hi)
            d.line([x0, y0, x0, y0 + ht - 1], fill=hi)
            d.line([x0, y0 + ht - 1, x0 + w - 1, y0 + ht - 1], fill=dk)
            d.line([x0 + w - 1, y0, x0 + w - 1, y0 + ht - 1], fill=dk)
        if w >= 4 and ht >= 4:
            for yy in range(y0 + 1, y0 + ht - 1):
                for xx in range(x0 + 1, x0 + w - 1):
                    r = self.rng.random()
                    if mat == "parchment" and (yy - y0) % 2 == 0 and xx > x0 + 1 and xx < x0 + w - 2:
                        self.img.putpixel((xx, yy), sh if r < 0.7 else h("#3FA8D8"))
                    elif r < 0.14:
                        self.img.putpixel((xx, yy), hi)
                    elif r > 0.84:
                        self.img.putpixel((xx, yy), sh)
            if trim and w >= 5 and ht >= 5:
                thi, tmid, _, _ = PALETTES[trim]
                d.rectangle([x0 + 1, y0 + 1, x0 + w - 2, y0 + ht - 2], outline=tmid)
                self.img.putpixel((x0 + 1, y0 + 1), thi)
                self.img.putpixel((x0 + w - 2, y0 + 1), thi)
                self.img.putpixel((x0 + 1, y0 + ht - 2), thi)
                self.img.putpixel((x0 + w - 2, y0 + ht - 2), thi)
        if rune and w >= 3 and ht >= 3:
            gcol = GLOW_MATS["cyan" if mat != "amethyst" else "amethyst"][1]
            ghi = GLOW_MATS["cyan" if mat != "amethyst" else "amethyst"][0]
            mx, my = x0 + w // 2, y0 + ht // 2
            self.img.putpixel((mx, my), ghi)
            self.glow.putpixel((mx, my), ghi)
            for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
                px_, py_ = mx + dx, my + dy
                if x0 < px_ < x0 + w - 1 and y0 < py_ < y0 + ht - 1:
                    if self.rng.random() < 0.75:
                        self.img.putpixel((px_, py_), gcol)
                        self.glow.putpixel((px_, py_), gcol)
            if ht >= 8:
                for yy in range(y0 + 2, y0 + ht - 2, 3):
                    self.img.putpixel((mx, yy), gcol)
                    self.glow.putpixel((mx, yy), gcol)
        if emissive:
            ghi, gmid = GLOW_MATS.get(mat, (hi, mid))
            dg.rectangle([x0, y0, x0 + w - 1, y0 + ht - 1], fill=gmid)
            if w >= 3 and ht >= 3:
                dg.rectangle([x0 + 1, y0 + 1, x0 + w - 2, y0 + ht - 2], fill=ghi)

    def add_box(self, origin, size, mat: str, rotation=None, emissive: bool = False,
                rune: bool = False, trim: str | None = None, front_emissive: bool = False,
                front_mat: str | None = None) -> dict:
        sx, sy, sz = size
        iw = max(1, int(math.ceil(sx)))
        ih = max(1, int(math.ceil(sy)))
        id_ = max(1, int(math.ceil(sz)))
        net_w = 2 * id_ + 2 * iw
        net_h = id_ + ih
        u, v = self.alloc(net_w, net_h)

        # Standard MC Box UV layout:
        # top    : (u+d, v)         w x d
        # bottom : (u+d+w, v)       w x d
        # right  : (u, v+d)         d x h
        # front  : (u+d, v+d)       w x h
        # left   : (u+d+w, v+d)     d x h
        # back   : (u+2d+w, v+d)    w x h
        self.paint_face(u + id_, v, iw, id_, mat, emissive=emissive, trim=trim)
        self.paint_face(u + id_ + iw, v, iw, id_, mat, emissive=emissive)
        self.paint_face(u, v + id_, id_, ih, mat, emissive=emissive, rune=rune, trim=trim)
        self.paint_face(u + id_, v + id_, iw, ih, front_mat or mat,
                        emissive=emissive or front_emissive, rune=rune, trim=trim)
        self.paint_face(u + id_ + iw, v + id_, id_, ih, mat, emissive=emissive, rune=rune, trim=trim)
        self.paint_face(u + 2 * id_ + iw, v + id_, iw, ih, mat, emissive=emissive, rune=rune, trim=trim)

        box = {"origin": [round(c, 3) for c in origin], "size": [round(c, 3) for c in size], "uv": [u, v]}
        if rotation is not None:
            box["rotation"] = rotation
        return box

def rot(piv, axis: str, angle: float):
    return [[round(c, 3) for c in piv], axis, round(angle, 2)]

# ---------------------------------------------------------------------------
# 1. ARCANA AUTOMATON (司書人形「アルカナ・オートマタ」) — Height ~2.5B (40px)
# ---------------------------------------------------------------------------
def build_automaton():
    ab = AtlasBuilder(seed=3101)
    parts = []

    # Root torso / porcelain breastplate + indigo librarian stole + waist skirt plates
    body_boxes = [
        # Core chest chassis
        ab.add_box([-4.2, -11.5, -2.5], [8.4, 9.5, 5.0], "ivory", trim="brass"),
        # Upper indigo stole mantle over chest
        ab.add_box([-4.6, -12.0, -3.0], [9.2, 3.6, 6.0], "indigo", trim="brass"),
        # Central arcane heart emblem (front glowing diamond plate)
        ab.add_box([-1.5, -8.5, -3.0], [3.0, 3.4, 0.9], "cyan", emissive=True),
        ab.add_box([-2.1, -9.1, -2.7], [4.2, 4.6, 0.6], "brass"),
        # Hanging front & back librarian stole tails
        ab.add_box([-1.8, -3.0, -2.9], [3.6, 7.5, 0.8], "indigo", rune=True, trim="brass"),
        ab.add_box([-1.8, -3.0, 2.1], [3.6, 8.0, 0.8], "indigo", rune=True, trim="brass"),
        # Narrow brass waist joint
        ab.add_box([-3.0, -2.5, -2.0], [6.0, 2.6, 4.0], "brass"),
        # Sculpted tasset hip armor plates
        ab.add_box([-4.8, -1.8, -2.6], [2.4, 6.5, 5.2], "ivory", trim="brass", rotation=rot([-3.6, -1.5, 0], "z", 12)),
        ab.add_box([2.4, -1.8, -2.6], [2.4, 6.5, 5.2], "ivory", trim="brass", rotation=rot([3.6, -1.5, 0], "z", -12)),
        # Pauldrons (layered ivory & brass shoulder guards)
        ab.add_box([-7.6, -12.6, -3.0], [3.8, 3.4, 6.0], "ivory", trim="brass", rotation=rot([-4.4, -11.5, 0], "z", -14)),
        ab.add_box([3.8, -12.6, -3.0], [3.8, 3.4, 6.0], "ivory", trim="brass", rotation=rot([4.4, -11.5, 0], "z", 14)),
    ]
    parts.append({"name": "body", "pivot": [0, 8, 0], "boxes": body_boxes})

    # Head: faceless indigo porcelain mask + glowing vertical crystal eye + gold halo crest
    head_boxes = [
        ab.add_box([-1.5, -1.8, -1.5], [3.0, 2.2, 3.0], "brass"),
        ab.add_box([-3.6, -9.2, -3.5], [7.2, 7.6, 7.0], "ivory", trim="brass"),
        ab.add_box([-3.2, -8.8, -3.9], [6.4, 6.6, 0.9], "indigo", trim="brass"),
        # Iconic vertical starlight crystal slit eye
        ab.add_box([-0.65, -7.8, -4.3], [1.3, 4.4, 0.6], "cyan", emissive=True),
        # Scholar's ornate brass circlet & twin pointed crests
        ab.add_box([-4.0, -9.6, -3.9], [8.0, 1.4, 7.8], "brass"),
        ab.add_box([-4.2, -13.2, -0.8], [1.4, 4.0, 1.6], "brass", rotation=rot([-3.5, -9.2, 0], "z", -18)),
        ab.add_box([2.8, -13.2, -0.8], [1.4, 4.0, 1.6], "brass", rotation=rot([3.5, -9.2, 0], "z", 18)),
        ab.add_box([-0.9, -12.8, -3.8], [1.8, 3.2, 1.0], "cyan", emissive=True),
    ]
    parts.append({"name": "head", "parent": "body", "pivot": [0, -12.0, 0], "boxes": head_boxes})

    # Right Arm + Quill Halberd Weapon
    r_arm_boxes = [
        ab.add_box([-2.2, -0.5, -1.6], [3.2, 6.8, 3.2], "ivory", trim="brass"),
        ab.add_box([-2.5, 5.8, -1.9], [3.8, 1.8, 3.8], "brass"),
        ab.add_box([-2.0, 7.2, -1.5], [2.8, 6.2, 3.0], "indigo", trim="brass"),
        ab.add_box([-1.8, 12.6, -1.3], [2.4, 1.8, 2.6], "brass"),
    ]
    parts.append({"name": "right_arm", "parent": "body", "pivot": [-5.2, -10.2, 0], "boxes": r_arm_boxes})

    parts.append({"name": "weapon", "parent": "right_arm", "pivot": [-0.6, 12.2, -0.6], "boxes": [
        ab.add_box([-0.6, -24.0, -0.6], [1.2, 30.0, 1.2], "walnut", trim="brass"),
        ab.add_box([-1.1, 5.0, -1.1], [2.2, 2.8, 2.2], "brass"),
        ab.add_box([-1.4, -22.5, -1.4], [2.8, 3.0, 2.8], "brass"),
        ab.add_box([-0.45, -31.0, -0.9], [0.9, 9.0, 1.8], "cyan", emissive=True),
        ab.add_box([-4.2, -27.2, -0.5], [3.6, 6.8, 1.0], "ivory", trim="brass", rotation=rot([-0.6, -23.0, 0], "z", -22)),
        ab.add_box([0.8, -26.0, -0.5], [2.4, 4.4, 1.0], "brass", rotation=rot([0.8, -23.0, 0], "z", 20)),
        ab.add_box([-4.8, -27.9, -0.35], [0.9, 5.8, 0.7], "cyan", emissive=True, rotation=rot([-0.6, -23.0, 0], "z", -22)),
    ]})

    # Left Arm (with inlaid brass rune cuff)
    l_arm_boxes = [
        ab.add_box([-1.0, -0.5, -1.6], [3.2, 6.8, 3.2], "ivory", trim="brass"),
        ab.add_box([-1.3, 5.8, -1.9], [3.8, 1.8, 3.8], "brass"),
        ab.add_box([-0.8, 7.2, -1.5], [2.8, 6.2, 3.0], "indigo", trim="brass"),
        ab.add_box([-0.6, 12.6, -1.3], [2.4, 1.8, 2.6], "brass"),
    ]
    parts.append({"name": "left_arm", "parent": "body", "pivot": [5.2, -10.2, 0], "boxes": l_arm_boxes})

    # Legs (tall graceful automaton greaves, Y=0..16 below hip pivot=8 -> feet at Y=24)
    for side_name, px_ in [("right_leg", -2.2), ("left_leg", 2.2)]:
        leg_boxes = [
            ab.add_box([-1.6, 0.0, -1.6], [3.2, 7.2, 3.2], "indigo", trim="brass"),
            ab.add_box([-1.9, 6.8, -2.0], [3.8, 1.8, 4.0], "brass"),
            ab.add_box([-1.5, 8.2, -1.5], [3.0, 6.5, 3.0], "ivory", trim="brass"),
            ab.add_box([-1.7, 14.0, -2.6], [3.4, 2.0, 4.4], "brass"),
        ]
        parts.append({"name": side_name, "pivot": [px_, 8.0, 0], "boxes": leg_boxes})

    # Floating Rotating Brass Gear Halo behind back (12 teeth + octagonal ring!)
    gear_boxes = []
    ring_r = 9.0
    for i in range(8):
        a = i * math.pi * 2.0 / 8.0
        gx = math.cos(a) * ring_r
        gy = math.sin(a) * ring_r
        deg = math.degrees(a)
        gear_boxes.append(ab.add_box([gx - 1.0, gy - 3.6, -0.7], [2.0, 7.2, 1.4], "brass",
                                     rotation=rot([gx, gy, 0], "z", deg)))
        # Gear tooth jutting outward
        tx = math.cos(a) * (ring_r + 1.8)
        ty = math.sin(a) * (ring_r + 1.8)
        gear_boxes.append(ab.add_box([tx - 0.8, ty - 1.1, -0.6], [1.6, 2.2, 1.2], "cyan" if i % 2 == 0 else "brass",
                                     emissive=(i % 2 == 0), rotation=rot([tx, ty, 0], "z", deg)))
    parts.append({"name": "gear_ring", "parent": "body", "pivot": [0, -8.0, 4.6], "boxes": gear_boxes})

    # Twin floating sculpted Quill-Blade Wings
    for sname, sgn in [("quill_left", 1), ("quill_right", -1)]:
        qboxes = [
            ab.add_box([sgn * 1.0 - (0 if sgn > 0 else 1.8), -9.0, -0.4], [1.8, 16.0, 0.8], "ivory", trim="brass"),
            ab.add_box([sgn * 2.6 - (0 if sgn > 0 else 1.4), -13.0, -0.35], [1.4, 15.0, 0.7], "indigo", rune=True),
            ab.add_box([sgn * 0.6 - (0 if sgn > 0 else 0.8), -11.5, -0.3], [0.8, 12.0, 0.6], "cyan", emissive=True),
        ]
        parts.append({"name": sname, "parent": "body", "pivot": [sgn * 5.6, -7.0, 3.8], "boxes": qboxes})

    geo = {"texture_size": [256, 256], "parts": parts}
    (GEO_DIR / "library_automaton.geo.json").write_text(json.dumps(geo, indent=2), encoding="utf-8")
    ab.img.save(TEX_DIR / "library_automaton.png")
    ab.glow.save(TEX_DIR / "library_automaton_glow.png")
    print(f"Built library_automaton ({sum(len(p['boxes']) for p in parts)} boxes)")

# ---------------------------------------------------------------------------
# 2. GRIMOIRE WEAVER (編纂の司書霊「グリモワール・ウィーバー」) — Floating Caster
# ---------------------------------------------------------------------------
def build_weaver():
    ab = AtlasBuilder(seed=3102)
    parts = []

    body_boxes = [
        # Slender midnight-indigo arcane robe torso
        ab.add_box([-3.5, -10.5, -2.5], [7.0, 10.5, 5.0], "indigo", rune=True, trim="brass"),
        # Layered ivory & gold shoulder mantle
        ab.add_box([-5.0, -11.0, -3.2], [10.0, 3.2, 6.4], "ivory", trim="brass"),
        # Luminous chest star broach
        ab.add_box([-1.4, -7.8, -3.0], [2.8, 2.8, 0.8], "amethyst", emissive=True),
        ab.add_box([-1.9, -8.3, -2.7], [3.8, 3.8, 0.5], "brass"),
    ]
    parts.append({"name": "body", "pivot": [0, 6, 0], "boxes": body_boxes})

    # Dual counter-rotating octagonal brass astrolabe head rings + floating star core
    ho = []
    for i in range(8):
        a = i * math.pi * 2.0 / 8.0
        cx, cy = math.cos(a) * 5.6, math.sin(a) * 5.6
        ho.append(ab.add_box([cx - 0.65, cy - 2.6, -0.6], [1.3, 5.2, 1.2], "brass",
                             rotation=rot([cx, cy, 0], "z", math.degrees(a))))
    parts.append({"name": "head_outer", "parent": "body", "pivot": [0, -16.8, 0], "boxes": ho})

    hi = [
        ab.add_box([-1.7, -1.7, -1.7], [3.4, 3.4, 3.4], "cyan", emissive=True),
    ]
    for i in range(8):
        a = i * math.pi * 2.0 / 8.0
        cx, cz = math.cos(a) * 3.8, math.sin(a) * 3.8
        hi.append(ab.add_box([cx - 0.5, -1.9, cz - 0.5], [1.0, 3.8, 1.0], "brass",
                             rotation=rot([cx, 0, cz], "y", -math.degrees(a))))
    parts.append({"name": "head_inner", "parent": "body", "pivot": [0, -16.8, 0], "boxes": hi})

    # 3-tier swirling parchment-page skirt (no legs — ghostly floating silhouette!)
    for tier_name, py, rad, ht, cnt in [
        ("dress_top", 0.0, 4.8, 5.5, 6),
        ("dress_mid", 5.2, 6.8, 6.2, 8),
        ("dress_bot", 10.6, 5.2, 5.8, 6),
    ]:
        tboxes = []
        for i in range(cnt):
            a = i * math.pi * 2.0 / cnt
            x = math.cos(a) * rad
            z = math.sin(a) * rad
            deg = -math.degrees(a) + 90
            mat = "parchment" if i % 2 == 0 else "indigo"
            tboxes.append(ab.add_box([x - 1.8, 0.0, z - 0.45], [3.6, ht, 0.9], mat,
                                     rune=(i % 2 == 1), trim="brass",
                                     rotation=rot([x, 0.0, z], "y", deg)))
            if i % 3 == 0:
                tboxes.append(ab.add_box([x - 0.5, ht - 1.4, z - 0.55], [1.0, 1.8, 1.1], "amethyst" if tier_name == "dress_mid" else "cyan", emissive=True,
                                         rotation=rot([x, 0.0, z], "y", deg)))
        parts.append({"name": tier_name, "parent": "body", "pivot": [0, py, 0], "boxes": tboxes})

    # Graceful flowing sleeves
    for sname, sgn in [("left_arm", 1), ("right_arm", -1)]:
        aboxes = [
            ab.add_box([-1.4, -0.5, -1.6], [2.8, 9.5, 3.2], "indigo", trim="brass"),
            ab.add_box([-1.7, 7.8, -2.1], [3.4, 3.2, 4.2], "parchment", trim="brass"),
            ab.add_box([-0.9, 10.5, -0.9], [1.8, 2.2, 1.8], "cyan", emissive=True),
        ]
        parts.append({"name": sname, "parent": "body", "pivot": [sgn * 5.2, -9.2, 0], "boxes": aboxes})

    # 3 orbiting open satellite Grimoires (cyan, amethyst, crimson-gold!)
    book_mats = [("indigo", "cyan"), ("amethyst", "amethyst"), ("crimson", "brass")]
    for idx, (cov_mat, glow_mat) in enumerate(book_mats):
        ang = idx * math.pi * 2.0 / 3.0
        px = math.cos(ang) * 11.5
        pz = math.sin(ang) * 11.5
        b_boxes = [
            ab.add_box([-0.5, -3.2, -0.6], [1.0, 6.4, 1.2], "brass"),
            ab.add_box([-4.2, -3.2, -0.35], [3.7, 6.4, 0.7], cov_mat, trim="brass", rotation=rot([-0.5, 0, 0], "y", -28)),
            ab.add_box([0.5, -3.2, -0.35], [3.7, 6.4, 0.7], cov_mat, trim="brass", rotation=rot([0.5, 0, 0], "y", 28)),
            ab.add_box([-3.8, -2.8, -0.8], [3.3, 5.6, 0.5], "parchment", rune=True, rotation=rot([-0.5, 0, 0], "y", -28)),
            ab.add_box([0.5, -2.8, -0.8], [3.3, 5.6, 0.5], "parchment", rune=True, rotation=rot([0.5, 0, 0], "y", 28)),
            ab.add_box([-2.2, -0.8, -1.0], [1.4, 1.6, 0.4], glow_mat, emissive=True, rotation=rot([-0.5, 0, 0], "y", -28)),
        ]
        parts.append({"name": f"book_{idx}", "parent": "body", "pivot": [round(px, 2), -5.0, round(pz, 2)], "boxes": b_boxes})

    geo = {"texture_size": [256, 256], "parts": parts}
    (GEO_DIR / "library_weaver.geo.json").write_text(json.dumps(geo, indent=2), encoding="utf-8")
    ab.img.save(TEX_DIR / "library_weaver.png")
    ab.glow.save(TEX_DIR / "library_weaver_glow.png")
    print(f"Built library_weaver ({sum(len(p['boxes']) for p in parts)} boxes)")

# ---------------------------------------------------------------------------
# 3. ASTRAL ASTROLABE (星穹の渾天守護者「アストラル・アストロラーベ」) — Large Colossus
# ---------------------------------------------------------------------------
def build_astrolabe():
    ab = AtlasBuilder(seed=3103)
    parts = []

    # Central dark-cosmos star heart encased in gold diamond frame
    core_boxes = [
        ab.add_box([-4.2, -4.2, -4.2], [8.4, 8.4, 8.4], "void", rune=True, trim="cyan"),
        ab.add_box([-2.6, -2.6, -4.8], [5.2, 5.2, 9.6], "cyan", emissive=True),
        ab.add_box([-5.0, -1.0, -5.0], [10.0, 2.0, 10.0], "brass"),
        ab.add_box([-1.0, -5.4, -1.0], [2.0, 10.8, 2.0], "brass"),
        # Diamond eye facets on front/back
        ab.add_box([-1.8, -1.8, -5.2], [3.6, 3.6, 0.8], "cyan", emissive=True, rotation=rot([0, 0, -4.8], "z", 45)),
    ]
    parts.append({"name": "core", "pivot": [0, 2, 0], "boxes": core_boxes})

    # Floating Celestial Crown Halo above core
    crown_boxes = []
    for i in range(6):
        a = i * math.pi * 2.0 / 6.0
        cx, cz = math.cos(a) * 5.8, math.sin(a) * 5.8
        crown_boxes.append(ab.add_box([cx - 0.8, -1.8, cz - 0.8], [1.6, 3.6, 1.6], "brass"))
        if i % 2 == 0:
            crown_boxes.append(ab.add_box([cx - 0.5, -3.4, cz - 0.5], [1.0, 2.0, 1.0], "cyan", emissive=True))
    parts.append({"name": "crown", "parent": "core", "pivot": [0, -17.5, 0], "boxes": crown_boxes})

    # 3 Nested Segmented Octagonal Brass Armillary Rings (outer, mid, inner)
    def make_ring(name: str, rad: float, bar_w: float, bar_t: float, segs: int, mat: str, axis: str):
        rboxes = []
        seg_len = 2.0 * rad * math.tan(math.pi / segs) + 0.8
        for i in range(segs):
            a = i * math.pi * 2.0 / segs
            deg = math.degrees(a)
            if axis == "xy":
                px_, py_ = math.cos(a) * rad, math.sin(a) * rad
                rboxes.append(ab.add_box([px_ - bar_w * 0.5, py_ - seg_len * 0.5, -bar_t * 0.5],
                                         [bar_w, seg_len, bar_t], mat, trim="brass",
                                         rotation=rot([px_, py_, 0], "z", deg)))
                if i % 2 == 0:
                    gx, gy = math.cos(a) * (rad + 1.1), math.sin(a) * (rad + 1.1)
                    rboxes.append(ab.add_box([gx - 0.7, gy - 0.7, -bar_t * 0.7], [1.4, 1.4, bar_t * 1.4],
                                             "cyan" if i % 4 == 0 else "amethyst", emissive=True))
            else:
                px_, pz_ = math.cos(a) * rad, math.sin(a) * rad
                rboxes.append(ab.add_box([px_ - bar_w * 0.5, -bar_t * 0.5, pz_ - seg_len * 0.5],
                                         [bar_w, bar_t, seg_len], mat, trim="brass",
                                         rotation=rot([px_, 0, pz_], "y", -deg)))
        parts.append({"name": name, "parent": "core", "pivot": [0, 0, 0], "boxes": rboxes})

    make_ring("ring_outer", 13.0, 1.8, 1.8, 8, "brass", "xy")
    make_ring("ring_mid",   10.2, 1.5, 1.5, 8, "indigo", "xz")
    make_ring("ring_inner",  7.6, 1.2, 1.4, 8, "brass", "xy")

    # Twin floating Carved Grimoire-Monolith Wings
    for sname, sgn in [("wing_left", 1), ("wing_right", -1)]:
        wboxes = [
            # Tall carved stone-and-brass monolith tablet
            ab.add_box([sgn * 1.5 - (0 if sgn > 0 else 4.2), -10.0, -1.6], [4.2, 20.0, 3.2], "indigo", rune=True, trim="brass"),
            ab.add_box([sgn * 1.0 - (0 if sgn > 0 else 5.2), -11.0, -1.9], [5.2, 2.2, 3.8], "brass"),
            ab.add_box([sgn * 1.0 - (0 if sgn > 0 else 5.2), 8.8, -1.9], [5.2, 2.2, 3.8], "brass"),
            # Glowing rune strip down monolith center
            ab.add_box([sgn * 3.1 - (0 if sgn > 0 else 1.0), -8.2, -2.0], [1.0, 16.4, 0.7], "cyan", emissive=True),
            # Secondary outer slim blade feather
            ab.add_box([sgn * 6.5 - (0 if sgn > 0 else 2.2), -7.5, -1.0], [2.2, 15.0, 2.0], "ivory", trim="brass",
                       rotation=rot([sgn * 7.6, 0, 0], "z", sgn * 10)),
            ab.add_box([sgn * 7.0 - (0 if sgn > 0 else 0.9), -5.0, -1.3], [0.9, 10.0, 0.6], "amethyst", emissive=True,
                       rotation=rot([sgn * 7.6, 0, 0], "z", sgn * 10)),
        ]
        parts.append({"name": sname, "parent": "core", "pivot": [sgn * 15.0, 0.0, 1.5], "boxes": wboxes})

    geo = {"texture_size": [256, 256], "parts": parts}
    (GEO_DIR / "library_astrolabe.geo.json").write_text(json.dumps(geo, indent=2), encoding="utf-8")
    ab.img.save(TEX_DIR / "library_astrolabe.png")
    ab.glow.save(TEX_DIR / "library_astrolabe_glow.png")
    print(f"Built library_astrolabe ({sum(len(p['boxes']) for p in parts)} boxes)")

def build_spawn_eggs():
    for name in ("library_automaton", "library_weaver", "library_astrolabe"):
        (ITEM_DIR / f"{name}_spawn_egg.json").write_text(
            json.dumps({"parent": "minecraft:item/template_spawn_egg"}, indent=2) + "\n", encoding="utf-8")

# ---------------------------------------------------------------------------
# Multi-Angle Studio Preview Sheet (Front / Side / Back / 3/4 Iso)
# ---------------------------------------------------------------------------
def rot_pt(pt, piv, axis, ang_deg):
    x, y, z = pt[0] - piv[0], pt[1] - piv[1], pt[2] - piv[2]
    a = math.radians(ang_deg)
    ca, sa = math.cos(a), math.sin(a)
    if axis == "x":
        return (x + piv[0], y * ca - z * sa + piv[1], y * sa + z * ca + piv[2])
    elif axis == "y":
        return (x * ca + z * sa + piv[0], y + piv[1], -x * sa + z * ca + piv[2])
    else:
        return (x * ca - y * sa + piv[0], x * sa + y * ca + piv[1], z + piv[2])

def collect_world_boxes(name: str):
    geo = json.loads((GEO_DIR / f"{name}.geo.json").read_text(encoding="utf-8"))
    tex = Image.open(TEX_DIR / f"{name}.png").convert("RGBA")
    glow = Image.open(TEX_DIR / f"{name}_glow.png").convert("RGBA")
    by_name = {p["name"]: p for p in geo["parts"]}
    def pivot_sum(part):
        px, py, pz = part["pivot"]
        if part.get("parent"):
            ax, ay, az = pivot_sum(by_name[part["parent"]])
            return (px + ax, py + ay, pz + az)
        return (px, py, pz)

    out = []
    for p in geo["parts"]:
        ax, ay, az = pivot_sum(p)
        for bx in p["boxes"]:
            ox, oy, oz = bx["origin"]
            sx, sy, sz = bx["size"]
            u, v = bx["uv"]
            # Sample average color from front UV face + glow check
            id_ = max(1, int(math.ceil(sz)))
            iw = max(1, int(math.ceil(sx)))
            ih = max(1, int(math.ceil(sy)))
            crop = tex.crop((u + id_, v + id_, min(256, u + id_ + iw), min(256, v + id_ + ih)))
            gcrop = glow.crop((u + id_, v + id_, min(256, u + id_ + iw), min(256, v + id_ + ih)))
            col = (200, 190, 170)
            rs = gs = bs = n = gn = 0
            grs = ggs = gbs = 0
            for py in range(crop.height):
                for px_ in range(crop.width):
                    r, g, b, a = crop.getpixel((px_, py))
                    if a > 100:
                        rs += r; gs += g; bs += b; n += 1
                    gr, gg, gb, ga = gcrop.getpixel((px_, py))
                    if ga > 80:
                        grs += gr; ggs += gg; gbs += gb; gn += 1
            is_glow = (gn > 0 and gn >= max(1, n * 0.4))
            if is_glow:
                col = (grs // gn, ggs // gn, gbs // gn)
            elif n > 0:
                col = (rs // n, gs // n, bs // n)
            corners = [
                (ox, oy, oz), (ox + sx, oy, oz), (ox + sx, oy + sy, oz), (ox, oy + sy, oz),
                (ox, oy, oz + sz), (ox + sx, oy, oz + sz), (ox + sx, oy + sy, oz + sz), (ox, oy + sy, oz + sz),
            ]
            if "rotation" in bx:
                rpiv, raxis, rang = bx["rotation"]
                corners = [rot_pt(c, rpiv, raxis, rang) for c in corners]
            corners = [(c[0] + ax, c[1] + ay, c[2] + az) for c in corners]
            out.append((corners, col, is_glow))
    return out

def render_view(draw: ImageDraw.ImageDraw, boxes, cx, cy, scale, yaw_deg, pitch_deg):
    yr = math.radians(yaw_deg)
    pr = math.radians(pitch_deg)
    cyw, syw = math.cos(yr), math.sin(yr)
    cp, sp = math.cos(pr), math.sin(pr)
    def proj(pt):
        x, y, z = pt
        # Entity Y is DOWN in MC model space! Flip for screen
        x1 = x * cyw + z * syw
        z1 = -x * syw + z * cyw
        y2 = y * cp - z1 * sp
        z2 = y * sp + z1 * cp
        return (cx + x1 * scale, cy + y2 * scale, z2)

    FACES = [
        ((0, 1, 2, 3), 1.00), ((4, 5, 6, 7), 0.78),
        ((0, 4, 7, 3), 0.86), ((1, 5, 6, 2), 0.74),
        ((0, 1, 5, 4), 1.08), ((3, 2, 6, 7), 0.65),
    ]
    polys = []
    for corners, col, is_glow in boxes:
        pts = [proj(c) for c in corners]
        for idxs, sh in FACES:
            zavg = sum(pts[i][2] for i in idxs) * 0.25
            s_ = 1.12 if is_glow else sh
            c = (min(255, int(col[0] * s_)), min(255, int(col[1] * s_)), min(255, int(col[2] * s_)), 255)
            outline = (240, 252, 255, 160) if is_glow else (18, 22, 36, 120)
            polys.append((zavg, [(pts[i][0], pts[i][1]) for i in idxs], c, outline))
    polys.sort(key=lambda t: t[0])
    for _, quad, c, ol in polys:
        draw.polygon(quad, fill=c, outline=ol)

def render_preview():
    mobs = [
        ("library_automaton", "Arcana Automaton (Lv.35 — Vanguard)"),
        ("library_weaver", "Grimoire Weaver (Lv.36 — Floating Caster)"),
        ("library_astrolabe", "Astral Astrolabe (Lv.38 — Armillary Colossus)"),
    ]
    views = [("Front", 180, 0), ("Side", 90, 0), ("Back", 0, 0), ("3/4 Iso", 145, 18)]
    tw, th = 220, 240
    W = len(views) * tw + 24
    H = 54 + len(mobs) * th + 16
    img = Image.new("RGBA", (W, H), (16, 19, 32, 255))
    d = ImageDraw.Draw(img)
    d.text((16, 16), "WORLD LIBRARY ENTITIES — 3D .geo.json Multi-Angle Preview (256x256 Pixel Textures + Glow)", fill=(242, 213, 126, 255))
    for ri, (mname, label) in enumerate(mobs):
        boxes = collect_world_boxes(mname)
        y0 = 46 + ri * th
        d.text((16, y0 + 2), label, fill=(116, 228, 255, 255))
        scale = 4.6 if mname != "library_astrolabe" else 4.2
        cy = y0 + th * 0.56 if mname != "library_astrolabe" else y0 + th * 0.52
        for ci, (vname, yaw, pitch) in enumerate(views):
            x0 = 12 + ci * tw
            d.rectangle([x0 + 4, y0 + 20, x0 + tw - 4, y0 + th - 6], fill=(22, 26, 44, 255), outline=(64, 78, 118, 255))
            render_view(d, boxes, x0 + tw * 0.5, cy, scale, yaw, pitch)
            d.text((x0 + 10, y0 + th - 22), vname, fill=(210, 200, 175, 255))
    out = SCRATCH / "world_library_entities_preview.png"
    img.save(out)
    print(f"Saved preview: {out}")

def main():
    build_automaton()
    build_weaver()
    build_astrolabe()
    build_spawn_eggs()
    render_preview()

if __name__ == "__main__":
    main()
