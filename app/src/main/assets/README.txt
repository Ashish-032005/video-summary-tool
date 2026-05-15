Place your FaceNet TFLite model here.

Required file:
    facenet_512.tflite

Specs assumed by the app (configurable in utils/AppConstants.kt):
  - Input  : 160 x 160 RGB, float32, normalised as (pixel - 127.5) / 128
  - Output : 512-D float vector

Reference source:
  https://github.com/shubham0204/OnDevice-Face-Recognition-Android
