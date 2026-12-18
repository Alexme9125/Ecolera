# Ecolera (`ecera`) — Canonical IDs, Packages & Inter-Module Contracts

> **Single Source of Truth for ALL modules (`core-logic`, `art-assets`, `mhera-bridge`, `solar-kinetic`, `giant-gas`, `compat-mod`, `forge-1192`, `qa-verifier`).**
> Do NOT invent different IDs, package names, or method signatures. Follow this contract verbatim.

---

## 1. Identity & Host Isolation

- **Mod ID**: `ecera`
- **Root Package**: `com.ecolera.ecera`
- **Repository Root**: `<repo-root>`
- **Machinera 4.0.0 External JAR Dir (READ-ONLY, NEVER TRACK IN GIT)**: `.mhera-libs/` or `../.mhera-libs/` (or `-Pmhera_libs_dir=<path>`)
  - `mhera-neoforge-1.21.1-4.0.0.jar`
  - `mhera-neoforge-26.1.2-4.0.0.jar`
  - `mhera-neoforge-26.2-4.0.0.jar`
  - `mhera-forge-1.19.2-4.0.0.jar`
  - `mhera-forge-1.20.1-4.0.0.jar`
- **Originality rule**: Never include decompiled third-party source code, legacy jars, or third-party original textures in this repository.
- **Host isolation (Zero-Mixin Architecture)**: Never modify Machinera source files; integrate strictly through Machinera 4.0.0 public APIs and SPI (`com.machinera.mhera.*` and `MachineraExtensionProvider`). Zero Mixins, zero refmaps, and zero private reflection (`privateLookupIn` / `setAccessible`) against Machinera.

---

## 2. Complete Registry ID Table (`ecera:*`)

### 2.1 Blocks (with matching BlockItems unless fluid block) — 40 Placeable Blocks + 3 Fluid Blocks

