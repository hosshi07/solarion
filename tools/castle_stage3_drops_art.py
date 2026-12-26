"""Generate Stage 3 drop item assets for Elisabeth's Castle:
  - dark_knight_sword (faithful Cataclysm-grade 3D replica of DarkKnightModel's straight silver-slate
                       & gold claymore with glowing rose-crimson/pinkish-purple fuller core)
  - torn_grimoire     (16x16 shaded pixel-art icon + generated item model)
  - vampire_fang      (16x16 shaded pixel-art icon + generated item model)
  - nosferatu_orb     (16x16 lavish antique-gold filigree crimson orb icon + generated item model)
  - castle_stage3_drops_icons.png preview sheet (all 3 icons at 10x, 4x, and 2x 32px slot)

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
    # Palette faithfully mirrors DarkKnightModel's Row 6 sword in castle_mobs_art.py & dark_knight_preview.png:
    # Tile 0: cool silver-slate steel body (#47415c / #7f7a98 / #1c1826)
    # Tile 1: crisp razor-bright silver edge (#d2d0e3 / #f0eef9 / #74708a)
    # Tile 2: noble forged antique gold (#c79a38 / #ffe588 / #6e4e14)
    # Tile 3: deep burgundy-crimson leather grip (#591020 / #8a1c34 / #2b060f)
    # Tile 4: dark steel inner frame/seam (#2a2538 / #58526e / #120f1c)
    # Tile 5: pale lavender-silver needle tip (#9b96b8 / #dedcf0 / #443f5c)
    painters = [
        cw.p_metal(cw.rgba("#47415c"), cw.rgba("#8e88a6"), cw.rgba("#1f1b2b"), 401, stripe=False),
        cw.p_metal(cw.rgba("#c4c1d6"), cw.rgba("#f2f0fc"), cw.rgba("#787491"), 402, stripe=True),
        cw.p_metal(cw.rgba("#c99d3b"), cw.rgba("#ffe78f"), cw.rgba("#6b4c14"), 403, rivets=True),
        cw.p_wrap(cw.rgba("#5e1226"), cw.rgba("#94203f"), cw.rgba("#2b0711"), cw.rgba("#c99d3b"), 404),
        cw.p_metal(cw.rgba("#2a2538"), cw.rgba("#5c5575"), cw.rgba("#110e1a"), 405, rivets=False),
        cw.p_metal(cw.rgba("#9b96b8"), cw.rgba("#e6e3f5"), cw.rgba("#4e4969"), 406, stripe=False),
    ]
    cw.make_static_atlas(TEX_ITEM / f"{name}.png", painters)

    # Tile 0: glowing rose-pinkish-purple gem inset (crossguard & pommel)
    def fx_rose_gem(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase)
        for y in range(16):
            for x in range(16):
                d = math.hypot((x - 7.5) / 7.5, (y - 7.5) / 7.5)
                if d < 0.42:
                    px[tx + x, ty + y] = cw.mix(cw.rgba("#ff4da6"), cw.rgba("#ffe0f4"), (1 - d / 0.42) * (0.65 + 0.35 * pulse))
                elif d < 0.86:
                    px[tx + x, ty + y] = cw.mix(cw.rgba("#7d1249"), cw.rgba("#e62e8a"), 0.55 + 0.45 * pulse)
                else:
                    px[tx + x, ty + y] = cw.rgba("#2c081c")

    # Tile 1: Dark Knight's signature glowing pinkish-crimson fuller channel with rhythmic dark notches!
    def fx_rose_fuller(px, tx, ty, phase, f):
        pulse = 0.5 + 0.5 * math.sin(phase + 0.8)
        for y in range(16):
            notch = (y % 4 == 0)
            for x in range(16):
                d = abs(x - 7.5) / 7.5
                if notch and d < 0.38:
                    px[tx + x, ty + y] = cw.mix(cw.rgba("#5c0f38"), cw.rgba("#a81e62"), pulse)
                elif d < 0.35:
                    px[tx + x, ty + y] = cw.mix(cw.rgba("#ff5fb0"), cw.rgba("#ffdbf0"), 0.55 + 0.45 * pulse)
                elif d < 0.72:
                    px[tx + x, ty + y] = cw.mix(cw.rgba("#b81f66"), cw.rgba("#ff3d8c"), 0.5 + 0.5 * pulse)
                else:
                    px[tx + x, ty + y] = cw.rgba("#4a1432")

    cw.make_anim_atlas(TEX_ITEM / f"{name}_anim.png", [fx_rose_gem, fx_rose_fuller, None, None], frames=8, frametime=3)

    w = cw.WeaponBuilder(name)

    # 1. Square noble gold pommel (pommel 3x3x3 feel — clean bevel, NO horned spurs!)
    w.box(6.2, -13.0, 6.2, 9.8, -9.8, 9.8, 2)                        # solid square gold pommel block
    w.box(6.8, -13.4, 6.8, 9.2, -12.8, 9.2, 2)                       # bottom pommel cap bevel
    # Subtle recessed rose-crimson jewel inset on front/back faces of pommel
    w.box(7.2, -12.1, 5.95, 8.8, -10.7, 10.05, 0, fx=True, glow=12)
    w.box(5.95, -12.1, 7.2, 10.05, -10.7, 8.8, 0, fx=True, glow=12)

    # 2. Slender deep burgundy-crimson leather grip (hilt 2x2x6 feel — clean knightly two-hand grip)
    w.box(6.9, -9.8, 6.9, 9.1, 0.2, 9.1, 3)
    w.box(6.65, -9.8, 6.65, 9.35, -9.1, 9.35, 2)                     # lower grip ferrule
    w.box(6.75, -5.0, 6.75, 9.25, -4.5, 9.25, 4)                     # subtle dark steel grip divider
    w.box(6.65, -0.45, 6.65, 9.35, 0.2, 9.35, 2)                     # upper grip ferrule

    # 3. Crisp STRAIGHT Golden Cruciform Crossguard (guard_h 7x2x2 + guard_v 3x7x2 feel — ZERO demon horns!)
    w.box(5.7, 0.1, 6.2, 10.3, 2.9, 9.8, 2)                          # central gold guard block
    w.box(6.2, 2.6, 6.45, 9.8, 4.1, 9.55, 2)                         # vertical stepped rain-guard collar
    # Straight perpendicular horizontal golden crossbar arms
    w.sym_box(2.3, 0.55, 6.65, 6.6, 2.45, 9.35, 2)                   # straight gold quillon bars
    w.sym_box(6.2, 0.2, 6.35, 7.5, 2.8, 9.65, 2)                     # clean square gold end-caps
    # Subtle noble rose-pink diamond crest centered on the crossguard
    w.box(7.1, 0.75, 5.9, 8.9, 2.25, 10.1, 0, fx=True, glow=12)

    # 4. Long, Straight, Parallel-Edged Silver-Slate Steel Blade (blade 2x4x18 feel — sleek claymore!)
    # Central dark-steel fuller backing frame (parallel straight walls from y=3.6 to y=24.4)
    w.box(6.3, 3.6, 7.15, 9.7, 24.4, 8.85, 0)                        # main parallel slate-steel body
    # Continuous glowing pinkish-purple / rose-crimson fuller channel running straight down BOTH faces!
    w.box(7.2, 4.2, 6.96, 8.8, 24.0, 9.04, 1, fx=True, glow=13)
    # Crisp parallel raised dark-steel fuller rim strips flanking the glowing channel
    w.sym_box(0.82, 3.9, 7.04, 1.38, 24.2, 8.96, 4)
    # Subtle gold ricasso collar bar at blade base (classic knightly silhouette)
    w.box(5.9, 3.6, 6.9, 10.1, 4.6, 9.1, 2)
    # Clean, razor-straight parallel bright silver outer cutting edges (ZERO jagged wings or fins!)
    w.sym_box(1.65, 4.2, 7.42, 2.7, 24.2, 8.58, 0)                   # flat steel blade bevel
    w.sym_box(2.55, 4.4, 7.62, 3.15, 24.0, 8.38, 1)                  # crisp bright silver razor edge

    # 5. Slender Straight Needle-Point Tip (blade_tip 1x2x6 feel — unmistakable Dark Knight signature!)
    w.box(6.75, 24.2, 7.28, 9.25, 26.2, 8.72, 5)                     # tapered shoulder collar
    w.sym_box(1.05, 24.0, 7.62, 2.15, 25.8, 8.38, 1)                 # chamfered edge transition
    w.box(7.1, 25.8, 7.42, 8.9, 29.0, 8.58, 5)                       # sleek narrow silver-lavender needle blade
    w.box(7.45, 26.0, 7.34, 8.55, 29.2, 8.66, 1, fx=True, glow=13)   # glowing rose-pink tip spine
    w.box(7.45, 28.8, 7.56, 8.55, 31.6, 8.44, 1)                     # razor needle tip
    w.box(7.72, 29.6, 7.48, 8.28, 31.8, 8.52, 0, fx=True, glow=13)   # glowing pink pinpoint tip

    display = {
        "gui": cw.view([10, -18, -42], [-0.4, -0.4, 0], 0.35),
        "ground": cw.view([0, 0, 10], [0, 6.8, 0], 0.40),
        "fixed": cw.view([0, 180, 0], [0, -1.4, 0], 0.42),
        # Tall vertical side/thickness profile showing straight blade, glowing rose fuller, & gold crossguard!
        "firstperson_righthand": cw.view([-4, -98, 3], [2.0, 3.0, -4.4], 0.56),
        "firstperson_lefthand": cw.view([-4, -98, 3], [2.0, 3.0, -4.4], 0.56),
        "thirdperson_righthand": cw.view([0, -90, 0], [0, 10.0, 1.0], 0.88),
        "thirdperson_lefthand": cw.view([0, 90, 0], [0, 10.0, 1.0], 0.88),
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
        "O": (20, 13, 28, 255),
        "D": (50, 27, 66, 255),
        "L": (84, 46, 107, 255),
        "H": (122, 74, 145, 255),
        "G": (214, 168, 68, 255),
        "Y": (252, 224, 132, 255),
        "S": (128, 92, 34, 255),
        "P": (235, 220, 186, 255),
        "C": (196, 176, 136, 255),
        "K": (146, 126, 94, 255),
        "V": (184, 82, 255, 255),
        "W": (242, 204, 255, 255),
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
        "O": (42, 32, 40, 255),
        "B": (148, 132, 138, 255),
        "M": (204, 192, 192, 255),
        "I": (240, 232, 228, 255),
        "W": (255, 252, 248, 255),
        "R": (166, 16, 40, 255),
        "C": (228, 32, 62, 255),
        "P": (255, 138, 158, 255),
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

    # 3. Nosferatu Orb (16x16 lavish antique-gold gothic filigree cradling a glowing crimson jewel sphere)
    orb_pal = {
        "O": (34, 12, 22, 255),     # dark gothic outline
        "S": (118, 78, 22, 255),    # antique gold shadow
        "G": (214, 164, 52, 255),   # ornate gold
        "Y": (255, 228, 128, 255),  # bright gold glint
        "D": (92, 10, 28, 255),     # deep ruby shadow
        "R": (186, 18, 48, 255),    # rich crimson ruby
        "C": (242, 46, 82, 255),    # vivid glowing scarlet
        "P": (255, 146, 168, 255),  # bright rose inner shine
        "W": (255, 232, 238, 255),  # glossy jewel specular
    }
    orb_rows = [
        ".......OO.......",
        "......OYYO......",
        ".....OOGGOO.....",
        "...OOSGYYGSOO...",
        "..OGGOORROOGGO..",
        ".OGSORWPPRROSGO.",
        ".OYSORWCCPRROYO.",
        ".OGSORCCCCRRSGO.",
        ".OGSODCRRRRDSGO.",
        "..OGSORCCDRRGO..",
        "..OOGSORDDSGOO..",
        "...OOGGDDGGOO...",
        "....OOSGGSOO....",
        ".....OGYYGO.....",
        "....OSSGGSSO...",
        ".....OOOOOO.....",
    ]
    # Ensure exact 16-char row lengths
    orb_rows = [r.ljust(16, ".")[:16] for r in orb_rows]
    o_img = draw_grid_icon(orb_rows, orb_pal, TEX_ITEM / "nosferatu_orb.png")
    (MODELS_ITEM / "nosferatu_orb.json").write_text(
        json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/nosferatu_orb"}}, indent=2) + "\n",
        encoding="utf-8",
    )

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

    sheet = Image.new("RGBA", (1126, 340), (16, 12, 24, 255))
    d = ImageDraw.Draw(sheet)
    d.text((22, 16), "Stage 3 Castle Drops & Chest Material — 2D Icons (16x16)", fill=(244, 236, 252), font=font[0])
    for idx, (label, sub, img) in enumerate((
        ("破れた魔導書 / Torn Grimoire", "自律型魔導書 40% ドロップ", g_img),
        ("ヴァンパイアの牙 / Vampire Fang", "エイマ 20% ドロップ", f_img),
        ("ノスフェラトゥの宝珠 / Nosferatu Orb", "城の各宝箱に確定1個", o_img),
    )):
        x0 = 24 + idx * 366
        d.rectangle([x0, 58, x0 + 344, 314], fill=(32, 26, 44, 255), outline=(92, 72, 122, 255), width=2)
        d.text((x0 + 14, 70), label, fill=(244, 236, 252), font=font[1])
        d.text((x0 + 14, 92), sub, fill=(198, 184, 218), font=font[1])
        d.rectangle([x0 + 16, 126, x0 + 180, 290], fill=(139, 139, 139, 255), outline=(55, 55, 55, 255), width=2)
        sheet.alpha_composite(img.resize((160, 160), Image.Resampling.NEAREST), (x0 + 18, 128))
        d.rectangle([x0 + 206, 126, x0 + 274, 194], fill=(139, 139, 139, 255), outline=(255, 255, 255, 255), width=2)
        sheet.alpha_composite(img.resize((64, 64), Image.Resampling.NEAREST), (x0 + 208, 128))
        d.text((x0 + 208, 198), "4x", fill=(224, 214, 238), font=font[1])
        d.rectangle([x0 + 206, 230, x0 + 242, 266], fill=(139, 139, 139, 255), outline=(255, 255, 255, 255), width=2)
        sheet.alpha_composite(img.resize((32, 32), Image.Resampling.NEAREST), (x0 + 208, 232))
        d.text((x0 + 250, 239), "2x (32px)", fill=(224, 214, 238), font=font[1])

    for out_dir in OUT_DIRS:
        sheet.save(out_dir / "castle_stage3_drops_icons.png")
    print("Generated faithful dark_knight_sword (3D), torn_grimoire, vampire_fang, nosferatu_orb, and preview sheet.")


if __name__ == "__main__":
    build_dark_knight_sword()
    build_2d_icons()
