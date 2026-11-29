# 30 카탈로그 기반 — 보고서

## 결론

`:catalog` 모듈을 만들었습니다. 앱 뼈대, 애니메이션·제스처 유틸, 컴포넌트 4종(`LiquidButton`, `LiquidToggle`, `LiquidSlider`, `LiquidBottomTabs`), 화면 5개(Home, Buttons, Toggle, Slider, BottomTabs)가 들어 있습니다.

결과는 다음과 같습니다.

- 원본 카탈로그와 나란히 찍은 대조 시트에서 화면 5개와 눌린 상태 4개가 원본과 같게 보입니다. 화면 전체 `mean(d)` 는 0.30~0.89 입니다.
- 스프링 A01 은 Compose `FloatSpringSpec` 과 오차 0, A02(목표를 바꿔도 속도 유지)도 통과했습니다.
- 라이브러리 계측 테스트(31개)와 동등성(33개)도 다시 통과했습니다.

대조하면서 "고쳐야 할 차이"를 넷 찾아 모두 고쳤습니다 (아래 화면별 표). 남은 차이는 글자 렌더링뿐입니다.

## 만든 것

### 커밋

| 커밋 | 내용 |
|---|---|
| `403818d` | build(catalog): 모듈, 원본 리소스 복사 (아이콘, 테마, 배경 이미지, `clock_sdf`) |
| `a0b7f04` | 스프링, `Animatable`, 속도 추적, `DampedDragAnimation`, `InteractiveHighlight`, 드래그 감지, A01·A02 |
| `2af31a6` | 레이아웃 도우미, `LiquidButton` |
| `8ccdfc7` | `LiquidToggle` |
| `7798ade` | `LiquidSlider` |
| `df08234` | `LiquidBottomTabs` |
| `a4863b2` | 액티비티, 스캐폴드, 화면 5개 |
| `5dbeb30` | 대조 스크립트 |
| `1b89fe7` | fix: 슬라이더·탭 손잡이를 자식 배치 뒤에 다시 놓음 |
| `706a723` | 대조 스크립트에 눌린 상태 셋 추가 |

커밋마다 `:catalog:compileDebugKotlin` 이 오류 없이 되는 것을 확인했습니다.

### 파일 (`catalog/src/main/kotlin/io/github/xenonclient/liquidglass/catalog/`)

| 파일 | 원본 | 내용 |
|---|---|---|
| `MainActivity.kt`, `CatalogDestination.kt` | `MainContent.kt`, `androidApp/.../MainActivity.kt` | 화면 교체, 뒤로 가기 (33 이상 `OnBackInvokedCallback`, 미만 `onBackPressed`), 상태 저장, 가장자리까지 그리기, 이미지 고르기, `destination` extra |
| `BackdropDemoScaffold.kt` | `androidMain/.../BackdropDemoScaffold.kt` | 배경 이미지가 소스, 가운데 내용, 아래쪽 "Pick an image" 버튼 |
| `utils/Spring.kt`, `Animatable.kt`, `Easing.kt` | Compose `SpringSimulation`, `Animatable`, `CubicBezierEasing` | 닫힌 해 스프링, 속도를 이어받는 `animateTo`, tween |
| `utils/VelocityTracker1D.kt` | Compose `VelocityTracker` (Lsq2) | 옮겨 옴 (Apache-2.0 표기) |
| `utils/DampedDragAnimation.kt`, `InteractiveHighlight.kt`, `DragGestureInspector.kt`, `ProgressConverter.kt`, `LoremIpsum.kt`, `Colors.kt` | 같은 이름 | `Colors.kt` 는 Compose 의 색 반올림과 Oklab 보간 |
| `components/*.kt` | 같은 이름 | 컴포넌트 4종, `liquidBottomTab` |
| `destinations/*.kt` | `HomeContent`, `ButtonsContent`, `ToggleContent`, `SliderContent`, `BottomTabsContent` | |
| `FlightIcon.kt`, `CommonViews.kt`, `Ui.kt`, `Insets.kt` | `FlightIcon.kt` 외 | 아이콘 경로, `rememberCanvasBackdrop { drawRect }`, 도형으로 자른 상자, 레이아웃·인셋 도우미 |

스크립트: `scripts/catalog-compare.sh`.

## 완료 판정

`code#env` 환경에서 돌렸습니다.

