"""Studio 3D preview renderer for Elisabeth's Castle Stage 3 (Part 1):
  - great_door_preview.png (Closed Front / Closed 3/4 / Opening 55° / Open 102°)
  - elisabeth_preview.png  (Front / 3/4 Front / Side Profile / Back / Head+Tiara+Rose Close-up)

Parses CastleStage3Client.java directly using the Mojang box UV rasterizer.
Run from anywhere: python solarion/tools/render_stage3_previews.py
"""
from pathlib import Path
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFont

import render_castle_model_previews as base_r

ROOT = Path(__file__).resolve().parents[1]
JAVA_FILE = ROOT / "src/main/java/dev/solarion/CastleStage3Client.java"
TEX_DIR = ROOT / "src/main/resources/assets/solarion/textures/entity"
OUT_DIRS = [
    ROOT / "build/castle_model_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/previews"),
]
for d in OUT_DIRS:
    d.mkdir(parents=True, exist_ok=True)


def parse_stage3_model(class_name: str):
    import re
    src = JAVA_FILE.read_text(encoding="utf-8")
    body = base_r.extract_method_body(src, class_name)
    body = re.sub(r"//[^\n]*", "", body)
    root = base_r.Part("root")
    var_map = {"base": root}
    base_r.parse_statements(body, var_map, {})
    return root


def collect_quads_512(part, parent_mat, quads, uv_issues, tex_size=512):
    mat = parent_mat @ base_r.make_mat(part.pos, part.rot)
    R = mat[:3, :3]
    T = mat[:3, 3]
    for b in part.boxes:
        w, h, d = int(round(b.w)), int(round(b.h)), int(round(b.d))
        if b.u < 0 or b.v < 0 or b.u + 2 * d + 2 * w > tex_size or b.v + d + h > tex_size:
            uv_issues.append(f"{part.name}: UV ({b.u},{b.v}) size ({w},{h},{d}) out of {tex_size} bounds!")
        x0, y0, z0 = b.x, b.y, b.z
        x1, y1, z1 = b.x + b.w, b.y + b.h, b.z + b.d
        u, v = b.u, b.v
        faces = [
            ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (u + d, v, w, d), (0, -1, 0)),
            ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (u + d + w, v, w, d), (0, 1, 0)),
            ([(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], (u, v + d, d, h), (-1, 0, 0)),
            ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], (u + d, v + d, w, h), (0, 0, -1)),
            ([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], (u + d + w, v + d, d, h), (1, 0, 0)),
            ([(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], (u + 2 * d + w, v + d, w, h), (0, 0, 1)),
        ]
        for verts, uv_rect, nrm in faces:
            if uv_rect[2] <= 0 or uv_rect[3] <= 0:
                continue
            wv = np.array([(R @ np.array(p) + T) for p in verts], dtype=np.float64)
            wn = R @ np.array(nrm, dtype=np.float64)
            ln = np.linalg.norm(wn)
            if ln > 0:
                wn /= ln
            quads.append((wv, uv_rect, wn))
    for ch in part.children.values():
        collect_quads_512(ch, mat, quads, uv_issues, tex_size)


