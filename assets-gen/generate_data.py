#!/usr/bin/env python3
"""Multi-version resource & data pack generator for Ecolera (ecera).

Generates clean, version-accurate assets (blockstates, block/item models, 26.x item
definitions & armor equipment JSONs) and data (crafting recipes, 27 Molecular
Transformer recipes, 15 Chemical Reaction recipes, 4 Gas/Bio Process recipes,
loot tables, tags, and seafloor methane_ice_cluster worldgen)
for all five target platforms:
  - neoforge-1.21.1
  - neoforge-26.1.2
  - neoforge-26.2
  - forge-1.19.2
  - forge-1.20.1
"""

from __future__ import annotations

import argparse
import json
import shutil
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

from conduit_models import CONDUITS, emit_conduits

TARGETS = ("neoforge-1.21.1", "neoforge-26.1.2", "neoforge-26.2", "forge-1.19.2", "forge-1.20.1")
MOD_ID = "ecera"
IMAGINARY_IDS = {
    f"ecera:{line.strip()}" for line in
    (Path(__file__).resolve().parents[1] / "src/common/src/main/resources/ecera/imaginary_gameplay.txt")
    .read_text(encoding="utf-8").splitlines() if line.strip()
}

SOLAR_PANELS = [
    "advanced_solar_panel",
    "hybrid_solar_panel",
    "ultimate_hybrid_solar_panel",
    "quantum_solar_panel",
]

DYNAMOS = ["dual_kinetic_generator", "quad_kinetic_generator", "quantum_kinetic_generator"]
FUSION = ["fusion_core","electromagnetic_frame","fusion_casing","fusion_control_hub",
          "advanced_liquid_heat_exchanger","advanced_steam_kinetic_generator"]
KINETIC_TIERS = ("durable", "overclocked", "precision", "maglev", "quantum")
WIND_KINETIC_GENERATORS = [f"{tier}_wind_kinetic_generator" for tier in KINETIC_TIERS]
WATER_KINETIC_GENERATORS = [f"{tier}_water_kinetic_generator" for tier in KINETIC_TIERS]

GIANT_KINDS = [
    "macerator",
    "compressor",
    "recycler",
    "extractor",
    "ore_washer",
    "fluid_recycler",
]

GIANT_UNIT_BLOCKS = [f"giant_{k}_unit" for k in GIANT_KINDS]

TANK_SOURCES = ["tank", "bronze_tank", "iron_tank", "steel_tank", "iridium_tank"]
STORAGE_BLOCKS = ["item_compression_frame", "energy_hub_component"] + [f"giant_{name}" for name in TANK_SOURCES]

GAS_BIO_MACHINES = [
    "water_gas_machine",
    "gas_furnace",
    "gas_generator",
    "culture_incubator",
    "organic_fermenter",
]

ALL_PLACEABLE_BLOCKS = (
    SOLAR_PANELS
    + ["quantum_generator", "molecular_transformer"]
    + WIND_KINETIC_GENERATORS
    + WATER_KINETIC_GENERATORS
    + DYNAMOS
    + FUSION
    + list(CONDUITS)
    + GIANT_UNIT_BLOCKS
    + STORAGE_BLOCKS
    + GAS_BIO_MACHINES
    + ["methane_ice_cluster"]
)

FLUID_BLOCKS = ["water_gas", "natural_gas", "culture_medium"]

SOLAR_CRAFTING_ITEMS = [
    "sunnarium",
    "sunnarium_part",
    "sunnarium_alloy",
    "irradiant_uranium",
    "enriched_sunnarium",
    "enriched_sunnarium_alloy",
    "irradiant_glass_pane",
    "iridium_iron_plate",
    "reinforced_iridium_iron_plate",
    "irradiant_reinforced_plate",
    "iridium_ingot",
    "mt_core",
    "quantum_core",
]

SOLAR_HELMETS = [
    "advanced_solar_helmet",
    "hybrid_solar_helmet",
    "ultimate_hybrid_solar_helmet",
]

DYEABLE_HELMETS = {
    "hybrid_solar_helmet",
    "ultimate_hybrid_solar_helmet",
}

NAMED_CELLS = [
    "water_gas_cell",
    "natural_gas_cell",
    "culture_medium_cell",
    "basic_culture_medium_cell",
]

BUCKETS = [
    "water_gas_bucket",
    "natural_gas_bucket",
    "culture_medium_bucket",
]

# Rotate the pail and its contents together. Keep the generated item grip and scale.
INVERTED_BUCKET_DISPLAY = {
    "gui": {"rotation": [0, 0, 180]},
    "ground": {"rotation": [0, 0, 180], "translation": [0, 2, 0], "scale": [0.5] * 3},
    "fixed": {"rotation": [0, 180, 180]},
    "head": {"rotation": [0, 180, 180], "translation": [0, 13, 7]},
    "thirdperson_righthand": {"rotation": [0, 0, 180], "translation": [0, 3, 1], "scale": [0.55] * 3},
    "firstperson_righthand": {"rotation": [0, -90, -155], "translation": [1.13, 3.2, 1.13], "scale": [0.68] * 3},
}

STANDALONE_ITEMS = (
    SOLAR_CRAFTING_ITEMS
    + SOLAR_HELMETS
    + ["megastructure_component", "pv_power_upgrade", "iridium_rotor", "irradiant_uranium_rod"]
    + NAMED_CELLS
    + BUCKETS
)


# Canonical 1.21+ common tag path -> (Forge 1.19.2 path, NeoForge 1.21+ c: path).
# Legacy 1.19.2 singular aliases are also accepted so callers cannot silently emit wrong names.
COMMON_TAG_RENAMES: Dict[str, Tuple[str, str]] = {
    "glass_blocks": ("glass", "glass_blocks"),
    "glass": ("glass", "glass_blocks"),
    "sands": ("sand", "sands"),
    "sand": ("sand", "sands"),
    "netherracks": ("netherrack", "netherracks"),
    "netherrack": ("netherrack", "netherracks"),
    "cobblestones": ("cobblestone", "cobblestones"),
    "cobblestone": ("cobblestone", "cobblestones"),
    "stones": ("stone", "stones"),
    "stone": ("stone", "stones"),
    "obsidians": ("obsidian", "obsidians"),
    "obsidian": ("obsidian", "obsidians"),
    "gravels": ("gravel", "gravels"),
    "gravel": ("gravel", "gravels"),
    "slime_balls": ("slimeballs", "slime_balls"),
    "slimeballs": ("slimeballs", "slime_balls"),
    "leathers": ("leather", "leathers"),
    "leather": ("leather", "leathers"),
    "strings": ("string", "strings"),
    "string": ("string", "strings"),
    "gunpowders": ("gunpowder", "gunpowders"),
    "gunpowder": ("gunpowder", "gunpowders"),
    "tools/shear": ("shears", "tools/shear"),
    "shears": ("shears", "tools/shear"),
}


class TargetConfig:
    def __init__(self, target: str) -> None:
        if target not in TARGETS:
            raise ValueError(f"Unsupported target {target!r}; expected one of {TARGETS}")
        self.target = target
        self.is_1192 = target == "forge-1.19.2"
        self.is_1201 = target == "forge-1.20.1"
        self.is_forge = self.is_1192 or self.is_1201
        self.is_1211 = target == "neoforge-1.21.1"
        self.is_26x = target in ("neoforge-26.1.2", "neoforge-26.2")

        self.recipe_dir = "recipes" if self.is_forge else "recipe"
        self.loot_dir = "loot_tables" if self.is_forge else "loot_table"
        self.tag_block_dir = "blocks" if self.is_forge else "block"
        self.tag_item_dir = "items" if self.is_forge else "item"
        self.tag_fluid_dir = "fluids" if self.is_forge else "fluid"
        self.common_ns = "forge" if self.is_forge else "c"
        self.biome_mod_dir = "forge/biome_modifier" if self.is_forge else "neoforge/biome_modifier"
        self.biome_mod_type = "forge:add_features" if self.is_forge else "neoforge:add_features"
        self.cond_key = "conditions" if self.is_forge else "neoforge:conditions"
        self.cond_not = "forge:not" if self.is_forge else "neoforge:not"
        self.cond_tag_empty = "forge:tag_empty" if self.is_forge else "neoforge:tag_empty"

    def common_tag_path(self, common_path: str) -> str:
        mapped = COMMON_TAG_RENAMES.get(common_path)
        if mapped is not None:
            return mapped[0] if self.is_forge else mapped[1]
        return common_path

    def tag(self, common_path: str) -> str:
        return f"#{self.common_ns}:{self.common_tag_path(common_path)}"

    def ingredient(self, spec: str) -> Any:
        """Convert 'ns:id' or '#ns:tag' into version-accurate crafting ingredient JSON."""
        is_tag = spec.startswith("#")
        raw = spec[1:] if is_tag else spec
        if self.is_26x:
            return f"#{raw}" if is_tag else raw
        return {"tag": raw} if is_tag else {"item": raw}

    def result(self, item_id: str, count: int = 1) -> Dict[str, Any]:
        if self.is_forge:
            return {"item": item_id, "count": count}
        return {"id": item_id, "count": count}

    def tag_not_empty_condition(self, tag_id: str) -> Dict[str, Any]:
        clean = tag_id[1:] if tag_id.startswith("#") else tag_id
        return {
            "type": self.cond_not,
            "value": {
                "type": self.cond_tag_empty,
                "tag": clean,
            },
        }

    def mod_loaded_condition(self, mod_id: str) -> Dict[str, Any]:
        return {
            "type": "forge:mod_loaded" if self.is_forge else "neoforge:mod_loaded",
            "modid": mod_id,
        }

    def config_flag_condition(self, flag: str) -> Dict[str, Any]:
        return {
            "type": f"{MOD_ID}:config_flag",
            "flag": flag,
        }


