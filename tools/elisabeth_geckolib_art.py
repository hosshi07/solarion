"""Generate refined GeckoLib 4 assets and studio previews for Queen Elisabeth:
  - src/main/resources/assets/solarion/geo/elisabeth.geo.json
  - src/main/resources/assets/solarion/animations/elisabeth.animation.json
  - previews/elisabeth_geckolib_views_preview.png
  - previews/elisabeth_geckolib_motion_preview.png

Strictly preserves Queen Elisabeth's existing ~2.71-block silhouette, face (2x2 black-to-red
vertical gradient eyes, no mouth), 4-tone silver-white straight hair, 3D crimson rose,
gold chain & ruby drop, crimson/black/gold Gothic gown, porcelain hands, and dual-sided
scalloped bat wings.

Run from anywhere: python solarion/tools/elisabeth_geckolib_art.py
"""
from __future__ import annotations

import copy
import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
GEO_PATH = ROOT / "src/main/resources/assets/solarion/geo/elisabeth.geo.json"
ANIM_PATH = ROOT / "src/main/resources/assets/solarion/animations/elisabeth.animation.json"
TEX_DIR = ROOT / "src/main/resources/assets/solarion/textures/entity"

OUT_DIRS = [
    ROOT / "build/castle_model_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/previews"),
]
for _d in OUT_DIRS:
    _d.mkdir(parents=True, exist_ok=True)

TWO_PI = math.pi * 2.0


def r4(v: float) -> float:
    return round(float(v), 4)


def r3(v: float) -> float:
    return round(float(v), 3)


def clamp01(t: float) -> float:
    return max(0.0, min(1.0, t))


def smoothstep(t: float) -> float:
    t = clamp01(t)
    return t * t * (3.0 - 2.0 * t)


def sin_w(t: float, period: float, phase_s: float = 0.0) -> float:
    return math.sin(TWO_PI * (t - phase_s) / period)


def cos_w(t: float, period: float, phase_s: float = 0.0) -> float:
    return math.cos(TWO_PI * (t - phase_s) / period)


# ---------------------------------------------------------------------------
# Linear Algebra matching GeckoLib 4 BakedModelFactory + RenderUtils exactly
# ---------------------------------------------------------------------------
def rot_x_mat(rad: float) -> np.ndarray:
    c, s = math.cos(rad), math.sin(rad)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def rot_y_mat(rad: float) -> np.ndarray:
    c, s = math.cos(rad), math.sin(rad)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)


def rot_z_mat(rad: float) -> np.ndarray:
    c, s = math.cos(rad), math.sin(rad)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def mat4_trans(tx: float, ty: float, tz: float) -> np.ndarray:
    m = np.eye(4, dtype=np.float64)
    m[0, 3], m[1, 3], m[2, 3] = tx, ty, tz
    return m


def mat4_rot_zyx(rx: float, ry: float, rz: float) -> np.ndarray:
    """Matches RenderUtils.rotateMatrixAroundBone: mulPose(ZP, rz), mulPose(YP, ry), mulPose(XP, rx)."""
    m = np.eye(4, dtype=np.float64)
    m[:3, :3] = rot_z_mat(rz) @ rot_y_mat(ry) @ rot_x_mat(rx)
    return m


# ---------------------------------------------------------------------------
# Step 2A: Refine elisabeth.geo.json (53 bones, all original names preserved)
# ---------------------------------------------------------------------------
def refine_geo(base_geo: dict[str, Any]) -> dict[str, Any]:
    geo = copy.deepcopy(base_geo)
    geom = geo["minecraft:geometry"][0]
    geom["description"]["visible_bounds_width"] = 6
    geom["description"]["visible_bounds_height"] = 4
    geom["description"]["visible_bounds_offset"] = [0, 1.5, 0]

    skip_generated = {
        "ribbon_right_tip", "ribbon_left_tip",
        "hair_back_inner_r_mid", "hair_back_inner_l_mid",
        "ornament_chain_drop",
    }
    new_bones: list[dict[str, Any]] = []
    for b in geom["bones"]:
        name = b["name"]
        if name in skip_generated:
            continue

        if name == "ribbon_right":
            new_bones.append({
                "name": "ribbon_right",
                "parent": "body",
                "pivot": [-1.5, 19.2, 3.25],
                "rotation": [13.751, 0.0, 10.3132],
                "cubes": [
                    {"origin": [-2.5, 13.2, 2.75], "size": [2.0, 6.0, 1.0], "uv": [0, 260]},
                ],
            })
            new_bones.append({
                "name": "ribbon_right_tip",
                "parent": "ribbon_right",
                "pivot": [-1.5, 13.4, 3.25],
                "rotation": [5.0, 0.0, 3.0],
                "cubes": [
                    {"origin": [-2.5, 7.4, 2.75], "size": [2.0, 6.0, 1.0], "uv": [12, 260]},
                ],
            })
        elif name == "ribbon_left":
            new_bones.append({
                "name": "ribbon_left",
                "parent": "body",
                "pivot": [1.5, 19.2, 3.25],
                "rotation": [13.751, 0.0, -10.3132],
                "cubes": [
                    {"origin": [0.5, 13.2, 2.75], "size": [2.0, 6.0, 1.0], "uv": [0, 260]},
                ],
            })
            new_bones.append({
                "name": "ribbon_left_tip",
                "parent": "ribbon_left",
                "pivot": [1.5, 13.4, 3.25],
                "rotation": [5.0, 0.0, -3.0],
                "cubes": [
                    {"origin": [0.5, 7.4, 2.75], "size": [2.0, 6.0, 1.0], "uv": [12, 260]},
                ],
            })
        elif name == "hair_back_inner_r":
            new_bones.append({
                "name": "hair_back_inner_r",
                "parent": "head",
                "pivot": [-2.9, 42.0, 3.3],
                "rotation": [6.8755, 5.7296, 4.5837],
                "cubes": [
                    {"origin": [-4.4, 34.0, 2.3], "size": [3.0, 8.0, 2.0], "uv": [24, 260]},
                ],
            })
            new_bones.append({
                "name": "hair_back_inner_r_mid",
                "parent": "hair_back_inner_r",
                "pivot": [-2.9, 34.4, 3.3],
                "rotation": [4.0, 0.0, 1.8],
                "cubes": [
                    {"origin": [-3.9, 27.4, 2.3], "size": [2.0, 7.0, 2.0], "uv": [40, 260]},
                ],
            })
        elif name == "hair_back_inner_r_tip":
            new_bones.append({
                "name": "hair_back_inner_r_tip",
                "parent": "hair_back_inner_r_mid",
                "pivot": [-2.9, 27.8, 3.3],
                "rotation": [4.0, 0.0, 1.5],
                "cubes": [
                    {"origin": [-3.9, 20.8, 2.8], "size": [2.0, 7.0, 1.0], "uv": [54, 260]},
                ],
            })
        elif name == "hair_back_inner_l":
            new_bones.append({
                "name": "hair_back_inner_l",
                "parent": "head",
                "pivot": [2.9, 42.0, 3.3],
                "rotation": [6.8755, -5.7296, -4.5837],
                "cubes": [
                    {"origin": [1.4, 34.0, 2.3], "size": [3.0, 8.0, 2.0], "uv": [24, 260]},
                ],
            })
            new_bones.append({
                "name": "hair_back_inner_l_mid",
                "parent": "hair_back_inner_l",
                "pivot": [2.9, 34.4, 3.3],
                "rotation": [4.0, 0.0, -1.8],
                "cubes": [
                    {"origin": [1.9, 27.4, 2.3], "size": [2.0, 7.0, 2.0], "uv": [40, 260]},
                ],
            })
        elif name == "hair_back_inner_l_tip":
            new_bones.append({
                "name": "hair_back_inner_l_tip",
                "parent": "hair_back_inner_l_mid",
                "pivot": [2.9, 27.8, 3.3],
                "rotation": [4.0, 0.0, -1.5],
                "cubes": [
                    {"origin": [1.9, 20.8, 2.8], "size": [2.0, 7.0, 1.0], "uv": [54, 260]},
                ],
            })
        elif name == "ornament_chain":
            new_bones.append({
                "name": "ornament_chain",
                "parent": "head",
                "pivot": [4.5, 40.4, -3.5],
                "rotation": [-1.1459, 0.0, -5.7296],
                "cubes": [
                    {"origin": [3.5, 38.4, -4.0], "size": [2.0, 2.0, 1.0], "uv": [198, 84]},
                    {"origin": [4.0, 33.6, -4.0], "size": [1.0, 5.0, 1.0], "uv": [208, 84]},
                ],
            })
            new_bones.append({
                "name": "ornament_chain_drop",
                "parent": "ornament_chain",
                "pivot": [4.5, 34.0, -3.5],
                "rotation": [0.0, 0.0, 0.0],
                "cubes": [
                    {"origin": [3.5, 32.2, -4.0], "size": [2.0, 2.0, 1.0], "uv": [216, 84]},
                ],
            })
        elif name == "skirt_back_upper":
            new_bones.append({
                "name": "skirt_back_upper",
                "parent": "body",
                "pivot": [0.0, 19.2, 2.35],
                "rotation": [11.5, 0.0, 0.0],
                "cubes": [
                    {"origin": [-4.5, 8.2, 1.85], "size": [9.0, 11.0, 1.0], "uv": [110, 28]},
                ],
            })
        elif name == "skirt_train":
            # Shifted up slightly and angled back (11.5 + 20.0 = 31.5 deg) so hem clears y=0 cleanly
            new_bones.append({
                "name": "skirt_train",
                "parent": "skirt_back_upper",
                "pivot": [0.0, 9.2, 2.35],
                "rotation": [20.0, 0.0, 0.0],
                "cubes": [
                    {"origin": [-5.5, -0.2, 1.85], "size": [11.0, 12.0, 1.0], "uv": [134, 28]},
                    {"origin": [-6.0, -0.8, 1.35], "size": [12.0, 2.0, 2.0], "uv": [162, 28]},
                ],
            })
        else:
            new_bones.append(b)

    geom["bones"] = new_bones
    return geo


# ---------------------------------------------------------------------------
# Transform evaluator matching GeckoLib 4 sign conventions
# ---------------------------------------------------------------------------
def eval_bone_world_mats(bones: list[dict[str, Any]],
                         pose_rot_deg: dict[str, tuple[float, float, float]] | None = None,
                         pose_pos: dict[str, tuple[float, float, float]] | None = None) -> dict[str, np.ndarray]:
    pose_rot_deg = pose_rot_deg or {}
    pose_pos = pose_pos or {}
    mats: dict[str, np.ndarray] = {}

    for b in bones:
        name = b["name"]
        parent = b.get("parent")
        px, py, pz = b.get("pivot", [0.0, 0.0, 0.0])
        rx, ry, rz = b.get("rotation", [0.0, 0.0, 0.0])
        # GeckoLib BakedModelFactory$Builtin.constructBone negates X & Y for rotation, negates X for pivot
        bp = np.array([-px, py, pz], dtype=np.float64) / 16.0
        brx = math.radians(-rx)
        bry = math.radians(-ry)
        brz = math.radians(rz)

        # Animation values in Bedrock JSON are negated on X & Y for rotation, negated on X for position
        arx_d, ary_d, arz_d = pose_rot_deg.get(name, (0.0, 0.0, 0.0))
        apx, apy, apz = pose_pos.get(name, (0.0, 0.0, 0.0))
        # GeckoLib AnimationProcessor adds Bedrock anim delta directly in bone space
        tr = np.array([-apx, apy, apz], dtype=np.float64) / 16.0
        tot_rx = brx + math.radians(-arx_d)
        tot_ry = bry + math.radians(-ary_d)
        tot_rz = brz + math.radians(arz_d)

        # RenderUtils.prepMatrixForBone: translate(pos), translate(pivot), rotateZYX, translate(-pivot)
        local = (
            mat4_trans(tr[0], tr[1], tr[2])
            @ mat4_trans(bp[0], bp[1], bp[2])
            @ mat4_rot_zyx(tot_rx, tot_ry, tot_rz)
            @ mat4_trans(-bp[0], -bp[1], -bp[2])
        )
        mats[name] = (mats[parent] @ local) if parent else local
    return mats


