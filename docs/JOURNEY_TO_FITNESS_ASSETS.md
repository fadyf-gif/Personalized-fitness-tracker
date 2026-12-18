# Journey to Fitness: asset status and replacement specification

The game is fully playable offline with the assets in `app/src/main/assets/game/`. All 3D assets
are **procedurally generated stand-ins** built by `tools/game_assets/build_all.py`; they are real
rigged, animated, morph-target glTF 2.0 files, but they are not hand-modelled, sculpted or
artist-animated. This document lists exactly what is a stand-in and what a premium replacement must
provide so it drops in without code changes.

## Status at a glance

| Asset | Count | Status | Notes |
|---|---|---|---|
| Base characters (`characters/male.glb`, `female.glb`) | 2 | **Stand-in** | Low-poly parametric bodies, skinned to a 17-joint rig, 3 morph targets, 7 clips each |
| Per-avatar looks (`avatars.json` + `faces/*.webp`) | 26 | **Stand-in** | Hair style, colours, build baseline and the avatar's face from the app artwork on a textured head |
| Food models (`foods/*.glb`) | 30 | **Stand-in** | Stylised low-poly, vertex-coloured; recognisable but not premium |
| Environment (`env/*.glb`) | 20 | **Stand-in** | Road, 6 buildings, props, billboards, finish arch, sky, rings, sparkles |
| Sounds (`sounds/*.ogg`) | 7 | **Stand-in** | Synthesised effects and a simple 120 bpm loop |
| Game logic, scoring, fairness, saves | — | Complete | 14 unit tests |
| Renderer, animation blending, morphs, camera, HUD, results | — | Complete | Filament 1.75.0 |

## Character models (highest-value replacement)

Each sex has **one** base GLB; every avatar is that base with a different look applied at runtime.

* **Format:** glTF 2.0 binary (`.glb`), metres, +Y up, character faces **+Z**, feet at y = 0, origin between the feet. Height: male ≈ 1.80 m, female ≈ 1.71 m.
* **Budget:** ≤ 25 k triangles total, ≤ 4 materials on the body, textures ≤ 1024² (KTX2/PNG), 4 bone influences max.
* **Skeleton (names must match exactly):** `hips` (root, carries translation), `spine`, `chest`, `neck`, `head`, `upperarm_L/R`, `forearm_L/R`, `hand_L/R`, `thigh_L/R`, `shin_L/R`, `foot_L/R`. `_L` is the character's left (+X).
* **Body mesh node named `body`** with these primitives **in this order** (the game recolours them by index): `torso_shoulder`, `torso_upper`, `torso_mid`, `torso_lower`, `sleeve`, `arm`, `thigh`, `legwear`, `neck`. Each uses a material with a `baseColorFactor` the game overrides (white/neutral texture recommended).
* **Morph targets on `body`, in this order:** `athletic` (broader shoulders, defined chest, arms and abs), `belly` (male fat stage: round, cartoon belly and softer chest), `hips` (female curvy stage: wider hips and larger, rounder glutes). Each must look good at any weight 0–1 and in every animation. Keep them cartoon-proportioned and non-explicit; clothing stays fully on.
* **Rigid child parts:** `head` (2 primitives: face, then skin), `hair_<style>` for the 9 styles `short, short_spiky, ape, long_wavy, long_straight, shoulder_wavy, ponytail, curly_ponytail, short_curly`, `hand_L/R`, `wristband_L/R`, `shoe_L/R` (2 primitives: upper, sole). The face primitive samples `baseColorMap` (the game swaps it per avatar). A premium build may instead ship one GLB per avatar; that needs a small loader change, noted below.
* **Animation clips (names must match):** `idle` (loop), `run` (loop; male athletic jog about 0.66 s per cycle, female confident catwalk-style run about 0.8 s), `jump` (0.7 s, takeoff to land), `slide` (0.8 s), `collect` (0.4 s, right-arm reach), `dance_fit` (loop, 3–5 s; male energetic victory dance, female stylish confident dance with hip movement), `dance_funny` (loop, 3–5 s; exaggerated cartoon twerk; male includes comedic belly/elbow flaps). Every clip keys every joint; the first frame of each dance is close to the idle pose so the 0.6 s crossfade is clean.

## Food models (30)

* One GLB per key listed in `foods.json` (15 healthy, 15 unhealthy), file name `<key>.glb`.
* Normalised to about 0.62 m longest side, centred at the origin, upright, ≤ 3 k triangles, one 512² texture or vertex colours, PBR metallic-roughness.
* Must read clearly from 15 m away at phone resolution: strong silhouette and saturated, appetising colour.

## Environment

* `road.glb`: 40 m segment along +Z, 3 lanes 2.2 m wide centred at x = −2.2, 0 and +2.2, kerbs at ±4 m, tileable at both ends.
* `building_0..5.glb`: about 12 m wide facades facing −X; the game rotates them for the other side.
* `tree, lamp, bench, planter, billboard_0..2, finish_arch, sky, ring_healthy, ring_unhealthy, sparkle_healthy, sparkle_unhealthy`: same names; the arch spans x ±4.5 m.

## Sounds

`collect_healthy, collect_unhealthy, swipe, jump, combo, finish` (short OGG Vorbis, under 1 s except finish) and `music.ogg` (seamless loop, 60–120 s, 44.1 kHz). Licence must allow bundling in an app.

## Rebuilding the stand-ins

```
pip install numpy pillow
python3 tools/game_assets/build_all.py   # regenerates app/src/main/assets/game
```
The script expects the face crops in `/tmp/faces`; the generated `faces/*.webp` are committed, so this is only needed when changing faces.

---

## Replacing the stand-in characters with real models

The characters shipped here are procedurally generated stand-ins, built from each avatar's own
full-body artwork (measured build, sampled palette, one baked cartoon atlas). They are coherent and
animate correctly, but they are not sculpted film-quality models.

To swap in purchased or commissioned models, follow **docs/CHARACTER_MODEL_SPEC.md** and check the
file with `python3 tools/validate_character.py <file>.glb`. Dropping
`characters/male_custom.glb` / `characters/female_custom.glb` plus `characters/custom.json` into
`app/src/main/assets/game/` is the whole integration — no code changes.
