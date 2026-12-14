<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> 环保纪元 (Ecolera)</h1>

<p><strong>简体中文</strong> | <a href="README.en.md">English</a></p>

![环保纪元 (Ecolera) 项目封面](assets/brand/cover.jpg)

> `main` 仅维护 4.x，3.9.9 保留在 `Legacy` 分支。4.x 需要同一游戏版本和加载器的机电纪元 4.x。请先备份旧世界，只在副本上迁移。

面向 **纪元（Era）科技模组生态** 的新能源与巨型工业扩展模组（Mod ID: `ecera`，硬前置 **机电纪元 / Machinera `mhera` 4.x**）。在部分经典高阶光伏与分子转化玩法基本还原之上，自创并拓展了精密风/水动能机组、3×3×3 巨型多方块工业机器与水煤气/天然气/沼气清洁燃气工业体系。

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

1. **高阶光伏与分子转化体系**
   - 高级 / 混合 / 终极混合 / 量子太阳能发电机（含晴/夜/雨三态图标与 4 格装备充电槽）
   - 创造模式量子发电机（总输出可调至 8,388,608 FE/t，收到红石信号时停止输出）
   - 分子重组仪（含条件配方共 27 条定义，按配方剩余需求接收 FE，默认开启 3D 等离子体核心动画）
   - 13 种独立合成材料与 3 顶太阳能头盔（完整兼容机电纪元纳米/量子套装减伤、量子头盔全能力与皮革染色）
2. **高级风力 / 水力动能发生器与转子磨损工程**
   - 耐用型（80% 动能，50% 磨损）、超频型（220% 动能，200% 磨损）、精密型（240% 动能，50% 磨损）
   - 统一机电纪元 5 种动能转子的标准寿命、浮点精确磨损累计与超风速 4× 磨损机制
3. **3×3×3 巨大机器（可扩展框架）**
   - 内置 5 台巨型多方块工业机器：巨型打粉机、巨型压缩机、巨型回收机、巨型提取机、巨型洗矿机
   - 原机 + 巨构组件合成巨大机器元件，27 块 3×3×3 堆叠自动成型
   - 3×3 输入格（9 路独立并行，每格每批最多 3 份，最高 27 份并行，支持一键切换 **9 格自动平摊开关**，兼容多原料配方对齐与自动化输入）+ 3×3 输出格 + 8 个下角访问接口与可视化权限管理 + 兼容机电纪元升级模块 + 全新科技感 GUI
4. **水煤气工业**：自带光伏+电网双供电的水煤气机（支持插入最多 2 张光伏板功率升级实现白昼 20 FE/t 自给自足）、气炉、燃气发电机
5. **天然气**：深海与冻洋海底自然生成甲烷冰矿簇，3 个甲烷冰用装罐机装入通用流体单元制成 1000 mB 天然气单元
6. **沼气**：菌种培育机（骨粉或腐肉+水→培养液，支持通用与基本培养液单元）与有机发酵机（培养液+任意食物→30×H mB 复用机电纪元 `mhera:biogas` 沼气）
7. **化学反应池联动工艺（15 组化工配方）**：覆盖水煤气/天然气/可燃冰同输入分流切换、沼气-培养基闭环回流、3 流体综合生物精炼与辐射玻璃湿法镀膜、5 物品辐射强化板与生物浸出提锂，以及无电无线磁力搅拌低温冷却液合成

## 4.x 电网与存档

太阳能发电机和燃气发电机的充电槽与外部线缆共用输出额度。专用升级槽最多放 4 片 I/O升级，每片把传输上限提高至原来的 4 倍，发电量保持不变。巨型机器的 27 个方块共用核心储能，只有推进中的通道会扣电。

旧世界请用机电纪元的离线迁移工具处理副本。旧电量与功率各乘 4 一次。分子重组仪的配方总量、已计入进度的电量和待计入电量分别保存。原有 4 个光伏充电槽与燃气发电机的 3 个槽位顺序不变。

## 支持平台

| Minecraft | 加载器 | Java | 构建命令 |
| --- | --- | ---: | --- |
| 1.21.1 | NeoForge 21.1.265 | 21 | `./gradlew :neoforge:1.21.1:jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `./gradlew :neoforge:26.1.2:jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `./gradlew :neoforge:26.2:jar` |
| 1.19.2 | Forge 43.5.0 | 17 | `./gradlew :forge:1.19.2:build :forge:1.19.2:reobfJar` |
| 1.20.1 | Forge 47.4.28 | 17 | `./gradlew :forge:1.20.1:build :forge:1.20.1:reobfJar` |

## 4.0.0 构建产物

各端构建产物如下。请搭配同端的机电纪元 4.x。

- `ecera-neoforge-1.21.1-4.0.0.jar`
- `ecera-neoforge-26.1.2-4.0.0.jar`
- `ecera-neoforge-26.2-4.0.0.jar`
- `ecera-forge-1.19.2-4.0.0.jar`
- `ecera-forge-1.20.1-4.0.0.jar`

## 授权

- 代码：`LGPL-3.0-only`（见 [LICENSE](LICENSE)）
- 原创游戏美术：`CC BY-SA 4.0`（见 [LICENSE-ASSETS](LICENSE-ASSETS)）
- 生态维护声明：纪元（Era）科技模组生态各仓库（分布于 `spectrum527`、`Alexme9125` 与 `MongolslingoNavy` GitHub 账号下）均由同一作者与维护团队（Alex9125 / Era Ecosystem）统一创作与维护，详见 [NOTICE.md](NOTICE.md)。
