# 40 카탈로그 남은 화면 — 보고서

## 결론

남은 화면 9개(Dialog, LockScreen, ControlCenter, Magnifier, GlassPlayground, AdaptiveLuminanceGlass, ProgressiveBlur, ScrollContainer, LazyScrollContainer)와 이 화면들이 쓰는 유틸을 View 로 옮겼습니다. 이제 카탈로그 화면 14개가 모두 들어 있습니다.

결과는 다음과 같습니다.

- 대조 시트 21장(첫 상태 14장, 조작한 상태 7장)이 원본과 같게 보입니다. 화면 전체 `mean(d)` 는 0.15~1.47 입니다. 1을 넘는 두 장은 손가락 입력 타이밍 때문에 생긴 위치 차이입니다.
- 단위 테스트 G01·G02, 계측 테스트 C01, 라이브러리 계측 32개, 동등성 33개가 모두 통과했습니다.
- 성능은 ScrollContainer 와 ControlCenter 가 원본과 같습니다. **LazyScrollContainer 는 Janky 비율이 원본보다 10~18%p 높습니다.** 지시서 기준으로 "고쳐야 할 차이"입니다. 원인을 좁혀 봤지만 고치지 못했습니다. 사용자와 상의해서 알려진 차이로 남기기로 했습니다 (아래 "한계와 사용자 선택").

대조하면서 "고쳐야 할 차이"를 여덟 개 찾았습니다. LazyScrollContainer 성능 하나를 빼고 모두 고쳤습니다.

## 만든 것

### 커밋

| 커밋 | 내용 |
|---|---|
| `6fb8290` | 유틸: `UISensor`, `SdfShader`, `TransformGestureDetector`, `Draggable`, `readBackdropLuminance`, G01·G02 |
| `a952256` | fix: SDF 텍스처 크기 전달, 인셋 리스너 여러 개 허용 |
| `383236d` | 화면: Dialog, LockScreen, ProgressiveBlur, ScrollContainer, LazyScrollContainer |
| `848892f` | 화면: Magnifier |
| `c8f28ef` | 화면: GlassPlayground, AdaptiveLuminanceGlass |
| `94afd6c` | 화면: ControlCenter, 화면 14개 전부 연결 |
| `2278e45` | 계측 테스트 C01 |
| `231f391` | 대조 스크립트에 화면 9개, 조작 상태, 성능 측정(`--perf`) 추가 |
| `2da04f3` | **fix(liquidglass)**: 장식(그림자·하이라이트·안쪽 그림자)을 입력이 바뀔 때만 다시 기록. 회귀 테스트 추가 |
| `027597c` | fix: 재활용되는 목록 항목의 레이아웃 파라미터를 다시 대입하지 않음 |
| `7ae540f` | fix: ProgressiveBlur 의 API 33 호출을 분리 객체로 옮김 (lint) |
| `5d03e29` | 대조 스크립트: 슬라이더 드래그 좌표 수정 |
| `7c12abf` | fix: ControlCenter 줄 가운데 정렬 |
| `740ee5c` | fix: 글자 줄바꿈을 `BasicText` 처럼 단순 방식으로 |
| `7a06a7e` | fix: 스캐폴드의 가운데 배치를 `Alignment.Center` 처럼 반올림 |
| `a7b17c6` | 대조 스크립트: GPU 백분위 출력 |
| `57dc883` | fix: 줄바꿈 상수의 lint 오탐 억제 |

커밋마다 `:catalog:compileDebugKotlin` 이 오류 없이 되는 것을 `231f391` 까지 확인했습니다. 그 뒤의 커밋은 하나씩 빌드하면서 쌓았습니다.

### 파일 (`catalog/src/main/kotlin/io/github/xenonclient/liquidglass/catalog/`)

