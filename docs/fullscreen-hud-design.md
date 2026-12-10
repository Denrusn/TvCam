# 全屏沉浸式 HUD 与遥控器交互优化设计

## 1. 背景与问题
在 Android TV 全屏查看单路摄像头画面时，当前存在以下干扰观看的问题：
1. 底部 `FullscreenCameraControls`（「返回多宫格 / 上一路 / 下一路 / 云台控制」）进入全屏后直接获焦且永不自动隐藏，长期遮挡画面底部。
2. `RtspStreamTile` 在 `isFullscreen == true` 时只要 `showOsd || focused` 就常驻渲染左上角摄像头名与右上角协议/分辨率角标，并附加一行焦点操作提示文本，持续遮挡画面顶部。

## 2. 交互规格（已由用户确认）
采用 **方案 A（纯净沉浸式）**，仅针对**全屏单路查看模式**改造；**多宫格模式**保持现状（受设置项 `showOsdOverlay` 控制）。

### 2.1 进入全屏时
- 默认焦点落在全屏视频画面（`fullscreenTileRequester`）上。
- 左上角摄像头名、右上角协议/分辨率/音量角标、底部操作菜单栏以及操作提示文字**全部默认隐藏**（零遮挡观看；仅在连接中或连接异常时显示状态提示）。

### 2.2 遥控器按键行为
| 按键 | 场景 | 行为 |
|---|---|---|
| **确定 (OK / Enter)** | 焦点在全屏画面上 | 切换显隐：**同时显示或立即隐藏**「顶部角标信息 + 底部操作菜单」。显示后若 **3 秒无操作**自动淡出隐藏。 |
| **左 / 右 (D-Pad Left / Right)** | 焦点在全屏画面上 | 直接切换 **上一路 / 下一路** 摄像头。若菜单当前隐藏，仅短暂浮现顶部角标 **2.5 秒** 提示当前摄像头名称与分辨率后自动淡出，不弹出底部菜单；若菜单已显示，则刷新 3 秒自动隐藏倒计时。 |
| **下 (D-Pad Down)** | 底部菜单可见时 | 将焦点移入底部菜单按钮栏（「返回多宫格 / 上一路 / 下一路 / 云台控制」）。焦点停留在菜单或云台面板内时**暂停自动隐藏**。 |
| **上 (D-Pad Up)** | 焦点在底部菜单上 | 焦点返回全屏视频画面，并启动 3 秒自动隐藏倒计时。 |
| **返回 (Back)** | 云台面板已展开 | 先收起云台面板，焦点回到控制栏，并重置 3 秒倒计时。 |
| **返回 (Back)** | 云台面板未展开 | 直接退出全屏**返回多宫格**，并将焦点恢复到原先点击进入全屏的监控格子。 |

## 3. 架构与模块划分
1. **状态机 `FullscreenHudState.kt`**（`com.example.ui.player`）
   - 纯 Kotlin 不可变状态与纯函数转换（接收 `nowMs` 参数，无 Android/Compose 依赖，便于完备单元测试）：
     - `onEnterFullscreen()`
     - `onVideoOkPressed(nowMs)`
     - `onChannelSwitched(nowMs)`
     - `onControlsFocusChanged(focused, nowMs)`
     - `onControlsInteraction(nowMs)`
     - `onTogglePtz(nowMs)` / `onClosePtz(nowMs)`
     - `onBackPressed()` -> 返回 `FullscreenBackAction`（`CLOSE_PTZ` / `EXIT_FULLSCREEN`）与新状态
     - `tick(nowMs)` -> 处理 3s 菜单+信息自动隐藏与 2.5s 切台信息自动隐藏
   - 常量：`CONTROLS_AUTO_HIDE_MS = 3000L`、`SWITCH_OSD_AUTO_HIDE_MS = 2500L`

2. **组件层 `RtspStreamTile.kt` & `CameraGridBoard.kt`**
   - `RtspStreamTile` 增加 `showFocusHint: Boolean = true` 或在 `isFullscreen == true` 时：
     - 顶部 OSD 使用 `AnimatedVisibility(fadeIn/fadeOut)` 由外部传入的 `showOsd` 控制，不再因 `focused` 强制显示。
     - 全屏模式下不渲染冗长按键文字提示，保持画面纯净。
   - `CameraGridBoard`：
     - 接收 `showFullscreenOsd: Boolean` 与 `controlsVisible: Boolean`。
     - 仅当 `controlsVisible` 为 `true` 时绑定 `down = fullscreenControlsFocusRequester`。
     - 当处于全屏且刚切台或刚进入时，配合 `fullscreenTileFocusRequester` 维持视频画面焦点稳定。

3. **主屏层 `MonitorHomeScreen.kt`**
   - 使用 `FullscreenHudState` 驱动全屏顶部角标显隐、底部 `AnimatedVisibility` 菜单显隐以及 250ms 周期 `LaunchedEffect` 定时检查 `tick(System.currentTimeMillis())`。
   - 追踪底部菜单按钮及云台面板的焦点聚合状态（`onControlsFocusChanged`）。
   - 底部菜单自动隐藏后若焦点意外停留在已不可见控件上，自动把焦点交还给 `fullscreenTileRequester`。
