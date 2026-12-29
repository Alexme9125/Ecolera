#!/usr/bin/env python3
"""Repository packaging audit and built JAR contract verifier for Ecolera (ecera)."""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import subprocess
import sys
import zipfile
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent.parent

EXPECTED_OWN_CLASS_PREFIX = "com/ecolera/ecera/"

FORBIDDEN_CLASS_PREFIXES = (
    "com/machinera/",
    "com/industrialage/",
    "com/ecocraft2/",
    "com/wikiera/",
    "mezz/jei/",
    "dev/emi/emi/",
    "snownee/jade/",
    "mcp/mobius/waila/",
    "mcjty/theoneprobe/",
    "top/theillusivec4/curios/",
    "com/chocohead/",
)

LEGAL_FILES = ("LICENSE", "COPYING", "LICENSE-ASSETS", "NOTICE.md")

FORBIDDEN_TRACKED_PATTERNS = (
    "asp-research",
    "Advanced Solar Panels",
    ".ic2-libs",
    ".mce-libs",
    ".mhera-libs",
    "raw-extract",
)

FORBIDDEN_SOURCE_PATTERNS = (
    re.compile(r"\bSystem\.out\b"),
    re.compile(r"com\.chocohead"),
    re.compile(r"\badvsolar\b"),
    re.compile(r"asp-research"),
    re.compile(r"\bfunc_\d+_[a-zA-Z]+_?\b"),
    re.compile(r"\bfield_\d+_[a-zA-Z]+_?\b"),
    re.compile(r"/Users/alex/"),
    re.compile(r"\bprivateLookupIn\b"),
    re.compile(r"workshop-recipes\.tsv"),
    re.compile(r'Class\.forName\s*\(\s*"com\.machinera\.'),
    re.compile(r"\bsetAccessible\s*\("),
    re.compile(r"@Mixin\b"),
)

REQUIRED_SPI_SERVICE = "META-INF/services/com.machinera.mhera.api.MachineraExtensionProvider"
EXPECTED_SPI_IMPL = "com.ecolera.ecera.bridge.EceraMachineraExtension"
REQUIRED_WIKIERA_SPI_SERVICE = "META-INF/services/com.wikiera.core.api.EraRecipeProvider"
EXPECTED_WIKIERA_SPI_IMPL = "com.ecolera.ecera.compat.wikiera.EceraRecipeProvider"

ALLOWED_JARS = {
    "gradle/wrapper/gradle-wrapper.jar",
}


def audit_cleanroom() -> list[str]:
    errors: list[str] = []
    tracked = subprocess.check_output(
        ["git", "-C", str(REPO_ROOT), "ls-files"], text=True
    ).splitlines()

    for rel in tracked:
        for pat in FORBIDDEN_TRACKED_PATTERNS:
            if pat in rel:
                errors.append(f"Forbidden tracked path: {rel}")
        if rel.endswith(".jar") and rel not in ALLOWED_JARS:
            errors.append(f"Forbidden tracked JAR: {rel}")

    java_file_set = {
        REPO_ROOT / rel
        for rel in tracked
        if rel.endswith(".java") and (REPO_ROOT / rel).is_file()
    }
    for src_root in (REPO_ROOT / "src",):
        if src_root.is_dir():
            for p in src_root.rglob("*.java"):
                if not any(part in {"build", ".gradle"} for part in p.parts):
                    java_file_set.add(p)
    java_files = sorted(java_file_set)
    for path in java_files:
        text = path.read_text(encoding="utf-8")
        rel = path.relative_to(REPO_ROOT)
        is_test = "src/test/" in rel.as_posix()
        for rx in FORBIDDEN_SOURCE_PATTERNS:
            if is_test and rx.pattern in {
                r"\bprivateLookupIn\b",
                r"workshop-recipes\.tsv",
                r"\bsetAccessible\s*\(",
                r"@Mixin\b",
            }:
                continue
            if rx.search(text):
                errors.append(f"Forbidden pattern {rx.pattern!r} in {rel}")

    # Enforce 0-Mixin / 0-refmap source tree across all targets.
    for src_root in (REPO_ROOT / "src",):
        if src_root.is_dir():
            for p in src_root.rglob("*"):
                if any(part in {"build", ".gradle"} for part in p.parts):
                    continue
                if p.is_file() and (p.name.endswith(".mixins.json") or p.name.endswith("refmap.json")):
                    errors.append(f"Forbidden Mixin/refmap file in source tree: {p.relative_to(REPO_ROOT)}")
                if p.is_dir() and p.name == "mixin" and "com/ecolera/ecera/mixin" in p.as_posix():
                    errors.append(f"Forbidden Mixin package directory in source tree: {p.relative_to(REPO_ROOT)}")

    for spi_rel in (
        f"src/neoforge/metadata/{REQUIRED_SPI_SERVICE}",
        f"src/forge/metadata/{REQUIRED_SPI_SERVICE}",
    ):
        spi_path = REPO_ROOT / spi_rel
        if not spi_path.is_file():
            errors.append(f"Missing MachineraExtensionProvider SPI file: {spi_rel}")
        elif EXPECTED_SPI_IMPL not in spi_path.read_text(encoding="utf-8"):
            errors.append(f"Expected {EXPECTED_SPI_IMPL} in {spi_rel}")

    # Also verify no hardcoded personal local path leaks in docs/scripts/configs.
    for rel in tracked:
        if rel == "tools/ci/audit_jars.py":
            continue
        p = REPO_ROOT / rel
        if p.is_file() and p.suffix in {".md", ".py", ".gradle", ".properties", ".toml", ".json", ".yml", ".yaml"}:
            if "/Users/alex/" in p.read_text(encoding="utf-8", errors="ignore"):
                errors.append(f"Hardcoded local user path in {rel}")

    print(f"[cleanroom] Checked {len(tracked)} tracked files ({len(java_files)} Java sources): {len(errors)} errors")
    return errors


