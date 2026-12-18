"""Rigged stand-in characters for Journey to Fitness.

Two base bodies (male, female) share one skeleton. Each GLB contains:
  * a skinned body mesh with clothing regions as separate primitives and three morph targets
    (0 = athletic, 1 = belly, 2 = hips/glutes) built from the same parametric topology;
  * rigid parts (head, face plate, hands, shoes, wristbands, hair styles) parented to joints;
  * skeletal animation clips.
Per-avatar looks (face texture, hair style, clothing colours) are applied at runtime from
avatars.json, so all 26 avatars share two optimised assets.
"""
import math

import numpy as np

from gltf import GltfBuilder, png_bytes
import gait
import skin_tex
from meshlib import Mesh, combine, compute_normals, displace, lathe, sphere, superquad, sweep, torus, R, T

JOINTS = ["hips", "spine", "chest", "neck", "head",
          "upperarm_L", "forearm_L", "hand_L", "upperarm_R", "forearm_R", "hand_R",
          "thigh_L", "shin_L", "foot_L", "thigh_R", "shin_R", "foot_R"]
PARENT = {"hips": None, "spine": "hips", "chest": "spine", "neck": "chest", "head": "neck",
          "upperarm_L": "chest", "forearm_L": "upperarm_L", "hand_L": "forearm_L",
          "upperarm_R": "chest", "forearm_R": "upperarm_R", "hand_R": "forearm_R",
          "thigh_L": "hips", "shin_L": "thigh_L", "foot_L": "shin_L",
          "thigh_R": "hips", "shin_R": "thigh_R", "foot_R": "shin_R"}
JI = {n: i for i, n in enumerate(JOINTS)}

# Rest positions (metres, male, character faces +Z, +X = character's left).
REST = {"hips": (0, 0.98, 0), "spine": (0, 1.10, 0), "chest": (0, 1.30, 0), "neck": (0, 1.50, 0), "head": (0, 1.60, 0),
        "upperarm_L": (0.19, 1.44, 0), "forearm_L": (0.235, 1.165, 0), "hand_L": (0.258, 0.935, 0),
        "thigh_L": (0.095, 0.93, 0), "shin_L": (0.1, 0.51, 0), "foot_L": (0.1, 0.09, 0)}
for k in list(REST):
    if k.endswith("_L"):
        x, y, z = REST[k]
        REST[k[:-2] + "_R"] = (-x, y, z)

ROLES = ["torso_shoulder", "torso_upper", "torso_mid", "torso_lower", "sleeve", "arm", "thigh", "legwear", "neck"]
TARGETS = ["athletic", "belly", "hips"]

MALE_TABLE = [(0.84, .150, .095, -.005), (0.92, .165, .105, -.01), (1.00, .160, .105, 0), (1.08, .150, .102, .005),
              (1.16, .158, .106, .005), (1.26, .186, .118, .008), (1.36, .215, .120, .004), (1.44, .226, .106, -.005),
              (1.50, .150, .075, -.01), (1.545, .070, .060, -.01)]
FEMALE_TABLE = [(0.84, .158, .098, -.01), (0.92, .190, .116, -.018), (1.00, .170, .102, -.006), (1.08, .118, .084, 0),
                (1.16, .122, .085, .004), (1.26, .150, .100, .01), (1.36, .160, .098, .005), (1.44, .168, .088, -.005),
                (1.50, .128, .066, -.01), (1.545, .062, .055, -.01)]

BASE = dict(sh_add=0, chest_add=0, waist_add=0, hip_add=0, waist_d=0, pec=0.012, bust=0.0, abs=0.0, belly=0.0, glute=0.0,
            arm=1.0, forearm=1.0, thigh=1.0, calf=1.0, neck=1.0, thigh_top=1.0)
MALE_TARGETS = {
    "athletic": dict(sh_add=0.045, chest_add=0.03, waist_add=-0.014, pec=0.04, abs=0.013, arm=1.42, forearm=1.22, thigh=1.12, calf=1.12, neck=1.25),
    "belly": dict(chest_add=0.025, waist_add=0.09, hip_add=0.035, waist_d=0.05, belly=0.16, pec=0.02, arm=1.14, forearm=1.08, thigh=1.18, neck=1.22),
    "hips": dict(),
}
FEMALE_TARGETS = {
    "athletic": dict(sh_add=0.02, waist_add=-0.012, abs=0.008, arm=1.2, forearm=1.1, thigh=1.08, calf=1.08, neck=1.08, glute=0.02),
    "belly": dict(),
    "hips": dict(hip_add=0.11, glute=0.12, thigh_top=1.55, thigh=1.15),
}


def g1(x, mu, s):
    return np.exp(-((x - mu) / s) ** 2)


def params(base, delta):
    p = dict(base); p.update(delta); return p