| Category | Registry Path | Block Class / Role | Facing / States |
| --- | --- | --- | --- |
| Solar | `advanced_solar_panel` | Solar Panel (32/4 FE/t, 128k FE, 128 FE/t output) | `facing` (H4) |
| Solar | `hybrid_solar_panel` | Solar Panel (256/32 FE/t, 400k FE, 512 FE/t output) | `facing` (H4) |
| Solar | `ultimate_hybrid_solar_panel` | Solar Panel (2048/256 FE/t, 4M FE, 2048 FE/t output) | `facing` (H4) |
| Solar | `quantum_solar_panel` | Solar Panel (16384/8192 FE/t, 40M FE, 32768 FE/t output) | `facing` (H4) |
| Creative | `quantum_generator` | Creative Quantum Generator (no recipe) | `facing` (H4), `active` |
| Transmutation | `molecular_transformer` | Molecular Transformer (3D BER + plasma core) | `facing` (H4), `active` (light 12) |
| Kinetic | `dual_kinetic_generator` | Dual-Shaft Kinetic Generator, 8,192 FE/t, 819,200 FE | `facing` (6-dir), `active` |
| Kinetic | `quad_kinetic_generator` | Four-Shaft Kinetic Generator, 32,768 FE/t, 3,276,800 FE | `active` |
| Kinetic | `quantum_kinetic_generator` | Quantum Kinetic Generator, 131,072 FE/t, 13,107,200 FE | `active` |
| Fusion | `extreme_voltage_cable` | 1,048,576 FE/t · 6 px | Six arms, `waterlogged` |
| Fusion | `superconducting_cable` | 8,388,608 FE/t · 8 px | Six arms, `waterlogged` |
| Fusion | `iridium_fluid_pipe` | 524,288 mB/t · 8 px | Six arms, `waterlogged` |
| Fusion | `reinforced_iridium_fluid_pipe` | 4,194,304 mB/t · 10 px | Six arms, `waterlogged` |
| Fusion | `fusion_core` | One core per hollow 5×5×5 cube (26 inner air blocks), 200,000,000 FE capacity | `phase` (0-3) |
| Fusion | `electromagnetic_frame` | 36 edge segments | None |
| Fusion | `fusion_casing` | 54 transparent blocks (six 3×3 outer faces) | None |
| Fusion | `fusion_control_hub` | 8 shared access points, 131,072 FE/t per hub | `phase` (0-3) |
| Fusion | `advanced_liquid_heat_exchanger` | Condensing exchanger, 65,536 HU/t | `phase` (0-3) |
| Fusion | `advanced_steam_kinetic_generator` | Condensing turbine, 1,048,576 KU/t | `phase` (0-3) |
| Adv Wind | `durable_wind_kinetic_generator` | Wind Kinetic (0.80× KU, 0.50× wear) | `facing` (H4), `active` |
| Adv Wind | `overclocked_wind_kinetic_generator` | Wind Kinetic (2.20× KU, 2.00× wear) | `facing` (H4), `active` |
| Adv Wind | `precision_wind_kinetic_generator` | Wind Kinetic (2.40× KU, 0.50× wear) | `facing` (H4), `active` |
| Adv Wind | `maglev_wind_kinetic_generator` | Integrated dynamo (10× KU, 0.25× wear, 2,048 FE/t, 4M FE) | `facing` (H4), `active` |
| Adv Wind | `quantum_wind_kinetic_generator` | Integrated dynamo (80× KU, 0.125× wear, 16,384 FE/t, 40M FE) | `facing` (H4), `active` |
| Adv Water | `durable_water_kinetic_generator` | Water Kinetic (0.80× KU, 0.50× wear) | `facing` (6-dir), `active` |
| Adv Water | `overclocked_water_kinetic_generator` | Water Kinetic (2.20× KU, 2.00× wear) | `facing` (6-dir), `active` |
| Adv Water | `precision_water_kinetic_generator` | Water Kinetic (2.40× KU, 0.50× wear) | `facing` (6-dir), `active` |
| Adv Water | `maglev_water_kinetic_generator` | Integrated dynamo (10× KU, 0.25× wear, 2,048 FE/t, 4M FE) | `facing` (6-dir), `active` |
| Adv Water | `quantum_water_kinetic_generator` | Integrated dynamo (80× KU, 0.125× wear, 16,384 FE/t, 40M FE) | `facing` (6-dir), `active` |
| Giant Machine | `giant_macerator_unit` | 3×3×3 Giant Macerator Unit | `facing` (H4), `formed`, `active`, `role` (`UNFORMED/CORE/CORNER/FRONT/SHELL`) |
| Giant Machine | `giant_compressor_unit` | 3×3×3 Giant Compressor Unit | same |
| Giant Machine | `giant_recycler_unit` | 3×3×3 Giant Recycler Unit | same |
| Giant Machine | `giant_extractor_unit` | 3×3×3 Giant Extractor Unit | same |
| Giant Machine | `giant_ore_washer_unit` | 3×3×3 Giant Ore Washing Plant Unit | same |
| Water Gas | `water_gas_machine` | Water Gas Machine (solar 8 FE/t, up to 20 FE/t w/ 2× PV upgrades and FE input) | `facing` (H4), `active` |
| Gas Industry | `gas_furnace` | Gas Furnace (50 mB gas/item, 100t) | `facing` (H4), `active` |
| Gas Industry | `gas_generator` | Gas Generator (512 FE/t base output, 64,000 FE buffer) | `facing` (H4), `active` |
| Natural Gas | `methane_ice_cluster` | Methane Ice Cluster (seafloor ore, iron pickaxe+, light 4) | default |
| Biogas | `culture_incubator` | Culture Incubator (bonemeal/rotten_flesh+100mB water→100mB culture_medium) | `facing` (H4), `active` |
| Biogas | `organic_fermenter` | Organic Fermenter (50mB culture_medium+food→30mB×H mhera:biogas) | `facing` (H4), `active` |
| Fluid Blocks | `water_gas`, `natural_gas`, `culture_medium` | LiquidBlock (no BlockItem) | fluid level |

### 2.2 Standalone Items — 25 Items

