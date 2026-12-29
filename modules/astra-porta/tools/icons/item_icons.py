"""Draws the 16x16 textures of the key card and the writings that carry addresses, pixel by pixel.

    python tools/icons/item_icons.py [preview.png]

Writes into the textures of the mod and, when a path is given, an overview of them enlarged ten times on a light
and a dark background. Needs Pillow. Each letter of a drawing is one colour of its palette; "." is empty.
"""
import sys
from pathlib import Path

from PIL import Image

TEXTURES = Path(__file__).resolve().parents[2] / "common/src/main/resources/assets/astraporta/textures/item"

ITEMS = {
    # A ring of alloy with four gold clamps around a steady light.
    "gate_stabilizer": ({
        "O": "#10121a", "L": "#7c869c", "B": "#42485a", "g": "#ffe880", "G": "#dcac30", "D": "#94681e",
        "h": "#ceFAff", "C": "#42cef6", "c": "#1c84b8",
    }, """
................
......OOOO......
......OggO......
....OOOGDOOO....
...OLLOOOOLLO...
..OLLOOOOOOBBO..
.OOLOOcCCcOOBOO.
.OgOOOChhCOOOgO.
.OGOOOChhCOOOGO.
.OOLOOcCCcOOBOO.
..OLLOOOOOOBBO..
...OLBOOOOBBO...
....OOOgGOOO....
......OGDO......
......OOOO......
................
"""),
    # A key card: a chip, the ring of a gate and a dark stripe to be read.
    "access_card": ({
        "O": "#10121a", "L": "#e6ebf4", "B": "#b4bccb", "S": "#7a8296", "M": "#262a36",
        "g": "#ffe880", "G": "#dcac30", "D": "#94681e", "C": "#59e0ff", "c": "#208aac",
    }, """
................
................
................
.OOOOOOOOOOOOOO.
.OLLLLLLLLLLLLO.
.OMMMMMMMMMMMMO.
.OMMMMMMMMMMMMO.
.OLBBBBBBBBBBBO.
.OLggGBBBBCCCBO.
.OLgGDBBBCBBBcO.
.OLGDDBBBCBBBcO.
.OLBBBBBBBcccBO.
.OSSSSSSSSSSSSO.
.OOOOOOOOOOOOOO.
................
................
"""),
    # A torn corner of parchment with a few signs of an address left on it.
    "address_fragment": ({
        "O": "#4a3820", "L": "#f4e2b0", "P": "#d8bd85", "S": "#a88b58", "I": "#2a3a6a", "C": "#2fa8d8",
    }, """
................
................
....OOOOOOO.....
....OLLLLLPO....
....OLIPIPPPO...
....OLPIPPPPPO..
....OLIPIPCPO...
...OLPPPPCPCO...
...OLPIIPPCPPO..
..OLPPIPPPPPSO..
..OLPIIPIPSSO...
...OPPPPPSOO....
...OSPSOSO......
....OO.O........
................
................
"""),
    # A scroll between two wooden rods, written close with signs and sealed in blue.
    "address_scroll": ({
        "O": "#3a2a16", "W": "#a8703c", "w": "#6e4422", "L": "#f8e8bc", "P": "#dcc28a", "S": "#ac9060",
        "I": "#2a3a6a", "C": "#59e0ff", "c": "#208aac",
    }, """
................
.OOOOOOOOOOOOOO.
.OWWWWWWWWWWWwO.
.OwwwwwwwwwwwwO.
..OLLLLLLLLPSO..
..OLIIPIPIIPSO..
..OLPPPPPPPPSO..
..OLIPIIPIPPSO..
..OLPPPPPPPPSO..
..OLIIPIPCCPSO..
..OLPPPPPCcPSO..
..OSSSSSSccSSO..
.OWWWWWWWWWWWwO.
.OwwwwwwwwwwwwO.
.OOOOOOOOOOOOOO.
................
"""),
    # A cut crystal, taller than wide, with rows of stored data glowing inside.
    "data_crystal": ({
        "O": "#123a52", "H": "#f0ffff", "L": "#aef4ff", "B": "#52d2ea", "S": "#2a92b8", "D": "#1c6488",
    }, """
.......OO.......
......OHLO......
.....OHLBSO.....
....OHLBBBSO....
....OHLBBBSO....
....OLHHBHSO....
....OLBBBBDO....
....OLHBHHDO....
....OLBBBBDO....
....OLHHHBDO....
....OLBBBBDO....
....OLBBBSDO....
.....OBBSDO.....
......OSDO......
.......OO.......
................
"""),
    # A leather journal with a strap, the ring of a gate pressed into its cover and pages showing below.
    "expedition_journal": ({
        "O": "#26160c", "L": "#b4743e", "B": "#8a5228", "S": "#643818", "P": "#f0e0b4", "p": "#b8a070",
        "g": "#ffe880", "G": "#dcac30", "C": "#59e0ff",
    }, """
................
...OOOOOOOOOO...
..OSLLLLLLLLLO..
..OSLBBBBBBBBO..
..OSLBBGGGBBBO..
..OSLBGBBBGBBO..
..OSLBGBCBGOOOO.
..OSLBGBBBGOgGO.
..OSLBBGGGBOOOO.
..OSLBBBBBBBBO..
..OSLBBBBBBBBO..
..OSBBBBBBBBBO..
..OSOOOOOOOOOO..
..OSPPPPPPPPpO..
...OOOOOOOOOOO..
................
"""),
}


def draw(palette, rows):
    lines = rows.strip("\n").split("\n")
    assert len(lines) == 16 and all(len(line) == 16 for line in lines), [len(line) for line in lines]
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, line in enumerate(lines):
        for x, mark in enumerate(line):
            if mark != ".":
                colour = palette[mark]
                image.putpixel((x, y), tuple(int(colour[i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    return image


def main():
    drawn = {name: draw(*item) for name, item in ITEMS.items()}
    for name, image in drawn.items():
        image.save(TEXTURES / f"{name}.png")
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (170 * len(drawn), 340), (198, 198, 198, 255))
        sheet.paste((34, 34, 40, 255), (0, 170, sheet.width, 340))
        for i, image in enumerate(drawn.values()):
            big = image.resize((160, 160), Image.NEAREST)
            for y in (5, 175):
                sheet.alpha_composite(big, (170 * i + 5, y))
        sheet.save(sys.argv[1])


if __name__ == "__main__":
    main()