def check_geo_bounds(geo: dict[str, Any]) -> None:
    bones = geo["minecraft:geometry"][0]["bones"]
    mats = eval_bone_world_mats(bones)
    min_y_all, max_y_all = 1e9, -1e9
    skirt_min_y = 1e9
    for b in bones:
        m = mats[b["name"]]
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            # GeckoLib constructCube: x mapped to [-(ox+sx), -ox]
            x0, x1 = -(ox + sx) / 16.0, -ox / 16.0
            y0, y1 = oy / 16.0, (oy + sy) / 16.0
            z0, z1 = oz / 16.0, (oz + sz) / 16.0
            for xx in (x0, x1):
                for yy in (y0, y1):
                    for zz in (z0, z1):
                        p = m @ np.array([xx, yy, zz, 1.0])
                        min_y_all = min(min_y_all, p[1])
                        max_y_all = max(max_y_all, p[1])
                        if b["name"] == "skirt_train":
                            skirt_min_y = min(skirt_min_y, p[1])
    scaled_h = (max_y_all - min_y_all) * 0.98
    print(f"Geo check: {len(bones)} bones, total_cubes={sum(len(b.get('cubes', [])) for b in bones)}")
    print(f"  Raw Y: [{min_y_all:.4f}, {max_y_all:.4f}] -> height={max_y_all - min_y_all:.4f}, scaled(0.98)={scaled_h:.4f} blocks")
    print(f"  skirt_train rest lowest Y: {skirt_min_y:.4f} blocks ({skirt_min_y * 16:.2f} units)")
    assert 2.65 <= scaled_h <= 2.76, f"Height out of 2.65..2.76 range: {scaled_h}"
    assert skirt_min_y >= 0.0, f"skirt_train clips below floor y=0: {skirt_min_y}"


