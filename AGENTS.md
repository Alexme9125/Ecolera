# Agent 工作指引 — 环保纪元 / Ecolera (`ecera`)

> 本文件是参与 `Ecolera` 开发与重构的所有 AI Agent 的权威工程约束。**一读即开工的分阶段施工计划见 [`REFACTOR-PLAN.md`](./REFACTOR-PLAN.md)**，遗留项审计明细见 [`REFACTOR-REPORT.md`](./REFACTOR-REPORT.md)。

## 1. 项目与生态定位

- **环保纪元 / Ecolera（`ecera`）**（注：统一使用 **“环保纪元”**，不再使用旧称“绿能纪元”或 `EcoCraft 2`）是 **纪元（Era）科技模组生态** 的新能源与巨型工业扩展模组（硬前置 **机电纪元 `Machinera` / `mhera`**）。
- 玩法定位：**在部分经典高阶光伏与分子转化玩法基本还原之上，自创并拓展精密风力/水力动能机组、3×3×3 巨型多方块工业机器与水煤气/天然气/沼气清洁燃气工业体系**。
- **严禁事项**：
  1. 严禁读取工作区外层遗留的 `../asp-research/`、`../.ic2-libs/` 或第三方 JAR，严禁搬运反编译代码。
  2. 严禁在 `README*`、`NOTICE.md`、`LICENSE-ASSETS`、`mods.toml` / `neoforge.mods.toml`、配置注释或百科中继续使用 `"Clean-room"`、`"洁净室重构"`、`"重绘游戏美术"`、`"Advanced Solar Panels 2"`、`"ASP"`、`"对齐经典耐久度"` 等复刻期措辞。
  3. **当前阶段保留项**：游戏内现有**机器与道具的中英文显示名称**（如 `高级/混合/终极混合/量子太阳能发电机`、`分子重组仪`、`阳光化合物 Sunnarium`、`光辉铀锭` 等）**暂不修改**。

## 2. 纪元（Era）模组生态统一规范表

行文中禁止将 `mhera` 全大写写作 `MHERA`（中文写 `机电纪元`，英文写 `Machinera`，指代 ID 时写 `` `mhera` ``）：

| 正式中文名 | 正式英文名 | Mod ID | Maven Group / 目标 Java 根包名 | 主入口类 (`@Mod`) | 与本仓关系 |
|---|---|---|---|---|---|
| **机电纪元** | **Machinera** | `mhera` | `com.machinera.mhera` | `Machinera` | 硬前置依赖（JAR 置于 `../.mhera-libs/`） |
| **环保纪元** | **Ecolera** | `ecera` | `com.ecolera.ecera`（待由 `com.ecocraft2` 迁移） | `Ecolera` | **本仓** |
| **物流纪元** | **Transitera** | `trera` | `com.transitera.trera` | `TransiteraMod` / `TransiteraForgeMod` | 同生态物流扩展 |
| **经贸纪元** | **Monetera** | `mnera` | `com.monetera.mnera` | `MoneteraMod` / `MoneteraForgeMod` | 同生态经贸模组（消费铱锭等标签） |
| **计算纪元** | **Computera** | `cpera` | `com.computera.cpera` | `Computera` | 同生态计算与自动化模组 |
| **百科纪元** | **Wikiera** | `wikiera` | `com.wikiera` | `WikieraNeoForgeMod` / `WikieraForgeMod` | 自动加载 `assets/ecera/era_wiki/` |

## 3. 工程结构与多平台规范

- **NeoForge 主工程（根目录 Gradle）**：
  - `:common`（`src/common/`）：Java 17 纯核心逻辑与共用资源（`assets/ecera/`、`data/ecera/`），严禁直接引用加载器专属类。
  - `:neoforge:1.21.1`（Java 21）、`:neoforge:26.1.2` 与 `:neoforge:26.2`（Java 25）：共用代码位于 `src/neoforge/shared/`、`src/neoforge/pre-26.2/`、`src/neoforge/26.x/`。
- **Forge 1.19.2 工程（`forge-1.19.2/`）**：Java 17，通过 `reobfJar` 生成 SRG 重混淆生产包。
- **跨模组依赖顺序**：重构 `com.industrialage.ia2 -> com.machinera.mhera` 时，需先将重构后的 `Machinera` 四端 JAR 放入 `../.mhera-libs/`（或本仓配置的依赖目录），再执行本仓四端编译与 `tools/ci/audit_jars.py` 审计。
- **资源与百科规范**：修改 `assets-gen/` 生成脚本后需同步验证 `python3 assets-gen/verify_assets.py`；游戏内百科位于 `src/common/src/main/resources/assets/ecera/era_wiki/`，须保持 `zh_cn` 与 `en_us` 双语锚点 `ecera:<entry>#<section>` 完全对称。

## 4. 常用构建与验证命令

```bash
# 资源完整性校验
python3 assets-gen/verify_assets.py

# NeoForge 三端构建与单元测试
./gradlew check build

# Forge 1.19.2 构建与重混淆
./gradlew -p forge-1.19.2 build reobfJar

# 产物包静态审计
python3 tools/ci/audit_jars.py
```
