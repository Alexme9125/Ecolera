"""Native pixel panels and motion strips for Ecolera's shaft machines.

The same scene holds an idle wheel or any of six phases of one blade pitch.
All coordinates are logical GUI pixels in 256-square atlases.
"""
from math import atan2, cos, floor, hypot, pi, remainder, sin, sqrt
from pathlib import Path

from PIL import Image

from art_lib import draw_gui_panel, draw_player_inventory, draw_slot, fill_rect, save_png

BLACK, INK, SLATE, STEEL = 0x0C131C, 0x172431, 0x2F4253, 0x516677
GREY, SILVER, WHITE = 0x8599AB, 0xBACDDC, 0xEFF9FF
ICE, JADE, GOLD, FIRE, BLUE = 0x67DFF6, 0x73EFAC, 0xFFBF58, 0xFF7841, 0x53ACFF


def rgb(color):
    return color >> 16, color >> 8 & 255, color & 255, 255


def box(g, x, y, w, h, color):
    fill_rect(g, x, y, w, h, rgb(color))


def bevel(g, x, y, w, h, hi, face, lo):
    box(g, x, y, w, h, lo)
    box(g, x, y, w - 1, h - 1, hi)
    box(g, x + 1, y + 1, w - 2, h - 2, face)


def glass(g, x, y, w, h):
    bevel(g, x, y, w, h, BLACK, 0x0F1B23, SLATE)


def disc(g, x, y, r, color):
    for j in range(-r, r + 1):
        half = int(sqrt(r * (r + .5) - j * j))
        box(g, x - half, y + j, 2 * half + 1, 1, color)


def glyph(g, x, y, color, *rows):
    for dy, row in enumerate(rows):
        for dx, mark in enumerate(row):
            if mark == '#':
                g.putpixel((x + dx, y + dy), rgb(color))


def flow(g, x, y, color):
    glyph(g, x, y, color, '#...#..', '##..##.', '.##..##', '##..##.', '#...#..')


def bolt(g, x, y):
    glyph(g, x, y, GOLD, '...###', '..###.', '.###..', '######', '..###.', '..##..', '.##...', '.#....')


def hub(g, x, y, light):
    disc(g, x, y, 5, BLACK)
    disc(g, x, y, 4, STEEL)
    disc(g, x, y - 1, 3, SILVER)
    disc(g, x, y, 2, INK)
    disc(g, x, y, 1, light)


def shell(w, h, accent=None, inv=None):
    g = draw_gui_panel(w, h, seed=704, accent=None)
    if inv is None:
        inv = h - 82
    bottom = inv - 6
    bevel(g, 7, 20, w - 14, bottom - 20, STEEL, GREY, WHITE)
    bevel(g, 8, 21, w - 16, bottom - 22, BLACK, INK, STEEL)
    for y in range(23, bottom - 2, 2):
        box(g, 10, y, w - 20, 1, 0x192939)
    if accent:
        for x in (9, w - 23):
            box(g, x, 9, 14, 3, STEEL)
            box(g, x, 12, 14, 1, WHITE)
            for i in range(3):
                box(g, x + 2 + 4 * i, 10, 3, 1, accent)
    box(g, 7, inv - 5, w - 14, 1, GREY)
    box(g, 7, inv - 4, w - 14, 1, WHITE)
    left = w // 2 - 80
    draw_player_inventory(g, left - 1, inv - 1)
    for x in (left - 7, left + 164):
        box(g, x, inv, 2, 52, GREY)
        box(g, x, inv + 58, 2, 16, GREY)
    return g


def strip(g, x, y, width, h, color, step=6):
    for i in range(0, width, step):
        box(g, x + i, y, step - 1, h, color)
        if color != SLATE:
            box(g, x + i, y, step - 1, 1, WHITE)


