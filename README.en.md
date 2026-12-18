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

## Disable speculative technology

At world creation, open **Game Rules → Miscellaneous** and turn on **Disable speculative technology**. This rule defaults to off. For an existing world, close it or stop the server, then set `disableImaginaryGameplay=true` in the save’s `serverconfig/ecera-world.properties`. Set it to `false` to restore the content. The file is created on first launch and can also be prepared before a dedicated server starts. Commands and `/reload` cannot change the setting during play.

The rule hides the quantum solar and fusion advancements and removes the following items from creative inventory and crafting recipes.

- The quantum core, quantum solar panel, quantum kinetic generator, and both maglev and quantum wind and water generators.
- The fusion core, control hub, electromagnetic frame, casing, advanced steam kinetic generator and advanced liquid heat exchanger.
- Both iridium fluid pipes, the extreme-voltage cable and the superconducting cable.

The creative quantum generator and giant energy hub remain available. Existing stacks and blocks stay in the save. Restricted equipment and lines stop working. While the rule is on, restricted blocks do not drop themselves when broken.

## Key Features

1. **High-Tier Photovoltaics & Molecular Transmutation**
   - Advanced / Hybrid / Ultimate Hybrid / Quantum Solar Panels (clear/night/rain sky indicators and 4 equipment charging slots)
   - Creative Quantum Generator (adjustable up to 8,388,608 FE/t across all faces, disabled by redstone)
   - Molecular Transformer (27 recipe definitions including conditional recipes, accepting only the remaining FE for the current recipe)
   - 13 crafting materials and 3 Solar Helmets (full Machinera Nano/Quantum suit damage-reduction integration, full Quantum Helmet abilities, and leather dyeing)
2. **Wind and Water Power**
   - Fit iron plates and rubber for a Durable turbine (0.8× output, half wear) or a motor, redstone and a circuit for an Overclocked turbine (2.2× output, double wear). Either upgrades to Precision (2.4× output, half wear). These three models feed an adjacent Kinetic Generator.
   - Dual-Shaft, Four-Shaft and Quantum Kinetic Generators draw from two opposing faces, four horizontal faces or any of the six faces, respectively. Each KU becomes one FE. Total output is capped at 8,192, 32,768 or 131,072 FE/t. Leave a face free for a cable. Each buffer holds five seconds of generation at full load.
   - Combine a Precision turbine and its Kinetic Generator to build a Maglev unit. Surround a Quantum Core with eight matching Maglev units for the Quantum model. Both connect directly to cables. Maglev produces up to 2,048 FE/t at 25% rotor wear and Quantum up to 16,384 FE/t at 12.5% wear.
   - Keep the rotor disc clear. Wind above the rotor’s safe speed quadruples wear. Water wheels need at least half the disc submerged in water connected to a river or ocean.
3. **3×3×3 Giant Machines (Extensible Multiblock Framework)**
   - Five industrial megastructures: Giant Macerator, Giant Compressor, Giant Recycler, Giant Extractor, and Giant Ore Washing Plant
   - Craft machine units from base machines + Megastructure Components; stack 27 units in a 3×3×3 cube to auto-form
   - 3×3 input matrix (9 independent parallel lanes, up to 3 operations per batch per lane = 27 concurrent operations, with a one-click **9-slot auto-spread toggle** for multi-ingredient recipes and automation), 3×3 output matrix, 8 lower-corner access ports with visual per-port permissions, full Machinera upgrade support, and a dedicated widescreen tech GUI
4. **Water Gas Industry**: Dual solar + FE grid powered Water Gas Machine (accepts up to 2 PV Power Upgrades for 20 FE/t daytime self-sufficiency), Gas Furnace, and Gas Generator
5. **Natural Gas**: Naturally generated Methane Ice Clusters on deep ocean and frozen ocean seafloors; can 3 clusters with a Universal Fluid Cell into a 1000 mB Natural Gas Cell
6. **Biogas**: Culture Incubator (bone meal or rotten flesh + water → Culture Medium, supporting both universal and basic cells) and Organic Fermenter (Culture Medium + any food → 30×H mB reusing Machinera `mhera:biogas`)
7. **Chemical Reaction Pool Synergy (15 Recipes)**: Same-input branching for water gas / natural gas / methane ice, 40% culture-medium biogas recycling, 3-fluid integrated syngas biorefinery and wet irradiant glass coating (Fluid Tank Expansion), 5-item wet irradiant reinforced plate and bioleaching slag lithium recovery (Item Tray), plus methane-ice cryo coolant synthesis

## Fusion reactor

Craft a Fusion Reactor Core with a Generator in the middle of the crafting grid to earn “Toward the Dream”. Build a hollow 5×5×5 cube with the core at its center and the 26 spaces around it left empty as air. Place a Fusion Control Hub at each corner and three Electromagnetic Frames between each pair of adjacent corners. Fill the central 3×3 square of each outer face with transparent casings, for 54 casings in total.

