# 实施计划：grid-perf-optimization（A/B/C）

TDD 顺序：先测试（红）→ 最小实现（绿）→ 提交。CI 为唯一测试执行环境。

## T1 子码流推导（A）
- 测试：`app/src/test/java/com/example/StreamUrlDerivationTest.kt`
  - stream1→stream2 / stream2→stream1、subtype=0↔1、/101↔/102、无匹配返回 null、不影响其他 URL。
  - `CameraEntity.effectiveStreamUrl`：sub 空时回退推导；显式 sub 优先。
- 实现：`model/StreamUrlDerivation.kt`、`data/local/CameraEntity.kt`、`data/repository/CameraRepository.kt`（batchImport 填 sub）、`ui/player/RtspStreamTile.kt`（OSD 标签）。

## T2 重连退避（B）
- 测试：`GridPlaybackDiagnosticsTest` 增 `reconnectBackoffMs` 用例（5s 基数×指数、60s 封顶）。
- 实现：`GridPlaybackDiagnostics.kt` + `RtspStreamTile.kt`（errorAttempts 计数、重试保留错误文案、overlay 优先错误卡片）。

## T3 音轨关闭（C）
- 测试：`GridPlaybackDiagnosticsTest` 增 `gridTileAudioEnabled` 用例。
- 实现：`GridPlaybackDiagnostics.kt` + `CameraGridBoard.kt`（格子音频判定）+ `RtspStreamTile.kt`（setTrackTypeDisabled）。

## 验证
- `git diff --check` 静态检查 → 推送 main → 跟踪 GitHub Actions → Release。
- 真机验收：16 宫格不再闪烁；软解+子码流下 16 路可看；非聚焦格子无音频解码。
