<div align="center">

<img src="docs/assets/banner.jpg" width="840" alt="森罗物语 · 中华美食" />

# 🥟 森罗物语 · 国味 / 中华美食（Kaleidoscope Chinese Food）

**基于 [CraftEngine](https://github.com/Xiao-MoMi/craft-engine) 的 Minecraft Java 服务端移植插件**

[![CI & Release](https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/actions/workflows/ci-release.yml/badge.svg)](https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/actions/workflows/ci-release.yml)
[![Release](https://img.shields.io/github/v/release/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin?style=flat-square&label=Release)](https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/releases)
![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1--26.3-4CAF50?style=flat-square)
![Platform](https://img.shields.io/badge/Paper%20%7C%20Folia-Java%2021-EF6C00?style=flat-square)
![CraftEngine](https://img.shields.io/badge/CraftEngine-26.11-4C8BF5?style=flat-square)
![License](https://img.shields.io/badge/Upstream-All%20Rights%20Reserved-D32F2F?style=flat-square)
[![QQ 交流群](https://img.shields.io/badge/QQ%E4%BA%A4%E6%B5%81%E7%BE%A4-713747443-12B7F5?style=flat-square&logo=tencentqq&logoColor=white)](https://qun.qq.com/universal-share/share?ac=1&authKey=rzHoizd0h%2BAuWJN7lwcG3o2ieMDa9maHpgJz%2FdN%2FHTm4il746sC%2FbXaWkqIcxLhv&busi_data=eyJncm91cENvZGUiOiI3MTM3NDc0NDMiLCJ0b2tlbiI6IlpJUnY3aDJqZG5nQW1wb1dTQ0NRQ1ZzeFdWTU9ORTZxS0JmWXNKa0kveDh0a2JKc1Q4TjdnaE1UbjJkTHAyejgiLCJ1aW4iOiI0MzQ5NTAxNzkifQ%3D%3D&data=dQuaM0mZNOJwbKHC59aPMnwt1lSEKDOqkdczg9aPVj1FAbnVqHm-IXs5e0Lc6XUWayEUNTlsURh2ZSFG4_76NA&svctype=4&tempid=h5_group_info)
[![MineBBS](https://img.shields.io/badge/MineBBS-%E5%AE%98%E6%96%B9%E5%8F%91%E5%B8%83%E5%B8%96-FF8F00?style=flat-square)](https://www.minebbs.com/resources/kaleidoscope-chinese-food.19364/)
[![bStats Servers](https://img.shields.io/bstats/servers/36051?style=flat-square&label=Servers&color=1565C0)](https://bstats.org/plugin/bukkit/KaleidoscopeChineseFoodPlugin/36051)
[![bStats Players](https://img.shields.io/bstats/players/36051?style=flat-square&label=Players&color=2E7D32)](https://bstats.org/plugin/bukkit/KaleidoscopeChineseFoodPlugin/36051)

[📦 下载发布版](https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/releases) · [📘 配置与开发手册](docs/CONFIGURATION_GUIDE.md) · [📊 bStats 统计](https://bstats.org/plugin/bukkit/KaleidoscopeChineseFoodPlugin/36051) · [🟠 MineBBS](https://www.minebbs.com/resources/kaleidoscope-chinese-food.19364/) · [💬 QQ 交流群 (713747443)](https://qun.qq.com/universal-share/share?ac=1&authKey=rzHoizd0h%2BAuWJN7lwcG3o2ieMDa9maHpgJz%2FdN%2FHTm4il746sC%2FbXaWkqIcxLhv&busi_data=eyJncm91cENvZGUiOiI3MTM3NDc0NDMiLCJ0b2tlbiI6IlpJUnY3aDJqZG5nQW1wb1dTQ0NRQ1ZzeFdWTU9ORTZxS0JmWXNKa0kveDh0a2JKc1Q4TjdnaE1UbjJkTHAyejgiLCJ1aW4iOiI0MzQ5NTAxNzkifQ%3D%3D&data=dQuaM0mZNOJwbKHC59aPMnwt1lSEKDOqkdczg9aPVj1FAbnVqHm-IXs5e0Lc6XUWayEUNTlsURh2ZSFG4_76NA&svctype=4&tempid=h5_group_info) · [📖 MC百科原版资料](https://www.mcmod.cn/class/24652.html) · [🌐 Modrinth 原版模组](https://modrinth.com/mod/kaleidoscopechinesefood)

</div>

---

## 简介

本插件（`KaleidoscopeChineseFoodPlugin` / `kaleidoscope_chinesefood`）将原版模组《森罗物语：国味 / 中华美食》的丰富中华佳肴、传统厨具与年节民俗装饰迁移至 **Minecraft 1.21.1–26.3** Paper / Folia + CraftEngine 服务端。原版客户端通过服务端资源包即可畅玩，无需强制安装客户端 Mod；如需原版级状态效果 HUD、岩浆游泳预测、厨师外观与注视方块卡片，可选安装统一客户端增强模组。

## 核心特性

- **中华名菜、点心与茶饮**：涵盖多款经典中式菜肴（BlockEntity NBT 品质）、月饼、中式茶饮（`cups` 10 态茶盘）、竹筒蒸蛋、茄子作物、黄花鱼垂钓与「岩浆游泳」专属效果，同步上游 `1.2.1` 新增的金苹果串与裹糖金苹果串。
- **传统厨具与食材加工**：内置 6 色双门冰箱（冷藏/冷冻分区）、泡菜坛、碗叠、制盐与厨师村民专属职业/POI/交易（兼容 MC `1.21.1–26.3`），无缝融入厨房插件的烹饪工作流。
- **中式家具与节庆装饰**：包含 2×2 剥皮竹八仙桌、剥皮竹长凳、草席床、可编辑文字的春联/横批/福字（内置书法字体 `couplet_font`）、鞭炮、孔明灯与可选启用的民俗玩偶。
- **条件配方扩展支持**：零额外定时任务，在 CE 重载时按 `c:crops/corn` 标签动态注册玉米串（`corn_ristra`）等外部作物联动配方。

## 依赖与安装

| 依赖项 | 类型 | 版本要求 | 说明 |
| --- | --- | --- | --- |
| [CraftEngine](https://github.com/Xiao-MoMi/craft-engine) | **必需前置** | `26.11` | 自定义方块、物品与资源包核心框架 |
| [KaleidoscopeCookery_Plugin](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin) | **必需前置** | **与本插件同版本** | 森罗物语厨房核心插件，提供共享库 `kaleidoscope-lib` 与厨具机制 |
| [KaleidoscopeClientEnhanced_Mod](https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod) | 可选增强 | MC `1.21–26.3` | 统一 Fabric 客户端增强模组（状态效果 HUD、方块注视卡片、岩浆游泳预测与厨师制服外观，无需 Fabric API） |

**安装方式（二选一）**：
1. **完整版（推荐，开箱即用）**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/releases) 下载 `KaleidoscopeChineseFoodPlugin-<版本>.jar`（内置 CraftEngine 资源包），与上述必需前置一同放入 `plugins/` 重启即可。
2. **精简版 + 外置资源包**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin/releases) 同版本下载 `KaleidoscopeChineseFoodPlugin-<版本>-slim.jar` 与 `KaleidoscopeChineseFoodPlugin-<版本>-resourcepack.zip`，将 `-slim.jar` 放入 `plugins/`，并将 `*-resourcepack.zip` 直接解压至 `plugins/CraftEngine/resources/`（压缩包内已自带 `kaleidoscope_chinesefood/resourcepack/` 目录前缀），随后执行 `/ce reload all`。

> 多款森罗插件联装时，建议在 `plugins/CraftEngine/config.yml` 中将 `block.serverside-blocks` 调至 `16000` 及以上并冷启动（已有更高值请勿下调）。

<details>
<summary>🌽 可选配方扩展：玉米串（<code>corn_ristra</code>）的 <code>c:crops/corn</code> 原料接入说明</summary>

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
- **对标上游版本**：`森罗物语：国味 / 中华美食`（`Kaleidoscope Chinese Food`）**`1.2.1-neoforge+1.21.1`**（NeoForge 1.21.1 官方正式版）。
- **本地构建**（Windows 请使用 `gradlew.bat`）：
  ```sh
  ./gradlew build -PserverDir=/path/to/initialized-26.3-server
  ```
  > 构建目录指向已初始化并装好厨房的测试服，产物输出至 `build/libs/`。

## 进阶文档

- [配置与开发手册（`docs/CONFIGURATION_GUIDE.md`）](docs/CONFIGURATION_GUIDE.md) —— 目录结构、`pack/compat/` 联装替换机制、`config.yml` 与 `/kcf` 指令、冰箱/泡菜坛/竹家具/春联/厨师交易/食物效果与岩浆游泳完整参考

## 版权、许可与致谢

- **服务端移植维护**：[KaleidoscopePluginStudio](https://github.com/KaleidoscopePluginStudio)（`MineSunshineOne`）
- **原版模组与版权归属**：[**森罗物语：国味 / 中华美食 (Kaleidoscope Chinese Food)**](https://modrinth.com/mod/kaleidoscopechinesefood) · 作者：`BmtUltra, Chenjdy, Bfxm` · [MC百科 #24652](https://www.mcmod.cn/class/24652.html)
- **许可与归属声明**：原版模组为 **`All Rights Reserved`**（原作者 `BmtUltra, Chenjdy, Bfxm`），上游模组名称、设定与素材版权归原作者所有，详细归属与移植说明见 `pack/licenses/` 及产物 JAR 内 `licenses/`。
