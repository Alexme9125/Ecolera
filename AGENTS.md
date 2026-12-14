# Agent 工作指引 — 环保纪元 / Ecolera (`ecera`)

> 本文件是参与 `Ecolera` 开发与重构的所有 AI Agent 的权威工程约束。**一读即开工的分阶段施工计划见 [`REFACTOR-PLAN.md`](./REFACTOR-PLAN.md)**，遗留项审计明细见 [`REFACTOR-REPORT.md`](./REFACTOR-REPORT.md)。

## 1. 项目与生态定位

`main` 仅维护 4.x，3.9.9 保存在 `Legacy`。4.x 的能量与功率均使用 FE 和 FE/t，机电纪元的依赖范围为 `[4.0.0,5.0.0)`。I/O升级仅提升吞吐量，每片乘 4，最多生效 4 片。HU、KU、流体量与加工时长各自计量。

- **环保纪元 / Ecolera（`ecera`）**（注：统一使用 **“环保纪元”**，不再使用旧称“绿能纪元”或 `EcoCraft 2`）是 **纪元（Era）科技模组生态** 的新能源与巨型工业扩展模组（硬前置 **机电纪元 `Machinera` / `mhera`**）。
- 玩法定位：**在部分经典高阶光伏与分子转化玩法基本还原之上，自创并拓展精密风力/水力动能机组、3×3×3 巨型多方块工业机器与水煤气/天然气/沼气清洁燃气工业体系**。
- **严禁事项**：
  1. 严禁引入或搬运任何外部参考模组 JAR、第三方闭源资源或反编译代码。
  2. 严禁在 `README*`、`NOTICE.md`、`LICENSE-ASSETS`、`mods.toml` / `neoforge.mods.toml`、配置注释或百科中继续使用 `"Clean-room"`、`"洁净室重构"`、`"重绘游戏美术"`、`"Advanced Solar Panels 2"`、`"ASP"`、`"对齐经典耐久度"` 等复刻期措辞。
  3. **当前阶段保留项**：游戏内现有**机器与道具的中英文显示名称**（如 `高级/混合/终极混合/量子太阳能发电机`、`分子重组仪`、`阳光化合物 Sunnarium`、`光辉铀锭` 等）**暂不修改**。

## 2. 纪元（Era）模组生态统一规范表

行文中禁止将 `mhera` 全大写写作 `MHERA`（中文写 `机电纪元`，英文写 `Machinera`，指代 ID 时写 `` `mhera` ``）：

| 正式中文名 | 正式英文名 | Mod ID | Maven Group / 目标 Java 根包名 | 主入口类 (`@Mod`) | 与本仓关系 |
|---|---|---|---|---|---|
| **机电纪元** | **Machinera** | `mhera` | `com.machinera.mhera` | `Machinera` | 硬前置依赖（JAR 置于 `.mhera-libs/` 或 `../.mhera-libs/`，不入仓） |
| **环保纪元** | **Ecolera** | `ecera` | `com.ecolera.ecera` | `Ecolera` | **本仓** |
| **物流纪元** | **Transitera** | `trera` | `com.transitera.trera` | `TransiteraMod` / `TransiteraForgeMod` | 同生态物流扩展 |
| **经贸纪元** | **Monetera** | `mnera` | `com.monetera.mnera` | `MoneteraMod` / `MoneteraForgeMod` | 同生态经贸模组（消费铱锭等标签） |
| **计算纪元** | **Computera** | `cpera` | `com.computera.cpera` | `Computera` | 同生态计算与自动化模组 |
| **百科纪元** | **Wikiera** | `wikiera` | `com.wikiera` | `WikieraNeoForgeMod` / `WikieraForgeMod` | 自动加载 `assets/ecera/era_wiki/` |

## 3. 工程结构与多平台规范

