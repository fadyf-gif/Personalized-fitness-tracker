"""Builds every Journey to Fitness asset into app/src/main/assets/game/.

    python3 tools/game_assets/build_all.py [--faces /tmp/faces]

Outputs: characters/{male,female}.glb, foods/<key>.glb, env/*.glb, faces/<avatar>.webp,
sounds/*.ogg, avatars.json, foods.json and a MANIFEST.json with sizes and triangle counts.
"""
import argparse
import json
import math
import os
import subprocess
import sys
import wave

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
from gltf import GltfBuilder  # noqa: E402
from foods import HEALTHY, UNHEALTHY  # noqa: E402
import characters  # noqa: E402
import environment  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "app/src/main/assets/game")

# Per-avatar look. Colours are sRGB 0-1. top_style: crop | tank | tee ; bottoms: shorts | leggings.
# build: starting athletic blend (the avatars are already muscular; ranges 0-0.6).
AVATARS = [
    # key, label, sex, hair, hair rgb, skin rgb, top rgb, top_style, bottoms rgb, bottoms, shoe rgb, accent rgb, build, ape
    ("female_athlete", "Athlete", "female", "long_wavy", (0.32, 0.18, 0.1), (0.9, 0.62, 0.48), (0.1, 0.1, 0.12), "crop", (0.1, 0.1, 0.12), "shorts", (0.9, 0.9, 0.92), (0.1, 0.1, 0.1), 0.35, False),
    ("female_runner", "Runner", "female", "long_wavy", (0.32, 0.18, 0.1), (0.92, 0.64, 0.5), (0.95, 0.25, 0.55), "crop", (0.1, 0.1, 0.12), "shorts", (0.95, 0.3, 0.55), (0.1, 0.1, 0.1), 0.25, False),
    ("female_strength", "Strength", "female", "long_wavy", (0.32, 0.18, 0.1), (0.9, 0.6, 0.45), (0.1, 0.1, 0.12), "crop", (0.1, 0.1, 0.12), "shorts", (0.15, 0.15, 0.18), (0.1, 0.1, 0.1), 0.6, False),
    ("male_athlete", "Athlete", "male", "ape", (0.62, 0.3, 0.12), (0.72, 0.38, 0.18), (0.1, 0.1, 0.12), "tank", (0.12, 0.12, 0.14), "shorts", (0.1, 0.1, 0.12), (0.1, 0.1, 0.1), 0.45, True),
    ("male_runner", "Runner", "male", "ape", (0.66, 0.32, 0.12), (0.74, 0.4, 0.2), (0.15, 0.45, 0.9), "tee", (0.12, 0.12, 0.14), "shorts", (0.15, 0.45, 0.9), (0.1, 0.1, 0.1), 0.3, True),
    ("male_strength", "Strength", "male", "ape", (0.58, 0.28, 0.12), (0.7, 0.36, 0.18), (0.1, 0.1, 0.12), "tank", (0.14, 0.14, 0.16), "shorts", (0.1, 0.1, 0.12), (0.1, 0.1, 0.1), 0.6, True),
    ("avatar_female_01", "Curls", "female", "long_wavy", (0.27, 0.15, 0.09), (0.88, 0.58, 0.42), (0.1, 0.1, 0.12), "crop", (0.1, 0.1, 0.12), "leggings", (0.15, 0.15, 0.18), (0.1, 0.1, 0.1), 0.3, False),
    ("avatar_female_02", "Sprint", "female", "ponytail", (0.93, 0.78, 0.45), (0.92, 0.66, 0.52), (0.95, 0.3, 0.6), "crop", (0.12, 0.12, 0.14), "shorts", (0.95, 0.3, 0.6), (0.1, 0.1, 0.1), 0.2, False),
    ("avatar_female_03", "Flex", "female", "ponytail", (0.12, 0.1, 0.1), (0.86, 0.56, 0.4), (0.12, 0.12, 0.14), "crop", (0.12, 0.12, 0.14), "shorts", (0.15, 0.15, 0.18), (0.1, 0.1, 0.1), 0.6, False),
    ("avatar_female_04", "Poise", "female", "long_straight", (0.12, 0.09, 0.08), (0.88, 0.6, 0.45), (0.15, 0.2, 0.45), "crop", (0.15, 0.2, 0.45), "leggings", (0.2, 0.25, 0.5), (0.15, 0.2, 0.45), 0.25, False),
    ("avatar_female_05", "Spark", "female", "short_curly", (0.38, 0.2, 0.12), (0.88, 0.6, 0.45), (0.15, 0.75, 0.8), "crop", (0.15, 0.75, 0.8), "shorts", (0.95, 0.95, 0.97), (0.1, 0.1, 0.1), 0.35, False),
    ("avatar_female_06", "Power", "female", "curly_ponytail", (0.1, 0.08, 0.08), (0.62, 0.38, 0.24), (0.55, 0.3, 0.8), "crop", (0.55, 0.3, 0.8), "leggings", (0.3, 0.2, 0.45), (0.1, 0.1, 0.1), 0.45, False),
    ("avatar_female_07", "Glow", "female", "long_wavy", (0.93, 0.8, 0.5), (0.92, 0.66, 0.52), (0.97, 0.97, 0.98), "crop", (0.97, 0.97, 0.98), "leggings", (0.95, 0.35, 0.6), (0.95, 0.35, 0.6), 0.3, False),
    ("avatar_female_08", "Grind", "female", "ponytail", (0.1, 0.08, 0.08), (0.88, 0.6, 0.46), (0.85, 0.12, 0.15), "crop", (0.1, 0.1, 0.12), "leggings", (0.15, 0.15, 0.18), (0.12, 0.12, 0.12), 0.4, False),
    ("avatar_female_09", "Silver", "female", "shoulder_wavy", (0.78, 0.78, 0.8), (0.88, 0.62, 0.48), (0.2, 0.42, 0.25), "crop", (0.2, 0.42, 0.25), "leggings", (0.2, 0.3, 0.22), (0.1, 0.1, 0.1), 0.35, False),
    ("avatar_female_10", "Crimson", "female", "long_wavy", (0.72, 0.15, 0.06), (0.88, 0.6, 0.46), (0.55, 0.08, 0.18), "crop", (0.1, 0.1, 0.12), "leggings", (0.15, 0.15, 0.18), (0.1, 0.1, 0.1), 0.3, False),
    ("avatar_male_01", "Classic", "male", "short", (0.32, 0.2, 0.12), (0.9, 0.62, 0.45), (0.1, 0.1, 0.12), "tank", (0.1, 0.1, 0.12), "shorts", (0.1, 0.1, 0.12), (0.1, 0.1, 0.1), 0.35, False),
    ("avatar_male_02", "Mass", "male", "short", (0.12, 0.1, 0.1), (0.86, 0.56, 0.4), (0.1, 0.1, 0.12), "tank", (0.1, 0.1, 0.12), "shorts", (0.1, 0.1, 0.12), (0.1, 0.1, 0.1), 0.6, False),
    ("avatar_male_03", "Steady", "male", "short", (0.3, 0.2, 0.14), (0.88, 0.6, 0.45), (0.15, 0.4, 0.85), "tee", (0.12, 0.18, 0.4), "shorts", (0.15, 0.4, 0.85), (0.1, 0.1, 0.1), 0.35, False),
    ("avatar_male_04", "Pocket", "male", "short_spiky", (0.12, 0.1, 0.1), (0.9, 0.62, 0.45), (0.98, 0.45, 0.1), "tank", (0.1, 0.1, 0.12), "shorts", (0.98, 0.45, 0.1), (0.1, 0.1, 0.1), 0.4, False),
    ("avatar_male_05", "Beard", "male", "short", (0.15, 0.11, 0.1), (0.86, 0.58, 0.42), (0.35, 0.36, 0.4), "tee", (0.1, 0.1, 0.12), "shorts", (0.1, 0.1, 0.12), (0.1, 0.1, 0.1), 0.45, False),
    ("avatar_male_06", "Sprint", "male", "short", (0.55, 0.38, 0.22), (0.92, 0.66, 0.5), (0.15, 0.5, 0.95), "tee", (0.3, 0.3, 0.33), "shorts", (0.15, 0.5, 0.95), (0.1, 0.1, 0.1), 0.25, False),
    ("avatar_male_07", "Titan", "male", "short", (0.08, 0.07, 0.07), (0.45, 0.27, 0.17), (0.85, 0.12, 0.12), "tank", (0.1, 0.1, 0.12), "shorts", (0.85, 0.12, 0.12), (0.1, 0.1, 0.1), 0.6, False),
    ("avatar_male_08", "Lean", "male", "short", (0.08, 0.07, 0.07), (0.92, 0.7, 0.52), (0.95, 0.95, 0.97), "tank", (0.12, 0.18, 0.4), "shorts", (0.95, 0.95, 0.97), (0.1, 0.1, 0.1), 0.2, False),
    ("avatar_male_09", "Iron", "male", "bald", (0.2, 0.15, 0.12), (0.84, 0.56, 0.42), (0.1, 0.1, 0.12), "tank", (0.1, 0.1, 0.12), "shorts", (0.1, 0.1, 0.12), (0.1, 0.1, 0.1), 0.6, False),
    ("avatar_male_10", "Ape", "male", "ape", (0.75, 0.38, 0.14), (0.8, 0.42, 0.18), (0.15, 0.45, 0.9), "tank", (0.1, 0.1, 0.12), "shorts", (0.15, 0.45, 0.9), (0.1, 0.1, 0.1), 0.45, True),
]