def tower(g):
    for i in range(8):
        box(g, 0, i * 8, 70, 8, 0x173349 + 0x030504 * i)
    for x, y in ((3, 11), (47, 36)):
        box(g, x, y, 20, 2, 0x699CB4)
        box(g, x + 4, y - 2, 12, 2, 0x699CB4)
        box(g, x + 6, y - 4, 7, 2, 0x699CB4)
        box(g, x + 7, y - 4, 5, 1, SILVER)
        box(g, x + 2, y + 4, 9, 1, 0x52758C)
    for i in range(3):
        color = ICE if i == 1 else 0x5492AA
        box(g, 3, 23 + 3 * i, 11 + i * 3, 1, color)
        box(g, 46 + i * 3, 8 + 3 * i, 20 - 3 * i, 1, color)
    for x in range(70):
        h = 8 + abs(16 - (x + 3) % 32) * 2 // 3
        box(g, x, 66 - h, 1, h, 0x365F66)
        ridge = 4 + int(4 * (1 + cos(x * .14)))
        box(g, x, 66 - ridge, 1, ridge, 0x204849)
        box(g, x, 66 - ridge, 1, 1, 0x5D9D88)
    for i in range(3):
        box(g, 33 - i, 26 + i * 11, 5 + 2 * i, 12, STEEL)
        box(g, 33 - i, 26 + i * 11, 3 + i, 12, SILVER)
        box(g, 33 - i, 26 + i * 11, 1, 11, WHITE)
    bevel(g, 28, 59, 15, 5, SILVER, STEEL, BLACK)


def channel(g):
    box(g, 0, 84, 70, 66, 0x0E304A)
    for i in range(5):
        box(g, 0, 89 + 12 * i, 70, 12, 0x195784 - i * 0x02090C)
    for x in range(0, 70, 10):
        box(g, x, 89, 5, 2, ICE)
        box(g, x + 5, 91, 5, 2, BLUE)
        box(g, x, 91, 5, 2, 0x24799D)
    for i in range(6):
        y = 98 + 8 * i
        x = 2 if i % 2 == 0 else 51
        box(g, x, y, 16, 1, 0x4B9BCE)
        box(g, x + 3, y + 3, 9, 1, 0x347BA7)
        flow(g, x + 4, y - 2, ICE)
    for x in (4, 12, 55, 62):
        y = 133 if x % 3 == 0 else 113
        glyph(g, x, y, 0x83CEF0, '.##.', '#..#', '#..#', '.##.')
        box(g, x + 1, y - 5, 1, 2, ICE)
    for x in range(0, 70, 5):
        h = 3 + x % 4
        bevel(g, x, 150 - h, 5, h, 0x437297, 0x224362, INK)
    bevel(g, 25, 139, 21, 5, GREY, STEEL, BLACK)
    bevel(g, 30, 117, 11, 24, SILVER, STEEL, BLACK)


def rotor(g, cx, cy, wind, frame):
    pitch = 2 * pi / (3 if wind else 6)
    angle = (frame - 1) * pitch / 6 if frame else 0
    for dy in range(-20, 21):
        for dx in range(-20, 21):
            r = hypot(dx, dy)
            if not 3 <= r < 20.5:
                continue
            offset = r * sin(remainder(atan2(dy, dx) + 1.3 - angle, pitch))
            if wind:
                width = 3.5 - r * .12
                offset += 1 - r * .1
                if abs(offset) > width + .6:
                    continue
                color = INK if offset < -width else WHITE if offset < 0 else GREY if offset < width else SLATE
                if 15 < r < 18.5 and abs(offset) <= width:
                    color = JADE if frame else FIRE
            elif r >= 18:
                color = BLACK if r < 19 else (ICE if dx + dy < 0 else STEEL) if r < 20 else INK
            elif r < 11:
                if abs(offset) > 2:
                    continue
                color = SILVER if offset < 0 else STEEL
            else:
                if abs(offset) > 4.8:
                    continue
                color = WHITE if offset < -3 else (ICE if frame else 0x74AACF) if offset < 0 else 0x337598
                if abs(offset) > 4 or r < 12:
                    color = SLATE
            g.putpixel((cx + dx, cy + dy), rgb(color))
    hub(g, cx, cy, JADE if frame else GOLD)


