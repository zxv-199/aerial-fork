"""Regenerate the ten opaque material swatches. Requires NumPy and Pillow."""

from pathlib import Path

import numpy as np
from PIL import Image


OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/drawable-nodpi"
W, H = 1000, 176
Y, X = np.mgrid[0:H, 0:W]
U, V = X / (W - 1), Y / (H - 1)
TAU = 2 * np.pi


def noise(rng, columns, rows):
    grid = Image.fromarray(rng.random((rows, columns)).astype(np.float32))
    return np.asarray(grid.resize((W, H), Image.Resampling.BICUBIC))


def palette(field, colors):
    stops = np.linspace(0, 1, len(colors))
    rgb = np.array([tuple(bytes.fromhex(color)) for color in colors])
    return np.stack([np.interp(field, stops, channel) for channel in rgb.T], axis=-1)


def render(name, seed):
    rng = np.random.default_rng(seed)
    broad = noise(rng, 9, 4)
    cloud = .65 * broad + .35 * noise(rng, 27, 10)
    fine = rng.uniform(-1, 1, (H, W))
    lift = 0
    if name == "cats_eye":
        ridge = V - (.78 - .56 * U + .065 * np.sin(TAU * U))
        field = .17 + .28 * cloud + .49 * np.exp(-(ridge / .18) ** 2)
        field += .065 * np.cos(120 * ridge + 2 * cloud) * np.exp(-(ridge / .32) ** 2)
        colors = ["123E47", "206469", "4D9F93", "AFD8AA", "E8EBCA"]
    elif name == "moon_silk":
        fold = np.cos(TAU * (1.65 * U + .33 * V + .28 * np.sin(4.9 * U - 2.5 * V)))
        field = .34 + .28 * fold + .27 * np.maximum(fold, 0) ** 4 + .10 * cloud
        field += .015 * np.sin(2.1 * X + .14 * Y)
        colors = ["7C8297", "A3A9B8", "DFD8D1", "F2E9DB"]
    elif name == "abalone":
        band = 2.1 * U + .9 * V + 1.8 * cloud + .05 * np.cos(.047 * X)
        field = .5 + .43 * np.sin(TAU * band) + .06 * np.sin(5 * TAU * band)
        colors = ["2C595F", "56A49E", "A2D0B7", "AD9BBA", "547493"]
        # Small angular nacre inclusions sit above the broader iridescent bands.
        from PIL import ImageDraw
        chips = Image.new("L", (W, H))
        pen = ImageDraw.Draw(chips)
        for _ in range(480):
            x, y = rng.integers([0, 0], [W, H])
            w, h = rng.integers([2, 2], [13, 7])
            pen.polygon([(x, y), (x+w, y-h), (x+w-2, y+1), (x+2, y+3)], fill=int(rng.integers(7, 38)))
        lift = np.asarray(chips).astype(float)
    elif name in ("gold_lacquer", "midnight_gold"):
        lacquer = name == "gold_lacquer"
        field = .15 + .56 * cloud + .12 * (1 - V)
        colors = ["55232C", "8E3036", "AA4842"] if lacquer else ["131E30", "243248", "34475B"]
        base = palette(field, colors)
        specks = rng.random((H, W))
        fleck = np.where(specks > (.984 if lacquer else .993), rng.uniform(.28, .86, (H, W)), 0)
        dust = (noise(rng, 250, 52) > .82) * .22 if lacquer else 0
        amount = np.maximum(fleck, dust)[..., None]
        return base * (1 - amount) + np.array([242, 200, 130]) * amount + fine[..., None] * 1.5
    elif name == "glacial_lake":
        field = .19 + .25 * (1 - V) + .41 * cloud
        ripple = np.cos(TAU * (3.6 * V + .43 * np.sin(5 * U) + 1.2 * cloud))
        field += .25 * np.maximum(0, ripple) ** 11
        colors = ["164664", "397F9D", "75AFBC", "D2E6DC"]
    elif name == "honey_amber":
        vein = np.sin(TAU * (1.1 * U + .65 * V + 1.65 * cloud))
        field = .14 + .47 * cloud + .32 * (vein + 1) / 2 + .12 * np.maximum(0, vein) ** 5
        colors = ["533123", "9C532A", "C6813E", "E6AB60", "FFE1A1"]
    elif name == "forged_titanium":
        rings = np.hypot(2.4 * U + .52 * cloud, .60 * V + .75 * cloud)
        field = .36 + .19 * cloud + .13 * np.sin(142 * rings) + .07 * np.sin(287 * rings)
        field += .12 * (1 - V) + .032 * np.cos(2.8 * Y + .03 * X)
        colors = ["27313D", "526171", "8999A6", "CBD1D4"]
    elif name == "rose_crepe":
        fold = np.sin(TAU * (1.15 * U + .66 * V + .22 * np.sin(4 * U + V)))
        field = .4 + .18 * fold + .20 * np.maximum(fold, 0) ** 3 + .13 * cloud
        field += .042 * np.sin(1.6 * X + .63 * Y) * np.sin(.72 * X - 1.8 * Y)
        colors = ["65334E", "96546C", "C18190", "E6B7B1"]
    elif name == "malachite":
        distance = np.hypot(2.8 * (U - .45), .64 * (V + .32)) + .19 * cloud
        field = .45 + .24 * np.sin(73 * distance) + .11 * np.sin(159 * distance + cloud)
        field += .06 * np.sin(319 * distance) + .09 * cloud
        colors = ["143E38", "225749", "39816B", "69A18A", "98C3A5"]
    else:
        raise ValueError(name)
    return palette(field, colors) + (lift + 1.6 * fine)[..., None]


if __name__ == "__main__":
    names = ["cats_eye", "moon_silk", "abalone", "gold_lacquer", "glacial_lake",
             "midnight_gold", "honey_amber", "forged_titanium", "rose_crepe", "malachite"]
    for seed, name in enumerate(names, 1702):
        pixels = np.clip(render(name, seed), 0, 255).astype("uint8")
        Image.fromarray(pixels).save(OUT / f"plate_finish_{name}.webp", quality=92, method=6)
