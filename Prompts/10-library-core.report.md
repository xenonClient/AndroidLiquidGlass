# 10 라이브러리 코어 — 보고서

## 결론

`:liquidglass` 코어가 원본(Compose 판)과 폰에서 픽셀 단위로 같게 그려집니다. 동등성 사례 P00~P17 은 전부 `max(d) = 0` 이고, 도형 윤곽 S01 도 256점 샘플의 최대 거리가 0 입니다. 계측 테스트 L01~L19, L30, L31 도 전부 통과했습니다.

지시서와 다르게 만든 곳이 두 군데 있습니다.

- **위임 객체에 진입점 `onDrawForeground` 를 더했습니다.** L30 에서 host 의 foreground 리플이 보이지 않는 문제가 나왔고, 사용자가 이 방법을 골랐습니다. 제약 1 의 위임 모양이 바뀌었습니다 (진입점 하나 추가).
- **소스의 backdrop 노드가 비어 있으면 유리가 그릴 때 다시 기록합니다.** L10, L12 를 처음 돌렸을 때 실패하면서 드러난 버그를 고친 것입니다. 원본 Compose 의 `GraphicsLayer.recreateDisplayListIfNeeded` 와 같은 처리입니다.

L14 의 RMSE 는 F31 과 같은 방식(화면 전체 영역)으로 재서 통과했습니다. 유리 영역만 따로 재면 기준 0.02 를 넘습니다. 판단이 필요한 부분이라 아래 "사용자가 확인할 것"에 적었습니다.

## 만든 것

### 커밋

| 커밋 | 내용 |
|---|---|
| `bb01f80` | build: `:liquidglass`, `:parity` 모듈 뼈대, 버전 카탈로그와 settings 에 줄 추가 (§1) |
| `9c3c5cb` | `Dp`, 도형, 연속 곡률 모서리 (§2) |
| `24a037d` | `Backdrop`, `LayerBackdrop`, 소스 위임 객체와 `BackdropSourceLayout` (§3) |
| `e087a6f` | 효과 DSL, 셰이더 이식, 셰이더 대조 테스트 (§5) |
| `35ab300` | 유리 위임 객체와 `LiquidGlassLayout`, API 계층 분기, API 31 우회 (§4, §6) |
| `5add690` | fix: HWUI 가 버린 backdrop 노드를 다시 기록 |
| `580655f` | 계측 테스트 L01~L19, L31 (§7) |
| `c9861a9` | fix: host 의 foreground 를 기록 노드 밖에서 그림 (L30, 사용자 선택) |
| `e7b10c6` | 계측 테스트 L30 |
| `98adf42` | 동등성 하네스와 S01 (§8) |
| `3944e38` | style: Compose 패키지 이름이 들어간 주석 문구 수정 (완료 판정 2) |

§6 은 따로 커밋하지 않았습니다. 계층 분기가 §3~§5 코드 곳곳에 들어가고, API 31 우회는 유리 위임 객체 안에 있어서 §4 커밋에 같이 들어갔습니다.

### 파일

`:liquidglass` (`liquidglass/src/main/kotlin/io/github/xenonclient/liquidglass/`)

| 파일 | 내용 |
|---|---|
| `Dp.kt` | `Dp` 값 클래스, `Int.dp`, `Float.dp` |
| `Backdrop.kt` | `Backdrop` 인터페이스(`canServe` 포함), `emptyBackdrop()`, `BackdropDrawScope` |
| `LayerBackdrop.kt` | 소스 노드를 참조로 그리는 배경. 순환 검사, 위치 추적용 행렬 |
| `BackdropSourceDelegate.kt`, `BackdropSourceLayout.kt` | 소스 컨테이너 |
| `LiquidGlassDelegate.kt`, `LiquidGlassLayout.kt` | 유리 |
| `BackdropEffectScope.kt` | `RuntimeShaderCache`, `BackdropEffectScope` 와 구현 |
| `effects/Blur.kt`, `ColorFilter.kt`, `Lens.kt`, `RenderEffect.kt` | 효과 DSL |
| `shapes/*.kt` | `Shape`, `Rectangle`, `RoundedRectangle`, `UnevenRoundedRectangle`, `Capsule`, `RectangleCornerRadii`, `RoundedCornerStyle`, 곡선 수학 |
| `internal/Shaders.kt` | AGSL 문자열 넷 (글자 그대로 이식) |
| `internal/SourceNodes.kt`, `GlassNodes.kt`, `RenderEffects.kt`, `Platform.kt` | API 29/31/33 클래스를 건드리는 코드를 모은 `@RequiresApi` 클래스, SDK 판정 |

