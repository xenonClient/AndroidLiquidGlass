# 20 라이브러리 장식 — 보고서

## 결론

하이라이트, 그림자, 안쪽 그림자, 내보내기 배경, `canvasBackdrop`, `combinedBackdrop`, `withDraw` 를 붙였습니다. 이제 원본 `backdrop/` 의 공개 API 가 (아래 대응표에 적은 예외를 빼고) 전부 View 판에 있습니다.

폰에서 확인한 결과는 다음과 같습니다.

- 동등성 P00~P33, S01 은 전부 통과했습니다. P31(스케일·회전) 하나만 `mean(d) = 0.40`, `max(d) = 8` 이고 나머지는 전부 `max(d) = 0` 입니다.
- 계측 테스트 L01~L26, L30, L31 은 31개 모두 통과했습니다.

보고할 것이 세 가지 있습니다.

1. **10번 코드가 제약 3 을 지키지 못한 곳을 고쳤습니다.** 완료 판정 5(바이트코드 검사)를 처음 돌렸을 때 `LiquidGlassDelegate` 와 `LayerBackdrop` 이 `RenderNode`·`RecordingCanvas` 메서드를 직접 부르고 있었습니다. 둘 다 API 21~28 에서도 로드되는 클래스입니다. 노드를 다루는 코드를 전부 `@RequiresApi` 클래스로 옮겼습니다 (`091130f`).
2. **하이라이트 셰이더의 `cornerRadii` 는 원본 동작(항상 `min(w, h) / 2`)을 그대로 옮겼습니다.** 고칠지는 사용자가 정할 일입니다. 그런데 일부러 "고친" 판도 동등성 통과 기준은 넘어갑니다. 아래 "사용자가 확인할 것" 1번에 적었습니다.
3. **P24 는 그림자의 `Clear` 누락을 잡지 못합니다.** 지시서는 "L24 와 P24 가 잡는다" 고 했지만, P24 의 유리는 불투명한 배경을 그려서 그림자를 덮습니다. L24 는 잡습니다 (아래 돌연변이 확인).

## 만든 것

### 커밋

| 커밋 | 내용 |
|---|---|
| `1757f55` | `Highlight`, `HighlightStyle`, `Shadow`, `InnerShadow`, `lerp`, `GlassBlendMode`, `DpOffset`, `Dp` 연산자 (§1) |
| `f6e1ece` | 하이라이트·그림자·안쪽 그림자 그리기 (§2) |
| `71cfb88` | `canvasBackdrop`, `combinedBackdrop`, `Backdrop.withDraw` (§4) |
| `4a5dd01` | 내보내기 배경, `LayerBackdrop` 일반화, 위치 추적 일반화 (§3) |
| `9fdf3cb` | 계측 테스트 L20~L26 (§5) |
| `66f9e79` | 동등성 사례 P20~P33 (§6) |
| `091130f` | refactor: API 29 이상 호출을 모든 계층이 로드하는 클래스 밖으로 (완료 판정 5) |

§4 를 §3 보다 먼저 커밋했습니다. 내보내기 배경이 §4 의 `collectLayers` 를 쓰기 때문입니다. 커밋마다 컴파일되는 것을 확인했습니다.

### 파일 (`liquidglass/src/main/kotlin/io/github/xenonclient/liquidglass/`)

| 파일 | 내용 |
|---|---|
| `highlight/Highlight.kt`, `highlight/HighlightStyle.kt` | 하이라이트 타입 |
| `shadow/Shadow.kt`, `shadow/InnerShadow.kt` | 그림자 타입, `lerp(InnerShadow, InnerShadow, Float)` |
| `GlassBlendMode.kt` | 장식용 블렌드 모드 열거형 (29개, 플랫폼 `BlendMode` 와 같은 이름) |
| `Dp.kt` | `Dp` 의 `+ - * /`, `lerp(Dp)`, `DpOffset`, `lerp(DpOffset)` 추가 |
| `Backdrops.kt` | `canvasBackdrop`, `combinedBackdrop`, `withDraw` |
| `internal/Decorations.kt` | 세 장식의 그리기 (`@RequiresApi(29)`), 블렌드 모드 변환, 하이라이트 셰이더 (`@RequiresApi(33)`) |
| `internal/Colors.kt` | Compose 와 같은 반올림의 알파 교체, Oklab 색 보간 |
| `LiquidGlassDelegate.kt`, `LiquidGlassLayout.kt` | `highlight`, `shadow`, `innerShadow`, `exportedBackdrop` |
| `LayerBackdrop.kt` | 소스 컨테이너와 내보내기 배경을 함께 다루도록 `LayerSource` 로 일반화 |

