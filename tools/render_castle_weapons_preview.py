"""Validate and render crisp 3D previews for the 3 Stage 1 Castle weapons:
  - <name>_angles.png   (FRONT / SIDE / BACK studio views)
  - <name>_contexts.png (GUI + 32px mini / First-Person / Third-Person vs 1.8m player / Ground)

Directly parses the Minecraft JSON model files, validates all bounds [-16,32],
UVs [0,16], rotation angles, textures, and .png.mcmeta animation strips.
Run from solarion root: python tools/render_castle_weapons_preview.py
"""
from pathlib import Path
import json
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
MODELS_DIR = ASSETS / "models/item"
TEX_DIR = ASSETS / "textures/item"
OUT_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]
for d in OUT_DIRS:
    d.mkdir(parents=True, exist_ok=True)

ALLOWED_ANGLES = {-45, -22.5, 0, 22.5, 45}


def rot_x(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def rot_y(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)


def rot_z(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def axis_rot(axis: str, deg: float):
    r = math.radians(deg)
    if axis == "x":
        return rot_x(r)
    if axis == "y":
        return rot_y(r)
    return rot_z(r)


def load_texture(ref: str):
    """Load solarion:item/foo texture; if animated strip (H > W), extract frame 0."""
    rel = ref.split(":", 1)[1] if ":" in ref else ref
    path = ASSETS / "textures" / (rel + ".png")
    if not path.exists():
        raise FileNotFoundError(f"Missing texture: {path}")
    img = Image.open(path).convert("RGBA")
    arr = np.array(img)
    h, w = arr.shape[:2]
    if h > w:
        meta_path = Path(str(path) + ".mcmeta")
        if not meta_path.exists():
            raise ValueError(f"Animated strip missing .mcmeta: {meta_path}")
        if h % w != 0:
            raise ValueError(f"Animated strip height {h} not divisible by width {w}: {path}")
        # Extract frame 0 (top square)
        arr = arr[:w, :w]
    return arr


def validate_and_build_quads(model_name: str, anim_frame: int = 0):
    path = MODELS_DIR / f"{model_name}.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    textures = {}
    for k, v in data["textures"].items():
        if k == "particle":
            continue
        rel = v.split(":", 1)[1]
        tpath = ASSETS / "textures" / (rel + ".png")
        img = Image.open(tpath).convert("RGBA")
        arr = np.array(img)
        h, w = arr.shape[:2]
        if h > w:
            meta = Path(str(tpath) + ".mcmeta")
            assert meta.exists(), f"Missing mcmeta for {tpath}"
            assert h % w == 0, f"Invalid strip ratio {w}x{h} for {tpath}"
            nframes = h // w
            fi = anim_frame % nframes
            arr = arr[fi * w:(fi + 1) * w, :w]
        textures["#" + k] = arr

    quads = []
    for i, el in enumerate(data["elements"]):
        lo = el["from"]
        hi = el["to"]
        for c in lo + hi:
            if c < -16.0 or c > 32.0:
                raise ValueError(f"{model_name} el#{i}: coord {c} outside [-16,32]")
        x0, y0, z0 = lo
        x1, y1, z1 = hi
        rot = el.get("rotation")
        if rot:
            ang = rot["angle"]
            if ang not in ALLOWED_ANGLES:
                raise ValueError(f"{model_name} el#{i}: illegal angle {ang}")
            R = axis_rot(rot["axis"], ang)
            orig = np.array(rot["origin"], dtype=np.float64)
        else:
            R = np.eye(3)
            orig = np.zeros(3)
        glow = el.get("forge_data", {}).get("block_light", 0)

        face_defs = {
            "up": ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, 1, 0)),
            "down": ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (0, -1, 0)),
            "north": ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (0, 0, -1)),
            "south": ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (0, 0, 1)),
            "west": ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (-1, 0, 0)),
            "east": ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (1, 0, 0)),
        }
        for fname, finfo in el["faces"].items():
            uv = finfo["uv"]
            for uval in uv:
                if uval < 0.0 or uval > 16.0:
                    raise ValueError(f"{model_name} el#{i} {fname}: uv {uval} outside [0,16]")
            tref = finfo["texture"]
            tarr = textures[tref]
            verts, nrm = face_defs[fname]
            # Shift into center-origin model coordinates: (8, 8, 8) -> (0, 0, 0)
            wv = np.array([(R @ (np.array(p) - orig) + orig - 8.0) for p in verts], dtype=np.float64)
            wn = R @ np.array(nrm, dtype=np.float64)
            ln = np.linalg.norm(wn)
            if ln > 0:
                wn /= ln
            quads.append((wv, uv, tarr, wn, glow))
    return data, quads


