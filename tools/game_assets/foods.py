"""30 procedural food models (15 healthy, 15 unhealthy). Each returns a list of parts:
(Mesh, material dict). Units: metres, Y up; models are normalised to ~0.6 m in the build step."""
import math

import numpy as np

from meshlib import (Mesh, box, combine, cylinder, displace, extrude, lathe, sphere, superquad, sweep, torus,
                     vertex_color_fn, R, T)

rng = np.random.default_rng(7)


def mat(color, rough=0.55, metal=0.0, name="food", emissive=None):
    return {"color": color, "rough": rough, "metal": metal, "name": name, "emissive": emissive}


def mix(a, b, t):
    a, b = np.asarray(a, float), np.asarray(b, float)
    t = np.clip(np.asarray(t, float), 0, 1)[..., None]
    return a * (1 - t) + b * t


def leaf(length=0.18, width=0.08, color=(0.25, 0.62, 0.2)):
    n = 9
    s = np.linspace(0, 1, n)
    prof = np.sin(np.pi * s) * width / 2
    pts, idx = [], []
    for i, (t, w) in enumerate(zip(s, prof)):
        bend = 0.25 * length * t * t
        pts += [[-w, bend, t * length], [0, bend + 0.012 * math.sin(math.pi * t), t * length], [w, bend, t * length]]
    for i in range(n - 1):
        a = i * 3
        for k in range(2):
            idx += [[a + k, a + k + 3, a + k + 1], [a + k + 1, a + k + 3, a + k + 4]]
    m = Mesh(np.array(pts), np.array(idx))
    back = Mesh(np.array(pts) - [0, 0.002, 0], np.array(idx)[:, [0, 2, 1]])
    return combine([m, back]).color(color)


# =============================================================== HEALTHY (15)
def apple():
    t = np.linspace(0, 1, 22)
    prof = [(0.001, 0.04)] + [(0.30 * math.sin(math.pi * u) ** 0.55 * (0.82 + 0.22 * u) * (1 - 0.1 * u ** 6), 0.03 + 0.5 * u) for u in t[1:-1]] + [(0.001, 0.5)]
    body = lathe(prof, 36)
    rr = body.pos[:, 0] ** 2 + body.pos[:, 2] ** 2
    body.pos[:, 1] -= 0.07 * np.exp(-rr / 0.006) * (body.pos[:, 1] > 0.3)  # top dimple
    body.pos[:, 1] += 0.03 * np.exp(-rr / 0.004) * (body.pos[:, 1] < 0.2)  # bottom dimple
    body.recalc()
    vertex_color_fn(body, lambda p, n: mix((0.85, 0.08, 0.1), (0.98, 0.72, 0.18), (0.5 + 0.5 * np.sin(np.arctan2(p[:, 2], p[:, 0]) * 3 + p[:, 1] * 9)) * 0.35 + 0.15 * (p[:, 1] < 0.2)))
    stem = sweep([[0, 0.42, 0], [0.01, 0.52, 0], [0.04, 0.6, 0]], 0.014, 8).color((0.35, 0.2, 0.08))
    lf = leaf(0.16, 0.08).apply(R("y", 40) @ R("x", -25)).move(0.03, 0.56, 0)
    return [(body, mat((1, 1, 1), 0.28, name="apple_skin")), (stem, mat((1, 1, 1), 0.8)), (lf, mat((1, 1, 1), 0.5))]


def banana():
    path = [[0.32 * math.cos(a), 0.32 * math.sin(a), 0] for a in np.radians(np.linspace(200, 340, 24))]
    path = np.array(path) + [0, 0.42, 0]
    r = 0.07 * np.sin(np.linspace(0.12, math.pi - 0.12, 24)) ** 0.6
    b = sweep(path, r, 6, cap=True)
    vertex_color_fn(b, lambda p, n: mix((1.0, 0.86, 0.22), (0.55, 0.45, 0.12), np.clip((np.abs(p[:, 0]) - 0.24) * 9, 0, 1)))
    tip = sphere(0.02).move(*path[-1]).color((0.25, 0.18, 0.08))
    stem = sweep([path[0], path[0] + [-0.03, 0.05, 0], path[0] + [-0.05, 0.08, 0]], 0.022, 6).color((0.4, 0.35, 0.12))
    return [(b, mat((1, 1, 1), 0.45, name="banana")), (combine([tip, stem]), mat((1, 1, 1), 0.8))]


def orange():
    body = sphere(0.27, 40, 28)
    displace(body, 0.004, 28, 3, 1)
    vertex_color_fn(body, lambda p, n: mix((1.0, 0.5, 0.05), (1.0, 0.62, 0.15), 0.5 + 0.5 * np.sin(p[:, 1] * 20)))
    body.move(0, 0.27, 0)
    navel = sphere(0.022).scale(1, 0.4, 1).move(0, 0.535, 0).color((0.45, 0.4, 0.1))
    lf = leaf(0.15, 0.07).apply(R("y", -30) @ R("x", -20)).move(0.0, 0.54, 0.0)
    return [(body, mat((1, 1, 1), 0.55, name="orange_peel")), (combine([navel]), mat((1, 1, 1), 0.8)), (lf, mat((1, 1, 1), 0.45))]


