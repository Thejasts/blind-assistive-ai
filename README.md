# AI-Based Indian Currency Detection System with Voice Assistance

A full-stack web application that detects Indian currency notes (**₹10, ₹20, ₹50, ₹100, ₹200, ₹500**) in real time using a custom-trained **YOLOv8** model, **OpenCV**, **Python Flask**, and **Text-to-Speech** voice assistance (supporting both browser Web Speech API and server-side `pyttsx3`).

## Project Structure

```text
currency detector/
├── Indian Currency detection.v1i.yolov8/   # Roboflow YOLOv8 dataset (train/valid/test)
├── models/
│   ├── best.pt                             # Best trained YOLOv8 weights
│   ├── metrics.json                        # Real validation & test metrics
│   └── train_config.yaml                   # Saved training parameters
├── static/
│   ├── css/style.css                       # Modern high-contrast UI styles
│   ├── js/app.js                           # Live camera, upload, overlays & voice logic
│   └── eval/                               # Training curves & confusion matrix
├── templates/
│   └── index.html                          # Main web interface
├── app.py                                  # Flask backend & OpenCV MJPEG camera API
├── detector.py                             # Thread-safe YOLOv8 wrapper & uncertainty guards
├── evaluate.py                             # Validation/test evaluation script
├── train.py                                # YOLOv8 training script (unique or full mode)
├── tts.py                                  # Background pyttsx3 speech worker
├── dataset.yaml                            # Full dataset config (absolute paths)
├── requirements.txt
└── README.md
```

## Dataset Summary

Located at `Indian Currency detection.v1i.yolov8/`:
- **Classes (`nc: 6`)**: `['10', '100', '20', '200', '50', '500']`
- **Train**: 6,954 images (2,318 unique source photos × 3 Roboflow augmentations), 6,954 labels
- **Valid**: 507 images (507 unique), 507 labels
- **Test**: 254 images (254 unique), 254 labels
- **Split overlap**: 0

## Setup & Installation

```powershell
pip install -r requirements.txt
```

## Training the Model

Fast CPU training on all 2,318 unique source photos (with YOLOv8 online augmentations):

```powershell
python train.py --mode unique --epochs 10 --imgsz 320 --batch 16
```

Full augmented dataset training (recommended when a CUDA GPU is available):

```powershell
python train.py --mode full --epochs 40 --imgsz 640 --batch 16 --device 0
```

## Evaluating the Model

```powershell
python evaluate.py --model models/best.pt --imgsz 320
```

## Running the Web App

```powershell
python app.py
```

Open **http://127.0.0.1:5000** in your browser.

## Features

- **Live Camera Detection**: Browser webcam (`getUserMedia`) processed frame-by-frame via OpenCV & YOLOv8, plus optional **Local OpenCV Camera Stream** (`/video_feed`).
- **Image Upload & Real Test Samples**: Drag & drop or browse any currency image, or test directly with real images from the dataset's `test/` split.
- **Voice Assistance**: Auto-announces detected denominations and totals with **Browser Speech Synthesis** or **Server `pyttsx3`**, configurable speed, cooldown, and mute controls.
- **Uncertainty & Quality Handling**: Dual confidence thresholds (`confident` vs `uncertain`), overlapping conflicting-class ambiguity check, multi-frame stability filter for live mode, and low-light/blur guidance.
- **Real Metrics Dashboard**: Displays actual YOLOv8 `mAP50`, `mAP50-95`, precision, recall, per-class metrics, training curves, and confusion matrix.
- **Keyboard Shortcuts**: `S` start/stop camera, `R` repeat last announcement, `M` mute/unmute voice, `Space` capture snapshot (when camera is active).Dataset

The dataset used for training and testing this Currency Detection model is available here:

Download Currency Detection Dataset:https://drive.google.com/file/d/125a2noWqfS1qfaWtG70TEhQamGErMbjD/view?usp=sharing

Instructions

Download the dataset ZIP file.

Extract the ZIP file.

Place the dataset in the required project directory.

Install the dependencies using pip install -r requirements.txt.

Run the application using the instructions above.
