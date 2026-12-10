# ONVIF L3 支持设计文档

## 1. 目标与范围

在 **零新增第三方依赖（方案 A）** 的前提下，为 TvCam 增加完整的 **ONVIF L3** 能力，同时覆盖 **电视端（Android TV D-Pad）** 与 **局域网 Web 端（手机/电脑浏览器）**，重点兼容 **TP-Link、海康威视（Hikvision）、小米（及通用 ONVIF 设备）**。

核心能力范围：
- **L1（自动发现 + 鉴权拉流）**：WS-Discovery（UDP 组播 `239.255.255.250:3702`）扫描局域网设备，输入账号密码后自动校时并获取 RTSP 地址导入。
- **L2（主/子码流自动识别与智能切换）**：解析全部 Media Profiles 分辨率，主码流存 `rtspUrl`、子码流存 `subRtspUrl`；多宫格播放子码流降低解码压力，全屏/1宫格切换高清主码流。
- **L3（PTZ 云台控制与预置位）**：支持 8 方向连续转动（`ContinuousMove`）、停止（`Stop`）、变倍（Zoom +/-）、预置位读取（`GetPresets`）与跳转（`GotoPreset`）。

---

## 2. 技术架构

### 2.1 纯 Kotlin ONVIF 协议层（`com.example.onvif`）

1. **`OnvifModels.kt`**
   - `OnvifDiscoveredDevice(uuid, xAddrs, name, manufacturer, model, ipAddress, scopes)`
   - `OnvifProfile(token, name, videoWidth, videoHeight, ptzSupported, rtspUri)`
   - `OnvifPreset(token, name)`
   - `OnvifProbeResult(deviceInfo, mediaXAddr, ptzXAddr, profiles, primaryProfile, subProfile)`

2. **`OnvifDiscoveryClient.kt`**
   - 申请 `WifiManager.MulticastLock` 保障 Wi-Fi 环境下接收组播包。
   - 构造两条 WS-Discovery `Probe` XML：分别匹配 `dn:NetworkVideoTransmitter` 与空 Types / `tds:Device`，覆盖海康、TP-Link、小米及公版固件。
   - 绑定本机局域网接口发送并收集 `timeoutMs`（默认 2500ms）内所有 `ProbeMatches` 响应，解析后按 UUID / XAddr 去重排序。

3. **`OnvifSoapClient.kt`**
   - 基于 `HttpURLConnection` 发送 SOAP 1.2 (`application/soap+xml; charset=utf-8`) 请求。
   - **WS-UsernameToken 校时认证**：先无认证请求 `GetSystemDateAndTime`，计算 `offsetMs = deviceUtcMs - localUtcMs`，使用修正时间生成 `Nonce` + `Created` + `SHA-1 PasswordDigest`。
   - **HTTP Digest 兜底**：遇到 `401 Unauthorized` 且响应头含 `WWW-Authenticate: Digest` 时，自动计算 MD5 Digest Authorization 重试一次。
   - **地址修正**：保留目标设备真实 `IP:Port` 修正摄像头返回的内网/回环 `XAddr`。

4. **`OnvifXmlParser.kt`**
   - 基于 Android 原生 `XmlPullParser`（忽略命名空间前缀差异）。
   - 解析：`ProbeMatches`、`GetSystemDateAndTimeResponse`、`GetCapabilitiesResponse` / `GetServicesResponse`、`GetDeviceInformationResponse`、`GetProfilesResponse`、`GetStreamUriResponse`、`GetPresetsResponse`、SOAP `Fault` 原因。

5. **`OnvifDeviceService.kt`**
   - 组合以上底层能力对外提供：
     - `probeDevice(xAddr, username, password): Result<OnvifProbeResult>`
     - `ptzContinuousMove(ptzXAddr, profileToken, user, pass, panX, tiltY, zoomX): Result<Unit>`
     - `ptzStop(ptzXAddr, profileToken, user, pass): Result<Unit>`
     - `getPresets(ptzXAddr, profileToken, user, pass): Result<List<OnvifPreset>>`
     - `gotoPreset(ptzXAddr, profileToken, user, pass, presetToken): Result<Unit>`

---

### 3. 数据存储与流调度

1. **Room 数据库升级（`MonitorDatabase` v1 → v2，`MIGRATION_1_2`）**
   - `CameraEntity` 新增字段（均带默认值，保留老数据）：
     - `subRtspUrl: String = ""`
     - `onvifXAddr: String = ""`
     - `onvifMediaXAddr: String = ""`
     - `onvifPtzXAddr: String = ""`
     - `onvifUsername: String = ""`
     - `onvifPassword: String = ""`
     - `onvifProfileToken: String = ""`
     - `ptzSupported: Boolean = false`

2. **主/子码流选择规则**
   - `MonitorSettings` 新增 `preferSubStreamInGrid: Boolean = true`（「多宫格自动使用子码流」）。
   - `CameraGridBoard` / `HeadlessStreamHost` 取流逻辑：
     - 全屏模式或 `GridLayoutMode.ONE` → 始终使用主码流 `camera.rtspUrl`；
     - 多宫格模式且 `preferSubStreamInGrid == true` 且 `camera.subRtspUrl.isNotBlank()` → 使用子码流 `camera.subRtspUrl`。

---

### 4. 双端交互与接口

1. **Android TV 端**
   - 权限：`AndroidManifest.xml` 增加 `CHANGE_WIFI_MULTICAST_STATE`。
   - **ONVIF 扫描发现弹窗（`OnvifDiscoveryDialog.kt`）**：入口位于「摄像头管理与排序」及空状态引导页；支持一键重扫、选中设备输入账号密码探测主/子码流及云台能力、一键添加/更新。
   - **全屏云台操控（`MonitorHomeScreen.kt`）**：当全屏查看 `ptzSupported == true` 的摄像头时，底部控制栏增加「云台控制」开关；开启云台面板后提供方向控制（上/下/左/右 + 停止）、变倍（+/-）和预置位列表一键定位。
   - **设置页（`SettingsOverlay.kt`）**：新增「多宫格自动使用子码流」开关。

2. **局域网 Web 端（`LanConfigServer.kt` + `LanWebUiHtml.kt`）**
   - `/api/state` 摄像头对象补充返回 `subRtspUrl`、`ptzSupported`、`onvifProfileToken`、`isOnvif`。
   - 新增 REST 接口（受 `X-Access-Pin` 保护）：
     - `POST /api/onvif/discover`
     - `POST /api/onvif/probe`（支持 `save: true` 直接写入或更新摄像头）
     - `POST /api/onvif/ptz/move`
     - `POST /api/onvif/ptz/stop`
     - `GET /api/onvif/ptz/presets?cameraId=...`
     - `POST /api/onvif/ptz/goto`
   - 网页端新增「局域网自动扫描 ONVIF 摄像头」卡片及单路放大页「云台 PTZ 与预置位」虚拟操控台。

---

## 5. 测试与验证策略

- 遵循 `AGENTS.md`（不本地执行 Gradle 构建，统一推送分支到 GitHub 通过 Draft PR 触发 GitHub Actions 运行 `:app:testDebugUnitTest` 与 `:app:assembleDebug`）。
- 单元测试重点覆盖：WS-Discovery XML 构造与解析（海康/TP-Link/小米变体）、WS-UsernameToken 校时与 Digest 计算、HTTP Digest 计算、SOAP Capability/Profile/StreamUri/Preset 解析、Room `MIGRATION_1_2`、主/子码流选取逻辑、以及 `/api/onvif/*` HTTP 接口行为。
