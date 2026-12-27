"""Generate 3D models, animated textures, 2D icons, and preview sheets for all 5 Angel-material items:
  1. angelic_lance       (3D lance + glowing spearhead)
  2. chalk_aegis         (3D tower shield + blocking variant + glowing crest)
  3. angelic_staff       (3D winged halo staff + glowing healing orb)
  4. sanctuary_elixir    (2D animated flask icon)
  5. angel_feather_charm (2D animated twin-feather talisman icon)
"""
from pathlib import Path
import json
import math
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX_ITEM = ROOT / "src/main/resources/assets/solarion/textures/item"
MODEL_ITEM = ROOT / "src/main/resources/assets/solarion/models/item"
ART_OUT = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\law_temple_previews")
BUILD_OUT = ROOT / "build/law_temple_previews"
for d in (TEX_ITEM, MODEL_ITEM, ART_OUT, BUILD_OUT):
    d.mkdir(parents=True, exist_ok=True)

def load_font(sz):
    for p in [r"C:\Windows\Fonts\meiryo.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\YuGothM.ttc"]:
        if Path(p).exists():
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()

def lerp_c(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

CHALK_HI = (250, 248, 242)
CHALK_MD = (224, 220, 208)
CHALK_SH = (168, 162, 148)
GOLD_HI = (255, 232, 134)
GOLD_MD = (226, 178, 56)
GOLD_SH = (138, 96, 22)
AZURE_HI = (212, 250, 255)
AZURE_MD = (96, 214, 250)
AZURE_SH = (34, 114, 168)
TEAL_HI = (206, 255, 238)
TEAL_MD = (82, 226, 184)
TEAL_SH = (28, 128, 108)
BRONZE = (86, 62, 28)

def make_material_atlas(name, accent_hi, accent_md, accent_sh):
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    for y in range(32):
        for x in range(32):
            flute = 0.5 + 0.5 * math.sin(x * math.pi / 4.0)
            v = y / 31.0
            col = lerp_c(CHALK_SH, CHALK_HI, 0.35 + 0.48 * flute + 0.12 * (1.0 - v))
            if y in (1, 2, 29, 30):
                col = lerp_c(GOLD_MD, GOLD_HI, flute)
            elif y in (14, 15, 16) and ((x // 2) % 2 == 0):
                col = lerp_c(accent_sh, accent_md, 0.65)
            im.putpixel((x, y), col + (255,))
    for y in range(32):
        for x in range(32):
            edge = min(x, 31 - x, y, 31 - y)
            if edge == 0:
                col = GOLD_SH
            elif edge == 1:
                col = GOLD_HI
            else:
                sheen = 0.5 + 0.5 * math.sin(x * 0.25 + y * 0.22)
                col = lerp_c(GOLD_MD, GOLD_HI, 0.25 + 0.60 * sheen)
                if y in (8, 23) or x in (8, 23):
                    col = lerp_c(GOLD_HI, CHALK_HI, 0.28)
            im.putpixel((32 + x, y), col + (255,))
    for y in range(32):
        for x in range(32):
            u, v = x / 31.0, y / 31.0
            rib = 0.5 + 0.5 * math.sin(y * 1.45)
            col = lerp_c(CHALK_SH, CHALK_HI, 0.38 + 0.58 * rib)
            if u > 0.60:
                col = lerp_c(col, accent_hi, (u - 0.60) / 0.40 * 0.72)
            if v < 0.18:
                col = lerp_c(col, GOLD_HI, 0.82)
            im.putpixel((x, 32 + y), col + (255,))
    for y in range(32):
        for x in range(32):
            if x < 16:
                stripe = ((x + y) // 3) % 2
                col = lerp_c(CHALK_MD, CHALK_HI, 0.75) if stripe == 0 else lerp_c(GOLD_SH, GOLD_MD, 0.55)
            else:
                d_val = y / 31.0
                col = lerp_c(BRONZE, (124, 96, 56), d_val)
            im.putpixel((32 + x, 32 + y), col + (255,))
    im.save(TEX_ITEM / f"{name}.png")
    return im

def make_glow_strip(name, c_hi, c_md, c_edge):
    anim = Image.new("RGBA", (16, 64), (0, 0, 0, 0))
    for f in range(4):
        pulse = 0.55 + 0.45 * math.sin(f * math.tau / 4.0)
        for y in range(16):
            for x in range(16):
                r = math.hypot((x - 7.5) / 7.5, (y - 7.5) / 7.5)
                col = lerp_c(c_md, c_hi, max(0.0, 1.0 - r * 0.72) * 0.62 + 0.32 * pulse)
                if r < 0.32:
                    col = lerp_c(col, (255, 255, 255), 0.72)
                elif r > 0.88:
                    col = lerp_c(c_edge, GOLD_HI, pulse)
                anim.putpixel((x, f * 16 + y), col + (255,))
    anim.save(TEX_ITEM / f"{name}_anim.png")
    (TEX_ITEM / f"{name}_anim.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 4, "interpolate": True}}, indent=2), encoding="utf-8")

def all_faces(uv, tex="#main"):
    return {k: {"uv": uv, "texture": tex} for k in ("north", "south", "east", "west", "up", "down")}

def box(name, f, t, uv, tex="#main", rot=None):
    el = {"name": name, "from": f, "to": t, "faces": all_faces(uv, tex)}
    if rot:
        el["rotation"] = rot
    return el

UV_CHALK = [0.2, 0.2, 7.8, 7.8]
UV_GOLD = [8.2, 0.2, 15.8, 7.8]
UV_WING = [0.2, 8.2, 7.8, 15.8]
UV_GRIP = [8.2, 8.2, 11.8, 15.8]
UV_DARK = [12.2, 8.2, 15.8, 15.8]
UV_GLOW = [0, 0, 16, 16]

# ---------------------------------------------------------------------------
# 1. angelic_lance (審判の聖槍)
# ---------------------------------------------------------------------------
lance_tex = make_material_atlas("angelic_lance", AZURE_HI, AZURE_MD, AZURE_SH)
make_glow_strip("angelic_lance", AZURE_HI, AZURE_MD, GOLD_MD)
lance_el = [
    box("pommel_spike", [7.5, -13.0, 7.5], [8.5, -10.8, 8.5], UV_GOLD),
    box("pommel_gem", [7.2, -10.8, 7.2], [8.8, -9.2, 8.8], UV_GLOW, "#glow",
        rot={"origin": [8, -10.0, 8], "axis": "z", "angle": 45}),
    box("shaft_low", [7.4, -9.4, 7.4], [8.6, 2.0, 8.6], UV_GRIP),
    box("band_mid", [7.0, 1.8, 7.0], [9.0, 2.8, 9.0], UV_GOLD),
    box("shaft_hi", [7.35, 2.8, 7.35], [8.65, 11.2, 8.65], UV_CHALK),
    box("guard_collar", [6.6, 10.8, 6.6], [9.4, 12.6, 9.4], UV_GOLD),
    box("guard_core", [7.1, 11.3, 6.3], [8.9, 13.0, 9.7], UV_GLOW, "#glow",
        rot={"origin": [8, 12.1, 8], "axis": "z", "angle": 45}),
    # Swept wing guards
    box("wing_l", [2.6, 11.6, 7.55], [7.2, 13.2, 8.45], UV_WING,
        rot={"origin": [7.0, 12.4, 8.0], "axis": "z", "angle": 22.5}),
    box("wing_r", [8.8, 11.6, 7.55], [13.4, 13.2, 8.45], UV_WING,
        rot={"origin": [9.0, 12.4, 8.0], "axis": "z", "angle": -22.5}),
    box("wing_l_lo", [4.2, 10.4, 7.7], [7.0, 11.5, 8.3], UV_GOLD,
        rot={"origin": [6.8, 10.9, 8.0], "axis": "z", "angle": 22.5}),
    box("wing_r_lo", [9.0, 10.4, 7.7], [11.8, 11.5, 8.3], UV_GOLD,
        rot={"origin": [9.2, 10.9, 8.0], "axis": "z", "angle": -22.5}),
    # Long faceted radiant lance head
    box("head_base", [6.8, 12.6, 7.25], [9.2, 16.5, 8.75], UV_GOLD),
    box("head_mid", [7.0, 16.2, 7.4], [9.0, 22.0, 8.6], UV_GLOW, "#glow"),
    box("head_edge", [7.45, 13.0, 7.05], [8.55, 25.0, 8.95], UV_CHALK),
    box("head_tip", [7.4, 24.4, 7.55], [8.6, 29.0, 8.45], UV_GLOW, "#glow"),
    box("head_point", [7.7, 28.6, 7.75], [8.3, 31.6, 8.25], UV_GOLD),
]
(MODEL_ITEM / "angelic_lance.json").write_text(json.dumps({
    "textures": {"main": "solarion:item/angelic_lance", "glow": "solarion:item/angelic_lance_anim", "particle": "solarion:item/angelic_lance"},
    "elements": lance_el,
    "display": {
        "gui": {"rotation": [0, 0, -45], "translation": [-1.2, -1.2, 0], "scale": [0.46, 0.46, 0.46]},
        "ground": {"rotation": [0, 0, 45], "translation": [0, 4.0, 0], "scale": [0.42, 0.42, 0.42]},
        "fixed": {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_righthand": {"rotation": [6, 0, 0], "translation": [0, 2.2, 0.8], "scale": [0.76, 0.76, 0.76]},
        "thirdperson_lefthand": {"rotation": [6, 0, 0], "translation": [0, 2.2, 0.8], "scale": [0.76, 0.76, 0.76]},
        "firstperson_righthand": {"rotation": [-12, -14, 6], "translation": [0.8, 1.4, -0.5], "scale": [0.58, 0.58, 0.58]},
        "firstperson_lefthand": {"rotation": [-12, 14, -6], "translation": [-0.8, 1.4, -0.5], "scale": [0.58, 0.58, 0.58]},
    },
}, indent=2), encoding="utf-8")

# ---------------------------------------------------------------------------
# 2. chalk_aegis (守護の白亜盾) + blocking variant
# ---------------------------------------------------------------------------
aegis_tex = make_material_atlas("chalk_aegis", AZURE_HI, AZURE_MD, AZURE_SH)
make_glow_strip("chalk_aegis", AZURE_HI, AZURE_MD, GOLD_MD)
aegis_el = [
    # Main tower shield slab
    box("shield_core", [2.6, 1.0, 7.1], [13.4, 15.6, 8.9], UV_CHALK),
    box("shield_lower", [4.2, -1.6, 7.2], [11.8, 1.2, 8.8], UV_CHALK),
    box("shield_point", [6.2, -3.4, 7.3], [9.8, -1.4, 8.7], UV_GOLD),
    # Embossed gold border rims
    box("rim_top", [2.0, 15.0, 6.8], [14.0, 16.6, 9.2], UV_GOLD),
    box("rim_l", [1.6, 1.0, 6.8], [2.9, 15.4, 9.2], UV_GOLD),
    box("rim_r", [13.1, 1.0, 6.8], [14.4, 15.4, 9.2], UV_GOLD),
    box("rim_bl", [3.0, -1.5, 6.9], [4.5, 1.5, 9.1], UV_GOLD,
        rot={"origin": [3.8, 0.0, 8.0], "axis": "z", "angle": -22.5}),
    box("rim_br", [11.5, -1.5, 6.9], [13.0, 1.5, 9.1], UV_GOLD,
        rot={"origin": [12.2, 0.0, 8.0], "axis": "z", "angle": 22.5}),
    # Raised golden cross & glowing diamond boss on front face (-Z)
    box("cross_v", [7.1, -1.2, 6.35], [8.9, 15.0, 7.2], UV_GOLD),
    box("cross_h", [2.8, 8.2, 6.35], [13.2, 10.0, 7.2], UV_GOLD),
    box("gem_boss", [6.4, 7.5, 5.65], [9.6, 10.7, 6.45], UV_GLOW, "#glow",
        rot={"origin": [8.0, 9.1, 6.05], "axis": "z", "angle": 45}),
    # Side sculpted wing plates
    box("wing_l", [0.4, 11.4, 7.3], [2.5, 14.8, 8.7], UV_WING,
        rot={"origin": [2.2, 13.0, 8.0], "axis": "z", "angle": 22.5}),
    box("wing_r", [13.5, 11.4, 7.3], [15.6, 14.8, 8.7], UV_WING,
        rot={"origin": [13.8, 13.0, 8.0], "axis": "z", "angle": -22.5}),
    # Rear dark bronze handle grip (+Z)
    box("grip_top", [7.0, 10.2, 8.9], [9.0, 11.2, 11.6], UV_DARK),
    box("grip_bot", [7.0, 5.8, 8.9], [9.0, 6.8, 11.6], UV_DARK),
    box("grip_bar", [7.1, 6.8, 10.6], [8.9, 10.2, 11.7], UV_GRIP),
]
(MODEL_ITEM / "chalk_aegis.json").write_text(json.dumps({
    "textures": {"main": "solarion:item/chalk_aegis", "glow": "solarion:item/chalk_aegis_anim", "particle": "solarion:item/chalk_aegis"},
    "elements": aegis_el,
    "overrides": [{"predicate": {"blocking": 1}, "model": "solarion:item/chalk_aegis_blocking"}],
    "display": {
        "gui": {"rotation": [12, 152, 0], "translation": [0, 0.2, 0], "scale": [0.76, 0.76, 0.76]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3.2, 0], "scale": [0.45, 0.45, 0.45]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0.4, 0], "scale": [0.72, 0.72, 0.72]},
        "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [1.8, 0.0, 2.2], "scale": [0.85, 0.85, 0.85]},
        "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [-1.8, 0.0, 2.2], "scale": [0.85, 0.85, 0.85]},
        "firstperson_righthand": {"rotation": [0, 168, 4], "translation": [-0.5, 0.2, -1.0], "scale": [0.68, 0.68, 0.68]},
        "firstperson_lefthand": {"rotation": [0, 192, -4], "translation": [0.5, 0.2, -1.0], "scale": [0.68, 0.68, 0.68]},
    },
}, indent=2), encoding="utf-8")

(MODEL_ITEM / "chalk_aegis_blocking.json").write_text(json.dumps({
    "parent": "solarion:item/chalk_aegis",
    "display": {
        "thirdperson_righthand": {"rotation": [32, 128, 8], "translation": [1.2, 1.5, 3.4], "scale": [0.85, 0.85, 0.85]},
        "thirdperson_lefthand": {"rotation": [32, -128, -8], "translation": [-1.2, 1.5, 3.4], "scale": [0.85, 0.85, 0.85]},
        "firstperson_righthand": {"rotation": [6, 178, 0], "translation": [-1.8, 1.6, 0.6], "scale": [0.74, 0.74, 0.74]},
        "firstperson_lefthand": {"rotation": [6, 182, 0], "translation": [1.8, 1.6, 0.6], "scale": [0.74, 0.74, 0.74]},
    },
}, indent=2), encoding="utf-8")

# ---------------------------------------------------------------------------
# 3. angelic_staff (慈愛の錫杖)
# ---------------------------------------------------------------------------
staff_tex = make_material_atlas("angelic_staff", TEAL_HI, TEAL_MD, TEAL_SH)
make_glow_strip("angelic_staff", TEAL_HI, TEAL_MD, GOLD_MD)
staff_el = [
    box("end_cap", [7.3, -10.5, 7.3], [8.7, -8.8, 8.7], UV_GOLD),
    box("shaft_low", [7.4, -8.8, 7.4], [8.6, 3.0, 8.6], UV_GRIP),
    box("ring_mid", [7.0, 2.8, 7.0], [9.0, 3.8, 9.0], UV_GOLD),
    box("shaft_hi", [7.35, 3.8, 7.35], [8.65, 11.4, 8.65], UV_CHALK),
    box("neck", [6.6, 11.0, 6.6], [9.4, 12.6, 9.4], UV_GOLD),
    # Healing halo ring centered Y=16.2, R=3.4 (seamless octagon)
    box("halo_t", [6.6, 19.2, 7.6], [9.4, 19.9, 8.4], UV_GOLD),
    box("halo_b", [6.6, 12.5, 7.6], [9.4, 13.2, 8.4], UV_GOLD),
    box("halo_l", [4.4, 14.8, 7.6], [5.1, 17.6, 8.4], UV_GOLD),
    box("halo_r", [10.9, 14.8, 7.6], [11.6, 17.6, 8.4], UV_GOLD),
    box("halo_tl", [4.6, 18.1, 7.6], [7.2, 18.8, 8.4], UV_GOLD, rot={"origin": [5.9, 18.45, 8.0], "axis": "z", "angle": 45}),
    box("halo_tr", [8.8, 18.1, 7.6], [11.4, 18.8, 8.4], UV_GOLD, rot={"origin": [10.1, 18.45, 8.0], "axis": "z", "angle": -45}),
    box("halo_bl", [4.6, 13.6, 7.6], [7.2, 14.3, 8.4], UV_GOLD, rot={"origin": [5.9, 13.95, 8.0], "axis": "z", "angle": -45}),
    box("halo_br", [8.8, 13.6, 7.6], [11.4, 14.3, 8.4], UV_GOLD, rot={"origin": [10.1, 13.95, 8.0], "axis": "z", "angle": 45}),
    # Floating radiant emerald-cyan healing orb inside the halo
    box("orb_core", [6.6, 14.8, 6.6], [9.4, 17.6, 9.4], UV_GLOW, "#glow",
        rot={"origin": [8.0, 16.2, 8.0], "axis": "z", "angle": 45}),
    # Delicate twin angel wings framing the halo
    box("sw_l1", [1.2, 16.4, 7.6], [5.2, 18.0, 8.4], UV_WING, rot={"origin": [4.9, 17.2, 8.0], "axis": "z", "angle": -22.5}),
    box("sw_r1", [10.8, 16.4, 7.6], [14.8, 18.0, 8.4], UV_WING, rot={"origin": [11.1, 17.2, 8.0], "axis": "z", "angle": 22.5}),
    box("sw_l2", [2.4, 14.4, 7.7], [5.2, 15.6, 8.3], UV_GLOW, "#glow", rot={"origin": [4.9, 15.0, 8.0], "axis": "z", "angle": 0}),
    box("sw_r2", [10.8, 14.4, 7.7], [13.6, 15.6, 8.3], UV_GLOW, "#glow", rot={"origin": [11.1, 15.0, 8.0], "axis": "z", "angle": 0}),
]
(MODEL_ITEM / "angelic_staff.json").write_text(json.dumps({
    "textures": {"main": "solarion:item/angelic_staff", "glow": "solarion:item/angelic_staff_anim", "particle": "solarion:item/angelic_staff"},
    "elements": staff_el,
    "display": {
        "gui": {"rotation": [0, 0, -45], "translation": [-0.5, -0.5, 0], "scale": [0.58, 0.58, 0.58]},
        "ground": {"rotation": [0, 0, 45], "translation": [0, 3.6, 0], "scale": [0.48, 0.48, 0.48]},
        "fixed": {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.58, 0.58, 0.58]},
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 1.8, 0.8], "scale": [0.78, 0.78, 0.78]},
        "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 1.8, 0.8], "scale": [0.78, 0.78, 0.78]},
        "firstperson_righthand": {"rotation": [-10, -16, 4], "translation": [0.7, 1.2, -0.4], "scale": [0.64, 0.64, 0.64]},
        "firstperson_lefthand": {"rotation": [-10, 16, -4], "translation": [-0.7, 1.2, -0.4], "scale": [0.64, 0.64, 0.64]},
    },
}, indent=2), encoding="utf-8")

# ---------------------------------------------------------------------------
# 4. sanctuary_elixir (2D Animated Flask 16x64, 4 frames)
# ---------------------------------------------------------------------------
elixir_frames = []
elixir_strip = Image.new("RGBA", (16, 64), (0, 0, 0, 0))
for f in range(4):
    fr = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fr)
    glow = 0.5 + 0.5 * math.sin(f * math.tau / 4.0)
    # Stopper & gold neck
    fd.rectangle([6, 1, 9, 2], fill=GOLD_HI, outline=GOLD_SH)
    fd.rectangle([6, 3, 9, 5], fill=CHALK_HI, outline=GOLD_MD)
    # Ornate round chalk-and-gold flask body
    fd.ellipse([3, 5, 12, 14], fill=CHALK_MD, outline=GOLD_SH)
    fd.ellipse([4, 6, 11, 13], fill=lerp_c(AZURE_SH, AZURE_MD, 0.45 + 0.35 * glow))
    # Swirling golden nectar core
    fd.ellipse([5, 8, 10, 12], fill=lerp_c(GOLD_MD, (255, 252, 214), 0.45 + 0.45 * glow))
    # Tiny side gold wing ears
    fd.polygon([(3, 7), (1, 5), (1, 8), (3, 9)], fill=GOLD_HI, outline=GOLD_SH)
    fd.polygon([(12, 7), (14, 5), (14, 8), (12, 9)], fill=GOLD_HI, outline=GOLD_SH)
    # Crisp glass highlight & floating sparkle
    fd.point((6, 7), fill=(255, 255, 255, 255))
    fd.point((6, 8), fill=(255, 255, 255, 255))
    if f in (0, 2):
        fd.point((10, 4), fill=AZURE_HI)
    else:
        fd.point((5, 3), fill=GOLD_HI)
    elixir_frames.append(fr)
    elixir_strip.paste(fr, (0, f * 16))