| Category | Registry Path | Notes |
| --- | --- | --- |
| Solar Crafting (13) | `sunnarium`, `sunnarium_part`, `sunnarium_alloy`, `irradiant_uranium`, `enriched_sunnarium`, `enriched_sunnarium_alloy`, `irradiant_glass_pane`, `iridium_iron_plate`, `reinforced_iridium_iron_plate`, `irradiant_reinforced_plate`, `iridium_ingot`, `mt_core`, `quantum_core` | Independent items; `iridium_ingot` in `#c:ingots/iridium` / `#forge:ingots/iridium`; uranium ingot reuses `mhera:uranium_ingot` (`#c:ingots/uranium` / `#forge:ingots/uranium`) |
| Solar Helmets (3) | `advanced_solar_helmet`, `hybrid_solar_helmet`, `ultimate_hybrid_solar_helmet` | Electric helmets; hybrid & ultimate dyeable (vanilla `dyed_color` / `display.color` + upgrade color preservation) + full quantum helmet abilities |
| Giant Component (1) | `megastructure_component` | Mid-tier crafting item (`orig machine + megastructure_component -> giant_*_unit`) |
| Gas Upgrade (1) | `pv_power_upgrade` | Water Gas Machine upgrade (`stacksTo(2)`, +6 FE/t top PV each, max 2 effective → 20 FE/t daytime self-sufficiency) |
| Named Cells (4) | `water_gas_cell`, `natural_gas_cell`, `culture_medium_cell`, `basic_culture_medium_cell` | Full 1000 mB fluid cells (biogas reuses `mhera:biogas_cell`); emptying returns `mhera:fluid_cell` (or `mhera:empty_cell` for `basic_culture_medium_cell`) |
| Buckets (3) | `water_gas_bucket`, `natural_gas_bucket`, `culture_medium_bucket` | Standard fluid buckets (`mhera:biogas_bucket` already exists in Machinera!) |

### 2.3 Fluids — 3 New Fluids + 1 Reused Machinera Fluid

| Fluid ID | Flowing ID | Density | Viscosity | Temp | Light | ARGB Tint | Tags |
| --- | --- | ---: | ---: | ---: | ---: | --- | --- |
| `ecera:water_gas` | `ecera:flowing_water_gas` | -400 | 400 | 310 | 2 | `0xD89BD0D6` | `c:water_gas`, `ecera:gas_fuel` |
| `ecera:natural_gas` | `ecera:flowing_natural_gas` | -600 | 350 | 290 | 0 | `0xC888D4FF` | `c:natural_gas`, `ecera:gas_fuel` |
| `ecera:culture_medium` | `ecera:flowing_culture_medium` | 1020 | 1800 | 300 | 1 | `0xE84CC77A` | `c:culture_medium` |
| `mhera:biogas` (REUSED) | `mhera:flowing_biogas` | (Machinera) | (Machinera) | (Machinera) | (Machinera) | (Machinera) | `c:biogas`, `ecera:gas_fuel` |

---

## 4.x electrical data

Forge and NeoForge use `fe` for machine energy and `pending_fe` for ungenerated fuel credit. The molecular transformer stores `total_fe`, `energy_used_fe` and `energy_in_fe` independently as signed 64-bit values. The quantum generator saves `production_fe` as an integer rate. Solar helmets use `ecera_fe` in Forge NBT and the `ecera:fe` NeoForge component. Use the offline migrator on a copy of a 3.9.9 save. Convert electrical values once at 4 FE per legacy unit. Keep HU, KU, ticks and fluid volumes unchanged.

## 3. Core Pure-Java Domain API (`src/common`, Java 17)

Package root: `com.ecolera.ecera.common` (MUST compile with Java 17 and have ZERO Minecraft / NeoForge / Forge / Machinera imports!).

