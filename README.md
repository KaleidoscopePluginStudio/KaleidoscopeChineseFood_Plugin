<p align="center">
  <img src="docs/assets/banner.jpg" alt="森罗物语 · 中华美食" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/actions/workflows/ci-release.yml"><img src="https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/actions/workflows/ci-release.yml/badge.svg" alt="CI" /></a>
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/releases"><img src="https://img.shields.io/github/v/release/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin?logo=github&label=Release&color=1bd96a" alt="Release" /></a>
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/releases"><img src="https://img.shields.io/github/downloads/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/total?logo=github&label=Downloads&color=6366f1" alt="Downloads" /></a>
  <a href="https://bstats.org/plugin/bukkit/KaleidoscopeChineseFoodPlugin/36051"><img src="https://img.shields.io/bstats/servers/36051?label=bStats%20Servers&color=3b82f6" alt="bStats Servers" /></a>
  <a href="https://bstats.org/plugin/bukkit/KaleidoscopeChineseFoodPlugin/36051"><img src="https://img.shields.io/bstats/players/36051?label=bStats%20Players&color=10b981" alt="bStats Players" /></a>
  <img src="https://img.shields.io/badge/Paper%20%2F%20Folia-1.21.1%E2%80%9326.3-orange" alt="Paper & Folia 1.21.1-26.3" />
  <img src="https://img.shields.io/badge/CraftEngine-26.12%2B-4c8bf5" alt="CraftEngine 26.12+" />
  <img src="https://img.shields.io/badge/Upstream-All%20Rights%20Reserved-d32f2f" alt="Upstream All Rights Reserved" />
  <a href="https://qun.qq.com/universal-share/share?ac=1&authKey=rzHoizd0h%2BAuWJN7lwcG3o2ieMDa9maHpgJz%2FdN%2FHTm4il746sC%2FbXaWkqIcxLhv&busi_data=eyJncm91cENvZGUiOiI3MTM3NDc0NDMiLCJ0b2tlbiI6IlpJUnY3aDJqZG5nQW1wb1dTQ0NRQ1ZzeFdWTU9ORTZxS0JmWXNKa0kveDh0a2JKc1Q4TjdnaE1UbjJkTHAyejgiLCJ1aW4iOiI0MzQ5NTAxNzkifQ%3D%3D&data=dQuaM0mZNOJwbKHC59aPMnwt1lSEKDOqkdczg9aPVj1FAbnVqHm-IXs5e0Lc6XUWayEUNTlsURh2ZSFG4_76NA&svctype=4&tempid=h5_group_info"><img src="https://img.shields.io/badge/QQ%20%E4%BA%A4%E6%B5%81%E7%BE%A4-713747443-12B7F5?logo=tencentqq&logoColor=white" alt="QQ 交流群 713747443" /></a>
</p>

<p align="center">
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/releases"><img src="https://img.shields.io/badge/%E4%B8%8B%E8%BD%BD%E5%8F%91%E5%B8%83%E7%89%88-2563eb?style=flat" alt="下载发布版" /></a>
  <a href="docs/CONFIGURATION_GUIDE.md"><img src="https://img.shields.io/badge/%E9%85%8D%E7%BD%AE%E6%89%8B%E5%86%8C-64748b?style=flat" alt="配置手册" /></a>
  <a href="https://www.minebbs.com/resources/kaleidoscope-chinese-food.19364/"><img src="https://img.shields.io/badge/MineBBS-64748b?style=flat" alt="MineBBS" /></a>
  <a href="https://www.mcmod.cn/class/24652.html"><img src="https://img.shields.io/badge/MC%E7%99%BE%E7%A7%91-64748b?style=flat" alt="MC百科" /></a>
  <a href="https://modrinth.com/mod/kaleidoscopechinesefood"><img src="https://img.shields.io/badge/Modrinth-64748b?style=flat" alt="Modrinth" /></a>
</p>

---

## 简介

本插件（`KaleidoscopeChineseFoodPlugin` / `kaleidoscope_chinesefood`）将原版模组《森罗物语：国味 / 中华美食》的丰富中华佳肴、传统厨具与年节民俗装饰迁移至 **Minecraft 1.21.1–26.3** Paper / Folia + CraftEngine 服务端。原版客户端通过服务端资源包即可畅玩，无需强制安装客户端 Mod；如需原版级状态效果 HUD、岩浆游泳预测、厨师外观与注视方块卡片，可选安装统一客户端增强模组。

## 核心特性

- **中华名菜、点心与茶饮**：涵盖多款经典中式菜肴（BlockEntity NBT 品质）、月饼、中式茶饮（`cups` 10 态茶盘）、竹筒蒸蛋、茄子作物、黄花鱼垂钓与「岩浆游泳」专属效果，同步上游 `1.2.2`（含新年烟火之星、除夕烟花赠礼与金苹果串/裹糖金苹果串）。
- **传统厨具与食材加工**：内置 6 色双门冰箱（冷藏/冷冻分区）、泡菜坛、碗叠、制盐与厨师村民专属职业/POI/交易（兼容 MC `1.21.1–26.3`），无缝融入厨房插件的烹饪工作流。
- **中式家具与节庆装饰**：包含 2×2 剥皮竹八仙桌、剥皮竹长凳、草席床、可用原版羽毛右键快速编辑的春联和横批（内置书法字体 `couplet_font`）、随门开合的福字、鞭炮、孔明灯与可选启用的民俗玩偶。
- **条件配方扩展支持**：零额外定时任务，在 CE 重载时按 `c:crops/corn` 标签动态注册玉米串（`corn_ristra`）等外部作物联动配方。

