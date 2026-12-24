"""Parse CastleMobsClient.java directly and render crisp Front / Side / Back
3D textured previews (with additive _glow.png emissive pass) for the 6 reworked
Elisabeth's Castle entity models (excluding Satarat).

Run from solarion root: python tools/render_castle_model_previews.py
"""
from pathlib import Path
import math
import re
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
JAVA_FILE = ROOT / "src/main/java/dev/solarion/CastleMobsClient.java"
TEX_DIR = ROOT / "src/main/resources/assets/solarion/textures/entity"
OUT_DIRS = [
    ROOT / "build/castle_model_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/previews"),
]
for d in OUT_DIRS:
    d.mkdir(parents=True, exist_ok=True)


# ---------------------------------------------------------------------------
# Simple deterministic Java parser for ModelPart hierarchies in CastleMobsClient
# ---------------------------------------------------------------------------
class Box:
    def __init__(self, u, v, x, y, z, w, h, d):
        self.u, self.v = int(u), int(v)
        self.x, self.y, self.z = float(x), float(y), float(z)
        self.w, self.h, self.d = float(w), float(h), float(d)


class Part:
    def __init__(self, name, px=0.0, py=0.0, pz=0.0, rx=0.0, ry=0.0, rz=0.0):
        self.name = name
        self.pos = np.array([px, py, pz], dtype=np.float64)
        self.rot = np.array([rx, ry, rz], dtype=np.float64)
        self.boxes = []
        self.children = {}


def eval_num(expr: str, env: dict) -> float:
    e = expr.strip()
    e = re.sub(r"(\d+(?:\.\d+)?)f\b", r"\1", e)
    e = e.replace("?", " if ").replace(":", " else ")
    # Convert C-style ternary "cond ? a : b" safely for simple numeric ternaries
    return _eval_ternary(expr.strip(), env)


def _eval_ternary(expr: str, env: dict) -> float:
    e = re.sub(r"(\d+(?:\.\d+)?)f\b", r"\1", expr.strip())
    if "?" in e and ":" in e:
        # Handle single ternary (no nested)
        depth = 0
        q_idx = c_idx = -1
        for i, ch in enumerate(e):
            if ch == "(":
                depth += 1
            elif ch == ")":
                depth -= 1
            elif ch == "?" and depth == 0 and q_idx == -1:
                q_idx = i
            elif ch == ":" and depth == 0 and q_idx != -1:
                c_idx = i
                break
        if q_idx != -1 and c_idx != -1:
            cond = eval(e[:q_idx], {"__builtins__": {}}, env)
            return _eval_ternary(e[q_idx + 1:c_idx] if cond else e[c_idx + 1:], env)
    return float(eval(e, {"__builtins__": {}}, env))


def eval_str(expr: str, env: dict) -> str:
    e = expr.strip()
    if "?" in e and ":" in e:
        q_idx = e.index("?")
        c_idx = e.index(":")
        cond = eval(e[:q_idx], {"__builtins__": {}}, env)
        return eval_str(e[q_idx + 1:c_idx] if cond else e[c_idx + 1:], env)
    return str(eval(e, {"__builtins__": {}}, env))


def split_args(s: str):
    args, buf, depth, in_str = [], [], 0, False
    for ch in s:
        if ch == '"':
            in_str = not in_str
        elif not in_str:
            if ch == "(":
                depth += 1
            elif ch == ")":
                depth -= 1
            elif ch == "," and depth == 0:
                args.append("".join(buf).strip())
                buf = []
                continue
        buf.append(ch)
    if "".join(buf).strip():
        args.append("".join(buf).strip())
    return args


def find_matching_paren(text: str, open_idx: int) -> int:
    depth = 0
    in_str = False
    for i in range(open_idx, len(text)):
        ch = text[i]
        if ch == '"':
            in_str = not in_str
        elif not in_str:
            if ch == "(":
                depth += 1
            elif ch == ")":
                depth -= 1
                if depth == 0:
                    return i
    raise ValueError(f"Unmatched paren at {open_idx}")