def avocado():
    t = np.linspace(0, 1, 26)
    prof = [(0.001, 0)] + [(0.26 * math.sin(math.pi * u) ** 0.9 * (1.15 - 0.55 * u), 0.62 * u) for u in t[1:-1]] + [(0.001, 0.62)]
    half = lathe(prof, 40, start_deg=0, sweep_deg=180)  # skin dome on the -z side, open face at z = 0
    vertex_color_fn(half, lambda p, n: mix((0.13, 0.28, 0.07), (0.2, 0.36, 0.1), p[:, 1]))
    # cut face: flat ellipse-ish disc with flesh gradient
    face_pts = []
    for u in t[1:-1]:
        face_pts.append(0.26 * math.sin(math.pi * u) ** 0.9 * (1.15 - 0.55 * u) * 0.96)
    ys = 0.62 * t[1:-1]
    pts, idx, cols = [[0, 0.24, 0.0]], [], [[0.95, 0.88, 0.45, 1]]
    for k, (r, y) in enumerate(zip(face_pts, ys)):
        pts += [[-r, y, 0.0], [r, y, 0.0]]
        d = 1.0
        cols += [list(mix((0.98, 0.9, 0.5), (0.55, 0.75, 0.2), 0.9)) + [1]] * 2
    n = len(face_pts)
    outline = [1 + 2 * k for k in range(n)] + [2 + 2 * k for k in reversed(range(n))]
    for i in range(len(outline)):
        idx.append([0, outline[(i + 1) % len(outline)], outline[i]])
    face = Mesh(np.array(pts) + [0, 0, 0.001], np.array(idx), col=np.array(cols), nrm=np.tile([0, 0, 1.0], (len(pts), 1)))
    pit = sphere(0.1, 24, 16).scale(1, 1.05, 0.7).move(0, 0.22, 0.02)
    vertex_color_fn(pit, lambda p, n: mix((0.45, 0.25, 0.1), (0.62, 0.38, 0.18), 0.5 + 0.5 * n[:, 1]))
    parts = [(half, mat((1, 1, 1), 0.7, name="avocado_skin")), (face, mat((1, 1, 1), 0.5, name="avocado_flesh")), (pit, mat((1, 1, 1), 0.3))]
    return [(m.apply(R("y", 25) @ R("x", -12)), mt) for m, mt in parts]


def broccoli():
    stem = combine([lathe([(0.0, 0), (0.07, 0), (0.06, 0.18), (0.11, 0.3), (0.0, 0.3)], 18)])
    branches = [sweep([[0, 0.18, 0], [0.09 * math.cos(a), 0.3, 0.09 * math.sin(a)], [0.15 * math.cos(a), 0.36, 0.15 * math.sin(a)]], 0.028, 8)
                for a in np.radians([0, 72, 144, 216, 288])]
    st = combine([stem] + branches).color((0.55, 0.78, 0.35))
    florets = []
    for k in range(26):
        a = rng.uniform(0, 2 * math.pi); r = rng.uniform(0, 0.2); h = 0.36 + 0.14 * (1 - (r / 0.2) ** 2) + rng.uniform(-0.02, 0.02)
        s = sphere(rng.uniform(0.06, 0.085), 10, 7).move(r * math.cos(a), h, r * math.sin(a))
        displace(s, 0.008, 40, k, 1)
        florets.append(s)
    fl = combine(florets)
    vertex_color_fn(fl, lambda p, n: mix((0.08, 0.35, 0.1), (0.3, 0.6, 0.18), 0.4 + 0.6 * np.clip(n[:, 1], 0, 1)))
    return [(st, mat((1, 1, 1), 0.6, name="broccoli_stem")), (fl, mat((1, 1, 1), 0.85, name="broccoli_florets"))]


def carrots():
    parts = []
    for k, (ang, off) in enumerate([(-26, -0.17), (0, 0.0), (26, 0.17)]):
        n = 16
        path = [[0, 0.62 * u, 0] for u in np.linspace(0, 1, n)]
        r = [0.095 * (u ** 0.5) for u in np.linspace(0.02, 1, n)]
        c = sweep(path, r, 14)
        displace(c, 0.004, 25, k, 1)
        vertex_color_fn(c, lambda p, nn: mix((0.98, 0.45, 0.05), (0.85, 0.35, 0.03), 0.5 + 0.5 * np.sin(p[:, 1] * 60)))
        tops = combine([leaf(0.16, 0.05, (0.22, 0.58, 0.15)).apply(R("x", -80 + 25 * j) @ R("y", j * 70)).move(0, 0.6, 0) for j in range(4)])
        g = R("z", ang) @ R("x", 40)
        parts += [(c.apply(g).move(off, 0.12, 0), "c"), (tops.apply(g).move(off, 0.12, 0), "t")]
    car = combine([m for m, t in parts if t == "c"]); top = combine([m for m, t in parts if t == "t"])
    return [(car, mat((1, 1, 1), 0.45, name="carrot")), (top, mat((1, 1, 1), 0.5))]


def strawberry_mesh(scale=1.0):
    t = np.linspace(0, 1, 20)
    prof = [(0.001, 0)] + [(0.22 * (math.sin(math.pi * u * 0.92) ** 0.7) * (0.25 + 0.75 * u ** 0.6), 0.42 * u) for u in t[1:-1]] + [(0.001, 0.4)]
    b = lathe(prof, 28)
    seeds = combine([sphere(0.01, 4, 3).move(*(p * 1.004)) for p in b.pos[rng.choice(len(b.pos), 45, replace=False)] if 0.05 < p[1] < 0.37])
    vertex_color_fn(b, lambda p, n: mix((0.82, 0.03, 0.08), (0.98, 0.25, 0.2), np.clip(0.8 - p[:, 1] * 1.8, 0, 1) * 0.5))
    seeds.color((1.0, 0.86, 0.35))
    cal = combine([leaf(0.12, 0.06, (0.2, 0.55, 0.18)).apply(R("x", -100) @ R("y", j * 60)).move(0, 0.4, 0) for j in range(6)])
    return [m.scale(scale) for m in (b, seeds, cal)]


def strawberries():
    parts = []
    for (x, z, rot, sc) in [(-0.14, 0.02, 170, 1.0), (0.13, 0.0, 190, 0.95), (0.0, 0.14, 160, 0.85)]:
        ms = strawberry_mesh(sc)
        parts.append([m.apply(R("z", rot) @ R("x", 15)).move(x, 0.4 * sc, z) for m in ms])
    b = combine([p[0] for p in parts]); s = combine([p[1] for p in parts]); c = combine([p[2] for p in parts])
    return [(b, mat((1, 1, 1), 0.3, name="strawberry")), (s, mat((1, 1, 1), 0.5)), (c, mat((1, 1, 1), 0.55))]


