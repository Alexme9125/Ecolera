"""Original pixel patterns for the storage frames, assembled shells and inventory panels."""
from pathlib import Path

from PIL import Image, ImageDraw

from art_lib import (PAL as P, draw_bolt_14x14, draw_gui_panel, draw_lcd, draw_player_inventory,
                     draw_rect_border, draw_slot, draw_tank_frame, fill_rect, make_bevel_box,
                     save_png, shade)

METALS = {
    "giant_tank": (68, 172, 166, 255),
    "giant_bronze_tank": (201, 131, 74, 255),
    "giant_iron_tank": (189, 200, 205, 255),
    "giant_steel_tank": (105, 129, 156, 255),
    "giant_iridium_tank": (172, 153, 222, 255),
}


def rim(size, metal):
    img = Image.new("RGBA", (size, size))
    edge = 3 if size == 16 else 5
    for y in range(size):
        for x in range(size):
            d = min(x, y, size - x - 1, size - y - 1)
            if d >= edge:
                continue
            factor = (0.34, 1.36 if min(x, y) == 1 else .68, 1, .75, .32)[d]
            img.putpixel((x, y), P["outline"] if d == edge - 1 else shade(metal, factor))
    for x in (0, size - edge - 1):
        for y in (0, size - edge - 1):
            make_bevel_box(img, x, y, edge + 1, edge + 1, P["slate_mid"])
            fill_rect(img, x + 1, y + 1, edge - 1, edge - 1, P["slot_dark"])
            img.putpixel((x + 1, y + 1), P["bevel_white"])
            img.putpixel((x + edge - 1, y + edge - 1), metal)
    return img


def tank(size, metal):
    img = rim(size, metal)
    d = ImageDraw.Draw(img)
    if size == 16:
        d.line((4, 6, 6, 4), (184, 241, 255, 172))
        d.line((4, 9, 9, 4), (182, 239, 251, 72))
        for y in (5, 8, 11):
            d.line((11 if y != 8 else 10, y, 12, y), P["teal_hi"])
    else:
        # A single sight glass across the complete 3x3 face, with a graduated strip.
        for i in range(1, 12):
            y = 42 - 3 * i
            w = 6 if i == 6 else 4 if i % 3 == 0 else 2
            d.line((42-w, y+1, 42, y+1), (19, 30, 40, 192))
            d.line((42-w, y, 42, y), P["cyan_white"] if i == 6 else shade(metal, 1.25))
        for k in (9, 10, 14, 23):
            d.line((6, 5+k, 5+k, 6), (177, 235, 255, 100 if k == 10 else 44))
        for y in (0, 44):
            make_bevel_box(img, 18, y, 12, 4, P["slate_dark"])
            fill_rect(img, 20, y+1, 8, 2, P["lcd_bg"])
            fill_rect(img, 21, y+1, 6, 1, P["cyan_glow"])
        for y in (13, 29):
            make_bevel_box(img, 0, y, 5, 6, P["slate_light"])
            fill_rect(img, 1, y+1, 3, 4, shade(metal, .65))
    return img


def compressor(size):
    img = rim(size, P["panel_face"])
    d = ImageDraw.Draw(img)
    if size == 16:
        d.rectangle((3, 3, 12, 12), P["lcd_bg"])
        for y in (4, 7, 10):
            d.rectangle((4, y, 11, y+1), P["slate_mid"])
            d.line((4, y, 9, y), P["panel_hi"])
            d.point((11, y), P["teal_hi"] if y != 10 else P["gold_hi"])
        return img
    d.rectangle((5, 5, 42, 42), P["slate_dark"])
    for x in (5, 33):
        for y in (5, 24):
            make_bevel_box(img, x, y, 10, 19, P["panel_face"])
            for i in range(4):
                fill_rect(img, x+2, y+4+i*3, 6, 2, P["slate_dark"])
                fill_rect(img, x+2, y+4+i*3, 6, 1, P["slot_dark"])
    make_bevel_box(img, 15, 5, 18, 38, P["border_dark"], False)
    for i in range(4):
        y = 8 + i*7
        make_bevel_box(img, 17, y, 14, 6, P["slate_light"])
        fill_rect(img, 19, y+2, 6, 2, P["slot_dark"])
        fill_rect(img, 19, y+2, 6, 1, P["slate_dark"])
        fill_rect(img, 27, y+2, 2, 2, P["teal_dark"])
        fill_rect(img, 27, y+2, 2, 1, P["emerald_hi"])
    for i in range(6):
        fill_rect(img, 18+i*2, 37, 1, 3, P["gold_mid"] if i < 4 else P["slate_mid"])
    for x in (0, 44):
        for y in (13, 29):
            make_bevel_box(img, x, y, 4, 6, P["teal_mid"])
    return img


