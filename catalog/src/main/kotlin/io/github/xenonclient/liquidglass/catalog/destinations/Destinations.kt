package io.github.xenonclient.liquidglass.catalog.destinations

import android.view.View
import io.github.xenonclient.liquidglass.catalog.CatalogDestination
import io.github.xenonclient.liquidglass.catalog.MainActivity

/** `MainContent`'s `when (destination)`. */
fun createDestination(activity: MainActivity, destination: CatalogDestination): View =
    destinationFactory(destination)?.invoke(activity) ?: createHome(activity)

fun destinationFactory(destination: CatalogDestination): ((MainActivity) -> View)? = when (destination) {
    CatalogDestination.Home -> ::createHome
    CatalogDestination.Buttons -> ::createButtons
    CatalogDestination.Toggle -> ::createToggle
    CatalogDestination.Slider -> ::createSlider
    CatalogDestination.BottomTabs -> ::createBottomTabs
    CatalogDestination.Dialog -> ::createDialog
    CatalogDestination.LockScreen -> ::createLockScreen
    CatalogDestination.ControlCenter -> ::createControlCenter
    CatalogDestination.Magnifier -> ::createMagnifier
    CatalogDestination.GlassPlayground -> ::createGlassPlayground
    CatalogDestination.GlassUnion -> ::createGlassUnion
    CatalogDestination.AdaptiveLuminanceGlass -> ::createAdaptiveLuminanceGlass
    CatalogDestination.ProgressiveBlur -> ::createProgressiveBlur
    CatalogDestination.ScrollContainer -> ::createScrollContainer
    CatalogDestination.LazyScrollContainer -> ::createLazyScrollContainer
}