def blueberries():
    berries, crowns = [], []
    pos = []
    for layer, (n, r, y) in enumerate([(7, 0.17, 0.07), (5, 0.09, 0.19), (1, 0.0, 0.3)]):
        for k in range(n):
            a = 2 * math.pi * k / n + layer
            pos.append((r * math.cos(a), y, r * math.sin(a)))
    for i, p in enumerate(pos):
        b = sphere(0.075, 18, 12).scale(1, 0.88, 1).move(*p)
        vertex_color_fn(b, lambda q, n: mix((0.12, 0.16, 0.42), (0.38, 0.45, 0.72), 0.35 + 0.35 * n[:, 1]))
        berries.append(b)
        cr = torus(0.02, 0.008, 10, 6).move(p[0], p[1] + 0.064, p[2]).color((0.2, 0.18, 0.3))
        crowns.append(cr)
    bowl = lathe([(0.0, -0.05), (0.18, -0.05), (0.3, 0.12), (0.28, 0.12), (0.16, -0.02), (0.0, -0.02)], 32).color((0.95, 0.95, 0.97))
    return [(combine(berries), mat((1, 1, 1), 0.25, name="blueberry")), (combine(crowns), mat((1, 1, 1), 0.7)), (bowl, mat((1, 1, 1), 0.3, name="bowl"))]


def watermelon():
    # wedge: 70 degree sector of a half-disc (radius 0.42), thickness 0.2
    th = np.radians(np.linspace(-35, 35, 24))
    R0, R1, R2 = 0.42, 0.38, 0.36
    polys = []
    def ring_sector(r_in, r_out, color_fn):
        pts = [[0, 0]] if r_in == 0 else []
        poly = [[r_out * math.sin(a), r_out * math.cos(a)] for a in th]
        return poly
    flesh = extrude([[0, 0]] + [[R1 * math.sin(a), R1 * math.cos(a)] for a in th], 0.16)
    vertex_color_fn(flesh, lambda p, n: mix((0.95, 0.18, 0.22), (1.0, 0.45, 0.45), np.clip(np.hypot(p[:, 0], p[:, 2]) / R1, 0, 1) ** 3))
    rind = lathe([(R1, 0.0), (R0, 0.0), (R0, 0.16), (R1, 0.16)], 24, start_deg=-125, sweep_deg=70)
    vertex_color_fn(rind, lambda p, n: mix((0.1, 0.42, 0.12), (0.2, 0.6, 0.2), 0.5 + 0.5 * np.sin(np.arctan2(p[:, 2], p[:, 0]) * 40)))
    seeds = []
    for k in range(10):
        a = rng.uniform(-0.45, 0.45); r = rng.uniform(0.12, 0.3)
        for y in (0.163, -0.003):
            seeds.append(sphere(0.016, 8, 6).scale(1, 0.4, 1.6).apply(R("y", math.degrees(a))).move(r * math.sin(a), y, r * math.cos(a)))
    sd = combine(seeds).color((0.08, 0.06, 0.05))
    parts = [(flesh, mat((1, 1, 1), 0.35, name="melon_flesh")), (rind.apply(R("y", 0)), mat((1, 1, 1), 0.45)), (sd, mat((1, 1, 1), 0.3))]
    return [(m.apply(R("x", 75)).move(0, 0.05, 0.0), mt) for m, mt in parts]


def eggs():
    t = np.linspace(0, 1, 22)
    prof = [(0.001, 0)] + [(0.13 * math.sin(math.pi * u) * (1 - 0.18 * u), 0.36 * u) for u in t[1:-1]] + [(0.001, 0.36)]
    e1 = lathe(prof, 28).apply(R("z", 8)).move(-0.09, 0, 0)
    e2 = lathe(prof, 28).apply(R("z", -60)).move(0.08, 0.13, 0.08)
    shells = combine([e1, e2])
    vertex_color_fn(shells, lambda p, n: mix((0.88, 0.7, 0.5), (0.97, 0.88, 0.75), 0.5 + 0.5 * n[:, 1]))
    # fried egg in front
    white = superquad(0.2, 0.025, 0.17, 1, 1, 28, 8)
    displace(white, 0.015, 6, 2, 1)
    white.move(0.02, 0.03, 0.2).color((0.98, 0.98, 0.96))
    yolk = sphere(0.075, 20, 12).scale(1, 0.55, 1).move(0.04, 0.065, 0.2).color((1.0, 0.68, 0.05))
    return [(shells, mat((1, 1, 1), 0.45, name="egg_shell")), (white, mat((1, 1, 1), 0.3)), (yolk, mat((1, 1, 1), 0.15, name="yolk"))]


def chicken_breast():
    b = superquad(0.3, 0.07, 0.18, 0.55, 0.8, 32, 14)
    b.pos[:, 1] += 0.04 * np.cos(b.pos[:, 0] * 3)
    b.pos[:, 2] *= 1 - 0.35 * (b.pos[:, 0] > 0) * (b.pos[:, 0] / 0.3) ** 2
    b.recalc(); displace(b, 0.01, 8, 4, 2)
    vertex_color_fn(b, lambda p, n: np.where(((np.sin((p[:, 0] + p[:, 2]) * 38) > 0.82) & (p[:, 1] > 0.03))[:, None],
                                             np.array([[0.32, 0.16, 0.06]]), mix((0.86, 0.62, 0.34), (0.95, 0.8, 0.55), 0.5 + 0.5 * n[:, 1])))
    plate = lathe([(0.0, -0.09), (0.34, -0.09), (0.4, -0.05), (0.38, -0.045), (0.0, -0.07)], 40).color((0.97, 0.97, 0.98))
    lemon = superquad(0.05, 0.045, 0.045, 0.8, 0.9, 14, 8).move(0.28, -0.02, 0.18).color((1, 0.88, 0.2))
    herb = combine([leaf(0.07, 0.03, (0.2, 0.5, 0.15)).apply(R("y", a)).move(-0.25, -0.03, 0.2) for a in (0, 70, 140)])
    return [(b.move(0, 0.06, 0), mat((1, 1, 1), 0.55, name="grilled_chicken")), (plate, mat((1, 1, 1), 0.25, name="plate")),
            (combine([lemon, herb]), mat((1, 1, 1), 0.45))]


