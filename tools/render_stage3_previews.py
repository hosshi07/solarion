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


def render_elisabeth_sheet():
    tex = np.array(Image.open(TEX_DIR / "elisabeth.png").convert("RGBA"))
    glow = np.array(Image.open(TEX_DIR / "elisabeth_glow.png").convert("RGBA"))
    uv_issues = []

    def make_root():
        r = parse_stage3_model("ElisabethModel")
        def rot(name, rx=None, ry=None, rz=None):
            p = base_r.find_part(r, name)
            if p is None:
                return
            if rx is not None: p.rot[0] = rx
            if ry is not None: p.rot[1] = ry
            if rz is not None: p.rot[2] = rz
        rot("right_arm", rx=-0.08, rz=0.10)
        rot("right_forearm", rx=-0.22)
        rot("left_arm", rx=-0.08, rz=-0.10)
        rot("left_forearm", rx=-0.22)
        return r

    root = make_root()
    quads = []
    collect_quads_512(root, np.eye(4), quads, uv_issues, 512)
    if uv_issues:
        raise AssertionError("Elisabeth UV issues:\n" + "\n".join(uv_issues[:10]))

    pw, ph = 420, 440
    sheet = Image.new("RGB", (pw * 3 + 40, ph * 2 + 122), (12, 9, 18))
    draw = ImageDraw.Draw(sheet)
    title_f = get_font(22)
    label_f = get_font(15)
    draw.text((20, 14), "Queen Elisabeth (Player Proportions — Straight Hair, No Tiara, Crimson Dress, Bat Wings)",
              font=title_f, fill=(246, 224, 232))

    panels = [
        ("FRONT (Full Silhouette)",    0.0,   4.0, [0.0, 8.0, 2.0],    6.6,  0, 0),
        ("3/4 FRONT",                -34.0,   8.0, [0.0, 8.0, 2.0],    6.8,  1, 0),
        ("SIDE PROFILE (Clearance)", -90.0,   4.0, [0.0, 8.0, 4.0],    8.2,  2, 0),
        ("BACK (Wings & Dress Bow)", 180.0,   8.0, [0.0, 8.0, 2.0],    6.6,  0, 1),
        ("CLOSE-UP: Head + Rose",    -18.0,   6.0, [-0.5, -3.5, -1.0], 21.0, 1, 1),
        ("CLOSE-UP: Dress + Wings",    0.0,   6.0, [0.0, 11.0, 1.5],   11.2, 2, 1),
    ]
    for label, yaw, pitch, tgt, sc, col, row in panels:
        panel = rasterize_panel(quads, tex, glow, pw, ph, yaw_deg=yaw, pitch_deg=pitch,
                                target=tgt, scale_override=sc, bg=(24, 17, 30), glow_boost=1.05)
        gx = 10 + col * (pw + 10)
        gy = 56 + row * (ph + 26)
        sheet.paste(panel, (gx, gy))
        draw.text((gx + 8, gy + ph + 3), label, font=label_f, fill=(238, 198, 210))

    save_sheet(sheet, "elisabeth_preview.png")


if __name__ == "__main__":
    render_great_door_sheet()
    render_elisabeth_sheet()
