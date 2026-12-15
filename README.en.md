<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> Ecolera (环保纪元)</h1>

<p><a href="README.md">简体中文</a> | <strong>English</strong></p>

![Ecolera Project Cover](assets/brand/cover.jpg)

> `main` tracks 4.x. The `Legacy` branch preserves 3.9.9. Use Machinera 4.x on the same Minecraft version and loader. Back up older worlds and migrate only a copy.

A clean-energy and megastructure industrial expansion for the **Era Tech Mod Ecosystem** (Mod ID: `ecera`, requires **Machinera (`mhera`) 4.x**). Building on faithful support for high-tier photovoltaic generation and molecular transmutation, Ecolera introduces original precision wind/water kinetic turbines, 3×3×3 giant multiblock processing machines, and a complete water gas / natural gas / biogas clean-fuel industry.

## Gallery

Click an image to view it at full size.

<table>
  <tr>
    <td align="center">
      <a href="docs/gallery/01-machine-wall.png"><img src="docs/gallery/01-machine-wall.png" alt="Machine wall" width="260"></a><br>
      Machine wall
    </td>
    <td align="center">
      <a href="docs/gallery/02-assembled-giant-machines.png"><img src="docs/gallery/02-assembled-giant-machines.png" alt="Assembled giant machines" width="260"></a><br>
      Assembled giant machines
    </td>
    <td align="center">
      <a href="docs/gallery/en/03-gui-molecular-transformer.png"><img src="docs/gallery/en/03-gui-molecular-transformer.png" alt="Molecular Transformer" width="260"></a><br>
      Molecular Transformer
    </td>
  </tr>
</table>

<details>
<summary>More screenshots</summary>

<table>
  <tr>
    <td align="center">
      <a href="docs/gallery/en/04-gui-gas-furnace.png"><img src="docs/gallery/en/04-gui-gas-furnace.png" alt="Gas Furnace" width="260"></a><br>
      Gas Furnace
    </td>
    <td align="center">
      <a href="docs/gallery/en/05-gui-water-gas-machine.png"><img src="docs/gallery/en/05-gui-water-gas-machine.png" alt="Water Gas Machine" width="260"></a><br>
      Water Gas Machine
    </td>
    <td align="center">
      <a href="docs/gallery/en/06-gui-giant-extractor.png"><img src="docs/gallery/en/06-gui-giant-extractor.png" alt="Giant Extractor" width="260"></a><br>
      Giant Extractor
    </td>
  </tr>
</table>

</details>

## Key Features

1. **High-Tier Photovoltaics & Molecular Transmutation**
   - Advanced / Hybrid / Ultimate Hybrid / Quantum Solar Panels (clear/night/rain sky indicators and 4 equipment charging slots)
   - Creative Quantum Generator (adjustable up to 8,388,608 FE/t across all faces, disabled by redstone)
   - Molecular Transformer (27 recipe definitions including conditional recipes, accepting only the remaining FE for the current recipe)
   - 13 crafting materials and 3 Solar Helmets (full Machinera Nano/Quantum suit damage-reduction integration, full Quantum Helmet abilities, and leather dyeing)
2. **Advanced Wind & Water Kinetic Generators**
   - Durable (80% KU, 50% wear), Overclocked (220% KU, 200% wear), and Precision (240% KU, 50% wear) tiers
   - Standard rotor durability tracking across all five Machinera rotors with fractional wear accumulation and 4× over-wind wear protection rules
3. **3×3×3 Giant Machines (Extensible Multiblock Framework)**
   - Five industrial megastructures: Giant Macerator, Giant Compressor, Giant Recycler, Giant Extractor, and Giant Ore Washing Plant
   - Craft machine units from base machines + Megastructure Components; stack 27 units in a 3×3×3 cube to auto-form
   - 3×3 input matrix (9 independent parallel lanes, up to 3 operations per batch per lane = 27 concurrent operations, with a one-click **9-slot auto-spread toggle** for multi-ingredient recipes and automation), 3×3 output matrix, 8 lower-corner access ports with visual per-port permissions, full Machinera upgrade support, and a dedicated widescreen tech GUI