def salmon():
    b = superquad(0.32, 0.075, 0.16, 0.45, 0.7, 34, 14)
    b.pos[:, 2] *= 1 - 0.4 * (b.pos[:, 0] < 0) * (b.pos[:, 0] / 0.32) ** 2
    b.recalc()
    vertex_color_fn(b, lambda p, n: np.where((np.sin(p[:, 0] * 45 + p[:, 2] * 10) > 0.75)[:, None] & (p[:, 1] > 0)[:, None],
                                             np.array([[1.0, 0.83, 0.72]]), mix((0.98, 0.45, 0.28), (1.0, 0.58, 0.4), 0.5 + 0.5 * n[:, 1])))
    skin = superquad(0.32, 0.02, 0.16, 0.45, 0.7, 34, 6).move(0, -0.07, 0).color((0.55, 0.6, 0.65))
    plate = lathe([(0.0, -0.12), (0.34, -0.12), (0.4, -0.08), (0.38, -0.075), (0.0, -0.1)], 40).color((0.2, 0.25, 0.32))
    dill = combine([leaf(0.06, 0.02, (0.25, 0.55, 0.2)).apply(R("y", a)).move(0.05, 0.08, 0) for a in range(0, 360, 60)])
    return [(b.move(0, 0.06, 0), mat((1, 1, 1), 0.35, name="salmon")), (skin.move(0, 0.06, 0), mat((1, 1, 1), 0.3, 0.3)),
            (combine([plate, dill]), mat((1, 1, 1), 0.4))]


def almonds():
    out = []
    for k in range(9):
        a = superquad(0.075, 0.035, 0.05, 0.9, 1.0, 16, 10)
        a.pos[:, 2] *= 1 - 0.5 * np.clip(a.pos[:, 0] / 0.075, 0, 1) ** 2
        a.recalc(); displace(a, 0.002, 60, k, 1)
        ang = k * 40; r = 0.12 if k < 7 else 0.04
        a.apply(R("y", ang + 90) @ R("z", rng.uniform(-20, 20))).move(r * math.cos(math.radians(ang)), 0.05 + (0.06 if k >= 7 else 0) + rng.uniform(0, 0.02), r * math.sin(math.radians(ang)))
        out.append(a)
    al = combine(out)
    vertex_color_fn(al, lambda p, n: mix((0.55, 0.3, 0.14), (0.72, 0.45, 0.22), 0.5 + 0.5 * np.sin(p[:, 0] * 120 + p[:, 2] * 80)))
    bowl = lathe([(0.0, -0.03), (0.14, -0.03), (0.26, 0.08), (0.24, 0.085), (0.12, 0.0), (0.0, 0.0)], 32).color((0.62, 0.42, 0.25))
    return [(al, mat((1, 1, 1), 0.6, name="almond")), (bowl, mat((1, 1, 1), 0.5, name="wood_bowl"))]


def greek_yogurt():
    cup = lathe([(0.0, 0.0), (0.17, 0.0), (0.22, 0.32), (0.235, 0.33), (0.2, 0.33), (0.165, 0.02), (0.0, 0.02)], 36)
    vertex_color_fn(cup, lambda p, n: np.where(((p[:, 1] > 0.12) & (p[:, 1] < 0.24))[:, None], np.array([[0.2, 0.45, 0.85]]), np.array([[0.97, 0.97, 0.98]])))
    yog = lathe([(0.0, 0.29), (0.205, 0.29), (0.19, 0.33), (0.1, 0.355), (0.0, 0.36)], 36).color((0.98, 0.97, 0.93))
    displace(yog, 0.006, 12, 5, 1)
    berries = combine([sphere(0.04, 12, 8).move(0.06 * math.cos(a), 0.37, 0.06 * math.sin(a)).color((0.15, 0.2, 0.5)) for a in np.radians([0, 120, 240])] +
                      [sphere(0.035, 12, 8).scale(1, 1.2, 1).move(-0.09, 0.36, -0.05).color((0.85, 0.08, 0.15))])
    granola = combine([superquad(0.02, 0.012, 0.015, 0.6, 0.6, 8, 6).apply(R("y", rng.uniform(0, 180))).move(rng.uniform(-0.12, 0.12), 0.36, rng.uniform(-0.12, 0.12)) for _ in range(12)]).color((0.78, 0.55, 0.25))
    return [(cup, mat((1, 1, 1), 0.35, name="yogurt_cup")), (yog, mat((1, 1, 1), 0.3)), (combine([berries, granola]), mat((1, 1, 1), 0.4))]


def sweet_potato():
    n = 20
    path = [[x, 0.05 * math.sin(x * 6), 0] for x in np.linspace(-0.32, 0.32, n)]
    r = [0.12 * math.sin(math.pi * u) ** 0.7 + 0.01 for u in np.linspace(0, 1, n)]
    b = sweep(path, r, 20)
    displace(b, 0.012, 7, 11, 2)
    vertex_color_fn(b, lambda p, nn: mix((0.62, 0.25, 0.18), (0.75, 0.36, 0.25), 0.5 + 0.5 * np.sin(p[:, 0] * 30)))
    cut = sphere(0.1, 20, 12).scale(0.15, 1, 1).move(0.33, 0.0, 0).color((1.0, 0.55, 0.15))
    return [(b.move(0, 0.13, 0), mat((1, 1, 1), 0.75, name="sweet_potato")), (cut.move(0, 0.13, 0), mat((1, 1, 1), 0.4))]


