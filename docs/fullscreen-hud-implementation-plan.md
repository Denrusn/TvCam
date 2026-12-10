# 全屏沉浸式 HUD 优化实施计划

## 目标
在独立分支 `feat/fullscreen-immersive-hud` 上按 TDD 实现全屏沉浸式 HUD 与遥控器快捷交互，并在 GitHub Actions 完成全部单元测试与 APK 构建验证。

## 任务拆解

### 任务 1：创建隔离开发分支
- 从 `main` 创建并切换到 `feat/fullscreen-immersive-hud`。

### 任务 2（TDD 红-绿）：纯 Kotlin 状态机 `FullscreenHudState`
- **测试文件**：`app/src/test/java/com/example/FullscreenHudStateTest.kt`
  - 验证初始进入全屏时 `isControlsVisible == false`、`isTopInfoVisible == false`、`isPtzOpen == false`。
  - 验证视频按确定切换显隐，且显示后 3000ms 内可见、>=3000ms 自动隐藏。
  - 验证焦点在底部控制栏或云台面板打开时，超过 3000ms 仍不自动隐藏；焦点离开后重新计时 3000ms 自动隐藏。
  - 验证在底部操作（点击上一路/下一路或按钮交互）刷新 3000ms 计时。
  - 验证沉浸态按左/右切台仅显示顶部信息（2500ms 自动隐藏），不弹出底部菜单。
  - 验证 `onBackPressed()`：云台开启时返回 `CLOSE_PTZ`，否则返回 `EXIT_FULLSCREEN`。
- **实现文件**：`app/src/main/java/com/example/ui/player/FullscreenHudState.kt`

### 任务 3：更新 `RtspStreamTile.kt` 与 `CameraGridBoard.kt`
- `RtspStreamTile`：全屏模式下顶部 OSD 仅受 `showOsd` 控制并增加 `AnimatedVisibility` 淡入淡出；全屏模式不显示底部提示文字；多宫格模式保持原有行为。
- `CameraGridBoard`：传入 `showFullscreenOsd` 与 `isFullscreenControlsVisible`，仅在菜单可见时绑定 `down = fullscreenControlsFocusRequester`。

### 任务 4：更新 `MonitorHomeScreen.kt` 集成状态机与焦点流转
- 进入全屏初始聚焦 `fullscreenTileRequester`。
- 视频点击 / 确定键触发 `onVideoOkPressed`；`←`/`→` 切台触发 `onChannelSwitched`。
- `FullscreenCameraControls` 与 `FullscreenPtzPanel` 使用 `AnimatedVisibility(fadeIn/fadeOut)`，按钮上绑定 `onFocusStateChanged` 与交互重置计时。
- `BackHandler` 委托 `hudState.onBackPressed()` 执行收起云台或直接退出全屏。

### 任务 5：推送 Draft PR 并通过 GitHub Actions 验证
- 推送 `feat/fullscreen-immersive-hud`，创建 Draft PR，确认全部单测（含新增 `FullscreenHudStateTest`）与 APK 打包全绿。
- 进行代码评审，随后向用户汇报并提供分支收尾选项。