# Each avatar is derived from its own full-body artwork rather than a shared mannequin.
ART_FOR = {"female_athlete": "female_03", "female_runner": "female_02", "female_strength": "female_06",
           "male_athlete": "male_02", "male_runner": "male_06", "male_strength": "male_09"}
for _i in range(1, 11):
    ART_FOR[f"avatar_female_{_i:02d}"] = f"female_{_i:02d}"
    ART_FOR[f"avatar_male_{_i:02d}"] = f"male_{_i:02d}"
ART_FOR["female_athlete"] = "female_03"

BULK_LO, BULK_HI = 0.195, 0.325   # observed range across the artwork


def avatar_descriptor(a):
    key, label, sex, hair, hair_c, skin, top, top_style, bott, bott_style, shoe, accent, build, ape = a
    sleeve = top if top_style == "tee" else skin
    roles = {
        "torso_shoulder": skin if top_style == "crop" else top,
        "torso_upper": top,
        "torso_mid": skin if top_style == "crop" else top,
        "torso_lower": bott, "thigh": bott,
        "legwear": bott if bott_style == "leggings" else skin,
        "sleeve": sleeve, "arm": skin, "neck": skin,
        "skin": skin, "hand": skin, "hair": hair_c, "shoe": shoe, "sole": (0.97, 0.97, 0.97), "accent": accent,
    }
    return {"key": key, "label": label, "sex": sex, "model": f"characters/{sex}.glb", "hair": hair,
            "face": f"faces/{key}.webp", "texture": f"skins/{key}.webp", "build": build, "hipBase": 0.0, "ape": ape,
            "colors": {k: [round(float(c), 3) for c in v] for k, v in roles.items()}}


