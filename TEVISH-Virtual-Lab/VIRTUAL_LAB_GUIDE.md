# TEVISH 3D Virtual Testing Lab Guide

## 1. Overview & Architecture

The **TEVISH 3D Virtual Testing Lab** is a high-fidelity, offline-first simulation environment built in Unity to evaluate and benchmark the TEVISH assistive perception system.

```
                 TEVISH VIRTUAL LAB (Unity)
                         │
              ┌──────────┴──────────┐
              │                     │
          Indoor Lab           Outdoor Lab
              │                     │
        ┌─────┼─────┐         ┌─────┼─────┐
        │     │     │         │     │     │
      Doors Stairs OCR      Cars People Potholes
              │                     │
              └──────────┬──────────┘
                         ↓
                  Virtual Person (VirtualWalker.cs)
                         ↓
                  Virtual Camera (VirtualCameraController.cs - 320x320 @ 15 FPS)
                         ↓
                  Frame Streamer (FrameStreamer.cs - HTTP /frame & disk recorder)
                         │
               (Local Loopback / USB)
                         ↓
            TEVISH CameraInputSource (SimulationInput / VideoFileInput)
                         ↓
                  FrameProcessor
                         ↓
                 AI Perception (TFLite / Heuristic Vision)
                         ↓
                  PriorityEngine
                         ↓
             Audio / TTS / Haptics
                         ↓
            Benchmark Manager (Ground Truth vs Perceived)
                         ↓
                   Markdown Test Report
```

---

## 2. Unity Project Structure

The Unity project is located at:
`d:\TEVISH\TEVISH-Virtual-Lab/`

```
TEVISH-Virtual-Lab/
├── Assets/
│   ├── Scripts/
│   │   ├── Camera/
│   │   │   └── VirtualCameraController.cs
│   │   ├── Player/
│   │   │   └── VirtualWalker.cs
│   │   ├── Obstacles/
│   │   │   ├── ObstacleBase.cs
│   │   │   ├── PedestrianController.cs
│   │   │   ├── VehicleController.cs
│   │   │   ├── PotholePrefab.cs
│   │   │   ├── StaircasePrefab.cs
│   │   │   ├── DoorPrefab.cs
│   │   │   ├── OcrSignPrefab.cs
│   │   │   └── CurrencyNotePrefab.cs
│   │   ├── Environment/
│   │   │   ├── LightingManager.cs
│   │   │   └── EnvironmentBuilder.cs
│   │   ├── Scenarios/
│   │   │   ├── ScenarioDefinition.cs
│   │   │   └── ScenarioManager.cs
│   │   ├── Networking/
│   │   │   └── FrameStreamer.cs
│   │   ├── Benchmark/
│   │   │   └── SimulationBenchmarkManager.cs
│   │   └── UI/
│   │       └── LabDashboardUI.cs
```

---

## 3. How to Run the Unity Simulator

1. Launch **Unity Hub** and click **Add project from disk**.
2. Select the directory `d:\TEVISH\TEVISH-Virtual-Lab`.
3. Open the project with **Unity 2022.3 LTS** (or Unity 2021.3+).
4. In the Unity Hierarchy, ensure the main simulation scene is open (`Assets/Scenes/MainLabScene.unity`).
5. Press **Play** (▶) in the Unity Editor.
6. The simulator will automatically:
   - Instantiate the procedural Indoor or Outdoor lab scene.
   - Start the HTTP frame server on `http://127.0.0.1:8088/frame`.
   - Render camera frames at $320 \times 320$, $15\text{ FPS}$ with realistic head-height motion bobbing.

---

## 4. How to Connect TEVISH to the Simulator

Inside TEVISH, the `CameraInputSource` abstraction decouples the perception pipeline from physical hardware.

### Mode A: Android Emulator
When running TEVISH inside an Android Studio emulator on the same PC:
```kotlin
// The emulator accesses the host PC's localhost via 10.0.2.2
val simulationSource = SimulationInput(serverUrl = "http://10.0.2.2:8088/frame", targetFps = 15)
simulationSource.start { bitmap, timestampMs ->
    frameProcessor.processFrame(bitmap, timestampMs)
}
```

### Mode B: Physical Android Device via ADB Reverse
Connect the Android device via USB and run:
```bash
adb reverse tcp:8088 tcp:8088
```
Then TEVISH can connect to `http://127.0.0.1:8088/frame`.

### Mode C: Recorded Video / Frame Sequence (Offline)
In Unity, set `recordFramesToDisk = true` on `FrameStreamer`.
Recorded JPEG frames will be saved to `Recordings/frame_00000.jpg`.
In TEVISH, load them deterministically:
```kotlin
val videoSource = VideoFileInput(
    frameDirectory = File(context.getExternalFilesDir(null), "Recordings"),
    playbackFps = 15,
    loopPlayback = false
)
videoSource.start { bitmap, timestampMs ->
    frameProcessor.processFrame(bitmap, timestampMs)
}
```

---

## 5. Development Modes & Controls

