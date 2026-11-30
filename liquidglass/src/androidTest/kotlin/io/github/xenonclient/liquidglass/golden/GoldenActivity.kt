package io.github.xenonclient.liquidglass.golden

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager

/**
 * Draws one parity case with this library, as :parity's `ParityActivity` did for its View side:
 * same full-screen theme, same background bitmap sized to the window.
 */
class GoldenActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        val case = ParityCases.byId(intent.getStringExtra(EXTRA_CASE) ?: "P00")
        val bounds = windowManager.currentWindowMetrics.bounds
        val background = ParityBackground.obtain(bounds.width(), bounds.height())
        setContentView(createViewParityScene(this, case, background))
    }

    companion object {
        const val EXTRA_CASE = "case"
    }
}