## 依赖与安装

| 依赖项 | 类型 | 版本要求 | 说明 |
| --- | --- | --- | --- |
| [CraftEngine](https://github.com/Xiao-MoMi/craft-engine) | **必需前置** | `26.12+` | 自定义方块、物品与资源包核心框架 |
| [KaleidoscopeCookery_Plugin](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin) | **必需前置** | **与本插件同版本** | 森罗物语厨房核心插件，提供共享库 `kaleidoscope-lib` 与厨具机制 |
| [KaleidoscopeClientEnhanced_Mod](https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod) | 可选增强 | MC `1.21–26.3` | 统一 Fabric 客户端增强模组（状态效果 HUD、方块注视卡片、岩浆游泳预测与厨师制服外观，无需 Fabric API） |

**安装方式（二选一）**：
1. **完整版（推荐，开箱即用）**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/releases) 下载 `KaleidoscopeChineseFoodPlugin-<版本>.jar`（内置 CraftEngine 资源包），与上述必需前置一同放入 `plugins/` 重启即可。
2. **精简版 + 外置资源包**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/releases) 同版本下载 `KaleidoscopeChineseFoodPlugin-<版本>-slim.jar` 与 `KaleidoscopeChineseFoodPlugin-<版本>-resourcepack.zip`，将 `-slim.jar` 放入 `plugins/`，并将 `*-resourcepack.zip` 直接解压至 `plugins/CraftEngine/resources/`（压缩包内已自带 `kaleidoscope_chinesefood/resourcepack/` 目录前缀），随后执行 `/ce reload all`。

> 多款森罗插件联装时，建议在 `plugins/CraftEngine/config.yml` 中将 `block.serverside-blocks` 调至 `16000` 及以上并冷启动（已有更高值请勿下调）。

<details>
<summary>可选配方扩展：玉米串（<code>corn_ristra</code>）的 <code>c:crops/corn</code> 原料接入说明</summary>

在外部玉米物品的现有 CraftEngine 定义中补充 `settings.tags`（保留原 `material`、`model`、`data` 等字段）：

```yaml
settings:
  tags:
    - c:crops/corn
```

执行 `/ce reload all` 后，`pack/configuration/recipe/conditional_crafting.yml` 会检测到带该标签的原料并自动注册 6 格无序合成及拆解配方（详细规则见配置手册）。

</details>

## 版本与构建

- **运行要求**：Minecraft **`1.21.1–26.3`**（Paper / Folia）、Java **21+**（构建使用 **JDK 25**，统一输出 Java 21 `major 65` 字节码）。
- **对标上游版本**：`森罗物语：国味 / 中华美食`（`Kaleidoscope Chinese Food`）**`1.2.2-neoforge+1.21.1`**（NeoForge 1.21.1 官方正式版）。
- **26.12.24**：需要新版厨房（共享库 API 15）。福字、火药与染料合成新年烟火之星，可加钻石和荧石粉。`features.new-year-eve-gift` 控制除夕赠礼；`features.instant-smelting-only-ores` 默认关闭。
- **本地构建**（Windows 请使用 `gradlew.bat`）：
  ```sh
  ./gradlew build -PserverDir=/path/to/initialized-26.3-server
  ```
  > 构建目录指向已初始化并装好厨房的测试服，产物输出至 `build/libs/`。

## 进阶文档

- [服主配置字段表](docs/SETTINGS.md) —— 默认值、取值范围、生效方式、逐件开关与本模块作物设置。
- [配置与开发手册（`docs/CONFIGURATION_GUIDE.md`）](docs/CONFIGURATION_GUIDE.md) —— 目录结构、`pack/compat/` 联装替换机制、`config.yml` 与 `/kcf` 指令、冰箱/泡菜坛/竹家具/春联/厨师交易/食物效果与岩浆游泳完整参考

## 统计数据

<p align="center">
  <a href="https://bstats.org/plugin/bukkit/KaleidoscopeChineseFoodPlugin/36051">
    <img src="https://bstats.org/signatures/bukkit/KaleidoscopeChineseFoodPlugin.svg" alt="bStats 统计曲线" />
  </a>
</p>

## 版权、许可与致谢

- **服务端移植维护**：[KaleidoscopePluginStudio](https://github.com/KaleidoscopePluginStudio)（`MineSunshineOne`）
- **原版模组与版权归属**：[**森罗物语：国味 / 中华美食 (Kaleidoscope Chinese Food)**](https://modrinth.com/mod/kaleidoscopechinesefood) · 作者：`BmtUltra, Chenjdy, Bfxm` · [MC百科 #24652](https://www.mcmod.cn/class/24652.html)
- **许可与归属声明**：原版模组为 **`All Rights Reserved`**（原作者 `BmtUltra, Chenjdy, Bfxm`），上游模组名称、设定与素材版权归原作者所有，详细归属与移植说明见 `pack/licenses/` 及产物 JAR 内 `licenses/`。
