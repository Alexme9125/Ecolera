<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> Ecolera (环保纪元)</h1>

<p><a href="README.md">简体中文</a> | <strong>English</strong></p>

![Ecolera project cover](assets/brand/cover.jpg)

> `main` tracks 4.x, and the `Legacy` branch preserves 3.9.9. Pair 4.x with Machinera 4.x on the same Minecraft version and loader. Back up older worlds first and migrate only a copy.

Ecolera (`ecera`) is a clean-energy and multiblock industrial addon for the Era tech mod ecosystem, requiring Machinera (`mhera` 4.x). Alongside high-tier solar panels and molecular transmutation, it adds wind and water kinetic turbines, clean fuel-gas production, 3×3×3 multiblock processing and storage machines, and a 5×5×5 fusion reactor.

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

## Core features

1. High-tier photovoltaics and molecular transmutation: Advanced, Hybrid, Ultimate Hybrid, and Quantum Solar Panels, a Creative Quantum Generator, a Molecular Transformer with 27 recipe definitions, and three Solar Helmets compatible with Machinera Nano and Quantum armor mechanics.
2. Wind and water kinetic power: Durable, Overclocked, and Precision kinetic turbines paired with Dual-Shaft, Four-Shaft, and Quantum Kinetic Generators, plus integrated Maglev and Quantum wind and water generators that connect directly to cables.
3. 3×3×3 multiblock processing and storage: Giant Macerator, Compressor, Recycler, Extractor, and Ore Washing Plant with nine parallel lanes, alongside the Item Compressor/Decompressor, Giant Energy Hub, and Giant Fluid Tank.
4. Clean fuel gases and chemical recipes: Water Gas Machine, Gas Furnace, and Gas Generator; ocean-floor Methane Ice clusters for natural gas canning; Culture Incubator and Organic Fermenter biogas production; and 15 addon recipes for Machinera's Chemical Reaction Pool.
5. Fusion reactor and high-capacity lines: Deuterium-tritium fuel produced from heavy and superheavy water drives a hollow 5×5×5 Fusion Reactor generating regular or superheated steam, supported by the Advanced Steam Turbine, Advanced Liquid Heat Exchanger, Extreme Voltage and Superconducting Cables, and Iridium Alloy Fluid Pipes.

Worlds can optionally enable the "Disable speculative technology" game rule to hide quantum-tier solar, fusion, and high-tier conduit items. Structure layouts, machine stats, and piping details are documented in [spec/DESIGN.md](spec/DESIGN.md) and in the in-game Wikiera handbook.

## Supported platforms and builds

Install the matching Machinera 4.x build for the same Minecraft version and mod loader.

| Minecraft | Loader | Java | Build command | Artifact |
| --- | --- | ---: | --- | --- |
| 1.19.2 | Forge 43.5.0 | 17 | `./gradlew :forge:1.19.2:build :forge:1.19.2:reobfJar` | `ecera-forge-1.19.2-4.1.0.jar` |
| 1.20.1 | Forge 47.4.28 | 17 | `./gradlew :forge:1.20.1:build :forge:1.20.1:reobfJar` | `ecera-forge-1.20.1-4.1.0.jar` |
| 1.21.1 | NeoForge 21.1.265 | 21 | `./gradlew :neoforge:1.21.1:jar` | `ecera-neoforge-1.21.1-4.1.0.jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `./gradlew :neoforge:26.1.2:jar` | `ecera-neoforge-26.1.2-4.1.0.jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `./gradlew :neoforge:26.2:jar` | `ecera-neoforge-26.2-4.1.0.jar` |

## License and notice

- Source code is licensed under `LGPL-3.0-only` (see [LICENSE](LICENSE)).
- Original game artwork is licensed under `CC BY-SA 4.0` (see [LICENSE-ASSETS](LICENSE-ASSETS)).
- All Era ecosystem repositories across the `spectrum527`, `Alexme9125`, and `MongolslingoNavy` GitHub accounts are developed and maintained by the same team (Alex9125 / Era Ecosystem); see [NOTICE.md](NOTICE.md).
