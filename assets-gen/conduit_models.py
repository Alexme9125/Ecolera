"""Six independently connected arms. Unused faces close the hub, leaving open sight glasses."""
CONDUITS = {
    "extreme_voltage_cable": (6, False),
    "superconducting_cable": (8, False),
    "iridium_fluid_pipe": (8, True),
    "reinforced_iridium_fluid_pipe": (10, True),
}

SIDES = ("west", "east", "down", "up", "north", "south")


def emit_conduits(emit, modern):
    for path, (width, pipe) in CONDUITS.items():
        lo = (16 - width) // 2
        hi = 16 - lo
        prefix = f"ecera:block/{path}"
        base = {"parent": "minecraft:block/block", "textures": {
            "particle": prefix + "_joint", "joint": prefix + "_joint",
            "sleeve": prefix + "_sleeve", "cap": prefix + "_cap",
        }}
        if pipe and not modern:
            base["render_type"] = "minecraft:cutout"
        parts = []
        # Treat each exposed side separately so a connected arm has no internal end-cap.
        for index, side in enumerate(SIDES):
            axis, positive = divmod(index, 2)
            start, stop = [lo] * 3, [hi] * 3
            cap = {"from": start[:], "to": stop[:], "faces": {side: {"texture": "#joint", "uv": [0,0,16,16]}}}
            start[axis], stop[axis] = (hi, 16) if positive else (0, lo)
            faces = {}
            for idx, face in enumerate(SIDES):
                if idx // 2 == axis:
                    continue
                turn = axis == 1 or (axis == 2 and idx // 2 == 1)
                faces[face] = {"texture": "#sleeve", "uv": [0,0,16,16], "rotation": 90 if turn else 0}
            arm = {"from": start, "to": stop, "faces": faces}
            for linked, element in [(False,cap), (True,arm)]:
                name = path + ("_arm_" if linked else "_hub_") + side
                parts.append({"when": {side: str(linked).lower()}, "apply": {"model": "ecera:block/" + name}})
                emit(f"models/block/{name}.json", dict(base, elements=[element]))
        emit(f"blockstates/{path}.json", {"multipart": parts})
        # A cut length with visible end grain and a coupling, for the player's hand and inventory.
        elements = []
        for l, r, texture in [(0,lo,"sleeve"), (lo,hi,"joint"), (hi,16,"sleeve")]:
            faces = {side: {"texture": "#" + texture, "uv": [0,0,16,16]} for side in SIDES[2:]}
            if l == 0 or r == 16:
                faces["west" if l == 0 else "east"] = {"texture": "#cap", "uv": [0,0,16,16]}
            elements.append({"from":[l,lo,lo], "to":[r,hi,hi], "faces":faces})
        emit(f"models/item/{path}.json", dict(base, elements=elements, display={
            "gui": {"rotation":[24, -34, 0], "scale":[.80,.80,.80], "translation":[0,0,0]}
        }))
