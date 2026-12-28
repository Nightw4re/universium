"""Draws the 16x16 textures of the Core modules, pixel by pixel.

    python tools/icons/module_icons.py [preview.png]

Writes into the textures of the mod and, when a path is given, an overview of them enlarged ten times on a light
and a dark background, with the real size beside. Needs Pillow.
"""
import re
import sys
from pathlib import Path

from PIL import Image, ImageDraw

MODULE = Path(__file__).resolve().parents[2]
TEXTURES = MODULE / "common/src/main/resources/assets/astraporta/textures/item"
UPGRADES = MODULE / "common/src/main/java/com/universium/astraporta/gate/Upgrade.java"

# The chip: outline, shade, face, lit edge. The contacts: lit, gold, shade.
OUTLINE, SHADE, FACE, LIT = (16, 18, 26), (28, 32, 42), (40, 46, 58), (68, 78, 96)
GOLD_LIT, GOLD, GOLD_SHADE = (255, 232, 128), (220, 172, 48), (148, 104, 30)

# Lit, base and shaded colour of each symbol.
COLOURS = {
    "emerald": ((150, 255, 180), (46, 204, 113), (28, 142, 82)),
    "yellow": ((255, 248, 150), (250, 208, 44), (200, 142, 22)),
    "lime": ((220, 255, 120), (164, 224, 42), (108, 160, 26)),
    "cyan": ((170, 248, 255), (64, 204, 232), (32, 138, 172)),
    "lapis": ((150, 186, 255), (80, 122, 244), (54, 82, 184)),
    "amethyst": ((230, 192, 255), (178, 118, 240), (122, 76, 178)),
    "copper": ((255, 188, 132), (234, 126, 70), (170, 84, 46)),
    "quartz": ((255, 255, 255), (228, 224, 212), (174, 168, 156)),
    "redstone": ((255, 138, 124), (232, 56, 54), (166, 32, 36)),
    "iron": ((236, 240, 246), (170, 178, 192), (114, 120, 134)),
    "ender": ((142, 248, 220), (38, 194, 164), (18, 126, 112)),
    "pink": ((255, 186, 220), (242, 110, 180), (174, 66, 126)),
    "amber": ((255, 224, 160), (255, 164, 36), (190, 100, 12)),
}

BATTERY = """
...##...
.######.
.#....#.
.#....#.
.######.
.######.
.######.
.######.
"""

# id: (colour, level, symbol)
MODULES = {
    "capacitor_basic": ("emerald", 1, BATTERY),
    "capacitor_advanced": ("emerald", 2, BATTERY),
    "capacitor_elite": ("emerald", 3, BATTERY),
    "capacitor_ultimate": ("emerald", 4, BATTERY),
    "capacitor_singular": ("emerald", 5, BATTERY),
    "input_upgrade": ("yellow", 0, """
....###.
...###..
..###...
.######.
...###..
..###...
.###....
.#......
"""),
    "efficiency_upgrade": ("lime", 0, """
###...##
#.#..##.
###.##..
...##...
..##....
.##.###.
##..#.#.
#...###.
"""),
    "shield_module": ("cyan", 0, """
########
########
########
########
.######.
.######.
..####..
...##...
"""),
    "shield_capacitor": ("lapis", 0, """
..####..
.##..##.
##....##
#......#
........
.######.
........
.######.
"""),
    "destination_scanner": ("amethyst", 0, """
.####...
##..##..
#....#..
#....#..
##..##..
.#####..
.....##.
......##
"""),
    "range_upgrade": ("copper", 0, """
........
..#..#..
.##..##.
########
.##..##.
..#..#..
........
........
"""),
    "wireless_module": ("quartz", 0, """
.######.
#......#
........
..####..
.#....#.
........
...##...
...##...
"""),
    "security_module": ("redstone", 0, """
##.#####
##.#####
........
##.#####
##.#####
........
##.#####
##.#####
"""),
    "automation_module": ("iron", 0, """
..#..#..
.######.
###..###
.#....#.
.#....#.
###..###
.######.
..#..#..
"""),
    "vision_module": ("ender", 0, """
........
..####..
.##oo##.
##oooo##
.##oo##.
..####..
........
........
"""),
    "memory_module": ("pink", 0, """
..####.#
.#....##
#....###
#.......
#.......
#......#
.#....#.
..####..
"""),
    "zero_point_module": ("amber", 0, """
...##...
..####..
.##oo##.
##oooo##
##oooo##
.##oo##.
..####..
...##...
"""),
}


