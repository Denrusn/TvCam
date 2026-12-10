# ONVIF L3 实施计划

> 依据 `docs/onvif-design.md` 拆分为按 TDD 顺序推进的细粒度任务，在隔离分支 `feat/onvif-l3` 上实施并通过 GitHub Actions 验证。

### 任务 1：准备分支与权限基线
- **文件路径**：`AndroidManifest.xml`（及 Git 分支 `feat/onvif-l3`）
- **要做的**：
  1. 从当前干净 `main` 切出分支 `feat/onvif-l3`。
  2. 在 `app/src/main/AndroidManifest.xml` 添加 `<uses-permission android:name="android.permission.CHANGE_WIFI_MULTICAST_STATE" />`。
- **验证**：分支切换成功，Manifest 权限声明合法。

### 任务 2：ONVIF 数据模型与 XML 解析（TDD 循环 1）
- **文件路径**：
  - `app/src/test/java/com/example/OnvifProtocolTest.kt`（先写失败测试）
  - `app/src/main/java/com/example/onvif/OnvifModels.kt`
  - `app/src/main/java/com/example/onvif/OnvifXmlParser.kt`
- **要做的**：
  1. **RED**：编写针对海康/TP-Link/小米命名空间差异的 `ProbeMatches`、`GetSystemDateAndTimeResponse`、`GetCapabilitiesResponse`、`GetProfilesResponse`（含分辨率与 PTZ 判断）、`GetStreamUriResponse`、`GetPresetsResponse`、`Fault` 解析测试用例。
  2. **GREEN**：实现 `OnvifModels.kt` 与基于 `XmlPullParser`（忽略 prefix）的 `OnvifXmlParser.kt`。
- **验证**：`OnvifProtocolTest` 解析相关测试通过。

### 任务 3：WS-UsernameToken 校时认证、HTTP Digest 与 SOAP 客户端（TDD 循环 2）
- **文件路径**：
  - `app/src/test/java/com/example/OnvifProtocolTest.kt`
  - `app/src/main/java/com/example/onvif/OnvifSoapClient.kt`
- **要做的**：
  1. **RED**：补充测试覆盖：① `PasswordDigest = Base64(SHA1(Nonce + Created + Password))` 计算与时间偏移修正；② `WWW-Authenticate: Digest` 解析与 MD5 摘要生成；③ 本地 Mock Server 验证 `GetSystemDateAndTime` 校时后携带正确 SOAP Security 头完成请求及 XAddr Host 校正。
  2. **GREEN**：实现 `OnvifSoapClient.kt`。
- **验证**：认证与 Mock SOAP 交互测试通过。

### 任务 4：WS-Discovery 组播发现与 Device/Media/PTZ 服务封装（TDD 循环 3）
- **文件路径**：
  - `app/src/test/java/com/example/OnvifProtocolTest.kt`
  - `app/src/main/java/com/example/onvif/OnvifDiscoveryClient.kt`
  - `app/src/main/java/com/example/onvif/OnvifDeviceService.kt`
- **要做的**：
  1. **RED**：测试双 Probe 报文生成、UUID/IP 去重合并、URL 嵌入凭据、主/子码流按分辨率自动排序（最高为主流、次级为子流），以及本地 Mock HTTP Server 验证 `probeDevice`、`ptzContinuousMove`、`ptzStop`、`getPresets`、`gotoPreset`。
  2. **GREEN**：实现 `OnvifDiscoveryClient.kt`（含 `MulticastLock` 与网卡绑定）和 `OnvifDeviceService.kt`。
- **验证**：`OnvifProtocolTest` 全套协议测试在 GitHub Actions 跑绿。

### 任务 5：Room 数据库 v2 迁移与主/子码流设置（TDD 循环 4）
- **文件路径**：
  - `app/src/main/java/com/example/data/local/CameraEntity.kt`
  - `app/src/main/java/com/example/data/local/MonitorDatabase.kt`
  - `app/src/main/java/com/example/data/repository/CameraRepository.kt`
  - `app/src/main/java/com/example/data/preferences/MonitorSettingsRepository.kt`
  - `app/src/test/java/com/example/ExampleRobolectricTest.kt`
