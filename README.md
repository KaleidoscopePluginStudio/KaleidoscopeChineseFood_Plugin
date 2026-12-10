# 森罗物语 · 中式美食（服务端插件）

将中式料理、厨具及相关物品迁移到 Minecraft Java 服务端。适用于 26.3 Paper/Folia，和 CraftEngine 26.11、森罗厨房联装使用。此开发仓库为私有。

用 Java 25 执行 `./gradlew build -PserverDir=/path/to/initialized-server`，Windows 使用 `gradlew.bat`。构建目录指向已初始化并装好厨房的测试服；JAR 在 `build/libs/`。

上游代码与素材的许可及来源见 `pack/licenses/`。

## 玉米串的可选原料来源

原中式附属用六个 `c:crops/corn` 标签原料合成一份 `corn_ristra`。固定厨房 NeoForge 1.21.1 提交 `4d39e36cfa749939ba5f9d6d3b715ef9a984cb9c` 没有玉米作物，玉米原料须由外部内容提供。

在外部 CE 包真实玉米物品的现有定义中添加 `settings.tags`，并保留原 `material`、`model`、`data` 等配置：

```yaml
settings:
  tags:
    - c:crops/corn
```

执行 CE 重载后，有该标签原料才登记原配方；缺少时不注册。六个原料须占六格，可以混合不同包中具有同一标签的玉米。仅一格堆六个物品不符合原无序合成规则。

配置位于 `pack/configuration/recipe/conditional_crafting.yml`；Java 仅在重载时解析可选原料并更新自己持有的 CE/原生配方及搜索索引。匹配、出物和扣料使用标准 CE 无序合成，无逐次标签扫描、定时任务或额外运行时插件。CE 的默认配置重载、配方重载均在完成事件后更新该条件配方。

合成只依赖 CE 与中式附属。玉米串的悬挂、支撑和延迟坍塌继续复用厨房插件；原 Mod 的玉米串不能采摘，已有行为保留这一点。