| 파일 | 원본 | 내용 |
|---|---|---|
| `utils/UISensor.kt` | `UISensor.android.kt` | 가속도계, `SENSOR_DELAY_UI`, 0.5 저역 필터, `gravityAngle` |
| `utils/SdfShader.kt` | `SdfShader.kt`, `SdfShader.android.kt` | AGSL 문자열과 uniform 그대로. `setInputBuffer("sdfTex", BitmapShader)` |
| `utils/TransformGestureDetector.kt` | Compose `detectTransformGestures` | 무게중심 이동, 거리 비, 각도 변화. 슬롭을 넘은 뒤부터 |
| `utils/Draggable.kt` | Compose `draggable`, `detectDragGestures` | 슬롭, 원시 좌표, `VelocityTracker` |
| `utils/BackdropLuminance.kt` | Compose `LayerSnapshot.android.kt` | 노드를 별도 `HardwareRenderer` + `ImageReader` 로 그려서 읽고 5×5 평균 휘도 |
| `destinations/SimpleScreens.kt` | `DialogContent`, `LockScreenContent`, `ProgressiveBlurContent`, `ScrollContainerContent`, `LazyScrollContainerContent` | |
| `destinations/MagnifierScreen.kt` | `MagnifierContent` | 소스 셋과 `combinedBackdrop` |
| `destinations/TransformScreens.kt` | `GlassPlaygroundContent`, `AdaptiveLuminanceGlassContent` | 변환 제스처를 쓰는 두 화면 |
| `destinations/ControlCenterScreen.kt` | `ControlCenterContent` | 유리 11개, 스프링, 센서 하이라이트 |

테스트: `catalog/src/test/.../utils/TransformGestureTest.kt` (G01·G02), `catalog/src/androidTest/.../BackdropLuminanceTest.kt` (C01), `liquidglass/src/androidTest/.../DecorationsTest.kt` 에 회귀 테스트 하나.

## 완료 판정

`code#env` 환경에서 마지막 커밋 상태로 돌렸습니다.

| # | 명령 | 결과 |
|---|---|---|
| 1 | `sh ./gradlew :catalog:assembleDebug :catalog:lintDebug` | `BUILD SUCCESSFUL`, lint 오류 0 (경고 24개: `UseRequiresApi` 11, `ViewConstructor` 7 등) |
| 2 | `dependencies ... \| grep -i -E 'compose\|kyant\|androidx' \| grep -v 'androidx.annotation'` | 출력 없음 |
| 2 | `grep -rn -E '^import (androidx\|com\.kyant\|org\.jetbrains\.compose)' catalog/src/main` | 출력 없음 |
| 2 | `find catalog/src/main/res -path '*layout*' -name '*.xml'` | 출력 없음 |
| 3 | `sh ./gradlew :catalog:testDebugUnitTest` | A01·A02·G01·G02 4개 통과 |
| 4 | `sh ./gradlew :liquidglass:connectedDebugAndroidTest :parity:connectedDebugAndroidTest :catalog:connectedDebugAndroidTest` | 32개, 33개, 3개 모두 통과 |
| 5 | 화면 14개를 `--es destination` 으로 차례로 띄운 뒤 `adb logcat -d \| grep -E 'FATAL EXCEPTION\|Fatal signal'` | 출력 없음 |
| 6 | `ls build/reports/catalog/` | 대조 시트 21장, `raw/`, `view/` |
| 7 | `git status --short -- backdrop app androidApp iosApp` | 출력 없음 |

`code#utils` 의 `ensure`:

| ID | 내용 | 결과 |
|---|---|---|
| G01 | 두 점을 1도씩 90도 돌림 | 통과. rotation 합 86.0, zoom 곱 1.0 |
| G02 | 두 점 간격을 두 배로 벌림 | 통과. zoom 곱 1.887, rotation 합 0.000001 |
| C01 | 흰색 노드 | 통과 (≥ 0.99) |
| C01 | 검정 노드 | 통과 (≤ 0.01) |
| C01 | `#808080` 노드 | 통과 (0.49~0.51, 감마를 풀지 않은 값) |

배경 읽어 내기(지시서가 "실증하지 않은 동작"이라 한 것)는 됐습니다. 창의 트리에 걸린 소스를 참조하는 노드를 다른 `HardwareRenderer` 로 그려도 내용이 나옵니다. AdaptiveLuminanceGlass 의 글자가 `luminance: 0.75` 로 바뀌는 것을 화면에서 봤습니다.

### 대조 시트