def audit_jar(jar_path: Path, target: str) -> list[str]:
    errors: list[str] = []
    if not jar_path.is_file():
        return [f"JAR not found: {jar_path}"]

    sha256 = hashlib.sha256(jar_path.read_bytes()).hexdigest()
    is_forge = target.startswith("forge-")

    with zipfile.ZipFile(jar_path) as zf:
        names = set(zf.namelist())

        class_count = 0
        png_count = 0
        json_count = 0
        mhera_ref_count = 0
        srg_ref_count = 0

        for name in sorted(names):
            for prefix in FORBIDDEN_CLASS_PREFIXES:
                if name.startswith(prefix):
                    errors.append(f"Leaked third-party/host class in {jar_path.name}: {name}")
            if name.endswith(".class"):
                class_count += 1
                if not name.startswith(EXPECTED_OWN_CLASS_PREFIX):
                    errors.append(f"Unexpected class package in {jar_path.name}: {name}")
                raw = zf.read(name)
                if b"com/industrialage/ia2" in raw:
                    errors.append(f"Legacy com/industrialage/ia2 bytecode reference in {jar_path.name}: {name}")
                if b"com/ecocraft2/" in raw:
                    errors.append(f"Legacy com/ecocraft2 bytecode reference in {jar_path.name}: {name}")
                if b"com/machinera/mhera/" in raw:
                    mhera_ref_count += 1
                if is_forge and re.search(rb"m_\d+_", raw):
                    srg_ref_count += 1
            elif name.startswith("assets/ecera/") and name.endswith(".png"):
                png_count += 1
            elif name.endswith(".json") or name.endswith(".mcmeta"):
                json_count += 1
                try:
                    doc = json.loads(zf.read(name).decode("utf-8"))
                except Exception as exc:
                    errors.append(f"Invalid JSON {name} in {jar_path.name}: {exc}")
                else:
                    if isinstance(doc, dict) and doc.get("type") == "minecraft:crafting_shaped":
                        pattern = doc.get("pattern", [])
                        key_map = doc.get("key", {})
                        if not isinstance(pattern, list) or not (1 <= len(pattern) <= 3):
                            errors.append(f"Invalid shaped recipe row count in {jar_path.name}:{name}: {pattern!r}")
                        else:
                            row_lens = {len(r) for r in pattern if isinstance(r, str)}
                            if len(row_lens) != 1 or any(not isinstance(r, str) or not (1 <= len(r) <= 3) for r in pattern):
                                errors.append(f"Invalid shaped recipe dimensions in {jar_path.name}:{name}: {pattern!r}")
                            for r in pattern:
                                if isinstance(r, str):
                                    for ch in r:
                                        if ch != " " and ch not in key_map:
                                            errors.append(f"Undefined shaped recipe symbol {ch!r} in {jar_path.name}:{name}")

        if mhera_ref_count == 0:
            errors.append(f"Expected com/machinera/mhera bytecode references in {jar_path.name}, found 0")

        for legal in LEGAL_FILES:
            if legal not in names:
                errors.append(f"Missing legal file {legal} in {jar_path.name}")

        for name in sorted(names):
            if name.endswith(".mixins.json") or name.endswith("refmap.json"):
                errors.append(f"Forbidden Mixin/refmap resource in {jar_path.name}: {name}")
            if name.startswith("com/ecolera/ecera/mixin/"):
                errors.append(f"Forbidden Mixin class in {jar_path.name}: {name}")

        if REQUIRED_SPI_SERVICE not in names:
            errors.append(f"Missing {REQUIRED_SPI_SERVICE} in {jar_path.name}")
        else:
            spi_text = zf.read(REQUIRED_SPI_SERVICE).decode("utf-8")
            if EXPECTED_SPI_IMPL not in spi_text:
                errors.append(f"Missing {EXPECTED_SPI_IMPL} in {REQUIRED_SPI_SERVICE} of {jar_path.name}")
        spi_class = EXPECTED_SPI_IMPL.replace(".", "/") + ".class"
        if spi_class not in names:
            errors.append(f"Missing compiled SPI provider class {spi_class} in {jar_path.name}")

        if REQUIRED_WIKIERA_SPI_SERVICE not in names:
            errors.append(f"Missing {REQUIRED_WIKIERA_SPI_SERVICE} in {jar_path.name}")
        else:
            wspi_text = zf.read(REQUIRED_WIKIERA_SPI_SERVICE).decode("utf-8")
            if EXPECTED_WIKIERA_SPI_IMPL not in wspi_text:
                errors.append(f"Missing {EXPECTED_WIKIERA_SPI_IMPL} in {REQUIRED_WIKIERA_SPI_SERVICE} of {jar_path.name}")
        wspi_class = EXPECTED_WIKIERA_SPI_IMPL.replace(".", "/") + ".class"
        if wspi_class not in names:
            errors.append(f"Missing compiled Wikiera SPI class {wspi_class} in {jar_path.name}")

        meta_path = "META-INF/mods.toml" if is_forge else "META-INF/neoforge.mods.toml"
        if meta_path not in names:
            errors.append(f"Missing {meta_path} in {jar_path.name}")
        else:
            meta_text = zf.read(meta_path).decode("utf-8")
            icon_key = "iconFile" if target == "neoforge-26.2" or "-neoforge-26.2-" in jar_path.name else "logoFile"
            icons = re.findall(r'(?m)^\s*(iconFile|logoFile)\s*=\s*"([^"]*)"', meta_text)
            if icons != [(icon_key, "logo.png")]:
                errors.append(f"[{target}] Expected {icon_key} for logo.png, found {icons}")
            if "${" in meta_text:
                errors.append(f"Unexpanded template placeholder in {meta_path} of {jar_path.name}")
            if 'modId="ecera"' not in meta_text and 'modId = "ecera"' not in meta_text:
                errors.append(f"Missing ecera modId in {meta_path}")
            if "[[mixins]]" in meta_text or "ecera.mixins.json" in meta_text:
                errors.append(f"Forbidden Mixin declaration in {meta_path} of {jar_path.name}")
            if not re.search(r'versionRange="\[4\.0\.0,5\.0\.0\)"', meta_text):
                errors.append(f"Expected Machinera [4.0.0,5.0.0) dependency range in {meta_path} of {jar_path.name}")
            if "logo.png" not in names:
                errors.append(f"Missing logo.png in {jar_path.name}")

        if is_forge:
            if srg_ref_count == 0:
                errors.append(f"Expected SRG-reobfuscated bytecode (m_*_) in {jar_path.name}, found 0")
            if target == "forge-1.20.1" and meta_path in names:
                meta_text = zf.read(meta_path).decode("utf-8")
                for req_tok in ('loaderVersion="[47,)"', 'versionRange="[47.3.0,)"', 'versionRange="[1.20.1,1.20.2)"'):
                    if req_tok not in meta_text:
                        errors.append(f"Expected {req_tok} in {meta_path} of {jar_path.name}")
            if "pack.mcmeta" not in names:
                errors.append(f"Missing pack.mcmeta in {jar_path.name}")
            else:
                pack_doc = json.loads(zf.read("pack.mcmeta").decode("utf-8"))
                expected_fmt = 15 if target == "forge-1.20.1" else 9
                actual_fmt = pack_doc.get("pack", {}).get("pack_format")
                if actual_fmt != expected_fmt:
                    errors.append(f"Expected pack_format={expected_fmt} in {jar_path.name}, got {actual_fmt}")
            manifest = zf.read("META-INF/MANIFEST.MF").decode("utf-8") if "META-INF/MANIFEST.MF" in names else ""
            if "MixinConfigs" in manifest:
                errors.append(f"Forbidden MixinConfigs manifest entry in {jar_path.name}")
            for name in sorted(names):
                if name.startswith(("data/c/", "data/neoforge/", "data/ecera/recipe/", "data/ecera/loot_table/")):
                    errors.append(f"1.21+ data path leaked into Forge JAR {jar_path.name}: {name}")
                if re.match(r"^data/[^/]+/tags/(item|block|fluid)/", name):
                    errors.append(f"Singular tag directory leaked into Forge JAR {jar_path.name}: {name}")
            if "data/minecraft/tags/items/dyeable.json" in names:
                errors.append(f"1.21+ minecraft:dyeable tag leaked into Forge JAR {jar_path.name}")
            for req in (
                "data/forge/tags/items/ingots.json",
                "data/forge/tags/items/armors.json",
                "data/forge/tags/items/buckets.json",
                "data/forge/tags/blocks/relocation_not_supported.json",
                "data/ecera/tags/items/culture_nutrients.json",
            ):
                if req not in names:
                    errors.append(f"Missing required Forge tag {req} in {jar_path.name}")
        else:
            for name in sorted(names):
                if name.startswith(("data/forge/", "data/ecera/recipes/", "data/ecera/loot_tables/")):
                    errors.append(f"Forge 1.19.2 data path leaked into NeoForge JAR {jar_path.name}: {name}")
                if re.match(r"^data/[^/]+/tags/(items|blocks|fluids)/", name):
                    errors.append(f"Plural tag directory leaked into NeoForge JAR {jar_path.name}: {name}")
            for req in (
                "data/c/tags/item/ingots.json",
                "data/c/tags/item/armors.json",
                "data/c/tags/item/buckets.json",
                "data/c/tags/block/relocation_not_supported.json",
                "data/c/tags/fluid/gaseous.json",
                "data/minecraft/tags/item/head_armor.json",
                "data/ecera/tags/item/culture_nutrients.json",
            ):
                if req not in names:
                    errors.append(f"Missing required NeoForge tag {req} in {jar_path.name}")

        if png_count < 150:
            errors.append(f"Expected >= 150 PNG textures in {jar_path.name}, found {png_count}")
        if class_count < 150:
            errors.append(f"Expected >= 150 compiled classes in {jar_path.name}, found {class_count}")

    print(
        f"[jar:{target}] {jar_path.name} ({jar_path.stat().st_size:,} B, sha256={sha256}) "
        f"classes={class_count} mhera_refs={mhera_ref_count} pngs={png_count} jsons={json_count} errors={len(errors)}"
    )
    return errors


