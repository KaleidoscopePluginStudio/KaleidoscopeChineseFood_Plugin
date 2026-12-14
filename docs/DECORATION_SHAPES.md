# 中华装饰形状验收

以下 ID 均在 `kaleidoscope_chinesefood` 命名空间。坐标为方块局部坐标 × 16，格式是 `minX,minY,minZ → maxX,maxY,maxZ`。墙饰以北向为例，其他方向绕格中心旋转。上游基准为中华美食 1.2.1 的 `FuCharacterBlock`、`CoupletBlock`、`HorizontalScrollBlock` 和 `ModBlocks` 注册所用的厨房 1.7.0 `CandiedSkewerBlock`。

| ID | 行为 | 选取 / 点击目标 | 状态数 |
| --- | --- | --- | ---: |
| `fu_character` | `FuBehavior` | `0,0,15.9 → 16,16,16`；开门左/右仅留 X=13..16 / 0..3，闭合活板门仅留 Y=0..3 或 13..16 | 48 |
| `couplet` | `CoupletBehavior` | `4,0,15.9 → 12,16,16`，每一段独立 | 24 |
| `horizontal_banner` | `BannerBehavior` | `0,2,15.9 → 16,10,16`，每一段独立 | 32 |
| `candied_golden_apple_skewer_upright` | `CandiedSkewerBlockBehavior` | 1–4 串 `0,0,0 → 16,20,16`；第 5 串 `-4,0,-4 → 20,20,20` | 20 |
| `candied_golden_apple_skewer_side` | `CandiedSkewerBlockBehavior` | 1–4 串 `0,0,0 → 16,24,16` | 16 |

前 3 个行为在 `ict.minesunshineone.chinesefood.block.behavior`，后 2 个共用 `net.kaleidoscope.cookery.block.behavior.CandiedSkewerBlockBehavior`。仅匹配本表方块 ID，不要由共用行为、糖葫芦物品 ID 或载体反推方块。未裹糖的 `golden_apple_skewer` 不是方块。

## 读取与核对

使用厨房 API 6 通用形状服务注册行为，在 CE 完成绑定以后，按 `state.customBlockState().minecraftState()` 找 `DelegatingBlock.shapeDelegate().value()`。`getShape` 用于选取及交互射线，`getCollisionShape` 为空，不能据此丢弃选框。不要读 `visualBlockState` 或通用串行为的整格形状。客户端坐标按 1/256 格量化，选框不裁剪到单格，不额外扩大射线搜索范围。干态甘蔗和含水海带分别校验。重载后重新取状态和代理。

## 实机点选

- 福字：正背面、左右铰链、上下活板门各切换一次，检查开门后窄条换边、关闭后恢复；不要把背后门的碰撞算到福字上。
- 春联和横幅：北向正面分别对准 X=8 与 X=2、Y=6 与 Y=12，另一轴取中心。前者应命中装饰，后者应穿过留白。检查各段只打开一次所属组编辑，墨囊只扣一次。其余朝向旋转采样点。
- 裹糖金苹果串：验证 4→5→4 时横向外扩和恢复；在本格 X=8、Z=8 从上向下比较直立与侧放命中高度。选框越界与射线是否遍历到锚点是两件事，另测只经过邻格的侧射并记录目标坐标。主手加串、空手取串每次只变化一份，末串消失。
- 分开记录代理形状、Bukkit 结果、增强端准星命中和服务端实际收到的目标方块。未增强客户端仍可能按可视载体选取；不要将其当作服务端代理读值。
