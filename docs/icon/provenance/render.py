#!/usr/bin/env python3
"""AsyncProfileLookups icon: Minecraft's name tag, mirrored, behind its spyglass.

A native 32x32 grid of two unmodified 26.3 item textures, enlarged with NEAREST.

    python3 render.py <minecraft 26.3 client jar> <output folder>

Writes icon.png (1024x1024) and icon-128.png (128x128). The textures are read from the jar,
because Minecraft's files are not kept in this repo.
"""

from pathlib import Path
import sys
import tempfile
import zipfile

from iconkit import canvas, expand, load, over, write_png
from pngio import Img

GRID = 32
MASTER = 1024
IN_JAR = 128


def texture(jar, name):
    with tempfile.TemporaryDirectory() as folder:
        return load(Path(jar.extract(f"assets/minecraft/textures/item/{name}.png", folder)))


def mirror(img):
    out = Img(img.w, img.h)
    for y in range(img.h):
        for x in range(img.w):
            out.set(img.w - 1 - x, y, img.get(x, y))
    return out


if len(sys.argv) != 3:
    sys.exit("usage: render.py <minecraft 26.3 client jar> <output folder>")
with zipfile.ZipFile(sys.argv[1]) as client_jar:
    icon = canvas(GRID)
    over(icon, expand(mirror(texture(client_jar, "name_tag")), GRID))
    over(icon, expand(texture(client_jar, "spyglass"), GRID))
output = Path(sys.argv[2])
write_png(output / "icon.png", expand(icon, MASTER))
write_png(output / "icon-128.png", expand(icon, IN_JAR))