# ---------------------------------------------------------------------------
# Step 2B: Build desynchronized, multi-phase GeckoLib animations
# ---------------------------------------------------------------------------
def build_animations() -> dict[str, Any]:
    def sample_clip(length: float, step: float, loop: Any, fn) -> dict[str, Any]:
        n = int(round(length / step))
        bones: dict[str, dict[str, Any]] = {}
        for i in range(n + 1):
            t = round(i * step, 4)
            if i == n:
                t = round(length, 4)
            # For seamless looping, evaluate t=0 at end frame so exact match
            eval_t = 0.0 if (loop is True and i == n) else t
            tk = f"{t:.2f}".rstrip("0").rstrip(".")
            if "." not in tk:
                tk = tk + ".0"
            frame = fn(eval_t)
            for bname, vals in frame.items():
                entry = bones.setdefault(bname, {})
                if "rotation" in vals:
                    entry.setdefault("rotation", {})[tk] = [r3(x) for x in vals["rotation"]]
                if "position" in vals:
                    entry.setdefault("position", {})[tk] = [r3(x) for x in vals["position"]]
        return {"loop": loop, "animation_length": length, "bones": bones}

    # --- 1. IDLE (12.0s seamless loop, distinct exact divisor periods: 6, 4, 3, 2.4, 2.0s) ---
    def idle_frame(t: float) -> dict[str, Any]:
        f: dict[str, Any] = {}
        breath = sin_w(t, 4.0)
        shift = sin_w(t, 6.0, 0.7)

        f["body"] = {
            "position": [0.0, 0.26 * breath, 0.0],
            "rotation": [1.1 * breath, 0.0, 0.6 * shift],
        }
        f["head"] = {
            "rotation": [1.3 * sin_w(t, 4.0, 0.30), 0.8 * sin_w(t, 12.0, 1.0), 1.1 * sin_w(t, 6.0, 0.9)],
        }
        f["right_leg"] = {"rotation": [0.0, 0.0, 0.0]}
        f["left_leg"] = {"rotation": [0.0, 0.0, 0.0]}

        # Collar & hip frills gently breathe with staggered lag
        f["collar_center"] = {"rotation": [1.6 * sin_w(t, 4.0, 0.25), 0.0, 0.0]}
        f["collar_right"] = {"rotation": [1.2 * sin_w(t, 4.0, 0.38), 0.0, 1.4 * sin_w(t, 4.0, 0.38)]}
        f["collar_left"] = {"rotation": [1.2 * sin_w(t, 4.0, 0.45), 0.0, -1.4 * sin_w(t, 4.0, 0.45)]}
        f["hip_frill_right"] = {"rotation": [0.8 * sin_w(t, 4.0, 0.6), 0.0, 1.8 * sin_w(t, 6.0, 0.4)]}
        f["hip_frill_left"] = {"rotation": [0.8 * sin_w(t, 4.0, 1.4), 0.0, -1.8 * sin_w(t, 6.0, 1.1)]}

        # Poised gothic arms with forearm lag
        f["right_arm"] = {"rotation": [-4.0 + 1.5 * sin_w(t, 4.0, 0.2), 0.0, 9.0 + 1.8 * sin_w(t, 6.0, 0.3)]}
        f["right_forearm"] = {"rotation": [-16.0 + 2.8 * sin_w(t, 4.0, 0.55), 0.0, 0.0]}
        f["left_arm"] = {"rotation": [-4.0 + 1.5 * sin_w(t, 4.0, 0.4), 0.0, -9.0 - 1.8 * sin_w(t, 6.0, 0.5)]}
        f["left_forearm"] = {"rotation": [-16.0 + 2.8 * sin_w(t, 4.0, 0.75), 0.0, 0.0]}

        # Bat wings: slow stately opening & closing (T=6.0s), cascading root -> forearm -> fingers
        w_up = sin_w(t, 6.0)
        w_fa = sin_w(t, 6.0, 0.45)
        w_fo = sin_w(t, 6.0, 0.80)
        w_fm = sin_w(t, 6.0, 0.98)
        w_fi = sin_w(t, 6.0, 1.15)
        # Subtle asymmetry so left & right don't look robotic
        w_up_l = sin_w(t, 6.0, 0.14)
        w_fa_l = sin_w(t, 6.0, 0.59)

        f["wing_upper_right"] = {"rotation": [0.0, -11.0 * w_up, 5.5 * w_up]}
        f["wing_forearm_right"] = {"rotation": [0.0, -10.0 * w_fa, 4.8 * w_fa]}
        f["wing_finger_out_right"] = {"rotation": [0.0, 0.0, 5.5 * w_fo]}
        f["wing_finger_mid_right"] = {"rotation": [0.0, 0.0, 4.5 * w_fm]}
        f["wing_finger_in_right"] = {"rotation": [0.0, 0.0, 3.5 * w_fi]}

        f["wing_upper_left"] = {"rotation": [0.0, 11.0 * w_up_l, -5.5 * w_up_l]}
        f["wing_forearm_left"] = {"rotation": [0.0, 10.0 * w_fa_l, -4.8 * w_fa_l]}
        f["wing_finger_out_left"] = {"rotation": [0.0, 0.0, -5.5 * sin_w(t, 6.0, 0.94)]}
        f["wing_finger_mid_left"] = {"rotation": [0.0, 0.0, -4.5 * sin_w(t, 6.0, 1.12)]}
        f["wing_finger_in_left"] = {"rotation": [0.0, 0.0, -3.5 * sin_w(t, 6.0, 1.29)]}

        # Back hair center (3-stage, T=4.0s + subtle T=2.4s harmonic, lag 0 -> 0.35 -> 0.72)
        f["hair_back_center"] = {"rotation": [2.0 * sin_w(t, 4.0) + 0.6 * sin_w(t, 2.4, 0.3), 0.0, 0.9 * sin_w(t, 6.0, 0.2)]}
        f["hair_back_center_mid"] = {"rotation": [2.8 * sin_w(t, 4.0, 0.35) + 0.8 * sin_w(t, 2.4, 0.65), 0.0, 1.2 * sin_w(t, 6.0, 0.55)]}
        f["hair_back_center_tip"] = {"rotation": [4.6 * sin_w(t, 4.0, 0.72) + 1.1 * sin_w(t, 2.4, 1.02), 0.0, 1.8 * sin_w(t, 6.0, 0.92)]}

        # Back hair inner R & L (3-stage, T=3.0s, asymmetric phases 0.45 / 1.65)
        f["hair_back_inner_r"] = {"rotation": [1.8 * sin_w(t, 3.0, 0.45), 0.0, 0.9 * sin_w(t, 6.0, 0.7)]}
        f["hair_back_inner_r_mid"] = {"rotation": [2.6 * sin_w(t, 3.0, 0.77), 0.0, 1.2 * sin_w(t, 6.0, 1.05)]}
        f["hair_back_inner_r_tip"] = {"rotation": [4.2 * sin_w(t, 3.0, 1.11), 0.0, 1.6 * sin_w(t, 6.0, 1.40)]}

        f["hair_back_inner_l"] = {"rotation": [1.8 * sin_w(t, 3.0, 1.65), 0.0, -0.9 * sin_w(t, 6.0, 2.1)]}
        f["hair_back_inner_l_mid"] = {"rotation": [2.6 * sin_w(t, 3.0, 1.97), 0.0, -1.2 * sin_w(t, 6.0, 2.45)]}
        f["hair_back_inner_l_tip"] = {"rotation": [4.2 * sin_w(t, 3.0, 2.31), 0.0, -1.6 * sin_w(t, 6.0, 2.80)]}

        # Back hair outer R & L (2-stage, T=2.4s, asymmetric phases 0.95 / 2.05)
        f["hair_back_outer_r"] = {"rotation": [2.2 * sin_w(t, 2.4, 0.95), 0.0, 1.1 * sin_w(t, 4.0, 0.6)]}
        f["hair_back_outer_r_tip"] = {"rotation": [4.0 * sin_w(t, 2.4, 1.33), 0.0, 1.7 * sin_w(t, 4.0, 0.98)]}

        f["hair_back_outer_l"] = {"rotation": [2.2 * sin_w(t, 2.4, 2.05), 0.0, -1.1 * sin_w(t, 4.0, 1.8)]}
        f["hair_back_outer_l_tip"] = {"rotation": [4.0 * sin_w(t, 2.4, 2.43), 0.0, -1.7 * sin_w(t, 4.0, 2.18)]}

        # Side hair: DISTINCT periods R=3.0s vs L=2.4s!
        f["side_hair_right"] = {"rotation": [2.0 * sin_w(t, 3.0, 0.25), 0.0, 1.1 * sin_w(t, 4.0, 0.1)]}
        f["side_hair_right_tip"] = {"rotation": [3.6 * sin_w(t, 3.0, 0.60), 0.0, 1.6 * sin_w(t, 4.0, 0.45)]}
        f["side_hair_left"] = {"rotation": [2.2 * sin_w(t, 2.4, 0.70), 0.0, -1.1 * sin_w(t, 3.0, 0.5)]}
        f["side_hair_left_tip"] = {"rotation": [3.8 * sin_w(t, 2.4, 1.05), 0.0, -1.6 * sin_w(t, 3.0, 0.85)]}

        # Gold chain -> ruby drop delicate pendulum (T=2.0s)
        f["ornament_chain"] = {"rotation": [1.4 * sin_w(t, 2.0, 0.1), 0.0, 2.4 * sin_w(t, 2.0, 0.3)]}
        f["ornament_chain_drop"] = {"rotation": [2.1 * sin_w(t, 2.0, 0.32), 0.0, 3.8 * sin_w(t, 2.0, 0.52)]}

        # Bustle ribbons: DISTINCT periods R=2.4s vs L=3.0s, 2-stage whip lag
        f["ribbon_right"] = {"rotation": [2.8 * sin_w(t, 2.4, 0.3), 0.0, 1.6 * sin_w(t, 4.0, 0.2)]}
        f["ribbon_right_tip"] = {"rotation": [5.2 * sin_w(t, 2.4, 0.66), 0.0, 2.6 * sin_w(t, 4.0, 0.56)]}
        f["ribbon_left"] = {"rotation": [2.8 * sin_w(t, 3.0, 1.1), 0.0, -1.6 * sin_w(t, 6.0, 0.8)]}
        f["ribbon_left_tip"] = {"rotation": [5.2 * sin_w(t, 3.0, 1.46), 0.0, -2.6 * sin_w(t, 6.0, 1.16)]}

        # Skirt cloth panels & sweeping rear train
        f["skirt_front_right"] = {"rotation": [1.5 * sin_w(t, 6.0, 0.3), 0.0, 0.9 * sin_w(t, 4.0, 0.2)]}
        f["skirt_front_left"] = {"rotation": [1.5 * sin_w(t, 6.0, 2.1), 0.0, -0.9 * sin_w(t, 4.0, 1.7)]}
        f["skirt_side_right"] = {"rotation": [1.0 * sin_w(t, 4.0, 0.9), 0.0, 1.9 * sin_w(t, 4.0, 0.9)]}
        f["skirt_side_left"] = {"rotation": [1.0 * sin_w(t, 4.0, 2.6), 0.0, -1.9 * sin_w(t, 4.0, 2.6)]}
        f["skirt_back_upper"] = {"rotation": [2.0 * sin_w(t, 6.0, 0.2), 0.0, 0.8 * sin_w(t, 6.0, 1.1)]}
        f["skirt_train"] = {"rotation": [4.4 * sin_w(t, 6.0, 0.75), 0.0, 1.5 * sin_w(t, 6.0, 1.65)]}
        return f

    # --- 2. WALK (1.40s seamless queenly gliding stride) ---
    def walk_frame(t: float) -> dict[str, Any]:
        T = 1.4
        ph = sin_w(t, T)
        ph2 = sin_w(t, T * 0.5)
        f: dict[str, Any] = {}

        f["body"] = {
            "position": [0.0, 0.15 + 0.15 * cos_w(t, T * 0.5), 0.0],
            "rotation": [3.2 + 0.8 * ph2, 2.6 * ph, 1.0 * ph],
        }
        f["head"] = {
            "rotation": [-2.2 + 0.9 * sin_w(t, T * 0.5, 0.12), -2.2 * ph, -0.7 * ph],
        }
        # Smooth gliding legs
        f["right_leg"] = {"rotation": [18.0 * ph, 0.0, 0.0]}
        f["left_leg"] = {"rotation": [-18.0 * ph, 0.0, 0.0]}

        # Calm poised arms countering stride
        f["right_arm"] = {"rotation": [-4.0 - 9.0 * ph, 0.0, 9.5 + 1.4 * ph2]}
        f["right_forearm"] = {"rotation": [-18.0 - 3.5 * sin_w(t, T, 0.14), 0.0, 0.0]}
        f["left_arm"] = {"rotation": [-4.0 + 9.0 * ph, 0.0, -9.5 - 1.4 * ph2]}
        f["left_forearm"] = {"rotation": [-18.0 + 3.5 * sin_w(t, T, 0.14), 0.0, 0.0]}

        # Collar & frills trail slightly with glide
        f["collar_center"] = {"rotation": [2.2 + 1.1 * sin_w(t, T * 0.5, 0.10), 0.0, 0.0]}
        f["collar_right"] = {"rotation": [1.8 + 0.9 * ph2, 0.0, 1.4]}
        f["collar_left"] = {"rotation": [1.8 + 0.9 * ph2, 0.0, -1.4]}
        f["hip_frill_right"] = {"rotation": [4.0 + 1.8 * sin_w(t, T, 0.12), 0.0, 2.2 + 1.2 * ph]}
        f["hip_frill_left"] = {"rotation": [4.0 - 1.8 * sin_w(t, T, 0.12), 0.0, -2.2 - 1.2 * ph]}

        # Wings swept gracefully back with soft beat lag
        wb = sin_w(t, T)
        wfa = sin_w(t, T, 0.15)
        wfn = sin_w(t, T, 0.28)
        f["wing_upper_right"] = {"rotation": [0.0, -6.5 - 6.0 * wb, 3.0 + 3.2 * wb]}
        f["wing_forearm_right"] = {"rotation": [0.0, -5.0 - 6.5 * wfa, 2.0 + 3.0 * wfa]}
        f["wing_finger_out_right"] = {"rotation": [0.0, 0.0, 3.6 * wfn]}
        f["wing_finger_mid_right"] = {"rotation": [0.0, 0.0, 2.9 * sin_w(t, T, 0.34)]}
        f["wing_finger_in_right"] = {"rotation": [0.0, 0.0, 2.3 * sin_w(t, T, 0.40)]}

        f["wing_upper_left"] = {"rotation": [0.0, 6.5 + 6.0 * wb, -3.0 - 3.2 * wb]}
        f["wing_forearm_left"] = {"rotation": [0.0, 5.0 + 6.5 * wfa, -2.0 - 3.0 * wfa]}
        f["wing_finger_out_left"] = {"rotation": [0.0, 0.0, -3.6 * wfn]}
        f["wing_finger_mid_left"] = {"rotation": [0.0, 0.0, -2.9 * sin_w(t, T, 0.34)]}
        f["wing_finger_in_left"] = {"rotation": [0.0, 0.0, -2.3 * sin_w(t, T, 0.40)]}

        # Skirt front panels part forward with advancing legs so zero clipping!
        r_adv = max(0.0, -ph)
        l_adv = max(0.0, ph)
        f["skirt_front_right"] = {"rotation": [-1.0 - 10.5 * r_adv, 0.0, 1.5 * r_adv]}
        f["skirt_front_left"] = {"rotation": [-1.0 - 10.5 * l_adv, 0.0, -1.5 * l_adv]}
        f["skirt_side_right"] = {"rotation": [3.5 + 2.0 * ph, 0.0, 3.2 + 2.2 * sin_w(t, T, 0.14)]}
        f["skirt_side_left"] = {"rotation": [3.5 - 2.0 * ph, 0.0, -3.2 + 2.2 * sin_w(t, T, 0.14)]}
        f["skirt_back_upper"] = {"rotation": [9.0 + 3.0 * sin_w(t, T * 0.5, 0.08), 0.0, -1.8 * sin_w(t, T, 0.10)]}
        f["skirt_train"] = {"rotation": [11.0 + 5.5 * sin_w(t, T * 0.5, 0.28), 0.0, -3.2 * sin_w(t, T, 0.28)]}

        # All hair chains stream backward with progressive lag (root 0 -> mid +0.12s -> tip +0.24s)
        f["hair_back_center"] = {"rotation": [7.5 + 2.5 * sin_w(t, T * 0.5), 0.0, -1.4 * ph]}
        f["hair_back_center_mid"] = {"rotation": [6.5 + 3.5 * sin_w(t, T * 0.5, 0.12), 0.0, -1.9 * sin_w(t, T, 0.12)]}
        f["hair_back_center_tip"] = {"rotation": [5.5 + 5.0 * sin_w(t, T * 0.5, 0.24), 0.0, -2.5 * sin_w(t, T, 0.24)]}

        f["hair_back_inner_r"] = {"rotation": [7.0 + 2.4 * sin_w(t, T * 0.5, 0.06), 0.0, 1.2 + 1.1 * ph]}
        f["hair_back_inner_r_mid"] = {"rotation": [6.0 + 3.2 * sin_w(t, T * 0.5, 0.18), 0.0, 1.6 * sin_w(t, T, 0.18)]}
        f["hair_back_inner_r_tip"] = {"rotation": [5.2 + 4.4 * sin_w(t, T * 0.5, 0.30), 0.0, 2.2 * sin_w(t, T, 0.30)]}

        f["hair_back_inner_l"] = {"rotation": [7.0 + 2.4 * sin_w(t, T * 0.5, 0.22), 0.0, -1.2 + 1.1 * ph]}
        f["hair_back_inner_l_mid"] = {"rotation": [6.0 + 3.2 * sin_w(t, T * 0.5, 0.34), 0.0, -1.6 * sin_w(t, T, 0.34)]}
        f["hair_back_inner_l_tip"] = {"rotation": [5.2 + 4.4 * sin_w(t, T * 0.5, 0.46), 0.0, -2.2 * sin_w(t, T, 0.46)]}

        f["hair_back_outer_r"] = {"rotation": [6.5 + 2.6 * sin_w(t, T * 0.5, 0.10), 0.0, 2.0 + 1.5 * sin_w(t, T, 0.08)]}
        f["hair_back_outer_r_tip"] = {"rotation": [5.5 + 4.5 * sin_w(t, T * 0.5, 0.26), 0.0, 2.6 * sin_w(t, T, 0.24)]}
        f["hair_back_outer_l"] = {"rotation": [6.5 + 2.6 * sin_w(t, T * 0.5, 0.28), 0.0, -2.0 + 1.5 * sin_w(t, T, 0.22)]}
        f["hair_back_outer_l_tip"] = {"rotation": [5.5 + 4.5 * sin_w(t, T * 0.5, 0.44), 0.0, -2.6 * sin_w(t, T, 0.38)]}

        f["side_hair_right"] = {"rotation": [6.0 + 2.0 * sin_w(t, T * 0.5, 0.05), 0.0, 1.4]}
        f["side_hair_right_tip"] = {"rotation": [4.5 + 3.5 * sin_w(t, T * 0.5, 0.18), 0.0, 1.8 * sin_w(t, T, 0.18)]}
        f["side_hair_left"] = {"rotation": [6.0 + 2.0 * sin_w(t, T * 0.5, 0.20), 0.0, -1.4]}
        f["side_hair_left_tip"] = {"rotation": [4.5 + 3.5 * sin_w(t, T * 0.5, 0.34), 0.0, -1.8 * sin_w(t, T, 0.34)]}

        f["ornament_chain"] = {"rotation": [5.5 + 2.2 * sin_w(t, T * 0.5, 0.08), 0.0, -2.6 * sin_w(t, T, 0.08)]}
        f["ornament_chain_drop"] = {"rotation": [4.0 + 3.5 * sin_w(t, T * 0.5, 0.20), 0.0, -4.0 * sin_w(t, T, 0.20)]}

        f["ribbon_right"] = {"rotation": [8.5 + 3.0 * sin_w(t, T * 0.5, 0.06), 0.0, 2.0 + 1.4 * ph]}
        f["ribbon_right_tip"] = {"rotation": [9.5 + 5.5 * sin_w(t, T * 0.5, 0.22), 0.0, 3.0 * sin_w(t, T, 0.22)]}
        f["ribbon_left"] = {"rotation": [8.5 + 3.0 * sin_w(t, T * 0.5, 0.24), 0.0, -2.0 + 1.4 * ph]}
        f["ribbon_left_tip"] = {"rotation": [9.5 + 5.5 * sin_w(t, T * 0.5, 0.40), 0.0, -3.0 * sin_w(t, T, 0.40)]}
        return f

    # --- 3. HURT (0.50s sharp regal recoil + damped root-to-tip whip) ---
    def hurt_frame(t: float) -> dict[str, Any]:
        def env(delay: float, peak_t: float = 0.10, end_t: float = 0.50) -> float:
            u = t - delay
            if u <= 0.0 or u >= end_t - delay:
                return 0.0
            rise = peak_t
            if u < rise:
                return math.sin((u / rise) * math.pi * 0.5)
            d = (u - rise) / max(0.05, (end_t - delay - rise))
            return math.cos(d * math.pi * 0.5) * (1.0 - 0.15 * math.sin(d * math.pi * 2.0))

        e0 = env(0.0)
        e1 = env(0.05)
        e2 = env(0.10)
        e3 = env(0.15)
        f: dict[str, Any] = {}

        f["body"] = {
            "position": [0.0, -0.85 * e0, 0.0],
            "rotation": [-13.0 * e0, 7.0 * e0, -4.5 * e0],
        }
        f["head"] = {"rotation": [-9.0 * e1, -5.0 * e0, 3.0 * e1]}
        f["right_leg"] = {"rotation": [8.0 * e0, 0.0, 2.0 * e0]}
        f["left_leg"] = {"rotation": [-6.0 * e0, 0.0, -2.0 * e0]}
        f["right_arm"] = {"rotation": [-16.0 * e0, 0.0, 9.0 + 16.0 * e0]}
        f["right_forearm"] = {"rotation": [-18.0 - 16.0 * e1, 0.0, 0.0]}
        f["left_arm"] = {"rotation": [-14.0 * e0, 0.0, -9.0 - 18.0 * e0]}
        f["left_forearm"] = {"rotation": [-18.0 - 18.0 * e1, 0.0, 0.0]}

        f["collar_center"] = {"rotation": [5.5 * e1, 0.0, 0.0]}
        f["collar_right"] = {"rotation": [4.0 * e1, 0.0, 3.5 * e1]}
        f["collar_left"] = {"rotation": [4.0 * e1, 0.0, -3.5 * e1]}
        f["hip_frill_right"] = {"rotation": [4.0 * e1, 0.0, 5.0 * e1]}
        f["hip_frill_left"] = {"rotation": [4.0 * e1, 0.0, -5.0 * e1]}

        # Defensive wing flare with forearm/finger lag
        f["wing_upper_right"] = {"rotation": [0.0, -16.0 * e0, 9.0 * e0]}
        f["wing_forearm_right"] = {"rotation": [0.0, -14.0 * e1, 8.0 * e1]}
        f["wing_finger_out_right"] = {"rotation": [0.0, 0.0, 10.0 * e2]}
        f["wing_finger_mid_right"] = {"rotation": [0.0, 0.0, 8.0 * e2]}
        f["wing_finger_in_right"] = {"rotation": [0.0, 0.0, 6.0 * e2]}
        f["wing_upper_left"] = {"rotation": [0.0, 16.0 * e0, -9.0 * e0]}
        f["wing_forearm_left"] = {"rotation": [0.0, 14.0 * e1, -8.0 * e1]}
        f["wing_finger_out_left"] = {"rotation": [0.0, 0.0, -10.0 * e2]}
        f["wing_finger_mid_left"] = {"rotation": [0.0, 0.0, -8.0 * e2]}
        f["wing_finger_in_left"] = {"rotation": [0.0, 0.0, -6.0 * e2]}

        # Hair, ribbons, chain & skirt whip backward/outward with progressive lag
        f["hair_back_center"] = {"rotation": [9.0 * e1, 0.0, 3.5 * e1]}
        f["hair_back_center_mid"] = {"rotation": [12.0 * e2, 0.0, 4.5 * e2]}
        f["hair_back_center_tip"] = {"rotation": [15.0 * e3, 0.0, 6.0 * e3]}

        for s, sg in (("r", 1.0), ("l", -1.0)):
            f[f"hair_back_inner_{s}"] = {"rotation": [8.5 * e1, 0.0, sg * 3.0 * e1]}
            f[f"hair_back_inner_{s}_mid"] = {"rotation": [11.0 * e2, 0.0, sg * 4.0 * e2]}
            f[f"hair_back_inner_{s}_tip"] = {"rotation": [13.5 * e3, 0.0, sg * 5.0 * e3]}
            f[f"hair_back_outer_{s}"] = {"rotation": [9.0 * e1, 0.0, sg * 5.0 * e1]}
            f[f"hair_back_outer_{s}_tip"] = {"rotation": [13.0 * e2, 0.0, sg * 6.5 * e2]}

        f["side_hair_right"] = {"rotation": [8.0 * e1, 0.0, 5.0 * e1]}
        f["side_hair_right_tip"] = {"rotation": [12.0 * e2, 0.0, 6.5 * e2]}
        f["side_hair_left"] = {"rotation": [8.0 * e1, 0.0, -5.0 * e1]}
        f["side_hair_left_tip"] = {"rotation": [12.0 * e2, 0.0, -6.5 * e2]}

        f["ornament_chain"] = {"rotation": [10.0 * e1, 0.0, -8.0 * e1]}
        f["ornament_chain_drop"] = {"rotation": [14.0 * e2, 0.0, -12.0 * e2]}

        f["ribbon_right"] = {"rotation": [10.0 * e1, 0.0, 4.0 * e1]}
        f["ribbon_right_tip"] = {"rotation": [14.0 * e2, 0.0, 6.0 * e2]}
        f["ribbon_left"] = {"rotation": [10.0 * e1, 0.0, -4.0 * e1]}
        f["ribbon_left_tip"] = {"rotation": [14.0 * e2, 0.0, -6.0 * e2]}

        f["skirt_front_right"] = {"rotation": [-7.0 * e1, 0.0, 4.0 * e1]}
        f["skirt_front_left"] = {"rotation": [-7.0 * e1, 0.0, -4.0 * e1]}
        f["skirt_side_right"] = {"rotation": [4.0 * e1, 0.0, 8.0 * e1]}
        f["skirt_side_left"] = {"rotation": [4.0 * e1, 0.0, -8.0 * e1]}
        f["skirt_back_upper"] = {"rotation": [9.0 * e1, 0.0, 2.0 * e1]}
        f["skirt_train"] = {"rotation": [13.0 * e2, 0.0, 3.5 * e2]}
        return f

    # --- 4. DEATH (0.95s hold_on_last_frame — royal kneeling collapse inside 20-tick deathTime) ---
    def death_frame(t: float) -> dict[str, Any]:
        # Phase 1: 0.00 -> 0.25s shock stagger arch back
        shock = math.sin(clamp01(t / 0.25) * math.pi) if t < 0.25 else 0.0
        # Phase 2: 0.18 -> 0.72s kneeling descent & forward bow
        sink = smoothstep((t - 0.18) / 0.54)
        # Phase 3: 0.55 -> 0.95s final wings fold & head droop
        settle = smoothstep((t - 0.55) / 0.40)
        settle_late = smoothstep((t - 0.65) / 0.30)

        f: dict[str, Any] = {}
        f["body"] = {
            "position": [0.0, -4.0 * sink, 0.0],
            "rotation": [-10.0 * shock + 24.0 * sink, 6.0 * sink, -4.0 * sink],
        }
        f["head"] = {
            "rotation": [-10.0 * shock + 24.0 * settle, -5.0 * sink, -6.0 * settle],
        }
        # Kneeling legs drop & fold backward resting gently on floor
        f["right_leg"] = {
            "position": [0.0, -3.5 * sink, 0.0],
            "rotation": [48.0 * sink, 0.0, 4.0 * sink],
        }
        f["left_leg"] = {
            "position": [0.0, -3.5 * sink, 0.0],
            "rotation": [38.0 * sink, 0.0, -4.0 * sink],
        }
        # Arms flung wide in shock, then drop limp
        f["right_arm"] = {"rotation": [-4.0 - 18.0 * shock + 16.0 * settle, 0.0, 9.0 + 26.0 * shock - 2.0 * settle]}
        f["right_forearm"] = {"rotation": [-16.0 - 14.0 * shock + 24.0 * settle, 0.0, 0.0]}
        f["left_arm"] = {"rotation": [-4.0 - 18.0 * shock + 18.0 * settle, 0.0, -9.0 - 28.0 * shock + 2.0 * settle]}
        f["left_forearm"] = {"rotation": [-16.0 - 14.0 * shock + 26.0 * settle, 0.0, 0.0]}

        f["collar_center"] = {"rotation": [4.0 * shock + 6.0 * settle, 0.0, 0.0]}
        f["collar_right"] = {"rotation": [3.0 * shock + 4.0 * settle, 0.0, 3.0 * shock - 4.0 * settle]}
        f["collar_left"] = {"rotation": [3.0 * shock + 4.0 * settle, 0.0, -3.0 * shock + 4.0 * settle]}
        f["hip_frill_right"] = {"rotation": [4.0 * sink, 0.0, 12.0 * sink]}
        f["hip_frill_left"] = {"rotation": [4.0 * sink, 0.0, -12.0 * sink]}

        # Wings flare wide on shock, then fold heavily inward & droop sequentially
        f["wing_upper_right"] = {"rotation": [0.0, -24.0 * shock + 32.0 * settle, 14.0 * shock - 28.0 * settle]}
        f["wing_forearm_right"] = {"rotation": [0.0, -18.0 * shock + 28.0 * settle_late, 10.0 * shock - 12.0 * settle_late]}
        f["wing_finger_out_right"] = {"rotation": [0.0, 0.0, 10.0 * shock - 12.0 * settle_late]}
        f["wing_finger_mid_right"] = {"rotation": [0.0, 0.0, 8.0 * shock - 10.0 * settle_late]}
        f["wing_finger_in_right"] = {"rotation": [0.0, 0.0, 6.0 * shock - 8.0 * settle_late]}

        f["wing_upper_left"] = {"rotation": [0.0, 24.0 * shock - 32.0 * settle, -14.0 * shock + 28.0 * settle]}
        f["wing_forearm_left"] = {"rotation": [0.0, 18.0 * shock - 28.0 * settle_late, -10.0 * shock + 12.0 * settle_late]}
        f["wing_finger_out_left"] = {"rotation": [0.0, 0.0, -10.0 * shock + 12.0 * settle_late]}
        f["wing_finger_mid_left"] = {"rotation": [0.0, 0.0, -8.0 * shock + 10.0 * settle_late]}
        f["wing_finger_in_left"] = {"rotation": [0.0, 0.0, -6.0 * shock + 8.0 * settle_late]}

        # Skirt panels bloom out around kneeling pose like crimson petals
        f["skirt_front_right"] = {"rotation": [-8.0 * shock - 30.0 * sink, 0.0, 8.0 * sink]}
        f["skirt_front_left"] = {"rotation": [-8.0 * shock - 28.0 * sink, 0.0, -8.0 * sink]}
        f["skirt_side_right"] = {"rotation": [4.0 * sink, 0.0, 26.0 * sink]}
        f["skirt_side_left"] = {"rotation": [4.0 * sink, 0.0, -26.0 * sink]}
        f["skirt_back_upper"] = {"rotation": [12.0 * shock + 12.0 * sink, 0.0, 0.0]}
        f["skirt_train"] = {"rotation": [14.0 * shock + 16.0 * settle, 0.0, 0.0]}

        # Hair cascades forward over drooping shoulders with progressive lag
        f["hair_back_center"] = {"rotation": [10.0 * shock - 26.0 * settle, 0.0, 2.0 * settle]}
        f["hair_back_center_mid"] = {"rotation": [14.0 * shock - 14.0 * settle_late, 0.0, 2.5 * settle_late]}
        f["hair_back_center_tip"] = {"rotation": [16.0 * shock - 8.0 * settle_late, 0.0, 3.0 * settle_late]}
        for s, sg in (("r", 1.0), ("l", -1.0)):
            f[f"hair_back_inner_{s}"] = {"rotation": [10.0 * shock - 24.0 * settle, 0.0, sg * 6.0 * settle]}
            f[f"hair_back_inner_{s}_mid"] = {"rotation": [12.0 * shock - 12.0 * settle_late, 0.0, sg * 4.0 * settle_late]}
            f[f"hair_back_inner_{s}_tip"] = {"rotation": [14.0 * shock - 6.0 * settle_late, 0.0, sg * 3.0 * settle_late]}
            f[f"hair_back_outer_{s}"] = {"rotation": [10.0 * shock - 22.0 * settle, 0.0, sg * 10.0 * settle]}
            f[f"hair_back_outer_{s}_tip"] = {"rotation": [14.0 * shock - 8.0 * settle_late, 0.0, sg * 5.0 * settle_late]}

        f["side_hair_right"] = {"rotation": [10.0 * shock - 28.0 * settle, 0.0, 8.0 * settle]}
        f["side_hair_right_tip"] = {"rotation": [12.0 * shock - 16.0 * settle_late, 0.0, 4.0 * settle_late]}
        f["side_hair_left"] = {"rotation": [10.0 * shock - 28.0 * settle, 0.0, -8.0 * settle]}
        f["side_hair_left_tip"] = {"rotation": [12.0 * shock - 16.0 * settle_late, 0.0, -4.0 * settle_late]}
        f["ornament_chain"] = {"rotation": [10.0 * shock - 32.0 * settle, 0.0, -8.0 * settle]}
        f["ornament_chain_drop"] = {"rotation": [14.0 * shock - 18.0 * settle_late, 0.0, -6.0 * settle_late]}
        f["ribbon_right"] = {"rotation": [12.0 * shock - 14.0 * sink, 0.0, 8.0 * sink]}
        f["ribbon_right_tip"] = {"rotation": [16.0 * shock - 10.0 * settle, 0.0, 6.0 * settle]}
        f["ribbon_left"] = {"rotation": [12.0 * shock - 14.0 * sink, 0.0, -8.0 * sink]}
        f["ribbon_left_tip"] = {"rotation": [16.0 * shock - 10.0 * settle, 0.0, -6.0 * settle]}
        return f

    # --- 5. ATTACK_MELEE (0.70s — synced to ACTION_BLOOD_ORB 14t, release fires at 6t = 0.30s) ---
    def attack_melee_frame(t: float) -> dict[str, Any]:
        # Phase 1: Windup 0.00 -> 0.25s (coil back & twist right)
        # Phase 2: Release 0.25 -> 0.38s (sharp claw swipe across, peak at 0.30s)
        # Phase 3: Recovery 0.38 -> 0.70s (return smoothly while hair/skirt trail)
        def bump(start: float, peak: float, end: float, tt: float) -> float:
            if tt <= start or tt >= end:
                return 0.0
            if tt < peak:
                return smoothstep((tt - start) / max(1e-4, peak - start))
            return 1.0 - smoothstep((tt - peak) / max(1e-4, end - peak))

        def env_lag(delay: float) -> float:
            return bump(delay, 0.32 + delay * 0.65, 0.70, t)

        wind = bump(0.0, 0.22, 0.32, t)
        strike = bump(0.20, 0.30, 0.56, t)
        slash_ext = bump(0.24, 0.36, 0.68, t)
        settle_w = smoothstep((t - 0.52) / 0.18) if t > 0.52 else 0.0
        end_fade = 1.0 - settle_w

        w_arm_l = bump(0.02, 0.24, 0.58, t)
        wg_up = -12.0 * wind + 16.0 * bump(0.22, 0.34, 0.62, t)
        wg_fa = -10.0 * bump(0.05, 0.27, 0.40, t) + 14.0 * bump(0.27, 0.39, 0.66, t)
        wg_f1 = 10.0 * bump(0.28, 0.42, 0.69, t)
        wg_f2 = 8.5 * bump(0.31, 0.44, 0.70, t)
        wg_f3 = 7.0 * bump(0.34, 0.46, 0.70, t)

        # Delayed follow-through envelopes for hair, chain, ribbons & skirt (root -> mid -> tip)
        lag0 = env_lag(0.00)
        lag1 = env_lag(0.05)
        lag2 = env_lag(0.11)
        lag3 = env_lag(0.16)
        sw_dir = -wind + slash_ext * 1.15

        f: dict[str, Any] = {}
        f["body"] = {
            "position": [0.0, -0.45 * wind + 0.15 * strike, 0.0],
            "rotation": [-8.0 * wind + 12.0 * strike, 18.0 * wind - 22.0 * strike, -4.0 * wind + 5.0 * strike],
        }
        f["head"] = {
            "rotation": [-4.0 * wind + 6.0 * strike, -12.0 * wind + 14.0 * strike, 2.5 * wind - 3.0 * strike],
        }
        f["right_leg"] = {"rotation": [10.0 * wind - 8.0 * strike, 0.0, 2.0 * wind]}
        f["left_leg"] = {"rotation": [-8.0 * wind + 10.0 * strike, 0.0, -2.0 * wind]}

        f["right_arm"] = {
            "rotation": [-4.0 - 52.0 * wind - 92.0 * bump(0.22, 0.30, 0.44, t) - 42.0 * bump(0.32, 0.42, 0.66, t),
                         16.0 * wind - 24.0 * slash_ext,
                         9.0 + 25.0 * wind - 3.0 * slash_ext],
        }
        f["right_forearm"] = {
            "rotation": [-16.0 - 28.0 * wind + 8.0 * strike, 0.0, 0.0],
        }
        f["left_arm"] = {
            "rotation": [-4.0 - 18.0 * w_arm_l + 14.0 * strike, -8.0 * strike, -9.0 - 14.0 * w_arm_l],
        }
        f["left_forearm"] = {"rotation": [-16.0 - 14.0 * w_arm_l, 0.0, 0.0]}

        f["collar_center"] = {"rotation": [4.5 * lag1, 0.0, -2.0 * sw_dir]}
        f["collar_right"] = {"rotation": [3.5 * lag1, 0.0, 3.0 * lag1]}
        f["collar_left"] = {"rotation": [3.5 * lag1, 0.0, -3.0 * lag1]}
        f["hip_frill_right"] = {"rotation": [4.0 * lag1, 0.0, 6.0 * lag1]}
        f["hip_frill_left"] = {"rotation": [4.0 * lag1, 0.0, -5.0 * lag1]}

        f["wing_upper_right"] = {"rotation": [0.0, -wg_up, wg_up * 0.45]}
        f["wing_forearm_right"] = {"rotation": [0.0, -wg_fa, wg_fa * 0.42]}
        f["wing_finger_out_right"] = {"rotation": [0.0, 0.0, wg_f1]}
        f["wing_finger_mid_right"] = {"rotation": [0.0, 0.0, wg_f2]}
        f["wing_finger_in_right"] = {"rotation": [0.0, 0.0, wg_f3]}
        f["wing_upper_left"] = {"rotation": [0.0, wg_up * 0.92, -wg_up * 0.40]}
        f["wing_forearm_left"] = {"rotation": [0.0, wg_fa * 0.92, -wg_fa * 0.38]}
        f["wing_finger_out_left"] = {"rotation": [0.0, 0.0, -wg_f1 * 0.92]}
        f["wing_finger_mid_left"] = {"rotation": [0.0, 0.0, -wg_f2 * 0.92]}
        f["wing_finger_in_left"] = {"rotation": [0.0, 0.0, -wg_f3 * 0.92]}

        # Asymmetric root -> mid -> tip hair whip & skirt lag
        f["hair_back_center"] = {"rotation": [9.0 * lag1, 0.0, -9.0 * sw_dir * end_fade]}
        f["hair_back_center_mid"] = {"rotation": [12.0 * lag2, 0.0, -12.0 * bump(0.05, 0.38, 0.70, t) * (1.0 - 2.0 * wind)]}
        f["hair_back_center_tip"] = {"rotation": [16.0 * lag3, 0.0, -15.0 * bump(0.10, 0.44, 0.70, t)]}

        f["hair_back_inner_r"] = {"rotation": [8.0 * bump(0.02, 0.32, 0.68, t), 0.0, 8.0 * lag1]}
        f["hair_back_inner_r_mid"] = {"rotation": [11.5 * bump(0.07, 0.38, 0.70, t), 0.0, 10.5 * lag2]}
        f["hair_back_inner_r_tip"] = {"rotation": [14.5 * bump(0.13, 0.44, 0.70, t), 0.0, 12.5 * lag3]}

        f["hair_back_inner_l"] = {"rotation": [7.5 * bump(0.04, 0.34, 0.69, t), 0.0, -6.5 * lag1]}
        f["hair_back_inner_l_mid"] = {"rotation": [10.5 * bump(0.09, 0.40, 0.70, t), 0.0, -9.0 * lag2]}
        f["hair_back_inner_l_tip"] = {"rotation": [13.5 * bump(0.15, 0.46, 0.70, t), 0.0, -11.5 * lag3]}

        f["hair_back_outer_r"] = {"rotation": [8.5 * lag1, 0.0, 11.0 * bump(0.03, 0.35, 0.69, t)]}
        f["hair_back_outer_r_tip"] = {"rotation": [13.0 * lag2, 0.0, 14.0 * bump(0.09, 0.42, 0.70, t)]}
        f["hair_back_outer_l"] = {"rotation": [7.5 * bump(0.05, 0.36, 0.69, t), 0.0, -9.5 * bump(0.05, 0.37, 0.69, t)]}
        f["hair_back_outer_l_tip"] = {"rotation": [12.0 * lag3, 0.0, -13.0 * bump(0.11, 0.44, 0.70, t)]}

        f["side_hair_right"] = {"rotation": [7.0 * lag1, 0.0, 8.5 * lag1]}
        f["side_hair_right_tip"] = {"rotation": [11.5 * lag2, 0.0, 12.0 * lag2]}
        f["side_hair_left"] = {"rotation": [6.5 * bump(0.04, 0.35, 0.69, t), 0.0, -7.5 * bump(0.04, 0.35, 0.69, t)]}
        f["side_hair_left_tip"] = {"rotation": [10.5 * lag3, 0.0, -10.5 * lag3]}

        f["ornament_chain"] = {"rotation": [9.0 * lag1, 0.0, -10.0 * lag1]}
        f["ornament_chain_drop"] = {"rotation": [14.0 * lag2, 0.0, -16.0 * lag2]}

        f["ribbon_right"] = {"rotation": [10.0 * lag1, 0.0, 9.0 * lag1]}
        f["ribbon_right_tip"] = {"rotation": [15.5 * lag2, 0.0, 14.0 * lag2]}
        f["ribbon_left"] = {"rotation": [9.0 * bump(0.05, 0.36, 0.69, t), 0.0, -8.5 * bump(0.05, 0.36, 0.69, t)]}
        f["ribbon_left_tip"] = {"rotation": [14.0 * lag3, 0.0, -12.5 * lag3]}

        f["skirt_front_right"] = {"rotation": [-12.0 * bump(0.18, 0.34, 0.66, t), 0.0, 5.5 * lag1]}
        f["skirt_front_left"] = {"rotation": [-9.5 * bump(0.22, 0.38, 0.68, t), 0.0, -5.0 * lag2]}
        f["skirt_side_right"] = {"rotation": [4.0 * lag1, 0.0, 11.0 * lag1]}
        f["skirt_side_left"] = {"rotation": [4.0 * lag2, 0.0, -10.0 * lag2]}
        f["skirt_back_upper"] = {"rotation": [10.5 * lag0, 0.0, -7.5 * sw_dir * end_fade]}
        f["skirt_train"] = {"rotation": [16.0 * lag2, 0.0, -11.5 * bump(0.08, 0.42, 0.70, t)]}
        return f

    # --- 6. ATTACK_CAST (3.15s — synced to ACTION_VAMPIRE_SWORD 63t: windup 0..0.80, fire 0.80..2.40, rec 2.40..3.15) ---
    def attack_cast_frame(t: float) -> dict[str, Any]:
        rise = smoothstep(t / 0.68) * (1.0 - smoothstep((t - 2.38) / 0.77))
        wind = smoothstep(t / 0.55) * (1.0 - smoothstep((t - 0.72) / 0.24))
        rel = smoothstep((t - 0.74) / 0.22) * (1.0 - smoothstep((t - 2.32) / 0.80))
        pulse = sin_w(t, 0.80) * rel
        end_fade = 1.0 - smoothstep((t - 2.75) / 0.40)

        # Wings open moderately during windup, then fold decisively inward on cast release
        def wing_env(lag: float) -> tuple[float, float]:
            tt = max(0.0, t - lag)
            w_o = smoothstep(tt / 0.55) * (1.0 - smoothstep((tt - 0.72) / 0.26))
            w_c = smoothstep((tt - 0.76) / 0.24) * (1.0 - smoothstep((tt - 2.32) / 0.75))
            return w_o, w_c

        wo0, wc0 = wing_env(0.00)
        wo1, wc1 = wing_env(0.14)
        wo2, wc2 = wing_env(0.24)
        wo3, wc3 = wing_env(0.30)

        # Hair & skirt float with distinct desynchronized waves during levitating cast
        f: dict[str, Any] = {}
        f["body"] = {
            "position": [0.0, 1.5 * rise + 0.28 * sin_w(t, 1.05) * rise, 0.0],
            "rotation": [-6.0 * wind + 5.0 * rel, 10.0 * wind - 10.0 * rel, 2.0 * sin_w(t, 1.575) * rise],
        }
        f["head"] = {
            "rotation": [-5.0 * wind + 3.0 * rel, -6.0 * wind + 6.0 * rel, 1.5 * sin_w(t, 1.575, 0.25) * rise],
        }
        f["right_leg"] = {"rotation": [12.0 * rise + 2.5 * sin_w(t, 1.05, 0.2) * rise, 0.0, 2.5 * rise]}
        f["left_leg"] = {"rotation": [6.0 * rise - 2.5 * sin_w(t, 1.05, 0.2) * rise, 0.0, -2.5 * rise]}

        f["right_arm"] = {
            "rotation": [-4.0 - 130.0 * wind - 84.0 * rel + 5.0 * pulse,
                         -8.0 * rel,
                         9.0 + 13.0 * wind - 1.0 * rel],
        }
        f["right_forearm"] = {"rotation": [-16.0 - 6.0 * wind + 6.0 * rel - 3.0 * pulse, 0.0, 0.0]}
        f["left_arm"] = {
            "rotation": [-4.0 - 12.0 * rise + 4.0 * sin_w(t, 1.05, 0.4) * rise,
                         0.0,
                         -9.0 - 5.0 * rise],
        }
        f["left_forearm"] = {"rotation": [-16.0 - 18.0 * rise, 0.0, 0.0]}

        f["collar_center"] = {"rotation": [4.5 * rise + 1.5 * pulse, 0.0, 0.0]}
        f["collar_right"] = {"rotation": [3.5 * rise, 0.0, 3.0 * rise]}
        f["collar_left"] = {"rotation": [3.5 * rise, 0.0, -3.0 * rise]}
        f["hip_frill_right"] = {"rotation": [5.0 * rise, 0.0, 7.5 * rise]}
        f["hip_frill_left"] = {"rotation": [5.0 * rise, 0.0, -7.5 * rise]}

        w_r_y = -17.0 * wo0 + 12.0 * wc0
        w_r_z = 10.0 * wo0 - 8.0 * wc0
        wf_r_y = -15.0 * wo1 + 11.0 * wc1
        wf_r_z = 8.5 * wo1 - 7.0 * wc1
        f["wing_upper_right"] = {"rotation": [0.0, w_r_y, w_r_z]}
        f["wing_forearm_right"] = {"rotation": [0.0, wf_r_y, wf_r_z]}
        f["wing_finger_out_right"] = {"rotation": [0.0, 0.0, 9.0 * wo2 - 6.5 * wc2]}
        f["wing_finger_mid_right"] = {"rotation": [0.0, 0.0, 7.5 * wo3 - 5.5 * wc3]}
        f["wing_finger_in_right"] = {"rotation": [0.0, 0.0, 6.0 * wo3 - 4.5 * wc3]}

        # Slight L/R phase asymmetry
        wo0l, wc0l = wing_env(0.04)
        wo1l, wc1l = wing_env(0.18)
        f["wing_upper_left"] = {"rotation": [0.0, 17.0 * wo0l - 12.0 * wc0l, -10.0 * wo0l + 8.0 * wc0l]}
        f["wing_forearm_left"] = {"rotation": [0.0, 15.0 * wo1l - 11.0 * wc1l, -8.5 * wo1l + 7.0 * wc1l]}
        f["wing_finger_out_left"] = {"rotation": [0.0, 0.0, -9.0 * wo2 + 6.5 * wc2]}
        f["wing_finger_mid_left"] = {"rotation": [0.0, 0.0, -7.5 * wo3 + 5.5 * wc3]}
        f["wing_finger_in_left"] = {"rotation": [0.0, 0.0, -6.0 * wo3 + 4.5 * wc3]}

        # Desynchronized floating hair strands & skirt panels
        f["hair_back_center"] = {"rotation": [(12.0 + 3.5 * sin_w(t, 1.05)) * rise, 0.0, 2.5 * sin_w(t, 1.575, 0.2) * end_fade * rise]}
        f["hair_back_center_mid"] = {"rotation": [(15.0 + 4.5 * sin_w(t, 1.05, 0.22)) * rise, 0.0, 3.2 * sin_w(t, 1.575, 0.45) * rise]}
        f["hair_back_center_tip"] = {"rotation": [(19.0 + 6.0 * sin_w(t, 1.05, 0.44)) * rise, 0.0, 4.2 * sin_w(t, 1.575, 0.70) * rise]}

        f["hair_back_inner_r"] = {"rotation": [(11.0 + 3.0 * sin_w(t, 0.90, 0.15)) * rise, 0.0, 5.5 * rise + 2.0 * sin_w(t, 1.26) * rise]}
        f["hair_back_inner_r_mid"] = {"rotation": [(14.0 + 4.2 * sin_w(t, 0.90, 0.35)) * rise, 0.0, 6.5 * rise + 2.6 * sin_w(t, 1.26, 0.25) * rise]}
        f["hair_back_inner_r_tip"] = {"rotation": [(17.5 + 5.4 * sin_w(t, 0.90, 0.55)) * rise, 0.0, 8.0 * rise + 3.4 * sin_w(t, 1.26, 0.50) * rise]}

        f["hair_back_inner_l"] = {"rotation": [(11.5 + 3.2 * sin_w(t, 1.05, 0.55)) * rise, 0.0, -5.5 * rise - 2.0 * sin_w(t, 1.575, 0.6) * rise]}
        f["hair_back_inner_l_mid"] = {"rotation": [(14.5 + 4.2 * sin_w(t, 1.05, 0.78)) * rise, 0.0, -6.5 * rise - 2.6 * sin_w(t, 1.575, 0.85) * rise]}
        f["hair_back_inner_l_tip"] = {"rotation": [(18.0 + 5.4 * sin_w(t, 1.05, 1.00)) * rise, 0.0, -8.0 * rise - 3.4 * sin_w(t, 1.575, 1.1) * rise]}

        f["hair_back_outer_r"] = {"rotation": [(12.5 + 3.4 * sin_w(t, 0.7875, 0.1)) * rise, 0.0, 8.5 * rise]}
        f["hair_back_outer_r_tip"] = {"rotation": [(16.5 + 5.0 * sin_w(t, 0.7875, 0.32)) * rise, 0.0, 11.0 * rise]}
        f["hair_back_outer_l"] = {"rotation": [(12.0 + 3.4 * sin_w(t, 0.90, 0.45)) * rise, 0.0, -8.5 * rise]}
        f["hair_back_outer_l_tip"] = {"rotation": [(16.0 + 5.0 * sin_w(t, 0.90, 0.68)) * rise, 0.0, -11.0 * rise]}

        f["side_hair_right"] = {"rotation": [(8.0 + 2.8 * sin_w(t, 1.05, 0.18)) * rise, 0.0, 6.0 * rise]}
        f["side_hair_right_tip"] = {"rotation": [(12.0 + 4.4 * sin_w(t, 1.05, 0.40)) * rise, 0.0, 8.5 * rise]}
        f["side_hair_left"] = {"rotation": [(8.5 + 2.8 * sin_w(t, 0.90, 0.50)) * rise, 0.0, -6.0 * rise]}
        f["side_hair_left_tip"] = {"rotation": [(12.5 + 4.4 * sin_w(t, 0.90, 0.72)) * rise, 0.0, -8.5 * rise]}

        f["ornament_chain"] = {"rotation": [9.0 * rise + 2.5 * sin_w(t, 0.7875) * rise, 0.0, -5.0 * rise]}
        f["ornament_chain_drop"] = {"rotation": [12.0 * rise + 4.0 * sin_w(t, 0.7875, 0.22) * rise, 0.0, -8.0 * rise]}

        f["ribbon_right"] = {"rotation": [(14.0 + 4.0 * sin_w(t, 1.05, 0.10)) * rise, 0.0, 7.0 * rise]}
        f["ribbon_right_tip"] = {"rotation": [(19.0 + 6.5 * sin_w(t, 1.05, 0.34)) * rise, 0.0, 10.5 * rise]}
        f["ribbon_left"] = {"rotation": [(13.5 + 4.0 * sin_w(t, 0.90, 0.42)) * rise, 0.0, -7.0 * rise]}
        f["ribbon_left_tip"] = {"rotation": [(18.5 + 6.5 * sin_w(t, 0.90, 0.66)) * rise, 0.0, -10.5 * rise]}

        f["skirt_front_right"] = {"rotation": [-9.5 * rise + 2.0 * sin_w(t, 1.575) * rise, 0.0, 5.0 * rise]}
        f["skirt_front_left"] = {"rotation": [-9.5 * rise + 2.0 * sin_w(t, 1.575, 0.6) * rise, 0.0, -5.0 * rise]}
        f["skirt_side_right"] = {"rotation": [3.5 * rise, 0.0, (11.0 + 3.0 * sin_w(t, 1.05, 0.2)) * rise]}
        f["skirt_side_left"] = {"rotation": [3.5 * rise, 0.0, (-11.0 - 3.0 * sin_w(t, 1.05, 0.8)) * rise]}
        f["skirt_back_upper"] = {"rotation": [(11.0 + 2.5 * sin_w(t, 1.05)) * rise, 0.0, 0.0]}
        f["skirt_train"] = {"rotation": [(16.0 + 4.5 * sin_w(t, 1.05, 0.30)) * rise, 0.0, 0.0]}
        return f

    # --- 7. ATTACK_AREA (1.80s — synced to ACTION_BLOOD_SEA 36t, impact at 18t = 0.90s; reused for APOCALYPSE_DEPLOY) ---
    def attack_area_frame(t: float) -> dict[str, Any]:
        # Phase 1: Windup 0.00 -> 0.85s (majestic rise, arms & wings flared to full span)
        # Phase 2: Release 0.85 -> 1.08s (thunderous wing slam downstroke at t=0.90s!)
        # Phase 3: Recovery 1.08 -> 1.80s (shockwave gusts hair, ribbons & skirt wide outward)
        def bump(start: float, peak: float, end: float, tt: float) -> float:
            if tt <= start or tt >= end:
                return 0.0
            if tt < peak:
                return smoothstep((tt - start) / max(1e-4, peak - start))
            return 1.0 - smoothstep((tt - peak) / max(1e-4, end - peak))

        wind = smoothstep(t / 0.65) * (1.0 - smoothstep((t - 0.78) / 0.14))
        slam = bump(0.78, 0.96, 1.56, t)
        gust0 = bump(0.84, 1.10, 1.76, t)
        gust1 = bump(0.90, 1.18, 1.80, t)
        gust2 = bump(0.96, 1.26, 1.80, t)
        gust3 = bump(1.02, 1.34, 1.80, t)

        def w_flare(lag: float) -> tuple[float, float]:
            tt = max(0.0, t - lag)
            up = smoothstep(tt / 0.62) * (1.0 - smoothstep((tt - 0.76) / 0.16))
            dn = bump(0.78, 0.98, 1.58, tt)
            return up, dn

        wu0, wd0 = w_flare(0.00)
        wu1, wd1 = w_flare(0.11)
        wu2, wd2 = w_flare(0.20)
        wu3, wd3 = w_flare(0.26)

        f: dict[str, Any] = {}
        f["body"] = {
            "position": [0.0, 2.2 * wind - 0.8 * slam, 0.0],
            "rotation": [-10.0 * wind + 16.0 * slam, 0.0, 1.4 * sin_w(t, 0.90) * wind],
        }
        f["head"] = {
            "rotation": [-8.0 * wind + 11.0 * slam, 0.0, 1.2 * sin_w(t, 1.80, 0.2) * (wind + slam)],
        }
        f["right_leg"] = {"rotation": [12.0 * wind - 6.0 * slam, 0.0, 3.0 * wind]}
        f["left_leg"] = {"rotation": [8.0 * wind + 6.0 * slam, 0.0, -3.0 * wind]}

        # Both arms spread wide & high, then plunge down/outward
        f["right_arm"] = {"rotation": [-4.0 - 114.0 * wind - 32.0 * slam, 0.0, 9.0 + 47.0 * wind + 23.0 * slam]}
        f["right_forearm"] = {"rotation": [-16.0 + 2.0 * wind - 12.0 * slam, 0.0, 0.0]}
        f["left_arm"] = {"rotation": [-4.0 - 114.0 * wind - 32.0 * slam, 0.0, -9.0 - 47.0 * wind - 23.0 * slam]}
        f["left_forearm"] = {"rotation": [-16.0 + 2.0 * wind - 12.0 * slam, 0.0, 0.0]}

        f["collar_center"] = {"rotation": [5.0 * wind + 7.5 * gust1, 0.0, 0.0]}
        f["collar_right"] = {"rotation": [4.0 * wind + 5.5 * gust1, 0.0, 5.5 * gust1]}
        f["collar_left"] = {"rotation": [4.0 * wind + 5.5 * gust1, 0.0, -5.5 * gust1]}
        f["hip_frill_right"] = {"rotation": [5.0 * wind + 6.5 * gust1, 0.0, 12.0 * gust1]}
        f["hip_frill_left"] = {"rotation": [5.0 * wind + 6.5 * gust1, 0.0, -12.0 * gust1]}

        # Commanding full-span wings -> thunderous downward beat with forearm/finger lag
        f["wing_upper_right"] = {"rotation": [0.0, -26.0 * wu0 + 22.0 * wd0, 20.0 * wu0 - 24.0 * wd0]}
        f["wing_forearm_right"] = {"rotation": [0.0, -14.0 * wu1 + 18.0 * wd1, 18.0 * wu1 - 18.0 * wd1]}
        f["wing_finger_out_right"] = {"rotation": [0.0, 0.0, 16.0 * wu2 - 14.0 * wd2]}
        f["wing_finger_mid_right"] = {"rotation": [0.0, 0.0, 13.0 * wu3 - 11.5 * wd3]}
        f["wing_finger_in_right"] = {"rotation": [0.0, 0.0, 10.0 * wu3 - 9.0 * wd3]}

        wu0l, wd0l = w_flare(0.03)
        wu1l, wd1l = w_flare(0.14)
        f["wing_upper_left"] = {"rotation": [0.0, 26.0 * wu0l - 22.0 * wd0l, -20.0 * wu0l + 24.0 * wd0l]}
        f["wing_forearm_left"] = {"rotation": [0.0, 14.0 * wu1l - 18.0 * wd1l, -18.0 * wu1l + 18.0 * wd1l]}
        f["wing_finger_out_left"] = {"rotation": [0.0, 0.0, -16.0 * wu2 + 14.0 * wd2]}
        f["wing_finger_mid_left"] = {"rotation": [0.0, 0.0, -13.0 * wu3 + 11.5 * wd3]}
        f["wing_finger_in_left"] = {"rotation": [0.0, 0.0, -10.0 * wu3 + 9.0 * wd3]}

        # Rising dark aura lift during windup, then dramatic outward shockwave flare with asymmetric delays!
        f["hair_back_center"] = {"rotation": [12.0 * wind + 18.0 * gust1, 0.0, 3.0 * sin_w(t, 0.90) * gust1]}
        f["hair_back_center_mid"] = {"rotation": [15.0 * wind + 22.0 * gust2, 0.0, 4.0 * sin_w(t, 0.90, 0.16) * gust2]}
        f["hair_back_center_tip"] = {"rotation": [18.0 * wind + 26.0 * gust3, 0.0, 5.0 * sin_w(t, 0.90, 0.30) * gust3]}

        f["hair_back_inner_r"] = {"rotation": [11.0 * wind + 19.0 * bump(0.86, 1.12, 1.78, t), 0.0, 9.0 * gust1]}
        f["hair_back_inner_r_mid"] = {"rotation": [14.0 * wind + 22.5 * bump(0.93, 1.20, 1.80, t), 0.0, 11.5 * gust2]}
        f["hair_back_inner_r_tip"] = {"rotation": [17.0 * wind + 25.5 * gust3, 0.0, 14.0 * gust3]}

        f["hair_back_inner_l"] = {"rotation": [11.5 * wind + 18.0 * bump(0.89, 1.15, 1.79, t), 0.0, -8.5 * gust1]}
        f["hair_back_inner_l_mid"] = {"rotation": [14.5 * wind + 21.5 * bump(0.96, 1.24, 1.80, t), 0.0, -11.0 * gust2]}
        f["hair_back_inner_l_tip"] = {"rotation": [17.5 * wind + 24.5 * bump(1.04, 1.36, 1.80, t), 0.0, -13.5 * gust3]}

        f["hair_back_outer_r"] = {"rotation": [12.0 * wind + 18.5 * gust1, 0.0, 13.0 * gust1]}
        f["hair_back_outer_r_tip"] = {"rotation": [16.0 * wind + 23.5 * gust2, 0.0, 17.0 * gust2]}
        f["hair_back_outer_l"] = {"rotation": [11.5 * wind + 17.5 * bump(0.88, 1.16, 1.79, t), 0.0, -12.5 * bump(0.88, 1.16, 1.79, t)]}
        f["hair_back_outer_l_tip"] = {"rotation": [15.5 * wind + 22.5 * gust3, 0.0, -16.5 * gust3]}

        f["side_hair_right"] = {"rotation": [8.5 * wind + 14.0 * gust1, 0.0, 11.0 * gust1]}
        f["side_hair_right_tip"] = {"rotation": [12.0 * wind + 18.0 * gust2, 0.0, 15.0 * gust2]}
        f["side_hair_left"] = {"rotation": [9.0 * wind + 13.5 * bump(0.88, 1.15, 1.79, t), 0.0, -10.5 * bump(0.88, 1.15, 1.79, t)]}
        f["side_hair_left_tip"] = {"rotation": [12.5 * wind + 17.5 * gust3, 0.0, -14.5 * gust3]}

        f["ornament_chain"] = {"rotation": [10.0 * wind + 16.0 * gust1, 0.0, -10.0 * gust1]}
        f["ornament_chain_drop"] = {"rotation": [14.0 * wind + 22.0 * gust2, 0.0, -16.0 * gust2]}

        f["ribbon_right"] = {"rotation": [14.0 * wind + 20.0 * gust1, 0.0, 10.0 * gust1]}
        f["ribbon_right_tip"] = {"rotation": [19.0 * wind + 26.0 * gust2, 0.0, 14.5 * gust2]}
        f["ribbon_left"] = {"rotation": [13.5 * wind + 19.0 * bump(0.89, 1.16, 1.79, t), 0.0, -9.5 * bump(0.89, 1.16, 1.79, t)]}
        f["ribbon_left_tip"] = {"rotation": [18.5 * wind + 25.0 * gust3, 0.0, -14.0 * gust3]}

        f["skirt_front_right"] = {"rotation": [-10.0 * wind - 22.0 * gust0, 0.0, 9.0 * gust1]}
        f["skirt_front_left"] = {"rotation": [-10.0 * wind - 21.0 * bump(0.87, 1.13, 1.78, t), 0.0, -8.5 * bump(0.87, 1.13, 1.78, t)]}
        f["skirt_side_right"] = {"rotation": [3.5 * wind, 0.0, 12.0 * wind + 20.0 * gust1]}
        f["skirt_side_left"] = {"rotation": [3.5 * wind, 0.0, -12.0 * wind - 19.5 * bump(0.88, 1.15, 1.79, t)]}
        f["skirt_back_upper"] = {"rotation": [10.0 * wind + 16.0 * gust0, 0.0, 0.0]}
        f["skirt_train"] = {"rotation": [15.0 * wind + 24.0 * gust2, 0.0, 0.0]}
        return f

    return {
        "format_version": "1.8.0",
        "animations": {
            "animation.elisabeth.idle": sample_clip(12.0, 0.25, True, idle_frame),
            "animation.elisabeth.walk": sample_clip(1.4, 0.07, True, walk_frame),
            "animation.elisabeth.hurt": sample_clip(0.5, 0.05, False, hurt_frame),
            "animation.elisabeth.death": sample_clip(0.95, 0.05, "hold_on_last_frame", death_frame),
            "animation.elisabeth.attack_melee": sample_clip(0.7, 0.05, False, attack_melee_frame),
            "animation.elisabeth.attack_cast": sample_clip(3.15, 0.07, False, attack_cast_frame),
            "animation.elisabeth.attack_area": sample_clip(1.8, 0.05, False, attack_area_frame),
        },
    }


