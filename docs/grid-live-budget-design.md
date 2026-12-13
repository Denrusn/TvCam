# 解码预算与快照冻结设计（D/K/M）

日期：2026-12-13 ｜ 分支：feat/grid-live-budget

## 背景

- 电视硬解并发实例约 2–4 路、软解 16 路内存吃紧：16 格同时解码必然有格子拿不到解码器（加载失败/闪退）。
- 切换 4↔9↔16 宫格时全部播放器销毁重建、集体重连，切布局即重连风暴。

## 决策（用户确认：D+K+M，策略=焦点优先 LRU；不做 S）

### D. 解码预算 + 快照冻结（焦点优先 LRU）
- 新设置「多宫格同时解码路数」`gridLiveBudget`：4 / 6 / 8 / 全部(0)，默认 6。
- 纯函数 `liveBudgetIds(visibleIds, focusedId, recencyIds, budget)`：
  聚焦格永久实时 + 按「最近看过」补足预算 + 其余按显示顺序补位；budget≤0 = 全部实时。
- 超出预算的格子：释放解码器，显示**最后一帧快照**（播放期间每 3s 与首帧就绪时抓取，存于 CameraGridBoard 级 Map 以跨布局保留）+ 「定格」角标。
- 遥控器焦点移到哪格 → 该格进入 LRU 首位并激活实时，挤出最久没看的格子。

### K. 播放器跨布局保持
- `TilePlayerRegistry<T>`（按 cameraId 持有播放器，key=streamUrl+useTcp+preferSw）：
  宫格切换/重新组合时**同一 key 的播放器复用不重连**；key 变化（主/子码流切换）才换。
- 预算 `retainOnly(liveIds)` 释放非实时播放器；CameraGridBoard 整体销毁时 `releaseAll`。
- 生命周期 ON_STOP 暂停全部、ON_START 恢复实时格。

### M. 内存守护
- MainActivity 注册 `ComponentCallbacks2.onTrimMemory(RUNNING_LOW+)` → 压力标记 60 秒。
- 压力期间有效预算强制为 1（只保聚焦格实时），防软解 OOM 闪退。

### 不做（本轮）
- S：SurfaceView 恢复默认（用户未选，保留开关）。
- 轮巡刷新（用户选了焦点优先 LRU，无重连风暴）。
