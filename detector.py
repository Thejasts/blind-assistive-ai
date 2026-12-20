"""Real YOLOv8 inference wrapper with OpenCV annotation and uncertainty handling."""

from __future__ import annotations

import base64
import json
import os
import threading
import time
from collections import Counter
from pathlib import Path
from typing import Any

import cv2
import numpy as np

BASE_DIR = Path(__file__).resolve().parent
os.environ.setdefault("YOLO_CONFIG_DIR", str(BASE_DIR / ".ultralytics"))

from ultralytics import YOLO  # noqa: E402

# Color palette (BGR for OpenCV drawing) per denomination
NOTE_COLORS_BGR = {
    10: (56, 118, 178),     # Chocolate brown
    20: (82, 184, 152),     # Greenish yellow
    50: (218, 175, 58),     # Fluorescent blue-cyan
    100: (190, 125, 165),   # Lavender
    200: (48, 138, 240),    # Bright orange
    500: (118, 168, 112),   # Stone green
}
UNCERTAIN_COLOR_BGR = (0, 165, 255)  # Amber/orange


def _compute_iou(box_a: list[float], box_b: list[float]) -> float:
    ax1, ay1, ax2, ay2 = box_a
    bx1, by1, bx2, by2 = box_b
    ix1, iy1 = max(ax1, bx1), max(ay1, by1)
    ix2, iy2 = min(ax2, bx2), min(ay2, by2)
    inter = max(0.0, ix2 - ix1) * max(0.0, iy2 - iy1)
    if inter <= 0.0:
        return 0.0
    area_a = max(0.0, ax2 - ax1) * max(0.0, ay2 - ay1)
    area_b = max(0.0, bx2 - bx1) * max(0.0, by2 - by1)
    denom = area_a + area_b - inter
    return inter / denom if denom > 0 else 0.0


def analyze_image_quality(frame_bgr: np.ndarray) -> dict[str, Any]:
    """Check brightness and sharpness to give helpful guidance on poor captures."""
    gray = cv2.cvtColor(frame_bgr, cv2.COLOR_BGR2GRAY)
    brightness = float(np.mean(gray))
    sharpness = float(cv2.Laplacian(gray, cv2.CV_64F).var())
    warnings: list[str] = []
    if brightness < 45:
        warnings.append("Image is very dark. Improve lighting for better accuracy.")
    elif brightness > 225:
        warnings.append("Image is overexposed. Reduce glare on the note.")
    if sharpness < 35:
        warnings.append("Image looks blurry. Hold the note steady.")
    return {
        "brightness": round(brightness, 1),
        "sharpness": round(sharpness, 1),
        "warnings": warnings,
    }


def format_announcement(
    confident_detections: list[dict[str, Any]],
    uncertain_count: int,
    quality_warnings: list[str] | None = None,
) -> str:
    """Build a natural, clear voice announcement for detected currency notes."""
    if confident_detections:
        counts = Counter(d["value"] for d in confident_detections)
        parts = []
        for value in sorted(counts.keys(), reverse=True):
            qty = counts[value]
            if len(confident_detections) == 1:
                return f"Detected {value} rupees."
            unit = "note" if qty == 1 else "notes"
            qty_word = "one" if qty == 1 else str(qty)
            parts.append(f"{qty_word} {value} rupee {unit}")
        total = sum(d["value"] for d in confident_detections)
        summary = ", ".join(parts[:-1]) + f" and {parts[-1]}" if len(parts) > 1 else parts[0]
        msg = f"Detected {summary}. Total {total} rupees."
        if uncertain_count > 0:
            msg += f" {uncertain_count} additional note could not be verified."
        return msg

    if uncertain_count > 0:
        if quality_warnings:
            return f"Uncertain detection. {quality_warnings[0]}"
        return "Uncertain detection. Please hold the currency note flat and steady."

    if quality_warnings:
        return quality_warnings[0]
    return "No Indian currency note detected."