def energy_hub(size):
    """Violet bus bars and a brass lightning bolt on the cell enclosure."""
    violet = (152, 111, 201, 255)
    img = rim(size, violet)
    d = ImageDraw.Draw(img)
    if size == 16:
        d.rectangle((3, 3, 12, 12), P["lcd_bg"])
        d.polygon([(8, 4), (10, 4), (8, 7), (11, 7), (6, 12), (7, 9), (5, 9)], P["gold_hi"])
        d.line((7, 6, 9, 4), P["cyan_white"])
        return img
    d.rectangle((5, 5, 42, 42), P["slate_dark"])
    for x in (5, 33):
        for y in (5, 18, 31):
            make_bevel_box(img, x, y, 10, 12, P["slate_light"])
            fill_rect(img, x + 1, y + 2, 8, 8, P["lcd_bg"])
            for i in range(3):
                fill_rect(img, x + 2, y + 3 + 2*i, 6, 1, P["teal_hi"] if i else P["teal_mid"])
    make_bevel_box(img, 15, 5, 18, 38, P["lcd_border"], False)
    for x in (16, 30):
        fill_rect(img, x, 6, 2, 36, violet)
        for y in (8, 12, 34, 38):
            fill_rect(img, x, y, 2, 2, P["cyan_white"])
    for y in (7, 38):
        make_bevel_box(img, 19, y, 10, 3, P["gold_mid"])
    d.polygon([(25, 12), (29, 12), (25, 21), (30, 21), (20, 36), (23, 25), (18, 25)], P["gold_mid"])
    d.polygon([(25, 12), (28, 12), (23, 22), (28, 22), (22, 31), (24, 24), (19, 24)], P["gold_hi"])
    d.line((19, 24, 25, 12), P["cyan_white"])
    return img


def energy_panel():
    img = draw_gui_panel(250, 230, seed=47, accent=None)
    draw_player_inventory(img, 44, 147)
    draw_lcd(img, 9, 18, 232, 20, P["teal_mid"])
    for x, w in ((105, 48), (162, 19), (221, 19)):
        make_bevel_box(img, x, 40, w, 16, P["panel_hi"])
    draw_lcd(img, 9, 58, 232, 82, None, False)
    for y in (79, 99, 119):
        fill_rect(img, 11, y - 1, 228, 1, (48, 68, 79, 255))
    make_bevel_box(img, 214, 169, 26, 26, P["slate_light"], False)
    draw_slot(img, 218, 173)
    make_bevel_box(img, 10, 169, 26, 26, P["teal_dark"])
    d = ImageDraw.Draw(img)
    d.polygon([(21, 174), (24, 174), (24, 181), (29, 181), (23, 187),
               (17, 181), (21, 181)], P["cyan_white"])
    d.line((16, 186, 16, 189, 29, 189, 29, 186), P["cyan_white"])
    draw_bolt_14x14(img, 16, 148, True)
    for y in (203, 206, 209):
        fill_rect(img, 13, y, 20, 1, P["slate_dark"])
        fill_rect(img, 13, y + 1, 20, 1, P["panel_hi"])
    return img