테스트: `liquidglass/src/test/` (단위 테스트 2개 파일), `liquidglass/src/androidTest/` (`GlassRenderingTest`, `RippleForegroundTest`, `TestSupport`).

`:parity` (`parity/src/`): `ParityCases.kt`(사례 정의, 유일한 출처), `ComposeRenderer.kt`, `ViewRenderer.kt`, `ParityBackground.kt`, `ParityActivity.kt`, `androidTest/ParityTest.kt`, `androidTest/ShapeOutlineParityTest.kt`, `test/ShaderStringsTest.kt`. 결과 그림은 `collectParityReports` 작업이 `build/reports/parity/` 로 모읍니다.

## 완료 판정

`Prompts/00-base.xml` 의 `code#env` 로 환경을 잡은 셸에서 아래를 실제로 돌렸습니다. 마지막 회차는 모든 수정을 마친 `3944e38` 기준입니다.

| # | 명령 | 결과 |
|---|---|---|
| 1 | `sh ./gradlew :liquidglass:assembleRelease :liquidglass:lintRelease --rerun-tasks` | 성공. lint 보고서 `No issues found.` (`NewApi` error, `abortOnError`) |
| 2a | `sh ./gradlew -q :liquidglass:dependencies --configuration releaseRuntimeClasspath \| grep -i -E 'compose\|kyant'` | 출력 없음. 런타임 의존은 `kotlin-stdlib` 와 `androidx.annotation:annotation:1.10.0` 뿐 |
| 2b | `grep -rn -E 'androidx\.compose\|org\.jetbrains\.compose\|com\.kyant' liquidglass/src/main` | 출력 없음 (처음엔 주석 세 줄이 걸려서 `3944e38` 로 문구를 바꿈) |
| 3 | `sh ./gradlew :parity:testDebugUnitTest` (`ShaderStringsTest`) | 통과. 다섯 상수 모두 원본과 같음 (아래 표) |
| 4 | `sh ./gradlew :liquidglass:connectedDebugAndroidTest` | 24개 통과, 실패 0 |
| 5 | `sh ./gradlew :parity:connectedDebugAndroidTest` / `ls build/reports/parity/` | 19개 통과, 실패 0. 파일 73개 (사례마다 그림 3장과 수치, S01 수치) |
| 6 | `git status --short -- backdrop app androidApp iosApp` / `git diff eb4a0ea --stat -- …` | 둘 다 출력 없음 |
| 7 | `sh ./gradlew :androidApp:assembleDebug` | `BUILD SUCCESSFUL` |

단위 테스트(`sh ./gradlew :liquidglass:testDebugUnitTest --rerun-tasks`)도 돌렸습니다. `code#shapes`, `code#effects` 의 `ensure` 를 옮긴 것입니다.

| 테스트 | 담은 `ensure` | 결과 |
|---|---|---|
| `ShapeCornerRadiiTest` (8개) | `Capsule` 200×100 → `[50,50,50,50]`, `RoundedRectangle(32.dp)` 40×40 → `[20,20,20,20]`, `Rectangle` → 0 넷. 그 밖에 밀도, RTL 뒤집기, 클램프, 경로만 있는 도형의 `null` | 통과 |
| `ColorControlsMatrixTest` (3개) | `colorControlsMatrix(0,1,1)` 이 항등 4×5, `[0]` 이 `0.213 * -0.5 + 1.5` 와 1e-6 안. 밝기·대비가 이동 열에 들어가는지 | 통과 |

셰이더 대조 결과 (`ShaderStringsTest`, 컴파일된 상수를 리플렉션으로 비교. 문자열 템플릿이 이미 펼쳐진 값입니다):

| 상수 | 길이 | 결과 |
|---|---|---|
| `RoundedRectSDF` | 955 | 같음 |
| `RoundedRectRefractionShaderString` | 1924 | 같음 |
| `RoundedRectRefractionWithDispersionShaderString` | 3225 | 같음 |
| `DefaultHighlightShaderString` | 1560 | 같음 |
| `AmbientHighlightShaderString` | 1567 | 같음 |

### 동등성 수치

비교 영역은 유리 bounds 를 사방 64px 넓힌 사각형입니다 (화면 좌표 `76,929`–`1004,1417`, 452,864 픽셀). 유리는 모든 사례가 800×360 이고 콘텐츠 기준 (140, 900) 에 있습니다. 기기 밀도는 2.75 입니다.

