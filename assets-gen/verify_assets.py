#!/usr/bin/env python3
"""Comprehensive asset, localization, GUI coordinate, and 5-target data pack verifier for Ecolera."""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import sys
import zipfile
from collections import Counter
from pathlib import Path
from typing import Any, Dict, List, Set

from PIL import Image

from conduit_models import CONDUITS, SIDES
from generate_data import (
    ALL_PLACEABLE_BLOCKS,
    BUCKETS,
    DYEABLE_HELMETS,
    DYNAMOS,
    FUSION,
    FLUID_BLOCKS,
    IMAGINARY_IDS,
    GIANT_KINDS,
    GIANT_UNIT_BLOCKS,
    KINETIC_TIERS,
    STORAGE_BLOCKS,
    TANK_SOURCES,
    SOLAR_HELMETS,
    STANDALONE_ITEMS,
    TARGETS,
    TargetConfig,
    generate_target,
)

REPO_ROOT = Path(__file__).resolve().parent.parent
ASSETS_ROOT = REPO_ROOT / "assets" / "ecera"
TEX_ROOT = ASSETS_ROOT / "textures"
LANG_ROOT = ASSETS_ROOT / "lang"
GUI_COORDS_PATH = Path(__file__).resolve().parent / "gui_coordinates.json"
def read_mhera_version() -> str:
    props = REPO_ROOT / "gradle.properties"
    if props.exists():
        for raw in props.read_text(encoding="utf-8").splitlines():
            line = raw.strip()
            if line.startswith("mhera_version="):
                return line.split("=", 1)[1].strip()
    return "4.1.0"


def resolve_mhera_libs_dir(version: str) -> Path:
    jar_name = f"mhera-neoforge-1.21.1-{version}.jar"
    candidates: List[Path] = []
    env_dir = os.environ.get("ECERA_MHERA_LIBS_DIR")
    if env_dir:
        candidates.append(Path(env_dir))
    candidates.extend([REPO_ROOT / ".mhera-libs", REPO_ROOT.parent / ".mhera-libs"])
    for candidate in candidates:
        if (candidate / jar_name).is_file():
            return candidate
    return candidates[0]


MHERA_VERSION = read_mhera_version()
MHERA_LIBS_DIR = resolve_mhera_libs_dir(MHERA_VERSION)
MHERA_REF_JAR = MHERA_LIBS_DIR / f"mhera-neoforge-1.21.1-{MHERA_VERSION}.jar"

FORBIDDEN_HARDCODED_RECIPE_ITEMS = {
    "mhera:iron_plate",
    "mhera:copper_plate",
    "mhera:tin_plate",
    "mhera:steel_plate",
    "mhera:rubber",
    "mhera:circuit",
    "mhera:advanced_circuit",
    "minecraft:glass",
    "minecraft:glowstone_dust",
    "minecraft:redstone",
    "minecraft:lapis_block",
    "minecraft:nether_star",
}

PATH_RE = re.compile(r"^[a-z0-9/._-]+$")


