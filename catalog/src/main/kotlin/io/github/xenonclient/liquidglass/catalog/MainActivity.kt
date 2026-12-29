package io.github.xenonclient.liquidglass.catalog

import android.annotation.SuppressLint
import android.annotation.TargetApi
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import io.github.xenonclient.liquidglass.catalog.destinations.createDestination

/**
 * One activity that swaps the destinations, like the original `MainContent`: its 14, and
 * [CatalogDestination.GlassUnion].
 *
 * The intent extra `destination` (a [CatalogDestination] name) opens a destination directly. The
 * original has no such entry point; the comparison script and the tests use it.
 */
class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    var destination: CatalogDestination = CatalogDestination.Home
        private set

    private var backCallback: Any? = null
    private var onImagePicked: ((Bitmap) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        drawEdgeToEdge()

        val saved = savedInstanceState?.getString(KEY_DESTINATION) ?: intent.getStringExtra(EXTRA_DESTINATION)
        destination = saved?.let { name -> CatalogDestination.entries.firstOrNull { it.name == name } }
            ?: CatalogDestination.Home

        root = FrameLayout(this)
        setContentView(root)
        show(destination)
    }

    // WindowCompat.setDecorFitsSystemWindows(window, false) in the original.
    private fun drawEdgeToEdge() {
        if (Build.VERSION.SDK_INT >= 30) {
            Window30.setDecorFitsSystemWindows(this)
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    fun navigate(to: CatalogDestination) {
        show(to)
    }

    private fun show(to: CatalogDestination) {
        destination = to
        root.removeAllViews()
        root.addView(createDestination(this, to), FrameLayout.LayoutParams(MATCH, MATCH))
        root.requestApplyInsets()
        updateBackCallback()
    }

    // BackHandler(destination != Home) { destination = Home }.
    private fun updateBackCallback() {
        if (Build.VERSION.SDK_INT >= 33) {
            backCallback = Back33.update(this, backCallback, destination != CatalogDestination.Home) {
                show(CatalogDestination.Home)
            }
        }
    }

    // Below API 33 only: from 33 the OnBackInvokedCallback above handles back.
    @SuppressLint("GestureBackNavigation")
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (destination != CatalogDestination.Home) {
            show(CatalogDestination.Home)
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_DESTINATION, destination.name)
    }

    /** `PickVisualMedia(ImageOnly)`: the photo picker from API 33, `ACTION_GET_CONTENT` before. */
    fun pickImage(onPicked: (Bitmap) -> Unit) {
        onImagePicked = onPicked
        val intent = if (Build.VERSION.SDK_INT >= 33) {
            Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
        } else {
            Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_PICK_IMAGE)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PICK_IMAGE || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)?.let { onImagePicked?.invoke(it) }
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        const val EXTRA_DESTINATION = "destination"
        private const val KEY_DESTINATION = "destination"
        private const val REQUEST_PICK_IMAGE = 1
    }
}

@TargetApi(30)
private object Window30 {
    fun setDecorFitsSystemWindows(activity: Activity) {
        activity.window.setDecorFitsSystemWindows(false)
    }
}

@TargetApi(33)
private object Back33 {
    fun update(activity: Activity, current: Any?, enabled: Boolean, onBack: () -> Unit): Any? {
        val dispatcher = activity.onBackInvokedDispatcher
        (current as? OnBackInvokedCallback)?.let { dispatcher.unregisterOnBackInvokedCallback(it) }
        if (!enabled) return null
        val callback = OnBackInvokedCallback { onBack() }
        dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        return callback
    }
}