테스트: `liquidglass/src/test/.../shadow/DecorationTypesTest.kt`, `liquidglass/src/androidTest/.../DecorationsTest.kt`, `parity/src/test/.../DecorationTypesParityTest.kt`. `:parity` 의 사례 정의와 두 렌더러에 P20~P33 을 더했습니다.

## 완료 판정

`Prompts/00-base.xml` 의 `code#env` 로 환경을 잡은 셸에서 마지막 코드(`091130f`) 기준으로 돌렸습니다.

| # | 명령 | 결과 |
|---|---|---|
| 1 | `sh ./gradlew :liquidglass:assembleRelease :liquidglass:lintRelease --rerun-tasks` | `BUILD SUCCESSFUL`, lint `No issues found.` |
| 2 | `grep -rn -E 'androidx\.compose\|org\.jetbrains\.compose\|com\.kyant' liquidglass/src/main` | 출력 없음 |
| 3 | `sh ./gradlew :liquidglass:connectedDebugAndroidTest` | 31개 통과 (L01~L19 의 22개, L20~L26 의 7개, L30 과 대조군 2개) |
| 4 | `sh ./gradlew :parity:connectedDebugAndroidTest` | 33개 통과 (P00~P17, P20~P33, S01) |
| 5 | release 클래스 디렉터리 `javap -c -p` 검사 | 아래 표 |
| 6 | `git status --short -- backdrop app androidApp iosApp` (와 `git diff eb4a0ea --stat -- …`) | 출력 없음 |

추가로 `sh ./gradlew :androidApp:assembleDebug` 가 성공했고, 테스트 후 `adb shell pm list packages | grep -E 'xenonclient|kyant'` 출력이 없습니다 (`:parity` 와 테스트 APK 가 지워짐).

단위 테스트 (`:liquidglass:testDebugUnitTest :parity:testDebugUnitTest --rerun-tasks`, 전부 통과):

| 테스트 | 담은 것 |
|---|---|
| `DecorationTypesTest` (4) | `code#decor-types` 의 `ensure` 둘: `lerp(InnerShadow(0.dp), InnerShadow(10.dp), 0.5f).radius == 5.dp`, 블렌드 모드가 0.49 에서 시작 쪽, 0.5 에서 끝 쪽. 그 밖에 offset·alpha 보간과 기본값 |
| `DecorationTypesParityTest` (2) | 기본 색·굵기·offset·블렌드 모드가 원본 객체와 같은지. `lerp(InnerShadow)` 를 원본과 색 8개 × 8개 × 비율 6개로 대조. 반경·offset·alpha 는 정확히 같고, 색은 채널 최대 1 차이 |
| 10번 것 3개 | `ShapeCornerRadiiTest`, `ColorControlsMatrixTest`, `ShaderStringsTest` |

`code#backdrops` 의 `ensure` 는 계측 테스트 L22, L23 입니다.

### 계측 테스트 L20~L26

