# TEVISH — Privacy Architecture & Security Principles

## 1. Zero Cloud / 100% Offline Policy

TEVISH is architected under the uncompromising principle that **assistive vision must never compromise personal privacy or safety**:

1. **Zero External API Calls**: The application executes all computer vision, optical character recognition, distance estimation, text-to-speech synthesis, and sensor processing locally on the user's mobile device.
2. **No Data Collection or Analytics**: There are no telemetry frameworks, Google Analytics, Firebase Crashlytics, or hidden tracking SDKs embedded in the project.
3. **No Image or Audio Storage**: Video frames received from CameraX are processed exclusively in volatile system RAM and discarded immediately. No photos, videos, or recorded speech are ever saved to device storage or sent off-device.

---

## 2. Permissions Transparency

TEVISH requests only the bare minimum permissions necessary to assist the user:

| Permission | Technical Requirement | Plain-Language Rationale for Users |
| :--- | :--- | :--- |
| `android.permission.CAMERA` | Ingests real-time video feed for on-device object detection | Used exclusively to detect nearby physical obstacles and read text. Frames are never stored or transmitted. |
| `android.permission.SEND_SMS` | Dispatches emergency text message during SOS | Used only when the user explicitly triggers an Emergency SOS via a two-finger long-press. |
| `android.permission.ACCESS_FINE_LOCATION` | Attaches latitude and longitude to emergency SMS | Optional coordinate data appended to SOS messages so caregivers can locate the user in distress. |
| `android.permission.VIBRATE` | Drives directional and proximity haptic pulses | Communicates obstacle distance and warnings silently through tactile touch. |
| `android.permission.FOREGROUND_SERVICE` | Maintains audio and haptic perception when screen is off | Ensures continuous navigation assistance while the device is in the user's shirt pocket. |

---

## 3. Biometrics & Ethical AI Safeguards

- **Face Recognition**: Any optional facial recognition capability is strictly opt-in and restricted to known family members/caregivers. Raw facial photographs are never stored; only one-way mathematical feature vectors are kept in private app-specific encrypted storage.
- **Fail Loud, Not Silent**: If a critical safety component (such as the camera, offline TTS, or SMS) fails, TEVISH speaks an explicit audio alert immediately rather than silently failing.
