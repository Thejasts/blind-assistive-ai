# TEVISH — Limitations, Safety Boundaries & Environmental Constraints

## 1. Safety Disclaimer

> [!CAUTION]
> **CRITICAL SAFETY ADVISORY**: TEVISH is an experimental assistive perception tool and is **NOT** a certified life-safety or navigation device. It must **NEVER** replace primary mobility aids such as a white cane, a trained guide dog, or physical orientation and mobility (O&M) skills.

Users must acknowledge this disclaimer upon first launching the application before any perception features can be activated.

---

## 2. Environmental & Technical Boundaries

| Factor | Limitation | Practical Impact |
| :--- | :--- | :--- |
| **Low Light / Complete Darkness** | Standard smartphone RGB camera sensors cannot perceive in total darkness without an LED illuminator or IR depth sensor. | Detection accuracy drops sharply in dark environments; obstacles may not be detected. |
| **Direct Glare & Lens Flare** | Direct sunlight pointed directly into the camera lens washes out image sensor exposure. | Temporary blindness in perception until camera is pointed away from light source. |
| **Transparent & Reflective Surfaces** | Monocular RGB neural networks cannot reliably detect clean glass doors, clear windows, or mirrors. | Users must use a white cane to detect glass barriers. |
| **Rapid Drop-offs & Thin Drop hazards** | Monocular distance estimation relies on vertical object height geometry. Thin wires, tree branches at eye level, and subtle downward steps cannot be guaranteed. | Experimental step detection should be used with extreme caution. |
| **Fast-Moving Vehicles** | A vehicle traveling at high speeds (> 50 km/h) covers 14 meters per second. | While TEVISH boosts vehicle priority, human reaction time plus latency means audio warnings cannot substitute for pedestrian street-crossing assistance. |
| **Camera Angle & Occlusion** | In pocket mode, the camera lens may become partially occluded by fabric or angled toward the ground/sky. | OrientationModule alerts users when the angle is suboptimal. |

---

## 3. Hardware Dependency Boundaries

- **Offline Speech Voices**: High-quality offline TTS depends on the Android device having installed local voice data (e.g. Google Speech Services offline packages). If offline voice data is absent, system speech synthesis latency may increase.
- **Hardware Acceleration**: Devices lacking NNAPI drivers or modern Vulkan/OpenGL ES 3.1 support will fall back to CPU execution, which may limit detection frequency to ~6–8 FPS.