# ============================================================= UNHEALTHY (15)
def bun_parts(cheese=False):
    bottom = lathe([(0.0, 0.0), (0.27, 0.0), (0.3, 0.05), (0.29, 0.09), (0.0, 0.09)], 36)
    vertex_color_fn(bottom, lambda p, n: mix((0.82, 0.52, 0.2), (0.97, 0.85, 0.6), (p[:, 1] > 0.085) * 1.0))
    patty = lathe([(0.0, 0.09), (0.31, 0.09), (0.32, 0.13), (0.31, 0.17), (0.0, 0.17)], 36)
    displace(patty, 0.006, 20, 3, 1); patty.color((0.33, 0.18, 0.1))
    lettuce = lathe([(0.0, 0.17), (0.33, 0.17), (0.34, 0.185), (0.0, 0.19)], 48)
    lettuce.pos[:, 1] += 0.015 * np.sin(np.arctan2(lettuce.pos[:, 2], lettuce.pos[:, 0]) * 11) * (np.hypot(lettuce.pos[:, 0], lettuce.pos[:, 2]) > 0.28)
    lettuce.recalc(); lettuce.color((0.35, 0.72, 0.2))
    tomato = lathe([(0.0, 0.19), (0.27, 0.19), (0.27, 0.22), (0.0, 0.22)], 36).color((0.88, 0.15, 0.12))
    top = lathe([(0.0, 0.22), (0.29, 0.22), (0.3, 0.26), (0.26, 0.36), (0.14, 0.42), (0.0, 0.435)], 40)
    vertex_color_fn(top, lambda p, n: mix((0.95, 0.78, 0.5), (0.8, 0.48, 0.15), np.clip((p[:, 1] - 0.24) * 6, 0, 1)))
    seeds = combine([sphere(0.012, 6, 4).scale(1.6, 0.6, 1).move(*(p * [1.01, 1.0, 1.01] + [0, 0.004, 0])) for p in top.pos[rng.choice(len(top.pos), 40, replace=False)] if p[1] > 0.3]).color((0.98, 0.94, 0.8))
    parts = [(bottom, mat((1, 1, 1), 0.6, name="bun")), (patty, mat((1, 1, 1), 0.7, name="patty")),
             (combine([lettuce]), mat((1, 1, 1), 0.4)), (tomato, mat((1, 1, 1), 0.3)), (combine([top, seeds]), mat((1, 1, 1), 0.5, name="bun_top"))]
    if cheese:
        sq = box(0.5, 0.015, 0.5)
        n = 12
        pts = []
        ch = superquad(0.25, 0.01, 0.25, 0.1, 0.1, 24, 6)
        d = np.maximum(np.abs(ch.pos[:, 0]), np.abs(ch.pos[:, 2]))
        ch.pos[:, 1] -= np.clip(d - 0.2, 0, 1) * 0.8 * (np.abs(ch.pos[:, 0]) > np.abs(ch.pos[:, 2]) * 0.6)
        ch.apply(R("y", 45)).move(0, 0.185, 0).recalc()
        ch.color((1.0, 0.72, 0.1))
        parts.insert(2, (ch, mat((1, 1, 1), 0.35, name="cheese")))
    return parts


def hamburger():
    return bun_parts(False)


def cheeseburger():
    p = bun_parts(True)
    # double patty for the cheeseburger to make it visibly different
    patty2 = lathe([(0.0, 0.0), (0.31, 0.0), (0.32, 0.04), (0.31, 0.08), (0.0, 0.08)], 36)
    displace(patty2, 0.006, 20, 9, 1); patty2.color((0.3, 0.16, 0.08))
    out = []
    for m, mt in p:
        m = m.copy()
        if mt["name"] in ("bun_top",):
            m.move(0, 0.1, 0)
        elif mt["name"] not in ("bun", "patty"):
            m.move(0, 0.1, 0)
        out.append((m, mt))
    ch2 = [x for x in p if x[1]["name"] == "cheese"][0][0].copy().move(0, -0.01, 0)
    out.append((patty2.move(0, 0.17, 0), mat((1, 1, 1), 0.7)))
    out.append((ch2.move(0, 0.0, 0), mat((1, 1, 1), 0.35)))
    return out


def pizza():
    ang = np.radians(np.linspace(-24, 24, 16))
    R0 = 0.55
    poly = [[0, 0]] + [[R0 * math.sin(a), R0 * math.cos(a)] for a in ang]
    base = extrude(poly, 0.035)
    vertex_color_fn(base, lambda p, n: np.where((p[:, 1] > 0.03)[:, None], mix((0.95, 0.6, 0.2), (1.0, 0.82, 0.35), 0.5 + 0.5 * np.sin(p[:, 0] * 40 + p[:, 2] * 30))[:, :3] if False else
                                                mix((1.0, 0.78, 0.25), (0.98, 0.55, 0.15), 0.5 + 0.5 * np.sin(p[:, 0] * 35 + p[:, 2] * 25)), np.array([[0.9, 0.7, 0.4]])))
    crust = sweep([[R0 * math.sin(a), 0.04, R0 * math.cos(a)] for a in ang], 0.045, 10)
    vertex_color_fn(crust, lambda p, n: mix((0.78, 0.45, 0.15), (0.95, 0.72, 0.38), 0.5 + 0.5 * n[:, 1]))
    pep = []
    for (r, a) in [(0.18, -0.08), (0.3, 0.12), (0.42, -0.1), (0.38, 0.22), (0.27, -0.25), (0.46, 0.05)]:
        if abs(a) < math.radians(22) * (1 - 0.1):
            pep.append(cylinder(0.045, 0.012, 16).move(r * math.sin(a), 0.035, r * math.cos(a)))
    pp = combine(pep).color((0.78, 0.12, 0.08))
    basil = combine([leaf(0.06, 0.03, (0.18, 0.5, 0.15)).apply(R("y", 30 * k)).move(0.0 + 0.03 * k, 0.05, 0.2 + 0.1 * k) for k in range(2)])
    parts = [(base, mat((1, 1, 1), 0.55, name="pizza_cheese")), (crust, mat((1, 1, 1), 0.65, name="crust")), (combine([pp, basil]), mat((1, 1, 1), 0.4))]
    return [(m.move(0, 0, -0.3).apply(R("y", 200) @ R("x", 55)).move(0, 0.25, 0), mt) for m, mt in parts]


def fries():
    box_m = lathe([(0.0, 0.0), (0.16, 0.0), (0.24, 0.36), (0.0, 0.36)], 4, start_deg=45).scale(1, 1, 0.6)
    vertex_color_fn(box_m, lambda p, n: np.where((p[:, 1] > 0.18)[:, None] & (np.abs(n[:, 2]) > 0.5)[:, None], np.array([[1.0, 0.85, 0.15]]), np.array([[0.88, 0.1, 0.12]])))
    sticks = []
    for k in range(26):
        x = rng.uniform(-0.15, 0.15); z = rng.uniform(-0.07, 0.07); h = rng.uniform(0.42, 0.6)
        s = box(0.035, 0.36, 0.035).apply(R("z", rng.uniform(-12, 12)) @ R("x", rng.uniform(-10, 10))).move(x, h - 0.15, z)
        sticks.append(s)
    st = combine(sticks)
    vertex_color_fn(st, lambda p, n: mix((1.0, 0.78, 0.25), (0.92, 0.6, 0.15), np.clip((p[:, 1] - 0.45) * 4, 0, 1)))
    return [(box_m, mat((1, 1, 1), 0.4, name="fries_box")), (st, mat((1, 1, 1), 0.5, name="fries"))]


