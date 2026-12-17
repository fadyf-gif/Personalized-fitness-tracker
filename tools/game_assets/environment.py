"""Environment pieces for the runner: road segment, buildings, street props, signs, finish arch, sky,
pickup glow rings and sparkle particles. Each piece is its own GLB so the game can pool instances."""
import math

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

from gltf import GltfBuilder, png_bytes
from meshlib import Mesh, box, combine, cylinder, lathe, sphere, superquad, sweep, torus, displace, vertex_color_fn, R

FONT = "/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf"
SEG_LEN = 40.0
LANE_W = 2.2
ROAD_HALF = 4.0
rng = np.random.default_rng(21)


def font(size):
    return ImageFont.truetype(FONT, size)


def write_parts(path, parts, name="prop"):
    """parts: list of (Mesh, dict(color, rough, metal, tex(PIL)|None, unlit, emissive, repeat))."""
    b = GltfBuilder()
    prims = []
    for m, spec in parts:
        tex = b.texture(png_bytes(spec["tex"]), spec.get("repeat", True)) if spec.get("tex") is not None else None
        mi = b.material(spec.get("name", name), spec.get("color", (1, 1, 1, 1)), spec.get("metal", 0.0), spec.get("rough", 0.7),
                        spec.get("emissive"), tex, spec.get("unlit", False), spec.get("double", False))
        if tex is not None and m.uv is None:
            m.uv = np.zeros((len(m.pos), 2))
        prims.append((m, mi))
    mesh = b.mesh(name, prims)
    b.node(name, mesh=mesh, root=True)
    return b.write(path)


def box_uv(w, h, d, scale=1.0):
    """Box whose UVs are in metres / scale (for tiling textures)."""
    m = box(w, h, d)
    uv = np.zeros((len(m.pos), 2))
    for i, (p, n) in enumerate(zip(m.pos, m.nrm)):
        if abs(n[0]) > 0.5:
            uv[i] = (p[2], -p[1])
        elif abs(n[2]) > 0.5:
            uv[i] = (p[0], -p[1])
        else:
            uv[i] = (p[0], p[2])
    m.uv = uv / scale
    return m


# --------------------------------------------------------------- textures
def tex_asphalt():
    W = 512
    a = (rng.normal(0, 1, (W, W)) * 10 + 62).clip(0, 255).astype(np.uint8)
    img = Image.fromarray(np.stack([a, a, (a.astype(int) + 6).clip(0, 255).astype(np.uint8)], -1)).filter(ImageFilter.GaussianBlur(0.6))
    return img


def tex_road():
    """One road texture spanning the 8 m road width (u) and 10 m length (v); lane dashes at lane borders."""
    W, H = 512, 640
    img = tex_asphalt().resize((W, H))
    d = ImageDraw.Draw(img)
    px_per_m = W / (2 * ROAD_HALF)
    for xm in (-LANE_W * 1.5, LANE_W * 1.5):  # solid edge lines
        x = (xm + ROAD_HALF) * px_per_m
        d.rectangle((x - 5, 0, x + 5, H), fill=(240, 240, 235))
    for xm in (-LANE_W / 2, LANE_W / 2):  # dashed lane separators
        x = (xm + ROAD_HALF) * px_per_m
        for k in range(2):
            y0 = k * H / 2 + 20
            d.rectangle((x - 4, y0, x + 4, y0 + H / 4), fill=(255, 210, 60))
    # subtle lane tint to make three lanes readable
    for i, xm in enumerate((-LANE_W, 0, LANE_W)):
        x0 = (xm - LANE_W / 2 + ROAD_HALF) * px_per_m + 8; x1 = (xm + LANE_W / 2 + ROAD_HALF) * px_per_m - 8
        over = Image.new("RGBA", img.size, (0, 0, 0, 0)); od = ImageDraw.Draw(over)
        od.rectangle((x0, 0, x1, H), fill=(60, 90, 160, 22) if i == 1 else (0, 0, 0, 0))
        img = Image.alpha_composite(img.convert("RGBA"), over).convert("RGB"); d = ImageDraw.Draw(img)
    return img


