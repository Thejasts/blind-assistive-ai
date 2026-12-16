# TEVISH — Testing & Quality Assurance Guide

## 1. Test Architecture

TEVISH test suites are segmented into:
1. **Unit Tests (`app/src/test/`)**: Fast, device-agnostic JVM tests verifying mathematical logic, spatial calculations, ranking, cooldown timers, phrase localization, and motion subsampling.
2. **Instrumentation Tests (`app/src/androidTest/`)**: On-device tests testing CameraX bindings, TFLite delegate initialization, AudioTrack synthesis, and permissions.
3. **Accessibility & Human-Factors Verification**: Manual physical testing ensuring TalkBack, contrast ratios, and low cognitive load.

---

## 2. Unit Test Matrix

| Test Suite | File Path | Scope Tested |
| :--- | :--- | :--- |
| **Direction Calculation** | `app/src/test/.../DirectionTest.kt` | Tests center-X horizontal coordinate partitioning into 5 buckets across boundaries (0.0, 0.15, 0.35, 0.65, 0.85, 1.0). |
| **Distance Bucketing** | `app/src/test/.../DistanceBucketTest.kt` | Tests meter-to-bucket mappings (<1m, 1-3m, 3-6m, >6m). |
| **Distance Estimation** | `app/src/test/.../DistanceModuleTest.kt` | Tests pinhole camera height equation across varying bounding box heights and unknown object handling. |
| **Height Lookup Table** | `app/src/test/.../HeightTableTest.kt` | Tests real-world metric height lookup (person, chair, dog, vehicle, bottle) and case insensitivity. |
| **Priority Engine** | `app/src/test/.../PriorityEngineTest.kt` | Tests path filtering, distance score weighting, top 1-2 cap, and urgent vehicle boost. |
| **Cooldown Tracker** | `app/src/test/.../CooldownTrackerTest.kt` | Tests 4-second announcement suppression, independent directional keys, and `IMMEDIATE` override. |
| **Approach Tracker** | `app/src/test/.../ApproachTrackerTest.kt` | Tests bounding box area growth ($\ge 30\%$) over a 5-frame temporal window. |
| **Vehicle Priority** | `app/src/test/.../VehiclePriorityTest.kt` | Tests identification of road transit classes and urgency triggers. |
| **Multilingual Phrases** | `app/src/test/.../PhrasesTest.kt` | Tests English, Kannada, and Hindi phrase formatting and translation fallback. |
| **Adaptive FPS** | `app/src/test/.../AdaptiveFpsControllerTest.kt` | Tests frame differencing and dynamic throttling to 3 FPS for static scenes. |
| **Object Finder** | `app/src/test/.../ObjectFinderTest.kt` | Tests target query matching, state transitions (`INACTIVE` ➔ `SEARCHING` ➔ `FOUND`), and directional beep guidance. |
| **Telemetry & Latency** | `app/src/test/.../LatencyTrackerTest.kt` | Tests stage timestamp recording, FPS calculation, and sliding window percentiles ($p50, p95$). |

---

## 3. Running Automated Tests

```bash
# Execute all unit tests via Gradle
./gradlew test

# Run a specific test class
./gradlew test --tests "com.tevish.priority.PriorityEngineTest"
```

---

## 4. Physical Device Verification Checklist

Because TEVISH is an assistive application relying heavily on real-world sensory perception, the following manual protocol must be validated on physical hardware:

- [ ] **Airplane Mode Verification**: Turn on Airplane Mode. Confirm vision, TTS, and haptics continue to operate with 0 network dependencies.
- [ ] **TalkBack Compatibility**: Enable TalkBack. Navigate the main screen; ensure buttons have descriptive accessibility labels and large touch areas ($\ge 48\text{dp}$).
- [ ] **Flat Surface Detection**: Place the device flat on a table. Verify the app announces *"Device is flat on surface. Vision paused."* Pick it up; verify detection resumes instantly.
- [ ] **Obstacle Prioritization**: Walk down a hallway with multiple chairs and an oncoming person. Confirm only 1–2 critical announcements are made rather than an overwhelming cascade.
- [ ] **Approaching Warning**: Have someone walk toward the camera. Verify the announcement adds *"approaching"* and triggers urgent haptic pulsing.
- [ ] **Emergency SOS**: Perform a two-finger long-press for 1.5 seconds. Confirm the 3-second audio countdown begins and can be cancelled by tapping.
