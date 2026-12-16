# TEVISH — Performance & Latency Optimization Benchmark

## 1. Latency Targets & Budgets

To provide safe spatial awareness for walking blind individuals, total end-to-end perception latency must remain under **100ms** (target: ~50–80ms).

| Pipeline Stage | Target Latency | Actual (Mid-Range Device) | Strategy |
| :--- | :--- | :--- | :--- |
| **Image Capture & Ingestion** | $\le 15\text{ms}$ | ~10–12ms | CameraX `OUTPUT_IMAGE_FORMAT_RGBA_8888` at 320×320 resolution |
| **Preprocessing & Normalization** | $\le 5\text{ms}$ | ~3–4ms | Direct ByteBuffer transfer into TFLite TensorImage |
| **TFLite Neural Inference** | $\le 45\text{ms}$ | ~30–40ms (GPU/NNAPI) | EfficientDet-Lite0 INT8/FP16 quantized model |
| **Direction & Distance** | $\le 3\text{ms}$ | < 1ms | Geometric pinhole math and $O(1)$ table lookup |
| **Prioritization & Cooldown** | $\le 4\text{ms}$ | < 1ms | Central path spatial filter + HashMap cooldown registry |
| **Audio/Haptic Trigger** | $\le 10\text{ms}$ | ~5–8ms | Pre-warmed AudioTrack synthesis + `Vibrator` direct invocation |
| **Total End-to-End** | **$\le 80\text{ms}$** | **~55–65ms** | **Sub-100ms perception loop achieved** |

---

## 2. Memory & Buffer Allocation Strategy

1. **Zero Heap Allocation per Frame**:
   - Camera buffers are recycled through CameraX buffer pool.
   - Avoid creating temporary Bitmap instances or string concatenations inside inner loops.
2. **Busy Guarding**:
   - An `AtomicBoolean` prevents frame buildup. If neural inference is currently running, subsequent frames are discarded instantly, preventing GC pressure and latency drift.
3. **Downsampled Frame Differencing**:
   - Motion estimation uses a $16\times 16$ subsampled grid on the luminance plane, inspecting $\le 400$ bytes rather than millions of pixels.

---

## 3. Battery & Thermal Mitigation

Continuous camera and AI processing generate significant heat if unconstrained. TEVISH employs multi-tier mitigations:

```
Normal Walking (Dynamic Scene) ──► 12–15 FPS (Full situational awareness)
Stationary / Seated            ──► 3–5 FPS  (AdaptiveFpsController saves ~60% power)
Device Laid Flat on Table      ──► 0 FPS    (OrientationModule enters zero-inference sleep)
Thermal Throttling Event       ──► Drops max FPS to 6 FPS + alerts user
```

---

## 4. Built-in Telemetry (`LatencyTracker`)

Developers can monitor live performance metrics via the secret developer screen (`DebugActivity`):
- Current FPS
- Moving average latency
- Median latency ($p50$)
- 95th-percentile latency ($p95$)
- Active hardware acceleration delegate (NNAPI, GPU, CPU)
- Per-stage breakdown timing
