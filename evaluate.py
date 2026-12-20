"""Evaluate the trained YOLOv8 model on validation and test splits and save metrics.json."""

from __future__ import annotations

import argparse
import json
import os
from datetime import datetime, timezone
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent
os.environ.setdefault("YOLO_CONFIG_DIR", str(BASE_DIR / ".ultralytics"))

import yaml  # noqa: E402
from ultralytics import YOLO  # noqa: E402

DATASET_DIR = BASE_DIR / "Indian Currency detection.v1i.yolov8"
MODELS_DIR = BASE_DIR / "models"


def _count_split(split: str) -> dict:
    img_dir = DATASET_DIR / split / "images"
    lbl_dir = DATASET_DIR / split / "labels"
    imgs = [p for p in img_dir.iterdir() if p.suffix.lower() in {".jpg", ".jpeg", ".png", ".webp"}]
    unique = {p.name.split(".rf.")[0] for p in imgs}
    return {
        "images": len(imgs),
        "labels": len(list(lbl_dir.glob("*.txt"))),
        "unique_sources": len(unique),
    }


def _extract_metrics(val_res, class_names: dict[int, str]) -> dict:
    box = val_res.box
    per_class = []
    for i, ap50 in enumerate(box.ap50.tolist()):
        ap = box.ap.tolist()[i] if i < len(box.ap) else 0.0
        p = box.p.tolist()[i] if i < len(box.p) else 0.0
        r = box.r.tolist()[i] if i < len(box.r) else 0.0
        name = class_names.get(int(box.ap_class_index[i]), str(i))
        per_class.append(
            {
                "class_name": name,
                "label": f"₹{name}",
                "precision": round(float(p), 4),
                "recall": round(float(r), 4),
                "mAP50": round(float(ap50), 4),
                "mAP50_95": round(float(ap), 4),
            }
        )
    per_class.sort(key=lambda d: int(d["class_name"]) if d["class_name"].isdigit() else 9999)

    return {
        "precision": round(float(box.mp), 4),
        "recall": round(float(box.mr), 4),
        "mAP50": round(float(box.map50), 4),
        "mAP50_95": round(float(box.map), 4),
        "per_class": per_class,
    }


def run_evaluation(
    model_path: Path,
    data_yaml: Path,
    imgsz: int = 320,
    device: str = "cpu",
) -> dict:
    if not model_path.is_file():
        raise FileNotFoundError(f"Model file not found: {model_path}")

    model = YOLO(str(model_path))
    class_names = {int(k): str(v) for k, v in model.names.items()}

    print(f"[Eval] Validating {model_path.name} on 'val' split (imgsz={imgsz})...")
    val_res = model.val(
        data=str(data_yaml),
        split="val",
        imgsz=imgsz,
        device=device,
        plots=False,
        verbose=False,
    )
    print(f"[Eval] Evaluating {model_path.name} on 'test' split (imgsz={imgsz})...")
    test_res = model.val(
        data=str(data_yaml),
        split="test",
        imgsz=imgsz,
        device=device,
        plots=True,
        project=str(BASE_DIR / "runs"),
        name="eval_test",
        exist_ok=True,
        verbose=False,
    )

    train_cfg = {}
    train_cfg_path = MODELS_DIR / "train_config.yaml"
    if train_cfg_path.is_file():
        with open(train_cfg_path, encoding="utf-8") as fh:
            train_cfg = yaml.safe_load(fh) or {}

    metrics = {
        "evaluated_at": datetime.now(timezone.utc).isoformat(),
        "model_path": str(model_path.name),
        "model_size_mb": round(model_path.stat().st_size / (1024 * 1024), 2),
        "imgsz": imgsz,
        "device": device,
        "classes": [f"₹{v}" for _, v in sorted(class_names.items(), key=lambda kv: int(kv[1]))],
        "train_config": train_cfg,
        "dataset": {
            "train": _count_split("train"),
            "valid": _count_split("valid"),
            "test": _count_split("test"),
        },
        "validation": _extract_metrics(val_res, class_names),
        "test": _extract_metrics(test_res, class_names),
    }

    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    out_path = MODELS_DIR / "metrics.json"
    with open(out_path, "w", encoding="utf-8") as fh:
        json.dump(metrics, fh, indent=2)

    print(
        f"[Eval] Val  -> P={metrics['validation']['precision']:.3f}, "
        f"R={metrics['validation']['recall']:.3f}, "
        f"mAP50={metrics['validation']['mAP50']:.3f}, "
        f"mAP50-95={metrics['validation']['mAP50_95']:.3f}"
    )
    print(
        f"[Eval] Test -> P={metrics['test']['precision']:.3f}, "
        f"R={metrics['test']['recall']:.3f}, "
        f"mAP50={metrics['test']['mAP50']:.3f}, "
        f"mAP50-95={metrics['test']['mAP50_95']:.3f}"
    )
    print(f"[Eval] Saved metrics to {out_path}")
    return metrics


def main() -> None:
    parser = argparse.ArgumentParser(description="Evaluate trained YOLOv8 currency model")
    parser.add_argument("--model", default=str(MODELS_DIR / "best.pt"))
    parser.add_argument("--data", default=str(BASE_DIR / "dataset.yaml"))
    parser.add_argument("--imgsz", type=int, default=320)
    parser.add_argument("--device", default="cpu")
    args = parser.parse_args()

    run_evaluation(
        model_path=Path(args.model),
        data_yaml=Path(args.data),
        imgsz=args.imgsz,
        device=args.device,
    )


if __name__ == "__main__":
    main()
