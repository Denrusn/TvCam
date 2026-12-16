# 多宫格拉流性能优化（暖池/轮巡/自适应/ONVIF 快照）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 消灭 16 宫格 15 路的轮询重连风暴：轮巡换批改为暖池暂停/恢复，轮巡窗口 ≥ 连接超时，预算自适应降级，冻结格用 ONVIF 快照保活，并下调默认预算/开启软解优先。

**Architecture:** 播放器持有权在 `TilePlayerRegistry`（cameraId → ExoPlayer）。新增三态 `TileDecodeMode`，格子按模式控制 playWhenReady 与渲染分支；`CameraGridBoard` 计算 live/warm/frozen 集合并驱动 registry 保留策略。纯函数集中在 `GridPlaybackDiagnostics.kt` / `GridLiveBudget.kt`，ONVIF 快照复用 `OnvifSoapClient`。

**Tech Stack:** Kotlin + Jetpack Compose + Media3 ExoPlayer RTSP；JUnit + Robolectric 单测（本地只写码，不跑 Gradle，测试在 GitHub Actions 验证）。

**Spec:** `docs/grid-warm-pool-design.md`（设计决策与验收标准）

## Global Constraints

- 禁止本地安装/执行 Gradle 构建；本地只做源码编辑与静态检查（AGENTS.md）。
- 每个任务完成后 commit 并 push 到 `feat/tinycam-alignment`，跟踪 GitHub Actions 直到全绿，失败须修复（AGENTS.md）。
- 不改动 ONVIF 协议栈既有函数的行为，只新增。
- 所有新增纯函数可 JVM 单测（不依赖 Android framework；Bitmap 解码除外，走 Robolectric 或仅测字节层）。
- 中文 UI 文案与现有设置页风格一致。

## Review Focus

- 已存设置兼容：老用户 DataStore 里可能存有 5s 轮巡/6 路预算——默认值只改 fallback，已存值继续生效（预期：不强制迁移）。测试：Task 1 断言 coerce 逻辑读旧值不抛错（读路径不变即可，仅静态确认）。
- WARM→LIVE 恢复后 RTSP 会话可能已被摄像头断开：恢复失败会走现有 `onPlayerError` + 退避重连路径（预期：不新增死锁/静默黑屏）。测试：Task 2 的门控逻辑保证 `shouldStream=false` 时不 prepare，错误路径复用现状。
- 暖池满页（16 路 SW 暂停解码器常驻）内存：预算自适应 + memoryPressure 清暖池兜底（预期：压力时回退到与旧版相同的 1 路实时 + 快照）。测试：Task 3 断言 memoryPressure 优先于 adaptive。
- ONVIF 摄像头 GetSnapshotUri 返回的地址可能是内网错写 IP/端口：必须经 `rewriteXAddrHost` 归一（预期：快照请求打到设备真实 IP）。测试：Task 4 解析+重写单测。
- Web 端与电视端并发抓帧竞争：StreamFrameHub 已有 per-camera mutex，TTL 放宽不改变锁语义（预期：无并发回归）。测试：现有 `ExampleRobolectricTest` 的 `/api/live/frames` 用例继续通过。

---

### Task 1: 设计文档 + 轮巡节奏守卫 + 默认值调整（B）

**Files:**
- Create: `docs/grid-warm-pool-design.md`（已随计划写入，如缺失则补）
- Modify: `app/src/main/java/com/example/ui/player/GridPlaybackDiagnostics.kt`
- Modify: `app/src/main/java/com/example/data/preferences/MonitorSettingsRepository.kt`
- Modify: `app/src/main/java/com/example/ui/player/CameraGridBoard.kt`（仅接线 effective interval）
- Test: `app/src/test/java/com/example/GridPlaybackDiagnosticsTest.kt`

**Interfaces:**
- Produces: `fun effectiveRotationIntervalSec(rotateSec: Int, connectTimeoutSec: Int): Int`（rotateSec<=0 → 0，否则 max(rotateSec, connectTimeoutSec+2)）
- Produces: `MonitorSettings.gridRotateIntervalSec` 默认 15、`gridLiveBudget` 默认 4、`preferSoftwareDecodingInGrid` 默认 true（data class 与 DataStore fallback 同步改）

- [ ] **Step 1: 写失败测试**（GridPlaybackDiagnosticsTest）

