# Journey to Fitness — character model specification

Hand this page to a 3D artist, or use it as a checklist when buying a model. A model that meets it
drops into the game with **no code changes**: copy the file in, rebuild, done.

Check any candidate before you pay for it:

```
python3 tools/validate_character.py path/to/model.glb
```

It prints PASS / WARN / FAIL per requirement and writes out the `custom.json` the game needs.

## Where the files go

```
app/src/main/assets/game/characters/male_custom.glb     <- replaces the male character
app/src/main/assets/game/characters/female_custom.glb   <- replaces the female character
app/src/main/assets/game/characters/custom.json         <- from the validator
```

If a `*_custom.glb` is present the game uses it and ignores the built-in stand-in. Remove the file
to go back. The game stops recolouring the body when a custom model is used, because the model
brings its own textures.

## 1. Format and scale

| Requirement | Value |
|---|---|
| Format | glTF 2.0 binary, `.glb`, single file, textures embedded |
| Height | 1.80 m male, 1.71 m female, standing |
| Up axis | +Y. **Facing +Z** (the character looks toward the camera's far distance) |
| Origin | between the feet, on the ground (y = 0) |
| Triangles | up to 60,000 per character |
| Textures | up to 2048×2048, 2 materials or fewer, PBR metallic-roughness |
| Skin weights | max 4 bones per vertex |

Scale and facing can be corrected in `custom.json`, but getting them right in the file is cleaner.

## 2. Skeleton

17 bones minimum. Use these names, or any of the standard rigs the validator recognises
(Mixamo, Unreal, and common `LeftArm` / `upperarm_l` conventions are mapped automatically):

```
hips, spine, chest, neck, head,
upperarm_L, forearm_L, hand_L, upperarm_R, forearm_R, hand_R,
thigh_L, shin_L, foot_L, thigh_R, shin_R, foot_R
```

`_L` is the character's own left. Extra bones (fingers, hair, jaw) are fine and are left alone.

## 3. Animation clips

Named exactly, all in the one `.glb`, all **in place** (the character must not travel — the game
moves it):

| Clip | Length | What it is |
|---|---|---|
| `idle` | 2–3 s, loops | Standing, breathing |
| `run` | loops | Male: athletic jog. Female: **runway catwalk** — feet landing on one line, hip sway, upright, confident |
| `run_athletic` | loops, optional | Female only: the same catwalk with a longer, more powerful stride. The game blends into it as she gets fitter |
| `jump` | 0.7 s | Crouch, leap, tuck, land |
| `slide` | 0.8 s | Drop into a slide and recover |
| `collect` | 0.4 s | Short reach with the right arm |
| `dance_fit` | 2–4 s, loops | Male: energetic victory dance. Female: stylish confident dance with hip movement |
| `dance_funny` | 2–4 s, loops | Comedy twerk, cartoonish and non-explicit, feet planted |

**The feet must not slide.** In every locomotion clip the supporting foot has to stay pinned to the
ground and travel backwards at a constant speed. Then tell us that speed:

> `runSpeed` in `custom.json` = stride length in metres ÷ clip length in seconds.

The game scales playback by `currentSpeed / runSpeed`, so the contact is exact at every game speed.
Get this number wrong and the skating comes straight back.

## 4. Body change (the core mechanic)

Eating healthy grows muscle; eating treats grows the belly (male) or the seat and hips (female),
and both keep growing without a ceiling. Two ways to support it, best first:

**A. Blend shapes (preferred).** Three shape keys on the body mesh, named exactly:

* `athletic` — bigger shoulders, chest, arms, quads; tighter waist
* `belly` — round cartoon belly, softer chest (male character)
* `hips` — wider hips, larger rounder glutes, fuller thighs (female character)

Each must look right at weight 0 → 1 **and stay readable when pushed to 3**, because the game drives
them past 1. Keep the clothing on and the look cartoonish and non-explicit.

**B. No blend shapes.** Set `"boneScaleGrowth": true` in `custom.json` and the game scales the chest,
spine, hips, arm and thigh bones instead. It works on any rig but looks cruder, so ask for the blend
shapes if you can.

## 5. Art direction

One coherent cartoon character, head to toe — the whole point of this rework:

* Stylised 3D cartoon, in the spirit of the avatar artwork in `tools/game_assets/art/`.
* Head sculpted and joined naturally to the neck and shoulders. No flat face card, no visible seam.
* Hair as real geometry, not a texture on a dome.
* Defined elbows, wrists, hands with fingers, knees, and proper shoes.
* Muscular characters visibly muscular; lean characters lean. Faces, skin and clothing all shaded in
  the same style, so nothing looks pasted on.
* All characters adult; athletic and playful, never explicit.

## 6. Where to get them

* **Mixamo** (free, Adobe account). Characters plus a large clip library — it has catwalk walks,
  twerk, victory dances, jumps and slides. Download the character as FBX, download each clip
  "without skin", combine and rename them in Blender, export `.glb`. No blend shapes, so use option B.
* **Fab / Sketchfab / CGTrader / TurboSquid.** Search "stylized fitness character rigged". Check the
  licence allows use in a distributed app, and ask the seller for the blend shapes in section 4.
* **A freelance 3D character artist.** Send them this page. Two characters with the eight clips and
  three blend shapes is a well-defined, bounded job.

Keep whatever licence comes with the model alongside it in the repository.
