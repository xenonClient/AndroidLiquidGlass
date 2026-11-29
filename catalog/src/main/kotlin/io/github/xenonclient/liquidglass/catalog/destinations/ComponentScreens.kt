package io.github.xenonclient.liquidglass.catalog.destinations

import android.graphics.Color
import android.view.Gravity
import android.view.View
import io.github.xenonclient.liquidglass.catalog.BackdropDemoScaffold
import io.github.xenonclient.liquidglass.catalog.ClippedBox
import io.github.xenonclient.liquidglass.catalog.FlightIconView
import io.github.xenonclient.liquidglass.catalog.MainActivity
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.WRAP
import io.github.xenonclient.liquidglass.catalog.addCentered
import io.github.xenonclient.liquidglass.catalog.column
import io.github.xenonclient.liquidglass.catalog.components.LiquidBottomTabs
import io.github.xenonclient.liquidglass.catalog.components.LiquidButton
import io.github.xenonclient.liquidglass.catalog.components.LiquidSlider
import io.github.xenonclient.liquidglass.catalog.components.LiquidToggle
import io.github.xenonclient.liquidglass.catalog.components.liquidBottomTab
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.linearParams
import io.github.xenonclient.liquidglass.catalog.rectBackdrop
import io.github.xenonclient.liquidglass.catalog.text
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle

/** The original `destinations/ButtonsContent.kt`. */
fun createButtons(activity: MainActivity): View = BackdropDemoScaffold(activity) { container, backdrop ->
    val column = activity.column(spacing = 16f, gravity = Gravity.CENTER_HORIZONTAL)
    fun button(label: String, textColor: Int, tint: Int? = null, surfaceColor: Int? = null) {
        val button = LiquidButton(activity, backdrop, onClick = {}, tint = tint, surfaceColor = surfaceColor)
        button.addContent(activity.text(label, textColor, 15f))
        column.addView(button, linearParams(WRAP, activity.dpi(48f)))
    }
    button("Transparent Liquid Button", Color.BLACK)
    button("Surface Liquid Button", Color.BLACK, surfaceColor = Color.WHITE.withAlpha(0.3f))
    button("Tinted Liquid Button", Color.WHITE, tint = 0xFF0088FF.toInt())
    button("Tinted Liquid Button", Color.WHITE, tint = 0xFFFF8D28.toInt())
    container.addCentered(column)
}

/** The original `destinations/ToggleContent.kt`. */
fun createToggle(activity: MainActivity): View {
    val backgroundColor = if (activity.isLightTheme) 0xFFFFFFFF.toInt() else 0xFF121212.toInt()
    var selected = false
    val toggles = ArrayList<LiquidToggle>()
    val onSelect: (Boolean) -> Unit = { value ->
        selected = value
        toggles.forEach { it.onSelectedChanged() }
    }
    return BackdropDemoScaffold(activity) { container, backdrop ->
        val column = activity.column(spacing = 16f, gravity = Gravity.CENTER_HORIZONTAL)

        val first = LiquidToggle(activity, { selected }, onSelect, backdrop)
        column.addView(first, linearParams(WRAP, WRAP).apply {
            leftMargin = activity.dpi(32f)
            rightMargin = activity.dpi(32f)
        })

        val box = ClippedBox(activity, RoundedRectangle(32f.dp), backgroundColor).apply {
            clipChildren = false
            setPadding(activity.dpi(24f), activity.dpi(24f), activity.dpi(24f), activity.dpi(24f))
        }
        val second = LiquidToggle(activity, { selected }, onSelect, rectBackdrop(backgroundColor))
        box.addView(second, frameParams(WRAP, WRAP).apply {
            leftMargin = activity.dpi(32f)
            rightMargin = activity.dpi(32f)
        })
        column.addView(box, linearParams(WRAP, WRAP).apply {
            setMargins(activity.dpi(24f), activity.dpi(24f), activity.dpi(24f), activity.dpi(24f))
        })
        toggles += first
        toggles += second
        container.addCentered(column)
    }
}

/** The original `destinations/SliderContent.kt`. */
fun createSlider(activity: MainActivity): View {
    val backgroundColor = if (activity.isLightTheme) 0xFFFFFFFF.toInt() else 0xFF121212.toInt()
    var value = 50f
    val sliders = ArrayList<LiquidSlider>()
    val onValueChange: (Float) -> Unit = { newValue ->
        value = newValue
        sliders.forEach { it.onValueChanged() }
    }
    return BackdropDemoScaffold(activity) { container, backdrop ->
        val column = activity.column(spacing = 16f, gravity = Gravity.CENTER_HORIZONTAL)

        val first = LiquidSlider(activity, { value }, onValueChange, 0f..100f, 0.01f, backdrop)
        column.addView(first, linearParams(MATCH, activity.dpi(24f)).apply {
            leftMargin = activity.dpi(32f)
            rightMargin = activity.dpi(32f)
        })

        val box = ClippedBox(activity, RoundedRectangle(32f.dp), backgroundColor).apply {
            clipChildren = false
            setPadding(activity.dpi(24f), activity.dpi(24f), activity.dpi(24f), activity.dpi(24f))
        }
        val second = LiquidSlider(activity, { value }, onValueChange, 0f..100f, 0.01f, rectBackdrop(backgroundColor))
        box.addView(second, frameParams(MATCH, activity.dpi(24f)).apply {
            leftMargin = activity.dpi(32f)
            rightMargin = activity.dpi(32f)
        })
        column.addView(box, linearParams(MATCH, WRAP).apply {
            setMargins(activity.dpi(24f), activity.dpi(24f), activity.dpi(24f), activity.dpi(24f))
        })
        sliders += first
        sliders += second
        container.addCentered(column, MATCH, WRAP)
    }
}

/** The original `destinations/BottomTabsContent.kt`. */
fun createBottomTabs(activity: MainActivity): View {
    val contentColor = if (activity.isLightTheme) Color.BLACK else Color.WHITE
    return BackdropDemoScaffold(activity) { container, backdrop ->
        val column = activity.column(spacing = 32f)
        for (count in listOf(3, 4)) {
            var selectedTabIndex = 0
            lateinit var tabs: LiquidBottomTabs
            val select: (Int) -> Unit = { index ->
                selectedTabIndex = index
                tabs.onSelectedTabIndexChanged()
            }
            tabs = LiquidBottomTabs(
                activity,
                selectedTabIndex = { selectedTabIndex },
                onTabSelected = { selectedTabIndex = it },
                backdrop = backdrop,
                tabsCount = count
            ) { scale ->
                List(count) { index ->
                    liquidBottomTab(
                        activity,
                        onClick = { select(index) },
                        scale = scale,
                        children = listOf(
                            FlightIconView(activity, contentColor).apply {
                                layoutParams = linearParams(activity.dpi(28f), activity.dpi(28f))
                            },
                            activity.text("Tab ${index + 1}", contentColor, 12f)
                        )
                    )
                }
            }
            column.addView(tabs, linearParams(MATCH, activity.dpi(64f)).apply {
                leftMargin = activity.dpi(36f)
                rightMargin = activity.dpi(36f)
            })
        }
        container.addCentered(column, MATCH, WRAP)
    }
}
