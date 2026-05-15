package com.smartvideo.summarization.database

import android.content.Context
import com.smartvideo.summarization.database.entity.MyObjectBox
import io.objectbox.BoxStore
import timber.log.Timber

/**
 * Holds the singleton [BoxStore]. Must be initialized once at app start.
 *
 * NOTE: After the first compile the ObjectBox plugin will generate
 * `MyObjectBox` inside the same package as the entities — here
 * `com.smartvideo.summarization.database.entity`.
 */
object ObjectBox {

    @Volatile
    private var _boxStore: BoxStore? = null

    val boxStore: BoxStore
        get() = _boxStore ?: error("ObjectBox not initialized. Call ObjectBox.init(context) first.")

    fun init(context: Context) {
        if (_boxStore == null) {
            synchronized(this) {
                if (_boxStore == null) {
                    _boxStore = MyObjectBox.builder()
                        .androidContext(context.applicationContext)
                        .build()
                    Timber.i("ObjectBox initialized")
                }
            }
        }
    }

    fun close() {
        _boxStore?.close()
        _boxStore = null
    }
}