def tex_sidewalk():
    W = 256
    img = Image.new("RGB", (W, W), (196, 190, 182)); d = ImageDraw.Draw(img)
    for k in range(0, W, 64):
        d.line((0, k, W, k), fill=(160, 155, 148), width=3); d.line((k, 0, k, W), fill=(160, 155, 148), width=3)
    a = np.asarray(img).astype(int) + rng.normal(0, 6, (W, W, 1)).astype(int)
    return Image.fromarray(a.clip(0, 255).astype(np.uint8))


def tex_grass():
    W = 256
    base = rng.normal(0, 1, (W, W))
    g = np.stack([70 + 12 * base, 150 + 22 * base, 70 + 10 * base], -1).clip(0, 255).astype(np.uint8)
    return Image.fromarray(g).filter(ImageFilter.GaussianBlur(0.8))


def tex_facade(wall, window, frame, lit=0.25, style=0):
    """2 x 2 windows per tile; tile = 4 m x 4 m."""
    W = 256
    img = Image.new("RGB", (W, W), wall); d = ImageDraw.Draw(img)
    for i in range(2):
        for j in range(2):
            x0, y0 = 24 + i * 128, 30 + j * 128
            if style == 1:
                d.rounded_rectangle((x0 - 6, y0 - 6, x0 + 86, y0 + 82), 10, fill=frame)
            c = tuple(int(v) for v in (np.array(window) * (1.4 if rng.random() < lit else 1.0)).clip(0, 255))
            d.rectangle((x0, y0, x0 + 80, y0 + 76), fill=c)
            d.line((x0 + 40, y0, x0 + 40, y0 + 76), fill=frame, width=4)
            d.rectangle((x0 - 4, y0 + 76, x0 + 84, y0 + 84), fill=frame)
    return img


def tex_sign(text, bg, fg, w=512, h=160, icon=None):
    img = Image.new("RGB", (w, h), bg); d = ImageDraw.Draw(img)
    d.rounded_rectangle((6, 6, w - 6, h - 6), 24, outline=fg, width=8)
    f = font(int(h * 0.5))
    tw = d.textlength(text, font=f)
    x = (w - tw) / 2 + (30 if icon else 0)
    d.text((x, h * 0.2), text, font=f, fill=fg)
    if icon == "heart":
        cx, cy, r = x - 55, h * 0.5, 26
        d.ellipse((cx - r, cy - r, cx, cy), fill=fg); d.ellipse((cx - 4, cy - r, cx + r - 4, cy), fill=fg)
        d.polygon([(cx - r, cy - 6), (cx + r - 4, cy - 6), (cx - 2, cy + r + 6)], fill=fg)
    elif icon == "dumbbell":
        cx, cy = x - 60, h * 0.5
        d.rectangle((cx - 30, cy - 5, cx + 30, cy + 5), fill=fg)
        for s in (-1, 1):
            d.rectangle((cx + s * 30 - 8, cy - 24, cx + s * 30 + 8, cy + 24), fill=fg)
    elif icon == "leaf":
        cx, cy = x - 55, h * 0.5
        d.ellipse((cx - 28, cy - 16, cx + 28, cy + 16), fill=fg)
    return img