| ID | 테스트 | 확인한 것 |
|---|---|---|
| L20 | `childGlassShowsTheParentsExportedBackdrop` | 읽는 유리가 없을 때 내보내기 기록 횟수 0. 자식 유리(채널 교환 효과)에 부모 표면색 `rgb(200,60,30)` 의 교환색이 보이고, 다음 프레임에도 그대로임 |
| L21 | `glassCannotShowItsOwnExportedBackdrop` | `canServe` 가 `false`, 그리면 `IllegalStateException` |
| L22 | `combinedBackdropDrawsLaterOnesOnTop` | 빨강·파랑 순서면 파랑, 순서를 바꾸면 빨강 |
| L23 | `movingGlassWithCanvasBackdropDoesNotRecord` | 이동 애니메이션 0.8초 동안 배경 기록 횟수 그대로 |
| L24 | `shadowDarkensOutsideOnly` | 아래쪽 바깥 픽셀이 어두워짐. 도형 안쪽(30px 들여서)은 그림자 없는 화면과 다른 픽셀 0 |
| L25 | `nullDecorationsMatchNoGlass` | 셋을 켰다가 `null` 로 되돌리면 유리 없는 화면과 다른 픽셀 0 |
| L26 | `decorationsDoNotMakeTheGlassRecordWhileTheBackdropScrolls` | 셋을 다 건 유리가 배경 스크롤 1초 동안 다시 기록하지 않음 |

### 동등성 수치

Compose 쪽은 이번부터 모든 사례를 `drawBackdrop` 으로 그리고, 쓰지 않는 장식은 `null` 로 넘깁니다. 그래서 P00~P17 도 다시 확인한 셈입니다. 결과는 10번과 같습니다.

비교 영역은 유리 bounds 를 64px 넓힌 사각형입니다. 그림자가 있는 사례는 `2 × radius + |offset|` 만큼, P31 은 변환 후 bounds 만큼 더 넓혔고, 화면 밖은 잘랐습니다.

| ID | 사례 | 영역 (화면 좌표) | mean(d) | p99(d) | max(d) | d > 8 |
|---|---|---|---|---|---|---|
| P00~P17 | 10번 사례 | `76,929`–`1004,1417` | 0 | 0 | 0 | 0 |
| P20 | `Highlight.Default` | `76,929`–`1004,1417` | 0 | 0 | 0 | 0 |
| P21 | `Highlight.Ambient` | 〃 | 0 | 0 | 0 | 0 |
| P22 | `Highlight.Plain` | 〃 | 0 | 0 | 0 | 0 |
| P23 | `Highlight(2.dp, 1.dp, 0.6f, Default(120f, 2f))` | 〃 | 0 | 0 | 0 | 0 |
| P24 | `Shadow.Default` | `0,786`–`1080,1560` | 0 | 0 | 0 | 0 |
| P25 | `Shadow(12.dp, (4.dp, 8.dp), 검정 0.3, 0.8f)` | `0,841`–`1080,1505` | 0 | 0 | 0 | 0 |
| P26 | `InnerShadow.Default` | `76,929`–`1004,1417` | 0 | 0 | 0 | 0 |
| P27 | `InnerShadow(8.dp, alpha = 0.6f)` | 〃 | 0 | 0 | 0 | 0 |
| P28 | P11 + `Highlight.Default` + `Shadow.Default` | `0,786`–`1080,1560` | 0 | 0 | 0 | 0 |
| P29 | 부모 유리의 내보내기 배경을 안쪽 작은 유리가 씀 | `26,789`–`1054,1557` | 0 | 0 | 0 | 0 |
| P30 | `combinedBackdrop(소스, canvasBackdrop { 반투명 사각형 })` | `76,929`–`1004,1417` | 0 | 0 | 0 | 0 |
| P31 | 스케일 1.2, Z 회전 15도, 이동 (40, −30) | `0,746`–`1080,1540` | 0.3966 | 3 | 8 | 0 |
| P32 | `onDrawBackdrop` 에서 배경 뒤에 반투명 사각형 | `76,929`–`1004,1417` | 0 | 0 | 0 | 0 |
| P33 | `RoundedRectangle(32.dp)` 에 하이라이트·그림자·안쪽 그림자 | `0,786`–`1080,1560` | 0 | 0 | 0 | 0 |
| S01 | 도형 윤곽 42조합 | — | 최대 거리 0.0 |

P20~P27 의 유리는 효과 없이 `RoundedRectangle(24.dp)` 입니다. 장식만 차이가 나게 하려는 것이고, 반경(66px)이 `min(w, h) / 2`(180px)와 달라서 하이라이트의 `cornerRadii` 차이가 드러나는 모양입니다.