1. `com.ecolera.ecera.common.solar`:
   - `SolarTier` defaults match the four panel rows in §2.1. The output allowance covers both charging slots and external transfer.
   - `SkyCondition` (enum: `NONE`, `NIGHT`, `RAIN`, `DAY`) — note `RAIN` generates `nightPower` and displays dedicated rain icon!
   - `SolarPanelEngine` updates its sky condition every 128 ticks. The four charge slots retain indices 0–3. Index 4 accepts up to four I/O upgrades, each multiplying the transfer limit by four.
   - `QuantumGeneratorEngine` exposes a single total output of 0–8,388,608 FE/t, defaulting to 2,048 FE/t. A redstone signal suspends output.
   - `MolecularTransformerEngine` accepts `max(0, totalFe - energyUsed - energyIn)` at most. `inject` and `receive` return the amount accepted. Simulation is read-only. Full output pauses intake. The menu synchronizes total, paid, last-tick and pending FE as four separate 64-bit fields.
   - `SolarHelmetSpec` (enum: `ADVANCED`, `HYBRID`, `ULTIMATE_HYBRID`) + `SolarHelmetEngine` (per-stack/per-player state, charging order: feet → legs → chest → offhand → main inventory → self).
2. `com.ecolera.ecera.common.kinetic`:
   - `RotorSpec` (enum: `WOOD("mhera:wooden_rotor", 10_800, 60, 70, 5, 4, false)`, `BRONZE("mhera:bronze_rotor", 86_400, 75, 100, 7, 4, true)`, `IRON("mhera:iron_rotor", 86_400, 75, 100, 7, 4, true)`, `STEEL("mhera:steel_rotor", 172_800, 90, 120, 9, 6, true)`, `CARBON("mhera:carbon_rotor", 604_800, 110, 150, 11, 8, true)`).
   - `KineticMachineTier` (enum: `STANDARD(1.0, 1.0)`, `DURABLE(0.80, 0.50)`, `OVERCLOCKED(2.20, 2.00)`, `PRECISION(2.40, 0.50)`, `MAGLEV(10, 0.25)`, `QUANTUM(80, 0.125)`).
   - `ShaftBank` samples loaded neighbors once per tick. `KineticDynamo` shares a single output allowance across the FE grid and external capabilities. An empty buffer accepts up to the rated KU/t and each KU credits 1 FE.
   - `RotorWearAccumulator` — fractional wear accumulator; every 20 active ticks adds `(overWind ? 4.0 : 1.0) * tier.wearMultiplier()`, returns whole durability points to deduct (`int`).
3. `com.ecolera.ecera.common.giant`:
   - `GiantMachineKind` (enum/registry extensible via `GiantMachineSpec`: `MACERATOR`, `COMPRESSOR`, `RECYCLER`, `EXTRACTOR`, `ORE_WASHER`).
   - `GiantCornerPort` (enum of 8 horizontal lower-corner ports: `FRONT_LEFT`, `FRONT_RIGHT`, `BACK_LEFT`, `BACK_RIGHT`, `LEFT_FRONT`, `LEFT_BACK`, `RIGHT_FRONT`, `RIGHT_BACK` — mapped cleanly from structure facing + corner block offset `(dx, dy=0, dz)` + world `Direction`!).
   - `PortAccessMode` (enum: `FULL(0)`, `INPUT(1)`, `OUTPUT(2)`, `BLOCKED(3)`) + `GiantPortPermissions` (16-bit packed int, 2 bits per port, default all `FULL`).
   - `GiantMachineEngine` advances up to nine lanes, each with a default batch of three. Charge only active lanes. The default reserve is max(128,000 FE, 27 × cost per operation). Each storage upgrade adds 40,000 FE. The entire structure shares its transfer allowance and only its core persists energy.
   - `MultiblockGeometry` — pure coordinate math finding 3×3×3 bounding box & bottom-center core position from any unit block.
4. `com.ecolera.ecera.common.gas`:
   - `GasFuelSpec` and the gas fuel registry determine heat values. Water gas, natural gas, biogas and hydrogen provide 40, 40, 64 and 24 FE/mB respectively.
   - `WaterGasEngine` uses 4,000 FE, 100 mB of water and one coal dust per 1,000 mB of water gas in 200 ticks. Its panel generates 8 FE/t in daylight plus 6 FE/t for each of at most two PV upgrades.
   - `GasFurnaceEngine` — `50 mB` of any `GasFuelSpec` per smelted item; base `100 tick/item`; overclocker accelerates ticks while preserving exact `50 mB/item` total gas cost.
   - `GasGeneratorEngine` uses a 16,000 mB tank and a 64,000 FE buffer. The four fuels supply 128, 256, 128 and 256 FE/t respectively. Slot 3 accepts up to four I/O upgrades. Cables and charging use the same 512 FE/t base output allowance.
   - `CultureIncubatorEngine` — `1 bonemeal or rotten_flesh + 100 mB water + 800 FE / 100t -> 100 mB culture_medium` (16,000 FE buffer, 4,096 FE/t base input, 8,000 mB water & culture tanks).
   - `OrganicFermenterEngine` — `50 mB culture_medium + any food with nutrition H > 0 + 800 FE / 100t -> 30 * H mB mhera:biogas` (16,000 FE buffer, 4,096 FE/t base input, 8,000 mB culture tank, 16,000 mB biogas tank).
