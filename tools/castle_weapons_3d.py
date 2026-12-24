"""Generate Cataclysm-grade 3D JSON item models, 64x64 multi-material textures,
and 32x256 animated emissive FX strips (.png.mcmeta) for Elisabeth's Castle Stage 1:
  - guapal_scythe          (死神の鎌 / Reaper's Scythe)
  - agra_staff             (アグラの黒枝杖 / Agra's Branch Staff)
  - demon_heart_greatsword (地獄の豪剣 / Hellfire Greatsword)

Run from solarion root with Pillow + NumPy: python tools/castle_weapons_3d.py
"""
from pathlib import Path
import json
import math
import random
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_ITEM = ASSETS / "textures/item"
MODELS_ITEM = ASSETS / "models/item"
TEX_ITEM.mkdir(parents=True, exist_ok=True)
MODELS_ITEM.mkdir(parents=True, exist_ok=True)

ALLOWED_ANGLES = (-45, -22.5, 0, 22.5, 45)


def clamp(v):
    return max(0, min(255, int(round(v))))


def rgba(h: str, a: int = 255):
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a)


def mix(c1, c2, t: float):
    t = max(0.0, min(1.0, t))
    return tuple(clamp(c1[i] * (1 - t) + c2[i] * t) for i in range(4))


def tint(c, d: int):
    return (clamp(c[0] + d), clamp(c[1] + d), clamp(c[2] + d), c[3])