def eval_clip_pose(clip: dict[str, Any], t: float) -> tuple[dict[str, tuple[float, float, float]], dict[str, tuple[float, float, float]]]:
    rot: dict[str, tuple[float, float, float]] = {}
    pos: dict[str, tuple[float, float, float]] = {}
    for bname, channels in clip["bones"].items():
        if "rotation" in channels:
            rot[bname] = _interp_track(channels["rotation"], t)
        if "position" in channels:
            pos[bname] = _interp_track(channels["position"], t)
    return rot, pos


def _interp_track(track: dict[str, list[float]], t: float) -> tuple[float, float, float]:
    pts = sorted((float(k), v) for k, v in track.items())
    if t <= pts[0][0]:
        return tuple(pts[0][1])  # type: ignore[return-value]
    if t >= pts[-1][0]:
        return tuple(pts[-1][1])  # type: ignore[return-value]
    for (t0, v0), (t1, v1) in zip(pts, pts[1:]):
        if t0 <= t <= t1:
            u = (t - t0) / max(1e-6, t1 - t0)
            return (
                v0[0] + (v1[0] - v0[0]) * u,
                v0[1] + (v1[1] - v0[1]) * u,
                v0[2] + (v1[2] - v0[2]) * u,
            )
    return tuple(pts[-1][1])  # type: ignore[return-value]


