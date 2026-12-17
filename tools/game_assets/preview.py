"""Tiny software renderer (z-buffer in numpy) for checking generated models without a GPU."""
import numpy as np
from PIL import Image


def look_at(eye, target, up=(0, 1, 0)):
    eye, target, up = map(lambda v: np.asarray(v, float), (eye, target, up))
    f = target - eye; f /= np.linalg.norm(f)
    s = np.cross(f, up); s /= np.linalg.norm(s)
    u = np.cross(s, f)
    M = np.eye(4); M[0, :3], M[1, :3], M[2, :3] = s, u, -f
    M[:3, 3] = -M[:3, :3] @ eye
    return M


def render(parts, size=360, eye=(1.6, 1.0, 2.2), target=(0, 0.25, 0), fov=35, bg=(235, 238, 242), light=(0.5, 0.9, 0.6)):
    """parts: list of (Mesh, rgba). Mesh colours (vertex colours) multiply rgba."""
    W = H = size
    img = np.zeros((H, W, 3)); img[:] = np.array(bg) / 255.0
    zb = np.full((H, W), np.inf)
    V = look_at(eye, target)
    f = 1 / np.tan(np.radians(fov) / 2)
    L = np.asarray(light, float); L /= np.linalg.norm(L)
    for m, rgba in parts:
        p = np.c_[m.pos, np.ones(len(m.pos))] @ V.T
        z = -p[:, 2]
        sx = (p[:, 0] * f / z) * (W / 2) + W / 2
        sy = -(p[:, 1] * f / z) * (H / 2) + H / 2
        base = np.asarray(rgba[:3], float)
        vc = m.col[:, :3] * base if m.col is not None else np.tile(base, (len(m.pos), 1))
        shade = 0.35 + 0.65 * np.clip(m.nrm @ L, 0, 1)
        vcol = np.clip(vc * shade[:, None] + 0.08 * np.clip(m.nrm[:, 1:2], 0, 1), 0, 1)
        for tri in m.idx:
            a, b, c = tri
            if min(z[a], z[b], z[c]) <= 0.01:
                continue
            x0, y0, x1, y1, x2, y2 = sx[a], sy[a], sx[b], sy[b], sx[c], sy[c]
            area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
            if area >= 0:  # back-facing (screen y flipped)
                continue
            minx, maxx = int(max(min(x0, x1, x2), 0)), int(min(max(x0, x1, x2) + 1, W))
            miny, maxy = int(max(min(y0, y1, y2), 0)), int(min(max(y0, y1, y2) + 1, H))
            if minx >= maxx or miny >= maxy:
                continue
            xs, ys = np.meshgrid(np.arange(minx, maxx) + 0.5, np.arange(miny, maxy) + 0.5)
            w0 = ((x1 - xs) * (y2 - ys) - (x2 - xs) * (y1 - ys)) / area
            w1 = ((x2 - xs) * (y0 - ys) - (x0 - xs) * (y2 - ys)) / area
            w2 = 1 - w0 - w1
            inside = (w0 >= 0) & (w1 >= 0) & (w2 >= 0)
            if not inside.any():
                continue
            zz = w0 * z[a] + w1 * z[b] + w2 * z[c]
            sub = zb[miny:maxy, minx:maxx]
            upd = inside & (zz < sub)
            sub[upd] = zz[upd]
            col = w0[..., None] * vcol[a] + w1[..., None] * vcol[b] + w2[..., None] * vcol[c]
            img[miny:maxy, minx:maxx][upd] = col[upd]
    return Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))


def sheet(images, cols, labels=None):
    w, h = images[0].size
    rows = (len(images) + cols - 1) // cols
    out = Image.new("RGB", (cols * w, rows * h), (255, 255, 255))
    from PIL import ImageDraw
    d = ImageDraw.Draw(out)
    for i, im in enumerate(images):
        out.paste(im, ((i % cols) * w, (i // cols) * h))
        if labels:
            d.text(((i % cols) * w + 6, (i // cols) * h + 4), labels[i], fill=(20, 20, 20))
    return out