def apply_item_transform_mc(quads, xform: dict, left_hand: bool = False,
                            motion_pos=(0.0, 0.0, 0.0), motion_rot=None,
                            hand_anchor=(0.0, 0.0, 0.0)):
    """Exact Minecraft 1.20.1 ItemTransform.apply(leftHand) + PoseStack hand/motion transform.
    Coordinates are in model units (1 block = 16 units), centered at (8,8,8) -> (0,0,0).
    """
    side = -1.0 if left_hand else 1.0
    sc = np.array(xform.get("scale", [1, 1, 1]), dtype=np.float64)
    rx, ry, rz = xform.get("rotation", [0, 0, 0])
    if left_hand:
        ry = -ry
        rz = -rz
    R_item = rot_x(math.radians(rx)) @ rot_y(math.radians(ry)) @ rot_z(math.radians(rz))
    tr_raw = xform.get("translation", [0, 0, 0])
    t_item = np.array([side * tr_raw[0], tr_raw[1], tr_raw[2]], dtype=np.float64)
    t_motion = np.array(motion_pos, dtype=np.float64)
    t_hand = np.array(hand_anchor, dtype=np.float64)
    R_m = np.eye(3) if motion_rot is None else motion_rot
    out = []
    for wv, uv, tarr, wn, glow in quads:
        nv = (wv * sc) @ R_item.T + t_item
        nn = R_item @ wn
        nv = nv @ R_m.T + t_motion + t_hand
        nn = R_m @ nn
        out.append((nv, uv, tarr, nn, glow))
    return out