def write_json(path: Path, data: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# =============================================================================
# 1. ASSETS: BLOCKSTATES, BLOCK MODELS, ITEM MODELS, 26.x ITEM & EQUIPMENT DEFS
# =============================================================================

def h4_variants(model_off: str, model_on: Optional[str] = None) -> Dict[str, Any]:
    dirs = [("north", 0), ("east", 90), ("south", 180), ("west", 270)]
    out: Dict[str, Any] = {}
    if model_on is None:
        for d, rot in dirs:
            entry: Dict[str, Any] = {"model": model_off}
            if rot:
                entry["y"] = rot
            out[f"facing={d}"] = entry
    else:
        for active_val, model in [("false", model_off), ("true", model_on)]:
            for d, rot in dirs:
                entry = {"model": model}
                if rot:
                    entry["y"] = rot
                out[f"facing={d},active={active_val}"] = entry
    return {"variants": out}


def d6_variants(model_off: str, model_on: str) -> Dict[str, Any]:
    dirs = [
        ("north", 0, 0),
        ("east", 0, 90),
        ("south", 0, 180),
        ("west", 0, 270),
        ("up", 270, 0),
        ("down", 90, 0),
    ]
    out: Dict[str, Any] = {}
    for active_val, model in [("false", model_off), ("true", model_on)]:
        for d, rx, ry in dirs:
            entry: Dict[str, Any] = {"model": model}
            if rx:
                entry["x"] = rx
            if ry:
                entry["y"] = ry
            out[f"facing={d},active={active_val}"] = entry
    return {"variants": out}


def cube_model(up: str, down: str, north: str, south: str, east: str, west: str, particle: str) -> Dict[str, Any]:
    return {
        "parent": "minecraft:block/cube",
        "textures": {
            "up": up,
            "down": down,
            "north": north,
            "south": south,
            "east": east,
            "west": west,
            "particle": particle,
        },
    }


def tank_beams(part: Tuple[int, int, int], formed: bool) -> List[dict]:
    """Return only the inside faces of the twelve rails, clipped to this block.

    The existing skin supplies the outside. Trim the rails where three of them meet, so
    the collars are solid and no translucent glass, glare or graduations get duplicated.
    """
    size, width = (48, 5) if formed else (16, 3)
    # The baker pulls UVs slightly towards their centers. Let the outer rim overlap the
    # inner faces by 1/16 of a model pixel to seal hairline light leaks at grazing angles.
    width -= 1 / 16
    origin = [16 * v for v in part]
    normals = (("east", "west"), ("up", "down"), ("south", "north"))
    # Vanilla face-local (+u, +v) axes. Negative indices run from the far edge.
    axes = {"north": (-1, -2), "south": (1, -2), "west": (3, -2),
            "east": (-3, -2), "up": (1, 3), "down": (1, -3)}
    beams = []
    for run in range(3):
        a, b = (run + 1) % 3, (run + 2) % 3
        for outer_a in range(2):
            for outer_b in range(2):
                lo, hi = [width] * 3, [size - width] * 3
                for axis, high in ((a, outer_a), (b, outer_b)):
                    lo[axis] = size - width if high else 0
                    hi[axis] = lo[axis] + width
                lo = [max(l, o) for l, o in zip(lo, origin)]
                hi = [min(h, o + 16) for h, o in zip(hi, origin)]
                if any(l >= h for l, h in zip(lo, hi)):
                    continue

                def span(axis):
                    i = abs(axis) - 1
                    return (lo[i], hi[i]) if axis > 0 else (size - hi[i], size - lo[i])

                faces = {}
                for side in (normals[a][outer_a], normals[b][outer_b]):
                    (u0, u1), (v0, v1) = map(span, axes[side])
                    faces[side] = {"uv": [round(v * 16 / size, 6) for v in (u0, v0, u1, v1)],
                                   "texture": "#skin"}
                beams.append({"from": [l - o for l, o in zip(lo, origin)],
                              "to": [h - o for h, o in zip(hi, origin)], "faces": faces})
    return beams


def compressor_faces(faces: dict, x_mode: int, z_mode: int) -> dict:
    """Only the two horizontal faces of a bottom corner use the paired port atlases."""
    result = dict(faces)
    for side in ("north", "south", "west", "east"):
        if side not in faces:
            continue
        mode = x_mode if side in ("west", "east") else z_mode
        u, v = (mode % 2) * 8, (mode // 2) * 8
        atlas = "#left" if faces[side]["uv"][0] == 0 else "#right"
        result[side] = {**faces[side], "texture": atlas, "uv": [u, v, u + 8, v + 8]}
    return result


def generate_assets(out_root: Path, cfg: TargetConfig) -> int:
    count = 0
    assets = out_root / "assets" / MOD_ID

    def emit(rel: str, obj: Any) -> None:
        nonlocal count
        write_json(assets / rel, obj)
        count += 1

    # --- 1.1 Solar Panels (4) ---
    for sp in SOLAR_PANELS:
        emit(f"blockstates/{sp}.json", h4_variants(f"{MOD_ID}:block/{sp}"))
        emit(
            f"models/block/{sp}.json",
            cube_model(
                up=f"{MOD_ID}:block/{sp}_top",
                down=f"{MOD_ID}:block/{sp}_bottom",
                north=f"{MOD_ID}:block/{sp}_side",
                south=f"{MOD_ID}:block/{sp}_side",
                east=f"{MOD_ID}:block/{sp}_side",
                west=f"{MOD_ID}:block/{sp}_side",
                particle=f"{MOD_ID}:block/{sp}_side",
            ),
        )
        emit(f"models/item/{sp}.json", {"parent": f"{MOD_ID}:block/{sp}"})

    # --- 1.2 Quantum Generator ---
    emit("blockstates/quantum_generator.json", h4_variants(f"{MOD_ID}:block/quantum_generator", f"{MOD_ID}:block/quantum_generator_active"))
    emit("models/block/quantum_generator.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD_ID}:block/quantum_generator"}})
    emit("models/block/quantum_generator_active.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD_ID}:block/quantum_generator_active"}})
    emit("models/item/quantum_generator.json", {"parent": f"{MOD_ID}:block/quantum_generator"})

    # --- 1.3 Molecular Transformer (clean pedestal+pillars geometry for item & particle fallback; 3D BER animates in-world) ---
    emit("blockstates/molecular_transformer.json", h4_variants(f"{MOD_ID}:block/molecular_transformer", f"{MOD_ID}:block/molecular_transformer"))
    emit(
        "models/block/molecular_transformer.json",
        {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{MOD_ID}:block/molecular_transformer_particle",
                "frame": f"{MOD_ID}:block/molecular_transformer_particle",
                "core": f"{MOD_ID}:block/quantum_generator_active",
            },
            "elements": [
                {
                    "from": [1, 0, 1],
                    "to": [15, 3, 15],
                    "faces": {f: {"texture": "#frame"} for f in ("down", "up", "north", "south", "west", "east")},
                },
                {
                    "from": [2, 13, 2],
                    "to": [14, 16, 14],
                    "faces": {f: {"texture": "#frame"} for f in ("down", "up", "north", "south", "west", "east")},
                },
                {
                    "from": [2, 3, 2],
                    "to": [4, 13, 4],
                    "faces": {f: {"texture": "#frame"} for f in ("north", "south", "west", "east")},
                },
                {
                    "from": [12, 3, 2],
                    "to": [14, 13, 4],
                    "faces": {f: {"texture": "#frame"} for f in ("north", "south", "west", "east")},
                },
                {
                    "from": [7, 3, 12],
                    "to": [9, 13, 14],
                    "faces": {f: {"texture": "#frame"} for f in ("north", "south", "west", "east")},
                },
                {
                    "from": [5, 5, 5],
                    "to": [11, 11, 11],
                    "faces": {f: {"texture": "#core"} for f in ("down", "up", "north", "south", "west", "east")},
                },
            ],
        },
    )
    emit("models/item/molecular_transformer.json", {"parent": f"{MOD_ID}:block/molecular_transformer"})

    emit_conduits(emit, cfg.is_26x)

    for bid in FUSION:
        inert = bid in ("electromagnetic_frame", "fusion_casing")
        variants = {}
        for phase, suffix in enumerate(("",) if inert else ("", "_ignition", "_active", "_paused")):
            texture = f"{MOD_ID}:block/{bid}{suffix}"
            model = {"parent": "minecraft:block/cube_all", "textures": {"all": texture}}
            if bid == "fusion_casing" and not cfg.is_26x:
                model["render_type"] = "minecraft:translucent"
            emit(f"models/block/{bid}{suffix}.json", model)
            variants["" if inert else f"phase={phase}"] = {"model": texture}
        emit(f"blockstates/{bid}.json", {"variants": variants})
        emit(f"models/item/{bid}.json", {"parent": f"{MOD_ID}:block/{bid}"})

    # A shaft socket marks each KU input. The dual model rotates as a unit.
    for bid in DYNAMOS:
        model = f"{MOD_ID}:block/{bid}"
        states = d6_variants(model, model + "_active") if bid == DYNAMOS[0] else {
            "variants": {"active=false": {"model": model}, "active=true": {"model": model + "_active"}}
        }
        emit(f"blockstates/{bid}.json", states)
        for suffix in ("", "_active"):
            shaft = model + "_shaft" + suffix
            radial = model + "_vent" + suffix if bid == DYNAMOS[0] else shaft
            cap = shaft if bid == DYNAMOS[2] else model + "_vent" + suffix
            emit(f"models/block/{bid}{suffix}.json", cube_model(cap, cap, shaft, shaft, radial, radial, shaft))
        emit(f"models/item/{bid}.json", {"parent": model})

    # --- 1.4 Wind & Water Generators ---
    for bid in WIND_KINETIC_GENERATORS:
        emit(f"blockstates/{bid}.json", h4_variants(f"{MOD_ID}:block/{bid}", f"{MOD_ID}:block/{bid}_active"))
    for bid in WATER_KINETIC_GENERATORS:
        emit(f"blockstates/{bid}.json", d6_variants(f"{MOD_ID}:block/{bid}", f"{MOD_ID}:block/{bid}_active"))
    for bid in WIND_KINETIC_GENERATORS + WATER_KINETIC_GENERATORS:
        emit(
            f"models/block/{bid}.json",
            cube_model(
                up=f"{MOD_ID}:block/{bid}_top",
                down=f"{MOD_ID}:block/{bid}_bottom",
                north=f"{MOD_ID}:block/{bid}_front",
                south=f"{MOD_ID}:block/{bid}_back",
                east=f"{MOD_ID}:block/{bid}_side",
                west=f"{MOD_ID}:block/{bid}_side",
                particle=f"{MOD_ID}:block/{bid}_side",
            ),
        )
        emit(
            f"models/block/{bid}_active.json",
            cube_model(
                up=f"{MOD_ID}:block/{bid}_top",
                down=f"{MOD_ID}:block/{bid}_bottom",
                north=f"{MOD_ID}:block/{bid}_front_active",
                south=f"{MOD_ID}:block/{bid}_back",
                east=f"{MOD_ID}:block/{bid}_side",
                west=f"{MOD_ID}:block/{bid}_side",
                particle=f"{MOD_ID}:block/{bid}_side",
            ),
        )
        emit(f"models/item/{bid}.json", {"parent": f"{MOD_ID}:block/{bid}"})

    # --- 1.5 Giant Machines (5 unit blocks + per-kind casings, 4 corner ports, and front/core displays) ---
    for kind in GIANT_KINDS:
        unit_id = f"giant_{kind}_unit"
        emit(f"models/block/{unit_id}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD_ID}:block/{unit_id}"}})
        emit(
            f"models/block/giant_casing_{kind}.json",
            cube_model(
                up=f"{MOD_ID}:block/giant_casing_{kind}_top",
                down=f"{MOD_ID}:block/giant_casing_{kind}_bottom",
                north=f"{MOD_ID}:block/giant_casing_{kind}_side",
                south=f"{MOD_ID}:block/giant_casing_{kind}_side",
                east=f"{MOD_ID}:block/giant_casing_{kind}_side",
                west=f"{MOD_ID}:block/giant_casing_{kind}_side",
                particle=f"{MOD_ID}:block/giant_casing_{kind}_side",
            ),
        )
        for mode in ("full", "input", "output", "blocked"):
            emit(
                f"models/block/giant_port_{kind}_{mode}.json",
                cube_model(
                    up=f"{MOD_ID}:block/giant_casing_{kind}_top",
                    down=f"{MOD_ID}:block/giant_casing_{kind}_bottom",
                    north=f"{MOD_ID}:block/giant_port_{kind}_{mode}",
                    south=f"{MOD_ID}:block/giant_port_{kind}_{mode}",
                    east=f"{MOD_ID}:block/giant_port_{kind}_{mode}",
                    west=f"{MOD_ID}:block/giant_port_{kind}_{mode}",
                    particle=f"{MOD_ID}:block/giant_port_{kind}_{mode}",
                ),
            )
        emit(
            f"models/block/giant_core_{kind}.json",
            cube_model(
                up=f"{MOD_ID}:block/giant_casing_{kind}_top",
                down=f"{MOD_ID}:block/giant_casing_{kind}_bottom",
                north=f"{MOD_ID}:block/giant_core_front_{kind}",
                south=f"{MOD_ID}:block/giant_casing_{kind}_side",
                east=f"{MOD_ID}:block/giant_casing_{kind}_side",
                west=f"{MOD_ID}:block/giant_casing_{kind}_side",
                particle=f"{MOD_ID}:block/giant_casing_{kind}_side",
            ),
        )
        emit(
            f"models/block/giant_core_{kind}_active.json",
            cube_model(
                up=f"{MOD_ID}:block/giant_casing_{kind}_top",
                down=f"{MOD_ID}:block/giant_casing_{kind}_bottom",
                north=f"{MOD_ID}:block/giant_core_front_{kind}_active",
                south=f"{MOD_ID}:block/giant_casing_{kind}_side",
                east=f"{MOD_ID}:block/giant_casing_{kind}_side",
                west=f"{MOD_ID}:block/giant_casing_{kind}_side",
                particle=f"{MOD_ID}:block/giant_casing_{kind}_side",
            ),
        )
        # Complete state matrix for facing (H4) x formed x active x role x port_mode
        variants: Dict[str, Any] = {}
        for d, rot in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]:
            for formed in ("false", "true"):
                for active in ("false", "true"):
                    for role in ("unformed", "core", "corner", "front", "shell"):
                        for port_mode in ("full", "input", "output", "blocked"):
                            if formed == "false" or role == "unformed":
                                m = f"{MOD_ID}:block/{unit_id}"
                            elif role in ("front", "core"):
                                m = f"{MOD_ID}:block/giant_core_{kind}_active" if active == "true" else f"{MOD_ID}:block/giant_core_{kind}"
                            elif role == "corner":
                                m = f"{MOD_ID}:block/giant_port_{kind}_{port_mode}"
                            else:
                                m = f"{MOD_ID}:block/giant_casing_{kind}"
                            entry: Dict[str, Any] = {"model": m}
                            if rot and role in ("front", "core") and formed == "true":
                                entry["y"] = rot
                            variants[
                                f"facing={d},formed={formed},active={active},role={role},port_mode={port_mode}"
                            ] = entry
        emit(f"blockstates/{unit_id}.json", {"variants": variants})
        emit(f"models/item/{unit_id}.json", {"parent": f"{MOD_ID}:block/{unit_id}"})

    # --- 1.6 Gas & Bio Machines (5) ---
    for bid in GAS_BIO_MACHINES:
        emit(f"blockstates/{bid}.json", h4_variants(f"{MOD_ID}:block/{bid}", f"{MOD_ID}:block/{bid}_active"))
        emit(
            f"models/block/{bid}.json",
            cube_model(
                up=f"{MOD_ID}:block/{bid}_top",
                down=f"{MOD_ID}:block/{bid}_bottom",
                north=f"{MOD_ID}:block/{bid}_front",
                south=f"{MOD_ID}:block/{bid}_side",
                east=f"{MOD_ID}:block/{bid}_side",
                west=f"{MOD_ID}:block/{bid}_side",
                particle=f"{MOD_ID}:block/{bid}_side",
            ),
        )
        emit(
            f"models/block/{bid}_active.json",
            cube_model(
                up=f"{MOD_ID}:block/{bid}_top",
                down=f"{MOD_ID}:block/{bid}_bottom",
                north=f"{MOD_ID}:block/{bid}_front_active",
                south=f"{MOD_ID}:block/{bid}_side",
                east=f"{MOD_ID}:block/{bid}_side",
                west=f"{MOD_ID}:block/{bid}_side",
                particle=f"{MOD_ID}:block/{bid}_side",
            ),
        )
        emit(f"models/item/{bid}.json", {"parent": f"{MOD_ID}:block/{bid}"})

    # One continuous outer skin, including top and bottom. No internal glass planes.
    for name in STORAGE_BLOCKS:
        tank = name.startswith("giant_")
        layer = {"render_type": "minecraft:translucent"} if tank and not cfg.is_26x else {}
        texture = f"{MOD_ID}:block/{name}"
        if tank:
            outer = {side: {"texture": "#skin", "cullface": side}
                     for side in ("north", "south", "west", "east", "up", "down")}
            emit(f"models/block/{name}.json", {
                "parent": "minecraft:block/block", "textures": {"particle": texture, "skin": texture},
                "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": outer},
                             *tank_beams((0, 0, 0), False)], **layer,
            })
        else:
            emit(f"models/block/{name}.json", {
                "parent": "minecraft:block/cube_all", "textures": {"all": texture},
            })
        emit(f"models/item/{name}.json", {"parent": texture})
        variants = {"part=0": {"model": texture}}
        for i in range(27):
            x, y, z = i % 3, i // 9, i // 3 % 3
            faces = {}
            for side, outer, u, v in [
                ("north", z == 0, 2 - x, 2 - y), ("south", z == 2, x, 2 - y),
                ("west", x == 0, z, 2 - y), ("east", x == 2, 2 - z, 2 - y),
                ("up", y == 2, x, z), ("down", y == 0, x, 2 - z),
            ]:
                if outer:
                    faces[side] = {
                        "uv": [round(n * 16 / 3, 6) for n in (u, v, u + 1, v + 1)],
                        "texture": "#skin", "cullface": side,
                    }
            textures = {"particle": texture, "skin": texture + "_formed"}
            cube = {"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}
            if not tank and y == 0 and x != 1 and z != 1:
                textures.update(left=texture + "_left", right=texture + "_right")
                for xm in range(4):
                    for zm in range(4):
                        suffix = f"_{i+1}" + (f"_{xm}_{zm}" if xm or zm else "")
                        emit(f"models/block/{name}{suffix}.json", {
                            "textures": textures,
                            "elements": [{**cube, "faces": compressor_faces(faces, xm, zm)}],
                        })
                        variants[f"part={i+1},port_x={xm},port_z={zm}"] = {"model": texture + suffix}
                continue
            elements = [cube] if faces else []
            if tank:
                elements.extend(tank_beams((x, y, z), True))
            emit(f"models/block/{name}_{i+1}.json", {
                "textures": textures, "elements": elements, **layer,
            })
            variants[f"part={i+1}"] = {"model": f"{texture}_{i+1}"}
        emit(f"blockstates/{name}.json", {"variants": variants})

    # --- 1.7 Methane Ice Cluster ---
    emit("blockstates/methane_ice_cluster.json", {"variants": {"": {"model": f"{MOD_ID}:block/methane_ice_cluster"}}})
    methane_ice_model: Dict[str, Any] = {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": f"{MOD_ID}:block/methane_ice_cluster"},
    }
    if not cfg.is_26x:
        # MC 26.x infers ChunkSectionLayer.TRANSLUCENT directly from PNG alpha transparency.
        methane_ice_model["render_type"] = "minecraft:translucent"
    emit("models/block/methane_ice_cluster.json", methane_ice_model)
    emit("models/item/methane_ice_cluster.json", {"parent": f"{MOD_ID}:block/methane_ice_cluster"})

    # --- 1.8 Fluid Blocks (3) ---
    for fl in FLUID_BLOCKS:
        emit(f"blockstates/{fl}.json", {"variants": {"": {"model": f"{MOD_ID}:block/{fl}"}}})
        emit(
            f"models/block/{fl}.json",
            {"parent": "minecraft:block/block", "textures": {"particle": f"{MOD_ID}:block/fluid/{fl}_still"}},
        )

    # --- 1.9 Standalone Item Models (26) ---
    for item_id in STANDALONE_ITEMS:
        sprite = f"{MOD_ID}:item/{item_id}"
        layers = {"layer0": sprite}
        if item_id in BUCKETS:
            layers = {"layer0": "minecraft:item/bucket", "layer1": sprite}
        elif item_id in DYEABLE_HELMETS:
            layers["layer1"] = f"{sprite}_overlay"
        item_model = {"parent": "minecraft:item/generated", "textures": layers}
        if item_id in ("water_gas_bucket", "natural_gas_bucket"):
            item_model["display"] = INVERTED_BUCKET_DISPLAY
        emit(f"models/item/{item_id}.json", item_model)

    # --- 1.10 Armor Equipment JSONs (1.21.1+ & 26.x) ---
    if not cfg.is_forge:
        emit(
            "equipment/advanced_solar.json",
            {"layers": {"humanoid": [{"texture": f"{MOD_ID}:advanced_solar"}]}},
        )
        for tier in ("hybrid_solar", "ultimate_hybrid_solar"):
            emit(
                f"equipment/{tier}.json",
                {
                    "layers": {
                        "humanoid": [
                            {"texture": f"{MOD_ID}:{tier}", "dyeable": {"color_when_undyed": -1}},
                            {"texture": f"{MOD_ID}:{tier}_overlay"},
                        ]
                    }
                },
            )

    # --- 1.11 MC 1.21.4+ / 26.x Item Model Definitions (assets/ecera/items/*.json) ---
    if cfg.is_26x:
        for all_id in ALL_PLACEABLE_BLOCKS + STANDALONE_ITEMS:
            if all_id in DYEABLE_HELMETS:
                emit(
                    f"items/{all_id}.json",
                    {
                        "model": {
                            "type": "minecraft:model",
                            "model": f"{MOD_ID}:item/{all_id}",
                            "tints": [{"type": "minecraft:dye", "default": -1}],
                        }
                    },
                )
            else:
                emit(
                    f"items/{all_id}.json",
                    {"model": {"type": "minecraft:model", "model": f"{MOD_ID}:item/{all_id}"}},
                )

    return count


# =============================================================================
# 2. DATA: CRAFTING RECIPES + 22 MOLECULAR TRANSFORMER RECIPES
# =============================================================================

def shaped(
    cfg: TargetConfig,
    pattern: List[str],
    key: Dict[str, str],
    result_id: str,
    count: int = 1,
    conditions: Optional[List[Dict[str, Any]]] = None,
) -> Dict[str, Any]:
    doc: Dict[str, Any] = {
        "type": "minecraft:crafting_shaped",
        "pattern": pattern,
        "key": {k: cfg.ingredient(v) for k, v in key.items()},
        "result": cfg.result(result_id, count),
    }
    if conditions:
        doc[cfg.cond_key] = conditions
    return doc


def shapeless(
    cfg: TargetConfig,
    ingredients: List[str],
    result_id: str,
    count: int = 1,
    conditions: Optional[List[Dict[str, Any]]] = None,
) -> Dict[str, Any]:
    doc: Dict[str, Any] = {
        "type": "minecraft:crafting_shapeless",
        "ingredients": [cfg.ingredient(i) for i in ingredients],
        "result": cfg.result(result_id, count),
    }
    if conditions:
        doc[cfg.cond_key] = conditions
    return doc


def generate_crafting_recipes(out_root: Path, cfg: TargetConfig) -> int:
    rdir = out_root / "data" / MOD_ID / cfg.recipe_dir
    count = 0

    def emit(name: str, data: Dict[str, Any]) -> None:
        nonlocal count
        result = data["result"]["item" if cfg.is_forge else "id"]
        if result in IMAGINARY_IDS:
            data.setdefault(cfg.cond_key, []).append(cfg.config_flag_condition("imaginary_gameplay"))
        write_json(rdir / f"{name}.json", data)
        count += 1

    # --- Solar Crafting Ladder (12) ---
    emit("sunnarium_from_parts", shaped(
        cfg, ["PPP", "PPP", "PPP"], {"P": "ecera:sunnarium_part"}, "ecera:sunnarium",
    ))
    emit("sunnarium_alloy", shaped(
        cfg, ["AAA", "ASA", "AAA"], {"A": "mhera:alloy", "S": "ecera:sunnarium"}, "ecera:sunnarium_alloy",
    ))
    emit("irradiant_uranium", shaped(
        cfg, ["GGG", "GUG", "GGG"], {"G": cfg.tag("dusts/glowstone"), "U": cfg.tag("ingots/uranium")}, "ecera:irradiant_uranium",
    ))
    emit("enriched_sunnarium", shaped(
        cfg, ["UUU", "USU", "UUU"], {"U": "ecera:irradiant_uranium", "S": "ecera:sunnarium"}, "ecera:enriched_sunnarium",
    ))
    emit("enriched_sunnarium_alloy", shaped(
        cfg, [" A ", "ASA", " A "], {"A": "ecera:sunnarium_alloy", "S": "ecera:enriched_sunnarium"}, "ecera:enriched_sunnarium_alloy",
    ))
    emit("irradiant_glass_pane", shaped(
        cfg, ["GGG", "DUD", "GGG"],
        {"G": "mhera:reinforced_glass", "D": cfg.tag("dusts/glowstone"), "U": "ecera:irradiant_uranium"},
        "ecera:irradiant_glass_pane", 6,
    ))
    emit("iridium_iron_plate", shaped(
        cfg, ["III", "IRI", "III"], {"I": cfg.tag("plates/iron"), "R": cfg.tag("ingots/iridium")}, "ecera:iridium_iron_plate",
    ))
    emit("reinforced_iridium_iron_plate", shaped(
        cfg, ["ACA", "CPC", "ACA"],
        {"A": "mhera:alloy", "C": "mhera:carbon_plate", "P": "ecera:iridium_iron_plate"},
        "ecera:reinforced_iridium_iron_plate",
    ))
    emit("irradiant_reinforced_plate", shaped(
        cfg, ["RDR", "GPG", "RMR"],
        {
            "R": cfg.tag("dusts/redstone"),
            "D": "ecera:sunnarium_part",
            "G": cfg.tag("dusts/glowstone"),
            "P": "ecera:reinforced_iridium_iron_plate",
            "M": "mhera:industrial_diamond",
        },
        "ecera:irradiant_reinforced_plate",
    ))
    emit("mt_core", shaped(
        cfg, ["GNG", "G G", "GNG"],
        {"G": "ecera:irradiant_glass_pane", "N": "mhera:advanced_heat_vent"},
        "ecera:mt_core",
    ))
    emit("quantum_core", shaped(
        cfg, ["EAE", "ANA", "EAE"],
        {"E": "ecera:enriched_sunnarium_alloy", "A": "minecraft:ender_eye", "N": cfg.tag("nether_stars")},
        "ecera:quantum_core",
    ))
    emit("molecular_transformer", shaped(
        cfg, ["MFM", "CTC", "MFM"],
        {"M": "mhera:advanced_machine", "F": "mhera:ev_transformer", "C": cfg.tag("circuits/advanced"), "T": "ecera:mt_core"},
        "ecera:molecular_transformer",
        conditions=[cfg.config_flag_condition("molecular_transformer")],
    ))

    # --- High-Tier Solar Panels (NO recipe for creative-only quantum_generator!) ---
    emit("advanced_solar_panel", shaped(
        cfg, ["GGG", "ASA", "CMC"],
        {
            "G": "ecera:irradiant_glass_pane",
            "A": "mhera:alloy",
            "S": "mhera:solar_generator",
            "C": cfg.tag("circuits/advanced"),
            "M": "mhera:advanced_machine",
        },
        "ecera:advanced_solar_panel",
        conditions=[cfg.config_flag_condition("advanced_solar_panel")],
    ))
    emit("advanced_solar_panel_easy", shaped(
        cfg, ["GGG", "ASA", "CMC"],
        {
            "G": "mhera:reinforced_glass",
            "A": "mhera:alloy",
            "S": "mhera:solar_generator",
            "C": cfg.tag("circuits/basic"),
            "M": "mhera:machine",
        },
        "ecera:advanced_solar_panel",
        conditions=[cfg.config_flag_condition("advanced_solar_panel_easy")],
    ))
    emit("hybrid_solar_panel", shaped(
        cfg, ["CLC", "PAP", "EKE"],
        {
            "C": "mhera:carbon_plate",
            "L": cfg.tag("storage_blocks/lapis"),
            "P": "ecera:irradiant_reinforced_plate",
            "A": "ecera:advanced_solar_panel",
            "E": cfg.tag("circuits/advanced"),
            "K": "mhera:lapotron_crystal",
        },
        "ecera:hybrid_solar_panel",
        conditions=[cfg.config_flag_condition("hybrid_solar_panel")],
    ))
    emit("hybrid_solar_panel_normal", shaped(
        cfg, ["CLC", "SAS", "EIE"],
        {
            "C": "mhera:carbon_plate",
            "L": cfg.tag("storage_blocks/lapis"),
            "S": "ecera:sunnarium",
            "A": "ecera:advanced_solar_panel",
            "E": cfg.tag("circuits/advanced"),
            "I": "mhera:iridium",
        },
        "ecera:hybrid_solar_panel",
        conditions=[cfg.config_flag_condition("hybrid_solar_panel_normal")],
    ))
    emit("ultimate_hybrid_solar_panel", shaped(
        cfg, ["GCG", "SHS", "ECE"],
        {
            "G": cfg.tag("storage_blocks/lapis"),
            "C": "mhera:coal_chunk",
            "S": "ecera:enriched_sunnarium_alloy",
            "H": "ecera:hybrid_solar_panel",
            "E": cfg.tag("circuits/advanced"),
        },
        "ecera:ultimate_hybrid_solar_panel",
        conditions=[cfg.config_flag_condition("ultimate_hybrid_solar_panel")],
    ))
    emit("ultimate_hybrid_solar_panel_normal", shaped(
        cfg, ["GCG", "SHS", "ECE"],
        {
            "G": cfg.tag("storage_blocks/lapis"),
            "C": "mhera:coal_chunk",
            "S": "ecera:sunnarium_alloy",
            "H": "ecera:hybrid_solar_panel",
            "E": cfg.tag("circuits/advanced"),
        },
        "ecera:ultimate_hybrid_solar_panel",
        conditions=[cfg.config_flag_condition("ultimate_hybrid_solar_panel_normal")],
    ))
    emit("ultimate_hybrid_solar_panel_8x", shaped(
        cfg, ["HHH", "HCH", "HHH"],
        {"H": "ecera:hybrid_solar_panel", "C": cfg.tag("circuits/advanced")},
        "ecera:ultimate_hybrid_solar_panel",
        conditions=[cfg.config_flag_condition("ultimate_hybrid_solar_panel_any")],
    ))
    emit("hybrid_solar_panel_split", shapeless(
        cfg, ["ecera:ultimate_hybrid_solar_panel"], "ecera:hybrid_solar_panel", 8,
        conditions=[cfg.config_flag_condition("hybrid_solar_panel_any")],
    ))
    emit("quantum_solar_panel", shaped(
        cfg, ["UUU", "UQU", "UUU"],
        {"U": "ecera:ultimate_hybrid_solar_panel", "Q": "ecera:quantum_core"},
        "ecera:quantum_solar_panel",
        conditions=[cfg.config_flag_condition("quantum_solar_panel")],
    ))

    # --- Solar Helmets (3 + custom FE/dye-preserving upgrade from Hybrid -> Ultimate) ---
    emit("advanced_solar_helmet", shaped(
        cfg, [" S ", "CNC", "GGG"],
        {"S": "ecera:advanced_solar_panel", "C": cfg.tag("circuits/advanced"), "N": "mhera:nano_helmet", "G": "mhera:glass_fibre_cable"},
        "ecera:advanced_solar_helmet",
        conditions=[cfg.config_flag_condition("advanced_solar_helmet")],
    ))
    emit("hybrid_solar_helmet", shaped(
        cfg, [" S ", "CQC", "GGG"],
        {"S": "ecera:hybrid_solar_panel", "C": cfg.tag("circuits/advanced"), "Q": "mhera:quantum_helmet", "G": "mhera:glass_fibre_cable"},
        "ecera:hybrid_solar_helmet",
        conditions=[cfg.config_flag_condition("hybrid_solar_helmet")],
    ))
    emit("ultimate_hybrid_solar_helmet", shaped(
        cfg, [" S ", "CQC", "GGG"],
        {"S": "ecera:ultimate_hybrid_solar_panel", "C": cfg.tag("circuits/advanced"), "Q": "mhera:quantum_helmet", "G": "mhera:glass_fibre_cable"},
        "ecera:ultimate_hybrid_solar_helmet",
        conditions=[cfg.config_flag_condition("ultimate_hybrid_solar_helmet")],
    ))
    helmet_upgrade = shapeless(
        cfg, ["ecera:hybrid_solar_helmet", "ecera:ultimate_hybrid_solar_panel"],
        "ecera:ultimate_hybrid_solar_helmet",
        conditions=[cfg.config_flag_condition("ultimate_hybrid_solar_helmet")],
    )
    helmet_upgrade["type"] = f"{MOD_ID}:solar_helmet_upgrade"
    emit("ultimate_hybrid_solar_helmet_upgrade", helmet_upgrade)

    # The two mechanical entry paths converge at precision. Maglev incorporates the dynamo.
    for kind in ("wind", "water"):
        suffix = f"{kind}_kinetic_generator"
        base_id = f"mhera:{suffix}"
        emit(f"durable_{suffix}", shaped(
            cfg, [" I ", "RWR", " I "],
            {"I": cfg.tag("plates/iron"), "R": cfg.tag("rubbers"), "W": base_id},
            f"ecera:durable_{suffix}",
        ))
        emit(f"overclocked_{suffix}", shaped(
            cfg, [" M ", "RWR", " C "],
            {"M": "mhera:electric_motor", "R": cfg.tag("dusts/redstone"),
             "C": cfg.tag("circuits/basic"), "W": base_id},
            f"ecera:overclocked_{suffix}",
        ))
        for src_tier in ("durable", "overclocked"):
            emit(f"precision_{suffix}_from_{src_tier}", shaped(
                cfg, [" E ", "CWC", "A A"],
                {"E": cfg.tag("circuits/advanced"), "C": "mhera:carbon_plate",
                 "W": f"ecera:{src_tier}_{suffix}", "A": "mhera:alloy"},
                f"ecera:precision_{suffix}",
            ))
        emit(f"maglev_{suffix}", shaped(
            cfg, ["ILI", "SPS", "CGC"],
            {
                "I": "ecera:reinforced_iridium_iron_plate",
                "L": "mhera:lapotron_crystal",
                "S": "ecera:enriched_sunnarium_alloy",
                "P": f"ecera:precision_{suffix}",
                "C": cfg.tag("circuits/advanced"),
                "G": "mhera:kinetic_generator",
            },
            f"ecera:maglev_{suffix}",
        ))
        emit(f"quantum_{suffix}", shaped(
            cfg, ["MMM", "MQM", "MMM"],
            {"M": f"ecera:maglev_{suffix}", "Q": "ecera:quantum_core"},
            f"ecera:quantum_{suffix}",
        ))

    # A complete vessel uses one core, nine frame batches, ten glass batches and eight ports.
    emit("extreme_voltage_cable", shaped(cfg, ["CIC", "WWW", "CIC"], {
        "C": "mhera:carbon_plate", "I": "ecera:iridium_iron_plate", "W": "mhera:uhv_cable"},
        "ecera:extreme_voltage_cable", 3))
    emit("superconducting_cable", shaped(cfg, ["LIL", "WWW", "HIH"], {
        "L": "mhera:coil", "H": "mhera:heat_conductor", "I": "ecera:enriched_sunnarium_alloy",
        "W": "ecera:extreme_voltage_cable"}, "ecera:superconducting_cable", 3))
    emit("iridium_fluid_pipe", shaped(cfg, ["AIA", "PPP", "AIA"], {
        "A": "mhera:alloy", "I": "ecera:iridium_iron_plate", "P": "mhera:steel_fluid_pipe_large"},
        "ecera:iridium_fluid_pipe", 3))
    emit("reinforced_iridium_fluid_pipe", shaped(cfg, ["CIC", "PPP", "CIC"], {
        "C": "mhera:carbon_plate", "I": "ecera:reinforced_iridium_iron_plate", "P": "ecera:iridium_fluid_pipe"},
        "ecera:reinforced_iridium_fluid_pipe", 3))

    emit("fusion_core", shaped(cfg, ["IQI", "LGL", "IQI"], {
        "I": "ecera:reinforced_iridium_iron_plate", "Q": "ecera:quantum_core",
        "L": "mhera:lapotron_crystal", "G": "mhera:generator"}, "ecera:fusion_core"))
    emit("electromagnetic_frame", shaped(cfg, ["ICI", "WMW", "ICI"], {
        "I": "mhera:alloy", "C": "mhera:coil", "W": "mhera:glass_fibre_cable",
        "M": "mhera:magnetizer"}, "ecera:electromagnetic_frame", 4))
    emit("fusion_casing", shaped(cfg, ["GGG", "GIG", "GGG"], {
        "G": "mhera:reinforced_glass", "I": "ecera:iridium_iron_plate"}, "ecera:fusion_casing", 8))
    emit("fusion_control_hub", shaped(cfg, ["ICI", "UPU", "AMA"], {
        "I": "ecera:iridium_iron_plate", "C": cfg.tag("circuits/advanced"), "U": "mhera:uhv_cable",
        "P": "mhera:reactor_fluid_port", "M": "mhera:advanced_machine", "A": "mhera:alloy"},
        "ecera:fusion_control_hub"))
    emit("advanced_liquid_heat_exchanger", shaped(cfg, ["PHP", "HEH", "PCP"], {
        "P": "mhera:alloy", "H": "mhera:heat_conductor", "E": "mhera:liquid_heat_exchanger",
        "C": cfg.tag("circuits/advanced")}, "ecera:advanced_liquid_heat_exchanger"))
    emit("advanced_steam_kinetic_generator", shaped(cfg, ["PCP", "TGT", "PSP"], {
        "P": "mhera:carbon_plate", "C": cfg.tag("circuits/advanced"), "T": "mhera:steam_turbine",
        "G": "mhera:steam_kinetic_generator","S":"mhera:steel_shaft"},
        "ecera:advanced_steam_kinetic_generator"))

    # Each dynamo upgrades the preceding shaft converter and its output wiring.
    emit(DYNAMOS[0], shaped(
        cfg, [" C ", "WGW", "AHA"],
        {"C": cfg.tag("circuits/basic"), "W": "mhera:coil", "G": "mhera:kinetic_generator",
         "A": "mhera:alloy", "H": "mhera:triple_insulated_iron_cable"},
        "ecera:" + DYNAMOS[0],
    ))
    emit(DYNAMOS[1], shaped(
        cfg, ["PFP", "DCD", "IFI"],
        {"P": "mhera:carbon_plate", "F": "mhera:glass_fibre_cable", "D": "ecera:" + DYNAMOS[0],
         "C": cfg.tag("circuits/advanced"), "I": "ecera:iridium_iron_plate"},
        "ecera:" + DYNAMOS[1],
    ))
    emit(DYNAMOS[2], shaped(
        cfg, ["IUI", "GQG", "SUS"],
        {"I": "ecera:reinforced_iridium_iron_plate", "U": "mhera:uhv_cable", "G": "ecera:" + DYNAMOS[1],
         "Q": "ecera:quantum_core", "S": "ecera:enriched_sunnarium_alloy"},
        "ecera:" + DYNAMOS[2],
    ))

    # --- L2-2 Iridium Rotor & L2-3 Irradiant Uranium Fuel Rod ---
    emit("iridium_rotor", shaped(
        cfg, ["ISI", "SRS", "ISI"],
        {
            "I": cfg.tag("ingots/iridium"),
            "S": "ecera:sunnarium_alloy",
            "R": "mhera:carbon_rotor",
        },
        "ecera:iridium_rotor",
    ))
    emit("irradiant_uranium_rod", shaped(
        cfg, [" S ", " U ", " F "],
        {
            "S": "ecera:sunnarium_part",
            "U": "ecera:irradiant_uranium",
            "F": "mhera:fuel_rod",
        },
        "ecera:irradiant_uranium_rod",
    ))

    # --- Giant Machines (Mid-tier Megastructure Component + 5 Giant Machine Units) ---
    emit("megastructure_component", shaped(
        cfg, ["CAC", "EME", "GAG"],
        {
            "C": "mhera:carbon_plate",
            "A": "mhera:alloy",
            "E": cfg.tag("circuits/basic"),
            "M": "mhera:machine",
            "G": "mhera:reinforced_glass",
        },
        "ecera:megastructure_component", 2,
    ))
    emit("energy_hub_component", shaped(
        cfg, ["ACA", "WSW", "MMM"],
        {"A": "mhera:carbon_plate", "C": cfg.tag("circuits/advanced"),
         "W": "mhera:uhv_cable", "S": "mhera:uhv_storage", "M": "ecera:megastructure_component"},
        "ecera:energy_hub_component", 3,
    ))
    emit("item_compression_frame", shaped(
        cfg, [" C ", "UMU", " E "],
        {"C": "mhera:carbon_plate", "U": "ecera:irradiant_uranium",
         "M": "ecera:megastructure_component", "E": cfg.tag("circuits/basic")},
        "ecera:item_compression_frame",
    ))
    for source in TANK_SOURCES:
        emit(f"giant_{source}", shapeless(
            cfg, [f"mhera:{source}", "ecera:megastructure_component"], f"ecera:giant_{source}",
        ))

    giant_sources = [
        ("macerator", "mhera:macerator"),
        ("compressor", "mhera:compressor"),
        ("recycler", "mhera:recycler"),
        ("extractor", "mhera:extractor"),
        ("ore_washer", "mhera:ore_washing_plant"),
        ("fluid_recycler", "mhera:fluid_recycler"),
    ]
    for kind, src_machine in giant_sources:
        emit(f"giant_{kind}_unit", shapeless(
            cfg, [src_machine, "ecera:megastructure_component"], f"ecera:giant_{kind}_unit",
        ))

    # --- Water Gas / PV Power Upgrade / Gas Furnace / Gas Generator / Culture Incubator / Organic Fermenter ---
    emit("water_gas_machine", shaped(
        cfg, ["ISI", "UMU", "EIE"],
        {
            "I": cfg.tag("plates/iron"),
            "S": "mhera:solar_generator",
            "U": "mhera:fluid_cell",
            "M": "mhera:machine",
            "E": cfg.tag("circuits/basic"),
        },
        "ecera:water_gas_machine",
    ))
    emit("pv_power_upgrade", shaped(
        cfg, ["TST", "CEC", "TCT"],
        {
            "T": cfg.tag("plates/tin"),
            "S": "mhera:solar_generator",
            "C": "mhera:insulated_copper_cable",
            "E": cfg.tag("circuits/basic"),
        },
        "ecera:pv_power_upgrade",
    ))
    emit("gas_furnace", shaped(
        cfg, ["IFI", "UMU", "IEI"],
        {
            "I": cfg.tag("plates/iron"),
            "F": "mhera:iron_furnace",
            "U": "mhera:fluid_cell",
            "M": "mhera:machine",
            "E": cfg.tag("circuits/basic"),
        },
        "ecera:gas_furnace",
    ))
    emit("gas_generator", shaped(
        cfg, ["CGC", "UMU", "EOE"],
        {
            "C": "mhera:insulated_copper_cable",
            "G": "mhera:generator",
            "U": "mhera:fluid_cell",
            "M": "mhera:machine",
            "E": cfg.tag("circuits/basic"),
            "O": "mhera:electric_motor",
        },
        "ecera:gas_generator",
    ))
    emit("culture_incubator", shaped(
        cfg, ["GGG", "UMU", "CEC"],
        {
            "G": cfg.tag("glass_blocks"),
            "U": "mhera:fluid_cell",
            "M": "mhera:machine",
            "C": cfg.tag("plates/copper"),
            "E": cfg.tag("circuits/basic"),
        },
        "ecera:culture_incubator",
    ))
    emit("organic_fermenter", shaped(
        cfg, ["RFR", "UMU", "ECE"],
        {
            "R": "mhera:reinforced_glass",
            "F": "mhera:fermenter",
            "U": "mhera:fluid_cell",
            "M": "mhera:machine",
            "E": cfg.tag("circuits/basic"),
            "C": cfg.tag("plates/copper"),
        },
        "ecera:organic_fermenter",
    ))

    return count


def generate_mt_recipes(out_root: Path, cfg: TargetConfig) -> int:
    """Emit all 27 canonical Molecular Transformer JSON recipes."""
    mt_dir = out_root / "data" / MOD_ID / cfg.recipe_dir / "molecular_transformer"
    # Tuple: (name, input_spec, input_count, output_spec_or_tag, output_count, fe_cost, required_tags, required_mods)
    mt_entries: List[Tuple[str, str, int, str, int, int, List[str], List[str]]] = [
        # 16 unconditional vanilla + Machinera + Ecolera entries
        ("wither_skull_to_nether_star", "minecraft:wither_skeleton_skull", 1, "minecraft:nether_star", 1, 1_000_000_000, [], []),
        ("iron_to_iridium_ore", cfg.tag("ingots/iron"), 1, "mhera:iridium_ore", 1, 36_000_000, [], []),
        ("netherrack_to_gunpowder", cfg.tag("netherracks"), 1, "minecraft:gunpowder", 2, 280_000, [], []),
        ("sand_to_gravel", cfg.tag("sands"), 1, "minecraft:gravel", 1, 200_000, [], []),
        ("dirt_to_clay", "minecraft:dirt", 1, "minecraft:clay", 1, 200_000, [], []),
        ("charcoal_to_coal", "minecraft:charcoal", 1, "minecraft:coal", 1, 240_000, [], []),
        ("glowstone_dust_to_sunnarium_part", cfg.tag("dusts/glowstone"), 1, "ecera:sunnarium_part", 1, 4_000_000, [], []),
        ("glowstone_to_sunnarium", "minecraft:glowstone", 1, "ecera:sunnarium", 1, 36_000_000, [], []),
        ("yellow_wool_to_glowstone", "minecraft:yellow_wool", 1, "minecraft:glowstone", 1, 2_000_000, [], []),
        ("blue_wool_to_lapis_block", "minecraft:blue_wool", 1, "minecraft:lapis_block", 1, 2_000_000, [], []),
        ("red_wool_to_redstone_block", "minecraft:red_wool", 1, "minecraft:redstone_block", 1, 2_000_000, [], []),
        ("coal_to_industrial_diamond", "minecraft:coal", 1, "mhera:industrial_diamond", 1, 36_000_000, [], []),
        ("industrial_diamond_to_diamond", "mhera:industrial_diamond", 1, "minecraft:diamond", 1, 4_000_000, [], []),
        # Vanilla adventure drop conversion channels (L0-10)
        ("prismarine_crystals_to_sunnarium_part", "minecraft:prismarine_crystals", 1, "ecera:sunnarium_part", 1, 2_400_000, [], []),
        ("echo_shard_to_iridium_ore", "minecraft:echo_shard", 1, "mhera:iridium_ore", 1, 18_000_000, [], []),
        ("shulker_shell_to_iridium_ore", "minecraft:shulker_shell", 1, "mhera:iridium_ore", 1, 18_000_000, [], []),
        # 2 optional Advera (avera) synergy entries (L0-10)
        ("energium_dust_to_divine_crystal_dust", "mhera:energium_dust", 1, "avera:divine_crystal_dust", 2, 10_000_000, [], ["avera"]),
        ("divine_crystal_dust_to_sunnarium_part", "avera:divine_crystal_dust", 2, "ecera:sunnarium_part", 2, 6_000_000, [], ["avera"]),
        # 9 conditional external-mod tag-aware entries
        ("lapis_to_sapphire", cfg.tag("gems/lapis"), 1, cfg.tag("gems/sapphire"), 1, 20_000_000, [cfg.tag("gems/sapphire")], []),
        ("redstone_to_ruby", cfg.tag("dusts/redstone"), 1, cfg.tag("gems/ruby"), 1, 20_000_000, [cfg.tag("gems/ruby")], []),
        ("titanium_dust_to_chrome_dust", cfg.tag("dusts/titanium"), 1, cfg.tag("dusts/chrome"), 1, 2_000_000, [cfg.tag("dusts/titanium"), cfg.tag("dusts/chrome")], []),
        ("titanium_ingot_to_chrome_ingot", cfg.tag("ingots/titanium"), 1, cfg.tag("ingots/chrome"), 1, 2_000_000, [cfg.tag("ingots/titanium"), cfg.tag("ingots/chrome")], []),
        ("quartz_to_certus_quartz", cfg.tag("gems/quartz"), 1, cfg.tag("gems/certus_quartz"), 1, 2_000_000, [cfg.tag("gems/certus_quartz")], []),
        ("copper_to_nickel", cfg.tag("ingots/copper"), 1, cfg.tag("ingots/nickel"), 1, 1_200_000, [cfg.tag("ingots/nickel")], []),
        ("tin_to_silver", cfg.tag("ingots/tin"), 1, cfg.tag("ingots/silver"), 1, 2_000_000, [cfg.tag("ingots/tin"), cfg.tag("ingots/silver")], []),
        ("silver_to_gold", cfg.tag("ingots/silver"), 1, "minecraft:gold_ingot", 1, 2_000_000, [cfg.tag("ingots/silver")], []),
        ("gold_to_platinum", cfg.tag("ingots/gold"), 1, cfg.tag("ingots/platinum"), 1, 36_000_000, [cfg.tag("ingots/platinum")], []),
    ]

    for name, inp, in_cnt, out_spec, out_cnt, energy, req_tags, req_mods in mt_entries:
        in_obj = {"tag": inp[1:]} if inp.startswith("#") else {"item": inp}
        if out_spec.startswith("#"):
            out_obj: Dict[str, Any] = {"tag": out_spec[1:], "count": out_cnt}
        else:
            out_obj = cfg.result(out_spec, out_cnt)
        doc: Dict[str, Any] = {
            "type": f"{MOD_ID}:molecular_transformer",
            "input": in_obj,
            "input_count": in_cnt,
            "output": out_obj,
            "fe_cost": energy,
        }
        conditions: List[Dict[str, Any]] = []
        for mod_id in req_mods:
            conditions.append(cfg.mod_loaded_condition(mod_id))
        for t in req_tags:
            conditions.append(cfg.tag_not_empty_condition(t))
        if conditions:
            doc[cfg.cond_key] = conditions
        write_json(mt_dir / f"{name}.json", doc)

    return len(mt_entries)


def generate_gas_process_recipes(out_root: Path, cfg: TargetConfig) -> int:
    """Emit Ecolera data-driven Gas/Bio processing recipes (L0-12 exact-item overrides)."""
    gas_dir = out_root / "data" / MOD_ID / "ecera_gas_recipes"
    # Note: phantom_membrane and slime_ball are intentionally NOT added to #ecera:culture_nutrients
    # so they resolve exclusively via exact-item precedence with bespoke yields.
    entries: List[Tuple[str, Dict[str, Any]]] = [
        (
            "culture_incubator_phantom_membrane",
            {
                "id": f"{MOD_ID}:culture_incubator_phantom_membrane",
                "machine": "culture_incubator",
                "input_item": "minecraft:phantom_membrane",
                "input_count": 1,
                "input_fluid": "minecraft:water",
                "input_fluid_mb": 1000,
                "output_fluid": f"{MOD_ID}:culture_medium",
                "output_fluid_mb": 1500,
                "fe_cost": 800,
                "ticks": 100,
            },
        ),
        (
            "culture_incubator_slime_ball",
            {
                "id": f"{MOD_ID}:culture_incubator_slime_ball",
                "machine": "culture_incubator",
                "input_item": "minecraft:slime_ball",
                "input_count": 2,
                "input_fluid": "minecraft:water",
                "input_fluid_mb": 1000,
                "output_fluid": f"{MOD_ID}:culture_medium",
                "output_fluid_mb": 1250,
                "fe_cost": 800,
                "ticks": 100,
            },
        ),
        (
            "organic_fermenter_phantom_membrane",
            {
                "id": f"{MOD_ID}:organic_fermenter_phantom_membrane",
                "machine": "organic_fermenter",
                "input_item": "minecraft:phantom_membrane",
                "input_count": 1,
                "input_fluid": f"{MOD_ID}:culture_medium",
                "input_fluid_mb": 50,
                "output_fluid": "mhera:biogas",
                "output_fluid_mb": 240,
                "fe_cost": 800,
                "ticks": 100,
            },
        ),
        (
            "organic_fermenter_slime_ball",
            {
                "id": f"{MOD_ID}:organic_fermenter_slime_ball",
                "machine": "organic_fermenter",
                "input_item": "minecraft:slime_ball",
                "input_count": 1,
                "input_fluid": f"{MOD_ID}:culture_medium",
                "input_fluid_mb": 50,
                "output_fluid": "mhera:biogas",
                "output_fluid_mb": 150,
                "fe_cost": 800,
                "ticks": 100,
            },
        ),
    ]
    for stem, doc in entries:
        write_json(gas_dir / f"{stem}.json", doc)
    return len(entries)


def generate_chemical_reaction_recipes(out_root: Path, cfg: TargetConfig) -> int:
    """Emit all 15 Ecolera Chemical Reaction Pool datapack JSON recipes."""
    chem_dir = out_root / "data" / MOD_ID / "chemical_reaction"

    def item_in(spec: str, count: int) -> Dict[str, Any]:
        if spec.startswith("#"):
            return {"tag": spec[1:], "count": count}
        return {"item": spec, "count": count}

    def item_out(item_id: str, count: int) -> Dict[str, Any]:
        return {"item": item_id, "count": count}

    def fluid_io(fluid_id: str, amount: int) -> Dict[str, Any]:
        return {"fluid": fluid_id, "amount": amount}

    # Tuple: (stem, fluid_inputs, item_inputs, fluid_outputs, item_outputs, duration, fe_per_tick, heat_tier)
    entries: List[Tuple[str, List[Dict[str, Any]], List[Dict[str, Any]], List[Dict[str, Any]], List[Dict[str, Any]], int, int, str]] = [
        # Group A: Water Gas + Hydrogen (same-input branching, Heated Low)
        (
            "sabatier_methanation",
            [fluid_io("ecera:water_gas", 1000), fluid_io("mhera:hydrogen", 500)],
            [],
            [fluid_io("ecera:natural_gas", 950), fluid_io("mhera:distilled_water", 300)],
            [],
            100,
            32,
            "low",
        ),
        (
            "fischer_tropsch_creosote",
            [fluid_io("ecera:water_gas", 1000), fluid_io("mhera:hydrogen", 500)],
            [],
            [fluid_io("mhera:creosote", 800), fluid_io("mhera:hot_water", 300)],
            [],
            100,
            32,
            "low",
        ),
        # Group B: Natural Gas + Steam (same-input branching, carbon-conserving)
        (
            "steam_methane_reforming",
            [fluid_io("ecera:natural_gas", 1000), fluid_io("mhera:steam", 1500)],
            [],
            [fluid_io("ecera:water_gas", 750), fluid_io("mhera:hydrogen", 1400)],
            [],
            100,
            32,
            "low",
        ),
        (
            "methane_pyrolysis_carbon",
            [fluid_io("ecera:natural_gas", 1000), fluid_io("mhera:steam", 1500)],
            [],
            [fluid_io("mhera:hydrogen", 1000), fluid_io("mhera:hot_water", 500)],
            [item_out("mhera:coal_dust", 1)],
            80,
            32,
            "medium",
        ),
        # Group C: Methane Ice + Water (same-input branching)
        (
            "methane_ice_dissociation",
            [fluid_io("minecraft:water", 250)],
            [item_in("ecera:methane_ice_cluster", 3)],
            [fluid_io("ecera:natural_gas", 1000)],
            [item_out("minecraft:snowball", 2)],
            80,
            32,
            "none",
        ),
        (
            "methane_ice_cryo_freeze",
            [fluid_io("minecraft:water", 250)],
            [item_in("ecera:methane_ice_cluster", 3)],
            [fluid_io("ecera:natural_gas", 400)],
            [item_out("minecraft:packed_ice", 2)],
            80,
            32,
            "none",
        ),
        # Clean Gas & Bio-Industry Loops
        (
            "water_gas_shift_ccus",
            [fluid_io("ecera:water_gas", 400), fluid_io("mhera:steam", 400)],
            [item_in("mhera:ashes", 1)],
            [fluid_io("mhera:hydrogen", 500), fluid_io("mhera:distilled_water", 200)],
            [item_out("mhera:fertilizer", 1)],
            120,
            32,
            "low",
        ),
        (
            "compound_culture_medium",
            [fluid_io("minecraft:water", 500), fluid_io("mhera:biomass", 250)],
            [
                item_in("minecraft:bone_meal", 2),
                item_in("minecraft:sugar", 2),
                item_in("minecraft:rotten_flesh", 2),
            ],
            [fluid_io("ecera:culture_medium", 1000)],
            [item_out("mhera:fertilizer", 2)],
            140,
            32,
            "none",
        ),
        (
            "anaerobic_biomass_digestion",
            [fluid_io("ecera:culture_medium", 250), fluid_io("minecraft:water", 250)],
            [item_in("mhera:bio_chaff", 2), item_in("mhera:plant_ball", 1)],
            [fluid_io("mhera:biogas", 750), fluid_io("ecera:culture_medium", 100)],
            [item_out("mhera:fertilizer", 2)],
            140,
            32,
            "none",
        ),
        (
            "methane_ice_coolant",
            [fluid_io("mhera:distilled_water", 1000)],
            [item_in("ecera:methane_ice_cluster", 1), item_in(cfg.tag("dusts/lapis"), 4)],
            [fluid_io("mhera:coolant", 1000), fluid_io("ecera:natural_gas", 250)],
            [],
            100,
            32,
            "none",
        ),
        # Mid/Late Wet-Chemistry Solar & Bioleaching
        (
            "wet_irradiant_uranium",
            [fluid_io("mhera:heavy_water", 200), fluid_io("mhera:coolant", 200)],
            [
                item_in(cfg.tag("ingots/uranium"), 1),
                item_in(cfg.tag("dusts/glowstone"), 4),
                item_in(cfg.tag("dusts/lapis"), 1),
            ],
            [fluid_io("mhera:hot_water", 200)],
            [item_out("ecera:irradiant_uranium", 1)],
            160,
            64,
            "medium",
        ),
        (
            "integrated_syngas_biorefinery",
            [
                fluid_io("ecera:water_gas", 400),
                fluid_io("ecera:culture_medium", 200),
                fluid_io("mhera:steam", 200),
            ],
            [item_in("mhera:bio_chaff", 2), item_in("mhera:ashes", 1)],
            [
                fluid_io("ecera:natural_gas", 300),
                fluid_io("mhera:biogas", 250),
                fluid_io("mhera:distilled_water", 200),
            ],
            [item_out("mhera:fertilizer", 2)],
            180,
            64,
            "none",
        ),
        (
            "wet_irradiant_glass_coating",
            [
                fluid_io("mhera:distilled_water", 500),
                fluid_io("ecera:natural_gas", 250),
                fluid_io("mhera:coolant", 250),
            ],
            [
                item_in("mhera:reinforced_glass", 6),
                item_in(cfg.tag("dusts/glowstone"), 2),
                item_in("ecera:irradiant_uranium", 1),
            ],
            [fluid_io("mhera:hot_water", 500), fluid_io("mhera:steam", 250)],
            [item_out("ecera:irradiant_glass_pane", 8)],
            160,
            64,
            "high",
        ),
        (
            "wet_irradiant_reinforced_plate",
            [fluid_io("mhera:coolant", 500), fluid_io("ecera:natural_gas", 250)],
            [
                item_in("ecera:reinforced_iridium_iron_plate", 1),
                item_in("ecera:sunnarium_part", 1),
                item_in(cfg.tag("dusts/redstone"), 2),
                item_in(cfg.tag("dusts/glowstone"), 1),
                item_in("mhera:industrial_diamond", 1),
            ],
            [fluid_io("mhera:hot_water", 250)],
            [item_out("ecera:irradiant_reinforced_plate", 1), item_out("mhera:slag", 1)],
            200,
            64,
            "high",
        ),
        (
            "bioleaching_slag_recovery",
            [fluid_io("ecera:culture_medium", 500), fluid_io("mhera:oxygen", 200)],
            [
                item_in("mhera:slag", 2),
                item_in("mhera:stone_dust", 2),
                item_in(cfg.tag("gravels"), 2),
                item_in("minecraft:bone_meal", 1),
                item_in(cfg.tag("dusts/sulfur"), 1),
            ],
            [fluid_io("minecraft:water", 300)],
            [
                item_out("mhera:small_iron_dust", 2),
                item_out("mhera:small_copper_dust", 2),
                item_out("mhera:small_tin_dust", 2),
                item_out("mhera:small_lead_dust", 1),
                item_out("mhera:small_lithium_dust", 1),
                item_out("mhera:fertilizer", 2),
            ],
            200,
            64,
            "none",
        ),
    ]

    for stem, fluid_in, item_in_list, fluid_out, item_out_list, duration, fe_per_tick, heat_tier in entries:
        doc: Dict[str, Any] = {
            "fluid_inputs": fluid_in,
            "item_inputs": item_in_list,
            "fluid_outputs": fluid_out,
            "item_outputs": item_out_list,
            "duration": duration,
            "fe_per_tick": fe_per_tick,
        }
        if heat_tier and heat_tier != "none":
            doc["heat_tier"] = heat_tier
        write_json(chem_dir / f"{stem}.json", doc)

    return len(entries)


# =============================================================================
# 3. LOOT TABLES, TAGS & WORLDGEN
# =============================================================================

def generate_loot_tables(out_root: Path, cfg: TargetConfig) -> int:
    ldir = out_root / "data" / MOD_ID / cfg.loot_dir / "blocks"
    count = 0
    for bid in ALL_PLACEABLE_BLOCKS:
        # All placeable blocks (including methane_ice_cluster: drops itself with zero fortune bonus!)
        doc = {
            "type": "minecraft:block",
            "pools": [
                {
                    "rolls": 1,
                    "conditions": [{"condition": "minecraft:survives_explosion"}],
                    "entries": [{"type": "minecraft:item", "name": f"{MOD_ID}:{bid}"}],
                }
            ],
        }
        if f"{MOD_ID}:{bid}" in IMAGINARY_IDS:
            doc["pools"][0]["conditions"].append({"condition": "ecera:imaginary_gameplay"})
        write_json(ldir / f"{bid}.json", doc)
        count += 1
    return count


def generate_tags(out_root: Path, cfg: TargetConfig) -> int:
    count = 0

    def emit_tag(ns: str, kind_dir: str, name: str, values: List[Any]) -> None:
        nonlocal count
        write_json(
            out_root / "data" / ns / "tags" / kind_dir / f"{name}.json",
            {"replace": False, "values": values},
        )
        count += 1

    # Minecraft block mining tags
    emit_tag("minecraft", cfg.tag_block_dir, "mineable/pickaxe", [f"{MOD_ID}:{b}" for b in ALL_PLACEABLE_BLOCKS])
    iron_tier_blocks = (
        ["methane_ice_cluster"]
        + SOLAR_PANELS
        + ["molecular_transformer"]
        + WIND_KINETIC_GENERATORS
        + WATER_KINETIC_GENERATORS
        + DYNAMOS
        + FUSION
        + list(CONDUITS)
        + GIANT_UNIT_BLOCKS
        + STORAGE_BLOCKS
    )
    emit_tag("minecraft", cfg.tag_block_dir, "needs_iron_tool", [f"{MOD_ID}:{b}" for b in iron_tier_blocks])

    # Vanilla 1.21+ armor, enchantable, and dyeable item tags (absent on Forge 1.19.2 / 1.20.1)
    if not cfg.is_forge:
        emit_tag("minecraft", cfg.tag_item_dir, "dyeable", [f"{MOD_ID}:{h}" for h in sorted(DYEABLE_HELMETS)])
        emit_tag("minecraft", cfg.tag_item_dir, "head_armor", [f"{MOD_ID}:{h}" for h in SOLAR_HELMETS])
        emit_tag("minecraft", cfg.tag_item_dir, "enchantable/armor", [f"{MOD_ID}:{h}" for h in SOLAR_HELMETS])
        emit_tag("minecraft", cfg.tag_item_dir, "enchantable/head_armor", [f"{MOD_ID}:{h}" for h in SOLAR_HELMETS])
        emit_tag("minecraft", cfg.tag_item_dir, "enchantable/equippable", [f"{MOD_ID}:{h}" for h in SOLAR_HELMETS])

    # Common armor tags + parent (c: for 1.21.1/26.x, forge: for 1.19.2)
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "armors/helmets", [f"{MOD_ID}:{h}" for h in SOLAR_HELMETS])
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "armors", [f"#{cfg.common_ns}:armors/helmets"])

    # Common ingot tags + parent (Machinera (mhera) 2.0.1 publishes ingots/uranium natively)
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "ingots/iridium", [f"{MOD_ID}:iridium_ingot"])
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "ingots", [f"#{cfg.common_ns}:ingots/iridium"])

    # Common plate tags + parent (irradiant_glass_pane intentionally omitted from glass_panes)
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "plates/iridium_iron", [f"{MOD_ID}:iridium_iron_plate"])
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "plates/reinforced_iridium_iron", [f"{MOD_ID}:reinforced_iridium_iron_plate"])
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "plates/irradiant_reinforced", [f"{MOD_ID}:irradiant_reinforced_plate"])
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "plates", [
        f"#{cfg.common_ns}:plates/iridium_iron",
        f"#{cfg.common_ns}:plates/reinforced_iridium_iron",
        f"#{cfg.common_ns}:plates/irradiant_reinforced",
    ])

    # Common fluid bucket tags + parent
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "buckets/water_gas", [f"{MOD_ID}:water_gas_bucket"])
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "buckets/natural_gas", [f"{MOD_ID}:natural_gas_bucket"])
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "buckets/culture_medium", [f"{MOD_ID}:culture_medium_bucket"])
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "buckets", [
        f"#{cfg.common_ns}:buckets/water_gas",
        f"#{cfg.common_ns}:buckets/natural_gas",
        f"#{cfg.common_ns}:buckets/culture_medium",
    ])

    # Relocation protection for 3x3x3 multiblock units and molecular transformer
    emit_tag(
        cfg.common_ns,
        cfg.tag_block_dir,
        "relocation_not_supported",
        [f"{MOD_ID}:{b}" for b in GIANT_UNIT_BLOCKS + STORAGE_BLOCKS + ["molecular_transformer"]],
    )

    # Specific methane_ice ore tag (intentionally NOT registered in parent ores to keep no-fortune/no-doubling rules)
    emit_tag(cfg.common_ns, cfg.tag_block_dir, "ores/methane_ice", [f"{MOD_ID}:methane_ice_cluster"])
    emit_tag(cfg.common_ns, cfg.tag_item_dir, "ores/methane_ice", [f"{MOD_ID}:methane_ice_cluster"])

    # Common fluid tags
    emit_tag(cfg.common_ns, cfg.tag_fluid_dir, "water_gas", [f"{MOD_ID}:water_gas", f"{MOD_ID}:flowing_water_gas"])
    emit_tag(cfg.common_ns, cfg.tag_fluid_dir, "natural_gas", [f"{MOD_ID}:natural_gas", f"{MOD_ID}:flowing_natural_gas"])
    emit_tag(cfg.common_ns, cfg.tag_fluid_dir, "culture_medium", [f"{MOD_ID}:culture_medium", f"{MOD_ID}:flowing_culture_medium"])
    emit_tag(cfg.common_ns, cfg.tag_fluid_dir, "biogas", [
        {"id": "mhera:biogas", "required": False},
        {"id": "mhera:flowing_biogas", "required": False},
    ])
    emit_tag(cfg.common_ns, cfg.tag_fluid_dir, "hydrogen", [
        {"id": "mhera:hydrogen", "required": False},
        {"id": "mhera:flowing_hydrogen", "required": False},
    ])
    if not cfg.is_forge:
        emit_tag(cfg.common_ns, cfg.tag_fluid_dir, "gaseous", [
            f"#{cfg.common_ns}:water_gas",
            f"#{cfg.common_ns}:natural_gas",
            {"id": f"#{cfg.common_ns}:biogas", "required": False},
            {"id": f"#{cfg.common_ns}:hydrogen", "required": False},
        ])

    # Ecolera unified gas_fuel fluid tag (Water Gas + Natural Gas + Biogas + Hydrogen via common fluid tags)
    emit_tag(MOD_ID, cfg.tag_fluid_dir, "gas_fuel", [
        f"#{cfg.common_ns}:water_gas",
        f"#{cfg.common_ns}:natural_gas",
        {"id": f"#{cfg.common_ns}:biogas", "required": False},
        {"id": f"#{cfg.common_ns}:hydrogen", "required": False},
    ])

    # Ecolera Culture Incubator nutrients item tag
    emit_tag(MOD_ID, cfg.tag_item_dir, "culture_nutrients", [
        "minecraft:bone_meal",
        "minecraft:rotten_flesh",
        {"id": f"#{cfg.common_ns}:fertilizers", "required": False},
        {"id": "mhera:fertilizer", "required": False},
    ])

    # Biome tag for seafloor Methane Ice Cluster worldgen
    emit_tag(MOD_ID, "worldgen/biome", "has_methane_ice_cluster", [
        "minecraft:deep_ocean",
        "minecraft:deep_lukewarm_ocean",
        "minecraft:deep_cold_ocean",
        "minecraft:deep_frozen_ocean",
        "minecraft:frozen_ocean",
    ])

    return count