| ID | 사례 | mean(d) | p99(d) | max(d) | d > 8 비율 |
|---|---|---|---|---|---|
| P00 | 유리 없음 | 0.0000 | 0 | 0 | 0 |
| P01 | `Rectangle`, 효과 없음 | 0.0000 | 0 | 0 | 0 |
| P02 | `blur(2.dp)` | 0.0000 | 0 | 0 | 0 |
| P03 | `blur(16.dp)` | 0.0000 | 0 | 0 | 0 |
| P04 | `vibrancy()` | 0.0000 | 0 | 0 | 0 |
| P05 | `colorControls(0.2, 1.2, 1.5)` | 0.0000 | 0 | 0 | 0 |
| P06 | `opacity(0.5f)` | 0.0000 | 0 | 0 | 0 |
| P07 | `Capsule` + `lens(12, 24)` | 0.0000 | 0 | 0 | 0 |
| P08 | `RoundedRectangle(32)` + `lens(16, 32)` | 0.0000 | 0 | 0 | 0 |
| P09 | P08 + `depthEffect` | 0.0000 | 0 | 0 | 0 |
| P10 | P07 + `chromaticAberration` | 0.0000 | 0 | 0 | 0 |
| P11 | LiquidButton 조합 | 0.0000 | 0 | 0 | 0 |
| P12 | `RoundedRectangle(32, Circular)` + `blur(8)` | 0.0000 | 0 | 0 | 0 |
| P13 | `UnevenRoundedRectangle(8, 24, 48, 16)` + `lens(8, 16)` | 0.0000 | 0 | 0 | 0 |
| P14 | `blur(4)` + `AlphaMask` | 0.0000 | 0 | 0 | 0 |
| P15 | P11 + Hue 틴트와 0.75 틴트 | 0.0000 | 0 | 0 | 0 |
| P16 | `blur(8, DECAL)` | 0.0000 | 0 | 0 | 0 |
| P17 | `vibrancy; blur(8); lens(24, 24)` | 0.0000 | 0 | 0 | 0 |

P00 은 위 영역 말고 콘텐츠 영역 전체도 비교해서 0 이었습니다. 처음에는 화면 아래 제스처 핸들(시스템 UI, `391,2360`–`687,2372`)에서 차이가 났습니다. 그래서 시스템 바 인셋을 빼고 비교하도록 테스트를 고쳤습니다.

S01 은 `Rectangle`, `Capsule` (두 스타일), `RoundedRectangle(32)` (두 스타일), `UnevenRoundedRectangle(8, 24, 48, 16)` (두 스타일)을 800×360, 300×300, 117×513 에서 LTR, RTL 로 비교했습니다. 42개 조합 모두 최대 거리 0.0, 경로 길이도 0.01 안에서 같습니다.

그림은 사례마다 `build/reports/parity/` 에서 직접 열어 봤습니다. 양쪽 다 유리가 실제로 그려져 있고 효과도 걸려 있습니다 (P03 블러, P07~P13 굴절, P14 아래로 갈수록 투명해지는 마스크, P15 파란 틴트, P16 DECAL 가장자리). 수치는 통과했는데 눈으로 다른 사례는 없었습니다. 다만 P01, P06 은 유리가 배경과 구분되지 않는 사례라 그림만으로는 아무것도 확인할 수 없습니다.

### 하네스가 틀린 것을 잡는지 (돌연변이 확인)

전부 0 이 나와서 하네스가 둔한 것은 아닌지 따로 확인했습니다. `<constraints>` 의 "조용히 깨지는 곳"을 일부러 심고 해당 사례만 돌린 뒤 되돌렸습니다. 커밋하지 않았습니다.

| 심은 버그 | 사례 | mean(d) | max(d) | d > 8 비율 | 판정 |
|---|---|---|---|---|---|
| `refractionAmount` 부호를 양수로 | P07 | 5.31 | 252 | 7.9% | 실패 |
| 〃 | P08 | 7.73 | 252 | 12.5% | 실패 |
| `cornerRadii` 순서를 뒤섞음 | P13 | 1.48 | 252 | 2.0% | 실패 |
| `createChainEffect` 인자 순서를 바꿈 | P11 | 1.03 | 96 | 3.5% | 실패 |
| 〃 | P17 | 3.23 | 41 | 10.4% | 실패 |
| 유리가 패딩을 무시함 | P16 | 3.26 | 126 | 5.9% | 실패 |
| `lens` 가 패딩을 줄이지 않음 | P17 | 2.61 | 15 | 4.6% | 실패 |
| `blur` 가 패딩을 키우지 않음 | P16 | 3.26 | 126 | 5.9% | 실패 |

