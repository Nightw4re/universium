"""Copies what the Horizon mod shows from the Java mod's resources into assets/ and data/, which Git ignores.

Run from anywhere before `cargo horizon-mod build`. The Java resources stay the only place to edit them.
"""

import json
import shutil
from pathlib import Path

RUST = Path(__file__).resolve().parents[1]
COMMON = RUST.parent / "common/src/main/resources"
ITEMS = ["conductive_wire", "structural_plate", "control_chip", "machine_casing", "copper_coil", "power_cell", "field_lens"]
BLOCKS = ["energy_shield", "creative_energy_source"]
# The order of the creative tab is that of the Java mod, as Setup.java lists it.
TAB = ITEMS + BLOCKS


def copy(relative):
    source, target = COMMON / relative, RUST / relative
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)


def textures(model, seen):
    if model in seen or not model.startswith("astrafabrica:"):
        return
    seen.add(model)
    path = f"assets/astrafabrica/models/{model.split(':')[1]}.json"
    copy(path)
    content = json.loads((COMMON / path).read_text(encoding="utf-8"))
    textures(content.get("parent", ""), seen)
    for texture in content.get("textures", {}).values():
        if texture.startswith("astrafabrica:"):
            file = f"assets/astrafabrica/textures/{texture.split(':')[1]}.png"
            copy(file)
            if (COMMON / (file + ".mcmeta")).exists():
                copy(file + ".mcmeta")


def main():
    for folder in ("assets", "data"):
        shutil.rmtree(RUST / folder, ignore_errors=True)
    seen = set()
    for name in ITEMS + BLOCKS:
        copy(f"assets/astrafabrica/items/{name}.json")
        item = json.loads((COMMON / f"assets/astrafabrica/items/{name}.json").read_text(encoding="utf-8"))
        textures(item["model"]["model"], seen)
        if (COMMON / f"data/astrafabrica/recipe/{name}.json").exists():
            copy(f"data/astrafabrica/recipe/{name}.json")
    for name in BLOCKS:
        copy(f"data/astrafabrica/loot_table/blocks/{name}.json")
        # The Horizon blocks have no states of their own yet: one model each.
        state = RUST / f"assets/astrafabrica/blockstates/{name}.json"
        state.parent.mkdir(parents=True, exist_ok=True)
        state.write_text(json.dumps({"variants": {"": {"model": f"astrafabrica:block/{name}"}}}), encoding="utf-8")
    for language in ("en_us", "cs_cz"):
        words = json.loads((COMMON / f"assets/astrafabrica/lang/{language}.json").read_text(encoding="utf-8"))
        mine = {key: value for key, value in words.items()
                if any(key in (f"item.astrafabrica.{name}", f"block.astrafabrica.{name}") for name in ITEMS + BLOCKS)
                or key == "itemGroup.astrafabrica"}
        target = RUST / f"assets/astrafabrica/lang/{language}.json"
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(json.dumps(mine, ensure_ascii=False, indent=2), encoding="utf-8")
    tab = RUST / "data/astrafabrica/horizon/creative_tab/astrafabrica.json"
    tab.parent.mkdir(parents=True, exist_ok=True)
    # Java shows the oxygen generator on the tab; here there is none yet.
    tab.write_text(json.dumps({"title": "itemGroup.astrafabrica", "icon": "astrafabrica:energy_shield",
                               "items": [f"astrafabrica:{name}" for name in TAB]}), encoding="utf-8")
    tag = RUST / "data/minecraft/tags/block/mineable/pickaxe.json"
    tag.parent.mkdir(parents=True, exist_ok=True)
    tag.write_text(json.dumps({"values": [f"astrafabrica:{name}" for name in BLOCKS]}), encoding="utf-8")
    print(f"Copied {len(seen)} models and what they use.")


if __name__ == "__main__":
    main()
