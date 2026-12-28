"""Rebuilds a heavy, blocky model as a light cube mesh: python voxelize.py <in.glb> <out.glb> [cells along height; detected if omitted].

Needs numpy and Pillow. MCglTF draws every triangle each frame, so models with hundreds of thousands must be reduced.
"""
import io
import json
import struct
import sys

import numpy as np
from PIL import Image


def load(path):
    """Positions, texture coordinates, triangles and base colour image of the first primitive."""
    data = open(path, "rb").read()
    n = struct.unpack("<I", data[12:16])[0]
    g = json.loads(data[20:20 + n])
    b = data[28 + n:]

    def array(i):
        a = g["accessors"][i]
        v = g["bufferViews"][a["bufferView"]]
        t = {5123: "<u2", 5125: "<u4", 5126: "<f4"}[a["componentType"]]
        s = {"SCALAR": 1, "VEC2": 2, "VEC3": 3}[a["type"]]
        size = np.dtype(t).itemsize * s
        stride = v.get("byteStride", size)
        o = v.get("byteOffset", 0) + a.get("byteOffset", 0)
        raw = np.frombuffer(b, np.uint8, (a["count"] - 1) * stride + size, o)
        if stride != size:
            raw = np.lib.stride_tricks.sliding_window_view(raw, size)[::stride]
        return np.frombuffer(raw.tobytes(), t).reshape(a["count"], s)

    p = g["meshes"][0]["primitives"][0]
    texture = g["textures"][g["materials"][p["material"]]["pbrMetallicRoughness"]["baseColorTexture"]["index"]]
    view = g["bufferViews"][g["images"][texture["source"]]["bufferView"]]
    o = view.get("byteOffset", 0)
    image = np.asarray(Image.open(io.BytesIO(b[o:o + view["byteLength"]])).convert("RGB"))
    return (array(p["attributes"]["POSITION"]).astype(float), array(p["attributes"]["TEXCOORD_0"]).astype(float),
            array(p["indices"]).reshape(-1, 3).astype(int), image)


def sample(positions, uv, faces, image, count):
    """Coloured points spread evenly over the surface."""
    rng = np.random.default_rng(1)
    tri = positions[faces]
    area = np.linalg.norm(np.cross(tri[:, 1] - tri[:, 0], tri[:, 2] - tri[:, 0]), axis=1)
    pick = rng.choice(len(faces), count, p=area / area.sum())
    r1, r2 = np.sqrt(rng.random(count)), rng.random(count)
    w = np.stack([1 - r1, r1 * (1 - r2), r1 * r2], 1)[:, :, None]
    points = (tri[pick] * w).sum(1)
    st = (uv[faces[pick]] * w).sum(1) % 1
    height, width = image.shape[:2]
    normals = np.cross(tri[pick, 1] - tri[pick, 0], tri[pick, 2] - tri[pick, 0])
    normals /= np.maximum(np.linalg.norm(normals, axis=1), 1e-12)[:, None]
    colors = image[(st[:, 1] * (height - 1)).astype(int), (st[:, 0] * (width - 1)).astype(int)]
    return points, colors, normals


def best_resolution(points, colors, normals):
    """The grid on which cells are most uniform in colour, i.e. the one the model was built on."""
    gray = colors.mean(1)
    scores = {}
    for resolution in range(24, 49):
        index, shape = cells_of(points, normals, resolution)
        flat = np.ravel_multi_index(index.T, shape)
        count = np.maximum(np.bincount(flat), 1)
        variance = np.bincount(flat, gray * gray) / count - (np.bincount(flat, gray) / count) ** 2
        # Weighted by samples; finer grids are always a little purer, so they pay for their size.
        scores[resolution] = variance[flat].mean() * resolution ** 0.5
    return min(scores, key=scores.get)


def cells_of(points, normals, resolution):
    """Grid cell of every sample; samples are pulled inwards so a surface on a cell border stays in one layer."""
    low = points.min(0)
    cell = (points.max(0)[1] - low[1]) / resolution
    inward = points - normals * cell * 0.25
    size = np.maximum(np.round((points.max(0) - low) / cell).astype(int), 1)
    index = np.clip(((inward - low) / cell).astype(int), 0, size - 1) + 1
    return index, tuple(size + 2)