스크립트: `sh scripts/catalog-compare.sh [상태 ...]`. 왼쪽이 원본, 오른쪽이 View 판입니다. `mean(d)` 는 화면 전체 MAE × 255 입니다. 폰이 다크 테마였습니다. 아래는 모든 수정이 끝난 뒤의 값입니다.

| 상태 | mean(d) | 판정 |
|---|---|---|
| Home | 0.30 | 같음 |
| Buttons / ButtonsPressed | 0.61 / 0.62 | 같음 (30번보다 낮아짐. 가운데 배치 반올림 수정) |
| Toggle / TogglePressed | 0.55 / 0.53 | 같음 |
| Slider / SliderPressed | 0.53 / 0.54 | 같음 |
| BottomTabs / BottomTabsPressed | 0.55 / 0.55 | 같음 |
| Dialog | 0.38 | 같음 |
| LockScreen | 0.42 | 같음. 시계 숫자 모양 굴절이 같음 |
| ControlCenter | 0.15 | 같음 |
| Magnifier | 0.74 | 같음. 글자 래스터화만 다름 |
| MagnifierDragged (돋보기를 가운데로 끎) | 1.07 | 같음. 끈 거리가 몇 px 다름 (입력 타이밍) |
| GlassPlayground | 0.50 | 같음 |
| GlassPlaygroundSlider (Corner radius 를 끝까지) | 0.52 | 같음. 유리가 원이 됨 |
| AdaptiveLuminanceGlass | 0.55 | 같음 |
| ProgressiveBlur | 0.55 | 같음 |
| ScrollContainer | 0.46 | 같음 |
| ScrollContainerHalf (반쯤 스크롤) | 1.47 | 같음. 스크롤 거리가 몇 px 다름 (입력 타이밍) |
| LazyScrollContainer | 0.46 | 같음 |

ScrollContainerHalf 는 빠른 스와이프로 하면 관성 때문에 두 앱의 스크롤 거리가 크게 달라집니다. 그래서 3초에 걸친 느린 스와이프를 씁니다.

### 화면별로 찾은 차이

| 화면 | 차이 | 분류 | 처리 |
|---|---|---|---|
| LockScreen | 시계 숫자 대신 큰 조각 셋만 보임 | 고쳐야 할 차이 | `SdfShader` 가 효과 블록 안에서 `width`/`height` 를 텍스처 크기로 썼는데, 그 자리에서는 유리 크기였음. 비트맵 크기를 넘기도록 고침 (`a952256`) |
| GlassPlayground | 위쪽 유리와 시트가 인셋만큼 내려가지 않음 | 고쳐야 할 차이 | `onInsets` 가 리스너를 하나만 둘 수 있어서 스캐폴드의 리스너를 덮어썼음. 여러 개를 순서대로 부르게 고침 (`a952256`) |
| ControlCenter | 첫째·셋째 줄이 가운데가 아니라 왼쪽 끝에 붙음 | 고쳐야 할 차이 | 세로 `LinearLayout` 의 기본 자식 폭이 `MATCH_PARENT` 라서 생김. 줄과 안쪽 줄을 `WRAP` 으로 둠 (`7c12abf`) |
| Magnifier | 본문 줄바꿈 위치가 다름 | 고쳐야 할 차이 | `TextView` 는 문단을 고르게 맞추는 줄바꿈(`HIGH_QUALITY`)이 기본이고 `BasicText` 는 단순 방식임. 글자 도우미를 `BREAK_STRATEGY_SIMPLE` 로 (`740ee5c`) |
| Dialog, Buttons 외 | 가운데 놓인 요소가 1px 위·왼쪽에 있음 | 고쳐야 할 차이 | `Alignment.Center` 는 남는 공간의 절반을 반올림하고 `FrameLayout` 은 버림. 스캐폴드가 가운데 자식을 반올림 위치로 다시 놓음 (`7a06a7e`) |
| ProgressiveBlur | lint `NewApi` 오류 3개 | 고쳐야 할 차이 | `RuntimeShader` uniform 설정을 `@TargetApi(33)` 객체로 옮김 (`7ae540f`) |
| ScrollContainer, LazyScrollContainer | 스크롤이 원본보다 크게 느림 (아래 성능) | 고쳐야 할 차이 | 라이브러리 수정 (`2da04f3`). ScrollContainer 는 원본과 같아짐. LazyScrollContainer 는 남음 |
| GlassPlaygroundSlider | 두 앱 모두 슬라이더가 안 움직임 | 스크립트 오류 | 드래그 좌표 수정 (`5d03e29`) |
| 전체 | 글자 획이 조금 다름 | 예상한 차이 | `TextView` 와 `BasicText` 의 래스터화 차이 |
| MagnifierDragged, ScrollContainerHalf | 끈 거리·스크롤 거리가 몇 px 다름 | 예상한 차이 | 같은 `input swipe` 라도 두 앱이 받는 이벤트 시각이 다름 |

