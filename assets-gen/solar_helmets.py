"""Solar upgrades on Machinera's Nano and Quantum helmets (Era Ecosystem, CC BY-SA 4.0).

The sheet contains the icons and head UVs from Machinera 36cdf409. Normal
generation is self-contained. To refresh the sheet from another checkout, run

    python3 assets-gen/solar_helmets.py --sync ../Machinera
"""

from __future__ import annotations

import argparse
from pathlib import Path

from PIL import Image, ImageColor

from art_lib import save_png

SHEET = Path(__file__).with_name("machinera_helmets.png")
LAYERS = (("nano", ""), ("quantum", ""), ("quantum", "_overlay"))
ICON_SLOT = (0, 0, 16, 16)  # unused corner of each 64x32 head UV

# Cell highlights through shadows, then metal highlights, busbars and bevels.
# Correspond to the silver/sapphire, gold/cobalt and iridium/violet panels.
COLORS = {
    "advanced_solar": ("90ceff", "498df2", "325dc0", "213c88", "102058", "edfbff", "afc9e4", "637c98"),
    "hybrid_solar": ("85c6ff", "427ce2", "274fa9", "1a337b", "0e1949", "fff08e", "efb735", "ab651b"),
    "ultimate_hybrid_solar": ("dda4ff", "a264fa", "773bd4", "4e2599", "301463", "fff6ff", "ded9ff", "8d80bd"),
}

ICON = (
    ".12+22=23.",
    "+34=34=45=",
    ".+=====--.",
)
BROW = (
    ".12+1122=23.",
    "+23=2233=34=",
    "=34=3445=45-",
    ".+=======--.",
)
TEMPLE = (
    "...+1122=23.",
    "..+12334=34-",
    ".+34=------.",
    "+45-........",
    "=--.........",
)
# The leads at 5 and 10 continue over all four edges onto the vertical faces.
CROWN = (
    ".....=....=.....",
    "...+++====+==...",
    "..+12=1222=22=..",
    ".+223=1223=233=.",
    ".+233=2233=334=.",
    "=+===+====+===-=",
    ".=123=1223=234-.",
    ".=233=2334=344-.",
    ".=334=3344=445-.",
    ".=344=3445=455-.",
    "=====+====+===-=",
    ".=233=2334=344-.",
    ".=334=3344=445-.",
    "..=44=3445=45-..",
    "...--=----=--...",
    ".....=....=.....",
)


def sync_sheet(machinera: Path) -> None:
    """Copy just the six head faces and the corresponding 16px item per layer."""
    root = machinera / "assets/mhera/textures"
    sheet = Image.new("RGBA", (64, 32 * len(LAYERS)))
    for i, (suit, suffix) in enumerate(LAYERS):
        armor_path = root / f"models/armor/{suit}_layer_1{suffix}.png"
        icon_path = root / f"items/armor/{suit}_helmet{suffix}.png"
        with Image.open(armor_path) as armor, Image.open(icon_path) as icon:
            if armor.size != (128, 64) or icon.size != (16, 16):
                raise ValueError(f"Unexpected Machinera texture size for {suit}{suffix}")
            sheet.paste(armor.crop((0, 0, 64, 32)), (0, i * 32))
            sheet.paste(icon, (0, i * 32))
    save_png(sheet, SHEET)


def add_panels(layer: Image.Image, tier: str) -> None:
    # Draw on the fixed-color layer only. The Quantum visor and LEDs stay intact.
    palette = {
        symbol: ImageColor.getcolor("#" + color, "RGBA")
        for symbol, color in zip("12345+=-", COLORS[tier])
    }

    def stamp(x: int, y: int, pattern: tuple[str, ...]) -> None:
        for dy, row in enumerate(pattern):
            for dx, symbol in enumerate(row):
                if symbol != ".":
                    layer.putpixel((x + dx, y + dy), palette[symbol])

    stamp(3, 1, ICON)
    stamp(16, 0, CROWN)
    stamp(18, 16, BROW)
    stamp(2, 16, TEMPLE)
    stamp(34, 16, tuple(row[::-1] for row in TEMPLE))
    stamp(50, 16, (".12+1222=23.", "+34=3444=45=", ".--======--."))


def generate_solar_helmets(tex_root: Path) -> None:
    with Image.open(SHEET) as sheet:
        if sheet.size != (64, 32 * len(LAYERS)):
            raise ValueError(f"Unexpected helmet sheet size: {sheet.size}")
        nano, quantum, lights = (sheet.crop((0, y, 64, y + 32)) for y in (0, 32, 64))

    for tier in COLORS:
        layers = [nano] if tier == "advanced_solar" else [quantum, lights.copy()]
        add_panels(layers[-1], tier)
        for suffix, layer in zip(("", "_overlay"), layers):
            icon = layer.crop(ICON_SLOT)
            head = Image.new("RGBA", (128, 64))
            head.paste(layer)
            head.paste((0, 0, 0, 0), ICON_SLOT)
            save_png(icon, tex_root / "item" / f"{tier}_helmet{suffix}.png")
            save_png(head, tex_root / "models/armor" / f"{tier}_layer_1{suffix}.png")
            save_png(head, tex_root / "entity/equipment/humanoid" / f"{tier}{suffix}.png")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Regenerate Ecolera's solar helmet textures.")
    parser.add_argument("--sync", type=Path, help="Refresh the source sheet from a Machinera checkout.")
    args = parser.parse_args()
    if args.sync:
        sync_sheet(args.sync)
    generate_solar_helmets(SHEET.parent.parent / "assets/ecera/textures")
