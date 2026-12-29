"""Draws the 16x16 textures of the stabilizer, the key card and the writings that carry addresses,
pixel by pixel.

    python tools/icons/item_icons.py [preview.png]

Writes into the textures of the mod and, when a path is given, an overview of them enlarged ten times on a light
and a dark background. Needs Pillow. Each letter of a drawing is one colour of its palette; "." is empty.
"""
import sys
from pathlib import Path

from PIL import Image

TEXTURES = Path(__file__).resolve().parents[2] / "common/src/main/resources/assets/astraporta/textures/item"

ITEMS = {
    # A ring of alloy lying at an angle, four gold clamps around its light.
    "gate_stabilizer": ({
        "A": "#1f2430", "B": "#e8bd57", "C": "#a9b2c4", "D": "#a97d2b", "E": "#7d879c", "F": "#c4f2f4",
        "G": "#72c9d8", "H": "#3f93ab", "I": "#ffffff", "J": "#2b303d", "K": "#2c6b82", "L": "#454c5e",
    }, """
................
.......AA.......
.....AABBAA.....
...AACCDDCCAA...
..ACCEFGGHEEEA..
.ACEEFGIGHHEEEA.
ACEEEFGGGHHEEEEA
ABBEJGGGHHKJEBBA
ADDEJJHHHKJJEDDA
ACEEEJJJJJJEEEEA
ALEEEEJJJJEEEELA
ALLEEEEEEEEEELLA
.ALLLEEBBEELLLA.
..ALLLLDDLLLLA..
...AALLLLLLAA...
.....AAAAAA.....
"""),
    # A key card lying at an angle: a stripe to be read, a gold chip, the ring of a gate.
    "access_card": ({
        "A": "#2b303d", "B": "#eef1f6", "C": "#4a5062", "D": "#b9c1cf", "E": "#7b8498", "F": "#3f93ab",
        "G": "#e8bd57", "H": "#a97d2b",
    }, """
............AA..
..........AABBA.
........AABBCCA.
......AABBCCCCA.
....AABBCCCCDEA.
..AABBCCCCFFDEA.
.ABBCCCCDFDFDEA.
.ACCCCDDFDFDDEA.
.ACCDDDDFFDDDEA.
.ADDGGDDDDDDEEA.
.ADDHHDDDDEEAA..
.ADDDDDDEEAA....
.ADDDDEEAA......
.ADDEEAA........
.AEEAA..........
..AA............
"""),
    # A torn piece of parchment with a few signs of an address left on it.
    "address_fragment": ({
        "A": "#54402a", "B": "#f4e6bd", "C": "#dcc68f", "D": "#4c5a86", "E": "#3f93ab",
    }, """
................
...AAAAAAAA.....
..ABBBBBBBBA....
.ABBBBBBBBBCA...
.ABBDDBDBBBBA...
.ABBBBBBBBBBCA..
.ABBDBDDBBBCAA..
.ABBBBBBBBEBBCA.
.ABBDDBDBEBBBCA.
.ABBBBBBEBBBCA..
.ABBDBBBBBCCCCA.
.ABCCCCCCCCCAA..
.ACCCACCCCACCA..
.ACAA.ACAA.AA...
..A....A........
................
"""),
    # A rolled scroll tied with a red band.
    "address_scroll": ({
        "A": "#54402a", "B": "#f4e6bd", "C": "#dcc68f", "D": "#b59a66", "E": "#8a6f45", "F": "#a34a3a",
    }, """
..........AAA...
.........ABCCA..
........ABCDDCA.
.......ABCCDEDCA
......ABCCCCDDCA
.....ABCCCCCCDA.
....AFFCCCCCDA..
...ABCFFCCCDA...
..ABCCCFFCDA....
.ABCCCCCFFA.....
ABCCCCCCDA......
ACEECCCDA.......
ACEDECDA........
.ACEEDA.........
..AAAA..........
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
    # A thick leather journal with a gold strap, the ring of a gate on its cover.
    "expedition_journal": ({
        "A": "#2c1a0f", "B": "#b57a48", "C": "#935a32", "D": "#72c9d8", "E": "#e8bd57", "F": "#5c3620",
        "G": "#f0e2ba", "H": "#bfa877", "I": "#a97d2b",
    }, """
.......AA.......
.....AABBAA.....
...AABBCCBBAA...
.AABBCCCCCCBBAA.
ABBCCCDDDCCCCBBA
ABCCCDCCCDCCEEFA
AFCCCDCCCDCEEFFA
AFFFCCDDDEEFFFFA
AFGGFFCCEEFFGGFA
AFGGGFFEEFFGHHFA
AFFHGGGIIGGHHFFA
.AAFFHGIIHHFFAA.
...AAFFFFFFAA...
.....AAFFAA.....
.......AA.......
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
