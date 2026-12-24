"""Generate 256x256 entity textures & emissive glow masks (exact UV match to CastleMobsClient.java)
for Dark Knight, Eima, Arcane Tome, Agra, Satarat, Guapal, Abyssal Demon,
plus 4 reward item icons, item models, and 7 spawn egg models.
Run from solarion root with Pillow: python tools/castle_mobs_art.py
"""
from PIL import Image, ImageDraw
from pathlib import Path
import json
import random

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/solarion"
TEX_E = ASSETS / "textures/entity"
TEX_I = ASSETS / "textures/item"
MOD_I = ASSETS / "models/item"
for p in (TEX_E, TEX_I, MOD_I):
    p.mkdir(parents=True, exist_ok=True)


def wjson(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def rgba(h: str, a: int = 255):
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a)


def tint(c, d: int):
    return (max(0, min(255, c[0] + d)), max(0, min(255, c[1] + d)), max(0, min(255, c[2] + d)), c[3])


def rect(px, x0, y0, w, h, col, rng=None, noise=4):
    c = rgba(col) if isinstance(col, str) else col
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            n = rng.randint(-noise, noise) if (rng and noise > 0) else 0
            px[x, y] = tint(c, n)


def box(px, u, v, w, h, d, col, rng=None, noise=5, bevel=8):
    c = rgba(col) if isinstance(col, str) else col
    faces = [
        (u + d, v, w, d, 10),
        (u + d + w, v, w, d, -16),
        (u, v + d, d, h, -4),
        (u + d, v + d, w, h, 4),
        (u + d + w, v + d, d, h, -4),
        (u + 2 * d + w, v + d, w, h, -10),
    ]
    for fx, fy, fw, fh, b in faces:
        for y in range(fh):
            for x in range(fw):
                e = bevel if (bevel and fw >= 3 and fh >= 3 and (x == 0 or y == 0)) else (
                    -bevel if (bevel and fw >= 3 and fh >= 3 and (x == fw - 1 or y == fh - 1)) else 0)
                n = rng.randint(-noise, noise) if (rng and noise > 0) else 0
                px[fx + x, fy + y] = tint(c, b + e + n)