def panel(tank_view):
    img = draw_gui_panel(250, 230, seed=31, accent=None)
    draw_player_inventory(img, 44, 147)
    d = ImageDraw.Draw(img)
    if tank_view:
        make_bevel_box(img, 10, 19, 230, 119, P["slate_light"], False)
        draw_tank_frame(img, 19, 28, 48, 99)
        draw_lcd(img, 77, 27, 155, 40, P["teal_mid"])
        draw_slot(img, 143, 76, size=24)
        for sign, color in ((1, "teal_dark"), (-1, "slot_dark")):
            x, y = 155 - 33*sign, 88 - 3*sign
            d.rectangle((x-8, y-1, x+8, y+1), P[color])
            d.polygon([(x+sign*4, y-5), (x+sign*10, y), (x+sign*4, y+5)], P[color])
        for x in (13, 213):
            for y in (154, 202):
                for i in range(4):
                    fill_rect(img, x, y+i*3, 23, 1, P["slate_dark"])
                    fill_rect(img, x, y+i*3+1, 23, 1, P["panel_hi"])
    else:
        draw_lcd(img, 9, 18, 232, 20, P["teal_mid"])
        fill_rect(img, 159, 20, 1, 15, P["slate_dark"])
        for x, w in ((10, 45), (57, 46), (105, 48), (162, 19), (221, 19)):
            make_bevel_box(img, x, 40, w, 16, P["panel_hi"])
        draw_lcd(img, 9, 58, 232, 82, None, False)
        for y in (79, 99, 119):
            fill_rect(img, 11, y-1, 228, 1, (48, 68, 79, 255))
        draw_bolt_14x14(img, 16, 147, True)
        draw_tank_frame(img, 17, 162, 12, 51)
        make_bevel_box(img, 214, 169, 26, 26, P["slate_light"], False)
        draw_rect_border(img, 217, 172, 20, 20, P["slot_dark"])
        d.polygon([(225, 175), (228, 175), (228, 181), (232, 181), (227, 186),
                   (221, 181), (225, 181)], P["teal_dark"])
        d.line((221, 186, 221, 188, 232, 188, 232, 186), P["border_dark"])
    return img


# Reuse the same seven-pixel signs on the panel and on the physical sockets.
PORT_SIGNS = (
    ("..#....", ".##....", "#######", ".......", "#######", "....##.", "....#.."),
    ("..###..", "..###..", "..###..", "#######", ".#####.", "..###..", "...#..."),
    ("...#...", "..###..", ".#####.", "#######", "..###..", "..###..", "..###.."),
    ("##...##", "###.###", ".#####.", "..###..", ".#####.", "###.###", "##...##"),
)
PORT_LIGHTS = (P["teal_hi"], (93, 185, 255, 255), (255, 185, 87, 255), (223, 116, 110, 255))


def port_sign(img, x, y, mode):
    for j, row in enumerate(PORT_SIGNS[mode]):
        for i, pixel in enumerate(row):
            if pixel == "#":
                img.putpixel((x + i, y + j), shade(PORT_LIGHTS[mode], 1.18 if j < 2 else 1))