# ---------------------------------------------------------------------------
# Step 2C: Direct Bedrock Geo + Animation Studio Rasterizer
# ---------------------------------------------------------------------------
def collect_geo_quads(geo: dict[str, Any],
                      pose_rot: dict[str, tuple[float, float, float]] | None = None,
                      pose_pos: dict[str, tuple[float, float, float]] | None = None,
                      model_scale: float = 0.98) -> list[tuple[np.ndarray, tuple[int, int, int, int], np.ndarray]]:
    bones = geo["minecraft:geometry"][0]["bones"]
    mats = eval_bone_world_mats(bones, pose_rot, pose_pos)
    quads = []
    for b in bones:
        m = mats[b["name"]]
        R = m[:3, :3]
        T = m[:3, 3]
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            u, v = int(c["uv"][0]), int(c["uv"][1])
            w, h, d = int(round(sx)), int(round(sy)), int(round(sz))
            # Match GeckoLib X-negation: model space x spans [-(ox+sx), -ox]
            x0, x1 = -(ox + sx) / 16.0, -ox / 16.0
            y0, y1 = oy / 16.0, (oy + sy) / 16.0
            z0, z1 = oz / 16.0, (oz + sz) / 16.0
            # Box UV faces matching Minecraft/Bedrock standard with Y-up (+Y up, -Z front)
            faces = [
                # (vertices in CCW looking from outside, (uv_x, uv_y, uv_w, uv_h), outward normal)
                ([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], (u + d, v, w, d), (0, 1, 0)),           # top
                ([(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], (u + d + w, v, w, d), (0, -1, 0)),      # bottom
                ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (u, v + d, d, h), (1, 0, 0)),           # right (+X in flipped space)
                ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (u + d, v + d, w, h), (0, 0, -1)),      # front (-Z)
                ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (u + d + w, v + d, d, h), (-1, 0, 0)),  # left (-X in flipped space)
                ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (u + 2 * d + w, v + d, w, h), (0, 0, 1)),  # back (+Z)
            ]
            for verts, uv_rect, nrm in faces:
                if uv_rect[2] <= 0 or uv_rect[3] <= 0:
                    continue
                wv = np.array([(R @ np.array(p) + T) * model_scale for p in verts], dtype=np.float64)
                wn = R @ np.array(nrm, dtype=np.float64)
                ln = np.linalg.norm(wn)
                if ln > 0:
                    wn /= ln
                quads.append((wv, uv_rect, wn))
    return quads


