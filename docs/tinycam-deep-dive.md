# tinyCam Monitor PRO 多画面机制深度拆解

日期：2026-12-13
目的：在继续优化 TvCam 的 16 宫格之前，先搞清楚 tinyCam 为什么能在同一台电视上稳跑 15 路。

资料来源：tinycammonitor.com 官方手册（Video settings / Camera settings / Camera advanced / UI & behavior / Developer settings / Recording / Background mode / Changelog）、作者 Alexey 在 Wyze 论坛对 Stream Profile 的说明、IPCamTalk / Wyze 社区实测、MIRA Player 对 multiview 芯片瓶颈的说明。

---

## 一、结论先行

tinyCam 能跑 15 路，**不是靠某种"多路复用黑科技"，也不是靠冻结画面轮流显示**，而是把每一路的成本压到极低，让电视芯片扛得住：

1. **多画面自动切子码流**（Stream Profile = Auto）—— 这是最核心的一条，单画面用主流、多画面用子流，几乎不额外增加摄像头侧负载。
2. **Surface 解码器** —— GPU 解码后**直接渲染到屏幕**，官方明确写"Recommended for Android TV"，省掉 CPU 侧逐帧拷贝和后处理。
3. **每路都是原生 ffmpeg RTSP 管线**，不是重型播放器实例。
4. **多画面默认关声音、关抗锯齿、关十字线**（Surface 下这两个功能直接不可用）。
5. **拉伸填满格子**（Keep original aspect ratio 默认关），省缩放计算。
6. **超时容忍度高**（Video timeout 默认 10 秒，可调到 60）。

关键认知修正：**tinyCam 没有"解码预算 / 定格快照 / 只显示 6 路"这种机制**。TvCam 上一轮走的"解码预算 + 冻结"是把资源问题用显示层workaround掩盖，方向与 tinyCam 相反。

---

## 二、官方手册明确记载的机制（一手依据）

### 2.1 Stream Profile：Main / Sub / Auto（决定性机制）

作者 Alexey 在 Wyze 论坛的说明（社区转述原文）：

> "Usually every modern camera has at least two video profiles: main-stream profile (e.g. 1080p@30fps) and sub-stream profile (e.g. 720p@10fps). If auto-stream profile selected, sub-stream will be used in multiple cameras layout, main-stream in single camera layout."

- **Main**：所有布局用主流。
- **Sub**：所有布局用子流。
- **Auto**：单画面主流，多画面子流。
- 入口：抽屉菜单（drawer）的 **Low Bandwidth Profile** toggle（旧版本在 App Settings）。
- API：`/param.cgi?action=update&root.StreamProfile=<main|sub|auto>`。
- 社区重要反馈：**Auto 在部分用户那里是崩溃源**（"The Auto profile causes me the most tinycam crashes"），因为单/多画面切换会触发码流重协商；追求稳定时直接钉死 Sub。
- Advanced settings 里的 **Channel number** 对部分品牌直接决定 video profile——改通道号等于切主流/子流。

### 2.2 解码器：5 种，TV 推荐 Surface

官方 Video settings 页原文：

| 选项 | 实现 | 官方定位 |
|---|---|---|
| Software | CPU 软解 | 全设备可用，兜底方案 |
| Hardware | GPU 硬解 | 省 CPU/电量 |
| Hardware 2 | GPU 硬解（备选实现） | Hardware 异常时尝试 |
| Hardware 3 | GPU 硬解（最新实现） | 新版 Android 推荐，Android 14+ 默认 |
| **Surface** | **GPU 解码 + 直接渲染到屏幕** | **Android TV 推荐** |

- Surface 下 **Anti-aliasing 和 Draw crosshair 被强制关闭且不可用**——即放弃 CPU 侧逐帧后处理。
- 官方兜底建议原文："Switch to another decoder if live view freezes, shows artifacts or the app crashes."
- Android 14+ 默认 Hardware 3；旧设备仅部分测试型号用 Hardware，其余默认 Software。

### 2.3 其他多画面相关设置（全部官方默认值）

| 设置 | 默认 | 多画面意义 |
|---|---|---|
| Keep original aspect ratio | 关 | 视频拉伸填满格子，省缩放 |
| Anti-aliasing | 关 | Surface 下不可用 |
| Draw crosshair | 关 | Surface 下不可用 |
| Video timeout (sec) | 10（范围 1–60） | 弱网下调大减少误报 |
| Rec & audio in multiple layout | 关 | 多画面不监听多路音频，省解码与混音 |
| Sequence mode timeout | 15 秒 | 轮播停留时长 |
| Keep high CPU frequency | 关（Fire TV 开） | 长时间运行控温 |
| RTSP engine | ffmpeg（默认）/ RtspClient | 部分音频编码 RtspClient 不支持 |

### 2.4 架构事实

