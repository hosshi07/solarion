"""Generate all 3D models, 2D icons, UI sprites, mob effect icon, and studio previews
for the 7 World Library Arsenal items:
  1. solarion:star_chart_grimoire  (星図の魔導書) — Closed + Open + 64x64 atlas + 5 UI sprites
  2. solarion:chain_grimoire       (鎖の魔導書)   — Closed + Open + 64x64 atlas + 5 UI sprites
  3. solarion:codex_grimoire       (写本の魔導書) — Closed + Open + 64x64 atlas + 5 UI sprites
  4. solarion:quill_rapier         (羽根ペンの細剣) — 3D sculpted weapon + 64x64 atlas
  5. solarion:astrolabe_staff      (天球の杖)     — 3D sculpted weapon + 64x64 atlas
  6. solarion:forbidden_bookmark   (禁書のしおり) — 32x32 2D icon
  7. solarion:wisdom_ink_bottle    (叡智のインク瓶) — 32x32 2D icon + 18x18 mob_effect icon

Run from repo root: python tools/world_library_arsenal_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
MODEL_DIR = ROOT / "src/main/resources/assets/solarion/models/item"
TEX_DIR = ROOT / "src/main/resources/assets/solarion/textures/item"
UI_DIR = ROOT / "src/main/resources/assets/solarion/textures/gui/abilities"
EFF_DIR = ROOT / "src/main/resources/assets/solarion/textures/mob_effect"
ARTIFACT_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be"
)
for d in (MODEL_DIR, TEX_DIR, UI_DIR, EFF_DIR, ARTIFACT_DIR):
    d.mkdir(parents=True, exist_ok=True)


def hx(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def h2(x: int, y: int, seed: int = 0) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


# ---------------------------------------------------------------------------
# Shared Palettes
# ---------------------------------------------------------------------------
GOLD_0, GOLD_1, GOLD_2, GOLD_3 = hx("#754c12"), hx("#b07b24"), hx("#e8be54"), hx("#ffefa8")
PAGE_0, PAGE_1, PAGE_2, PAGE_3 = hx("#b6a78b"), hx("#d4c8ae"), hx("#ece4d0"), hx("#fcf8ec")
CYAN_0, CYAN_1, CYAN_2, CYAN_W = hx("#167aa8"), hx("#3ec7f0"), hx("#8cf0ff"), hx("#f5ffff")
WALNUT_0, WALNUT_1, WALNUT_2, WALNUT_3 = hx("#342014"), hx("#523421"), hx("#6e472e"), hx("#8f6041")
SILV_0, SILV_1, SILV_2, SILV_3 = hx("#526173"), hx("#8fa1b5"), hx("#ccd8e6"), hx("#f6faff")

# Star Chart (Midnight Star Indigo / Brass / Starlight Cyan-Lavender)
STAR_0, STAR_1, STAR_2, STAR_3 = hx("#0a0e24"), hx("#141b40"), hx("#202d66"), hx("#354896")
LAV_1, LAV_2 = hx("#9d88ff"), hx("#d6ccff")

# Chain (Obsidian Iron / Aged Brass / Sealing Amber-Violet)
OBS_0, OBS_1, OBS_2, OBS_3 = hx("#14131c"), hx("#23212e"), hx("#363345"), hx("#504c63")
SEAL_0, SEAL_1, SEAL_2, SEAL_W = hx("#6922a6"), hx("#a44de0"), hx("#d69cff"), hx("#fff0ff")
AMB_1, AMB_2 = hx("#e8922c"), hx("#ffd478")

# Codex (Royal Vellum Ivory / Deep Teal-Emerald / Gold / Sapphire Ink)
VEL_0, VEL_1, VEL_2, VEL_3 = hx("#9e8b6a"), hx("#c2b08d"), hx("#e2d4b8"), hx("#f8f1e0")
EMR_0, EMR_1, EMR_2, EMR_W = hx("#126b62"), hx("#22b8a4"), hx("#76f0de"), hx("#e8fffa")
INK_0, INK_1, INK_2 = hx("#10204d"), hx("#20408f"), hx("#4e84e8")


TILES = {
    "leather":    (0, 0),
    "trim":       (4, 0),
    "pages_edge": (8, 0),
    "page_face":  (12, 0),
    "accent":     (0, 4),
    "core":       (4, 4),
    "spine":      (8, 4),
    "detail":     (12, 4),
}


def make_atlas(tile_fns: dict[str, Any]) -> Image.Image:
    S = 64
    img = Image.new("RGBA", (S, S), (0, 0, 0, 255))
    px = img.load()
    for name, fn in tile_fns.items():
        ux, vy = TILES[name]
        x0, y0 = ux * 4, vy * 4
        for dy in range(16):
            for dx in range(16):
                px[x0 + dx, y0 + dy] = fn(dx, dy)
    return img


def tile_uv(name: str, pad: float = 0.08) -> list[float]:
    ux, vy = TILES[name]
    return [ux + pad, vy + pad, ux + 4 - pad, vy + 4 - pad]


VALID_ANGLES = {-45.0, -22.5, 0.0, 22.5, 45.0}


def box_elem(name: str, frm, to, tile_map, rot=None, shade: bool = True) -> dict[str, Any]:
    assert all(-16 <= c <= 32 for c in list(frm) + list(to)), f"OOB bounds in {name}: {frm} {to}"
    assert all(frm[k] <= to[k] for k in range(3)), f"from > to in {name}: {frm} {to}"
    faces = {}
    default_t = tile_map if isinstance(tile_map, str) else tile_map.get("all", "leather")
    for f in ("north", "south", "east", "west", "up", "down"):
        tname = default_t if isinstance(tile_map, str) else tile_map.get(f, default_t)
        faces[f] = {"uv": tile_uv(tname), "texture": "#tex"}
    el: dict[str, Any] = {"name": name, "from": frm, "to": to, "shade": shade, "faces": faces}
    if rot is not None:
        assert float(rot["angle"]) in VALID_ANGLES, f"Invalid MC 1.20.1 angle in {name}: {rot['angle']}"
        el["rotation"] = rot
    return el


def gold_tile(x, y):
    if y <= 1 or (x == 1 and y < 12):
        return GOLD_3
    if y >= 14 or x == 15:
        return GOLD_0
    return GOLD_2 if ((x + y) % 3 != 0 and h2(x, y, 13) > 0.25) else GOLD_1


def pages_edge_tile(x, y):
    if x == 0 or x == 15:
        return GOLD_1
    if y % 3 == 0:
        return PAGE_0
    if y % 3 == 1 and h2(x, y, 21) > 0.35:
        return PAGE_3
    return PAGE_2 if y % 3 == 1 else PAGE_1


def core_tile_factory(c0, c1, c2, cw):
    def fn(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if abs(x - 7.5) + abs(y - 7.5) < 3.0:
            return cw
        if d < 5.0:
            return c2 if (x + y) < 16 else c1
        return c1 if d < 6.8 else c0
    return fn


CLOSED_DISPLAY = {
    "gui": {"rotation": [24, 146, 0], "translation": [0.0, 0.2, 0.0], "scale": [0.95, 0.95, 0.95]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0], "scale": [0.55, 0.55, 0.55]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [8, 152, -6], "translation": [-1.2, 4.2, -0.8], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [8, -152, 6], "translation": [1.2, 4.2, -0.8], "scale": [0.68, 0.68, 0.68]},
    "thirdperson_righthand": {"rotation": [64, 16, -24], "translation": [0.0, 2.6, 1.8], "scale": [0.62, 0.62, 0.62]},
    "thirdperson_lefthand": {"rotation": [64, -16, 24], "translation": [0.0, 2.6, 1.8], "scale": [0.62, 0.62, 0.62]},
}

OPEN_DISPLAY = {
    "gui": {"rotation": [16, 156, 0], "translation": [0.0, -0.4, 0.0], "scale": [0.78, 0.78, 0.78]},
    "ground": {"rotation": [0, 0, 12], "translation": [0, 4.5, 0], "scale": [0.65, 0.65, 0.65]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0.5], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [16, 158, -4], "translation": [-0.8, 4.4, -0.8], "scale": [0.66, 0.66, 0.66]},
    "firstperson_lefthand": {"rotation": [16, -158, 4], "translation": [0.8, 4.4, -0.8], "scale": [0.66, 0.66, 0.66]},
    "thirdperson_righthand": {"rotation": [48, 18, -14], "translation": [0.0, 3.2, 1.8], "scale": [0.68, 0.68, 0.68]},
    "thirdperson_lefthand": {"rotation": [48, -18, 14], "translation": [0.0, 3.2, 1.8], "scale": [0.68, 0.68, 0.68]},
}


def closed_base(trim_tile: str = "trim") -> list[dict[str, Any]]:
    return [
        box_elem("pages_main", [3.9, 2.3, 6.2], [12.3, 13.7, 9.8], "pages_edge"),
        box_elem("pages_gild_edge", [12.15, 2.4, 6.45], [12.45, 13.6, 9.55], trim_tile),
        box_elem("cover_front", [3.2, 1.8, 5.1], [12.8, 14.2, 6.2], "leather"),
        box_elem("cover_back", [3.2, 1.8, 9.8], [12.8, 14.2, 10.9], "leather"),
        box_elem("trim_ft", [3.7, 13.3, 4.88], [12.3, 13.85, 5.12], trim_tile),
        box_elem("trim_fb", [3.7, 2.15, 4.88], [12.3, 2.7, 5.12], trim_tile),
        box_elem("trim_fl", [3.7, 2.7, 4.88], [4.25, 13.3, 5.12], trim_tile),
        box_elem("trim_fr", [11.75, 2.7, 4.88], [12.3, 13.3, 5.12], trim_tile),
        box_elem("trim_bt", [3.7, 13.3, 10.88], [12.3, 13.85, 11.12], trim_tile),
        box_elem("trim_bb", [3.7, 2.15, 10.88], [12.3, 2.7, 11.12], trim_tile),
        box_elem("trim_bl", [3.7, 2.7, 10.88], [4.25, 13.3, 11.12], trim_tile),
        box_elem("trim_br", [11.75, 2.7, 10.88], [12.3, 13.3, 11.12], trim_tile),
        box_elem("corner_ftl", [3.08, 12.85, 4.80], [4.55, 14.32, 6.26], trim_tile),
        box_elem("corner_ftr", [11.45, 12.85, 4.80], [12.92, 14.32, 6.26], trim_tile),
        box_elem("corner_fbl", [3.08, 1.68, 4.80], [4.55, 3.15, 6.26], trim_tile),
        box_elem("corner_fbr", [11.45, 1.68, 4.80], [12.92, 3.15, 6.26], trim_tile),
        box_elem("corner_btl", [3.08, 12.85, 9.74], [4.55, 14.32, 11.20], trim_tile),
        box_elem("corner_btr", [11.45, 12.85, 9.74], [12.92, 14.32, 11.20], trim_tile),
        box_elem("corner_bbl", [3.08, 1.68, 9.74], [4.55, 3.15, 11.20], trim_tile),
        box_elem("corner_bbr", [11.45, 1.68, 9.74], [12.92, 3.15, 11.20], trim_tile),
        box_elem("spine_body", [2.45, 1.9, 5.4], [3.4, 14.1, 10.6], "spine"),
        box_elem("spine_band_1", [2.25, 12.4, 5.28], [3.38, 13.05, 10.72], trim_tile),
        box_elem("spine_band_2", [2.25, 9.6, 5.28], [3.38, 10.25, 10.72], trim_tile),
        box_elem("spine_band_3", [2.25, 5.75, 5.28], [3.38, 6.4, 10.72], trim_tile),
        box_elem("spine_band_4", [2.25, 2.95, 5.28], [3.38, 3.6, 10.72], trim_tile),
        box_elem("spine_gem_bz", [2.16, 7.2, 7.2], [2.52, 8.8, 8.8], trim_tile),
        box_elem("spine_gem", [2.08, 7.45, 7.45], [2.32, 8.55, 8.55], "core", shade=False),
        box_elem("lock_strap", [12.1, 7.1, 5.05], [12.95, 8.9, 10.95], trim_tile),
        box_elem("lock_buckle", [12.78, 6.85, 6.8], [13.22, 9.15, 9.2], trim_tile),
        box_elem("lock_core", [13.06, 7.4, 7.45], [13.30, 8.6, 8.55], "core", shade=False),
        box_elem("back_seal_a", [6.7, 6.7, 10.88], [9.3, 9.3, 11.24], trim_tile),
        box_elem("back_seal_b", [7.15, 7.15, 11.08], [8.85, 8.85, 11.34], "core", shade=False,
                 rot={"origin": [8.0, 8.0, 11.2], "axis": "z", "angle": 45}),
    ]


def open_base() -> list[dict[str, Any]]:
    lrot = {"origin": [7.8, 8.0, 9.2], "axis": "y", "angle": -22.5}
    rrot = {"origin": [8.2, 8.0, 9.2], "axis": "y", "angle": 22.5}
    return [
        box_elem("spine", [6.9, 2.2, 8.4], [9.1, 13.8, 10.2], {"all": "spine", "up": "trim", "down": "trim"}),
        box_elem("spine_bezel", [7.3, 6.8, 9.95], [8.7, 9.2, 10.55], "trim"),
        box_elem("spine_core", [7.55, 7.25, 10.4], [8.45, 8.75, 10.75], "core", shade=False),
        box_elem("spine_bot_cap", [6.7, 1.9, 8.2], [9.3, 2.6, 10.35], "trim"),
        box_elem("spine_top_cap", [6.7, 13.4, 8.2], [9.3, 14.1, 10.35], "trim"),
        box_elem("cover_l", [1.2, 2.3, 8.5], [7.8, 13.7, 9.35], {"all": "leather", "west": "trim"}, rot=lrot),
        box_elem("corner_lt", [0.95, 12.6, 8.3], [2.45, 13.95, 9.55], "trim", rot=lrot),
        box_elem("corner_lb", [0.95, 2.05, 8.3], [2.45, 3.4, 9.55], "trim", rot=lrot),
        box_elem("pages_l", [1.7, 2.85, 7.3], [7.7, 13.15, 8.55], {"all": "pages_edge", "north": "page_face"}, rot=lrot),
        box_elem("leaf_l", [2.1, 3.15, 6.9], [7.55, 12.85, 7.32], "page_face",
                 rot={"origin": [7.8, 8.0, 8.8], "axis": "y", "angle": -22.5}),
        box_elem("cover_r", [8.2, 2.3, 8.5], [14.8, 13.7, 9.35], {"all": "leather", "east": "trim"}, rot=rrot),
        box_elem("corner_rt", [13.55, 12.6, 8.3], [15.05, 13.95, 9.55], "trim", rot=rrot),
        box_elem("corner_rb", [13.55, 2.05, 8.3], [15.05, 3.4, 9.55], "trim", rot=rrot),
        box_elem("pages_r", [8.3, 2.85, 7.3], [14.3, 13.15, 8.55], {"all": "pages_edge", "north": "page_face"}, rot=rrot),
        box_elem("leaf_r", [8.45, 3.15, 6.9], [13.9, 12.85, 7.32], "page_face",
                 rot={"origin": [8.2, 8.0, 8.8], "axis": "y", "angle": 22.5}),
        box_elem("clasp_l", [0.75, 7.3, 7.0], [1.65, 8.7, 9.45], "trim", rot=lrot),
        box_elem("clasp_r", [14.35, 7.3, 7.0], [15.25, 8.7, 9.45], "trim", rot=rrot),
    ]


def save_grimoire(gr_id: str, atlas: Image.Image, closed_extras: list, open_extras: list, title: str):
    atlas.save(TEX_DIR / f"{gr_id}.png")
    closed = {
        "credit": f"Solarion - {title} (Closed)",
        "parent": "minecraft:block/block",
        "textures": {"tex": f"solarion:item/{gr_id}", "particle": "#tex"},
        "display": CLOSED_DISPLAY,
        "overrides": [{"predicate": {"solarion:open": 1.0}, "model": f"solarion:item/{gr_id}_open"}],
        "elements": closed_base() + closed_extras,
    }
    opened = {
        "credit": f"Solarion - {title} (Open)",
        "parent": "minecraft:block/block",
        "textures": {"tex": f"solarion:item/{gr_id}", "particle": "#tex"},
        "display": OPEN_DISPLAY,
        "elements": open_base() + open_extras,
    }
    (MODEL_DIR / f"{gr_id}.json").write_text(json.dumps(closed, indent=2), encoding="utf-8")
    (MODEL_DIR / f"{gr_id}_open.json").write_text(json.dumps(opened, indent=2), encoding="utf-8")
    return closed, opened


# ---------------------------------------------------------------------------
# 1. Three New Grimoires
# ---------------------------------------------------------------------------
def build_star_chart_grimoire():
    atlas = make_atlas({
        "leather": lambda x, y: (
            GOLD_2 if ((x == 1 or x == 14) and 1 <= y <= 14) or ((y == 1 or y == 14) and 1 <= x <= 14) else
            CYAN_W if (x, y) in ((4, 4), (11, 5), (6, 11), (12, 11)) else
            STAR_0 if x in (0, 15) or y in (0, 15) else
            STAR_3 if h2(x, y, 71) > 0.72 else STAR_2 if h2(x, y, 71) > 0.32 else STAR_1
        ),
        "trim": gold_tile,
        "pages_edge": pages_edge_tile,
        "page_face": lambda x, y: (
            PAGE_0 if x in (0, 15) or y in (0, 15) else
            CYAN_1 if abs(math.hypot(x - 7.5, y - 7.5) - 4.5) < 0.6 else
            INK_1 if ((x == 7 or y == 7) and 2 <= x <= 13 and 2 <= y <= 13) else
            GOLD_2 if (x, y) in ((4, 4), (11, 4), (5, 11), (10, 10)) else
            PAGE_3 if h2(x, y, 73) > 0.5 else PAGE_2
        ),
        "accent": lambda x, y: LAV_2 if (x + y) % 3 == 0 else LAV_1,
        "core": core_tile_factory(CYAN_0, CYAN_1, CYAN_2, CYAN_W),
        "spine": lambda x, y: (
            GOLD_3 if y in (3, 12) else GOLD_2 if y in (2, 4, 11, 13) else
            STAR_0 if x in (0, 15) else STAR_3 if x in (7, 8) and y in (7, 8) else STAR_1
        ),
        "detail": lambda x, y: STAR_3 if (x + y) % 2 == 0 else STAR_2,
    })
    closed_extras = [
        # Brass astrolabe ring relief & crosshair pointers on closed cover
        box_elem("dial_t", [5.8, 10.6, 4.76], [10.2, 11.2, 5.12], "trim"),
        box_elem("dial_b", [5.8, 4.8, 4.76], [10.2, 5.4, 5.12], "trim"),
        box_elem("dial_l", [5.1, 5.4, 4.76], [5.7, 10.6, 5.12], "trim"),
        box_elem("dial_r", [10.3, 5.4, 4.76], [10.9, 10.6, 5.12], "trim"),
        box_elem("dial_d1", [6.1, 6.1, 4.72], [9.9, 9.9, 5.06], "accent", shade=False,
                 rot={"origin": [8.0, 8.0, 4.88], "axis": "z", "angle": 45}),
        box_elem("dial_in", [6.5, 6.5, 4.68], [9.5, 9.5, 5.04], "leather",
                 rot={"origin": [8.0, 8.0, 4.85], "axis": "z", "angle": 45}),
        box_elem("star_core", [7.15, 7.15, 4.48], [8.85, 8.85, 4.96], "core", shade=False,
                 rot={"origin": [8.0, 8.0, 4.72], "axis": "z", "angle": 45}),
        # 4 cardinal star pins
        box_elem("pin_n", [7.65, 11.5, 4.68], [8.35, 12.2, 5.10], "core", shade=False),
        box_elem("pin_s", [7.65, 3.8, 4.68], [8.35, 4.5, 5.10], "core", shade=False),
        box_elem("pin_w", [4.3, 7.65, 4.68], [5.0, 8.35, 5.10], "accent", shade=False),
        box_elem("pin_e", [11.0, 7.65, 4.68], [11.7, 8.35, 5.10], "accent", shade=False),
        box_elem("ribbon_cyan", [7.2, 0.55, 7.55], [7.85, 2.4, 7.95], "core", shade=False),
        box_elem("ribbon_lav", [8.25, 0.90, 8.15], [8.9, 2.4, 8.55], "accent", shade=False),
    ]
    open_extras = [
        # Hovering brass astrolabe ring + glowing cyan star core above open spread
        box_elem("orb_ring_t", [5.6, 10.6, 5.0], [10.4, 11.15, 5.5], "trim", shade=False),
        box_elem("orb_ring_b", [5.6, 5.85, 5.0], [10.4, 6.4, 5.5], "trim", shade=False),
        box_elem("orb_ring_l", [5.2, 6.3, 5.0], [5.75, 10.7, 5.5], "trim", shade=False),
        box_elem("orb_ring_r", [10.25, 6.3, 5.0], [10.8, 10.7, 5.5], "trim", shade=False),
        box_elem("orb_diag", [6.1, 6.6, 4.8], [9.9, 10.4, 5.2], "accent", shade=False,
                 rot={"origin": [8.0, 8.5, 5.0], "axis": "z", "angle": 45}),
        box_elem("orb_star", [7.2, 7.7, 4.5], [8.8, 9.3, 5.3], "core", shade=False,
                 rot={"origin": [8.0, 8.5, 4.9], "axis": "z", "angle": 45}),
        box_elem("node_1", [4.6, 11.4, 4.8], [5.3, 12.1, 5.4], "core", shade=False),
        box_elem("node_2", [10.7, 11.4, 4.8], [11.4, 12.1, 5.4], "core", shade=False),
        box_elem("node_3", [7.65, 12.1, 4.6], [8.35, 12.8, 5.2], "accent", shade=False),
        box_elem("ribbon_c", [7.35, 0.7, 8.6], [7.9, 2.4, 8.9], "core", shade=False),
        box_elem("ribbon_g", [8.1, 1.0, 8.55], [8.65, 2.4, 8.85], "trim"),
    ]
    return atlas, *save_grimoire("star_chart_grimoire", atlas, closed_extras, open_extras, "Star Chart Grimoire")


def build_chain_grimoire():
    atlas = make_atlas({
        "leather": lambda x, y: (
            SILV_1 if ((x == 1 or x == 14) and 1 <= y <= 14) or ((y == 1 or y == 14) and 1 <= x <= 14) else
            OBS_0 if x in (0, 15) or y in (0, 15) else
            OBS_3 if h2(x, y, 81) > 0.72 else OBS_2 if h2(x, y, 81) > 0.34 else OBS_1
        ),
        "trim": lambda x, y: (
            SILV_3 if y <= 1 else SILV_0 if y >= 14 or x == 15 else
            SILV_2 if (x + y) % 3 != 0 else SILV_1
        ),
        "pages_edge": pages_edge_tile,
        "page_face": lambda x, y: (
            PAGE_0 if x in (0, 15) or y in (0, 15) else
            SEAL_1 if (x in (3, 12) and 3 <= y <= 12) or (y in (3, 12) and 3 <= x <= 12) else
            OBS_2 if y in (5, 7, 9, 11) and 5 <= x <= 10 and h2(x, y, 83) > 0.25 else
            PAGE_3 if h2(x, y, 85) > 0.55 else PAGE_2
        ),
        "accent": lambda x, y: AMB_2 if y < 6 else AMB_1,
        "core": core_tile_factory(SEAL_0, SEAL_1, SEAL_2, SEAL_W),
        "spine": lambda x, y: (
            SILV_3 if y in (3, 12) else SILV_1 if y in (2, 4, 11, 13) else
            OBS_0 if x in (0, 15) else OBS_2
        ),
        "detail": lambda x, y: SILV_2 if (x % 4 == 0 or y % 4 == 0) else OBS_1,
    })
    closed_extras = [
        # Crossed dark-iron sealing chains wrapped diagonally across the cover (valid ±45° MC angles)
        box_elem("chain_d1", [3.4, 7.3, 4.65], [12.6, 8.3, 5.10], "detail",
                 rot={"origin": [8.0, 8.0, 4.88], "axis": "z", "angle": 45}),
        box_elem("chain_d2", [3.4, 7.7, 4.62], [12.6, 8.7, 5.08], "detail",
                 rot={"origin": [8.0, 8.0, 4.85], "axis": "z", "angle": -45}),
        # Sculpted chain links along wrap
        box_elem("link_tl", [4.6, 10.1, 4.52], [5.8, 11.1, 5.05], "trim"),
        box_elem("link_tr", [10.2, 10.1, 4.52], [11.4, 11.1, 5.05], "trim"),
        box_elem("link_bl", [4.6, 4.9, 4.52], [5.8, 5.9, 5.05], "trim"),
        box_elem("link_br", [10.2, 4.9, 4.52], [11.4, 5.9, 5.05], "trim"),
        # Glowing violet-amber sealing padlock at center
        box_elem("padlock_shackle", [7.1, 8.8, 4.48], [8.9, 10.3, 4.92], "trim"),
        box_elem("padlock_body", [6.65, 6.2, 4.38], [9.35, 8.95, 5.08], "accent"),
        box_elem("padlock_gem", [7.4, 6.95, 4.24], [8.6, 8.15, 4.65], "core", shade=False,
                 rot={"origin": [8.0, 7.55, 4.45], "axis": "z", "angle": 45}),
        # Hanging chain tassel
        box_elem("ribbon_ch1", [7.2, 0.45, 7.6], [7.85, 2.35, 8.05], "trim"),
        box_elem("ribbon_ch2", [8.25, 0.85, 8.1], [8.85, 2.35, 8.5], "core", shade=False),
    ]
    open_extras = [
        # Floating broken chain links & pulsing violet seal core hovering above open tome
        box_elem("seal_core", [7.1, 7.6, 4.55], [8.9, 9.4, 5.35], "core", shade=False,
                 rot={"origin": [8.0, 8.5, 4.95], "axis": "z", "angle": 45}),
        box_elem("seal_fr", [6.6, 7.1, 4.85], [9.4, 9.9, 5.25], "accent"),
        box_elem("fchain_l1", [3.8, 9.4, 4.7], [5.9, 10.3, 5.3], "trim",
                 rot={"origin": [4.8, 9.85, 5.0], "axis": "z", "angle": 22.5}),
        box_elem("fchain_l2", [4.8, 10.6, 4.5], [6.4, 11.4, 5.1], "detail",
                 rot={"origin": [5.6, 11.0, 4.8], "axis": "z", "angle": -22.5}),
        box_elem("fchain_r1", [10.1, 9.4, 4.7], [12.2, 10.3, 5.3], "trim",
                 rot={"origin": [11.2, 9.85, 5.0], "axis": "z", "angle": -22.5}),
        box_elem("fchain_r2", [9.6, 10.6, 4.5], [11.2, 11.4, 5.1], "detail",
                 rot={"origin": [10.4, 11.0, 4.8], "axis": "z", "angle": 22.5}),
        box_elem("ribbon_c", [7.35, 0.7, 8.6], [7.9, 2.4, 8.9], "trim"),
        box_elem("ribbon_g", [8.1, 1.0, 8.55], [8.65, 2.4, 8.85], "core", shade=False),
    ]
    return atlas, *save_grimoire("chain_grimoire", atlas, closed_extras, open_extras, "Chain Grimoire")


def build_codex_grimoire():
    atlas = make_atlas({
        "leather": lambda x, y: (
            GOLD_2 if ((x == 1 or x == 14) and 1 <= y <= 14) or ((y == 1 or y == 14) and 1 <= x <= 14) else
            VEL_0 if x in (0, 15) or y in (0, 15) else
            VEL_3 if h2(x, y, 91) > 0.65 else VEL_2 if h2(x, y, 91) > 0.25 else VEL_1
        ),
        "trim": gold_tile,
        "pages_edge": pages_edge_tile,
        "page_face": lambda x, y: (
            PAGE_0 if x in (0, 15) or y in (0, 15) else
            EMR_1 if y in (3, 12) and 3 <= x <= 12 else
            INK_1 if y in (5, 7, 9) and 3 <= x <= 12 and h2(x, y, 93) > 0.2 else
            GOLD_2 if x in (3, 4) and y in (4, 5) else
            PAGE_3 if h2(x, y, 97) > 0.5 else PAGE_2
        ),
        "accent": lambda x, y: PAGE_3 if y < 8 else EMR_2 if (x + y) % 2 == 0 else EMR_1,
        "core": core_tile_factory(EMR_0, EMR_1, EMR_2, EMR_W),
        "spine": lambda x, y: (
            GOLD_3 if y in (3, 12) else GOLD_2 if y in (2, 4, 11, 13) else
            EMR_0 if x in (0, 15) else EMR_1 if 5 <= x <= 10 else VEL_1
        ),
        "detail": lambda x, y: INK_2 if y < 5 else INK_1 if y < 11 else INK_0,
    })
    closed_extras = [
        # Illuminated emerald-gold feather quill crest across closed ivory vellum cover
        box_elem("medallion", [6.4, 6.4, 4.72], [9.6, 9.6, 5.10], "trim"),
        box_elem("medallion_g", [7.15, 7.15, 4.52], [8.85, 8.85, 4.96], "core", shade=False,
                 rot={"origin": [8.0, 8.0, 4.74], "axis": "z", "angle": 45}),
        # Sculpted diagonal ivory-emerald quill relief
        box_elem("quill_shaft", [7.7, 4.1, 4.58], [8.3, 12.2, 5.02], "trim",
                 rot={"origin": [8.0, 8.0, 4.8], "axis": "z", "angle": -22.5}),
        box_elem("quill_plume", [7.8, 7.8, 4.54], [9.35, 12.6, 4.98], "accent", shade=False,
                 rot={"origin": [8.0, 8.0, 4.76], "axis": "z", "angle": -22.5}),
        box_elem("quill_nib", [7.55, 3.6, 4.52], [8.45, 4.7, 5.02], "detail",
                 rot={"origin": [8.0, 8.0, 4.78], "axis": "z", "angle": -22.5}),
        # Twin dangling silk ribbons
        box_elem("ribbon_em", [7.15, 0.50, 7.55], [7.8, 2.4, 7.95], "core", shade=False),
        box_elem("ribbon_gd", [8.25, 0.85, 8.15], [8.9, 2.4, 8.55], "trim"),
    ]
    open_extras = [
        # Hovering illuminated quill & echo emerald core
        box_elem("echo_ring_a", [6.6, 7.0, 4.9], [9.4, 9.8, 5.3], "trim", shade=False,
                 rot={"origin": [8.0, 8.4, 5.1], "axis": "z", "angle": 45}),
        box_elem("echo_core", [7.25, 7.65, 4.55], [8.75, 9.15, 5.25], "core", shade=False,
                 rot={"origin": [8.0, 8.4, 4.9], "axis": "z", "angle": 45}),
        box_elem("float_quill", [7.7, 7.4, 4.5], [8.3, 14.2, 5.05], "trim",
                 rot={"origin": [8.0, 9.6, 4.8], "axis": "z", "angle": -22.5}),
        box_elem("float_plume", [7.9, 10.2, 4.46], [9.6, 14.5, 4.96], "accent", shade=False,
                 rot={"origin": [8.0, 9.6, 4.72], "axis": "z", "angle": -22.5}),
        box_elem("ribbon_c", [7.35, 0.7, 8.6], [7.9, 2.4, 8.9], "core", shade=False),
        box_elem("ribbon_g", [8.1, 1.0, 8.55], [8.65, 2.4, 8.85], "trim"),
    ]
    return atlas, *save_grimoire("codex_grimoire", atlas, closed_extras, open_extras, "Codex Grimoire")


# ---------------------------------------------------------------------------
# 2. Quill Rapier (羽根ペンの細剣) — 3D Sculpted Weapon + 64x64 Atlas
# ---------------------------------------------------------------------------
def build_quill_rapier():
    atlas = make_atlas({
        "leather": lambda x, y: (
            SILV_3 if (x in (6, 7, 8, 9) and y < 12) else
            SILV_2 if y < 6 or x < 4 else SILV_1 if (x + y) % 3 != 0 else SILV_0
        ),
        "trim": gold_tile,
        "pages_edge": lambda x, y: (
            PAGE_3 if y < 6 else PAGE_2 if y < 11 else CYAN_2 if (x + y) % 2 == 0 else PAGE_1
        ),
        "page_face": lambda x, y: INK_2 if y < 8 else INK_1 if y < 13 else INK_0,
        "accent": lambda x, y: CYAN_W if 5 <= x <= 10 and 3 <= y <= 12 else CYAN_2 if 2 <= x <= 13 else CYAN_1,
        "core": core_tile_factory(INK_0, CYAN_1, CYAN_2, CYAN_W),
        "spine": lambda x, y: WALNUT_2 if (x + y) % 2 == 0 else WALNUT_1,
        "detail": lambda x, y: GOLD_3 if (x + y) % 4 == 0 else GOLD_2,
    })
    # Oriented diagonally along Y/Z? Vertical sword along +Y (handle at Y=0..6, blade Y=6..26) for crisp hand pose!
    els = [
        # Sapphire Inkwell Pommel
        box_elem("pommel_base", [7.15, -0.4, 7.15], [8.85, 1.3, 8.85], "trim"),
        box_elem("pommel_gem",  [7.35, -1.1, 7.35], [8.65, 0.0, 8.65], "core", shade=False),
        # Slender Walnut & Gold Wire Grip
        box_elem("grip", [7.45, 1.3, 7.45], [8.55, 5.2, 8.55], "spine"),
        box_elem("grip_ring_1", [7.35, 2.3, 7.35], [8.65, 2.7, 8.65], "trim"),
        box_elem("grip_ring_2", [7.35, 3.8, 7.35], [8.65, 4.2, 8.65], "trim"),
        # Sweeping Feather-Wing Brass Basket Guard
        box_elem("guard_hub", [6.8, 5.2, 6.8], [9.2, 6.2, 9.2], "trim"),
        box_elem("guard_wing_l1", [4.6, 5.3, 7.5], [7.2, 6.2, 8.5], "pages_edge", shade=False,
                 rot={"origin": [7.2, 5.7, 8.0], "axis": "z", "angle": -22.5}),
        box_elem("guard_wing_r1", [8.8, 5.3, 7.5], [11.4, 6.2, 8.5], "pages_edge", shade=False,
                 rot={"origin": [8.8, 5.7, 8.0], "axis": "z", "angle": 22.5}),
        box_elem("guard_wing_l2", [5.2, 6.2, 7.6], [7.4, 7.2, 8.4], "trim",
                 rot={"origin": [7.2, 6.7, 8.0], "axis": "z", "angle": -45}),
        box_elem("guard_wing_r2", [8.6, 6.2, 7.6], [10.8, 7.2, 8.4], "trim",
                 rot={"origin": [8.8, 6.7, 8.0], "axis": "z", "angle": 45}),
        # Knuckle bow curving down around grip
        box_elem("bow_front", [7.55, 1.5, 5.95], [8.45, 5.6, 6.5], "trim"),
        box_elem("bow_bot",   [7.55, 1.1, 6.0],  [8.45, 1.7, 7.6], "trim"),
        # Luminous Optimus Ink Collar
        box_elem("collar_gem", [7.2, 6.2, 7.2], [8.8, 7.1, 8.8], "accent", shade=False),
        # Slender Silver Rapier Blade w/ Fountain-Nib Tip & Glowing Ink Channel
        box_elem("blade_base", [7.25, 7.1, 7.68], [8.75, 14.0, 8.32], "leather"),
        box_elem("blade_mid",  [7.42, 14.0, 7.73], [8.58, 21.5, 8.27], "leather"),
        box_elem("blade_ink",  [7.78, 7.4, 7.62], [8.22, 22.8, 8.38], "accent", shade=False),
        # Flared Golden Fountain-Nib Shoulder + Razor Point
        box_elem("nib_flange", [7.15, 20.6, 7.70], [8.85, 22.6, 8.30], "trim"),
        box_elem("nib_taper",  [7.45, 22.6, 7.76], [8.55, 24.8, 8.24], "trim"),
        box_elem("nib_tip",    [7.75, 24.8, 7.82], [8.25, 26.8, 8.18], "core", shade=False),
        # Small trailing ivory feather vane near hilt
        box_elem("vane_l", [6.1, 6.8, 7.78], [7.3, 10.6, 8.22], "pages_edge", shade=False,
                 rot={"origin": [7.3, 6.8, 8.0], "axis": "z", "angle": 22.5}),
        box_elem("vane_r", [8.7, 6.8, 7.78], [9.9, 10.6, 8.22], "pages_edge", shade=False,
                 rot={"origin": [8.7, 6.8, 8.0], "axis": "z", "angle": -22.5}),
    ]
    model = {
        "credit": "Solarion - Quill Rapier",
        "parent": "minecraft:block/block",
        "textures": {"tex": "solarion:item/quill_rapier", "particle": "#tex"},
        "display": {
            "gui": {"rotation": [0, 0, -42], "translation": [2.4, -2.6, 0], "scale": [0.58, 0.58, 0.58]},
            "ground": {"rotation": [0, 0, -45], "translation": [0, 4.0, 0], "scale": [0.50, 0.50, 0.50]},
            "fixed": {"rotation": [0, 0, -42], "translation": [2.2, -2.4, 0], "scale": [0.62, 0.62, 0.62]},
            "firstperson_righthand": {"rotation": [12, -90, 26], "translation": [1.4, 0.6, -1.6], "scale": [0.62, 0.62, 0.62]},
            "firstperson_lefthand": {"rotation": [12, 90, -26], "translation": [-1.4, 0.6, -1.6], "scale": [0.62, 0.62, 0.62]},
            "thirdperson_righthand": {"rotation": [0, -90, 22], "translation": [0.0, 1.4, 0.6], "scale": [0.76, 0.76, 0.76]},
            "thirdperson_lefthand": {"rotation": [0, 90, -22], "translation": [0.0, 1.4, 0.6], "scale": [0.76, 0.76, 0.76]},
        },
        "elements": els,
    }
    atlas.save(TEX_DIR / "quill_rapier.png")
    (MODEL_DIR / "quill_rapier.json").write_text(json.dumps(model, indent=2), encoding="utf-8")
    return atlas, model


# ---------------------------------------------------------------------------
# 3. Astrolabe Staff (天球の杖) — 3D Sculpted Weapon + 64x64 Atlas
# ---------------------------------------------------------------------------
def build_astrolabe_staff():
    atlas = make_atlas({
        "leather": lambda x, y: (
            WALNUT_3 if y % 5 == 0 and h2(x, y, 101) > 0.45 else
            WALNUT_0 if (x % 4 == 0 and y % 4 == 0) else WALNUT_2 if (x + y) % 3 == 0 else WALNUT_1
        ),
        "trim": gold_tile,
        "pages_edge": lambda x, y: (
            GOLD_1 if x in (0, 15) or y in (0, 15) else
            PAGE_3 if y <= 2 else PAGE_2 if h2(x, y, 103) > 0.35 else PAGE_1
        ),
        "page_face": lambda x, y: STAR_3 if (x + y) % 3 == 0 else STAR_2,
        "accent": lambda x, y: LAV_2 if (x + y) % 2 == 0 else LAV_1,
        "core": core_tile_factory(CYAN_0, CYAN_1, CYAN_2, CYAN_W),
        "spine": lambda x, y: STAR_1 if (x + y) % 2 == 0 else STAR_0,
        "detail": gold_tile,
    })
    els = [
        # Brass Bottom Ferrule & Small Star Cap
        box_elem("ferrule_tip", [7.35, -3.6, 7.35], [8.65, -2.0, 8.65], "core", shade=False),
        box_elem("ferrule",     [7.05, -2.0, 7.05], [8.95, 0.8, 8.95], "trim"),
        # Long Walnut & Ivory Library Shaft
        box_elem("shaft_low",   [7.25, 0.8, 7.25], [8.75, 10.5, 8.75], "leather"),
        box_elem("band_1",      [7.0, 7.2, 7.0], [9.0, 8.2, 9.0], "trim"),
        box_elem("shaft_mid",   [7.2, 10.5, 7.2], [8.8, 17.5, 8.8], "pages_edge"),
        box_elem("band_2",      [6.9, 13.8, 6.9], [9.1, 14.9, 9.1], "trim"),
        box_elem("grip_wrap",   [7.05, 11.0, 7.05], [8.95, 13.6, 8.95], "spine"),
        # Flared Ivory & Brass Cradle Holding the Astrolabe Head
        box_elem("cradle_base", [6.6, 17.5, 6.6], [9.4, 19.2, 9.4], "trim"),
        box_elem("cradle_l",    [4.4, 18.8, 7.45], [7.0, 20.0, 8.55], "trim",
                 rot={"origin": [7.0, 19.2, 8.0], "axis": "z", "angle": -22.5}),
        box_elem("cradle_r",    [9.0, 18.8, 7.45], [11.6, 20.0, 8.55], "trim",
                 rot={"origin": [9.0, 19.2, 8.0], "axis": "z", "angle": 22.5}),
        # Outer Vertical Brass Meridian Ring (octagonal)
        box_elem("ring_v_t", [5.2, 26.8, 7.5], [10.8, 27.6, 8.5], "trim"),
        box_elem("ring_v_b", [5.2, 19.8, 7.5], [10.8, 20.6, 8.5], "trim"),
        box_elem("ring_v_l", [4.1, 20.8, 7.5], [4.9, 26.6, 8.5], "trim"),
        box_elem("ring_v_r", [11.1, 20.8, 7.5], [11.9, 26.6, 8.5], "trim"),
        # Inner Tilted Ecliptic Brass/Lavender Ring
        box_elem("ring_h_n", [5.0, 23.3, 4.4], [11.0, 24.1, 5.2], "accent", shade=False,
                 rot={"origin": [8.0, 23.7, 8.0], "axis": "x", "angle": 22.5}),
        box_elem("ring_h_s", [5.0, 23.3, 10.8], [11.0, 24.1, 11.6], "accent", shade=False,
                 rot={"origin": [8.0, 23.7, 8.0], "axis": "x", "angle": 22.5}),
        box_elem("ring_h_w", [4.4, 23.3, 5.0], [5.2, 24.1, 11.0], "trim",
                 rot={"origin": [8.0, 23.7, 8.0], "axis": "x", "angle": 22.5}),
        box_elem("ring_h_e", [10.8, 23.3, 5.0], [11.6, 24.1, 11.0], "trim",
                 rot={"origin": [8.0, 23.7, 8.0], "axis": "x", "angle": 22.5}),
        # Luminous Floating Optimus Core Star at Center!
        box_elem("star_a", [6.7, 22.4, 6.7], [9.3, 25.0, 9.3], "core", shade=False,
                 rot={"origin": [8.0, 23.7, 8.0], "axis": "z", "angle": 45}),
        box_elem("star_b", [7.0, 22.7, 7.0], [9.0, 24.7, 9.0], "core", shade=False,
                 rot={"origin": [8.0, 23.7, 8.0], "axis": "y", "angle": 45}),
        # Top Celestial Spire Finial
        box_elem("spire_base", [7.2, 27.6, 7.2], [8.8, 28.8, 8.8], "trim"),
        box_elem("spire_tip",  [7.6, 28.8, 7.6], [8.4, 30.8, 8.4], "core", shade=False),
    ]
    model = {
        "credit": "Solarion - Astrolabe Staff",
        "parent": "minecraft:block/block",
        "textures": {"tex": "solarion:item/astrolabe_staff", "particle": "#tex"},
        "display": {
            "gui": {"rotation": [0, 22, -38], "translation": [2.0, -2.0, 0], "scale": [0.48, 0.48, 0.48]},
            "ground": {"rotation": [0, 0, -45], "translation": [0, 4.5, 0], "scale": [0.45, 0.45, 0.45]},
            "fixed": {"rotation": [0, 0, -38], "translation": [2.0, -2.0, 0], "scale": [0.54, 0.54, 0.54]},
            "firstperson_righthand": {"rotation": [6, -90, 12], "translation": [1.8, -0.4, -1.6], "scale": [0.56, 0.56, 0.56]},
            "firstperson_lefthand": {"rotation": [6, 90, -12], "translation": [-1.8, -0.4, -1.6], "scale": [0.56, 0.56, 0.56]},
            "thirdperson_righthand": {"rotation": [0, -90, 8], "translation": [0.0, 0.8, 1.0], "scale": [0.72, 0.72, 0.72]},
            "thirdperson_lefthand": {"rotation": [0, 90, -8], "translation": [0.0, 0.8, 1.0], "scale": [0.72, 0.72, 0.72]},
        },
        "elements": els,
    }
    atlas.save(TEX_DIR / "astrolabe_staff.png")
    (MODEL_DIR / "astrolabe_staff.json").write_text(json.dumps(model, indent=2), encoding="utf-8")
    return atlas, model


# ---------------------------------------------------------------------------
# 4. Crisp 32x32 2D Icons + 18x18 Mob Effect Icon
# ---------------------------------------------------------------------------
def build_forbidden_bookmark() -> Image.Image:
    W = 32
    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    px = img.load()
    # Flowing royal indigo silk ribbon with notched tail, gold border, brass clasp, cyan rune
    for y in range(3, 29):
        sway = math.sin((y - 3) * 0.22) * 1.4
        cx = 15.5 + sway
        half_w = 5.4 if y < 22 else (5.4 - (y - 22) * 0.25)
        for x in range(W):
            dx = abs(x - cx)
            if dx > half_w:
                continue
            # V-notch at bottom ribbon tail
            if y > 22 and dx < (y - 22) * 0.78:
                continue
            if dx > half_w - 1.0 or y == 3 or (y > 22 and dx < (y - 22) * 0.78 + 1.0):
                px[x, y] = GOLD_3 if (y < 14 and x < cx) else GOLD_2 if y < 20 else GOLD_1
            else:
                # Indigo silk gradient & cyan rune glyph down center
                if y in (12, 13, 14, 15, 16, 17, 18) and dx < 1.1:
                    px[x, y] = CYAN_W if y == 15 else CYAN_2
                elif y in (14, 16) and dx < 2.8:
                    px[x, y] = CYAN_1
                else:
                    px[x, y] = STAR_3 if x < cx - 1 else STAR_2 if dx < 2.8 else STAR_1
    # Ornate top brass clasp ring & cyan jewel
    d = ImageDraw.Draw(img)
    d.ellipse([11, 1, 20, 9], fill=GOLD_2, outline=GOLD_0)
    d.polygon([(15.5, 2.5), (18, 5), (15.5, 7.5), (13, 5)], fill=CYAN_W, outline=CYAN_0)
    # Crisp gold tassel cords
    for tx, ty_end in ((12, 29), (19, 30)):
        d.line([(tx, 25), (tx, ty_end)], fill=GOLD_2, width=1)
        d.point((tx, ty_end), fill=GOLD_3)
    return img


def build_wisdom_ink_bottle() -> Image.Image:
    W = 32
    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # Small ivory feather quill sticking diagonally out of the inkwell neck
    d.line([(16, 12), (24, 2)], fill=GOLD_2, width=2)
    d.polygon([(20, 5), (27, 2), (26, 7), (21, 9)], fill=PAGE_3, outline=PAGE_0)
    d.line([(21, 6), (25, 4)], fill=CYAN_2, width=1)
    # Brass collar neck
    d.rectangle([12, 8, 19, 12], fill=GOLD_2, outline=GOLD_0)
    d.line([(13, 9), (18, 9)], fill=GOLD_3, width=1)
    # Faceted octagonal glass inkwell body
    pts = [(11, 12), (20, 12), (25, 17), (25, 25), (21, 29), (10, 29), (6, 25), (6, 17)]
    d.polygon(pts, fill=hx("#1a294d"), outline=SILV_0)
    # Inner glowing starry cobalt-cyan arcane ink
    ink = [(9, 16), (22, 16), (23, 18), (23, 24), (20, 27), (11, 27), (8, 24), (8, 18)]
    d.polygon(ink, fill=CYAN_0, outline=CYAN_1)
    d.rectangle([9, 19, 22, 26], fill=INK_1)
    d.rectangle([10, 17, 21, 20], fill=CYAN_1)
    d.line([(11, 17), (20, 17)], fill=CYAN_2, width=1)
    # Starry specks inside ink
    for (sx, sy, c) in ((12, 22, CYAN_W), (17, 24, GOLD_3), (19, 20, CYAN_2), (14, 25, CYAN_2)):
        d.point((sx, sy), fill=c)
    # Crisp glass specular highlight & outer rim polish
    d.line([(8, 18), (8, 23)], fill=hx("#e8f8ff"), width=1)
    d.line([(9, 15), (12, 13)], fill=hx("#e8f8ff"), width=1)
    d.rectangle([10, 28, 21, 29], fill=GOLD_1)
    return img


def build_wisdom_ink_effect() -> Image.Image:
    im = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Glowing starry ink drop + mini brass crescent
    d.polygon([(9, 1), (14, 9), (13, 14), (9, 16), (5, 14), (4, 9)], fill=CYAN_0, outline=GOLD_2)
    d.polygon([(9, 4), (12, 10), (9, 14), (6, 10)], fill=CYAN_1)
    d.polygon([(9, 7), (11, 10), (9, 12), (7, 10)], fill=CYAN_W)
    d.point((7, 7), fill=(255, 255, 255, 255))
    d.point((13, 3), fill=GOLD_3)
    d.point((14, 2), fill=CYAN_2)
    return im


# ---------------------------------------------------------------------------
# 5. All 15 Grimoire UI Sprites (40x40 motif/crown, 24x24 ability icons)
# ---------------------------------------------------------------------------
def chamfer_frame(fill_col, border_col, inner_col, corner_col, selected: bool, crest_col=None) -> Image.Image:
    """Clean, uncluttered 40x40 chamfered HUD slot matching galaxia / volcano_blade style.
    Keeps the entire center [7..32, 7..32] dark and empty so 24x24 skill icons read clearly."""
    im = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Outer dark chamfered octagon silhouette
    outer_pts = [(6, 2), (33, 2), (37, 6), (37, 33), (33, 37), (6, 37), (2, 33), (2, 6)]
    bg = (fill_col[0], fill_col[1], fill_col[2], 228)
    d.polygon(outer_pts, fill=bg, outline=border_col)
    # Inner subtle line
    inner_pts = [(7, 4), (32, 4), (35, 7), (35, 32), (32, 35), (7, 35), (4, 32), (4, 7)]
    d.polygon(inner_pts, outline=inner_col)
    # Crisp corner rivets
    for (cx, cy) in ((5, 5), (34, 5), (5, 34), (34, 34)):
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=corner_col)
    if selected:
        # Brighter top crest diamond & side accent pips (never overlapping center!)
        cc = crest_col if crest_col is not None else corner_col
        d.polygon([(20, 0), (23, 3), (20, 6), (17, 3)], fill=cc, outline=border_col)
        d.line([(10, 2), (29, 2)], fill=cc, width=1)
        d.line([(10, 37), (29, 37)], fill=inner_col, width=1)
    return im


def build_all_ui() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}

    # Star Chart UI (clean calm dark frames — zero center clutter!)
    out["star_chart_grimoire"] = chamfer_frame(STAR_0, STAR_3, CYAN_0, GOLD_2, False)
    out["star_chart_grimoire_crown"] = chamfer_frame(STAR_0, GOLD_2, CYAN_2, CYAN_W, True, CYAN_W)

    i1 = Image.new("RGBA", (24, 24), (0, 0, 0, 0)); d = ImageDraw.Draw(i1)
    pts = [(6, 17), (9, 7), (18, 5), (17, 15)]
    d.line(pts + [pts[0]], fill=CYAN_2, width=1)
    d.line([(6, 17), (18, 5)], fill=LAV_2, width=1)
    for (x, y) in pts:
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=CYAN_W, outline=GOLD_2)
    out["star_constellation"] = i1

    i2 = Image.new("RGBA", (24, 24), (0, 0, 0, 0)); d = ImageDraw.Draw(i2)
    d.ellipse([3, 3, 20, 20], outline=GOLD_2, width=2)
    d.ellipse([6, 8, 17, 15], outline=LAV_2, width=1)
    d.polygon([(12, 7), (15, 12), (12, 17), (9, 12)], fill=CYAN_W, outline=CYAN_0)
    out["star_turret"] = i2

    i3 = Image.new("RGBA", (24, 24), (0, 0, 0, 0)); d = ImageDraw.Draw(i3)
    d.line([(3, 18), (18, 6)], fill=CYAN_2, width=2)
    d.polygon([(18, 2), (22, 6), (18, 10), (14, 6)], fill=CYAN_W, outline=GOLD_2)
    d.ellipse([2, 15, 8, 21], outline=LAV_2, width=1)
    out["star_blink"] = i3

    # Chain UI (clean calm dark frames)
    out["chain_grimoire"] = chamfer_frame(OBS_0, SILV_1, OBS_3, SILV_2, False)
    out["chain_grimoire_crown"] = chamfer_frame(OBS_0, SILV_3, SEAL_2, AMB_2, True, AMB_2)

    i1 = Image.new("RGBA", (24, 24), (0, 0, 0, 0)); d = ImageDraw.Draw(i1)
    d.line([(3, 3), (20, 20)], fill=SILV_2, width=2)
    d.line([(20, 3), (3, 20)], fill=SILV_2, width=2)
    d.rectangle([8, 8, 15, 15], fill=SEAL_1, outline=AMB_2)
    out["chain_bind"] = i1

    i2 = Image.new("RGBA", (24, 24), (0, 0, 0, 0)); d = ImageDraw.Draw(i2)
    d.rectangle([5, 3, 18, 14], fill=OBS_2, outline=SILV_2, width=2)
    d.line([(12, 14), (12, 21)], fill=SEAL_2, width=2)
    d.line([(4, 20), (20, 20)], fill=AMB_2, width=2)
    out["chain_page_press"] = i2

    i3 = Image.new("RGBA", (24, 24), (0, 0, 0, 0)); d = ImageDraw.Draw(i3)
    d.arc([2, 2, 21, 21], 20, 300, fill=SILV_3, width=2)
    d.arc([5, 5, 18, 18], 60, 340, fill=SEAL_2, width=2)
    d.polygon([(12, 9), (15, 12), (12, 15), (9, 12)], fill=AMB_2)
    out["chain_sweep"] = i3

    # Codex UI (clean calm dark frames)
    out["codex_grimoire"] = chamfer_frame(INK_0, GOLD_1, EMR_0, EMR_1, False)
    out["codex_grimoire_crown"] = chamfer_frame(INK_0, GOLD_3, EMR_2, EMR_W, True, EMR_W)

    i1 = Image.new("RGBA", (24, 24), (0, 0, 0, 0)); d = ImageDraw.Draw(i1)
    d.ellipse([2, 2, 21, 21], outline=EMR_2, width=2)
    d.ellipse([6, 6, 17, 17], outline=GOLD_2, width=1)
    d.polygon([(12, 7), (16, 12), (12, 17), (8, 12)], fill=EMR_W, outline=EMR_0)
    out["codex_mana_circle"] = i1

    i2 = Image.new("RGBA", (24, 24), (0, 0, 0, 0)); d = ImageDraw.Draw(i2)
    for dy, c in ((-5, INK_2), (0, CYAN_2), (5, GOLD_3)):
        d.line([(4, 12 + dy), (19, 12 + dy)], fill=c, width=2)
        d.polygon([(17, 9 + dy), (21, 12 + dy), (17, 15 + dy)], fill=c)
    out["codex_echo"] = i2

    i3 = Image.new("RGBA", (24, 24), (0, 0, 0, 0)); d = ImageDraw.Draw(i3)
    d.polygon([(12, 2), (20, 6), (19, 15), (12, 22), (5, 15), (4, 6)], fill=EMR_0, outline=GOLD_3)
    d.line([(12, 7), (12, 16)], fill=EMR_W, width=2)
    d.line([(8, 11), (16, 11)], fill=EMR_W, width=2)
    out["codex_cleanse_ward"] = i3

    return out


# ---------------------------------------------------------------------------
# Lightweight Textured Z-Buffer Preview Renderer
# ---------------------------------------------------------------------------
def rot_axis(axis: str, deg: float) -> np.ndarray:
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def elem_faces(el):
    x0, y0, z0 = el["from"]; x1, y1, z1 = el["to"]
    pts = [
        np.array([x0, y0, z0]), np.array([x1, y0, z0]), np.array([x1, y1, z0]), np.array([x0, y1, z0]),
        np.array([x0, y0, z1]), np.array([x1, y0, z1]), np.array([x1, y1, z1]), np.array([x0, y1, z1]),
    ]
    if "rotation" in el:
        rot = el["rotation"]; orig = np.array(rot["origin"], dtype=np.float64)
        R = rot_axis(rot["axis"], rot["angle"])
        pts = [orig + R @ (p - orig) for p in pts]
    return [
        ("north", [pts[3], pts[2], pts[1], pts[0]], (0, 0, -1)),
        ("south", [pts[6], pts[7], pts[4], pts[5]], (0, 0, 1)),
        ("west", [pts[7], pts[3], pts[0], pts[4]], (-1, 0, 0)),
        ("east", [pts[2], pts[6], pts[5], pts[1]], (1, 0, 0)),
        ("up", [pts[7], pts[6], pts[2], pts[3]], (0, 1, 0)),
        ("down", [pts[0], pts[1], pts[5], pts[4]], (0, -1, 0)),
    ]


def raster_mc_quad(buf, zbuf, p2, z4, uv_rect, arr, shade):
    h, w = zbuf.shape
    xs = [p[0] for p in p2]; ys = [p[1] for p in p2]
    x0 = max(0, int(math.floor(min(xs)))); x1 = min(w - 1, int(math.ceil(max(xs))))
    y0 = max(0, int(math.floor(min(ys)))); y1 = min(h - 1, int(math.ceil(max(ys))))
    if x0 > x1 or y0 > y1:
        return
    S = arr.shape[0]
    u0, v0, u1, v1 = [c * (S / 16.0) for c in uv_rect]
    gx = np.arange(x0, x1 + 1, dtype=np.float64) + 0.5
    gy = np.arange(y0, y1 + 1, dtype=np.float64) + 0.5
    px_g, py_g = np.meshgrid(gx, gy)
    for i0, i1, i2, t0, t1, t2 in ((0, 1, 2, (u0, v0), (u1, v0), (u1, v1)), (0, 2, 3, (u0, v0), (u1, v1), (u0, v1))):
        ax, ay = p2[i0]; bx, by = p2[i1]; cx, cy = p2[i2]
        denom = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
        if abs(denom) < 1e-6:
            continue
        w0 = ((by - cy) * (px_g - cx) + (cx - bx) * (py_g - cy)) / denom
        w1 = ((cy - ay) * (px_g - cx) + (ax - cx) * (py_g - cy)) / denom
        w2 = 1.0 - w0 - w1
        mask = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
        if not np.any(mask):
            continue
        zv = w0 * z4[i0] + w1 * z4[i1] + w2 * z4[i2]
        sub_z = zbuf[y0:y1 + 1, x0:x1 + 1]
        vis = mask & (zv < sub_z)
        if not np.any(vis):
            continue
        tu = np.clip((w0[vis] * t0[0] + w1[vis] * t1[0] + w2[vis] * t2[0]), 0, S - 1).astype(np.int32)
        tv = np.clip((w0[vis] * t0[1] + w1[vis] * t1[1] + w2[vis] * t2[1]), 0, S - 1).astype(np.int32)
        col = np.clip(arr[tv, tu, :3].astype(np.float64) * shade, 0, 255).astype(np.uint8)
        buf[y0:y1 + 1, x0:x1 + 1][vis] = col
        sub_z[vis] = zv[vis]


def render_view(model, arr, yaw, pitch, zoom, label, tgt=(8.0, 8.0, 8.0), size=(380, 300)):
    w, h = size
    buf = np.full((h, w, 3), (12, 16, 32), dtype=np.uint8)
    zbuf = np.full((h, w), 1e9, dtype=np.float64)
    cam = rot_axis("x", pitch) @ rot_axis("y", yaw)
    ld = np.array([-0.4, 0.72, -0.56]); ld /= np.linalg.norm(ld)
    tvec = np.array(tgt, dtype=np.float64)
    cx, cy = w * 0.5, h * 0.54
    for el in model["elements"]:
        shaded = el.get("shade", True)
        for fn, wpts, nrm in elem_faces(el):
            uv = el["faces"][fn]["uv"]
            cpts = [cam @ (p - tvec) for p in wpts]
            wn = np.array(nrm, dtype=np.float64)
            if "rotation" in el:
                wn = rot_axis(el["rotation"]["axis"], el["rotation"]["angle"]) @ wn
            shade = 1.0 if not shaded else (0.62 + 0.38 * max(0.0, float(np.dot(wn, ld)) * 0.65 + abs(float(np.dot(wn, ld))) * 0.35))
            raster_mc_quad(buf, zbuf, [(cx + p[0] * zoom, cy - p[1] * zoom) for p in cpts], [p[2] for p in cpts], uv, arr, shade)
    im = Image.fromarray(buf, "RGB")
    dr = ImageDraw.Draw(im)
    dr.rectangle([6, 6, len(label) * 7 + 14, 24], fill=(10, 12, 26))
    dr.text((10, 9), label, fill=(228, 246, 255))
    return im


def main() -> None:
    sa, sc, so = build_star_chart_grimoire()
    ca, cc, co = build_chain_grimoire()
    xa, xc, xo = build_codex_grimoire()
    ra, rm = build_quill_rapier()
    aa, am = build_astrolabe_staff()

    bm = build_forbidden_bookmark()
    bm.save(TEX_DIR / "forbidden_bookmark.png")
    (MODEL_DIR / "forbidden_bookmark.json").write_text(json.dumps({
        "parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/forbidden_bookmark"}
    }, indent=2), encoding="utf-8")

    ink = build_wisdom_ink_bottle()
    ink.save(TEX_DIR / "wisdom_ink_bottle.png")
    (MODEL_DIR / "wisdom_ink_bottle.json").write_text(json.dumps({
        "parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/wisdom_ink_bottle"}
    }, indent=2), encoding="utf-8")

    eff = build_wisdom_ink_effect()
    eff.save(EFF_DIR / "wisdom_ink.png")

    ui = build_all_ui()
    for name, im in ui.items():
        im.save(UI_DIR / f"{name}.png")

    # Sheet 1: 3 Grimoires (Closed + Open)
    s1 = Image.new("RGB", (1160, 616), (8, 11, 24))
    rows = [
        (sc, so, np.array(sa), "Star Chart"),
        (cc, co, np.array(ca), "Chain"),
        (xc, xo, np.array(xa), "Codex"),
    ]
    for idx, (mc, mo, arr, name) in enumerate(rows):
        s1.paste(render_view(mc, arr, 30, -16, 14.5, f"{name}: CLOSED 3/4", (8.0, 8.0, 7.8)), (idx * 386 + 4, 4))
        s1.paste(render_view(mo, arr, 14, -8, 13.5, f"{name}: OPEN Cast", (8.0, 8.4, 7.2)), (idx * 386 + 4, 310))
    s1.save(ARTIFACT_DIR / "library_arsenal_grimoires.png")

    # Sheet 2: Quill Rapier & Astrolabe Staff
    s2 = Image.new("RGB", (1160, 616), (8, 11, 24))
    rarr = np.array(ra); aarr = np.array(aa)
    s2.paste(render_view(rm, rarr, 0, -4, 8.8, "Quill Rapier: Front", (8.0, 12.6, 8.0)), (4, 4))
    s2.paste(render_view(rm, rarr, 38, -14, 8.8, "Quill Rapier: 3/4 Iso", (8.0, 12.6, 8.0)), (390, 4))
    s2.paste(render_view(rm, rarr, 18, -32, 14.0, "Quill Rapier: Guard Detail", (8.0, 6.2, 8.0)), (776, 4))
    s2.paste(render_view(am, aarr, 0, -4, 7.4, "Astrolabe Staff: Front", (8.0, 13.8, 8.0)), (4, 310))
    s2.paste(render_view(am, aarr, 36, -12, 7.4, "Astrolabe Staff: 3/4 Iso", (8.0, 13.8, 8.0)), (390, 310))
    s2.paste(render_view(am, aarr, 28, -22, 15.0, "Astrolabe Staff: Head Detail", (8.0, 23.8, 8.0)), (776, 310))
    s2.save(ARTIFACT_DIR / "library_arsenal_weapons.png")

    # Sheet 3: 2D Icons + Effect Icon + All 15 UI Sprites
    s3 = Image.new("RGB", (1020, 480), (14, 18, 34))
    dr = ImageDraw.Draw(s3)
    dr.text((16, 12), "World Library Arsenal — 2D Icons, Mob Effect & Grimoire UI Sprites", fill=(228, 246, 255))
    top = [
        (bm, "Forbidden Bookmark (32x32)", 4),
        (ink, "Wisdom Ink Bottle (32x32)", 4),
        (eff, "Wisdom Ink Effect (18x18)", 6),
    ]
    x = 24
    for im, lbl, sc_f in top:
        dr.rectangle([x - 6, 44, x + 150, 198], fill=(24, 30, 52), outline=(74, 96, 140))
        big = im.resize((im.width * sc_f, im.height * sc_f), Image.Resampling.NEAREST)
        s3.paste(big, (x + (144 - big.width) // 2, 44 + (136 - big.height) // 2), big)
        dr.text((x - 2, 180), lbl[:24], fill=(184, 212, 240))
        x += 180

    groups = [
        ("Star Chart", ["star_chart_grimoire", "star_chart_grimoire_crown", "star_constellation", "star_turret", "star_blink"]),
        ("Chain", ["chain_grimoire", "chain_grimoire_crown", "chain_bind", "chain_page_press", "chain_sweep"]),
        ("Codex", ["codex_grimoire", "codex_grimoire_crown", "codex_mana_circle", "codex_echo", "codex_cleanse_ward"]),
    ]
    for r, (lbl, keys) in enumerate(groups):
        y = 218 + r * 86
        dr.text((20, y + 24), lbl, fill=(228, 246, 255))
        for c, k in enumerate(keys):
            im = ui[k]
            sx = 130 + c * 108
            dr.rectangle([sx, y, sx + 92, y + 72], fill=(24, 30, 52), outline=(74, 96, 140))
            sc_f = 2 if im.width == 40 else 2
            big = im.resize((im.width * sc_f, im.height * sc_f), Image.Resampling.NEAREST)
            s3.paste(big, (sx + (92 - big.width) // 2, y + (56 - big.height) // 2), big)
            dr.text((sx + 4, y + 58), k.split("_")[-1][:12], fill=(176, 206, 236))
    s3.save(ARTIFACT_DIR / "library_arsenal_items_and_ui.png")
    print("Generated all 7 World Library Arsenal art assets and 3 preview sheets!")


if __name__ == "__main__":
    main()
