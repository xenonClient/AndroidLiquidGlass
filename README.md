# liquidglass

Liquid glass effects for Android views: a view shows the content behind it refracted, blurred and
tinted, with a highlight along its edge and a shadow beneath it.

## This is a fork

This repository is a fork of [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)
(the `backdrop` library by Kyant). It is based on commit `eb4a0ea`: the 2.0.1 release with
PR #134 (a `Shaders.kt` fix) applied.

What changed:

- The Compose Multiplatform implementation was replaced by an Android View implementation.
  There is no Compose API, and the iOS, desktop and web targets are gone.
- The package is `social.xenon.oss.liquidglass` instead of `com.kyant.backdrop`.
- The backdrop is captured with `RenderNode`s directly instead of Compose `GraphicsLayer`s.
  A source view group records its content into a node; each glass draws that node, moved to
  where the glass is, under a `RenderEffect`.
- The demo app (`:catalog`) is a port of the original catalog to plain Android views.

Every effect and decoration was compared pixel by pixel against the original Compose library on
the same device before the Compose code was removed. The View renderings that matched are kept as
golden images (see [Tests](#tests)).

## Installation

The library is on Maven Central:

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("social.xenon.oss:liquidglass:0.1.0")
}
```

It depends on `androidx.annotation` and the Kotlin standard library only. `minSdk` is 21; see
[API levels](#api-levels) for what is drawn on each level.

You can also use it from source with `includeBuild`; the project's group and name match the
coordinates above, so Gradle substitutes the project for the dependency. To publish a local build to
your own Maven repository, run `./gradlew :liquidglass:publishToMavenLocal`; its version is
`0.0.0-SNAPSHOT`.

How a version is released: [docs/RELEASING.md](docs/RELEASING.md).

## Usage

Put the content the glass should show in a `BackdropSourceLayout`, and the glass **outside** it,
for example as a sibling drawn on top:

```kotlin
val root = FrameLayout(context).apply {
    clipChildren = false // let the glass's shadow extend past its bounds
}

val source = BackdropSourceLayout(context)
source.addView(ImageView(context).apply {
    setImageResource(R.drawable.wallpaper)
    scaleType = ImageView.ScaleType.CENTER_CROP
})
root.addView(source, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

val glass = LiquidGlassLayout(context).apply {
    backdrop = source.backdrop
    shape = RoundedRectangle(24.dp)
    effects = {
        vibrancy()
        blur(2.dp)
        lens(12.dp, 24.dp)
    }
    highlight = Highlight.Default
    shadow = Shadow.Default
}
root.addView(glass, FrameLayout.LayoutParams(600, 240, Gravity.CENTER))
```

`LiquidGlassLayout` is a `FrameLayout`: its children are drawn on the glass and clipped to its
shape. The glass follows its own position, scale and rotation, including while it or the source
scrolls or animates. Use the view's `scaleX`, `rotation`, `translationX` and so on where the
original took a `layerBlock`.

When a value read inside `effects` changes, call `glass.invalidateEffects()` to run the block
again.

### Panes that merge

`GlassUnion` is one glass of up to eight panes that flow into one another when they are close, like
the glass views inside iOS 26's `UIGlassContainerEffect`:

```kotlin
glass.shape = GlassUnion(
    panes = listOf(
        GlassPane(left = 0f, top = 0f, right = 132f, bottom = 132f, cornerRadius = 66f),
        GlassPane(left = 141f, top = 0f, right = 900f, bottom = 132f, cornerRadius = 66f, tint = accent)
    ),
    spacing = 18f
)
```

- Panes are in pixels, in the host's coordinates, and have to stay inside its bounds.
- Panes `spacing` apart or further are separate rounded rectangles. Nearer than that their edges
  reach out to each other, and below two thirds of `spacing` a neck joins them.
- A pane inside another one changes nothing in the outline, so a new pane can start inside the one
  it pulls out of.
- `tint` colors one pane, with the look of the catalog's `LiquidButton`; at a neck two tints mix.
- To animate, assign a new `GlassUnion` every frame. An equal one is ignored. The library has no
  springs, gestures or hit testing for panes.
- The host's children are clipped to the panes. Put content that should not be over the glass, not
  in it. Without panes the glass draws nothing, its children included.

### Your own view groups

Both layouts only forward calls to a delegate. To make another view a glass or a source, hold a
delegate and forward the same calls:

```kotlin
class GlassCard(context: Context) : MaterialCardView(context) {
    val glass = LiquidGlassDelegate(this)

    override fun draw(canvas: Canvas) = glass.draw(canvas) { super.draw(it) }
    override fun onDrawForeground(canvas: Canvas) = glass.onDrawForeground(canvas) { super.onDrawForeground(it) }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); glass.onAttachedToWindow() }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); glass.onDetachedFromWindow() }
}