def rasterize_panel(quads, tex_arr, glow_arr, width, height, yaw_deg, pitch_deg=10.0,
                    target=None, scale_override=None, bg=(20, 15, 28), glow_boost=1.0):
    img = np.zeros((height, width, 3), dtype=np.float64)
    # Soft studio vertical gradient background
    gy = np.linspace(0.0, 1.0, height)[:, None]
    img[:, :, 0] = bg[0] + gy * 12
    img[:, :, 1] = bg[1] + gy * 8
    img[:, :, 2] = bg[2] + gy * 14
    zbuf = np.full((height, width), -1e18, dtype=np.float64)

    all_pts = np.vstack([q[0] for q in quads])
    if target is None:
        center = 0.5 * (all_pts.min(axis=0) + all_pts.max(axis=0))
    else:
        center = np.array(target, dtype=np.float64)

    yr = math.radians(yaw_deg)
    pr = math.radians(pitch_deg)
    cam_R = base_r.rot_x(pr) @ base_r.rot_y(yr)

    # Project shifted points to compute auto-fit scale
    proj_pts = (cam_R @ (all_pts - center).T).T
    if scale_override is None:
        span_x = max(1.0, proj_pts[:, 0].max() - proj_pts[:, 0].min())
        span_y = max(1.0, proj_pts[:, 1].max() - proj_pts[:, 1].min())
        scale = min((width * 0.80) / span_x, (height * 0.80) / span_y)
    else:
        scale = scale_override

    light_dir = np.array([-0.38, -0.58, -0.72], dtype=np.float64)
    light_dir /= np.linalg.norm(light_dir)
    rim_dir = np.array([0.45, -0.25, 0.85], dtype=np.float64)
    rim_dir /= np.linalg.norm(rim_dir)

    th, tw = tex_arr.shape[:2]
    for wv, (ux, uy, uw, uh), wn in quads:
        cv = (cam_R @ (wv - center).T).T
        cn = cam_R @ wn
        # Double-sided illumination for thin wing/cloak/collar panels
        if cn[2] > 0:
            cn = -cn
        sx = cv[:, 0] * scale + width * 0.5
        sy = cv[:, 1] * scale + height * 0.5
        sz = -cv[:, 2]  # larger sz is closer to camera

        min_x = max(0, int(math.floor(sx.min())))
        max_x = min(width - 1, int(math.ceil(sx.max())))
        min_y = max(0, int(math.floor(sy.min())))
        max_y = min(height - 1, int(math.ceil(sy.max())))
        if min_x > max_x or min_y > max_y:
            continue

        ndotl = max(0.0, float(np.dot(-cn, light_dir)))
        rim = max(0.0, float(np.dot(-cn, rim_dir))) ** 2
        shade = 0.42 + 0.58 * ndotl

        tris = [(0, 1, 2), (0, 2, 3)]
        uvs = [(0.0, 0.0), (1.0, 0.0), (1.0, 1.0), (0.0, 1.0)]
        for i0, i1, i2 in tris:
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
            pxc = xx + 0.5
            pyc = yy + 0.5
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
            uu = np.clip(a * uvs[i0][0] + b * uvs[i1][0] + c * uvs[i2][0], 0.0, 0.9999)
            vv = np.clip(a * uvs[i0][1] + b * uvs[i1][1] + c * uvs[i2][1], 0.0, 0.9999)
            tx = np.clip((ux + uu * uw).astype(np.int32), 0, tw - 1)
            ty = np.clip((uy + vv * uh).astype(np.int32), 0, th - 1)

            tex_c = tex_arr[ty, tx]
            alpha = tex_c[:, :, 3]
            vis = vis & (alpha > 128)
            if not np.any(vis):
                continue

            sub_z = zbuf[by0:by1 + 1, bx0:bx1 + 1]
            sub_img = img[by0:by1 + 1, bx0:bx1 + 1]
            sub_z[vis] = zz[vis]

            col = tex_c[vis, :3].astype(np.float64) * shade
            col += rim * np.array([32.0, 14.0, 26.0])
            if glow_arr is not None:
                gc = glow_arr[ty[vis], tx[vis]]
                ga = (gc[:, 3:4].astype(np.float64) / 255.0) * glow_boost
                col = np.clip(col + gc[:, :3].astype(np.float64) * ga, 0.0, 255.0)
            sub_img[vis] = np.clip(col, 0.0, 255.0)

    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB")


def get_font(size):
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            return ImageFont.truetype(fp, size)
    return ImageFont.load_default()


def save_sheet(sheet, filename):
    for d in OUT_DIRS:
        p = d / filename
        sheet.save(p)
        print(f"Saved {p}")