def save_entity(name: str, img: Image.Image, glow: Image.Image):
    img.save(TEX_E / f"{name}.png")
    glow.save(TEX_E / f"{name}_glow.png")
    wjson(MOD_I / f"{name}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})


# ---------------------------------------------------------------------------
# 1. DARK KNIGHT
# ---------------------------------------------------------------------------
def make_dark_knight():
    rng = random.Random(301)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()
    box(px, 0, 0, 8, 8, 8, "#1e1a28", rng)         # Helm
    rect(px, 8, 11, 8, 2, "#09070f")              # Visor slit
    rect(px, 9, 11, 2, 1, "#ff294e"); rect(px, 13, 11, 2, 1, "#ff294e")
    rect(gx, 9, 11, 2, 1, "#ff294e"); rect(gx, 13, 11, 2, 1, "#ff294e")
    box(px, 36, 0, 2, 5, 2, "#3a324a", rng)       # Horns
    box(px, 0, 24, 9, 12, 5, "#241e30", rng)      # Torso
    rect(px, 8, 30, 3, 7, "#b5882a")              # Gold chest emblem
    rect(px, 9, 32, 1, 3, "#e32448"); rect(gx, 9, 32, 1, 3, "#ff294e")
    box(px, 36, 24, 8, 18, 1, "#5c091c", rng)     # Crimson-lined cape
    box(px, 0, 56, 5, 5, 5, "#2d263b", rng)       # Pauldrons
    box(px, 24, 56, 4, 11, 4, "#1e1a28", rng)     # Arms
    box(px, 44, 56, 2, 22, 4, "#383047", rng)     # Obsidian Greatsword
    rect(px, 48, 60, 2, 16, "#a82442"); rect(gx, 48, 60, 2, 16, "#e82246")
    box(px, 60, 56, 6, 2, 2, "#c79a38", rng)      # Gold crossguard
    box(px, 0, 96, 4, 12, 4, "#1a1624", rng)      # Legs
    save_entity("dark_knight", img, gl)


# ---------------------------------------------------------------------------
# 2. EIMA (vampire maid with frills & twin silver daggers)
# ---------------------------------------------------------------------------
def make_eima():
    rng = random.Random(302)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()
    box(px, 0, 0, 8, 8, 8, "#efe2e4", rng, noise=2) # Pale face
    rect(px, 8, 8, 8, 3, "#24192b")                # Hair bangs
    rect(px, 9, 12, 2, 1, "#e6193f"); rect(px, 13, 12, 2, 1, "#e6193f")
    rect(gx, 9, 12, 2, 1, "#ff264e"); rect(gx, 13, 12, 2, 1, "#ff264e")
    box(px, 36, 0, 8, 3, 2, "#f5f2f7", rng, noise=2) # Frilled white headpiece
    box(px, 58, 0, 6, 4, 2, "#a81430", rng)        # Crimson bow
    box(px, 0, 24, 7, 10, 4, "#1a1421", rng)       # Maid bodice
    rect(px, 5, 28, 5, 8, "#f0ecf2")               # White apron front
    rect(px, 7, 29, 1, 2, "#d91a3d")               # Ribbon tie
    box(px, 30, 24, 10, 11, 8, "#181320", rng)     # Dress skirt
    rect(px, 38, 32, 10, 8, "#ede8f0")             # Apron skirt front
    rect(px, 30, 42, 36, 1, "#ede8f0")             # Lace hem
    box(px, 0, 56, 3, 10, 3, "#221a2b", rng)       # Arms
    box(px, 20, 56, 1, 9, 2, "#dceeff", rng, noise=1) # Silver daggers
    rect(gx, 22, 58, 1, 7, "#ff8ca0")
    box(px, 0, 88, 3, 9, 3, "#17121c", rng)        # Legs/boots
    save_entity("eima", img, gl)


# ---------------------------------------------------------------------------
# 3. ARCANE TOME (floating grimoire with glowing runes)
# ---------------------------------------------------------------------------
def make_arcane_tome():
    rng = random.Random(303)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()
    box(px, 0, 0, 4, 10, 3, "#2d1238", rng)        # Spine
    rect(px, 3, 3, 4, 1, "#d9a938"); rect(px, 3, 9, 4, 1, "#d9a938")
    box(px, 20, 0, 2, 10, 8, "#220f2b", rng)       # Leather covers
    rect(px, 20, 8, 8, 1, "#d9a938"); rect(px, 20, 17, 8, 1, "#d9a938")
    rect(px, 23, 11, 2, 4, "#f02652"); rect(gx, 23, 11, 2, 4, "#ff3b60")
    box(px, 44, 0, 1, 9, 7, "#f0e6d2", rng, noise=3) # Parchment pages
    for py in (9, 11, 13, 15):
        rect(px, 45, py, 5, 1, "#7c26d9")
        rect(gx, 46, py, 3, 1, "#b86eff")
    save_entity("arcane_tome", img, gl)


# ---------------------------------------------------------------------------
# 4. AGRA (floating witch with black branch staff & glowing crimson orb)
# ---------------------------------------------------------------------------
def make_agra():
    rng = random.Random(304)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()
    box(px, 0, 0, 8, 8, 8, "#efe6e9", rng, noise=2) # Pale face
    rect(px, 8, 8, 8, 2, "#1c1224")                # Dark hair
    rect(px, 9, 11, 2, 1, "#f2294e"); rect(px, 13, 11, 2, 1, "#f2294e")
    rect(gx, 9, 11, 2, 1, "#ff365c"); rect(gx, 13, 11, 2, 1, "#ff365c")
    box(px, 36, 0, 14, 2, 14, "#1b1024", rng)      # Wide witch hat brim
    box(px, 96, 0, 8, 10, 8, "#22142e", rng)       # Pointed hat crown
    rect(px, 104, 15, 8, 2, "#b5193d")             # Crimson hatband
    rect(px, 107, 15, 2, 2, "#ffe082")             # Gold clasp
    box(px, 0, 32, 8, 11, 5, "#23112b", rng)       # Robe torso
    rect(px, 7, 37, 4, 10, "#8f122d")              # Crimson vest strip
    rect(px, 8, 39, 2, 2, "#ffd97a")
    box(px, 32, 32, 10, 12, 8, "#180c20", rng)     # Layered floating skirt
    rect(px, 32, 50, 36, 1, "#b5193d")             # Crimson hem trim
    box(px, 0, 64, 3, 11, 3, "#26122f", rng)       # Arms
    box(px, 24, 64, 2, 24, 2, "#120c14", rng)      # Black gnarled branch staff
    box(px, 38, 64, 2, 5, 2, "#1a111d", rng)       # Coiling branches
    box(px, 50, 64, 4, 4, 4, "#e6193f", rng, noise=2) # Glowing crimson orb!
    rect(gx, 50, 64, 20, 8, "#ff294e")
    rect(gx, 55, 69, 2, 2, "#ffd8e0")
    save_entity("agra", img, gl)


# ---------------------------------------------------------------------------
# 5. SATARAT (sleek small black cat with glowing yellow eyes)
# ---------------------------------------------------------------------------
def make_satarat():
    rng = random.Random(305)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()
    box(px, 0, 0, 6, 5, 5, "#110e17", rng, noise=3) # Sleek black head
    # Piercing glowing yellow eyes
    rect(px, 6, 6, 1, 2, "#ffe633"); rect(px, 9, 6, 1, 2, "#ffe633")
    rect(gx, 6, 6, 1, 2, "#fff04d"); rect(gx, 9, 6, 1, 2, "#fff04d")
    box(px, 26, 0, 2, 3, 1, "#181320", rng)        # Pointed ears
    box(px, 36, 0, 5, 2, 5, "#a81430", rng)        # Crimson collar
    rect(px, 43, 5, 1, 2, "#ffe066"); rect(gx, 43, 5, 1, 2, "#ffe066") # Golden bell
    box(px, 0, 20, 6, 5, 11, "#0f0c14", rng, noise=3) # Lithe body
    box(px, 40, 20, 2, 6, 2, "#14101a", rng)       # Legs
    box(px, 56, 20, 2, 10, 2, "#0d0a12", rng)      # Tail
    save_entity("satarat", img, gl)


# ---------------------------------------------------------------------------
# 6. GUAPAL (pitch-black Grim Reaper w/ ragged hood & purple-eye scythe)
# ---------------------------------------------------------------------------
def make_guapal():
    rng = random.Random(306)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()
    box(px, 0, 0, 9, 9, 9, "#0c0912", rng, noise=3) # Deep black hood
    rect(px, 9, 10, 9, 7, "#030205")                # Pitch void face inside hood
    rect(px, 11, 13, 2, 1, "#a84bf5"); rect(px, 15, 13, 2, 1, "#a84bf5")
    rect(gx, 11, 13, 2, 1, "#c875ff"); rect(gx, 15, 13, 2, 1, "#c875ff")
    box(px, 40, 0, 7, 6, 7, "#0d0a14", rng)        # Hood peak
    box(px, 0, 32, 9, 13, 6, "#100c17", rng)       # Floating cloak torso
    box(px, 36, 32, 3, 11, 1, "#0b0810", rng)      # Torn cloak strips
    box(px, 48, 32, 4, 13, 1, "#0e0b14", rng)
    box(px, 64, 32, 3, 9, 1, "#0b0810", rng)
    box(px, 0, 64, 4, 12, 4, "#120e1a", rng)       # Arms
    box(px, 24, 64, 2, 32, 2, "#241d30", rng)      # Scythe shaft
    # Scythe collar housing the glowing PURPLE EYE!
    box(px, 36, 64, 4, 5, 3, "#1b1426", rng)
    rect(px, 37, 68, 2, 2, "#bf55ff"); rect(px, 43, 68, 2, 2, "#bf55ff")
    rect(gx, 37, 68, 2, 2, "#d48cff"); rect(gx, 43, 68, 2, 2, "#d48cff")
    # Colossal curved purple-edged reaper blade
    box(px, 56, 64, 1, 16, 5, "#2b1c40", rng)
    rect(px, 57, 69, 5, 2, "#c875ff"); rect(gx, 57, 69, 5, 2, "#d48cff")
    box(px, 76, 64, 1, 10, 3, "#362252", rng)
    rect(gx, 77, 67, 3, 2, "#c875ff")
    save_entity("guapal", img, gl)


# ---------------------------------------------------------------------------
# 7. ABYSSAL DEMON (colossal horned demon w/ veined wings & crimson core)
# ---------------------------------------------------------------------------
def make_abyssal_demon():
    rng = random.Random(307)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()
    box(px, 0, 0, 9, 9, 9, "#240c14", rng)         # Head
    rect(px, 10, 12, 2, 2, "#ff4b2b"); rect(px, 15, 12, 2, 2, "#ff4b2b")
    rect(gx, 10, 12, 2, 2, "#ff5b36"); rect(gx, 15, 12, 2, 2, "#ff5b36")
    box(px, 40, 0, 2, 9, 2, "#5c4a46", rng)        # Curved horns
    box(px, 0, 28, 12, 15, 8, "#290d16", rng)      # Chest torso
    rect(px, 11, 39, 6, 6, "#ff2a1f"); rect(px, 13, 41, 2, 2, "#ffe08a")
    rect(gx, 11, 39, 6, 6, "#ff3b24"); rect(gx, 13, 41, 2, 2, "#ffe699")
    box(px, 44, 28, 10, 6, 6, "#1f0910", rng)      # Pelvis
    box(px, 0, 64, 1, 14, 10, "#3d0b18", rng)      # Bat wings
    box(px, 28, 64, 1, 12, 12, "#2e0813", rng)
    rect(gx, 29, 76, 12, 1, "#c41e2e")
    box(px, 64, 64, 5, 15, 5, "#2b0f18", rng)      # Arms
    box(px, 92, 64, 5, 15, 5, "#220b12", rng)      # Legs
    save_entity("abyssal_demon", img, gl)


# ---------------------------------------------------------------------------
# 8. 4 REWARD ITEM ICONS (24x24 crisp nearest -> 48x48)
# ---------------------------------------------------------------------------
def make_icon(name: str, draw_fn, parent="minecraft:item/handheld"):
    img = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(img))
    img.resize((48, 48), Image.Resampling.NEAREST).save(TEX_I / f"{name}.png")
    wjson(MOD_I / f"{name}.json", {"parent": parent, "textures": {"layer0": f"solarion:item/{name}"}})


