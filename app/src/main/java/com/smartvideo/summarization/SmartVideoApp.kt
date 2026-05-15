package com.smartvideo.summarization

import android.app.Application
import com.smartvideo.summarization.database.ObjectBox
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber

/**
 * Application entry-point.
 * - Initializes Timber for logging.
 * - Boots ObjectBox database.
 * - Hilt is set up via [HiltAndroidApp].
 */
@HiltAndroidApp
class SmartVideoApp : Application() {

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        ObjectBox.init(this)
        Timber.i("SmartVideoApp initialized")
    }
}
