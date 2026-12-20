(() => {
  "use strict";

  const NOTE_COLORS = {
    10: "#b27638",
    20: "#8fb846",
    50: "#3aafda",
    100: "#a57dbe",
    200: "#f08a30",
    500: "#70a876",
  };

  const state = {
    mode: "live",
    cameraSource: "browser",
    facingMode: "environment",
    cameraActive: false,
    stream: null,
    inFlight: false,
    loopTimer: null,
    localPollTimer: null,
    muted: false,
    autoSpeak: true,
    voiceEngine: "browser",
    speechRate: 1.0,
    cooldownSec: 4,
    confThreshold: 0.55,
    uncertainThreshold: 0.30,
    stabilityFrames: 2,
    stableBuffer: [],
    lastAnnouncement: "",
    lastSpokenText: "",
    lastSpokenAt: 0,
    lastUploadFile: null,
    lastSampleFilename: null,
    history: [],
    frameTimestamps: [],
    serverTtsAvailable: false,
    modelReady: false,
  };

  const el = {
    modelBadge: document.getElementById("model-badge"),
    headerMuteBtn: document.getElementById("header-mute-btn"),
    headerMuteIcon: document.getElementById("header-mute-icon"),
    headerMuteLabel: document.getElementById("header-mute-label"),

    tabLive: document.getElementById("tab-live"),
    tabUpload: document.getElementById("tab-upload"),
    panelLive: document.getElementById("panel-live"),
    panelUpload: document.getElementById("panel-upload"),
    cameraSourceWrap: document.getElementById("camera-source-wrap"),
    cameraSource: document.getElementById("camera-source"),

    video: document.getElementById("webcam-video"),
    localStreamImg: document.getElementById("local-stream-img"),
    overlay: document.getElementById("overlay-canvas"),
    placeholder: document.getElementById("camera-placeholder"),
    placeholderStartBtn: document.getElementById("placeholder-start-btn"),
    liveHud: document.getElementById("live-hud"),
    hudFps: document.getElementById("hud-fps"),
    hudLatency: document.getElementById("hud-latency"),
    hudStability: document.getElementById("hud-stability"),

    startCamBtn: document.getElementById("start-cam-btn"),
    stopCamBtn: document.getElementById("stop-cam-btn"),
    captureBtn: document.getElementById("capture-btn"),
    flipCamBtn: document.getElementById("flip-cam-btn"),

    dropzone: document.getElementById("dropzone"),
    fileInput: document.getElementById("file-input"),
    browseBtn: document.getElementById("browse-btn"),
    dropzoneEmpty: document.getElementById("dropzone-empty"),
    uploadPreviewWrap: document.getElementById("upload-preview-wrap"),
    uploadResultImg: document.getElementById("upload-result-img"),
    reuploadBtn: document.getElementById("reupload-btn"),
    rerunBtn: document.getElementById("rerun-btn"),
    uploadSpinner: document.getElementById("upload-spinner"),
    samplesGrid: document.getElementById("samples-grid"),

    readoutCard: document.getElementById("readout-card"),
    statusBadge: document.getElementById("status-badge"),
    heroValue: document.getElementById("hero-value"),
    heroMessage: document.getElementById("hero-message"),
    warningBanner: document.getElementById("warning-banner"),
    warningText: document.getElementById("warning-text"),
    breakdownList: document.getElementById("breakdown-list"),
    uncertainList: document.getElementById("uncertain-list"),
    metaCount: document.getElementById("meta-count"),
    metaConf: document.getElementById("meta-conf"),
    metaLatency: document.getElementById("meta-latency"),

    autoSpeakToggle: document.getElementById("auto-speak-toggle"),
    repeatVoiceBtn: document.getElementById("repeat-voice-btn"),
    testVoiceBtn: document.getElementById("test-voice-btn"),
    voiceEngine: document.getElementById("voice-engine"),
    speechRate: document.getElementById("speech-rate"),
    rateVal: document.getElementById("rate-val"),
    speechCooldown: document.getElementById("speech-cooldown"),
    cooldownVal: document.getElementById("cooldown-val"),
    lastAnnouncement: document.getElementById("last-announcement"),

    confSlider: document.getElementById("conf-slider"),
    confVal: document.getElementById("conf-val"),
    uncertainSlider: document.getElementById("uncertain-slider"),
    uncertainVal: document.getElementById("uncertain-val"),
    stabilitySlider: document.getElementById("stability-slider"),
    stabilityVal: document.getElementById("stability-val"),
    resetThresholdsBtn: document.getElementById("reset-thresholds-btn"),

    historyList: document.getElementById("history-list"),
    clearHistoryBtn: document.getElementById("clear-history-btn"),

    metricsContent: document.getElementById("metrics-content"),
    metricsSubtitle: document.getElementById("metrics-subtitle"),
    refreshMetricsBtn: document.getElementById("refresh-metrics-btn"),
  };

  // Offscreen canvas for frame capture
  const captureCanvas = document.createElement("canvas");
  const captureCtx = captureCanvas.getContext("2d");

  async function fetchStatus() {
    try {
      const res = await fetch("/api/status");
      const data = await res.json();
      state.modelReady = Boolean(data.model?.ready);
      state.serverTtsAvailable = Boolean(data.tts?.available);

      if (state.modelReady) {
        const sizeInfo = data.model.model_size_mb ? ` (${data.model.model_size_mb} MB)` : "";
        el.modelBadge.className = "status-chip chip-ready";
        el.modelBadge.innerHTML = `<span class="dot"></span><span>Model Ready · ${data.model.imgsz}px${sizeInfo}</span>`;
      } else {
        el.modelBadge.className = "status-chip chip-error";
        el.modelBadge.innerHTML = `<span class="dot"></span><span>Model Not Trained</span>`;
        showWarning(data.model?.error || "Trained model not found. Run python train.py first.");
      }

      if (!state.serverTtsAvailable && state.voiceEngine === "server") {
        state.voiceEngine = "browser";
        el.voiceEngine.value = "browser";
      }
    } catch (err) {
      el.modelBadge.className = "status-chip chip-error";
      el.modelBadge.innerHTML = `<span class="dot"></span><span>Backend Offline</span>`;
    }
  }

  async function fetchSamples() {
    try {
      const res = await fetch("/api/samples");
      const data = await res.json();
      const samples = data.samples || [];
      if (!samples.length) {
        el.samplesGrid.innerHTML = `<p class="muted-text">No test samples found.</p>`;
        return;
      }
      el.samplesGrid.innerHTML = "";
      samples.forEach((s) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "sample-tile";
        btn.innerHTML = `<img src="${s.url}" alt="Test sample ${s.label}" loading="lazy" /><span>${s.label}</span>`;
        btn.addEventListener("click", () => runSampleDetection(s));
        el.samplesGrid.appendChild(btn);
      });
    } catch {
      el.samplesGrid.innerHTML = `<p class="muted-text">Unable to load test samples.</p>`;
    }
  }

  async function fetchMetrics() {
    try {
      const res = await fetch("/api/metrics");
      if (!res.ok) {
        el.metricsContent.innerHTML = `<p class="muted-text">Evaluation metrics not available yet. Complete model training and run <code>python evaluate.py</code>.</p>`;
        return;
      }
      const m = await res.json();
      const testM = m.test || {};
      const valM = m.validation || {};
      const ds = m.dataset || {};
      const cfg = m.train_config || {};

      el.metricsSubtitle.textContent = `Evaluated on unseen test split (${ds.test?.images || 0} images) · ${cfg.epochs || "?"} epochs · ${m.imgsz || "?"}px`;

      const pct = (v) => (typeof v === "number" ? `${(v * 100).toFixed(1)}%` : "—");
      const kpiHtml = `
        <div class="metrics-kpi-grid">
          <div class="kpi-tile"><span>Test mAP@50</span><strong>${pct(testM.mAP50)}</strong></div>
          <div class="kpi-tile"><span>Test mAP@50-95</span><strong>${pct(testM.mAP50_95)}</strong></div>
          <div class="kpi-tile"><span>Test Precision</span><strong>${pct(testM.precision)}</strong></div>
          <div class="kpi-tile"><span>Test Recall</span><strong>${pct(testM.recall)}</strong></div>
          <div class="kpi-tile"><span>Val mAP@50</span><strong>${pct(valM.mAP50)}</strong></div>
          <div class="kpi-tile"><span>Model Size</span><strong>${m.model_size_mb ?? "—"} MB</strong></div>
        </div>
      `;

      const rows = (testM.per_class || [])
        .map(
          (c) => `
          <tr>
            <td><strong>${c.label}</strong></td>
            <td class="num">${pct(c.precision)}</td>
            <td class="num">${pct(c.recall)}</td>
            <td class="num">${pct(c.mAP50)}</td>
            <td class="num">${pct(c.mAP50_95)}</td>
          </tr>`
        )
        .join("");

      const tableHtml = `
        <table class="metrics-table" aria-label="Per-class test metrics">
          <thead>
            <tr>
              <th>Denomination</th>
              <th>Precision</th>
              <th>Recall</th>
              <th>mAP@50</th>
              <th>mAP@50-95</th>
            </tr>
          </thead>
          <tbody>${rows}</tbody>
        </table>
      `;

      const dsInfo = `
        <p class="muted-text">
          Dataset splits — Train: <strong>${ds.train?.images || 0}</strong> images (${ds.train?.unique_sources || 0} unique sources),
          Valid: <strong>${ds.valid?.images || 0}</strong>,
          Test: <strong>${ds.test?.images || 0}</strong>.
        </p>
      `;

      const chartsHtml = (m.charts || []).length
        ? `<div class="charts-grid">${m.charts
            .map(
              (ch) =>
                `<figure class="chart-card"><figcaption>${ch.title}</figcaption><img src="${ch.url}?t=${Date.now()}" alt="${ch.title}" loading="lazy" /></figure>`
            )
            .join("")}</div>`
        : "";

      el.metricsContent.innerHTML = kpiHtml + tableHtml + dsInfo + chartsHtml;
    } catch {
      el.metricsContent.innerHTML = `<p class="muted-text">Could not load metrics.</p>`;
    }
  }

  /* ---- Mode Switching ---- */
  function setMode(mode) {
    state.mode = mode;
    const isLive = mode === "live";
    el.tabLive.classList.toggle("active", isLive);
    el.tabLive.setAttribute("aria-selected", String(isLive));
    el.tabUpload.classList.toggle("active", !isLive);
    el.tabUpload.setAttribute("aria-selected", String(!isLive));
    el.panelLive.hidden = !isLive;
    el.panelUpload.hidden = isLive;
    el.cameraSourceWrap.hidden = !isLive;
    if (!isLive && state.cameraActive) {
      stopCamera();
    }
  }

  /* ---- Voice Output ---- */
  function updateMuteUI() {
    el.headerMuteBtn.classList.toggle("muted", state.muted);
    el.headerMuteIcon.textContent = state.muted ? "🔇" : "🔊";
    el.headerMuteLabel.textContent = state.muted ? "Muted" : "Voice On";
    if (state.muted && "speechSynthesis" in window) {
      window.speechSynthesis.cancel();
    }
  }

  function pickBrowserVoice() {
    if (!("speechSynthesis" in window)) return null;
    const voices = window.speechSynthesis.getVoices() || [];
    return (
      voices.find((v) => /en-in/i.test(v.lang) || /india/i.test(v.name)) ||
      voices.find((v) => /^en-/i.test(v.lang)) ||
      voices[0] ||
      null
    );
  }

  async function speakText(text, force = false) {
    const cleaned = (text || "").trim();
    if (!cleaned) return;
    state.lastAnnouncement = cleaned;
    el.lastAnnouncement.textContent = cleaned;

    if (state.muted) return;

    const now = Date.now();
    if (
      !force &&
      cleaned === state.lastSpokenText &&
      now - state.lastSpokenAt < state.cooldownSec * 1000
    ) {
      return;
    }
    state.lastSpokenText = cleaned;
    state.lastSpokenAt = now;

    if (state.voiceEngine === "server") {
      try {
        const res = await fetch("/api/speak", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            text: cleaned,
            rate: Math.round(165 * state.speechRate),
            cooldown: force ? 0 : state.cooldownSec,
          }),
        });
        if (!res.ok) {
          speakBrowser(cleaned);
        }
      } catch {
        speakBrowser(cleaned);
      }
    } else {
      speakBrowser(cleaned);
    }
  }

  function speakBrowser(text) {
    if (!("speechSynthesis" in window)) return;
    try {
      window.speechSynthesis.cancel();
      const utter = new SpeechSynthesisUtterance(text);
      utter.rate = state.speechRate;
      utter.lang = "en-IN";
      const voice = pickBrowserVoice();
      if (voice) utter.voice = voice;
      window.speechSynthesis.speak(utter);
    } catch {
      // Ignore browser speech errors gracefully
    }
  }

  /* ---- UI Result Rendering ---- */
  function showWarning(msg) {
    if (!msg) {
      el.warningBanner.hidden = true;
      return;
    }
    el.warningText.textContent = msg;
    el.warningBanner.hidden = false;
  }

  function renderResult(result, { source = "Live", speak = false, forceSpeak = false, recordHistory = false } = {}) {
    const status = result.status || "none";
    el.readoutCard.className = `card readout-card state-${status}`;

    const badgeMap = {
      detected: ["badge-detected", "Confident"],
      partial: ["badge-partial", "Partial / Verify"],
      uncertain: ["badge-uncertain", "Uncertain"],
      none: ["badge-none", "No Note Found"],
    };
    const [badgeCls, badgeLabel] = badgeMap[status] || ["badge-idle", "Ready"];
    el.statusBadge.className = `result-badge ${badgeCls}`;
    el.statusBadge.textContent = badgeLabel;

    el.heroValue.textContent = result.total_label || `₹${result.total_amount || 0}`;
    el.heroMessage.textContent = result.message || "";

    const qualityWarn = (result.quality?.warnings || [])[0] || "";
    if (status === "uncertain" || status === "partial") {
      showWarning(result.message || qualityWarn);
    } else if (status === "none" && qualityWarn) {
      showWarning(qualityWarn);
    } else {
      showWarning("");
    }

    el.metaCount.textContent = String(result.note_count ?? 0);
    const dets = result.detections || [];
    const topConf = dets.length
      ? `${Math.round(Math.max(...dets.map((d) => d.confidence)) * 100)}%`
      : "—";
    el.metaConf.textContent = topConf;
    el.metaLatency.textContent = result.latency_ms != null ? `${Math.round(result.latency_ms)} ms` : "—";

    // Breakdown list
    const breakdown = result.breakdown || [];
    el.breakdownList.innerHTML = breakdown
      .map((item) => {
        const bestConf = Math.max(
          ...dets.filter((d) => d.value === item.value).map((d) => d.confidence),
          0
        );
        const pct = Math.round(bestConf * 100);
        return `
          <div class="breakdown-item">
            <span class="breakdown-label">${item.label} × ${item.count}</span>
            <div class="conf-bar-track"><div class="conf-bar-fill" style="width:${pct}%"></div></div>
            <span class="breakdown-meta">${pct}%</span>
          </div>`;
      })
      .join("");

    // Uncertain warnings list
    const uncertain = result.uncertain_detections || [];
    if (uncertain.length) {
      el.uncertainList.hidden = false;
      el.uncertainList.innerHTML = uncertain
        .map(
          (u) =>
            `<div>• Possible <strong>${u.label}</strong> (${Math.round(u.confidence * 100)}%) — ${u.reason || "Low confidence"}</div>`
        )
        .join("");
    } else {
      el.uncertainList.hidden = true;
      el.uncertainList.innerHTML = "";
    }

    if (speak && result.announcement && (status === "detected" || status === "partial" || forceSpeak)) {
      speakText(result.announcement, forceSpeak);
    }

    if (recordHistory && (dets.length > 0 || uncertain.length > 0)) {
      addHistoryEntry(result, source);
    }
  }

  function addHistoryEntry(result, source) {
    const timeStr = new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit", second: "2-digit" });
    const entry = {
      time: timeStr,
      total: result.total_label || "₹0",
      status: result.status,
      count: result.note_count || 0,
      source,
      topConf: (result.detections || []).length
        ? `${Math.round(Math.max(...result.detections.map((d) => d.confidence)) * 100)}%`
        : "Low",
    };
    state.history.unshift(entry);
    state.history = state.history.slice(0, 12);
    renderHistory();
  }

  function renderHistory() {
    if (!state.history.length) {
      el.historyList.innerHTML = `<li class="history-empty">Detections will appear here.</li>`;
      return;
    }
    el.historyList.innerHTML = state.history
      .map(
        (h) => `
        <li class="history-item">
          <div>
            <span class="history-value">${h.status === "uncertain" ? "Uncertain" : h.total}</span>
            <span class="history-meta"> · ${h.topConf} · ${h.source}</span>
          </div>
          <span class="history-meta">${h.time}</span>
        </li>`
      )
      .join("");
  }

  /* ---- Live Camera ---- */
  function drawOverlayBoxes(result) {
    const canvas = el.overlay;
    const video = el.video;
    const cw = video.clientWidth || canvas.clientWidth;
    const ch = video.clientHeight || canvas.clientHeight;
    if (!cw || !ch) return;
    if (canvas.width !== cw || canvas.height !== ch) {
      canvas.width = cw;
      canvas.height = ch;
    }
    const ctx = canvas.getContext("2d");
    ctx.clearRect(0, 0, cw, ch);

    const imgW = result.image_size?.width || video.videoWidth || cw;
    const imgH = result.image_size?.height || video.videoHeight || ch;
    const scale = Math.min(cw / imgW, ch / imgH);
    const drawW = imgW * scale;
    const drawH = imgH * scale;
    const offsetX = (cw - drawW) / 2;
    const offsetY = (ch - drawH) / 2;

    const drawList = (items, isUncertain) => {
      items.forEach((det) => {
        const [nx1, ny1, nx2, ny2] = det.bbox_norm || [0, 0, 0, 0];
        const x = offsetX + nx1 * drawW;
        const y = offsetY + ny1 * drawH;
        const bw = (nx2 - nx1) * drawW;
        const bh = (ny2 - ny1) * drawH;
        const color = isUncertain ? "#f59e0b" : NOTE_COLORS[det.value] || "#10b981";

        ctx.save();
        ctx.strokeStyle = color;
        ctx.lineWidth = isUncertain ? 2.5 : 3.5;
        if (isUncertain) ctx.setLineDash([7, 5]);
        ctx.strokeRect(x, y, bw, bh);
        ctx.restore();

        const label = `${isUncertain ? "? " : ""}${det.label} · ${Math.round(det.confidence * 100)}%`;
        ctx.font = "700 13px Inter, Segoe UI, sans-serif";
        const tw = ctx.measureText(label).width;
        const ly = Math.max(0, y - 26);
        ctx.fillStyle = color;
        ctx.fillRect(x, ly, tw + 14, 24);
        ctx.fillStyle = "#081018";
        ctx.fillText(label, x + 7, ly + 16.5);
      });
    };

    drawList(result.uncertain_detections || [], true);
    drawList(result.detections || [], false);
  }

  function clearOverlay() {
    const ctx = el.overlay.getContext("2d");
    ctx.clearRect(0, 0, el.overlay.width, el.overlay.height);
  }

  async function startCamera() {
    if (!state.modelReady) {
      await fetchStatus();
      if (!state.modelReady) return;
    }

    stopCamera();
    state.stableBuffer = [];
    state.frameTimestamps = [];

    if (state.cameraSource === "local") {
      el.video.hidden = true;
      el.overlay.hidden = true;
      el.localStreamImg.hidden = false;
      el.placeholder.hidden = true;
      el.liveHud.hidden = false;
      el.localStreamImg.src = `/video_feed?conf=${state.confThreshold}&uncertain=${state.uncertainThreshold}&t=${Date.now()}`;
      state.cameraActive = true;
      el.startCamBtn.disabled = true;
      el.stopCamBtn.disabled = false;
      el.captureBtn.disabled = true;
      el.flipCamBtn.disabled = true;
      el.hudStability.textContent = "Server OpenCV Stream";
      state.localPollTimer = window.setInterval(pollLocalCamera, 450);
      return;
    }

    if (!navigator.mediaDevices?.getUserMedia) {
      showWarning("Browser camera access is unavailable. Try Server OpenCV Camera or Upload Image.");
      return;
    }

    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: {
          facingMode: { ideal: state.facingMode },
          width: { ideal: 640 },
          height: { ideal: 480 },
        },
        audio: false,
      });
      state.stream = stream;
      el.video.srcObject = stream;
      el.video.hidden = false;
      el.overlay.hidden = false;
      el.localStreamImg.hidden = true;
      el.placeholder.hidden = true;
      el.liveHud.hidden = false;
      state.cameraActive = true;
      el.startCamBtn.disabled = true;
      el.stopCamBtn.disabled = false;
      el.captureBtn.disabled = false;
      el.flipCamBtn.disabled = false;

      await el.video.play();
      state.loopTimer = window.setInterval(processLiveFrame, 320);
    } catch (err) {
      showWarning(`Could not access webcam: ${err.message || err}. Check browser permissions or use Upload Image.`);
    }
  }

  async function stopCamera() {
    state.cameraActive = false;
    if (state.loopTimer) {
      clearInterval(state.loopTimer);
      state.loopTimer = null;
    }
    if (state.localPollTimer) {
      clearInterval(state.localPollTimer);
      state.localPollTimer = null;
    }
    if (state.stream) {
      state.stream.getTracks().forEach((t) => t.stop());
      state.stream = null;
    }
    el.video.srcObject = null;
    if (el.localStreamImg.src) {
      el.localStreamImg.src = "";
      fetch("/api/camera/stop", { method: "POST" }).catch(() => {});
    }
    el.localStreamImg.hidden = true;
    el.placeholder.hidden = false;
    el.liveHud.hidden = true;
    el.startCamBtn.disabled = false;
    el.stopCamBtn.disabled = true;
    el.captureBtn.disabled = true;
    el.flipCamBtn.disabled = false;
    clearOverlay();
  }

  function updateStabilityAndSpeak(result) {
    const signature = (result.detections || []).map((d) => d.value).sort((a, b) => a - b).join(",");
    state.stableBuffer.push(signature);
    if (state.stableBuffer.length > state.stabilityFrames) {
      state.stableBuffer.shift();
    }
    const isStable =
      signature.length > 0 &&
      state.stableBuffer.length === state.stabilityFrames &&
      state.stableBuffer.every((s) => s === signature);

    el.hudStability.textContent = isStable
      ? "Stable ✓"
      : signature.length > 0
      ? `Stabilizing ${state.stableBuffer.length}/${state.stabilityFrames}`
      : "Scanning…";

    if (isStable && state.autoSpeak) {
      speakText(result.announcement, false);
    }
    return isStable;
  }

  async function processLiveFrame() {
    if (!state.cameraActive || state.inFlight || el.video.readyState < 2) return;
    state.inFlight = true;
    try {
      const vw = el.video.videoWidth || 640;
      const vh = el.video.videoHeight || 480;
      captureCanvas.width = vw;
      captureCanvas.height = vh;
      captureCtx.drawImage(el.video, 0, 0, vw, vh);
      const dataUrl = captureCanvas.toDataURL("image/jpeg", 0.78);

      const res = await fetch("/api/detect/frame", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          image: dataUrl,
          conf: state.confThreshold,
          uncertain: state.uncertainThreshold,
          include_annotated: false,
        }),
      });
      if (!res.ok) return;
      const result = await res.json();
      drawOverlayBoxes(result);

      const now = performance.now();
      state.frameTimestamps.push(now);
      while (state.frameTimestamps.length > 10) state.frameTimestamps.shift();
      if (state.frameTimestamps.length >= 2) {
        const dt = (now - state.frameTimestamps[0]) / 1000;
        const fps = dt > 0 ? ((state.frameTimestamps.length - 1) / dt).toFixed(1) : "0.0";
        el.hudFps.textContent = `${fps} FPS`;
      }
      el.hudLatency.textContent = `${Math.round(result.latency_ms || 0)} ms`;

      const isStable = updateStabilityAndSpeak(result);
      renderResult(result, {
        source: "Live Camera",
        speak: false,
        recordHistory: isStable && result.total_label !== state.history[0]?.total,
      });
    } catch {
      // Ignore transient frame failure
    } finally {
      state.inFlight = false;
    }
  }

  async function captureSnapshotAndRead() {
    if (!state.cameraActive || el.video.readyState < 2) return;
    const vw = el.video.videoWidth || 640;
    const vh = el.video.videoHeight || 480;
    captureCanvas.width = vw;
    captureCanvas.height = vh;
    captureCtx.drawImage(el.video, 0, 0, vw, vh);
    const dataUrl = captureCanvas.toDataURL("image/jpeg", 0.9);
    try {
      const res = await fetch("/api/detect/image", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          image: dataUrl,
          conf: state.confThreshold,
          uncertain: state.uncertainThreshold,
        }),
      });
      const data = await res.json();
      if (!res.ok) {
        showWarning(data.error || "Capture failed.");
        return;
      }
      renderResult(data, {
        source: "Snapshot",
        speak: true,
        forceSpeak: true,
        recordHistory: true,
      });
    } catch (err) {
      showWarning(`Snapshot error: ${err.message}`);
    }
  }

  async function pollLocalCamera() {
    if (!state.cameraActive || state.cameraSource !== "local") return;
    try {
      const res = await fetch("/api/camera/latest");
      const data = await res.json();
      if (data.error) {
        showWarning(data.error);
        stopCamera();
        return;
      }
      if (data.result) {
        el.hudLatency.textContent = `${Math.round(data.result.latency_ms || 0)} ms`;
        const isStable = updateStabilityAndSpeak(data.result);
        renderResult(data.result, {
          source: "OpenCV Cam",
          speak: false,
          recordHistory: isStable,
        });
      }
    } catch {
      // ignore transient error
    }
  }

  /* ---- Image Upload & Test Samples ---- */
  async function runImageUpload(file) {
    if (!file) return;
    state.lastUploadFile = file;
    state.lastSampleFilename = null;
    el.uploadSpinner.hidden = false;
    el.dropzoneEmpty.hidden = true;
    try {
      const form = new FormData();
      form.append("image", file);
      form.append("conf", String(state.confThreshold));
      form.append("uncertain", String(state.uncertainThreshold));

      const res = await fetch("/api/detect/image", { method: "POST", body: form });
      const data = await res.json();
      if (!res.ok) {
        showWarning(data.error || "Failed to detect currency in image.");
        el.dropzoneEmpty.hidden = false;
        el.uploadPreviewWrap.hidden = true;
        return;
      }
      if (data.annotated_image) {
        el.uploadResultImg.src = data.annotated_image;
        el.uploadPreviewWrap.hidden = false;
      }
      renderResult(data, {
        source: file.name,
        speak: state.autoSpeak,
        forceSpeak: true,
        recordHistory: true,
      });
    } catch (err) {
      showWarning(`Upload error: ${err.message}`);
      el.dropzoneEmpty.hidden = false;
      el.uploadPreviewWrap.hidden = true;
    } finally {
      el.uploadSpinner.hidden = true;
    }
  }

  async function runSampleDetection(sample) {
    state.lastSampleFilename = sample.filename;
    state.lastUploadFile = null;
    el.uploadSpinner.hidden = false;
    el.dropzoneEmpty.hidden = true;
    try {
      const res = await fetch("/api/detect/image", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          sample_filename: sample.filename,
          conf: state.confThreshold,
          uncertain: state.uncertainThreshold,
        }),
      });
      const data = await res.json();
      if (!res.ok) {
        showWarning(data.error || "Sample detection failed.");
        return;
      }
      if (data.annotated_image) {
        el.uploadResultImg.src = data.annotated_image;
        el.uploadPreviewWrap.hidden = false;
      }
      renderResult(data, {
        source: `Test ${sample.label}`,
        speak: state.autoSpeak,
        forceSpeak: true,
        recordHistory: true,
      });
    } catch (err) {
      showWarning(`Error: ${err.message}`);
    } finally {
      el.uploadSpinner.hidden = true;
    }
  }

  /* ---- Wire Events ---- */
  function bindEvents() {
    el.tabLive.addEventListener("click", () => setMode("live"));
    el.tabUpload.addEventListener("click", () => setMode("upload"));

    el.cameraSource.addEventListener("change", () => {
      state.cameraSource = el.cameraSource.value;
      if (state.cameraActive) startCamera();
    });

    el.startCamBtn.addEventListener("click", startCamera);
    el.placeholderStartBtn.addEventListener("click", startCamera);
    el.stopCamBtn.addEventListener("click", stopCamera);
    el.captureBtn.addEventListener("click", captureSnapshotAndRead);
    el.flipCamBtn.addEventListener("click", () => {
      state.facingMode = state.facingMode === "environment" ? "user" : "environment";
      if (state.cameraActive) startCamera();
    });

    // Dropzone & File Input
    el.browseBtn.addEventListener("click", (e) => {
      e.stopPropagation();
      el.fileInput.click();
    });
    el.reuploadBtn.addEventListener("click", (e) => {
      e.stopPropagation();
      el.fileInput.click();
    });
    el.rerunBtn.addEventListener("click", (e) => {
      e.stopPropagation();
      if (state.lastUploadFile) runImageUpload(state.lastUploadFile);
      else if (state.lastSampleFilename) {
        runSampleDetection({ filename: state.lastSampleFilename, label: "Sample" });
      }
    });
    el.dropzone.addEventListener("click", () => {
      if (el.uploadPreviewWrap.hidden) el.fileInput.click();
    });
    el.dropzone.addEventListener("keydown", (e) => {
      if (e.key === "Enter" || e.key === " ") {
        e.preventDefault();
        el.fileInput.click();
      }
    });
    el.fileInput.addEventListener("change", () => {
      const file = el.fileInput.files?.[0];
      if (file) runImageUpload(file);
      el.fileInput.value = "";
    });
    ["dragenter", "dragover"].forEach((evt) => {
      el.dropzone.addEventListener(evt, (e) => {
        e.preventDefault();
        el.dropzone.classList.add("dragover");
      });
    });
    ["dragleave", "drop"].forEach((evt) => {
      el.dropzone.addEventListener(evt, (e) => {
        e.preventDefault();
        el.dropzone.classList.remove("dragover");
      });
    });
    el.dropzone.addEventListener("drop", (e) => {
      const file = e.dataTransfer?.files?.[0];
      if (file) runImageUpload(file);
    });

    // Voice Controls
    el.headerMuteBtn.addEventListener("click", () => {
      state.muted = !state.muted;
      updateMuteUI();
    });
    el.autoSpeakToggle.addEventListener("change", () => {
      state.autoSpeak = el.autoSpeakToggle.checked;
    });
    el.voiceEngine.addEventListener("change", () => {
      state.voiceEngine = el.voiceEngine.value;
    });
    el.speechRate.addEventListener("input", () => {
      state.speechRate = parseFloat(el.speechRate.value);
      el.rateVal.textContent = `${state.speechRate.toFixed(2).replace(/\.00$/, ".0")}×`;
    });
    el.speechCooldown.addEventListener("input", () => {
      state.cooldownSec = parseInt(el.speechCooldown.value, 10);
      el.cooldownVal.textContent = `${state.cooldownSec}s`;
    });
    el.repeatVoiceBtn.addEventListener("click", () => {
      if (state.lastAnnouncement) speakText(state.lastAnnouncement, true);
    });
    el.testVoiceBtn.addEventListener("click", () => {
      speakText("Indian currency voice assistant is ready.", true);
    });

    // Confidence Sliders
    el.confSlider.addEventListener("input", () => {
      state.confThreshold = parseFloat(el.confSlider.value);
      if (state.uncertainThreshold >= state.confThreshold - 0.05) {
        state.uncertainThreshold = Math.max(0.1, Number((state.confThreshold - 0.05).toFixed(2)));
        el.uncertainSlider.value = String(state.uncertainThreshold);
        el.uncertainVal.textContent = `${Math.round(state.uncertainThreshold * 100)}%`;
      }
      el.confVal.textContent = `${Math.round(state.confThreshold * 100)}%`;
    });
    el.uncertainSlider.addEventListener("input", () => {
      const val = parseFloat(el.uncertainSlider.value);
      state.uncertainThreshold = Math.min(val, Number((state.confThreshold - 0.05).toFixed(2)));
      el.uncertainSlider.value = String(state.uncertainThreshold);
      el.uncertainVal.textContent = `${Math.round(state.uncertainThreshold * 100)}%`;
    });
    el.stabilitySlider.addEventListener("input", () => {
      state.stabilityFrames = parseInt(el.stabilitySlider.value, 10);
      el.stabilityVal.textContent = String(state.stabilityFrames);
      state.stableBuffer = [];
    });
    el.resetThresholdsBtn.addEventListener("click", () => {
      state.confThreshold = 0.55;
      state.uncertainThreshold = 0.30;
      state.stabilityFrames = 2;
      el.confSlider.value = "0.55";
      el.uncertainSlider.value = "0.30";
      el.stabilitySlider.value = "2";
      el.confVal.textContent = "55%";
      el.uncertainVal.textContent = "30%";
      el.stabilityVal.textContent = "2";
    });

    el.clearHistoryBtn.addEventListener("click", () => {
      state.history = [];
      renderHistory();
    });
    el.refreshMetricsBtn.addEventListener("click", fetchMetrics);

    // Keyboard shortcuts for accessibility
    document.addEventListener("keydown", (e) => {
      const tag = (e.target?.tagName || "").toLowerCase();
      if (tag === "input" || tag === "select" || tag === "textarea") return;
      if (e.key.toLowerCase() === "m") {
        state.muted = !state.muted;
        updateMuteUI();
      } else if (e.key.toLowerCase() === "r") {
        if (state.lastAnnouncement) speakText(state.lastAnnouncement, true);
      } else if (e.key.toLowerCase() === "s" && state.mode === "live") {
        if (state.cameraActive) stopCamera();
        else startCamera();
      } else if (e.key === " " && state.mode === "live" && state.cameraActive) {
        e.preventDefault();
        captureSnapshotAndRead();
      }
    });

    window.addEventListener("beforeunload", () => {
      stopCamera();
    });
  }

  // Initialize
  bindEvents();
  updateMuteUI();
  fetchStatus();
  fetchSamples();
  fetchMetrics();
})();