# ------------------------------------------------------------------ geometry
def torso_grid(P, table, rings=30, seg=36, n=2.4):
    hs = np.linspace(table[0][0], table[-1][0], rings + 1)
    tb = np.array(table)
    phi = np.linspace(0, 2 * math.pi, seg + 1)
    c, s = np.cos(phi), np.sin(phi)
    sx = np.sign(c) * np.abs(c) ** (2 / n)
    sz = np.sign(s) * np.abs(s) ** (2 / n)
    G = np.zeros((rings + 1, seg + 1, 3))
    for i, h in enumerate(hs):
        w = np.interp(h, tb[:, 0], tb[:, 1]) + P["sh_add"] * g1(h, 1.41, 0.05) + P["chest_add"] * g1(h, 1.28, 0.07) \
            + P["waist_add"] * g1(h, 1.1, 0.08) + P["hip_add"] * g1(h, 0.93, 0.07)
        d = np.interp(h, tb[:, 0], tb[:, 2]) + P["waist_d"] * g1(h, 1.1, 0.08) + 0.5 * P["chest_add"] * g1(h, 1.3, 0.06) \
            + 0.3 * P["hip_add"] * g1(h, 0.93, 0.07)
        zc = np.interp(h, tb[:, 0], tb[:, 3])
        x = w * sx
        z = d * sz + zc
        front = np.clip(s, 0, 1) ** 1.5
        back = np.clip(-s, 0, 1) ** 1.5
        bump = P["pec"] * (g1(x, 0.08, 0.05) + g1(x, -0.08, 0.05)) * g1(h, 1.34, 0.05) \
            + P["bust"] * (g1(x, 0.072, 0.045) + g1(x, -0.072, 0.045)) * g1(h, 1.27, 0.05) \
            + P["belly"] * g1(h, 1.06, 0.17) ** 0.55 * np.clip(1 - (x / (w + 1e-6)) ** 2, 0, 1) ** 0.5
        abs_ = sum(P["abs"] * g1(x, sx_, 0.022) * g1(h, hy, 0.022) for sx_ in (-0.042, 0.042) for hy in (1.03, 1.11, 1.19))
        roundf = np.clip(s, 0, 1) ** 0.8          # broad, rounded front for the belly
        z = z + front * (bump - P["belly"] * g1(h, 1.06, 0.17) ** 0.55 * np.clip(1 - (x / (w + 1e-6)) ** 2, 0, 1) ** 0.5 + abs_) \
            + roundf * P["belly"] * g1(h, 1.06, 0.17) ** 0.55 * np.clip(1 - (x / (w + 1e-6)) ** 2, 0, 1) ** 0.5
        backr = np.clip(-s, 0, 1) ** 0.9
        z = z - backr * P["glute"] * (g1(x, 0.075, 0.085) + g1(x, -0.075, 0.085)) ** 0.8 * g1(h, 0.985, 0.075)
        G[i, :, 0] = x; G[i, :, 1] = h; G[i, :, 2] = z
    return G


def tube_points(path_pts, radii, seg=18):
    path = np.asarray(path_pts, float)
    tang = np.gradient(path, axis=0); tang /= np.linalg.norm(tang, axis=1, keepdims=True)
    nrm = np.array([0, 0, 1.0])
    th = np.linspace(0, 2 * math.pi, seg + 1)
    G = np.zeros((len(path), seg + 1, 3))
    for k, (p, t) in enumerate(zip(path, tang)):
        n = nrm - t * np.dot(nrm, t); n /= np.linalg.norm(n); b = np.cross(t, n)
        G[k] = p + radii[k] * (np.cos(th)[:, None] * n + np.sin(th)[:, None] * b)
    return G


LIMB = {"male": (1.32, 1.14), "female": (1.12, 1.08)}  # cartoon-hero arm / leg thickness


def arm_grid(P, side, scale_x=1.0, n=24, sex="male"):
    sgn = 1 if side == "L" else -1
    t = np.linspace(0, 1, n)
    shift = P["sh_add"] * 0.9 + P["waist_add"] * 0.25 + P["belly"] * 0.35 + (0.012 if sex == "male" else 0.004)
    a0 = np.array([0.165 + shift, 1.47, 0]); el = np.array([0.235 + shift, 1.165, 0]); wr = np.array([0.258 + shift, 0.95, 0])
    pts = np.array([a0 + (el - a0) * (u / 0.55) if u <= 0.55 else el + (wr - el) * ((u - 0.55) / 0.45) for u in t])
    r = np.interp(t, [0, 0.12, 0.3, 0.55, 0.7, 0.92, 1.0], [0.052, 0.054, 0.05, 0.037, 0.042, 0.031, 0.028])
    r = r * LIMB[sex][0] * (1 + (P["arm"] - 1) * g1(t, 0.3, 0.16)) * (1 + (P["forearm"] - 1) * g1(t, 0.72, 0.13))
    pts[:, 0] *= sgn
    return tube_points(pts, r), t


def leg_grid(P, side, n=26, sex="male"):
    sgn = 1 if side == "L" else -1
    t = np.linspace(0, 1, n)
    shift = P["hip_add"] * 0.35 + (P["thigh_top"] - 1) * 0.02
    top = np.array([0.092 + shift, 1.0, 0]); knee = np.array([0.1 + shift * 0.4, 0.51, 0.008]); ank = np.array([0.1, 0.1, -0.005])
    kt = 0.49 / 0.9
    pts = np.array([top + (knee - top) * (u / kt) if u <= kt else knee + (ank - knee) * ((u - kt) / (1 - kt)) for u in t])
    r = np.interp(t, [0, 0.18, 0.45, 0.55, 0.66, 0.92, 1.0], [0.088, 0.082, 0.058, 0.052, 0.062, 0.042, 0.04])
    r = r * LIMB[sex][1] * (1 + (P["thigh"] - 1) * g1(t, 0.2, 0.2)) * (1 + (P["calf"] - 1) * g1(t, 0.66, 0.12)) * (1 + (P["thigh_top"] - 1) * g1(t, 0.08, 0.14))
    pts[:, 0] *= sgn
    return tube_points(pts, r), t


def neck_grid(P, n=8):
    pts = np.array([[0, 1.47 + 0.2 * u, 0.0 - 0.01 * u] for u in np.linspace(0, 1, n)])
    r = np.full(n, 0.05 * P["neck"]) * np.interp(np.linspace(0, 1, n), [0, 0.5, 1], [1.1, 1.0, 0.95])
    return tube_points(pts, r, 16), np.linspace(0, 1, n)


def grid_tris(nv, nu, flip=False):
    idx = []
    for j in range(nv - 1):
        for i in range(nu - 1):
            a = j * nu + i; b = a + 1; c = a + nu; d = c + 1
            idx += [[a, b, c], [b, d, c]] if not flip else [[a, c, b], [b, c, d]]
    return np.array(idx)


