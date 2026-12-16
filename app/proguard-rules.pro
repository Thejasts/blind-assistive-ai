# TEVISH ProGuard Rules

# TensorFlow Lite
-keep class org.tensorflow.** { *; }
-dontwarn org.tensorflow.**

# CameraX
-keep class androidx.camera.** { *; }

# Keep Detection data classes
-keep class com.tevish.detection.Detection { *; }
-keep class com.tevish.detection.Direction { *; }
-keep class com.tevish.distance.DistanceBucket { *; }

# ViewBinding & DataBinding
-keep class com.tevish.databinding.** { *; }
-keep class androidx.viewbinding.** { *; }
-dontwarn com.tevish.databinding.**

# ML Kit
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