class Verifier:
    def __init__(self) -> None:
        self.errors: List[str] = []
        self.stats: Dict[str, Any] = {}

    def fail(self, msg: str) -> None:
        self.errors.append(msg)

    def load_mhera_known_ids(self) -> Set[str]:
        """Load verified Machinera item/block IDs from read-only local JAR if present."""
        if not MHERA_REF_JAR.exists():
            return set()
        with zipfile.ZipFile(MHERA_REF_JAR) as z:
            lang = json.loads(z.read("assets/mhera/lang/en_us.json"))
        ids = set()
        for k in lang:
            if k.startswith(("item.mhera.", "block.mhera.")):
                parts = k.split(".")
                if len(parts) == 3:
                    ids.add(f"mhera:{parts[2]}")
        return ids

    def verify_textures(self) -> None:
        pngs = sorted(TEX_ROOT.rglob("*.png"))
        mcmetas = sorted(TEX_ROOT.rglob("*.mcmeta"))
        self.stats["png_count"] = len(pngs)
        self.stats["mcmeta_count"] = len(mcmetas)

        if not pngs:
            self.fail("No PNG files found under assets/ecera/textures/")
            return

        helmet_sizes = {}
        for item in SOLAR_HELMETS:
            tier = item.removesuffix("_helmet")
            for suffix in (("", "_overlay") if item in DYEABLE_HELMETS else ("",)):
                armor = f"models/armor/{tier}_layer_1{suffix}.png"
                equipment = f"entity/equipment/humanoid/{tier}{suffix}.png"
                helmet_sizes[f"item/{item}{suffix}.png"] = (16, 16)
                helmet_sizes[armor] = helmet_sizes[equipment] = (128, 64)
                classic, modern = TEX_ROOT / armor, TEX_ROOT / equipment
                if classic.is_file() and modern.is_file() and classic.read_bytes() != modern.read_bytes():
                    self.fail(f"Helmet layers differ: {armor} and {equipment}")

        for p in pngs:
            rel = p.relative_to(TEX_ROOT).as_posix()
            if not PATH_RE.match(rel):
                self.fail(f"Invalid uppercase/illegal texture path: {rel}")
            try:
                with Image.open(p) as im:
                    im.load()
                    if im.mode != "RGBA":
                        self.fail(f"Texture not RGBA ({im.mode}): {rel}")
                    w, h = im.size
                    if w <= 0 or h <= 0:
                        self.fail(f"Invalid dimensions {w}x{h}: {rel}")
                    if rel.startswith("gui/") and not rel.startswith("gui/icons/"):
                        if (w, h) != (256, 256):
                            self.fail(f"GUI PNG must be 256x256, got {w}x{h}: {rel}")
                    if rel in helmet_sizes:
                        if im.size != helmet_sizes[rel]:
                            self.fail(f"Helmet texture {rel} must be {helmet_sizes[rel]}, got {im.size}")
                        elif not im.getbbox():
                            self.fail(f"Empty helmet layer: {rel}")
                        elif w == 128:
                            # Only the six 16x16 faces of the head may contain pixels.
                            mask = im.getchannel("A")
                            mask.paste(0, (16, 0, 48, 16))
                            mask.paste(0, (0, 16, 64, 32))
                            if mask.getbbox():
                                self.fail(f"Pixels outside the helmet UV: {rel}")
                    elif rel.startswith("models/armor/") or rel.startswith("entity/equipment/humanoid/"):
                        if (w, h) != (64, 32):
                            self.fail(f"Armor texture must be 64x32, got {w}x{h}: {rel}")
                    mcmeta = Path(str(p) + ".mcmeta")
                    if mcmeta.exists():
                        meta = json.loads(mcmeta.read_text(encoding="utf-8"))
                        if "animation" not in meta:
                            self.fail(f"Invalid .mcmeta (missing animation): {rel}.mcmeta")
                        if h % w != 0 or h < w:
                            self.fail(f"Animated strip {rel} has invalid frame height {w}x{h}")
            except Exception as exc:
                self.fail(f"Corrupt PNG {rel}: {exc}")

        # Verify critical explicitly named textures exist
        must_exist = [
            "block/quantum_solar_panel_top.png",
            "block/quantum_solar_panel_top.png.mcmeta",
            "block/quantum_generator.png",
            "block/quantum_generator_active.png",
            "block/molecular_transformer_particle.png",
            "entity/molecular_transformer.png",
            "entity/plasma.png",
            "entity/particles.png",
            *helmet_sizes,
            "item/pv_power_upgrade.png",
            "item/iridium_rotor.png",
            "item/iridium_rotor_model.png",
            "item/irradiant_uranium_rod.png",
            "block/methane_ice_cluster.png",
            "block/methane_ice_cluster.png.mcmeta",
            "block/fluid/water_gas_still.png",
            "block/fluid/water_gas_flow.png",
            "block/fluid/natural_gas_still.png",
            "block/fluid/natural_gas_flow.png",
            "block/fluid/culture_medium_still.png",
            "block/fluid/culture_medium_flow.png",
            "gui/solar_panel.png",
            "gui/quantum_generator.png",
            "gui/molecular_transformer.png",
            "gui/kinetic_generator.png",
            "gui/kinetic_rotors.png",
            "gui/shaft_dynamo.png",
            "gui/shaft_rotors.png",
            "gui/steam_turbine.png",
            "gui/fusion_plant.png",
            "effect/fusion_beam.png",
            "gui/giant_machine.png",
            "gui/giant_fluid_recycler.png",
            "gui/item_storage.png",
            "gui/storage_ports.png",
            "gui/energy_hub.png",
            "block/energy_hub_component.png",
            "block/energy_hub_component_formed.png",
            "block/energy_hub_component_left.png",
            "block/energy_hub_component_right.png",
            "block/item_compression_frame_left.png",
            "block/item_compression_frame_right.png",
            "gui/giant_tank.png",
            "gui/water_gas_machine.png",
            "gui/gas_furnace.png",
            "gui/gas_generator.png",
            "gui/culture_incubator.png",
            "gui/organic_fermenter.png",
            "gui/icons/port_access_gear.png",
            "gui/icons/auto_spread.png",
        ]
        for kind in GIANT_KINDS:
            must_exist.extend([
                f"block/giant_{kind}_unit.png",
                f"block/giant_casing_{kind}_top.png",
                f"block/giant_casing_{kind}_side.png",
                f"block/giant_casing_{kind}_bottom.png",
                f"block/giant_core_front_{kind}.png",
                f"block/giant_core_front_{kind}_active.png",
                f"block/giant_core_front_{kind}_active.png.mcmeta",
                f"block/giant_port_{kind}_full.png",
                f"block/giant_port_{kind}_input.png",
                f"block/giant_port_{kind}_output.png",
                f"block/giant_port_{kind}_blocked.png",
            ])
        for rel in must_exist:
            if not (TEX_ROOT / rel).exists():
                self.fail(f"Required texture/mcmeta missing: assets/ecera/textures/{rel}")

    def verify_gui_coordinates(self) -> None:
        if not GUI_COORDS_PATH.exists():
            self.fail(f"Missing GUI coordinates manifest: {GUI_COORDS_PATH}")
            return
        coords = json.loads(GUI_COORDS_PATH.read_text(encoding="utf-8"))
        self.stats["gui_count"] = len([k for k in coords if k != "icons"])
        self.verify_kinetic_panels(coords)
        if coords.get("fusion_plant", {}).get("burn") != [[211,169+14*i,30,12] for i in range(5)]:
            self.fail("Fusion burn selectors must match all five FusionScreen click regions")
        for name, spec in coords.items():
            if name == "icons":
                continue
            px0, py0, pw, ph = spec["panel"]
            if px0 < 0 or py0 < 0 or px0 + pw > 256 or py0 + ph > 256:
                self.fail(f"GUI {name} panel {spec['panel']} exceeds 256x256")
            for sname, rect in spec.get("sprites", {}).items():
                sx, sy, sw, sh = rect
                if sx < 0 or sy < 0 or sx + sw > 256 or sy + sh > 256:
                    self.fail(f"GUI {name} sprite {sname} {rect} exceeds 256x256")
                # Ensure sprite does not collide with main panel
                overlap_x = sx < px0 + pw and sx + sw > px0
                overlap_y = sy < py0 + ph and sy + sh > py0
                if overlap_x and overlap_y:
                    self.fail(f"GUI {name} sprite {sname} {rect} overlaps panel {spec['panel']}")

    def verify_kinetic_panels(self, coords: dict) -> None:
        rotor = coords.get("kinetic_generator", {})
        dynamo = coords.get("shaft_dynamo", {})
        turbine = coords.get("steam_turbine", {})
        if (rotor.get("rotor_slot", {}).get("item") != [94, 50] or
                rotor.get("player_inventory") != {"top_left_item": [28, 136], "hotbar_item": [28, 194]}):
            self.fail("Rotor slot and inventory must match both AdvancedKineticMenu implementations")
        if dynamo.get("inventory") != [34, 148] or dynamo.get("hotbar_y") != 206:
            self.fail("Shaft inventory does not match DynamoMenu")
        if dynamo.get("ports") != [[11 + 70 * (i % 3), 78 + 17 * (i // 3), 68, 15] for i in range(6)]:
            self.fail("The six shaft readouts must match DynamoScreen")
        if turbine.get("inventory") != [45, 160] or turbine.get("hotbar_y") != 218:
            self.fail("Steam turbine inventory must match FusionMenu")
        if turbine.get("tanks") != [[12, 25, 68, 78], [170, 25, 68, 78]]:
            self.fail("Steam and condensate tanks must match the FusionScreen click targets")
        for panel_name, inv_x, inv_y, hot_y in (
            ("kinetic_generator", 28, 136, 194),
            ("shaft_dynamo", 34, 148, 206),
            ("steam_turbine", 45, 160, 218),
        ):
            with Image.open(ASSETS_ROOT / "textures" / "gui" / f"{panel_name}.png") as panel:
                for row_y in (inv_y, hot_y):
                    if panel.getpixel((inv_x - 1, row_y - 1))[:3] != (36, 44, 54):
                        self.fail(f"{panel_name}.png slot frame misaligned at ({inv_x}, {row_y})")
        sheets = [("kinetic_rotors", 72, top, 42, 4) for top in (0, 84)]
        sheets.append(("kinetic_rotors", 0, 168, 44, 5))
        sheets.extend(("shaft_rotors", 0, 48 + 28 * i, 28, 7) for i in range(3))
        for name, u, v, size, columns in sheets:
            with Image.open(ASSETS_ROOT / "textures" / "gui" / (name + ".png")) as atlas:
                frames = set()
                for i in range(7):
                    x, y = u + size * (i % columns), v + size * (i // columns)
                    frame = atlas.crop((x, y, x + size, y + size))
                    if not frame.getbbox() or frame.tobytes() in frames:
                        self.fail(f"Missing or repeated frame {i} in {name} at {x}, {y}")
                    frames.add(frame.tobytes())

    def verify_lang(self) -> None:
        en_p = LANG_ROOT / "en_us.json"
        zh_p = LANG_ROOT / "zh_cn.json"
        if not en_p.exists() or not zh_p.exists():
            self.fail("Missing en_us.json or zh_cn.json")
            return
        en = json.loads(en_p.read_text(encoding="utf-8"))
        zh = json.loads(zh_p.read_text(encoding="utf-8"))
        en_keys, zh_keys = set(en.keys()), set(zh.keys())
        for table in (en, zh):
            for key, unit in (("available", "KU/t"), ("generation", "FE/t"), ("output", "KU/t"), ("rated", "KU/t")):
                if "%s " + unit not in table.get("gui.ecera.kinetic." + key, ""):
                    self.fail(f"Incorrect power unit in kinetic {key}")
        self.stats["lang_keys_en"] = len(en_keys)
        self.stats["lang_keys_zh"] = len(zh_keys)

        for k in sorted(en_keys - zh_keys):
            self.fail(f"Lang key missing in zh_cn.json: {k}")
        for k in sorted(zh_keys - en_keys):
            self.fail(f"Lang key missing in en_us.json: {k}")
        for lang_name, table in [("en_us", en), ("zh_cn", zh)]:
            for k, v in table.items():
                if not isinstance(v, str) or not v.strip():
                    self.fail(f"Empty/non-string lang value in {lang_name}: {k}")

        if zh.get("tooltip.ecera.fusion_core") != "无数人类的梦想与愿望" or zh.get(
            "advancements.ecera.energy.fusion.title"
        ) != "向梦进发":
            self.fail("Missing fusion core dedication or challenge title")
        if zh.get("tooltip.ecera.superconducting_cable") != "万千工作者奋斗的目标":
            self.fail("Missing superconducting cable dedication")
        for name in [*FUSION, *CONDUITS]:
            if not (ASSETS_ROOT / "era_wiki" / "entries" / "zh_cn" / f"{name}.json").is_file():
                self.fail(f"Missing fusion handbook entry: {name}")

        # Verify 100% coverage of all blocks, items, fluids
        for b in ALL_PLACEABLE_BLOCKS + FLUID_BLOCKS:
            if f"block.ecera.{b}" not in en:
                self.fail(f"Missing block translation key: block.ecera.{b}")
        for tier in KINETIC_TIERS:
            for key in (f"gui.ecera.kinetic.tier.{tier}", f"tooltip.ecera.kinetic.{tier}"):
                if key not in en:
                    self.fail(f"Missing kinetic tier translation: {key}")
            for kind in ("wind", "water"):
                name = f"{tier}_{kind}_kinetic_generator"
                if f"container.ecera.{name}" not in en:
                    self.fail(f"Missing turbine screen title: {name}")
                if not (ASSETS_ROOT / "era_wiki" / "entries" / "en_us" / f"{name}.json").is_file():
                    self.fail(f"Missing turbine handbook entry: {name}")
        for it in STANDALONE_ITEMS:
            if f"item.ecera.{it}" not in en:
                self.fail(f"Missing item translation key: item.ecera.{it}")
        for fl in FLUID_BLOCKS:
            if f"fluid_type.ecera.{fl}" not in en:
                self.fail(f"Missing fluid_type translation key: fluid_type.ecera.{fl}")
        if en.get("item.ecera.enriched_sunnarium_alloy") != "Enriched Sunnarium Alloy":
            self.fail("item.ecera.enriched_sunnarium_alloy must be 'Enriched Sunnarium Alloy'")

    def verify_target_pack(self, target: str, out_dir: Path, mhera_ids: Set[str]) -> Dict[str, int]:
        cfg = TargetConfig(target)
        stats = generate_target(target, out_dir)
        assets_dir = out_dir / "assets" / "ecera"
        data_dir = out_dir / "data" / "ecera"

        all_jsons = sorted(out_dir.rglob("*.json"))
        for jp in all_jsons:
            rel = jp.relative_to(out_dir).as_posix()
            if not PATH_RE.match(rel):
                self.fail(f"[{target}] Invalid JSON path: {rel}")
            try:
                json.loads(jp.read_text(encoding="utf-8"))
            except Exception as exc:
                self.fail(f"[{target}] Invalid JSON {rel}: {exc}")

        # 1. Check all blockstates reference existing block models
        for bs in sorted((assets_dir / "blockstates").glob("*.json")):
            doc = json.loads(bs.read_text(encoding="utf-8"))
            variants_dict = doc.get("variants", {})
            if bs.stem.startswith("giant_") and bs.stem.endswith("_unit"):
                if not any("role=front" in k for k in variants_dict):
                    self.fail(f"[{target}] Giant blockstate {bs.name} missing role=front variants")
            for state_key, entry in variants_dict.items():
                entries = entry if isinstance(entry, list) else [entry]
                for e in entries:
                    m = e.get("model", "")
                    if m.startswith("ecera:"):
                        mpath = assets_dir / "models" / f"{m.split(':', 1)[1]}.json"
                        if not mpath.exists():
                            self.fail(f"[{target}] Blockstate {bs.name} ({state_key}) references missing model {m}")

        for name, (diameter, pipe) in CONDUITS.items():
            spec = json.loads((assets_dir / f"blockstates/{name}.json").read_text(encoding="utf-8"))
            parts = spec.get("multipart", [])
            conditions = Counter(tuple(part["when"].items()) for part in parts)
            if conditions != Counter(((side, flag),) for side in SIDES for flag in ("true", "false")):
                self.fail(f"[{target}] {name} needs one open arm and one closed face per side")
            for part in parts:
                model = assets_dir / "models" / (part["apply"]["model"].split(":")[1] + ".json")
                if not model.is_file():
                    self.fail(f"[{target}] Missing conduit model {model}")
                    continue
                doc = json.loads(model.read_text(encoding="utf-8"))
                shape = doc["elements"][0]
                side, flag = next(iter(part["when"].items()))
                lo = (16 - diameter) // 2
                start, end = [lo] * 3, [16 - lo] * 3
                if flag == "true":
                    axis, positive = divmod(SIDES.index(side), 2)
                    start[axis], end[axis] = (16 - lo, 16) if positive else (0, lo)
                if shape["from"] != start or shape["to"] != end:
                    self.fail(f"[{target}] Wrong {side} dimensions for {name}")
            if pipe:
                for part in ("joint", "sleeve"):
                    with Image.open(TEX_ROOT / "block" / f"{name}_{part}.png") as img:
                        if img.getpixel((8, 8))[3]:
                            self.fail(f"{name} {part} hides the native liquid renderer")

        for name in STORAGE_BLOCKS:
            state_file = assets_dir / "blockstates" / f"{name}.json"
            variants = json.loads(state_file.read_text(encoding="utf-8"))["variants"]
            tank = name in {f"giant_{source}" for source in TANK_SOURCES}
            corners = set() if tank else {1, 3, 7, 9}
            expected = {f"part={i}" for i in range(28) if i not in corners}
            expected.update(f"part={i},port_x={xm},port_z={zm}" for i in corners
                            for xm in range(4) for zm in range(4))
            if set(variants) != expected:
                self.fail(f"[{target}] {name} has missing or overlapping part/port variants")
            beams = set()
            for i in range(27):
                path = assets_dir / "models" / "block" / f"{name}_{i + 1}.json"
                model = json.loads(path.read_text(encoding="utf-8"))
                x, y, z = i % 3, i // 9, i // 3 % 3
                outer = {side: (u, v) for side, (distance, u, v) in {
                    "north": (z, 2-x, 2-y), "south": (2-z, x, 2-y), "west": (x, z, 2-y),
                    "east": (2-x, 2-z, 2-y), "down": (y, x, 2-z), "up": (2-y, x, z)
                }.items() if distance == 0}
                elements = model["elements"]
                faces = elements[0]["faces"] if elements else {}
                if set(faces) != set(outer):
                    self.fail(f"[{target}] {path.name} needs exactly its exterior skin")
                for side, (u, v) in outer.items():
                    if i + 1 in corners and side != "down":
                        continue
                    uv = [round(n * 16 / 3, 6) for n in (u, v, u+1, v+1)]
                    if faces.get(side) != {"uv": uv, "texture": "#skin", "cullface": side}:
                        self.fail(f"[{target}] Incorrect exterior UV in {path.name} on {side}")
                if i + 1 in corners:
                    for xm in range(4):
                        for zm in range(4):
                            state = variants[f"part={i+1},port_x={xm},port_z={zm}"]
                            tile = assets_dir / "models" / (state["model"].split(":")[1] + ".json")
                            port_faces = json.loads(tile.read_text())["elements"][0]["faces"]
                            if set(port_faces) != set(outer) or port_faces["down"] != faces["down"]:
                                self.fail(f"[{target}] Bad port placement in {tile.name}")
                            for side in set(outer) - {"down"}:
                                mode = xm if side in ("east", "west") else zm
                                u, v = 8 * (mode % 2), 8 * (mode // 2)
                                atlas = "#left" if outer[side][0] == 0 else "#right"
                                if port_faces[side] != {"texture": atlas, "uv": [u, v, u+8, v+8],
                                                       "cullface": side}:
                                    self.fail(f"[{target}] Wrong {side} port mode in {tile.name}")
                # Count real inward-facing rail surfaces. No internal planes across the glass.
                for rail in elements[1:]:
                    start = tuple(p*16 + n for p, n in zip((x, y, z), rail["from"]))
                    end = tuple(p*16 + n for p, n in zip((x, y, z), rail["to"]))
                    inward = set()
                    edge = 5 - 1 / 16
                    for axis, (neg, pos) in enumerate((("west", "east"), ("down", "up"), ("north", "south"))):
                        bounds = start[axis], end[axis]
                        if bounds == (0, edge):
                            inward.add(pos)
                        elif bounds == (48 - edge, 48):
                            inward.add(neg)
                        elif bounds not in ((edge, 16), (16, 32), (32, 48 - edge)):
                            self.fail(f"[{target}] Stray rail in {path.name}")
                    if (not tank or len(inward) != 2 or set(rail["faces"]) != inward
                            or any("cullface" in f for f in rail["faces"].values())):
                        self.fail(f"[{target}] Incorrect interior in {path.name}")
                    beams.add((start, end))
            if tank:
                if len(beams) != 36:
                    self.fail(f"[{target}] {name} needs all twelve inner rails in three sections")
                with Image.open(TEX_ROOT / "block" / f"{name}_formed.png") as skin:
                    if skin.size != (48, 48) or skin.getpixel((24, 24))[3] != 0:
                        self.fail(f"[{target}] {name} needs a transparent center window")

        # 2. Check all block & item models reference existing parent models & existing PNG textures
        for mp in sorted((assets_dir / "models").rglob("*.json")):
            doc = json.loads(mp.read_text(encoding="utf-8"))
            parent = doc.get("parent", "")
            if parent.startswith("ecera:"):
                ppath = assets_dir / "models" / f"{parent.split(':', 1)[1]}.json"
                if not ppath.exists():
                    self.fail(f"[{target}] Model {mp.relative_to(assets_dir)} references missing parent {parent}")
            for tkey, tval in doc.get("textures", {}).items():
                if tval.startswith("#"):
                    continue
                if tval.startswith("ecera:"):
                    tex_rel = tval.split(":", 1)[1]
                    if not PATH_RE.match(tex_rel):
                        self.fail(f"[{target}] Illegal texture path {tval} in {mp.name}")
                    tpath = TEX_ROOT / f"{tex_rel}.png"
                    if not tpath.exists():
                        self.fail(f"[{target}] Model {mp.relative_to(assets_dir)} references missing texture {tval}")

        # Each bucket PNG contains only its fluid. A model with just that
        # valid PNG would pass the texture lookup above and show a floating patch.
        for bucket in BUCKETS:
            model = assets_dir / "models" / "item" / f"{bucket}.json"
            doc = json.loads(model.read_text(encoding="utf-8")) if model.is_file() else {}
            layers = doc.get("textures", {})
            if layers.get("layer0") != "minecraft:item/bucket" or layers.get("layer1") != f"ecera:item/{bucket}":
                self.fail(f"[{target}] {bucket} must render its fluid over the iron bucket")
            display = doc.get("display", {})
            if bucket == "culture_medium_bucket":
                if display:
                    self.fail(f"[{target}] Culture medium must stay upright")
            else:
                for view in ("gui", "ground", "fixed", "head", "thirdperson_righthand", "firstperson_righthand"):
                    angle = -155 if view == "firstperson_righthand" else 180
                    if display.get(view, {}).get("rotation", [0, 0, 0])[2] != angle:
                        self.fail(f"[{target}] {bucket} must be upside down in {view}")

        # 3. Check 26.x items/*.json and 1.21+/26.x equipment/*.json
        if cfg.is_26x:
            items_dir = assets_dir / "items"
            expected_items = set(ALL_PLACEABLE_BLOCKS + STANDALONE_ITEMS)
            actual_items = {p.stem for p in items_dir.glob("*.json")}
            for missing in sorted(expected_items - actual_items):
                self.fail(f"[{target}] Missing 26.x item definition: assets/ecera/items/{missing}.json")
            for ip in sorted(items_dir.glob("*.json")):
                doc = json.loads(ip.read_text(encoding="utf-8"))
                m = doc.get("model", {}).get("model", "")
                if m.startswith("ecera:"):
                    mpath = assets_dir / "models" / f"{m.split(':', 1)[1]}.json"
                    if not mpath.exists():
                        self.fail(f"[{target}] Item def {ip.name} references missing model {m}")

        if not cfg.is_forge:
            eq_dir = assets_dir / "equipment"
            for ep in sorted(eq_dir.glob("*.json")):
                doc = json.loads(ep.read_text(encoding="utf-8"))
                for layer in doc.get("layers", {}).get("humanoid", []):
                    tex = layer.get("texture", "")
                    if tex.startswith("ecera:"):
                        tpath = TEX_ROOT / "entity" / "equipment" / "humanoid" / f"{tex.split(':', 1)[1]}.png"
                        if not tpath.exists():
                            self.fail(f"[{target}] Equipment {ep.name} references missing humanoid texture {tex}")

        # 4. Check crafting recipes + ensure quantum_generator has NO survival recipe + validate Machinera IDs
        rdir = data_dir / cfg.recipe_dir
        craft_files = sorted(rdir.glob("*.json"))
        mt_files = sorted((rdir / "molecular_transformer").glob("*.json"))
        if len(mt_files) != 27:
            self.fail(f"[{target}] Expected 27 Molecular Transformer recipes, found {len(mt_files)}")

        ecera_valid = {f"ecera:{x}" for x in ALL_PLACEABLE_BLOCKS + STANDALONE_ITEMS}

        def check_item_id(item_id: str, src: str) -> None:
            if item_id.startswith("#"):
                return
            if item_id.startswith("ecera:") and item_id not in ecera_valid:
                self.fail(f"[{target}] Unknown ecera item {item_id} in {src}")
            if item_id.startswith("mhera:") and mhera_ids and item_id not in mhera_ids:
                self.fail(f"[{target}] Unknown Machinera {MHERA_VERSION} item {item_id} in {src}")

        def check_ingredient_item(item_id: str, src: str) -> None:
            check_item_id(item_id, src)
            if not item_id.startswith("#") and item_id in FORBIDDEN_HARDCODED_RECIPE_ITEMS:
                self.fail(f"[{target}] Hardcoded item {item_id} should use a common tag in {src}")

        for rf in craft_files:
            doc = json.loads(rf.read_text(encoding="utf-8"))
            res = doc.get("result", {})
            res_id = res.get("item") if cfg.is_forge else res.get("id")
            if not res_id:
                self.fail(f"[{target}] Recipe {rf.name} missing version-appropriate result key")
            elif res_id == "ecera:quantum_generator":
                self.fail(f"[{target}] Creative-only ecera:quantum_generator MUST NOT have a crafting recipe!")
            else:
                check_item_id(res_id, rf.name)

            if doc.get("type") == "minecraft:crafting_shaped":
                pattern = doc.get("pattern", [])
                key_map = doc.get("key", {})
                if not isinstance(pattern, list) or not (1 <= len(pattern) <= 3):
                    self.fail(f"[{target}] Shaped recipe {rf.name} invalid pattern row count: {pattern!r}")
                else:
                    row_lens = {len(r) for r in pattern if isinstance(r, str)}
                    if len(row_lens) != 1 or any(not isinstance(r, str) or not (1 <= len(r) <= 3) for r in pattern):
                        self.fail(f"[{target}] Shaped recipe {rf.name} invalid pattern dimensions (must be <=3x3): {pattern!r}")
                    for r in pattern:
                        if isinstance(r, str):
                            for ch in r:
                                if ch != " " and ch not in key_map:
                                    self.fail(f"[{target}] Shaped recipe {rf.name} pattern symbol {ch!r} missing from key")
                for k, v in key_map.items():
                    if cfg.is_26x:
                        if not isinstance(v, str):
                            self.fail(f"[{target}] 26.x shaped key {k} in {rf.name} must be string, got {type(v)}")
                        else:
                            check_ingredient_item(v, rf.name)
                    else:
                        if not isinstance(v, dict) or not ("item" in v or "tag" in v):
                            self.fail(f"[{target}] {target} shaped key {k} in {rf.name} must be item/tag dict")
                        elif "item" in v:
                            check_ingredient_item(v["item"], rf.name)
            elif doc.get("type") in ("minecraft:crafting_shapeless", "ecera:solar_helmet_upgrade"):
                for ing in doc.get("ingredients", []):
                    if cfg.is_26x:
                        if not isinstance(ing, str):
                            self.fail(f"[{target}] 26.x shapeless ingredient in {rf.name} must be string")
                        else:
                            check_ingredient_item(ing, rf.name)
                    else:
                        if not isinstance(ing, dict) or not ("item" in ing or "tag" in ing):
                            self.fail(f"[{target}] {target} shapeless ingredient in {rf.name} must be item/tag dict")
                        elif "item" in ing:
                            check_ingredient_item(ing["item"], rf.name)

        for mf in mt_files:
            doc = json.loads(mf.read_text(encoding="utf-8"))
            if doc.get("type") != "ecera:molecular_transformer":
                self.fail(f"[{target}] MT recipe {mf.name} wrong type {doc.get('type')}")
            if not isinstance(doc.get("fe_cost"), int) or doc["fe_cost"] <= 0:
                self.fail(f"[{target}] MT recipe {mf.name} invalid energy {doc.get('fe_cost')}")
            if "item" in doc.get("input", {}):
                check_item_id(doc["input"]["item"], f"mt/{mf.name}")
            out = doc.get("output", {})
            if "tag" not in out:
                oid = out.get("item") if cfg.is_forge else out.get("id")
                if not oid:
                    self.fail(f"[{target}] MT recipe {mf.name} missing output item/id")
                else:
                    check_item_id(oid, f"mt/{mf.name}")

        # 4b. Check Chemical Reaction Pool datapack recipes (15 entries)
        chem_dir = data_dir / "chemical_reaction"
        chem_files = sorted(chem_dir.glob("*.json")) if chem_dir.is_dir() else []
        if len(chem_files) != 15:
            self.fail(f"[{target}] Expected 15 chemical_reaction recipes, got {len(chem_files)}")
        for cf in chem_files:
            doc = json.loads(cf.read_text(encoding="utf-8"))
            fin = doc.get("fluid_inputs", [])
            iin = doc.get("item_inputs", [])
            fout = doc.get("fluid_outputs", [])
            iout = doc.get("item_outputs", [])
            if not (fin or iin) or not (fout or iout):
                self.fail(f"[{target}] Chemical reaction {cf.name} must declare inputs and outputs")
            if len(fin) > 3 or len(fout) > 3 or len(iin) > 6 or len(iout) > 6:
                self.fail(f"[{target}] Chemical reaction {cf.name} exceeds max pool slot counts")
            if not isinstance(doc.get("duration"), int) or doc["duration"] < 1:
                self.fail(f"[{target}] Chemical reaction {cf.name} invalid duration")
            if not isinstance(doc.get("fe_per_tick"), int) or doc["fe_per_tick"] < 0:
                self.fail(f"[{target}] Chemical reaction {cf.name} invalid fe_per_tick")
            for entry in iin:
                if "item" in entry:
                    check_ingredient_item(entry["item"], f"chemical_reaction/{cf.name}")
            for entry in iout:
                if "item" in entry:
                    check_item_id(entry["item"], f"chemical_reaction/{cf.name}")

        # 4c. Check Gas/Bio Process datapack recipes (4 L0-12 exact-item entries)
        gas_proc_dir = data_dir / "ecera_gas_recipes"
        gas_proc_files = sorted(gas_proc_dir.glob("*.json")) if gas_proc_dir.is_dir() else []
        if len(gas_proc_files) != 4:
            self.fail(f"[{target}] Expected 4 ecera_gas_recipes entries, got {len(gas_proc_files)}")
        for gf in gas_proc_files:
            doc = json.loads(gf.read_text(encoding="utf-8"))
            if doc.get("machine") not in ("water_gas_machine", "culture_incubator", "organic_fermenter"):
                self.fail(f"[{target}] Invalid machine in {gf.name}: {doc.get('machine')}")
            if not doc.get("output_fluid") or doc.get("ticks", 0) <= 0:
                self.fail(f"[{target}] Invalid output_fluid/ticks in {gf.name}")

        # 5. Check loot tables (all placeable blocks; methane_ice_cluster has no fortune bonus)
        ldir = data_dir / cfg.loot_dir / "blocks"
        for bid in ALL_PLACEABLE_BLOCKS:
            lp = ldir / f"{bid}.json"
            if not lp.exists():
                self.fail(f"[{target}] Missing loot table for block {bid}")
                continue
            pools = json.loads(lp.read_text(encoding="utf-8"))["pools"]
            gated = {"condition": "ecera:imaginary_gameplay"} in pools[0]["conditions"]
            if gated != (f"ecera:{bid}" in IMAGINARY_IDS):
                self.fail(f"[{target}] Wrong world rule for {bid} block loot")
        mic_loot = (ldir / "methane_ice_cluster.json").read_text(encoding="utf-8")
        if "apply_bonus" in mic_loot or "fortune" in mic_loot:
            self.fail(f"[{target}] methane_ice_cluster loot table must NOT apply fortune multiplication")

        # 6. Check worldgen cross-references
        cf_p = data_dir / "worldgen" / "configured_feature" / "methane_ice_cluster.json"
        pf_p = data_dir / "worldgen" / "placed_feature" / "methane_ice_cluster.json"
        bm_p = data_dir / cfg.biome_mod_dir / "add_methane_ice_cluster.json"
        bt_p = data_dir / "tags" / "worldgen" / "biome" / "has_methane_ice_cluster.json"
        for p in (cf_p, pf_p, bm_p, bt_p):
            if not p.exists():
                self.fail(f"[{target}] Missing worldgen file: {p.relative_to(out_dir)}")

        directory = "advancements" if target.startswith("forge-") else "advancement"
        gated_advancements = {
            path.stem for path in (data_dir / directory / "energy").glob("*.json")
            if cfg.config_flag_condition("imaginary_gameplay") in
            json.loads(path.read_text(encoding="utf-8")).get(cfg.cond_key, [])
        }
        if gated_advancements != {"quantum", "fusion"}:
            self.fail(f"[{target}] Incorrect gated advancements: {gated_advancements}")
        fusion = data_dir / directory / "energy" / "fusion.json"
        if not fusion.is_file():
            self.fail(f"[{target}] Missing fusion challenge")
        else:
            doc = json.loads(fusion.read_text(encoding="utf-8"))
            rule = doc["criteria"]["acquired"]
            if (rule["trigger"] != "minecraft:inventory_changed"
                    or rule["conditions"]["items"] != [{"items": ["ecera:fusion_core"]}]
                    or doc["display"]["frame"] != "challenge"):
                self.fail(f"[{target}] Fusion challenge must unlock on obtaining a core")

        # 7. Common Tag directory, namespace, rename, parent-aggregation, and version gates
        self._verify_common_tags(target, cfg, out_dir, rdir)

        # 8. Survival progression reachability gate (no crafting/machine dependency deadlocks)
        self._verify_survival_reachability(target, cfg, out_dir, rdir, chem_dir)

        return stats

    def _verify_survival_reachability(
        self, target: str, cfg: TargetConfig, out_dir: Path, rdir: Path, chem_dir: Path
    ) -> None:
        """Verify every survival ecera item/block is reachable without circular dependencies."""
        data_root = out_dir / "data"
        ns = cfg.common_ns
        ecera_tags: Dict[str, Set[str]] = {}
        for jp in data_root.rglob("*.json"):
            rel = jp.relative_to(data_root).parts
            if len(rel) >= 4 and rel[1] == "tags" and rel[2] == cfg.tag_item_dir:
                tname = f"{rel[0]}:{'/'.join(rel[3:])[:-5]}"
                doc = json.loads(jp.read_text(encoding="utf-8"))
                vals = ecera_tags.setdefault(tname, set())
                for v in doc.get("values", []):
                    vals.add(v["id"] if isinstance(v, dict) else v)

        def parse_ing(raw: Any) -> str:
            if isinstance(raw, str):
                return raw
            if "tag" in raw:
                return f"#{raw['tag']}"
            return raw["item"]

        # Count occupied squares, not just distinct keys. Both branches must reuse the
        # matching machine and keep the same cost across all recipe formats.
        def check_machine(name: str, result: str, expected: List[str], count: int = 1) -> None:
            path = rdir / f"{name}.json"
            if not path.is_file():
                self.fail(f"[{target}] Missing machine recipe {name}")
                return
            recipe = json.loads(path.read_text(encoding="utf-8"))
            keys = {k: parse_ing(v) for k, v in recipe.get("key", {}).items()}
            actual = Counter(keys.get(ch) for row in recipe.get("pattern", []) for ch in row if ch != " ")
            if actual != Counter(expected) or recipe["result"] != cfg.result(f"ecera:{result}", count):
                self.fail(f"[{target}] Wrong ingredients or yield for {name}: {actual} -> {recipe['result']}")

        core, frame, casing, hub, exchanger, steam = FUSION
        check_machine(core, core, ["mhera:generator"] + ["ecera:quantum_core", "mhera:lapotron_crystal"] * 2
                     + ["ecera:reinforced_iridium_iron_plate"] * 4)
        check_machine(frame, frame, ["mhera:magnetizer"] + ["mhera:coil", "mhera:glass_fibre_cable"] * 2
                     + ["mhera:alloy"] * 4, 4)
        check_machine(casing, casing, ["ecera:iridium_iron_plate"] + ["mhera:reinforced_glass"] * 8, 8)
        check_machine(hub, hub, ["mhera:reactor_fluid_port", "mhera:advanced_machine", cfg.tag("circuits/advanced")]
                     + ["ecera:iridium_iron_plate", "mhera:uhv_cable", "mhera:alloy"] * 2)
        check_machine(exchanger, exchanger, ["mhera:liquid_heat_exchanger", cfg.tag("circuits/advanced")]
                     + ["mhera:alloy"] * 4 + ["mhera:heat_conductor"] * 3)
        check_machine(steam, steam, ["mhera:steam_kinetic_generator", "mhera:steel_shaft", cfg.tag("circuits/advanced")]
                     + ["mhera:carbon_plate"] * 4 + ["mhera:steam_turbine"] * 2)

        voltage, superconductor, manifold, trunk = CONDUITS
        check_machine(voltage, voltage, ["mhera:carbon_plate"] * 4 + ["mhera:uhv_cable"] * 3
                      + ["ecera:iridium_iron_plate"] * 2, 3)
        check_machine(superconductor, superconductor, [f"ecera:{voltage}"] * 3
                      + ["mhera:coil", "mhera:heat_conductor", "ecera:enriched_sunnarium_alloy"] * 2, 3)
        check_machine(manifold, manifold, ["mhera:alloy"] * 4 + ["mhera:steel_fluid_pipe_large"] * 3
                      + ["ecera:iridium_iron_plate"] * 2, 3)
        check_machine(trunk, trunk, ["mhera:carbon_plate"] * 4 + [f"ecera:{manifold}"] * 3
                      + ["ecera:reinforced_iridium_iron_plate"] * 2, 3)

        dual, quad, quantum = DYNAMOS
        check_machine(dual, dual, ["mhera:kinetic_generator", "mhera:triple_insulated_iron_cable",
                                  cfg.tag("circuits/basic")] + ["mhera:coil", "mhera:alloy"] * 2)
        check_machine(quad, quad, [cfg.tag("circuits/advanced")] + [
            f"ecera:{dual}", "mhera:carbon_plate", "mhera:glass_fibre_cable", "ecera:iridium_iron_plate"] * 2)
        check_machine(quantum, quantum, ["ecera:quantum_core"] + [
            f"ecera:{quad}", "mhera:uhv_cable", "ecera:enriched_sunnarium_alloy",
            "ecera:reinforced_iridium_iron_plate"] * 2)

        for kind in ("wind", "water"):
            base = f"{kind}_kinetic_generator"
            durable, overclocked, precision, maglev, quantum = (
                f"{tier}_{base}" for tier in ("durable", "overclocked", "precision", "maglev", "quantum")
            )
            check_machine(durable, durable,
                          [f"mhera:{base}"] + [cfg.tag("plates/iron"), cfg.tag("rubbers")] * 2)
            check_machine(overclocked, overclocked,
                          [f"mhera:{base}", "mhera:electric_motor", cfg.tag("circuits/basic")]
                          + [cfg.tag("dusts/redstone")] * 2)
            for source in ("durable", "overclocked"):
                check_machine(f"{precision}_from_{source}", precision,
                              [f"ecera:{source}_{base}", cfg.tag("circuits/advanced")]
                              + ["mhera:carbon_plate", "mhera:alloy"] * 2)
            check_machine(maglev, maglev,
                          [f"ecera:{precision}", "mhera:kinetic_generator", "mhera:lapotron_crystal"]
                          + ["ecera:reinforced_iridium_iron_plate", "ecera:enriched_sunnarium_alloy",
                             cfg.tag("circuits/advanced")] * 2)
            check_machine(quantum, quantum, [f"ecera:{maglev}"] * 8 + ["ecera:quantum_core"])

        crafting_recipes = []
        for rf in sorted(rdir.glob("*.json")):
            doc = json.loads(rf.read_text(encoding="utf-8"))
            conds = [
                c.get("flag", "")
                for c in doc.get(cfg.cond_key, [])
                if c.get("type") == "ecera:config_flag"
            ]
            res = doc["result"]
            res_id = res["item"] if cfg.is_forge else res["id"]
            if ("imaginary_gameplay" in conds) != (res_id in IMAGINARY_IDS):
                self.fail(f"[{target}] Incorrect world rule condition for {rf.name}")
            if doc["type"] == "minecraft:crafting_shaped":
                ings = {parse_ing(v) for v in doc["key"].values()}
            else:
                ings = {parse_ing(v) for v in doc["ingredients"]}
            crafting_recipes.append((rf.stem, ings, res_id, conds))

        storage_recipes = {name: (inputs, result) for name, inputs, result, _ in crafting_recipes}
        component = "ecera:megastructure_component"
        for source in TANK_SOURCES:
            name = f"giant_{source}"
            if storage_recipes.get(name) != ({f"mhera:{source}", component}, f"ecera:{name}"):
                self.fail(f"[{target}] {name} does not use its matching Machinera tank")
        hub = {component, "mhera:uhv_cable", "mhera:uhv_storage", "mhera:carbon_plate", f"#{ns}:circuits/advanced"}
        if storage_recipes.get("energy_hub_component") != (hub, "ecera:energy_hub_component"):
            self.fail(f"[{target}] Invalid energy hub component recipe")
        frame = {component, "mhera:carbon_plate", "ecera:irradiant_uranium", f"#{ns}:circuits/basic"}
        if storage_recipes.get("item_compression_frame") != (frame, "ecera:item_compression_frame"):
            self.fail(f"[{target}] Invalid item compression frame recipe")

        mt_recipes = []
        for mf in sorted((rdir / "molecular_transformer").glob("*.json")):
            doc = json.loads(mf.read_text(encoding="utf-8"))
            if cfg.cond_key in doc:
                continue
            inp = doc["input"]
            in_spec = f"#{inp['tag']}" if "tag" in inp else inp["item"]
            outp = doc["output"]
            if "tag" not in outp:
                out_id = outp["item"] if cfg.is_forge else outp["id"]
                mt_recipes.append((mf.stem, in_spec, out_id))

        chem_recipes = []
        for cf in sorted(chem_dir.glob("*.json")):
            doc = json.loads(cf.read_text(encoding="utf-8"))
            fin = {x["fluid"] for x in doc.get("fluid_inputs", [])}
            fout = {x["fluid"] for x in doc.get("fluid_outputs", [])}
            iin = {(f"#{x['tag']}" if "tag" in x else x["item"]) for x in doc.get("item_inputs", [])}
            iout = {x["item"] for x in doc.get("item_outputs", [])}
            chem_recipes.append((cf.stem, fin, iin, fout, iout))

        all_survival_ecera = {
            f"ecera:{x}" for x in ALL_PLACEABLE_BLOCKS + STANDALONE_ITEMS if x != "quantum_generator"
        }

        for hard_recipes in (True, False):
            for easy_solar, disabled in ((False, False), (True, False), (False, True), (True, True)):
                active_flags = {
                    "molecular_transformer",
                    "quantum_solar_panel",
                    "advanced_solar_helmet",
                    "hybrid_solar_helmet",
                    "ultimate_hybrid_solar_helmet",
                    "hybrid_solar_panel_any",
                    "ultimate_hybrid_solar_panel_any",
                    "advanced_solar_panel_easy" if easy_solar else "advanced_solar_panel",
                    "hybrid_solar_panel" if hard_recipes else "hybrid_solar_panel_normal",
                    "ultimate_hybrid_solar_panel" if hard_recipes else "ultimate_hybrid_solar_panel_normal",
                }
                if not disabled:
                    active_flags.add("imaginary_gameplay")
                obtainable_items: Set[str] = {"ecera:methane_ice_cluster"}
                obtainable_fluids: Set[str] = {
                    "minecraft:water",
                    "mhera:hydrogen",
                    "mhera:oxygen",
                    "mhera:steam",
                    "mhera:distilled_water",
                    "mhera:hot_water",
                    "mhera:coolant",
                    "mhera:heavy_water",
                    "mhera:biomass",
                    "mhera:biogas",
                    "mhera:creosote",
                }

                def item_ok(spec: str) -> bool:
                    if spec.startswith("#"):
                        tid = spec[1:]
                        # Only tags owned/populated by ecera need reachability checks; vanilla/mhera tags are base inputs.
                        if tid in ecera_tags:
                            for v in ecera_tags[tid]:
                                if v.startswith("#") and item_ok(v):
                                    return True
                                if v.startswith(("minecraft:", "mhera:")) or v in obtainable_items:
                                    return True
                            return False
                        return True
                    if spec.startswith(("minecraft:", "mhera:")):
                        return True
                    return spec in obtainable_items

                changed = True
                while changed:
                    changed = False
                    for _, ings, res_id, conds in crafting_recipes:
                        if conds and not all(c in active_flags for c in conds):
                            continue
                        if all(item_ok(i) for i in ings) and res_id not in obtainable_items:
                            obtainable_items.add(res_id)
                            changed = True
                    # Machinera bridge recipes (Compressor, Metal Former Extruding, Canner Bottling)
                    for inp, outp in (
                        (f"#{ns}:ores/iridium", "ecera:iridium_ingot"),
                        ("mhera:iridium", "ecera:iridium_ingot"),
                        ("ecera:methane_ice_cluster", "ecera:natural_gas_cell"),
                    ):
                        if item_ok(inp) and outp not in obtainable_items:
                            obtainable_items.add(outp)
                            changed = True
                    if "ecera:water_gas_machine" in obtainable_items and "ecera:water_gas" not in obtainable_fluids:
                        obtainable_fluids.add("ecera:water_gas")
                        changed = True
                    if "ecera:culture_incubator" in obtainable_items and "ecera:culture_medium" not in obtainable_fluids:
                        obtainable_fluids.add("ecera:culture_medium")
                        changed = True
                    if "ecera:natural_gas_cell" in obtainable_items and "ecera:natural_gas" not in obtainable_fluids:
                        obtainable_fluids.add("ecera:natural_gas")
                        changed = True
                    for fl, containers in (
                        ("ecera:water_gas", ("ecera:water_gas_bucket", "ecera:water_gas_cell")),
                        ("ecera:natural_gas", ("ecera:natural_gas_bucket", "ecera:natural_gas_cell")),
                        (
                            "ecera:culture_medium",
                            (
                                "ecera:culture_medium_bucket",
                                "ecera:culture_medium_cell",
                                "ecera:basic_culture_medium_cell",
                            ),
                        ),
                    ):
                        if fl in obtainable_fluids:
                            for c_item in containers:
                                if c_item not in obtainable_items:
                                    obtainable_items.add(c_item)
                                    changed = True
                    for _, fin, iin, fout, iout in chem_recipes:
                        if all(f in obtainable_fluids for f in fin) and all(item_ok(i) for i in iin):
                            for f in fout:
                                if f not in obtainable_fluids:
                                    obtainable_fluids.add(f)
                                    changed = True
                            for it in iout:
                                if it not in obtainable_items:
                                    obtainable_items.add(it)
                                    changed = True
                    if "ecera:molecular_transformer" in obtainable_items:
                        for _, inp, out_id in mt_recipes:
                            if item_ok(inp) and out_id not in obtainable_items:
                                obtainable_items.add(out_id)
                                changed = True

                excluded = IMAGINARY_IDS if disabled else set()
                if excluded & obtainable_items:
                    self.fail(f"[{target}] Disabled items obtainable: {sorted(excluded & obtainable_items)}")
                unreachable = sorted(all_survival_ecera - excluded - obtainable_items)
                if unreachable:
                    self.fail(
                        f"[{target}] Unreachable survival items under hardRecipes={hard_recipes}, "
                        f"easySolarRecipe={easy_solar}, disableImaginaryGameplay={disabled}: {unreachable}"
                    )

    def _verify_common_tags(self, target: str, cfg: TargetConfig, out_dir: Path, rdir: Path) -> None:
        data_root = out_dir / "data"
        forbidden_ns = "c" if cfg.is_forge else "forge"
        if (data_root / forbidden_ns).exists():
            self.fail(f"[{target}] Forbidden tag/data namespace directory data/{forbidden_ns}/ present")

        bad_tag_dirs = {"item", "block", "fluid"} if cfg.is_forge else {"items", "blocks", "fluids"}
        for ns_dir in data_root.iterdir():
            tags_dir = ns_dir / "tags"
            if not tags_dir.is_dir():
                continue
            for sub in tags_dir.iterdir():
                if sub.name in bad_tag_dirs:
                    self.fail(f"[{target}] Wrong singular/plural tag directory: {sub.relative_to(out_dir)}")

        # Scan all data JSONs for namespace leakage (c:/neoforge: on Forge 1.19.2/1.20.1; forge: on 1.21+/26.x)
        leak_tokens = ('"c:', '"#c:', '"neoforge:', '"#neoforge:') if cfg.is_forge else ('"forge:', '"#forge:')
        for jp in sorted(data_root.rglob("*.json")):
            raw = jp.read_text(encoding="utf-8")
            for tok in leak_tokens:
                if tok in raw:
                    self.fail(f"[{target}] Namespace leak {tok} in {jp.relative_to(out_dir)}")

        def read_tag_values(ns: str, kind_dir: str, rel_name: str) -> List[Any]:
            tp = data_root / ns / "tags" / kind_dir / f"{rel_name}.json"
            if not tp.exists():
                self.fail(f"[{target}] Missing required tag: {tp.relative_to(out_dir)}")
                return []
            return json.loads(tp.read_text(encoding="utf-8")).get("values", [])

        ns = cfg.common_ns
        # Parent aggregation gates
        assert_pairs = [
            (ns, cfg.tag_item_dir, "ingots/iridium", ["ecera:iridium_ingot"]),
            (ns, cfg.tag_item_dir, "ingots", [f"#{ns}:ingots/iridium"]),
            (ns, cfg.tag_item_dir, "armors/helmets", [f"ecera:{h}" for h in SOLAR_HELMETS]),
            (ns, cfg.tag_item_dir, "armors", [f"#{ns}:armors/helmets"]),
            (ns, cfg.tag_item_dir, "plates/iridium_iron", ["ecera:iridium_iron_plate"]),
            (ns, cfg.tag_item_dir, "plates/reinforced_iridium_iron", ["ecera:reinforced_iridium_iron_plate"]),
            (ns, cfg.tag_item_dir, "plates/irradiant_reinforced", ["ecera:irradiant_reinforced_plate"]),
            (ns, cfg.tag_item_dir, "plates", [f"#{ns}:plates/iridium_iron", f"#{ns}:plates/reinforced_iridium_iron", f"#{ns}:plates/irradiant_reinforced"]),
            (ns, cfg.tag_item_dir, "buckets/water_gas", ["ecera:water_gas_bucket"]),
            (ns, cfg.tag_item_dir, "buckets/natural_gas", ["ecera:natural_gas_bucket"]),
            (ns, cfg.tag_item_dir, "buckets/culture_medium", ["ecera:culture_medium_bucket"]),
            (ns, cfg.tag_item_dir, "buckets", [f"#{ns}:buckets/water_gas", f"#{ns}:buckets/natural_gas", f"#{ns}:buckets/culture_medium"]),
            (ns, cfg.tag_block_dir, "relocation_not_supported", [f"ecera:{b}" for b in GIANT_UNIT_BLOCKS + ["molecular_transformer"]]),
            (ns, cfg.tag_block_dir, "ores/methane_ice", ["ecera:methane_ice_cluster"]),
            (ns, cfg.tag_item_dir, "ores/methane_ice", ["ecera:methane_ice_cluster"]),
            ("ecera", cfg.tag_fluid_dir, "gas_fuel", [f"#{ns}:water_gas", f"#{ns}:natural_gas", {"id": f"#{ns}:hydrogen", "required": False}]),
            ("ecera", cfg.tag_item_dir, "culture_nutrients", ["minecraft:bone_meal", "minecraft:rotten_flesh"]),
        ]
        for t_ns, kdir, t_name, required_vals in assert_pairs:
            vals = read_tag_values(t_ns, kdir, t_name)
            for rv in required_vals:
                if rv not in vals:
                    self.fail(f"[{target}] Tag {t_ns}:{t_name} missing required entry {rv}")

        # Negative guard: phantom_membrane and slime_ball MUST NOT be in #ecera:culture_nutrients (handled via exact-item gas recipes)
        nutrients_vals = read_tag_values("ecera", cfg.tag_item_dir, "culture_nutrients")
        for forbidden_nutrient in ("minecraft:phantom_membrane", "minecraft:slime_ball"):
            if forbidden_nutrient in nutrients_vals:
                self.fail(f"[{target}] {forbidden_nutrient} must NOT be in ecera:culture_nutrients")

        # Negative guards: methane_ice MUST NOT pollute parent ores; irradiant_glass_pane MUST NOT pollute glass_panes
        if (data_root / ns / "tags" / cfg.tag_block_dir / "ores.json").exists():
            self.fail(f"[{target}] methane_ice_cluster must NOT emit parent {ns}:ores block tag")
        if (data_root / ns / "tags" / cfg.tag_item_dir / "ores.json").exists():
            self.fail(f"[{target}] methane_ice_cluster must NOT emit parent {ns}:ores item tag")
        if (data_root / ns / "tags" / cfg.tag_item_dir / "glass_panes.json").exists():
            self.fail(f"[{target}] irradiant_glass_pane must NOT emit {ns}:glass_panes item tag")

        # 1.21+ exclusive vanilla/common tags must NOT appear on Forge 1.19.2 / 1.20.1
        v121_only_paths = [
            data_root / "minecraft" / "tags" / cfg.tag_item_dir / "dyeable.json",
            data_root / "minecraft" / "tags" / cfg.tag_item_dir / "head_armor.json",
            data_root / "minecraft" / "tags" / cfg.tag_item_dir / "enchantable" / "armor.json",
            data_root / "minecraft" / "tags" / cfg.tag_item_dir / "enchantable" / "head_armor.json",
            data_root / "minecraft" / "tags" / cfg.tag_item_dir / "enchantable" / "equippable.json",
            data_root / ns / "tags" / cfg.tag_fluid_dir / "gaseous.json",
        ]
        for p in v121_only_paths:
            if cfg.is_forge and p.exists():
                self.fail(f"[{target}] 1.21+ exclusive tag must not exist on {target}: {p.relative_to(out_dir)}")
            if not cfg.is_forge and not p.exists():
                self.fail(f"[{target}] Missing 1.21+ tag: {p.relative_to(out_dir)}")

        # Cross-version tag rename checks
        ci_doc = json.loads((rdir / "culture_incubator.json").read_text(encoding="utf-8"))
        ci_glass = ci_doc["key"]["G"]
        expected_glass = "forge:glass" if cfg.is_forge else "c:glass_blocks"
        actual_glass = ci_glass[1:] if isinstance(ci_glass, str) else ci_glass.get("tag", "")
        if actual_glass != expected_glass:
            self.fail(f"[{target}] culture_incubator glass key expected {expected_glass}, got {actual_glass!r}")

        nr_doc = json.loads((rdir / "molecular_transformer" / "netherrack_to_gunpowder.json").read_text(encoding="utf-8"))
        expected_nr = "forge:netherrack" if cfg.is_forge else "c:netherracks"
        if nr_doc.get("input", {}).get("tag") != expected_nr:
            self.fail(f"[{target}] netherrack_to_gunpowder expected {expected_nr}, got {nr_doc.get('input')}")

        sd_doc = json.loads((rdir / "molecular_transformer" / "sand_to_gravel.json").read_text(encoding="utf-8"))
        expected_sd = "forge:sand" if cfg.is_forge else "c:sands"
        if sd_doc.get("input", {}).get("tag") != expected_sd:
            self.fail(f"[{target}] sand_to_gravel expected {expected_sd}, got {sd_doc.get('input')}")

    def verify_era_wiki(self) -> None:
        wiki_entries = ASSETS_ROOT / "era_wiki" / "entries"
        en_dir = wiki_entries / "en_us"
        zh_dir = wiki_entries / "zh_cn"
        if not en_dir.is_dir() or not zh_dir.is_dir():
            self.fail("Missing assets/ecera/era_wiki/entries/{en_us,zh_cn}")
            return
        en_files = {p.name: p for p in sorted(en_dir.glob("*.json"))}
        zh_files = {p.name: p for p in sorted(zh_dir.glob("*.json"))}
        self.stats["wiki_entries_en"] = len(en_files)
        self.stats["wiki_entries_zh"] = len(zh_files)
        for missing in sorted(set(en_files) - set(zh_files)):
            self.fail(f"Era Wiki entry missing in zh_cn: {missing}")
        for missing in sorted(set(zh_files) - set(en_files)):
            self.fail(f"Era Wiki entry missing in en_us: {missing}")
        for name in sorted(set(en_files) & set(zh_files)):
            en_doc = json.loads(en_files[name].read_text(encoding="utf-8"))
            zh_doc = json.loads(zh_files[name].read_text(encoding="utf-8"))
            if en_doc.get("id") != zh_doc.get("id"):
                self.fail(f"Era Wiki entry id mismatch in {name}: {en_doc.get('id')} vs {zh_doc.get('id')}")
            en_secs = [s.get("id") for s in en_doc.get("sections", [])]
            zh_secs = [s.get("id") for s in zh_doc.get("sections", [])]
            if en_secs != zh_secs:
                self.fail(f"Era Wiki section anchor mismatch in {name}: {en_secs} vs {zh_secs}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Verify Ecolera art, lang, GUI coords, and 5-target packs.")
    parser.add_argument("--check-dir", type=Path, default=Path("/tmp/ecera-data-check"), help="Directory for 5-target generation check")
    args = parser.parse_args()

    v = Verifier()
    mhera_ids = v.load_mhera_known_ids()
    v.verify_textures()
    v.verify_gui_coordinates()
    v.verify_lang()
    v.verify_era_wiki()

    if args.check_dir.exists():
        shutil.rmtree(args.check_dir)
    args.check_dir.mkdir(parents=True, exist_ok=True)

    target_stats: Dict[str, Dict[str, int]] = {}
    for t in TARGETS:
        target_stats[t] = v.verify_target_pack(t, args.check_dir / t, mhera_ids)

    print("=== Ecolera Asset & Data Verification Summary ===")
    print(f"PNG textures: {v.stats.get('png_count', 0)} | .mcmeta animations: {v.stats.get('mcmeta_count', 0)}")
    print(f"GUIs documented in gui_coordinates.json: {v.stats.get('gui_count', 0)} (+ port_access_gear icon)")
    print(f"Lang keys: en_us={v.stats.get('lang_keys_en', 0)}, zh_cn={v.stats.get('lang_keys_zh', 0)}")
    print(f"Machinera {MHERA_VERSION} IDs cross-checked: {len(mhera_ids)}")
    for t, st in target_stats.items():
        print(f"  Target {t:16s}: {st} (total={sum(st.values())} JSONs)")

    if v.errors:
        print(f"\nFAILED with {len(v.errors)} error(s):")
        for e in v.errors:
            print("  ERROR:", e)
        sys.exit(1)
    else:
        print("\nALL CHECKS PASSED WITH 0 ERRORS!")


if __name__ == "__main__":
    main()
