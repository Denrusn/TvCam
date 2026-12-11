package com.example.network

object LanWebUiHtml {

  val HTML_CONTENT: String =
    """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <title>局域网监控 · 控制台</title>
  <style>
    :root {
      --bg: #0a0d12;
      --surface: #121720;
      --surface2: #1a2230;
      --surface3: #202a3b;
      --border: #283448;
      --primary: #38bdf8;
      --primary-dark: #0284c7;
      --success: #10b981;
      --danger: #ef4444;
      --warn: #f59e0b;
      --text: #f1f5f9;
      --muted: #94a3b8;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      padding: 0;
      background: var(--bg);
      color: var(--text);
      font-family: -apple-system, BlinkMacSystemFont, "PingFang SC", "Microsoft YaHei", sans-serif;
      line-height: 1.5;
      padding-bottom: 48px;
    }
    header {
      position: sticky;
      top: 0;
      z-index: 30;
      background: rgba(10, 13, 18, 0.96);
      backdrop-filter: blur(10px);
      border-bottom: 1px solid var(--border);
    }
    .header-top {
      max-width: 1180px;
      margin: 0 auto;
      padding: 12px 16px 10px 16px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 10px;
      flex-wrap: wrap;
    }
    .brand { display: flex; align-items: center; gap: 10px; }
    .dot {
      width: 10px; height: 10px; border-radius: 50%;
      background: var(--success);
      box-shadow: 0 0 8px var(--success);
      flex-shrink: 0;
    }
    .dot.paused { background: var(--warn); box-shadow: 0 0 8px var(--warn); }
    .brand h1 { font-size: 17px; margin: 0; font-weight: 700; }
    .brand small { display: block; font-size: 12px; color: var(--muted); }
    .header-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }

    /* Top Categorized Navigation Tabs */
    .nav-tabs-wrap {
      max-width: 1180px;
      margin: 0 auto;
      padding: 0 16px 10px 16px;
      display: flex;
      gap: 8px;
      overflow-x: auto;
      scrollbar-width: none;
    }
    .nav-tabs-wrap::-webkit-scrollbar { display: none; }
    .nav-tab {
      border: 1px solid var(--border);
      background: var(--surface2);
      color: var(--muted);
      border-radius: 10px;
      padding: 8px 14px;
      font-size: 13px;
      font-weight: 600;
      cursor: pointer;
      white-space: nowrap;
      display: inline-flex;
      align-items: center;
      gap: 6px;
      transition: all 0.15s;
    }
    .nav-tab:hover { border-color: var(--primary); color: var(--text); }
    .nav-tab.active {
      background: rgba(56, 189, 248, 0.18);
      border-color: var(--primary);
      color: var(--primary);
    }
    .tab-pill {
      font-size: 11px;
      padding: 1px 6px;
      border-radius: 999px;
      background: rgba(148, 163, 184, 0.18);
      color: var(--text);
    }
    .nav-tab.active .tab-pill {
      background: rgba(56, 189, 248, 0.25);
      color: var(--primary);
    }

    .container {
      max-width: 1180px;
      margin: 0 auto;
      padding: 14px;
      display: flex;
      flex-direction: column;
      gap: 14px;
    }
    .tab-panel { display: none; flex-direction: column; gap: 14px; }
    .tab-panel.active { display: flex; }

    .card {
      background: var(--surface);
      border: 1px solid var(--border);
      border-radius: 14px;
      padding: 16px;
    }
    .card-title {
      font-size: 15px;
      font-weight: 700;
      margin: 0 0 12px 0;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      flex-wrap: wrap;
    }
    .card-desc {
      font-size: 12px;
      color: var(--muted);
      margin: -6px 0 12px 0;
    }
    .badge {
      font-size: 12px;
      padding: 2px 8px;
      border-radius: 999px;
      background: rgba(56, 189, 248, 0.14);
      color: var(--primary);
      font-weight: 600;
    }
    .badge-live { background: rgba(16, 185, 129, 0.16); color: var(--success); }
    .badge-warn { background: rgba(245, 158, 11, 0.16); color: var(--warn); }
    label { display: block; font-size: 12px; color: var(--muted); margin-bottom: 5px; }
    input[type="text"], input[type="password"], textarea, select {
      width: 100%;
      padding: 10px 12px;
      border-radius: 10px;
      border: 1px solid var(--border);
      background: var(--surface2);
      color: var(--text);
      font-size: 14px;
      outline: none;
    }
    input:focus, textarea:focus, select:focus { border-color: var(--primary); }
    .form-row { margin-bottom: 12px; }
    .preset-row { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 12px; }
    .chip {
      border: 1px solid var(--border);
      background: var(--surface2);
      color: var(--muted);
      padding: 6px 10px;
      border-radius: 8px;
      font-size: 12px;
      cursor: pointer;
    }
    .chip.active { border-color: var(--primary); color: var(--primary); background: rgba(56,189,248,0.12); }
    .btn {
      border: none;
      border-radius: 10px;
      padding: 10px 14px;
      font-size: 13px;
      font-weight: 600;
      cursor: pointer;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 6px;
      transition: opacity 0.15s, border-color 0.15s;
    }
    .btn:active { opacity: 0.8; }
    .btn:disabled { opacity: 0.4; cursor: not-allowed; }
    .btn-primary { background: var(--primary); color: #06131f; width: 100%; }
    .btn-sm { padding: 6px 10px; font-size: 12px; border-radius: 8px; }
    .btn-ghost { background: var(--surface2); color: var(--text); border: 1px solid var(--border); }
    .btn-active { background: rgba(56,189,248,0.18); color: var(--primary); border: 1px solid var(--primary); }
    .btn-danger { background: rgba(239,68,68,0.16); color: #fca5a5; border: 1px solid rgba(239,68,68,0.35); }

    /* Sub-mode segmented bar (used inside Add tab) */
    .sub-tabs {
      display: flex;
      gap: 8px;
      flex-wrap: wrap;
      background: var(--surface);
      border: 1px solid var(--border);
      border-radius: 12px;
      padding: 8px;
    }
    .sub-tab-btn {
      flex: 1;
      min-width: 150px;
      padding: 9px 12px;
      border-radius: 9px;
      border: 1px solid transparent;
      background: transparent;
      color: var(--muted);
      font-size: 13px;
      font-weight: 600;
      cursor: pointer;
      text-align: center;
    }
    .sub-tab-btn.active {
      background: rgba(56, 189, 248, 0.16);
      border-color: var(--primary);
      color: var(--primary);
    }
    .add-subpanel { display: none; }
    .add-subpanel.active { display: block; }

    /* Live Monitor Wall */
    .wall-card { padding: 12px; }
    .wall-toolbar-grid {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      margin-bottom: 10px;
      align-items: center;
      justify-content: space-between;
    }
    .toolbar-box {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 6px;
      background: var(--surface2);
      border: 1px solid var(--border);
      border-radius: 10px;
      padding: 6px 8px;
    }
    .toolbar-label {
      font-size: 11px;
      font-weight: 700;
      color: var(--primary);
      padding: 0 4px;
      text-transform: uppercase;
    }
    .grid-btn {
      padding: 5px 9px;
      border-radius: 7px;
      border: 1px solid var(--border);
      background: var(--surface);
      color: var(--text);
      font-size: 12px;
      font-weight: 600;
      cursor: pointer;
    }
    .grid-btn.active {
      background: rgba(56, 189, 248, 0.2);
      border-color: var(--primary);
      color: var(--primary);
    }

    .wall-stage {
      position: relative;
      width: 100%;
      background: #05070b;
      border: 1px solid var(--border);
      border-radius: 12px;
      padding: 4px;
      overflow: hidden;
    }
    .wall-stage.browser-fullscreen {
      border-radius: 0;
      border: none;
      height: 100vh;
      display: flex;
      flex-direction: column;
      padding: 6px;
    }
    .wall-grid {
      display: grid;
      gap: 4px;
      width: 100%;
    }
    .wall-stage.browser-fullscreen .wall-grid {
      flex: 1;
      height: 100%;
    }
    .wall-grid.mode-1 { grid-template-columns: 1fr; }
    .wall-grid.mode-2 { grid-template-columns: repeat(2, 1fr); }
    .wall-grid.mode-4 { grid-template-columns: repeat(2, 1fr); }
    .wall-grid.mode-6 { grid-template-columns: repeat(3, 1fr); }
    .wall-grid.mode-9 { grid-template-columns: repeat(3, 1fr); }
    .wall-grid.mode-16 { grid-template-columns: repeat(4, 1fr); }
    .wall-grid.mode-1plus5 {
      grid-template-columns: repeat(3, 1fr);
      grid-template-rows: repeat(3, 1fr);
    }
    .wall-grid.mode-1plus5 .tile-hero {
      grid-column: 1 / 3;
      grid-row: 1 / 3;
      aspect-ratio: auto !important;
      height: 100%;
    }
    @media (max-width: 600px) {
      .wall-grid.mode-6 { grid-template-columns: repeat(2, 1fr); }
      .wall-grid.mode-16 { grid-template-columns: repeat(2, 1fr); }
    }

    .stream-tile {
      position: relative;
      background: #000;
      border: 1.5px solid #222d3f;
      border-radius: 8px;
      overflow: hidden;
      aspect-ratio: 16 / 9;
      cursor: pointer;
      user-select: none;
      transition: border-color 0.15s;
    }
    .stream-tile:hover { border-color: var(--primary); }
    .stream-tile.focused-tile { border-color: var(--primary); border-width: 2px; }
    .wall-stage.browser-fullscreen .stream-tile { aspect-ratio: auto; min-height: 0; }
    .stream-tile.empty-tile {
      background: rgba(18, 23, 32, 0.72);
      border-style: dashed;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      color: var(--muted);
      font-size: 12px;
      gap: 4px;
    }
    .tile-canvas, .tile-img {
      position: absolute;
      inset: 0;
      width: 100%;
      height: 100%;
      display: block;
    }
    .osd-bar {
      position: absolute;
      top: 6px;
      left: 6px;
      right: 6px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 6px;
      pointer-events: none;
      z-index: 4;
    }
    .osd-pill {
      display: inline-flex;
      align-items: center;
      gap: 5px;
      background: rgba(0, 0, 0, 0.7);
      color: #fff;
      font-size: 11px;
      font-weight: 600;
      padding: 3px 7px;
      border-radius: 6px;
      max-width: 68%;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
    .osd-meta {
      background: rgba(0, 0, 0, 0.7);
      color: #cbd5e1;
      font-size: 10px;
      padding: 3px 6px;
      border-radius: 6px;
      white-space: nowrap;
    }
    .status-dot { width: 7px; height: 7px; border-radius: 50%; flex-shrink: 0; }
    .status-dot.live { background: var(--success); }
    .status-dot.connecting { background: var(--warn); }
    .status-dot.error { background: var(--danger); }

    .tile-overlay {
      position: absolute;
      inset: 0;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 6px;
      pointer-events: none;
      z-index: 3;
      padding: 8px;
      text-align: center;
    }
    .spinner {
      width: 24px;
      height: 24px;
      border: 2.5px solid rgba(56, 189, 248, 0.25);
      border-top-color: var(--primary);
      border-radius: 50%;
      animation: spin 0.9s linear infinite;
    }
    @keyframes spin { to { transform: rotate(360deg); } }
    .error-box {
      background: rgba(0, 0, 0, 0.78);
      border: 1px solid rgba(239, 68, 68, 0.45);
      border-radius: 8px;
      padding: 6px 10px;
      font-size: 11px;
      color: #fecaca;
      max-width: 90%;
    }
    .tile-hint {
      position: absolute;
      bottom: 6px;
      right: 6px;
      background: rgba(0, 0, 0, 0.76);
      color: var(--primary);
      font-size: 10px;
      padding: 2px 7px;
      border-radius: 5px;
      opacity: 0;
      transition: opacity 0.15s;
      pointer-events: none;
      z-index: 4;
    }
    .stream-tile:hover .tile-hint { opacity: 1; }

    .fullscreen-controls {
      margin-top: 8px;
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: center;
      gap: 8px;
      background: var(--surface2);
      border: 1px solid var(--border);
      border-radius: 10px;
      padding: 8px 12px;
    }

    .two-col {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 14px;
    }
    @media (max-width: 820px) { .two-col { grid-template-columns: 1fr; } }

    /* Categorized Settings Grid */
    .settings-grid {
      display: grid;
      grid-template-columns: repeat(2, 1fr);
      gap: 14px;
    }
    @media (max-width: 860px) { .settings-grid { grid-template-columns: 1fr; } }
    .setting-item {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      padding: 10px 12px;
      background: var(--surface2);
      border: 1px solid var(--border);
      border-radius: 10px;
      margin-bottom: 8px;
    }
    .setting-item:last-child { margin-bottom: 0; }
    .setting-info { min-width: 0; flex: 1; }
    .setting-title { font-size: 13px; font-weight: 600; color: var(--text); }
    .setting-sub { font-size: 11px; color: var(--muted); }
    .setting-control { flex-shrink: 0; }
    .setting-control select { width: auto; min-width: 140px; padding: 7px 10px; font-size: 13px; }

    .cam-list { display: flex; flex-direction: column; gap: 10px; }
    .cam-item {
      background: var(--surface2);
      border: 1px solid var(--border);
      border-radius: 12px;
      padding: 12px;
      display: flex;
      flex-direction: column;
      gap: 10px;
    }
    .cam-item.disabled { opacity: 0.55; }
    .cam-top { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; }
    .cam-meta { min-width: 0; flex: 1; }
    .cam-name { font-size: 15px; font-weight: 700; display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
    .cam-index {
      font-size: 11px;
      background: rgba(56,189,248,0.16);
      color: var(--primary);
      padding: 1px 6px;
      border-radius: 6px;
    }
    .cam-proto {
      font-size: 11px;
      background: rgba(148,163,184,0.15);
      color: var(--muted);
      padding: 1px 6px;
      border-radius: 6px;
    }
    .cam-url {
      font-size: 12px;
      color: var(--muted);
      word-break: break-all;
      margin-top: 4px;
      font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    }
    .cam-actions { display: flex; flex-wrap: wrap; gap: 6px; }
    .empty { text-align: center; padding: 28px 12px; color: var(--muted); font-size: 14px; }
    .toast {
      position: fixed;
      bottom: 20px;
      left: 50%;
      transform: translateX(-50%);
      background: #1e293b;
      color: #fff;
      border: 1px solid var(--primary);
      padding: 10px 18px;
      border-radius: 999px;
      font-size: 13px;
      z-index: 100;
      display: none;
      box-shadow: 0 8px 24px rgba(0,0,0,0.45);
    }
    .modal-backdrop {
      position: fixed; inset: 0; background: rgba(0,0,0,0.72);
      display: none; align-items: center; justify-content: center; padding: 16px; z-index: 90;
    }
    .modal-backdrop.open { display: flex; }
    .modal-box {
      width: 100%; max-width: 460px; background: var(--surface);
      border: 1px solid var(--border); border-radius: 16px; padding: 18px;
    }
    .row-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
  </style>
</head>
<body>
  <header>
    <div class="header-top">
      <div class="brand">
        <div id="headerDot" class="dot"></div>
        <div>
          <h1>局域网电视监控台</h1>
          <small id="serverSubtitle">正在同步电视状态...</small>
        </div>
      </div>
      <div class="header-actions">
        <span class="badge badge-live" id="liveFpsBadge">预览连接中</span>
        <button class="btn btn-sm btn-ghost" id="togglePlayBtn" onclick="togglePreview()">暂停画面</button>
        <button class="btn btn-sm btn-ghost" onclick="loadState()">刷新同步</button>
      </div>
    </div>

    <nav class="nav-tabs-wrap" aria-label="功能分类导航">
      <button class="nav-tab active" data-tab="live" onclick="switchMainTab('live')">📺 实时监控画面</button>
      <button class="nav-tab" data-tab="cameras" onclick="switchMainTab('cameras')">📋 摄像头列表与排序 <span class="tab-pill" id="camCountTab">0</span></button>
      <button class="nav-tab" data-tab="add" onclick="switchMainTab('add')">➕ 添加 / 扫描接入</button>
      <button class="nav-tab" data-tab="settings" onclick="switchMainTab('settings')">⚙️ 电视与系统设置</button>
    </nav>
  </header>

  <div class="container">
    <!-- TAB 1: Live Multi-Grid Monitor Wall -->
    <section class="tab-panel active" id="panel-live">
      <div class="card wall-card" id="monitorWallCard">
        <div class="wall-toolbar-grid">
          <div class="toolbar-box">
            <span class="toolbar-label">宫格布局</span>
            <div id="gridButtons" style="display:flex; flex-wrap:wrap; gap:4px;"></div>
          </div>

          <div class="toolbar-box">
            <span class="toolbar-label">翻页</span>
            <button class="btn btn-sm btn-ghost" onclick="changeWebPage(-1)">◀ 上一页</button>
            <span class="badge" id="pageBadge">1 / 1</span>
            <button class="btn btn-sm btn-ghost" onclick="changeWebPage(1)">下一页 ▶</button>
          </div>

          <div class="toolbar-box">
            <span class="toolbar-label">视图控制</span>
            <button class="btn btn-sm btn-active" id="syncTvBtn" onclick="toggleSyncTv()" title="开启后切换宫格或翻页会同步遥控电视">同步电视: 开</button>
            <button class="btn btn-sm btn-ghost" id="qualityBtn" onclick="toggleQuality()">画质: 标准</button>
            <button class="btn btn-sm btn-ghost" onclick="toggleBrowserFullscreen()">网页全屏</button>
          </div>
        </div>

        <div class="wall-stage" id="wallStage">
          <div class="wall-grid mode-4" id="wallGrid"></div>
        </div>

        <div class="fullscreen-controls" id="webFullscreenControls" style="display:none;">
          <button class="btn btn-sm btn-active" onclick="setWebFocusedCamera(null)">← 返回多宫格</button>
          <button class="btn btn-sm btn-ghost" onclick="stepWebFocusedCamera(-1)">◀ 上一路</button>
          <button class="btn btn-sm btn-ghost" onclick="stepWebFocusedCamera(1)">下一路 ▶</button>
          <button class="btn btn-sm btn-ghost" onclick="syncFocusedToTv()">同步电视聚焦此路</button>
        </div>

        <div class="fullscreen-controls" id="webPtzControls" style="display:none; flex-direction:column; gap:8px;">
          <div style="display:flex; flex-wrap:wrap; gap:6px; justify-content:center; align-items:center;">
            <span class="badge">ONVIF 云台控制</span>
            <button class="btn btn-sm btn-ghost" onclick="webPtzMove(0, 0.5, 0)">▲ 上</button>
            <button class="btn btn-sm btn-ghost" onclick="webPtzMove(0, -0.5, 0)">▼ 下</button>
            <button class="btn btn-sm btn-ghost" onclick="webPtzMove(-0.5, 0, 0)">◀ 左</button>
            <button class="btn btn-sm btn-ghost" onclick="webPtzMove(0.5, 0, 0)">▶ 右</button>
            <button class="btn btn-sm btn-danger" onclick="webPtzStop()">■ 停止</button>
            <button class="btn btn-sm btn-ghost" onclick="webPtzMove(0, 0, 0.5)">＋ 放大</button>
            <button class="btn btn-sm btn-ghost" onclick="webPtzMove(0, 0, -0.5)">－ 缩小</button>
          </div>
          <div id="webPtzPresets" style="display:flex; flex-wrap:wrap; gap:6px; justify-content:center;"></div>
        </div>
      </div>
    </section>

    <!-- TAB 2: Camera List & Sort -->
    <section class="tab-panel" id="panel-cameras">
      <div class="card">
        <div class="card-title">
          <span>摄像头列表与排序 (<span id="camCount">0</span>)</span>
          <div style="display:flex; gap:8px; align-items:center;">
            <button class="btn btn-sm btn-active" type="button" onclick="switchMainTab('add'); switchAddMode('manual');">＋ 添加新摄像头</button>
            <button class="btn btn-sm btn-ghost" type="button" onclick="switchMainTab('add'); switchAddMode('onvif');">📡 扫描 ONVIF</button>
          </div>
        </div>
        <p class="card-desc">列表从上到下的顺序对应电视多宫格的通道顺序，可随时上移、下移、置顶或隐藏。</p>
        <div id="cameraList" class="cam-list"></div>
      </div>
    </section>

    <!-- TAB 3: Add / ONVIF Scan / Batch Import -->
    <section class="tab-panel" id="panel-add">
      <div class="sub-tabs" role="tablist">
        <button class="sub-tab-btn active" data-addmode="onvif" onclick="switchAddMode('onvif')">📡 ONVIF 自动扫描（推荐）</button>
        <button class="sub-tab-btn" data-addmode="manual" onclick="switchAddMode('manual')">✏️ 手动填写 RTSP 地址</button>
        <button class="sub-tab-btn" data-addmode="batch" onclick="switchAddMode('batch')">📦 批量导入 / 导出</button>
      </div>

      <!-- Mode 1: ONVIF Discovery -->
      <div class="card add-subpanel active" id="addpanel-onvif">
        <div class="card-title">
          <span>ONVIF 局域网自动发现与接入</span>
          <button class="btn btn-sm btn-active" id="onvifScanBtn" type="button" onclick="scanOnvifDevices()">扫描局域网设备</button>
        </div>
        <p class="card-desc">自动发现海康、TP-Link、小米等 ONVIF 摄像头，一键拉取主/子码流和云台控制参数。</p>
        <div id="onvifDiscoveredList" class="preset-row" style="margin-bottom:12px;">
          <span style="font-size:12px; color:var(--muted);">点击右上角「扫描局域网设备」开始搜索，或直接在下方填写 ONVIF 服务地址</span>
        </div>
        <div class="row-2 form-row">
          <div>
            <label for="onvifXAddr">ONVIF 服务地址</label>
            <input id="onvifXAddr" type="text" placeholder="http://192.168.1.x/onvif/device_service" />
          </div>
          <div>
            <label for="onvifName">显示名称（可留空自动识别）</label>
            <input id="onvifName" type="text" placeholder="例如：客厅云台" />
          </div>
        </div>
        <div class="row-2 form-row">
          <div>
            <label for="onvifUser">ONVIF 用户名</label>
            <input id="onvifUser" type="text" value="admin" />
          </div>
          <div>
            <label for="onvifPass">ONVIF 密码</label>
            <input id="onvifPass" type="password" placeholder="摄像头管理密码" />
          </div>
        </div>
        <button class="btn btn-primary" id="onvifProbeBtn" type="button" onclick="probeAndSaveOnvif()">自动探测主/子码流并接入电视</button>
      </div>

      <!-- Mode 2: Manual RTSP Add -->
      <div class="card add-subpanel" id="addpanel-manual">
        <div class="card-title">
          <span>手动添加 RTSP 摄像头</span>
          <span class="badge">实时同步电视</span>
        </div>
        <div class="form-row">
          <label>常用品牌地址模板（点击自动填入，再按实际 IP 与密码修改）</label>
          <div class="preset-row">
            <button class="chip" type="button" onclick="applyPreset('海康威视', 'rtsp://admin:123456@192.168.1.64:554/h264/ch1/main/av_stream')">海康主码流</button>
            <button class="chip" type="button" onclick="applyPreset('海康子码流', 'rtsp://admin:123456@192.168.1.64:554/h264/ch1/sub/av_stream')">海康子码流</button>
            <button class="chip" type="button" onclick="applyPreset('大华/乐橙', 'rtsp://admin:admin123@192.168.1.108:554/cam/realmonitor?channel=1&subtype=1')">大华摄像头</button>
            <button class="chip" type="button" onclick="applyPreset('TP-Link', 'rtsp://admin:123456@192.168.1.100:554/stream2')">TP-Link</button>
            <button class="chip" type="button" onclick="applyPreset('宇视', 'rtsp://admin:123456@192.168.1.120:554/video1')">宇视</button>
          </div>
        </div>
        <div class="row-2 form-row">
          <div>
            <label for="addName">摄像头名称</label>
            <input id="addName" type="text" placeholder="例如：大门入口、客厅、车库" />
          </div>
          <div>
            <label for="addTcp">传输协议</label>
            <select id="addTcp">
              <option value="true">TCP (推荐，抗丢包)</option>
              <option value="false">UDP (超低延迟)</option>
            </select>
          </div>
        </div>
        <div class="form-row">
          <label for="addUrl">RTSP 主码流地址</label>
          <input id="addUrl" type="text" placeholder="rtsp://用户名:密码@192.168.1.x:554/..." />
        </div>
        <div class="row-2 form-row">
          <div>
            <label for="addSubUrl">RTSP 子码流地址（可选，多宫格优先用）</label>
            <input id="addSubUrl" type="text" placeholder="留空则始终使用主码流" />
          </div>
          <div>
            <label for="addEnabled">默认状态</label>
            <select id="addEnabled">
              <option value="true">启用显示</option>
              <option value="false">暂不显示</option>
            </select>
          </div>
        </div>
        <button class="btn btn-primary" type="button" onclick="addCamera()">添加并同步到电视</button>
      </div>

      <!-- Mode 3: Batch Import/Export -->
      <div class="card add-subpanel" id="addpanel-batch">
        <div class="card-title">
          <span>批量导入 / 导出配置</span>
          <button class="btn btn-sm btn-ghost" type="button" onclick="exportCameras()">导出当前配置 JSON</button>
        </div>
        <div class="form-row">
          <label for="batchInput">每行一个（格式：名称,rtsp://地址）或粘贴导出的 JSON 数组</label>
          <textarea id="batchInput" rows="8" placeholder="大门口,rtsp://admin:123456@192.168.1.64:554/h264/ch1/sub/av_stream&#10;客厅,rtsp://admin:123456@192.168.1.65:554/stream2"></textarea>
        </div>
        <div class="row-2">
          <button class="btn btn-ghost" type="button" onclick="batchImport(false)">追加导入</button>
          <button class="btn btn-danger" type="button" onclick="batchImport(true)">覆盖原有列表并导入</button>
        </div>
      </div>
    </section>

    <!-- TAB 4: Categorized TV & System Settings -->
    <section class="tab-panel" id="panel-settings">
      <div class="settings-grid">
        <!-- Category 1: Display & Layout -->
        <div class="card">
          <div class="card-title">
            <span>1. 画面与显示设置</span>
            <span class="badge">同步电视</span>
          </div>
          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">电视默认宫格布局</div>
              <div class="setting-sub">切换后电视立即改变分屏网格</div>
            </div>
            <div class="setting-control">
              <select id="setGridModeSelect" onchange="updateSettings({ gridMode: this.value })">
                <option value="1">1 宫格 (全屏)</option>
                <option value="2">2 分屏</option>
                <option value="4">4 宫格 (2×2)</option>
                <option value="1+5">1+5 主副屏</option>
                <option value="6">6 宫格 (3×2)</option>
                <option value="9">9 宫格 (3×3)</option>
                <option value="16">16 宫格 (4×4)</option>
              </select>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">视频画面填充比例</div>
              <div class="setting-sub">适应黑边保留完整画面，或裁剪铺满格位</div>
            </div>
            <div class="setting-control">
              <select id="scaleModeSelect" onchange="updateSettings({ scaleMode: this.value })">
                <option value="fit">完整适应 (保持比例)</option>
                <option value="fill">铺满画面 (自动裁剪)</option>
              </select>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">多页自动轮巡间隔</div>
              <div class="setting-sub">摄像头总数超过单页格数时自动翻页</div>
            </div>
            <div class="setting-control">
              <select id="carouselIntervalSelect" onchange="updateSettings({ carouselIntervalSec: Number(this.value) })">
                <option value="0">关闭轮巡</option>
                <option value="15">每 15 秒</option>
                <option value="30">每 30 秒</option>
                <option value="60">每 60 秒</option>
              </select>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">显示角标信息 (OSD)</div>
              <div class="setting-sub">显示通道编号、名称、协议和分辨率</div>
            </div>
            <div class="setting-control">
              <button class="btn btn-sm btn-ghost" id="osdToggleBtn" onclick="toggleOsdSetting()">开启</button>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">顶部工具栏时钟与屏幕常亮</div>
              <div class="setting-sub">防止电视监控期间休眠息屏</div>
            </div>
            <div class="setting-control" style="display:flex; gap:6px;">
              <button class="btn btn-sm btn-ghost" id="clockToggleBtn" onclick="toggleClockSetting()">时钟</button>
              <button class="btn btn-sm btn-ghost" id="keepScreenBtn" onclick="toggleKeepScreenSetting()">常亮</button>
            </div>
          </div>
        </div>

        <!-- Category 2: Stream & Audio -->
        <div class="card">
          <div class="card-title">
            <span>2. 码流、声音与断流重连</span>
            <span class="badge">电视策略</span>
          </div>
          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">多宫格自动使用子码流</div>
              <div class="setting-sub">多画面时优先用子码流省带宽，全屏自动切主码流</div>
            </div>
            <div class="setting-control">
              <button class="btn btn-sm btn-ghost" id="subStreamToggleBtn" onclick="toggleSubStreamSetting()">已开启</button>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">多画面声音策略</div>
              <div class="setting-sub">控制电视扬声器输出哪些通道音频</div>
            </div>
            <div class="setting-control">
              <select id="audioModeSelect" onchange="updateSettings({ audioMode: this.value })">
                <option value="mute">全部静音</option>
                <option value="focused">仅聚焦窗口有声</option>
                <option value="all">全部开启声音</option>
              </select>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">断流自动重连</div>
              <div class="setting-sub">网络波动或摄像头重启后自动恢复</div>
            </div>
            <div class="setting-control">
              <button class="btn btn-sm btn-ghost" id="autoReconnectBtn" onclick="toggleAutoReconnectSetting()">已开启</button>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">重连等待间隔</div>
              <div class="setting-sub">断开后延迟多久发起重连</div>
            </div>
            <div class="setting-control">
              <select id="reconnectDelaySelect" onchange="updateSettings({ reconnectDelaySec: Number(this.value) })">
                <option value="3">3 秒</option>
                <option value="5">5 秒</option>
                <option value="10">10 秒</option>
                <option value="15">15 秒</option>
              </select>
            </div>
          </div>
        </div>

        <!-- Category 3: Floating Window Defaults -->
        <div class="card">
          <div class="card-title">
            <span>3. 单路悬浮窗默认参数</span>
            <span class="badge">实时生效</span>
          </div>
          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">悬浮窗停靠位置</div>
              <div class="setting-sub">正在悬浮播放时会即时移动过去</div>
            </div>
            <div class="setting-control">
              <select id="floatingCornerSelect" onchange="updateSettings({ floatingCorner: this.value })">
                <option value="top_left">左上角</option>
                <option value="top_right">右上角</option>
                <option value="bottom_left">左下角</option>
                <option value="bottom_right">右下角</option>
              </select>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">悬浮窗尺寸</div>
              <div class="setting-sub">按 16:9 比例缩放显示</div>
            </div>
            <div class="setting-control">
              <select id="floatingSizeSelect" onchange="updateSettings({ floatingWindowSize: this.value })">
                <option value="small">小窗 (240×135)</option>
                <option value="medium">中窗 (320×180)</option>
                <option value="large">大窗 (420×236)</option>
              </select>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">悬浮窗透明度</div>
              <div class="setting-sub">降低透明度可减少遮挡其他应用画面</div>
            </div>
            <div class="setting-control">
              <select id="floatingOpacitySelect" onchange="updateSettings({ floatingOpacityPercent: Number(this.value) })">
                <option value="100">100% 不透</option>
                <option value="85">85%</option>
                <option value="70">70%</option>
              </select>
            </div>
          </div>

          <div class="setting-item">
            <div class="setting-info">
              <div class="setting-title">悬浮窗声音、角标与码流</div>
              <div class="setting-sub">一键开关小窗静音、名称显示与子码流</div>
            </div>
            <div class="setting-control" style="display:flex; gap:6px; flex-wrap:wrap; justify-content:flex-end;">
              <button class="btn btn-sm btn-ghost" id="floatingMuteBtn" onclick="toggleFloatingSetting('floatingMuted')">静音</button>
              <button class="btn btn-sm btn-ghost" id="floatingOsdBtn" onclick="toggleFloatingSetting('floatingShowOsd')">角标</button>
              <button class="btn btn-sm btn-ghost" id="floatingSubBtn" onclick="toggleFloatingSetting('floatingUseSubStream')">子码流</button>
            </div>
          </div>
        </div>

        <!-- Category 4: App Update & Mirror Config -->
        <div class="card">
          <div class="card-title">
            <span>4. 软件版本与更新配置</span>
            <span class="badge" id="appVersionBadge">v-</span>
          </div>
          <div class="form-row">
            <label for="updateMirrorInput">下载加速镜像前缀（留空自动优选 gh-proxy.org / ghfast.top / gh-proxy.com）</label>
            <input id="updateMirrorInput" type="text" placeholder="留空自动优选，或填 direct 强制直连" />
          </div>
          <div class="form-row">
            <label for="updateTokenInput">GitHub 访问令牌（可选，私有仓库时填写）</label>
            <input id="updateTokenInput" type="password" placeholder="留空则保持当前配置" />
          </div>
          <div class="row-2" style="margin-top:12px;">
            <button class="btn btn-ghost" type="button" onclick="saveUpdateConfig()">保存更新配置</button>
            <button class="btn btn-primary" type="button" onclick="triggerTvUpdateCheck()">让电视立即检查更新</button>
          </div>
        </div>
      </div>
    </section>
  </div>

  <!-- Edit Modal -->
  <div id="editModal" class="modal-backdrop">
    <div class="modal-box">
      <h3 style="margin:0 0 12px 0; font-size:16px;">编辑摄像头</h3>
      <input type="hidden" id="editId" />
      <div class="form-row">
        <label for="editName">名称</label>
        <input id="editName" type="text" />
      </div>
      <div class="form-row">
        <label for="editUrl">RTSP 主码流地址</label>
        <input id="editUrl" type="text" />
      </div>
      <div class="form-row">
        <label for="editSubUrl">RTSP 子码流地址（可选，多宫格优先用）</label>
        <input id="editSubUrl" type="text" />
      </div>
      <div class="row-2 form-row">
        <div>
          <label for="editTcp">协议</label>
          <select id="editTcp">
            <option value="true">TCP (推荐)</option>
            <option value="false">UDP</option>
          </select>
        </div>
        <div>
          <label for="editEnabled">状态</label>
          <select id="editEnabled">
            <option value="true">启用显示</option>
            <option value="false">隐藏</option>
          </select>
        </div>
      </div>
      <div class="row-2">
        <button class="btn btn-ghost" type="button" onclick="closeEditModal()">取消</button>
        <button class="btn btn-primary" type="button" onclick="saveEdit()">保存修改</button>
      </div>
    </div>
  </div>

  <!-- PIN Modal -->
  <div id="pinModal" class="modal-backdrop">
    <div class="modal-box">
      <h3 style="margin:0 0 8px 0; font-size:16px;">请输入访问密码</h3>
      <p style="margin:0 0 12px 0; font-size:13px; color:var(--muted);">电视端已开启局域网配置 PIN 保护</p>
      <div class="form-row">
        <input id="pinInput" type="password" placeholder="输入电视上设置的访问密码" />
      </div>
      <button class="btn btn-primary" type="button" onclick="submitPin()">验证进入</button>
    </div>
  </div>

  <div id="toast" class="toast"></div>

  <script>
    const GRIDS = [
      { code: '1', label: '1宫格', slots: 1, cls: 'mode-1' },
      { code: '2', label: '2分屏', slots: 2, cls: 'mode-2' },
      { code: '4', label: '4宫格', slots: 4, cls: 'mode-4' },
      { code: '1+5', label: '1+5屏', slots: 6, cls: 'mode-1plus5' },
      { code: '6', label: '6宫格', slots: 6, cls: 'mode-6' },
      { code: '9', label: '9宫格', slots: 9, cls: 'mode-9' },
      { code: '16', label: '16宫格', slots: 16, cls: 'mode-16' }
    ];

    let state = { cameras: [], settings: {}, serverInfo: {} };
    let accessPin = localStorage.getItem('tv_monitor_pin') || '';
    let activeMainTab = 'live';
    let syncWithTv = true;
    let webGridMode = null;
    let webPage = 0;
    let webFocusedId = null;
    let previewEnabled = true;
    let highQuality = false;
    let streamLoopToken = 0;
    let activeAbort = null;
    let hasFirstFrame = {};
    let liveStatusMap = {};
    let fpsTimestamps = [];
    const textDecoder = new TextDecoder('utf-8');

    function switchMainTab(tab) {
      activeMainTab = tab;
      document.querySelectorAll('.nav-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.tab === tab);
      });
      document.querySelectorAll('.tab-panel').forEach(p => {
        p.classList.toggle('active', p.id === 'panel-' + tab);
      });
      restartLiveLoop();
    }

    function switchAddMode(mode) {
      document.querySelectorAll('.sub-tab-btn').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.addmode === mode);
      });
      document.querySelectorAll('.add-subpanel').forEach(p => {
        p.classList.toggle('active', p.id === 'addpanel-' + mode);
      });
      if (mode === 'manual') {
        setTimeout(() => { document.getElementById('addName').focus(); }, 60);
      }
    }

    function showToast(msg) {
      const el = document.getElementById('toast');
      el.textContent = msg;
      el.style.display = 'block';
      clearTimeout(window.__toastTimer);
      window.__toastTimer = setTimeout(() => { el.style.display = 'none'; }, 2400);
    }

    async function apiFetch(path, options = {}) {
      const headers = Object.assign({ 'Content-Type': 'application/json; charset=utf-8' }, options.headers || {});
      if (accessPin) headers['X-Access-Pin'] = accessPin;
      const res = await fetch(path, Object.assign({}, options, { headers }));
      if (res.status === 401) {
        document.getElementById('pinModal').classList.add('open');
        throw new Error('需要访问密码');
      }
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || '请求失败');
      return data;
    }

    function submitPin() {
      accessPin = document.getElementById('pinInput').value.trim();
      localStorage.setItem('tv_monitor_pin', accessPin);
      document.getElementById('pinModal').classList.remove('open');
      loadState();
    }

    function applyPreset(name, url) {
      const nameInput = document.getElementById('addName');
      if (!nameInput.value.trim()) nameInput.value = name;
      document.getElementById('addUrl').value = url;
    }

    function getEnabledCameras() {
      return (state.cameras || []).filter(c => c.enabled);
    }

    function getActiveGridInfo() {
      const code = webGridMode || (state.settings && state.settings.gridMode) || '4';
      return GRIDS.find(g => g.code === code) || GRIDS[2];
    }

    function getVisibleCameras() {
      const enabled = getEnabledCameras();
      if (webFocusedId != null) {
        const cam = enabled.find(c => c.id === webFocusedId);
        if (cam) return [cam];
      }
      const grid = getActiveGridInfo();
      const totalPages = Math.max(1, Math.ceil(enabled.length / grid.slots));
      if (webPage >= totalPages) webPage = totalPages - 1;
      if (webPage < 0) webPage = 0;
      const start = webPage * grid.slots;
      return enabled.slice(start, start + grid.slots);
    }

    async function loadState() {
      try {
        state = await apiFetch('/api/state');
        (state.cameras || []).forEach(c => {
          liveStatusMap[c.id] = {
            status: c.liveStatus || 0,
            error: c.liveError || '',
            resolution: c.resolutionLabel || ''
          };
        });
        if (syncWithTv && state.serverInfo) {
          webGridMode = (state.settings && state.settings.gridMode) || '4';
          webPage = state.serverInfo.currentPage || 0;
          const tvFocus = state.serverInfo.focusedCameraId;
          webFocusedId = tvFocus && tvFocus > 0 ? tvFocus : null;
        }
        render();
      } catch (e) {
        if (e.message !== '需要访问密码') showToast(e.message);
      }
    }

    function setToggleBtn(id, active, trueText, falseText) {
      const btn = document.getElementById(id);
      if (!btn) return;
      btn.className = 'btn btn-sm ' + (active ? 'btn-active' : 'btn-ghost');
      btn.textContent = active ? trueText : falseText;
    }

    function render() {
      const cams = state.cameras || [];
      const enabledCams = getEnabledCameras();
      const settings = state.settings || {};
      const info = state.serverInfo || {};
      document.getElementById('serverSubtitle').textContent =
        (info.deviceName || 'Android TV') + ' · 已启用 ' + enabledCams.length + '/' + cams.length + ' 路';
      document.getElementById('camCount').textContent = String(cams.length);
      document.getElementById('camCountTab').textContent = String(cams.length);
      document.getElementById('appVersionBadge').textContent =
        'v' + (info.versionName || '1.0') + ' (Build ' + (info.versionCode || 1) + ')' + (settings.hasUpdateAuthToken ? ' · 已配令牌' : '');
      const mirrorEl = document.getElementById('updateMirrorInput');
      if (mirrorEl && document.activeElement !== mirrorEl) {
        mirrorEl.value = settings.updateMirrorPrefix || '';
      }

      const grid = getActiveGridInfo();
      const totalPages = Math.max(1, Math.ceil(enabledCams.length / grid.slots));
      if (webPage >= totalPages) webPage = totalPages - 1;
      if (webPage < 0) webPage = 0;
      document.getElementById('pageBadge').textContent = (webPage + 1) + ' / ' + totalPages;

      // Sync Settings Controls
      document.getElementById('setGridModeSelect').value = settings.gridMode || '4';
      document.getElementById('scaleModeSelect').value = settings.scaleMode || 'fit';
      document.getElementById('carouselIntervalSelect').value = String(settings.carouselIntervalSec || 0);
      document.getElementById('audioModeSelect').value = settings.audioMode || 'mute';
      document.getElementById('reconnectDelaySelect').value = String(settings.reconnectDelaySec || 5);
      document.getElementById('floatingCornerSelect').value = settings.floatingCorner || 'top_right';
      document.getElementById('floatingSizeSelect').value = settings.floatingWindowSize || 'medium';
      document.getElementById('floatingOpacitySelect').value = String(settings.floatingOpacityPercent || 100);

      setToggleBtn('osdToggleBtn', settings.showOsdOverlay !== false, '已开启', '已隐藏');
      setToggleBtn('clockToggleBtn', settings.showClockHud !== false, '时钟: 开', '时钟: 关');
      setToggleBtn('keepScreenBtn', settings.keepScreenOn !== false, '常亮: 开', '常亮: 关');
      setToggleBtn('subStreamToggleBtn', settings.preferSubStreamInGrid !== false, '已开启', '已关闭');
      setToggleBtn('autoReconnectBtn', settings.autoReconnect !== false, '已开启', '已关闭');

      setToggleBtn('floatingMuteBtn', settings.floatingMuted !== false, '声音: 静音', '声音: 开启');
      setToggleBtn('floatingOsdBtn', settings.floatingShowOsd !== false, '角标: 开', '角标: 关');
      setToggleBtn('floatingSubBtn', settings.floatingUseSubStream === true, '码流: 子码流', '码流: 主码流');

      const gridContainer = document.getElementById('gridButtons');
      gridContainer.replaceChildren();
      GRIDS.forEach(g => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'grid-btn' + (g.code === grid.code && webFocusedId == null ? ' active' : '');
        btn.textContent = g.label;
        btn.onclick = () => selectGridMode(g.code);
        gridContainer.appendChild(btn);
      });

      renderWallGrid();
      renderCameraList();
      restartLiveLoop();
    }

    function renderWallGrid() {
      const enabledCams = getEnabledCameras();
      const settings = state.settings || {};
      const showOsd = settings.showOsdOverlay !== false;
      const scaleFit = (settings.scaleMode || 'fit') === 'fit';
      const wallGrid = document.getElementById('wallGrid');
      const fsBar = document.getElementById('webFullscreenControls');
      wallGrid.replaceChildren();

      const focusedCam = webFocusedId != null ? enabledCams.find(c => c.id === webFocusedId) : null;
      const ptzBar = document.getElementById('webPtzControls');
      if (focusedCam) {
        wallGrid.className = 'wall-grid mode-1';
        fsBar.style.display = 'flex';
        if (focusedCam.ptzSupported) {
          ptzBar.style.display = 'flex';
          loadWebPtzPresets(focusedCam.id);
        } else {
          ptzBar.style.display = 'none';
        }
        const globalIdx = enabledCams.findIndex(c => c.id === focusedCam.id);
        wallGrid.appendChild(createStreamTile(focusedCam, globalIdx + 1, false, showOsd, scaleFit, true));
        return;
      }

      fsBar.style.display = 'none';
      ptzBar.style.display = 'none';
      const grid = getActiveGridInfo();
      wallGrid.className = 'wall-grid ' + grid.cls;
      const start = webPage * grid.slots;
      const isCompact = grid.code === '9' || grid.code === '16';

      for (let i = 0; i < grid.slots; i++) {
        const cam = enabledCams[start + i];
        const slotNum = start + i + 1;
        if (cam) {
          const tile = createStreamTile(cam, slotNum, isCompact && !(grid.code === '1+5' && i === 0), showOsd, scaleFit, false);
          if (grid.code === '1+5' && i === 0) tile.classList.add('tile-hero');
          wallGrid.appendChild(tile);
        } else {
          const empty = createEmptyTile(slotNum, isCompact);
          if (grid.code === '1+5' && i === 0) empty.classList.add('tile-hero');
          wallGrid.appendChild(empty);
        }
      }
    }

    function createStreamTile(cam, slotNum, compact, showOsd, scaleFit, isFocused) {
      const tile = document.createElement('div');
      tile.className = 'stream-tile' + (isFocused ? ' focused-tile' : '');
      tile.dataset.camId = String(cam.id);
      tile.onclick = () => {
        if (isFocused) setWebFocusedCamera(null);
        else setWebFocusedCamera(cam.id);
      };

      const canvas = document.createElement('canvas');
      canvas.className = 'tile-canvas';
      canvas.id = 'tile-canvas-' + cam.id;
      canvas.style.objectFit = scaleFit ? 'contain' : 'cover';

      const img = document.createElement('img');
      img.className = 'tile-img';
      img.id = 'tile-img-' + cam.id;
      img.style.objectFit = scaleFit ? 'contain' : 'cover';
      img.style.display = 'none';

      tile.append(canvas, img);

      if (showOsd) {
        const osd = document.createElement('div');
        osd.className = 'osd-bar';

        const pill = document.createElement('div');
        pill.className = 'osd-pill';
        const dot = document.createElement('span');
        dot.className = 'status-dot connecting';
        dot.id = 'tile-dot-' + cam.id;
        const nameSpan = document.createElement('span');
        nameSpan.textContent = '#' + slotNum + ' ' + cam.name;
        pill.append(dot, nameSpan);
        osd.appendChild(pill);

        if (!compact) {
          const meta = document.createElement('div');
          meta.className = 'osd-meta';
          meta.id = 'tile-meta-' + cam.id;
          meta.textContent = cam.useTcp ? 'TCP' : 'UDP';
          osd.appendChild(meta);
        }
        tile.appendChild(osd);
      }

      const overlay = document.createElement('div');
      overlay.className = 'tile-overlay';
      overlay.id = 'tile-overlay-' + cam.id;
      tile.appendChild(overlay);

      if (!compact) {
        const hint = document.createElement('div');
        hint.className = 'tile-hint';
        hint.textContent = isFocused ? '点击返回多宫格' : '点击放大单路画面';
        tile.appendChild(hint);
      }

      updateTileStatusUi(cam.id, cam.useTcp, compact);
      return tile;
    }

    function createEmptyTile(slotNum, compact) {
      const tile = document.createElement('div');
      tile.className = 'stream-tile empty-tile';
      tile.onclick = () => {
        switchMainTab('add');
        switchAddMode('manual');
      };
      const icon = document.createElement('div');
      icon.style.fontSize = compact ? '16px' : '22px';
      icon.textContent = '📷';
      tile.appendChild(icon);
      if (!compact) {
        const txt = document.createElement('div');
        txt.textContent = '通道 #' + slotNum + ' · 点击添加';
        tile.appendChild(txt);
      }
      return tile;
    }

    function updateTileStatusUi(camId, useTcp, compact) {
      const info = liveStatusMap[camId] || { status: 0, error: '', resolution: '' };
      const dot = document.getElementById('tile-dot-' + camId);
      if (dot) {
        dot.className = 'status-dot ' + (info.status === 1 ? 'live' : info.status === 2 ? 'error' : 'connecting');
      }
      const meta = document.getElementById('tile-meta-' + camId);
      if (meta) {
        meta.textContent = (useTcp ? 'TCP' : 'UDP') + (info.resolution ? ' · ' + info.resolution : '');
      }
      const overlay = document.getElementById('tile-overlay-' + camId);
      if (!overlay) return;

      if (info.status === 1 && hasFirstFrame[camId]) {
        overlay.style.display = 'none';
        return;
      }

      overlay.style.display = 'flex';
      overlay.replaceChildren();
      if (info.status === 2) {
        const box = document.createElement('div');
        box.className = 'error-box';
        box.textContent = info.error || '视频流连接异常';
        overlay.appendChild(box);
      } else if (!hasFirstFrame[camId]) {
        const sp = document.createElement('div');
        sp.className = 'spinner';
        overlay.appendChild(sp);
        if (!compact) {
          const msg = document.createElement('div');
          msg.style.fontSize = '11px';
          msg.style.color = '#94a3b8';
          msg.textContent = '正在加载画面...';
          overlay.appendChild(msg);
        }
      } else {
        overlay.style.display = 'none';
      }
    }

    function renderCameraList() {
      const cams = state.cameras || [];
      const listEl = document.getElementById('cameraList');
      listEl.replaceChildren();
      if (cams.length === 0) {
        const empty = document.createElement('div');
        empty.className = 'empty';
        empty.textContent = '暂无摄像头，请点击右上角「添加新摄像头」或「扫描 ONVIF」接入';
        listEl.appendChild(empty);
        return;
      }

      cams.forEach((cam, idx) => {
        const card = document.createElement('div');
        card.className = 'cam-item' + (cam.enabled ? '' : ' disabled');

        const top = document.createElement('div');
        top.className = 'cam-top';
        const meta = document.createElement('div');
        meta.className = 'cam-meta';
        const nameRow = document.createElement('div');
        nameRow.className = 'cam-name';

        const idxSpan = document.createElement('span');
        idxSpan.className = 'cam-index';
        idxSpan.textContent = '#' + (idx + 1);
        const titleSpan = document.createElement('span');
        titleSpan.textContent = cam.name;
        const protoSpan = document.createElement('span');
        protoSpan.className = 'cam-proto';
        protoSpan.textContent =
          (cam.useTcp ? 'TCP' : 'UDP') +
          (cam.isOnvif ? (cam.ptzSupported ? ' · ONVIF·云台' : ' · ONVIF') : '') +
          (cam.subRtspUrl ? ' · 双码流' : '') +
          (cam.enabled ? '' : ' · 已隐藏');

        nameRow.append(idxSpan, titleSpan, protoSpan);
        const urlDiv = document.createElement('div');
        urlDiv.className = 'cam-url';
        urlDiv.textContent = cam.rtspUrl;
        meta.append(nameRow, urlDiv);
        top.appendChild(meta);

        const actions = document.createElement('div');
        actions.className = 'cam-actions';

        const btnWebFocus = mkBtn('网页看大图', 'btn-active', () => {
          switchMainTab('live');
          setWebFocusedCamera(cam.id);
        });
        btnWebFocus.disabled = !cam.enabled;
        const btnFocus = mkBtn('电视聚焦', 'btn-ghost', () => sendControl({ focusedCameraId: cam.id }));
        const btnUp = mkBtn('↑ 上移', 'btn-ghost', () => moveCamera(idx, -1));
        btnUp.disabled = idx === 0;
        const btnDown = mkBtn('↓ 下移', 'btn-ghost', () => moveCamera(idx, 1));
        btnDown.disabled = idx === cams.length - 1;
        const btnTop = mkBtn('置顶', 'btn-ghost', () => moveToTop(idx));
        btnTop.disabled = idx === 0;
        const btnToggle = mkBtn(cam.enabled ? '隐藏' : '启用', 'btn-ghost', () => toggleEnabled(cam));
        const btnEdit = mkBtn('编辑', 'btn-ghost', () => openEditModal(cam));
        const btnDel = mkBtn('删除', 'btn-danger', () => deleteCamera(cam));

        actions.append(btnWebFocus, btnFocus, btnUp, btnDown, btnTop, btnToggle, btnEdit, btnDel);
        card.append(top, actions);
        listEl.appendChild(card);
      });
    }

    function mkBtn(label, cls, onClick) {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'btn btn-sm ' + cls;
      b.textContent = label;
      b.onclick = onClick;
      return b;
    }

    function restartLiveLoop() {
      streamLoopToken++;
      if (activeAbort) {
        try { activeAbort.abort(); } catch (_) {}
        activeAbort = null;
      }
      if (!previewEnabled || document.hidden || activeMainTab !== 'live') {
        updateFpsBadge(activeMainTab !== 'live' ? '后台待机' : '已暂停', true);
        return;
      }
      const visible = getVisibleCameras();
      if (visible.length === 0) {
        updateFpsBadge('等待摄像头');
        return;
      }
      runLiveLoop(streamLoopToken);
    }

    function updateFpsBadge(text, isWarn = false) {
      const badge = document.getElementById('liveFpsBadge');
      badge.textContent = text;
      badge.className = 'badge ' + (isWarn ? 'badge-warn' : 'badge-live');
      const dot = document.getElementById('headerDot');
      dot.className = 'dot' + (isWarn ? ' paused' : '');
    }

    async function runLiveLoop(token) {
      while (token === streamLoopToken && previewEnabled && !document.hidden && activeMainTab === 'live') {
        const visible = getVisibleCameras();
        if (visible.length === 0) break;
        const ids = visible.map(c => c.id).join(',');
        const isSingle = visible.length === 1;
        const width = isSingle ? (highQuality ? 1280 : 960) : (visible.length >= 9 ? (highQuality ? 420 : 320) : (highQuality ? 640 : 480));
        const quality = isSingle ? (highQuality ? 85 : 76) : (highQuality ? 76 : 65);

        const controller = new AbortController();
        activeAbort = controller;
        const headers = {};
        if (accessPin) headers['X-Access-Pin'] = accessPin;

        try {
          const res = await fetch('/api/live/frames?ids=' + encodeURIComponent(ids) + '&w=' + width + '&q=' + quality, {
            headers,
            signal: controller.signal
          });
          if (res.status === 401) {
            document.getElementById('pinModal').classList.add('open');
            updateFpsBadge('需要密码', true);
            break;
          }
          if (!res.ok) throw new Error('HTTP ' + res.status);
          const buf = await res.arrayBuffer();
          if (token !== streamLoopToken) break;
          await decodeAndPaintPayload(buf, visible);

          const now = performance.now();
          fpsTimestamps.push(now);
          fpsTimestamps = fpsTimestamps.filter(t => now - t <= 2000);
          const fps = fpsTimestamps.length > 1
            ? Math.round((fpsTimestamps.length - 1) * 1000 / Math.max(1, fpsTimestamps[fpsTimestamps.length - 1] - fpsTimestamps[0]))
            : 1;
          updateFpsBadge('实时监控 · ' + fps + ' FPS');
        } catch (err) {
          if (err && err.name === 'AbortError') break;
          updateFpsBadge('重连中...', true);
          await new Promise(r => setTimeout(r, 800));
        }

        const minDelay = isSingle ? 40 : (visible.length >= 9 ? 90 : 60);
        await new Promise(r => setTimeout(r, minDelay));
      }
    }

    async function decodeAndPaintPayload(buf, visibleCams) {
      if (!buf || buf.byteLength < 6) return;
      const view = new DataView(buf);
      if (view.getUint8(0) !== 84 || view.getUint8(1) !== 86 || view.getUint8(2) !== 67 || view.getUint8(3) !== 77) {
        return;
      }
      const count = view.getUint16(4, false);
      let offset = 6;
      const camMap = {};
      visibleCams.forEach(c => { camMap[c.id] = c; });
      const isCompact = visibleCams.length >= 9;

      for (let i = 0; i < count; i++) {
        if (offset + 19 > buf.byteLength) break;
        const hi = view.getUint32(offset, false);
        const lo = view.getUint32(offset + 4, false);
        const camId = hi * 4294967296 + lo;
        offset += 8;

        const statusCode = view.getUint8(offset); offset += 1;
        const vw = view.getUint16(offset, false); offset += 2;
        const vh = view.getUint16(offset, false); offset += 2;
        const errLen = view.getUint16(offset, false); offset += 2;
        let errText = '';
        if (errLen > 0 && offset + errLen <= buf.byteLength) {
          errText = textDecoder.decode(new Uint8Array(buf, offset, errLen));
        }
        offset += errLen;

        if (offset + 4 > buf.byteLength) break;
        const frameLen = view.getUint32(offset, false);
        offset += 4;

        liveStatusMap[camId] = {
          status: statusCode,
          error: errText,
          resolution: (vw > 0 && vh > 0) ? (vw + '×' + vh) : ''
        };

        if (frameLen > 0 && offset + frameLen <= buf.byteLength) {
          const blob = new Blob([new Uint8Array(buf, offset, frameLen)], { type: 'image/jpeg' });
          await paintCameraBlob(camId, blob);
          hasFirstFrame[camId] = true;
        } else if (statusCode !== 1) {
          hasFirstFrame[camId] = false;
        }
        offset += frameLen;

        const cam = camMap[camId];
        if (cam) updateTileStatusUi(camId, cam.useTcp, isCompact);
      }
    }

    async function paintCameraBlob(camId, blob) {
      const canvas = document.getElementById('tile-canvas-' + camId);
      const imgEl = document.getElementById('tile-img-' + camId);
      if (!canvas) return;

      if (typeof createImageBitmap === 'function') {
        try {
          const bmp = await createImageBitmap(blob);
          if (canvas.width !== bmp.width || canvas.height !== bmp.height) {
            canvas.width = bmp.width;
            canvas.height = bmp.height;
          }
          const ctx = canvas.getContext('2d');
          if (ctx) ctx.drawImage(bmp, 0, 0);
          bmp.close();
          canvas.style.display = 'block';
          if (imgEl) imgEl.style.display = 'none';
          return;
        } catch (_) {}
      }

      if (imgEl) {
        const url = URL.createObjectURL(blob);
        const prevUrl = imgEl.dataset.objUrl;
        imgEl.onload = () => {
          if (prevUrl) URL.revokeObjectURL(prevUrl);
        };
        imgEl.dataset.objUrl = url;
        imgEl.src = url;
        imgEl.style.display = 'block';
        canvas.style.display = 'none';
      }
    }

    function togglePreview() {
      previewEnabled = !previewEnabled;
      document.getElementById('togglePlayBtn').textContent = previewEnabled ? '暂停画面' : '恢复画面';
      restartLiveLoop();
    }

    function toggleQuality() {
      highQuality = !highQuality;
      const btn = document.getElementById('qualityBtn');
      btn.textContent = highQuality ? '画质: 高清' : '画质: 标准';
      btn.className = 'btn btn-sm ' + (highQuality ? 'btn-active' : 'btn-ghost');
    }

    function toggleSyncTv() {
      syncWithTv = !syncWithTv;
      const btn = document.getElementById('syncTvBtn');
      btn.textContent = syncWithTv ? '同步电视: 开' : '仅网页浏览';
      btn.className = 'btn btn-sm ' + (syncWithTv ? 'btn-active' : 'btn-ghost');
      showToast(syncWithTv ? '切换宫格/翻页将同步控制电视' : '已切换为网页独立浏览，不打扰电视');
    }

    async function selectGridMode(code) {
      webFocusedId = null;
      webGridMode = code;
      webPage = 0;
      if (syncWithTv) {
        await sendControl({ focusedCameraId: -1 }, true);
        await updateSettings({ gridMode: code });
      } else {
        render();
      }
    }

    async function changeWebPage(delta) {
      const enabled = getEnabledCameras();
      const grid = getActiveGridInfo();
      const total = Math.max(1, Math.ceil(enabled.length / grid.slots));
      if (total <= 1) return;
      webPage = ((webPage + delta) % total + total) % total;
      if (syncWithTv) {
        await sendControl({ pageDelta: delta }, true);
      }
      render();
    }

    async function setWebFocusedCamera(camId) {
      webFocusedId = camId;
      if (syncWithTv) {
        await sendControl({ focusedCameraId: camId ? camId : -1 }, true);
      }
      render();
    }

    function stepWebFocusedCamera(delta) {
      const enabled = getEnabledCameras();
      if (enabled.length === 0 || webFocusedId == null) return;
      const idx = enabled.findIndex(c => c.id === webFocusedId);
      if (idx < 0) return;
      const nextIdx = ((idx + delta) % enabled.length + enabled.length) % enabled.length;
      setWebFocusedCamera(enabled[nextIdx].id);
    }

    function syncFocusedToTv() {
      if (webFocusedId != null) {
        sendControl({ focusedCameraId: webFocusedId });
      }
    }

    function toggleOsdSetting() {
      const cur = state.settings && state.settings.showOsdOverlay !== false;
      updateSettings({ showOsdOverlay: !cur });
    }

    function toggleClockSetting() {
      const cur = state.settings && state.settings.showClockHud !== false;
      updateSettings({ showClockHud: !cur });
    }

    function toggleKeepScreenSetting() {
      const cur = state.settings && state.settings.keepScreenOn !== false;
      updateSettings({ keepScreenOn: !cur });
    }

    function toggleAutoReconnectSetting() {
      const cur = state.settings && state.settings.autoReconnect !== false;
      updateSettings({ autoReconnect: !cur });
    }

    function toggleFloatingSetting(key) {
      const settings = state.settings || {};
      const cur = key === 'floatingUseSubStream'
        ? settings[key] === true
        : settings[key] !== false;
      const patch = {};
      patch[key] = !cur;
      updateSettings(patch);
    }

    function toggleBrowserFullscreen() {
      const stage = document.getElementById('wallStage');
      if (!document.fullscreenElement) {
        if (stage.requestFullscreen) {
          stage.requestFullscreen().catch(() => showToast('当前浏览器不支持全屏 API'));
        }
      } else {
        document.exitFullscreen();
      }
    }

    document.addEventListener('fullscreenchange', () => {
      const stage = document.getElementById('wallStage');
      if (document.fullscreenElement === stage) stage.classList.add('browser-fullscreen');
      else stage.classList.remove('browser-fullscreen');
    });

    document.addEventListener('visibilitychange', () => {
      restartLiveLoop();
    });

    async function addCamera() {
      const name = document.getElementById('addName').value.trim();
      const rtspUrl = document.getElementById('addUrl').value.trim();
      const subRtspUrl = document.getElementById('addSubUrl').value.trim();
      const useTcp = document.getElementById('addTcp').value === 'true';
      const enabled = document.getElementById('addEnabled').value === 'true';
      try {
        await apiFetch('/api/cameras', {
          method: 'POST',
          body: JSON.stringify({ name, rtspUrl, subRtspUrl, useTcp, enabled })
        });
        document.getElementById('addName').value = '';
        document.getElementById('addUrl').value = '';
        document.getElementById('addSubUrl').value = '';
        showToast('已添加并同步到电视');
        await loadState();
        switchMainTab('cameras');
      } catch (e) { showToast(e.message); }
    }

    async function moveCamera(index, delta) {
      const cams = [...state.cameras];
      const target = index + delta;
      if (target < 0 || target >= cams.length) return;
      const [item] = cams.splice(index, 1);
      cams.splice(target, 0, item);
      await reorderIds(cams.map(c => c.id));
    }

    async function moveToTop(index) {
      const cams = [...state.cameras];
      if (index <= 0) return;
      const [item] = cams.splice(index, 1);
      cams.unshift(item);
      await reorderIds(cams.map(c => c.id));
    }

    async function reorderIds(ids) {
      try {
        await apiFetch('/api/cameras/reorder', {
          method: 'POST',
          body: JSON.stringify({ ids })
        });
        showToast('排序已更新');
        await loadState();
      } catch (e) { showToast(e.message); }
    }

    async function toggleEnabled(cam) {
      try {
        await apiFetch('/api/cameras/update', {
          method: 'POST',
          body: JSON.stringify({
            id: cam.id,
            name: cam.name,
            rtspUrl: cam.rtspUrl,
            useTcp: cam.useTcp,
            enabled: !cam.enabled
          })
        });
        await loadState();
      } catch (e) { showToast(e.message); }
    }

    function openEditModal(cam) {
      document.getElementById('editId').value = String(cam.id);
      document.getElementById('editName').value = cam.name;
      document.getElementById('editUrl').value = cam.rtspUrl;
      document.getElementById('editSubUrl').value = cam.subRtspUrl || '';
      document.getElementById('editTcp').value = String(cam.useTcp);
      document.getElementById('editEnabled').value = String(cam.enabled);
      document.getElementById('editModal').classList.add('open');
    }

    function closeEditModal() {
      document.getElementById('editModal').classList.remove('open');
    }

    async function saveEdit() {
      const id = Number(document.getElementById('editId').value);
      const name = document.getElementById('editName').value.trim();
      const rtspUrl = document.getElementById('editUrl').value.trim();
      const subRtspUrl = document.getElementById('editSubUrl').value.trim();
      const useTcp = document.getElementById('editTcp').value === 'true';
      const enabled = document.getElementById('editEnabled').value === 'true';
      try {
        await apiFetch('/api/cameras/update', {
          method: 'POST',
          body: JSON.stringify({ id, name, rtspUrl, subRtspUrl, useTcp, enabled })
        });
        closeEditModal();
        showToast('已保存修改');
        await loadState();
      } catch (e) { showToast(e.message); }
    }

    async function deleteCamera(cam) {
      if (!confirm('确认删除摄像头「' + cam.name + '」？')) return;
      try {
        await apiFetch('/api/cameras/delete', {
          method: 'POST',
          body: JSON.stringify({ id: cam.id })
        });
        showToast('已删除');
        await loadState();
      } catch (e) { showToast(e.message); }
    }

    async function updateSettings(patch) {
      try {
        await apiFetch('/api/settings', {
          method: 'POST',
          body: JSON.stringify(patch)
        });
        showToast('电视设置已生效');
        await loadState();
      } catch (e) { showToast(e.message); }
    }

    async function sendControl(ctrl, silent = false) {
      try {
        await apiFetch('/api/control', {
          method: 'POST',
          body: JSON.stringify(ctrl)
        });
        if (!silent) showToast('指令已发送至电视');
      } catch (e) { showToast(e.message); }
    }

    async function saveUpdateConfig() {
      const mirror = document.getElementById('updateMirrorInput').value.trim();
      const token = document.getElementById('updateTokenInput').value.trim();
      const patch = { updateMirrorPrefix: mirror };
      if (token) patch.updateAuthToken = token;
      await updateSettings(patch);
      document.getElementById('updateTokenInput').value = '';
    }

    async function triggerTvUpdateCheck() {
      try {
        await apiFetch('/api/update/check', { method: 'POST', body: '{}' });
        showToast('已通知电视端检查更新，请查看电视屏幕');
      } catch (e) { showToast(e.message); }
    }

    function toggleSubStreamSetting() {
      const cur = state.settings && state.settings.preferSubStreamInGrid !== false;
      updateSettings({ preferSubStreamInGrid: !cur });
    }

    async function scanOnvifDevices() {
      const btn = document.getElementById('onvifScanBtn');
      const list = document.getElementById('onvifDiscoveredList');
      btn.disabled = true;
      btn.textContent = '扫描中...';
      list.innerHTML = '<span style="font-size:12px; color:var(--primary);">正在扫描局域网 ONVIF 设备（约 2.6 秒）...</span>';
      try {
        const res = await apiFetch('/api/onvif/discover', { method: 'POST', body: '{}' });
        const devs = res.devices || [];
        list.replaceChildren();
        if (devs.length === 0) {
          const msg = document.createElement('span');
          msg.style.fontSize = '12px';
          msg.style.color = 'var(--muted)';
          msg.textContent = '未扫描到 ONVIF 设备，可确认设备已开启 ONVIF 或在下方手动输入服务地址';
          list.appendChild(msg);
          return;
        }
        devs.forEach(d => {
          const chip = document.createElement('button');
          chip.type = 'button';
          chip.className = 'chip';
          chip.textContent = (d.name || d.ipAddress) + ' (' + d.ipAddress + ')';
          chip.onclick = () => {
            document.getElementById('onvifXAddr').value = d.primaryXAddr;
            document.getElementById('onvifName').value = d.name || '';
            document.getElementById('onvifPass').focus();
          };
          list.appendChild(chip);
        });
        document.getElementById('onvifXAddr').value = devs[0].primaryXAddr;
        if (!document.getElementById('onvifName').value.trim()) {
          document.getElementById('onvifName').value = devs[0].name || '';
        }
        showToast('发现 ' + devs.length + ' 台 ONVIF 设备');
      } catch (e) {
        showToast('扫描失败: ' + e.message);
      } finally {
        btn.disabled = false;
        btn.textContent = '扫描局域网设备';
      }
    }

    async function probeAndSaveOnvif() {
      const xAddr = document.getElementById('onvifXAddr').value.trim();
      const name = document.getElementById('onvifName').value.trim();
      const username = document.getElementById('onvifUser').value.trim();
      const password = document.getElementById('onvifPass').value;
      if (!xAddr) { showToast('请先扫描选择或输入 ONVIF 服务地址'); return; }
      const btn = document.getElementById('onvifProbeBtn');
      btn.disabled = true;
      btn.textContent = '正在探测码流并接入...';
      try {
        const res = await apiFetch('/api/onvif/probe', {
          method: 'POST',
          body: JSON.stringify({ xAddr, name, username, password, useTcp: true, save: true })
        });
        showToast('已接入「' + res.name + '」' + (res.subRtspUrl ? '（双码流）' : '') + (res.ptzSupported ? ' · 云台就绪' : ''));
        await loadState();
        switchMainTab('cameras');
      } catch (e) {
        showToast('探测失败: ' + e.message);
      } finally {
        btn.disabled = false;
        btn.textContent = '自动探测主/子码流并接入电视';
      }
    }

    let webPtzStopTimer = null;
    async function webPtzMove(panX, tiltY, zoomX) {
      if (!webFocusedId) return;
      clearTimeout(webPtzStopTimer);
      try {
        await apiFetch('/api/onvif/ptz/move', {
          method: 'POST',
          body: JSON.stringify({ cameraId: webFocusedId, panX, tiltY, zoomX })
        });
        webPtzStopTimer = setTimeout(() => { webPtzStop(true); }, 650);
      } catch (e) { showToast(e.message); }
    }

    async function webPtzStop(silent = false) {
      if (!webFocusedId) return;
      clearTimeout(webPtzStopTimer);
      try {
        await apiFetch('/api/onvif/ptz/stop', {
          method: 'POST',
          body: JSON.stringify({ cameraId: webFocusedId })
        });
        if (!silent) showToast('云台已停止');
      } catch (e) { if (!silent) showToast(e.message); }
    }

    async function loadWebPtzPresets(camId) {
      const box = document.getElementById('webPtzPresets');
      box.replaceChildren();
      try {
        const res = await apiFetch('/api/onvif/ptz/presets?cameraId=' + camId);
        const list = res.presets || [];
        if (list.length === 0) return;
        const lbl = document.createElement('span');
        lbl.style.fontSize = '12px';
        lbl.style.color = 'var(--muted)';
        lbl.textContent = '预置位:';
        box.appendChild(lbl);
        list.slice(0, 8).forEach(p => {
          const btn = mkBtn(p.name, 'btn-ghost', () => gotoWebPtzPreset(camId, p.token, p.name));
          box.appendChild(btn);
        });
      } catch (_) {}
    }

    async function gotoWebPtzPreset(camId, presetToken, presetName) {
      try {
        await apiFetch('/api/onvif/ptz/goto', {
          method: 'POST',
          body: JSON.stringify({ cameraId: camId, presetToken })
        });
        showToast('已定位到预置位「' + presetName + '」');
      } catch (e) { showToast(e.message); }
    }

    function exportCameras() {
      const data = (state.cameras || []).map(c => ({
        name: c.name, rtspUrl: c.rtspUrl, useTcp: c.useTcp, enabled: c.enabled
      }));
      const txt = JSON.stringify(data, null, 2);
      document.getElementById('batchInput').value = txt;
      if (navigator.clipboard) navigator.clipboard.writeText(txt).catch(() => {});
      showToast('已导出到下方文本框');
    }

    async function batchImport(replaceExisting) {
      const raw = document.getElementById('batchInput').value.trim();
      if (!raw) { showToast('请先输入或粘贴配置'); return; }
      let cameras = [];
      try {
        if (raw.startsWith('[')) {
          cameras = JSON.parse(raw);
        } else {
          cameras = raw.split(/\r?\n/).map(line => line.trim()).filter(Boolean).map(line => {
            const idx = line.indexOf(',');
            if (idx > 0) {
              return { name: line.slice(0, idx).trim(), rtspUrl: line.slice(idx + 1).trim(), useTcp: true, enabled: true };
            }
            return { name: '摄像头', rtspUrl: line, useTcp: true, enabled: true };
          });
        }
        const res = await apiFetch('/api/cameras/batch', {
          method: 'POST',
          body: JSON.stringify({ cameras, replaceExisting })
        });
        showToast('成功导入 ' + res.imported + ' 路摄像头');
        await loadState();
        switchMainTab('cameras');
      } catch (e) { showToast('导入失败: ' + e.message); }
    }

    loadState();
    setInterval(async () => {
      if (!syncWithTv || document.hidden) return;
      if (document.getElementById('editModal').classList.contains('open')) return;
      if (document.getElementById('pinModal').classList.contains('open')) return;
      try {
        const next = await apiFetch('/api/state');
        const prevSig = JSON.stringify({
          c: (state.cameras || []).map(x => [x.id, x.name, x.rtspUrl, x.sortOrder, x.enabled, x.useTcp]),
          s: state.settings,
          p: state.serverInfo ? [state.serverInfo.currentPage, state.serverInfo.focusedCameraId] : []
        });
        const nextSig = JSON.stringify({
          c: (next.cameras || []).map(x => [x.id, x.name, x.rtspUrl, x.sortOrder, x.enabled, x.useTcp]),
          s: next.settings,
          p: next.serverInfo ? [next.serverInfo.currentPage, next.serverInfo.focusedCameraId] : []
        });
        state = next;
        if (prevSig !== nextSig) {
          webGridMode = (state.settings && state.settings.gridMode) || '4';
          webPage = (state.serverInfo && state.serverInfo.currentPage) || 0;
          const tvFocus = state.serverInfo && state.serverInfo.focusedCameraId;
          webFocusedId = tvFocus && tvFocus > 0 ? tvFocus : null;
          render();
        }
      } catch (_) {}
    }, 5000);
  </script>
</body>
</html>
""".trimIndent()
}
