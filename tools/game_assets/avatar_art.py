"""Read each avatar's full-body artwork and derive the character from it.

The old pipeline cropped a face out of a portrait and pasted it onto one shared mannequin, which is
why heads looked stuck on. This module instead treats the artwork as the design reference for the
whole character:

  * measure()  - silhouette measurements (shoulder, chest, waist, hip, limb and head sizes, height)
                 so every avatar gets its own build instead of the same generic body;
  * palette()  - the actual colours of the skin, hair, top, bottoms, shoes and trim;
  * face_patch - the head region, used as the front of a sculpted 3D head rather than a flat card.

Run as a script to (re)build tools/game_assets/avatar_shape.json from art/cut/*.png.
"""
import json
import os

import numpy as np
from PIL import Image
from scipy import ndimage

ART = os.environ.get("AVATAR_ART", "/home/claude/art/cut")


def load(path):
    im = Image.open(path).convert("RGBA")
    a = np.array(im)
    return a[..., :3].astype(float), a[..., 3] > 120


def _widths(mask):
    """Silhouette width per row, normalised 0..1 of the figure height."""
    rows = mask.sum(axis=1).astype(float)
    return rows


def _band(mask, y0, y1):
    """Median width over a band, ignoring rows where the arms stick out (take the trimmed median)."""
    h = mask.shape[0]
    a, b = int(h * y0), max(int(h * y1), int(h * y0) + 1)
    w = []
    for y in range(a, b):
        xs = np.nonzero(mask[y])[0]
        if len(xs):
            w.append(xs.max() - xs.min() + 1)
    return float(np.median(w)) if w else 0.0


def _core_band(mask, y0, y1):
    """Width of the body core: the widest filled run in each row, which is pose independent."""
    h, w = mask.shape
    a, b = int(h * y0), max(int(h * y1), int(h * y0) + 1)
    out = []
    for y in range(a, min(b, h)):
        xs = np.nonzero(mask[y])[0]
        if len(xs) < 2:
            continue
        best = run = 1
        for i in range(1, len(xs)):
            run = run + 1 if xs[i] == xs[i - 1] + 1 else 1
            best = max(best, run)
        out.append(best)
    return float(np.median(out)) if out else 0.0


def head_box(mask):
    """Top of the head down to the chin: the first strong narrowing below the top of the figure."""
    h, w = mask.shape
    rows = _widths(mask)
    top = int(np.argmax(rows > 0))
    prof = np.array([_core_band(mask, y / h, (y + 1) / h) for y in range(top, min(top + int(h * 0.42), h))])
    if len(prof) < 10:
        return top, top + int(h * 0.14)
    sm = ndimage.uniform_filter1d(prof, 9)
    # the neck is the narrowest point in the upper third
    lo = int(np.argmin(sm[int(len(sm) * 0.35):])) + int(len(sm) * 0.35)
    return top, top + lo


def leg_width(mask, y):
    """Combined width of the two legs at a height fraction (pose independent)."""
    h, w = mask.shape
    row = mask[int(h * y)]
    xs = np.nonzero(row)[0]
    if len(xs) < 4:
        return 0.0
    runs, start = [], xs[0]
    for i in range(1, len(xs)):
        if xs[i] != xs[i - 1] + 1:
            runs.append((start, xs[i - 1])); start = xs[i]
    runs.append((start, xs[-1]))
    runs = sorted((b - a + 1) for a, b in runs)[-2:]
    return float(sum(runs))