def build_body(sex):
    table = MALE_TABLE if sex == "male" else FEMALE_TABLE
    T_ = MALE_TARGETS if sex == "male" else FEMALE_TARGETS
    # cartoon baseline: hourglass for women (clothed, playful), hero V-taper for men
    base = params(BASE, dict(bust=0.042, pec=0.0, glute=0.035, thigh_top=1.12) if sex == "female" else {})
    variants = [base] + [params(base, {k: (base[k] + v if not k in ("arm", "forearm", "thigh", "calf", "neck", "thigh_top") else v)
                                       for k, v in T_[name].items()}) for name in TARGETS]
    parts = []  # (grids per variant, joints, weights, region-per-triangle, tris)

    # ---- torso
    grids = [torso_grid(P, table) for P in variants]
    nv, nu, _ = grids[0].shape
    hs = grids[0][:, 0, 1]
    J = np.zeros((nv, nu, 4), int); W = np.zeros((nv, nu, 4))
    for i, h in enumerate(hs):
        if h < 1.04:
            a, b, f = "hips", "spine", np.clip((h - 0.98) / 0.06, 0, 1)
        elif h < 1.26:
            a, b, f = "spine", "chest", np.clip((h - 1.16) / 0.1, 0, 1)
        else:
            a, b, f = "chest", "neck", np.clip((h - 1.5) / 0.05, 0, 1)
        J[i, :, 0], J[i, :, 1] = JI[a], JI[b]; W[i, :, 0], W[i, :, 1] = 1 - f, f
    tris = grid_tris(nv, nu, flip=True)
    cent_h = grids[0].reshape(-1, 3)[tris][:, :, 1].mean(1)
    up_lim = 1.2 if sex == "female" else 1.02
    region = np.where(cent_h >= 1.38, "torso_shoulder", np.where(cent_h >= up_lim, "torso_upper", np.where(cent_h >= 0.995, "torso_mid", "torso_lower")))
    if sex == "male":
        region = np.where(region == "torso_mid", "torso_upper", region)
        region = np.where((cent_h >= 1.0) & (cent_h < 1.06), "torso_mid", region)
    parts.append(([g.reshape(-1, 3) for g in grids], J.reshape(-1, 4), W.reshape(-1, 4), region, tris))

    # ---- arms
    for side in "LR":
        res = [arm_grid(P, side, sex=sex) for P in variants]
        grids = [r[0] for r in res]; t = res[0][1]
        nv, nu, _ = grids[0].shape
        J = np.zeros((nv, nu, 4), int); W = np.zeros((nv, nu, 4))
        for i, u in enumerate(t):
            if u < 0.12:
                a, b, f = "chest", f"upperarm_{side}", np.clip(0.4 + u / 0.12 * 0.6, 0, 1)
            elif u < 0.6:
                a, b, f = f"upperarm_{side}", f"forearm_{side}", np.clip((u - 0.5) / 0.1, 0, 1)
            else:
                a, b, f = f"forearm_{side}", f"hand_{side}", np.clip((u - 0.96) / 0.04, 0, 1)
            J[i, :, 0], J[i, :, 1] = JI[a], JI[b]; W[i, :, 0], W[i, :, 1] = 1 - f, f
        tris = grid_tris(nv, nu, flip=(side == "R"))
        tt = np.repeat(t, nu)[tris].mean(1)
        region = np.where(tt < 0.3, "sleeve", "arm")
        parts.append(([g.reshape(-1, 3) for g in grids], J.reshape(-1, 4), W.reshape(-1, 4), region, tris))
        # deltoid cap
        dl = []
        for P in variants:
            shift = P["sh_add"] * 0.9 + P["waist_add"] * 0.25 + P["belly"] * 0.35
            k = LIMB[sex][0]
            s = sphere(1, 16, 10).scale(0.062 * k * (1 + 0.6 * (P["arm"] - 1)), 0.07 * k, 0.06 * k * (1 + 0.5 * (P["arm"] - 1)))
            s.move((0.17 + shift) * (1 if side == "L" else -1), 1.43, 0)
            dl.append(s)
        nvt = len(dl[0].pos)
        Jd = np.tile([JI["chest"], JI[f"upperarm_{side}"], 0, 0], (nvt, 1)); Wd = np.tile([0.35, 0.65, 0, 0], (nvt, 1))
        parts.append(([d.pos for d in dl], Jd, Wd, np.full(len(dl[0].idx), "sleeve"), dl[0].idx))

    # ---- legs
    for side in "LR":
        res = [leg_grid(P, side, sex=sex) for P in variants]
        grids = [r[0] for r in res]; t = res[0][1]
        nv, nu, _ = grids[0].shape
        J = np.zeros((nv, nu, 4), int); W = np.zeros((nv, nu, 4))
        kt = 0.49 / 0.9
        for i, u in enumerate(t):
            if u < 0.1:
                a, b, f = "hips", f"thigh_{side}", np.clip(0.3 + u / 0.1 * 0.7, 0, 1)
            elif u < kt + 0.06:
                a, b, f = f"thigh_{side}", f"shin_{side}", np.clip((u - (kt - 0.05)) / 0.1, 0, 1)
            else:
                a, b, f = f"shin_{side}", f"foot_{side}", np.clip((u - 0.97) / 0.03, 0, 1)
            J[i, :, 0], J[i, :, 1] = JI[a], JI[b]; W[i, :, 0], W[i, :, 1] = 1 - f, f
        tris = grid_tris(nv, nu, flip=(side == "R"))
        tt = np.repeat(t, nu)[tris].mean(1)
        region = np.where(tt < 0.27, "thigh", "legwear")
        parts.append(([g.reshape(-1, 3) for g in grids], J.reshape(-1, 4), W.reshape(-1, 4), region, tris))

    # ---- neck
    res = [neck_grid(P) for P in variants]
    grids = [r[0] for r in res]; t = res[0][1]
    nv, nu, _ = grids[0].shape
    J = np.zeros((nv, nu, 4), int); W = np.zeros((nv, nu, 4))
    for i, u in enumerate(t):
        if u < 0.5:
            a, b, f = "chest", "neck", np.clip(u / 0.5, 0, 1)
        else:
            a, b, f = "neck", "head", np.clip((u - 0.6) / 0.4, 0, 1)
        J[i, :, 0], J[i, :, 1] = JI[a], JI[b]; W[i, :, 0], W[i, :, 1] = 1 - f, f
    tris = grid_tris(nv, nu, flip=True)
    parts.append(([g.reshape(-1, 3) for g in grids], J.reshape(-1, 4), W.reshape(-1, 4), np.full(len(tris), "neck"), tris))

    # ---- assemble, verify outward winding per part, compute normals & morph deltas
    prims = {}
    for grids, J, W, region, tris in parts:
        base_p = grids[0]
        c = base_p.mean(0)
        a, b, cc = base_p[tris[:, 0]], base_p[tris[:, 1]], base_p[tris[:, 2]]
        fn = np.cross(b - a, cc - a)
        if (np.einsum("ij,ij->i", fn, (a + b + cc) / 3 - c) > 0).mean() < 0.5:
            tris = tris[:, [0, 2, 1]]
        n0 = compute_normals(base_p, tris)
        tgts = []
        for gp in grids[1:]:
            tgts.append({"POSITION": gp - base_p, "NORMAL": compute_normals(gp, tris) - n0})
        for role in ROLES:
            sel = tris[region == role]
            if not len(sel):
                continue
            used, inv = np.unique(sel.reshape(-1), return_inverse=True)
            m = Mesh(base_p[used], inv.reshape(-1, 3), nrm=n0[used])
            m.joints = J[used]; m.weights = W[used]
            m.targets = [{k: v[used] for k, v in tg.items()} for tg in tgts]
            prims.setdefault(role, []).append(m)
    out = {}
    for role, ms in prims.items():
        m = combine(ms)
        m.joints = np.vstack([x.joints for x in ms]); m.weights = np.vstack([x.weights for x in ms])
        m.targets = [{k: np.vstack([x.targets[t][k] for x in ms]) for k in ("POSITION", "NORMAL")} for t in range(len(TARGETS))]
        m.weights = m.weights / m.weights.sum(1, keepdims=True)
        m.joints = np.where(m.weights > 0, m.joints, 0)  # unused influences point at joint 0 (glTF best practice)
        out[role] = m
    return out