def normalise_food(parts, size=0.62):
    allp = np.vstack([m.pos for m, _ in parts])
    lo, hi = allp.min(0), allp.max(0)
    c = (lo + hi) / 2; s = size / max(hi - lo)
    out = []
    for m, mt in parts:
        m = m.copy(); m.pos = (m.pos - [c[0], c[1], c[2]]) * s
        out.append((m, mt))
    return out


def write_food(path, parts):
    b = GltfBuilder()
    prims = []
    for m, mt in parts:
        mi = b.material(mt["name"], tuple(mt["color"]) + ((1.0,) if len(mt["color"]) == 3 else ()), mt["metal"], mt["rough"], mt.get("emissive"))
        prims.append((m, mi))
    mesh = b.mesh("food", prims)
    b.node("food", mesh=mesh, root=True)
    return b.write(path)


# ----------------------------------------------------------------- audio
SR = 22050


def tone(f, dur, shape="sine", vol=0.5, attack=0.005, release=0.08, bend=0.0, vib=0.0):
    t = np.arange(int(SR * dur)) / SR
    freq = f * (1 + bend * t / dur) * (1 + vib * np.sin(2 * math.pi * 7 * t))
    ph = 2 * math.pi * np.cumsum(freq) / SR
    if shape == "square":
        w = np.sign(np.sin(ph)) * 0.6
    elif shape == "tri":
        w = 2 / math.pi * np.arcsin(np.sin(ph))
    else:
        w = np.sin(ph)
    env = np.minimum(1, t / attack) * np.minimum(1, (dur - t) / release)
    return w * env * vol