elixir_strip.save(TEX_ITEM / "sanctuary_elixir.png")
(TEX_ITEM / "sanctuary_elixir.png.mcmeta").write_text(
    json.dumps({"animation": {"frametime": 5, "interpolate": True}}, indent=2), encoding="utf-8")
(MODEL_ITEM / "sanctuary_elixir.json").write_text(
    json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/sanctuary_elixir"}}, indent=2), encoding="utf-8")

# ---------------------------------------------------------------------------
# 5. angel_feather_charm (2D Animated Twin-Feather Talisman 16x64, 4 frames)
# ---------------------------------------------------------------------------
charm_frames = []
charm_strip = Image.new("RGBA", (16, 64), (0, 0, 0, 0))
for f in range(4):
    fr = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fr)
    glow = 0.5 + 0.5 * math.sin(f * math.tau / 4.0)
    # Golden binding ring behind feathers
    fd.ellipse([4, 2, 11, 9], outline=GOLD_SH, width=1)
    fd.ellipse([4, 1, 11, 8], outline=GOLD_HI, width=1)
    # Left & right feathered plumes
    fd.polygon([(7, 8), (2, 4), (1, 11), (5, 13)], fill=CHALK_HI, outline=CHALK_SH)
    fd.polygon([(8, 8), (13, 4), (14, 11), (10, 13)], fill=CHALK_HI, outline=CHALK_SH)
    fd.line([(6, 9), (3, 12)], fill=AZURE_MD, width=1)
    fd.line([(9, 9), (12, 12)], fill=AZURE_MD, width=1)
    # Central glowing cyan diamond gem
    gem_col = lerp_c(AZURE_MD, (255, 255, 255), 0.35 + 0.55 * glow)
    fd.polygon([(7, 5), (10, 8), (7, 11), (4, 8)], fill=GOLD_MD, outline=GOLD_SH)
    fd.polygon([(7, 6), (9, 8), (7, 10), (5, 8)], fill=gem_col)
    fd.point((7, 7), fill=(255, 255, 255, 255))
    # Floating golden tassel
    fd.line([(7, 11), (7, 14)], fill=GOLD_HI, width=1)
    fd.point((7, 14), fill=GOLD_SH)
    charm_frames.append(fr)
    charm_strip.paste(fr, (0, f * 16))
