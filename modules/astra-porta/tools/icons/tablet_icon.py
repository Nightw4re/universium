"""Draws the 16x16 texture of the Portal Tablet, pixel by pixel: a handheld screen with a gate on it.

    python tools/icons/tablet_icon.py [preview.png]

Needs Pillow.
"""
import sys
from pathlib import Path

from PIL import Image

TEXTURE = (Path(__file__).resolve().parents[2]
           / "common/src/main/resources/assets/astraporta/textures/item/portal_tablet.png")

COLOURS = {
    "o": (16, 18, 26),  # outline
    "l": (132, 142, 162),  # lit edge of the case
    "c": (90, 98, 116),  # case
    "d": (58, 64, 80),  # shaded edge of the case
    "s": (12, 40, 62),  # screen
    "g": (24, 72, 100),  # glare
    "b": (64, 204, 232),  # the gate
    "w": (190, 250, 255),  # its lit side
    "y": (250, 208, 44),  # status lamps
    "e": (46, 204, 113),
}

PIXELS = """
................
...oooooooooo...
..ollllllllllo..
..olggssssssdo..
..olsswwbbssdo..
..olswssssbsdo..
..olwssssssbdo..
..olwssssssbdo..
..olsbssssbsdo..
..olssbbbbssdo..
..olssssssssdo..
..olccccccccdo..
..olcycecclldo..
..oddddddddddo..
...oooooooooo...
................
"""


def icon():
    rows = PIXELS.strip().split("\n")
    assert len(rows) == 16 and all(len(row) == 16 for row in rows), [len(row) for row in rows]
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, mark in enumerate(row):
            if mark != ".":
                image.putpixel((x, y), COLOURS[mark] + (255,))
    return image


def main():
    image = icon()
    image.save(TEXTURE)
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (380, 180), (198, 198, 198, 255))
        sheet.paste((34, 34, 40, 255), (190, 0, 380, 180))
        for x in (10, 200):
            sheet.alpha_composite(image.resize((160, 160), Image.NEAREST), (x, 4))
            sheet.alpha_composite(image, (x + 162, 148))
        sheet.save(sys.argv[1])


if __name__ == "__main__":
    main()