P17 은 "유리가 패딩을 무시함"과 "`blur` 가 패딩을 키우지 않음"을 잡지 못했습니다 (0). `blur(8.dp)` 가 만든 22px 패딩을 `lens(24.dp)` 가 66px 만큼 줄여서 마지막 패딩이 0 이 되기 때문입니다. 이 두 버그는 P16 이 잡습니다.

## 확인한 것

폰(2201116SG, Android 13 / API 33)에서 실제로 돌려서 통과한 것만 적습니다.

- 계측 테스트 24개. 수치가 남는 것만 옮깁니다.
  - L04: 배경을 `scrollTo` 로 초당 1000px 스크롤하는 동안 유리의 배경 기록 횟수가 늘지 않았습니다. 같은 기간 소스는 118 → 214 번 기록됐습니다. 안쪽 열과 바깥 열은 두 시점 모두 같았습니다.
  - L05: `translationY` 로 움직일 때는 소스도 다시 기록되지 않았습니다 (1 → 1).
  - L07: 두 방법으로 확인했습니다. 하나는 붙이지 않은 상태에서 `RecordingCanvas` 에 직접 그리게 해 `IllegalStateException` 과 메시지에 두 뷰 이름이 들어가는지 봤습니다. 다른 하나는 창 안에 넣고 부모가 예외를 잡게 해서, 예외가 나고 프로세스가 계속 그리는지 봤습니다.
  - L14: 다른 픽셀 52,368개, 콘텐츠 영역 RMSE 0.0106 (F31 실증은 52,364개, RMSE 0.0095).
  - L30: 누르는 동안 유리 영역 340,000픽셀, 소스 쪽 648,000픽셀이 바뀌었습니다. 같은 리플을 일반 `FrameLayout` 에 건 대조군 테스트도 같이 통과했습니다.
  - L31: `ActivityScenario.moveToState(CREATED)` 로 창을 멈췄다가 되돌린 뒤에도 유리가 채널 교환 효과를 건 배경을 정확히 보여 줬습니다.
- 지시서 목록에 없는 테스트를 하나 더했습니다 (`glassShowsTheBackdropAfterBeingHidden`). 아래 "고친 버그" 의 회귀 방지용입니다.
- 동등성 P00~P17, S01. 셰이더 문자열 대조. 단위 테스트 11개.
- lint `NewApi` 0건. Compose 의존과 import 없음. 기존 모듈 변경 없음. 원본 카탈로그 빌드 성공.
- 폰 정리: 테스트가 끝난 뒤 `adb shell pm list packages | grep -E 'xenonclient|kyant'` 출력이 없습니다. `:parity` 와 테스트 APK 는 남아 있지 않습니다.

## 확인하지 못한 것

폰이 API 33 하나뿐이라 아래는 실행해 보지 않았습니다. 코드와 lint 로만 확인했습니다.

- **API 31~32**: `blur` 와 색 필터 계열만 걸리고 `lens`, `runtimeShaderEffect` 는 아무것도 하지 않아야 합니다. 경로 윤곽은 `Outline.canClip()` 이 `false` 라서 `canvas.clipPath` 로 자르는 분기를 탑니다 (F18). 둘 다 실행해 보지 않았습니다.
- **API 31 우회 (F21)**: `SDK_INT == 31` 이고 배경이 `LayerBackdrop` 이면, 유리가 pre-draw 때 소스의 손상 횟수(`damageGeneration`)가 바뀌었는지 보고 효과 블록을 다시 실행해 새 `RenderEffect` 를 겁니다. 소스는 기록할 때와 `onDescendantInvalidated` 에서 횟수를 올립니다. 주석에 HWUI 커밋 `f49068f09485` 와 "Not verified on a device" 를 적었습니다. 실행 검증은 하지 않았습니다.
- **API 29~30**: 효과 없이 배경 레이어만 그립니다. 효과 블록 자체를 실행하지 않습니다 (원본과 같음). 경로 윤곽은 30 에서 `Outline.setPath`, 29 에서 볼록할 때만 `setConvexPath` 를 쓰고 나머지는 `clipPath` 로 자릅니다 (Compose 의 `updatePathOutline` 과 같은 분기). 실행해 보지 않았습니다.
- **API 21~28**: `RenderNode` 를 만들지 않고, 도형 클립, `onDrawBehind`, `onDrawSurface`, host 의 그림, `onDrawFront` 만 그립니다. 이 계층에서 실행되는 생성자는 `SourceNodes`, `GlassNodes` 를 만들지 않도록 `isRenderNodeSupported()` 로 막았습니다. 실행해 보지 않았습니다.
- `onDrawForeground` 는 API 23 에 생긴 메서드라 21~22 에서는 프레임워크가 부르지 않습니다. 이 경우 foreground 는 원래대로 `draw()` 안에서 그려집니다. 실행해 보지 않았습니다.
- API 34 이상, Dialog·Popup 같은 다른 창, SurfaceView·TextureView·WebView 가 든 배경, 유리 위의 유리.
- L06 은 예외가 없는지만 봤습니다. 소프트웨어 캔버스에 그린 그림의 모양은 확인하지 않았습니다.

