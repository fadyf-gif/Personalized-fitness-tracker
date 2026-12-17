"""Procedural mesh modelling helpers (numpy). Every generator returns a Mesh with smooth normals."""
import math

import numpy as np


class Mesh:
    def __init__(self, pos, idx, uv=None, col=None, nrm=None):
        self.pos = np.asarray(pos, np.float64).reshape(-1, 3)
        self.idx = np.asarray(idx, np.int64).reshape(-1, 3)
        self.uv = None if uv is None else np.asarray(uv, np.float64).reshape(-1, 2)
        self.col = None if col is None else np.asarray(col, np.float64).reshape(-1, 4)
        self.nrm = compute_normals(self.pos, self.idx) if nrm is None else np.asarray(nrm, np.float64)
        self.joints = None
        self.weights = None
        self.targets = []

    def copy(self):
        m = Mesh(self.pos.copy(), self.idx.copy(), None if self.uv is None else self.uv.copy(),
                 None if self.col is None else self.col.copy(), self.nrm.copy())
        m.joints = None if self.joints is None else self.joints.copy()
        m.weights = None if self.weights is None else self.weights.copy()
        m.targets = [{k: v.copy() for k, v in t.items()} for t in self.targets]
        return m

    # transforms -----------------------------------------------------------
    def apply(self, M):
        M = np.asarray(M, np.float64)
        p = np.c_[self.pos, np.ones(len(self.pos))] @ M.T
        self.pos = p[:, :3]
        N = np.linalg.inv(M[:3, :3]).T
        n = self.nrm @ N.T
        self.nrm = n / np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-12)
        for t in self.targets:
            t["POSITION"] = t["POSITION"] @ M[:3, :3].T
            if "NORMAL" in t:
                t["NORMAL"] = t["NORMAL"] @ N.T
        return self

    def move(self, x=0, y=0, z=0):
        return self.apply(T(x, y, z))

    def scale(self, sx, sy=None, sz=None):
        return self.apply(S(sx, sx if sy is None else sy, sx if sz is None else sz))

    def rot(self, axis, deg):
        return self.apply(R(axis, deg))

    def color(self, rgba):
        c = list(rgba) + ([1.0] if len(rgba) == 3 else [])
        self.col = np.tile(np.asarray(c, np.float64), (len(self.pos), 1))
        return self

    def recalc(self):
        self.nrm = compute_normals(self.pos, self.idx)
        return self

    @property
    def tris(self):
        return len(self.idx)


def T(x, y, z):
    M = np.eye(4); M[:3, 3] = (x, y, z); return M


def S(x, y, z):
    return np.diag([x, y, z, 1.0])