def voxelize(source, target, resolution=None):
    points, colors, normals = sample(*load(source), 3_000_000)
    resolution = resolution or best_resolution(points[::10], colors[::10], normals[::10])
    low = points.min(0)
    cell = (points.max(0)[1] - low[1]) / resolution
    index, shape = cells_of(points, normals, resolution)
    flat = np.ravel_multi_index(index.T, shape)
    solid = (np.bincount(flat, minlength=np.prod(shape)) > 0).reshape(shape)

    # Median colour of every cell, separately for each of its six sides: averaging, or mixing the front of a
    # cube with its flank, washes out small details such as eyes.
    def medians(select):
        ids, rgb = flat[select], colors[select]
        color = np.zeros((np.prod(shape), 3))
        used, start, count = np.unique(np.sort(ids), return_index=True, return_counts=True)
        for c in range(3):
            color[used, c] = rgb[:, c][np.lexsort((rgb[:, c], ids))][start + count // 2]
        return color, np.isin(np.arange(np.prod(shape)), used)

    anywhere, _ = medians(np.ones(len(flat), bool))
    main = np.abs(normals).argmax(1)
    sides = []
    for axis in range(3):
        for sign in (-1, 1):
            color, found = medians((main == axis) & (np.sign(normals[:, axis]) == sign))
            sides.append(np.where(found[:, None], color, anywhere))
    print(f"grid {resolution} cells tall")

    # Flood the outside, so that faces are only made where they can be seen.
    outside = np.zeros(shape, bool)
    for axis in range(3):
        for end in (0, -1):
            outside[tuple(end if a == axis else slice(None) for a in range(3))] = True
    while True:
        grown = outside.copy()
        for axis in range(3):
            grown |= np.roll(outside, 1, axis) | np.roll(outside, -1, axis)
        grown &= ~solid
        if (grown == outside).all():
            break
        outside = grown

    cells = np.ravel_multi_index(np.argwhere(solid).T, shape)
    stacked = np.concatenate([side[cells] for side in sides]).astype(np.uint8)
    palette = Image.fromarray(stacked[None]).quantize(256, dither=Image.NONE)
    swatch_of = np.asarray(palette)[0].reshape(6, len(cells))
    lookup = np.zeros((6, np.prod(shape)), int)
    lookup[:, cells] = swatch_of
    swatches = (palette.getpalette() + [0] * 768)[:768]
    atlas = np.repeat(np.repeat(np.array(swatches, np.uint8).reshape(16, 16, 3), 4, 0), 4, 1)

    positions, face_normals, uvs, indices = [], [], [], []
    for axis in range(3):
        for sign in (-1, 1):
            visible = solid & np.roll(outside, -sign, axis)
            normal = np.zeros(3)
            normal[axis] = sign
            u, v = (axis + 1) % 3, (axis + 2) % 3
            corners = [(0, 0), (1, 0), (1, 1), (0, 1)] if sign > 0 else [(0, 0), (0, 1), (1, 1), (1, 0)]
            for voxel in np.argwhere(visible):
                swatch = lookup[2 * axis + (sign > 0), np.ravel_multi_index(voxel, shape)]
                start = len(positions)
                for du, dv in corners:
                    corner = (voxel - 1).astype(float)
                    corner[axis] += 1 if sign > 0 else 0
                    corner[u] += du
                    corner[v] += dv
                    positions.append(low + corner * cell)
                    face_normals.append(normal)
                    uvs.append(((swatch % 16 + 0.5) / 16, (swatch // 16 + 0.5) / 16))
                indices += [start, start + 1, start + 2, start, start + 2, start + 3]
    write(target, np.array(positions, "<f4"), np.array(face_normals, "<f4"), np.array(uvs, "<f4"),
          np.array(indices, "<u4"), atlas)
    print(f"{target}: {len(indices) // 3} triangles")


def write(target, positions, normals, uvs, indices, atlas):
    png = io.BytesIO()
    Image.fromarray(atlas).save(png, "PNG")
    binary, views = bytearray(), []
    for blob in (positions.tobytes(), normals.tobytes(), uvs.tobytes(), indices.tobytes(), png.getvalue()):
        views.append({"buffer": 0, "byteOffset": len(binary), "byteLength": len(blob)})
        binary += blob + b"\0" * (-len(blob) % 4)

    def accessor(view, component, count, kind):
        return {"bufferView": view, "componentType": component, "count": count, "type": kind}

    position = accessor(0, 5126, len(positions), "VEC3")
    position["min"], position["max"] = positions.min(0).tolist(), positions.max(0).tolist()
    gltf = {
        "asset": {"version": "2.0"}, "scene": 0, "scenes": [{"nodes": [0]}], "nodes": [{"mesh": 0}],
        "meshes": [{"primitives": [{"attributes": {"POSITION": 0, "NORMAL": 1, "TEXCOORD_0": 2},
                                    "indices": 3, "material": 0}]}],
        "materials": [{"pbrMetallicRoughness": {"baseColorTexture": {"index": 0},
                                                "metallicFactor": 0, "roughnessFactor": 1}}],
        "textures": [{"source": 0, "sampler": 0}], "samplers": [{"magFilter": 9728, "minFilter": 9728}],
        "images": [{"bufferView": 4, "mimeType": "image/png"}],
        "accessors": [position, accessor(1, 5126, len(normals), "VEC3"), accessor(2, 5126, len(uvs), "VEC2"),
                      accessor(3, 5125, len(indices), "SCALAR")],
        "bufferViews": views, "buffers": [{"byteLength": len(binary)}],
    }
    text = json.dumps(gltf).encode()
    text += b" " * (-len(text) % 4)
    with open(target, "wb") as out:
        out.write(struct.pack("<4sII", b"glTF", 2, 28 + len(text) + len(binary)))
        out.write(struct.pack("<I4s", len(text), b"JSON") + text)
        out.write(struct.pack("<I4s", len(binary), b"BIN\0") + bytes(binary))


if __name__ == "__main__":
    voxelize(sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else None)