# ------------------------------------------------------------ rigid parts
HEAD_R = {"male": (0.142, 0.172, 0.155), "female": (0.134, 0.164, 0.148)}  # cartoon proportions (~6 heads tall)


def trim(m, keep_fn):
    c = m.pos[m.idx].mean(1)
    k = keep_fn(c)
    sel = m.idx[k]
    used, inv = np.unique(sel.reshape(-1), return_inverse=True)
    out = Mesh(m.pos[used], inv.reshape(-1, 3), None if m.uv is None else m.uv[used], None if m.col is None else m.col[used], m.nrm[used])
    return out


def head_parts(sex):
    rx, ry, rz = HEAD_R[sex]
    h = sphere(1, 40, 28).scale(rx, ry, rz)
    # slight jaw taper and flatter face
    h.pos[:, 0] *= 1 - 0.18 * np.clip(-h.pos[:, 1] / ry, 0, 1) ** 1.5
    h.pos[:, 2] *= 1 - 0.1 * np.clip(h.pos[:, 2] / rz, 0, 1) ** 4
    h.recalc()
    fx, fy = rx * 1.08, ry * 1.05
    face = trim(h, lambda c: c[:, 2] > -0.02 * rz)
    face.uv = np.c_[0.5 + face.pos[:, 0] / (2 * fx), 0.5 - face.pos[:, 1] / (2 * fy)]
    back = trim(h, lambda c: c[:, 2] <= -0.02 * rz)
    # ears
    ears = combine([sphere(1, 10, 8).scale(0.016, 0.03, 0.022).move(s * rx * 0.98, -0.005, -0.005) for s in (1, -1)])
    return face, combine([back, ears])


def hair_cap(sex, front_line=0.42, back_low=-0.55, puff=1.08, seed=1):
    rx, ry, rz = HEAD_R[sex]
    cap = sphere(1, 36, 24).scale(rx * puff, ry * (puff + 0.02), rz * (puff + 0.04)).move(0, 0.008, -0.008)
    def keep(c):
        y = c[:, 1] / ry; z = c[:, 2] / rz; x = np.abs(c[:, 0]) / rx
        frontal = (z > 0.25) & (y < front_line + 0.25 * x)
        return (~frontal) & (y > back_low + 0.35 * np.clip(z, 0, 1))
    cap = trim(cap, keep)
    displace(cap, 0.006, 30, seed, 2)
    return cap