def donut():
    d = torus(0.2, 0.1, 40, 20)
    icing = torus(0.2, 0.104, 40, 20)
    keep = icing.pos[:, 1] > -0.005 + 0.025 * np.sin(np.arctan2(icing.pos[:, 2], icing.pos[:, 0]) * 7)
    icing.pos[~keep, 1] = icing.pos[~keep, 1] * 0.2 + 0.02
    icing.recalc()
    vertex_color_fn(d, lambda p, n: mix((0.85, 0.55, 0.25), (0.95, 0.72, 0.42), 0.5 + 0.5 * n[:, 1]))
    icing.color((1.0, 0.45, 0.68))
    spr = []
    cols = [(1, 1, 1), (0.2, 0.6, 1), (1, 0.9, 0.2), (0.3, 0.85, 0.4), (0.6, 0.3, 0.9)]
    for k in range(60):
        a = rng.uniform(0, 2 * math.pi); r = rng.uniform(0.13, 0.27)
        y = 0.1 * math.sqrt(max(0, 1 - ((r - 0.2) / 0.1) ** 2)) + 0.012
        s = sweep([[-0.012, 0, 0], [0.012, 0, 0]], 0.0055, 5).apply(R("y", rng.uniform(0, 180))).move(r * math.cos(a), y, r * math.sin(a))
        s.color(cols[k % 5]); spr.append(s)
    parts = [(d, mat((1, 1, 1), 0.6, name="dough")), (icing, mat((1, 1, 1), 0.25, name="icing")), (combine(spr), mat((1, 1, 1), 0.35))]
    return [(m.apply(R("x", 60)).move(0, 0.3, 0), mt) for m, mt in parts]


def chocolate_bar():
    blocks = []
    for i in range(4):
        for j in range(2):
            b = superquad(0.06, 0.025, 0.06, 0.25, 0.25, 12, 8).move(-0.2 + i * 0.13, 0.03, -0.065 + j * 0.13)
            blocks.append(b)
    base = box(0.54, 0.02, 0.28).move(-0.005, 0.0, 0)
    ch = combine(blocks + [base]); vertex_color_fn(ch, lambda p, n: mix((0.3, 0.16, 0.08), (0.42, 0.24, 0.13), 0.5 + 0.5 * n[:, 1]))
    wrapper = box(0.3, 0.06, 0.3).move(0.2, 0.02, 0)
    vertex_color_fn(wrapper, lambda p, n: np.where((np.abs(p[:, 2]) < 0.05)[:, None] | (p[:, 1] > 0.045)[:, None] & (np.abs(p[:, 2]) < 0.05)[:, None],
                                                   np.array([[0.98, 0.82, 0.25]]), np.array([[0.65, 0.05, 0.25]])))
    foil = superquad(0.02, 0.035, 0.15, 0.4, 0.4, 8, 8).move(0.04, 0.02, 0).color((0.85, 0.85, 0.9))
    parts = [(ch.move(-0.06, 0, 0), mat((1, 1, 1), 0.25, name="chocolate")), (wrapper, mat((1, 1, 1), 0.35, name="wrapper")), (foil, mat((1, 1, 1), 0.2, 0.8))]
    return [(m.apply(R("z", 18) @ R("x", -70)).move(0, 0.25, 0), mt) for m, mt in parts]


def ice_cream():
    cone = lathe([(0.0, 0.0), (0.13, 0.42), (0.15, 0.44), (0.0, 0.44)], 24)
    vertex_color_fn(cone, lambda p, n: mix((0.8, 0.52, 0.22), (0.92, 0.68, 0.35), ((np.sin(p[:, 1] * 50 + np.arctan2(p[:, 2], p[:, 0]) * 6) > 0) ^ (np.sin(p[:, 1] * 50 - np.arctan2(p[:, 2], p[:, 0]) * 6) > 0)) * 1.0))
    sc = []
    for (y, c, s) in [(0.5, (1.0, 0.75, 0.82), 0.16), (0.68, (0.55, 0.3, 0.16), 0.145), (0.84, (0.98, 0.95, 0.85), 0.125)]:
        b = sphere(s, 26, 16)
        b.pos[:, 1] -= 0.03 * np.clip(-b.pos[:, 1] / s, 0, 1) * (np.sin(np.arctan2(b.pos[:, 2], b.pos[:, 0]) * 9) + 1)
        b.recalc(); b.move(0, y, 0).color(c); sc.append(b)
    cherry = sphere(0.04, 14, 10).move(0, 0.98, 0).color((0.85, 0.05, 0.1))
    stem = sweep([[0, 1.0, 0], [0.02, 1.06, 0], [0.05, 1.09, 0]], 0.006, 5).color((0.4, 0.2, 0.1))
    return [(cone, mat((1, 1, 1), 0.6, name="cone")), (combine(sc), mat((1, 1, 1), 0.4, name="ice_cream")), (combine([cherry, stem]), mat((1, 1, 1), 0.15))]


def cupcake():
    n = 24
    wrapper = lathe([(0.0, 0.0), (0.16, 0.0), (0.22, 0.25), (0.0, 0.25)], 48)
    ang = np.arctan2(wrapper.pos[:, 2], wrapper.pos[:, 0])
    r = np.hypot(wrapper.pos[:, 0], wrapper.pos[:, 2])
    side = (wrapper.pos[:, 1] > 0.001) & (wrapper.pos[:, 1] < 0.249)
    f = 1 + 0.05 * np.sign(np.sin(ang * 24)) * side
    wrapper.pos[:, 0] *= f; wrapper.pos[:, 2] *= f; wrapper.recalc(); wrapper.color((0.35, 0.75, 0.95))
    swirl = []
    for k, (rr, y) in enumerate([(0.24, 0.27), (0.2, 0.36), (0.14, 0.44), (0.08, 0.5)]):
        t = torus(rr - 0.03 * k * 0.2, 0.07 - k * 0.008, 32, 12).move(0, y, 0)
        swirl.append(t)
    sw = combine(swirl); sw.color((0.98, 0.78, 0.88))
    cherry = sphere(0.045, 14, 10).move(0, 0.58, 0).color((0.85, 0.05, 0.12))
    spr = combine([sweep([[-0.01, 0, 0], [0.01, 0, 0]], 0.005, 5).apply(R("y", rng.uniform(0, 180))).move(*(p + [0, 0.004, 0])).color(c)
                   for p, c in zip(sw.pos[rng.choice(len(sw.pos), 40, replace=False)], [(1, 1, 0.3), (0.3, 0.7, 1), (1, 1, 1), (0.5, 0.9, 0.4)] * 10) if p[1] > 0.3])
    return [(wrapper, mat((1, 1, 1), 0.45, name="cupcake_wrapper")), (sw, mat((1, 1, 1), 0.35, name="frosting")), (combine([cherry, spr]), mat((1, 1, 1), 0.2))]


