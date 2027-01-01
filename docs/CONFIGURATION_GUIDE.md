# 📘 森罗物语 · 国味 / 中华美食 配置与开发手册

> **服主入口**：[配置字段表、默认值、范围与重载方式](SETTINGS.md) · [本模块作物 ID 与产量设置](SETTINGS.md#planting)。下文保留 CE 行为与配方的详细写法。

> 返回主说明文档：[README.md](../README.md)

## 基本标识与前置

| 项目 | 说明 |
| --- | --- |
| **包名** | `ict.minesunshineone.chinesefood` |
| **主类** | `ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin` |
| **引导类（Bootstrap）** | `ict.minesunshineone.chinesefood.bootstrap.ChineseFoodBootstrap` |
| **主命名空间** | `kaleidoscope_chinesefood:`（另含上游竹家具物品 `kaleidoscopecookery:stripped_bamboo_*` 与冻馒头 `kaleidoscope_twilight:frozen_bun`） |
| **展示模型命名空间** | `show:kaleidoscope_chinesefood/` |
| **行为与自定义段命名空间** | `kaleidoscope_chinesefood:`（联装厨房时菜肴、茶盘、悬挂串复用 `kaleidoscopecookery:` 行为） |
| **API / 平台要求** | Minecraft `1.21.1–26.3`（Paper / Folia），Java `21+`，`kaleidoscope-lib API >= 12` |

### 🔗 必需前置与部署方式

| 前置插件 | 版本要求 | 职责 |
| --- | --- | --- |
| **CraftEngine** | `26.11` | 自定义方块、物品、配方解析与资源包分发 |
| **KaleidoscopeCookeryPlugin** | **与本插件同版本** | 提供共享核心库 `kaleidoscope-lib`、炒锅/高汤锅/蒸笼/石磨/砧板/茶壶厨具系统、`source_dish`/`source_teacup`/`hanging_string` 行为与厨房状态效果 |

### 📦 拆包安装与多包联装提示

1. **全量版（推荐）**：从 Releases 下载 `KaleidoscopeChineseFoodPlugin-<版本>.jar`（内嵌 `pack.zip` 含完整 `resourcepack/`），与上述必需前置一同放入 `plugins/` 重启即可。
2. **精简版 + 外置资源包**：从 Releases 同版本附件下载 `KaleidoscopeChineseFoodPlugin-<版本>-slim.jar` 与 `KaleidoscopeChineseFoodPlugin-<版本>-resourcepack.zip`：
   - 将 `-slim.jar` 放入 `plugins/`，启动后托管安装器会自动释放配置至 `plugins/CraftEngine/resources/kaleidoscope_chinesefood/`；
   - 将 `*-resourcepack.zip` 直接解压至 `plugins/CraftEngine/resources/`（压缩包内已包含 `kaleidoscope_chinesefood/resourcepack/` 顶层目录前缀，切勿再解压进子目录以免双重嵌套），再执行 `/ce reload all` 生成并下发资源包。
3. **升级与冲突保护**：托管安装器通过 `.kaleidoscope-managed.properties` 校验默认文件哈希；若服主手工修改了任意 `.yml`，升级时**不会覆盖你的修改**，而是在同目录生成 `.new` 文件供对照合并。
4. **方块状态上限**：多款森罗插件联装时，建议在 `plugins/CraftEngine/config.yml` 中将 `block.serverside-blocks` 调至 **`16000` 及以上**并冷启动（已有更高值请勿下调）。

---

## ⚙️ `config.yml`、指令与权限

### 插件配置（`plugins/KaleidoscopeChineseFoodPlugin/config.yml`）

`features` 是运行时玩法开关，旧配置缺项保持开启，不会改写已有配置文件。修改后执行 `/ce reload all` 或仅重载本插件 `/kcf reload`。

```yaml
features:
  mid-autumn-gift: true  # 中秋登录和重生赠送月饼，关闭不清除领取记录。
  firecracker-throwing: true  # 允许手持投掷鞭炮，不影响地面摆放和已投出的鞭炮。
  food-effects: true  # 食物效果表和月饼昼夜特殊效果，不改原版物品组件。
  lava-swimming: true  # 岩浆游泳及配套预测。
  lantern-launch: true  # 允许玩家或发射器新放飞孔明灯，不中断已有飞行。
  furniture-seating: true  # 竹凳入座，不影响已有乘客离开。
  furniture-sleeping: true  # 允许使用草床睡眠，不取消进行中的睡眠。
  chef-natural-spawn: true  # 允许自然生成厨师和村民新就职厨师，不删除已有职业及交易。

# 全服同时在飞的已加载孔明灯上限；0 表示不限。时长只影响新放飞的灯。
lantern:
  max-active: 0
  lifetime-ticks: 400  # 正整数，400 tick 约 20 秒

# Gameplay data is loaded from the CE content pack. Kitchen effect settings now belong to KaleidoscopeCookeryPlugin.

# 玩偶系列（含 CE 分类、方块、实体和配方）。修改后须完整重启服务器。
# 旧存档已有玩偶时建议先备份并设为 true；关闭不会主动清理存档。
dolls:
  enabled: false
```

- `dolls.enabled` 在启动时读取快照，控制 `doll_0` ~ `doll_5` 共 6 款民俗玩偶的方块、物品、CE 浏览器分类与合成配方；修改此项**必须完整重启服务器**才会生效（`/kcf reload` 会提示需重启）。
- 全部厨房基础效果参数统一归属于 `KaleidoscopeCookeryPlugin` 管理。

### 指令与权限

| 指令 | 说明 | 所需权限 |
| --- | --- | --- |
| `/kcf status` | 查看已加载的 `kaleidoscope_chinesefood` CE 物品数，以及 `food_effects` 中是否存在尚未找到提供者的效果 ID | 无（仅查看） |
| `/kcf recipes [设备] [页码]` | 玩家打开中华美食配方图鉴 GUI；控制台按页打印指定设备配方文本 | `kaleidoscope_chinesefood.recipe.browse`（默认 `op`） |
| `/kcfrecipe [设备]` | 快捷打开中华美食配方图鉴，可选直达设备：`pickle_jar`、`freezer`、`mooncake_mold`、`sugar_syrup`、`chef_trades`、`special_crafting` | `kaleidoscope_chinesefood.recipe.browse`（默认 `op`） |
| `/kcf give <玩家> <物品ID> [数量]` | 发放物品（省略命名空间默认 `kaleidoscope_chinesefood:`，数量 `1~64`） | `kaleidoscope_chinesefood.admin`（默认 `op`） |
| `/kcf reload` | 重载 `config.yml`（CE 配方、食物效果与厨师交易请执行 `/ce reload all`） | `kaleidoscope_chinesefood.admin`（默认 `op`） |

---

## 📁 配置目录结构与 `pack/compat/` 联装机制

玩法配置释放于 `plugins/CraftEngine/resources/kaleidoscope_chinesefood/`，包根 `pack.yml` 声明固定命名空间：

```yaml
namespace: kaleidoscope_chinesefood
version: 26.12.20
author: MineSunshineOne; original attribution in licenses/
```

```
kaleidoscope_chinesefood/
├── pack.yml                            固定 namespace，插件据此定位资源包
├── configuration/                      ← 生效的 CraftEngine 配置
│   ├── appliance/
│   │   ├── freezer.yml                 6 色双门冰箱方块（door_state 6 态）
│   │   ├── pickle_jar.yml              泡菜坛（open + waterlogged）
│   │   └── bowl_stack.yml              盘架 / 碗叠（is_wooden + waterlogged）
│   ├── block/
│   │   ├── dish_blocks.yml             8 款摆盘菜肴方块（联装厨房时由 compat/dish-blocks.yml 替换）
│   │   ├── tea_blocks.yml              2 款茶盘方块（联装厨房时由 compat/tea-blocks.yml 替换）
│   │   └── kitchen_blocks.yml          玉米串、直立/斜插裹糖金苹果串（联装时由 compat/kitchen-blocks.yml 替换）
│   ├── crop/
│   │   └── eggplant.yml                茄子作物（age 0..7，支持骨粉与镰刀范围收割）
│   ├── decoration/
│   │   ├── couplet.yml                 春联（part: lower/middle/upper）
│   │   ├── horizontal_banner.yml       横批（part: single/left/middle/right）
│   │   ├── fu_character.yml            福字（fu_state 6 态，联动门/活板门开关）
│   │   ├── kongming_lantern.yml        孔明灯（亮度 14）
│   │   ├── firecracker.yml             鞭炮方块
│   │   ├── dolls.yml                   6 款含水民俗玩偶（受 dolls.enabled 控制）
│   │   ├── salt.yml                    可堆叠盐堆（stack_count 0..3）
│   │   ├── bamboo_steamed_egg.yml      竹筒蒸蛋堆（count 1..4）
│   │   └── apple_plates.yml            金苹果果盘 & 附魔金苹果果盘（servings 0..4）
│   ├── food/
│   │   └── mooncake.yml                月饼堆方块（stack_count 0..4）
│   ├── furniture/
│   │   ├── bamboo_table.yml            2×2 剥皮竹八仙桌（part 4 格结构）
│   │   ├── bamboo_bench.yml            剥皮竹长凳（seat_block + 4 态拼接）
│   │   └── straw_bed.yml               草席床（含 $$>=26.3 / $$<26.3 双版本载体映射）
│   ├── item/                           全部物品定义及各类展示模型（dish/tea/freezer/pickle/bowl/mooncake/bench/bamboo_table/croaker/chopping 等）
│   ├── effect/
│   │   └── food_effects.yml            38+ 道中华菜肴、茶饮与小吃的食物状态效果配置
│   ├── font/
│   │   └── effect_icons.yml            岩浆游泳状态图标字形（font: kaleidoscope_chinesefood:effects）
│   ├── loot/
│   │   ├── yellow_croaker_fishing.yml  黄花鱼垂钓 20% 概率替换战利品源
│   │   └── source_materials.yml        戴草帽割草 15% 概率掉落茄子种子
│   ├── recipe/
│   │   ├── crafting.yml                基础合成（联装厨房时由 compat/kitchen-crafting.yml 替换）
│   │   ├── conditional_crafting.yml    条件合成（c:crops/corn 玉米串合成与拆解）
│   │   ├── freezer.yml                 冰箱冷藏/冷冻配方
│   │   ├── pickle_jar.yml              泡菜坛发酵配方
│   │   ├── chef_base_trades.yml        厨师村民 1~5 级基础交易（收购作物/汤品、售卖厨具/菜谱/附魔钻石菜刀）
│   │   └── chef_trades.yml             中华美食专属厨师交易（1 级收购茄子）
│   ├── compat/
│   │   └── cookery.yml                 联装厨房时自动启用：炒锅/高汤锅/蒸笼/石磨/砧板/茶壶配方、标签与 1.21.1 退还容器
│   ├── gui/
│   │   └── categories.yml              CraftEngine 物品浏览器分类目录
│   └── lang/
│       └── twilight.yml                冻馒头翻译条目
├── compat/                             ← 内置联装替换源（由托管安装器自动调度，无需手动复制）
│   ├── cookery.yml
│   ├── dish-blocks.yml
│   ├── kitchen-blocks.yml
│   ├── kitchen-crafting.yml
│   ├── kitchen-items.yml
│   └── tea-blocks.yml
└── resourcepack/                       模型、贴图、音频、语言文件与 couplet_font/freezer_progress 字体
```

### 🔀 `pack/compat/` 联装替换机制说明

安装 `KaleidoscopeCookeryPlugin` 后，`kaleidoscope-lib` 的 `ContentInstaller` 会在释放配置包时自动完成以下映射：

| 生效目标路径（`configuration/`） | 联装厨房时使用的源文件（`compat/`） | 作用 |
| --- | --- | --- |
| `configuration/item/items.yml` | `compat/kitchen-items.yml` | 启用依赖厨房的物品行为（如摆盘、茶杯、糖浆蘸取等） |
| `configuration/recipe/crafting.yml` | `compat/kitchen-crafting.yml` | 切换使用厨房食材与盖饭 `rice_bowl` 配方 |
| `configuration/block/kitchen_blocks.yml` | `compat/kitchen-blocks.yml` | 启用 `corn_ristra` 的 `kaleidoscopecookery:hanging_string` 与糖葫芦串方块 |
| `configuration/block/dish_blocks.yml` | `compat/dish-blocks.yml` | 为 8 道盘菜挂载 `kaleidoscopecookery:source_dish` 逐口食用行为 |
| `configuration/block/tea_blocks.yml` | `compat/tea-blocks.yml` | 为 2 款茶盘挂载 `kaleidoscopecookery:source_teacup` 多杯倒茶行为 |
| `configuration/compat/cookery.yml` | `compat/cookery.yml` | 释放厨房全部工作站配方、跨包标签与 `$$<1.21.2` `dish_carrier` |

> **改配置时请直接编辑 `configuration/` 下的生效文件**，改完执行 `/ce reload all` 即可；托管安装器会自动保护你的本地修改不被覆盖。

---

## 📛 命名规范与标签

### 命名空间约定

| 命名空间 / 前缀 | 用途 | 示例 |
| --- | --- | --- |
| `kaleidoscope_chinesefood:` | 主物品、方块、行为、配方、状态效果、自定义配置段与字体 | `kaleidoscope_chinesefood:pickle_jar` |
| `show:kaleidoscope_chinesefood/...` | 纯展示模型物品（实体渲染器用） | `show:kaleidoscope_chinesefood/freezer/white/down` |
| `kaleidoscopecookery:` | 复用的厨房核心行为、工作站配方原料与剥皮竹家具物品 ID | `kaleidoscopecookery:stripped_bamboo_eight_immortals_table` |
| `kaleidoscope_twilight:` | 上游联动冰品（冻馒头） | `kaleidoscope_twilight:frozen_bun` |
| `c:` | 通用跨包物品标签（玉米、鸡蛋、盐、种子、生肉） | `c:crops/corn`、`c:salt` |

### 🏷️ 物品与方块标签

| 标签 | 类别 | 说明 |
| --- | --- | --- |
| `c:crops/corn` | 物品标签 | 可选外部玉米原料接入标签；检测到带此标签的物品时，`conditional_crafting.yml` 才会注册 6 格无序合成 `corn_ristra` 及拆解配方 |
| `c:salt` / `c:eggs` | 物品标签 | 泡菜坛配方中通过 `#c:salt\|kaleidoscope_chinesefood:salt` 与 `#c:eggs\|...` 兼容外部盐与蛋类物品 |
| `c:seeds` | 物品标签 | `compat/cookery.yml` 将 `kaleidoscope_chinesefood:eggplant_seed` 注册进种子标签 |
| `kaleidoscopecookery:tea_bags` | 物品标签 | 将 `kaleidoscope_chinesefood:dianhong_tea_bag` 接入厨房茶壶茶包体系 |
| `c:foods/raw_beef` / `c:foods/raw_chicken` / `c:raw_meats` | 物品标签 | 跨包肉类食材通用标签 |
| `minecraft:mineable/pickaxe` / `minecraft:mineable/axe` / `minecraft:beds` | 方块标签 | 分别用于 6 色冰箱、剥皮竹家具、草席床 |

---

## 🎛️ 厨具、家具、装饰与行为（behaviors）配置参考

### 🧊 6 色双门冰箱 `kaleidoscope_chinesefood:freezer`

方块 ID：`freezer`（白色）、`freezer_green`、`freezer_orange`、`freezer_pink`、`freezer_light_blue`、`freezer_yellow`（`appliance/freezer.yml`）。

```yaml
blocks:
  kaleidoscope_chinesefood:freezer:
    behavior:
      type: kaleidoscope_chinesefood:freezer
    states:
      properties:
        facing: { type: 4-direction, default: north }
        door_state:
          type: string
          values: [down, down_open, up, up_open, up_down_open, up_both_open]
          default: down
```

- 上下两格双门结构：点击上半格打开**冷藏层**（对应配方 `mode: refrigerating`），点击下半格打开**冷冻层**（对应配方 `mode: freezing`）；
- 开门/关门实时同步 `door_state` 6 种组合模型，界面标题借助自定义字体 `kaleidoscope_chinesefood:freezer_progress` 绘制进度；
- 已接入 `ChineseFoodBlockHud`，搭配统一客户端增强模组注视上/下格时分别展示冷藏层或冷冻层的槽位、物品与剩余秒数。

### 🏺 泡菜坛 `kaleidoscope_chinesefood:pickle_jar`

```yaml
blocks:
  kaleidoscope_chinesefood:pickle_jar:
    behavior:
      type: kaleidoscope_chinesefood:pickle_jar
    states:
      properties:
        open: { type: boolean, default: false }
        waterlogged: { type: boolean, default: false }
```

- 最多容纳 **16 个物品**，支持含水；开盖投入原料（支持无序匹配与标签选择器），关盖后自动推进发酵进度（`ferment_time` tick）；
- 已接入 `ChineseFoodBlockHud`，可直观查看已开盖/已关盖/发酵中/发酵完成状态与剩余秒数。

### 🥣 盘架 / 碗叠 `kaleidoscope_chinesefood:bowl_stack`

- 状态属性：`facing(4)` + `is_wooden(boolean)` + `waterlogged(boolean)`；
- 最多叠放 **3 个碗**（区分瓷碗与木碗），支持含水与随朝向旋转的碰撞箱，已接入 `ChineseFoodBlockHud`。

### 🪑 2×2 剥皮竹八仙桌与剥皮竹长凳

| 家具 | 方块 ID / 物品 ID | 行为与状态属性 |
| --- | --- | --- |
| **剥皮竹八仙桌** | 方块：`kaleidoscope_chinesefood:stripped_bamboo_eight_immortals_table`<br>物品：`kaleidoscopecookery:stripped_bamboo_eight_immortals_table` | `behavior.type: kaleidoscope_chinesefood:stripped_bamboo_eight_immortals_table`<br>2×2 四格多方块，`facing(4)` + `part`（`right_bottom`/`left_bottom`/`right_top`/`left_top`）；采用透明 `minecraft:iron_trapdoor` 顶面承载摆盘菜肴，破坏任一格联动清理整桌 |
| **剥皮竹长凳** | 方块：`kaleidoscope_chinesefood:stripped_bamboo_bench`<br>物品：`kaleidoscopecookery:stripped_bamboo_bench` | 组合行为：`kaleidoscope_chinesefood:stripped_bamboo_bench` + `seat_block`（`position: 0,-0.0625,0`、`yaw: 180`）<br>`facing(4)` + `position(0..3)` 自动拼接 `single`/`left`/`middle`/`right` |

### 🛏️ 草席床 `kaleidoscope_chinesefood:straw_bed`

- 状态属性：`facing(4)` + `part`（`foot` / `head`），方块标签含 `minecraft:beds`，`bounce_restitution: 0.66`；
- 通过 `StrawBedSleep` + `StrawBedCompat` 接入完整原版入睡、躺姿与重生点逻辑；
- 跨版本双载体映射（`furniture/straw_bed.yml`）：
  - `$$>=26.3`：使用原版 `minecraft:straw_bed[facing=...,part=...,occupied=true]`；
  - `$$<26.3`：床头、床尾四向与厨房半格蒸笼共用不发光的 熄灭灵魂营火和零面模型，不再由台阶遮掉地面。单独指定草席粒子，每半床由一个静态展示按朝向绘制。旧版普通客户端使用 7/16 高的载体，服务端形状不变。

### 🧧 福字、春联与横批（`WallText` + `couplet_font`）

| 装饰方块 | 行为 Key | 状态属性与结构 |
| --- | --- | --- |
| **春联** | `kaleidoscope_chinesefood:couplet` | `facing(4)` + `part`（`lower`/`middle`/`upper`）+ `waterlogged`；纵向 2 格最多写 **7 字**、3 格最多写 **13 字** |
| **横批** | `kaleidoscope_chinesefood:horizontal_banner` | `facing(4)` + `part`（`single`/`left`/`middle`/`right`）+ `waterlogged`；横向自动拼接成组 |
| **福字** | `kaleidoscope_chinesefood:fu_character` | `facing(4)` + `waterlogged` + `fu_state`（`normal`、`left_open`、`right_open`、`door_back`、`trapdoor_bottom_open`、`trapdoor_top_open`），贴在门或活板门上时随门体开合自动联动变位 |

- **文字编辑与渲染**：
  - 春联、横批普通右键打开文字对话框（旧版使用聊天输入）。在支持虚拟告示牌的 Paper / Folia 1.21.6+ 上，手持原版羽毛右键可用原版告示牌界面快速输入，羽毛不消耗。四行按顺序合并，春联保持竖排、横批每格 4 字；快捷输入超限不覆盖原文。原文过长时回到原编辑器。需要同批厨房核心（共享库 API 17）。
  - 对春联或横批手持 `minecraft:glow_ink_sac` 切换发光金字，手持 `minecraft:ink_sac` 恢复普通黑字；
  - 文本经 `WallText` 按 Unicode 码点截断并过滤换行/非法代理项（存储 UTF-16 上限 `2048`），由 `BannerTextDisplay` 生成虚拟 `TextDisplay` 标签（每组上限 13 个，支持视距裁剪与原地元数据刷新）；
  - 字体引用 `kaleidoscope_chinesefood:couplet_font`（`assets/kaleidoscope_chinesefood/font/couplet_font.json`，指向精简书法 TTF `kaleidoscope_chinesefood:font.ttf`，`size: 13`、`oversample: 8`）。

### 🏮 孔明灯、鞭炮、玩偶与作物/桌饰

- **孔明灯**（`kaleidoscope_chinesefood:kongming_lantern`）：亮度 `14`，放置后右键放飞为上升漂浮实体（`KongmingLanterns`），并支持发射器自动放飞。
- **鞭炮**（`kaleidoscope_chinesefood:firecracker`）：右键方块摆放后用打火石点燃，对空气右键投掷（`FirecrackerItemBehavior` / `FirecrackerProjectiles`）。
- **6 款民俗玩偶**（`doll_0` ~ `doll_5`）：行为 `kaleidoscope_chinesefood:doll`，支持 `facing(4)` + `waterlogged(boolean)` 含水，由 `config.yml` 的 `dolls.enabled` 控制启停。
- **茄子作物与悬挂串**：
  - `eggplant_crop`（`age: 0..7`，叠加 `liquid_flowable_block`、`bush_block`、`kaleidoscope_chinesefood:eggplant_crop`），支持骨粉催熟（随机 +2~5 级）及厨房镰刀范围收割；戴草帽割草有 15% 概率额外掉落茄子种子（`loot/source_materials.yml`）。
  - `corn_ristra`（玉米串）：联装厨房时挂载 `kaleidoscopecookery:hanging_string` 且 `harvest_enabled: false`（保留上游不可采摘特性，支持悬挂与剪刀剪断）。
  - `candied_golden_apple_skewer_upright` / `_side`：支持插放/斜插展示与动物诱引（`CandiedSkewerTempt`）。
- **摆放与食用**：右键普通方块摆放月饼、竹筒蒸蛋、盘菜、茶饮或裹糖金苹果串，对空气长按右键吃喝。容器交互优先；茶盘添杯、糖串叠放和腌菜缸潜行开合不变。
- **可堆叠桌饰与美食方块**：`salt_block`（盐堆 `stack_count: 0..3`）、`mooncake_block`（月饼堆 `stack_count: 0..4`，配合月饼模具与中秋赠礼机制）、`bamboo_steamed_egg`（竹筒蒸蛋 `count: 1..4`）、`golden_apple_platter` / `enchanted_golden_apple_platter`（金苹果果盘 `servings: 0..4`）。

### 👨‍🍳 厨师村民职业、POI 与交易系统

- **职业与工作站**：职业 ID `kaleidoscope_cookery:chef`，由 `ChineseFoodBootstrap` 在启动阶段注册，`ChefWorkplaces` 自动将厨房炉灶 `kaleidoscopecookery:stove` 的全部方块状态映射为厨师 POI，并在世界加载和区块加载时自动修复缺失 POI。
- **交易配置段 `kaleidoscope_chinesefood:chef_trades`**（`recipe/chef_base_trades.yml` & `recipe/chef_trades.yml`）：
  ```yaml
  kaleidoscope_chinesefood:chef_trades:
    kaleidoscope_chinesefood:chef/eggplant:
      profession: kaleidoscope_cookery:chef
      level: 1                   # 村民等级 1~5
      input: kaleidoscope_chinesefood:eggplant
      input-count: 12
      result: minecraft:emerald
      result-count: 1
      max-uses: 16
      villager-xp: 2
      price-multiplier: 0.05
      # 可选：生成厨房菜谱卷轴
      # source-recipe:
      #   appliance: pot          # pot 或 stockpot
      #   result: kaleidoscopecookery:scramble_egg_with_tomatoes
      #   ingredients: [...]
      # 可选：5 级随机附魔装备（要求 input 为 minecraft:emerald 且 result-count 为 1）
      # source-enchanted-equipment: true
  ```
- **跨版本双轨适配**：
  - **MC 1.21.1–26.2**：由 `ChefTradeLegacy` 在 `VillagerTrades.TRADES` 上安装线程安全的 `DelegatingLevelMap` 包装器，重载或卸载时原子替换不可变快照，Folia 区域线程无并发竞争；
  - **MC 26.1+ / 26.3**：由 `ChefTrade26_3` 原生构建 `VillagerTrade` / `TradeCost`（自动适配 26.1–26.2 与 26.3+ 的构造器与 `TradeCost.count()` API），并在交易界面预览包中精准投影自定义物品；
  - 装有统一客户端增强模组时，通过 `chef_appearance/tracked_v1` 渲染厨师村民专属制服外观。

---

## 🥟 菜肴、茶盘、配方与食物效果系统

### 1. 摆盘菜肴（BlockEntity NBT 品质）与茶盘（`cups(10)`）

- **8 道摆盘菜肴**（`four_joy_meatballs`、`stuffed_eggplant`、`steamed_rice_rolls`、`red_rice_roll`、`yellow_croaker_tofu_soup`、`sichuan_boiled_fish`、`sichuan_boiled_pork_slices`、`yellow_croaker_soup`）：
  - 联装厨房后由 `compat/dish-blocks.yml` 启用 `kaleidoscopecookery:source_dish` 行为，方块状态仅包含 `facing(4)` 与 `bites(0..4)`，菜肴的烹饪**品质等级持久化存储在 BlockEntity NBT 中**，极大节约服务端方块状态配额。
- **2 款茶盘**（`dianhong_tea`、`hk_milk_tea`）：
  - 联装厨房后由 `compat/tea-blocks.yml` 启用 `kaleidoscopecookery:source_teacup`（`max-cups: 4`），使用紧凑 `cups` 10 态字符串属性（`1_1`、`2_1`、`2_2`、`3_1`、`3_2`、`3_3`、`4_1`、`4_2`、`4_3`、`4_4`，前缀为杯数、后缀为满杯数）。

### 2. 冰箱配方 `kaleidoscope_chinesefood:freezer_recipes`（`recipe/freezer.yml`）

```yaml
kaleidoscope_chinesefood:freezer_recipes:
  kaleidoscope_chinesefood:imported/kaleidoscope_chinesefood/freezer/freezing/blue_ice:
    mode: freezing            # refrigerating（上层冷藏）或 freezing（下层冷冻）
    ingredients:
      - minecraft:packed_ice
    result: minecraft:blue_ice
    base_time: 1800           # 基础耗时（tick）
    requires_kitchen: false   # 可选，设为 true 时仅在装有厨房插件时加载
```

> 同层（`mode` 相同）中不允许两条配方出现重叠原料，否则重载校验会报错并回滚保留上一份有效配方快照。

### 3. 泡菜坛配方 `kaleidoscope_chinesefood:pickle_jar_recipes`（`recipe/pickle_jar.yml`）

```yaml
kaleidoscope_chinesefood:pickle_jar_recipes:
  kaleidoscope_chinesefood:imported/kaleidoscope_chinesefood/pickle_jar/century_egg:
    ingredients:
      - '#c:eggs|kaleidoscopecookery:fried_egg|minecraft:egg|minecraft:turtle_egg'
      - minecraft:charcoal
      - '#c:salt|kaleidoscope_chinesefood:salt'
    result: kaleidoscope_chinesefood:century_egg
    count: 1
    ferment_time: 3600        # 发酵耗时（tick）
    requires_kitchen: true
```

内置配方：皮蛋（`century_egg`）、酸菜（`chinese_sauerkraut`）、咸蛋（`salted_egg`）与 1~4 份发酵蛛眼（`fermented_spider_eye`）。

### 4. 厨房工作站配方与原生合成（`compat/cookery.yml`）

- 涵盖 `pot_exact_foods`（炒锅精确配方）、`stock_exact_foods`（高汤锅精确配方）、`source_fuzzy_foods`（模糊菜谱）、`conditional_exact_foods`（条件精确配方）、`accurate_foods`（石磨研磨茄子籽油/方解石制盐、蒸笼蒸竹筒蒸蛋/肠粉）、`chopping_board_raws`（砧板切黄花鱼出刺身）、`teapot_result` & `tea_cup`（滇红茶与港式奶茶冲泡，茶壶冲泡节奏前缀注册为 `kaleidoscope_chinesefood:imported/kaleidoscope_chinesefood/teapot/`）；
- 盖饭类菜品通过自定义配方序列化器 `kaleidoscope_chinesefood:rice_bowl`（`RiceBowlNativeRecipes`）自动注入原版工作台合成；
- **配方自动解锁（`SourceRecipeDiscovery`）**：内置 `source-recipe-unlocks.json`，玩家获取原料或命中厨房标签物品时自动解锁对应原版配方书条目。

### 5. 食物状态效果 `kaleidoscope_chinesefood:food_effects` 与岩浆游泳

配置位于 `configuration/effect/food_effects.yml`，由共享库的 `SourceFoodEffectProfiles`（`QualityDurationPolicy.STRICT`）解析，按食材烹饪品质严格缩放效果持续时间：

```yaml
kaleidoscope_chinesefood:food_effects:
  kaleidoscope_chinesefood:sichuan_boiled_fish:
    effects:
      - id: kaleidoscope_chinesefood:lava_swim
        duration: 9600
        probability: 1.0
        amplifier: 0
    declared_effects:
      - kaleidoscope_chinesefood:lava_swim
    source_quality: true
```

- **厨房共享效果**：大量菜肴、盖饭、面食与茶饮自动复用厨房核心的 `kaleidoscopecookery:vigor`（精力充沛）、`satiated_shield`（饱腹护盾）、`warmth`（温暖）、`tundra_strider`（寒带疾行）、`hinder`（阻碍）及原版水下呼吸/抗性/急迫/力量等效果。
- **专属效果 —— 岩浆游泳 `kaleidoscope_chinesefood:lava_swim`**（冒菜、水煮鱼、水煮肉片、红油抄手触发）：
  - 由 `LavaSwimEffects`（继承 `LivingEffects`，自动注册至 `EffectService`）实现；
  - 生效期间完全免疫熔岩（`LAVA`）、明火（`IN_FIRE`）与着火（`ON_FIRE`）伤害，并在服务端覆写熔岩内游泳物理；
  - 搭配 [**KaleidoscopeClientEnhanced_Mod**](https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod) 时通过 `lava_swim_prediction/tracked_v1` 频道提供零拉回的客户端岩浆游泳预测与 24×24 状态效果图标。

---

## 🛠️ 常见改动怎么做

### 1. 新增一条冰箱冷藏 / 冷冻配方

编辑 `configuration/recipe/freezer.yml`，在 `kaleidoscope_chinesefood:freezer_recipes:` 下追加条目（注意同 `mode` 下不要与已有配方原料冲突）：

```yaml
kaleidoscope_chinesefood:freezer_recipes:
  kaleidoscope_chinesefood:custom/iced_apple:
    mode: refrigerating
    ingredients:
      - minecraft:apple
    result: minecraft:golden_apple
    base_time: 600
```

保存后执行 `/ce reload all` 生效。

### 2. 调整泡菜坛发酵时间或新增腌菜配方

编辑 `configuration/recipe/pickle_jar.yml`，修改 `ferment_time`（单位 tick，`20 tick = 1 秒`）或参照现有格式新增条目；`ingredients` 支持 `#标签|备选物品ID` 写法。保存后执行 `/ce reload all`。

### 3. 自定义春联 / 横批文字与替换字体

- **游戏内自定义文字**：放置春联或横批后，普通右键使用原编辑器，原版羽毛右键快捷编辑。福字为固定图案，不使用文字编辑器。手持荧光墨囊/墨囊右键春联与横批切换发光金字与黑字。
- **替换自定义字体**：在 `resourcepack/assets/kaleidoscope_chinesefood/font/` 下替换 `font.ttf`（并在 `couplet_font.json` 按需调整 `size`、`shift`、`oversample`），执行 `/ce reload all` 重新打包下发即可。

### 4. 接入第三方玉米物品以激活玉米串（`corn_ristra`）配方

在你的外部玉米物品的 CraftEngine 配置中追加 `c:crops/corn` 标签（保留该物品原有的 `material`、`model`、`data` 等配置）：

```yaml
settings:
  tags:
    - c:crops/corn
```

执行 `/ce reload all` 后，`conditional_crafting.yml` 会自动检测到带标签的玉米原料，动态注册 6 格无序合成 `kaleidoscope_chinesefood:corn_ristra` 以及拆解配方（零定时任务、零逐次扫描）。

### 5. 调整厨师村民交易

编辑 `configuration/recipe/chef_trades.yml` 或 `chef_base_trades.yml`，按需增删 `kaleidoscope_chinesefood:chef_trades:` 下的交易条目（`level: 1..5`、`input`/`input-count`、`result`/`result-count`、`max-uses`、`villager-xp`、`price-multiplier`），保存后执行 `/ce reload all` 立即生效（已生成交易的旧村民需新晋级或新就职厨师刷新交易池）。

### 6. 开启民俗玩偶系列

编辑 `plugins/KaleidoscopeChineseFoodPlugin/config.yml`，将 `dolls.enabled` 改为 `true`，随后**完整重启服务器**并重新生成/下发 CraftEngine 资源包。

---

## 🌐 多语言与客户端增强

- **多语言文件**：
  - `resourcepack/assets/kaleidoscope_chinesefood/lang/zh_cn.json` 与 `en_us.json` —— 全部方块、物品、效果、容器标题与提示文本；
  - `configuration/lang/twilight.yml` —— 冻馒头中英文翻译。
- **统一客户端增强模组（可选）**：
  - 安装 [**KaleidoscopeClientEnhanced_Mod**](https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod)（开源 MIT，支持 MC `1.21–26.3`，无需 Fabric API）后，可自动握手启用本插件在 `META-INF/kaleidoscope/KaleidoscopeChineseFoodPlugin.channels` 声明的两条专属协议频道：
    - `lava_swim_prediction/tracked_v1` —— 岩浆游泳流畅客户端移动预测；
    - `chef_appearance/tracked_v1` —— 厨师村民专属外观渲染；
  - 同时自动获得原版右上角 24×24 状态效果 HUD、物品栏效果面板，以及冰箱、泡菜坛、碗叠的注视方块 HUD 卡片（`ict_kaleidoscope:block_hud/v1`）。

## 分模块物品、配方和效果开关

CE 加载后，本插件目录自动生成三份文件。**优先在本插件目录改，执行 `/ce reload all`**。单独重载本插件的 `config.yml` 不会重新编译 CE 配方或食物表。

| 文件 | 改法 |
| --- | --- |
| `items.yml` | 找到完整物品 ID，把 `craftable` 改为 `false` 禁止新制作；`food-effects: false` 禁用插件食用效果。不会创建原本不存在的配方，不回收库存。 |
| `recipes.yml` | 找到完整配方 ID，把 `true` 改为 `false`，仅限制这条路线。若已有旧版 `recipes:` 工作站配置，原文件保留，开关写入 `recipe-switches.yml`。 |
| `effects.yml` | 每个食品 ID 默认是 `[]`，沿用 CE。需要覆盖时替换成列表，字段为 `effect` 和 `duration-ticks`、`amplifier`、`probability` 中的至少一项；分档表可指定 `quality: 1..6`。支持的状态看条目前注释与原表。 |

本地文件顶层直接写完整 ID，不要加 `items:` 等外层节点。新增 ID 在 CE 重新加载后自动追加，不重排旧项，不清除退役 ID。`items.yml` 旧条目会补齐缺少的开关（默认 `true`），保留原有值和注释。重载遇到非法字段或值时，只保留出错文件上次有效的规则；首次启动没有有效历史时按默认规则处理。删除整份文件会恢复该文件的默认值。不要把旧的全局列表格式直接复制到模块文件。

### 单件物品的七个开关

以下为格式示例，实际使用时修改已生成的对应 ID，不要重复添加同名条目：

```yaml
example:food:
  enabled: true          # 整件物品的插件功能总开关
  craftable: true        # 新制作，不影响库存
  usable: true           # 手持右键使用，也控制下面的食用、放置、主动能力
  consumable: true       # 允许食用或饮用
  placeable: true        # 允许玩家放置方块、家具和已接入的摆盘
  food-effects: true     # 插件食用效果，不改原版食物组件
  special-effects: true  # 已接入的额外能力，不等同于食用效果表
```

所有字段默认 `true`。只禁制作时改 `craftable`；允许摆放但不准食用时只关 `consumable`；保留饮食和摆放、仅关闭额外能力时改 `special-effects`。`enabled: false` 同时关闭制作、右键、食用、摆放和插件效果，**不会**注销 CE 的 ID、清空库存、删除世界内已有方块或移除玩家已有状态。取回已有成品不属于新制作。通用开关不拦截第三方直接改世界、命令发放、原版装备属性、普通近战或全部自动化；没有对应能力的物品不会因为 `true` 得到新玩法。

`special-effects` 只对使用了共享判定的特殊机制生效，例如包子投掷、烤串特殊被动、酒品溅射、玩偶投掷。已放置的容器与设备继续按各自规则处理库存与取回。`usable: false` 不会自动禁止新制作；不需要两个功能时请同时关闭 `craftable` 或使用 `enabled: false`。全局 `gameplay.yml` 的 `items` 列表也支持相同七项，但仍使用 `- id: ...` 列表格式。修改后执行 `/ce reload all`。

厨房 `gameplay.yml` 中已有的全局配置不需要迁移。任一禁令都生效，`true` 不会重新开启另一个文件已禁止的功能。效果先匹配精确品质，再匹配无档位；完全相同的目标以全局覆盖为准。原料、产量、加工时间、原版食用组件和新增状态仍在 CE 修改。

## 单件物品能否制作、效果与本模块参数

在厨房插件的 `plugins/KaleidoscopeCookeryPlugin/gameplay.yml` 中，`items` 按完整物品 ID 设置 `craftable: false` 或 `food-effects: false`。只关某条路线用 `crafting.disabled-recipes`，按产物禁用用 `crafting.disabled-results`。`effects.overrides` 可按物品和已有状态覆盖时长、等级、概率，详见厨房配置手册。禁用制作不删除已有物品，也不限制管理员发放。修改后执行 `/ce reload all`。

以下是本插件 `config.yml` 中的默认参数。已有文件缺项时使用默认值；请合并到原有同名段，不要重复顶层键。一般修改后执行 `/ce reload all`。

```yaml
# 空效果池表示此时段不施加附加效果。* 代表已注册的非瞬时有益效果池。
mooncake:
  day:
    effects: ["*"]
    min-duration-ticks: 300
    max-duration-ticks: 500
    amplifier: 0
  night:
    effects: ["minecraft:levitation"]
    min-duration-ticks: 200
    max-duration-ticks: 200
    amplifier: 0
mid-autumn-gift:
  dates: ["2026-09-25", "2027-09-15", "2028-10-03", "2029-09-22", "2030-09-12", "2031-10-01", "2032-09-19"]
  duration-days: 3
  item: kaleidoscope_chinesefood:mooncake
  count: 1
corn-ristra:
  uncraft-count: 6  # 1~6；改动后执行 /ce reload all
```

日期需要引号，昼夜池分开；空池不发额外效果。玉米串拆解最多返还 6 个，改动后重新加载 CE 配方。