def rasterize_perspective(quads, W, H, fov_y_deg, bg_top, bg_bot, draw_lines=None, supersample=2, near=0.8):
    """Perspective camera at origin looking along -Z (+X right, +Y up), matching Minecraft 1st-person."""
    SW, SH = W * supersample, H * supersample
    img = np.zeros((SH, SW, 4), dtype=np.float32)
    ys = np.linspace(0.0, 1.0, SH, dtype=np.float32)[:, None]
    for c in range(3):
        img[:, :, c] = bg_top[c] * (1 - ys) + bg_bot[c] * ys
    img[:, :, 3] = 255.0
    zbuf = np.full((SH, SW), 1e9, dtype=np.float64)  # depth d = -z > 0; smaller d is closer

    f_y = (SH * 0.5) / math.tan(math.radians(fov_y_deg * 0.5))
    l1 = np.array([0.45, 0.55, 0.70]); l1 /= np.linalg.norm(l1)
    l2 = np.array([-0.55, 0.25, -0.78]); l2 /= np.linalg.norm(l2)

    for wv, uv, tarr, wn, glow in quads:
        depths = -wv[:, 2]
        if np.any(depths < near):
            # Clip quads fully behind near plane; clamp close vertices softly if slightly inside
            if np.all(depths < near):
                continue
            depths = np.maximum(depths, near)
        sx = (wv[:, 0] / depths) * f_y + SW * 0.5
        sy = -(wv[:, 1] / depths) * f_y + SH * 0.5
        inv_d = 1.0 / depths

        vn = wn.copy()
        if vn[2] < 0:
            vn = -vn
        shade = 1.0 if glow >= 11 else min(1.16, 0.48 + 0.54 * max(0.0, float(np.dot(vn, l1))) + 0.20 * max(0.0, float(np.dot(vn, l2))))
        th, tw = tarr.shape[:2]
        u0_px = uv[0] / 16.0 * tw
        v0_px = uv[1] / 16.0 * th
        u1_px = uv[2] / 16.0 * tw
        v1_px = uv[3] / 16.0 * th
        uv_corners = np.array([[u0_px, v0_px], [u1_px, v0_px], [u1_px, v1_px], [u0_px, v1_px]], dtype=np.float64)

        for tri in ((0, 1, 2), (0, 2, 3)):
            i0, i1, i2 = tri
            x0, x1, x2 = sx[i0], sx[i1], sx[i2]
            y0, y1, y2 = sy[i0], sy[i1], sy[i2]
            id0, id1, id2 = inv_d[i0], inv_d[i1], inv_d[i2]
            tu0, tu1, tu2 = uv_corners[i0, 0] * id0, uv_corners[i1, 0] * id1, uv_corners[i2, 0] * id2
            tv0, tv1, tv2 = uv_corners[i0, 1] * id0, uv_corners[i1, 1] * id1, uv_corners[i2, 1] * id2
            minx = max(0, int(math.floor(min(x0, x1, x2))))
            maxx = min(SW - 1, int(math.ceil(max(x0, x1, x2))))
            miny = max(0, int(math.floor(min(y0, y1, y2))))
            maxy = min(SH - 1, int(math.ceil(max(y0, y1, y2))))
            if minx > maxx or miny > maxy:
                continue
            denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(denom) < 1e-9:
                continue
            pxs = np.arange(minx, maxx + 1, dtype=np.float64)[None, :] + 0.5
            pys = np.arange(miny, maxy + 1, dtype=np.float64)[:, None] + 0.5
            w0 = ((y1 - y2) * (pxs - x2) + (x2 - x1) * (pys - y2)) / denom
            w1 = ((y2 - y0) * (pxs - x2) + (x0 - x2) * (pys - y2)) / denom
            w2 = 1.0 - w0 - w1
            inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not np.any(inside):
                continue
            inv_depth = w0 * id0 + w1 * id1 + w2 * id2
            valid = inside & (inv_depth > 1e-6)
            if not np.any(valid):
                continue
            d = np.where(valid, 1.0 / np.maximum(inv_depth, 1e-6), 1e9)
            u_raw = np.where(valid, (w0 * tu0 + w1 * tu1 + w2 * tu2) * d, 0.0)
            v_raw = np.where(valid, (w0 * tv0 + w1 * tv1 + w2 * tv2) * d, 0.0)
            tu = np.clip(u_raw.astype(np.int32), 0, tw - 1)
            tv = np.clip(v_raw.astype(np.int32), 0, th - 1)
            tc = tarr[tv, tu]
            opaque = tc[:, :, 3] >= 120
            sub_z = zbuf[miny:maxy + 1, minx:maxx + 1]
            mask = valid & opaque & (d < sub_z)
            if not np.any(mask):
                continue
            sub_z[mask] = d[mask]
            sub_img = img[miny:maxy + 1, minx:maxx + 1]
            lit = tc[:, :, :3].astype(np.float32) * shade
            if glow >= 11:
                lit = np.clip(lit * 1.08, 0, 255)
            sub_img[mask, :3] = np.clip(lit[mask], 0, 255)

    out = Image.fromarray(img.astype(np.uint8), "RGBA").resize((W, H), Image.Resampling.LANCZOS)
    if draw_lines:
        d = ImageDraw.Draw(out)
        draw_lines(d, W, H, np.zeros(3), 1.0, np.eye(3))
    return out


def fp_crosshair_overlay(d, W, H, c, s, R):
    cx, cy = W // 2, H // 2
    d.line([(cx - 10, cy), (cx + 10, cy)], fill=(255, 255, 255), width=2)
    d.line([(cx, cy - 10), (cx, cy + 10)], fill=(255, 255, 255), width=2)


