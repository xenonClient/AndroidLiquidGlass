# 실증 기록 — RenderNode 참조로 View 배경을 캡처할 수 있는가

결론부터 적습니다. **배경을 감싼 컨테이너가 자식을 `RenderNode`에 기록하고, 유리 뷰가 그 노드를 참조해서 `RenderEffect`를 거는 구조는 실기기에서 동작합니다.** 배경이 스크롤되거나 애니메이션되는 동안 유리를 한 번도 다시 그리지 않았는데도, 화면에 찍힌 유리 영역은 그 순간의 배경과 픽셀 단위로 같았습니다.

이 폴더는 `Prompts/00-base.xml`의 F23~F34가 기대는 증거입니다. `project/`의 코드는 **한 번 쓰고 버리는 실증용**이고 설계 기준이 아닙니다. 구조는 `Prompts/10-library-core.xml`을 따릅니다.

## 환경

| 항목 | 값 |
|---|---|
| 기기 | Xiaomi 2201116SG (SM6375, Adreno), 1080×2400, 120Hz |
| OS | Android 13 (API 33) |
| 빌드 | AGP 9.3.2, compileSdk 37, 스파이크 minSdk 31, 프레임워크 API만 사용 |
| 일시 | 2026-11-30 |
| 판정 도구 | `adb exec-out screencap` 으로 찍은 PNG를 ImageMagick `compare -metric AE` 로 비교 |

`AE`는 값이 다른 픽셀 수입니다. 0이면 완전히 같습니다.

## 구조

- `SourceLayout` (`FrameLayout`): `dispatchDraw`에서 `super.dispatchDraw(recordingCanvas)`를 자기 `RenderNode`에 기록한 뒤, 받은 캔버스에 `drawRenderNode`로 그립니다.
- `GlassView` (`View`): 효과용 `RenderNode`에 `drawRenderNode(source.node)`를 기록하고 `setRenderEffect`를 겁니다. 소스 좌표를 유리 좌표로 옮기는 행렬은 `source.transformMatrixToGlobal` → `glass.transformMatrixToLocal` 순서로 만듭니다.
- 유리는 `OnPreDrawListener`에서 그 행렬을 다시 계산합니다. 기록할 때의 행렬과 다르면 `invalidate()`합니다.
- 배경 무늬는 가로 53px·세로 41px 칸마다 색이 다른 격자, 또는 세로 41px 가로줄입니다. 높이는 30000px입니다.

## 결과

### 좌표와 참조 (정지 화면, 격자 무늬)

기준은 유리를 아예 넣지 않은 화면(`t1-hidden`)입니다. 상태 표시줄을 뺀 1080×2100 영역을 비교했습니다.

| ID | 조건 | 기준과의 AE |
|---|---|---|
| t1-hidden-b | 유리 없음, 한 번 더 (대조군) | 0 |
| t2-none | 유리 680×500, 효과 없음 | 0 |
| t2-none-layer | 위 + `setUseCompositingLayer(true)` | 0 |
| t2-identity | 위 + 항등 `ColorMatrix` 를 쓴 `RenderEffect` | 0 |
| t5-blur | 블러 24px (유리가 실제로 그려지는지 보는 양성 대조군) | 339,999 |
| t5-lens-round | 채도 1.5 → 블러 6px → 굴절 AGSL, 둥근 outline 클립 | 334,732 |

유리 영역은 680×500 = 340,000 픽셀입니다. 효과가 없으면 0이고 블러를 걸면 거의 전부 달라집니다. 유리가 실제로 그 자리에 그려지고, 좌표가 픽셀 단위로 맞는다는 뜻입니다.

### 유리가 움직일 때

유리에 `translationX`·`translationY` 애니메이션을 걸었습니다. 효과는 항등입니다.

| ID | 조건 | 기준과의 AE |
|---|---|---|
| t3-move-track (2.3초, 3.1초 두 시점) | pre-draw에서 행렬을 비교해 다시 기록 | 0, 0 |
| t4-move-notrack | 다시 기록하지 않음 | 340,000 |

다시 기록하지 않으면 기록 당시의 배경이 유리에 붙어서 같이 움직입니다 (`shots/move-without-tracking.png`). 다시 기록하면 초당 약 120번 `onDraw`가 불립니다.

### 배경이 바뀔 때 (가로줄 무늬, 초당 1000px)

유리 안쪽 열(x=540)과 유리 바깥 열(x=100)을 같은 행 범위에서 비교했습니다. 가로줄 무늬라서 유리가 그 순간의 배경을 보여 주면 두 열이 같습니다. 한 프레임만 늦어도 줄 경계에서 어긋납니다.

| ID | 배경을 움직인 방법 | 열 비교 AE | 유리 `onDraw` 횟수 | 소스 `dispatchDraw` 횟수 |
|---|---|---|---|---|
| t6-scroll (두 시점) | `ScrollView.scrollTo` | 0, 0 | 1 | 초당 약 120씩 증가 |
| t7-prop (두 시점) | 무늬 뷰의 `translationY` | 0, 0 | 1 | 1 |
| t7-prop-none | 위와 같고 효과·레이어 없음 | 0 | 1 | 1 |
| v1 (두 시점) | `scrollTo`, 유리 뷰에 `LAYER_TYPE_HARDWARE` | 0, 0 | 1 | 증가 |
| v2 | `translationY`, 유리 뷰에 `LAYER_TYPE_HARDWARE` | 0 | 1 | 1 |
| c3 | `scrollTo`, `canvas.clipPath` 아래에서 그림 | 0 | 1 | 증가 |