def port_atlas(right, cabinet=compressor):
    """Keep the 48px cabinet rails continuous. Replace just the two lowest vent grilles."""
    img = Image.new("RGBA", (32, 32))
    for mode, light in enumerate(PORT_LIGHTS):
        shell = cabinet(48)
        x, y = (32 if right else 5), 32
        make_bevel_box(shell, x, y, 11, 11, P["slot_dark"], False)
        fill_rect(shell, x + 1, y + 1, 9, 9, P["lcd_border"])
        draw_rect_border(shell, x + 1, y + 1, 9, 9, shade(light, .42))
        port_sign(shell, x + 2, y + 2, mode)
        for offset in (1, 8):
            fill_rect(shell, x + offset, y, 2, 1, P["slate_light"])
        fill_rect(shell, x + 4, y, 3, 1, light)
        left = 32 if right else 0
        img.paste(shell.crop((left, 32, left + 16, 48)), ((mode % 2) * 16, (mode // 2) * 16))
    return img


def port_panel():
    img = draw_gui_panel(250, 230, seed=31, accent=None)
    draw_player_inventory(img, 44, 147)
    make_bevel_box(img, 9, 7, 232, 21, P["slot_dark"], False)
    fill_rect(img, 10, 8, 230, 9, (60, 78, 94, 255))
    fill_rect(img, 96, 9, 90, 17, P["lcd_bg"])
    make_bevel_box(img, 189, 9, 49, 17, P["teal_dark"])
    draw_lcd(img, 9, 31, 92, 92, P["teal_mid"], False)
    # North-up plan: the nine plates represent the actual bottom layer.
    for col in range(3):
        for row in range(3):
            x, y = 31 + col * 16, 53 + row * 16
            base = (59, 82, 98, 255) if col != 1 and row != 1 else (38, 58, 74, 255)
            make_bevel_box(img, x, y, 16, 16, base, hi=shade(base, 1.2), lo=P["lcd_border"])
            if col != 1 and row != 1:
                fill_rect(img, x + 4, y + 7, 8, 2, P["lcd_bg"])
                fill_rect(img, x + 7, y + 4, 2, 8, P["lcd_bg"])
    d = ImageDraw.Draw(img)
    d.polygon([(55, 70), (50, 82), (55, 79), (60, 82)], P["teal_hi"])
    d.polygon([(55, 70), (55, 79), (60, 82)], P["cyan_white"])
    for y in (65, 93):
        make_bevel_box(img, 105, y, 136, 27, (44, 62, 78, 255), False)
        for col in range(4):
            draw_slot(img, 153 + 21 * col, y + 5)
    make_bevel_box(img, 105, 31, 136, 32, P["lcd_bg"], False)
    draw_lcd(img, 9, 125, 232, 16, None, False)
    for x in (13, 214):
        for y in (155, 200):
            for i in range(4):
                fill_rect(img, x, y + 3*i, 23, 1, P["slate_dark"])
                fill_rect(img, x, y + 3*i + 1, 23, 1, P["panel_hi"])
    for i in range(4):
        port_sign(img, i * 8, 232, i)
    return img


def generate_hub(root: Path):
    for size, suffix in ((16, ""), (48, "_formed")):
        save_png(energy_hub(size), root / "block" / f"energy_hub_component{suffix}.png")
    for side in ("left", "right"):
        save_png(port_atlas(side == "right", energy_hub), root / "block" / f"energy_hub_component_{side}.png")
    save_png(energy_panel(), root / "gui" / "energy_hub.png")
    return {"panel": [0, 0, 250, 230], "player_inventory": [45, 148], "hotbar": [45, 206],
            "list_origin": [13, 61], "grid_pitch": [46, 20], "deposit": [10, 169, 26, 26],
            "ports": [214, 146, 26, 20], "io_upgrade": [219, 174]}


def generate_storage(root: Path):
    for size, suffix in ((16, ""), (48, "_formed")):
        save_png(compressor(size), root / "block" / f"item_compression_frame{suffix}.png")
        for name, metal in METALS.items():
            save_png(tank(size, metal), root / "block" / f"{name}{suffix}.png")
    coords = {}
    for name in ("giant_tank", "item_storage"):
        save_png(panel(name == "giant_tank"), root / "gui" / f"{name}.png")
        coords[name] = {"panel": [0, 0, 250, 230], "player_inventory": [45, 148], "hotbar": [45, 206]}
    coords["giant_tank"].update(fluid=[21, 30, 44, 95], exchange=[143, 76, 24, 24])
    coords["item_storage"].update(list_origin=[13, 61], grid_pitch=[46, 20], deposit=[214, 169, 26, 26])
    for side in ("left", "right"):
        save_png(port_atlas(side == "right"), root / "block" / f"item_compression_frame_{side}.png")
    save_png(port_panel(), root / "gui" / "storage_ports.png")
    coords["item_storage"]["ports"] = [214, 146, 26, 20]
    coords["storage_ports"] = {
        "panel": [0, 0, 250, 230], "player_inventory": [45, 148], "hotbar": [45, 206],
        "map": [9, 31, 92, 92], "filters": [154, 71, 21, 28], "sprites": {"modes": [0, 232, 32, 7]},
    }
    coords["energy_hub"] = generate_hub(root)
    return coords