def attack_motion_sample(name: str, side: float = 1.0):
    """Return (motion_pos_units, motion_rot_matrix, label) matching CastleMobsClient.java mid-attack peak."""
    if name == "guapal_scythe":
        # MOTION_SCYTHE_CLEAVE peak sweep at t = 0.44
        t = 0.44
        p = -1.0 + ((t - 0.25) / 0.37) * 2.0
        env = 1.0
        pos = (side * (-0.28 * p - 0.12 * env) * 16.0, (0.18 * env - 0.04 * abs(p)) * 16.0, -0.18 * env * 16.0)
        R = rot_y(math.radians(side * 54.0 * p)) @ rot_z(math.radians(side * 62.0 * env)) @ rot_x(math.radians(-28.0 * env))
        return pos, R, "First-Person Mid-Attack (Scythe Cleave, t=0.44)"
    if name == "demon_heart_greatsword":
        # MOTION_SWORD_SLAM strike frame at t = 0.50
        t = 0.50
        u = (t - 0.30) / 0.26
        e = u * u
        pos = (side * (-0.06 * e) * 16.0, ((1 - e) * 0.30 + e * (-0.24)) * 16.0, ((1 - e) * 0.08 + e * (-0.26)) * 16.0)
        R = rot_x(math.radians((1 - e) * 32.0 + e * (-72.0)))
        return pos, R, "First-Person Mid-Attack (Greatsword Slam, t=0.50)"
    if name == "dark_knight_sword":
        return (0.0, 0.0, 0.0), np.eye(3), "First-Person Idle Preview (Vanilla Swing Sword)"
    return (0.0, 0.0, 0.0), np.eye(3), "First-Person Mid-Attack"


def apply_display_transform(quads, xform: dict, extra_pos=(0, 0, 0), extra_rot=None):
    """Apply Minecraft ItemTransform (scale -> ZYX rotation -> translation) around origin (0,0,0)."""
    sc = np.array(xform.get("scale", [1, 1, 1]), dtype=np.float64)
    rx, ry, rz = [math.radians(a) for a in xform.get("rotation", [0, 0, 0])]
    # MC applies Rz, Ry, Rx (quatFromXYZ) — standard Euler XYZ
    R = rot_x(rx) @ rot_y(ry) @ rot_z(rz)
    tr = np.array(xform.get("translation", [0, 0, 0]), dtype=np.float64)
    ep = np.array(extra_pos, dtype=np.float64)
    out = []
    for wv, uv, tarr, wn, glow in quads:
        nv = (wv * sc) @ R.T + tr + ep
        nn = R @ wn
        if extra_rot is not None:
            nv = nv @ extra_rot.T
            nn = extra_rot @ nn
        out.append((nv, uv, tarr, nn, glow))
    return out


def make_box_quads(x0, y0, z0, x1, y1, z1, color_rgba):
    arr = np.full((4, 4, 4), color_rgba, dtype=np.uint8)
    face_defs = [
        ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, 1, 0)),
        ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (0, -1, 0)),
        ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (0, 0, -1)),
        ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (0, 0, 1)),
        ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (-1, 0, 0)),
        ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (1, 0, 0)),
    ]
    return [(np.array(v, dtype=np.float64), [0, 0, 16, 16], arr, np.array(n, dtype=np.float64), 0)
            for v, n in face_defs]


