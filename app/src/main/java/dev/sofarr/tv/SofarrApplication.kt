package dev.sofarr.tv

import android.app.Application
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi

class SofarrApplication : Application() {
    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate() {
        // Compose 1.8's RectList bookkeeping dominates scrolling traces on Chromecast.
        // Use its documented legacy path until the pinned UI dependency is upgraded.
        ComposeUiFlags.isRectTrackingEnabled = false
        super.onCreate()
    }
}
