"""Extra synthesised sound effects and the fallback celebration loop for Journey to Fitness.

All sounds here are generated from scratch (no samples), so they carry no third-party licence.
Run:  python3 tools/game_assets/sfx.py      (writes into app/src/main/assets/game/sounds)
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
from build_all import SR, place, tone, write_sound  # noqa: E402

OUT = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "assets", "game", "sounds")


def noise(dur, seed=0, smooth=1):
    n = np.random.default_rng(seed).normal(0, 1, int(SR * dur))
    if smooth > 1:
        k = np.ones(smooth) / smooth
        n = np.convolve(n, k, "same")
    return n


def mix(*sigs):
    out = np.zeros(max(len(x) for x in sigs))
    for x in sigs:
        out[: len(x)] += x
    return out


def healthy_alt():
    """Second healthy pickup: sparkly 'bling' (major sixth up)."""
    b = np.zeros(int(SR * 0.45))
    for k, f in enumerate((1318.5, 2093.0)):
        place(b, mix(tone(f, 0.25, "sine", 0.5, release=0.2), tone(f * 3, 0.12, "sine", 0.06, release=0.1)), k * 0.07)
    return b


def streak(level):
    """Healthy streak: ascending arpeggio, one note longer and higher per tier (tiers 1-3)."""
    base = (659.3, 784.0, 987.8, 1174.7, 1318.5, 1568.0)
    notes = base[: 3 + level]
    b = np.zeros(int(SR * (0.12 * len(notes) + 0.45)))
    for k, f in enumerate(notes):
        place(b, mix(tone(f * (1 + 0.12 * level), 0.16, "square", 0.16, release=0.1), tone(f * (1 + 0.12 * level), 0.2, "sine", 0.35, release=0.15)), k * 0.07)
    place(b, tone(notes[-1] * 2 * (1 + 0.12 * level), 0.4, "sine", 0.18, release=0.35, vib=0.01), len(notes) * 0.07)
    return b


def boing():
    """Playful cartoon spring for unhealthy food."""
    t = np.arange(int(SR * 0.55)) / SR
    f = 180 + 260 * np.exp(-t * 6) * (1 + 0.5 * np.sin(2 * math.pi * 16 * t))
    ph = 2 * math.pi * np.cumsum(f) / SR
    return np.sin(ph) * np.exp(-t * 4.5) * 0.8


def squish():
    """Wet-ish squash: low wobble with a filtered noise smear."""
    b = np.zeros(int(SR * 0.4))
    place(b, tone(240, 0.32, "tri", 0.55, bend=-0.7, vib=0.15, release=0.15), 0)
    n = noise(0.18, 3, 30) * np.linspace(0.5, 0, int(SR * 0.18))
    place(b, n, 0.02)
    return b


def honk():
    """Silly clown-horn double honk."""
    b = np.zeros(int(SR * 0.5))
    for k in range(2):
        place(b, tone(330, 0.14, "square", 0.3, release=0.05, vib=0.04) + tone(415, 0.14, "square", 0.18, release=0.05), k * 0.18)
    return b


def slide():
    n = noise(0.35, 7, 8)
    t = np.arange(len(n)) / SR
    return n * np.sin(math.pi * t / 0.35) ** 2 * 0.6


def celebration_loop():
    """Fallback finish-line soundtrack: 8 bars at 124 bpm, funky bass, claps, bright stabs.
    Distinct from the gameplay loop (different tempo, key and groove) and loops seamlessly."""
    bpm = 124; beat = 60 / bpm; bars = 8
    dur = bars * 4 * beat
    m = np.zeros(int(SR * dur) + SR)
    prog = [(293.7, 370.0, 440.0), (329.6, 415.3, 493.9), (246.9, 311.1, 370.0), (277.2, 349.2, 415.3)]  # D E B C#
    bass_pat = [0, None, 0, 12, None, 7, 0, None, 0, None, 0, 12, 10, None, 7, 5]  # funky 16ths (semitones)
    for bar in range(bars):
        root = prog[bar % 4][0] / 4
        for s, st in enumerate(bass_pat):
            if st is None:
                continue
            at = (bar * 4 + s * 0.25) * beat
            place(m, tone(root * 2 ** (st / 12), beat * 0.22, "square", 0.22, release=0.03) + tone(root * 2 ** (st / 12), beat * 0.22, "sine", 0.35, release=0.03), at)
        for b4 in range(4):
            at = (bar * 4 + b4) * beat
            place(m, tone(95, 0.14, "sine", 0.7, bend=-0.6, release=0.1), at)  # kick
            if b4 % 2 == 1:
                place(m, noise(0.09, bar * 8 + b4, 3) * np.linspace(0.45, 0, int(SR * 0.09)), at)  # clap
            place(m, noise(0.025, bar * 16 + b4, 1) * np.linspace(0.12, 0, int(SR * 0.025)), at + beat / 2)  # hat
        for off in (0.5, 1.5, 2.75, 3.5):  # chord stabs
            for f in prog[bar % 4]:
                place(m, tone(f * 2, beat * 0.2, "square", 0.05, release=0.05) + tone(f * 2, beat * 0.2, "tri", 0.06, release=0.05), (bar * 4 + off) * beat)
    # fold the tail back onto the start so the loop point is seamless
    n = int(SR * dur)
    tail = m[n:]
    m = m[:n]
    m[: len(tail)] += tail
    return m * 0.7


def main():
    os.makedirs(OUT, exist_ok=True)
    write_sound(f"{OUT}/collect_healthy_2.ogg", healthy_alt())
    for lvl in (1, 2, 3):
        write_sound(f"{OUT}/streak_{lvl}.ogg", streak(lvl))
    write_sound(f"{OUT}/unhealthy_boing.ogg", boing())
    write_sound(f"{OUT}/unhealthy_squish.ogg", squish())
    write_sound(f"{OUT}/unhealthy_honk.ogg", honk())
    write_sound(f"{OUT}/slide.ogg", slide())
    write_sound(f"{OUT}/celebration.ogg", celebration_loop())
    print("ok", sorted(os.listdir(OUT)))


if __name__ == "__main__":
    main()