### 성능

`sh scripts/catalog-compare.sh --perf <상태>`. 화면을 연 뒤 `dumpsys gfxinfo <패키지> reset`, 같은 스와이프를 5초 동안 반복, 다시 `dumpsys gfxinfo` 를 읽습니다. ScrollContainer·LazyScrollContainer 는 위아래 스크롤, ControlCenter 는 배경을 위아래로 끕니다. 최종 빌드로 두 번 잰 값입니다.

| 화면 | 앱 | Janky | p50 | p90 | p99 | GPU p50 / p90 |
|---|---|---|---|---|---|---|
| ScrollContainer | 원본 | 62.1% / 64.2% | 34 / 36ms | 57 / 61ms | 69 / 73ms | 9 / 10ms, 8 / 11ms |
| | View | 64.5% / 65.6% | 36 / 36ms | 57 / 57ms | 77 / 73ms | 8 / 12ms, 8 / 11ms |
| LazyScrollContainer | 원본 | 11.2% / 13.1% | 20 / 20ms | 32 / 34ms | 44 / 44ms | 9 / 12ms, 9 / 13ms |
| | View | **22.4% / 30.6%** | 24 / 25ms | 32 / 32ms | 36 / 38ms | 12 / 15ms, 13 / 15ms |
| ControlCenter | 원본 | 98.6% / 98.6% | 97 / 97ms | 125 / 129ms | 150 / 133ms | 측정 불가 |
| | View | 98.6% / 97.9% | 97 / 97ms | 121 / 121ms | 150 / 129ms | 측정 불가 |

ControlCenter 의 GPU 백분위는 두 앱 모두 `gfxinfo` 가 4950ms(측정 범위 밖)로 내서 뺐습니다. 이 화면은 두 앱 모두 프레임당 100ms 가까이 걸립니다. 유리 11개가 끄는 동안 매 프레임 효과를 다시 만들기 때문으로 보입니다. 원본과 같은 수준이므로 차이로 보지 않았습니다.

#### 라이브러리 수정 (`2da04f3`)

처음 쟀을 때 View 판은 ScrollContainer p50 125ms(원본 57ms), LazyScrollContainer Janky 89~92%(원본 10~13%)였습니다. 유리가 움직일 때마다 그림자·하이라이트 노드까지 다시 기록해서, HWUI 가 흐린 그림자 레이어를 매 프레임 다시 그리고 있었습니다. 원본의 장식 레이어는 자기 입력이 바뀔 때만 다시 그립니다. 그래서 장식마다 마지막으로 기록한 입력(장식 값, 크기, 밀도, 외곽선 세대)을 기억하고 바뀔 때만 다시 기록하게 했습니다. 공개 API 는 바뀌지 않았습니다.

회귀 테스트 `movingGlassDoesNotRecordItsDecorationsAgain` 은 유리를 1초 동안 움직이는 동안 배경 기록은 늘고 장식 기록은 그대로인지 봅니다. 장식을 바꾸면 다시 기록하는지도 봅니다. L 목록에 없는 테스트라 이름만 붙였습니다. 동등성 P20~P33 은 수정 뒤에도 그대로입니다 (P31 만 `mean 0.40`, 나머지 0).

## 한계와 사용자 선택

### LazyScrollContainer 의 프레임 밀림 (고치지 못함)

