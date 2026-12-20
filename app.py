"""Flask web application for AI-Based Indian Currency Detection with Voice Assistance."""

from __future__ import annotations

import base64
import json
import os
import threading
import time
from pathlib import Path
from typing import Any

import cv2
import numpy as np
from flask import Flask, Response, jsonify, render_template, request, send_from_directory

BASE_DIR = Path(__file__).resolve().parent
os.environ.setdefault("YOLO_CONFIG_DIR", str(BASE_DIR / ".ultralytics"))

from detector import CurrencyDetector  # noqa: E402
from tts import SpeechManager  # noqa: E402

DATASET_DIR = BASE_DIR / "Indian Currency detection.v1i.yolov8"
TEST_IMAGES_DIR = DATASET_DIR / "test" / "images"
TEST_LABELS_DIR = DATASET_DIR / "test" / "labels"
MODELS_DIR = BASE_DIR / "models"
EVAL_ASSETS_DIR = BASE_DIR / "static" / "eval"
CLASS_NAMES = {0: "10", 1: "100", 2: "20", 3: "200", 4: "50", 5: "500"}
ALLOWED_IMAGE_EXTS = {".jpg", ".jpeg", ".png", ".bmp", ".webp"}

app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = 15 * 1024 * 1024  # 15 MB upload limit

detector = CurrencyDetector()
speech = SpeechManager()


class LocalCameraStream:
    """Optional server-side OpenCV webcam stream (cv2.VideoCapture)."""

    def __init__(self) -> None:
        self._lock = threading.Lock()
        self._cap: cv2.VideoCapture | None = None
        self._running = False
        self._latest_result: dict[str, Any] | None = None
        self._error: str | None = None

    def _open_camera(self, index: int = 0) -> bool:
        with self._lock:
            if self._cap is not None and self._cap.isOpened():
                return True
            cap = cv2.VideoCapture(index, cv2.CAP_DSHOW) if os.name == "nt" else cv2.VideoCapture(index)
            if not cap.isOpened():
                cap.release()
                # Fallback without CAP_DSHOW
                cap = cv2.VideoCapture(index)
            if not cap.isOpened():
                self._error = f"Could not open local camera (device index {index})."
                return False
            self._cap = cap
            self._running = True
            self._error = None
            return True

    def stop(self) -> None:
        with self._lock:
            self._running = False
            if self._cap is not None:
                try:
                    self._cap.release()
                except Exception:
                    pass
                self._cap = None

    @property
    def is_running(self) -> bool:
        with self._lock:
            return bool(self._running and self._cap is not None and self._cap.isOpened())

    def get_latest(self) -> dict[str, Any] | None:
        with self._lock:
            return dict(self._latest_result) if self._latest_result else None

    def get_error(self) -> str | None:
        with self._lock:
            return self._error

    def generate_mjpeg(self, conf: float = 0.55, uncertain: float = 0.30, index: int = 0):
        if not self._open_camera(index):
            return
        try:
            while self.is_running:
                with self._lock:
                    cap = self._cap
                    if cap is None:
                        break
                    ok, frame = cap.read()
                if not ok or frame is None:
                    time.sleep(0.05)
                    continue

                if detector.is_ready:
                    result = detector.predict(
                        frame,
                        conf_threshold=conf,
                        uncertain_threshold=uncertain,
                        include_annotated=False,
                    )
                    annotated = detector.draw_annotations(
                        frame, result["detections"], result["uncertain_detections"]
                    )
                    with self._lock:
                        result["updated_at"] = time.time()
                        self._latest_result = result
                else:
                    annotated = frame

                encoded_ok, buf = cv2.imencode(".jpg", annotated, [int(cv2.IMWRITE_JPEG_QUALITY), 80])
                if not encoded_ok:
                    continue
                yield (
                    b"--frame\r\n"
                    b"Content-Type: image/jpeg\r\n\r\n" + buf.tobytes() + b"\r\n"
                )
        finally:
            self.stop()


camera_stream = LocalCameraStream()


def _parse_thresholds(source: dict[str, Any]) -> tuple[float, float]:
    try:
        conf = float(source.get("conf", 0.55))
    except (TypeError, ValueError):
        conf = 0.55
    try:
        uncertain = float(source.get("uncertain", 0.30))
    except (TypeError, ValueError):
        uncertain = 0.30
    conf = max(0.20, min(0.95, conf))
    uncertain = max(0.10, min(conf - 0.05, uncertain))
    return conf, uncertain


