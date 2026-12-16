# 多宫格拉流性能优化设计（暖池 + 轮巡节奏 + 自适应预算 + ONVIF 快照）

日期：2026-12-16 ｜ 基线：v1.0.27（09ef643）

## 背景（真机根因）

16 宫格 15 路卡顿、部分格「拉流失败」。根因是当前"解码预算 6 + 5 秒轮巡"策略自身制造的重连风暴：

1. **P1 轮巡窗口 < 连接超时**：轮巡 5s < 连接超时 10s，慢响应摄像头永远到不了 STATE_READY 就被换掉释放，反复报连接超时。
2. **P2 释放与新建同时发生**：每 5s 一次性释放 5–6 个播放器/MediaCodec 并同时新建 5–6 个，解码器实例（真机硬解上限约 2–4）释放-初始化竞争 → `ERROR_CODE_DECODER_INIT_FAILED`。
3. **P3 主线程快照抖动**：每个实时格每 3s 主线程 `TextureView.getBitmap()` ×6 路，叠加 Web 端 StreamFrameHub 抓帧。
4. **P4 默认预算 6 偏高**（设置文案自述"硬解建议 4"）。
5. **P5 Web 无头解码叠加**：手机网页浏览时再多开最多 6 路解码。

## 决策（用户确认：A–F 全做）

### A. 暖池（Warm Pool）——消灭轮巡换批的销毁重建

- `TileDecodeMode { LIVE, WARM, FROZEN }` 取代布尔 `liveDecode`：
  - **LIVE**：播放、解码、按节奏抓快照（现状）。
  - **WARM**：持有同一播放器但 `playWhenReady=false` 暂停——暂停态保留最后一帧画面（PlayerView 天然显示）与解码器/会话，换批回 LIVE 时**零重连即时出画**。
  - **FROZEN**：播放器已释放，显示最近快照（「定格」角标，现状不变）。
- 暖池成员 = 「曾经 LIVE 过 ∩ 当前可见 − LIVE」，容量即页面格数（≤16），不做上限淘汰——换批期间永远不释放播放器。
- `TilePlayerRegistry.obtain` 返回 `TilePlayerHandle(player, freshlyCreated)`：新建的播放器才做连接错峰与 prepare；WARM→LIVE 直接 resume。
- 内存压力（memoryPressure）时暖池清空（全部降为 FROZEN，预算=1）。
- 解码器数量守恒：实时+暖池 ≤ 页面格数，预算控制的是「同时解码」路数，暖池暂停态不产生解码负载（CPU≈0，内存为解码器缓冲）。

### B. 轮巡节奏守卫

- 默认轮巡间隔 5s → **15s**（tinyCam Sequence 同款；仅影响未显式改过设置的用户）。
- `effectiveRotationIntervalSec(rotateSec, connectTimeoutSec) = max(rotate, connectTimeout + 2)`：轮巡窗口保证 ≥ 连接超时，杜绝 P1。
- 新建播放器（含轮巡冷启动）按格位错峰连接（复用 `gridConnectDelayMs`），仅错误重试跳过错峰。

### C. ONVIF 快照刷新（冻结格保活）

- 新增 `OnvifDeviceService.fetchSnapshot(camera)`：`GetSnapshotUri`（复用 OnvifSoapClient WS-UsernameToken + HTTP Digest）→ HTTP GET 拉取 JPEG。
- FROZEN 且 ONVIF 的格子每 10s 刷新快照（内部 300ms 错峰），非 ONVIF 格子维持现有快照。
- WARM 格子显示暂停帧（比快照新），不刷快照。

### D. 主线程减负

- LIVE 快照节奏 3s → **10s**（快照仅供 FROZEN 显示与 Web 预览兜底；首帧与退出 LIVE/WARM 时仍各抓一次）。
- StreamFrameHub JPEG 缓存 TTL 70ms → 250ms。

### E. 预算自适应降级

- `adaptiveBudget(configured, starveEvents)`：格子报 `DECODER_INIT_FAILED` / `DECODING_FORMAT_EXCEEDS_CAPABILITIES` 时计数；≥2 次 → 预算 2；1 次 → min(configured,4)；0 次 → configured（"全部"按 4 处理再降级）。切换宫格布局时复位。
- 默认值调整：`gridLiveBudget` 6 → **4**；`preferSoftwareDecodingInGrid` false → **true**（真机验证 tinyCam 15 路靠 H.264 软解；软解无硬解并发实例上限，配合子码流 CPU 可控；无软解码器的电视回退硬解）。

### F. Web 无头解码收敛

- `MAX_HEADLESS_STREAMS` 6 → 3；内存压力期间不开任何无头流。
- 抽出纯函数 `selectHeadlessCameraIds` 便于单测。

## 验收标准

1. 16 宫格 15 路：轮巡换批时无「正在连接」风暴，格子从 WARM 回 LIVE 即时出画；FROZEN 格有快照或 ONVIF 刷新画面。
2. 全程无 `解码器启动失败`（或出现后预算自动降至 2 且画面恢复）。
3. 现有全部单测通过；新增纯函数单测覆盖 B/C/E/F。
4. GitHub Actions 全绿并发布新版本。
