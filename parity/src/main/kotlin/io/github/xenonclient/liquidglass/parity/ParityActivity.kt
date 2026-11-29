package io.github.xenonclient.liquidglass.parity

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

/**
 * Draws one parity case. Extras: `impl` (`compose` or `view`) and `case` (a [ParityCases] ID).
 * The instrumented test launches it once per renderer and compares screenshots.
 */
class ParityActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        val case = ParityCases.byId(intent.getStringExtra(EXTRA_CASE) ?: "P00")
        val bounds = windowManager.currentWindowMetrics.bounds
        val background = ParityBackground.obtain(bounds.width(), bounds.height())
        when (intent.getStringExtra(EXTRA_IMPL) ?: IMPL_VIEW) {
            IMPL_COMPOSE -> setContent { ComposeParityScene(case, background) }
            else -> setContentView(createViewParityScene(this, case, background))
        }
    }

    companion object {
        const val EXTRA_IMPL = "impl"
        const val EXTRA_CASE = "case"
        const val IMPL_COMPOSE = "compose"
        const val IMPL_VIEW = "view"
    }
}