P31 의 차이는 차이 그림에서 유리 안쪽 전체에 고르게 흩어진 작은 점입니다. 원본은 스케일과 회전의 역변환을 캔버스 연산으로 따로 걸고(`InverseLayerScope`), View 판은 `transformMatrixToLocal` 행렬 하나로 겁니다. 이 부동소수 계산 차이에서 오는 재표본화 차이로 보입니다. 가장자리나 굴절 위치가 어긋난 모양은 없었습니다.

그림은 사례마다 `build/reports/parity/` 에서 열어 봤습니다. 장식이 양쪽에 다 그려져 있습니다. 다만 배경이 밝게 바래 있어서 P24·P25(10% 검정 그림자)와 P26·P27(안쪽 그림자)은 눈으로는 거의 안 보입니다. 그래서 아래 돌연변이 확인을 했습니다.

### 돌연변이 확인 (커밋하지 않고 되돌림)

| 심은 버그 | 사례 | mean(d) | max(d) | d > 8 | 판정 |
|---|---|---|---|---|---|
| 안쪽 그림자 색을 투명으로 | P26 | 2.92 | 23 | 14.9% | 실패 (잡음) |
| 하이라이트 레이어의 1px 이동을 뺌 | P20 | 0.74 | 121 | 1.76% | 실패 (잡음) |
| 하이라이트 셰이더에 실제 반경(66px)을 넣음 | P20 | 0.10 | 44 | 0.42% | **통과 (못 잡음)** |
| 〃 | P21 | 0.05 | 30 | 0.22% | **통과 (못 잡음)** |
| 그림자의 `Clear` 를 뺌 | P24 | 0.001 | 4 | 0 | **통과 (못 잡음)** |
| 〃 | L24 | — | — | — | 실패 (안쪽 272,800 픽셀 다름, 잡음) |

## 완료 판정 5: API 29 이상 클래스를 참조하는 클래스

검사 방법: release 클래스 디렉터리(`liquidglass/build/intermediates/built_in_kotlinc/release/compileReleaseKotlin/classes`)의 모든 클래스에 `javap -c -p` 를 돌려 `android/graphics/(BlendMode|RenderNode|RecordingCanvas|RenderEffect|RuntimeShader)` 를 찾았습니다. 클래스 단위 `@RequiresApi` 는 `javap -v` 의 클래스 속성 `RuntimeInvisibleAnnotations` 에서 읽었습니다.

| 클래스 | 참조 | 근거 |
|---|---|---|
| `internal/BlendModesApi29` | BlendMode | `@RequiresApi(29)` |
| `internal/DecorationLayer` | BlendMode, RenderNode | `@RequiresApi(29)` |
| `internal/Decorations` | BlendMode, RecordingCanvas, RenderEffect, RenderNode | `@RequiresApi(29)`. RenderEffect 를 쓰는 `drawInnerShadow` 는 메서드에 `@RequiresApi(31)` 이 있고 호출부가 31 을 확인함 |
| `internal/GlassNodes` | RecordingCanvas, RenderNode | `@RequiresApi(29)` |
| `internal/SourceNodes` | RecordingCanvas, RenderNode | `@RequiresApi(29)` |
| `internal/LayerBackdropApi29` | RenderNode | `@RequiresApi(29)` |
| `internal/GlassEffectApi31` | RenderEffect, RenderNode | `@RequiresApi(31)` |
| `internal/RenderEffectsApi31` | RenderEffect | `@RequiresApi(31)` |
| `internal/RuntimeShadersApi33` | RenderEffect, RuntimeShader | `@RequiresApi(33)` |
| `internal/HighlightShadersApi33` | RuntimeShader | `@RequiresApi(33)` |
| `effects/LensApi33` | RenderEffect, RuntimeShader | `@RequiresApi(33)` |
| `BackdropEffectScopeImpl` | RenderEffect, RuntimeShader (필드 타입, 접근자 서술자, `RuntimeShadersApi33.obtain` 의 반환 타입) | 31 미만에서 로드되지 않습니다. 유리가 이 객체를 만드는 곳은 `LiquidGlassDelegate.obtainEffectScope()` 하나이고, `draw` 가 `isRenderEffectSupported()` 를 확인한 뒤에만 부릅니다. 위임 객체의 필드는 `BackdropEffectScopeImpl?` 타입 서술자일 뿐이라 클래스를 로드하지 않습니다 |
| `effects/BlurKt`, `effects/ColorFilterKt`, `effects/LensKt`, `effects/RenderEffectKt` | RenderEffect (모두), RuntimeShader (`RenderEffectKt`) | 효과 블록 안에서만 불립니다. `BackdropEffectScope` 는 sealed 라서 받는 쪽이 라이브러리가 만든 스코프뿐이고, 블록은 `updateEffects` 에서만 실행되는데 31 미만에서는 실행하지 않습니다. 그래서 21~30 에서는 이 함수들이 실행되지 않습니다. 사용자 코드의 람다 클래스는 로드되지만 그 안의 호출이 실행되지 않습니다. 각 함수는 첫 줄에서 31/33 을 다시 확인하고, 플랫폼 클래스 호출은 모두 `@RequiresApi` 객체(`RenderEffectsApi31`, `RuntimeShadersApi33`, `LensApi33`)를 거칩니다 |