def R(axis, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    M = np.eye(4)
    if axis == "x":
        M[1:3, 1:3] = [[c, -s], [s, c]]
    elif axis == "y":
        M[0, 0], M[0, 2], M[2, 0], M[2, 2] = c, s, -s, c
    else:
        M[0:2, 0:2] = [[c, -s], [s, c]]
    return M


def compute_normals(pos, idx, weld=1e-5):
    """Area-weighted smooth normals; vertices at the same position (UV seams) share a normal."""
    pos = np.asarray(pos); idx = np.asarray(idx)
    key = np.round(pos / weld).astype(np.int64)
    _, inv = np.unique(key, axis=0, return_inverse=True)
    inv = inv.reshape(-1)
    a, b, c = pos[idx[:, 0]], pos[idx[:, 1]], pos[idx[:, 2]]
    fn = np.cross(b - a, c - a)
    acc = np.zeros((inv.max() + 1, 3))
    for k in range(3):
        np.add.at(acc, inv[idx[:, k]], fn)
    n = acc[inv]
    ln = np.linalg.norm(n, axis=1, keepdims=True)
    n = np.where(ln > 1e-12, n / np.maximum(ln, 1e-12), np.array([0, 1.0, 0]))
    return n


def combine(meshes):
    pos, idx, uv, col, nrm = [], [], [], [], []
    has_uv = any(m.uv is not None for m in meshes)
    has_col = any(m.col is not None for m in meshes)
    off = 0
    for m in meshes:
        pos.append(m.pos); nrm.append(m.nrm); idx.append(m.idx + off); off += len(m.pos)
        if has_uv:
            uv.append(m.uv if m.uv is not None else np.zeros((len(m.pos), 2)))
        if has_col:
            col.append(m.col if m.col is not None else np.ones((len(m.pos), 4)))
    out = Mesh(np.vstack(pos), np.vstack(idx), np.vstack(uv) if has_uv else None,
               np.vstack(col) if has_col else None, np.vstack(nrm))
    return out


# ------------------------------------------------------------------ generators
def grid_mesh(P, closed_u=True, cap_start=False, cap_end=False, uv=None):
    """P: (nv, nu, 3) grid of points (rows = v). Builds quads; optional pole caps."""
    nv, nu, _ = P.shape
    pos = P.reshape(-1, 3)
    if uv is None:
        uu, vv = np.meshgrid(np.linspace(0, 1, nu), np.linspace(0, 1, nv))
        uv = np.c_[uu.reshape(-1), vv.reshape(-1)]
    idx = []
    for j in range(nv - 1):
        for i in range(nu - 1):
            a = j * nu + i; b = a + 1; c = a + nu; d = c + 1
            idx += [[a, c, b], [b, c, d]]
    pos = list(pos); uvl = list(uv)
    if cap_start:
        ci = len(pos); pos.append(P[0].mean(0)); uvl.append([0.5, 0.0])
        for i in range(nu - 1):
            idx.append([ci, i, i + 1])
    if cap_end:
        ci = len(pos); pos.append(P[-1].mean(0)); uvl.append([0.5, 1.0])
        base = (nv - 1) * nu
        for i in range(nu - 1):
            idx.append([ci, base + i + 1, base + i])
    return Mesh(np.array(pos), np.array(idx), np.array(uvl))


def densify(profile, max_len):
    out = [profile[0]]
    for a, b in zip(profile[:-1], profile[1:]):
        n = max(1, int(math.ceil(math.dist(a, b) / max_len)))
        out += [(a[0] + (b[0] - a[0]) * k / n, a[1] + (b[1] - a[1]) * k / n) for k in range(1, n + 1)]
    return out


def lathe(profile, seg=32, cap_start=False, cap_end=False, start_deg=0, sweep_deg=360, max_len=0.04):
    """profile: list of (radius, y) tracing the silhouette from bottom to top. Revolved around +Y, faces outward.
    Long profile segments are subdivided so vertex colours (labels, bands) have vertices to live on."""
    prof = np.asarray(densify(list(map(tuple, profile)), max_len) if max_len else profile, np.float64)
    th = np.radians(np.linspace(start_deg, start_deg + sweep_deg, seg + 1))
    P = np.zeros((len(prof), seg + 1, 3))
    P[:, :, 0] = prof[:, :1] * np.cos(th)[None, :]
    P[:, :, 2] = -prof[:, :1] * np.sin(th)[None, :]
    P[:, :, 1] = prof[:, 1:2]
    m = grid_mesh(P, cap_start=cap_start, cap_end=cap_end)
    m.idx = m.idx[:, [0, 2, 1]]  # outward-facing (CCW) winding
    return m.recalc()


def sphere(r=1.0, seg=24, rings=16, rx=None, ry=None, rz=None):
    t = np.linspace(-math.pi / 2, math.pi / 2, rings + 1)
    m = lathe([(math.cos(a), math.sin(a)) for a in t], seg, max_len=None)
    return m.scale((rx or r), (ry or r), (rz or r))


def superquad(rx, ry, rz, e1=0.3, e2=0.3, seg=24, rings=16):
    """Superellipsoid: rounded box (small e) to sphere (e=1)."""
    def f(w, m):
        return np.sign(np.cos(w)) * np.abs(np.cos(w)) ** m, np.sign(np.sin(w)) * np.abs(np.sin(w)) ** m
    eta = np.linspace(-math.pi / 2, math.pi / 2, rings + 1)
    om = np.linspace(-math.pi, math.pi, seg + 1)
    E, O = np.meshgrid(eta, om, indexing="ij")
    ce, se = f(E, e1); co, so = f(O, e2)
    P = np.stack([rx * ce * co, ry * se, rz * ce * so], -1)
    return grid_mesh(P)


def cylinder(r=1.0, h=1.0, seg=24, r2=None, caps=True):
    r2 = r if r2 is None else r2
    m = lathe([(0.0, 0), (r, 0), (r2, h), (0.0, h)], seg) if caps else lathe([(r, 0), (r2, h)], seg)
    if caps:  # hard edges at caps
        bottom = lathe([(0.0, 0), (r, 0)], seg); side = lathe([(r, 0), (r2, h)], seg); top = lathe([(r2, h), (0.0, h)], seg)
        return combine([bottom, side, top])
    return m


def torus(R=1.0, r=0.3, seg=32, rings=16):
    t = np.linspace(0, 2 * math.pi, rings + 1)
    prof = [(R + r * math.cos(a), r * math.sin(a)) for a in t]
    return lathe(prof, seg, max_len=None)


def box(w, h, d):
    """Hard-edged box centred at origin."""
    faces = []
    for axis, sgn in [(0, 1), (0, -1), (1, 1), (1, -1), (2, 1), (2, -1)]:
        n = np.zeros(3); n[axis] = sgn
        u = np.zeros(3); u[(axis + 1) % 3] = 1
        v = np.cross(n, u)
        half = np.array([w, h, d]) / 2
        c = n * half
        pts = [c + (su * u + sv * v) * half for su, sv in [(-1, -1), (1, -1), (1, 1), (-1, 1)]]
        m = Mesh(np.array(pts), np.array([[0, 1, 2], [0, 2, 3]]), np.array([[0, 0], [1, 0], [1, 1], [0, 1]]),
                 nrm=np.tile(n, (4, 1)))
        if np.dot(np.cross(pts[1] - pts[0], pts[2] - pts[0]), n) < 0:
            m.idx = m.idx[:, [0, 2, 1]]
        faces.append(m)
    return combine(faces)


def sweep(path, radii, seg=16, cap=True, scale_xz=None):
    """Tube along a 3D polyline with per-point radius (parallel-transport frames)."""
    path = np.asarray(path, np.float64); radii = np.broadcast_to(np.asarray(radii, np.float64), (len(path),))
    tang = np.gradient(path, axis=0); tang /= np.linalg.norm(tang, axis=1, keepdims=True)
    ref = np.array([0, 1.0, 0]) if abs(tang[0][1]) < 0.9 else np.array([1.0, 0, 0])
    nrm = np.cross(tang[0], ref); nrm /= np.linalg.norm(nrm)
    frames = []
    for t in tang:
        nrm = nrm - t * np.dot(nrm, t); nrm /= np.linalg.norm(nrm)
        frames.append((nrm.copy(), np.cross(t, nrm)))
    th = np.linspace(0, 2 * math.pi, seg + 1)
    P = np.zeros((len(path), seg + 1, 3))
    for k, (p, (n, b)) in enumerate(zip(path, frames)):
        sx, sz = (1.0, 1.0) if scale_xz is None else scale_xz
        P[k] = p + radii[k] * (np.cos(th)[:, None] * n * sx + np.sin(th)[:, None] * b * sz)
    m = grid_mesh(P, cap_start=cap, cap_end=cap)
    m.idx = m.idx[:, [0, 2, 1]]
    return m.recalc()


def extrude(poly2d, h, bevel=0.0):
    """Extrude a CCW 2D polygon (x, z) upward along +Y by h, with flat caps (fan, convex shapes)."""
    poly = np.asarray(poly2d, np.float64); n = len(poly)
    side_p, side_i, side_n = [], [], []
    for i in range(n):
        a, b = poly[i], poly[(i + 1) % n]
        e = b - a; nn = np.array([e[1], 0, -e[0]]); nn /= np.linalg.norm(nn)
        base = len(side_p)
        side_p += [[a[0], 0, a[1]], [b[0], 0, b[1]], [b[0], h, b[1]], [a[0], h, a[1]]]
        side_n += [nn] * 4
        side_i += [[base, base + 2, base + 1], [base, base + 3, base + 2]]
    sides = Mesh(np.array(side_p), np.array(side_i), np.zeros((len(side_p), 2)), nrm=np.array(side_n))
    c = poly.mean(0)
    top_p = [[c[0], h, c[1]]] + [[p[0], h, p[1]] for p in poly]
    top_i = [[0, i + 1, (i + 1) % n + 1] for i in range(n)]
    top = Mesh(np.array(top_p), np.array(top_i)[:, [0, 2, 1]], np.c_[np.array(top_p)[:, 0], np.array(top_p)[:, 2]], nrm=np.tile([0, 1.0, 0], (n + 1, 1)))
    bot = Mesh(np.array(top_p) * [1, 0, 1], np.array(top_i), np.c_[np.array(top_p)[:, 0], np.array(top_p)[:, 2]], nrm=np.tile([0, -1.0, 0], (n + 1, 1)))
    m = combine([sides, top, bot])
    if np.dot(np.cross(m.pos[sides.idx[0][1]] - m.pos[sides.idx[0][0]], m.pos[sides.idx[0][2]] - m.pos[sides.idx[0][0]]), side_n[0]) < 0:
        pass
    return m


# ----------------------------------------------------------------- deformation
def value_noise3(p, seed=0, freq=1.0):
    """Cheap smooth 3D value noise in [-1, 1]."""
    rng = np.random.default_rng(seed)
    perm = rng.integers(0, 2 ** 31, size=(4096,))
    q = p * freq
    i0 = np.floor(q).astype(np.int64); f = q - i0
    f = f * f * (3 - 2 * f)
    def h(ix, iy, iz):
        k = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791)
        return (perm[k % 4096] % 2048) / 1023.5 - 1.0
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[:, 0] if dx else 1 - f[:, 0]) * (f[:, 1] if dy else 1 - f[:, 1]) * (f[:, 2] if dz else 1 - f[:, 2])
                out = out + w * h(i0[:, 0] + dx, i0[:, 1] + dy, i0[:, 2] + dz)
    return out


def displace(m, amount, freq=3.0, seed=0, octaves=2):
    d = np.zeros(len(m.pos)); a = amount; fr = freq
    for o in range(octaves):
        d += a * value_noise3(m.pos, seed + o, fr); a *= 0.5; fr *= 2.1
    m.pos = m.pos + m.nrm * d[:, None]
    return m.recalc()


def vertex_color_fn(m, fn):
    """fn(pos, nrm) -> (N,3|4) colours."""
    c = np.asarray(fn(m.pos, m.nrm), np.float64)
    if c.shape[1] == 3:
        c = np.c_[c, np.ones(len(c))]
    m.col = c
    return m