```kotlin
@Test
fun `effective rotation interval floors at connect timeout plus 2s`() {
  assertEquals(0, effectiveRotationIntervalSec(0, 10))        // 关闭轮巡保持关闭
  assertEquals(15, effectiveRotationIntervalSec(15, 10))
  assertEquals(12, effectiveRotationIntervalSec(5, 10))       // 5s < 10s+2 → 12s
  assertEquals(7, effectiveRotationIntervalSec(5, 5))
}
```

- [ ] **Step 2: 静态确认失败原因**（本地无 Gradle；以“函数不存在”为预期失败，编译错误即 RED 证据，随 CI 验证）
- [ ] **Step 3: 实现** `effectiveRotationIntervalSec` 于 GridPlaybackDiagnostics.kt；`MonitorSettings` 与 `settingsFlow` fallback 改默认值（rotate 15 / budget 4 / SW true）
- [ ] **Step 4: CameraGridBoard 接线**：`rotateEnabled` 判定与轮询 delay 使用 `effectiveRotationIntervalSec(settings.gridRotateIntervalSec, settings.connectTimeoutSec)`
- [ ] **Step 5: Commit & push & 跟踪 CI**

```bash
git add -A && git commit -m "feat(grid): floor rotation interval at connect timeout and retune defaults"
git push origin feat/tinycam-alignment
```

### Task 2: 三态解码模式 + 暖池（A，核心）

**Files:**
- Create: `app/src/main/java/com/example/ui/player/TileDecodeMode.kt`
- Modify: `app/src/main/java/com/example/ui/player/GridLiveBudget.kt`（registry 返回 handle + warmIdsFor）
- Modify: `app/src/main/java/com/example/ui/player/RtspStreamTile.kt`
- Modify: `app/src/main/java/com/example/ui/player/CameraGridBoard.kt`
- Test: `app/src/test/java/com/example/GridLiveBudgetTest.kt`（更新 obtain 断言 + 新增 warm 用例）

**Interfaces:**
- Produces:
  - `enum class TileDecodeMode { LIVE, WARM, FROZEN }`
  - `fun warmIdsFor(everLiveIds: Collection<Long>, liveIds: Set<Long>, visibleIds: Set<Long>): Set<Long>`（everLive ∩ visible − live）
  - `class TilePlayerHandle<T>(val player: T, val freshlyCreated: Boolean)`；`TilePlayerRegistry.obtain(cameraId, key, factory): TilePlayerHandle<T>`（retainOnly/releaseAll 签名不变）
  - `RtspStreamTile` 参数 `decodeMode: TileDecodeMode = TileDecodeMode.LIVE` 取代 `liveDecode: Boolean`

- [ ] **Step 1: 写失败测试**（GridLiveBudgetTest）

```kotlin
@Test fun `warmIdsFor keeps ever-live visible cameras that are not live`() {
  val everLive = listOf(1L, 2L, 3L, 4L)
  val live = setOf(2L)
  val visible = setOf(1L, 2L, 3L)
  assertEquals(setOf(1L, 3L), warmIdsFor(everLive, live, visible))
}
@Test fun `registry obtain reports freshly created only once per key`() {
  // obtain#1 freshlyCreated=true; obtain#2 同 key → false; 换 key → true 且旧播放器释放
}
@Test fun `retainOnly keeps live and warm entries and drops others`() { /* 现有断言语义不变 */ }
```

- [ ] **Step 2: 确认 RED**（编译失败 = handle/warmIdsFor 未定义）
- [ ] **Step 3: 实现**
  - `TilePlayerRegistry.obtain` 返回 handle；`RtspStreamTile`：
    - `remember` 块用 `registry.obtain(...)`，`freshlyCreated` 存入状态供错峰使用（新建才 `delay(connectDelayMs)`，替代 `connectedOnce`）。
    - `val shouldStream = decodeMode == TileDecodeMode.LIVE`；连接 LaunchedEffect 增加 `shouldStream` key，`false` 时直接 return（不 prepare 不重连）。
    - 新增 `LaunchedEffect(player, decodeMode) { player.playWhenReady = decodeMode == LIVE }`。
    - WARM 分支渲染 PlayerView（暂停帧自然显示）+「定格」角标；FROZEN 分支维持现快照/「排队中」逻辑；快照循环仅在 LIVE 运行；`LaunchedEffect(decodeMode)` 在退出 LIVE 时抓一帧（含 WARM，供后续 FROZEN）。
  - `CameraGridBoard`：`everLiveIds`（mutableStateListOf）累积进入过 live 的 id；`warmIds = warmIdsFor(everLiveIds, gridLiveIds, visibleIds.toSet())`；`memoryPressure` 时 warmIds 强制空；`retainOnly(gridLiveIds + warmIds)`；`GridSlotContent` 透传 `decodeMode = when { id in gridLiveIds -> LIVE; id in warmIds -> WARM; else -> FROZEN }`。
