"""Draws the 16x16 textures of the gate blocks, unlit and lit, pixel by pixel.

    python tools/icons/block_textures.py [preview.png]

Writes into the textures of the mod and, when a path is given, an overview of them enlarged ten times, unlit above
lit. Needs Pillow.
"""
import random
import sys
from pathlib import Path

from PIL import Image

TEXTURES = Path(__file__).resolve().parents[2] / "common/src/main/resources/assets/astraporta/textures/block"

# The alloy of the gates, from the seam to the lit edge.
SEAM, DARK, FACE, LIGHT, EDGE = (26, 29, 40), (47, 52, 66), (66, 72, 90), (90, 98, 118), (124, 134, 156)
GOLD, GOLD_SHADE = (214, 170, 62), (140, 102, 36)
# What glows: asleep and awake, from shade to highlight.
UNLIT = ((30, 52, 68), (48, 82, 102), (78, 118, 138))
LIT = ((28, 132, 184), (66, 206, 246), (206, 250, 255))


def plate(seed):
    """A bevelled plate of alloy, the same grain every time for the same seed."""
    grain = random.Random(seed)
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            shift = grain.choice((-4, 0, 0, 0, 4))
            colour = tuple(c + shift for c in FACE)
            if x == 0 or y == 0:
                colour = LIGHT
            if x == 15 or y == 15:
                colour = SEAM
            elif x == 14 or y == 14:
                colour = DARK
            image.putpixel((x, y), colour + (255,))
    return image


def box(image, x0, y0, x1, y1, colour):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            image.putpixel((x, y), colour + (255,))


def sunken(image, x0, y0, x1, y1, floor=SEAM):
    """A recess: shaded above and to the left, lit along the lower edge."""
    box(image, x0, y0, x1, y1, floor)
    box(image, x0, y1 + 1, x1 + 1, y1 + 1, EDGE)
    box(image, x1 + 1, y0, x1 + 1, y1 + 1, EDGE)
    box(image, x0 - 1, y0 - 1, x1, y0 - 1, DARK)
    box(image, x0 - 1, y0 - 1, x0 - 1, y1, DARK)


def bolt(image, x, y):
    box(image, x, y, x + 1, y + 1, DARK)
    image.putpixel((x, y), EDGE + (255,))


def stamp(image, x, y, rows, colours):
    for dy, row in enumerate(rows):
        for dx, mark in enumerate(row):
            if mark != ".":
                image.putpixel((x + dx, y + dy), colours[mark] + (255,))


def glow(light):
    return {"d": light[0], "m": light[1], "h": light[2], "g": GOLD, "s": GOLD_SHADE, "k": SEAM, "e": EDGE}


def frame(light):
    """A structural plate: four bolts and two crossed seams with a small lamp where they meet."""
    image = plate(1)
    box(image, 7, 2, 7, 13, DARK)
    box(image, 8, 2, 8, 13, LIGHT)
    box(image, 2, 7, 13, 7, DARK)
    box(image, 2, 8, 13, 8, LIGHT)
    for x in (2, 12):
        for y in (2, 12):
            bolt(image, x, y)
    stamp(image, 6, 6, [".dd.", "dmhd", "dmmd", ".dd."], glow(light))
    return image


def node(light):
    """A crystal held by four gold claws: it lights as the gate is dialed."""
    image = plate(2)
    sunken(image, 3, 3, 12, 12)
    stamp(image, 3, 3, [
        "gg..dd..gg",
        "g..dmmd..s",
        "..dmhmmd..",
        ".dmhhmmmd.",
        "dmhhmmmmmd",
        "dmhmmmmmdd",
        ".dmmmmmdd.",
        "..dmmmdd..",
        "g..dmdd..s",
        "sg..dd..ss",
    ], glow(light))
    return image


def core(light):
    """The heart of a gate: a gold ring around an eye of the wormhole."""
    image = plate(3)
    stamp(image, 1, 1, [
        "....gggggg....",
        "..ggkkkkkkgg..",
        ".gkkkddddkkkg.",
        ".gkkdmmmmdkkg.",
        "gkkdmhhmmmdkks",
        "gkdmhhkkmmmdks",
        "gkdmhkkkkmmdks",
        "gkdmmkkkkmmdks",
        "gkdmmmkkmmddks",
        "gkkdmmmmmddkks",
        ".gkkdmmmddkks.",
        ".gkkkddddkkks.",
        "..sskkkkkkss..",
        "....ssssss....",
    ], glow(light))
    return image