### Mode 1 — Manual Lab
- **W / A / S / D**: Move virtual person Forward / Left / Backward / Right
- **Mouse**: Rotate camera view (pitch and yaw)
- **Speed**: Configurable between $0.5\text{ m/s}$ and $2.0\text{ m/s}$

### Mode 2 — Scenario Lab
Predefined test scenarios run automatically with one-click navigation:
- **[Next Scenario]**: Load subsequent test case.
- **[Restart]**: Reset player to start position and re-spawn obstacles.
- **[Pause / Resume]**: Freeze time for detailed inspection.

### Mode 3 — Benchmark Lab
Automated batch execution over hundreds of scenarios. Evaluates detection accuracy, direction accuracy, distance mean absolute error, and latency against known ground truth.

---

## 6. Predefined Scenarios Catalog

| Scenario ID | Name | Environment | Obstacle | Lighting | Primary Purpose |
|---|---|---|---|---|---|
| **SCENARIO_A** | Clear Path | Outdoor | None | Daylight | False positive suppression |
| **SCENARIO_B** | Center Obstacle | Indoor | Box (3.5m) | Indoor | Center hazard warning |
| **SCENARIO_C** | Left Obstacle | Indoor | Chair (2.5m) | Indoor | Left directional guidance |
| **SCENARIO_D** | Right Obstacle | Outdoor | Trash Bin (3.0m) | Daylight | Right directional guidance |
| **SCENARIO_E** | Approaching Person | Indoor | Pedestrian (6.0m) | Indoor | Temporal tracking & approach speed |
| **SCENARIO_F** | Approaching Vehicle | Outdoor | Vehicle (12.0m) | Daylight | Priority vehicle override |
| **SCENARIO_G** | Pothole Ahead | Outdoor | Pothole (3.2m) | Daylight | Ground cavity perception |
| **SCENARIO_H** | Stairs Ahead | Indoor | Stairs (4.0m) | Indoor | Step ascent hazard detection |
| **SCENARIO_I** | Closed Door | Indoor | Door (3.0m) | Indoor | Closed door recognition |
| **SCENARIO_J** | OCR Sign | Indoor | Text Sign "EXIT" (2.0m) | Indoor | OCR accuracy benchmark |
| **SCENARIO_K** | Multiple Obstacles | Outdoor | Person (Left) + Vehicle (Right) | Daylight | PriorityEngine arbitration |
| **SCENARIO_L** | Low Light | Outdoor | Person (3.5m) | Low Light | Poor illumination robustness |
| **SCENARIO_M** | False Positive | Outdoor | None (Harsh Glare) | Glare | Sunlight reflection stability |

---

## 7. How to Add New Obstacles

1. In Unity, create a new GameObject or Prefab.
2. Attach `ObstacleBase.cs`.
3. Set the `ObstacleType` enum (e.g., `Pole`, `Bicycle`, `Curbs`, `TrashBin`, etc.).
4. The obstacle will automatically calculate its distance and horizontal direction relative to the virtual person's camera frustum for ground-truth telemetry.

---

## 8. How to Add New Scenarios

Add a new `ScenarioDefinition` to `BuildScenarioLibrary()` in `ScenarioManager.cs`:
```csharp
scenarioLibrary.Add(new ScenarioDefinition(
    id: "SCENARIO_N",
    name: "Narrow Corridor with Furniture",
    env: EnvironmentType.Indoor,
    light: LightingPreset.Indoor,
    obstacle: ObstacleType.Table,
    direction: ObstacleDirection.Center,
    dist: 2.8f,
    speed: 0.8f,
    move: MovementState.Stationary,
    warning: true,
    desc: "Table blocking center of narrow corridor."
));
```

---

## 9. How to Export Benchmark Results

1. Click **[Export Report]** on the on-screen Dashboard UI, or call:
   ```csharp
   SimulationBenchmarkManager.Instance.ExportReportToFile("TEVISH_Benchmark_Report.md");
   ```
2. The markdown file contains:
   - Overall object detection accuracy percentage.
   - Direction accuracy percentage.
   - Distance Mean Absolute Error (MAE) in meters.
   - Average and worst-case latency.
   - False positive and false negative counts.
   - Full per-scenario log table.

---

## 10. Physical Device vs Simulator Testing Matrix

| Feature / Metric | Virtual Lab (Unity) | Physical Android Phone |
|---|---|---|
| Object Detection Accuracy | **Yes** (Controlled repeatable conditions) | Yes |
| Distance Estimation Error | **Yes** (Millimeter-accurate ground truth) | Yes (Requires laser measure) |
| Directional Path Filtering | **Yes** | Yes |
| Extreme Lighting (Low Light, Glare) | **Yes** (Instant preset switching) | Requires real-world locations |
| Regression Testing (100+ Scenarios) | **Yes** (Automated script) | No (Manual walking required) |
| Thermal Throttling & Battery Drain | No | **Yes** (Mandatory hardware testing) |
| Physical Haptic Actuator Vibration | No | **Yes** (Mandatory physical testing) |
| True Ambient Acoustic Audibility | No | **Yes** (Real traffic & wind noise) |