## 지시서와 다르게 만든 곳

### 위임 객체에 `onDrawForeground` 진입점 추가 (사용자 선택)

L30 을 처음 돌렸을 때 예외는 나지 않았지만 리플이 보이지 않았습니다 (유리 0, 소스 0 픽셀). F46 은 예외를 예상했는데, 실제로는 조용히 사라졌습니다.

- `RippleAnimationSession.useRTAnimations` (`RippleAnimationSession.java:105~110`) 가 `RecordingCanvas.mNode.isAttached()` 를 봅니다. `RenderNode(name)` 로 만든 노드는 애니메이션 호스트가 없어서 소프트웨어 애니메이터로 빠집니다.
- 그런데 `RippleDrawable.drawPatterned` (`RippleDrawable.java:889, 939~945`) 는 하드웨어 캔버스에서 여전히 `CanvasProperty` 로 그립니다. 그래서 진행값이 0 에 머뭅니다.
- host 의 foreground 만 해당합니다. background 리플은 `View.drawBackground` 의 전용 노드로, 자식 리플은 자식 노드로 그려지므로 정상입니다.

선택지는 "foreground 진입점 추가", "미지원으로 문서화", "숨김 API `RenderNode.create(name, AnimationHost)`", "중단" 넷이었고 사용자가 첫 번째를 골랐습니다.

지금은 두 위임 객체 모두 `onDrawForeground(canvas, superOnDrawForeground)` 를 받습니다. 기록하는 동안 foreground 를 미뤄 두었다가, 기록이 끝나면 view 시스템이 넘긴 캔버스(애니메이션 호스트가 있는 host 자신의 노드)에 그립니다. 유리 쪽은 그 캔버스에서 도형으로 자릅니다. 이 결정에는 대가가 셋 있습니다.

- 바인딩이 넘겨야 할 메서드가 하나 늘었습니다. 넘기지 않으면 예전처럼 foreground 가 기록 노드에 들어가고 리플이 보이지 않습니다.
- 유리에서 foreground 가 `onDrawFront` 위에 그려집니다. 원본에서 클릭 표시는 클립 레이어 안, `onDrawFront` 아래입니다.
- 소스의 foreground(스크롤 바 포함)는 유리에 비치지 않습니다.

두 가지 모두 KDoc 에 적었습니다.

### HWUI 가 버린 backdrop 노드를 다시 기록 (버그 수정)

L10, L12 를 처음 돌렸을 때 실패했고, 원인은 같았습니다.

소스는 노드를 둘 씁니다. 화면에는 `content` 노드를 그리고, 유리는 `onDraw` 훅으로 감싼 `backdrop` 노드를 참조합니다. 이렇게 나눈 것은 원본처럼 `onDraw` 로 깐 배경색이 화면에는 나오지 않게 하려는 것입니다. 그런데 `backdrop` 노드는 유리만 참조하므로, 유리가 잠깐 `INVISIBLE` 이 되면 참조하는 부모가 없어지고 HWUI 가 display list 를 버립니다 (F22). 유리가 다시 보여도 소스가 다시 기록되기 전까지는 빈 노드를 참조해서 유리가 투명해집니다.

`LayerBackdrop.drawBackdrop` 이 그릴 때 `backdrop` 노드에 display list 가 없으면 감싸는 노드만 다시 기록하도록 고쳤습니다. 원본 Compose 의 `GraphicsLayer.recreateDisplayListIfNeeded` 가 같은 상황을 같은 방법으로 처리합니다.

