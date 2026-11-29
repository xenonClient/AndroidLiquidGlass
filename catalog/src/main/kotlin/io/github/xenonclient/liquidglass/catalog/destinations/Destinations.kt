package io.github.xenonclient.liquidglass.catalog.destinations

import android.view.View
import io.github.xenonclient.liquidglass.catalog.CatalogDestination
import io.github.xenonclient.liquidglass.catalog.MainActivity

/** `MainContent`'s `when (destination)`. Destinations not ported yet return null. */
fun createDestination(activity: MainActivity, destination: CatalogDestination): View =
    destinationFactory(destination)?.invoke(activity) ?: createHome(activity)

fun destinationFactory(destination: CatalogDestination): ((MainActivity) -> View)? = when (destination) {
    CatalogDestination.Home -> ::createHome
    CatalogDestination.Buttons -> ::createButtons
    CatalogDestination.Toggle -> ::createToggle
    CatalogDestination.Slider -> ::createSlider
    CatalogDestination.BottomTabs -> ::createBottomTabs
    else -> null
}
