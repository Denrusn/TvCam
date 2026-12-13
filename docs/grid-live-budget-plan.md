# 实施计划：grid-live-budget（D/K/M）

TDD：先写测试（红）→ 最小实现（绿）→ 提交。CI 为唯一测试执行环境。

## T1 预算策略与注册表（纯逻辑）
- 测试：`app/src/test/java/com/example/GridLiveBudgetTest.kt`
  - `liveBudgetIds`：聚焦必实时、预算封顶、LRU 优先补位、显示顺序兜底、budget≤0 全部、聚焦不在可见集时忽略。
  - `TilePlayerRegistry`：同 key 复用、key 变化释放旧对象、retainOnly 释放非保留、releaseAll。
- 实现：`app/src/main/java/com/example/ui/player/GridLiveBudget.kt`。

## T2 设置与内存压力
- `MonitorSettingsRepository.kt`：`gridLiveBudget: Int = 6` + key + setter。
- `MonitorViewModel.kt`：`setGridLiveBudget` / `memoryPressure` state + `onMemoryPressure`。
- `SettingsOverlay.kt` + `MonitorHomeScreen.kt`：设置行（4/6/8/全部）与接线。
- `MainActivity.kt`：ComponentCallbacks2 → onMemoryPressure。

## T3 网格接线（K+D）
- `CameraGridBoard.kt`：LRU recency 列表、`liveIds` 计算、registry 创建/retainOnly/releaseAll、生命周期暂停，`liveDecode` 传入格子。
- `RtspStreamTile.kt`：`liveDecode`/`playerRegistry` 参数；player 改由 registry obtain（无 registry 时保持 remember）；冻结时渲染快照+定格角标；播放中每 3s 与 READY 时抓帧存入外部快照表；registry 模式下 onDispose 不释放播放器。

## 验证
- `git diff --check` → 推送 main → 跟踪 GitHub Actions → Release。
- 真机验收：16 宫格 6 路实时 + 10 路定格快照，无失败黑洞格；焦点移动即激活；切宫格不重连实时格；内存压力下自动只保聚焦。