이 버그는 L01 형식의 판정("유리 없는 화면과 같다")으로는 드러나지 않습니다. 유리가 투명해도 화면이 같기 때문입니다. L08, L09, L12, L18, L31 과 추가한 회귀 테스트는 채널 교환 효과를 걸어서 "투명한 유리"와 "제대로 그린 유리"를 구분합니다.

### 그 밖에

- `Backdrop.canServe` 의 기본 구현은 `true` 이고, `LayerBackdrop` 은 유리가 소스 자신이거나 그 자손이면 `false` 를 돌려줍니다. 유리는 그리기 전에 `canServe(host)` 를 묻고 `false` 면 두 뷰를 적은 `IllegalStateException` 을 던집니다.
- 위치 추적은 `LayerBackdrop` 이면 소스→유리 행렬을, 그 밖의 좌표 의존 배경이면 유리의 전역 행렬을 비교합니다. 소프트웨어 캔버스로 그릴 때도 행렬을 기록해 두어서, 다시 그려도 바뀌지 않는 경우 매 프레임 무효화하는 루프가 생기지 않게 했습니다.
- `colorControlsMatrix` 는 `internal` 입니다. 공개 API 를 늘리지 않으려고 했습니다. 카탈로그가 필요하면 30번에서 공개로 바꾸면 됩니다.
- `RuntimeShader`, `RenderEffect` 를 건드리는 호출은 `RuntimeShadersApi33`, `RenderEffectsApi31`, `LensApi33` 같은 `@RequiresApi` 객체로 옮겼습니다. `effects/*.kt` 의 분기와 계산 순서는 원본과 줄 단위로 같습니다.
- 셰이더 대조는 별도 스크립트 대신 `:parity` 의 JVM 단위 테스트로 만들었습니다. 컴파일된 상수를 비교하므로 템플릿까지 펼친 결과를 봅니다. `:parity` 를 지우는 50번에서 함께 없어집니다.
- 지시서가 도형을 정하지 않은 P02~P06, P16 은 `Rectangle`, P17 은 `Capsule` 로 했습니다.
- 도형 수학의 원본 파일(shapes 1.2.1)에는 저작권 머리말이 없습니다. 그래서 "Originally from io.github.kyant0:shapes:1.2.1 …, by Kyant." 와 Apache-2.0 문구, 고친 내용 한 줄을 적었습니다. 저작 연도는 원본에 없어서 적지 않았습니다. `Shaders.kt` 는 원본 머리말(Copyright 2025 Kyant)을 그대로 두고 고친 내용을 덧붙였습니다.

## 사용자가 확인할 것

1. **L14 의 RMSE 측정 범위.** 지시서는 "유리 없는 화면과의 RMSE 가 0.02 이하 (F31)" 입니다. F31 의 0.0095 는 화면 전체(1080×2100)에서 잰 값이라 같은 방식으로 콘텐츠 영역 전체에서 쟀고 0.0106 이 나왔습니다. 확대된 유리 영역만 따로 재면 0.0226 이라서 0.02 를 넘습니다. 다른 픽셀 수는 F31 과 거의 같고(52,368 대 52,364), 차이는 무늬 경계의 재표본화뿐입니다. 이 해석이 맞는지 판단해 주세요. 유리 영역 기준이 맞다면 기준값을 정할 때 F31 의 측정 범위를 다시 정해야 합니다.
2. **`onDrawForeground` 의 대가.** 유리에서 foreground 가 `onDrawFront` 위로 올라가고, 소스의 foreground 는 유리에 비치지 않습니다. 30·40번 카탈로그나 Lynx 바인딩에서 문제가 되는지 봐 주세요.
3. **동등성 그림.** `build/reports/parity/` 의 `PNN-compose.png`, `PNN-view.png`, `PNN-diff8x.png` 입니다. 배경 무늬가 방사형 그라디언트 때문에 가운데가 밝게 바래 있어서, P04(채도) 같은 사례는 눈으로 차이를 보기 어렵습니다. 수치상으로는 같습니다.
4. **API 33 미만 계층과 API 31 우회.** 해당 기기나 에뮬레이터에서 한 번 돌려 볼 기회가 있으면 `:liquidglass:connectedDebugAndroidTest` 를 그대로 돌리면 됩니다. 다만 대부분의 판정이 API 33 의 렌더링을 전제로 하므로, 계층별 기대값으로 판정을 따로 만들어야 합니다.