- [ ] **Step 4: 静态自查全项目 `liveDecode` 引用清零（grep），CI 绿**
- [ ] **Step 5: Commit & push & 跟踪 CI**（`feat(grid): warm-pool decode modes with pause/resume rotation`）

### Task 3: 预算自适应降级（E）

**Files:**
- Modify: `app/src/main/java/com/example/ui/player/GridPlaybackDiagnostics.kt`
- Modify: `app/src/main/java/com/example/ui/player/RtspStreamTile.kt`（回调）
- Modify: `app/src/main/java/com/example/ui/player/CameraGridBoard.kt`（计数与预算计算）
- Test: `app/src/test/java/com/example/GridPlaybackDiagnosticsTest.kt`

**Interfaces:**
- Produces: `fun adaptiveBudget(configuredBudget: Int, decoderStarveEvents: Int): Int`（≥2→2；==1→min(configured,4)，configured==0 按 4；否则 configured）
- Produces: `RtspStreamTile` 新参数 `onDecoderStarved: (() -> Unit)? = null`

- [ ] **Step 1: 写失败测试**

```kotlin
@Test fun `adaptive budget degrades on decoder starvation`() {
  assertEquals(6, adaptiveBudget(6, 0))
  assertEquals(4, adaptiveBudget(6, 1))
  assertEquals(4, adaptiveBudget(8, 1))
  assertEquals(2, adaptiveBudget(6, 2))
  assertEquals(2, adaptiveBudget(0, 2))
  assertEquals(4, adaptiveBudget(0, 1))
  assertEquals(0, adaptiveBudget(0, 0))
}
```

- [ ] **Step 2: 确认 RED → Step 3: 实现**（tile 在 `onPlayerError` 且 errorCode ∈ {DECODER_INIT_FAILED, DECODING_FORMAT_EXCEEDS_CAPABILITIES} 时回调；board 用 `mutableIntStateOf` 计数，`gridMode` 变化时复位；有效预算 = `if (memoryPressure) 1 else adaptiveBudget(...)`，替换现有 `if (memoryPressure) 1 else settings.gridLiveBudget` 两处）
- [ ] **Step 4: Commit & push & 跟踪 CI**（`feat(grid): adaptive decode budget on decoder starvation`）

### Task 4: ONVIF 快照刷新（C）

**Files:**
- Modify: `app/src/main/java/com/example/onvif/OnvifSoapClient.kt`（新增 GET 拉取，复用 digest）
- Modify: `app/src/main/java/com/example/onvif/OnvifDeviceService.kt`
- Modify: `app/src/main/java/com/example/ui/player/CameraGridBoard.kt`（FROZEN ONVIF 格 10s 刷新循环）
- Test: `app/src/test/java/com/example/OnvifProtocolTest.kt`

**Interfaces:**
- Produces:
  - `internal fun buildGetSnapshotUriBody(profileToken: String): String`（`trt:GetSnapshotUri` SOAP body，namespace `http://www.onvif.org/ver10/media/wsdl`）
  - `internal fun parseSnapshotUri(responseXml: String): String?`（解析 `tt:Uri` 文本，容错大小写/空）
  - `suspend fun OnvifDeviceService.fetchSnapshot(camera: CameraEntity, timeoutMs: Int = 5_000): Bitmap?`：executeSoap(GetSnapshotUri) → `rewriteXAddrHost(uri, camera.onvifMediaXAddr)` → HttpURLConnection GET（401 时用 `buildHttpDigestAuthorization("GET", path, ...)` 重试）→ `BitmapFactory.decodeByteArray`（Dispatchers.Default）