def make_player_ref_quads(x_offset: float = 1.65) -> list[tuple[np.ndarray, np.ndarray, np.ndarray]]:
    """Standard 1.8-block Minecraft player silhouette standing beside Elisabeth for scale."""
    boxes = [
        (-4, 24, -4, 8, 8, 8, (186, 152, 134)),   # head
        (-4, 12, -2, 8, 12, 4, (68, 118, 146)),   # torso
        (-8, 12, -2, 4, 12, 4, (86, 128, 154)),   # arm
        (4, 12, -2, 4, 12, 4, (86, 128, 154)),    # arm
        (-4, 0, -2, 4, 12, 4, (54, 62, 102)),     # leg
        (0, 0, -2, 4, 12, 4, (54, 62, 102)),      # leg
    ]
    quads = []
    for ox, oy, oz, sx, sy, sz, col in boxes:
        x0, x1 = x_offset + ox / 16.0, x_offset + (ox + sx) / 16.0
        y0, y1 = oy / 16.0, (oy + sy) / 16.0
        z0, z1 = oz / 16.0, (oz + sz) / 16.0
        rgb = np.array(col, dtype=np.float64)
        for verts, nrm in [
            ([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], (0, 1, 0)),
            ([(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], (0, -1, 0)),
            ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (1, 0, 0)),
            ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (0, 0, -1)),
            ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (-1, 0, 0)),
            ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (0, 0, 1)),
        ]:
            quads.append((np.array(verts, dtype=np.float64), rgb, np.array(nrm, dtype=np.float64)))
    return quads