class CurrencyDetector:
    """Loads the trained YOLOv8 model and performs thread-safe inference."""

    def __init__(self, model_path: Path | None = None, imgsz: int | None = None) -> None:
        self.models_dir = BASE_DIR / "models"
        self.model_path = Path(model_path) if model_path else self.models_dir / "best.pt"
        self._lock = threading.Lock()
        self.model: YOLO | None = None
        self.class_names: dict[int, str] = {}
        self.imgsz = imgsz or self._read_trained_imgsz() or 320
        self.device = "cpu"
        self.load_error: str | None = None
        self._load_model()

    def _read_trained_imgsz(self) -> int | None:
        metrics_path = self.models_dir / "metrics.json"
        if metrics_path.is_file():
            try:
                data = json.loads(metrics_path.read_text(encoding="utf-8"))
                return int(data.get("imgsz", 320))
            except Exception:
                return None
        return None

    def _load_model(self) -> None:
        if not self.model_path.is_file():
            self.load_error = (
                f"Trained model not found at {self.model_path}. Run python train.py first."
            )
            return
        try:
            self.model = YOLO(str(self.model_path))
            self.class_names = {int(k): str(v) for k, v in self.model.names.items()}
            # Warm up once on CPU so first real request is snappy
            dummy = np.zeros((self.imgsz, self.imgsz, 3), dtype=np.uint8)
            self.model.predict(dummy, imgsz=self.imgsz, conf=0.5, verbose=False, device=self.device)
            self.load_error = None
        except Exception as exc:
            self.model = None
            self.load_error = f"Failed to load model: {exc}"

    @property
    def is_ready(self) -> bool:
        return self.model is not None

    def get_status(self) -> dict[str, Any]:
        denominations = sorted(
            [int(v) for v in self.class_names.values() if v.isdigit()]
        )
        return {
            "ready": self.is_ready,
            "model_path": str(self.model_path.relative_to(BASE_DIR))
            if self.model_path.is_file()
            else str(self.model_path),
            "model_size_mb": round(self.model_path.stat().st_size / (1024 * 1024), 2)
            if self.model_path.is_file()
            else None,
            "imgsz": self.imgsz,
            "device": self.device,
            "classes": [f"₹{d}" for d in denominations],
            "denominations": denominations,
            "error": self.load_error,
        }

    def predict(
        self,
        frame_bgr: np.ndarray,
        conf_threshold: float = 0.55,
        uncertain_threshold: float = 0.30,
        iou_threshold: float = 0.50,
        include_annotated: bool = True,
    ) -> dict[str, Any]:
        """Run YOLOv8 inference on a BGR OpenCV image."""
        if not self.is_ready or self.model is None:
            raise RuntimeError(self.load_error or "Model is not loaded.")

        conf_threshold = float(max(0.15, min(0.95, conf_threshold)))
        uncertain_threshold = float(max(0.10, min(conf_threshold - 0.05, uncertain_threshold)))

        quality = analyze_image_quality(frame_bgr)
        h, w = frame_bgr.shape[:2]

        t0 = time.perf_counter()
        with self._lock:
            results = self.model.predict(
                source=frame_bgr,
                imgsz=self.imgsz,
                conf=uncertain_threshold,
                iou=iou_threshold,
                verbose=False,
                device=self.device,
            )
        latency_ms = round((time.perf_counter() - t0) * 1000, 1)

        raw_candidates: list[dict[str, Any]] = []
        boxes = results[0].boxes
        if boxes is not None and len(boxes) > 0:
            xyxy_list = boxes.xyxy.cpu().numpy().tolist()
            conf_list = boxes.conf.cpu().numpy().tolist()
            cls_list = boxes.cls.cpu().numpy().tolist()
            for xyxy, conf, cls_id in zip(xyxy_list, conf_list, cls_list):
                cls_name = self.class_names.get(int(cls_id), str(int(cls_id)))
                value = int(cls_name) if cls_name.isdigit() else 0
                raw_candidates.append(
                    {
                        "class_id": int(cls_id),
                        "class_name": cls_name,
                        "value": value,
                        "label": f"₹{cls_name}" if value else cls_name,
                        "confidence": round(float(conf), 4),
                        "bbox": [round(float(v), 1) for v in xyxy],
                        "bbox_norm": [
                            round(float(xyxy[0]) / w, 4),
                            round(float(xyxy[1]) / h, 4),
                            round(float(xyxy[2]) / w, 4),
                            round(float(xyxy[3]) / h, 4),
                        ],
                    }
                )

        # Detect conflicting overlapping classes (ambiguity guard)
        raw_candidates.sort(key=lambda d: d["confidence"], reverse=True)
        ambiguous_indices: set[int] = set()
        for i in range(len(raw_candidates)):
            for j in range(i + 1, len(raw_candidates)):
                if raw_candidates[i]["value"] == raw_candidates[j]["value"]:
                    continue
                if _compute_iou(raw_candidates[i]["bbox"], raw_candidates[j]["bbox"]) > 0.50:
                    conf_gap = raw_candidates[i]["confidence"] - raw_candidates[j]["confidence"]
                    if conf_gap < 0.15:
                        ambiguous_indices.add(i)
                        ambiguous_indices.add(j)

        confident: list[dict[str, Any]] = []
        uncertain: list[dict[str, Any]] = []
        for idx, det in enumerate(raw_candidates):
            is_ambiguous = idx in ambiguous_indices
            if det["confidence"] >= conf_threshold and not is_ambiguous:
                det["status"] = "confident"
                confident.append(det)
            else:
                det["status"] = "ambiguous" if is_ambiguous else "uncertain"
                det["reason"] = (
                    "Conflicting denominations overlap"
                    if is_ambiguous
                    else f"Confidence {round(det['confidence'] * 100)}% below threshold {round(conf_threshold * 100)}%"
                )
                uncertain.append(det)

        total_amount = sum(d["value"] for d in confident)
        breakdown = [
            {"value": val, "label": f"₹{val}", "count": qty, "subtotal": val * qty}
            for val, qty in sorted(Counter(d["value"] for d in confident).items(), reverse=True)
        ]

        if confident and uncertain:
            status = "partial"
            message = "Some notes were confidently detected; please verify uncertain regions."
        elif confident:
            status = "detected"
            message = "Currency detected successfully."
        elif uncertain:
            status = "uncertain"
            message = (
                "Uncertain prediction — hold the note flat, avoid glare, and improve lighting."
            )
        else:
            status = "none"
            message = (
                quality["warnings"][0]
                if quality["warnings"]
                else "No Indian currency note detected in the frame."
            )

        announcement = format_announcement(confident, len(uncertain), quality["warnings"])

        annotated_b64 = None
        if include_annotated:
            annotated = self.draw_annotations(frame_bgr, confident, uncertain)
            ok, buf = cv2.imencode(".jpg", annotated, [int(cv2.IMWRITE_JPEG_QUALITY), 86])
            if ok:
                annotated_b64 = "data:image/jpeg;base64," + base64.b64encode(buf.tobytes()).decode(
                    "ascii"
                )

        return {
            "status": status,
            "message": message,
            "announcement": announcement,
            "detections": confident,
            "uncertain_detections": uncertain,
            "breakdown": breakdown,
            "total_amount": total_amount,
            "total_label": f"₹{total_amount}",
            "note_count": len(confident),
            "latency_ms": latency_ms,
            "image_size": {"width": w, "height": h},
            "thresholds": {
                "conf": round(conf_threshold, 2),
                "uncertain": round(uncertain_threshold, 2),
            },
            "quality": quality,
            "annotated_image": annotated_b64,
        }

    def draw_annotations(
        self,
        frame_bgr: np.ndarray,
        confident: list[dict[str, Any]],
        uncertain: list[dict[str, Any]],
    ) -> np.ndarray:
        """Render clean OpenCV bounding boxes and labels onto a copy of the frame."""
        canvas = frame_bgr.copy()
        h, w = canvas.shape[:2]
        scale = max(0.55, min(1.0, w / 800.0))
        thickness = max(2, int(round(w / 280.0)))

        # Draw uncertain boxes first so confident boxes stand out cleanly on top
        for det in uncertain:
            x1, y1, x2, y2 = [int(round(v)) for v in det["bbox"]]
            cv2.rectangle(canvas, (x1, y1), (x2, y2), UNCERTAIN_COLOR_BGR, max(1, thickness - 1))
            label = f"? Rs.{det['class_name']} ({int(det['confidence'] * 100)}%)"
            self._draw_label(canvas, label, (x1, y1), UNCERTAIN_COLOR_BGR, scale, h)

        for det in confident:
            x1, y1, x2, y2 = [int(round(v)) for v in det["bbox"]]
            color = NOTE_COLORS_BGR.get(det["value"], (72, 199, 142))
            cv2.rectangle(canvas, (x1, y1), (x2, y2), color, thickness)
            label = f"Rs.{det['class_name']} ({int(det['confidence'] * 100)}%)"
            self._draw_label(canvas, label, (x1, y1), color, scale, h)

        return canvas

    @staticmethod
    def _draw_label(
        canvas: np.ndarray,
        text: str,
        origin: tuple[int, int],
        bg_color: tuple[int, int, int],
        scale: float,
        img_h: int,
    ) -> None:
        font = cv2.FONT_HERSHEY_SIMPLEX
        font_thick = 2 if scale >= 0.7 else 1
        (tw, th), baseline = cv2.getTextSize(text, font, scale, font_thick)
        x, y = origin
        pad_x, pad_y = 8, 6
        box_y1 = max(0, y - th - baseline - pad_y * 2)
        box_y2 = box_y1 + th + baseline + pad_y * 2
        if y < th + 14 and y + th + 20 < img_h:
            box_y1 = y
            box_y2 = y + th + baseline + pad_y * 2
        cv2.rectangle(canvas, (x, box_y1), (x + tw + pad_x * 2, box_y2), bg_color, -1)
        cv2.putText(
            canvas,
            text,
            (x + pad_x, box_y2 - baseline - pad_y),
            font,
            scale,
            (15, 20, 28),
            font_thick,
            cv2.LINE_AA,
        )