def extract_method_body(src: str, class_name: str) -> str:
    m = re.search(rf"static final class {class_name}\b", src)
    if not m:
        raise ValueError(f"Class {class_name} not found")
    ctor = re.search(rf"\b{class_name}\(\)\s*\{{", src[m.start():])
    start = m.start() + ctor.end()
    depth = 1
    i = start
    while i < len(src) and depth > 0:
        if src[i] == "{":
            depth += 1
        elif src[i] == "}":
            depth -= 1
        i += 1
    return src[start:i - 1]


def parse_cube_list(expr: str, env: dict):
    boxes = []
    # Find each texOffs(u, v).addBox(x, y, z, w, h, d)
    pos = 0
    while True:
        tm = re.search(r"\.texOffs\s*\(", expr[pos:])
        if not tm:
            break
        o1 = pos + tm.end() - 1
        c1 = find_matching_paren(expr, o1)
        uv_args = split_args(expr[o1 + 1:c1])
        u = int(round(eval_num(uv_args[0], env)))
        v = int(round(eval_num(uv_args[1], env)))
        am = re.match(r"\s*\.addBox\s*\(", expr[c1 + 1:])
        if not am:
            pos = c1 + 1
            continue
        o2 = c1 + 1 + am.end() - 1
        c2 = find_matching_paren(expr, o2)
        b_args = split_args(expr[o2 + 1:c2])
        vals = [eval_num(a, env) for a in b_args[:6]]
        boxes.append(Box(u, v, *vals))
        pos = c2 + 1
    return boxes