def read_mod_version() -> str:
    props = REPO_ROOT / "gradle.properties"
    if props.is_file():
        for line in props.read_text(encoding="utf-8").splitlines():
            if line.startswith("mod_version="):
                return line.split("=", 1)[1].strip()
    return "4.0.0"


def default_release_jars() -> list[tuple[str, Path]]:
    ver = read_mod_version()
    return [
        ("forge-1.19.2", REPO_ROOT / f"src/forge/1.19.2/build/libs/ecera-forge-1.19.2-{ver}.jar"),
        ("forge-1.20.1", REPO_ROOT / f"src/forge/1.20.1/build/libs/ecera-forge-1.20.1-{ver}.jar"),
        ("neoforge-1.21.1", REPO_ROOT / f"src/neoforge/1.21.1/build/libs/ecera-neoforge-1.21.1-{ver}.jar"),
        ("neoforge-26.1.2", REPO_ROOT / f"src/neoforge/26.1.2/build/libs/ecera-neoforge-26.1.2-{ver}.jar"),
        ("neoforge-26.2", REPO_ROOT / f"src/neoforge/26.2/build/libs/ecera-neoforge-26.2-{ver}.jar"),
    ]


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--cleanroom-only", action="store_true")
    parser.add_argument("--jar", type=Path)
    parser.add_argument("--target", type=str, default="")
    args = parser.parse_args()

    errors: list[str] = []
    if args.cleanroom_only or args.jar is None:
        errors.extend(audit_cleanroom())
    if args.jar is not None:
        errors.extend(audit_jar(args.jar, args.target or args.jar.stem))
    elif not args.cleanroom_only:
        for target, jar_path in default_release_jars():
            errors.extend(audit_jar(jar_path, target))

    if errors:
        for err in errors:
            print(f"ERROR: {err}", file=sys.stderr)
        return 1
    print("ALL AUDIT CHECKS PASSED")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