def tex_finish():
    W, H = 1024, 256
    img = Image.new("RGB", (W, H), (20, 20, 24)); d = ImageDraw.Draw(img)
    s = 32
    for y in range(0, H, s):
        for x in range(0, W, s):
            if ((x // s) + (y // s)) % 2 == 0:
                d.rectangle((x, y, x + s - 1, y + s - 1), fill=(245, 245, 245))
    d.rounded_rectangle((180, 40, W - 180, H - 40), 30, fill=(255, 196, 0))
    f = font(140)
    tw = d.textlength("FINISH", font=f)
    d.text(((W - tw) / 2, 30), "FINISH", font=f, fill=(25, 25, 30))
    return img


def tex_billboard(kind):
    W, H = 512, 256
    img = Image.new("RGB", (W, H)); d = ImageDraw.Draw(img)
    if kind == 0:
        for y in range(H):
            c = (int(40 + 120 * y / H), int(160 + 60 * y / H), int(220 - 80 * y / H)); d.line((0, y, W, y), fill=c)
        d.text((30, 40), "EAT", font=font(70), fill=(255, 255, 255)); d.text((30, 120), "FRESH", font=font(70), fill=(255, 235, 120))
        for k, c in enumerate([(230, 40, 50), (255, 150, 0), (80, 180, 60)]):
            d.ellipse((330 + k * 55, 90, 390 + k * 55, 150), fill=c)
    elif kind == 1:
        for y in range(H):
            c = (int(240 - 60 * y / H), int(80 + 40 * y / H), int(110 + 80 * y / H)); d.line((0, y, W, y), fill=c)
        d.text((30, 40), "MOVE", font=font(80), fill=(255, 255, 255)); d.text((30, 140), "EVERY DAY", font=font(52), fill=(30, 20, 60))
    else:
        for y in range(H):
            c = (int(20 + 30 * y / H), int(30 + 40 * y / H), int(80 + 90 * y / H)); d.line((0, y, W, y), fill=c)
        d.text((30, 30), "JOURNEY", font=font(64), fill=(90, 220, 255)); d.text((30, 110), "TO FITNESS", font=font(64), fill=(255, 255, 255))
    return img


# ----------------------------------------------------------------- pieces
def road_segment(path):
    L = SEG_LEN
    road = Mesh(np.array([[-ROAD_HALF, 0, 0], [ROAD_HALF, 0, 0], [ROAD_HALF, 0, L], [-ROAD_HALF, 0, L]]), np.array([[0, 2, 1], [0, 3, 2]]),
                np.array([[0, 0], [1, 0], [1, L / 10], [0, L / 10]]), nrm=np.tile([0, 1.0, 0], (4, 1)))
    parts = [(road, {"name": "road", "tex": tex_road(), "rough": 0.85})]
    side = []
    for s in (-1, 1):
        curb = box_uv(0.3, 0.18, L).move(s * (ROAD_HALF + 0.15), 0.09, L / 2)
        side.append((curb, {"name": "curb", "color": (0.85, 0.85, 0.88, 1), "rough": 0.6}))
        walk = box_uv(3.2, 0.18, L, 1.0).move(s * (ROAD_HALF + 0.3 + 1.6), 0.09, L / 2)
        side.append((walk, {"name": "sidewalk", "tex": tex_sidewalk(), "rough": 0.8}))
        grass = box_uv(5.0, 0.1, L, 2.0).move(s * (ROAD_HALF + 3.5 + 2.5), 0.05, L / 2)
        side.append((grass, {"name": "grass", "tex": tex_grass(), "rough": 0.95}))
    return write_parts(path, parts + side, "road")


PALETTES = [((246, 196, 170), (70, 110, 160), (255, 255, 255)), ((170, 210, 230), (40, 70, 110), (240, 240, 245)),
            ((250, 230, 160), (80, 120, 170), (120, 90, 60)), ((200, 170, 230), (60, 60, 120), (250, 250, 255)),
            ((180, 220, 180), (50, 90, 120), (240, 250, 240)), ((240, 160, 150), (60, 80, 130), (255, 240, 230))]
SIGNS = [("GYM", (25, 25, 35), (255, 200, 0), "dumbbell"), ("JUICE BAR", (60, 170, 80), (255, 255, 255), "leaf"),
         ("FRESH MARKET", (230, 90, 60), (255, 255, 255), "heart"), ("RUN CLUB", (40, 90, 200), (255, 255, 255), None),
         ("YOGA", (150, 80, 200), (255, 255, 255), "leaf"), ("HEALTHY BITES", (20, 140, 140), (255, 255, 255), "heart")]


def building(path, k):
    wall, window, frame = PALETTES[k % len(PALETTES)]
    w = [9, 11, 8, 12, 10, 9][k]; h = [14, 22, 10, 30, 18, 12][k]; d = 9.0
    body = box_uv(w, h, d, 4.0).move(0, h / 2, 0)
    parts = [(body, {"name": "facade", "tex": tex_facade(wall, window, frame, style=k % 2), "rough": 0.75})]
    roof = box(w + 0.4, 0.5, d + 0.4).move(0, h + 0.25, 0)
    parts.append((roof, {"name": "roof", "color": tuple(np.array(frame) / 255 * 0.7) + (1,), "rough": 0.6}))
    det = []
    if k % 3 == 0:
        det.append(cylinder(1.0, 2.0, 16).move(w * 0.2, h + 0.5, 0))
        det.append(lathe([(1.05, 0), (0.0, 0.8)], 16).move(w * 0.2, h + 2.5, 0))
    for j in range(2):
        det.append(box(1.4, 1.0, 1.4).move(-w * 0.25 + j * 1.8, h + 1.0, -1.5))
    parts.append((combine(det), {"name": "roof_detail", "color": (0.6, 0.62, 0.66, 1), "rough": 0.5, "metal": 0.4}))
    # ground-floor storefront facing the road (+x side of building faces road after placement; sign on +x face)
    awn = box(0.15, 0.6, d * 0.8).apply(R("z", -25)).move(w / 2 + 0.6, 3.2, 0)
    parts.append((awn, {"name": "awning", "color": tuple(np.array(SIGNS[k][1]) / 255) + (1,), "rough": 0.5}))
    sign = box_uv(0.2, 1.3, d * 0.75)
    # map sign texture onto the +x face only
    uv = np.zeros((len(sign.pos), 2))
    for i, (p, n) in enumerate(zip(sign.pos, sign.nrm)):
        uv[i] = (0.5 - p[2] / (d * 0.75), 0.5 - p[1] / 1.3) if n[0] > 0.5 else (0.02, 0.02)
    sign.uv = uv
    sign.move(w / 2 + 0.12, 4.4, 0)
    text, bg, fg, icon = SIGNS[k]
    parts.append((sign, {"name": "sign", "tex": tex_sign(text, bg, fg, icon=icon), "rough": 0.4, "repeat": False,
                         "emissive": (0.25, 0.25, 0.25)}))
    door = box(0.1, 2.4, 1.6).move(w / 2 + 0.03, 1.2, 0)
    glass = box(0.08, 2.0, d * 0.6).move(w / 2 + 0.02, 1.3, 0)
    parts.append((combine([glass]), {"name": "glass", "color": (0.55, 0.75, 0.9, 1), "rough": 0.1, "metal": 0.3}))
    parts.append((door, {"name": "door", "color": (0.25, 0.2, 0.18, 1), "rough": 0.5}))
    return write_parts(path, parts, f"building_{k}")


def tree(path):
    trunk = cylinder(0.18, 2.2, 10, r2=0.12)
    vertex_color_fn(trunk, lambda p, n: np.tile([0.45, 0.3, 0.18], (len(p), 1)))
    canopy = []
    for k, (x, y, z, r) in enumerate([(0, 2.8, 0, 1.3), (0.6, 2.4, 0.3, 0.9), (-0.5, 2.5, -0.3, 0.95), (0.1, 3.5, 0.1, 0.9)]):
        s = sphere(r, 16, 12).move(x, y, z); displace(s, 0.12, 1.5, k, 2); canopy.append(s)
    c = combine(canopy)
    vertex_color_fn(c, lambda p, n: np.c_[0.2 + 0.1 * n[:, 1], 0.5 + 0.15 * n[:, 1], 0.2 + 0.05 * n[:, 1]])
    return write_parts(path, [(trunk, {"name": "bark", "rough": 0.9}), (c, {"name": "leaves", "rough": 0.8})], "tree")


def lamp(path):
    pole = cylinder(0.08, 5.0, 10, r2=0.06).color((0.2, 0.22, 0.26))
    arm = sweep([[0, 4.9, 0], [0.4, 5.2, 0], [1.1, 5.2, 0]], 0.05, 8).color((0.2, 0.22, 0.26))
    head = superquad(0.35, 0.1, 0.2, 0.3, 0.4, 12, 8).move(1.2, 5.12, 0).color((0.2, 0.22, 0.26))
    bulb = superquad(0.3, 0.04, 0.16, 0.3, 0.4, 12, 6).move(1.2, 5.03, 0)
    return write_parts(path, [(combine([pole, arm, head]), {"name": "lamp_metal", "rough": 0.4, "metal": 0.7}),
                              (bulb, {"name": "lamp_bulb", "color": (1, 0.95, 0.8, 1), "emissive": (1.0, 0.9, 0.6)})], "lamp")


def bench(path):
    seat = combine([box(1.8, 0.06, 0.12).move(0, 0.5, z) for z in (-0.18, -0.04, 0.1)] + [box(1.8, 0.12, 0.05).move(0, 0.85, -0.25 + 0.0) for _ in range(1)])
    legs = combine([box(0.08, 0.5, 0.5).move(x, 0.25, -0.05) for x in (-0.75, 0.75)])
    return write_parts(path, [(seat, {"name": "wood", "color": (0.65, 0.42, 0.25, 1), "rough": 0.7}),
                              (legs, {"name": "metal", "color": (0.15, 0.15, 0.17, 1), "rough": 0.4, "metal": 0.8})], "bench")


def planter(path):
    pot = box(1.6, 0.6, 1.0).move(0, 0.3, 0).color((0.75, 0.72, 0.68))
    hedge = superquad(0.75, 0.4, 0.45, 0.5, 0.5, 16, 12).move(0, 0.85, 0)
    displace(hedge, 0.06, 4, 3, 2)
    flowers = combine([sphere(0.07, 6, 4).move(rng.uniform(-0.6, 0.6), rng.uniform(1.05, 1.22), rng.uniform(-0.3, 0.3)).color(c)
                       for c in [(1, 0.4, 0.6), (1, 0.85, 0.2), (1, 1, 1)] * 6])
    vertex_color_fn(hedge, lambda p, n: np.c_[0.18 + 0.08 * n[:, 1], 0.45 + 0.12 * n[:, 1], 0.2 + 0.05 * n[:, 1]])
    return write_parts(path, [(pot, {"name": "stone", "rough": 0.8}), (hedge, {"name": "hedge", "rough": 0.85}),
                              (flowers, {"name": "flowers", "rough": 0.5})], "planter")


def billboard(path, kind):
    post = combine([cylinder(0.15, 6.0, 10).move(x, 0, 0) for x in (-2.2, 2.2)]).color((0.3, 0.32, 0.36))
    board = box_uv(6.0, 3.0, 0.2)
    uv = np.zeros((len(board.pos), 2))
    for i, (p, n) in enumerate(zip(board.pos, board.nrm)):
        uv[i] = (p[0] / 6.0 + 0.5, 0.5 - p[1] / 3.0) if abs(n[2]) > 0.5 else (0.02, 0.02)
    board.uv = uv; board.move(0, 7.4, 0)
    frame = box(6.3, 3.3, 0.15).move(0, 7.4, -0.12).color((0.2, 0.2, 0.22))
    return write_parts(path, [(post, {"name": "post", "rough": 0.5, "metal": 0.6}), (frame, {"name": "frame", "rough": 0.5}),
                              (board, {"name": "board", "tex": tex_billboard(kind), "repeat": False, "emissive": (0.35, 0.35, 0.35), "rough": 0.4})], f"billboard_{kind}")


def finish_arch(path):
    span = 2 * ROAD_HALF + 1.2
    pillars = []
    for s in (-1, 1):
        p = superquad(0.45, 3.4, 0.45, 0.3, 0.3, 16, 10).move(s * span / 2, 3.4, 0)
        pillars.append(p)
    pl = combine(pillars)
    vertex_color_fn(pl, lambda p, n: np.where((np.sin(p[:, 1] * 3) > 0)[:, None], np.array([[1.0, 0.75, 0.0]]), np.array([[0.1, 0.1, 0.12]])))
    banner = box_uv(span, 1.8, 0.3)
    uv = np.zeros((len(banner.pos), 2))
    for i, (p, n) in enumerate(zip(banner.pos, banner.nrm)):
        uv[i] = ((p[0] / span + 0.5) * (1 if n[2] > 0 else -1), 0.5 - p[1] / 1.8) if abs(n[2]) > 0.5 else (0.01, 0.01)
    banner.uv = uv; banner.move(0, 6.4, 0)
    flags = []
    for s in (-1, 1):
        pole = cylinder(0.05, 1.6, 8).move(s * span / 2, 6.8, 0).color((0.8, 0.8, 0.85))
        fl = box(0.9, 0.55, 0.03).move(s * span / 2 + 0.45 * s, 8.05, 0).color((0.2, 0.75, 0.35) if s < 0 else (1.0, 0.3, 0.3))
        flags += [pole, fl]
    line = box(2 * ROAD_HALF, 0.02, 0.6)
    uv2 = np.c_[(line.pos[:, 0] / (2 * ROAD_HALF) + 0.5) * 4, line.pos[:, 2] / 0.6 + 0.5]
    line.uv = uv2
    line.move(0, 0.01, 0)
    return write_parts(path, [(pl, {"name": "arch_pillars", "rough": 0.35}),
                              (banner, {"name": "finish_banner", "tex": tex_finish(), "repeat": True, "emissive": (0.4, 0.4, 0.4), "rough": 0.4}),
                              (combine(flags), {"name": "flags", "rough": 0.5}),
                              (line, {"name": "finish_line", "tex": tex_finish().crop((0, 0, 256, 64)).resize((256, 64)), "rough": 0.6})], "finish_arch")


def sky(path):
    s = sphere(400, 32, 18)
    s.idx = s.idx[:, [0, 2, 1]]  # inward-facing
    s.nrm = -s.nrm
    y = s.pos[:, 1] / 400
    top = np.array([0.25, 0.5, 0.95]); hor = np.array([0.98, 0.84, 0.72]); low = np.array([0.78, 0.86, 0.95])
    col = np.where(y[:, None] > 0, hor + (top - hor) * np.clip(y[:, None] * 2.2, 0, 1) ** 0.8, low)
    s.col = np.c_[col, np.ones(len(col))]
    # distant skyline silhouettes (unlit, slightly blue) ring
    blocks = []
    for k in range(70):
        a = 2 * math.pi * k / 70 + rng.uniform(0, 0.05)
        w = rng.uniform(10, 26); h = rng.uniform(15, 70); r = 300
        b = box(w, h, 6).apply(R("y", -math.degrees(a) + 90)).move(r * math.cos(a), h / 2 - 2, r * math.sin(a))
        blocks.append(b)
    sk = combine(blocks)
    vertex_color_fn(sk, lambda p, n: np.c_[0.55 + 0.0 * p[:, 1], 0.62 + 0.001 * p[:, 1], 0.78 + 0.001 * p[:, 1]])
    ground = Mesh(np.array([[-400, -0.05, -400], [400, -0.05, -400], [400, -0.05, 400], [-400, -0.05, 400]]), np.array([[0, 2, 1], [0, 3, 2]]),
                  nrm=np.tile([0, 1.0, 0], (4, 1))).color((0.45, 0.68, 0.38))
    return write_parts(path, [(s, {"name": "sky", "unlit": True}), (sk, {"name": "skyline", "unlit": True}),
                              (ground, {"name": "far_ground", "rough": 1.0})], "sky")


def glow_ring(path, color):
    ring = torus(0.55, 0.05, 40, 8).scale(1, 0.3, 1)
    disc = lathe([(0.0, 0.0), (0.5, 0.0)], 40)
    return write_parts(path, [(ring, {"name": "ring", "color": tuple(color) + (1,), "emissive": tuple(color), "rough": 0.3}),
                              (disc, {"name": "ring_disc", "color": tuple(np.array(color) * 0.6) + (1,), "emissive": tuple(np.array(color) * 0.5), "rough": 0.4})], "ring")


def sparkle(path, color):
    s = combine([superquad(0.08, 0.08, 0.08, 1.8, 1.8, 8, 6)])
    return write_parts(path, [(s, {"name": "sparkle", "color": tuple(color) + (1,), "emissive": tuple(np.clip(np.array(color) * 1.6, 0, 1)), "rough": 0.2})], "sparkle")


def build_environment(outdir):
    sizes = {}
    sizes["road.glb"] = road_segment(f"{outdir}/road.glb")
    for k in range(6):
        sizes[f"building_{k}.glb"] = building(f"{outdir}/building_{k}.glb", k)
    sizes["tree.glb"] = tree(f"{outdir}/tree.glb")
    sizes["lamp.glb"] = lamp(f"{outdir}/lamp.glb")
    sizes["bench.glb"] = bench(f"{outdir}/bench.glb")
    sizes["planter.glb"] = planter(f"{outdir}/planter.glb")
    for k in range(3):
        sizes[f"billboard_{k}.glb"] = billboard(f"{outdir}/billboard_{k}.glb", k)
    sizes["finish_arch.glb"] = finish_arch(f"{outdir}/finish_arch.glb")
    sizes["sky.glb"] = sky(f"{outdir}/sky.glb")
    sizes["ring_healthy.glb"] = glow_ring(f"{outdir}/ring_healthy.glb", (0.2, 1.0, 0.45))
    sizes["ring_unhealthy.glb"] = glow_ring(f"{outdir}/ring_unhealthy.glb", (1.0, 0.45, 0.2))
    sizes["sparkle_healthy.glb"] = sparkle(f"{outdir}/sparkle_healthy.glb", (0.3, 1.0, 0.5))
    sizes["sparkle_unhealthy.glb"] = sparkle(f"{outdir}/sparkle_unhealthy.glb", (1.0, 0.55, 0.85))
    return sizes