View 판의 Janky 비율이 22~31% 로 원본(11~13%)보다 높습니다. GPU p50 도 12~13ms 로 원본보다 3~4ms 깁니다. 같은 유리를 쓰는 ScrollContainer 는 GPU 까지 원본과 같으므로, 차이는 `ListView` 쪽에서만 납니다.

확인한 것은 다음과 같습니다.

- `ListView` 는 화면 밖으로 나간 항목을 창에서 완전히 떼어냅니다 (`AbsListView.RecycleBin.fullyDetachScrapViews`, 스택 트레이스로 확인). 다시 쓸 때 붙입니다. 6번 스와이프하는 동안 유리 19개가 떨어졌다 붙었습니다.
- 떨어진 노드는 HWUI 가 레이어를 버립니다. 다시 붙으면 그림자와 효과 레이어를 새로 그립니다. 그림자를 끄고 재면 Janky 가 19~23% 로 내려갑니다.
- 떼어낼 때 효과 셰이더와 장식 셰이더를 버리지 않도록 라이브러리를 바꿔 봤습니다. 측정상 차이가 없어서 되돌렸습니다.
- 재활용할 때 레이아웃 파라미터를 다시 대입하지 않게 했습니다 (`027597c`). 측정상 차이는 없었고, 쓸데없는 다시 배치를 막는 것이라 남겼습니다.

사용자에게 네 가지를 제시했습니다. 알려진 차이로 기록, Perfetto 로 원인 추적, 항목을 떼어내지 않는 자체 목록 뷰, 떨어진 노드를 숨은 렌더러에 그려서 레이어를 유지하는 라이브러리 수정입니다. 사용자는 **알려진 차이로 기록**을 골랐습니다. 이 차이는 빠른 스크롤에서 프레임이 원본보다 자주 밀리는 것이고, 나머지 13개 화면은 원본 수준입니다.

## 지시서와 다르게 만든 곳

- **GlassPlayground 의 슬라이더는 다섯 개입니다.** 지시서 인벤토리는 "여섯"이라 했지만 원본 `GlassPlaygroundContent.kt` 에는 `LiquidSlider` 가 다섯 개(`:146~186`)입니다. 원본을 따랐습니다.
- **`Draggable` 유틸을 더했습니다.** 지시서 유틸 목록에 없지만 Magnifier(커서 끌기)와 ControlCenter(배경 끌기)가 원본의 `draggable`·`detectDragGestures` 를 씁니다. 30번의 `DragGestureInspector` 는 슬롭이 없어서 따로 만들었습니다.
- **`TransformGestureDetector` 는 뷰의 자기 좌표계로 계산합니다.** 원본 `pointerInput` 은 변환이 적용된 레이아웃 좌표를 줍니다. 처음에 부모 좌표로 만들었다가, 회전된 유리에서 이동 방향이 틀어져서 바꿨습니다. 이전 위치를 현재 변환으로 다시 표현해서 Compose 와 같은 값을 줍니다.
- **LockScreen 은 `onMeasure` 를 고친 컨테이너를 씁니다.** 원본은 유리를 `padding(horizontal = 48.dp).widthIn(max = 400.dp).aspectRatio(텍스처 비율)` 로 정합니다. `LinearLayout` 파라미터로는 이 조합을 낼 수 없어서 부모의 측정 단계에서 폭과 높이를 계산합니다.
- **스캐폴드가 가운데 자식을 반올림 위치로 다시 놓습니다.** `FrameLayout` 의 기본 동작과 다릅니다. 원본과 1px 까지 맞추려는 것입니다.
- **글자 도우미의 줄바꿈을 `BREAK_STRATEGY_SIMPLE`, 하이픈 없음으로 바꿨습니다.** 30번 화면에도 적용됩니다. lint 가 `Layout` 상수를 API 29 의 `LineBreaker` 상수로 오인해서 `WrongConstant` 를 억제했습니다 (값이 같음).
- **AdaptiveLuminanceGlass 는 API 29 미만에서 휘도를 읽지 않습니다.** `RenderNode` 가 29 부터입니다. 29 미만에서는 글자가 처음 값에 머뭅니다.

## 확인한 것

폰(2201116SG, API 33, 다크 테마)에서 실제로 돌린 것만 적습니다.