def measure(rgb, mask):
    """Build descriptors that do not depend on the drawn pose: silhouette mass and core widths."""
    ys, xs = np.nonzero(mask)
    sub = mask[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    H = sub.shape[0]
    core = lambda a, b: _core_band(sub, a, b) / H
    m = dict(
        bulk=float(sub.sum()) / (H * H),          # overall mass of the figure
        shoulders=core(0.22, 0.29),
        chest=core(0.29, 0.37),
        waist=core(0.42, 0.50),
        hip=core(0.54, 0.62),
        legs=(leg_width(sub, 0.70) + leg_width(sub, 0.76)) / 2 / H,
        span=_band(sub, 0.20, 0.42) / H,          # arms included: reach of the upper body
    )
    m["v_taper"] = m["shoulders"] / max(m["waist"], 1e-3)
    m["hourglass"] = m["hip"] / max(m["waist"], 1e-3)
    return m


def _kmeans(px, k=5, iters=14, seed=0):
    rng = np.random.default_rng(seed)
    c = px[rng.choice(len(px), k, replace=False)]
    for _ in range(iters):
        d = ((px[:, None, :] - c[None]) ** 2).sum(2)
        lab = d.argmin(1)
        for j in range(k):
            s = px[lab == j]
            if len(s):
                c[j] = s.mean(0)
    cnt = np.bincount(lab, minlength=k)
    return c, cnt


def _dominant(rgb, mask, y0, y1, x0=0.0, x1=1.0, k=4, exclude=None, min_frac=0.06):
    h, w = mask.shape
    sl = (slice(int(h * y0), int(h * y1)), slice(int(w * x0), int(w * x1)))
    m = mask[sl]
    px = rgb[sl][m]
    if len(px) < 60:
        return None
    px = px[(px.max(axis=1) < 252) | (px.min(axis=1) > 10)]
    if len(px) < 60:
        return None
    sample = px[np.random.default_rng(1).choice(len(px), min(4000, len(px)), replace=False)]
    c, cnt = _kmeans(sample, k=min(k, len(sample)))
    order = np.argsort(-cnt)
    for j in order:
        if cnt[j] < min_frac * cnt.sum():
            continue
        col = c[j]
        if exclude is not None and np.linalg.norm(col - exclude) < 42:
            continue
        return col
    return c[order[0]]


def _skin(rgb, mask):
    """Skin: warm mid-tone pixels, taken from the arms and midriff."""
    h, w = mask.shape
    px = rgb[mask]
    r, g, b = px[:, 0], px[:, 1], px[:, 2]
    warm = (r > g + 12) & (g > b) & (r > 70) & (r < 255) & (b < 225)
    s = px[warm]
    if len(s) < 50:
        return np.array([225.0, 175.0, 140.0])
    lum = s @ np.array([0.299, 0.587, 0.114])
    return np.median(s[lum >= np.percentile(lum, 68)], axis=0)


def palette(rgb, mask):
    ys, xs = np.nonzero(mask)
    rgb = rgb[ys.min():ys.max() + 1]
    mask = mask[ys.min():ys.max() + 1]
    skin = _skin(rgb, mask)
    top, chin = head_box(mask)
    H = mask.shape[0]
    def pick(v, fallback):
        return np.asarray(fallback, float) if v is None else np.asarray(v, float)
    hair = pick(_dominant(rgb, mask, top / H, (top + 0.55 * (chin - top)) / H, 0.0, 1.0, k=4, exclude=skin), [60, 40, 30])
    shirt = pick(_dominant(rgb, mask, (chin + 0.10 * H) / H, 0.42, 0.25, 0.75, k=4, exclude=skin), [40, 40, 46])
    pants = pick(_dominant(rgb, mask, 0.60, 0.74, 0.25, 0.75, k=4, exclude=skin), [35, 35, 42])
    shoe = pick(_dominant(rgb, mask, 0.94, 1.0, 0.0, 1.0, k=3, exclude=skin), [30, 30, 34])
    return dict(skin=skin, hair=hair, top=shirt, bottoms=pants, shoe=shoe)


def face_patch(rgb, mask, size=256):
    """Square crop of the head, alpha-trimmed, for the front of the 3D head."""
    ys, xs = np.nonzero(mask)
    sub_rgb = rgb[ys.min():ys.max() + 1]
    sub_m = mask[ys.min():ys.max() + 1]
    top, chin = head_box(sub_m)
    pad = int((chin - top) * 0.16)
    y0, y1 = max(0, top - pad), min(sub_m.shape[0], chin + pad)
    band = sub_m[y0:y1]
    bx = np.nonzero(band.any(axis=0))[0]
    x0, x1 = bx.min(), bx.max() + 1
    cx = (x0 + x1) / 2
    half = max((y1 - y0), (x1 - x0)) / 2
    X0, X1 = int(cx - half), int(cx + half)
    out = np.zeros((int(2 * half), int(2 * half), 4), np.uint8)
    sx0, sx1 = max(0, X0), min(sub_m.shape[1], X1)
    dx = sx0 - X0
    out[: y1 - y0, dx:dx + (sx1 - sx0), :3] = sub_rgb[y0:y1, sx0:sx1].astype(np.uint8)
    out[: y1 - y0, dx:dx + (sx1 - sx0), 3] = (band[:, sx0:sx1] * 255).astype(np.uint8)
    return Image.fromarray(out).resize((size, size), Image.LANCZOS)


def main():
    out = {}
    for f in sorted(os.listdir(ART)):
        if not f.endswith(".png"):
            continue
        key = f[:-4]
        rgb, mask = load(os.path.join(ART, f))
        m = measure(rgb, mask)
        p = palette(rgb, mask)
        out[key] = dict(measure={k: round(v, 4) for k, v in m.items()},
                        palette={k: [round(float(c) / 255, 4) for c in v] for k, v in p.items()})
        pal = " ".join(f"{k}={tuple(int(c*255) for c in v)}" for k, v in out[key]["palette"].items() if k in ("skin", "hair", "top"))
        print(f"{key}  bulk={m['bulk']:.3f} sh={m['shoulders']:.3f} chest={m['chest']:.3f} waist={m['waist']:.3f} "
              f"hip={m['hip']:.3f} legs={m['legs']:.3f} V={m['v_taper']:.2f} X={m['hourglass']:.2f}  {pal}")
    with open(os.path.join(os.path.dirname(__file__), "avatar_shape.json"), "w") as fh:
        json.dump(out, fh, indent=1)


if __name__ == "__main__":
    main()