def hair_style(style, sex):
    rx, ry, rz = HEAD_R[sex]
    parts = []
    if style == "bald":
        return None
    if style in ("short", "short_spiky", "ape"):
        parts.append(hair_cap(sex, 0.5, -0.3, 1.07))
        if style in ("short_spiky", "ape"):
            rng = np.random.default_rng(3)
            for k in range(26 if style == "ape" else 18):
                a = rng.uniform(0, 2 * math.pi); el = rng.uniform(0.35, 1.3)
                d = np.array([math.cos(el) * math.cos(a), math.sin(el), math.cos(el) * math.sin(a) * 0.9 - 0.15])
                d /= np.linalg.norm(d)
                base = d * np.array([rx, ry, rz]) * 0.95
                tip = base + d * rng.uniform(0.05, 0.09) * (1.3 if style == "ape" else 1) + np.array([0, 0.015, -0.02])
                parts.append(sweep([base, (base + tip) / 2, tip], [0.028, 0.018, 0.002], 6))
    elif style in ("long_wavy", "long_straight", "shoulder_wavy"):
        parts.append(hair_cap(sex, 0.45, -0.2, 1.08))
        low = {"long_wavy": -0.42, "long_straight": -0.46, "shoulder_wavy": -0.24}[style]
        prof = [(0.001, low)] + [(rx * (1.12 + 0.18 * (1 - (y - low) / (0.05 - low))), y) for y in np.linspace(low + 0.02, 0.03, 12)] + [(rx * 1.05, 0.05)]
        shell = lathe(prof, 32, start_deg=20, sweep_deg=140, max_len=None).scale(1, 1, 0.9).move(0, 0, -0.02)
        if style != "long_straight":
            ang = np.arctan2(shell.pos[:, 2], shell.pos[:, 0])
            shell.pos[:, 0] *= 1 + 0.05 * np.sin(shell.pos[:, 1] * 40 + ang * 3)
            shell.pos[:, 2] *= 1 + 0.05 * np.sin(shell.pos[:, 1] * 40 + ang * 3)
            shell.recalc()
        back = combine([shell, shell.copy().apply(np.diag([1, 1, 1, 1.0]))])
        back.idx = np.vstack([shell.idx, shell.idx[:, [0, 2, 1]] + len(shell.pos)])  # double-sided curtain
        back.pos = np.vstack([shell.pos, shell.pos]); back.nrm = np.vstack([shell.nrm, -shell.nrm])
        parts.append(back)
    elif style in ("ponytail", "curly_ponytail"):
        parts.append(hair_cap(sex, 0.45, -0.35, 1.06))
        top = np.array([0, ry * 0.75, -rz * 0.85])
        path = [top, top + [0, 0.03, -0.06], top + [0, -0.06, -0.12], top + [0, -0.2, -0.13], top + [0, -0.3, -0.1]]
        if style == "ponytail":
            parts.append(sweep(path, [0.04, 0.045, 0.04, 0.03, 0.008], 12))
            parts.append(torus(0.035, 0.012, 14, 8).apply(R("x", 70)).move(*(top + [0, 0.01, -0.02])))
        else:
            rng = np.random.default_rng(5)
            for k in range(16):
                p = np.array(path[1]) + (np.array(path[-1]) - path[1]) * rng.uniform(0, 1) + rng.uniform(-0.04, 0.04, 3)
                parts.append(sphere(rng.uniform(0.035, 0.055), 10, 8).move(*p))
    elif style == "short_curly":
        parts.append(hair_cap(sex, 0.4, -0.5, 1.1))
        rng = np.random.default_rng(9)
        for k in range(34):
            a = rng.uniform(0, 2 * math.pi); el = rng.uniform(-0.7, 1.2)
            d = np.array([math.cos(el) * math.cos(a), math.sin(el), math.cos(el) * math.sin(a)])
            if d[2] > 0.45 and d[1] < 0.6:
                continue
            parts.append(sphere(rng.uniform(0.035, 0.05), 10, 8).move(*(d * np.array([rx, ry, rz]) * 1.08)))
    return combine(parts)


HAIR_STYLES = ["short", "short_spiky", "ape", "long_wavy", "long_straight", "shoulder_wavy", "ponytail", "curly_ponytail", "short_curly"]


# ------------------------------------------------------------- animation
def quat_euler(x, y, z):
    """Degrees; R = Ry * Rx * Rz. Returns [x, y, z, w]."""
    def q(axis, d):
        a = math.radians(d) / 2; s = math.sin(a)
        v = [0, 0, 0]; v["xyz".index(axis)] = s
        return np.array(v + [math.cos(a)])
    def mul(a, b):
        x1, y1, z1, w1 = a; x2, y2, z2, w2 = b
        return np.array([w1 * x2 + x1 * w2 + y1 * z2 - z1 * y2, w1 * y2 - x1 * z2 + y1 * w2 + z1 * x2,
                         w1 * z2 + x1 * y2 - y1 * x2 + z1 * w2, w1 * w2 - x1 * x2 - y1 * y2 - z1 * z2])
    return mul(mul(q("y", y), q("x", x)), q("z", z))


def S(t, f=1.0, ph=0.0):
    return math.sin(2 * math.pi * (f * t + ph))


def pose_idle(t):
    b = S(t, 0.5)
    return {"chest": (1.5 * b, 0, 0), "upperarm_L": (0, 0, 6), "upperarm_R": (0, 0, -6), "forearm_L": (-8, 0, 0), "forearm_R": (-8, 0, 0),
            "head": (-2 * b, 0, 0)}, (0, 0.004 * b, 0)


def pose_jog(t, female=False):
    c = S(t)  # one cycle per clip second-normalised
    c2 = S(t, 2)
    p = {
        "spine": (8, 6 * c, 0), "chest": (4, -10 * c, 0), "head": (-10, 6 * c, 0),
        "thigh_L": (-38 * c - 5, 0, 0), "thigh_R": (38 * c - 5, 0, 0),
        "shin_L": (45 + 35 * max(0, -S(t, 1, 0.25)), 0, 0), "shin_R": (45 + 35 * max(0, S(t, 1, 0.25)), 0, 0),
        "foot_L": (-10 * c, 0, 0), "foot_R": (10 * c, 0, 0),
        "upperarm_L": (38 * c, 0, 10), "upperarm_R": (-38 * c, 0, -10),
        "forearm_L": (-85 - 10 * c, 0, 0), "forearm_R": (-85 + 10 * c, 0, 0),
        "hips": (0, -8 * c, 0),
    }
    return p, (0, 0.04 * abs(c2) - 0.03, 0)