- 每路摄像头一条**独立管线**：RTSP 会话 → 解封装 → 解码 → 缩放 → 合成到多宫格画布。
- RTSP 引擎是 **ffmpeg**（原生），不是 ExoPlayer 的 RtspMediaSource。
- Background mode 是独立前台服务，用于录像/移动侦测，与前台预览分离。
- 浮窗最多 4 个，默认 PiP。

---

## 三、社区实测与作者确认（二手，但高可信）

- **主流 vs 子流负载差一个数量级**：Wyze V3 实测 Main 1920×1080@15fps ≈ 60 KB/s、Sub 640×360@15fps ≈ 20 KB/s（夜间约 30/15 KB/s）。
- **Shield TV Pro（Tegra X1+）** 社区实测可"full hardware H264 acceleration for every stream, no dropped frames on main streams"——但这是少量路数，不能外推到 16 路主流。
- **multiview 的瓶颈是芯片，不是播放器**（MIRA Player 技术说明）：解码实例数和内存带宽才是硬上限。
- 旧盒子（S905X3 等）社区建议：**稳定显示 2–4 路子码流**已经够用。

---

## 四、官方未披露的部分（不要当事实）

- 没有公开的"多画面每路帧率上限"设置或数值。
- 没有公开的"最大并发解码路数"配置项（由芯片决定）。
- 没有公开的丢帧策略、帧队列长度、非焦点画面降帧采样细节。
- 官方手册没有专门讲 15–16 路的技术白皮书。
- INSTAR Wiki 转述"多画面以低刷新率显示省带宽"——是第三方描述，非官方手册原文。

---

## 五、tinyCam 与 TvCam 现状逐项对照

| 维度 | tinyCam | TvCam 当前（v1.0.25） | 差距 |
|---|---|---|---|
| 多画面码流 | Stream Profile Auto 自动切子流 | `preferSubStreamInGrid` 需手动填子码流地址；已加 URL 推导 | 已补齐推导，但未验证推导地址真能拉通 |
| 解码器 | 5 档含 Surface（TV 推荐），原生 ffmpeg | ExoPlayer 自动选 + 软解优先开关 + TextureView/SurfaceView 开关 | 缺真正的"直接渲染"路径；ExoPlayer 实例更重 |
| 每路音频 | 多画面默认关 | 上一轮已做：仅聚焦格解码音频 | 已对齐 |
| 后处理 | Surface 下关抗锯齿/十字线 | Compose 层叠加 OSD/边框/角标 | TvCam 每格仍有 Compose 合成开销 |
| 超时 | 默认 10 秒可调 60 | 硬编码 8 秒 | 偏短，弱网易误报 |
| 资源兜底 | 无预算/冻结概念，靠子流+Surface 扛 | 解码预算 6 + 冻结快照 | **方向相反**，且冻结快照有 bug（见下） |

---

## 六、对 TvCam 的启示（ revisited ）

1. **"解码预算 6 + 定格"不是 tinyCam 的做法，应重新评估。** tinyCam 是让 16 路都实时但每路极轻；TvCam 现在把 10 路冻结，而且被冻结的格子从没抓过帧 → 黑屏。这解释了用户"最多只能显示 6 路"的反馈。
2. **真正的杠杆在"进入解码之前"**：把每路压到子码流（低分辨率/低帧率），而不是解码后做取舍。用户已导入 stream2，但需要用"摄像头状态/角标"确认实际拉流分辨率，确认推导逻辑没把 stream2 又推导成别的。
3. **Surface 路径要学的是"解码直出"，不是简单切 `surface_type`。** 之前 SurfaceView 试验回归，可能是因为仍走 ExoPlayer 完整播放器栈 + Compose 每格 AndroidView，而不是 tinyCam 那种原生直出。
4. **超时对齐**：把 8 秒改成设置项（默认 10，可调 60），减少"视频流加载失败"误报。
5. **每格 Compose 开销**：TvCam 每格是一个 Composable + PlayerView + OSD 层 + 焦点边框；tinyCam 的多宫格画布更接近原生合成。16 格时这部分开销不可忽视。
6. **不要盲目承诺"16 路全实时"**：官方和社区都承认芯片决定上限，用户电视实际能跑多少路必须实测阶梯压测（4→8→12→16）。

---

## 七、建议的下一步（待用户确认）

用户已在上一轮选择"轮巡刷新"作为 9/16 宫格方案。结合本次学习，建议把方案调整为更接近 tinyCam 的思路：

- 撤销/弱化解码预算冻结，改为**所有格子都短暂实时抓一帧**后再按预算轮巡刷新，彻底消灭黑屏格；
- 同时确认 15 路实际拉的分辨率（加"流信息"角标显示分辨率/码流类型）；
- 把 RTSP 超时设为可调（默认 10 秒）；
- 提供"Surfaceless/直出"试验开关，但明确其兼容风险。

具体实施等用户确认方向后再按 TDD 推进。
