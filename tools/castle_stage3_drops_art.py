"""Generate Stage 3 drop item assets for Elisabeth's Castle:
  - dark_knight_sword (Cataclysm-grade 3D obsidian/gold/violet greatsword model + 64x64 atlas + 32x256 animated FX)
  - torn_grimoire     (16x16 shaded pixel-art icon + generated item model)
  - vampire_fang      (16x16 shaded pixel-art icon + generated item model)
  - castle_stage3_drops_icons.png preview sheet

Run from solarion root: python tools/castle_stage3_drops_art.py
"""
from pathlib import Path
import json
import math
import sys
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_ITEM = ASSETS / "textures/item"
MODELS_ITEM = ASSETS / "models/item"
OUT_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]
for d in (TEX_ITEM, MODELS_ITEM, *OUT_DIRS):
    d.mkdir(parents=True, exist_ok=True)

sys.path.insert(0, str(ROOT / "tools"))
import castle_weapons_3d as cw


def build_dark_knight_sword():
    name = "dark_knight_sword"
    # Tile 0: obsidian blade core, 1: silver-violet beveled edge, 2: dark wrought armor steel,
    # Tile 3: crimson leather grip wrap, 4: recessed steel fuller, 5: antique embossed gold trim, 6: ruby pommel
    painters = [
        cw.p_obsidian_cracked(cw.rgba("#211b2d"), cw.rgba("#463a5c"), cw.rgba("#0f0b17"), 301),
        cw.p_metal(cw.rgba("#6e6885"), cw.rgba("#c9c2e8"), cw.rgba("#2b2538"), 302, stripe=True),
        cw.p_metal(cw.rgba("#292333"), cw.rgba("#4d435e"), cw.rgba("#110d18"), 303, rivets=True),
        cw.p_wrap(cw.rgba("#5c162b"), cw.rgba("#8f2442"), cw.rgba("#300914"), cw.rgba("#c79b42"), 304),
        cw.p_reaper_blade(cw.rgba("#1a1524"), cw.rgba("#4d4066"), cw.rgba("#0d0a14"), cw.rgba("#b56bff"), 305),
        cw.p_metal(cw.rgba("#b88d32"), cw.rgba("#ffe287"), cw.rgba("#5e4214"), 306, rivets=True),
        cw.p_metal(cw.rgba("#8c1631"), cw.rgba("#ff4d72"), cw.rgba("#380612"), 307),
    ]
    cw.make_static_atlas(TEX_ITEM / f"{name}.png", painters)

    def fx_gem(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase)
        for y in range(16):
            for x in range(16):
                dx = (x - 7.5) / 7.5
                dy = (y - 7.5) / 7.5
                d = math.hypot(dx, dy)
                if d < 0.42:
                    px[tx + x, ty + y] = cw.mix(cw.rgba("#b94fff"), cw.rgba("#f5d9ff"), (1 - d / 0.42) * (0.6 + 0.4 * pulse))
                elif d < 0.85:
                    px[tx + x, ty + y] = cw.mix(cw.rgba("#4e148a"), cw.rgba("#b03dff"), 0.5 + 0.5 * pulse)
                else:
                    px[tx + x, ty + y] = cw.rgba("#1d0833")

    def fx_rune(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase + 0.7)
        for y in range(16):
            cx = 7.5 + math.sin(y * 0.65 + phase * 0.15) * 1.4
            for x in range(16):
                d = abs(x - cx)
                glyph = (y % 4 in (1, 2)) and (abs(x - 7.5) < 3.6)
                if d < 1.1 or (glyph and x % 2 == 0):
                    px[tx + x, ty + y] = cw.mix(cw.rgba("#9f3dff"), cw.rgba("#f0cfff"), 0.55 + 0.45 * pulse)
                elif d < 2.3:
                    px[tx + x, ty + y] = cw.mix(cw.rgba("#3f1266"), cw.rgba("#7b24cc"), 0.5 + 0.5 * pulse)
                else:
                    px[tx + x, ty + y] = cw.rgba("#180c24")

    cw.make_anim_atlas(TEX_ITEM / f"{name}_anim.png", [fx_gem, fx_rune, None, None], frames=8, frametime=3)

    w = cw.WeaponBuilder(name)
    # 1. Spiked Gothic Pommel & Two-Handed Hilt (y = -13.0 .. +2.2)
    w.box(7.1, -13.0, 7.1, 8.9, -11.4, 8.9, 6)                      # ruby pommel finial
    w.box(6.4, -11.5, 6.6, 9.6, -9.2, 9.4, 2)                       # dark steel pommel cap
    w.box(6.0, -10.7, 6.2, 10.0, -9.5, 9.8, 5)                      # gold pommel collar
    w.sym_box(1.6, -11.0, 7.45, 3.0, -9.8, 8.55, 5, rot_z=22.5)     # twin gold pommel spurs
    # Wrapped crimson leather grip + antique gold rings
    w.box(7.0, -9.2, 7.0, 9.0, 1.8, 9.0, 3)
    for ry in (-7.8, -5.0, -2.2, 0.6):
        w.box(6.7, ry, 6.7, 9.3, ry + 0.7, 9.3, 5)

    # 2. Ornate Gothic Cruciform Crossguard (matching DarkKnightModel, y = 1.6 .. 6.6)
    w.box(5.4, 1.6, 6.3, 10.6, 5.8, 9.7, 2)                         # heavy obsidian cross-block
    w.box(5.8, 2.0, 6.0, 10.2, 5.4, 10.0, 5)                        # embossed gold bezel
    w.box(6.4, 2.5, 5.7, 9.6, 4.9, 10.3, 0, fx=True, glow=12)       # pulsing violet Chaos core jewel
    # Sweeping dark steel & gold quillon wings curving sharply upward
    w.sym_box(2.5, 2.4, 6.8, 7.2, 4.8, 9.2, 2, rot_z=-22.5, origin_y=3.6)
    w.sym_box(2.8, 1.9, 7.1, 6.8, 2.7, 8.9, 5, rot_z=-22.5, origin_y=3.6)
    w.sym_box(6.4, 3.6, 7.1, 8.8, 5.4, 8.9, 5, rot_z=-22.5, origin_y=4.4)
    w.sym_box(7.2, 5.0, 7.25, 8.7, 7.8, 8.75, 5)                    # sharp vertical gold wing-tips
    # Central rain-guard crest overlapping blade root
    w.box(6.6, 5.4, 6.5, 9.4, 7.4, 9.5, 5)
    w.box(7.2, 5.8, 6.35, 8.8, 7.2, 9.65, 0, fx=True, glow=11)

    # 3. Colossal Obsidian Greatsword Blade with Violet Chaos Fuller (y = 6.2 .. 31.4)
    w.box(6.5, 6.2, 6.9, 9.5, 23.6, 9.1, 0)                         # thick obsidian spine
    w.box(6.9, 23.2, 7.05, 9.1, 27.6, 8.95, 0)                      # upper spine taper
    w.box(7.3, 27.2, 7.2, 8.7, 29.8, 8.8, 0)                        # tip spine
    # Recessed pulsing violet Chaos rune channel running continuously up the fuller
    w.box(7.35, 7.2, 6.76, 8.65, 23.4, 9.24, 1, fx=True, glow=12)
    w.box(7.55, 23.0, 6.92, 8.45, 27.4, 9.08, 1, fx=True, glow=12)
    # Broad stepped steel-obsidian blade wings + bright beveled cutting edges
    w.sym_box(1.4, 6.4, 7.32, 3.9, 17.6, 8.68, 4)                   # lower etched fuller wing
    w.sym_box(3.7, 6.6, 7.58, 4.5, 17.2, 8.42, 1)                   # crisp silver-violet bevel
    w.sym_box(1.2, 17.2, 7.36, 3.4, 24.0, 8.64, 4)                  # upper blade wing
    w.sym_box(3.2, 17.4, 7.60, 4.0, 23.6, 8.40, 1)                  # upper bevel
    # Antique gold fuller clasps
    w.sym_box(1.5, 11.4, 7.02, 3.8, 12.2, 8.98, 5)
    w.sym_box(1.3, 18.8, 7.06, 3.5, 19.6, 8.94, 5)
    # Gothic pointed spearhead tip
    w.sym_box(0.7, 23.6, 7.42, 2.8, 26.8, 8.58, 1)
    w.sym_box(0.35, 26.4, 7.52, 1.9, 29.0, 8.48, 1)
    w.box(7.15, 28.4, 7.60, 8.85, 30.6, 8.40, 1)
    w.box(7.55, 30.2, 7.72, 8.45, 31.4, 8.28, 1, fx=True, glow=12)

    display = {
        "gui": cw.view([10, -18, -42], [-0.6, -0.5, 0], 0.34),
        "ground": cw.view([0, 0, 10], [0, 6.6, 0], 0.38),
        "fixed": cw.view([0, 180, 0], [0, -1.5, 0], 0.42),
        "firstperson_righthand": cw.view([-4, -98, 3], [2.0, 3.0, -4.4], 0.54),
        "firstperson_lefthand": cw.view([-4, -98, 3], [2.0, 3.0, -4.4], 0.54),
        "thirdperson_righthand": cw.view([0, -90, 0], [0, 10.0, 1.0], 0.86),
        "thirdperson_lefthand": cw.view([0, 90, 0], [0, 10.0, 1.0], 0.86),
    }
    w.save(display)