def pose_catwalk(t, power=0.0):
    """Female runway walk, a dedicated cycle (not the male jog). Feet cross toward the centre line,
    hips sway over the stance leg, shoulders back, chin level. power=0: relaxed runway strut;
    power=1: athletic power-catwalk (longer stride, knee lift, driving arms) on the same beat and
    phase, so the renderer can blend the two continuously as fitness grows."""
    c = S(t)
    fL, fR = max(0.0, c), max(0.0, -c)          # which leg is swinging forward
    liftL, liftR = max(0.0, S(t, 1, 0.25)), max(0.0, -S(t, 1, 0.25))
    stride = 30 + 7 * power
    sway = 9 * (1 - 0.3 * power)
    p = {
        "hips": (0, -10 * c, sway * c), "spine": (-3 - 2 * power, 5 * c, -0.6 * sway * c),
        "chest": (-5 - 2 * power, -7 * c, -0.35 * sway * c), "head": (3 - 2 * power, 5 * c, 0.25 * sway * c),
        # cross-over: the forward-swinging thigh adducts toward the midline
        "thigh_L": (-stride * c - 4 - 14 * power * fL, 0, -5 - 7 * fL), "thigh_R": (stride * c - 4 - 14 * power * fR, 0, 5 + 7 * fR),
        "shin_L": (16 + (30 + 35 * power) * liftR, 0, 0), "shin_R": (16 + (30 + 35 * power) * liftL, 0, 0),
        "foot_L": (-10 * c + 8 * fL, 0, 0), "foot_R": (10 * c + 8 * fR, 0, 0),
        # arms: loose runway swing that turns into a bent-elbow drive with power
        "upperarm_L": ((22 + 18 * power) * c, 0, 10), "upperarm_R": (-(22 + 18 * power) * c, 0, -10),
        "forearm_L": (-22 - 55 * power + 10 * c, 0, 0), "forearm_R": (-22 - 55 * power - 10 * c, 0, 0),
        "hand_L": (0, 0, 12 * (1 - power)), "hand_R": (0, 0, -12 * (1 - power)),
    }
    return p, ((0.028 - 0.01 * power) * c, (0.018 + 0.02 * power) * abs(S(t, 2)) - 0.015, 0)


def pose_jump(t):
    # t in [0, 1]: crouch, launch, tuck, land
    up = math.sin(math.pi * t)
    p = {"thigh_L": (-60 * up, 0, 0), "thigh_R": (-45 * up, 0, 0), "shin_L": (90 * up, 0, 0), "shin_R": (70 * up, 0, 0),
         "upperarm_L": (-150 * up, 0, 20), "upperarm_R": (-150 * up, 0, -20), "forearm_L": (-20, 0, 0), "forearm_R": (-20, 0, 0),
         "spine": (10 * up, 0, 0), "head": (-15 * up, 0, 0)}
    return p, (0, 0.05 * up, 0)


def pose_slide(t):
    k = math.sin(math.pi * t) ** 0.5
    p = {"spine": (-35 * k, 0, 0), "chest": (-10 * k, 0, 0), "head": (25 * k, 0, 0),
         "thigh_L": (-80 * k, 0, 0), "thigh_R": (-20 * k, 0, 0), "shin_L": (20 * k, 0, 0), "shin_R": (100 * k, 0, 0),
         "upperarm_L": (-30 * k, 0, 45 * k), "upperarm_R": (-30 * k, 0, -45 * k)}
    return p, (0, -0.45 * k, 0)


def pose_collect(t):
    k = math.sin(math.pi * t)
    return {"upperarm_R": (-120 * k, 0, -15), "forearm_R": (-40 * k, 0, 0), "hand_R": (0, 0, -20 * k), "head": (-5 * k, -10 * k, 0),
            "upperarm_L": (-60 * k, 0, 25 * k), "forearm_L": (-90 * k, 0, 0)}, (0, 0.02 * k, 0)


def pose_victory(t):
    beat = S(t, 2)
    hop = max(0, S(t, 2)) ** 2
    flex = 1 if (t % 2) > 1.2 else 0
    a = abs(S(t, 1))
    p = {"spine": (-5, 10 * S(t, 1), 0), "chest": (-6, 8 * S(t, 1), 0), "head": (-12 + 6 * beat, 12 * S(t, 1), 0),
         "upperarm_L": (-170 * (1 - flex) * (0.6 + 0.4 * max(0, beat)), 0, 20 + 70 * flex), "upperarm_R": (-170 * (1 - flex) * (0.6 + 0.4 * max(0, -beat)), 0, -20 - 70 * flex),
         "forearm_L": (-30 - 100 * flex, 0, 0), "forearm_R": (-30 - 100 * flex, 0, 0),
         "thigh_L": (-25 * hop, 0, 8), "thigh_R": (-25 * hop, 0, -8), "shin_L": (40 * hop, 0, 0), "shin_R": (40 * hop, 0, 0),
         "hips": (0, 15 * S(t, 1), 0)}
    return p, (0, 0.12 * hop, 0)


def pose_style(t):
    sway = S(t, 1)
    spin = (t % 4) / 4
    p = {"hips": (0, 360 * max(0, (spin - 0.75) * 4) if spin > 0.75 else 0, 14 * sway), "spine": (0, 0, -10 * sway), "chest": (-4, 0, -8 * sway),
         "head": (0, 10 * sway, 6 * sway),
         "upperarm_L": (-120 - 30 * S(t, 1), 0, 40), "upperarm_R": (-40 + 20 * S(t, 1), 0, -30 - 20 * sway),
         "forearm_L": (-40, 0, 0), "forearm_R": (-80, 0, 0), "hand_L": (0, 0, 20 * sway), "hand_R": (0, 0, -20 * sway),
         "thigh_L": (-10 * max(0, sway), 0, -4 - 14 * sway), "thigh_R": (-10 * max(0, -sway), 0, 4 - 14 * sway),
         "shin_L": (20 * max(0, sway), 0, 0), "shin_R": (20 * max(0, -sway), 0, 0)}
    return p, (0.06 * sway, 0.02 * abs(S(t, 2)), 0)