def draw_agra_staff(d: ImageDraw.ImageDraw):
    d.line([(4, 21), (15, 9)], fill="#1a111f", width=2)
    d.ellipse([13, 3, 21, 11], fill="#e6193f", outline="#380814")
    d.point((16, 6), fill="#ffd2dc")
    d.arc([12, 2, 22, 12], 40, 260, fill="#1a111f", width=2)


def draw_satarat_bell(d: ImageDraw.ImageDraw):
    d.ellipse([5, 5, 19, 19], fill="#e6b83c", outline="#4a3109")
    d.ellipse([7, 7, 17, 17], fill="#ffe370")
    d.line([(6, 13), (18, 13)], fill="#8a5a18", width=1)
    d.ellipse([10, 14, 14, 18], fill="#1a111f")
    d.polygon([(9, 5), (15, 5), (12, 2)], fill="#b31232", outline="#3d0513")


def draw_guapal_scythe(d: ImageDraw.ImageDraw):
    d.line([(4, 21), (18, 7)], fill="#2b1f38", width=2)
    d.polygon([(14, 5), (21, 5), (22, 12), (18, 9), (14, 8)], fill="#492a6e", outline="#160c24")
    d.line([(16, 6), (21, 6), (21, 11)], fill="#d48cff")
    d.ellipse([12, 6, 16, 10], fill="#bf55ff", outline="#12091c")
    d.point((14, 8), fill="#ffffff")


def draw_demon_sword(d: ImageDraw.ImageDraw):
    d.line([(3, 21), (8, 16)], fill="#3d221e", width=2)
    d.line([(6, 13), (12, 19)], fill="#d4a238", width=2)
    d.polygon([(8, 14), (19, 3), (22, 4), (20, 7), (11, 17)], fill="#3d0d17", outline="#140407")
    d.line([(10, 15), (19, 5)], fill="#ff4526", width=1)


if __name__ == "__main__":
    make_dark_knight()
    make_eima()
    make_arcane_tome()
    make_agra()
    make_satarat()
    make_guapal()
    make_abyssal_demon()
    make_icon("agra_staff", draw_agra_staff)
    make_icon("satarat_bell", draw_satarat_bell, parent="minecraft:item/generated")
    make_icon("guapal_scythe", draw_guapal_scythe)
    make_icon("demon_heart_greatsword", draw_demon_sword)
    print("Generated 7 castle entity textures + glow masks, 4 reward icons, and spawn egg models.")
