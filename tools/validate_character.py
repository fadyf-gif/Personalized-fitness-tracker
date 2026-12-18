#!/usr/bin/env python3
"""Check a purchased or commissioned character GLB against what Journey to Fitness needs.

    python3 tools/validate_character.py path/to/male_custom.glb

Prints PASS/WARN/FAIL per requirement and, at the end, the custom.json the game should use with
this model (bone name mapping and the run clip's ground speed are filled in where they can be
detected). Nothing is modified.
"""
import json
import math
import struct
import sys

NEEDED_CLIPS = ["idle", "run", "jump", "slide", "collect", "dance_fit", "dance_funny"]
OPTIONAL_CLIPS = ["run_athletic"]
OUR_BONES = ["hips", "spine", "chest", "neck", "head",
             "upperarm_L", "forearm_L", "hand_L", "upperarm_R", "forearm_R", "hand_R",
             "thigh_L", "shin_L", "foot_L", "thigh_R", "shin_R", "foot_R"]
# common rigs we can map automatically
ALIASES = {
    "hips": ["hips", "pelvis", "mixamorig:Hips", "Hips", "Bip01_Pelvis", "root"],
    "spine": ["spine", "mixamorig:Spine", "Spine", "spine_01"],
    "chest": ["chest", "mixamorig:Spine2", "Spine2", "spine_03", "UpperChest"],
    "neck": ["neck", "mixamorig:Neck", "Neck"],
    "head": ["head", "mixamorig:Head", "Head"],
    "upperarm_L": ["upperarm_L", "mixamorig:LeftArm", "LeftArm", "upperarm_l", "arm_L"],
    "forearm_L": ["forearm_L", "mixamorig:LeftForeArm", "LeftForeArm", "lowerarm_l"],
    "hand_L": ["hand_L", "mixamorig:LeftHand", "LeftHand", "hand_l"],
    "upperarm_R": ["upperarm_R", "mixamorig:RightArm", "RightArm", "upperarm_r", "arm_R"],
    "forearm_R": ["forearm_R", "mixamorig:RightForeArm", "RightForeArm", "lowerarm_r"],
    "hand_R": ["hand_R", "mixamorig:RightHand", "RightHand", "hand_r"],
    "thigh_L": ["thigh_L", "mixamorig:LeftUpLeg", "LeftUpLeg", "thigh_l"],
    "shin_L": ["shin_L", "mixamorig:LeftLeg", "LeftLeg", "calf_l"],
    "foot_L": ["foot_L", "mixamorig:LeftFoot", "LeftFoot", "foot_l"],
    "thigh_R": ["thigh_R", "mixamorig:RightUpLeg", "RightUpLeg", "thigh_r"],
    "shin_R": ["shin_R", "mixamorig:RightLeg", "RightLeg", "calf_r"],
    "foot_R": ["foot_R", "mixamorig:RightFoot", "RightFoot", "foot_r"],
}
MORPHS = ["athletic", "belly", "hips"]


def read(path):
    d = open(path, "rb").read()
    if d[:4] != b"glTF":
        sys.exit("Not a .glb file. Export as glTF-Binary (.glb).")
    jl = struct.unpack("<I", d[12:16])[0]
    return json.loads(d[20:20 + jl]), len(d)


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    g, size = read(sys.argv[1])
    ok, warn, bad = [], [], []
    names = [n.get("name", "") for n in g.get("nodes", [])]
    lower = {n.lower(): n for n in names}

    tris = 0
    for m in g.get("meshes", []):
        for p in m["primitives"]:
            if "indices" in p:
                tris += g["accessors"][p["indices"]]["count"] // 3
    (ok if tris <= 60000 else warn).append(f"{tris:,} triangles (budget 60,000 for both characters)")
    (ok if size <= 24 * 1024 * 1024 else warn).append(f"file is {size/1e6:.1f} MB (keep under 24 MB)")

    # skeleton
    mapping, missing = {}, []
    for b in OUR_BONES:
        hit = next((a for a in ALIASES[b] if a in names or a.lower() in lower), None)
        if hit:
            mapping[b] = names[names.index(hit)] if hit in names else lower[hit.lower()]
        else:
            missing.append(b)
    if not missing:
        ok.append("skeleton: all 17 bones found" + ("" if all(mapping[b] == b for b in mapping) else " (via name mapping)"))
    else:
        bad.append("skeleton: missing " + ", ".join(missing))

    # clips
    clips = [a.get("name", "") for a in g.get("animations", [])]
    for c in NEEDED_CLIPS:
        (ok if c in clips else bad).append(f"clip '{c}'" + ("" if c in clips else " MISSING"))
    for c in OPTIONAL_CLIPS:
        (ok if c in clips else warn).append(f"clip '{c}'" + ("" if c in clips else " missing (female power walk; optional)"))
    extra = [c for c in clips if c not in NEEDED_CLIPS + OPTIONAL_CLIPS]
    if extra:
        warn.append("unused clips: " + ", ".join(extra[:8]))

    # morph targets
    found = []
    for m in g.get("meshes", []):
        tn = m.get("extras", {}).get("targetNames", [])
        found += [t for t in tn]
    have = [t for t in MORPHS if t in found]
    if len(have) == len(MORPHS):
        ok.append("blend shapes: athletic / belly / hips all present")
    elif have:
        warn.append("blend shapes: only " + ", ".join(have) + " — the rest falls back to bone scaling")
    else:
        warn.append("no blend shapes named athletic/belly/hips — the game will grow the body by scaling bones instead")

    # scale and orientation
    ylo, yhi = None, None
    for m in g.get("meshes", []):
        for p in m["primitives"]:
            acc = g["accessors"][p["attributes"]["POSITION"]]
            if "min" in acc and "max" in acc:
                ylo = acc["min"][1] if ylo is None else min(ylo, acc["min"][1])
                yhi = acc["max"][1] if yhi is None else max(yhi, acc["max"][1])
    sized = (yhi - ylo) if ylo is not None else None
    if sized:
        scale = 1.80 / sized
        (ok if 0.8 < scale < 1.25 else warn).append(f"height {sized:.2f} m (target 1.80 m, suggested scale {scale:.3f})")
    else:
        scale = 1.0

    print(f"\n  {sys.argv[1]}")
    for t in ok:
        print("  PASS  " + t)
    for t in warn:
        print("  WARN  " + t)
    for t in bad:
        print("  FAIL  " + t)
    print("\n  Verdict:", "READY TO DROP IN" if not bad else "NOT USABLE YET — fix the FAIL lines")
    cfg = {"runSpeed": 5.30, "scale": round(scale, 3),
           "boneScaleGrowth": len(have) < len(MORPHS),
           "bones": {k: v for k, v in mapping.items() if k != v}}
    print("\n  Save this as app/src/main/assets/game/characters/custom.json:")
    print("  " + json.dumps(cfg, indent=2).replace("\n", "\n  "))
    print("\n  Set runSpeed to the ground speed the 'run' clip was authored at, in m/s")
    print("  (stride length in metres divided by the clip's length in seconds).\n")


if __name__ == "__main__":
    main()