1. Process sulfur dust, hydrogen and water in Machinera’s Heated Chemical Reaction Pool for heavy water. Use heavy water as a moderator in a running Nuclear Reactor and collect superheavy water. Electrolyze each water grade separately, then mix equal volumes of deuterium and tritium in a Chemical Reaction Pool at room temperature.
2. Open any corner hub. All eight share the fuel, water and steam tanks and a 200,000,000 FE buffer. Each hub accepts up to 131,072 FE/t. Supply fusion fuel and water or distilled water, select a steam type and ignite. The five-second ignition pulse costs 100,000,000 FE. A stopped reactor can return unused FE to the grid.
3. The five controls on the right set the burn rate to 100%, 80%, 60%, 40% or 20%, even during operation. At full power the reactor uses 1 mB of fuel per second to produce 1,152,000 mB/t of superheated steam or an average of about 3,141,818 mB/t of regular steam. Every 100 mB of steam requires 1 mB of water. Stop and drain the steam tank before switching steam types.
4. Place an Advanced Steam Turbine against a hub and attach several kinetic generators to it. An Advanced Liquid Heat Exchanger can supply nearby heat consumers instead. Both return distilled water. Use several machines in parallel at full power or reduce the burn rate to match the pipes.

An empty supply tank or blocked outlet pauses production. Restore flow within ten seconds to resume. A longer interruption or an incomplete structure shuts down the reactor. Fusion reactors never explode.

### Fusion wiring and piping

| Line | Limit per segment | Use |
| --- | ---: | --- |
| Extreme Voltage Cable | 1,048,576 FE/t | Feed all eight control hubs from one trunk |
| Superconducting Cable | 8,388,608 FE/t | Combine the output of several kinetic generators |
| Iridium Alloy Fluid Pipe | 524,288 mB/t | Supply water or fuel, or carry one steam branch |
| Reinforced Iridium Alloy Fluid Pipe | 4,194,304 mB/t | Extract steam directly or combine branches of the same diameter |

Each corner has three exterior faces. Preload fuel and use one face per hub for each of power, water and steam. For continuous refueling, dedicate one of the water lines to fuel instead. One iridium alloy pipe can cover the peak water demand of 31,419 mB/t if the source can keep up.

Put injection nozzles on water and fuel pipes facing the hubs to prevent steam backflow. Iridium alloy pipes fit medium lines. Reinforced pipes fit large lines. To change diameter, use an intermediate tank with an extraction nozzle on the downstream pipe. Use injection nozzles where steam enters downstream machines and separate lines for condensate. Regular steam peaks at 3,141,900 mB/t and needs at least six iridium alloy branches. Superheated steam needs three. One reinforced pipe can take either output directly. Size the downstream equipment, return lines and electrical load accordingly.

## Multiblock storage

Build a solid 3×3×3 cube of 27 matching frames. Right-click any exterior face to open the menu. Empty the machine before dismantling it. Replace broken frames with matching blocks to resume operation.

- The Item Compressor/Decompressor draws 4 FE/t. Install containers on the Boxes tab. Each slot adds room for 64 pieces, so one chest adds 1,728. Each tool counts as one. On the Items tab, Shift-click your inventory to deposit, left-click to take a stack or right-click for one. Withdrawals remain available during outages.
  - The four bottom corners have eight item ports. Click the gear beside your inventory or sneak and right-click a port with an empty hand. Choose both directions, input only, output only or off. Each direction has four filter slots. An empty row allows all items. Pipes only access the Items tab.
- Assemble a Giant Energy Hub from 27 Giant Energy Hub Components. Shift-click up to 1,728 rechargeable batteries or crystals into the hub. Each adds its full capacity and current charge. Left-click to take empty stacks first or right-click to fill and take a single cell.
  - Use the gear to configure each of the eight bottom corner ports for input, output, both or neither. Each port starts at 512 FE/t in each direction. Each I/O upgrade quadruples the rate. Four upgrades still provide 131,072 FE/t per port. Seven raise it to 8,388,608 FE/t. With eight independent Superconducting Cables, the hub can transfer 67,108,864 FE/t in each direction.
- Craft each Giant Fluid Tank block with the matching Machinera tank and a Megastructure Component. The assembly holds 30 times the original volume. Check the level through the glass and transfer fluid with pipes, buckets or cells.

## Advancements

Collect an Ecolera material or machine to reveal 18 advancements covering solar power, kinetic generators, gas, fusion and multiblocks. Assemble 27 matching units and open the giant machine to earn “All 27 in Place”. For “Solids and Liquids”, open both an assembled Item Compressor/Decompressor and a Giant Fluid Tank.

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

## 4.1.0 build artifacts

Each build requires Machinera 4.x for the corresponding platform.

- `ecera-neoforge-1.21.1-4.1.0.jar`
- `ecera-neoforge-26.1.2-4.1.0.jar`
- `ecera-neoforge-26.2-4.1.0.jar`
- `ecera-forge-1.19.2-4.1.0.jar`
- `ecera-forge-1.20.1-4.1.0.jar`

## License

- Source code: `LGPL-3.0-only` (see [LICENSE](LICENSE))
- Original game artwork: `CC BY-SA 4.0` (see [LICENSE-ASSETS](LICENSE-ASSETS))
- Ecosystem maintainers: All Era tech mod ecosystem repositories (hosted across `spectrum527`, `Alexme9125`, and `MongolslingoNavy` on GitHub) are authored and maintained by the same maintainer team (Alex9125 / Era Ecosystem). See [NOTICE.md](NOTICE.md).
