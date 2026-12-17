# 局域网监控 TV（TvCam）

一款专为 **Android TV / 电视盒子** 打造的局域网 RTSP 网络摄像头多宫格监控应用，支持电视遥控器（D-Pad）全流程操作，并内置局域网 Web 实时监控与配置服务，手机/电脑扫码即可看画面、配地址、调排序、控电视。

---

## 核心功能

### 1. 电视端多宫格监控墙与 ONVIF 控制
- **ONVIF L3 全流程支持（零额外依赖纯 Kotlin 实现）**：
  - **自动扫描发现（WS-Discovery）**：电视端与手机网页端均可一键扫描局域网 TP-Link、海康威视、小米等 ONVIF 摄像头，输入账号密码自动校时认证并拉取码流（含 WS-UsernameToken 与 HTTP Digest 双鉴权兼容）。
  - **主/子码流智能调度**：自动识别高/低分辨率码流，4/6/9/16 宫格默认使用低带宽子码流，点击全屏或 1 宫格自动切换高清主码流。
  - **PTZ 云台与预置位**：全屏查看支持云台的摄像头时，电视遥控器与手机网页端均支持上下左右转动、停止、变倍（+/-）与预置位一键定位。
- **7 种宫格布局**：支持 `1宫格`、`2分屏`、`4宫格 (2×2)`、`1+5 主副屏`、`6宫格 (3×2)`、`9宫格 (3×3)`、`16宫格 (4×4)` 自由切换。
- **RTSP 低延迟播放**：基于 Jetpack Media3 ExoPlayer RTSP 模块，支持 TCP / UDP 协议切换、适应/铺满画面比例、断流自动重连、多页自动轮巡、屏幕常亮及 OSD 状态角标（在线状态、通道号、名称、协议、分辨率）。
- **三种音频策略**：全部静音、仅聚焦窗口有声、全部开启声音。
- **Android TV 遥控器深度适配**：
  - 方向键在监控格子、顶部菜单栏、弹窗、输入框及整行开关之间顺畅移动，焦点高亮清晰可见。
  - 点击任意格子进入 1×1 全屏聚焦，支持底部控制栏与左右键快速切换上/下一路。
  - 遥控器 `Menu / Info` 键快速显隐顶部工具栏，`ChannelUp / ChannelDown` 键翻页或切换镜头。

### 2. 局域网 Web 实时监控与配置服务（默认端口 `18680`）
应用启动后在电视本机运行轻量 HTTP 服务（可在设置中切换端口 `18680 / 18688 / 28680 / 38680`，端口冲突时自动顺延尝试），通过首页或「扫码配置」展示二维码：
- **网页实时多宫格监控画面**：手机/电脑打开即可直接观看与电视一致的 `1 / 2 / 4 / 1+5 / 6 / 9 / 16` 宫格实时视频（服务端复用电视前台硬件解码帧 + 按需后台解码，兼容 H.264 / H.265 等摄像头编码），支持网页单路放大、全屏观看与「同步电视 / 仅网页浏览」双模式切换。
- **快捷录入与管理**：支持海康威视、大华/乐橙、TP-Link、宇视 RTSP 模板一键填入，摄像头增删改、排序、启用/隐藏、JSON/CSV 批量导入导出。
- **访问保护**：可选设置局域网访问 PIN 密码。

### 3. 自动检查更新与安装
- 启动时自动检查 GitHub Releases 最新版本（也可在「设置 → 软件版本与更新」或网页端手动触发）。
- 内置多个经国内直连实测可用的 GitHub 加速代理（`gh-proxy.org`、`ghfast.top`、`gh-proxy.com`）与直连自动回退机制，支持自定义镜像或直连切换。
- 确认更新后自动后台下载 APK 并显示实时进度条，下载完成后自动调起系统安装器覆盖升级。

---

## 技术栈

| 模块 | 技术选型 |
|---|---|
| 语言与 UI | Kotlin + Jetpack Compose（Material 3，TV D-Pad 焦点交互） |
| 音视频播放 | AndroidX Media3 ExoPlayer + `media3-exoplayer-rtsp` |
| 本地持久化 | Room（摄像头列表）+ DataStore Preferences（系统与播放设置） |
| 局域网服务 | NanoHTTPD（REST API + 二进制多路视频帧协议 + 单页 Web 控制台） |
| 二维码生成 | ZXing Core |
| 应用内更新 | HttpURLConnection + `FileProvider` + GitHub Releases `update.json` |

---

## 多宫格性能优化（v1.0.28+）

