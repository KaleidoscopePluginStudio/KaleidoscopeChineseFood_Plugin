# 中华美食 · 服主配置字段表

[返回首页](../README.md) · [默认 config.yml](../src/main/resources/config.yml) · [CE 内容、配方、权限与开发手册](CONFIGURATION_GUIDE.md)

编辑 **`plugins/KaleidoscopeChineseFoodPlugin/config.yml`**。表中点号表示 YAML 层级，例如 `features.food-effects` 是 `features:` 下的 `food-effects:`，不是带点号的键。布尔值写 `true` 或 `false`，不要加引号。20 tick 约为 1 秒。

这份说明对应共享库 **API 14** 的 `26.12.20` 同版本更新（本模块要求共享库 `API >= 12`）。首次升级请停服备份，配套更换核心和所用附属，完整重启。旧版同名文件不保证包含种植配置。日常修改执行 `/ce reload all` 并等待工作流完成；表中注明重启的设置除外。只改本模块一般玩法参数也可用 `/kcf reload`，它不能重新编译 CE 内容或厨房的全局规则。旧配置不会自动补齐所有新键；缺项可对照上方默认文件手动合并。

**只想调产量？** 请改厨房目录的 [crops.yml](#planting)，不是本模块的 CE 模型或配方文件。

## config.yml 逐项说明

### 玩法开关

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `features.mid-autumn-gift` | `true` | 布尔 | 中秋登录和重生赠送月饼，关闭不清除领取记录。 |
| `features.firecracker-throwing` | `true` | 布尔 | 允许手持投掷鞭炮，不影响地面摆放和已投出的鞭炮。 |
| `features.food-effects` | `true` | 布尔 | 食物效果表和月饼昼夜特殊效果，不改原版物品组件。 |
| `features.lava-swimming` | `true` | 布尔 | 岩浆游泳及配套预测。 |
| `features.lantern-launch` | `true` | 布尔 | 允许玩家或发射器新放飞孔明灯，不中断已有飞行。 |
| `features.furniture-seating` | `true` | 布尔 | 竹凳入座，不影响已有乘客离开。 |
| `features.furniture-sleeping` | `true` | 布尔 | 允许使用草床睡眠，不取消进行中的睡眠。 |
| `features.chef-natural-spawn` | `true` | 布尔 | 允许自然生成厨师和村民新就职厨师，不删除已有职业及交易。 |
| `features.candied-skewer-tempt` | `true` | 布尔 | 手持裹糖金苹果串吸引附近友好生物。关闭后不注册该 AI、持有者监听及位置任务，不影响制作或食用。修改后完整重启，旧配置缺项仍启用。 |

### `lantern`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `lantern.max-active` | `0` | 非负整数 | 全服已加载、同时飞行的孔明灯上限。0 不限；缩小不会强制删除已有灯。 |
| `lantern.lifetime-ticks` | `400` | 正整数 tick | 新放飞的孔明灯寿命，400 约 20 秒。 |

### `dolls`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `dolls.enabled` | `false` | 布尔 | 注册玩偶相关分类、物品、方块和实体。旧世界先备份，保留原有启用状态；改后完整重启，关闭不会删除存档。 |

### 统计与版本提示

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `metrics.enabled` | `true` | 布尔 | 是否在启用插件时启动 bStats 匿名统计。改后重启。 |
| `update-checker.enabled` | `true` | 布尔 | 是否参加异步版本检查；厨房关闭时所有模块停止统一检查，不会自动下载或安装。改后重启。 |
| `update-checker.notify-op` | `true` | 布尔 | 是否向 OP 或拥有 `kaleidoscope.update.notify` 权限的玩家提示更新；同时受厨房通知开关约束。改后重启。 |

### `mooncake`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `mooncake.day.effects` | `["*"]` | 效果 ID 列表 | 白天月饼：随机效果池。`["*"]` 表示已注册的非瞬时有益效果，`[]` 不附加效果。 |
| `mooncake.day.min-duration-ticks` | `300` | 正整数 tick | 白天月饼：随机时长下限，不得超过同一时段上限。 |
| `mooncake.day.max-duration-ticks` | `500` | 正整数 tick | 白天月饼：随机时长上限，与下限相同时为固定时长。 |
| `mooncake.day.amplifier` | `0` | 整数 0～255 | 白天月饼：效果等级从 0 开始，0 为 I 级。 |
| `mooncake.night.effects` | `["minecraft:levitation"]` | 效果 ID 列表 | 夜间月饼：随机效果池。`["*"]` 表示已注册的非瞬时有益效果，`[]` 不附加效果。 |
| `mooncake.night.min-duration-ticks` | `200` | 正整数 tick | 夜间月饼：随机时长下限，不得超过同一时段上限。 |
| `mooncake.night.max-duration-ticks` | `200` | 正整数 tick | 夜间月饼：随机时长上限，与下限相同时为固定时长。 |
| `mooncake.night.amplifier` | `0` | 整数 0～255 | 夜间月饼：效果等级从 0 开始，0 为 I 级。 |

### `mid-autumn-gift`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `mid-autumn-gift.dates` | `2026～2032 共 7 项` | 日期字符串列表 | 节日开始日期，写成加引号的 `YYYY-MM-DD`，空列表不安排赠礼。默认日期见原文件。 |
| `mid-autumn-gift.duration-days` | `3` | 整数 1～366 天 | 每个开始日期对应的赠礼时间窗口。 |
| `mid-autumn-gift.item` | `kaleidoscope_chinesefood:mooncake` | 物品 ID | 赠礼物品，必须为有效命名空间 ID，不能是空气。 |
| `mid-autumn-gift.count` | `1` | 整数 1～64 | 单次赠送数量。 |

### `corn-ristra`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `corn-ristra.uncraft-count` | `6` | 整数 1～6 | 拆解一串玉米获得的数量，不超过制作成本。改后执行 `/ce reload all`。 |

## 命令与权限速查

| 命令 / 权限节点 | 默认归属 | 说明 |
|---|---|---|
| `/kcf status` | 所有玩家 / 控制台 | 查看本模块物品数、泡菜坛/冰柜/厨师交易配方与茄子作物状态。 |
| `/kcf recipes [设备] [页码]` · `/kcfrecipe [设备]` | OP | 打开国味配方中心（需 `kaleidoscope_chinesefood.recipe.browse` 或未显式拒绝时的 `kaleidoscopecookery.recipe.browse.all`）。 |
| `/kcf reload` · `/kcf give <玩家> <物品ID> [数量]` | OP | 重载 `config.yml` 或发放本模块物品。 |
| `kaleidoscope_chinesefood.admin` | OP | 允许执行 `/kcf reload`、`/kcf give` 及查看缺失原料详情。 |
| `kaleidoscope_chinesefood.recipe.browse` | OP | 允许浏览本模块配方界面。 |
| `kaleidoscope.update.notify` | OP | 登录时接收本模块更新提醒。 |

## 节日与旧存档

`mid-autumn-gift.dates` 填实际节日公历日期，不自动推算以后年份。日期必须加引号，例如 `["2027-09-15", "2028-10-03"]`。空效果池和关闭全部食品效果不同；只取消夜间额外效果时设置 `mooncake.night.effects: []`。昼、夜与赠礼分组分别校验，错误组保留上次有效设置。`dolls.yml` 是 JAR 内的注册清单，磁盘同名文件不是玩偶开关。

## 逐件调整：三个自动生成的文件

首次加载 CraftEngine 后在本插件目录生成。顶层直接写完整 ID，不要加 `items:`、`recipes:` 或 `effects:`。改完执行 `/ce reload all`。新条目会补齐，原有值、注释和退役 ID 保留；本地存在旧结构 `recipes.yml` 时，开关表改用 `recipe-switches.yml`。不要重复声明同名键。

| 文件 / 字段 | 默认 | 改动范围 |
|---|---|---|
| `items.yml` → `enabled` | `true` | 单件总开关。关闭会限制制作、主动使用及表内效果，不清理库存、不注销物品。 |
| `craftable` | `true` | 是否允许新制作该产物，不改变管理员发放、既有库存或取回已完成的产物。 |
| `usable` | `true` | 右键使用的上级开关，关闭时也禁止食用、放置及已接入的主动能力。 |
| `consumable` | `true` | 只开关食用或饮用。 |
| `placeable` | `true` | 只开关放置方块、家具和已接入的摆盘。 |
| `food-effects` | `true` | 控制插件发放的食物效果，不移除基础营养、容器返还或原版物品组件。 |
| `special-effects` | `true` | 已接入的额外能力；没有此能力的物品不会因此新增能力。 |
| `recipes.yml` → `<配方ID>` | `true` | 布尔值。`false` 仅禁一条制作路线，不是禁整个产物。 |
| `effects.yml` → `<物品ID>` | `[]` | 效果覆盖列表；空列表沿用原表，并非禁用。 |

`effects.yml` 的每行覆盖写在目标物品下面：`effect` 是必填的已有状态 ID；`quality` 可选，仅分档表使用 1～6。`duration-ticks`（1～20000000）、`amplifier`（0～255，0 为 I 级）、`probability`（0～1）至少填一个。这里**不写** `item`。同一物品、效果和档位不要重复；精确档整条优先于无档项。修改已有表项不会新增状态机制。

```yaml
# items.yml：只禁制作，保留已有物品的使用；保留同 ID 下其他现有字段。
kaleidoscope_chinesefood:mooncake:
  craftable: false
```

出现禁令时，模块、物品和全局中任一处的禁止都会生效，其他位置的 `true` 不能绕过。全局规则位于 `plugins/KaleidoscopeCookeryPlugin/gameplay.yml`，同一目标同一档位的全局效果覆盖优先。文件校验失败时保留该文件上次有效的规则，首次无历史时用默认值。

<a id="planting"></a>

## 种植与采收：厨房目录的 crops.yml

全服共用 `plugins/KaleidoscopeCookeryPlugin/crops.yml`。下表是本模块自动补齐的**方块 ID**。只需把已有行的 `{}` 替换为对应设置；不必复制整份默认值。详见[所有字段、计算顺序与数值范围](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin/blob/main/docs/CROPS.md)。

| 作物 | `crops` 下的键 | 成品 | 独立种子或返还物 | 可重置阶段 |
|---|---|---|---|---|
| 茄子 | `kaleidoscope_chinesefood:eggplant_crop` | `kaleidoscope_chinesefood:eggplant` | `kaleidoscope_chinesefood:eggplant_seed` | 0～6 |

茄子手采默认产 1 个茄子、回到 5/7；普通镰刀另给种子并回到 0/7。减少种子时用 `seed-multiplier`，不要误改 `yield-multiplier`。

`defaults` 提供全局初值，单个 ID 逐字段覆盖。`growth-multiplier` 控制自然生长；`yield-multiplier`、`seed-multiplier` 分别控制成品与独立种子。`right-click`、`break`、`sickle` 可再分途径乘一次，默认倍率均为 1。小数部分按概率补 1；将数量调为 0 仍会完成采收。要阻止采收，请关 `right-click-harvest` 或 `sickle-harvest`。

例如，只让茄子自然生长速度降为 80%，不改变单次收获量：

```yaml
crops:
  kaleidoscope_chinesefood:eggplant_crop:
    growth-multiplier: 0.8
```

跨模块制作与效果控制请查看[厨房全局参数说明](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin/blob/main/docs/SETTINGS.md)。

## 修改原料、配方和资源

CE 内容目录：`plugins/CraftEngine/resources/kaleidoscope_chinesefood/configuration/`。常用入口：`recipe/pickle_jar.yml`、`recipe/freezer.yml`、`recipe/chef_trades.yml`、`crop/eggplant.yml`。

原料、产物和耗时改对应 CE 原表；只禁路线改 `recipes.yml`。先备份，保留 `$$` 版本条件。升级留下 `.new` 时应手动合并，尤其是作物行为和掉落池；修改模型、字体或语言资源还需重新生成并下发资源包。注册和数据包变更按开发手册冷启动。重载后查看控制台并使用新物品、新批次或新植株验收。
