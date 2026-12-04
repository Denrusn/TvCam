package com.example.network

object LanWebUiHtml {

  val HTML_CONTENT: String =
    """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <title>局域网监控 · 电视摄像头配置</title>
  <style>
    :root {
      --bg: #0b0f17;
      --surface: #131924;
      --surface2: #1a2232;
      --border: #273247;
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
      z-index: 20;
      background: rgba(11, 15, 23, 0.92);
      backdrop-filter: blur(10px);
      border-bottom: 1px solid var(--border);
      padding: 14px 16px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 10px;
    }
    .brand { display: flex; align-items: center; gap: 10px; }
    .dot {
      width: 10px; height: 10px; border-radius: 50%;
      background: var(--success);
      box-shadow: 0 0 8px var(--success);
      flex-shrink: 0;
    }
    .brand h1 { font-size: 17px; margin: 0; font-weight: 700; }
    .brand small { display: block; font-size: 12px; color: var(--muted); }
    .container { max-width: 760px; margin: 0 auto; padding: 14px; display: flex; flex-direction: column; gap: 14px; }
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
    }
    .badge {
      font-size: 12px;
      padding: 2px 8px;
      border-radius: 999px;
      background: rgba(56, 189, 248, 0.14);
      color: var(--primary);
      font-weight: 600;
    }
    label { display: block; font-size: 13px; color: var(--muted); margin-bottom: 5px; }
    input[type="text"], input[type="password"], textarea, select {
      width: 100%;
      padding: 11px 12px;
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
      font-size: 14px;
      font-weight: 600;
      cursor: pointer;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 6px;
      transition: opacity 0.15s;
    }
    .btn:active { opacity: 0.8; }
    .btn-primary { background: var(--primary); color: #06131f; width: 100%; }
    .btn-sm { padding: 6px 10px; font-size: 12px; border-radius: 8px; }
    .btn-ghost { background: var(--surface2); color: var(--text); border: 1px solid var(--border); }
    .btn-danger { background: rgba(239,68,68,0.16); color: #fca5a5; border: 1px solid rgba(239,68,68,0.35); }
    .grid-btns {
      display: grid;
      grid-template-columns: repeat(4, 1fr);
      gap: 8px;
      margin-bottom: 12px;
    }
    @media (max-width: 440px) { .grid-btns { grid-template-columns: repeat(3, 1fr); } }
    .grid-btn {
      padding: 10px 6px;
      border-radius: 10px;
      border: 1px solid var(--border);
      background: var(--surface2);
      color: var(--text);
      font-size: 13px;
      font-weight: 600;
      cursor: pointer;
      text-align: center;
    }
    .grid-btn.active {
      background: rgba(56, 189, 248, 0.18);
      border-color: var(--primary);
      color: var(--primary);
    }
    .control-bar { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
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
    .empty { text-align: center; padding: 24px 12px; color: var(--muted); font-size: 14px; }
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
      position: fixed; inset: 0; background: rgba(0,0,0,0.7);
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
    <div class="brand">
      <div class="dot"></div>
      <div>
        <h1>局域网电视监控台</h1>
        <small id="serverSubtitle">正在同步电视状态...</small>
      </div>
    </div>
    <button class="btn btn-sm btn-ghost" onclick="loadState()">刷新</button>
  </header>

  <div class="container">
    <!-- TV Remote Control -->
    <div class="card">
      <div class="card-title">
        <span>电视画面与宫格遥控</span>
        <span class="badge" id="currentGridBadge">4宫格</span>
      </div>
      <div class="grid-btns" id="gridButtons"></div>
      <div class="control-bar">
        <button class="btn btn-sm btn-ghost" onclick="sendControl({ pageDelta: -1 })">◀ 上一页</button>
        <button class="btn btn-sm btn-ghost" onclick="sendControl({ pageDelta: 1 })">下一页 ▶</button>
        <button class="btn btn-sm btn-ghost" onclick="sendControl({ focusedCameraId: -1 })">退出单屏聚焦</button>
        <select id="audioModeSelect" style="width:auto; padding:6px 10px; font-size:12px;" onchange="updateSettings({ audioMode: this.value })">
          <option value="mute">声音: 全部静音</option>
          <option value="focused">声音: 仅聚焦窗口</option>
          <option value="all">声音: 全部开启</option>
        </select>
      </div>
    </div>

    <!-- Add Camera -->
    <div class="card">
      <div class="card-title">
        <span>添加摄像头</span>
        <span class="badge">实时同步电视</span>
      </div>
      <div class="form-row">
        <label>常用品牌 RTSP 格式快捷模板（点击填入，请修改 IP 与账号密码）</label>
        <div class="preset-row">
          <button class="chip" type="button" onclick="applyPreset('海康威视', 'rtsp://admin:123456@192.168.1.64:554/h264/ch1/main/av_stream')">海康主码流</button>
          <button class="chip" type="button" onclick="applyPreset('海康子码流', 'rtsp://admin:123456@192.168.1.64:554/h264/ch1/sub/av_stream')">海康子码流</button>
          <button class="chip" type="button" onclick="applyPreset('大华/乐橙', 'rtsp://admin:admin123@192.168.1.108:554/cam/realmonitor?channel=1&subtype=1')">大华摄像头</button>
          <button class="chip" type="button" onclick="applyPreset('TP-Link', 'rtsp://admin:123456@192.168.1.100:554/stream2')">TP-Link</button>
          <button class="chip" type="button" onclick="applyPreset('宇视', 'rtsp://admin:123456@192.168.1.120:554/video1')">宇视</button>
        </div>
      </div>
      <div class="form-row">
        <label for="addName">摄像头名称</label>
        <input id="addName" type="text" placeholder="例如：大门入口、客厅、车库" />
      </div>
      <div class="form-row">
        <label for="addUrl">RTSP 流地址</label>
        <input id="addUrl" type="text" placeholder="rtsp://用户名:密码@192.168.1.x:554/..." />
      </div>
      <div class="row-2 form-row">
        <div>
          <label for="addTcp">传输协议</label>
          <select id="addTcp">
            <option value="true">TCP (推荐，抗丢包)</option>
            <option value="false">UDP (超低延迟)</option>
          </select>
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

    <!-- Camera List & Sort -->
    <div class="card">
      <div class="card-title">
        <span>摄像头列表与排序 (<span id="camCount">0</span>)</span>
        <span style="font-size:12px; color:var(--muted);">按顺序填入电视宫格</span>
      </div>
      <div id="cameraList" class="cam-list"></div>
    </div>

    <!-- Batch Import/Export -->
    <div class="card">
      <div class="card-title">
        <span>批量导入 / 导出</span>
        <button class="btn btn-sm btn-ghost" type="button" onclick="exportCameras()">导出 JSON</button>
      </div>
      <div class="form-row">
        <label for="batchInput">每行一个（格式：名称,rtsp://地址）或粘贴导出的 JSON 数组</label>
        <textarea id="batchInput" rows="4" placeholder="大门口,rtsp://admin:123456@192.168.1.64:554/h264/ch1/sub/av_stream&#10;客厅,rtsp://admin:123456@192.168.1.65:554/stream2"></textarea>
      </div>
      <div class="row-2">
        <button class="btn btn-ghost" type="button" onclick="batchImport(false)">追加导入</button>
        <button class="btn btn-danger" type="button" onclick="batchImport(true)">覆盖导入</button>
      </div>
    </div>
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
        <label for="editUrl">RTSP 地址</label>
        <input id="editUrl" type="text" />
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
      { code: '1', label: '1宫格' },
      { code: '2', label: '2分屏' },
      { code: '4', label: '4宫格' },
      { code: '1+5', label: '1+5屏' },
      { code: '6', label: '6宫格' },
      { code: '9', label: '9宫格' },
      { code: '16', label: '16宫格' }
    ];
    let state = { cameras: [], settings: {} };
    let accessPin = localStorage.getItem('tv_monitor_pin') || '';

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

    async function loadState() {
      try {
        state = await apiFetch('/api/state');
        render();
      } catch (e) {
        if (e.message !== '需要访问密码') showToast(e.message);
      }
    }

    function render() {
      const cams = state.cameras || [];
      const settings = state.settings || {};
      const info = state.serverInfo || {};
      document.getElementById('serverSubtitle').textContent =
        (info.deviceName || 'Android TV') + ' · 共 ' + cams.length + ' 路摄像头';
      document.getElementById('camCount').textContent = String(cams.length);

      const currentGrid = settings.gridMode || '4';
      const gridInfo = GRIDS.find(g => g.code === currentGrid);
      document.getElementById('currentGridBadge').textContent = gridInfo ? gridInfo.label : currentGrid;
      document.getElementById('audioModeSelect').value = settings.audioMode || 'mute';

      const gridContainer = document.getElementById('gridButtons');
      gridContainer.replaceChildren();
      GRIDS.forEach(g => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'grid-btn' + (g.code === currentGrid ? ' active' : '');
        btn.textContent = g.label;
        btn.onclick = () => updateSettings({ gridMode: g.code });
        gridContainer.appendChild(btn);
      });

      const listEl = document.getElementById('cameraList');
      listEl.replaceChildren();
      if (cams.length === 0) {
        const empty = document.createElement('div');
        empty.className = 'empty';
        empty.textContent = '暂无摄像头，请在上方填写名称和 RTSP 地址添加';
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
        protoSpan.textContent = (cam.useTcp ? 'TCP' : 'UDP') + (cam.enabled ? '' : ' · 已隐藏');

        nameRow.appendChild(idxSpan);
        nameRow.appendChild(titleSpan);
        nameRow.appendChild(protoSpan);

        const urlDiv = document.createElement('div');
        urlDiv.className = 'cam-url';
        urlDiv.textContent = cam.rtspUrl;

        meta.appendChild(nameRow);
        meta.appendChild(urlDiv);
        top.appendChild(meta);

        const actions = document.createElement('div');
        actions.className = 'cam-actions';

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

        actions.append(btnFocus, btnUp, btnDown, btnTop, btnToggle, btnEdit, btnDel);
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

    async function addCamera() {
      const name = document.getElementById('addName').value.trim();
      const rtspUrl = document.getElementById('addUrl').value.trim();
      const useTcp = document.getElementById('addTcp').value === 'true';
      const enabled = document.getElementById('addEnabled').value === 'true';
      try {
        await apiFetch('/api/cameras', {
          method: 'POST',
          body: JSON.stringify({ name, rtspUrl, useTcp, enabled })
        });
        document.getElementById('addName').value = '';
        document.getElementById('addUrl').value = '';
        showToast('已添加并同步到电视');
        await loadState();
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
      const useTcp = document.getElementById('editTcp').value === 'true';
      const enabled = document.getElementById('editEnabled').value === 'true';
      try {
        await apiFetch('/api/cameras/update', {
          method: 'POST',
          body: JSON.stringify({ id, name, rtspUrl, useTcp, enabled })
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

    async function sendControl(ctrl) {
      try {
        await apiFetch('/api/control', {
          method: 'POST',
          body: JSON.stringify(ctrl)
        });
        showToast('指令已发送至电视');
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
      } catch (e) { showToast('导入失败: ' + e.message); }
    }

    loadState();
  </script>
</body>
</html>
""".trimIndent()
}