- **统一五端主工程（根目录 Gradle 9.2.1 + ModDevGradle 2.0.148）**：
  - `:common`（`src/common/`）：Java 17 纯核心逻辑与共用资源（`assets/ecera/`、`data/ecera/`），严禁直接引用加载器专属类。
  - `:neoforge:1.21.1`（Java 21）、`:neoforge:26.1.2` 与 `:neoforge:26.2`（Java 25）：共用代码位于 `src/neoforge/shared/`、`src/neoforge/pre-26.2/`、`src/neoforge/26.x/`。
  - `:forge:1.19.2`（Forge 43.5.0 / Java 17）与 `:forge:1.20.1`（Forge 47.4.28 / Java 17）：使用 `net.neoforged.moddev.legacyforge`，共享代码位于 `src/forge/shared/`，共享 SPI/WTHIT 元数据位于 `src/forge/metadata/`，通过 `reobfJar` 输出 SRG 重混淆生产包。
- **跨模组依赖顺序**：更新 `Machinera` 依赖时，需先将对应五端 JAR 放入 `.mhera-libs/`（已加入 `.gitignore`；亦兼容 `../.mhera-libs/` 或 `-Pmhera_libs_dir`），再执行本仓五端编译与 `tools/ci/audit_jars.py` 审计。
- **资源与百科规范**：修改 `assets-gen/` 生成脚本后需同步验证 `python3 assets-gen/verify_assets.py`；游戏内百科位于 `assets/ecera/era_wiki/`，须保持 `zh_cn` 与 `en_us` 双语锚点 `ecera:<entry>#<section>` 完全对称。

## 4. 常用构建与验证命令

```bash
# 资源完整性与五端 Datagen 校验
python3 assets-gen/verify_assets.py

# 五端全量构建、单元测试与 Forge SRG 重混淆
./gradlew check build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar

# 产物包静态审计（含 5 端 0-Mixin 与 SRG 字节码检查）
python3 tools/ci/audit_jars.py
```

## 5. Release 更新说明规范

撰写 GitHub Release 或版本更新说明时，统一遵循以下写法：

- **固定分类与分条列出**：保留中英双语（`## 中文更新说明`、`## English Release Notes`、`## Artifacts & SHA-256`）。内部按 `### 新功能` / `### 调整优化` / `### 问题修复` / `### 开发优化`（英文对应 `### New features` / `### Changes` / `### Bug fixes` / `### Developer changes`）分类，只保留本次确有改动的分类。每个改动单独分条，同一大主题下可分组缩进；玩家向变动写在前三类，API/SPI、架构与构建改动归入 `开发优化`。
- **双规范去 AI 味**：定稿前依次按 `humanizer` 与 `lieflat-less-ai-tone` 技能规则审查。不给每条加 `**加粗标签**：` 装饰，不用破折号（`—`、`--`）衔接分句，不写“不是……而是……”翻案腔、提示语冒号、空转引出句、翻译腔前置壳或名词化壳子（如“完成了对……的优化”）。严格遵守信息守恒，不编造细节。
- **去掉宣传黑话、不当缩写与甲亢文案**：不使用营销吹捧与包装词（如“商业操作系统”“自主网络架构”“无缝接入”“彻底消除”“官方发行包”等），不使用内部缩写或工程代号（如 `L0`~`L5`、`S2C`、`E2E`、`QA`、`CI`、`SRG`、`JOML`、`RBAC`、PR 编号、`pack_format`、内部路径等），不堆砌单测数量、CI 绿灯数、代码复用率、零报错联调等内部验收流水账。只保留通用术语（`API`、`SPI`、`HUD`、`NBT`、`ID`、`EU`、`FE`、`mB`、`JAR`、`JEI`、`EMI`、`Jade`、`WTHIT`、`TOP`、`SHA-256`）。
- **平实准确**：用玩家和开发者一眼能看懂的平直语句，保留关键数值、兼容性说明与破坏性变更；正文命名遵守生态规范表（中文写正式中文名，英文写 `TitleCase` 正式英文名，ID 用反引号小写）。