def hot_dog():
    bun = superquad(0.34, 0.09, 0.12, 0.6, 0.9, 32, 14)
    bun.pos[:, 1] = np.where(np.abs(bun.pos[:, 2]) < 0.05, np.minimum(bun.pos[:, 1], 0.02), bun.pos[:, 1])
    bun.recalc()
    vertex_color_fn(bun, lambda p, n: mix((0.98, 0.85, 0.6), (0.85, 0.52, 0.2), np.clip(n[:, 1] * 1.2, 0, 1)))
    path = [[x, 0.07 + 0.015 * math.sin(x * 5), 0] for x in np.linspace(-0.4, 0.4, 20)]
    sausage = sweep(path, [0.055] * 20, 16)
    vertex_color_fn(sausage, lambda p, n: mix((0.6, 0.18, 0.1), (0.8, 0.32, 0.18), 0.5 + 0.5 * n[:, 1]))
    mustard = sweep([[x, 0.13, 0.03 * math.sin(x * 40)] for x in np.linspace(-0.3, 0.3, 50)], 0.013, 6).color((1.0, 0.8, 0.05))
    return [(bun.move(0, 0.1, 0), mat((1, 1, 1), 0.6, name="hotdog_bun")), (sausage.move(0, 0.1, 0), mat((1, 1, 1), 0.35, name="sausage")), (mustard.move(0, 0.1, 0), mat((1, 1, 1), 0.3))]


def fried_chicken():
    pieces = []
    for k, (x, rot) in enumerate([(-0.1, 25), (0.12, -30)]):
        meat = sphere(0.14, 26, 18).scale(1.0, 0.85, 1.25)
        displace(meat, 0.025, 9, 20 + k, 3)
        bone = sweep([[0, 0, 0.12], [0, 0.0, 0.3]], 0.025, 10)
        knob = combine([sphere(0.04).move(0.02, 0, 0.32), sphere(0.04).move(-0.02, 0, 0.32)])
        m = meat.apply(R("y", rot)).move(x, 0.15, 0)
        b = combine([bone, knob]).apply(R("y", rot)).move(x, 0.15, 0).color((0.97, 0.94, 0.86))
        pieces.append((m, b))
    meat = combine([p[0] for p in pieces])
    vertex_color_fn(meat, lambda p, n: mix((0.62, 0.32, 0.08), (0.9, 0.6, 0.2), 0.5 + 0.5 * value(p)))
    bucket = lathe([(0.0, -0.12), (0.2, -0.12), (0.26, 0.12), (0.0, 0.12)], 32).move(0, -0.02, 0)
    vertex_color_fn(bucket, lambda p, n: np.where((np.sin(np.arctan2(p[:, 2], p[:, 0]) * 12) > 0)[:, None], np.array([[0.85, 0.1, 0.12]]), np.array([[0.98, 0.98, 0.98]])))
    return [(meat.move(0, 0.06, 0), mat((1, 1, 1), 0.85, name="fried_coating")), (combine([p[1] for p in pieces]).move(0, 0.06, 0), mat((1, 1, 1), 0.5)),
            (bucket.move(0, 0.06, 0), mat((1, 1, 1), 0.4, name="bucket"))]


def value(p):
    from meshlib import value_noise3
    return value_noise3(p, 3, 25)


def potato_chips():
    bag = superquad(0.26, 0.34, 0.09, 0.25, 0.6, 28, 20)
    crimp = np.abs(bag.pos[:, 1]) > 0.3
    bag.pos[crimp, 2] *= 0.15
    bag.pos[:, 2] *= 1 + 0.15 * np.sin(bag.pos[:, 1] * 9)
    bag.recalc()
    vertex_color_fn(bag, lambda p, n: np.where((np.hypot(p[:, 0], p[:, 1] - 0.03) < 0.13)[:, None] & (p[:, 2] > 0)[:, None], np.array([[1.0, 0.85, 0.2]]),
                                               np.where((p[:, 1] < -0.16)[:, None], np.array([[1.0, 1.0, 1.0]]), np.array([[0.95, 0.18, 0.15]]))))
    chips = []
    for k in range(5):
        c = superquad(0.08, 0.008, 0.065, 1, 1, 16, 6)
        c.pos[:, 1] += 0.03 * (c.pos[:, 0] / 0.08) ** 2 - 0.02 * (c.pos[:, 2] / 0.065) ** 2
        c.recalc(); c.apply(R("z", rng.uniform(-40, 40)) @ R("x", rng.uniform(40, 80))).move(-0.2 + 0.1 * k, 0.4 + 0.04 * (k % 2), 0.08)
        chips.append(c)
    ch = combine(chips).color((0.98, 0.82, 0.38))
    return [(bag.move(0, 0.34, 0), mat((1, 1, 1), 0.3, 0.35, name="chip_bag")), (ch, mat((1, 1, 1), 0.55, name="chips"))]