- Consumes: 现有 `OnvifSoapClient.executeSoap / buildHttpDigestAuthorization / rewriteXAddrHost`

- [ ] **Step 1: 写失败测试**（OnvifProtocolTest）：body 含 ProfileToken 与 trt namespace；样例响应解析出 `http://192.168.1.64/onvif-http/snapshot?Profile_1`；缺 Uri 返回 null；`rewriteXAddrHost` 把 127.0.0.1 快照地址归一到 media xAddr 主机
- [ ] **Step 2: 确认 RED → Step 3: 实现**
- [ ] **Step 4: CameraGridBoard 接线**：`LaunchedEffect(frozenOnvifIds, memoryPressure)` 每 10s 循环，逐格间隔 300ms 拉快照并写入 `frozenFrames`（复用 recycle 语义）；失败静默跳过（保留旧快照）
- [ ] **Step 5: Commit & push & 跟踪 CI**（`feat(onvif): refresh frozen grid tiles via ONVIF snapshot`）

### Task 5: 主线程减负 + Web 无头收敛（D+F）

**Files:**
- Modify: `app/src/main/java/com/example/ui/player/RtspStreamTile.kt`（快照间隔常量）
- Modify: `app/src/main/java/com/example/network/StreamFrameHub.kt`（TTL）
- Modify: `app/src/main/java/com/example/ui/player/HeadlessStreamHost.kt`
- Modify: `app/src/main/java/com/example/ui/screens/MonitorHomeScreen.kt`（透传 memoryPressure）
- Test: `app/src/test/java/com/example/HeadlessStreamSelectTest.kt`（新建）

**Interfaces:**
- Produces:
  - `private const val LIVE_SNAPSHOT_INTERVAL_MS = 10_000L`（替代 3s 循环）
  - `StreamFrameHub.CACHE_TTL_MS = 250L`
  - `const val MAX_HEADLESS_STREAMS = 3`
  - `fun selectHeadlessCameraIds(requestedIds: List<Long>, hasCapturableForeground: (Long) -> Boolean, maxStreams: Int, memoryPressure: Boolean): List<Long>`（memoryPressure → 空；否则 filter{}.take(max)）

- [ ] **Step 1: 写失败测试**

```kotlin
@Test fun `headless selection caps streams and yields nothing under memory pressure`() {
  val req = listOf(1L, 2L, 3L, 4L)
  assertEquals(listOf(1L, 2L, 3L), selectHeadlessCameraIds(req, { false }, 3, memoryPressure = false))
  assertEquals(emptyList(), selectHeadlessCameraIds(req, { false }, 3, memoryPressure = true))
  assertEquals(listOf(2L), selectHeadlessCameraIds(req, { it == 2L }, 3, false)) // 可抓帧的前台源被跳过
}
```

- [ ] **Step 2: 确认 RED → Step 3: 实现**（HeadlessStreamHost 循环改用该纯函数；MonitorHomeScreen 传 `memoryPressure = state.memoryPressure`）
- [ ] **Step 4: Commit & push & 跟踪 CI**（`perf(network): slower tile snapshots, longer hub TTL, capped headless pool`）

### Task 6: 收尾验证与交付

**Files:**
- Modify: `README.md`（性能设置段落：新默认值说明）

- [ ] **Step 1: grep 全局确认**：无 `liveDecode` 残留、无 `MAX_HEADLESS_STREAMS = 6` 残留、`connectedOnce` 语义已被 freshlyCreated 取代
- [ ] **Step 2: push 最终提交，等待 GitHub Actions 全绿**（`:app:testDebugUnitTest` + assembleDebug），失败则定位修复重推
- [ ] **Step 3: 更新 `.workbuddy/memory/`（新建当日 md）：记录根因、决策与真机复测清单（16 宫格 15 路无重连风暴、无解码器失败、WARM 恢复即时出画、FROZEN ONVIF 快照刷新）**

---

## Self-Review 结论

- 覆盖：设计文档 A–F 全部有条目对应 Task 1–5，Task 6 为验收收尾。
- 类型一致性：`TilePlayerHandle`/`TileDecodeMode`/`adaptiveBudget`/`effectiveRotationIntervalSec`/`selectHeadlessCameraIds` 各任务引用一致。
- Review Focus 五项均有对应任务测试或静态确认。
