"""YOLOv8 training script for the Indian Currency Detection dataset.

Supports two training modes:
  - unique (default): uses 1 image per original source photo (2,318 unique photos)
    plus YOLOv8 online augmentations. Ideal for fast, accurate CPU training.
  - full: uses all 6,954 Roboflow-augmented training images. Ideal when a GPU is available.

Usage:
  python train.py --epochs 15 --imgsz 320 --batch 16 --mode unique
  python train.py --epochs 40 --imgsz 640 --batch 16 --mode full --device 0
"""

from __future__ import annotations

import argparse
import os
import shutil
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent
os.environ.setdefault("YOLO_CONFIG_DIR", str(BASE_DIR / ".ultralytics"))

import yaml  # noqa: E402
from ultralytics import YOLO  # noqa: E402

DATASET_DIR = BASE_DIR / "Indian Currency detection.v1i.yolov8"
MODELS_DIR = BASE_DIR / "models"
EVAL_ASSETS_DIR = BASE_DIR / "static" / "eval"
CLASS_NAMES = {0: "10", 1: "100", 2: "20", 3: "200", 4: "50", 5: "500"}
IMAGE_EXTS = {".jpg", ".jpeg", ".png", ".bmp", ".webp"}


def verify_dataset(dataset_dir: Path) -> dict:
    """Verify train, valid, and test folders exist and count images/labels."""
    if not dataset_dir.is_dir():
        raise FileNotFoundError(f"Dataset directory not found: {dataset_dir}")

    yaml_path = dataset_dir / "data.yaml"
    if not yaml_path.is_file():
        raise FileNotFoundError(f"data.yaml not found at: {yaml_path}")

    stats = {}
    for split in ("train", "valid", "test"):
        img_dir = dataset_dir / split / "images"
        lbl_dir = dataset_dir / split / "labels"
        if not img_dir.is_dir() or not lbl_dir.is_dir():
            raise FileNotFoundError(f"Missing split directory: {img_dir} or {lbl_dir}")

        imgs = [p for p in img_dir.iterdir() if p.suffix.lower() in IMAGE_EXTS]
        lbls = [p for p in lbl_dir.iterdir() if p.suffix.lower() == ".txt"]
        unique_sources = {p.name.split(".rf.")[0] for p in imgs}
        stats[split] = {
            "images": len(imgs),
            "labels": len(lbls),
            "unique_sources": len(unique_sources),
        }
        print(
            f"[Dataset] {split:5s}: {len(imgs):4d} images, "
            f"{len(lbls):4d} labels, {len(unique_sources):4d} unique sources"
        )
    return stats


def build_unique_yaml(dataset_dir: Path) -> Path:
    """Write train_unique.txt (1 image per unique source) and dataset_unique.yaml."""
    train_img_dir = dataset_dir / "train" / "images"
    seen: dict[str, Path] = {}
    for img_path in sorted(train_img_dir.iterdir()):
        if img_path.suffix.lower() not in IMAGE_EXTS:
            continue
        base_key = img_path.name.split(".rf.")[0]
        if base_key not in seen:
            seen[base_key] = img_path

    train_list_path = BASE_DIR / "train_unique.txt"
    with open(train_list_path, "w", encoding="utf-8") as fh:
        for img_path in seen.values():
            fh.write(f"{img_path.as_posix()}\n")

    cfg = {
        "train": train_list_path.as_posix(),
        "val": (dataset_dir / "valid" / "images").as_posix(),
        "test": (dataset_dir / "test" / "images").as_posix(),
        "nc": len(CLASS_NAMES),
        "names": CLASS_NAMES,
    }
    yaml_out = BASE_DIR / "dataset_unique.yaml"
    with open(yaml_out, "w", encoding="utf-8") as fh:
        yaml.safe_dump(cfg, fh, sort_keys=False)

    print(
        f"[Dataset] Built unique training list with {len(seen)} images -> {train_list_path.name}"
    )
    return yaml_out


def build_full_yaml(dataset_dir: Path) -> Path:
    """Write dataset.yaml with absolute paths pointing to the full dataset."""
    cfg = {
        "path": dataset_dir.as_posix(),
        "train": "train/images",
        "val": "valid/images",
        "test": "test/images",
        "nc": len(CLASS_NAMES),
        "names": CLASS_NAMES,
    }
    yaml_out = BASE_DIR / "dataset.yaml"
    with open(yaml_out, "w", encoding="utf-8") as fh:
        yaml.safe_dump(cfg, fh, sort_keys=False)
    return yaml_out


def copy_eval_assets(run_dir: Path) -> None:
    """Copy key training plots for display in the web UI."""
    EVAL_ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    for filename in ("results.png", "confusion_matrix.png", "confusion_matrix_normalized.png"):
        src = run_dir / filename
        if src.is_file():
            shutil.copy2(src, EVAL_ASSETS_DIR / filename)


