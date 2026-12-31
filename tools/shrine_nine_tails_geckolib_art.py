"""Convert the existing Nine-Tailed Fox 3D model verbatim to GeckoLib Bedrock 1.12.0
and generate rich 8-clip animations + studio previews:
  - Reads (never modifies): src/main/resources/assets/solarion/models/entity/shrine_nine_tails.geo.json
  - Reuses (never modifies): src/main/resources/assets/solarion/textures/entity/shrine_nine_tails.png
  - Reuses (never modifies): src/main/resources/assets/solarion/textures/entity/shrine_nine_tails_glow.png
  - Writes: src/main/resources/assets/solarion/geo/shrine_nine_tails.geo.json
  - Writes: src/main/resources/assets/solarion/animations/shrine_nine_tails.animation.json
  - Writes previews to scratch/shrine_nine_tails_gecko_views.png & _poses.png

Run from repo root: python tools/shrine_nine_tails_geckolib_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
SRC_GEO = ROOT / "src/main/resources/assets/solarion/models/entity/shrine_nine_tails.geo.json"
SRC_TEX = ROOT / "src/main/resources/assets/solarion/textures/entity/shrine_nine_tails.png"
OUT_GEO = ROOT / "src/main/resources/assets/solarion/geo/shrine_nine_tails.geo.json"
OUT_ANIM = ROOT / "src/main/resources/assets/solarion/animations/shrine_nine_tails.animation.json"

PREVIEW_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be\scratch"
)
PREVIEW_DIR.mkdir(parents=True, exist_ok=True)

TWO_PI = math.pi * 2.0


def r3(v: float) -> float:
    return round(float(v), 3)


def clamp01(t: float) -> float:
    return max(0.0, min(1.0, t))


def smooth(t: float) -> float:
    t = clamp01(t)
    return t * t * (3.0 - 2.0 * t)


def sin_w(t: float, period: float, phase_s: float = 0.0) -> float:
    return math.sin(TWO_PI * (t - phase_s) / period)


def cos_w(t: float, period: float, phase_s: float = 0.0) -> float:
    return math.cos(TWO_PI * (t - phase_s) / period)


# ---------------------------------------------------------------------------
# Exact ModelPart -> GeckoLib Bedrock 1.12.0 Conversion (zero geometry change)
# ---------------------------------------------------------------------------
def mp_to_bedrock_point(acc_pivot: list[float], pt: list[float]) -> list[float]:
    return [
        r3(acc_pivot[0] + pt[0]),
        r3(24.0 - (acc_pivot[1] + pt[1])),
        r3(acc_pivot[2] + pt[2]),
    ]


def convert_box(acc_pivot: list[float], bx: dict[str, Any]) -> dict[str, Any]:
    ox, oy, oz = bx["origin"]
    sx, sy, sz = bx["size"]
    uv = bx["uv"]
    cube: dict[str, Any] = {
        "origin": [
            r3(acc_pivot[0] + ox),
            r3(24.0 - (acc_pivot[1] + oy + sy)),
            r3(acc_pivot[2] + oz),
        ],
        "size": [r3(sx), r3(sy), r3(sz)],
        "uv": [int(uv[0]), int(uv[1])],
    }
    rot = bx.get("rotation")
    if rot is not None:
        piv, axis, deg = rot
        cube["pivot"] = mp_to_bedrock_point(acc_pivot, piv)
        cube["rotation"] = [
            r3(deg) if axis == "x" else 0.0,
            r3(deg) if axis == "y" else 0.0,
            r3(deg) if axis == "z" else 0.0,
        ]
    return cube


def convert_geo(src: dict[str, Any]) -> dict[str, Any]:
    tex_w, tex_h = src["texture_size"]
    parts_by_name = {p["name"]: p for p in src["parts"]}

    # Accumulate ModelPart rest pivots in model space
    acc_pivots: dict[str, list[float]] = {}

    def get_acc(name: str) -> list[float]:
        if name in acc_pivots:
            return acc_pivots[name]
        p = parts_by_name[name]
        piv = list(p["pivot"])
        par = p.get("parent")
        if par:
            pp = get_acc(par)
            res = [pp[0] + piv[0], pp[1] + piv[1], pp[2] + piv[2]]
        else:
            res = piv
        acc_pivots[name] = res
        return res

    for p in src["parts"]:
        get_acc(p["name"])

    bones: list[dict[str, Any]] = [{"name": "root", "pivot": [0.0, 0.0, 0.0]}]

    # Body (boxes 0..13) + shide_left (14, 16) + shide_right (15, 17)
    bp = acc_pivots["body"]
    body_boxes = parts_by_name["body"]["boxes"]
    assert len(body_boxes) == 18, f"Expected 18 body boxes, got {len(body_boxes)}"
    bones.append({
        "name": "body",
        "parent": "root",
        "pivot": mp_to_bedrock_point([0.0, 0.0, 0.0], bp),
        "cubes": [convert_box(bp, body_boxes[i]) for i in range(14)],
    })
    bones.append({
        "name": "shide_left",
        "parent": "body",
        "pivot": mp_to_bedrock_point(bp, [-5.5, -3.8, -15.5]),
        "cubes": [convert_box(bp, body_boxes[14]), convert_box(bp, body_boxes[16])],
    })
    bones.append({
        "name": "shide_right",
        "parent": "body",
        "pivot": mp_to_bedrock_point(bp, [5.5, -3.8, -15.5]),
        "cubes": [convert_box(bp, body_boxes[15]), convert_box(bp, body_boxes[17])],
    })

    # Head (boxes 0..7) + ear_left (8..10) + ear_right (11..13) + head_halo (14..15)
    hp = acc_pivots["head"]
    head_boxes = parts_by_name["head"]["boxes"]
    assert len(head_boxes) == 16, f"Expected 16 head boxes, got {len(head_boxes)}"
    bones.append({
        "name": "head",
        "parent": "body",
        "pivot": mp_to_bedrock_point([0.0, 0.0, 0.0], hp),
        "cubes": [convert_box(hp, head_boxes[i]) for i in range(8)],
    })
    bones.append({
        "name": "ear_left",
        "parent": "head",
        "pivot": mp_to_bedrock_point(hp, [-3.4, -6.8, -3.6]),
        "cubes": [convert_box(hp, head_boxes[i]) for i in (8, 9, 10)],
    })
    bones.append({
        "name": "ear_right",
        "parent": "head",
        "pivot": mp_to_bedrock_point(hp, [3.4, -6.8, -3.6]),
        "cubes": [convert_box(hp, head_boxes[i]) for i in (11, 12, 13)],
    })
    bones.append({
        "name": "head_halo",
        "parent": "head",
        "pivot": mp_to_bedrock_point(hp, [0.0, -13.0, -9.5]),
        "cubes": [convert_box(hp, head_boxes[i]) for i in (14, 15)],
    })

    # Orbiting spirit orbs
    for orb_name in ("orb_left", "orb_right"):
        op = acc_pivots[orb_name]
        bones.append({
            "name": orb_name,
            "parent": "body",
            "pivot": mp_to_bedrock_point([0.0, 0.0, 0.0], op),
            "cubes": [convert_box(op, bx) for bx in parts_by_name[orb_name]["boxes"]],
        })

    # Four fox legs
    for leg_name in ("front_left_leg", "front_right_leg", "back_left_leg", "back_right_leg"):
        lp = acc_pivots[leg_name]
        bones.append({
            "name": leg_name,
            "parent": "body",
            "pivot": mp_to_bedrock_point([0.0, 0.0, 0.0], lp),
            "cubes": [convert_box(lp, bx) for bx in parts_by_name[leg_name]["boxes"]],
        })

    # Nine colossal sweeping 3-segment tails (preserving exact ShrineClient.animate bind fan!)
    for i in range(9):
        tname = f"tail_{i}"
        tp = acc_pivots[tname]
        tboxes = parts_by_name[tname]["boxes"]
        assert len(tboxes) == 5, f"Expected 5 boxes on {tname}, got {len(tboxes)}"
        d = i - 4
        sc = 1.18 - abs(d) * 0.055
        fan = d * 16.0
        roll = d * 15.0
        lift = -(18.0 - abs(d) * 3.0)

        bones.append({
            "name": tname,
            "parent": "body",
            "pivot": mp_to_bedrock_point([0.0, 0.0, 0.0], tp),
            "rotation": [r3(lift), r3(fan), r3(roll)],
            "cubes": [convert_box(tp, tboxes[0]), convert_box(tp, tboxes[1])],
        })
        bones.append({
            "name": f"{tname}_mid",
            "parent": tname,
            "pivot": mp_to_bedrock_point(tp, [0.0, -14.8 * sc, 4.4]),
            "rotation": [0.0, 0.0, 0.0],
            "cubes": [convert_box(tp, tboxes[2])],
        })
        bones.append({
            "name": f"{tname}_tip",
            "parent": f"{tname}_mid",
            "pivot": mp_to_bedrock_point(tp, [0.0, -21.8 * sc, 4.8]),
            "rotation": [0.0, 0.0, 0.0],
            "cubes": [convert_box(tp, tboxes[3]), convert_box(tp, tboxes[4])],
        })

    total_src = sum(len(p["boxes"]) for p in src["parts"])
    total_out = sum(len(b.get("cubes", [])) for b in bones)
    assert total_src == total_out, f"Cube mismatch: src={total_src}, out={total_out}"

    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.solarion.shrine_nine_tails",
                "texture_width": int(tex_w),
                "texture_height": int(tex_h),
                "visible_bounds_width": 7,
                "visible_bounds_height": 6,
                "visible_bounds_offset": [0, 2.5, 0],
            },
            "bones": bones,
        }],
    }


# ---------------------------------------------------------------------------
# Animation generation (8 clips matching ShrineNineTailsEntity actions 1..4)
# ---------------------------------------------------------------------------
def key_str(t: float) -> str:
    s = f"{t:.2f}".rstrip("0").rstrip(".")
    return s if "." in s else s + ".0"


def sample_clip(length: float, step: float, loop: bool | str, pose_fn) -> dict[str, Any]:
    times: list[float] = []
    t = 0.0
    while t < length - 1e-6:
        times.append(round(t, 4))
        t += step
    times.append(round(length, 4))

    bone_tracks: dict[str, dict[str, dict[str, list[float]]]] = {}
    for ts in times:
        k = key_str(ts)
        eff_t = 0.0 if (loop is True and abs(ts - length) < 1e-5) else ts
        p = pose_fn(eff_t)
        for bname, channels in p.items():
            bt = bone_tracks.setdefault(bname, {})
            for ch, vec in channels.items():
                bt.setdefault(ch, {})[k] = [r3(vec[0]), r3(vec[1]), r3(vec[2])]

    return {
        "loop": loop,
        "animation_length": round(length, 3),
        "bones": bone_tracks,
    }


def add_tail_wave(p: dict[str, Any], t: float, period: float, amp_base: float, amp_mid: float, amp_tip: float,
                  bias_x: float = 0.0, bias_y_scale: float = 0.0, sweep_z: float = 0.0) -> None:
    for i in range(9):
        d = i - 4
        ph = i * 0.42
        p[f"tail_{i}"] = {
            "rotation": [
                bias_x + amp_base * sin_w(t, period, ph),
                bias_y_scale * d + amp_base * 0.65 * cos_w(t, period, ph + 0.15),
                sweep_z + amp_base * 0.35 * sin_w(t, period, ph + 0.3),
            ]
        }
        p[f"tail_{i}_mid"] = {
            "rotation": [
                amp_mid * sin_w(t, period, ph + 0.28),
                amp_mid * 0.55 * cos_w(t, period, ph + 0.42),
                amp_mid * 0.25 * sin_w(t, period, ph + 0.55),
            ]
        }
        p[f"tail_{i}_tip"] = {
            "rotation": [
                amp_tip * sin_w(t, period, ph + 0.58),
                amp_tip * 0.60 * cos_w(t, period, ph + 0.72),
                amp_tip * 0.30 * sin_w(t, period, ph + 0.85),
            ]
        }


def build_animations() -> dict[str, Any]:
    anims: dict[str, Any] = {}

    # 1. IDLE (4.0s seamless loop: noble breathing, ear flicks, hovering halo & spirit orbs, 3-seg tail wave)
    def idle_pose(t: float) -> dict[str, Any]:
        ear_l_flick = math.pow(max(0.0, sin_w(t, 4.0, 0.8)), 10.0) * -14.0
        ear_r_flick = math.pow(max(0.0, sin_w(t, 4.0, 2.7)), 10.0) * -14.0
        p: dict[str, Any] = {
            "root": {"position": [0.0, 0.0, 0.0]},
            "body": {
                "position": [0.0, 0.45 * sin_w(t, 4.0, 0.0), 0.0],
                "rotation": [1.8 * sin_w(t, 4.0, 0.0), 0.0, 1.2 * sin_w(t, 4.0, 0.8)],
            },
            "head": {
                "rotation": [2.8 * sin_w(t, 4.0, 0.35), 2.5 * sin_w(t, 4.0, 1.1), 2.0 * sin_w(t, 4.0, 0.65)],
            },
            "ear_left": {"rotation": [ear_l_flick, 0.0, -3.5 * sin_w(t, 4.0, 0.4)]},
            "ear_right": {"rotation": [ear_r_flick, 0.0, 3.5 * sin_w(t, 4.0, 0.9)]},
            "head_halo": {
                "position": [0.0, 0.85 * sin_w(t, 4.0, 0.0), 0.0],
                "rotation": [0.0, 360.0 * (t / 4.0), 4.0 * sin_w(t, 4.0, 0.2)],
            },
            "shide_left": {"rotation": [4.5 * sin_w(t, 4.0, 0.2), 0.0, 6.0 * cos_w(t, 4.0, 0.3)]},
            "shide_right": {"rotation": [4.5 * sin_w(t, 4.0, 0.6), 0.0, -6.0 * cos_w(t, 4.0, 0.7)]},
            "orb_left": {
                "position": [0.6 * cos_w(t, 4.0, 0.0), 2.0 * sin_w(t, 4.0, 0.0), 1.0 * sin_w(t, 4.0, 0.0)],
                "rotation": [0.0, 360.0 * (t / 4.0), 0.0],
            },
            "orb_right": {
                "position": [-0.6 * cos_w(t, 4.0, 0.0), 2.0 * cos_w(t, 4.0, 0.0), -1.0 * sin_w(t, 4.0, 0.0)],
                "rotation": [0.0, -360.0 * (t / 4.0), 0.0],
            },
            "front_left_leg": {"rotation": [0.0, 0.0, 0.0]},
            "front_right_leg": {"rotation": [0.0, 0.0, 0.0]},
            "back_left_leg": {"rotation": [0.0, 0.0, 0.0]},
            "back_right_leg": {"rotation": [0.0, 0.0, 0.0]},
        }
        add_tail_wave(p, t, 4.0, 5.5, 8.5, 12.0)
        return p

    anims["animation.shrine_nine_tails.idle"] = sample_clip(4.0, 0.25, True, idle_pose)

    # 2. WALK (1.2s seamless quadruped fox trot)
    def walk_pose(t: float) -> dict[str, Any]:
        stride = sin_w(t, 1.2, 0.0)
        bob = abs(cos_w(t, 1.2, 0.0))
        p: dict[str, Any] = {
            "root": {"position": [0.0, 0.0, 0.0]},
            "body": {
                "position": [0.0, 1.1 * bob, 0.0],
                "rotation": [2.8 * sin_w(t, 1.2, 0.15), 2.5 * stride, 2.2 * cos_w(t, 1.2, 0.0)],
            },
            "head": {
                "rotation": [-4.0 + 3.5 * sin_w(t, 1.2, 0.25), -2.5 * stride, 0.0],
            },
            "ear_left": {"rotation": [-8.0 + 3.5 * bob, 0.0, -4.0]},
            "ear_right": {"rotation": [-8.0 + 3.5 * bob, 0.0, 4.0]},
            "head_halo": {
                "position": [0.0, 0.7 * bob, 0.0],
                "rotation": [0.0, 360.0 * (t / 1.2), 0.0],
            },
            "shide_left": {"rotation": [12.0 + 6.0 * sin_w(t, 1.2, 0.1), 0.0, 8.0 * stride]},
            "shide_right": {"rotation": [12.0 + 6.0 * cos_w(t, 1.2, 0.1), 0.0, 8.0 * stride]},
            "orb_left": {
                "position": [0.0, 1.5 * bob, -1.0 * stride],
                "rotation": [0.0, 360.0 * (t / 1.2), 0.0],
            },
            "orb_right": {
                "position": [0.0, 1.5 * (1.0 - bob), 1.0 * stride],
                "rotation": [0.0, -360.0 * (t / 1.2), 0.0],
            },
            "front_left_leg": {"rotation": [28.0 * stride, 0.0, 0.0]},
            "front_right_leg": {"rotation": [-28.0 * stride, 0.0, 0.0]},
            "back_left_leg": {"rotation": [-26.0 * stride, 0.0, 0.0]},
            "back_right_leg": {"rotation": [26.0 * stride, 0.0, 0.0]},
        }
        add_tail_wave(p, t, 1.2, 7.0, 11.5, 16.0, bias_x=6.0)
        return p

    anims["animation.shrine_nine_tails.walk"] = sample_clip(1.2, 0.1, True, walk_pose)

    # 3. ATTACK_FOXFIRE (1.0s = 20 ticks): proud arch -> orbs surge forward -> tails flare high & launch!
    def foxfire_pose(t: float) -> dict[str, Any]:
        wind = smooth(t / 0.35) if t < 0.35 else 1.0
        cast = smooth((t - 0.35) / 0.18) if t >= 0.35 else 0.0
        ret = smooth((t - 0.62) / 0.38) if t >= 0.62 else 0.0
        e = wind * (1.0 - ret)
        p: dict[str, Any] = {
            "body": {
                "position": [0.0, 1.6 * wind - 1.2 * cast - 0.4 * ret, -2.5 * cast * (1.0 - ret)],
                "rotation": [-12.0 * wind + 18.0 * cast - 6.0 * ret, 0.0, 0.0],
            },
            "head": {
                "rotation": [-14.0 * wind + 22.0 * cast - 8.0 * ret, 0.0, 0.0],
            },
            "ear_left": {"rotation": [-14.0 * e, 0.0, -8.0 * e]},
            "ear_right": {"rotation": [-14.0 * e, 0.0, 8.0 * e]},
            "head_halo": {
                "position": [0.0, 2.5 * e, -2.0 * cast * (1.0 - ret)],
                "rotation": [0.0, 540.0 * smooth(t / 1.0), 0.0],
            },
            "orb_left": {
                "position": [3.0 * wind - 5.5 * cast + 2.5 * ret, 3.2 * e, -12.0 * cast * (1.0 - ret)],
                "rotation": [0.0, 720.0 * smooth(t / 1.0), 0.0],
            },
            "orb_right": {
                "position": [-3.0 * wind + 5.5 * cast - 2.5 * ret, 3.2 * e, -12.0 * cast * (1.0 - ret)],
                "rotation": [0.0, -720.0 * smooth(t / 1.0), 0.0],
            },
            "shide_left": {"rotation": [18.0 * cast * (1.0 - ret), 0.0, -14.0 * e]},
            "shide_right": {"rotation": [18.0 * cast * (1.0 - ret), 0.0, 14.0 * e]},
            "front_left_leg": {"rotation": [-12.0 * wind + 16.0 * cast - 4.0 * ret, 0.0, 0.0]},
            "front_right_leg": {"rotation": [-12.0 * wind + 16.0 * cast - 4.0 * ret, 0.0, 0.0]},
            "back_left_leg": {"rotation": [8.0 * e, 0.0, 0.0]},
            "back_right_leg": {"rotation": [8.0 * e, 0.0, 0.0]},
        }
        for i in range(9):
            d = i - 4
            p[f"tail_{i}"] = {"rotation": [-12.0 * wind + 26.0 * cast - 14.0 * ret, d * 3.5 * e, d * 2.0 * e]}
            p[f"tail_{i}_mid"] = {"rotation": [-10.0 * wind + 22.0 * cast - 12.0 * ret, 0.0, 0.0]}
            p[f"tail_{i}_tip"] = {"rotation": [-12.0 * wind + 26.0 * cast - 14.0 * ret, 0.0, 0.0]}
        return p

    anims["animation.shrine_nine_tails.attack_foxfire"] = sample_clip(1.0, 0.05, "hold_on_last_frame", foxfire_pose)

    # 4. ATTACK_CLONES (1.2s = 24 ticks): rear back & howl skyward, orbs flare wide, 9 tails crown crescent
    def clones_pose(t: float) -> dict[str, Any]:
        rise = smooth(t / 0.42) if t < 0.42 else 1.0
        hold = 1.0 if t < 0.78 else 1.0 - smooth((t - 0.78) / 0.42)
        env = rise * hold
        p: dict[str, Any] = {
            "body": {
                "position": [0.0, 3.0 * env, 0.0],
                "rotation": [-18.0 * env, 0.0, 0.0],
            },
            "head": {"rotation": [-28.0 * env, 0.0, 0.0]},
            "ear_left": {"rotation": [-18.0 * env, 0.0, -10.0 * env]},
            "ear_right": {"rotation": [-18.0 * env, 0.0, 10.0 * env]},
            "head_halo": {
                "position": [0.0, 4.0 * env, 0.0],
                "rotation": [0.0, 720.0 * smooth(t / 1.2), 0.0],
                "scale": [1.0 + 0.35 * env, 1.0 + 0.35 * env, 1.0 + 0.35 * env],
            },
            "orb_left": {
                "position": [-9.0 * env, 5.0 * env, 0.0],
                "rotation": [0.0, -540.0 * smooth(t / 1.2), 0.0],
            },
            "orb_right": {
                "position": [9.0 * env, 5.0 * env, 0.0],
                "rotation": [0.0, 540.0 * smooth(t / 1.2), 0.0],
            },
            "shide_left": {"rotation": [-12.0 * env, 0.0, -18.0 * env]},
            "shide_right": {"rotation": [-12.0 * env, 0.0, 18.0 * env]},
            "front_left_leg": {"rotation": [-22.0 * env, 0.0, 0.0]},
            "front_right_leg": {"rotation": [-22.0 * env, 0.0, 0.0]},
            "back_left_leg": {"rotation": [14.0 * env, 0.0, 0.0]},
            "back_right_leg": {"rotation": [14.0 * env, 0.0, 0.0]},
        }
        for i in range(9):
            d = i - 4
            wave = 6.0 * sin_w(t, 0.6, i * 0.12) * env
            p[f"tail_{i}"] = {"rotation": [-10.0 * env + wave, d * 5.0 * env, d * 6.0 * env]}
            p[f"tail_{i}_mid"] = {"rotation": [-8.0 * env + wave * 1.2, 0.0, d * 3.0 * env]}
            p[f"tail_{i}_tip"] = {"rotation": [-6.0 * env + wave * 1.5, 0.0, d * 2.5 * env]}
        return p

    anims["animation.shrine_nine_tails.attack_clones"] = sample_clip(1.2, 0.06, "hold_on_last_frame", clones_pose)

    # 5. ATTACK_ILLUSION (1.1s = 22 ticks): eerie predatory crouch -> orbs converge -> piercing snap open
    def illusion_pose(t: float) -> dict[str, Any]:
        crouch = smooth(t / 0.42) if t < 0.42 else 1.0
        pulse = smooth((t - 0.42) / 0.18) if t >= 0.42 else 0.0
        ret = smooth((t - 0.72) / 0.38) if t >= 0.72 else 0.0
        e = crouch * (1.0 - ret)
        p: dict[str, Any] = {
            "body": {
                "position": [0.0, -2.6 * crouch + 1.8 * pulse + 0.8 * ret, 0.0],
                "rotation": [12.0 * crouch - 14.0 * pulse + 2.0 * ret, 0.0, 0.0],
            },
            "head": {
                "rotation": [-10.0 * e, 10.0 * sin_w(t, 1.1, 0.0) * e, 6.0 * e],
            },
            "ear_left": {"rotation": [-22.0 * e, 0.0, -14.0 * e]},
            "ear_right": {"rotation": [-22.0 * e, 0.0, 14.0 * e]},
            "head_halo": {
                "position": [0.0, -1.5 * crouch + 4.5 * pulse - 3.0 * ret, 0.0],
                "rotation": [0.0, -720.0 * smooth(t / 1.1), 16.0 * e],
            },
            "orb_left": {
                "position": [7.0 * crouch - 11.0 * pulse + 4.0 * ret, 1.5 * pulse, -5.0 * e],
                "rotation": [0.0, 720.0 * smooth(t / 1.1), 0.0],
            },
            "orb_right": {
                "position": [-7.0 * crouch + 11.0 * pulse - 4.0 * ret, 1.5 * pulse, -5.0 * e],
                "rotation": [0.0, -720.0 * smooth(t / 1.1), 0.0],
            },
            "shide_left": {"rotation": [6.0 * e, 0.0, 14.0 * pulse * (1.0 - ret)]},
            "shide_right": {"rotation": [6.0 * e, 0.0, -14.0 * pulse * (1.0 - ret)]},
            "front_left_leg": {"rotation": [14.0 * e, 0.0, 0.0]},
            "front_right_leg": {"rotation": [14.0 * e, 0.0, 0.0]},
            "back_left_leg": {"rotation": [-12.0 * e, 0.0, 0.0]},
            "back_right_leg": {"rotation": [-12.0 * e, 0.0, 0.0]},
        }
        for i in range(9):
            d = i - 4
            # Gather inward tightly during crouch, then burst wide!
            pinch = -d * 7.5 * crouch + d * 13.0 * pulse - d * 5.5 * ret
            p[f"tail_{i}"] = {"rotation": [8.0 * crouch - 18.0 * pulse + 10.0 * ret, pinch, pinch * 0.6]}
            p[f"tail_{i}_mid"] = {"rotation": [10.0 * crouch - 16.0 * pulse + 6.0 * ret, 0.0, 0.0]}
            p[f"tail_{i}_tip"] = {"rotation": [12.0 * crouch - 20.0 * pulse + 8.0 * ret, 0.0, 0.0]}
        return p

    anims["animation.shrine_nine_tails.attack_illusion"] = sample_clip(1.1, 0.05, "hold_on_last_frame", illusion_pose)

    # 6. ATTACK_TAIL_SWEEP (1.2s = 24 ticks): coiled torso windup -> explosive full-body whip & 9-tail fan slam!
    def tail_sweep_pose(t: float) -> dict[str, Any]:
        wind = smooth(t / 0.38) if t < 0.38 else 1.0
        whip = smooth((t - 0.38) / 0.24) if t >= 0.38 else 0.0
        ret = smooth((t - 0.78) / 0.42) if t >= 0.78 else 0.0
        yaw = -42.0 * wind + 92.0 * whip - 50.0 * ret
        p: dict[str, Any] = {
            "body": {
                "position": [0.0, -1.5 * wind + 2.2 * whip - 0.7 * ret, 0.0],
                "rotation": [-6.0 * wind + 14.0 * whip - 8.0 * ret, yaw, -10.0 * wind + 20.0 * whip - 10.0 * ret],
            },
            "head": {"rotation": [-4.0 * wind, -yaw * 0.45, 0.0]},
            "ear_left": {"rotation": [-18.0 * wind * (1.0 - ret), 0.0, -10.0 * whip * (1.0 - ret)]},
            "ear_right": {"rotation": [-18.0 * wind * (1.0 - ret), 0.0, 10.0 * whip * (1.0 - ret)]},
            "head_halo": {
                "position": [0.0, 1.8 * whip * (1.0 - ret), 0.0],
                "rotation": [0.0, 720.0 * smooth(t / 1.2), 0.0],
            },
            "orb_left": {
                "position": [-4.0 * whip * (1.0 - ret), 2.5 * whip * (1.0 - ret), 0.0],
                "rotation": [0.0, 540.0 * smooth(t / 1.2), 0.0],
            },
            "orb_right": {
                "position": [4.0 * whip * (1.0 - ret), 2.5 * whip * (1.0 - ret), 0.0],
                "rotation": [0.0, -540.0 * smooth(t / 1.2), 0.0],
            },
            "shide_left": {"rotation": [12.0 * whip * (1.0 - ret), 0.0, 20.0 * whip * (1.0 - ret)]},
            "shide_right": {"rotation": [12.0 * whip * (1.0 - ret), 0.0, -20.0 * whip * (1.0 - ret)]},
            "front_left_leg": {"rotation": [-10.0 * wind + 18.0 * whip - 8.0 * ret, 0.0, 0.0]},
            "front_right_leg": {"rotation": [10.0 * wind - 18.0 * whip + 8.0 * ret, 0.0, 0.0]},
            "back_left_leg": {"rotation": [12.0 * wind - 18.0 * whip + 6.0 * ret, 0.0, 0.0]},
            "back_right_leg": {"rotation": [-12.0 * wind + 18.0 * whip - 6.0 * ret, 0.0, 0.0]},
        }
        for i in range(9):
            d = i - 4
            lag = i * 0.025
            lw = smooth((t - lag * 0.4) / 0.36) if t < 0.36 else 1.0
            ls = smooth((t - 0.38 - lag) / 0.24) if t >= 0.38 + lag else 0.0
            lr = smooth((t - 0.78 - lag) / 0.40) if t >= 0.78 + lag else 0.0
            p[f"tail_{i}"] = {
                "rotation": [
                    -10.0 * lw + 28.0 * ls - 18.0 * lr,
                    (-22.0 + d * 2.0) * lw + (54.0 + d * 4.5) * ls - (32.0 + d * 6.5) * lr,
                    (-14.0 * lw + 32.0 * ls - 18.0 * lr),
                ]
            }
            p[f"tail_{i}_mid"] = {
                "rotation": [16.0 * ls - 16.0 * lr, -18.0 * lw + 42.0 * ls - 24.0 * lr, 0.0]
            }
            p[f"tail_{i}_tip"] = {
                "rotation": [20.0 * ls - 20.0 * lr, -24.0 * lw + 52.0 * ls - 28.0 * lr, 0.0]
            }
        return p

    anims["animation.shrine_nine_tails.attack_tail_sweep"] = sample_clip(1.2, 0.06, "hold_on_last_frame", tail_sweep_pose)

    # 7. HURT (0.45s crisp vulpine flinch, ears pin back, tails bristle)
    def hurt_pose(t: float) -> dict[str, Any]:
        snap = smooth(t / 0.08) if t < 0.08 else 1.0 - smooth((t - 0.08) / 0.37)
        shudder = math.sin(t * 36.0) * 6.0 * snap
        p: dict[str, Any] = {
            "body": {"rotation": [-11.0 * snap, 6.0 * snap, -7.0 * snap]},
            "head": {"rotation": [-14.0 * snap, -10.0 * snap, 6.0 * snap]},
            "ear_left": {"rotation": [-28.0 * snap, 0.0, -14.0 * snap]},
            "ear_right": {"rotation": [-28.0 * snap, 0.0, 14.0 * snap]},
            "shide_left": {"rotation": [16.0 * snap, 0.0, -10.0 * snap]},
            "shide_right": {"rotation": [16.0 * snap, 0.0, 10.0 * snap]},
        }
        for i in range(9):
            p[f"tail_{i}"] = {"rotation": [-14.0 * snap + shudder * (1 if i % 2 == 0 else -1), 0.0, 0.0]}
            p[f"tail_{i}_tip"] = {"rotation": [shudder * 1.6, 0.0, 0.0]}
        return p

    anims["animation.shrine_nine_tails.hurt"] = sample_clip(0.45, 0.05, False, hurt_pose)

    # 8. DEATH (1.5s graceful collapse to ground, folded legs, lowered orbs, drooping 9 tails)
    def death_pose(t: float) -> dict[str, Any]:
        fall = smooth(t / 1.15)
        settle = smooth((t - 0.25) / 1.15)
        p: dict[str, Any] = {
            "body": {
                "position": [0.0, -5.8 * fall, 0.0],
                "rotation": [4.0 * fall, 0.0, 26.0 * settle],
            },
            "head": {"rotation": [22.0 * fall, 14.0 * settle, -10.0 * settle]},
            "ear_left": {"rotation": [-34.0 * fall, 0.0, -18.0 * fall]},
            "ear_right": {"rotation": [-34.0 * fall, 0.0, 18.0 * fall]},
            "head_halo": {"position": [0.0, -5.0 * fall, 0.0], "scale": [1.0 - 0.4 * settle] * 3},
            "orb_left": {"position": [0.0, -7.0 * fall, 0.0], "scale": [1.0 - 0.5 * settle] * 3},
            "orb_right": {"position": [0.0, -7.0 * fall, 0.0], "scale": [1.0 - 0.5 * settle] * 3},
            "front_left_leg": {"rotation": [-52.0 * fall, 0.0, 0.0]},
            "front_right_leg": {"rotation": [-46.0 * fall, 0.0, 0.0]},
            "back_left_leg": {"rotation": [48.0 * fall, 0.0, 0.0]},
            "back_right_leg": {"rotation": [54.0 * fall, 0.0, 0.0]},
        }
        for i in range(9):
            d = i - 4
            p[f"tail_{i}"] = {"rotation": [24.0 * fall, -d * 5.0 * fall, -d * 3.5 * fall]}
            p[f"tail_{i}_mid"] = {"rotation": [22.0 * settle, 0.0, 0.0]}
            p[f"tail_{i}_tip"] = {"rotation": [18.0 * settle, 0.0, 0.0]}
        return p

    anims["animation.shrine_nine_tails.death"] = sample_clip(1.5, 0.1, "hold_on_last_frame", death_pose)

    return {"format_version": "1.8.0", "animations": anims}


# ---------------------------------------------------------------------------
# Software Preview Renderer (simulating GeckoLib Bedrock negated X/Y loading!)
# ---------------------------------------------------------------------------
def rot_x(deg: float) -> np.ndarray:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def rot_y(deg: float) -> np.ndarray:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)


def rot_z(deg: float) -> np.ndarray:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def mat_trans(v: list[float]) -> np.ndarray:
    m = np.eye(4, dtype=np.float64)
    m[0, 3], m[1, 3], m[2, 3] = v[0], v[1], v[2]
    return m


def mat_rot_gecko(bedrock_deg: list[float]) -> np.ndarray:
    """Matches GeckoLib loading (-rx, -ry, +rz) then RenderUtils ZP * YP * XP."""
    m = np.eye(4, dtype=np.float64)
    m[:3, :3] = rot_z(bedrock_deg[2]) @ rot_y(-bedrock_deg[1]) @ rot_x(-bedrock_deg[0])
    return m


def eval_clip_bone(clip: dict[str, Any] | None, bone: str, ch: str, t: float) -> list[float]:
    if not clip:
        return [1, 1, 1] if ch == "scale" else [0, 0, 0]
    track = clip.get("bones", {}).get(bone, {}).get(ch)
    if not track:
        return [1, 1, 1] if ch == "scale" else [0, 0, 0]
    pts = sorted((float(k), v) for k, v in track.items())
    if t <= pts[0][0]:
        return list(pts[0][1])
    if t >= pts[-1][0]:
        return list(pts[-1][1])
    for i in range(len(pts) - 1):
        t0, v0 = pts[i]
        t1, v1 = pts[i + 1]
        if t0 <= t <= t1:
            a = (t - t0) / max(1e-6, t1 - t0)
            return [v0[j] + (v1[j] - v0[j]) * a for j in range(3)]
    return list(pts[-1][1])


def box_uv_rects(u: int, v: int, w: int, h: int, d: int) -> dict[str, tuple[int, int, int, int]]:
    return {
        "east": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "south": (u + 2 * d + w, v + d, w, h),
        "up": (u + d, v, w, d),
        "down": (u + d + w, v, w, d),
    }


def sample_face_color(img_arr: np.ndarray, rect: tuple[int, int, int, int]) -> tuple[int, int, int]:
    x0, y0, rw, rh = rect
    h, w, _ = img_arr.shape
    patch = img_arr[max(0, y0):min(h, y0 + rh), max(0, x0):min(w, x0 + rw)]
    if patch.size == 0:
        return (200, 200, 210)
    rgb = patch[..., :3].reshape(-1, 3)
    return tuple(int(round(c)) for c in rgb.mean(axis=0))  # type: ignore[return-value]


def cube_faces(cube: dict[str, Any]):
    ox, oy, oz = cube["origin"]
    sx, sy, sz = cube["size"]
    x1, y1, z1 = ox + sx, oy + sy, oz + sz
    v = [
        np.array([ox, oy, oz, 1.0]), np.array([x1, oy, oz, 1.0]),
        np.array([x1, y1, oz, 1.0]), np.array([ox, y1, oz, 1.0]),
        np.array([ox, oy, z1, 1.0]), np.array([x1, oy, z1, 1.0]),
        np.array([x1, y1, z1, 1.0]), np.array([ox, y1, z1, 1.0]),
    ]
    return [
        ("north", [v[0], v[1], v[2], v[3]]),
        ("south", [v[5], v[4], v[7], v[6]]),
        ("east", [v[4], v[0], v[3], v[7]]),
        ("west", [v[1], v[5], v[6], v[2]]),
        ("up", [v[3], v[2], v[6], v[7]]),
        ("down", [v[4], v[5], v[1], v[0]]),
    ]


def render_view(geo, tex_arr, clip, t, cam_yaw, cam_pitch, size=(332, 370), label="", target_y=28.0, zoom=3.6):
    w, h = size
    canvas = Image.new("RGB", (w, h), (22, 26, 36))
    draw = ImageDraw.Draw(canvas)
    draw.rectangle([0, h - 56, w, h], fill=(30, 34, 46))
    draw.line([0, h - 56, w, h - 56], fill=(64, 72, 92), width=1)

    bones = geo["minecraft:geometry"][0]["bones"]
    world_mats: dict[str, np.ndarray] = {}
    for b in bones:
        name = b["name"]
        parent = b.get("parent")
        piv = b.get("pivot", [0, 0, 0])
        base_rot = b.get("rotation", [0, 0, 0])
        anim_rot = eval_clip_bone(clip, name, "rotation", t)
        anim_pos = eval_clip_bone(clip, name, "position", t)
        anim_scl = eval_clip_bone(clip, name, "scale", t)
        m_scl = np.diag([anim_scl[0], anim_scl[1], anim_scl[2], 1.0])
        local = (
            mat_trans([-anim_pos[0], anim_pos[1], anim_pos[2]])
            @ mat_trans(piv)
            @ mat_rot_gecko([base_rot[i] + anim_rot[i] for i in range(3)])
            @ m_scl
            @ mat_trans([-piv[0], -piv[1], -piv[2]])
        )
        world_mats[name] = (world_mats[parent] @ local) if parent else local

    target = np.array([0.0, target_y, 6.0, 1.0])
    cam_rot = np.eye(4, dtype=np.float64)
    cam_rot[:3, :3] = rot_x(cam_pitch) @ rot_y(cam_yaw)
    light_dir = np.array([-0.38, 0.72, -0.58])
    light_dir /= np.linalg.norm(light_dir)

    quads = []
    cx, cy_scr = w * 0.5, h * 0.56
    for b in bones:
        bm = world_mats[b["name"]]
        for cube in b.get("cubes", []):
            cm = bm
            if "rotation" in cube:
                cp = cube.get("pivot", [0, 0, 0])
                cm = bm @ mat_trans(cp) @ mat_rot_gecko(cube["rotation"]) @ mat_trans([-cp[0], -cp[1], -cp[2]])
            u, v = cube["uv"]
            cw, ch, cd = cube["size"]
            rects = box_uv_rects(int(u), int(v), max(1, math.ceil(cw)), max(1, math.ceil(ch)), max(1, math.ceil(cd)))
            for fname, pts in cube_faces(cube):
                wpts = [cm @ p for p in pts]
                cpts = [cam_rot @ (wp - target) for wp in wpts]
                wn = np.cross(wpts[1][:3] - wpts[0][:3], wpts[2][:3] - wpts[0][:3])
                nl = np.linalg.norm(wn)
                if nl < 1e-6:
                    continue
                wn /= nl
                depth = sum(p[2] for p in cpts) / 4.0
                shade = 0.60 + 0.40 * max(0.0, float(np.dot(wn, light_dir)))
                col = tuple(min(255, max(0, int(c * shade))) for c in sample_face_color(tex_arr, rects[fname]))
                quads.append((depth, [(cx + p[0] * zoom, cy_scr - p[1] * zoom) for p in cpts], col))

    quads.sort(key=lambda q: q[0], reverse=True)
    for _, pts2d, col in quads:
        draw.polygon(pts2d, fill=col)

    if label:
        draw.rectangle([6, 6, len(label) * 7 + 16, 26], fill=(14, 18, 24))
        draw.text((12, 10), label, fill=(242, 238, 224))
    return canvas


def main() -> None:
    src = json.loads(SRC_GEO.read_text(encoding="utf-8"))
    geo = convert_geo(src)
    anims = build_animations()

    OUT_GEO.parent.mkdir(parents=True, exist_ok=True)
    OUT_ANIM.parent.mkdir(parents=True, exist_ok=True)
    OUT_GEO.write_text(json.dumps(geo, indent=2), encoding="utf-8")
    OUT_ANIM.write_text(json.dumps(anims, indent=2), encoding="utf-8")

    tex_arr = np.array(Image.open(SRC_TEX).convert("RGBA"))

    views_sheet = Image.new("RGB", (1360, 390), (16, 18, 26))
    for i, (lbl, yaw, pitch) in enumerate([
        ("Front (-Z)", 0, 10),
        ("Side (East)", 90, 8),
        ("Back (+Z)", 180, 10),
        ("3/4 Iso", 36, 18),
    ]):
        panel = render_view(geo, tex_arr, anims["animations"]["animation.shrine_nine_tails.idle"],
                            0.0, yaw, pitch, (332, 374), lbl)
        views_sheet.paste(panel, (i * 340 + 4, 8))
    views_out = PREVIEW_DIR / "shrine_nine_tails_gecko_views.png"
    views_sheet.save(views_out)

    poses_sheet = Image.new("RGB", (1360, 760), (16, 18, 26))
    for i, (lbl, cname, tt, yaw, pitch) in enumerate([
        ("Idle t=0.0", "animation.shrine_nine_tails.idle", 0.0, 28, 12),
        ("Walk t=0.3", "animation.shrine_nine_tails.walk", 0.3, 62, 10),
        ("Foxfire t=0.5", "animation.shrine_nine_tails.attack_foxfire", 0.5, 42, 12),
        ("Clones t=0.5", "animation.shrine_nine_tails.attack_clones", 0.5, 28, 10),
        ("Illusion t=0.45", "animation.shrine_nine_tails.attack_illusion", 0.45, 22, 12),
        ("Tail Sweep t=0.55", "animation.shrine_nine_tails.attack_tail_sweep", 0.55, 38, 16),
        ("Hurt t=0.1", "animation.shrine_nine_tails.hurt", 0.1, 35, 12),
        ("Death t=1.3", "animation.shrine_nine_tails.death", 1.3, 35, 16),
    ]):
        panel = render_view(geo, tex_arr, anims["animations"][cname], tt, yaw, pitch, (332, 368), lbl)
        poses_sheet.paste(panel, ((i % 4) * 340 + 4, (i // 4) * 378 + 6))
    poses_out = PREVIEW_DIR / "shrine_nine_tails_gecko_poses.png"
    poses_sheet.save(poses_out)

    bones = geo["minecraft:geometry"][0]["bones"]
    cubes = sum(len(b.get("cubes", [])) for b in bones)
    print(f"Wrote {OUT_GEO} ({len(bones)} bones, {cubes} cubes preserved verbatim)")
    print(f"Wrote {OUT_ANIM} ({len(anims['animations'])} clips)")
    print(f"Wrote {views_out} and {poses_out}")


if __name__ == "__main__":
    main()