def rasterize(quads, W, H, cam_yaw_deg, cam_pitch_deg, center, scale, bg_top, bg_bot, draw_lines=None, supersample=2):
    SW, SH = W * supersample, H * supersample
    img = np.zeros((SH, SW, 4), dtype=np.float32)
    ys = np.linspace(0.0, 1.0, SH, dtype=np.float32)[:, None]
    for c in range(3):
        img[:, :, c] = bg_top[c] * (1 - ys) + bg_bot[c] * ys
    img[:, :, 3] = 255.0
    zbuf = np.full((SH, SW), -1e9, dtype=np.float64)  # Y-up, +Z toward viewer => larger Z is closer!

    R_cam = rot_x(math.radians(cam_pitch_deg)) @ rot_y(math.radians(cam_yaw_deg))
    # Studio lights (view space: +Y up, +Z toward viewer)
    l1 = np.array([0.45, 0.55, 0.70]); l1 /= np.linalg.norm(l1)
    l2 = np.array([-0.55, 0.25, -0.78]); l2 /= np.linalg.norm(l2)
    sc = scale * supersample
    ctr = np.array(center, dtype=np.float64)

    for wv, uv, tarr, wn, glow in quads:
        pv = (wv - ctr) @ R_cam.T
        sx = pv[:, 0] * sc + SW * 0.5
        sy = -pv[:, 1] * sc + SH * 0.5  # screen Y down, world Y up
        sz = pv[:, 2]

        vn = R_cam @ wn
        if vn[2] < 0:
            vn = -vn
        shade = 1.0 if glow >= 11 else min(1.16, 0.48 + 0.54 * max(0.0, float(np.dot(vn, l1))) + 0.20 * max(0.0, float(np.dot(vn, l2))))
        th, tw = tarr.shape[:2]
        u0_px = uv[0] / 16.0 * tw
        v0_px = uv[1] / 16.0 * th
        u1_px = uv[2] / 16.0 * tw
        v1_px = uv[3] / 16.0 * th
        uv_corners = np.array([[u0_px, v0_px], [u1_px, v0_px], [u1_px, v1_px], [u0_px, v1_px]], dtype=np.float64)

        for tri in ((0, 1, 2), (0, 2, 3)):
            x0, x1, x2 = sx[tri[0]], sx[tri[1]], sx[tri[2]]
            y0, y1, y2 = sy[tri[0]], sy[tri[1]], sy[tri[2]]
            z0, z1, z2 = sz[tri[0]], sz[tri[1]], sz[tri[2]]
            tu0, tu1, tu2 = uv_corners[tri[0], 0], uv_corners[tri[1], 0], uv_corners[tri[2], 0]
            tv0, tv1, tv2 = uv_corners[tri[0], 1], uv_corners[tri[1], 1], uv_corners[tri[2], 1]
            minx = max(0, int(math.floor(min(x0, x1, x2))))
            maxx = min(SW - 1, int(math.ceil(max(x0, x1, x2))))
            miny = max(0, int(math.floor(min(y0, y1, y2))))
            maxy = min(SH - 1, int(math.ceil(max(y0, y1, y2))))
            if minx > maxx or miny > maxy:
                continue
            denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(denom) < 1e-9:
                continue
            pxs = np.arange(minx, maxx + 1, dtype=np.float64)[None, :] + 0.5
            pys = np.arange(miny, maxy + 1, dtype=np.float64)[:, None] + 0.5
            w0 = ((y1 - y2) * (pxs - x2) + (x2 - x1) * (pys - y2)) / denom
            w1 = ((y2 - y0) * (pxs - x2) + (x0 - x2) * (pys - y2)) / denom
            w2 = 1.0 - w0 - w1
            inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not np.any(inside):
                continue
            z = w0 * z0 + w1 * z1 + w2 * z2
            tu = np.clip((w0 * tu0 + w1 * tu1 + w2 * tu2).astype(np.int32), 0, tw - 1)
            tv = np.clip((w0 * tv0 + w1 * tv1 + w2 * tv2).astype(np.int32), 0, th - 1)
            tc = tarr[tv, tu]
            opaque = tc[:, :, 3] >= 120
            sub_z = zbuf[miny:maxy + 1, minx:maxx + 1]
            mask = inside & opaque & (z > sub_z)
            if not np.any(mask):
                continue
            sub_z[mask] = z[mask]
            sub_img = img[miny:maxy + 1, minx:maxx + 1]
            lit = tc[:, :, :3].astype(np.float32) * shade
            if glow >= 11:
                lit = np.clip(lit * 1.08, 0, 255)
            sub_img[mask, :3] = np.clip(lit[mask], 0, 255)

    out = Image.fromarray(img.astype(np.uint8), "RGBA").resize((W, H), Image.Resampling.LANCZOS)
    if draw_lines:
        d = ImageDraw.Draw(out)
        draw_lines(d, W, H, ctr, sc / supersample, R_cam)
    return out


