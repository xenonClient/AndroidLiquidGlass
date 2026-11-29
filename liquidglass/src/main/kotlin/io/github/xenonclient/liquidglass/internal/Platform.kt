package io.github.xenonclient.liquidglass.internal

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast

/** `android.graphics.RenderNode` and `RecordingCanvas` are public from API 29. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.Q)
internal fun isRenderNodeSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

/** Same check as the original `isRenderEffectSupported()`. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
internal fun isRenderEffectSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Same check as the original `isRuntimeShaderSupported()`. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal fun isRuntimeShaderSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Returns true if [view] is [ancestor] or one of its descendants. */
internal fun isSelfOrDescendant(view: android.view.View, ancestor: android.view.View): Boolean {
    if (view === ancestor) return true
    var current: android.view.ViewParent? = view.parent
    while (current != null) {
        if (current === ancestor) return true
        current = current.parent
    }
    return false
}
