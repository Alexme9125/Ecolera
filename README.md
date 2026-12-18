<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> 环保纪元 (Ecolera)</h1>

<p><strong>简体中文</strong> | <a href="README.en.md">English</a></p>

![环保纪元 (Ecolera) 项目封面](assets/brand/cover.jpg)

> `main` 分支仅维护 4.x，3.9.9 保留在 `Legacy` 分支。4.x 需搭配相同 Minecraft 版本与加载器的机电纪元 4.x。升级旧存档前请先备份，仅在副本上迁移。

环保纪元（Ecolera，Mod ID：`ecera`）是纪元（Era）科技模组生态的新能源与多方块工业扩展模组，前置依赖机电纪元（Machinera，`mhera` 4.x）。模组在高阶光伏与分子转化的基础上，扩展了风力与水力动能发电和清洁燃气化工，并提供 3×3×3 多方块设备与 5×5×5 热核反应堆。

## 游戏画廊

中文界面截图启用了 Modern UI；点击图片可查看原图。

<table>
  <tr>
    <td align="center">
      <a href="docs/gallery/01-machine-wall.png"><img src="docs/gallery/01-machine-wall.png" alt="设备墙" width="260"></a><br>
      设备墙
    </td>
    <td align="center">
      <a href="docs/gallery/02-assembled-giant-machines.png"><img src="docs/gallery/02-assembled-giant-machines.png" alt="组装完成的巨型机器" width="260"></a><br>
      组装完成的巨型机器
    </td>
    <td align="center">
      <a href="docs/gallery/zh-cn/01-gui-molecular-transformer.png"><img src="docs/gallery/zh-cn/01-gui-molecular-transformer.png" alt="分子重组仪（Modern UI）" width="260"></a><br>
      分子重组仪（Modern UI）
    </td>
  </tr>
</table>

## 核心内容

1. 高阶光伏与分子转化：包含高级、混合、终极混合与量子四档太阳能发电机，创造模式量子发电机，内置 27 条配方的分子重组仪，以及兼容机电纪元纳米与量子护甲特性的三款太阳能头盔。
2. 风力与水力动能机组：提供耐用、超频与精密三档动能发生机及双轴、四轴、量子动能发电机，并可进一步合成直接接线的磁悬浮与量子风力、水力发电机。
3. 3×3×3 多方块加工与存储：包含巨型打粉机、压缩机、回收机、提取机与洗矿机五台 9 路并行加工机器，以及物品压缩解压器、巨型能量枢纽和巨型流体储存器三套多方块存储设备。
4. 清洁燃气与反应池联动：涵盖水煤气机、气炉与燃气发电机，深海甲烷冰采集与天然气装罐，菌种培育机与有机发酵机沼气产线，并为机电纪元化学反应池扩展 15 组化工配方。
5. 热核反应堆与高阶管线：利用重水与超重水电解制取氘氚燃料，驱动 5×5×5 中空热核反应堆产出普通蒸汽或过热蒸汽，配套高级蒸汽动能发生机、高级流体热交换机、特高压导线、超导导线及铱合金流体管道。

创建世界时可通过“禁用假想玩法”游戏规则按需隐藏量子光伏、热核聚变及配套高阶管线。各设备的结构尺寸、配方与配管说明见 [设计规格文档](spec/DESIGN.md)，也可在游戏内安装百科纪元（Wikiera）查阅。

## 支持平台与构建

安装时需搭配同平台、同游戏版本的机电纪元 4.x。

| Minecraft | 加载器 | Java | 构建命令 | 构建产物 |
| --- | --- | ---: | --- | --- |
| 1.19.2 | Forge 43.5.0 | 17 | `./gradlew :forge:1.19.2:build :forge:1.19.2:reobfJar` | `ecera-forge-1.19.2-4.1.0.jar` |
| 1.20.1 | Forge 47.4.28 | 17 | `./gradlew :forge:1.20.1:build :forge:1.20.1:reobfJar` | `ecera-forge-1.20.1-4.1.0.jar` |
| 1.21.1 | NeoForge 21.1.265 | 21 | `./gradlew :neoforge:1.21.1:jar` | `ecera-neoforge-1.21.1-4.1.0.jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `./gradlew :neoforge:26.1.2:jar` | `ecera-neoforge-26.1.2-4.1.0.jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `./gradlew :neoforge:26.2:jar` | `ecera-neoforge-26.2-4.1.0.jar` |

## 开源协议与声明

- 源代码采用 `LGPL-3.0-only` 许可（见 [LICENSE](LICENSE)）。
- 原创游戏美术采用 `CC BY-SA 4.0` 许可（见 [LICENSE-ASSETS](LICENSE-ASSETS)）。
- 纪元生态各仓库分布在 `spectrum527`、`Alexme9125` 与 `MongolslingoNavy` 三个 GitHub 账号下，均由同一维护团队（Alex9125 / Era Ecosystem）开发维护，详见 [NOTICE.md](NOTICE.md)。
