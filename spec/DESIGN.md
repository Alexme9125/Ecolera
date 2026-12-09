# 环保纪元（Ecolera）设计规格与实施计划

> **项目定位**：面向纪元（Era）科技模组生态的新能源与巨型工业扩展模组（[Ecolera](https://github.com/Alexme9125/Ecolera)，硬前置 [Machinera](https://github.com/spectrum527/Machinera) `mhera` v2.0.1+）。  
> **创作原则**：全部代码与程序化美术均由项目贡献者独立原创编写，风格对齐机电纪元工业蓝灰视觉体系；任何外部二进制依赖均隔离在仓库目录之外，不纳入 Git 仓库。

---

## 1. 工程基础与四平台同步架构

| 项目 | 约定 |
| --- | --- |
| 正式名称 | 环保纪元（Ecolera） |
| Mod ID / 资源命名空间 | `ecera` |
| Java 包名 / Maven Group | `com.ecolera.ecera` |
| 开源许可 | 代码 `LGPL-3.0-only`；原创游戏美术 `CC BY-SA 4.0` |
| 依赖宿主 | `mhera`（Machinera 2.0.1+，**不修改 Machinera 本体任何文件**） |
| 同步发行目标（四平台） | **NeoForge 1.21.1**（Java 21）· **NeoForge 26.1.2**（Java 25）· **NeoForge 26.2**（Java 25）· **Forge 1.19.2**（Java 17） |
| 联动模组 | **JEI** · **EMI** · **Jade** · **WTHIT** · **The One Probe (TOP)** · 通用标签（`c:` / `forge:`）与 `FoodProperties` 食物自动兼容 |

### 1.1 仓库目录布局

采用与 Machinera 同构的**逻辑核心与平台适配分层**，最大化共享代码并把 1.19.2 / 1.21.1 / 26.1.2 / 26.2 差异收束在薄适配层：

```text
ecolera/
├── spec/                         # 行为规格与数值总表
├── assets-gen/                   # Python/Pillow 程序化像素美术与数据生成器
├── assets/ecera/                 # 原创美术产出（textures / lang / sounds / gui / era_wiki）
├── src/
│   ├── common/                   # 纯 Java 17 领域逻辑（无 MC/Loader 依赖，可全量 JUnit 单测）
│   │   ├── solar/                # 太阳能板状态机、量子发电机多包数学、分子重组仪进度机
│   │   ├── kinetic/              # 转子磨损曲线、风/水系数模型（耐用/超频/精密）
│   │   ├── giant/                # 3×3×3 多方块校验、9 路×3 份并行调度、8 下角接口权限位图
│   │   └── gas/                  # 水煤气机、气炉、燃气发电机、菌种培育、有机发酵状态机
│   ├── minecraft/shared/         # 跨 MC 版本共享逻辑（BlockEntity/Menu/Recipe/Mixin Hook 接口）
│   ├── neoforge/
│   │   ├── shared/               # NeoForge 1.21.1 & 26.x 共用注册、Mixin、CAP、联动
│   │   ├── pre-26.2/             # 1.21.1 / 26.1.2 屏幕绘制适配
│   │   ├── 1.21.1/               # NeoForge 21.1.265 适配层 + Mixin
│   │   ├── 26.x/                 # 26.1.2 & 26.2 共用适配层
│   │   ├── 26.1.2/               # NeoForge 26.1.2.128 目标
│   │   └── 26.2/                 # NeoForge 26.2.0.95 目标
│   ├── forge/
│   │   ├── shared/               # Forge 1.19.2 & 1.20.1 共享核心逻辑（~87%+ 共享率）
│   │   ├── metadata/             # Forge 共享 SPI 与 WTHIT 元数据
│   │   ├── 1.19.2/               # Forge 43.5.0 / Java 17 适配层
│   │   └── 1.20.1/               # Forge 47.4.28 / Java 17 适配层
│   └── test/                     # JUnit 核心合约测试 + 游戏内回归测试
└── gradle/                       # 统一五端 Gradle 9.2.1 主工程 + 可选联动依赖定义
```

> **构建策略说明**：NeoForge 三目标（1.21.1 / 26.1.2 / 26.2）与 Forge 双目标（1.19.2 / 1.20.1）均在根目录同一 Gradle 9.2.1 主工程下通过 ModDevGradle 2.0.148（`net.neoforged.moddev` 与 `net.neoforged.moddev.legacyforge`）一键统一构建。编译期引用本地 `.mhera-libs/`（或 `../.mhera-libs/`，不入仓）中对应五端版本的 Machinera 3.0.0 JAR（包名 `com.machinera.mhera`），零 Mixin、通过 `MachineraExtensionProvider` SPI 原生联动。

---

## 2. 不修改 Machinera 2.0.1 本体的 Mixin 无缝对接层

通过 6 组精准、低侵入的 Mixin + 公共桥接接口，让 Ecolera 与现行 Machinera 2.0.1（`com.machinera.mhera`）完全原生融合：

| # | 桥接目标（Machinera 2.0.1） | 桥接接口 / 注入点 | 达成效果 |
| --- | --- | --- | --- |
| M1 | `CableBlock`（NeoForge `gameplay.CableBlock` / Forge `forge.content.CableBlock`） | `EceraPowerConnectable` 标记接口注入 `updateConnection` / `connects` | Ecolera 所有发电/用电方块（含巨大机器 3×3×3 外表面）与机电纪元全部线缆视觉+物理无缝连线；BE 直接实现 `WorldPowerPort`、`EuBuffer`、`MachineAccessTarget` 并走 `WorldEnergy.connect/disconnect` |
| M2 | `WorkshopKinetic` | `EceraKineticSource` 接口注入 `WorkshopKinetic.convert` | `mhera:kinetic_generator` 原生抽取 6 台高级风/水动能机输出的 KU（Machinera 本体已原生实现 5 种转子的标准耐久度、风/水机磨损与 Tooltip，Ecolera 维护 6 台高级动能机的倍率磨损） |
| M3 | `CellFamily` + `TransportPlatform` + `WorkshopCells` | 流体单元扩展表注入 `admits`、`resultingPath`、`readCellFluid`、`withCellContents` | ① `mhera:empty_cell`（基本液体单元）接纳 `ecera:culture_medium`，满 1000 mB 自动转为 `ecera:basic_culture_medium_cell`；② `mhera:fluid_cell`（通用流体单元）满 1000 mB 水煤气/天然气/培养液自动转为对应命名单元（沼气直接复用 `mhera:biogas_cell`），倒空还原为空单元 |
| M4 | `WorkshopPlans` / `WorkshopRecipes` + `ProcessingRecipes` | 动态配方注入点（装罐机、压缩机、金属成型机挤出模式） | ① `mhera:canner`（装瓶模式）、`mhera:solid_canner`、`mhera:classic_canner` 原生支持 `3×甲烷冰 + 1×通用流体单元 → 1×天然气单元`；② `mhera:compressor` & `mhera:metal_former` 原生支持高阶光伏铱锭（`ecera:iridium_ingot`）与铀锭（复用 `mhera:uranium_ingot`）配方 |
| M5 | `PortableGear` + `ArmorEffects`（及 Forge `ForgeGear`） | `EceraElectricItem` + `EceraArmorSuitBridge` | ① 3 顶太阳能头盔可放入 Machinera MFSU/MFE/CESU/BatBox 充电槽、站上充电座、被充电电池充电；② 高级太阳能头盔视同纳米头盔、混合/终极太阳能头盔视同量子头盔，完整参与 Machinera 纳米/量子整套减伤判定 |
| M6 | `TopProbe` / 独立注册 | 注册 `ecera` 的 TOP Provider + Jade Plugin + WTHIT Plugin + JEI Plugin + EMI Plugin | 探针精准显示 EU 储量/发电量、KU 动能/转子余寿、多气体储罐、巨大机器 9 路进度与下角端口权限 |

---

## 3. 玩法一：高阶光伏与分子转化体系

### 3.1 机器清单与数值（全部独立方块 ID）

| ID | 中文名 | 英文名 | 白天 EU/t | 夜间/雨天 EU/t | 储能 (EU) | 输出 Tier（单包上限） | 特殊行为 |
| --- | --- | --- | ---: | ---: | ---: | --- | --- |
| `ecera:advanced_solar_panel` | 高级太阳能发电机 | Advanced Solar Panel | 8 | 1 | 32,000 | Tier 1 (32) | 4 格充电槽（支持为头盔与电动工具充电）；晴/夜/雨三态图标；六面输出 |
| `ecera:hybrid_solar_panel` | 混合太阳能发电机 | Hybrid Solar Panel | 64 | 8 | 100,000 | Tier 2 (128) | 同上 |
| `ecera:ultimate_hybrid_solar_panel` | 终极混合太阳能发电机 | Ultimate Hybrid Solar Panel | 512 | 64 | 1,000,000 | Tier 3 (512) | 同上 |
| `ecera:quantum_solar_panel` | 量子太阳能发电机 | Quantum Solar Panel | 4,096 | 2,048 | 10,000,000 | Tier 5 (8,192) | 昼夜比 2:1；Tier 5 输出与充电 |
| `ecera:quantum_generator` | 量子发电机 | Quantum Generator | 可调（默认 512） | — | 无缓存 | 可调 Tier 1–5 + MAX (Tier 6 = 32,768) | **仅创造模式获取（无生存配方）**；多包输出 `N = ceil(P / P_tier)`；红石反相（有信号停机）；GUI ±1/10/100（Shift ±5/50/500）；非玩家放置自动激活与非法包校验 |
| `ecera:molecular_transformer` | 分子重组仪 | Molecular Transformer | — | — | 按当前配方动态需求 | 受电无上限（Tier 14，不爆炸） | 1 输入 + 1 输出；数据包 JSON 配方（22 条内置默认）；默认开启 3D 等离子体核心动画；光照 12；具备精确能量注入与满输出暂停保护 |

> **关键工程健壮性保证**：`injectEnergy` 精确收 `min(amount, wanted)` 并退回余量、完工清空剩余缓存、输出槽满时暂停结算不吞产物、`wait` 用 `int` 且上限封顶不循环闪烁、面板储能下限钳制 `>= 0`、头盔天气状态按玩家/堆叠隔离、终极头盔无序升级保留染色、`Enriched Sunnarium Alloy` 英文名规范化。

### 3.2 合成材料（13 项独立物品 ID + 复用 `mhera:uranium_ingot`）

`sunnarium`（阳光化合物）、`sunnarium_part`（小块阳光化合物）、`sunnarium_alloy`（阳光合金）、`irradiant_uranium`（光辉铀锭）、`enriched_sunnarium`（富集阳光化合物）、`enriched_sunnarium_alloy`（富集阳光合金）、`irradiant_glass_pane`（光辉玻璃板）、`iridium_iron_plate`（铱铁合金板）、`reinforced_iridium_iron_plate`（强化铱铁合金板）、`irradiant_reinforced_plate`（光辉铱铁合金板）、`iridium_ingot`（铱锭，Tag `c:ingots/iridium`）、`mt_core`（分子重组核心）、`quantum_core`（量子核心）；铀锭直接复用 Machinera 本体 `mhera:uranium_ingot`（Tag `c:ingots/uranium`）。

### 3.3 三顶太阳能头盔

| ID | 中文名 | 昼/夜发电 | Tier | 容量 (EU) | 传输 (EU/t) | 护甲与套装联动 | 专属功能 |
| --- | --- | --- | ---: | ---: | ---: | --- | --- |
| `ecera:advanced_solar_helmet` | 高级太阳能头盔 | 8 / 1 | 3 | 1,000,000 | 3,000 | 等效纳米头盔（参与纳米套减伤，800 EU/点） | 靴→腿→胸→副手→背包→自身充能；不可染色 |
| `ecera:hybrid_solar_helmet` | 混合太阳能头盔 | 64 / 8 | 4 | 10,000,000 | 10,000 | 等效量子头盔（参与量子套减伤，2,000 EU/点） | 全套充能 + **完整量子头盔能力**（水下补氧、清毒/清凋零/清除辐射、自动食用背包罐头喂食）+ 皮革标准染色与升级保色 |
| `ecera:ultimate_hybrid_solar_helmet` | 终极混合太阳能头盔 | 512 / 64 | 4 | 10,000,000 | 10,000 | 等效量子头盔（参与量子套减伤，2,000 EU/点） | 同混合太阳能头盔 + 更高发电速率；无序升级自混合头盔时保留颜色 |

### 3.4 分子重组仪内置 22 条数据包配方 & 机器配方 & 配置

- **22 条默认 MT 配方**：完整内置 22 条分子转化配方（凋灵骷髅头→2.5亿EU→下界之星；铁锭→900万EU→铱矿；下界岩→7万EU→火药×2；沙→5万EU→沙砾；泥土→5万EU→黏土；木炭→6万EU→煤炭；萤石粉→100万EU→小块阳光化合物；萤石→900万EU→阳光化合物；黄/蓝/红羊毛→50万EU→萤石/青金石块/红石块；煤炭→900万EU→工业钻石；工业钻石→100万EU→钻石；以及青金石→蓝宝石、红石→红宝石、钛→铬粉/锭、下界石英→赛特斯石英、铜→镍、锡→银、银→金、金→铂，外模组条目通过 `c:`/`forge:` 条件标签自动启用或静默跳过）。
- **机电纪元机器注入配方（6 条）**：压缩机 `铱矿→铱锭`、`铀矿/粉碎铀/净化铀/浓缩铀燃料→铀锭`；挤出机 `强化铱板→铱锭`。
- **配置项**：四档面板昼夜功率/储量/Tier、量子发电机默认产能/Tier、头盔是否仅充护甲、`hardRecipes`（默认 `true`）、`easySolarRecipe`（默认 `false`）、各主配方禁用开关、客户端 `drawMolecularTransformerCore`（默认 `true`）。

---

## 4. 玩法二：高级风力 / 水力动能发生器（6 台机器 + 转子标准磨损）

### 4.1 动能转子标准耐久与磨损基准

为机电纪元 5 种转子统一标准运行耐久度（单位：运行秒数 = 每 20 tick 正常扣 1 点）：

| 转子物品 | 标准耐久（点 / 现实寿命） | 风力安全上限 (MCW) | 说明 |
| --- | ---: | ---: | --- |
| `mhera:wooden_rotor`（木转子） | **10,800**（3 小时） | 60 | 仅风力机可用 |
| `mhera:bronze_rotor`（青铜转子） | **86,400**（24 小时） | 75 | 风/水通用 |
| `mhera:iron_rotor`（铁转子） | **86,400**（24 小时） | 75 | 风/水通用 |
| `mhera:steel_rotor`（钢转子） | **172,800**（48 小时） | 90 | 风/水通用 |
| `mhera:carbon_rotor`（碳转子） | **604,800**（168 小时 / 7 天） | 110 | 风/水通用 |

- **磨损公式**：仅在转子有有效输出（KU > 0 且旋转）时累积磨损；每 20 tick 基准增量 `baseWear = (风力超上限 ? 4.0 : 1.0)`；实际增量 `wear = baseWear × 机器磨损倍率`。使用浮点小数累计器（存档保存）确保 `0.5×` 精确无舍入损失；耐久归零时转子破碎移除；物品 Tooltip 显示剩余耐久百分比与预计剩余小时数。

### 4.2 六台高级动能发生器参数与合成定位

风力沿用 Machinera 净空与高度/风况模型（水平四向），水力沿用 Machinera 轮盘浸水、净空与河/海/深海自然水体连通模型（六向），统一通过 `EceraKineticSource` 对接 `mhera:kinetic_generator`（4 KU = 1 EU），均带 3D 旋转转子渲染与升级后专属蓝灰/色标机身。

| 系列 | ID（风 / 水） | 动能系数 | 转子磨损倍率 | 科技阶段与合成配方思路 |
| --- | --- | ---: | ---: | --- |
| **耐用型** | `ecera:durable_wind_kinetic_generator`<br>`ecera:durable_water_kinetic_generator` | **80%**（-20%） | **50%**（-50%） | **中期（略高于普通）**：原版风/水动能发生机 + 高级合金 ×4 + 钢板 ×2 + 橡胶 ×2（强调抗疲劳减震轴承） |
| **超频型** | `ecera:overclocked_wind_kinetic_generator`<br>`ecera:overclocked_water_kinetic_generator` | **220%**（+120%） | **200%**（+100%） | **中期（略高于普通）**：原版风/水动能发生机 + 超频升级 ×2 + 电动马达 ×2 + 高级电路板 ×2 + 铜线圈 ×2 |
| **精密型** | `ecera:precision_wind_kinetic_generator`<br>`ecera:precision_water_kinetic_generator` | **240%**（+140%） | **50%**（-50%） | **后期（未到 UU 阶段）**：高级机械外壳 + 耐用型或超频型（或原机）+ 强化铱板 ×2 + 阳光合金 ×2 + 碳板 ×2 + 兰波顿水晶 ×1 + 高级电路板 ×1（可经分子重组仪造铱与阳光化合物，完全无需 UU 物质） |

---

## 5. 玩法三：巨大机器（3×3×3 多方块 + 可扩展框架）

### 5.1 扩展架构与首版 5 台巨型机器

核心抽象为 `GiantMachineType` 注册表 + `GiantRecipeAdapter` 策略接口（后续新增巨型感应炉、巨型离心机、巨型成型机等仅需注册一条定义与贴图即可零改动接入）：

| 元件方块 ID | 中文名 | 对应原机 | 单份默认基准（耗时 / EU/t） | 特殊行为 |
| --- | --- | --- | --- | --- |
| `ecera:giant_macerator_unit` | 巨型打粉机元件 | `mhera:macerator` | 300t / 2 EU/t | 实时复用机电纪元打粉机配方（含数据包/Tag） |
| `ecera:giant_compressor_unit` | 巨型压缩机元件 | `mhera:compressor` | 300t / 2 EU/t | 实时复用机电纪元压缩机配方（含铱/铀锭） |
| `ecera:giant_recycler_unit` | 巨型回收机元件 | `mhera:recycler` | 45t / 1 EU/t | 复用回收黑名单，**每份独立 1/8 概率产出废料** |
| `ecera:giant_extractor_unit` | 巨型提取机元件 | `mhera:extractor` | 300t / 2 EU/t | 实时复用机电纪元提取机配方 |
| `ecera:giant_ore_washer_unit` | 巨型洗矿机元件 | `mhera:ore_washing_plant` | 500t / 16 EU/t + 1000 mB 水/份 | 内置 **64,000 mB** 水储罐 + 灌水/退桶槽；多产物（纯净矿粉+小撮副产+石粉）智能合堆写入 3×3 输出格 |

### 5.2 巨构组件与多方块成型规则

- **巨构组件（`ecera:megastructure_component`）定位中期**：基础/钢构框架 + 碳板 ×2 + 高级合金 ×2 + 电子电路板 ×2 + 防爆玻璃 ×2 + 机械外壳 ×1 → 产出 **2 个**（或 1 个，保证造满 27 块元件的成本在中期工厂可稳定量产且有工业成就感；具体数量见下表）。
- **元件合成**：`1× 对应原版机器 + 1× 巨构组件`（无序合成）→ `1× 对应巨大机器元件`。
- **3×3×3 成型**：任意 27 块同类型元件堆叠为实心 3×3×3 立方体即自动成型（内部指定底层中心为逻辑核心 `CORE`，正面中心外露块为 `FRONT` 朝向显示面板并同步运行发光动画，其余 25 块为角口/外壳代理块；右键任意一块均可打开同一 GUI；成型后 5 台巨型机器拥有各自独立配色的 3×3×3 工业外观；破坏任意一块立即安全解体并掉落全部内部物品与升级）。

### 5.3 9 路独立并行（每格 3 份）与能耗/升级模型

- **槽位结构**：
  - **3×3 输入格（9 格）** + **3×3 输出格（9 格）** + **1 格放电电池槽** + **4 格标准升级槽**（巨型洗矿机额外提供 1 格水容器输入槽 + 1 格空容器返还槽）。
- **9 路独立并行**：
  - 每个输入格维护独立的 `progress[0..8]` 与 `batchSize[0..8]`。
  - 启动该格时，计算可并发份数 `batch = min(3, availableInput / recipeInputCount, outputCapacityForBatch)`（若仅有 1 份或 2 份原料，按实际 `1` 或 `2` 份正常开工；满 3 份及以上按 `3` 份一批处理！）；叠加超频升级的 `operations` 还可进一步加速。
  - **总能耗**：本 tick 正在推进的 9 路活跃总份数之和 `M = sum(activeBatch[i])`，扣电 `M × upgradedEnergyPerTick`（满载无升级打粉机 = 27 × 2 = 54 EU/t；巨型洗矿机满载 = 27 × 16 = 432 EU/t）。
  - **基础电压等级**：**HV（Tier 3，512 EU/t）**，基础缓存 `max(32_000, 27 × singleReserve)`，兼容变压器升级（可达 Tier 4/5+）、超频升级、储电升级、物品/流体弹出与拉入升级、红石反相升级。

### 5.4 八个下角访问接口与全新科技感 GUI

- **接口几何**：3×3×3 底层（`y=0`）共有 4 个角块（前左 FL、前右 FR、后左 BL、后右 BR），每个角块朝外的 2 个水平面构成 **前左/前右、后左/后右、左前/左后、右前/右后 共 8 个下角访问接口**（外观上渲染专属金属端口框与输入蓝/输出橙/双通青/禁用灰指示灯）。
- **权限管理**：每个接口面独立配置 4 种模式：**双通（Full）/ 仅输入（Input）/ 仅输出（Output）/ 禁用（Blocked）**，物品与流体遵循同一接口权限与 Machinera 槽位自动化规则（自动入料仅进合法输入格/电池格，自动出料仅取输出格/空容器格；同步兼容 Machinera 管道抽吸嘴/注入嘴及同面升级避让）。
- **供电**：EU 线缆可接入 3×3×3 **任意外表面**。
- **全新大尺寸科技风 GUI（`256×236` 蓝灰钢板 + 青光监测屏）**：
  - 左侧：3×3 蓝色工业输入矩阵（9 格每格下方带 3 像素青色独立微进度条 + 份数角标 `×1/×2/×3`）；
  - 中部：科技感能源核心柱（EU 实时读数 & 当前活跃总份数 `M/27`）+ 巨型洗矿机专属 64,000 mB 水柱与容器槽 + 主流动箭头指示；
  - 右侧：3×3 橙框输出矩阵 + 4 格标准升级槽 + 电池槽；
  - 右外侧标签按钮：一键切换**「8 下角接口权限俯视矩阵」弹窗**（直观标注前/后/左/右 8 个下角端口，点击循环切换 禁用/仅入/仅出/双通，与 Machinera 齿轮按钮语言风格统一）。

---

## 6. 玩法四、五、六：水煤气、天然气与沼气工业

### 6.1 流体与流体单元体系

| 流体 ID | 中文名 | 视觉特征与属性 | 通用单元（1000 mB） | 基本单元（1000 mB） | 标签 |
| --- | --- | --- | --- | --- | --- |
| `ecera:water_gas` | 水煤气 | 淡青灰微光气体（密度 -400、上升扩散感） | `ecera:water_gas_cell`（水煤气单元） | — | `c:water_gas` / `ecera:gas_fuel` |
| `ecera:natural_gas` | 天然气 | 冰蓝清澈气体（密度 -600） | `ecera:natural_gas_cell`（天然气单元） | — | `c:natural_gas` / `ecera:gas_fuel` |
| `ecera:culture_medium` | 培养液 | 翠绿生物营养液（密度 1020） | `ecera:culture_medium_cell`（培养液单元） | `ecera:basic_culture_medium_cell`（基本培养液单元） | `c:culture_medium` |
| `mhera:biogas`（复用） | 沼气 | 复用 Machinera 本体沼气 | `mhera:biogas_cell`（直接复用 Machinera 沼气单元） | — | `c:biogas` / `ecera:gas_fuel` |

> 所有流体均配齐流体方块与铁桶（除已存在的 `mhera:biogas_bucket`），在装罐机/储罐/管道中与 `mhera:fluid_cell`（及培养液对 `mhera:empty_cell`）100% 互通。

### 6.2 机器参数总表（全部支持 Machinera 管道、六面权限 `MachineAccessTarget` 与 TOP/Jade）

| ID | 中文名 | 工艺与核心参数 | 供电 / 输出 | 储罐 & 槽位 | 科技阶段与合成 |
| --- | --- | --- | --- | --- | --- |
| `ecera:water_gas_machine` | 水煤气机 | `100 mB 水 + 1 煤粉` → `1000 mB 水煤气`；单次 **1,000 EU / 200 tick** | 自带顶部光伏板白天 **2 EU/t**（可插最多 2 张 `ecera:pv_power_upgrade` 光伏板功率升级，每张 +1.5 EU/t，最高达 **5 EU/t** 白昼自给自足），同时支持 **LV (Tier 1)** 电网供电；支持 4 格升级槽 | 水罐 8,000 mB + 水煤气罐 8,000 mB；煤粉输入槽 + 水/气通用单元灌装槽 | **前中期**：基础机械外壳 + 太阳能发电机 + 通用流体单元 ×2 + 基础电路板 ×2 + 铁板 ×3 |
| `ecera:gas_furnace` | 气炉 | 烧炼任意熔炉配方，每件固定耗 **50 mB** 水煤气 / 天然气 / 沼气；基础 **100 tick/件** | 纯燃气驱动（无 EU 需求）；支持 4 格升级槽（超频/弹出/拉入，超频按 IC2 比例提速并增加对应单件耗气或维持总耗气——**按单件仍耗 50 mB、仅加速至更高 mB/t，不额外浪费燃料**） | 燃气罐 8,000 mB；原料/产物/单元卸气槽 | **前中期**：铁炉 + 基础机械外壳 + 通用流体单元 ×2 + 基础电路板 + 铁板 ×4 |
| `ecera:gas_generator` | 燃气发电机 | **水煤气**：10,000 EU/1000mB @ **32 EU/t**<br>**天然气**：10,000 EU/1000mB @ **64 EU/t**<br>**沼气**：16,000 EU/1000mB @ **32 EU/t** | 输出 **MV (Tier 2, 128 EU/t)**，内部缓存 **16,000 EU**，六面输出 + 1 格充电槽 | 燃气罐 16,000 mB；单元卸气/退空槽 | **前中期**：基础机械外壳 + 火力发电机 + 通用流体单元 ×2 + 电动马达 + 高级/基础电路板 ×2 + 铜导线 ×2 |
| `ecera:culture_incubator` | 菌种培育机 | `1 骨粉或腐肉 + 100 mB 水` → `100 mB 培养液`；单次 **200 EU / 100 tick**（2 EU/t） | 输入 **LV (Tier 1)**，支持 4 格升级槽 | 水罐 8,000 mB + 培养液罐 8,000 mB；骨粉/腐肉输入槽 + 单元灌装槽（同时接受通用流体单元与基本液体单元，满 1000 mB 灌出对应命名单元） | **前中期**：基础机械外壳 + 玻璃 ×3 + 通用流体单元 ×2 + 基础电路板 + 铜板 ×2 |
| `ecera:organic_fermenter` | 有机发酵机 | `50 mB 培养液 + 任意含 FoodProperties（饥饿值 H > 0）物品` → `30 × H mB mhera:biogas`；单次 **200 EU / 100 tick**（2 EU/t）；带容器食物（蘑菇煲/蜂蜜瓶等）自动返还空碗/空瓶 | 输入 **LV (Tier 1)**，支持 4 格升级槽 | 培养液罐 8,000 mB + 沼气罐 16,000 mB；食物输入槽 + 空容器返还槽 + 单元灌装槽 | **前中期**：基础机械外壳 + 发酵机/铜板 ×2 + 通用流体单元 ×2 + 基础电路板 ×2 + 强化玻璃 ×2 |

### 6.3 天然气：甲烷冰矿簇世界生成与装罐

- **方块 ID**：`ecera:methane_ice_cluster`（中文：**甲烷冰** / 矿簇实体块）
- **生成群系**：深海全变种（`deep_ocean`、`deep_lukewarm_ocean`、`deep_cold_ocean`、`deep_frozen_ocean`）与冻洋（`frozen_ocean`）的海底表层/浅层泥沙、沙砾与海底基岩上方沉积层，以 3–7 块晶簇形态分布（兼容 1.19.2 / 1.21.1 / 26.x 世界生成数据包 `BiomeModifier` + `PlacedFeature`）。
- **采集与物理属性**：需要**铁镐及以上**挖掘，直接掉落 `ecera:methane_ice_cluster` 方块本身（不吃时运增产，避免与水煤气/沼气失衡）；水下散发微弱冰蓝光（光照等级 4）；半透明晶簇质感；离开水体或高温环境下稳定保存不自毁。
- **装罐工艺**：`3× 甲烷冰 + 1× 通用流体单元 (mhera:fluid_cell)` 放入 Machinera 的任意装罐机（`mhera:canner` 装瓶模式 / `mhera:solid_canner` / `mhera:classic_canner`）→ `1× 天然气单元 (ecera:natural_gas_cell, 1000 mB ecera:natural_gas)`。

---

## 7. 原创美术视觉规范（对齐 Machinera 工业蓝灰风格）

基于 Machinera 工业蓝灰视觉规范（主钢灰 `#727d8b`、亮斜边 `#d6dee6`、暗槽底 `#39424f`、深蓝 LCD `#131e28` / `#0e323c`），全部资源由 `assets-gen/` 统一程序化生成并输出标准 PNG + mcmeta：

- **高阶光伏与分子转化**：采用 Machinera 精致斜切金属框 + 高对比度光伏晶格（高级=深蓝晶格+冷银框；混合=深钴+淡金纹；终极混合=紫黑星晶+铱银边；量子=青白量子光脉+动态微闪；分子重组仪=高精 3D 机械支柱 + 青白旋转能量环与呼吸粒子核心）。
- **高级风/水动能机**：沿用 Machinera 风/水机机械壳体语言，分别以**青铜绿防磨环（耐用）**、**橙红涡轮散热栅（超频）**、**钛白鎏金精密环（精密）**做清晰视觉分级。
- **巨大机器（3×3×3）**：5 台巨型机器在未成型元件与成型后 3×3×3 外壳/角口/正面中心动画显示面板上全面差异化（打粉机=工业钢+黄黑警示条与颚齿通风口；压缩机=深枪灰+钴蓝液压压梁；回收机=钢壳+翠绿回收色带与碎料百叶；提取机=暖钢+铜黄树脂管道与黄铜饰边；洗矿机=深海灰蓝+水青液压管与水尺条），底层 4 角 8 个接口带发光颜色边框（蓝=入、橙=出、青=双通、灰=禁）；全新 256×236 科技感 GUI。
- **燃气与生物能源线**：水煤气机顶部内嵌光伏阵+双视窗储气罐；气炉蓝焰玻璃炉膛；燃气发电机双涡轮+蓝绿表盘；甲烷冰晶莹冰蓝水合物晶簇；菌种培育机透明玻璃培菌柱；有机发酵机翠绿生物罐。

---

## 8. 分阶段实施与四平台验证计划

| 阶段 | 交付内容 | 验收标准 |
| --- | --- | --- |
| **Phase 1：工程骨架与纯逻辑核心** | 搭建多平台 Gradle 架构（NeoForge 1.21.1/26.1.2/26.2 + Forge 1.19.2），完成 `src/common` 全模块状态机与数学模型 | `common` Java 17 编译通过；JUnit 合约测试 100% 通过（覆盖太阳能昼夜雨、量子多包、MT 精准注入、转子磨损 50/100/200%、巨大机器 9×3 并行与 8 端口权限、水煤气/气炉/燃气机/菌种/有机发酵全公式） |
| **Phase 2：Machinera 2.0.1 Mixin 桥接层** | 实现 M1–M6 六组 Mixin（线缆连线、动能接口与转子标准磨损、基本/通用流体单元扩展、装罐与压缩/挤出配方注入、电动护甲充电与套装联动） | NeoForge 1.21.1 与 Forge 1.19.2 加载真实 Machinera 2.0.1 JAR 启动无 Mixin 报错，跨模组电/动/液/甲互通验证通过 |
| **Phase 3：原创美术与数据生成管线** | 编写 `assets-gen/` 管线，产出全部方块/物品/流体/盔甲/GUI/模型/世界生成/配方/中英文语言文件 | 资源校验脚本 0 缺失引用、0 大写/非法路径、中英文本地化 100% 覆盖、像素风格与 Machinera 一致 |
| **Phase 4：六大玩法完整实现（1.21.1 主验收）** | 完成高阶光伏与分子转化、6 台高级风/水动能机、5 台 3×3×3 巨大机器（含科技风 GUI 与 8 端口权限）、水煤气/天然气/沼气全链与海底甲烷冰生成 | 1.21.1 编译打包通过，完整玩法单测 + 服务端/客户端集成验收通过 |
| **Phase 5：联动模组集成** | 实现 JEI、EMI、Jade、The One Probe 插件与外部通用 Tag 兼容 | 各联动编译与运行时按需加载正常（无对应模组时不崩溃） |
| **Phase 6：四平台同步打包与回归验证** | 完成 NeoForge 26.1.2、26.2 与 Forge 1.19.2 适配层、Mixin 对齐、四平台独立打包与跨平台验证 | 四个发行 JAR 全部成功构建并产出校验清单与交接报告 |