def generate_worldgen(out_root: Path, cfg: TargetConfig) -> int:
    data_mod = out_root / "data" / MOD_ID

    # ConfiguredFeature: 3-7 block seafloor crystalline cluster replacing ocean seafloor sediments & shallow stone
    configured = {
        "type": "minecraft:ore",
        "config": {
            "size": 6,
            "discard_chance_on_air_exposure": 0.0,
            "targets": [
                {
                    "target": {"predicate_type": "minecraft:block_match", "block": "minecraft:gravel"},
                    "state": {"Name": f"{MOD_ID}:methane_ice_cluster"},
                },
                {
                    "target": {"predicate_type": "minecraft:block_match", "block": "minecraft:sand"},
                    "state": {"Name": f"{MOD_ID}:methane_ice_cluster"},
                },
                {
                    "target": {"predicate_type": "minecraft:block_match", "block": "minecraft:dirt"},
                    "state": {"Name": f"{MOD_ID}:methane_ice_cluster"},
                },
                {
                    "target": {"predicate_type": "minecraft:block_match", "block": "minecraft:clay"},
                    "state": {"Name": f"{MOD_ID}:methane_ice_cluster"},
                },
                {
                    "target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"},
                    "state": {"Name": f"{MOD_ID}:methane_ice_cluster"},
                },
            ],
        },
    }
    write_json(data_mod / "worldgen" / "configured_feature" / "methane_ice_cluster.json", configured)

    # PlacedFeature: spawns directly along the seafloor & shallow benthic sediment under deep/frozen oceans
    placed = {
        "feature": f"{MOD_ID}:methane_ice_cluster",
        "placement": [
            {"type": "minecraft:count", "count": 7},
            {"type": "minecraft:in_square"},
            {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
            {"type": "minecraft:biome"},
        ],
    }
    write_json(data_mod / "worldgen" / "placed_feature" / "methane_ice_cluster.json", placed)

    # BiomeModifier: deep ocean variants + frozen ocean
    biome_mod = {
        "type": cfg.biome_mod_type,
        "biomes": f"#{MOD_ID}:has_methane_ice_cluster",
        "features": f"{MOD_ID}:methane_ice_cluster",
        "step": "underground_ores",
    }
    write_json(data_mod / cfg.biome_mod_dir / "add_methane_ice_cluster.json", biome_mod)

    return 3


def generate_advancements(target: str, write) -> int:
    """Emit the native energy tree. Separate criteria retain progress between visits."""
    cfg = TargetConfig(target)
    forge = cfg.is_forge
    directory = "advancements" if forge else "advancement"
    background = ("minecraft:gui/advancements/backgrounds/husbandry" if target.startswith("neoforge-26.")
                  else "minecraft:textures/gui/advancements/backgrounds/husbandry.png")
    emitted = set()

    def inventory(*items):
        predicate = {"items": [f"{MOD_ID}:{item}" for item in items]}
        return {"trigger": "minecraft:inventory_changed", "conditions": {"items": [predicate]}}

    def placed(block):
        block_id = f"{MOD_ID}:{block}"
        conditions = ({"block": block_id} if target == "forge-1.19.2" else
                      {"location": [{"condition": "minecraft:block_state_property", "block": block_id}]})
        return {"trigger": "minecraft:placed_block", "conditions": conditions}

    def add(name, parent, icon, frame="task", **criteria):
        if name in emitted or (parent is not None and parent not in emitted):
            raise ValueError(f"Invalid advancement or parent: {name} -> {parent}")
        emitted.add(name)
        key = f"advancements.{MOD_ID}.energy.{name}"
        display = {
            "icon": {"item" if forge else "id": f"{MOD_ID}:{icon}"},
            "title": {"translate": key + ".title"},
            "description": {"translate": key + ".description"},
            "frame": frame, "show_toast": parent is not None,
            "announce_to_chat": frame == "challenge", "hidden": False,
        }
        if not criteria:
            criteria = {"acquired": inventory(icon)}
        data = {"display": display, "criteria": criteria, "requirements": [[c] for c in criteria]}
        if parent:
            data["parent"] = f"{MOD_ID}:energy/{parent}"
            data["rewards"] = {"experience": {"task": 5, "goal": 15, "challenge": 35}[frame]}
        else:
            display["background"] = background
        if f"{MOD_ID}:{icon}" in IMAGINARY_IDS:
            data[cfg.cond_key] = [cfg.config_flag_condition("imaginary_gameplay")]
        write(f"{directory}/energy/{name}", data)

    # The creative-only Quantum Generator is deliberately outside the survival tree.
    equipment = [item for item in ALL_PLACEABLE_BLOCKS + STANDALONE_ITEMS if item != "quantum_generator"]
    add("root", None, "advanced_solar_panel", equipment=inventory(*equipment))
    add("solar", "root", "advanced_solar_panel", panel=placed("advanced_solar_panel"))
    add("hybrid", "solar", "hybrid_solar_panel", "goal",
        panel=inventory("hybrid_solar_panel", "ultimate_hybrid_solar_panel"))
    add("quantum", "hybrid", "quantum_solar_panel", "challenge", panel=placed("quantum_solar_panel"))
    add("helmet", "solar", "advanced_solar_helmet", helmet=inventory(*SOLAR_HELMETS))
    add("transformer", "root", "molecular_transformer", "goal", machine=placed("molecular_transformer"))
    add("sunnarium", "transformer", "sunnarium")
    add("kinetic", "root", "durable_wind_kinetic_generator",
        wind=inventory(*WIND_KINETIC_GENERATORS), water=inventory(*WATER_KINETIC_GENERATORS))
    add("precision", "kinetic", "iridium_rotor", "goal",
        wind=placed("precision_wind_kinetic_generator"), water=placed("precision_water_kinetic_generator"))
    add("gas", "root", "water_gas_machine", machine=placed("water_gas_machine"))
    add("generator", "gas", "gas_generator", "goal", furnace=placed("gas_furnace"), generator=placed("gas_generator"))
    add("methane", "gas", "methane_ice_cluster")
    add("natural_gas", "methane", "natural_gas_cell", gas=inventory("natural_gas_cell", "natural_gas_bucket"))
    add("fermentation", "gas", "organic_fermenter", "goal",
        incubator=placed("culture_incubator"), fermenter=placed("organic_fermenter"))
    add("component", "root", "megastructure_component")
    add("fusion", "component", "fusion_core", "challenge")
    opened = {"trigger": "minecraft:impossible"}
    add("factory", "component", "giant_macerator_unit", "goal", opened=opened)
    add("storage", "component", "giant_tank", "challenge", compressor=opened, tank=opened)
    return len(emitted)


def generate_target(target: str, output_dir: Path) -> Dict[str, int]:
    cfg = TargetConfig(target)
    for sub in ("assets", "data"):
        stale = output_dir / sub
        if stale.exists():
            shutil.rmtree(stale)
    output_dir.mkdir(parents=True, exist_ok=True)
    return {
        "assets_json": generate_assets(output_dir, cfg),
        "advancements": generate_advancements(
            target, lambda path, value: write_json(output_dir / "data" / MOD_ID / (path + ".json"), value)
        ),
        "crafting_recipes": generate_crafting_recipes(output_dir, cfg),
        "mt_recipes": generate_mt_recipes(output_dir, cfg),
        "gas_process_recipes": generate_gas_process_recipes(output_dir, cfg),
        "chemical_reaction_recipes": generate_chemical_reaction_recipes(output_dir, cfg),
        "loot_tables": generate_loot_tables(output_dir, cfg),
        "tags": generate_tags(output_dir, cfg),
        "worldgen": generate_worldgen(output_dir, cfg),
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate Ecolera multi-version resource & data JSONs.")
    parser.add_argument("--target", choices=TARGETS, default=None, help="Target platform version (omit to generate all 5 targets)")
    parser.add_argument("--output", type=Path, default=Path("/tmp/ecera-data-check"), help="Output resource/data root directory")
    args = parser.parse_args()

    if args.target is None:
        for t in TARGETS:
            out_dir = args.output / t
            stats = generate_target(t, out_dir)
            total = sum(stats.values())
            print(f"[{t}] Generated {total} JSON files into {out_dir}: {stats}")
    else:
        stats = generate_target(args.target, args.output)
        total = sum(stats.values())
        print(f"[{args.target}] Generated {total} JSON files into {args.output}: {stats}")


if __name__ == "__main__":
    main()
