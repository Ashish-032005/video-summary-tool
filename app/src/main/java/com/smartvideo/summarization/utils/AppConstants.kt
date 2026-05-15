package com.smartvideo.summarization.utils

/**
 * Application-wide constants.
 *
 * MQTT broker connection and topic strings are kept here as empty placeholders.
 * Fill them before deploying.
 */
object AppConstants {

    // ─── MQTT (PLACEHOLDERS — TO BE FILLED) ───────────────────────────────────
    const val MQTT_BROKER_HOST: String = ""        // e.g. "192.168.1.100"
    const val MQTT_BROKER_PORT: Int = 1883
    const val MQTT_PROTOCOL: String = "tcp"        // "tcp" or "ssl"
    const val MQTT_CLIENT_ID_PREFIX: String = "SmartVideoSummarizationClient_"
    const val MQTT_USERNAME: String = ""
    const val MQTT_PASSWORD: String = ""

    /** Topic that publishes raw frames (base64 or byte payloads) to this app. */
    const val MQTT_TOPIC_FRAMES_IN: String = ""    // <-- placeholder

    /** Topic this app publishes generated summaries to. */
    const val MQTT_TOPIC_SUMMARY_OUT: String = ""  // <-- placeholder

    const val MQTT_QOS: Int = 1
    const val MQTT_KEEPALIVE_SECONDS: Int = 30
    const val MQTT_RECONNECT_DELAY_MS: Long = 3000L
    const val MQTT_MAX_RECONNECT_DELAY_MS: Long = 30_000L

    // ─── VLM / LLM ENDPOINTS ──────────────────────────────────────────────────
    const val VLM_BASE_URL: String = "http://127.0.0.1:11434/"
    const val VLM_ENDPOINT_GENERATE: String = "api/generate"
    /** Model names — change to whatever you have pulled on Ollama. */
    const val VLM_MODEL_NAME: String = "llava"
    const val LLM_MODEL_NAME: String = "llama3"

    // ─── FACE RECOGNITION ─────────────────────────────────────────────────────
    const val FACE_EMBEDDING_DIM: Int = 512
    const val FACE_INPUT_SIZE: Int = 160                 // FaceNet 160x160
    const val FACE_RECOGNITION_THRESHOLD: Float = 0.55f  // cosine similarity floor
    const val FACE_MODEL_FILE: String = "facenet_512.tflite"

    // ─── FRAME FILTER ─────────────────────────────────────────────────────────
    const val FRAME_DIFF_THRESHOLD: Double = 0.35    // higher = more aggressive filtering
    const val FRAME_HASH_SIZE: Int = 16              // 16x16 perceptual hash
    const val MIN_FRAME_INTERVAL_MS: Long = 700L     // gate by time too

    // ─── PIPELINE ─────────────────────────────────────────────────────────────
    const val CAPTION_TIMEOUT_MS: Long = 60_000L     // 1 minute
    const val CAPTION_RETRY_TIMEOUT_MS: Long = 60_000L
    const val PROCESSING_QUEUE_CAPACITY: Int = 64

    // ─── FILES ────────────────────────────────────────────────────────────────
    const val CAPTIONS_FILE: String = "captions.txt"
    const val FRAMES_DIR: String = "frames"
}