class BackdropRecyclerView(context: Context) : RecyclerView(context) {
    val source = BackdropSourceDelegate(this)

    override fun draw(canvas: Canvas) = source.draw(canvas) { super.draw(it) }
    override fun dispatchDraw(canvas: Canvas) = source.dispatchDraw(canvas) { super.dispatchDraw(it) }
    override fun onDrawForeground(canvas: Canvas) = source.onDrawForeground(canvas) { super.onDrawForeground(it) }
    override fun onDescendantInvalidated(child: View, target: View) {
        super.onDescendantInvalidated(child, target)
        source.onDescendantInvalidated() // needed on API 31
    }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); source.onDetachedFromWindow() }
}
```

A host that does not forward `onDrawForeground` still works; its foreground is then recorded with
the rest. Android 12+ ripples never animate inside a node an app records, so a foreground ripple
would stay invisible.

## API compared with the original

| Original (`com.kyant.backdrop`) | This library | Notes |
|---|---|---|
| `Modifier.drawBackdrop(backdrop, shape, effects, highlight, shadow, innerShadow, layerBlock, exportedBackdrop, onDrawBehind, onDrawBackdrop, onDrawSurface, onDrawFront)` | `LiquidGlassLayout` / `LiquidGlassDelegate` properties of the same names | **Highlight and shadow are off until set** (`drawBackdrop` turns them on by default). `layerBlock` does not exist: use the view's transformation properties. `exportedBackdrop` is a read-only property of the glass, not an argument |
| `Modifier.drawPlainBackdrop(...)` | The same properties, leaving `highlight` and `shadow` `null` | |
| `Modifier.layerBackdrop(backdrop)`, `rememberLayerBackdrop(graphicsLayer, onDraw)` | `BackdropSourceLayout` / `BackdropSourceDelegate`, their `backdrop`, `onDrawBackdropSource` / `onDraw` | No `graphicsLayer` property |
| — | `BackdropSourceDelegate.groundBackdrop` | **New**: what the source paints under its children (its background drawable, wrapped by `onDraw`). It holds no child, so a glass inside the source can show it |
| `rememberBackdrop(backdrop, onDraw)` | `Backdrop.withDraw(onDraw)` | |
| `rememberCanvasBackdrop(onDraw)` | `canvasBackdrop(onDraw)` | |
| `rememberCombinedBackdrop(...)` (2, 3 or vararg) | `combinedBackdrop(vararg)` | |
| `emptyBackdrop()` | `emptyBackdrop()` | |
| `interface Backdrop { isCoordinatesDependent; drawBackdrop(...) }` | `interface Backdrop { isCoordinatesDependent; drawBackdrop(scope); canServe(glass) }` | **`canServe` is new**: asks before drawing whether a backdrop would draw the glass into itself |
| `BackdropEffectScope` (a `Density`) | `BackdropEffectScope` with `density`, `width`, `height`, `layoutDirection`, `shape`, `padding`, `renderEffect`, `Dp.toPx()` | No `fontScale` or `sp` |
| `blur`, `colorFilter`, `opacity`, `colorControls`, `vibrancy`, `lens`, `effect`, `runtimeShaderEffect` | Same names and arguments | Platform types (`Shader.TileMode`, `android.graphics.ColorFilter`, `RenderEffect`, `android.graphics.RuntimeShader`). `blur` and `lens` also take `Dp` |
| `RuntimeShader` wrapper, `isRenderEffectSupported()`, `isRuntimeShaderSupported()` | Not public | Use `android.graphics.RuntimeShader` and `Build.VERSION.SDK_INT` |
| `Highlight`, `HighlightStyle` (`Plain`, `Default`, `Ambient`) | Same | `HighlightStyle` has no `createShader`: custom styles draw their flat color. Colors are `@ColorInt Int`, blend modes are `GlassBlendMode` |
| `Shadow`, `InnerShadow`, `lerp(InnerShadow, InnerShadow, Float)` | Same | The `lerp` color interpolation differs from Compose's by at most 1 per channel |
| Compose `Dp`, `DpOffset`, `Shape`, `BlendMode`; the shapes 1.2.1 library | `Dp`, `DpOffset`, `shapes.Shape` (`Rectangle`, `Capsule`, `RoundedRectangle`, `UnevenRoundedRectangle`, continuous or circular corners), `GlassBlendMode` | No shape `lerp` or `copy` |
| — | `shapes.GlassUnion`, `GlassPane` | **New**: a shape of several panes that merge (see [above](#panes-that-merge)). `lens` and the highlight follow the merged edge |
| — | `invalidateEffects()` | **New**: runs `effects` again after a value it reads changed (Compose re-runs it on state reads) |
| — | `glass.backdrop` can be changed or emptied while attached | New. An empty backdrop creates no effect layer |

## API levels

The library runs on API 21 and up and leaves out what each level cannot draw:

| `SDK_INT` | Backdrop | Effects | Highlight | Shadow | Inner shadow |
|---|---|---|---|---|---|
| 33 and up | shown | all | with its shader | drawn | drawn |
| 31–32 | shown | `blur` and color filters only; `lens` and `runtimeShaderEffect` are ignored | flat color | drawn | drawn |
| 29–30 | shown | none | flat color | drawn | none |
| 21–28 | none | none | none | none | none |

On 21–28, and on any canvas that is not hardware accelerated, a glass draws its shape clip, its
hooks and its own content, and nothing behind it.

The panes of a `GlassUnion` merge from API 33. Below that each pane is its own rounded rectangle at
any distance, and its tint a flat color; on 21–28 that color is all there is.

**Only API 33 and 35 have been run**, each on one device: 2201116SG (API 33), where the library was
compared with the original, and 2312DRA50G (API 35). `GlassUnion` has only run on the second. The
lower levels are implemented and guarded by lint (`NewApi` is an error), but they
have not been run on a device. That includes the API 31 workaround: on 31 a glass re-applies its
render effect when the source changes, because of a HWUI bug fixed in 32 (commit
`f49068f09485`). API 34 and 36 and up have not been run either.

## Limitations

- **The glass must be outside its source.** A glass inside the content it shows would draw
  itself; drawing throws `IllegalStateException` (`Backdrop.canServe` tells you beforehand).
  Such a glass can show the source's `groundBackdrop` instead: the source's background without
  its children, not what the other children draw behind the glass.
- **Only the same window.** A glass shows content of its own window. Dialogs and popups are other
  windows; to show a dialog over a glass background, draw it as an overlay in the same window.
- **`SurfaceView` and `TextureView` content does not show** in the backdrop, nor does anything else
  drawn outside the view's display list. With a `WebView` in the source, the upstream projects
  report that Chromium's draw function runs twice and keeps redrawing; not tried here.
- **Give the source an opaque background.** Effects look wrong over transparent pixels (upstream
  issue #38). Draw a background color in `onDrawBackdropSource` or behind the content.
- **A source that is `INVISIBLE` or `GONE` shows nothing.** It is not drawn, so it is not
  recorded. A source with `alpha = 0` is still recorded.
- **Each glass is its own effect layer**, so the cost grows with the number of glasses. Measured
  while scrolling at 120 Hz with saturation, blur and lens: one glass 0% janky frames, six 0.5%,
  twelve 47.8%. Re-recording a glass every frame costs almost nothing; the number of effect layers
  is the cost. Glasses do not share a blur.
- **A `GlassUnion` costs its host's whole area.** Its panes share one effect layer, but the layer is
  as large as the host, the empty parts between the panes included. Keep the host close around the
  panes. It is one layer instead of several, not a cheaper picture: a row of three panes over a
  moving background takes a GPU p50 of 8 ms, and three separate glasses 5 to 8 ms, both with at most
  0.2% janky frames at 120 Hz. With a circle dragged into the capsule and out, 5% of the frames are
  janky against 4–7% for the three glasses, which cannot merge
  (`scripts/catalog-compare.sh --view-only --perf`, debug build, 2312DRA50G).
- **An inner shadow makes a moving `GlassUnion` slower.** The shadow and the highlight of a union are
  drawn from its distance function; the inner shadow still follows the path, which HWUI rasterizes
  on the CPU again whenever a pane moves.
- **A `GlassUnion` has circular corners**, not continuous ones.
- **The shadow is clipped by parents that clip their children.** Turn `clipChildren` off on the
  parents it should extend over.
- **Recycled list items cost more.** `ListView` (and other recyclers) detach off-screen items from
  the window; HWUI then frees their layers, and a reused glass redraws its shadow and effect
  layers. In the catalog's lazy list, fast scrolling misses more frames than the original Compose
  `LazyColumn` (22–31% janky against 11–13%). Plain scrolling containers match the original.
- Nothing is drawn into the backdrop on a software canvas (for example `View.draw` into a
  `Bitmap`).

Behavior kept from the original on purpose:

- The highlight shader always uses `min(width, height) / 2` as its corner radius, whatever the
  shape. This looks like a bug in the original; it is kept so that the highlight looks the same.
- The exported backdrop of a glass is not clipped to its shape.
- The shadow layer is `ceil(w + 4r + offsetX) × ceil(h + 4r + offsetY)`, so a negative offset
  shrinks it. The inner shadow layer is recorded at the truncated size.
- The `Ambient` highlight's angle (45°) and falloff (1) are fixed.
- Paints use Compose's flags (anti-alias, dither, bitmap filtering); layers follow Compose's
  `GraphicsLayerV29` rules for alpha, blend mode and offscreen compositing.

Not verified:

- API 21–32, 34, and 36 and up (see above), including the catalog's fallbacks on those levels.
- Other windows, `WebView` content, a glass on top of another glass's source.
- The drawing of hooks on a software canvas (only that it does not throw).
- Cycle detection between exported backdrops that use each other.
- In the catalog: the light theme, rotation, two-finger gestures on a real hand, and the
  highlight following the accelerometer.

## Demo

`:catalog` is the original catalog app, ported to Android views without Compose or androidx: 14
screens and the `LiquidButton`, `LiquidToggle`, `LiquidSlider` and `LiquidBottomTabs` components. A
fifteenth screen, "Glass union", has panes to drag together and apart.
The library ships no components; these show how to build them.

```sh
./gradlew :catalog:installDebug
```

The app is called "Liquid Glass Catalog". Pass `--es destination <Name>` to open a screen
directly, for example:

```sh
adb shell am start -n social.xenon.oss.liquidglass.catalog/.MainActivity --es destination ControlCenter
```

## Tests

```sh
./gradlew :liquidglass:testDebugUnitTest :catalog:testDebugUnitTest
./gradlew :liquidglass:connectedDebugAndroidTest :catalog:connectedDebugAndroidTest
```

- `GlassRenderingTest`, `DecorationsTest` and `RippleForegroundTest` check positions, refresh and
  drawing order on a device.
- `GoldenTest` draws the parity cases (every effect, shape and decoration) and compares them with
  the renderings that matched the original Compose library. Goldens are per device and API level
  (`liquidglass/src/androidTest/assets/goldens/<model>-api<level>/`), because blur and shader
  rounding differ between GPUs. On a device without goldens the test is **skipped**, not passed.
  Reports go to `build/reports/golden/`. The goldens of 2201116SG matched the original; those of
  2312DRA50G were recorded from this library before `GlassUnion` was added, and guard against changes
  only. Pass the instrumentation argument `recordGoldens=true` to record a device's.
- `GlassUnionTest` compares a union of one pane, and of panes apart, with the same rounded
  rectangles, and the shader's distance function with the Kotlin one the outline is traced with. The
  JVM tests in `union/` cover the distance function and the outline.
- `ShapeOutlineTest` and `FrozenOriginalTest` compare shape outlines, shader strings, decoration
  defaults and `InnerShadow` interpolation with values taken from the original before it was
  removed.

## License

Apache License 2.0, see [LICENSE](LICENSE).

The original library is the work of Kyant
([Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)). The AGSL shaders come
from its `Shaders.kt`, unchanged. The continuous corner math comes from
[Kyant0/Shapes](https://github.com/Kyant0/Shapes) 1.2.1. The catalog's velocity tracker is ported
from Jetpack Compose (Apache License 2.0).
