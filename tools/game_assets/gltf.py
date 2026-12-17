"""Minimal, dependency-light glTF 2.0 (GLB) writer.

Supports what the game needs: multiple primitives per mesh, PBR / unlit materials, embedded PNG
textures, vertex colours, skins (4 joints per vertex), morph targets (POSITION/NORMAL deltas) and
TRS animations. Output is validated by Filament's gltfio loader in the app.
"""
import io
import json
import struct

import numpy as np

FLOAT, UINT16, UINT32, UBYTE = 5126, 5123, 5125, 5121
ARRAY_BUFFER, ELEMENT_ARRAY_BUFFER = 34962, 34963


class GltfBuilder:
    def __init__(self):
        self.bin = bytearray()
        self.j = {
            "asset": {"version": "2.0", "generator": "journey-to-fitness asset pipeline"},
            "scene": 0, "scenes": [{"nodes": []}], "nodes": [], "meshes": [], "materials": [],
            "accessors": [], "bufferViews": [], "buffers": [],
        }
        self._mat_cache = {}

    # ---------------------------------------------------------------- buffers
    def _view(self, data: bytes, target=None):
        while len(self.bin) % 4:
            self.bin.append(0)
        off = len(self.bin)
        self.bin.extend(data)
        bv = {"buffer": 0, "byteOffset": off, "byteLength": len(data)}
        if target:
            bv["target"] = target
        self.j["bufferViews"].append(bv)
        return len(self.j["bufferViews"]) - 1

    def _accessor(self, arr, ctype, atype, target=None, minmax=False, normalized=False):
        arr = np.ascontiguousarray(arr)
        view = self._view(arr.tobytes(), target)
        acc = {"bufferView": view, "componentType": ctype, "count": int(arr.shape[0]), "type": atype}
        if normalized:
            acc["normalized"] = True
        if minmax:
            a2 = arr.reshape(arr.shape[0], -1)
            acc["min"] = [float(x) for x in a2.min(0)]
            acc["max"] = [float(x) for x in a2.max(0)]
        self.j["accessors"].append(acc)
        return len(self.j["accessors"]) - 1

    # -------------------------------------------------------------- materials
    def texture(self, png_bytes: bytes, repeat=True):
        img = self._view(png_bytes)
        self.j.setdefault("images", []).append({"bufferView": img, "mimeType": "image/png"})
        self.j.setdefault("samplers", [])
        if not self.j["samplers"]:
            self.j["samplers"].append({"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 10497})
            self.j["samplers"].append({"magFilter": 9729, "minFilter": 9987, "wrapS": 33071, "wrapT": 33071})
        self.j.setdefault("textures", []).append({"source": len(self.j["images"]) - 1, "sampler": 0 if repeat else 1})
        return len(self.j["textures"]) - 1

    def material(self, name, color=(1, 1, 1, 1), metallic=0.0, roughness=0.6, emissive=None,
                 texture=None, unlit=False, double_sided=False, blend=False):
        key = (name, tuple(color), metallic, roughness, tuple(emissive) if emissive else None, texture, unlit, double_sided, blend)
        if key in self._mat_cache:
            return self._mat_cache[key]
        c = list(color) + ([1.0] if len(color) == 3 else [])
        m = {"name": name, "pbrMetallicRoughness": {"baseColorFactor": [float(x) for x in c],
                                                    "metallicFactor": float(metallic), "roughnessFactor": float(roughness)}}
        if texture is not None:
            m["pbrMetallicRoughness"]["baseColorTexture"] = {"index": texture}
        if emissive:
            m["emissiveFactor"] = [float(x) for x in emissive]
        if unlit:
            m["extensions"] = {"KHR_materials_unlit": {}}
            self.j.setdefault("extensionsUsed", [])
            if "KHR_materials_unlit" not in self.j["extensionsUsed"]:
                self.j["extensionsUsed"].append("KHR_materials_unlit")
        if double_sided:
            m["doubleSided"] = True
        if blend:
            m["alphaMode"] = "BLEND"
        self.j["materials"].append(m)
        idx = len(self.j["materials"]) - 1
        self._mat_cache[key] = idx
        return idx

    # ----------------------------------------------------------------- meshes
    def mesh(self, name, prims, target_names=None):
        """prims: list of (Mesh, material_index). All prims must have the same number of morph targets."""
        out = []
        for m, mat in prims:
            attrs = {
                "POSITION": self._accessor(m.pos.astype(np.float32), FLOAT, "VEC3", ARRAY_BUFFER, minmax=True),
                "NORMAL": self._accessor(m.nrm.astype(np.float32), FLOAT, "VEC3", ARRAY_BUFFER),
            }
            if m.uv is not None:
                attrs["TEXCOORD_0"] = self._accessor(m.uv.astype(np.float32), FLOAT, "VEC2", ARRAY_BUFFER)
            if m.col is not None:
                attrs["COLOR_0"] = self._accessor(m.col.astype(np.float32), FLOAT, "VEC4", ARRAY_BUFFER)
            if m.joints is not None:
                attrs["JOINTS_0"] = self._accessor(m.joints.astype(np.uint16), UINT16, "VEC4", ARRAY_BUFFER)
                attrs["WEIGHTS_0"] = self._accessor(m.weights.astype(np.float32), FLOAT, "VEC4", ARRAY_BUFFER)
            idx = m.idx.astype(np.uint32 if m.pos.shape[0] > 65535 else np.uint16).reshape(-1)
            p = {"attributes": attrs, "material": mat,
                 "indices": self._accessor(idx, UINT32 if idx.dtype == np.uint32 else UINT16, "SCALAR", ELEMENT_ARRAY_BUFFER)}
            if m.targets:
                p["targets"] = []
                for t in m.targets:
                    td = {"POSITION": self._accessor(t["POSITION"].astype(np.float32), FLOAT, "VEC3", ARRAY_BUFFER, minmax=True)}
                    if "NORMAL" in t:
                        td["NORMAL"] = self._accessor(t["NORMAL"].astype(np.float32), FLOAT, "VEC3", ARRAY_BUFFER)
                    p["targets"].append(td)
            out.append(p)
        mesh = {"name": name, "primitives": out}
        if target_names:
            mesh["extras"] = {"targetNames": target_names}
            mesh["weights"] = [0.0] * len(target_names)
        self.j["meshes"].append(mesh)
        return len(self.j["meshes"]) - 1

    def node(self, name, mesh=None, t=None, r=None, s=None, children=None, skin=None, root=False):
        n = {"name": name}
        if mesh is not None:
            n["mesh"] = mesh
        if t is not None:
            n["translation"] = [float(x) for x in t]
        if r is not None:
            n["rotation"] = [float(x) for x in r]
        if s is not None:
            n["scale"] = [float(x) for x in s]
        if children:
            n["children"] = list(children)
        if skin is not None:
            n["skin"] = skin
        self.j["nodes"].append(n)
        i = len(self.j["nodes"]) - 1
        if root:
            self.j["scenes"][0]["nodes"].append(i)
        return i

    def add_child(self, parent, child):
        self.j["nodes"][parent].setdefault("children", []).append(child)

    def skin(self, joints, inverse_bind, skeleton=None):
        acc = self._accessor(np.asarray(inverse_bind, np.float32).reshape(-1, 16), FLOAT, "MAT4")
        s = {"joints": list(joints), "inverseBindMatrices": acc}
        if skeleton is not None:
            s["skeleton"] = skeleton
        self.j.setdefault("skins", []).append(s)
        return len(self.j["skins"]) - 1

    def animation(self, name, channels):
        """channels: list of (node, path, times[N], values[N, k])."""
        samplers, chans = [], []
        for node, path, times, values in channels:
            ti = self._accessor(np.asarray(times, np.float32).reshape(-1, 1), FLOAT, "SCALAR", minmax=True)
            vals = np.asarray(values, np.float32)
            vi = self._accessor(vals, FLOAT, {3: "VEC3", 4: "VEC4"}[vals.shape[1]])
            samplers.append({"input": ti, "output": vi, "interpolation": "LINEAR"})
            chans.append({"sampler": len(samplers) - 1, "target": {"node": node, "path": path}})
        self.j.setdefault("animations", []).append({"name": name, "samplers": samplers, "channels": chans})

    # ------------------------------------------------------------------ write
    def write(self, path):
        while len(self.bin) % 4:
            self.bin.append(0)
        self.j["buffers"] = [{"byteLength": len(self.bin)}]
        js = json.dumps(self.j, separators=(",", ":")).encode()
        while len(js) % 4:
            js += b" "
        total = 12 + 8 + len(js) + 8 + len(self.bin)
        with open(path, "wb") as f:
            f.write(struct.pack("<III", 0x46546C67, 2, total))
            f.write(struct.pack("<I4s", len(js), b"JSON")); f.write(js)
            f.write(struct.pack("<I4s", len(self.bin), b"BIN\0")); f.write(self.bin)
        return total


def png_bytes(img):
    b = io.BytesIO()
    img.save(b, "PNG")
    return b.getvalue()