charm_strip.save(TEX_ITEM / "angel_feather_charm.png")
(TEX_ITEM / "angel_feather_charm.png.mcmeta").write_text(
    json.dumps({"animation": {"frametime": 5, "interpolate": True}}, indent=2), encoding="utf-8")
(MODEL_ITEM / "angel_feather_charm.json").write_text(
    json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/angel_feather_charm"}}, indent=2), encoding="utf-8")

# ---------------------------------------------------------------------------
# 6. Render 3D & 2D Preview Sheets
# ---------------------------------------------------------------------------
def rot3(p, rx, ry, rz):
    x, y, z = p
    if rx:
        c, s = math.cos(rx), math.sin(rx); y, z = y * c - z * s, y * s + z * c
    if ry:
        c, s = math.cos(ry), math.sin(ry); x, z = x * c + z * s, -x * s + z * c
    if rz:
        c, s = math.cos(rz), math.sin(rz); x, y = x * c - y * s, x * s + y * c
    return (x, y, z)

def sample_tile(atlas, uv, tex_key, glow_rgb):
    if tex_key == "#glow":
        return glow_rgb, True
    u0, v0, u1, v1 = [int(v * 4) for v in uv]
    u0 = max(0, min(63, u0)); u1 = max(u0 + 1, min(64, u1))
    v0 = max(0, min(63, v0)); v1 = max(v0 + 1, min(64, v1))
    rs = gs = bs = n = 0
    for yy in range(v0, v1, 2):
        for xx in range(u0, u1, 2):
            c = atlas.getpixel((xx, yy))
            rs += c[0]; gs += c[1]; bs += c[2]; n += 1
    return (rs // n, gs // n, bs // n), False

def render_model(elements, atlas, glow_rgb, size, yaw=0, pitch=8, roll=0, scale_px=10.0, cy_off=20):
    w, h = size
    im = Image.new("RGBA", (w, h), (22, 26, 40, 255))
    d = ImageDraw.Draw(im)
    for y in range(h):
        t = y / max(1, h - 1)
        d.line([(0, y), (w, y)], fill=(int(20 + 20 * t), int(26 + 24 * t), int(44 + 34 * t), 255))
    rx, ry, rz = math.radians(pitch), math.radians(yaw), math.radians(roll)
    quads = []
    for el in elements:
        fx, fy, fz = el["from"]; tx, ty, tz = el["to"]
        vs = {
            "000": (fx - 8, fy - 8, fz - 8), "100": (tx - 8, fy - 8, fz - 8),
            "110": (tx - 8, ty - 8, fz - 8), "010": (fx - 8, ty - 8, fz - 8),
            "001": (fx - 8, fy - 8, tz - 8), "101": (tx - 8, fy - 8, tz - 8),
            "111": (tx - 8, ty - 8, tz - 8), "011": (fx - 8, ty - 8, tz - 8),
        }
        ri = el.get("rotation")
        for k in list(vs.keys()):
            vx, vy, vz = vs[k]
            if ri:
                px, py, pz = ri["origin"][0] - 8, ri["origin"][1] - 8, ri["origin"][2] - 8
                ang = math.radians(ri["angle"]); ax = ri["axis"]
                rv = rot3((vx - px, vy - py, vz - pz),
                          ang if ax == "x" else 0, ang if ax == "y" else 0, ang if ax == "z" else 0)
                vx, vy, vz = rv[0] + px, rv[1] + py, rv[2] + pz
            vs[k] = rot3((vx, vy, vz), rx, ry, rz)
        for fk, ks in [
            ("north", ("000", "010", "110", "100")),
            ("south", ("101", "111", "011", "001")),
            ("west", ("001", "011", "010", "000")),
            ("east", ("100", "110", "111", "101")),
            ("up", ("010", "011", "111", "110")),
            ("down", ("001", "000", "100", "101")),
        ]:
            ps = [vs[k] for k in ks]
            fi = el["faces"][fk]
            base, gl = sample_tile(atlas, fi["uv"], fi["texture"], glow_rgb)
            ax_, ay_, az_ = ps[1][0]-ps[0][0], ps[1][1]-ps[0][1], ps[1][2]-ps[0][2]
            cx_, cy_, cz_ = ps[2][0]-ps[0][0], ps[2][1]-ps[0][1], ps[2][2]-ps[0][2]
            nx, ny, nz = ay_*cz_-az_*cy_, az_*cx_-ax_*cz_, ax_*cy_-ay_*cx_
            nl = max(1e-6, math.sqrt(nx*nx+ny*ny+nz*nz))
            ld = max(0.0, (nx/nl)*(-0.35)+(ny/nl)*(0.65)+(nz/nl)*(0.55))
            sh = 1.04 if gl else (0.70 + 0.36 * ld)
            col = tuple(min(255, int(c * sh)) for c in base)
            quads.append((sum(p[2] for p in ps) * 0.25, ps, col, gl))
    quads.sort(key=lambda q: q[0], reverse=True)
    for _, ps, col, gl in quads:
        pts = [(w * 0.5 + p[0] * scale_px, h * 0.5 + cy_off - p[1] * scale_px) for p in ps]
        edge = (255, 248, 200, 210) if gl else tuple(max(0, int(c * 0.55)) for c in col) + (255,)
        d.polygon(pts, fill=col + (255,), outline=edge)
    return im

f_t, f_l = load_font(22), load_font(16)
sheet3 = Image.new("RGBA", (1540, 860), (14, 17, 28, 255))
sd = ImageDraw.Draw(sheet3)
sd.text((24, 14), "天使素材3D装備プレビュー（審判の聖槍 / 守護の白亜盾 / 慈愛の錫杖）", font=f_t, fill=(255, 240, 190, 255))

rows = [
    ("審判の聖槍 (angelic_lance)", lance_el, lance_tex, (186, 242, 255), 4.2, 6),
    ("守護の白亜盾 (chalk_aegis)", aegis_el, aegis_tex, (186, 242, 255), 8.2, 12),
    ("慈愛の錫杖 (angelic_staff)", staff_el, staff_tex, (162, 255, 224), 6.0, 22),
]
for r_idx, (title, els, tex, grgb, sc, cyo) in enumerate(rows):
    y0 = 58 + r_idx * 265
    sd.text((24, y0), title, font=f_l, fill=(255, 232, 168, 255))
    for c_idx, (lbl, yw, pt, rl) in enumerate([
        ("正面", 0, 6, 0), ("側面", 90, 6, 0), ("背面", 180, 6, 0), ("斜め / GUI", -32, 14, -18 if r_idx != 1 else 0), ("一人称", -14, -10, 4)
    ]):
        im = render_model(els, tex, grgb, (286, 220), yw, pt, rl, sc, cyo)
        px = 24 + c_idx * 300
        py = y0 + 26
        sheet3.paste(im, (px, py))
        sd.rectangle([px, py, px + im.width, py + im.height], outline=(204, 174, 88, 210), width=2)
        sd.text((px + 8, py + 6), lbl, font=f_l, fill=(255, 244, 204, 255))

sheet3.save(ART_OUT / "law_temple_angel_gear_3d_preview.png")
sheet3.save(BUILD_OUT / "law_temple_angel_gear_3d_preview.png")

sheet2 = Image.new("RGBA", (960, 320), (14, 17, 28, 255))
ud = ImageDraw.Draw(sheet2)
ud.text((24, 14), "天使素材2Dアイコンプレビュー（聖域の霊薬 / 天使の羽守り・4フレームアニメーション）", font=f_t, fill=(255, 240, 190, 255))
for r_idx, (lbl, frames) in enumerate([
    ("聖域の霊薬 (sanctuary_elixir)", elixir_frames),
    ("天使の羽守り (angel_feather_charm)", charm_frames),
]):
    y0 = 64 + r_idx * 124
    ud.text((28, y0 + 28), lbl, font=f_l, fill=(242, 236, 218, 255))
    for i, fr in enumerate(frames):
        up = fr.resize((64, 64), Image.NEAREST)
        px = 380 + i * 90
        sheet2.paste(up, (px, y0 + 6), up)
        ud.rectangle([px, y0 + 6, px + 64, y0 + 70], outline=(196, 168, 86, 180), width=1)
        ud.text((px + 20, y0 + 74), f"F{i+1}", font=f_l, fill=(198, 206, 224, 255))
    # 1x actual size preview
    sheet2.paste(frames[0], (780, y0 + 30), frames[0])
    ud.text((772, y0 + 54), "実寸", font=f_l, fill=(198, 206, 224, 255))

sheet2.save(ART_OUT / "law_temple_angel_gear_2d_preview.png")
sheet2.save(BUILD_OUT / "law_temple_angel_gear_2d_preview.png")
print("Generated all 5 Angel-material assets and preview sheets!")
