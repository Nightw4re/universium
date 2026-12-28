"""Draws a .glb in its rest pose as a transparent item icon.

usage: python render_icon.py <in.glb> <out.png> [size, default 128]

The model is seen from its front left, a little from above (glTF models look towards +Z).
"""
import io
import json
import struct
import sys

import numpy as np
from PIL import Image

source, target = sys.argv[1], sys.argv[2]
size = int(sys.argv[3]) if len(sys.argv) > 3 else 128
big = size * 4

data = open(source, "rb").read()
length = struct.unpack_from("<I", data, 12)[0]
gltf = json.loads(data[20:20 + length])
binary = data[28 + length:]


def view_bytes(index):
    view = gltf["bufferViews"][index]
    offset = view.get("byteOffset", 0)
    return binary[offset:offset + view["byteLength"]]


def accessor(index):
    a = gltf["accessors"][index]
    view = gltf["bufferViews"][a["bufferView"]]
    kind = np.dtype({5120: "i1", 5121: "u1", 5122: "<i2", 5123: "<u2", 5125: "<u4", 5126: "<f4"}[a["componentType"]])
    width = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}[a["type"]]
    stride = view.get("byteStride") or kind.itemsize * width
    start = view.get("byteOffset", 0) + a.get("byteOffset", 0)
    raw = np.frombuffer(binary, np.uint8, stride * (a["count"] - 1) + kind.itemsize * width, start)
    rows = np.stack([raw[i * stride:i * stride + kind.itemsize * width] for i in range(a["count"])])
    values = rows.view(kind).reshape(a["count"], width).astype(np.float64)
    if a.get("normalized"):
        values /= np.iinfo(kind).max
    return values


def local(node):
    if "matrix" in node:
        return np.array(node["matrix"], float).reshape(4, 4).T
    x, y, z, w = node.get("rotation", [0, 0, 0, 1])
    matrix = np.identity(4)
    matrix[:3, :3] = np.array([
        [1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
        [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
        [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]]) * node.get("scale", [1, 1, 1])
    matrix[:3, 3] = node.get("translation", [0, 0, 0])
    return matrix


world = {}


def walk(index, parent):
    world[index] = parent @ local(gltf["nodes"][index])
    for child in gltf["nodes"][index].get("children", []):
        walk(child, world[index])


for root in gltf["scenes"][gltf.get("scene", 0)]["nodes"]:
    walk(root, np.identity(4))

triangles = []  # positions (3x3), uv (3x2), texture, colour
for index, matrix in world.items():
    node = gltf["nodes"][index]
    if "mesh" not in node:
        continue
    for primitive in gltf["meshes"][node["mesh"]]["primitives"]:
        attributes = primitive["attributes"]
        points = accessor(attributes["POSITION"])
        points = np.c_[points, np.ones(len(points))]
        if "skin" in node:
            skin = gltf["skins"][node["skin"]]
            inverse = accessor(skin["inverseBindMatrices"]).reshape(-1, 4, 4).transpose(0, 2, 1)
            joints = np.array([world[j] @ inverse[n] for n, j in enumerate(skin["joints"])])
            weights = accessor(attributes["WEIGHTS_0"])
            used = accessor(attributes["JOINTS_0"]).astype(int)
            blend = (joints[used] * weights[:, :, None, None]).sum(1)
            points = np.einsum("nij,nj->ni", blend, points)
        else:
            points = points @ matrix.T
        pbr = gltf.get("materials", [{}])[primitive.get("material", 0)].get("pbrMetallicRoughness", {})
        colour = np.array(pbr.get("baseColorFactor", [1, 1, 1, 1]), float)
        texture = None
        if "baseColorTexture" in pbr:
            image = gltf["images"][gltf["textures"][pbr["baseColorTexture"]["index"]]["source"]]
            texture = np.array(Image.open(io.BytesIO(view_bytes(image["bufferView"]))).convert("RGBA"), float) / 255
        uv = accessor(attributes["TEXCOORD_0"]) if "TEXCOORD_0" in attributes else np.zeros((len(points), 2))
        order = accessor(primitive["indices"]).astype(int).ravel() if "indices" in primitive else np.arange(len(points))
        for face in order.reshape(-1, 3):
            triangles.append((points[face, :3], uv[face], texture, colour))

turn, tilt = np.radians(-40), np.radians(18)
camera = (np.array([[1, 0, 0], [0, np.cos(tilt), -np.sin(tilt)], [0, np.sin(tilt), np.cos(tilt)]])
          @ np.array([[np.cos(turn), 0, np.sin(turn)], [0, 1, 0], [-np.sin(turn), 0, np.cos(turn)]]))
seen = np.array([t[0] for t in triangles]) @ camera.T
low, high = seen.reshape(-1, 3).min(0), seen.reshape(-1, 3).max(0)
scale = big * 0.94 / max(high[:2] - low[:2])
middle = (low + high) / 2

picture = np.zeros((big, big, 4))
depth = np.full((big, big), -np.inf)
light = np.array([-0.3, 0.7, 0.65])
light /= np.linalg.norm(light)
for corners, (_, uv, texture, colour) in zip(seen, triangles):
    x = (corners[:, 0] - middle[0]) * scale + big / 2
    y = big / 2 - (corners[:, 1] - middle[1]) * scale
    area = (x[1] - x[0]) * (y[2] - y[0]) - (x[2] - x[0]) * (y[1] - y[0])
    if abs(area) < 1e-9:
        continue
    columns = np.arange(max(0, int(x.min())), min(big, int(x.max()) + 2))
    lines = np.arange(max(0, int(y.min())), min(big, int(y.max()) + 2))
    px, py = np.meshgrid(columns + 0.5, lines + 0.5)
    b = ((px - x[0]) * (y[2] - y[0]) - (x[2] - x[0]) * (py - y[0])) / area
    c = ((x[1] - x[0]) * (py - y[0]) - (px - x[0]) * (y[1] - y[0])) / area
    a = 1 - b - c
    z = a * corners[0, 2] + b * corners[1, 2] + c * corners[2, 2]
    rows, cols = np.ix_(lines, columns)
    front = (a >= -1e-6) & (b >= -1e-6) & (c >= -1e-6) & (z > depth[rows, cols])
    if not front.any():
        continue
    shades = np.broadcast_to(colour, front.shape + (4,)).copy()
    if texture is not None:
        u = (a * uv[0, 0] + b * uv[1, 0] + c * uv[2, 0]) % 1
        v = (a * uv[0, 1] + b * uv[1, 1] + c * uv[2, 1]) % 1
        shades *= texture[(v * (texture.shape[0] - 1)).astype(int), (u * (texture.shape[1] - 1)).astype(int)]
    front &= shades[..., 3] > 0.5
    normal = np.cross(corners[1] - corners[0], corners[2] - corners[0])
    normal /= np.linalg.norm(normal) or 1
    shades[..., :3] *= 0.6 + 0.4 * abs(normal @ light)
    shades[..., 3] = 1
    where_line, where_column = np.nonzero(front)
    picture[lines[where_line], columns[where_column]] = shades[front]
    depth[lines[where_line], columns[where_column]] = z[front]

# Averaged over the covered samples only, so that the edge does not darken.
blocks = picture.reshape(size, 4, size, 4, 4).sum((1, 3))
cover = blocks[..., 3:]
icon = np.dstack([blocks[..., :3] / np.maximum(cover, 1), cover / 16])
Image.fromarray((np.clip(icon, 0, 1) * 255).round().astype(np.uint8)).save(target, "PNG", optimize=True)
print(target, len(triangles), "triangles, covers", f"{(icon[..., 3] > 0.5).mean():.0%}")