def draw_grid_icon(rows: list[str], palette: dict[str, tuple[int, int, int, int]], out_path: Path):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in palette:
                px[x, y] = palette[ch]
    img.save(out_path)
    return img


def build_2d_icons():
    # 1. Torn Grimoire (16x16 tattered violet-black leather tome, antique gold clasps, torn rune pages)
    grimoire_pal = {
        "O": (20, 13, 28, 255),     # deep outline
        "D": (50, 27, 66, 255),     # dark violet leather
        "L": (84, 46, 107, 255),    # lit leather cover
        "H": (122, 74, 145, 255),   # leather highlight
        "G": (214, 168, 68, 255),   # antique gold trim
        "Y": (252, 224, 132, 255),  # bright gold highlight
        "S": (128, 92, 34, 255),    # gold shadow
        "P": (235, 220, 186, 255),  # parchment page
        "C": (196, 176, 136, 255),  # aged page shade
        "K": (146, 126, 94, 255),   # torn edge shadow
        "V": (184, 82, 255, 255),   # arcane violet rune
        "W": (242, 204, 255, 255),  # rune bright core
    }
    grimoire_rows = [
        "................",
        "..OOOOOOOO......",
        ".OGLLLLLLLOO....",
        ".OGLHLLLLPPOO...",
        ".OLLDDLLPPPPPO..",
        ".OLLGGGGCPPVPO..",
        ".ODLGYGSPPWVPO..",
        ".ODLGGGGPPVPPCO.",
        ".ODLLLLLPPPCKPO.",
        ".ODLDDLLPPCK.O..",
        ".ODDDDLLPK.P....",
        ".OGGDDGCK..O....",
        ".OGGOGGO........",
        "..OO.OO.........",
        "................",
        "................",
    ]
    g_img = draw_grid_icon(grimoire_rows, grimoire_pal, TEX_ITEM / "torn_grimoire.png")
    (MODELS_ITEM / "torn_grimoire.json").write_text(
        json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/torn_grimoire"}}, indent=2) + "\n",
        encoding="utf-8",
    )

    # 2. Vampire Fang (16x16 curved gleaming ivory fang angled diagonally + small crimson blood tip)
    fang_pal = {
        "O": (42, 32, 40, 255),     # dark bone outline
        "B": (148, 132, 138, 255),  # root shadow gray
        "M": (204, 192, 192, 255),  # bone mid
        "I": (240, 232, 228, 255),  # ivory
        "W": (255, 252, 248, 255),  # glossy white ridge
        "R": (166, 16, 40, 255),    # deep blood crimson
        "C": (228, 32, 62, 255),    # vivid blood highlight
        "P": (255, 138, 158, 255),  # blood specular dot
    }
    fang_rows = [
        "................",
        "..........OO....",
        "........OOBBO...",
        ".......OBBMBBO..",
        "......OBMIIMMO..",
        ".....OMIIWWMO...",
        "....OMIIWWIO....",
        "....OMIWWIO.....",
        "...OMIWWIO......",
        "...OMIWIO.......",
        "...OMRIO........",
        "...OCRO.........",
        "..ORCO..........",
        "..OCP...........",
        "...O............",
        "................",
    ]
    f_img = draw_grid_icon(fang_rows, fang_pal, TEX_ITEM / "vampire_fang.png")
    (MODELS_ITEM / "vampire_fang.json").write_text(
        json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/vampire_fang"}}, indent=2) + "\n",
        encoding="utf-8",
    )

    # Preview sheet showing both 2D icons large + 32px slot + 16px actual scale
    font = None
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/segoeui.ttf"):
        if Path(fp).exists():
            try:
                font = (ImageFont.truetype(fp, 20), ImageFont.truetype(fp, 15))
                break
            except Exception:
                pass
    if font is None:
        df = ImageFont.load_default()
        font = (df, df)

    sheet = Image.new("RGBA", (760, 340), (16, 12, 24, 255))
    d = ImageDraw.Draw(sheet)
    d.text((22, 16), "Stage 3 Castle Drops — 2D Material Icons (16x16)", fill=(244, 236, 252), font=font[0])
    for idx, (label, sub, img) in enumerate((
        ("破れた魔導書 / Torn Grimoire", "自律型魔導書 40% ドロップ", g_img),
        ("ヴァンパイアの牙 / Vampire Fang", "エイマ 20% ドロップ", f_img),
    )):
        x0 = 24 + idx * 366
        d.rectangle([x0, 58, x0 + 344, 314], fill=(32, 26, 44, 255), outline=(92, 72, 122, 255), width=2)
        d.text((x0 + 14, 70), label, fill=(244, 236, 252), font=font[1])
        d.text((x0 + 14, 92), sub, fill=(198, 184, 218), font=font[1])
        # Large 160x160 nearest-neighbor preview
        d.rectangle([x0 + 16, 126, x0 + 180, 290], fill=(139, 139, 139, 255), outline=(55, 55, 55, 255), width=2)
        sheet.alpha_composite(img.resize((160, 160), Image.Resampling.NEAREST), (x0 + 18, 128))
        # 64px preview + 32px slot preview
        d.rectangle([x0 + 206, 126, x0 + 274, 194], fill=(139, 139, 139, 255), outline=(255, 255, 255, 255), width=2)
        sheet.alpha_composite(img.resize((64, 64), Image.Resampling.NEAREST), (x0 + 208, 128))
        d.text((x0 + 208, 198), "4x", fill=(224, 214, 238), font=font[1])
        d.rectangle([x0 + 206, 230, x0 + 242, 266], fill=(139, 139, 139, 255), outline=(255, 255, 255, 255), width=2)
        sheet.alpha_composite(img.resize((32, 32), Image.Resampling.NEAREST), (x0 + 208, 232))
        d.text((x0 + 250, 239), "2x (32px)", fill=(224, 214, 238), font=font[1])

    for out_dir in OUT_DIRS:
        sheet.save(out_dir / "castle_stage3_drops_icons.png")
    print("Generated dark_knight_sword (3D), torn_grimoire (2D), vampire_fang (2D), and icon preview sheet.")


if __name__ == "__main__":
    build_dark_knight_sword()
    build_2d_icons()