def _decode_image_bytes(raw: bytes) -> np.ndarray | None:
    if not raw:
        return None
    arr = np.frombuffer(raw, dtype=np.uint8)
    if arr.size == 0:
        return None
    return cv2.imdecode(arr, cv2.IMREAD_COLOR)


def _decode_data_url(data_url: str) -> np.ndarray | None:
    if not data_url:
        return None
    if "," in data_url:
        _, b64_part = data_url.split(",", 1)
    else:
        b64_part = data_url
    try:
        raw = base64.b64decode(b64_part, validate=False)
    except Exception:
        return None
    return _decode_image_bytes(raw)


def _collect_test_samples() -> list[dict[str, Any]]:
    """Return 1 real sample image per denomination from the dataset's test split."""
    if not TEST_IMAGES_DIR.is_dir() or not TEST_LABELS_DIR.is_dir():
        return []
    chosen: dict[int, dict[str, Any]] = {}
    for img_path in sorted(TEST_IMAGES_DIR.iterdir()):
        if img_path.suffix.lower() not in ALLOWED_IMAGE_EXTS:
            continue
        lbl_path = TEST_LABELS_DIR / f"{img_path.stem}.txt"
        if not lbl_path.is_file():
            continue
        lines = [ln.strip() for ln in lbl_path.read_text(encoding="utf-8").splitlines() if ln.strip()]
        if len(lines) != 1:
            continue
        parts = lines[0].split()
        if len(parts) != 5 or not parts[0].isdigit():
            continue
        cls_id = int(parts[0])
        name = CLASS_NAMES.get(cls_id)
        if not name or not name.isdigit():
            continue
        denom = int(name)
        if denom not in chosen:
            chosen[denom] = {
                "filename": img_path.name,
                "denomination": denom,
                "label": f"₹{denom}",
                "url": f"/api/samples/{img_path.name}",
            }
        if len(chosen) == len(CLASS_NAMES):
            break
    return [chosen[k] for k in sorted(chosen.keys())]


@app.errorhandler(413)
def handle_large_file(_err):
    return jsonify({"error": "File is too large. Maximum allowed upload size is 15 MB."}), 413


@app.route("/")
def index():
    return render_template("index.html")


@app.route("/api/status")
def api_status():
    return jsonify(
        {
            "model": detector.get_status(),
            "tts": speech.get_status(),
            "camera": {
                "local_stream_active": camera_stream.is_running,
                "error": camera_stream.get_error(),
            },
            "samples_available": len(_collect_test_samples()),
        }
    )


@app.route("/api/model/reload", methods=["POST"])
def api_model_reload():
    global detector
    detector = CurrencyDetector()
    status = detector.get_status()
    return jsonify(status), (200 if status["ready"] else 503)


@app.route("/api/metrics")
def api_metrics():
    metrics_path = MODELS_DIR / "metrics.json"
    if not metrics_path.is_file():
        return jsonify({"available": False, "message": "Metrics not found yet. Run evaluate.py."}), 404
    data = json.loads(metrics_path.read_text(encoding="utf-8"))
    charts = []
    for filename, title in (
        ("results.png", "Training Curves"),
        ("confusion_matrix_normalized.png", "Normalized Confusion Matrix"),
        ("confusion_matrix.png", "Confusion Matrix"),
    ):
        if (EVAL_ASSETS_DIR / filename).is_file():
            charts.append({"title": title, "url": f"/static/eval/{filename}"})
    data["available"] = True
    data["charts"] = charts
    return jsonify(data)


@app.route("/api/samples")
def api_samples():
    return jsonify({"samples": _collect_test_samples()})


@app.route("/api/samples/<path:filename>")
def api_sample_file(filename: str):
    safe_name = Path(filename).name
    target = TEST_IMAGES_DIR / safe_name
    if not target.is_file() or target.suffix.lower() not in ALLOWED_IMAGE_EXTS:
        return jsonify({"error": "Sample image not found."}), 404
    return send_from_directory(TEST_IMAGES_DIR, safe_name)


