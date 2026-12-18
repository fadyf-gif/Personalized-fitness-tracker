"""Software renderer for checking a textured GLB locally (unlit, z-buffered, perspective-correct)."""
import json
import math
import struct
import sys

import numpy as np
from PIL import Image

COMP = {5120: "b", 5121: "B", 5122: "h", 5123: "H", 5125: "I", 5126: "f"}
NUM = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}


def load_glb(path):
    d = open(path, "rb").read()
    jl = struct.unpack("<I", d[12:16])[0]
    j = json.loads(d[20:20 + jl])
    bin_off = 20 + jl + 8
    blob = d[bin_off:]
    def acc(i):
        a = j["accessors"][i]
        bv = j["bufferViews"][a["bufferView"]]
        off = bv.get("byteOffset", 0) + a.get("byteOffset", 0)
        n = NUM[a["type"]]
        fmt = COMP[a["componentType"]]
        size = struct.calcsize("<" + fmt)
        stride = bv.get("byteStride", n * size)
        out = np.zeros((a["count"], n), np.float64)
        raw = np.frombuffer(blob, np.uint8)
        for k in range(a["count"]):
            s = off + k * stride
            out[k] = struct.unpack_from("<" + fmt * n, raw, s)
        return out
    return j, blob, acc


def node_world(j):
    M = {}
    def rec(i, P):
        n = j["nodes"][i]
        T = np.eye(4)
        if "matrix" in n:
            T = np.array(n["matrix"]).reshape(4, 4).T
        else:
            if "rotation" in n:
                x, y, z, w = n["rotation"]
                T[:3, :3] = np.array([
                    [1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                    [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                    [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
            if "scale" in n:
                T[:3, :3] = T[:3, :3] @ np.diag(n["scale"])
            if "translation" in n:
                T[:3, 3] = n["translation"]
        W = P @ T
        M[i] = W
        for c in n.get("children", []):
            rec(c, W)
    for r in j["scenes"][j.get("scene", 0)]["nodes"]:
        rec(r, np.eye(4))
    return M


def render(path, tex_img, size=(460, 820), eye=(0.0, 1.0, -3.4), target=(0, 0.95, 0), fov=34,
           bg=(238, 240, 245), weights=None, pose=None, hair=None):
    j, blob, acc = load_glb(path)
    W = node_world(j)
    tex = np.array(tex_img.convert("RGB")).astype(np.float64)
    TH, TW, _ = tex.shape
    Wd, Hd = size
    img = np.zeros((Hd, Wd, 3)); img[:] = np.array(bg, float)
    zb = np.full((Hd, Wd), np.inf)
    eye = np.array(eye, float); target = np.array(target, float)
    f = target - eye; f /= np.linalg.norm(f)
    r = np.cross(f, [0, 1, 0]); r /= np.linalg.norm(r)
    up = np.cross(r, f)
    V = np.eye(4); V[:3, :3] = np.array([r, up, -f]); V[:3, 3] = -V[:3, :3] @ eye
    fl = 1 / math.tan(math.radians(fov) / 2)
    for ni, n in enumerate(j["nodes"]):
        if "mesh" not in n:
            continue
        nm = n.get("name", "")
        if nm.startswith("hair_") and hair is not None and nm != "hair_" + hair:
            continue
        skinned = "skin" in n
        M = np.eye(4) if skinned else W[ni]
        for prim in j["meshes"][n["mesh"]]["primitives"]:
            at = prim["attributes"]
            P = acc(at["POSITION"])
            if weights and "targets" in prim:
                for wi, w in enumerate(weights):
                    if w and wi < len(prim["targets"]):
                        P = P + w * acc(prim["targets"][wi]["POSITION"])
            if skinned and pose is not None:
                P = pose(P, acc(at["JOINTS_0"]).astype(int), acc(at["WEIGHTS_0"]))
            UV = acc(at["TEXCOORD_0"]) if "TEXCOORD_0" in at else np.zeros((len(P), 2))
            I = acc(prim["indices"]).astype(int).reshape(-1, 3)
            mat = j["materials"][prim["material"]]
            outline = mat.get("name") == "outline"
            p = np.c_[P, np.ones(len(P))] @ M.T @ V.T
            z = -p[:, 2]
            ok = z > 0.05
            sx = np.where(ok, (p[:, 0] * fl / np.maximum(z, 1e-6)) * (Wd / 2) + Wd / 2, -1e9)
            sy = np.where(ok, -(p[:, 1] * fl / np.maximum(z, 1e-6)) * (Hd / 2) * (Wd / Hd) * (Hd / Wd) + Hd / 2, -1e9)
            sy = np.where(ok, -(p[:, 1] * fl / np.maximum(z, 1e-6)) * (Wd / 2) + Hd / 2, -1e9)
            iz = 1.0 / np.maximum(z, 1e-6)
            for tri in I:
                a, b, c = tri
                if not (ok[a] and ok[b] and ok[c]):
                    continue
                x0 = max(int(min(sx[a], sx[b], sx[c])), 0); x1 = min(int(max(sx[a], sx[b], sx[c])) + 1, Wd)
                y0 = max(int(min(sy[a], sy[b], sy[c])), 0); y1 = min(int(max(sy[a], sy[b], sy[c])) + 1, Hd)
                if x1 <= x0 or y1 <= y0:
                    continue
                ax, ay, bx, by, cx, cy = sx[a], sy[a], sx[b], sy[b], sx[c], sy[c]
                den = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
                if abs(den) < 1e-9:
                    continue
                if outline and den > 0:      # outline shells are back-faces only
                    continue
                if not outline and den < 0:
                    continue
                yy, xx = np.mgrid[y0:y1, x0:x1]
                px = xx + 0.5; py = yy + 0.5
                l1 = ((by - cy) * (px - cx) + (cx - bx) * (py - cy)) / den
                l2 = ((cy - ay) * (px - cx) + (ax - cx) * (py - cy)) / den
                l3 = 1 - l1 - l2
                m = (l1 >= 0) & (l2 >= 0) & (l3 >= 0)
                if not m.any():
                    continue
                izp = l1 * iz[a] + l2 * iz[b] + l3 * iz[c]
                zp = 1 / np.maximum(izp, 1e-9)
                sub = zb[y0:y1, x0:x1]
                hit = m & (zp < sub)
                if not hit.any():
                    continue
                if outline:
                    col = np.zeros((hit.sum(), 3)) + np.array([18, 14, 26.0])
                else:
                    u = (l1 * UV[a, 0] * iz[a] + l2 * UV[b, 0] * iz[b] + l3 * UV[c, 0] * iz[c]) * zp
                    v = (l1 * UV[a, 1] * iz[a] + l2 * UV[b, 1] * iz[b] + l3 * UV[c, 1] * iz[c]) * zp
                    ui = np.clip((u[hit] * TW).astype(int), 0, TW - 1)
                    vi = np.clip((v[hit] * TH).astype(int), 0, TH - 1)
                    col = tex[vi, ui]
                sub[hit] = zp[hit]
                tgt = img[y0:y1, x0:x1]
                tgt[hit] = col
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))