def render_great_door_sheet():
    tex = np.array(Image.open(TEX_DIR / "castle_great_door.png").convert("RGBA"))
    glow = np.array(Image.open(TEX_DIR / "castle_great_door_glow.png").convert("RGBA"))
    configs = [
        ("CLOSED — FRONT",   0.0,   0.0, 6.0, 1.15),
        ("CLOSED — 3/4",     0.0, -34.0, 10.0, 1.15),
        ("OPENING — 55 deg", 55.0, -32.0, 14.0, 1.75),
        ("OPEN — 102 deg",  102.0, -30.0, 18.0, 0.85),
    ]
    pw, ph = 520, 480
    sheet = Image.new("RGB", (pw * 2 + 30, ph * 2 + 118), (12, 9, 18))
    draw = ImageDraw.Draw(sheet)
    title_f = get_font(22)
    label_f = get_font(15)
    draw.text((20, 14), "3F Great Door (9x11 Pointed Gothic Arch — Indestructible / Keyless Opening)",
              font=title_f, fill=(246, 224, 180))

    uv_issues = []
    for idx, (label, deg, yaw, pitch, gboost) in enumerate(configs):
        root = parse_stage3_model("CastleGreatDoorModel")
        rad = math.radians(deg)
        base_r.find_part(root, "left_leaf").rot[1] = -rad
        base_r.find_part(root, "right_leaf").rot[1] = rad
        quads = []
        collect_quads_512(root, np.eye(4), quads, uv_issues, 512)
        panel = rasterize_panel(quads, tex, glow, pw, ph, yaw_deg=yaw, pitch_deg=pitch,
                                target=[0.0, -64.0, 0.0], scale_override=2.15,
                                bg=(22, 16, 30), glow_boost=gboost)
        gx = 10 + (idx % 2) * (pw + 10)
        gy = 56 + (idx // 2) * (ph + 26)
        sheet.paste(panel, (gx, gy))
        draw.text((gx + 8, gy + ph + 3), label, font=label_f, fill=(235, 198, 128))

    if uv_issues:
        raise AssertionError("GreatDoor UV issues:\n" + "\n".join(uv_issues[:10]))
    save_sheet(sheet, "great_door_preview.png")


def apply_wing_spread(root, spread: float):
    def rot(name, rx=None, ry=None, rz=None):
        p = base_r.find_part(root, name)
        if p is None:
            return
        if rx is not None: p.rot[0] = rx
        if ry is not None: p.rot[1] = ry
        if rz is not None: p.rot[2] = rz

    def lerp(a, b, t):
        return a + (b - a) * t

    up_y = lerp(0.42, 0.14, spread)
    up_z = lerp(0.48, 0.68, spread)
    fa_y = lerp(0.16, 0.04, spread)
    fa_z = lerp(0.56, 0.24, spread)
    fo_z = lerp(0.22, 0.06, spread)
    fm_z = lerp(0.72, 0.56, spread)
    fi_z = lerp(1.18, 1.04, spread)

    rot("wing_upper_left", ry=-up_y, rz=-up_z)
    rot("wing_upper_right", ry=up_y, rz=up_z)
    rot("wing_forearm_left", ry=-fa_y, rz=fa_z)
    rot("wing_forearm_right", ry=fa_y, rz=-fa_z)
    rot("wing_finger_out_left", rz=fo_z)
    rot("wing_finger_mid_left", rz=fm_z)
    rot("wing_finger_in_left", rz=fi_z)
    rot("wing_finger_out_right", rz=-fo_z)
    rot("wing_finger_mid_right", rz=-fm_z)
    rot("wing_finger_in_right", rz=-fi_z)


def make_elisabeth_root(spread=0.0, walking=False, head_yaw_deg=0.0):
    r = parse_stage3_model("ElisabethModel")
    rf = base_r.find_part(r, "right_forearm")
    if rf is not None and "red_devil_spear" in rf.children:
        del rf.children["red_devil_spear"]

    def rot(name, rx=None, ry=None, rz=None):
        p = base_r.find_part(r, name)
        if p is None:
            return
        if rx is not None: p.rot[0] = rx
        if ry is not None: p.rot[1] = ry
        if rz is not None: p.rot[2] = rz

    rot("right_arm", rx=-0.06, rz=0.14)
    rot("right_forearm", rx=-0.28)
    rot("left_arm", rx=-0.06, rz=-0.14)
    rot("left_forearm", rx=-0.28)
    apply_wing_spread(r, spread)

    if abs(head_yaw_deg) > 1e-3:
        clamped = max(-48.0, min(48.0, head_yaw_deg))
        rot("body", ry=math.radians(clamped * 0.14))
        rot("head", ry=math.radians(clamped * 0.86))

    if walking:
        w = 0.72
        rot("right_leg", rx=w * 0.38)
        rot("left_leg", rx=-w * 0.38)
        rot("right_arm", rx=-0.06 - w * 0.22, rz=0.14)
        rot("left_arm", rx=-0.06 + w * 0.22, rz=-0.14)
        rot("skirt_front_left", rx=-0.11 - w * 0.36)
        rot("skirt_back_upper", rx=0.42)
        rot("skirt_train", rx=0.32)
        rot("hair_back_center", rx=0.32)
        rot("hair_back_inner_r", rx=0.28)
        rot("hair_back_inner_l", rx=0.28)
        rot("hair_back_outer_r", rx=0.24)
        rot("hair_back_outer_l", rx=0.24)
        rot("ribbon_right", rx=0.44)
        rot("ribbon_left", rx=0.44)
    return r


def rasterize_lit(quads, tex_arr, glow_arr, width, height, yaw_deg, pitch_deg, target, scale,
                  bg_top, bg_bot, ambient, sun_dir, sun_col, rim_col, glow_boost=1.0):
    img = np.zeros((height, width, 3), dtype=np.float64)
    gy = np.linspace(0.0, 1.0, height)[:, None]
    for c in range(3):
        img[:, :, c] = bg_top[c] * (1.0 - gy) + bg_bot[c] * gy
    zbuf = np.full((height, width), -1e18, dtype=np.float64)

    center = np.array(target, dtype=np.float64)
    cam_R = base_r.rot_x(math.radians(pitch_deg)) @ base_r.rot_y(math.radians(yaw_deg))
    ld = np.array(sun_dir, dtype=np.float64)
    ld /= np.linalg.norm(ld)
    rd = np.array([0.45, -0.25, 0.85], dtype=np.float64)
    rd /= np.linalg.norm(rd)

    th, tw = tex_arr.shape[:2]
    for wv, (ux, uy, uw, uh), wn in quads:
        cv = (cam_R @ (wv - center).T).T
        cn = cam_R @ wn
        if cn[2] > 0:
            cn = -cn
        sx = cv[:, 0] * scale + width * 0.5
        sy = cv[:, 1] * scale + height * 0.5
        sz = -cv[:, 2]

        min_x = max(0, int(math.floor(sx.min())))
        max_x = min(width - 1, int(math.ceil(sx.max())))
        min_y = max(0, int(math.floor(sy.min())))
        max_y = min(height - 1, int(math.ceil(sy.max())))
        if min_x > max_x or min_y > max_y:
            continue

        ndotl = max(0.0, float(np.dot(-cn, ld)))
        rim = max(0.0, float(np.dot(-cn, rd))) ** 2
        lit = np.array(ambient, dtype=np.float64) + ndotl * np.array(sun_col, dtype=np.float64)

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
            uu = np.clip(a * uvs[i0][0] + b * uvs[i1][0] + c * uvs[i2][0], 0.0, 0.9999)
            vv = np.clip(a * uvs[i0][1] + b * uvs[i1][1] + c * uvs[i2][1], 0.0, 0.9999)
            tx = np.clip((ux + uu * uw).astype(np.int32), 0, tw - 1)
            ty = np.clip((uy + vv * uh).astype(np.int32), 0, th - 1)
            tc = tex_arr[ty, tx]
            vis = vis & (tc[:, :, 3] > 128)
            if not np.any(vis):
                continue

            sub_z = zbuf[by0:by1 + 1, bx0:bx1 + 1]
            sub_img = img[by0:by1 + 1, bx0:bx1 + 1]
            sub_z[vis] = zz[vis]
            col = tc[vis, :3].astype(np.float64) * lit + rim * np.array(rim_col, dtype=np.float64)
            if glow_arr is not None:
                gc = glow_arr[ty[vis], tx[vis]]
                ga = (gc[:, 3:4].astype(np.float64) / 255.0) * glow_boost
                col = np.clip(col + gc[:, :3].astype(np.float64) * ga, 0.0, 255.0)
            sub_img[vis] = np.clip(col, 0.0, 255.0)
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB")


def build_player_ref_quads(x_offset=-20.0):
    """Standard 1.8-block Minecraft Steve/Alex reference silhouette (height=32 px, feet at y=24)."""
    boxes = [
        # (x, y, z, w, h, d, color_idx)
        (-4, -8, -4, 8, 8, 8, 0),    # head
        (-4, 0, -2, 8, 12, 4, 1),    # torso
        (-8, 0, -2, 4, 12, 4, 2),    # right arm
        (4, 0, -2, 4, 12, 4, 2),     # left arm
        (-4, 12, -2, 4, 12, 4, 3),   # right leg
        (0, 12, -2, 4, 12, 4, 3),    # left leg
    ]
    quads = []
    for bx, by, bz, bw, bh, bd, ci in boxes:
        x0, x1 = bx + x_offset, bx + bw + x_offset
        y0, y1 = by, by + bh
        z0, z1 = bz, bz + bd
        uv = (ci * 8, 0, 8, 8)
        faces = [
            ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], uv, (0, -1, 0)),
            ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], uv, (0, 1, 0)),
            ([(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], uv, (-1, 0, 0)),
            ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], uv, (0, 0, -1)),
            ([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], uv, (1, 0, 0)),
            ([(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], uv, (0, 0, 1)),
        ]
        for verts, uvr, nrm in faces:
            quads.append((np.array(verts, dtype=np.float64), uvr, np.array(nrm, dtype=np.float64)))
    return quads


