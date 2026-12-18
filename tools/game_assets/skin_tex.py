"""Paint one cartoon texture atlas per avatar, so the whole character is drawn in a single style.

Everything the character is made of — face, skin, top, bottoms, shoes, hair — is painted into one
1024x1024 atlas in that avatar's own colours, with the cel shading baked in. The meshes use an
unlit material, so the face and the body are lit identically by construction: there is no
"photoreal face on a shaded mannequin" mismatch left to fix at render time.

Atlas layout (u right, v down), matching ATLAS below.
"""
import numpy as np
from PIL import Image

SIZE = 1024
ATLAS = {
    "torso": (0.00, 0.00, 0.50, 0.50),
    "arm":   (0.50, 0.00, 0.75, 0.50),
    "leg":   (0.75, 0.00, 1.00, 0.50),
    "head":  (0.00, 0.50, 0.50, 1.00),
    "hair":  (0.50, 0.50, 0.75, 0.75),
    "hand":  (0.75, 0.50, 1.00, 0.625),
    "shoe":  (0.75, 0.625, 1.00, 0.75),
    "band":  (0.50, 0.75, 0.75, 1.00),
    "sole":  (0.75, 0.75, 1.00, 0.875),
}
# vertical extents (metres) the cylindrical projection maps onto each rect
SPAN = {"torso": (1.57, 0.83), "arm": (1.50, 0.90), "leg": (1.03, 0.02), "head": (1.76, 1.44)}


def _px(rect):
    x0, y0, x1, y1 = rect
    return int(x0 * SIZE), int(y0 * SIZE), int(x1 * SIZE), int(y1 * SIZE)


def _grid(rect):
    x0, y0, x1, y1 = _px(rect)
    h, w = y1 - y0, x1 - x0
    v, u = np.mgrid[0:h, 0:w]
    return u / (w - 1), v / (h - 1), (x0, y0, x1, y1)


def _shade(u, strength=0.42, front=0.5):
    """Cel shading around the body: key light from the front upper left, two soft bands."""
    ang = (u - front) * 2 * np.pi
    lam = np.cos(ang - 0.6)                       # light slightly to the character's left
    t = np.clip((lam + 0.25) / 1.1, 0, 1)
    band = 0.70 + 0.30 * np.clip((t - 0.30) * 4, 0, 1) + 0.16 * np.clip((t - 0.72) * 6, 0, 1)
    rim = 0.22 * np.clip((np.cos(ang - np.pi) - 0.55) * 3.0, 0, 1)   # cool rim on the far side
    return band * (1 - strength) + strength * 1.0 + rim * 0.0, rim


def _mix(c, f):
    return np.clip(c[None, None, :] * f[..., None], 0, 255)


def _soft(mask, k=5):
    from scipy import ndimage
    return ndimage.gaussian_filter(mask.astype(float), k)


