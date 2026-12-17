"""Procedural shaft couplings, stator vents."""
from pathlib import Path

from art_lib import fill_rect, make_casing_tile, save_png, shade

# Each glyph covers exactly one texel. Opposing pairs of teeth surround a keyed shaft.
SHAFT = (
    "....kkkk....",
    "..kkHhhMkk..",
    ".kHHwwwwhMk.",
    ".kHwkkkkwmk.",
    "kHwkSSSSkwMk",
    "khwkS##skwmk",
    "khwkS##skwmk",
    "kMwkssttkwmk",
    ".kmwkkkkwmk.",
    ".kMmwwwwmmk.",
    "..kkmmmmkk..",
    "....kkkk....",
)
VENT = (
    "..kkkkkkkk..",
    ".kHHHHHHHhk.",
    "kHkkkkkkkkmk",
    "khkSSSSSSkmk",
    "khk######kmk",
    "khkSSSSSSkmk",
    "khk######kmk",
    "khkSSSSSSkmk",
    "kMk######kmk",
    "kMkkkkkkkkmk",
    ".kmmwwwwmmk.",
    "..kkkkkkkk..",
)
METALS = {
    "dual": ((152, 166, 178, 255), (212, 121, 57, 255), (255, 211, 94, 255)),
    "quad": ((98, 127, 146, 255), (43, 178, 158, 255), (124, 255, 207, 255)),
    "quantum": ((77, 81, 117, 255), (157, 119, 221, 255), (125, 239, 255, 255)),
}


def generate_dynamos(root: Path) -> None:
    for tier, (body, metal, lamp) in METALS.items():
        for active in (False, True):
            colors = dict(k=(30, 39, 52, 255), H=shade(metal, 1.43), h=metal,
                          M=shade(metal, .8), m=shade(metal, .6),
                          S=(213, 228, 235, 255), s=(142, 163, 180, 255), t=(85, 103, 121, 255),
                          w=lamp if active else shade(metal, .43))
            colors["#"] = (13, 25, 37, 255)
            for face, pattern in (("shaft", SHAFT), ("vent", VENT)):
                if tier == "quantum" and face == "vent":
                    continue
                tile = make_casing_tile(base=body, hi=shade(body, 1.32), seed=83)
                for y, row in enumerate(pattern):
                    for x, key in enumerate(row):
                        if key != ".":
                            tile.putpixel((x + 2, y + 2), colors[key])
                # Insulated lugs separate the winding into four sectors.
                if face == "shaft":
                    for x, y in ((4, 4), (4, 11), (11, 4), (11, 11)):
                        tile.putpixel((x, y), colors["S"])
                    for x, y in ((1, 7), (13, 7), (7, 1), (7, 13)):
                        fill_rect(tile, x, y, 2, 2, colors["M"])
                path = f"{tier}_kinetic_generator_{face}" + ("_active" if active else "")
                save_png(tile, root / "block" / f"{path}.png")