4. **Water Gas Industry**: Dual solar + FE grid powered Water Gas Machine (accepts up to 2 PV Power Upgrades for 20 FE/t daytime self-sufficiency), Gas Furnace, and Gas Generator
5. **Natural Gas**: Naturally generated Methane Ice Clusters on deep ocean and frozen ocean seafloors; can 3 clusters with a Universal Fluid Cell into a 1000 mB Natural Gas Cell
6. **Biogas**: Culture Incubator (bone meal or rotten flesh + water → Culture Medium, supporting both universal and basic cells) and Organic Fermenter (Culture Medium + any food → 30×H mB reusing Machinera `mhera:biogas`)
7. **Chemical Reaction Pool Synergy (15 Recipes)**: Same-input branching for water gas / natural gas / methane ice, 40% culture-medium biogas recycling, 3-fluid integrated syngas biorefinery and wet irradiant glass coating (Fluid Tank Expansion), 5-item wet irradiant reinforced plate and bioleaching slag lithium recovery (Item Tray), plus methane-ice cryo coolant synthesis

## Multiblock storage

Build a solid 3×3×3 cube of 27 matching frames. Right-click any exterior face to open the menu. Empty the machine before dismantling it. Replace broken frames with matching blocks to resume operation.

- The Item Compressor/Decompressor draws 4 FE/t. Install containers on the Boxes tab. Each slot adds room for 64 pieces, so one chest adds 1,728. Each tool counts as one. On the Items tab, Shift-click your inventory to deposit, left-click to take a stack or right-click for one. Withdrawals remain available during outages.
- Craft each Giant Fluid Tank block with the matching Machinera tank and a Megastructure Component. The assembly holds 30 times the original volume. Check the level through the glass and transfer fluid with pipes, buckets or cells.

## Advancements

Collect an Ecolera material or machine to reveal 17 advancements covering solar power, kinetic generators, gas and multiblocks. Assemble 27 matching units and open the giant machine to earn “All 27 in Place”. For “Solids and Liquids”, open both an assembled Item Compressor/Decompressor and a Giant Fluid Tank.

## Power and saves in 4.x

Solar panels and gas generators share their output allowance between item charging and cables. Their dedicated slot accepts four I/O upgrades. Each multiplies throughput by four while generation remains unchanged. All 27 blocks of a giant processing machine share the core buffer. Only lanes that advance consume power.

Machinera 4.0.0 automatically backs up and migrates a copy of a 3.2.5 or 3.9.9 world when you first open it. It scales electrical energy and power by four once. The molecular transformer saves the recipe cost, paid progress and pending intake separately. The four original solar charging slots and the three original gas generator slots retain their positions.

## Supported Platforms

| Minecraft | Loader | Java | Build Command |
| --- | --- | ---: | --- |
| 1.21.1 | NeoForge 21.1.265 | 21 | `./gradlew :neoforge:1.21.1:jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `./gradlew :neoforge:26.1.2:jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `./gradlew :neoforge:26.2:jar` |
| 1.19.2 | Forge 43.5.0 | 17 | `./gradlew :forge:1.19.2:build :forge:1.19.2:reobfJar` |
| 1.20.1 | Forge 47.4.28 | 17 | `./gradlew :forge:1.20.1:build :forge:1.20.1:reobfJar` |

## 4.0.0 build artifacts

Each build requires Machinera 4.x for the corresponding platform.

- `ecera-neoforge-1.21.1-4.0.0.jar`
- `ecera-neoforge-26.1.2-4.0.0.jar`
- `ecera-neoforge-26.2-4.0.0.jar`
- `ecera-forge-1.19.2-4.0.0.jar`
- `ecera-forge-1.20.1-4.0.0.jar`

## License

- Source code: `LGPL-3.0-only` (see [LICENSE](LICENSE))
- Original game artwork: `CC BY-SA 4.0` (see [LICENSE-ASSETS](LICENSE-ASSETS))
- Ecosystem maintainers: All Era tech mod ecosystem repositories (hosted across `spectrum527`, `Alexme9125`, and `MongolslingoNavy` on GitHub) are authored and maintained by the same maintainer team (Alex9125 / Era Ecosystem). See [NOTICE.md](NOTICE.md).
