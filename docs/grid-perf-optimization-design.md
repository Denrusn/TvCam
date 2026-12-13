# 多宫格性能优化设计（A/B/C）

日期：2026-12-13 ｜ 分支：feat/grid-perf-optimization

## 背景

- 真机 16 宫格：部分画面「一闪一闪」——失败格子走「错误→固定间隔重连→正在连接→再错误」循环，叠加出闪烁。
- 15 路并发超出电视解码能力（硬解实例约 2–4 路；软解 16×1080p 曾 OOM 闪退）。
- 用户 15 路为 TP-Link 形式、当前导入的是 **stream2（子码流）**；「多宫格自动使用子码流」开关因 subRtspUrl 为空形同虚设（导入 stream1 时无子流可用）。
- 静音只是 volume=0，音频轨道仍在解码（最多 16 路音频解码）。

## 决策（用户确认范围：A+B+C，不做 D）

### A. 子码流自动推导
- 新增纯函数 `deriveSubStreamUrl` / `deriveMainStreamUrl`（`model/StreamUrlDerivation.kt`）：
  - `subtype=0↔1`（大华）、`stream1↔stream2`（TP-Link/通用）、路径尾 `/101↔/102`（海康）。
- `CameraEntity.effectiveStreamUrl(preferSubStream=true)`：`subRtspUrl` 为空时回退 `deriveSubStreamUrl(rtspUrl)`，推导不出用主地址。
- 批量导入自动填 `subRtspUrl`；OSD 按「实际播放地址≠主地址」显示 子码流/主码流。
- 全屏保持用户导入的主地址不动（安全优先）。

### B. 重连退避防闪烁
- 纯函数 `reconnectBackoffMs(baseSec, attempts)`：base×2^(attempts-1) 封顶 60s（attempts≤4 指数，之后封顶）。
- 重试期间**保留错误文案**（仅首次连接清空），错误卡片常驻不再闪「正在连接」；STATE_READY 复位计数。

### C. 多宫格音轨彻底关闭
- 纯函数 `gridTileAudioEnabled(mode, isFocused)`：多宫格仅聚焦格子有声；非聚焦格子 `setTrackTypeDisabled(AUDIO)` 真正关闭音频解码。
- 全屏沿用 AudioMode 原语义。

## 不做（本轮）

- D 未聚焦格子冻结/快照降级（用户未选；A+B+C 后视真机效果再定）。