def rasterize(quads, tex_arr, glow_arr, width: int, height: int,
              yaw_deg: float, pitch_deg: float, target: tuple[float, float, float],
              pixels_per_block: float, bg_top=(24, 18, 34), bg_bot=(12, 9, 18),
              extra_solid_quads=None, floor_y: float | None = 0.0, glow_boost: float = 1.0) -> Image.Image:
    img = np.zeros((height, width, 3), dtype=np.float64)
    gy = np.linspace(0.0, 1.0, height)[:, None]
    for c in range(3):
        img[:, :, c] = bg_top[c] * (1.0 - gy) + bg_bot[c] * gy
    zbuf = np.full((height, width), -1e18, dtype=np.float64)

    ctr = np.array(target, dtype=np.float64)
    # Camera placed at -Z looking toward +Z (entity front at -Z faces viewer):
    # - pitch_deg > 0 elevates camera ABOVE horizon looking DOWN onto the floor y=0!
    # - In right-handed coords looking toward +Z, +X lies on the viewer's LEFT -> negate screen X.
    cam_R = rot_x_mat(-math.radians(pitch_deg)) @ rot_y_mat(math.radians(yaw_deg))
    ld = np.array([0.36, 0.56, -0.74], dtype=np.float64)
    ld /= np.linalg.norm(ld)
    rd = np.array([-0.48, 0.25, 0.84], dtype=np.float64)
    rd /= np.linalg.norm(rd)

    def draw_floor():
        if floor_y is None:
            return
        grid_r = 2.6
        fx0, fx1, fz0, fz1 = -grid_r, grid_r, -grid_r, grid_r
        wv = np.array([[fx0, floor_y, fz0], [fx1, floor_y, fz0], [fx1, floor_y, fz1], [fx0, floor_y, fz1]], dtype=np.float64)
        cv = (cam_R @ (wv - ctr).T).T
        sx = -cv[:, 0] * pixels_per_block + width * 0.5
        sy = -cv[:, 1] * pixels_per_block + height * 0.5
        sz = -cv[:, 2] - 0.01
        for i0, i1, i2 in ((0, 1, 2), (0, 2, 3)):
            x0, y0, z0 = sx[i0], sy[i0], sz[i0]
            x1, y1, z1 = sx[i1], sy[i1], sz[i1]
            x2, y2, z2 = sx[i2], sy[i2], sz[i2]
            denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(denom) < 1e-8:
                continue
            bx0 = max(0, int(math.floor(min(x0, x1, x2))))
            bx1 = min(width - 1, int(math.ceil(max(x0, x1, x2))))
            by0 = max(0, int(math.floor(min(y0, y1, y2))))
            by1 = min(height - 1, int(math.ceil(max(y0, y1, y2))))
            if bx0 > bx1 or by0 > by1:
                continue
            yy, xx = np.mgrid[by0:by1 + 1, bx0:bx1 + 1]
            pxc, pyc = xx + 0.5, yy + 0.5
            a = ((y1 - y2) * (pxc - x2) + (x2 - x1) * (pyc - y2)) / denom
            b = ((y2 - y0) * (pxc - x2) + (x0 - x2) * (pyc - y2)) / denom
            c = 1.0 - a - b
            mask = (a >= 0) & (b >= 0) & (c >= 0)
            if not np.any(mask):
                continue
            zz = a * z0 + b * z1 + c * z2
            vis = mask & (zz > zbuf[by0:by1 + 1, bx0:bx1 + 1])
            if not np.any(vis):
                continue
            wx = a * wv[i0, 0] + b * wv[i1, 0] + c * wv[i2, 0]
            wz = a * wv[i0, 2] + b * wv[i1, 2] + c * wv[i2, 2]
            checker = ((np.floor(wx * 2.0).astype(np.int32) + np.floor(wz * 2.0).astype(np.int32)) & 1)
            fade = np.clip(1.0 - np.hypot(wx, wz) / grid_r, 0.0, 1.0)
            sub_z = zbuf[by0:by1 + 1, bx0:bx1 + 1]
            sub_i = img[by0:by1 + 1, bx0:bx1 + 1]
            sub_z[vis] = zz[vis]
            base_c = np.where(checker[vis, None] == 0, np.array([46.0, 32.0, 52.0]), np.array([34.0, 24.0, 42.0]))
            sub_i[vis] = sub_i[vis] * (1.0 - fade[vis, None] * 0.55) + base_c * (fade[vis, None] * 0.55)

    draw_floor()
    th, tw = tex_arr.shape[:2]

    def draw_quad(wv, uv_or_col, wn, textured: bool):
        cv = (cam_R @ (wv - ctr).T).T
        cn = cam_R @ wn
        if cn[2] > 0:
            cn = -cn
        sx = -cv[:, 0] * pixels_per_block + width * 0.5
        sy = -cv[:, 1] * pixels_per_block + height * 0.5
        sz = -cv[:, 2]
        min_x = max(0, int(math.floor(sx.min())))
        max_x = min(width - 1, int(math.ceil(sx.max())))
        min_y = max(0, int(math.floor(sy.min())))
        max_y = min(height - 1, int(math.ceil(sy.max())))
        if min_x > max_x or min_y > max_y:
            return
        ndotl = max(0.0, float(np.dot(-cn, ld)))
        rim = max(0.0, float(np.dot(-cn, rd))) ** 2
        shade = 0.50 + 0.52 * ndotl
        uvs = [(0.0, 0.0), (1.0, 0.0), (1.0, 1.0), (0.0, 1.0)]
        for i0, i1, i2 in ((0, 1, 2), (0, 2, 3)):
            x0, y0, z0 = sx[i0], sy[i0], sz[i0]
            x1, y1, z1 = sx[i1], sy[i1], sz[i1]
            x2, y2, z2 = sx[i2], sy[i2], sz[i2]
            denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(denom) < 1e-8:
                continue
            bx0 = max(min_x, int(math.floor(min(x0, x1, x2))))
            bx1 = min(max_x, int(math.ceil(max(x0, x1, x2))))
            by0 = max(min_y, int(math.floor(min(y0, y1, y2))))
            by1 = min(max_y, int(math.ceil(max(y0, y1, y2))))
            if bx0 > bx1 or by0 > by1:
                continue
            yy, xx = np.mgrid[by0:by1 + 1, bx0:bx1 + 1]
            pxc, pyc = xx + 0.5, yy + 0.5
            a = ((y1 - y2) * (pxc - x2) + (x2 - x1) * (pyc - y2)) / denom
            b = ((y2 - y0) * (pxc - x2) + (x0 - x2) * (pyc - y2)) / denom
            c = 1.0 - a - b
            mask = (a >= -1e-4) & (b >= -1e-4) & (c >= -1e-4)
            if not np.any(mask):
                continue
            zz = a * z0 + b * z1 + c * z2
            vis = mask & (zz > zbuf[by0:by1 + 1, bx0:bx1 + 1])
            if not np.any(vis):
                continue
            sub_z = zbuf[by0:by1 + 1, bx0:bx1 + 1]
            sub_i = img[by0:by1 + 1, bx0:bx1 + 1]
            if textured:
                ux, uy, uw, uh = uv_or_col
                uu = np.clip(a * uvs[i0][0] + b * uvs[i1][0] + c * uvs[i2][0], 0.0, 0.9999)
                vv = np.clip(a * uvs[i0][1] + b * uvs[i1][1] + c * uvs[i2][1], 0.0, 0.9999)
                tx = np.clip((ux + uu * uw).astype(np.int32), 0, tw - 1)
                ty = np.clip((uy + vv * uh).astype(np.int32), 0, th - 1)
                tc = tex_arr[ty, tx]
                vis = vis & (tc[:, :, 3] > 128)
                if not np.any(vis):
                    continue
                sub_z[vis] = zz[vis]
                col = tc[vis, :3].astype(np.float64) * shade + rim * np.array([34.0, 18.0, 32.0])
                if glow_arr is not None:
                    gc = glow_arr[ty[vis], tx[vis]]
                    ga = (gc[:, 3:4].astype(np.float64) / 255.0) * glow_boost
                    col = col + gc[:, :3].astype(np.float64) * ga
                sub_i[vis] = np.clip(col, 0.0, 255.0)
            else:
                sub_z[vis] = zz[vis]
                sub_i[vis] = np.clip(uv_or_col * shade + rim * np.array([18.0, 18.0, 24.0]), 0.0, 255.0)

    for wv, uvr, wn in quads:
        draw_quad(wv, uvr, wn, True)
    if extra_solid_quads:
        for wv, col, wn in extra_solid_quads:
            draw_quad(wv, col, wn, False)
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB")