- **要做的**：
  1. **RED**：补充测试验证：① `CameraEntity` 新字段持久化与 `CameraRepository.upsertOnvifCamera(...)`；② 主/子码流选择辅助函数（全屏/1宫格选主码流，多宫格选子码流，无子码流回退主码流）。
  2. **GREEN**：升级 `MonitorDatabase` 到 `version = 2` 并添加 `MIGRATION_1_2`；扩展 `CameraEntity`、`CameraRepository` 与 `MonitorSettingsRepository`（增加 `preferSubStreamInGrid`）。
- **验证**：`ExampleRobolectricTest` 数据库与仓库测试通过。

### 任务 6：电视端播放调度与 ViewModel 状态编排
- **文件路径**：
  - `app/src/main/java/com/example/ui/MonitorViewModel.kt`
  - `app/src/main/java/com/example/ui/player/CameraGridBoard.kt`
  - `app/src/main/java/com/example/ui/player/HeadlessStreamHost.kt`
- **要做的**：
  1. `MonitorViewModel` 接入 `OnvifDiscoveryClient` 与 `OnvifDeviceService`，提供扫描状态、探测并导入摄像头、PTZ 云台移动/停止/预置位方法，以及 `setPreferSubStreamInGrid`。
  2. `CameraGridBoard` 与 `HeadlessStreamHost` 根据 `isFullscreen / gridMode == ONE / preferSubStreamInGrid` 选择传给播放器的 `streamUrl`（注意保留 `camera.id` 作为稳定 key）。
- **验证**：推送分支在 GitHub Actions 编译与测试通过。

### 任务 7：电视端 UI（ONVIF 扫描导入弹窗 + 全屏云台控制 + 设置项）
- **文件路径**：
  - `app/src/main/java/com/example/ui/screens/OnvifDiscoveryDialog.kt`（新建）
  - `app/src/main/java/com/example/ui/screens/CameraManagerOverlay.kt`
  - `app/src/main/java/com/example/ui/screens/SettingsOverlay.kt`
  - `app/src/main/java/com/example/ui/screens/MonitorHomeScreen.kt`
- **要做的**：
  1. 实现纯 TV D-Pad 友好的 `OnvifDiscoveryDialog`：自动聚焦扫描按钮、列表展示发现的设备（IP、品牌/型号）、使用 `TvOutlinedTextField` 输入账号密码探测并一键保存（在空状态引导页和「摄像头管理与排序」均可打开）。
  2. 在 `MonitorHomeScreen` 全屏控制栏增加「云台控制」按钮（仅对 `ptzSupported` 摄像头显示），展开后支持方向控制、变倍 `+/-`、停止、预置位选择，全流程用 `FocusRequester` 保证遥控器操作不丢焦。
  3. 在 `SettingsOverlay` 增加「多宫格自动使用子码流」整行开关（`TvSettingSwitchRow`）。
  4. 在 `CameraManagerOverlay` 编辑框也支持编辑可选子码流地址与查看 ONVIF/PTZ 状态。
- **验证**：推送分支并在 GitHub Actions 通过编译与测试。

### 任务 8：局域网 Web 服务接口与网页端 UI 升级（TDD 循环 5）
- **文件路径**：
  - `app/src/main/java/com/example/network/LanConfigServer.kt`
  - `app/src/main/java/com/example/network/LanWebUiHtml.kt`
  - `app/src/test/java/com/example/ExampleRobolectricTest.kt`
- **要做的**：
  1. **RED**：在 `ExampleRobolectricTest` 补充 `/api/onvif/discover`、`/api/onvif/probe`、`/api/onvif/ptz/*` 接口及 `/api/state` 新字段测试。
  2. **GREEN**：在 `LanServerDelegate` 与 `LanConfigServer` 实现上述接口；升级 `LanWebUiHtml` 增加「局域网自动发现 ONVIF 摄像头」卡片、多宫格自动子码流开关、单路放大页面的 PTZ 方向盘/变倍/预置位控制条。
- **验证**：GitHub Actions 单元测试全绿且 APK 编译通过。

### 任务 9：最终代码评审、README 补充与分支收尾
- **文件路径**：`README.md`
- **要做的**：按 Superpowers 评审流程核对代码质量、更新 `README.md` 说明 ONVIF L1-L3 能力，全量测试通过后交由用户确认合并 `main`。