def candy():
    out = []
    for k, (x, y, c, rot) in enumerate([(-0.13, 0.12, (0.9, 0.15, 0.45), 20), (0.12, 0.1, (0.2, 0.65, 0.95), -15), (0.0, 0.3, (1.0, 0.75, 0.1), 5)]):
        core = sphere(0.1, 24, 16).scale(1.15, 1, 1)
        vertex_color_fn(core, lambda p, n, c=c: np.where((np.sin(np.arctan2(p[:, 1], p[:, 2]) * 3 + p[:, 0] * 20) > 0.3)[:, None], np.array([[1, 1, 1]]), np.array([c])))
        tw1 = lathe([(0.0, 0.0), (0.03, 0.0), (0.09, 0.1), (0.0, 0.1)], 10).apply(R("z", -90)).move(0.1, 0, 0)
        tw1.pos[:, 1] += 0.01 * np.sin(np.arctan2(tw1.pos[:, 2], tw1.pos[:, 1]) * 5)
        tw2 = tw1.copy().apply(R("y", 180))
        tw = combine([tw1, tw2]).color(c)
        out.append((core.apply(R("z", rot)).move(x, y, 0), tw.apply(R("z", rot)).move(x, y, 0)))
    return [(combine([o[0] for o in out]), mat((1, 1, 1), 0.12, name="candy")), (combine([o[1] for o in out]), mat((1, 1, 1), 0.3, name="candy_wrap"))]


def milkshake():
    glass = lathe([(0.0, 0.0), (0.1, 0.0), (0.12, 0.03), (0.06, 0.08), (0.12, 0.2), (0.17, 0.48), (0.16, 0.48), (0.0, 0.47)], 36)
    vertex_color_fn(glass, lambda p, n: np.where((p[:, 1] > 0.1)[:, None], np.array([[1.0, 0.6, 0.7]]), np.array([[0.85, 0.92, 0.98]])))
    cream = []
    for k, (r, y) in enumerate([(0.15, 0.5), (0.11, 0.57), (0.07, 0.63), (0.03, 0.67)]):
        cream.append(torus(r, 0.05 - 0.008 * k, 32, 10).move(0, y, 0))
    cr = combine(cream).color((0.99, 0.98, 0.95))
    straw = sweep([[0.04, 0.4, 0], [0.08, 0.75, 0], [0.12, 0.82, 0.0]], 0.018, 10)
    vertex_color_fn(straw, lambda p, n: np.where((np.sin(p[:, 1] * 60) > 0)[:, None], np.array([[1, 1, 1]]), np.array([[0.95, 0.2, 0.3]])))
    cherry = sphere(0.04, 14, 10).move(-0.03, 0.72, 0).color((0.85, 0.05, 0.1))
    return [(glass, mat((1, 1, 1), 0.15, name="shake_glass")), (cr, mat((1, 1, 1), 0.5, name="whipped_cream")), (combine([straw, cherry]), mat((1, 1, 1), 0.3))]


def cookies():
    out, chips = [], []
    for k in range(3):
        c = superquad(0.2, 0.04, 0.2, 0.6, 1, 32, 10)
        displace(c, 0.008, 10, 30 + k, 2)
        c.apply(R("x", 8 * (k - 1)) @ R("y", k * 50)).move(0.02 * k, 0.04 + 0.075 * k, 0)
        out.append(c)
        top = c.pos[c.nrm[:, 1] > 0.6]
        for p in top[rng.choice(len(top), 9, replace=False)]:
            chips.append(sphere(0.025, 8, 6).scale(1, 0.7, 1).move(*(p + [0, 0.005, 0])))
    ck = combine(out); vertex_color_fn(ck, lambda p, n: mix((0.82, 0.55, 0.25), (0.95, 0.72, 0.4), 0.5 + 0.5 * n[:, 1]))
    return [(ck, mat((1, 1, 1), 0.7, name="cookie")), (combine(chips).color((0.25, 0.13, 0.06)), mat((1, 1, 1), 0.4))]


def soda():
    can = lathe([(0.0, 0.0), (0.11, 0.0), (0.135, 0.03), (0.135, 0.42), (0.11, 0.47), (0.1, 0.475), (0.0, 0.47)], 40)
    def cc(p, n):
        ang = np.arctan2(p[:, 2], p[:, 0])
        wave = np.abs(p[:, 1] - 0.24 - 0.05 * np.sin(ang * 2)) < 0.025
        body = (p[:, 1] > 0.03) & (p[:, 1] < 0.42)
        return np.where((wave & body)[:, None], np.array([[1, 1, 1]]), np.where(body[:, None], np.array([[0.85, 0.06, 0.1]]), np.array([[0.8, 0.82, 0.85]])))
    vertex_color_fn(can, cc)
    tab = superquad(0.035, 0.004, 0.022, 0.3, 0.3, 10, 4).move(0.03, 0.478, 0).color((0.75, 0.77, 0.8))
    fizz = combine([sphere(rng.uniform(0.01, 0.02), 8, 6).move(rng.uniform(-0.12, 0.12), 0.5 + rng.uniform(0, 0.15), rng.uniform(-0.05, 0.05)) for _ in range(10)]).color((0.9, 0.95, 1.0))
    return [(can, mat((1, 1, 1), 0.22, 0.55, name="soda_can")), (combine([tab]), mat((1, 1, 1), 0.3, 0.9)), (fizz, mat((1, 1, 1), 0.05))]


HEALTHY = [("apple", "Apple", apple), ("banana", "Banana", banana), ("orange", "Orange", orange), ("avocado", "Avocado", avocado),
           ("broccoli", "Broccoli", broccoli), ("carrots", "Carrots", carrots), ("strawberries", "Strawberries", strawberries),
           ("blueberries", "Blueberries", blueberries), ("watermelon", "Watermelon", watermelon), ("eggs", "Eggs", eggs),
           ("chicken_breast", "Grilled chicken", chicken_breast), ("salmon", "Salmon", salmon), ("almonds", "Almonds", almonds),
           ("greek_yogurt", "Greek yogurt", greek_yogurt), ("sweet_potato", "Sweet potato", sweet_potato)]
UNHEALTHY = [("hamburger", "Hamburger", hamburger), ("cheeseburger", "Cheeseburger", cheeseburger), ("pizza", "Pizza slice", pizza),
             ("fries", "French fries", fries), ("donut", "Donut", donut), ("chocolate_bar", "Chocolate bar", chocolate_bar),
             ("ice_cream", "Ice cream", ice_cream), ("cupcake", "Cupcake", cupcake), ("hot_dog", "Hot dog", hot_dog),
             ("fried_chicken", "Fried chicken", fried_chicken), ("potato_chips", "Potato chips", potato_chips), ("candy", "Candy", candy),
             ("milkshake", "Milkshake", milkshake), ("cookies", "Cookies", cookies), ("soda", "Sugary soda", soda)]