def pose_twerk(t, male=False):
    """Cartoon twerk: knees bent, hips pushed back, torso forward, hands toward knees, quick rhythmic
    pelvis pops with a slower side-to-side sway. Thighs counter-rotate so the feet stay planted."""
    pop = S(t, 3.5)          # fast pelvis pulse
    side = S(t, 0.875)       # slow side-to-side sway
    hx = -20 + 14 * pop
    hz = 8 * side * (1.4 if male else 1.0)
    p = {"hips": (hx, 6 * side, hz),
         "spine": (46 - 8 * pop, 0, -0.6 * hz), "chest": (10, -6 * side, 0), "head": (-38, 12 * side, 5 * pop * (1 if male else 0.5)),
         "thigh_L": (-50 - (hx + 20), 0, 20 - hz), "thigh_R": (-50 - (hx + 20), 0, -20 - hz),
         "shin_L": (82, 0, 0), "shin_R": (82, 0, 0), "foot_L": (-25, 0, 0), "foot_R": (-25, 0, 0),
         "upperarm_L": (-45, 0, 14), "upperarm_R": (-45, 0, -14), "forearm_L": (-12, 0, 0), "forearm_R": (-12, 0, 0)}
    if male:  # comedic extra: elbows flap every other bar
        flap = max(0, S(t, 0.5)) * S(t, 4)
        p["upperarm_L"] = (-45 - 25 * flap, 0, 14 + 55 * abs(flap)); p["upperarm_R"] = (-45 - 25 * flap, 0, -14 - 55 * abs(flap))
        p["forearm_L"] = (-12 - 60 * abs(flap), 0, 0); p["forearm_R"] = (-12 - 60 * abs(flap), 0, 0)
    return p, (0.02 * side, -0.2 + 0.02 * pop, -0.12)


def blend_in(pose_fn, dur, fade=0.35):
    """Wrap a looping dance so it starts from the run pose: the clip opens with a short ease from neutral."""
    def f(t):
        p, tr = pose_fn(t)
        k = min(1.0, t / fade)
        k = k * k * (3 - 2 * k)
        return {j: tuple(v * k for v in e) for j, e in p.items()}, tuple(v * k for v in tr)
    return f


gait.configure(REST)

CLIPS_MALE = [
    ("idle", 2.4, lambda t: gait.idle(t / 2.4), True),
    ("run", gait.JOG.T, lambda t: gait.locomotion(gait.JOG, t / gait.JOG.T, "jog"), True),
    ("jump", 0.7, lambda t: gait.jump(t / 0.7), False),
    ("slide", 0.8, lambda t: gait.slide(t / 0.8), False),
    ("collect", 0.4, lambda t: pose_collect(t / 0.4), False),
    ("dance_fit", 2.0, blend_in(lambda t: gait.victory(t / 2.0), 2.0), True),
    ("dance_funny", 2.0, blend_in(lambda t: gait.twerk(t / 2.0, True), 2.0), True),
]
CLIPS_FEMALE = [
    ("idle", 2.4, lambda t: gait.idle(t / 2.4), True),
    ("run", gait.CATWALK.T, lambda t: gait.locomotion(gait.CATWALK, t / gait.CATWALK.T, "catwalk"), True),
    ("run_athletic", gait.CATWALK_POWER.T, lambda t: gait.locomotion(gait.CATWALK_POWER, t / gait.CATWALK_POWER.T, "catwalk", 1.0), True),
    ("jump", 0.7, lambda t: gait.jump(t / 0.7), False),
    ("slide", 0.8, lambda t: gait.slide(t / 0.8), False),
    ("collect", 0.4, lambda t: pose_collect(t / 0.4), False),
    ("dance_fit", 2.4, blend_in(lambda t: gait.style_dance(t / 2.4), 2.4), True),
    ("dance_funny", 2.0, blend_in(lambda t: gait.twerk(t / 2.0, False), 2.0), True),
]


# ------------------------------------------------------------------ build
def placeholder_face():
    from PIL import Image
    return Image.new("RGB", (64, 64), (230, 180, 150))


def placeholder_atlas():
    """A neutral atlas is embedded so the GLB stands alone; the game swaps in the avatar's own one."""
    return skin_tex.paint(dict(skin=(0.93, 0.66, 0.46), hair=(0.22, 0.14, 0.10), top=(0.12, 0.12, 0.15),
                               bottoms=(0.14, 0.14, 0.17), shoe=(0.10, 0.10, 0.12)), "male", None).resize((256, 256))


ROLE_REGION = {"torso_shoulder": "torso", "torso_upper": "torso", "torso_mid": "torso", "torso_lower": "torso",
               "neck": "torso", "sleeve": "arm", "arm": "arm", "thigh": "leg", "legwear": "leg"}
AXIS_X = {"torso": 0.0, "arm": 0.235, "leg": 0.10, "head": 0.0}


def atlas_uv(m, region):
    """Cylindrical projection into the atlas rect: u goes around the part (front = centre of the
    rect), v runs top to bottom. Baked shading and the face line up with the geometry this way."""
    x0, y0, x1, y1 = skin_tex.ATLAS[region]
    ax = AXIS_X.get(region, 0.0)
    p = m.pos
    cx = ax * np.sign(p[:, 0]) if ax else 0.0
    ang = np.arctan2(p[:, 0] - cx, np.maximum(np.abs(p[:, 2]), 1e-6) * np.sign(p[:, 2] + 1e-9))
    u = 0.5 + ang / (2 * math.pi)
    if region in skin_tex.SPAN:
        top, bot = skin_tex.SPAN[region]
    else:
        top, bot = p[:, 1].max() + 1e-6, p[:, 1].min() - 1e-6
    v = (top - p[:, 1]) / (top - bot)
    pad = 0.004
    m.uv = np.c_[x0 + pad + np.clip(u, 0, 1) * (x1 - x0 - 2 * pad), y0 + pad + np.clip(v, 0, 1) * (y1 - y0 - 2 * pad)]
    return m


OUTLINE_W = 0.0125  # metres: ink line thickness for the cartoon look


def hull(m, w):
    """Inverted-hull outline: the mesh pushed out along its normals with flipped winding, so only its back
    faces show as a dark rim around the silhouette. Keeps skin weights and morph targets, so the line follows
    every animation and grows with the belly / curves morphs."""
    o = m.copy()
    # open edges (waistbands, sleeve and neck openings) get no offset, so the shell never pokes out as a fringe
    e = np.sort(np.concatenate([m.idx[:, [0, 1]], m.idx[:, [1, 2]], m.idx[:, [2, 0]]]), axis=1)
    uniq, cnt = np.unique(e, axis=0, return_counts=True)
    boundary = np.zeros(len(m.pos), bool)
    boundary[uniq[cnt == 1].ravel()] = True
    # also fade one ring in from the boundary for a smooth taper
    near = np.zeros(len(m.pos), bool)
    tri_b = boundary[m.idx].any(axis=1)
    near[m.idx[tri_b].ravel()] = True
    k = np.where(boundary, 0.0, np.where(near, 0.4, 1.0))[:, None]
    o.pos = o.pos + o.nrm * w * k
    o.idx = o.idx[:, ::-1].copy()
    o.uv = None; o.col = None
    for t in o.targets:
        t.pop("NORMAL", None)
    return o