def parse_pose(expr: str, env: dict):
    expr = expr.strip()
    if expr == "PartPose.ZERO":
        return (0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
    m = re.match(r"PartPose\.(offsetAndRotation|offset)\s*\(", expr)
    if not m:
        raise ValueError(f"Unsupported PartPose: {expr}")
    kind = m.group(1)
    o = m.end() - 1
    c = find_matching_paren(expr, o)
    args = [eval_num(a, env) for a in split_args(expr[o + 1:c])]
    if kind == "offset":
        return (args[0], args[1], args[2], 0.0, 0.0, 0.0)
    return tuple(args[:6])


def parse_statements(block: str, var_map: dict, env: dict):
    """Walk Java statements inside a model constructor, expanding simple for (int s : {-1, 1}) and if (s < 0)."""
    i = 0
    n = len(block)
    while i < n:
        # Skip whitespace and comments
        while i < n and block[i].isspace():
            i += 1
        if i >= n:
            break
        if block.startswith("//", i):
            nl = block.find("\n", i)
            i = n if nl == -1 else nl + 1
            continue

        # Handle for (int s : new int[]{-1, 1}) { ... }
        fm = re.match(r"for\s*\(\s*int\s+(\w+)\s*:\s*new\s+int\[\]\s*\{([^}]+)\}\s*\)\s*\{", block[i:])
        if fm:
            vname = fm.group(1)
            vals = [int(x.strip()) for x in fm.group(2).split(",")]
            bstart = i + fm.end()
            depth = 1
            j = bstart
            while j < n and depth > 0:
                if block[j] == "{":
                    depth += 1
                elif block[j] == "}":
                    depth -= 1
                j += 1
            inner = block[bstart:j - 1]
            for val in vals:
                sub_env = dict(env)
                sub_env[vname] = val
                parse_statements(inner, dict(var_map), sub_env)
            i = j
            continue

        # Handle if (cond) { ... } else { ... }
        im = re.match(r"if\s*\(([^)]+)\)\s*\{", block[i:])
        if im:
            cond = bool(eval(im.group(1), {"__builtins__": {}}, env))
            bstart = i + im.end()
            depth = 1
            j = bstart
            while j < n and depth > 0:
                if block[j] == "{":
                    depth += 1
                elif block[j] == "}":
                    depth -= 1
                j += 1
            then_body = block[bstart:j - 1]
            else_body = ""
            em = re.match(r"\s*else\s*\{", block[j:])
            if em:
                estart = j + em.end()
                depth = 1
                k = estart
                while k < n and depth > 0:
                    if block[k] == "{":
                        depth += 1
                    elif block[k] == "}":
                        depth -= 1
                    k += 1
                else_body = block[estart:k - 1]
                j = k
            parse_statements(then_body if cond else else_body, var_map, env)
            i = j
            continue

        # Read until semicolon at depth 0
        semi = i
        depth = 0
        in_str = False
        while semi < n:
            ch = block[semi]
            if ch == '"':
                in_str = not in_str
            elif not in_str:
                if ch == "(":
                    depth += 1
                elif ch == ")":
                    depth -= 1
                elif ch == ";" and depth == 0:
                    break
            semi += 1
        stmt = block[i:semi].strip()
        i = semi + 1
        if not stmt:
            continue

        # String side = ...
        sm = re.match(r"String\s+(\w+)\s*=\s*(.+)$", stmt, re.S)
        if sm:
            env[sm.group(1)] = eval_str(sm.group(2), env)
            continue

        # tatterPart(bodyDef, "name", u, v, w, h, x, y, z, xRot, zRot)
        tpm = re.match(r"tatterPart\s*\(", stmt)
        if tpm:
            o = tpm.end() - 1
            c = find_matching_paren(stmt, o)
            args = split_args(stmt[o + 1:c])
            parent = var_map[args[0]]
            name = eval_str(args[1], env)
            u, v, w, h = [int(round(eval_num(a, env))) for a in args[2:6]]
            px, py, pz, xr, zr = [eval_num(a, env) for a in args[6:11]]
            child = Part(name, px, py, pz, xr, 0.0, zr)
            child.boxes.append(Box(u, v, -w * 0.5, 0.0, -0.5, w, h, 1))
            parent.children[name] = child
            continue

        # [var lhs =] parent.addOrReplaceChild(name, cubes, pose)
        am = re.match(r"(?:var\s+(\w+)\s*=\s*)?(\w+)\.addOrReplaceChild\s*\(", stmt, re.S)
        if am:
            lhs = am.group(1)
            parent_name = am.group(2)
            if parent_name not in var_map:
                continue
            o = am.end() - 1
            c = find_matching_paren(stmt, o)
            args = split_args(stmt[o + 1:c])
            cname = eval_str(args[0], env)
            boxes = parse_cube_list(args[1], env)
            pose = parse_pose(args[2], env)
            child = Part(cname, *pose)
            child.boxes.extend(boxes)
            var_map[parent_name].children[cname] = child
            if lhs:
                var_map[lhs] = child
            continue


def parse_model(class_name: str) -> Part:
    src = JAVA_FILE.read_text(encoding="utf-8")
    body = extract_method_body(src, class_name)
    root = Part("root")
    var_map = {"base": root}
    parse_statements(body, var_map, {})
    return root


# ---------------------------------------------------------------------------
# Transform & exact Mojang Z-buffered textured box renderer (NumPy)
# ---------------------------------------------------------------------------
def rot_x(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def rot_y(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)


def rot_z(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def make_mat(pos, rot):
    m = np.eye(4, dtype=np.float64)
    m[:3, :3] = rot_z(rot[2]) @ rot_y(rot[1]) @ rot_x(rot[0])
    m[:3, 3] = pos
    return m


def collect_quads(part: Part, parent_mat: np.ndarray, quads: list, uv_issues: list):
    mat = parent_mat @ make_mat(part.pos, part.rot)
    R = mat[:3, :3]
    T = mat[:3, 3]
    for b in part.boxes:
        w, h, d = int(round(b.w)), int(round(b.h)), int(round(b.d))
        if b.u < 0 or b.v < 0 or b.u + 2 * d + 2 * w > 256 or b.v + d + h > 256:
            uv_issues.append(f"{part.name}: UV ({b.u},{b.v}) size ({w},{h},{d}) out of bounds!")
        x0, y0, z0 = b.x, b.y, b.z
        x1, y1, z1 = b.x + b.w, b.y + b.h, b.z + b.d
        u, v = b.u, b.v
        # Exact Mojang face mapping matching heretic_elder_art & castle_mobs_art
        faces = [
            # (4 vertices in local space, uv rect (ux, uy, uw, uh), local normal)
            ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (u + d, v, w, d), (0, -1, 0)),              # UP (-Y)
            ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (u + d + w, v, w, d), (0, 1, 0)),           # DOWN (+Y)
            ([(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], (u, v + d, d, h), (-1, 0, 0)),              # WEST (-X)
            ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], (u + d, v + d, w, h), (0, 0, -1)),          # NORTH (-Z front)
            ([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], (u + d + w, v + d, d, h), (1, 0, 0)),       # EAST (+X)
            ([(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], (u + 2 * d + w, v + d, w, h), (0, 0, 1)),   # SOUTH (+Z back)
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
        collect_quads(ch, mat, quads, uv_issues)


def find_part(part: Part, name: str):
    if part.name == name:
        return part
    for ch in part.children.values():
        res = find_part(ch, name)
        if res is not None:
            return res
    return None


def apply_showcase_pose(model_name: str, root: Part):
    """Apply subtle neutral showcase idle pose mirroring setupAnim so all features shine."""
    def rot(name, rx=None, ry=None, rz=None):
        p = find_part(root, name)
        if not p:
            return
        if rx is not None:
            p.rot[0] = rx
        if ry is not None:
            p.rot[1] = ry
        if rz is not None:
            p.rot[2] = rz

    if model_name == "dark_knight":
        rot("right_arm", rx=-0.32, rz=0.06)
        rot("right_forearm", rx=-0.22)
        rot("left_arm", rx=-0.12, rz=-0.08)
        rot("left_forearm", rx=-0.30)
    elif model_name == "eima":
        rot("right_arm", rx=-0.30, rz=0.08)
        rot("right_forearm", rx=-0.24)
        rot("left_arm", rx=-0.30, rz=-0.08)
        rot("left_forearm", rx=-0.24)
    elif model_name == "arcane_tome":
        rot("book", rx=0.22, ry=0.14)
        rot("left_cover", ry=-0.95)
        rot("right_cover", ry=0.95)
        rot("left_page", ry=-0.62)
        rot("right_page", ry=0.62)
        rot("mid_page", ry=-0.10)
    elif model_name == "agra":
        rot("right_arm", rx=-0.46, rz=0.18)
        rot("right_forearm", rx=-0.18)
        rot("left_arm", rx=-0.22, rz=-0.10)
        rot("left_forearm", rx=-0.28)
    elif model_name == "guapal":
        rot("body", rx=0.10)
        rot("head", rx=-0.06)
        rot("right_arm", rx=-0.26, rz=0.10)
        rot("right_forearm", rx=-0.22)
        rot("left_arm", rx=-0.18, rz=-0.10)
        rot("left_forearm", rx=-0.28)
    elif model_name == "abyssal_demon":
        rot("jaw", rx=0.22)
        rot("right_arm", rx=-0.22, rz=0.10)
        rot("right_forearm", rx=-0.26)
        rot("left_arm", rx=-0.22, rz=-0.10)
        rot("left_forearm", rx=-0.26)
        rot("left_wing", ry=1.08)
        rot("right_wing", ry=-1.08)
        rot("left_wing_tip", ry=-0.28)
        rot("right_wing_tip", ry=0.28)


def render_view(quads, tex_arr, glow_arr, cam_yaw_deg: float, cam_pitch_deg: float,
                bounds_min, bounds_max, out_w=460, out_h=520) -> Image.Image:
    # Supersample 2x for crisp edges
    W, H = out_w * 2, out_h * 2
    img = np.zeros((H, W, 4), dtype=np.float32)
    # Subtle dark Gothic studio gradient background
    ys = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    img[:, :, 0] = 18.0 + 18.0 * ys
    img[:, :, 1] = 15.0 + 12.0 * ys
    img[:, :, 2] = 28.0 + 20.0 * ys
    img[:, :, 3] = 255.0

    zbuf = np.full((H, W), 1e9, dtype=np.float64)

    # Convert MC coords (Y down, -Z front) to view coords (Y up, +Z toward viewer)
    # First rotate model around vertical Y axis (yaw=0 -> looking at -Z front)
    cy = math.radians(cam_yaw_deg)
    cp = math.radians(cam_pitch_deg)
    R_cam = rot_x(cp) @ rot_y(cy)
    # Center vertically around model bounds
    center = (bounds_min + bounds_max) * 0.5
    extent = bounds_max - bounds_min
    # Use a generous uniform framing scale from the full bounding box diagonal in X/Z/Y
    span_h = max(extent[1], 14.0) * 1.18
    span_w = max(extent[0], extent[2], 14.0) * 1.18
    scale = min(H / span_h, W / span_w) * 0.90

    # Two studio lights (key top-front-right + cool rim back-left) in view space
    light1 = np.array([0.42, -0.55, -0.72], dtype=np.float64)
    light1 /= np.linalg.norm(light1)
    light2 = np.array([-0.55, -0.25, 0.78], dtype=np.float64)
    light2 /= np.linalg.norm(light2)

    # Draw subtle ground plane reference line at y = 24
    gy_screen = H * 0.5 + (24.0 - center[1]) * scale
    if 0 <= int(gy_screen) < H:
        gyi = int(gy_screen)
        img[max(0, gyi - 1):min(H, gyi + 2), int(W * 0.12):int(W * 0.88), :3] = (62, 52, 82)

    # Rasterize every quad as 2 triangles (nearest-neighbor pixel-art faithful!)
    for wv, (ux, uy, uw, uh), wn in quads:
        pv = np.array([(R_cam @ (p - center)) for p in wv], dtype=np.float64)
        # Screen X = +pv.x, Screen Y = +pv.y (MC Y is down!), Depth = +pv.z (smaller z = closer to -Z camera!)
        sx = pv[:, 0] * scale + W * 0.5
        sy = pv[:, 1] * scale + H * 0.5
        sz = pv[:, 2]

        # Back-face culling? Skip so thin 1px double-sided/cutout elements stay solid
        vn = R_cam @ wn
        # Flip normal toward camera if needed for shading two-sided thin blades/membranes
        if vn[2] > 0:
            vn = -vn
        nd1 = max(0.0, float(np.dot(vn, light1)))
        nd2 = max(0.0, float(np.dot(vn, light2)))
        shade = min(1.18, 0.52 + 0.52 * nd1 + 0.18 * nd2)

        uv_corners = np.array([
            [ux, uy],
            [ux + uw, uy],
            [ux + uw, uy + uh],
            [ux, uy + uh],
        ], dtype=np.float64)

        for tri in ((0, 1, 2), (0, 2, 3)):
            x0, x1, x2 = sx[tri[0]], sx[tri[1]], sx[tri[2]]
            y0, y1, y2 = sy[tri[0]], sy[tri[1]], sy[tri[2]]
            z0, z1, z2 = sz[tri[0]], sz[tri[1]], sz[tri[2]]
            u0, u1, u2 = uv_corners[tri[0], 0], uv_corners[tri[1], 0], uv_corners[tri[2], 0]
            v0, v1, v2 = uv_corners[tri[0], 1], uv_corners[tri[1], 1], uv_corners[tri[2], 1]

            minx = max(0, int(math.floor(min(x0, x1, x2))))
            maxx = min(W - 1, int(math.ceil(max(x0, x1, x2))))
            miny = max(0, int(math.floor(min(y0, y1, y2))))
            maxy = min(H - 1, int(math.ceil(max(y0, y1, y2))))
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
            tu = np.clip((w0 * u0 + w1 * u1 + w2 * u2).astype(np.int32), ux, min(255, ux + uw - 1))
            tv = np.clip((w0 * v0 + w1 * v1 + w2 * v2).astype(np.int32), uy, min(255, uy + uh - 1))

            tex_c = tex_arr[tv, tu]
            glow_c = glow_arr[tv, tu]
            opaque = tex_c[:, :, 3] >= 128
            sub_z = zbuf[miny:maxy + 1, minx:maxx + 1]
            mask = inside & opaque & (z < sub_z)
            if not np.any(mask):
                continue

            sub_z[mask] = z[mask]
            sub_img = img[miny:maxy + 1, minx:maxx + 1]
            lit = tex_c[:, :, :3].astype(np.float32) * shade
            # Additive emissive glow layer (matching EyesLayer!)
            ga = (glow_c[:, :, 3:4].astype(np.float32) / 255.0)
            em = glow_c[:, :, :3].astype(np.float32) * ga * 1.15
            sub_img[mask, :3] = np.clip(np.maximum(lit[mask], glow_c[mask, :3].astype(np.float32) * ga[mask]) + em[mask] * 0.25, 0, 255)

    out = Image.fromarray(img.astype(np.uint8), "RGBA").resize((out_w, out_h), Image.Resampling.LANCZOS)
    return out


def render_model_sheet(name: str, class_name: str, display_title: str):
    root = parse_model(class_name)
    apply_showcase_pose(name, root)
    quads, uv_issues = [], []
    collect_quads(root, np.eye(4), quads, uv_issues)
    if uv_issues:
        print(f"[UV WARNING] {name}:")
        for msg in uv_issues:
            print("  -", msg)

    pts = np.concatenate([q[0] for q in quads], axis=0)
    bmin = pts.min(axis=0)
    bmax = pts.max(axis=0)
    # Anchor ground slightly if model is grounded
    if name in ("dark_knight", "eima", "abyssal_demon"):
        bmax[1] = max(bmax[1], 24.5)

    tex_arr = np.array(Image.open(TEX_DIR / f"{name}.png").convert("RGBA"))
    glow_arr = np.array(Image.open(TEX_DIR / f"{name}_glow.png").convert("RGBA"))

    # FRONT (0°), SIDE (-90° = right weapon profile so greatsword / staff / scythe shine!), BACK (180°)
    v_front = render_view(quads, tex_arr, glow_arr, 0.0, 6.0, bmin, bmax)
    v_side = render_view(quads, tex_arr, glow_arr, -90.0, 6.0, bmin, bmax)
    v_back = render_view(quads, tex_arr, glow_arr, 180.0, 6.0, bmin, bmax)

    sheet = Image.new("RGBA", (1440, 600), (14, 11, 22, 255))
    sheet.paste(v_front, (20, 64))
    sheet.paste(v_side, (490, 64))
    sheet.paste(v_back, (960, 64))

    draw = ImageDraw.Draw(sheet)
    try:
        font_lg = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 26)
        font_sm = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 18)
    except Exception:
        font_lg = ImageFont.load_default()
        font_sm = ImageFont.load_default()

    draw.text((24, 18), f"{display_title}  ({len(quads) // 6} boxes)", fill=(242, 234, 250), font=font_lg)
    for x, lbl in ((20, "FRONT (-Z)"), (490, "SIDE (Right / Weapon Profile)"), (960, "BACK (+Z)")):
        draw.rectangle([x, 64, x + 460, 584], outline=(84, 62, 108), width=2)
        draw.text((x + 12, 72), lbl, fill=(214, 198, 235), font=font_sm)

    out_name = f"{name}_preview.png"
    for d in OUT_DIRS:
        sheet.save(d / out_name)
    print(f"Rendered {out_name} ({len(quads) // 6} boxes, bounds Y={bmin[1]:.1f}..{bmax[1]:.1f})")


if __name__ == "__main__":
    targets = [
        ("dark_knight", "DarkKnightModel", "Dark Knight"),
        ("eima", "EimaModel", "Eima (Vampire Maid)"),
        ("arcane_tome", "ArcaneTomeModel", "Arcane Tome"),
        ("agra", "AgraModel", "Agra (Gothic Witch)"),
        ("guapal", "GuapalModel", "Guapal (Grim Reaper)"),
        ("abyssal_demon", "AbyssalDemonModel", "Abyssal Demon"),
    ]
    for name, cls, title in targets:
        render_model_sheet(name, cls, title)
    print("Done rendering all 6 Front/Side/Back previews.")
