package io.github.boulea7.tracespace.platform

import android.app.Application
import io.github.boulea7.tracespace.mainApp
import io.github.boulea7.tracespace.state.HelloStarterController
import com.pico.spatial.ui.foundation.dsl.launch

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        HelloStarterController.shared.restoreAppearance(
            getSharedPreferences(HelloStarterController.PREFS_NAME, MODE_PRIVATE),
        )
        launch(::mainApp)
    }
}