`Highlight`, `HighlightStyle` (`Plain`, `Default`, `Ambient`), `Shadow`, `InnerShadow`, `GlassBlendMode` 는 목록에 없습니다. `LiquidGlassDelegate`, `LayerBackdrop`, `BackdropSourceDelegate` 와 그 익명 클래스도 `091130f` 뒤로는 목록에 없습니다.

이 검사로 찾은 10번의 위반은 이렇게 고쳤습니다.

- 클립·효과·내보내기 노드의 기록과 그리기를 `GlassNodes` 메서드로 옮겼습니다.
- 소스 노드 그리기를 `SourceNodes.drawBackdrop` 으로 옮겼습니다.
- `LayerSource` 인터페이스가 `RenderNode` 를 돌려주는 대신 `draw(canvas, matrix)` 를 갖게 했습니다.
- 효과 스코프는 API 31 이상에서만 만듭니다.

## 원본 동작을 그대로 옮긴 곳

| 무엇 | 원본 | 옮긴 곳 |
|---|---|---|
| **하이라이트 셰이더의 `cornerRadii` 는 항상 `min(w, h) / 2`** 입니다. `HighlightNode` 가 실제 도형 대신 캐시용 래퍼(`shapeProvider.shape`)를 넘기고, `getCornerRadii` 는 `CornerBasedShape` 가 아니면 `maxRadius` 를 돌려줍니다. 원본의 버그로 보이지만 그대로 옮겼습니다 | `HighlightModifier.kt:156~161`, `HighlightStyle.kt:115~118` | `HighlightShadersApi33.cornerRadii` (주석으로 표시) |
| 내보내기 배경은 도형으로 자르지 않습니다. 원본의 `exportedBackdrop` 기록에 클립이 없습니다 | `DrawBackdropModifier.kt:327~334` | `LiquidGlassDelegate.recordExport` |
| 그림자 레이어 크기는 `ceil(w + 4r + ox) × ceil(h + 4r + oy)` 이고, offset 이 음수면 레이어가 그만큼 줄어듭니다 | `ShadowModifier.kt:85~88` | `Decorations.drawShadow` |
| 안쪽 그림자 레이어는 `size.toInt()` 크기로 기록합니다 (`DrawScope.record` 의 기본값) | `InnerShadowModifier.kt:116` | `Decorations.drawInnerShadow` |
| 안쪽 그림자의 블러는 반경이 바뀔 때만 새로 만듭니다 | `InnerShadowModifier.kt:107~115` | 〃 |
| `Ambient` 셰이더는 각도 45도, falloff 1 로 고정입니다 | `HighlightStyle.kt:91~95` | `HighlightShadersApi33` |
| 페인트는 Compose 의 `Paint()` 와 같은 플래그(`ANTI_ALIAS`, `DITHER`, `FILTER_BITMAP`)를 씁니다 | Compose `makeNativePaint` | `ComposePaintFlags` |
| 레이어 속성은 Compose `GraphicsLayerV29` 처럼 겁니다. 알파는 노드에, 블렌드 모드는 레이어 페인트에 걸고, Offscreen 이거나 블렌드 모드가 SrcOver 가 아니거나 렌더 효과가 있으면 합성 레이어를 씁니다 | `GraphicsLayerV29.android.kt` | `DecorationLayer` |

