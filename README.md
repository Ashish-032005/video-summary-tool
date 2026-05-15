# Smart Video Summarization

An AI-powered Android application for intelligent video / frame summarization using
on-device face recognition, a remote Vision-Language Model for scene captioning,
an LLM for daily summarization, and MQTT for distribution.

Built with **Kotlin + Jetpack Compose + MVVM + Clean Architecture + Hilt +
Coroutines + ObjectBox + CameraX + TensorFlow Lite + Eclipse Paho MQTT**.

---

## Features

- **Three input sources**
  - Gallery upload
  - Live camera frames (CameraX with `STRATEGY_KEEP_ONLY_LATEST`)
  - MQTT-subscribed frames (raw bytes or base64)
- **Face recognition pipeline**
  - ML Kit fast face detection
  - 512-D FaceNet TFLite embeddings (L2-normalised)
  - Cosine-similarity matching against ObjectBox-stored embeddings
  - Threshold-based recognition (configurable in `AppConstants`)
- **Unknown face flow** — dialog → name input → embedding stored in ObjectBox
- **Annotation** — bounding boxes + person names rendered onto the frame
- **Frame filtering for video** — perceptual hash + RGB histogram + time gating
- **VLM captioning** — sends annotated image to Ollama `/api/generate` (e.g. `llava`)
- **Caption log** — each caption appended to `captions.txt`
- **Daily summary** — concatenated captions → LLM → 4-5 bullets → MQTT publish
- **Timeout handling** — 60-second per-frame cap with RETRY / SKIP dialog
- **Skipped section** — compact list of skipped frames + reasons
- **MQTT manager** — Eclipse Paho v3 with auto-reconnect, capped exponential backoff

---

## Setup

### 1. Drop the FaceNet model

Place a 512-D FaceNet TFLite file at:

```
app/src/main/assets/facenet_512.tflite
```

You can use the model from
<https://github.com/shubham0204/OnDevice-Face-Recognition-Android>
or any equivalent FaceNet-512 model (input 160×160 RGB, output 512-D float).

If your model dimensions or input size differ, adjust:

- `AppConstants.FACE_EMBEDDING_DIM`
- `AppConstants.FACE_INPUT_SIZE`
- `AppConstants.FACE_MODEL_FILE`

### 2. Fill in the MQTT placeholders

Open `utils/AppConstants.kt` and set:

```kotlin
const val MQTT_BROKER_HOST: String = "192.168.1.100"   // your broker
const val MQTT_BROKER_PORT: Int    = 1883
const val MQTT_TOPIC_FRAMES_IN: String  = "smartvideo/frames"
const val MQTT_TOPIC_SUMMARY_OUT: String = "smartvideo/summary"
```

Optional: `MQTT_USERNAME` / `MQTT_PASSWORD`.

### 3. VLM / LLM server

The app talks to an Ollama-compatible server:

```
http://127.0.0.1:11434/api/generate
```

For a phone to reach Ollama, change `VLM_BASE_URL` in `AppConstants.kt` to the
host machine's LAN IP, e.g. `http://192.168.1.20:11434/`, and start Ollama with:

```bash
OLLAMA_HOST=0.0.0.0 ollama serve
ollama pull llava
ollama pull llama3
```

### 4. Build

Requires:

- Android Studio Hedgehog (or newer)
- JDK 17
- Gradle 8.4
- Android SDK 34, min SDK 24

```bash
./gradlew :app:assembleDebug
```

Install:

```bash
./gradlew :app:installDebug
```

---

## Architecture

```
app/src/main/java/com/smartvideo/summarization/
├── SmartVideoApp.kt                  # @HiltAndroidApp, ObjectBox init
├── data/
│   ├── mqtt/MqttManager.kt           # Paho v3 + auto-reconnect
│   ├── remote/
│   │   ├── api/GenerationApi.kt      # Retrofit interface
│   │   └── dto/GenerateDtos.kt       # Ollama request/response
│   └── repository/                   # Person / Frame / Summary repos
├── database/
│   ├── ObjectBox.kt
│   ├── dao/                          # PersonDao / FrameDao / SummaryDao
│   └── entity/                       # @Entity classes
├── di/                               # Hilt modules
│   ├── NetworkModule.kt
│   └── DatabaseModule.kt
├── domain/
│   ├── model/                        # Pure domain models
│   └── usecase/
│       ├── ProcessFrameUseCase.kt    # detect → recognize → annotate → caption
│       ├── FrameQueueManager.kt      # queue + timeout + retry/skip
│       ├── GenerateSummaryUseCase.kt # captions → LLM → MQTT
│       ├── DecodeMqttFrameUseCase.kt # bytes/base64 → Bitmap
│       └── RegisterPersonUseCase.kt
├── ml/
│   ├── facedetection/FaceDetector.kt
│   ├── facerecognition/
│   │   ├── FaceEmbeddingGenerator.kt # TFLite FaceNet 512
│   │   ├── FaceRecognizer.kt         # cosine similarity matching
│   │   └── FaceAnnotator.kt          # boxes + names
│   └── framefilter/FrameFilter.kt    # perceptual hash + histogram
├── vlm/VlmService.kt
├── presentation/
│   ├── MainActivity.kt
│   ├── viewmodel/MainViewModel.kt
│   ├── state/UiStates.kt
│   └── ui/
│       ├── theme/Theme.kt
│       ├── components/               # MqttStatusIndicator, FrameRow, UnknownFaceDialog
│       └── screens/                  # HomeScreen, CameraScreen, FaceDbScreen
└── utils/                            # AppConstants, BitmapUtils, FileUtils, Base64Utils,
                                      # RetryPolicy, CameraController
```