def make_static_atlas(path: Path, painters: list):
    """Build 64x64 RGBA atlas: 4x4 grid of 16x16 material tiles."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    px = img.load()
    for idx, fn in enumerate(painters):
        if fn is None:
            continue
        tx, ty = (idx % 4) * 16, (idx // 4) * 16
        fn(px, tx, ty)
    img.save(path)


def make_anim_atlas(path: Path, painters: list, frames: int = 8, frametime: int = 3):
    """Build 32x(32*frames) RGBA animated strip: each 32x32 frame is a 2x2 grid of 16x16 FX tiles."""
    img = Image.new("RGBA", (32, 32 * frames), (0, 0, 0, 0))
    px = img.load()
    for f in range(frames):
        phase = f / frames * math.tau
        fy = f * 32
        for idx, fn in enumerate(painters):
            if fn is None:
                continue
            tx, ty = (idx % 2) * 16, fy + (idx // 2) * 16
            fn(px, tx, ty, phase, f)
    img.save(path)
    meta = {"animation": {"frametime": frametime, "interpolate": True}}
    Path(str(path) + ".mcmeta").write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")


# Reusable 16x16 material painters
def p_metal(base, hi, sh, seed, rivets=False, stripe=False):
    def fn(px, tx, ty):
        rng = random.Random(seed)
        for y in range(16):
            for x in range(16):
                t = (y / 15.0) * 0.45 + (0.2 if stripe and (x in (2, 13)) else 0.0)
                c = mix(hi, sh, t)
                if stripe and x in (7, 8):
                    c = mix(c, hi, 0.45)
                if x == 0 or y == 0:
                    c = mix(c, hi, 0.55)
                elif x == 15 or y == 15:
                    c = mix(c, sh, 0.65)
                else:
                    c = mix(base, c, 0.65)
                px[tx + x, ty + y] = tint(c, rng.randint(-6, 6))
        if rivets:
            for rx, ry in ((2, 2), (13, 2), (2, 13), (13, 13)):
                px[tx + rx, ty + ry] = hi
                px[tx + rx + (1 if rx == 2 else -1), ty + ry] = sh
    return fn


def p_wrap(base, hi, sh, trim, seed):
    def fn(px, tx, ty):
        rng = random.Random(seed)
        for y in range(16):
            for x in range(16):
                diag = (x + y) % 4
                c = hi if diag == 0 else (sh if diag == 3 else base)
                if y in (0, 15):
                    c = trim
                px[tx + x, ty + y] = tint(c, rng.randint(-5, 5))
    return fn


def p_bark(dark, mid, hi, seed):
    def fn(px, tx, ty):
        rng = random.Random(seed)
        for y in range(16):
            for x in range(16):
                wave = int(math.sin(y * 0.45 + x * 0.25) * 1.4)
                m = (x * 3 + y + wave) % 6
                c = hi if m == 0 else (dark if m in (2, 5) else mid)
                px[tx + x, ty + y] = tint(c, rng.randint(-7, 7))
    return fn


def p_bone(base, hi, sh, seed):
    def fn(px, tx, ty):
        rng = random.Random(seed)
        for y in range(16):
            ridge = 0.28 if (y % 4 == 0) else (-0.18 if (y % 4 == 3) else 0.0)
            for x in range(16):
                edge = abs(x - 7.5) / 7.5
                c = mix(hi, sh, edge * 0.72 - ridge)
                c = mix(base, c, 0.75)
                px[tx + x, ty + y] = tint(c, rng.randint(-5, 5))
    return fn


def p_chain(iron, hi, sh, bg_alpha=0):
    def fn(px, tx, ty):
        for y in range(16):
            for x in range(16):
                # Interlocking diamond chain links
                d = abs((x % 8) - 3.5) + abs((y % 8) - 3.5)
                if 2.0 <= d <= 3.6:
                    px[tx + x, ty + y] = hi if y % 8 < 3 else (sh if y % 8 > 5 else iron)
                else:
                    px[tx + x, ty + y] = (0, 0, 0, bg_alpha)
    return fn


def p_obsidian_cracked(obs, hi, crack, seed):
    def fn(px, tx, ty):
        rng = random.Random(seed)
        for y in range(16):
            for x in range(16):
                c = mix(hi, obs, (x / 15.0) * 0.5 + (y / 15.0) * 0.35)
                if x in (0, 15):
                    c = mix(c, hi, 0.4)
                px[tx + x, ty + y] = tint(c, rng.randint(-7, 7))
        # Subtle dark fracture veins
        for y in range(16):
            cx = 7 + int(round(math.sin(y * 0.55) * 2.2))
            px[tx + cx, ty + y] = crack
            if y % 3 == 0 and 1 <= cx <= 14:
                px[tx + cx + (1 if y % 2 == 0 else -1), ty + y] = crack
    return fn


def p_reaper_blade(body, hi, sh, rune_col, seed):
    def fn(px, tx, ty):
        rng = random.Random(seed)
        for y in range(16):
            for x in range(16):
                c = mix(hi, sh, y / 15.0)
                c = mix(body, c, 0.65)
                if y <= 2:
                    c = mix(c, hi, 0.55)
                px[tx + x, ty + y] = tint(c, rng.randint(-5, 5))
        # Etched arcane glyphs along mid fuller
        for rx in (3, 7, 11):
            px[tx + rx, ty + 7] = rune_col
            px[tx + rx + 1, ty + 8] = rune_col
            px[tx + rx, ty + 9] = rune_col
    return fn


# ---------------------------------------------------------------------------
# Model builder helpers (strict MC 1.20.1 bounds & UV checks)
# ---------------------------------------------------------------------------
class WeaponBuilder:
    def __init__(self, name: str):
        self.name = name
        self.elements = []

    def _mat_uv(self, tile: int, inset: float = 0.15):
        u0 = (tile % 4) * 4.0 + inset
        v0 = (tile // 4) * 4.0 + inset
        return [round(u0, 3), round(v0, 3), round(u0 + 4.0 - 2 * inset, 3), round(v0 + 4.0 - 2 * inset, 3)]

    def _fx_uv(self, tile: int, inset: float = 0.15):
        u0 = (tile % 2) * 8.0 + inset
        v0 = (tile // 2) * 8.0 + inset
        return [round(u0, 3), round(v0, 3), round(u0 + 8.0 - 2 * inset, 3), round(v0 + 8.0 - 2 * inset, 3)]

    def box(self, x0, y0, z0, x1, y1, z1, tile, fx=False, rot=None, glow=0,
            face_override=None, uv_override=None):
        # Snap / validate strict Minecraft bounds
        lo = [round(min(x0, x1), 3), round(min(y0, y1), 3), round(min(z0, z1), 3)]
        hi = [round(max(x0, x1), 3), round(max(y0, y1), 3), round(max(z0, z1), 3)]
        for v in lo + hi:
            if v < -16.0 or v > 32.0:
                raise ValueError(f"{self.name}: element out of bounds [-16,32]: {lo} -> {hi}")
        tex_ref = "#fx" if fx else "#mat"
        base_uv = uv_override if uv_override else (self._fx_uv(tile) if fx else self._mat_uv(tile))
        faces = {}
        for f in ("up", "down", "east", "west", "north", "south"):
            if face_override and f in face_override:
                ft, fuv, ffx = face_override[f]
                faces[f] = {"uv": fuv, "texture": "#fx" if ffx else "#mat"}
            else:
                faces[f] = {"uv": base_uv, "texture": tex_ref}
        el = {"from": lo, "to": hi, "faces": faces}
        if rot is not None:
            origin, axis, angle = rot
            if angle not in ALLOWED_ANGLES:
                raise ValueError(f"{self.name}: illegal rotation angle {angle}")
            el["rotation"] = {
                "origin": [round(c, 3) for c in origin],
                "axis": axis,
                "angle": angle,
            }
        if glow > 0:
            el["forge_data"] = {"block_light": glow, "sky_light": glow}
        self.elements.append(el)

    def sym_box(self, dx0, y0, z0, dx1, y1, z1, tile, fx=False, rot_z=0, origin_y=None, glow=0, uv_override=None):
        """Place bilaterally symmetrical boxes mirrored across X = 8.0."""
        oy = (y0 + y1) * 0.5 if origin_y is None else origin_y
        rot_l = ([8.0, oy, 8.0], "z", rot_z) if rot_z else None
        rot_r = ([8.0, oy, 8.0], "z", -rot_z) if rot_z else None
        self.box(8.0 - dx1, y0, z0, 8.0 - dx0, y1, z1, tile, fx=fx, rot=rot_l, glow=glow, uv_override=uv_override)
        self.box(8.0 + dx0, y0, z0, 8.0 + dx1, y1, z1, tile, fx=fx, rot=rot_r, glow=glow, uv_override=uv_override)

    def save(self, display: dict):
        data = {
            "parent": "minecraft:block/block",
            "textures": {
                "mat": f"solarion:item/{self.name}",
                "fx": f"solarion:item/{self.name}_anim",
                "particle": "#mat",
            },
            "display": display,
            "elements": self.elements,
        }
        out = MODELS_ITEM / f"{self.name}.json"
        out.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8")
        print(f"Wrote {out.name}: {len(self.elements)} elements")


def view(rot, trans, scale):
    return {"rotation": rot, "translation": trans, "scale": [scale, scale, scale]}


# ===========================================================================
# 1. 死神の鎌 (guapal_scythe) — Taller than player (> 2.5m), vivid purple eye
# ===========================================================================
def build_guapal_scythe():
    name = "guapal_scythe"
    # Static 64x64 material atlas
    make_static_atlas(TEX_ITEM / f"{name}.png", [
        p_metal(rgba("#1f1a2b"), rgba("#4a3f63"), rgba("#0e0a14"), 101, stripe=True),     # 0: obsidian steel shaft
        p_reaper_blade(rgba("#301e4a"), rgba("#7c58b5"), rgba("#160c26"), rgba("#c475ff"), 102), # 1: blade body w/ runes
        p_metal(rgba("#574f6b"), rgba("#b5adc9"), rgba("#272233"), 103, rivets=True),     # 2: silver-iron trim
        p_wrap(rgba("#3d1233"), rgba("#6e245c"), rgba("#1c0617"), rgba("#9c83a6"), 104),  # 3: plum leather grip
        p_metal(rgba("#2b1c40"), rgba("#66488f"), rgba("#12091c"), 105, rivets=True),     # 4: ornate violet collar housing
        p_metal(rgba("#492d6e"), rgba("#a67ee0"), rgba("#1c0f2e"), 106, stripe=True),     # 5: beveled dark-violet edge
        p_chain(rgba("#5b506e"), rgba("#a99ec2"), rgba("#231d2e")),                       # 6: dangling chain iron
        p_bone(rgba("#9e94ad"), rgba("#dcd4eb"), rgba("#4c4359"), 107),                   # 7: pale silver-bone claws
    ])

    # Animated 32x256 emissive FX atlas (8 frames, 2x2 tiles of 16x16)
    def fx_eye(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase)
        iris_outer = mix(rgba("#741fd1"), rgba("#b34eff"), pulse * 0.65)
        iris_inner = mix(rgba("#b85cff"), rgba("#df9eff"), pulse * 0.75)
        for y in range(16):
            for x in range(16):
                dx = (x - 7.5) / 6.2
                dy = (y - 7.5) / 5.2
                r2 = dx * dx + dy * dy
                if r2 > 1.05:
                    px[tx + x, ty + y] = rgba("#1e132b")
                elif r2 > 0.78:
                    px[tx + x, ty + y] = rgba("#421469")
                elif r2 > 0.36:
                    px[tx + x, ty + y] = iris_outer
                else:
                    px[tx + x, ty + y] = iris_inner
                # Sharp vertical slit pupil subtly breathing
                pw = 1.05 + 0.25 * math.sin(phase)
                if abs(x - 7.5) <= pw and abs(y - 7.5) <= 4.3:
                    px[tx + x, ty + y] = rgba("#090312")
        # Crisp restrained glint (no blinding blowout)
        px[tx + 5, ty + 5] = rgba("#f2dcff")
        px[tx + 6, ty + 5] = rgba("#dfa8ff")

    def fx_edge(px, tx, ty, phase, f):
        for y in range(16):
            for x in range(16):
                wave = 0.5 + 0.5 * math.sin(phase + x * 0.65 - y * 0.4)
                c = mix(rgba("#8c2de8"), rgba("#d894ff"), wave * 0.85)
                if y >= 11:
                    c = mix(c, rgba("#e6b8ff"), 0.35)
                px[tx + x, ty + y] = c

    def fx_crystal(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase + 1.0)
        for y in range(16):
            for x in range(16):
                d = abs(x - 7.5) + abs(y - 7.5)
                c = mix(rgba("#5d1ba8"), rgba("#cf80ff"), max(0.0, 1.0 - d / 11.0) * (0.65 + 0.35 * pulse))
                px[tx + x, ty + y] = c

    def fx_rune(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase * 2.0)
        for y in range(16):
            for x in range(16):
                if (x + y) % 5 == 0 or (x in (7, 8) and 2 <= y <= 13):
                    px[tx + x, ty + y] = mix(rgba("#6e22ba"), rgba("#cf8aff"), pulse)
                else:
                    px[tx + x, ty + y] = rgba("#26153b")

    make_anim_atlas(TEX_ITEM / f"{name}_anim.png", [fx_eye, fx_edge, fx_crystal, fx_rune], frames=8, frametime=3)

    w = WeaponBuilder(name)
    # 1. Bottom spear pommel & obsidian spike (y = -15.5 .. -9.5)
    w.box(7.6, -15.5, 7.6, 8.4, -13.0, 8.4, 7)          # sharp tip
    w.box(7.2, -13.2, 7.2, 8.8, -10.8, 8.8, 0)          # faceted obsidian spike
    w.box(6.7, -11.0, 6.7, 9.3, -9.8, 9.3, 2)           # silver collar ring
    w.box(6.9, -9.9, 6.9, 9.1, -9.2, 9.1, 4)

    # 2. Long riveted polearm shaft (y = -9.2 .. +23.5)
    w.box(7.25, -9.2, 7.25, 8.75, -1.5, 8.75, 0)        # lower steel shaft
    w.box(6.9, -5.8, 6.9, 9.1, -5.0, 9.1, 2)            # lower rivet band
    # Braided crimson-plum leather hand grip (y = -1.5 .. +7.5)
    w.box(7.05, -1.5, 7.05, 8.95, 7.5, 8.95, 3)
    for ry in (-1.5, 1.5, 4.5, 7.0):
        w.box(6.8, ry, 6.8, 9.2, ry + 0.65, 9.2, 2)
    # Upper shaft + decorative ring collars
    w.box(7.2, 7.6, 7.2, 8.8, 22.8, 8.8, 0)
    for ry in (11.5, 15.8, 19.5):
        w.box(6.85, ry, 6.85, 9.15, ry + 0.75, 9.15, 2)
        w.box(6.7, ry + 0.75, 6.7, 9.3, ry + 1.05, 9.3, 4)
    # Crooked Gothic upper neck sleeve joining the blade collar
    w.box(6.7, 20.8, 6.7, 9.3, 23.8, 9.3, 4)
    w.box(6.4, 22.2, 6.5, 9.6, 24.4, 9.5, 2)

    # 3. Ornate Winged Purple-Eye Scythe Collar (x=5.0..11.0, y=23.5..29.5, z=5.5..10.5)
    w.box(5.0, 23.8, 6.2, 11.0, 29.2, 9.8, 4)           # main heavy housing
    w.box(4.6, 24.6, 6.6, 11.4, 28.4, 9.4, 2)           # metal bezel frame
    # Dorsal gothic wing crest spikes on top & back of collar
    w.box(7.3, 29.0, 6.8, 8.7, 31.4, 9.2, 0)            # top crown spike
    w.box(8.8, 28.2, 7.0, 12.6, 30.2, 9.0, 4, rot=([9.0, 28.5, 8.0], "z", 22.5))   # rear dorsal wing
    w.box(10.8, 26.8, 7.2, 13.8, 28.2, 8.8, 7, rot=([10.5, 27.5, 8.0], "z", 45))   # rear bone talon
    # Protruding metallic clawed eyelids framing the purple eye on BOTH faces (-Z and +Z)
    for sz, sgn in ((5.4, -1), (9.9, 1)):
        w.box(5.4, 28.0, sz, 10.6, 29.0, sz + 0.7, 7)   # upper eyelid claw
        w.box(5.4, 24.0, sz, 10.6, 25.0, sz + 0.7, 7)   # lower eyelid claw
        w.box(4.8, 25.0, sz, 5.6, 28.0, sz + 0.7, 2)    # left eye corner clasp
        w.box(10.4, 25.0, sz, 11.2, 28.0, sz + 0.7, 2)  # right eye corner clasp
    # VIVID ANIMATED GLOWING PURPLE EYE on both -Z and +Z faces (glow 12, saturated!)
    w.box(5.5, 24.8, 5.55, 10.5, 28.2, 10.45, 0, fx=True, glow=12)

    # 4. Dangling spectral iron chain + glowing amethyst tear counterweight
    w.box(11.1, 21.6, 7.4, 12.1, 24.6, 8.6, 6)          # upper chain
    w.box(11.3, 18.6, 7.4, 12.3, 21.8, 8.6, 6, rot=([11.8, 21.6, 8.0], "z", -22.5))
    w.box(11.5, 16.2, 7.2, 13.1, 18.2, 8.8, 2, fx=True, glow=11) # amethyst tear gem
    w.box(11.9, 15.0, 7.6, 12.7, 16.4, 8.4, 2, fx=True, glow=11) # tear tip

    # 5. Colossal 4-segment sweeping curved Grim Crescent Blade (sweeps to -X, tightly connected curve!)
    # Segment A (collar root: x = -1.0 .. +6.0, y = 24.0 .. 30.2)
    w.box(-1.0, 28.4, 7.1, 6.0, 30.2, 8.9, 0)           # heavy obsidian spine
    w.box(-1.0, 25.0, 7.45, 5.8, 28.6, 8.55, 1)         # wide rune blade body
    w.box(-1.0, 23.9, 7.72, 5.5, 25.2, 8.28, 1, fx=True, glow=12)  # glowing violet razor edge
    # Decorative silver rivets along collar-blade seam
    for rx in (0.6, 2.7, 4.8):
        w.box(rx - 0.35, 28.8, 6.95, rx + 0.35, 29.6, 9.05, 2)
    # Small inner throat hook-barb
    w.box(3.0, 21.8, 7.55, 5.0, 24.4, 8.45, 5, rot=([4.5, 24.2, 8.0], "z", -22.5))
    w.box(2.6, 20.8, 7.72, 3.6, 22.4, 8.28, 1, fx=True, glow=12)

    # Segment B (sweeping arch: x = -8.2 .. +0.2, rotated 22.5° down toward -X, overlapping root!)
    orig_b = (0.0, 29.2, 8.0)
    w.box(-8.2, 27.6, 7.2, 0.5, 29.4, 8.8, 0, rot=(orig_b, "z", 22.5))
    w.box(-8.0, 24.3, 7.5, 0.3, 27.8, 8.5, 1, rot=(orig_b, "z", 22.5))
    w.box(-7.8, 23.1, 7.74, 0.1, 24.5, 8.26, 1, fx=True, glow=12, rot=(orig_b, "z", 22.5))
    w.box(-6.4, 26.2, 7.42, -1.0, 26.9, 8.58, 3, fx=True, glow=11, rot=(orig_b, "z", 22.5))

    # Segment C (tightly anchored fierce downward bend from exact rotated end of Segment B!)
    orig_c = (-6.2, 26.2, 8.0)
    w.box(-13.2, 24.4, 7.3, -5.0, 26.3, 8.7, 0, rot=(orig_c, "z", 45))
    w.box(-12.8, 22.0, 7.55, -5.2, 24.6, 8.45, 5, rot=(orig_c, "z", 45))
    w.box(-12.4, 20.9, 7.76, -5.2, 22.2, 8.24, 1, fx=True, glow=12, rot=(orig_c, "z", 45))

    # Segment D (seamless tapered vertical crescent hook overlapping cleanly inside rotated end of C!)
    # Rotated end of C (-12.5, 24.8) around (-6.2, 26.2) @ +45° => (-11.6, 20.8)
    w.box(-11.4, 16.0, 7.52, -9.0, 22.8, 8.48, 0, rot=([-10.2, 22.0, 8.0], "z", 0))
    w.box(-10.8, 15.6, 7.62, -8.4, 22.4, 8.38, 5)
    w.box(-10.1, 14.2, 7.75, -7.8, 21.8, 8.25, 1, fx=True, glow=12)
    # Tapered bottom razor fang-tip curving inward toward shaft
    w.box(-9.4, 12.6, 7.74, -7.2, 16.2, 8.26, 5, rot=([-8.6, 15.8, 8.0], "z", 22.5))
    w.box(-8.6, 11.4, 7.78, -7.0, 14.6, 8.22, 1, fx=True, glow=12, rot=([-8.0, 14.2, 8.0], "z", 45))

    # Back counterbalance spike + small crescent fin behind collar
    w.box(11.0, 25.8, 7.35, 14.5, 27.6, 8.65, 5)
    w.box(13.8, 26.1, 7.65, 15.6, 27.3, 8.35, 1, fx=True, glow=11)

    display = {
        "gui": view([12, -18, -32], [1.8, -0.5, 0], 0.29),
        "ground": view([0, 0, 12], [0, 6.2, 0], 0.36),
        "fixed": view([0, 180, 0], [-1.0, -1.6, 0], 0.36),
        "firstperson_righthand": view([10, -48, 16], [1.4, 3.6, -1.6], 0.39),
        "firstperson_lefthand": view([10, 48, -16], [1.4, 3.6, -1.6], 0.39),
        # Blade (-X) faces FORWARD (-Z); grip held cleanly, top towers to ~2.75m (>1.8m player!)
        "thirdperson_righthand": view([0, -90, 0], [0, 10.6, 1.4], 0.88),
        "thirdperson_lefthand": view([0, 90, 0], [0, 10.6, 1.4], 0.88),
    }
    w.save(display)


# ===========================================================================
# 2. アグラの黒枝杖 (agra_staff) — Twisted black branches coiling crimson orb
# ===========================================================================
def build_agra_staff():
    name = "agra_staff"
    make_static_atlas(TEX_ITEM / f"{name}.png", [
        p_bark(rgba("#0d0912"), rgba("#22182b"), rgba("#473557"), 201),                   # 0: gnarled black bark
        p_bark(rgba("#120b17"), rgba("#2d1d38"), rgba("#593a6e"), 202),                   # 1: inner twisted bark
        p_wrap(rgba("#6e0d24"), rgba("#bd1e43"), rgba("#380412"), rgba("#e0b24c"), 203),  # 2: crimson velvet wrap
        p_metal(rgba("#b8892a"), rgba("#f2d06b"), rgba("#694a12"), 204, rivets=True),     # 3: antique gold bindings
        p_metal(rgba("#473026"), rgba("#8a614a"), rgba("#1f120d"), 205),                  # 4: dark bronze ferrule
        p_bark(rgba("#140c1a"), rgba("#291a36"), rgba("#694885"), 206),                   # 5: violet-sheen twigs
        p_wrap(rgba("#8c102e"), rgba("#e62552"), rgba("#420515"), rgba("#f5d478"), 207),  # 6: talisman ribbon
        p_metal(rgba("#52081a"), rgba("#9c1637"), rgba("#24020a"), 208),                  # 7: deep ruby shadow bezel
    ])

    def fx_crimson_orb(px, tx, ty, phase, f):
        for y in range(16):
            for x in range(16):
                dx, dy = (x - 7.5) / 7.5, (y - 7.5) / 7.5
                r = math.sqrt(dx * dx + dy * dy)
                ang = math.atan2(dy, dx)
                swirl = 0.5 + 0.5 * math.sin(ang * 3.0 + r * 4.5 - phase)
                c = mix(rgba("#8f0d2b"), rgba("#eb284f"), swirl * 0.85)
                if r < 0.48:
                    c = mix(c, rgba("#ff7a92"), (1.0 - r / 0.48) * 0.72)
                if x in (4, 5) and y in (4, 5):
                    c = mix(c, rgba("#ffdbe2"), 0.65)
                px[tx + x, ty + y] = c

    def fx_orb_shell(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase + 0.8)
        for y in range(16):
            for x in range(16):
                d = math.sqrt((x - 7.5) ** 2 + (y - 7.5) ** 2) / 9.0
                c = mix(rgba("#c2143a"), rgba("#ff4d6d"), max(0.0, 1.0 - d) * (0.6 + 0.4 * pulse))
                px[tx + x, ty + y] = c

    def fx_gold_ring(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase * 2.0)
        for y in range(16):
            for x in range(16):
                if (x + y) % 4 == 0:
                    px[tx + x, ty + y] = mix(rgba("#d9a238"), rgba("#ffe899"), pulse)
                else:
                    px[tx + x, ty + y] = mix(rgba("#b31438"), rgba("#eb345b"), pulse * 0.6)

    def fx_shard(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase + 1.5)
        for y in range(16):
            for x in range(16):
                px[tx + x, ty + y] = mix(rgba("#8c0e2a"), rgba("#f2385a"), pulse)

    make_anim_atlas(TEX_ITEM / f"{name}_anim.png", [fx_crimson_orb, fx_orb_shell, fx_gold_ring, fx_shard], frames=8, frametime=3)

    w = WeaponBuilder(name)
    # 1. Twisted dark root ferrule & crimson shard tip (y = -11.5 .. -5.5)
    w.box(7.5, -11.5, 7.5, 8.5, -9.2, 8.5, 3, fx=True, glow=11)  # tiny crimson shard tip
    w.box(7.0, -9.4, 7.0, 9.0, -7.2, 9.0, 4)                     # dark bronze ferrule
    w.box(6.7, -7.4, 6.7, 9.3, -6.2, 9.3, 3)                     # gold ring
    # Small side claw roots cradling ferrule
    w.box(6.3, -8.5, 7.5, 7.3, -5.8, 8.5, 5, rot=([7.2, -6.0, 8.0], "z", -22.5))
    w.box(8.7, -8.5, 7.5, 9.7, -5.8, 8.5, 5, rot=([8.8, -6.0, 8.0], "z", 22.5))

    # 2. Five organic crooked gnarled black-wood trunk segments (y = -6.2 .. +19.0)
    w.box(7.1, -6.2, 7.1, 8.9, -1.2, 8.9, 0)
    # Crimson velvet grip wrap with antique gold binding rings (y = -1.5 .. +6.5)
    w.box(6.95, -1.5, 6.95, 9.05, 6.5, 9.05, 2)
    for ry in (-1.5, 1.2, 3.8, 6.1):
        w.box(6.75, ry, 6.75, 9.25, ry + 0.65, 9.25, 3)
    # Crooked upper trunk twisting gently left & right like living dark wood
    w.box(7.0, 6.6, 7.0, 8.8, 12.2, 8.8, 0, rot=([8.0, 6.6, 8.0], "z", -22.5 * 0))
    w.box(6.7, 11.4, 7.0, 8.6, 16.5, 8.9, 1, rot=([7.6, 11.4, 8.0], "z", 22.5))
    w.box(7.4, 15.6, 7.1, 9.3, 19.6, 9.0, 0, rot=([8.3, 15.8, 8.0], "z", -22.5))
    # Jagged side twigs & thorns along upper shaft
    w.box(5.0, 12.5, 7.5, 7.4, 13.7, 8.5, 5, rot=([7.2, 13.0, 8.0], "z", 22.5))
    w.box(8.8, 15.2, 7.3, 11.2, 16.3, 8.4, 5, rot=([8.9, 15.6, 8.0], "z", -22.5))
    w.box(7.4, 10.2, 5.4, 8.5, 11.3, 7.4, 5, rot=([8.0, 10.8, 7.2], "x", 22.5))
    # Gold clasp collar + hanging crimson & gold talisman ribbon
    w.box(6.6, 17.8, 6.6, 9.4, 18.8, 9.4, 3)
    w.box(9.2, 13.5, 7.5, 10.5, 18.2, 8.4, 6, rot=([9.6, 18.0, 8.0], "z", -22.5))
    w.box(10.0, 11.2, 7.5, 11.1, 14.0, 8.3, 6)
    w.box(9.9, 10.4, 7.4, 11.2, 11.4, 8.4, 3)

    # 3. Forked gnarled cradle + 4 ELEGANT BLACK BRANCH PRONGS cupping the radiant crimson orb!
    # Orb center is at (8.0, 23.6, 8.0) — front & back stay WIDE OPEN so the orb shines unmistakably!
    w.box(6.2, 18.6, 6.9, 9.8, 20.1, 9.1, 0)                      # main fork cradle
    w.box(6.9, 18.6, 6.2, 9.1, 20.1, 9.8, 1)

    # Branch Prong 1 — Outer-Left claw curving gracefully up around left flank of orb
    w.box(4.8, 19.4, 7.2, 6.2, 24.4, 8.8, 0, rot=([6.2, 19.8, 8.0], "z", 22.5))
    w.box(3.4, 23.6, 7.3, 4.8, 27.6, 8.7, 5, rot=([4.5, 23.8, 8.0], "z", -22.5))
    w.box(4.6, 26.8, 7.4, 6.9, 28.0, 8.6, 1, rot=([4.9, 27.4, 8.0], "z", 22.5))

    # Branch Prong 2 — Outer-Right claw curving slightly higher (asymmetric natural branch!)
    w.box(9.8, 19.4, 7.2, 11.2, 25.0, 8.8, 0, rot=([9.8, 19.8, 8.0], "z", -22.5))
    w.box(11.3, 24.0, 7.3, 12.7, 28.4, 8.7, 5, rot=([11.5, 24.2, 8.0], "z", 22.5))
    w.box(9.2, 27.6, 7.4, 11.4, 28.8, 8.6, 1, rot=([11.2, 28.2, 8.0], "z", -22.5))

    # Branch Prong 3 — Front-side slender coiling tendril hugging lower-right rim (leaves orb center clear!)
    w.box(8.8, 19.6, 5.4, 10.0, 22.8, 6.5, 1, rot=([9.0, 19.8, 6.2], "z", -22.5))
    w.box(7.2, 20.6, 5.2, 10.0, 21.6, 6.2, 5, rot=([9.6, 21.0, 5.7], "z", 22.5))

    # Branch Prong 4 — Back-side slender coiling tendril hugging upper-left rim
    w.box(6.0, 19.6, 9.5, 7.2, 23.0, 10.6, 1, rot=([7.0, 19.8, 9.8], "z", 22.5))
    w.box(6.0, 20.8, 9.8, 8.8, 21.8, 10.8, 5, rot=([6.4, 21.2, 10.3], "z", -22.5))

    # Delicate crown twig spires flaring outward at top
    w.box(2.6, 24.8, 7.5, 4.4, 25.8, 8.5, 5, rot=([4.2, 25.3, 8.0], "z", -22.5))
    w.box(11.6, 25.4, 7.5, 13.4, 26.4, 8.5, 5, rot=([11.8, 25.9, 8.0], "z", 22.5))
    # Gold wire knot clasps on the cradle
    w.box(5.6, 20.2, 6.9, 6.6, 21.0, 9.1, 3)
    w.box(9.4, 20.2, 6.9, 10.4, 21.0, 9.1, 3)

    # 4. Radiant Faceted Glowing Crimson Orb (centered at (8.0, 23.6, 8.0))
    w.box(6.0, 21.6, 6.0, 10.0, 25.6, 10.0, 0, fx=True, glow=13)
    w.box(6.2, 21.8, 6.2, 9.8, 25.4, 9.8, 1, fx=True, rot=([8.0, 23.6, 8.0], "y", 45), glow=13)
    w.box(6.5, 22.1, 6.5, 9.5, 25.1, 9.5, 1, fx=True, rot=([8.0, 23.6, 8.0], "x", 45), glow=13)
    # Floating tilted gold-crimson rune halo nodes orbiting the orb
    w.box(4.6, 23.2, 7.6, 5.4, 24.0, 8.4, 2, fx=True, glow=12)
    w.box(10.6, 23.2, 7.6, 11.4, 24.0, 8.4, 2, fx=True, glow=12)
    w.box(7.6, 23.2, 4.6, 8.4, 24.0, 5.4, 2, fx=True, glow=12)
    w.box(7.6, 23.2, 10.6, 8.4, 24.0, 11.4, 2, fx=True, glow=12)

    display = {
        "gui": view([12, -24, -40], [0.4, -0.6, 0], 0.35),
        "ground": view([0, 0, 10], [0, 5.6, 0], 0.38),
        "fixed": view([0, 180, 0], [0, -1.2, 0], 0.44),
        "firstperson_righthand": view([10, -36, 12], [1.0, 3.8, -1.6], 0.43),
        "firstperson_lefthand": view([10, 36, -12], [1.0, 3.8, -1.6], 0.43),
        "thirdperson_righthand": view([0, -18, 0], [0, 9.4, 1.2], 0.80),
        "thirdperson_lefthand": view([0, 18, 0], [0, 9.4, 1.2], 0.80),
    }
    w.save(display)


# ===========================================================================
# 3. 地獄の豪剣 (demon_heart_greatsword) — Colossal SYMMETRICAL magma-heart
#    greatsword with glowing orange cracks & wreathing 3D hellfire flames
# ===========================================================================
def build_demon_heart_greatsword():
    name = "demon_heart_greatsword"
    make_static_atlas(TEX_ITEM / f"{name}.png", [
        p_obsidian_cracked(rgba("#1c1218"), rgba("#45303d"), rgba("#59180c"), 301),        # 0: volcanic obsidian spine
        p_obsidian_cracked(rgba("#2e1821"), rgba("#6e3b47"), rgba("#a63210"), 302),        # 1: forged dark-crimson bevel
        p_metal(rgba("#2b232b"), rgba("#665661"), rgba("#120d12"), 303, rivets=True),      # 2: dark iron crossguard
        p_wrap(rgba("#4f131f"), rgba("#8f2438"), rgba("#21060b"), rgba("#d99c38"), 304),   # 3: charred-crimson grip
        p_bone(rgba("#9c8678"), rgba("#decbc0"), rgba("#473933"), 305),                    # 4: ridged bone demon horns
        p_metal(rgba("#b57f28"), rgba("#f0c45e"), rgba("#613f0e"), 306, rivets=True),      # 5: forged tarnished gold
        p_obsidian_cracked(rgba("#211419"), rgba("#52343e"), rgba("#d94c14"), 307),        # 6: cracked blade flat
        p_metal(rgba("#3d2b24"), rgba("#785648"), rgba("#1a100c"), 308),                   # 7: bronze-iron bezel
    ])

    def fx_heart(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase)
        for y in range(16):
            for x in range(16):
                dx, dy = (x - 7.5) / 7.5, (y - 7.5) / 7.5
                r = math.sqrt(dx * dx + dy * dy)
                # Cracked glowing magma heart core (amber center -> fiery orange -> charred crust)
                crack = (abs(dx * 5.0 - math.sin(dy * 3.0) * 1.1) < 0.7) or (abs(dy * 4.0 - dx * 2.0) < 0.55)
                if r < 0.42 + pulse * 0.12:
                    c = mix(rgba("#ff6a1a"), rgba("#ffd266"), (1.0 - r / 0.55) * 0.85)
                elif r < 0.82 or crack:
                    c = mix(rgba("#bf2d0c"), rgba("#ff7b1f"), (0.55 + 0.45 * pulse))
                else:
                    c = rgba("#260c0f")
                px[tx + x, ty + y] = c

    def fx_cracks(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase + 0.6)
        for y in range(16):
            cx = 7.5 + math.sin(y * 0.52 + phase * 0.12) * 3.0
            for x in range(16):
                d = abs(x - cx)
                if d < 1.1:
                    px[tx + x, ty + y] = mix(rgba("#ff6b14"), rgba("#ffd466"), (1.0 - d / 1.1) * (0.65 + 0.35 * pulse))
                elif d < 2.2:
                    px[tx + x, ty + y] = mix(rgba("#7d1c0c"), rgba("#d94411"), 0.5 + 0.5 * pulse)
                else:
                    px[tx + x, ty + y] = rgba("#291318")

    def fx_hellfire(px, tx, ty, phase, f):
        for y in range(16):
            ty_n = y / 15.0  # 0=top tip, 1=bottom base
            for x in range(16):
                # Organic jagged licking hellfire tongues (deep crimson tip -> orange -> warm amber base)
                lick = 0.28 * math.sin(x * 1.15 + phase) + 0.18 * math.cos(x * 0.72 - phase * 1.4)
                env = max(0.0, 1.0 - abs((x - 7.5) / 7.5) ** 1.25)
                h = env * (0.85 + lick)
                if (1.0 - ty_n) > h:
                    px[tx + x, ty + y] = (0, 0, 0, 0)
                else:
                    if ty_n > 0.78:
                        px[tx + x, ty + y] = rgba("#ffaa33")
                    elif ty_n > 0.46:
                        px[tx + x, ty + y] = rgba("#ff5912")
                    else:
                        px[tx + x, ty + y] = rgba("#9c1608")

    def fx_guard_flame(px, tx, ty, phase, f):
        for y in range(16):
            ty_n = y / 15.0
            for x in range(16):
                wave = 0.24 * math.sin(x * 0.95 + phase * 1.2 + 1.0)
                env = max(0.0, 1.0 - abs((x - 7.5) / 7.2) ** 1.3)
                if (1.0 - ty_n) > env * (0.80 + wave):
                    px[tx + x, ty + y] = (0, 0, 0, 0)
                else:
                    px[tx + x, ty + y] = rgba("#ff9f2e") if ty_n > 0.72 else (rgba("#f54e10") if ty_n > 0.40 else rgba("#871306"))

    make_anim_atlas(TEX_ITEM / f"{name}_anim.png", [fx_heart, fx_cracks, fx_hellfire, fx_guard_flame], frames=8, frametime=3)

    w = WeaponBuilder(name)
    # 1. Horned Pommel & Two-Handed Hilt (strictly symmetrical across X=8, Z=8)
    w.box(7.0, -13.0, 7.0, 9.0, -11.6, 9.0, 0, fx=True, glow=12)     # bottom ember gem
    w.box(6.4, -11.8, 6.6, 9.6, -9.6, 9.4, 2)                        # heavy obsidian pommel cap
    w.box(6.0, -10.8, 6.3, 10.0, -9.4, 9.7, 5)                       # forged gold pommel ring
    # Symmetrical bone pommel spurs
    w.sym_box(1.5, -11.4, 7.4, 3.6, -10.0, 8.6, 4, rot_z=22.5)
    # Long charred-crimson leather grip (y = -9.4 .. +1.2)
    w.box(6.95, -9.4, 6.95, 9.05, 1.2, 9.05, 3)
    for ry in (-8.2, -5.4, -2.6, 0.2):
        w.box(6.65, ry, 6.65, 9.35, ry + 0.75, 9.35, 5)

    # 2. ABYSSAL DEMON HEART CORE CROSSGUARD — Origin Point (y = 1.0 .. 7.8)
    w.box(4.8, 1.0, 6.0, 11.2, 7.4, 10.0, 2)                         # heavy obsidian heart bezel
    w.box(5.4, 1.6, 5.6, 10.6, 6.8, 10.4, 5)                         # forged gold rim frame
    # Pulsing cracked MAGMA HEART CORE protruding symmetrically on BOTH faces (-Z and +Z)!
    w.box(5.9, 2.1, 5.35, 10.1, 6.3, 10.65, 0, fx=True, glow=13)
    # Diagonal obsidian rib-claws gripping the magma heart on both faces
    for sz in (5.2, 10.45):
        w.sym_box(1.5, 1.8, sz, 2.3, 3.8, sz + 0.35, 0, rot_z=45, origin_y=4.2)
        w.sym_box(1.5, 4.6, sz, 2.3, 6.6, sz + 0.35, 0, rot_z=-45, origin_y=4.2)

    # Symmetrical sweeping obsidian & gold winged crossguard (sweeping fiercely UPWARD!)
    w.sym_box(2.6, 2.4, 6.5, 7.6, 5.4, 9.5, 2, rot_z=-22.5, origin_y=4.0)
    w.sym_box(3.0, 1.9, 6.9, 7.0, 2.8, 9.1, 5, rot_z=-22.5, origin_y=4.0)
    # Symmetrical ridged bone-ivory demon horn quillon tips flaring boldly UP & OUTWARD!
    w.sym_box(6.4, 4.0, 7.0, 9.2, 6.6, 9.0, 4, rot_z=-22.5, origin_y=4.8)
    w.sym_box(7.4, 5.8, 7.2, 9.4, 10.6, 8.8, 4, rot_z=0, origin_y=6.5)

    # 3. Colossal Symmetrical Broad Obsidian Blade with Orange Magma Cracks (y = 6.8 .. 31.6)
    # Stepped thick central volcanic obsidian spine + glowing orange magma heart-vein rising straight from guard!
    w.box(6.2, 6.8, 6.75, 9.8, 22.8, 9.25, 0)                        # main thick obsidian spine
    w.box(6.7, 22.4, 6.9, 9.3, 27.6, 9.1, 0)                         # upper spine taper
    w.box(7.2, 27.2, 7.1, 8.8, 30.2, 8.9, 0)                         # tip spine
    # Central glowing orange magma fissure running continuously out of the demon heart core!
    w.box(7.2, 6.8, 6.62, 8.8, 23.0, 9.38, 1, fx=True, glow=12)
    w.box(7.45, 22.6, 6.78, 8.55, 27.8, 9.22, 1, fx=True, glow=12)

    # Broad symmetrical stepped cutting wings (wider near guard, subtle Gothic notches, broad commanding tip!)
    w.sym_box(1.7, 7.0, 7.25, 4.7, 17.5, 8.75, 6)                    # wide lower cracked blade wing
    w.sym_box(4.4, 7.2, 7.55, 5.1, 17.0, 8.45, 1)                    # beveled crimson-steel outer edge
    w.sym_box(1.5, 17.0, 7.3, 4.3, 23.6, 8.7, 6)                     # upper mid blade wing
    w.sym_box(4.0, 17.2, 7.58, 4.7, 23.0, 8.42, 1)                   # upper bevel
    # Subtle gold-bronze fuller clasps breaking up the long blade silhouette
    w.sym_box(1.8, 12.2, 6.95, 4.6, 13.1, 9.05, 5)
    w.sym_box(1.6, 19.8, 7.0, 4.2, 20.6, 9.0, 5)

    # Symmetrical diagonal orange magma cracks branching outward across the blade faces!
    for my in (9.0, 14.2, 18.6):
        w.sym_box(1.2, my, 7.12, 3.8, my + 1.0, 8.88, 1, fx=True, rot_z=22.5, origin_y=my + 0.5, glow=12)

    # Symmetrical Gothic broad spearhead tip (y = 23.2 .. 31.6)
    w.sym_box(0.8, 23.4, 7.38, 3.6, 26.8, 8.62, 1)
    w.sym_box(0.4, 26.4, 7.48, 2.5, 29.0, 8.52, 1)
    w.box(7.0, 28.6, 7.55, 9.0, 30.8, 8.45, 1)
    w.box(7.45, 30.4, 7.68, 8.55, 31.6, 8.32, 1, fx=True, glow=12)

    # 4. Wreathing 3D Hellfire Flame Fins (symmetrical cutout animated flames!)
    # Guard flames roaring upward off both horned quillons
    w.sym_box(5.0, 5.8, 7.85, 8.8, 12.0, 8.15, 3, fx=True, glow=13)
    # Lower, mid, and upper symmetrical hellfire tongues licking upward along BOTH blade edges
    w.sym_box(4.6, 8.0, 7.88, 7.6, 14.6, 8.12, 2, fx=True, glow=13)
    w.sym_box(4.3, 14.0, 7.88, 7.1, 20.6, 8.12, 2, fx=True, glow=13)
    w.sym_box(3.4, 20.0, 7.88, 6.0, 26.2, 8.12, 3, fx=True, glow=13)
    # Thin cross-plane subtle hellfire shimmer behind/in front of magma core
    w.box(4.5, 4.5, 5.05, 11.5, 9.5, 5.25, 3, fx=True, glow=12)
    w.box(4.5, 4.5, 10.75, 11.5, 9.5, 10.95, 3, fx=True, glow=12)

    display = {
        "gui": view([10, -18, -42], [-0.8, -0.6, 0], 0.32),
        "ground": view([0, 0, 10], [0, 6.8, 0], 0.38),
        "fixed": view([0, 180, 0], [0, -1.6, 0], 0.42),
        "firstperson_righthand": view([12, -38, 12], [1.3, 3.8, -1.6], 0.41),
        "firstperson_lefthand": view([12, 38, -12], [1.3, 3.8, -1.6], 0.41),
        "thirdperson_righthand": view([0, -90, 0], [0, 10.2, 1.0], 0.88),
        "thirdperson_lefthand": view([0, 90, 0], [0, 10.2, 1.0], 0.88),
    }
    w.save(display)


if __name__ == "__main__":
    build_guapal_scythe()
    build_agra_staff()
    build_demon_heart_greatsword()
    print("Generated 3 Cataclysm-grade 3D weapon models, 64x64 textures, and 32x256 animated FX strips.")