def build_character(sex, out_path, scale=None):
    sc = scale if scale is not None else (1.0 if sex == "male" else 0.95)
    b = GltfBuilder()
    # One unlit, textured material for the whole character: the face and the body are then drawn
    # in exactly the same way, which is what stops the head reading as a pasted-on portrait.
    atlas = b.texture(png_bytes(placeholder_atlas()), repeat=False)
    skin_mat = b.material("character", (1, 1, 1, 1), roughness=0.9, texture=atlas, unlit=True)
    mats = {r: skin_mat for r in ROLES}
    for extra in ("skin", "face", "hair", "hand", "shoe", "sole", "accent"):
        mats[extra] = skin_mat

    # skeleton nodes (scaled)
    rest = {k: np.array(v) * sc for k, v in REST.items()}
    nodes = {}
    for j in JOINTS:
        par = PARENT[j]
        local = rest[j] - (rest[par] if par else 0)
        nodes[j] = b.node(j, t=local)
    for j in JOINTS:
        if PARENT[j]:
            b.add_child(nodes[PARENT[j]], nodes[j])
    root = b.node("character_root", children=[nodes["hips"]], root=True)
    ibm = []
    for j in JOINTS:
        M = np.eye(4); M[:3, 3] = -rest[j]
        ibm.append(M.T.reshape(-1))  # column-major
    skin = b.skin([nodes[j] for j in JOINTS], ibm, skeleton=nodes["hips"])

    body = build_body(sex)
    order = [r for r in ROLES if r in body]
    prims = []
    for role in order:
        m = body[role]
        atlas_uv(m, ROLE_REGION[role])
        m.pos *= sc
        for t in m.targets:
            t["POSITION"] = t["POSITION"] * sc
        prims.append((m, mats[role]))
    # inked cartoon outline: inverted-hull shells after the coloured primitives (indices 0..8 stay the recolourable roles)
    outline_mat = b.material("outline", (0.05, 0.035, 0.08, 1), unlit=True)
    prims += [(hull(m, OUTLINE_W * sc), outline_mat) for m, _ in list(prims)]
    body_mesh = b.mesh("body", prims, target_names=TARGETS)
    b.node("body", mesh=body_mesh, skin=skin, root=True)  # skinned meshes must be scene roots

    def rigid(name, joint, mesh_list, offset=(0, 0, 0), outline=True):
        ms = []
        for m, mt in mesh_list:
            m = m.copy()
            atlas_uv(m, {"face": "head", "skin": "head", "hair": "hair", "hand": "hand",
                         "shoe": "shoe", "sole": "sole", "accent": "band"}[mt])
            m.pos = m.pos * sc; ms.append((m, mats[mt]))
        if outline:
            ms += [(hull(m, OUTLINE_W * 0.8 * sc), outline_mat) for m, _ in list(ms)]
        mi = b.mesh(name, ms)
        n = b.node(name, mesh=mi, t=np.array(offset) * sc)
        b.add_child(nodes[joint], n)
        return n

    head_off = (0, 0.12, 0.012)
    face, back = head_parts(sex)
    rigid("head", "head", [(face, "face"), (back, "skin")], head_off)
    for style in HAIR_STYLES:
        h = hair_style(style, sex)
        if h is not None:
            rigid("hair_" + style, "head", [(h, "hair")], head_off)
    for side, sg in (("L", 1), ("R", -1)):
        hand = superquad(0.04, 0.062, 0.03, 0.7, 0.8, 16, 12).move(0.005 * sg, -0.05, 0.0)
        thumb = superquad(0.012, 0.025, 0.012, 0.8, 0.8, 8, 6).apply(R("z", -25 * sg)).move(-0.02 * sg * -1, -0.025, 0.02)
        rigid("hand_" + side, "hand_" + side, [(combine([hand, thumb]), "hand")])
        band = torus(0.04, 0.015, 18, 8).move(0, 0.045, 0)
        rigid("wristband_" + side, "hand_" + side, [(band, "accent")], outline=False)
        shoe = superquad(0.058, 0.046, 0.135, 0.35, 0.6, 20, 12).move(0, -0.035, 0.05)
        sole = superquad(0.062, 0.015, 0.14, 0.25, 0.6, 20, 6).move(0, -0.075, 0.05)
        rigid("shoe_" + side, "foot_" + side, [(shoe, "shoe"), (sole, "sole")])

    # animations
    fps = 30
    clips = CLIPS_MALE if sex == "male" else CLIPS_FEMALE
    for name, dur, fn, loop in clips:
        n = max(2, int(round(dur * fps)) + 1)
        times = np.linspace(0, dur, n)
        rots = {j: [] for j in JOINTS}
        trans = []
        for tt in times:
            pose, tr = fn(tt)
            for j in JOINTS:
                e = pose.get(j, (0, 0, 0))
                rots[j].append(quat_euler(*e))
            trans.append(rest["hips"] + np.array(tr) * sc)
        if loop:  # make the loop seam exact
            for j in JOINTS:
                rots[j][-1] = rots[j][0]
            trans[-1] = trans[0]
        ch = [(nodes[j], "rotation", times, np.array(rots[j])) for j in JOINTS]
        ch.append((nodes["hips"], "translation", times, np.array(trans)))
        b.animation(name, ch)
    size = b.write(out_path)
    return size, {r: sum(len(m.idx) for m, _ in [(body[r], 0)]) for r in order}