## 지시서와 다르게 만든 곳

- **`DpOffset` 은 `io.github.xenonclient.liquidglass` 패키지에 두었습니다.** 지시서 의사코드에서는 `shadow` 패키지 주석 아래에 있었습니다. `Dp` 와 같은 단위 타입이고, Compose 도 `ui.unit` 에 둡니다.
- **블렌드 모드 타입 이름은 `GlassBlendMode` 입니다** (지시서가 실행자에게 맡긴 부분). 29 이상 전용 객체 `BlendModesApi29` 에서 플랫폼 `BlendMode` 로 바꿉니다.
- **`HighlightStyle` 에 `createShader` 가 없습니다.** 원본은 스타일이 자기 런타임 셰이더를 줄 수 있습니다. 하지만 그 메서드를 두면 반환 타입 때문에 `HighlightStyle` 구현 클래스가 `RuntimeShader` 를 참조하게 되고, 완료 판정 5 가 실패합니다. `Default` 와 `Ambient` 의 셰이더는 라이브러리 안에서 만들고, 사용자 정의 스타일은 단색으로 그립니다. 대응표에도 적었습니다.
- **`lerp(InnerShadow)` 의 색 보간은 표준 sRGB↔Oklab 식입니다.** Compose 는 D50 연결 공간과 근사 세제곱근을 거칩니다. 원본과 대조해서 채널 최대 1 차이를 확인했습니다. 정확히 같지는 않습니다.
- **foreground 는 클립 노드 바로 뒤, 하이라이트 앞에 그립니다.** 10번에서 foreground 를 클립 노드 밖으로 뺐기 때문에 이번에 순서를 정해야 했습니다. 원본에서는 클릭 표시가 클립 레이어 안에 있으므로 하이라이트 아래에 두었습니다.
- **내보내기 배경은 한 번 읽힌 뒤로 계속 기록합니다.** 지시서는 "처음 읽을 때부터 기록한다. 아무도 읽지 않으면 기록하지 않는다" 입니다. 읽는 쪽이 사라졌는지는 알 수 없어서, 한 번도 읽히지 않으면 기록하지 않는 데까지만 했습니다 (L20 이 기록 횟수 0 을 확인합니다).
- **내보내기 배경의 순환 검사는 두 단계입니다.** 유리 자신이면 순환입니다. 그 밖에는 내보내는 유리의 배경을 그 유리가 그릴 수 없으면 순환으로 봅니다. 내보내기에 그 유리의 배경 레이어가 들어 있기 때문입니다. 예를 들어 소스 안에 있는 유리가, 그 소스를 배경으로 쓰는 유리의 내보내기를 쓰면 순환입니다. 내보내기끼리 서로를 쓰는 경우는 재진입 표시로 끊고 순환으로 판정합니다. 이 두 번째 규칙은 계측 테스트가 없습니다.
- **위치 추적을 일반화했습니다.** 10번은 `LayerBackdrop` 하나만 소스→유리 행렬로 추적했습니다. 이제 배경 안의 모든 `LayerBackdrop`(조합·감싼 것 포함)을 모읍니다. 유리의 전역 행렬과 각 소유 뷰의 붙음 여부·전역 행렬을 비교합니다. API 31 우회도 같은 목록의 손상 횟수 합을 봅니다.
- **장식은 API 29 이상, 하드웨어 캔버스에서만 그립니다.** 소프트웨어 캔버스에서는 그리지 않습니다 (배경과 같은 처리).

## 원본 공개 API 대응표

원본 `backdrop/src/commonMain` 의 공개 선언입니다 (`internal`, `private` 제외).