| # | 명령 | 결과 |
|---|---|---|
| 1 | `sh ./gradlew :catalog:assembleDebug :catalog:lintDebug` | `BUILD SUCCESSFUL`, lint 오류 0 (경고 22개: `UseRequiresApi` 등. 아래 참고) |
| 2 | `dependencies ... \| grep -i -E 'compose\|kyant\|androidx' \| grep -v 'androidx.annotation'` | 출력 없음 |
| 2 | `grep -rn -E '^import (androidx\|com\.kyant\|org\.jetbrains\.compose)' catalog/src/main` | 출력 없음 |
| 2 | `find catalog/src/main/res -path '*layout*' -name '*.xml'` | 출력 없음 |
| 3 | `sh ./gradlew :catalog:testDebugUnitTest` / `ls catalog/build/reports/spring/` | 2개 통과. CSV 11개 (스프링 다섯 × 초기 속도 둘, 목표 변경 하나) |
| 4 | `sh ./gradlew :liquidglass:connectedDebugAndroidTest :parity:connectedDebugAndroidTest` | 31개, 33개 모두 통과 |
| 5 | `sh scripts/catalog-compare.sh` / `ls build/reports/catalog/` | 아래 표 |
| — | 화면 5개를 `am start ... --es destination <이름>` 으로 띄우고 `adb logcat -d \| grep -E 'FATAL EXCEPTION\|Fatal signal'` | 출력 없음 |
| 6 | `git status --short -- backdrop app androidApp iosApp` | 출력 없음 |

`code#anim` 의 `ensure`:

| ID | 내용 | 결과 |
|---|---|---|
| A01 | 스프링 다섯 가지 × 초기 속도 0, 5 × 0~1000ms(4ms 간격). Compose `FloatSpringSpec.getValueFromNanos` / `getVelocityFromNanos` 와 비교 | 통과. 값·속도 최대 오차 모두 0.0 (같은 식을 같은 순서로 계산) |
| A02 | 0→1 진행 중 80ms 에 목표를 0 으로 바꿈 | 통과. 바꾸기 전 값·속도 `0.6923 / 6.8716`, 바꾼 뒤 첫 프레임 `0.6923 / 6.8716` |

androidx 를 쓰지 않으려고 API 분리 객체에 `@RequiresApi` 대신 프레임워크의 `@TargetApi` 를 달았습니다. lint 는 `@TargetApi` 도 인정하고, "`@RequiresApi` 를 쓰라" 는 경고(`UseRequiresApi`)만 냅니다.

### 대조 시트

스크립트: `sh scripts/catalog-compare.sh [상태 ...]`. 왼쪽이 원본(`com.kyant.backdrop.catalog`), 오른쪽이 View 판입니다. 원본은 Home 목록의 좌표(스크립트 머리의 표)를 눌러 들어갑니다. `mean(d)` 는 화면 전체 MAE × 255 이고 기준은 없습니다. 폰이 다크 테마였습니다.

| 상태 | 화면 전체 mean(d) | 판정 |
|---|---|---|
| Home | 0.30 | 같음. 글자 렌더링만 다름 |
| Buttons | 0.86 | 같음 |
| ButtonsPressed (첫 버튼, 누르고 1초) | 0.89 | 같음. 누름 확대, 손가락 쪽 밝아짐이 같음 |
| Toggle | 0.52 | 같음 |
| TogglePressed | 0.53 | 같음. 손잡이 확대, 굴절, 트랙 비침이 같음 |
| Slider | 0.53 | 같음 |
| SliderPressed | 0.54 | 같음 |
| BottomTabs | 0.56 | 같음 |
| BottomTabsPressed | 0.55 | 같음 |

### 화면별로 찾은 차이

| 화면 | 차이 | 분류 | 처리 |
|---|---|---|---|
| BottomTabs | 탭 글자가 아이콘 아래 가운데가 아니라 왼쪽에 붙음 | 고쳐야 할 차이 | 세로 `LinearLayout` 의 기본 레이아웃 파라미터가 가로 `MATCH_PARENT` 라서 생긴 문제. 자식을 `WRAP` 으로 둠 (`df08234` 에 포함) |
| BottomTabs | 탭 줄 테두리 빛과 그림자가 없음 | 고쳐야 할 차이 | 원본 `drawBackdrop` 은 하이라이트·그림자가 기본으로 켜져 있음. 보이는 줄에 `Highlight.Default`, `Shadow.Default`, 색 입힌 줄에 `Shadow.Default` 를 둠 (`df08234` 에 포함) |
| Slider | 손잡이가 처음부터 55px 오른쪽에 있음. 같은 자리를 누르면 손잡이가 아니라 트랙이 눌림 | 고쳐야 할 차이 | 첫 배치 때 손잡이 폭이 0 이라 위치 계산이 틀렸음. `onLayout` 뒤에 다시 계산 (`1b89fe7`). BottomTabs 도 같은 방식으로 바꿈 |
| Buttons | 스크립트가 첫 버튼이 아니라 둘째 버튼을 누름 | 스크립트 오류 | 좌표 수정 |
| 전체 | 글자 획과 줄 간격이 조금 다름 | 예상한 차이 | `TextView` 와 `BasicText` 의 차이 |

남은 "고쳐야 할 차이"는 없습니다.

## 지시서와 다르게 만든 곳