`t7-prop`에서는 UI 스레드에서 아무것도 다시 기록되지 않았습니다. 그런데도 유리가 따라온 것은 HWUI가 참조된 노드의 변화를 효과 레이어까지 전파하기 때문입니다.

`scrollTo`는 `invalidateParentCaches()`를 불러서 직계 부모를 다시 기록시킵니다. 그래서 `ScrollView`가 소스 컨테이너의 직계 자식이면 소스의 `dispatchDraw`가 프레임마다 불립니다.

### 클립

| ID | 방법 | 결과 |
|---|---|---|
| t5-lens-round | `Outline.setRoundRect` + `clipToOutline` | 정상 (`shots/lens-round.png`) |
| t5-lens-path | `Outline.setPath` + `clipToOutline` | 정상, `Outline.canClip()` 이 `true` (`shots/lens-path-outline.png`) |
| c1 | `canvas.clipPath(모서리마다 반경이 다른 둥근 사각형)` 뒤에 `drawRenderNode` | 정상, 가장자리 안티에일리어싱 됨 (`shots/canvas-clip-uneven.png`, `shots/canvas-clip-corner-3x.png`) |
| c2 | 위와 같고 효과 없음 | 기준과의 AE 35 (가장자리 픽셀) |

"사각형이 아닌 클립 아래에서는 `drawRenderNode`가 버려진다"는 다른 프로젝트의 보고는 이 기기에서 재현되지 않았습니다.

### 그 밖의 경로

| ID | 조건 | 결과 |
|---|---|---|
| t9-sw | `root.draw(Canvas(bitmap))` 로 소프트웨어 캔버스에 그림 | 예외 없음. 유리는 `canvas.isHardwareAccelerated` 가 `false` 인 분기를 한 번 탐 |
| t12-scale | 유리에 `scaleX = scaleY = 1.25`, 항등 효과 | 기준과의 AE 52,364 (2.3%), RMSE 0.0095. 정렬은 맞고 칸 경계의 재표본화만 다름 |
| t11-cycle | 유리를 소스 컨테이너의 **자식**으로 넣음 | RenderThread가 `SIGSEGV`. `RenderNode::prepareTreeImpl` 이 끝없이 재귀함. Java 예외는 없고 프로세스가 죽음 |

### 성능

`ScrollView`를 초당 1000px로 스크롤하면서 `dumpsys gfxinfo`를 5초 동안 모았습니다. 유리는 전부 채도 → 블러 → 굴절에 둥근 클립입니다.

| ID | 유리 | 프레임 수 | Janky | p50 | p90 | p99 | GPU p50 |
|---|---|---|---|---|---|---|---|
| p0 | 없음 | 605 | 0.00% | 10ms | 11ms | 11ms | 6ms |
| p1 | 680×500 하나 | 605 | 0.00% | 12ms | 13ms | 15ms | 7ms |
| p6 | 300×220 여섯 | 602 | 0.50% | 16ms | 18ms | 24ms | 8ms |
| p12 | 300×220 열둘 | 410 | 47.80% | 31ms | 34ms | 36ms | 12ms |
| p6m | 여섯, 유리가 움직여서 매 프레임 다시 기록 | 598 | 0.67% | 16ms | 17ms | 21ms | 8ms |

`p6`과 `p6m`이 거의 같습니다. 유리를 다시 기록하는 비용은 무시할 만하고, 비용은 유리 개수(효과 레이어 수)에 따라 늘어납니다. 이 스파이크의 배경은 사각형 약 15,000개를 그리는 무거운 뷰라서 실제 앱보다 불리한 조건입니다.

## 실증하지 않은 것

- API 33 미만과 34 이상. 기기가 하나뿐이었습니다.
- 소스 컨테이너의 `alpha`가 0일 때, 소스가 `INVISIBLE`일 때.
- 유리 위에 유리를 얹는 경우(내보내기 배경).
- 하이라이트, 그림자, 안쪽 그림자.
- Dialog·PopupWindow처럼 창이 다른 경우.
- 배경에 SurfaceView, TextureView, WebView가 있는 경우.

## 다시 돌리는 방법

기기를 하나로 고정하고 돌립니다. 실증 도중에 다른 기기가 잠깐 잡혀서 `adb: more than one device/emulator`가 난 적이 있습니다.

```sh
export ANDROID_HOME="$HOME/Library/Android/sdk"
export ANDROID_SERIAL="$(adb devices -l | awk '/model:2201116SG/ {print $1}')"

# 저장소 루트에서
sh ./gradlew -p Prompts/extras/spike-rendernode-capture/project :app:assembleDebug
adb install -r Prompts/extras/spike-rendernode-capture/project/app/build/outputs/apk/debug/app-debug.apk

cd Prompts/extras/spike-rendernode-capture
./run.sh t1-hidden 2 --es effect hidden
./run.sh t6-scroll 2 --es effect identity --es anim scroll --es pattern stripes
magick compare -metric AE \
  \( out/t6-scroll.png -crop 1x450+540+820 +repage \) \
  \( out/t6-scroll.png -crop 1x450+100+820 +repage \) null:

adb uninstall spike.glass
```

`run.sh`는 스크린샷을 `out/`에 씁니다 (git 추적 제외). `shots/`에는 이 기록에 인용한 그림만 들어 있습니다. `MainActivity`가 받는 인텐트 extra는 `Spike.kt`의 `onCreate` 첫머리에 있습니다. 찍는 동안 폰 화면을 만지면 스크롤 위치가 달라져서 비교가 전부 어긋납니다.

굴절 셰이더는 `backdrop/src/commonMain/kotlin/com/kyant/backdrop/internal/Shaders.kt`에서 가져왔습니다 (Apache-2.0, Copyright 2025 Kyant).