| 원본 | View 판 | 비고 |
|---|---|---|
| `interface Backdrop { isCoordinatesDependent; DrawScope.drawBackdrop(density, coordinates, layerBlock) }` | `interface Backdrop { isCoordinatesDependent; drawBackdrop(scope: BackdropDrawScope); canServe(glass) }` | 좌표는 `scope.glass` 로, 변환은 host 속성으로. `canServe` 는 새로 더함 (P9) |
| `sealed interface BackdropEffectScope : Density` (`size`, `layoutDirection`, `shape`, `padding`, `renderEffect`) | `sealed interface BackdropEffectScope` (`density`, `width`, `height`, `layoutDirection: Int`, `shape`, `padding`, `renderEffect`, `Dp.toPx()`) | `Density` 의 `fontScale`, `sp` 변환은 만들지 않음. 효과에서 쓰지 않음 |
| `sealed interface RuntimeShaderCache { obtainRuntimeShader }` | 같음, 반환 타입 `android.graphics.RuntimeShader` | `@RequiresApi(33)` |
| `interface RuntimeShader` (uniform 설정 메서드 11개), `expect fun RuntimeShader(String)`, `RuntimeShader.asComposeShader()` | 만들지 않음 | KMP 래퍼. `android.graphics.RuntimeShader` 를 그대로 씀 (10번 §5) |
| `expect fun isRenderEffectSupported()`, `isRuntimeShaderSupported()` | `internal` | 공개하지 않음. 사용자는 `Build.VERSION.SDK_INT` 를 직접 봄 |
| `Modifier.drawBackdrop(backdrop, shape, effects, highlight, shadow, innerShadow, layerBlock, exportedBackdrop, onDrawBehind, onDrawBackdrop, onDrawSurface, onDrawFront)` | `LiquidGlassDelegate` / `LiquidGlassLayout` 의 프로퍼티 `backdrop`, `shape`, `effects`, `highlight`, `shadow`, `innerShadow`, `exportedBackdrop`(읽기 전용), `onDrawBehind`, `onDrawBackdrop`, `onDrawSurface`, `onDrawFront` | 장식 기본값이 `null` (§1). `layerBlock` 은 host 의 변환 속성 (P6). `exportedBackdrop` 은 인자가 아니라 유리가 갖고 내줌 (§3) |
| `Modifier.drawPlainBackdrop(...)` | 같은 프로퍼티에서 `highlight`, `shadow` 를 `null` 로 둔 상태 (기본값) | |
| `Modifier.layerBackdrop(backdrop)` | `BackdropSourceDelegate` / `BackdropSourceLayout` | |
| `rememberLayerBackdrop(graphicsLayer, onDraw)`, `class LayerBackdrop(graphicsLayer)` | `BackdropSourceDelegate.backdrop`, `onDraw` / `BackdropSourceLayout.onDrawBackdropSource`. `class LayerBackdrop` (생성자 internal) | `graphicsLayer` 프로퍼티는 없음 |
| `rememberBackdrop(backdrop, onDraw)` | `Backdrop.withDraw(onDraw)` | |
| `rememberCanvasBackdrop(onDraw)` | `canvasBackdrop(onDraw)` | |
| `rememberCombinedBackdrop(b1, b2)`, `(b1, b2, b3)`, `(vararg)` | `combinedBackdrop(vararg)` | 개수별 오버로드는 하나로 합침 |
| `emptyBackdrop()` | `emptyBackdrop()` | |
| `effects/`: `blur`, `colorFilter`, `opacity`, `colorControls`, `vibrancy`, `lens`, `effect`, `runtimeShaderEffect` | 같은 이름과 인자. `blur`, `lens` 에 `Dp` 오버로드 추가 (P7) | 타입은 플랫폼 타입 (`Shader.TileMode`, `android.graphics.ColorFilter`, `RenderEffect`) |
| `data class Highlight(width, blurRadius, alpha, style)` + `Default`, `Ambient`, `Plain` | 같음 | |
| `interface HighlightStyle { color; blendMode; createShader }` + `Plain`, `Default`, `Ambient`, 동반 객체 셋 | 같음, 단 `createShader` 없음. `color` 는 `@ColorInt Int`, `blendMode` 는 `GlassBlendMode` | `createShader` 를 뺀 이유는 위 "다르게 만든 곳" |
| `data class Shadow(radius, offset, color, alpha, blendMode)` + `Default` | 같음 | `color: @ColorInt Int`, `blendMode: GlassBlendMode` |
| `data class InnerShadow(...)` + `Default`, `lerp(InnerShadow, InnerShadow, Float)` | 같음 | 색 보간 차이 최대 1 |
| 원본이 쓰는 Compose 타입 `Dp`, `DpOffset`, `Shape`, `BlendMode` | `Dp`, `DpOffset`, `shapes.Shape`, `GlassBlendMode` | |
| shapes 1.2.1 (원본이 의존하는 별도 라이브러리) | `shapes` 패키지. `lerp`, `copy`, `RoundedRectangularShape` 는 만들지 않음 (10번, 30·40번이 판단) | |

