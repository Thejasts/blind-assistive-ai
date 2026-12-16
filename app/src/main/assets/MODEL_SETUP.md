# EfficientDet-Lite0 Model Setup

This directory should contain the TFLite object detection model.

## Required File

Place the following file in `app/src/main/assets/`:

```
efficientdet_lite0.tflite
```

## How to Obtain

### Option 1: TensorFlow Hub (Recommended)
Download from TensorFlow's model zoo:
```
https://tfhub.dev/tensorflow/lite-model/efficientdet/lite0/detection/metadata/1
```

### Option 2: TFLite Model Maker
Train a custom model using Google Colab:
```python
from tflite_model_maker import object_detector

spec = object_detector.EfficientDetLite0Spec()
model = object_detector.create(train_data, model_spec=spec)
model.export(export_dir='.')
```

### Option 3: From TFLite Examples
Clone the TFLite Android examples repository and copy the model:
```bash
git clone https://github.com/tensorflow/examples.git
# Find the model in the object detection example
```

## Model Details
- **Architecture**: EfficientDet-Lite0
- **Size**: ~4.4 MB
- **Classes**: 90 COCO classes
- **Input**: 320×320 RGB
- **Output**: Bounding boxes, labels, confidence scores