def impeller(g, cx, cy, frame):
    for dy in range(-21, 22):
        for dx in range(-21, 22):
            r = hypot(dx, dy)
            if r > 21.5:
                continue
            a = atan2(dy, dx) * 5 / pi + r * .046 - (frame - 1) / 6
            colors = (WHITE, ICE, 0x3298B8, 0x1C6685, BLACK) if frame else (SILVER, GREY, STEEL, SLATE, BLACK)
            color = colors[min(4, floor((a % 1) * 5.5))]
            g.putpixel((cx + dx, cy + dy), rgb(color))
    disc(g, cx, cy, 10, BLACK)
    disc(g, cx, cy, 9, STEEL)
    disc(g, cx, cy, 7, GREY)
    hub(g, cx, cy, GOLD if frame else STEEL)


def movements():
    g = Image.new('RGBA', (256, 256))
    tower(g)
    channel(g)
    for i in range(7):
        for row in (0, 84):
            rotor(g, 93 + i % 4 * 42, row + 21 + i // 4 * 42, row == 0, i)
        impeller(g, 22 + i % 5 * 44, 190 + i // 5 * 44, i)
    # Ordinary steam, superheated steam, distilled water and the common glass scale.
    for i, (base, glint) in enumerate(((0x889BA8, 0xCEDCE5), (0xC68544, GOLD), (0x2665A5, BLUE))):
        x = 96 + 18 * i
        box(g, x, 212, 16, 42, base)
        for row in range(212, 254, 4):
            box(g, x, row, 16, 1, glint)
        box(g, x + 2, 212, 1, 42, glint)
    for i in range(0, 42, 5):
        width = 6 if i % 10 == 0 else 3
        box(g, 166 - width, 253 - i, width, 1, WHITE)
        if i:
            box(g, 166 - width, 254 - i, width, 1, INK)
    box(g, 151, 214, 1, 6, SILVER)
    return g


# Shield, fast drive, precision sight, magnetic bearing and quantum orbit.
BADGES = {
    'durable': (32, 0xEAB579, ('#########', '#.......#', '#...#...#', '#..###..#', '#...#...#', '.#.....#.', '..#...#..', '...###...')),
    'overclocked': (46, 0xFF9055, ('##..##...', '.##..##..', '..##..##.', '...##..##', '...##..##', '..##..##.', '.##..##..', '##..##...')),
    'precision': (60, 0x8DC9FF, ('....#....', '..#####..', '.#.....#.', '.#..#..#.', '##.###.##', '.#..#..#.', '.#.....#.', '..#####..', '....#....')),
    'maglev': (90, 0x61EECE, ('###...###', '###...###', '.........', '##.....##', '##.....##', '##.....##', '.##...##.', '..#####..')),
    'quantum': (104, 0xDA9CFF, ('.##...##.', '#..#.#..#', '#...#...#', '.#.###.#.', '..#####..', '.#.###.#.', '#...#...#', '#..#.#..#', '.##...##.')),
}


def rotor_panel():
    g = shell(216, 218, STEEL)
    bevel(g, 11, 24, 74, 70, STEEL, BLACK, SLATE)
    glass(g, 90, 26, 114, 16)
    bevel(g, 90, 46, 24, 24, STEEL, BLACK, 0x091018)
    draw_slot(g, 93, 49)
    glyph(g, 97, 53, 0x414D5B, '.....##..', '....##...', '....##...', '##..#....', '.####....',
          '....###..', '....#.###', '...##....', '...#.....')
    glass(g, 119, 59, 84, 9)
    strip(g, 121, 61, 80, 5, SLATE, 5)
    for y, color in ((222, JADE), (230, GOLD), (238, FIRE)):
        strip(g, 0, y, 80, 5, color, 5)
    glass(g, 90, 74, 114, 17)
    glass(g, 12, 94, 192, 15)
    glass(g, 12, 110, 192, 18)
    strip(g, 0, 246, 180, 4, SLATE)
    strip(g, 0, 252, 180, 4, GOLD)
    for y, color, rows in BADGES.values():
        glyph(g, 222, y + 2, color, *rows)
    disc(g, 226, 128, 4, 0x295A4F)
    disc(g, 226, 128, 2, JADE)
    glyph(g, 221, 137, GOLD, '....##....', '....##....', '...####...', '...#..#...', '..##..##..',
          '..##..##..', '.########.', '.###..###.', '##########')
    for i in range(6):
        a = i * pi / 3
        box(g, 225 + round(4 * cos(a)), 155 + round(4 * sin(a)), 2, 2, ICE)
    disc(g, 226, 156, 2, ICE)
    bolt(g, 223, 166)
    return g


def armatures():
    """Use each generator block's metallurgy for its casing and rotating poles."""
    from dynamo_art import METALS
    from art_lib import shade
    g = Image.new('RGBA', (256, 256))
    for variant, name in enumerate(('dual', 'quad', 'quantum')):
        _, metal, lamp = METALS[name]
        mid, hi, lo, light = [int.from_bytes(bytes(c[:3]), 'big')
                              for c in (metal, shade(metal, 1.45), shade(metal, .56), lamp)]
        x = 60 * variant
        bevel(g, x, 20, 24, 6, GREY, STEEL, BLACK)
        bevel(g, x + 4, 17, 15, 13, SILVER, GREY, BLACK)
        for dx in (3, 10):
            bevel(g, x + dx, 14, 4, 19, WHITE, STEEL, BLACK)
        flow(g, x + 1, 6, ICE)
        bevel(g, x + 17, 3, 39, 38, SILVER, SLATE, BLACK)
        for dx in (15, 46):
            for y in range(9, 39, 4):
                bevel(g, x + dx, y, 12, 4, hi, mid, lo)
                box(g, x + dx + 2, y + 1, 3, 2, light)
        for y in (2, 38):
            bevel(g, x + 15, y, 43, 5, SILVER, STEEL, BLACK)
            for dx in (18, 52):
                box(g, x + dx, y + 2, 3, 2, GREY)
        disc(g, x + 36, 23, 16, BLACK)
        disc(g, x + 36, 23, 14, GREY)
        disc(g, x + 36, 23, 13, INK)
        poles = 2 + 2 * variant
        for frame in range(7):
            cx, cy = 14 + 28 * frame, 62 + variant * 28
            for i in range(poles):
                a = 2 * pi / poles * (i + max(0, frame - 1) / 6)
                for r in range(4, 9):
                    box(g, cx + round(r * cos(a)) - 2, cy + round(r * sin(a)) - 2, 5, 5, STEEL)
                offset = 3 if poles == 2 else 2
                bevel(g, cx + round(9 * cos(a)) - offset, cy + round(9 * sin(a)) - offset,
                      2 * offset + 1, 2 * offset + 1, WHITE, light if frame else GREY, SLATE)
            hub(g, cx, cy, light if frame else GREY)
    return g


def dynamo_panel():
    g = shell(228, 230)
    box(g, 123, 5, 1, 12, STEEL)
    flow(g, 73, 30, ICE)
    bolt(g, 73, 44)
    flow(g, 73, 64, JADE)
    for y in (25, 42, 59):
        glass(g, 84, y, 134, 16)
        box(g, 87, y + 12, 128, 2, SLATE)
    for i in range(6):
        x, y = 11 + 70 * (i % 3), 78 + 17 * (i // 3)
        glass(g, x, y, 68, 15)
        box(g, x + 28, y + 3, 1, 9, SLATE)
    glass(g, 13, 111, 202, 16)
    strip(g, 18, 129, 192, 6, SLATE)
    strip(g, 0, 236, 192, 6, GOLD)
    return g


def steam_panel():
    g = shell(250, 246, ICE, inv=160)
    for cx, y, light in ((46, 54, GOLD), (204, 72, ICE)):
        left = cx < 125
        x = cx + 10 if left else cx - 71
        bevel(g, x, y - 2, 61, 6, GREY, STEEL, BLACK)
        for dx in (7, 37):
            bevel(g, x + dx, y - 7, 6, 15, SILVER, STEEL, BLACK)
        flow(g, 75 if left else 168, y - 2, light)
        bevel(g, cx - 12, 39, 24, 52, STEEL, BLACK, 0x0A1016)
        bevel(g, cx - 10, 42, 20, 46, GREY, BLACK, STEEL)
        box(g, cx - 7, 40, 14, 1, light)
        for i in range(0, 42, 2):
            box(g, cx - 8, 44 + i, 16, 1, 0x14212E)
    for x in (69, 78, 87):
        glyph(g, x, 39, GOLD, '..##', '.##.', '##..', '.##.', '..##', '.##.', '##..')
    for x in (162, 170, 178):
        glyph(g, x, 50, BLUE, '...#...', '..###..', '..###..', '.#####.', '#######', '.#####.', '..###..')
        box(g, x + 1, 54, 1, 1, WHITE)
    for radius, color in ((30, BLACK), (29, SILVER), (28, GREY), (25, STEEL), (23, BLACK)):
        disc(g, 125, 61, radius, color)
    for i in range(8):
        a = pi / 4 * i
        bevel(g, 124 + round(26 * cos(a)), 60 + round(26 * sin(a)), 3, 3, WHITE, SLATE, INK)
    for x in (14, 128):
        glass(g, x, 106, 108, 16)
    strip(g, 17, 124, 216, 6, SLATE)
    strip(g, 0, 248, 216, 6, ICE)
    return g


def generate_kinetic_panels(root: Path) -> dict:
    """Emit the three panel backgrounds and their motion atlases."""
    for name, make in [('kinetic_generator', rotor_panel), ('kinetic_rotors', movements),
                       ('shaft_dynamo', dynamo_panel), ('shaft_rotors', armatures),
                       ('steam_turbine', steam_panel)]:
        save_png(make(), root / 'gui' / (name + '.png'))
    return {
        'kinetic_generator': {
            'texture': 'ecera:textures/gui/kinetic_generator.png', 'panel': [0, 0, 216, 218],
            'rotor_slot': {'frame': [93, 49, 18, 18], 'item': [94, 50]},
            'tier_badge_pos': [90, 26, 114, 16], 'energy_track_pos': [18, 122, 180, 4],
            'durability_bar_pos': [121, 61, 80, 5], 'lcd': [90, 74, 114, 17],
            'scene': [13, 26, 70, 66], 'status': [12, 94, 192, 15],
            'player_inventory': {'top_left_item': [28, 136], 'hotbar_item': [28, 194]},
            'sprites': {
                **{'badge_' + key: [220, val[0], 14, 12] for key, val in BADGES.items()},
                'durability_green': [0, 222, 80, 5], 'durability_yellow': [0, 230, 80, 5],
                'durability_red': [0, 238, 80, 5], 'energy_track': [0, 246, 180, 4],
                'energy_fill': [0, 252, 180, 4], 'status_active': [220, 122, 12, 12],
                'status_inactive': [220, 136, 12, 12], 'shaft': [220, 150, 12, 12], 'bolt': [220, 164, 12, 12],
            },
        },
        'shaft_dynamo': {
            'texture': 'ecera:textures/gui/shaft_dynamo.png', 'panel': [0, 0, 228, 230],
            'inventory': [34, 148], 'hotbar_y': 206,
            'ports': [[11 + 70 * (i % 3), 78 + 17 * (i // 3), 68, 15] for i in range(6)],
            'meters': {'input': [87, 37, 128, 2], 'generation': [87, 54, 128, 2],
                       'output': [87, 71, 128, 2], 'buffer': [18, 129, 192, 6]},
            'sprites': {'buffer': [0, 236, 192, 6]},
        },
        'steam_turbine': {
            'texture': 'ecera:textures/gui/steam_turbine.png', 'panel': [0, 0, 250, 246],
            'inventory': [45, 160], 'hotbar_y': 218,
            'tanks': [[12, 25, 68, 78], [170, 25, 68, 78]],
            'shaft': [17, 124, 216, 6], 'sprites': {'shaft': [0, 248, 216, 6]},
        },
    }