- 위 완료 판정 1~7, G01·G02·C01, 대조 시트 21장, 성능 측정 세 화면.
- 화면 14개를 직접 띄웠을 때 `FATAL EXCEPTION`, `Fatal signal` 이 없음.
- ControlCenter 에 있는 동안 `dumpsys sensorservice` 에 카탈로그의 가속도계 연결이 활성이고, 뒤로 가기 뒤에는 활성 연결이 없음.
- AdaptiveLuminanceGlass 의 휘도 읽기가 실제로 돌아서 글자가 바뀜.
- 폰에는 `com.kyant.backdrop.catalog` 와 `io.github.xenonclient.liquidglass.catalog` 만 남아 있음. `:parity` 와 테스트 APK 는 없음.

## 확인하지 못한 것

- **LazyScrollContainer 성능 차이의 정확한 원인.** 위 "한계와 사용자 선택".
- **라이트 테마.** Dialog, ProgressiveBlur, AdaptiveLuminanceGlass, ControlCenter 의 라이트 테마 색 분기는 대조하지 않았습니다.
- **API 23~32.** SdfShader(33 미만에서 효과 없음), ProgressiveBlur(33 미만에서 마스크 없음), AdaptiveLuminanceGlass(29 미만에서 읽기 없음), ControlCenter 배경 블러(31 미만에서 없음)를 실행해 보지 않았습니다.
- **변환 제스처를 실제 두 손가락으로 쓰는 것.** G01·G02 는 단위 테스트입니다. `adb input` 으로는 두 손가락을 줄 수 없습니다.
- **센서에 따른 하이라이트 각도 변화.** 폰을 책상에 둔 채라 기울여 보지 않았습니다.
- **구성 변경**(회전) 뒤 상태 유지.

## 사용자가 손으로 확인할 것

두 앱(`Backdrop Catalog`, `Liquid Glass Catalog`)을 폰에 남겨 두었습니다. 같은 동작을 양쪽에서 해 보고 비교해 주세요. 30번 보고서의 다섯 화면 목록도 그대로 유효합니다.

| 화면 | 해 볼 것 | 볼 것 |
|---|---|---|
| Dialog | 화면을 열고 버튼 누르기 | 다이얼로그 뒤 배경이 비치는 정도, 본문 글자가 밝게 더해지는 효과 |
| LockScreen | 화면 열기 | 시계 숫자 모양으로 배경이 굴절되는 모습, 숫자 가장자리의 빛 |
| ControlCenter | 배경을 아래로 끌다 놓기, 위로 밀기. 폰을 좌우로 기울이기 | 유리가 위에서 내려오며 나타나는 순서와 출렁임, 끝까지 당기면 세로로 늘어나는 정도. 기울이는 쪽으로 테두리 빛이 도는지 |
| Magnifier | 돋보기를 끌어 글자 위를 지나가기 | 돋보기 안 글자 확대와 무지개 번짐, 돋보기 위치 반응 |
| GlassPlayground | 위쪽 유리를 두 손가락으로 끌기·벌리기·돌리기. 슬라이더 다섯 개 움직이기. Reset, 🔽 누르기 | 유리가 손가락을 따라 이동·확대·회전하는지, 회전한 뒤 끄는 방향이 맞는지. 슬라이더마다 유리 모양·블러·굴절이 바뀌는지. Reset 의 되돌아가는 스프링 |
| AdaptiveLuminanceGlass | 유리를 밝은 곳과 어두운 곳으로 끌기, 두 손가락으로 확대·회전 | 1초쯤 뒤 글자색이 검정↔흰색으로 부드럽게 바뀌는지, 숫자와 유리 효과가 같이 바뀌는지 |
| ProgressiveBlur | 화면 열기 | 띠 아래로 갈수록 블러와 틴트가 옅어지는 모습 |
| ScrollContainer | 위아래로 스크롤 | 유리 속 배경이 제자리에 있는지, 끊김 정도 |
| LazyScrollContainer | 빠르게 위아래로 스크롤 | 원본보다 프레임이 더 자주 밀리는 것이 체감되는지 (알려진 차이) |