- **속도 추적은 `android.view.VelocityTracker` 대신 Compose 의 Lsq2 구현을 옮겼습니다** (`VelocityTracker1D.kt`). 원본은 스프링 값(손가락이 아님)을 시간에 따라 넣으므로 `MotionEvent` 가 없고, 알고리즘이 같아야 손잡이가 늘어나는 정도가 같습니다.
- **스프링 종료 조건은 Compose 의 지속 시간 추정을 옮기지 않았습니다.** `|값 − 목표| < visibilityThreshold` 이고 `|속도| < visibilityThreshold × 60` 이면 목표로 맞추고 끝냅니다. 궤적 자체는 A01 로 같음을 확인했습니다. 끝나는 순간만 조금 다를 수 있습니다.
- **`DampedDragAnimation.release()` 는 원본처럼 앞의 것을 취소하지 않습니다.** 원본의 `release` 는 `animationScope.launch` 로 `MutatorMutex` 바깥에서 돌아서 나중 누름에 취소되지 않습니다. 동작을 같게 하려고 그대로 두었습니다.
- **`LiquidButton` 의 비대화형 모드(`isInteractive = false`)는 foreground 리플을 씁니다.** 10번에서 foreground 리플이 보이도록 고쳤기 때문입니다 (L30 통과). 30번 화면에서는 쓰이지 않습니다.
- **앱 이름은 "Liquid Glass Catalog" 입니다.** 원본("Backdrop Catalog")과 런처에서 구분하려는 것입니다. 화면 안의 제목은 원본 그대로입니다.
- **RTL 은 옮기지 않았습니다.** 원본 컴포넌트에는 `isLtr` 분기가 있습니다. 카탈로그는 LTR 로만 확인했고, 분기 코드는 넣지 않았습니다.
- 원본 `Ripple.kt` 는 Compose 리플 구현입니다. 지시서대로 `RippleDrawable`(Home 목록의 배경)로 대신했습니다.

## 확인한 것

폰(2201116SG, API 33, 다크 테마)에서 실제로 돌린 것만 적습니다.

- 위 완료 판정 1~6, A01·A02, 대조 시트 9장.
- 화면 5개를 직접 띄웠을 때 `FATAL EXCEPTION`, `Fatal signal` 이 없음.

## 확인하지 못한 것

- **라이트 테마.** 폰이 다크 테마라 라이트 테마의 색 분기(토글 녹색, 트랙색, 탭 컨테이너색)는 대조하지 않았습니다.
- **API 23~32.** `:catalog` 는 minSdk 23 입니다. 33 미만에서는 `InteractiveHighlight` 가 셰이더 없이 단색이고, `BlendMode.Hue` 틴트는 29 미만에서 빠집니다. 실행해 보지 않았습니다.
- **이미지 고르기.** 원본·View 판 모두 버튼을 눌러 사진 선택기를 띄우는 것까지는 자동으로 하지 않았습니다.
- **구성 변경**(회전) 뒤 현재 화면 유지. 코드는 있지만 돌려 보지 않았습니다.
- 드래그 중의 속도 반응(늘어남)은 정지 화면으로만 봤습니다. 아래 손 확인이 필요합니다.

## 사용자가 손으로 확인할 것

두 앱(`Backdrop Catalog`, `Liquid Glass Catalog`)을 폰에 남겨 두었습니다. 같은 동작을 양쪽에서 해 보고 비교해 주세요.

| 화면 | 해 볼 것 | 볼 것 |
|---|---|---|
| Buttons | 버튼을 누른 채 손가락을 상하좌우로 끌기 | 버튼이 손가락 쪽으로 조금 끌려오고 늘어나는 정도, 놓았을 때 돌아오는 출렁임 |
| Buttons | 버튼을 짧게 톡 누르기 | 누름 빛이 퍼졌다 사라지는 속도 |
| Toggle | 손잡이를 톡 누르기, 좌우로 끌기, 빠르게 휙 밀기 | 손잡이가 커지며 투명해지는 정도, 빠르게 밀 때 가로로 늘어나는 정도, 놓았을 때 되튐. 위아래 두 토글이 같이 움직이는지 |
| Slider | 손잡이를 끌기, 트랙을 톡 누르기 | 끌 때 늘어남, 놓은 뒤 값이 목표에 거의 닿고 나서 손잡이가 작아지는 순서. 두 슬라이더가 같이 움직이는지 |
| BottomTabs | 손잡이를 좌우로 끌다 놓기, 탭 누르기 | 끌 때 탭 줄 전체가 손가락 방향으로 살짝 밀리는 것, 놓았을 때 가까운 탭으로 붙는 되튐, 손잡이 안에서만 파랗게 보이는 탭 |
| 전체 | 각 화면에서 뒤로 가기 | Home 으로 돌아오는지 |
