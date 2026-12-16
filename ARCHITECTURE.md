# TEVISH — Technical Architecture Specification

## 1. System Pipeline Overview

The TEVISH pipeline is engineered for deterministic execution under 100ms latency on mid-range Android hardware.

```
[ Camera Sensor ]
        │
        ▼ (320x320 RGBA, STRATEGY_KEEP_ONLY_LATEST)
[ CameraX ImageAnalysis ]
        │
        ▼
[ FrameProcessor ] ──(Busy? Drop frame)──► [ Frame Drop Counter ]
        │
        ▼
[ TFLiteDetector ] ◄── DelegateSelector (NNAPI ➔ GPU ➔ CPU)
        │
        ▼ (List<Detection>)
┌───────────────────────────────┐
│ Direction & Distance Pipeline │
│  • Direction.fromCenterX()    │
│  • DistanceModule.estimate()  │
└───────────────┬───────────────┘
                │
                ▼ (List<DetectionResult>)
┌────────────────────────────────────────────────────────┐
│ PriorityEngine                                         │
│  1. PathFilter: Central 50% horizontal swath           │
│  2. ApproachTracker: ΔBBox area growth > 30%           │
│  3. VehiclePriority: Urgency boost for moving traffic   │
│  4. CooldownTracker: 4s suppression per (label+dir)    │
│  5. Rank & Select: Top 1-2 critical announcements      │
└───────────────┬────────────────────────────────────────┘
                │
                ▼
┌────────────────────────────────────────────────────────┐
│ Multimodal Output Coordinator (AudioManager)           │
│  • TtsEngine: Concise 3-token speech                   │
│  • BeepGenerator: Low-latency synthesized AudioTrack   │
│  • HapticsManager: Directional vibration patterns       │
└────────────────────────────────────────────────────────┘
```

---

## 2. Core Modules

### 2.1 Camera & Frame Ingestion (`com.tevish.camera`)
- **`CameraModule`**: Lifecycle-bound CameraX provider. Uses `ImageAnalysis.Builder` configured with `OUTPUT_IMAGE_FORMAT_RGBA_8888` at 320×320 resolution. This eliminates expensive manual YUV-to-RGB conversion.
- **`FrameProcessor`**: Contains an `AtomicBoolean` busy-guard. If the previous inference frame is in-flight, newly arriving frames are immediately dropped without queue buildup.
- **`FrameConverter`**: Extracts direct byte buffers, validating dimensions and frame allocations.

### 2.2 Neural Inference (`com.tevish.detection`)
- **`TFLiteDetector`**: Wraps TensorFlow Lite Task Vision Object Detector with support for `efficientdet_lite0.tflite`.
- **`DelegateSelector`**: Progressively probes hardware acceleration:
  1. NNAPI (Neural Networks API)
  2. GPU Delegate (OpenCL/OpenGL)
  3. CPU (multi-threaded fallback)

### 2.3 Spatial & Distance Reasoning (`com.tevish.detection`, `com.tevish.distance`)
- **`Direction`**: 5 horizontal field-of-view buckets:
  - `FAR_LEFT` (0.00 – 0.15)
  - `LEFT` (0.15 – 0.35)
  - `AHEAD` (0.35 – 0.65)
  - `RIGHT` (0.65 – 0.85)
  - `FAR_RIGHT` (0.85 – 1.00)
- **`DistanceModule`**: Implements pin-hole camera geometric height estimation:
  $$Distance = \frac{\text{RealWorldHeight} \times \text{FocalLength}}{\text{BoundingBoxHeight}}$$
  Bucketed into:
  - `IMMEDIATE`: $< 1.0\text{m}$
  - `NEAR`: $1.0\text{m} - 3.0\text{m}$
  - `MID`: $3.0\text{m} - 6.0\text{m}$
  - `FAR`: $> 6.0\text{m}$

### 2.4 Intelligence & Prioritization (`com.tevish.priority`)
- **`PriorityEngine`**: Ranks obstacles based on immediate risk score, filtering out peripheral non-urgent objects.
- **`ApproachTracker`**: Tracks bounding box area deltas over a sliding temporal window of 5 frames. Growth $\ge 30\%$ flags objects as approaching.
- **`CooldownTracker`**: Prevents repetitive chatter. Keys announcements by `label + direction` with a 4000ms TTL. A sudden drop in distance to `IMMEDIATE` automatically overrides cooldown.
- **`VehiclePriority`**: Elevated weights for rapid transit hazards (`car`, `bus`, `truck`, `motorcycle`, `bicycle`).

### 2.5 Multimodal Output Coordinator (`com.tevish.output`)
- **`AudioManager`**: Orchestrates speech, audio, and haptics to prevent conflicting sensory signals.
- **`TtsEngine`**: Manages TextToSpeech with offline voice checking and phrase queues.
- **`BeepGenerator`**: Uses raw PCM sine synthesis played via `AudioTrack` with near-zero latency.
- **`HapticsManager`**: Delivers tactile feedback mapped to directions:
  - Left: 1 short pulse
  - Right: 2 short pulses
  - Ahead: 1 steady long pulse
  - Immediate/Urgent: Rapid repeated pulsing

### 2.6 Power & Adaptive Sensing (`com.tevish.power`, `com.tevish.sensors`)
- **`OrientationModule`**: Classifies device state into `HAND_HELD`, `POCKET`, or `FLAT`. Disables visual inference when the phone is laid flat on a surface.
- **`AdaptiveFpsController`**: Subsamples luminance motion. Throttles inference to 3 FPS when the user is stationary, saving power and mitigating thermal rise.
- **`ThermalMonitor`**: Listens to Android's `PowerManager.OnThermalStatusChangedListener` to step down frame rates during thermal throttling.