def render_elisabeth_sheet():
    tex = np.array(Image.open(TEX_DIR / "elisabeth.png").convert("RGBA"))
    glow = np.array(Image.open(TEX_DIR / "elisabeth_glow.png").convert("RGBA"))

    uv_issues = []
    q_idle = []
    collect_quads_512(make_elisabeth_root(spread=0.0), np.eye(4), q_idle, uv_issues, 512)
    q_open = []
    collect_quads_512(make_elisabeth_root(spread=1.0), np.eye(4), q_open, uv_issues, 512)
    q_walk = []
    collect_quads_512(make_elisabeth_root(spread=0.14, walking=True, head_yaw_deg=38.0), np.eye(4), q_walk, uv_issues, 512)
    if uv_issues:
        raise AssertionError("Elisabeth UV issues:\n" + "\n".join(uv_issues[:10]))

    pw, ph = 360, 410
    sheet = Image.new("RGB", (pw * 4 + 50, ph * 2 + 124), (12, 9, 18))
    draw = ImageDraw.Draw(sheet)
    title_f = get_font(22)
    label_f = get_font(14)
    draw.text((20, 14), "Queen Elisabeth (2.71m Tall Regal Boss — Multi-Strand Straight Hair, Split Gown, Articulated Dual-Sided Bat Wings)",
              font=title_f, fill=(246, 224, 232))

    panels = [
        ("FRONT (Idle Framing Wings)",  q_idle,   0.0,  4.0, [0.0, 2.0, 1.0],    5.2,  0, 0),
        ("3/4 FRONT (Idle)",            q_idle, -32.0,  8.0, [0.0, 2.0, 1.0],    5.4,  1, 0),
        ("SIDE (Hair/Train/Wings)",     q_idle, -90.0,  4.0, [0.0, 2.0, 2.0],    6.6,  2, 0),
        ("BACK (5 Strands + Bow)",      q_idle, 180.0,  8.0, [0.0, 2.0, 1.0],    5.2,  3, 0),
        ("FACE: Rose + Gold Chain",     q_idle, -16.0,  5.0, [0.0, -14.2, -1.5], 19.5, 0, 1),
        ("FRONT (Wide-Open Wings)",     q_open,   0.0,  4.0, [0.0, 1.0, 1.0],    4.0,  1, 1),
        ("3/4 (Wide-Open Wings)",       q_open, -32.0,  8.0, [0.0, 1.0, 1.0],    4.3,  2, 1),
        ("WALK + HEAD TURN (+38 deg)",  q_walk, -28.0,  6.0, [0.0, 2.0, 2.0],    5.3,  3, 1),
    ]
    for label, qs, yaw, pitch, tgt, sc, col, row in panels:
        panel = rasterize_panel(qs, tex, glow, pw, ph, yaw_deg=yaw, pitch_deg=pitch,
                                target=tgt, scale_override=sc, bg=(26, 20, 34), glow_boost=1.05)
        gx = 10 + col * (pw + 10)
        gy = 56 + row * (ph + 26)
        sheet.paste(panel, (gx, gy))
        draw.text((gx + 8, gy + ph + 3), label, font=label_f, fill=(238, 198, 210))

    save_sheet(sheet, "elisabeth_preview.png")

    # ------------------------------------------------------------------
    # Second Sheet: Player Scale Comparison + Day / Night / Throne Room
    # ------------------------------------------------------------------
    cw, ch = 430, 440
    comp = Image.new("RGB", (cw * 4 + 50, ch + 112), (12, 9, 18))
    cd = ImageDraw.Draw(comp)
    cd.text((20, 14), "Queen Elisabeth — Player Scale Comparison (1.8m vs 2.71m) & Lighting Checks (Day / Night / Throne Room)",
            font=title_f, fill=(246, 224, 232))

    # Panel 0: Side-by-side Player (1.8m) vs Elisabeth Idle (2.71m) with height ruler lines
    ref_tex = np.zeros((16, 64, 4), dtype=np.uint8)
    ref_colors = [(206, 174, 152, 255), (72, 142, 168, 255), (186, 152, 132, 255), (62, 74, 128, 255)]
    for i, rc in enumerate(ref_colors):
        ref_tex[:, i * 8:(i + 1) * 8] = rc
    # Draw player and Elisabeth separately onto same background canvas for exact height parity
    ruler_scale = 4.65
    bg_comp = Image.new("RGB", (cw, ch), (28, 22, 38))
    p_ref_img = rasterize_lit(build_player_ref_quads(x_offset=0.0), ref_tex, None, cw, ch,
                              0.0, 0.0, [30.0, 2.0, 0.0], ruler_scale,
                              (26, 20, 36), (38, 30, 48), [0.55, 0.55, 0.58],
                              [-0.35, -0.5, -0.75], [0.5, 0.5, 0.5], [24, 18, 30], 0.0)
    el_scaled = [(wv * 0.98 + np.array([14.0, 0.48, 0.0]), uv, wn) for (wv, uv, wn) in q_idle]
    p_el_img = rasterize_lit(el_scaled, tex, glow, cw, ch,
                             0.0, 0.0, [0.0, 2.0, 0.0], ruler_scale,
                             (26, 20, 36), (38, 30, 48), [0.50, 0.50, 0.55],
                             [-0.35, -0.5, -0.75], [0.52, 0.48, 0.52], [36, 16, 28], 1.0)
    arr_bg = np.array(bg_comp)
    arr_p = np.array(p_ref_img)
    arr_e = np.array(p_el_img)
    p_mask_img = rasterize_lit(build_player_ref_quads(x_offset=0.0), ref_tex, None, cw, ch,
                               0.0, 0.0, [30.0, 2.0, 0.0], ruler_scale,
                               (0, 255, 0), (0, 255, 0), [1, 1, 1], [0, 0, -1], [0, 0, 0], [0, 0, 0], 0.0)
    e_mask_img = rasterize_lit(el_scaled, tex, None, cw, ch,
                               0.0, 0.0, [0.0, 2.0, 0.0], ruler_scale,
                               (0, 255, 0), (0, 255, 0), [1, 1, 1], [0, 0, -1], [0, 0, 0], [0, 0, 0], 0.0)
    pm = np.any(np.array(p_mask_img) != np.array([0, 255, 0]), axis=2)
    em = np.any(np.array(e_mask_img) != np.array([0, 255, 0]), axis=2)
    arr_bg[:, :, :] = arr_p[:, :, :]
    arr_bg[em] = arr_e[em]
    comp_p0 = Image.fromarray(arr_bg, "RGB")
    d0 = ImageDraw.Draw(comp_p0)
    small_f = get_font(12)
    for blocks, lbl, col_l in ((0.0, "0.0m", (160, 160, 175)), (1.0, "1.0m", (120, 125, 145)),
                               (1.8, "1.8m (Player)", (130, 210, 240)), (2.71, "2.71m (Elisabeth)", (255, 140, 165))):
        wy = 24.0 - blocks * 16.0
        sy = int(round((wy - 2.0) * ruler_scale + ch * 0.5))
        d0.line([(8, sy), (cw - 8, sy)], fill=col_l, width=1)
        d0.text((10, max(2, sy - 15)), lbl, font=small_f, fill=col_l)
    comp.paste(comp_p0, (10, 56))
    cd.text((18, 56 + ch + 4), "PLAYER (1.8m) vs ELISABETH (2.71m)", font=label_f, fill=(238, 198, 210))

    # Panels 1..3: Daylight, Night Moonlight, Throne Room Darkness
    lighting_cases = [
        ("DAYLIGHT (Bright Sun)", q_open, (118, 158, 206), (176, 196, 214),
         [0.64, 0.62, 0.60], [-0.4, -0.6, -0.68], [0.56, 0.52, 0.44], [24, 22, 20], 0.85),
        ("NIGHT (Cool Moonlight)", q_idle, (16, 22, 46), (26, 32, 62),
         [0.34, 0.36, 0.48], [0.3, -0.55, -0.78], [0.28, 0.34, 0.52], [28, 34, 62], 1.15),
        ("THRONE ROOM (Dim + Glow)", q_open, (16, 8, 16), (28, 10, 18),
         [0.26, 0.20, 0.24], [-0.2, -0.35, -0.9], [0.34, 0.16, 0.20], [52, 16, 28], 1.35),
    ]
    for i, (lbl, qs, bgt, bgb, amb, sdir, scol, rcol, gb) in enumerate(lighting_cases, start=1):
        img_l = rasterize_lit(qs, tex, glow, cw, ch, -18.0, 6.0, [0.0, 1.5, 1.0],
                              4.8 if qs is q_open else 5.6, bgt, bgb, amb, sdir, scol, rcol, gb)
        gx = 10 + i * (cw + 10)
        comp.paste(img_l, (gx, 56))
        cd.text((gx + 8, 56 + ch + 4), lbl, font=label_f, fill=(238, 198, 210))

    save_sheet(comp, "elisabeth_comparison_lighting.png")

    # ------------------------------------------------------------------
    # Third Sheet: Red Devil Charge Pose + Giant 3D Red Devil Spear Close-up
    # ------------------------------------------------------------------
    def make_red_devil_root():
        r = parse_stage3_model("ElisabethModel")
        def rot(name, rx=None, ry=None, rz=None):
            p = base_r.find_part(r, name)
            if p is None:
                return
            if rx is not None: p.rot[0] = rx
            if ry is not None: p.rot[1] = ry
            if rz is not None: p.rot[2] = rz
        rot("body", ry=0.22)
        rot("head", ry=-0.18)
        rot("right_arm", rx=-1.92, rz=0.46)
        rot("right_forearm", rx=0.20)
        rot("left_arm", rx=-1.26, rz=-0.22)
        rot("left_forearm", rx=-0.18)
        apply_wing_spread(r, 1.0)
        return r

    rd_root = make_red_devil_root()
    q_rd = []
    collect_quads_512(rd_root, np.eye(4), q_rd, uv_issues, 512)
    spear_only = base_r.find_part(make_red_devil_root(), "red_devil_spear")
    q_spear = []
    collect_quads_512(spear_only, np.eye(4), q_spear, uv_issues, 512)

    rw, rh = 420, 440
    rd_sheet = Image.new("RGB", (rw * 4 + 50, rh + 112), (12, 9, 18))
    rd = ImageDraw.Draw(rd_sheet)
    rd.text((20, 14), "Queen Elisabeth — Red Devil Ultimate Charge Pose & 3D Spear Close-up",
            font=title_f, fill=(255, 200, 212))
    rd_panels = [
        ("RED DEVIL CHARGE — FRONT", q_rd,    0.0,   4.0, [0.0, -2.0, -4.0],  3.65),
        ("RED DEVIL CHARGE — 3/4",   q_rd,  -34.0,   8.0, [0.0, -2.0, -4.0],  3.75),
        ("RED DEVIL CHARGE — SIDE",  q_rd,  -90.0,   4.0, [0.0, -2.0, -6.0],  3.85),
        ("RED DEVIL SPEAR (3D)",     q_spear, -55.0, 18.0, [0.0, 8.0, -10.0], 7.40),
    ]
    for i, (lbl, qs, yaw, pitch, tgt, sc) in enumerate(rd_panels):
        p_img = rasterize_panel(qs, tex, glow, rw, rh, yaw_deg=yaw, pitch_deg=pitch,
                                target=tgt, scale_override=sc, bg=(22, 12, 22), glow_boost=1.25)
        gx = 10 + i * (rw + 10)
        rd_sheet.paste(p_img, (gx, 56))
        rd.text((gx + 8, 56 + rh + 4), lbl, font=label_f, fill=(255, 190, 204))
    save_sheet(rd_sheet, "elisabeth_red_devil_preview.png")


if __name__ == "__main__":
    render_great_door_sheet()
    render_elisabeth_sheet()