### Threading model

| Layer                 | Dispatcher           |
|-----------------------|----------------------|
| Network (Retrofit)    | `Dispatchers.IO`     |
| MQTT (Paho blocking)  | `Dispatchers.IO`     |
| ObjectBox writes      | `Dispatchers.IO`     |
| Face detect / embed   | `Dispatchers.Default`|
| Bitmap encode/decode  | `Dispatchers.IO`     |
| UI                    | `Dispatchers.Main`   |
| Queue worker          | `Dispatchers.Default`|

The queue is application-scoped via `@Singleton` on `FrameQueueManager` and a
`SupervisorJob`, so it survives configuration changes.

---

## UI

### Home (`HomeScreen`)
- Top: three buttons — Upload Image / Capture Video / Manage Face Database
- MQTT status indicator (green = connected, red = disconnected, amber = (re)connecting)
- Counters card — Received | Processed
- "Processed X / Y" line
- Scrollable frame list — thumbnail + caption / `Processing...` / `Skipped`
- "Generate Daily Summary" button → 4-5 bullets, also published to MQTT
- Compact "Skipped" section at the bottom

### Camera (`CameraScreen`)
- Live preview, frames pushed straight into the queue with the difference filter enabled.

### Face DB (`FaceDbScreen`)
- All registered names. Tap the **×** to delete a person (removes the row and the embedding).

### Dialogs
- **Unknown face**: "Unknown face detected. Register this person?" → Yes/No → name input.
- **Timeout** (>1 min): "This image is taking too long." → Retry / Skip.

---

## Error handling

| Failure                              | Behaviour                                                       |
|--------------------------------------|-----------------------------------------------------------------|
| Malformed MQTT payload               | Logged and dropped (`DecodeMqttFrameUseCase` returns `null`).   |
| VLM endpoint unreachable / slow      | 60-second timeout → user prompt → retry or skip.                |
| Empty / blank caption                | Stored as `(no caption returned)`.                              |
| Camera permission denied             | Camera screen blank; user can re-enter to re-prompt.            |
| MQTT broker unreachable              | Status flips to ERROR / RECONNECTING; backoff retries.          |
| Bitmap decode fails                  | `BitmapUtils.decodeSafely` returns `null`, frame dropped.       |
| ObjectBox write fails                | Logged; pipeline continues with the next frame.                 |
| Hard pipeline crash on a frame       | Surfaces as a Skipped item with `Failed: <message>`.            |

---

## Tuning

All knobs live in `utils/AppConstants.kt`:

```kotlin
FACE_RECOGNITION_THRESHOLD = 0.55f     // cosine similarity floor
FRAME_DIFF_THRESHOLD       = 0.35      // higher = more aggressive filtering
MIN_FRAME_INTERVAL_MS      = 700L      // throttle for camera feed
CAPTION_TIMEOUT_MS         = 60_000L   // 1 minute
PROCESSING_QUEUE_CAPACITY  = 64
```

---

## Notes

- ObjectBox generates `MyObjectBox` after the first build — until then the IDE
  may flag `database.entity.MyObjectBox` as unresolved. Just run a Gradle sync /
  build and it'll appear.
- The Paho service is declared in the manifest only because some older Paho
  Android clients depend on its presence; the current `MqttManager`
  uses the plain v3 client directly with its own coroutine scope, so no
  background service is needed.
- For production deployment, replace `usesCleartextTraffic="true"` and use HTTPS
  / TLS for both VLM and MQTT (Paho `ssl://` URI + appropriate keystore).

---

## License

MIT (provided for educational purposes; FaceNet weights and Ollama models follow
their own respective licenses).