def paint(pal, sex, face_img, hair_dark=0.55):
    """pal: dict of 0..1 rgb for skin/hair/top/bottoms/shoe. face_img: RGBA PIL image or None."""
    A = np.zeros((SIZE, SIZE, 3), float)
    A[:] = 16
    skin = np.array(pal["skin"]) * 255
    hair = np.array(pal["hair"]) * 255
    top = np.array(pal["top"]) * 255
    bot = np.array(pal["bottoms"]) * 255
    shoe = np.array(pal["shoe"]) * 255
    skin_sh = skin * 0.74 + np.array([12, 0, 10])
    light, _ = None, None

    # ---------------------------------------------------------------- torso
    u, v, (x0, y0, x1, y1) = _grid(ATLAS["torso"])
    sh, _ = _shade(u)
    y_top, y_bot = SPAN["torso"]
    hgt = y_top + v * (y_bot - y_top)
    img = _mix(skin, sh)
    if sex == "female":
        garment = (hgt < 1.40) & (hgt > 1.16)
        lower = hgt < 0.99
    else:
        garment = (hgt < 1.46) & (hgt > 1.00)
        lower = hgt < 1.00
    img = np.where(garment[..., None], _mix(top, sh), img)
    img = np.where(lower[..., None], _mix(bot, sh), img)
    front = np.clip(1 - np.abs(u - 0.5) * 4.2, 0, 1)      # strength of front-facing detail
    if sex == "female":
        # bust shaping and a waistband seam
        bust = np.exp(-(((hgt - 1.30) / 0.055) ** 2)) * np.exp(-(((np.abs(u - 0.5) - 0.055) / 0.055) ** 2))
        img *= (1 + 0.20 * bust * front)[..., None]
        img -= (26 * np.exp(-(((hgt - 1.165) / 0.012) ** 2)) * front)[..., None]
    abs_ = sum(np.exp(-(((hgt - h) / 0.021) ** 2)) for h in (1.02, 1.085, 1.15)) * \
        np.exp(-(((np.abs(u - 0.5)) / 0.085) ** 2))
    mid = np.exp(-((np.abs(u - 0.5) / 0.012) ** 2)) * np.clip((1.20 - hgt) * 6, 0, 1) * np.clip((hgt - 0.98) * 6, 0, 1)
    skinbare = ~garment & ~lower
    img -= (np.where(skinbare, 1, 0) * (abs_ * 26 + mid * 20) * front)[..., None]
    obl = np.exp(-(((np.abs(u - 0.5) - 0.115) / 0.03) ** 2)) * np.clip((1.22 - hgt) * 5, 0, 1) * np.clip((hgt - 1.0) * 5, 0, 1)
    img -= (np.where(skinbare, 1, 0) * obl * 16)[..., None]
    pec = np.exp(-(((hgt - 1.255) / 0.03) ** 2)) * np.exp(-(((np.abs(u - 0.5) - 0.07) / 0.05) ** 2))
    if sex == "male":
        img -= (pec * 22 * front)[..., None]
    img -= (np.exp(-(((hgt - (1.40 if sex == "female" else 1.46)) / 0.008) ** 2)) * 30)[..., None]  # hem
    img -= (np.exp(-(((hgt - 0.99) / 0.010) ** 2)) * 26)[..., None]                                  # waistband
    A[y0:y1, x0:x1] = np.clip(img, 0, 255)

    # ---------------------------------------------------------------- arms
    u, v, (x0, y0, x1, y1) = _grid(ATLAS["arm"])
    sh, _ = _shade(u)
    y_top, y_bot = SPAN["arm"]
    hgt = y_top + v * (y_bot - y_top)
    img = _mix(skin, sh)
    sleeve = hgt > (1.40 if sex == "female" else 1.30)
    img = np.where(sleeve[..., None], _mix(top, sh), img)
    bicep = np.exp(-(((hgt - 1.30) / 0.055) ** 2)) * np.exp(-((np.abs(u - 0.5) / 0.14) ** 2))
    img *= (1 + 0.14 * bicep)[..., None]
    img -= (np.exp(-(((hgt - 1.165) / 0.022) ** 2)) * 16)[..., None]       # elbow crease
    img -= (np.exp(-(((hgt - (1.40 if sex == "female" else 1.30)) / 0.008) ** 2)) * 28)[..., None]
    A[y0:y1, x0:x1] = np.clip(img, 0, 255)

    # ---------------------------------------------------------------- legs
    u, v, (x0, y0, x1, y1) = _grid(ATLAS["leg"])
    sh, _ = _shade(u)
    y_top, y_bot = SPAN["leg"]
    hgt = y_top + v * (y_bot - y_top)
    img = _mix(skin, sh)
    cover = hgt > (0.14 if sex == "female" else 0.62)
    img = np.where(cover[..., None], _mix(bot, sh), img)
    quad = np.exp(-(((hgt - 0.72) / 0.09) ** 2)) * np.exp(-((np.abs(u - 0.5) / 0.1) ** 2))
    calf = np.exp(-(((hgt - 0.35) / 0.06) ** 2)) * np.exp(-((np.abs(u - 0.5) / 0.14) ** 2))
    img *= (1 + 0.11 * quad + 0.10 * calf)[..., None]
    img -= (np.exp(-(((hgt - 0.52) / 0.02) ** 2)) * 14)[..., None]         # knee
    img -= (np.exp(-(((hgt - (0.14 if sex == "female" else 0.62)) / 0.008) ** 2)) * 26)[..., None]
    A[y0:y1, x0:x1] = np.clip(img, 0, 255)

    # ---------------------------------------------------------------- head
    u, v, (x0, y0, x1, y1) = _grid(ATLAS["head"])
    sh, _ = _shade(u)
    img = _mix(skin, sh)
    y_top, y_bot = SPAN["head"]
    hgt = y_top + v * (y_bot - y_top)
    scalp = np.clip((hgt - 1.655) * 14, 0, 1)
    backside = np.clip((np.abs(u - 0.5) - 0.22) * 6, 0, 1)
    hairm = np.clip(scalp + backside, 0, 1)
    img = img * (1 - hairm[..., None]) + _mix(hair, sh) * hairm[..., None]
    A[y0:y1, x0:x1] = np.clip(img, 0, 255)
    if face_img is not None:
        fw = int((x1 - x0) * 0.46)
        fh = int(fw * face_img.height / face_img.width)
        f = np.array(face_img.convert("RGBA").resize((fw, fh), Image.LANCZOS)).astype(float)
        fx = x0 + (x1 - x0) // 2 - fw // 2
        fy = y0 + int((y1 - y0) * 0.04)
        al = (f[..., 3:4] / 255.0)
        # feather the edges so the face melts into the painted head instead of sitting on it as a card
        ramp = np.ones((fh, fw, 1))
        e = max(4, fw // 9)
        ramp[:, :e, 0] *= np.linspace(0, 1, e)[None, :]
        ramp[:, -e:, 0] *= np.linspace(1, 0, e)[None, :]
        ramp[-e:, :, 0] *= np.linspace(1, 0, e)[:, None]
        al = al * ramp
        dst = A[fy:fy + fh, fx:fx + fw]
        A[fy:fy + fh, fx:fx + fw] = dst * (1 - al) + f[..., :3] * al

    # ---------------------------------------------------------------- small parts
    for name, col in (("hair", hair), ("hand", skin), ("shoe", shoe), ("band", np.array([26, 26, 30.0])), ("sole", np.array([246, 246, 248.0]))):
        u, v, (x0, y0, x1, y1) = _grid(ATLAS[name])
        sh, _ = _shade(u)
        img = _mix(col, sh)
        if name == "hair":
            strand = 1 + 0.10 * np.sin(u * 2 * np.pi * 14) * np.clip(1 - v, 0, 1)
            img *= strand[..., None]
            img *= (0.55 + 0.45 * np.clip(1.4 - v * 1.4, 0, 1))[..., None]
        if name == "shoe":
            img = np.where((v > 0.74)[..., None], _mix(np.array([248, 248, 250.0]), sh), img)
            img -= (np.exp(-(((v - 0.45) / 0.03) ** 2)) * 18)[..., None]
        A[y0:y1, x0:x1] = np.clip(img, 0, 255)
    return Image.fromarray(A.astype(np.uint8))