def get_font(size: int):
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            return ImageFont.truetype(fp, size)
    return ImageFont.load_default()


def save_sheet(sheet: Image.Image, filename: str) -> None:
    for d in OUT_DIRS:
        p = d / filename
        sheet.save(p)
        print(f"Saved {p}")


def render_views_sheet(geo: dict[str, Any], anims: dict[str, Any], tex, glow) -> None:
    idle_clip = anims["animations"]["animation.elisabeth.idle"]
    rot0, pos0 = eval_clip_pose(idle_clip, 0.0)
    quads = collect_geo_quads(geo, rot0, pos0)
    player_ref = make_player_ref_quads(x_offset=-1.65)

    pw, ph = 420, 410
    sheet = Image.new("RGB", (pw * 3 + 40, ph * 2 + 124), (12, 9, 18))
    draw = ImageDraw.Draw(sheet)
    tf, lf = get_font(22), get_font(14)
    draw.text((18, 14), "Queen Elisabeth — GeckoLib 53-Bone Model (2.71m Tall, Preserved Original Sculpt)",
              font=tf, fill=(246, 224, 180))

    panels = [
        ("FRONT (Idle t=0.0s)",               0.0,   6.0, (0.0, 1.32, 0.0), 116, None),
        ("3/4 FRONT (Idle t=0.0s)",         -34.0,  10.0, (0.0, 1.32, 0.0), 112, None),
        ("SIDE (Hair / Train / Wings)",     -90.0,   6.0, (0.0, 1.32, 0.15), 116, None),
        ("BACK (5 Strands / 2-Seg Ribbons)",180.0,   6.0, (0.0, 1.32, 0.0), 116, None),
        ("DISTANCE (~18m) vs 1.8m Player",  -14.0,   8.0, (-0.55, 1.30, 0.0),  56, player_ref),
        ("FACE CLOSE-UP (Rose & Chain)",    -12.0,   4.0, (0.0, 2.34, -0.08), 440, None),
    ]
    for i, (label, yaw, pitch, tgt, ppb, extra) in enumerate(panels):
        p = rasterize(quads, tex, glow, pw, ph, yaw, pitch, tgt, ppb, extra_solid_quads=extra,
                      floor_y=(None if "CLOSE-UP" in label else 0.0))
        gx = 10 + (i % 3) * (pw + 10)
        gy = 56 + (i // 3) * (ph + 28)
        sheet.paste(p, (gx, gy))
        draw.text((gx + 8, gy + ph + 4), label, font=lf, fill=(235, 198, 128))
    save_sheet(sheet, "elisabeth_geckolib_views_preview.png")


def render_motion_sheet(geo: dict[str, Any], anims: dict[str, Any], tex, glow) -> None:
    def pose_quads(clip_name: str, t: float):
        clip = anims["animations"][f"animation.elisabeth.{clip_name}"]
        rt, ps = eval_clip_pose(clip, t)
        return collect_geo_quads(geo, rt, ps)

    pw, ph = 330, 360
    sheet = Image.new("RGB", (pw * 4 + 50, ph * 2 + 124), (12, 9, 18))
    draw = ImageDraw.Draw(sheet)
    tf, lf = get_font(22), get_font(14)
    draw.text((18, 14), "Queen Elisabeth — GeckoLib Multi-Phase Motion Sheet (Idle / Walk / Hurt / Death)",
              font=tf, fill=(246, 224, 180))

    panels = [
        ("IDLE t=0.0s (Wings Framing)",    "idle",  0.00,  -22.0,  8.0, (0.0, 1.32, 0.0), 92),
        ("IDLE t=1.5s (Wings Open + Breath)","idle", 1.50, -22.0,  8.0, (0.0, 1.32, 0.0), 92),
        ("IDLE t=4.5s (Wings Closed)",     "idle",  4.50,  -22.0,  8.0, (0.0, 1.32, 0.0), 92),
        ("IDLE BACK t=1.8s (Hair/Ribbon Lag)","idle",1.80, 168.0,  6.0, (0.0, 1.32, 0.0), 92),
        ("WALK t=0.35s (Right Stride)",    "walk",  0.35,  -48.0,  8.0, (0.0, 1.30, 0.0), 94),
        ("WALK t=1.05s (Left Stride)",     "walk",  1.05,  -48.0,  8.0, (0.0, 1.30, 0.0), 94),
        ("HURT t=0.10s (Regal Recoil)",    "hurt",  0.10,  -30.0,  8.0, (0.0, 1.28, 0.0), 94),
        ("DEATH t=0.95s (Kneeling Collapse)","death",0.95, -36.0, 16.0, (0.0, 0.85, 0.0), 98),
    ]
    for i, (label, cname, ct, yaw, pitch, tgt, ppb) in enumerate(panels):
        p = rasterize(pose_quads(cname, ct), tex, glow, pw, ph, yaw, pitch, tgt, ppb, floor_y=0.0)
        gx = 10 + (i % 4) * (pw + 10)
        gy = 56 + (i // 4) * (ph + 28)
        sheet.paste(p, (gx, gy))
        draw.text((gx + 8, gy + ph + 4), label, font=lf, fill=(235, 198, 128))
    save_sheet(sheet, "elisabeth_geckolib_motion_preview.png")


def render_attack_sheet(geo: dict[str, Any], anims: dict[str, Any], tex, glow) -> None:
    def pose_quads(clip_name: str, t: float):
        clip = anims["animations"][f"animation.elisabeth.{clip_name}"]
        rt, ps = eval_clip_pose(clip, t)
        return collect_geo_quads(geo, rt, ps)

    pw, ph = 360, 340
    sheet = Image.new("RGB", (pw * 4 + 50, ph * 3 + 150), (12, 9, 18))
    draw = ImageDraw.Draw(sheet)
    tf, lf = get_font(22), get_font(14)
    draw.text((18, 14), "Queen Elisabeth — GeckoLib Attack Motions (Melee / Cast / Area — Windup, Release, Recovery)",
              font=tf, fill=(246, 224, 180))

    panels = [
        # Row 1: MELEE (ACTION_BLOOD_ORB, 0.70s)
        ("MELEE: Front Windup (0.20s)",  "attack_melee", 0.20,   -12.0,  6.0, (0.0, 1.32, 0.0), 74),
        ("MELEE: Front Release (0.30s)", "attack_melee", 0.30,   -12.0,  6.0, (0.0, 1.32, 0.0), 74),
        ("MELEE: Side Release (0.35s)",  "attack_melee", 0.35,   -90.0,  6.0, (0.0, 1.32, 0.0), 74),
        ("MELEE: Back Recovery (0.50s)", "attack_melee", 0.50,   172.0,  6.0, (0.0, 1.32, 0.0), 74),
        # Row 2: CAST (ACTION_VAMPIRE_SWORD, 3.15s)
        ("CAST: Front Windup (0.65s)",   "attack_cast",  0.65,   -12.0,  6.0, (0.0, 1.40, 0.0), 70),
        ("CAST: Front Release (1.25s)",  "attack_cast",  1.25,   -12.0,  6.0, (0.0, 1.40, 0.0), 70),
        ("CAST: Side Windup (0.65s)",    "attack_cast",  0.65,   -90.0,  6.0, (0.0, 1.40, 0.0), 70),
        ("CAST: Back Release (1.25s)",   "attack_cast",  1.25,   172.0,  6.0, (0.0, 1.40, 0.0), 70),
        # Row 3: AREA (ACTION_BLOOD_SEA / APOCALYPSE_DEPLOY, 1.80s)
        ("AREA: Front Windup (0.75s)",   "attack_area",  0.75,   -12.0,  8.0, (0.0, 1.45, 0.0), 66),
        ("AREA: Front Release (0.95s)",  "attack_area",  0.95,   -12.0,  8.0, (0.0, 1.35, 0.0), 66),
        ("AREA: Side Recovery (1.20s)",  "attack_area",  1.20,   -90.0,  8.0, (0.0, 1.35, 0.0), 68),
        ("AREA: Back Windup (0.75s)",    "attack_area",  0.75,   172.0,  8.0, (0.0, 1.45, 0.0), 66),
    ]
    for i, (label, cname, ct, yaw, pitch, tgt, ppb) in enumerate(panels):
        p = rasterize(pose_quads(cname, ct), tex, glow, pw, ph, yaw, pitch, tgt, ppb, floor_y=0.0)
        gx = 10 + (i % 4) * (pw + 10)
        gy = 56 + (i // 4) * (ph + 28)
        sheet.paste(p, (gx, gy))
        draw.text((gx + 8, gy + ph + 4), label, font=lf, fill=(235, 198, 128))
    save_sheet(sheet, "elisabeth_geckolib_attack_preview.png")


def main() -> None:
    base_geo = json.loads(GEO_PATH.read_text(encoding="utf-8"))
    geo = refine_geo(base_geo)
    check_geo_bounds(geo)
    GEO_PATH.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {GEO_PATH}")

    anims = build_animations()
    ANIM_PATH.write_text(json.dumps(anims, indent=2) + "\n", encoding="utf-8")
    for k, v in anims["animations"].items():
        print(f"  {k}: loop={v['loop']} len={v['animation_length']} bones={len(v['bones'])}")
    print(f"Wrote {ANIM_PATH}")

    tex = np.array(Image.open(TEX_DIR / "elisabeth.png").convert("RGBA"))
    glow = np.array(Image.open(TEX_DIR / "elisabeth_glow.png").convert("RGBA"))
    render_views_sheet(geo, anims, tex, glow)
    render_motion_sheet(geo, anims, tex, glow)
    render_attack_sheet(geo, anims, tex, glow)


if __name__ == "__main__":
    main()
