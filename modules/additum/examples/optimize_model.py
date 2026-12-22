"""Writes a smaller copy of a .glb: textures scaled down, and the maps MCglTF does not draw removed.

usage: python optimize_model.py <in.glb> <out.glb> [max texture side, default 1024]
"""
import io
import json
import struct
import sys

from PIL import Image

source, target = sys.argv[1], sys.argv[2]
side = int(sys.argv[3]) if len(sys.argv) > 3 else 1024

data = open(source, "rb").read()
length = struct.unpack_from("<I", data, 12)[0]
gltf = json.loads(data[20:20 + length])
binary = data[28 + length:]

# Only the base colour is drawn.
textures, images = [], []


def keep(reference):
    texture = gltf["textures"][reference["index"]]
    image = gltf["images"][texture["source"]]
    if image not in images:
        images.append(image)
    copy = dict(texture, source=images.index(image))
    if copy not in textures:
        textures.append(copy)
    reference["index"] = textures.index(copy)


for material in gltf.get("materials", []):
    for unused in ("normalTexture", "occlusionTexture", "emissiveTexture"):
        material.pop(unused, None)
    pbr = material.setdefault("pbrMetallicRoughness", {})
    pbr.pop("metallicRoughnessTexture", None)
    pbr["metallicFactor"], pbr["roughnessFactor"] = 0.0, 1.0
    if "baseColorTexture" in pbr:
        keep(pbr["baseColorTexture"])


def view_bytes(index):
    view = gltf["bufferViews"][index]
    offset = view.get("byteOffset", 0)
    return binary[offset:offset + view["byteLength"]]


out, views, moved = bytearray(), [], {}


def append(blob, view):
    while len(out) % 4:
        out.append(0)
    views.append(dict(view, byteOffset=len(out), byteLength=len(blob)))
    out.extend(blob)
    return len(views) - 1


for accessor in gltf["accessors"]:
    old = accessor["bufferView"]
    if old not in moved:
        moved[old] = append(view_bytes(old), gltf["bufferViews"][old])
    accessor["bufferView"] = moved[old]
for image in images:
    picture = Image.open(io.BytesIO(view_bytes(image["bufferView"])))
    picture = picture.convert("RGBA")
    picture.thumbnail((side, side), Image.LANCZOS)
    encoded = io.BytesIO()
    picture.save(encoded, "PNG", optimize=True)
    image["bufferView"] = append(encoded.getvalue(), {"buffer": 0})
    image["mimeType"] = "image/png"

while len(out) % 4:
    out.append(0)
gltf["bufferViews"], gltf["buffers"] = views, [{"byteLength": len(out)}]
gltf["images"], gltf["textures"] = images, textures
text = json.dumps(gltf, separators=(",", ":")).encode()
text += b" " * (-len(text) % 4)
with open(target, "wb") as file:
    file.write(struct.pack("<III", 0x46546C67, 2, 28 + len(text) + len(out)))
    file.write(struct.pack("<II", len(text), 0x4E4F534A) + text)
    file.write(struct.pack("<II", len(out), 0x004E4942) + out)
print(target, len(data), "->", 28 + len(text) + len(out))