def main() -> None:
    parser = argparse.ArgumentParser(description="Train YOLOv8 Indian Currency Detector")
    parser.add_argument("--model", default="yolov8n.pt", help="Pretrained base model")
    parser.add_argument("--mode", choices=("unique", "full"), default="unique")
    parser.add_argument("--epochs", type=int, default=12)
    parser.add_argument("--imgsz", type=int, default=320)
    parser.add_argument("--batch", type=int, default=16)
    parser.add_argument("--patience", type=int, default=6)
    parser.add_argument("--workers", type=int, default=0)
    parser.add_argument("--device", default="cpu")
    parser.add_argument("--name", default="indian_currency_yolov8n")
    parser.add_argument("--resume", action="store_true")
    parser.add_argument("--skip-eval", action="store_true")
    args = parser.parse_args()

    verify_dataset(DATASET_DIR)
    data_yaml = (
        build_unique_yaml(DATASET_DIR)
        if args.mode == "unique"
        else build_full_yaml(DATASET_DIR)
    )
    # Always ensure dataset.yaml exists for evaluation on full splits
    build_full_yaml(DATASET_DIR)

    MODELS_DIR.mkdir(parents=True, exist_ok=True)

    run_dir_default = BASE_DIR / "runs" / args.name
    last_ckpt = run_dir_default / "weights" / "last.pt"

    if args.resume:
        ckpt_path = Path(args.model) if args.model != "yolov8n.pt" else last_ckpt
        if not ckpt_path.is_file():
            raise FileNotFoundError(f"Cannot resume; checkpoint not found: {ckpt_path}")
        print(f"[Train] Resuming training from checkpoint: {ckpt_path}")
        yolo = YOLO(str(ckpt_path))
        results = yolo.train(resume=True)
    else:
        print(
            f"[Train] model={args.model} mode={args.mode} epochs={args.epochs} "
            f"imgsz={args.imgsz} batch={args.batch} device={args.device}"
        )
        yolo = YOLO(str(BASE_DIR / args.model) if (BASE_DIR / args.model).exists() else args.model)
        results = yolo.train(
            data=str(data_yaml),
            epochs=args.epochs,
            imgsz=args.imgsz,
            batch=args.batch,
            patience=args.patience,
            workers=args.workers,
            device=args.device,
            project=str(BASE_DIR / "runs"),
            name=args.name,
            exist_ok=True,
            pretrained=True,
            plots=True,
            verbose=True,
            seed=42,
            cache=False,
            close_mosaic=max(2, args.epochs // 4),
            # Moderate augmentations tuned for handheld currency notes
            degrees=12.0,
            translate=0.08,
            scale=0.35,
            fliplr=0.5,
            flipud=0.0,
            hsv_h=0.015,
            hsv_s=0.5,
            hsv_v=0.35,
        )

    run_dir = Path(results.save_dir)
    best_src = run_dir / "weights" / "best.pt"
    if not best_src.is_file():
        best_src = run_dir / "weights" / "last.pt"
    if not best_src.is_file():
        raise FileNotFoundError(f"No trained weights found under {run_dir / 'weights'}")

    best_dst = MODELS_DIR / "best.pt"
    shutil.copy2(best_src, best_dst)
    print(f"[Train] Saved best model to: {best_dst}")

    copy_eval_assets(run_dir)

    # Save training config metadata (prefer checkpoint args.yaml when resuming)
    run_args = {}
    run_args_path = run_dir / "args.yaml"
    if run_args_path.is_file():
        with open(run_args_path, encoding="utf-8") as fh:
            run_args = yaml.safe_load(fh) or {}

    actual_epochs = int(run_args.get("epochs", args.epochs))
    actual_imgsz = int(run_args.get("imgsz", args.imgsz))
    actual_batch = int(run_args.get("batch", args.batch))
    actual_device = str(run_args.get("device", args.device))

    train_meta = {
        "base_model": str(run_args.get("model", args.model)),
        "mode": args.mode,
        "epochs": actual_epochs,
        "imgsz": actual_imgsz,
        "batch": actual_batch,
        "device": actual_device,
        "run_dir": str(run_dir),
    }
    meta_path = MODELS_DIR / "train_config.yaml"
    with open(meta_path, "w", encoding="utf-8") as fh:
        yaml.safe_dump(train_meta, fh, sort_keys=False)

    if not args.skip_eval:
        import evaluate

        evaluate.run_evaluation(
            model_path=best_dst,
            data_yaml=BASE_DIR / "dataset.yaml",
            imgsz=actual_imgsz,
            device=actual_device,
        )


if __name__ == "__main__":
    main()