## 확인한 것

폰(2201116SG, API 33)에서 실제로 돌려 통과한 것만 적습니다.

- 위 완료 판정 1~6, 단위 테스트 18개, 계측 테스트 31개, 동등성 33개.
- 돌연변이 확인 표의 결과.
- 바이트코드 검사 결과 (빌드 산출물로 확인).

## 확인하지 못한 것

폰이 API 33 하나뿐이라 아래는 실행하지 않았습니다.

- **API 31~32**: 하이라이트는 셰이더 없이 단색이어야 합니다 (`isRuntimeShaderSupported()` 가 거짓이라 페인트에 셰이더를 걸지 않음). 그림자와 안쪽 그림자는 그려져야 합니다. 실행해 보지 않았습니다.
- **API 31 우회**: 손상 횟수를 조합·감싼 배경과 내보내기 배경까지 모으도록 바꿨습니다. 실행 검증은 여전히 없습니다.
- **API 29~30**: 그림자와 단색 하이라이트만 그려지고 안쪽 그림자는 없어야 합니다 (`drawInnerShadow` 는 31 확인 뒤에만 부름). 실행해 보지 않았습니다.
- **API 21~28**: 장식을 그리지 않습니다 (하드웨어 경로 자체가 29 이상). `Highlight()`, `Shadow()`, `InnerShadow()`, `HighlightStyle.*` 생성은 바이트코드 검사로 API 29 이상 클래스를 참조하지 않는 것을 확인했습니다. 실제 기기에서 만들어 보지는 않았습니다.
- 내보내기끼리 서로를 쓰는 순환, 소스 안 유리가 바깥 유리의 내보내기를 쓰는 순환의 판정. 테스트가 없습니다.
- 장식의 소프트웨어 캔버스 경로 (그리지 않는 것까지만 코드로 확인).

## 사용자가 확인할 것

1. **하이라이트 `cornerRadii`.** 원본 동작을 그대로 옮겼습니다. 고칠지 정해 주세요. 고치면 P20·P21·P23·P33 의 `max(d)` 가 30~44 로 커지지만, 지금 통과 기준(`mean ≤ 1.0`, `d > 8` 이 0.5% 이하)은 넘어갑니다 (P20 0.42%, P21 0.22%). 지시서는 "어긋난다" 고 예상했는데, 기준으로는 잡히지 않습니다. 모서리처럼 좁은 곳의 차이를 잡으려면 장식 사례에 `max(d)` 기준을 따로 두는 방법이 있습니다. 기준을 바꾸는 일이라 손대지 않았습니다.
2. **P24 의 판별력.** 그림자의 `Clear` 누락은 P24 로는 잡히지 않고 L24 만 잡습니다. P24 에 투명한 유리 사례를 더할지 정해 주세요.
3. **P31 의 잔차.** `mean 0.40`, `max 8` 로 통과하지만 0 이 아닙니다. 위에 적은 원인 추정이 맞는지 차이 그림(`build/reports/parity/P31-diff8x.png`)으로 확인해 주세요.
4. **10번의 L14 측정 범위 질문**은 아직 답을 받지 않았습니다 (`Prompts/10-library-core.report.md` 의 "사용자가 확인할 것" 1).