def interface(light):
    """A socket for cables: two gold contacts and lamps for what passes through."""
    image = plate(4)
    sunken(image, 3, 4, 12, 11)
    for x in (4, 9):
        stamp(image, x, 5, ["ggg", "gkg", "gkg", "gkg", "gkg", "sss"], glow(light))
    for x in (4, 7, 10):
        stamp(image, x, 2, ["mh"], glow(light))
        stamp(image, x, 13, ["dm"], glow(light))
    for x in (1, 13):
        bolt(image, x, 1)
        bolt(image, x, 13)
    return image


def console_side(light):
    """A screen with lines of an address over a row of keys."""
    image = plate(5)
    sunken(image, 2, 2, 13, 9, light[0] if light is LIT else (20, 34, 46))
    marks = glow(light)
    for y, row in ((3, "hh.mmm.hh"), (5, "mmm.hh.mm"), (7, "hh.mm")):
        stamp(image, 3, y, [row.replace("m", "m")], marks if light is UNLIT else {**marks, "m": light[2]})
    for x in (2, 5, 8, 11):
        stamp(image, x, 12, ["eek", "kkk"], marks)
    return image


def console_top(light):
    """The keypad: keys in rows and the dialing key, which glows."""
    image = plate(6)
    sunken(image, 2, 2, 13, 13, DARK)
    for y in (3, 6, 9):
        for x in (3, 6, 9):
            stamp(image, x, y, ["ee", "kk"], glow(light))
    for y in (3, 6, 9):
        image.putpixel((12, y), light[1] + (255,))
    stamp(image, 3, 12, ["dmmhhmmd"], glow(light))
    return image


def damaged_core(light):
    """A Core that no longer works: the ring is broken, the eye is dark and a crack runs through it."""
    image = core(((24, 26, 34), (34, 36, 46), (50, 52, 62)))
    for x, y in ((3, 0), (4, 1), (4, 2), (5, 3), (6, 4), (6, 5), (7, 6), (8, 7), (7, 8), (8, 9), (9, 10),
                 (9, 11), (10, 12), (10, 13), (11, 14), (11, 15), (9, 6), (10, 5), (11, 5), (6, 9), (5, 10),
                 (4, 10)):
        image.putpixel((x, y), (8, 9, 14, 255))
    for x, y in ((12, 2), (13, 3), (12, 3), (2, 12), (3, 13), (2, 13)):
        image.putpixel((x, y), SEAM + (255,))
    return image


def battery_side(light):
    """Three cells behind gold bands, filled with light."""
    image = plate(7)
    for x in (2, 7, 12):
        sunken(image, x, 3, x + 1, 12)
        box(image, x, 6, x + 1, 12, light[0])
        box(image, x, 6, x, 12, light[1])
        box(image, x, 6, x + 1, 6, light[2])
    for y in (1, 14):
        box(image, 1, y, 14, y, GOLD)
        box(image, 1, y + 1 if y == 1 else y - 1, 14, y + 1 if y == 1 else y - 1, GOLD_SHADE)
    return image


def battery_top(light):
    """Two terminals on a plate."""
    image = plate(8)
    for x in (3, 9):
        stamp(image, x, 6, [".gg.", "gkks", "gkks", ".ss."], glow(light))
    stamp(image, 4, 3, [".m.", "mhm", ".m."], glow(light))
    stamp(image, 10, 4, ["mhm"], glow(light))
    for x in (1, 13):
        bolt(image, x, 1)
        bolt(image, x, 13)
    return image


# Blocks with one look only.
STILL = {"damaged_portal_core": damaged_core, "gate_battery": battery_side, "gate_battery_top": battery_top}

BLOCKS = {
    "portal_frame": frame,
    "portal_node": node,
    "portal_core": core,
    "portal_interface": interface,
    "dialing_console": console_side,
    "dialing_console_top": console_top,
}


def main():
    drawn = {}
    for name, block in BLOCKS.items():
        for suffix, light in (("", UNLIT), ("_active", LIT)):
            file = f"{name}{suffix}"
            drawn[file] = block(light)
            drawn[file].save(TEXTURES / f"{file}.png")
    for name, block in STILL.items():
        block(LIT).save(TEXTURES / f"{name}.png")
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (170 * len(BLOCKS), 340), (150, 150, 150, 255))
        for i, name in enumerate(BLOCKS):
            for row, suffix in enumerate(("", "_active")):
                sheet.paste(drawn[name + suffix].resize((160, 160), Image.NEAREST), (170 * i + 5, 170 * row + 5))
        sheet.save(sys.argv[1])


if __name__ == "__main__":
    main()