def chip():
    """The base every module shares, lit from the upper left."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    def put(x, y, colour):
        image.putpixel((x, y), colour + (255,))

    for at in (3, 6, 9, 12):
        put(0, at, GOLD_LIT)
        put(at, 0, GOLD_LIT)
        put(15, at, GOLD_SHADE)
        put(at, 15, GOLD_SHADE)
    for y in range(1, 15):
        for x in range(1, 15):
            if x in (1, 14) or y in (1, 14):
                colour = OUTLINE
            elif x == 2 or y == 2:
                colour = LIT
            elif x == 13 or y == 13:
                colour = SHADE
            else:
                colour = FACE
            put(x, y, colour)
    # The contacts reach onto the board.
    for at in (3, 6, 9, 12):
        put(1, at, GOLD)
        put(at, 1, GOLD)
        put(14, at, GOLD_SHADE)
        put(at, 14, GOLD_SHADE)
    return image


def icon(colour, level, symbol):
    image = chip()
    lit, base, shade = COLOURS[colour]
    rows = symbol.strip().split("\n")
    assert len(rows) == 8 and all(len(row) == 8 for row in rows), rows
    pixels = [(x, y) for y, row in enumerate(rows) for x, mark in enumerate(row) if mark == "#"]
    # A shadow first, so that the symbol stands off the board.
    for x, y in pixels:
        image.putpixel((x + 5, y + 5), OUTLINE + (255,))
    for x, y in pixels:
        image.putpixel((x + 4, y + 4), (lit if x + y <= 4 else shade if x + y >= 10 else base) + (255,))
    # "o" is a dark opening inside a symbol, such as the pupil of an eye.
    for y, row in enumerate(rows):
        for x, mark in enumerate(row):
            if mark == "o":
                image.putpixel((x + 4, y + 4), OUTLINE + (255,))
    # One lit dot a level, along the lower edge.
    for i in range(level):
        image.putpixel((8 - level + 2 * i, 13), lit + (255,))
    return image


def preview(icons, path):
    cell, columns = 190, 8
    rows = (len(icons) + columns - 1) // columns
    sheet = Image.new("RGBA", (columns * cell, rows * cell * 2), (0, 0, 0, 255))
    draw = ImageDraw.Draw(sheet)
    for half, (ground, ink) in enumerate((((198, 198, 198), (0, 0, 0)), ((34, 34, 40), (230, 230, 230)))):
        draw.rectangle((0, half * rows * cell, sheet.width, (half + 1) * rows * cell), fill=ground)
        for i, (name, image) in enumerate(icons.items()):
            x, y = i % columns * cell + 4, (half * rows + i // columns) * cell + 6
            sheet.alpha_composite(image.resize((160, 160), Image.NEAREST), (x, y))
            sheet.alpha_composite(image, (x + 166, y + 144))
            draw.text((x, y + 166), name, fill=ink)
    sheet.save(path)


def main():
    ids = re.findall(r'^\s+[A-Z_]+\("([a-z_]+)"', UPGRADES.read_text(encoding="utf-8"), re.M)
    if sorted(ids) != sorted(MODULES):
        sys.exit(f"Modules of the mod and of this script differ: {set(ids) ^ set(MODULES)}")
    icons = {name: icon(*MODULES[name]) for name in ids}
    for name, image in icons.items():
        image.save(TEXTURES / f"{name}.png")
    for name in ids:
        with Image.open(TEXTURES / f"{name}.png") as saved:
            assert saved.size == (16, 16), name
            assert set(saved.convert("RGBA").getchannel("A").getdata()) <= {0, 255}, name
        for definition in (f"items/{name}.json", f"models/item/{name}.json"):
            assert (TEXTURES.parents[1] / definition).is_file(), definition
    assert len({image.tobytes() for image in icons.values()}) == len(icons), "two modules look the same"
    print(f"{len(icons)} icons, each 16x16, pixels fully opaque or clear")
    if len(sys.argv) > 1:
        preview(icons, sys.argv[1])


if __name__ == "__main__":
    main()