5. `com.ecolera.ecera.common.config`:
   - `EceraConfigDefaults` — all solar, kinetic, giant machine, and gas/biogas balance defaults.

---

## 4. Extensibility APIs & Machinera 4.0.0 Zero-Mixin Bridges

### 4.1 Ecolera Public Extension API & SPI (`com.ecolera.ecera.api`)

1. **Common SPI (`src/common`, Java 17)**:
   - `EceraExtensionProvider` (auto-discovered via `ServiceLoader` / `META-INF/services/com.ecolera.ecera.api.EceraExtensionProvider`) and `EceraApi` facade exposing all open registries:
     - `GasFuelRegistry` (+ datapacks `data/*/ecera_gas_fuels/*.json`, strictly preserving third-party `fluidId`)
     - `GasProcessRegistry` (+ datapacks `data/*/ecera_gas_recipes/*.json` for Water Gas Machine, Culture Incubator, Organic Fermenter)
     - `GiantMachineRegistry` + `GiantMachineSpec` (custom input/output fluid specs) + `GiantStructureValidator` (heterogeneous 3×3×3 multiblocks)
     - `EceraRotorRegistry` + `EceraRotorDefinition` (full `ns:path` 3D blade textures, bidirectional bridge with Machinera `RotorRegistry`) + `KineticTierRegistry`
     - `SolarTierRegistry` + `SolarHelmetRegistry` + `MolecularTransformerRegistry` (`registerAddon` across reloads)
2. **Platform Contracts (`com.ecolera.ecera.api`)**:
   - `EceraSolarHelmet` (extends `EceraElectricItem` / `EuItem` and `EceraArmorSuitBridge` / `ArmorEffects.SuitPiece`)
   - `EceraTelemetryProvider` (polymorphic Jade / WTHIT / TOP tooltips; FE & KU lines deferred to Machinera `EuBuffer` & `WorldKineticSource` probes to prevent HUD duplication)
   - `EceraMachineUpgrade` (custom electrical, fluid, item, redstone, and PV solar upgrades)
   - `Ecolera.EceraModule` SPI across both NeoForge and Forge 1.19.2.

### 4.2 Machinera 4.0.0 Public Bridge Integration (`com.ecolera.ecera.bridge`, Zero Mixins)

1. **`EceraMachineraExtension`** (`META-INF/services/com.machinera.mhera.api.MachineraExtensionProvider`):
   - Runs once during Machinera init (before capability registration) to register:
     - 4 named fluid cells via `CellFamily.registerNamedCell(...)` (`CellPlatform` handles Forge/NeoForge item fluid capabilities natively)
     - 8 Compressor recipes via `ProcessingMachine.registerAddon("compressor", ...)`
     - Metal Former Extruding & Canner Bottling recipes via `WorkshopRecipeRegistry.registerAddon(...)`
     - Chemical Reaction Pool addon recipes via `ChemicalReactionRecipes.registerAddon(...)`
     - Clean gas fuels (`ecera:water_gas`, `ecera:natural_gas` + tags) via `FluidFuelRegistry` for Machinera's Semifluid & Fluid Heat Generators
     - 5 Giant Machine + Gas Furnace catalysts via `MheraRecipeViewerApi.registerCatalyst(...)`
     - Bidirectional `EceraRotorRegistry` ↔ `com.machinera.mhera.power.RotorRegistry` shared rotor bus
