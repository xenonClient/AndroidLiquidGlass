package io.github.xenonclient.liquidglass.catalog.destinations

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.widget.ScrollView
import io.github.xenonclient.liquidglass.catalog.CatalogDestination
import io.github.xenonclient.liquidglass.catalog.MainActivity
import io.github.xenonclient.liquidglass.catalog.column
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.linearParams
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.onInsets
import io.github.xenonclient.liquidglass.catalog.systemBarsRect
import io.github.xenonclient.liquidglass.catalog.text
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.catalog.WRAP

/** The original `destinations/HomeContent.kt`. */
fun createHome(activity: MainActivity): View {
    val contentColor = if (activity.isLightTheme) Color.BLACK else Color.WHITE
    val scroll = ScrollView(activity).apply { isVerticalScrollBarEnabled = false }
    val column = activity.column(spacing = 16f)

    column.addView(
        activity.text("Backdrop Catalog", contentColor, 28f, 500).apply {
            setPadding(dpi(16f), dpi(40f), dpi(16f), dpi(16f))
        }
    )

    val list = activity.column()
    fun subtitle(label: String) {
        list.addView(
            activity.text(label, 0xFF0088FF.toInt(), 15f, 500).apply {
                setPadding(dpi(16f), dpi(24f), dpi(16f), dpi(8f))
            },
            linearParams(MATCH, WRAP)
        )
    }

    fun item(destination: CatalogDestination, label: String) {
        list.addView(
            activity.text(label, contentColor, 17f).apply {
                setPadding(dpi(16f), dpi(16f), dpi(16f), dpi(16f))
                // LocalIndication = ripple(color = contentColor), RippleDefaults.pressedAlpha = 0.1
                background = RippleDrawable(
                    ColorStateList.valueOf(contentColor.withAlpha(0.1f)),
                    null,
                    ColorDrawable(Color.WHITE)
                )
                setOnClickListener {
                    if (destinationFactory(destination) != null) activity.navigate(destination)
                }
            },
            linearParams(MATCH, WRAP)
        )
    }

    subtitle("Liquid glass components")
    item(CatalogDestination.Buttons, "Buttons")
    item(CatalogDestination.Toggle, "Toggle")
    item(CatalogDestination.Slider, "Slider")
    item(CatalogDestination.BottomTabs, "Bottom tabs")
    item(CatalogDestination.Dialog, "Dialog")

    subtitle("System UIs")
    item(CatalogDestination.LockScreen, "Lock screen (SDF texture)")
    item(CatalogDestination.ControlCenter, "Control center")
    item(CatalogDestination.Magnifier, "Magnifier")

    subtitle("Experiments")
    item(CatalogDestination.GlassPlayground, "Glass playground")
    item(CatalogDestination.AdaptiveLuminanceGlass, "Adaptive luminance glass")
    item(CatalogDestination.ProgressiveBlur, "Progressive blur")
    item(CatalogDestination.ScrollContainer, "Scroll container")
    item(CatalogDestination.LazyScrollContainer, "Lazy scroll container")

    subtitle("Not in the original")
    item(CatalogDestination.GlassUnion, "Glass union")

    column.addView(list, linearParams(MATCH, WRAP))
    scroll.addView(column)
    // systemBarsPadding().displayCutoutPadding() inside verticalScroll.
    scroll.onInsets { insets ->
        val bars = insets.systemBarsRect(includeCutout = true)
        column.setPadding(bars.left, bars.top, bars.right, bars.bottom)
    }
    return scroll
}