def get_fonts():
    for path in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/msgothic.ttc", "C:/Windows/Fonts/segoeui.ttf"):
        if Path(path).exists():
            try:
                return (ImageFont.truetype(path, 22),
                        ImageFont.truetype(path, 15),
                        ImageFont.truetype(path, 13))
            except Exception:
                continue
    f = ImageFont.load_default()
    return (f, f, f)


def render_weapon(name: str, title: str):
    data, quads = validate_and_build_quads(name, anim_frame=0)
    f_lg, f_md, f_sm = get_fonts()

    pts = np.concatenate([q[0] for q in quads], axis=0)
    bmin, bmax = pts.min(axis=0), pts.max(axis=0)
    ctr = (bmin + bmax) * 0.5
    ext = bmax - bmin
    sc_angles = min(500 / (max(ext[1], 24.0) * 1.16), 440 / (max(ext[0], ext[2], 18.0) * 1.18))

    # --- Sheet 1: FRONT / SIDE / BACK studio angles ---
    v_front = rasterize(quads, 460, 520, 0.0, 5.0, ctr, sc_angles, (24, 19, 36), (14, 11, 22))
    v_side = rasterize(quads, 460, 520, -90.0, 5.0, ctr, sc_angles, (24, 19, 36), (14, 11, 22))
    v_back = rasterize(quads, 460, 520, 180.0, 5.0, ctr, sc_angles, (24, 19, 36), (14, 11, 22))

    angles = Image.new("RGBA", (1440, 600), (12, 9, 18, 255))
    angles.paste(v_front, (20, 60))
    angles.paste(v_side, (490, 60))
    angles.paste(v_back, (960, 60))
    da = ImageDraw.Draw(angles)
    da.text((24, 16), f"{title}  ({len(data['elements'])} elements) — Angles", fill=(244, 236, 252), font=f_lg)
    for x, lbl in ((20, "FRONT (-Z)"), (490, "SIDE (-X Profile)"), (960, "BACK (+Z)")):
        da.rectangle([x, 60, x + 460, 580], outline=(90, 68, 116), width=2)
        da.text((x + 12, 68), lbl, fill=(216, 200, 238), font=f_md)

    # --- Sheet 2: In-Game Contexts (GUI / 1st-Person / 3rd-Person / Ground) ---
    disp = data["display"]

    # 1. GUI slot (simulated MC 16x16 slot scaled up + exact 32px miniature inset)
    gui_q = apply_display_transform(quads, disp["gui"])
    # MC GUI slot covers [-8, +8] in world units!
    gui_img = rasterize(gui_q, 320, 320, 0.0, 0.0, (0, 0, 0), 320 / 16.0, (139, 139, 139), (125, 125, 125))
    dg = ImageDraw.Draw(gui_img)
    dg.rectangle([10, 10, 310, 310], outline=(55, 55, 55), width=4)
    # 32px crisp miniature preview box in bottom-right corner
    mini = gui_img.resize((32, 32), Image.Resampling.LANCZOS)
    dg.rectangle([238, 238, 304, 304], fill=(139, 139, 139), outline=(255, 255, 255), width=2)
    gui_img.paste(mini.resize((60, 60), Image.Resampling.NEAREST), (241, 241))
    dg.text((18, 282), "1:1 mini ->", fill=(245, 245, 245), font=f_sm)

    # 2. First-Person right-hand (exact MC 1.20.1 ItemTransform + 70deg FOV perspective + hand anchor!)
    fp_r_q = apply_item_transform_mc(quads, disp["firstperson_righthand"], left_hand=False,
                                     hand_anchor=(0.56 * 16.0, -0.52 * 16.0, -0.72 * 16.0))
    fp_img = rasterize_perspective(fp_r_q, 480, 270, 70.0, (46, 36, 62), (24, 18, 34), draw_lines=fp_crosshair_overlay)

    # 3. Third-Person right-hand vs TRUE-SCALE 1.8-block (28.8u) Player silhouette!
    # Player feet y=0, waist y=12, shoulders y=24, head y=24..32 (MC player height 1.8m = 28.8u visual)
    tp_q = []
    # Subtle player silhouette (semi-dark slate so weapon stands out crisply)
    tp_q += make_box_quads(-4, 0, -2, 0, 11.2, 2, (58, 66, 92, 255))     # right leg
    tp_q += make_box_quads(0, 0, -2, 4, 11.2, 2, (52, 60, 84, 255))      # left leg
    tp_q += make_box_quads(-4, 11.2, -2, 4, 22.0, 2, (64, 72, 102, 255)) # torso
    tp_q += make_box_quads(-3.8, 22.0, -3.8, 3.8, 29.0, 3.8, (148, 122, 108, 255)) # head (~1.81m!)
    tp_q += make_box_quads(-7.6, 12.2, -2.0, -4.0, 22.0, 2.0, (68, 78, 110, 255))  # right arm
    tp_q += make_box_quads(4.0, 12.2, -2.0, 7.6, 22.0, 2.0, (56, 64, 92, 255))     # left arm
    # Ground floor plate at y=0
    tp_q += make_box_quads(-18, -1.0, -18, 18, 0, 18, (40, 34, 52, 255))
    # Right hand grip point in player coords: (-5.8, 12.8, -1.8)
    tp_q += apply_display_transform(quads, disp["thirdperson_righthand"], extra_pos=(-5.8, 12.8, -1.8))

    def height_lines(d, W, H, c, sc_px, R):
        for ym, lbl, col in ((0.0, "0.0m", (110, 100, 130)), (16.0, "1.0m", (110, 100, 130)),
                             (28.8, "1.8m (Player)", (130, 210, 255)), (40.0, "2.5m", (255, 195, 110))):
            sy = int(H * 0.5 - (ym - c[1]) * sc_px)
            if 10 < sy < H - 10:
                d.line([(10, sy), (W - 10, sy)], fill=col, width=1)
                d.text((14, sy - 16), lbl, fill=col, font=f_sm)

    tp_img = rasterize(tp_q, 460, 480, -108.0, 4.0, (0, 22, -4), 8.2, (28, 22, 42), (16, 12, 26), draw_lines=height_lines)

    # 4. Ground drop hovering cleanly over stone block (top at y=0)
    gr_q = make_box_quads(-10, -8, -10, 10, 0, 10, (78, 76, 86, 255))
    gr_q += apply_display_transform(quads, disp["ground"], extra_pos=(0, 3.0, 0))
    gr_img = rasterize(gr_q, 380, 320, -25.0, 14.0, (0, 6.0, 0), 10.8, (26, 20, 38), (16, 12, 24))

    ctx = Image.new("RGBA", (1440, 640), (12, 9, 18, 255))
    ctx.paste(gui_img, (24, 70))
    ctx.paste(fp_img, (370, 70))
    ctx.paste(gr_img, (370, 360))
    ctx.paste(tp_img, (900, 70))

    dc = ImageDraw.Draw(ctx)
    dc.text((24, 16), f"{title} — In-Game Contexts (Exact JSON display transforms)", fill=(244, 236, 252), font=f_lg)
    for box_rect, lbl in (
        ([24, 70, 344, 390], "GUI / Inventory Slot"),
        ([370, 70, 850, 340], "First-Person (Right Hand + Crosshair)"),
        ([370, 360, 750, 620], "Ground Drop"),
        ([900, 70, 1360, 550], "Third-Person (Side Profile vs 1.8m Player)"),
    ):
        dc.rectangle(box_rect, outline=(90, 68, 116), width=2)
        dc.text((box_rect[0] + 10, box_rect[1] - 24), lbl, fill=(216, 200, 238), font=f_md)

    for d in OUT_DIRS:
        angles.save(d / f"{name}_angles.png")
        ctx.save(d / f"{name}_contexts.png")

    # --- Sheet 3: Dedicated First-Person Orientation Verification Sheet (Idle R / Idle L / Mid-Attack / 3rd-Person) ---
    if name in ("guapal_scythe", "demon_heart_greatsword", "dark_knight_sword"):
        fp_l_q = apply_item_transform_mc(quads, disp["firstperson_lefthand"], left_hand=True,
                                         hand_anchor=(-0.56 * 16.0, -0.52 * 16.0, -0.72 * 16.0))
        m_pos, m_rot, m_lbl = attack_motion_sample(name, side=1.0)
        fp_atk_q = apply_item_transform_mc(quads, disp["firstperson_righthand"], left_hand=False,
                                           motion_pos=m_pos, motion_rot=m_rot,
                                           hand_anchor=(0.56 * 16.0, -0.52 * 16.0, -0.72 * 16.0))
        # Use sky-like brighter background so dark obsidian edges & blade thickness read super clearly!
        p_idle_r = rasterize_perspective(fp_r_q, 640, 360, 70.0, (72, 92, 128), (38, 42, 62), draw_lines=fp_crosshair_overlay)
        p_idle_l = rasterize_perspective(fp_l_q, 640, 360, 70.0, (72, 92, 128), (38, 42, 62), draw_lines=fp_crosshair_overlay)
        p_atk = rasterize_perspective(fp_atk_q, 640, 360, 70.0, (72, 92, 128), (38, 42, 62), draw_lines=fp_crosshair_overlay)
        p_tp = tp_img.resize((360, 360), Image.Resampling.LANCZOS)

        check = Image.new("RGBA", (1340, 900), (14, 11, 22, 255))
        check.paste(p_idle_r, (20, 102))
        check.paste(p_idle_l, (680, 102))
        check.paste(p_atk, (20, 512))
        check.paste(p_tp, (820, 512))
        dk = ImageDraw.Draw(check)
        dk.text((20, 14), f"{title} — First-Person Orientation Check (Exact MC 1.20.1 Math, FOV=70)", fill=(244, 236, 252), font=f_lg)
        for rect, lbl in (
            ([20, 102, 660, 462], "First-Person Idle — Right Hand"),
            ([680, 102, 1320, 462], "First-Person Idle — Left Hand (Mirror Check)"),
            ([20, 512, 660, 872], m_lbl),
            ([820, 512, 1180, 872], "Third-Person (Unchanged Reference, vs 1.8m Player)"),
        ):
            dk.rectangle(rect, outline=(108, 88, 146), width=2)
            dk.text((rect[0] + 6, rect[1] - 24), lbl, fill=(224, 212, 244), font=f_md)
        r_cfg = disp["firstperson_righthand"]
        l_cfg = disp["firstperson_lefthand"]
        dk.text((20, 48), f"RH rot={r_cfg['rotation']} tr={r_cfg['translation']} sc={r_cfg['scale']}   |   LH rot={l_cfg['rotation']} tr={l_cfg['translation']} sc={l_cfg['scale']}",
                fill=(186, 214, 245), font=f_sm)
        for d in OUT_DIRS:
            check.save(d / f"{name}_firstperson_check.png")
        print(f"Rendered {name}_firstperson_check.png")

    print(f"Rendered {name}_angles.png & {name}_contexts.png (OK, all validations passed)")


if __name__ == "__main__":
    for n, t in (
        ("guapal_scythe", "死神の鎌 / Reaper's Scythe (guapal_scythe)"),
        ("agra_staff", "アグラの黒枝杖 / Agra's Branch Staff (agra_staff)"),
        ("demon_heart_greatsword", "地獄の豪剣 / Hellfire Greatsword (demon_heart_greatsword)"),
        ("dark_knight_sword", "黒騎士の剣 / Dark Knight's Greatsword (dark_knight_sword)"),
    ):
        render_weapon(n, t)
    print("All weapon preview sheets generated.")