针对 15+ 路摄像头在 16 宫格下的卡顿与拉流失败，引入了以下机制（详见 `docs/grid-warm-pool-design.md`）：

| 优化项 | 说明 |
|---|---|
| **暖池（Warm Pool）** | 轮巡换批时不再销毁重建播放器，而是 `playWhenReady=false` 暂停保活（WARM 态），切回即时恢复，零重连、零解码器竞争。三态：LIVE（实时解码）、WARM（暂停保留最后一帧）、FROZEN（释放播放器显示快照）。 |
| **轮巡节奏守卫** | 默认轮巡间隔 5s → **15s**（tinyCam 同款）；强制 `轮巡间隔 ≥ 连接超时 + 2s`，杜绝格子连不上就被换掉的重连风暴。 |
| **预算自适应降级** | 检测到解码器初始化失败（`DECODER_INIT_FAILED`）自动降预算：1次→4路，≥2次→2路，切换布局复位。 |
| **默认值回正** | 解码预算 6→4、轮巡 5s→15s、**多宫格优先软件解码默认开启**（H.264 软解无硬解 2–4 路并发上限，配合子码流 CPU 可控）。 |
| **ONVIF 快照刷新** | FROZEN 态且具备 ONVIF 能力的格子，每 10s 用 `GetSnapshotUri` 拉取 JPEG 刷新画面（300ms 错峰），比 RTSP 轮巡轻量数量级。 |
| **主线程减负** | LIVE 快照抓取 3s→10s；StreamFrameHub JPEG 缓存 TTL 70ms→250ms。 |
| **Web 无头解码收敛** | 并发上限 6→3 路；内存压力期间完全关闭。 |

---

## 快速使用

## 目录结构

```text
TvCam/
├── .github/workflows/build-apk.yml     # GitHub Actions：单元测试、APK 打包与 Release 自动发布
├── AGENTS.md                           # 协作与构建规范
├── app/src/main/java/com/example/
│   ├── MainActivity.kt                 # 应用入口
│   ├── data/
│   │   ├── local/                      # Room 数据库、DAO 与 CameraEntity
│   │   ├── preferences/                # DataStore 设置仓库
│   │   └── repository/                 # 摄像头业务仓库与流地址校验
│   ├── model/                          # 宫格/音频/缩放/流状态枚举
│   ├── network/
│   │   ├── LanConfigServer.kt          # 内嵌 HTTP 服务与 REST / 实时帧接口
│   │   ├── LanServerManager.kt         # 服务启停、端口顺延与二维码管理
│   │   ├── LanWebUiHtml.kt             # 手机/PC 端单页实时监控与配置界面
│   │   ├── StreamFrameHub.kt           # 前台/后台视频帧抓取缓存与二进制打包中心
│   │   ├── NetworkUtils.kt             # 局域网网卡枚举
│   │   └── QrCodeGenerator.kt          # 二维码生成
│   ├── onvif/                          # 纯 Kotlin ONVIF WS-Discovery / SOAP 认证 / Media / PTZ 协议栈
│   ├── update/
│   │   └── AppUpdateManager.kt         # 版本检查、多代理自动回退下载与安装
│   └── ui/
│       ├── MonitorViewModel.kt         # 全局状态与更新/轮巡/服务生命周期编排
│       ├── components/                 # TV 焦点按钮、输入框、整行开关等组件
│       ├── player/                     # 多宫格网格、RTSP 播放器视图与后台按需解码池
│       └── screens/                    # 主监控屏、摄像头管理、扫码配对、设置、更新弹窗
└── app/src/test/java/com/example/      # JUnit / Robolectric 单元测试
```

---

## 快速使用

1. 从 [Releases](https://github.com/Denrusn/TvCam/releases/latest) 下载最新 `LanCamTV-v*.apk` 安装到 Android TV 或电视盒子。
2. 打开应用后，用手机扫描屏幕二维码或浏览器访问页面提示的 `http://<电视局域网IP>:18680`。
3. 在网页端输入摄像头名称和 RTSP 地址（如 `rtsp://admin:123456@192.168.1.64:554/h264/ch1/main/av_stream`），保存后电视即刻加载画面。

---

## 构建与发布约定

- 本项目构建与单元测试统一通过 GitHub Actions（`.github/workflows/build-apk.yml`）在云端执行（详见 [`AGENTS.md`](AGENTS.md)）。
- 推送到 `main` / `master` 分支或推送 `v*` 标签会自动运行 `:app:testDebugUnitTest`、构建签名一致的 Debug APK，并发布至 GitHub Releases（附带 APK 与 `update.json` 清单）。