def place(buf, sig, at):
    i = int(at * SR); buf[i:i + len(sig)] += sig[: max(0, len(buf) - i)]


def write_sound(path_ogg, sig):
    sig = np.clip(sig / max(1e-6, np.abs(sig).max()) * 0.85, -1, 1)
    wav = path_ogg.replace(".ogg", ".wav")
    with wave.open(wav, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((sig * 32767).astype(np.int16).tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "3", path_ogg], check=True)
    os.remove(wav)


def build_sounds(d):
    os.makedirs(d, exist_ok=True)
    b = np.zeros(int(SR * 0.5))
    for k, f in enumerate((1046.5, 1318.5, 1568.0)):
        place(b, tone(f, 0.22, "sine", 0.5, release=0.15) + tone(f * 2, 0.22, "sine", 0.12, release=0.15), k * 0.06)
    write_sound(f"{d}/collect_healthy.ogg", b)
    b = np.zeros(int(SR * 0.55))
    place(b, tone(320, 0.45, "tri", 0.6, bend=-0.6, vib=0.08, release=0.2), 0)
    place(b, tone(160, 0.3, "square", 0.15, bend=-0.4, release=0.15), 0.05)
    write_sound(f"{d}/collect_unhealthy.ogg", b)
    n = int(SR * 0.2); t = np.arange(n) / SR
    noise = np.random.default_rng(1).normal(0, 1, n)
    k = np.exp(-((np.arange(-40, 41)) / 12.0) ** 2); k /= k.sum()
    wh = np.convolve(noise, k, "same") * np.sin(math.pi * t / 0.2) * 0.8
    write_sound(f"{d}/swipe.ogg", wh)
    write_sound(f"{d}/jump.ogg", tone(420, 0.22, "tri", 0.6, bend=1.2, release=0.1))
    b = np.zeros(int(SR * 0.45))
    for k, f in enumerate((1568, 2093, 2637, 3136)):
        place(b, tone(f, 0.12, "sine", 0.4, release=0.08), k * 0.05)
    write_sound(f"{d}/combo.ogg", b)
    b = np.zeros(int(SR * 2.2))
    for k, f in enumerate((523.3, 659.3, 784.0, 1046.5)):
        place(b, tone(f, 0.18, "square", 0.25, release=0.1) + tone(f, 0.18, "tri", 0.3, release=0.1), k * 0.14)
    for f in (523.3, 659.3, 784.0, 1046.5):
        place(b, tone(f, 1.4, "tri", 0.22, release=0.9) + tone(f / 2, 1.4, "sine", 0.15, release=0.9), 0.62)
    write_sound(f"{d}/finish.ogg", b)
    # 16-bar upbeat loop at 120 bpm (8 s x 2)
    bpm = 120; beat = 60 / bpm; bars = 8; dur = bars * 4 * beat
    m = np.zeros(int(SR * dur))
    prog = [(261.6, 329.6, 392.0), (220.0, 261.6, 329.6), (174.6, 220.0, 261.6), (196.0, 246.9, 293.7)]
    for bar in range(bars):
        ch = prog[bar % 4]
        for b8 in range(8):
            at = (bar * 4 + b8 * 0.5) * beat
            place(m, tone(ch[0] / 2, beat * 0.45, "tri", 0.35, release=0.05), at)
            place(m, tone(ch[b8 % 3] * 2, beat * 0.22, "square", 0.08, release=0.05), at + beat * 0.25)
        for b4 in range(4):
            at = (bar * 4 + b4) * beat
            kick = tone(110, 0.12, "sine", 0.6, bend=-0.6, release=0.08)
            place(m, kick, at)
            hat = np.random.default_rng(bar * 4 + b4).normal(0, 1, int(SR * 0.03)) * np.linspace(0.12, 0, int(SR * 0.03))
            place(m, hat, at + beat / 2)
    write_sound(f"{d}/music.ogg", m * 0.7)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--faces", default="/tmp/faces")
    ap.add_argument("--art", default="/home/claude/art/cut")
    ap.add_argument("--skip-sounds", action="store_true")
    args = ap.parse_args()
    manifest = {"characters": {}, "foods": {}, "environment": {}}
    for sub in ("characters", "foods", "env", "faces", "sounds"):
        os.makedirs(f"{OUT}/{sub}", exist_ok=True)

    for sex in ("male", "female"):
        size, tris = characters.build_character(sex, f"{OUT}/characters/{sex}.glb")
        manifest["characters"][sex] = {"bytes": size, "body_tris": tris}

    foods_json = []
    for healthy, lst in ((True, HEALTHY), (False, UNHEALTHY)):
        for key, label, fn in lst:
            parts = normalise_food(fn())
            size = write_food(f"{OUT}/foods/{key}.glb", parts)
            tris = int(sum(len(m.idx) for m, _ in parts))
            manifest["foods"][key] = {"bytes": size, "tris": tris}
            foods_json.append({"key": key, "label": label, "healthy": healthy, "model": f"foods/{key}.glb"})
    json.dump(foods_json, open(f"{OUT}/foods.json", "w"), indent=1)

    manifest["environment"] = environment.build_environment(f"{OUT}/env")

    from PIL import Image
    import avatar_art, skin_tex
    shapes = json.load(open(os.path.join(os.path.dirname(__file__), "avatar_shape.json")))
    os.makedirs(f"{OUT}/skins", exist_ok=True)
    avatars = []
    for a in AVATARS:
        key = a[0]
        d = avatar_descriptor(a)
        art = ART_FOR.get(key)
        src = os.path.join(args.art, f"{art}.png") if art else None
        if src and os.path.exists(src) and art in shapes:
            rgb, mask = avatar_art.load(src)
            face = avatar_art.face_patch(rgb, mask, 256)
            pal = {k: tuple(v) for k, v in shapes[art]["palette"].items()}
            skin_tex.paint(pal, d["sex"], face).save(f"{OUT}/skins/{key}.webp", "WEBP", quality=86, method=5)
            face.convert("RGB").save(f"{OUT}/faces/{key}.webp", "WEBP", quality=88)
            me = shapes[art]["measure"]
            bulk = (me["bulk"] - BULK_LO) / (BULK_HI - BULK_LO)
            d["build"] = round(float(np.clip(bulk, 0, 1)) * 0.85, 3)
            if d["sex"] == "female":
                d["hipBase"] = round(float(np.clip((me["hourglass"] - 0.6) / 1.2, 0, 1)) * 0.45, 3)
        elif not os.path.exists(f"{OUT}/skins/{key}.webp"):
            raise SystemExit(f"no artwork for {key}")
        avatars.append(d)
    json.dump(avatars, open(f"{OUT}/avatars.json", "w"), indent=1)

    if not args.skip_sounds:
        build_sounds(f"{OUT}/sounds")
    json.dump(manifest, open(f"{OUT}/MANIFEST.json", "w"), indent=1)
    total = sum(os.path.getsize(os.path.join(dp, f)) for dp, _, fs in os.walk(OUT) for f in fs)
    print(f"assets written to {OUT}: {total / 1e6:.2f} MB")


if __name__ == "__main__":
    main()