2. **Public Contract Inheritance (zero Mixins)**:
   - `EceraPowerConnectable extends CableConnectable` (implemented by electrical blocks)
   - `AdvancedKineticBlockEntity` implements `EceraKineticSource` and `WindMeterTarget`. Maglev and Quantum use `IntegratedKineticBlockEntity` with one internal FE buffer, shared output limits and no external KU draw.
   - `EceraElectricItem extends EuItem` + unified `EuItems` calls (implemented by `SolarHelmetItem`)
   - `EceraArmorSuitBridge extends ArmorEffects.SuitPiece` (Nano / Quantum complete-suit integration)
   - `GiantRecipeAdapter` queries `ProcessingMachine`, `WorkshopRecipeRegistry.recipesFor(ORE_WASHER)`, `WorkshopRecipeRegistry.isExcludedFromRecycling(stack)`, and `CellPlatform.containsFluid(stack)` directly with zero reflection or TSV fallbacks.
   - Upgrade IDs aligned to `com.machinera.mhera.content.UpgradeIds.*`.

---

## 5. Texture & GUI Asset Paths (`assets/ecera/...`)

All paths strictly lowercase `[a-z0-9/._-]`:
- Block textures: `assets/ecera/textures/block/<name>.png` (with `_top`, `_bottom`, `_side`, `_front`, `_front_active`, `_port_full`, `_port_in`, `_port_out`, `_port_blocked`, etc.)
- Item textures use `assets/ecera/textures/item/<name>.png`. Solar helmets use 16×16 icons. Hybrid and Ultimate Hybrid dye the shell on `layer0` and keep the visor, lights and solar cells on the fixed-color `_overlay.png` on `layer1`.
- Solar helmets use identical 128×64 head textures in `assets/ecera/textures/models/armor/<tier>_layer_1.png` and `assets/ecera/textures/entity/equipment/humanoid/<tier>.png`. The tiers are `advanced_solar` (Nano), `hybrid_solar` and `ultimate_hybrid_solar` (Quantum). Both Quantum variants include a matching `_overlay.png` in each directory.
- Fluid textures: `assets/ecera/textures/block/fluid/<fluid>_still.png` & `<fluid>_flow.png` (with `.mcmeta` animation)
- 3D MT model textures: `assets/ecera/textures/entity/molecular_transformer.png`, `plasma.png` (4×4 grid), `particles.png` (8×8 grid)
- GUI textures:
  - `assets/ecera/textures/gui/solar_panel.png` (194×168, includes sun/moon/rain icons + energy bar)
  - `assets/ecera/textures/gui/fusion_plant.png` (250×246, shared tanks and five burn rates)
  - `assets/ecera/textures/gui/quantum_generator.png` (176×193)
  - `assets/ecera/textures/gui/molecular_transformer.png` (220×193)
  - `assets/ecera/textures/gui/shaft_dynamo.png` (228×212, six shaft readings, input and output meters, buffer)
  - `assets/ecera/textures/gui/kinetic_generator.png` (176×166, LCD + rotor durability bar + tier badge)
  - `assets/ecera/textures/gui/giant_machine.png` (256×236, redesigned Machinera blue-slate sci-fi layout: 3×3 input with 9 micro-progress bars, central FE core + optional 64k mB water column, 3×3 output, 4 upgrade slots, battery slot, side access gear button + 8-corner port matrix overlay!)
  - `assets/ecera/textures/gui/water_gas_machine.png` (176×180, solar status + water/gas dual tanks + coal dust + cell slots + upgrades)
  - `assets/ecera/textures/gui/gas_furnace.png` (176×166, gas tank + blue flame gauge + input/output/cell + upgrades)
  - `assets/ecera/textures/gui/gas_generator.png` (176×166, gas tank + FE bar + charge and I/O slots + cell slots)
  - `assets/ecera/textures/gui/culture_incubator.png` (176×180, water/culture tanks + bonemeal + cell slots + upgrades)
  - `assets/ecera/textures/gui/organic_fermenter.png` (176×180, culture/biogas tanks + food + container return + cell slots + upgrades)
- Lang: `assets/ecera/lang/en_us.json`, `assets/ecera/lang/zh_cn.json`