@app.route("/api/detect/image", methods=["POST"])
def api_detect_image():
    if not detector.is_ready:
        return jsonify({"error": detector.load_error or "Model is not ready."}), 503

    frame: np.ndarray | None = None
    source_name = "upload"
    params: dict[str, Any] = {}

    if request.is_json:
        body = request.get_json(silent=True) or {}
        params = body
        sample_name = body.get("sample_filename")
        if sample_name:
            safe_name = Path(str(sample_name)).name
            target = TEST_IMAGES_DIR / safe_name
            if not target.is_file() or target.suffix.lower() not in ALLOWED_IMAGE_EXTS:
                return jsonify({"error": "Invalid sample image specified."}), 404
            frame = cv2.imread(str(target))
            source_name = f"test_sample:{safe_name}"
        elif body.get("image"):
            frame = _decode_data_url(str(body["image"]))
            source_name = "snapshot"
        else:
            return jsonify({"error": "Provide an image file, base64 image, or sample_filename."}), 400
    else:
        params = request.form.to_dict()
        file_obj = request.files.get("image")
        if file_obj is None or not file_obj.filename:
            return jsonify({"error": "No image file uploaded."}), 400
        ext = Path(file_obj.filename).suffix.lower()
        if ext and ext not in ALLOWED_IMAGE_EXTS:
            return jsonify({"error": f"Unsupported image format '{ext}'. Use JPG, PNG, BMP, or WEBP."}), 400
        raw = file_obj.read()
        frame = _decode_image_bytes(raw)
        source_name = Path(file_obj.filename).name

    if frame is None or frame.size == 0:
        return jsonify({"error": "Could not decode image. Please upload a valid image file."}), 400

    conf, uncertain = _parse_thresholds(params)
    try:
        result = detector.predict(
            frame,
            conf_threshold=conf,
            uncertain_threshold=uncertain,
            include_annotated=True,
        )
        result["source"] = source_name
        return jsonify(result)
    except Exception as exc:
        return jsonify({"error": f"Detection failed: {exc}"}), 500


@app.route("/api/detect/frame", methods=["POST"])
def api_detect_frame():
    if not detector.is_ready:
        return jsonify({"error": detector.load_error or "Model is not ready."}), 503

    include_annotated = False
    if request.is_json:
        body = request.get_json(silent=True) or {}
        frame = _decode_data_url(str(body.get("image", "")))
        conf, uncertain = _parse_thresholds(body)
        include_annotated = bool(body.get("include_annotated", False))
    else:
        file_obj = request.files.get("frame") or request.files.get("image")
        if file_obj is None:
            return jsonify({"error": "Missing frame payload."}), 400
        frame = _decode_image_bytes(file_obj.read())
        conf, uncertain = _parse_thresholds(request.form.to_dict())
        include_annotated = request.form.get("include_annotated", "false").lower() == "true"

    if frame is None or frame.size == 0:
        return jsonify({"error": "Invalid video frame."}), 400

    try:
        result = detector.predict(
            frame,
            conf_threshold=conf,
            uncertain_threshold=uncertain,
            include_annotated=include_annotated,
        )
        return jsonify(result)
    except Exception as exc:
        return jsonify({"error": f"Frame inference failed: {exc}"}), 500


@app.route("/video_feed")
def video_feed():
    if not detector.is_ready:
        return jsonify({"error": detector.load_error or "Model is not ready."}), 503
    conf, uncertain = _parse_thresholds(request.args.to_dict())
    try:
        cam_index = int(request.args.get("index", 0))
    except ValueError:
        cam_index = 0
    return Response(
        camera_stream.generate_mjpeg(conf=conf, uncertain=uncertain, index=cam_index),
        mimetype="multipart/x-mixed-replace; boundary=frame",
    )


@app.route("/api/camera/latest")
def api_camera_latest():
    latest = camera_stream.get_latest()
    return jsonify(
        {
            "active": camera_stream.is_running,
            "error": camera_stream.get_error(),
            "result": latest,
        }
    )


@app.route("/api/camera/stop", methods=["POST"])
def api_camera_stop():
    camera_stream.stop()
    return jsonify({"ok": True, "active": False})


@app.route("/api/speak", methods=["POST"])
def api_speak():
    body = request.get_json(silent=True) or {}
    text = str(body.get("text", "")).strip()
    try:
        rate = int(body.get("rate", speech.default_rate))
    except (TypeError, ValueError):
        rate = speech.default_rate
    try:
        cooldown_s = float(body.get("cooldown", 0.0))
    except (TypeError, ValueError):
        cooldown_s = 0.0

    resp = speech.speak(text=text, rate=rate, cooldown_s=cooldown_s)
    status_code = 200 if resp.get("ok") else 503
    return jsonify(resp), status_code


if __name__ == "__main__":
    host = os.environ.get("HOST", "127.0.0.1")
    port = int(os.environ.get("PORT", 5000))
    print(f"[Server] Model ready: {detector.is_ready} ({detector.model_path})")
    print(f"[Server] Server TTS available: {speech.available}")
    print(f"[Server] Starting at http://{host}:{port}")
    app.run(host=host, port=port, debug=False, threaded=True)
