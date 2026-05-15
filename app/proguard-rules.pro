# --- Kotlinx Serialization ---
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class com.smartvideo.summarization.data.remote.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Retrofit / OkHttp ---
-keepattributes Signature, Exceptions
-keep,allowobfuscation interface retrofit2.Call
-keep,allowobfuscation,allowshrinking interface retrofit2.Response

# --- ObjectBox ---
-keep class io.objectbox.** { *; }
-keep class **$$ObjectBoxBox { *; }
-keep @io.objectbox.annotation.Entity class * { *; }

# --- TensorFlow Lite ---
-keep class org.tensorflow.lite.** { *; }
-keep class org.tensorflow.lite.gpu.** { *; }

# --- ML Kit ---
-keep class com.google.mlkit.** { *; }

# --- Eclipse Paho ---
-keep class org.eclipse.paho.** { *; }

# --- Hilt ---
-keep class dagger.hilt.** { *; }
-keep class * extends androidx.lifecycle.ViewModel { *; }

# --- App ---
-keep class com.smartvideo.summarization.** { *; }
