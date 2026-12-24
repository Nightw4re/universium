"""Adds the boulder and dog companions: python make_companions.py <rock.glb> <dog.glb> <config/additum>."""
import json
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

from voxelize import load, sample, voxelize

rock, dog, config = (Path(a) for a in sys.argv[1:4])
for folder in ("companions", "models", "icons"):
    (config / folder).mkdir(parents=True, exist_ok=True)
shutil.copy(rock, config / "models/boulder.glb")
voxelize(dog, config / "models/dog.glb")


def icon(model, target):
    """A front view of the model."""
    points, colors, _ = sample(*load(model), 200_000)
    order = np.argsort(points[:, 2])
    low, high = points.min(0), points.max(0)
    scale = 30 / max(high[0] - low[0], high[1] - low[1]) * 4
    x = ((points[order, 0] - (low[0] + high[0]) / 2) * scale + 64).astype(int)
    y = (64 - (points[order, 1] - (low[1] + high[1]) / 2) * scale).astype(int)
    canvas = np.zeros((128, 128, 4), np.uint8)
    canvas[y, x, :3] = colors[order]
    canvas[y, x, 3] = 255
    Image.fromarray(canvas).resize((32, 32), Image.LANCZOS).save(target)


def companion(key, english, czech, data):
    icon(config / f"models/{key}.glb", config / f"icons/{key}.png")
    definition = {"id": key, "model": f"{key}.glb", "name": {"en_us": english, "cs_cz": czech},
                  "icon": f"{key}.png", "show": "inventory", "drops": [], **data}
    (config / f"companions/{key}.json").write_text(json.dumps(definition, indent=2, ensure_ascii=False),
                                                   encoding="utf-8")


companion("boulder", "Mossy Boulder", "Mechový balvan", {
    "type": "orbit", "scale": 0.5, "place": {"sound": "stone", "hardness": 1.5},
    "orbit": {"shape": "figure8", "radius": 1.6, "height": 1.2, "wave": 0.5, "period": 6, "spin": 45},
    "recipes": [{"type": "minecraft:crafting_shapeless",
                 "ingredients": ["minecraft:cobblestone", "minecraft:cobblestone", "minecraft:moss_block",
                                 "minecraft:amethyst_shard"]}],
    "loot": [{"table": "minecraft:chests/simple_dungeon", "chance": 0.1}],
})
companion("dog", "Little Dog", "Pejsek", {
    "type": "follow", "scale": 0.45, "place": {"sound": "wool", "hardness": 0.5},
    "follow": {"distance": 1.8, "speed": 0.35, "teleport": 14, "hop": 0.12},
    "recipes": [{"type": "minecraft:crafting_shapeless",
                 "ingredients": ["minecraft:bone", "minecraft:bone", "minecraft:cooked_beef"]}],
    "loot": [{"table": "minecraft:chests/village/village_plains_house", "chance": 0.1}],
})
print(config / "companions")
