# 50 마무리 — 보고서 (전체 작업의 최종 보고서)

## 결론

Compose 판과 비교해서 얻은 결과를 골든 이미지와 기준값 파일로 굳힌 뒤 Compose 판을 걷어냈습니다. 이제 저장소에는 `:liquidglass` 와 `:catalog` 만 남아 있습니다. 라이브러리는 `io.github.xenonclient:liquidglass:0.1.0` 으로 서명 키 없이 mavenLocal 에 올라갑니다. README 는 View 라이브러리 기준으로 새로 썼습니다.

- **지우기 직전 커밋은 `c639607` 입니다.** Compose 판으로 되돌아가야 할 때의 기준점입니다.
- Compose 판이 있는 상태에서 골든 32개가 모두 픽셀까지 같았습니다(max(d) 0). 굳힌 S01, A01, 기준값 테스트도 통과했습니다.
- 지운 뒤에는 폰 없이 되는 판정(빌드, lint, 단위 테스트, mavenLocal, 좌표)이 모두 통과했습니다.
- **폰이 연결되지 않아 남은 일이 있습니다.** 지운 뒤의 계측 테스트(골든, S01, C01) 재실행, 화면 14개 실행 확인, README 스크린샷입니다. 사용자가 스크린샷을 다음으로 미뤘습니다. 아래 "남은 일"에 정리했습니다.

## 만든 것

### 커밋

| 커밋 | 내용 |
|---|---|
| `ee9efd0` | test(liquidglass): 동등성 결과를 골든과 기준값 파일로 굳힘 |
| `c639607` | test(catalog): A01 을 굳힌 Compose 스프링 궤적과 비교. `:catalog` 의 Compose 테스트 의존 제거 |
| `f98e318` | build: `backdrop/`, `app/`, `androidApp/`, `iosApp/`, `parity/`, `.idea/artifacts/`, `.idea/xcode.xml` 제거 (한 커밋, 159개 파일) |
| `c45fc52` | build: 빌드 설정에서 Compose, KMP, shapes 항목 제거 |
| `c55715e` | build: Kotlin 을 2.4.10 으로 유지 (아래 "지시서와 다르게 만든 곳") |
| `03702bf` | build: 배포 좌표와 `maven-publish` |
| `20d60f1` | docs: README 새로 씀, `artworks/` 제거 |

중간에 사용자가 드래그 추적 수정을 머지했습니다 (`9ae744a` 원본 카탈로그, `d768bab` View 카탈로그, D01~D03 테스트). 50번은 그 위에서 처음부터 다시 진행했습니다. 처음 시도한 50번 작업은 커밋 전에 사용자 요청으로 되돌렸습니다.

### §1 골든과 기준값

| 무엇 | 어디에 | 무엇과 비교 |
|---|---|---|
| 동등성 사례 32개(P00~P17, P20~P33) 정의와 View 렌더러 | `liquidglass/src/androidTest/.../golden/` (`ParityCases.kt`, `ViewRenderer.kt`, `ParityBackground.kt`, `GoldenActivity.kt`) | |
| 골든 이미지 32장 (8.2MB) | `liquidglass/src/androidTest/assets/goldens/2201116SG-api33/Pxx.png` | 이번에 다시 돌려 통과한 `:parity` 의 View 쪽 그림 |
| `GoldenTest` | 같은 패키지 | 동등성과 같은 영역, 같은 기준(`mean(d) <= 1.0`, `d > 8` 0.5% 이하, P00 은 max 0). 기기 모델·`SDK_INT` 폴더가 없으면 `assumeTrue` 로 건너뜀. 리포트는 `build/reports/golden/` |
| S01 원본 윤곽 좌표 (도형 7 × 크기 3 × 방향 2, 256점씩) | `assets/frozen/S01-compose-outlines.txt`, `ShapeOutlineTest` | 원본 `createOutline` 의 점과 거리 0.01px, 길이 0.01px 이하 |
| A01 Compose 스프링 궤적 | `catalog/src/test/resources/frozen/spring-compose.csv`, `SpringTest` | 값·속도 오차 기준은 전과 같음 |
| 셰이더 문자열 SHA-256, 장식 기본값, `lerp(InnerShadow)` 384건 | `liquidglass/src/test/resources/frozen/`, `FrozenOriginalTest` | `:parity` 의 단위 테스트 둘(`ShaderStringsTest`, `DecorationTypesParityTest`)이 하던 비교 |

기준값 파일은 `:parity` 에 둔 생성기(`FreezeOriginalTest`, S01 출력 추가)가 원본 코드에서 직접 뽑았습니다. 생성기는 `ee9efd0` 에 남아 있고 `f98e318` 에서 모듈과 함께 지워졌습니다.

## 완료 판정

`code#env` 환경에서 마지막 커밋 상태로 돌렸습니다.

| # | 명령 | 결과 |
|---|---|---|
| §1.8 | Compose 판이 있는 상태(`c639607`)에서 `:parity:connectedDebugAndroidTest` | 33개 통과 (P 32개 + S01) |
| §1.8 | 같은 상태에서 `:liquidglass:connectedDebugAndroidTest` | 65개 통과. 기존 32개 + 골든 32개 + S01. 골든은 32개 모두 `mean 0.0000 max 0`, S01 최대 거리 0.0 |
| §1.8 | 같은 상태에서 `:catalog:testDebugUnitTest`, `:liquidglass:testDebugUnitTest` | A01 오차 값·속도 0.0. `FrozenOriginalTest` 3개 통과 |
| 1 | `ls -d backdrop app androidApp iosApp parity` | 출력 없음 |
| 2 | `sh ./gradlew -q projects` | `:catalog`, `:liquidglass` |
| 3 | `grep -n -i -E 'compose\|multiplatform\|kyant' settings.gradle.kts build.gradle.kts ...` | 출력 없음 |
| 4 | `sh ./gradlew clean :liquidglass:assembleRelease :liquidglass:lintRelease :catalog:assembleDebug :catalog:lintDebug` | `BUILD SUCCESSFUL`, lint 오류 0 |
| 5 | `sh ./gradlew :catalog:testDebugUnitTest` (+ `:liquidglass:testDebugUnitTest`) | 카탈로그 7개(A01·A02·G01·G02·D01~D03), 라이브러리 18개 모두 통과 |
| 6 | `sh ./gradlew :liquidglass:connectedDebugAndroidTest :catalog:connectedDebugAndroidTest` | **돌리지 못함.** 폰이 연결되지 않음 |
| 7 | `publishToMavenLocal` / `ls` / `grep -c -i compose ...pom` | `BUILD SUCCESSFUL`. `.aar`, `.pom`, `-sources.jar`, `.module`. `0` |
| 8 | `sh ./gradlew -q :liquidglass:properties \| grep ...` | `group: io.github.xenonclient`, `name: liquidglass`, `version: 0.1.0` |
| 9 | 화면 14개 실행 확인 | **돌리지 못함.** 폰이 연결되지 않음 |
| 10 | `git status --short` | 보고서 커밋 뒤 비어 있음 |

POM 의 의존은 `kotlin-stdlib 2.4.10`(compile)과 `androidx.annotation 1.10.0`(runtime) 입니다. Kotlin 라이브러리라 표준 라이브러리는 빠질 수 없습니다. P3 가 말한 "androidx.annotation 하나"는 이것 말고는 없다는 뜻으로 읽었습니다.

폰에서는 원본 카탈로그(`com.kyant.backdrop.catalog`)를 지웠습니다. `:parity` 는 이미 없었습니다. `:catalog` 는 남아 있습니다.

## §3 툴체인 확인과 사용자의 답

로컬 Gradle 9.5.1(`~/.gradle/wrapper/dists/gradle-9.5.1-bin/.../bin/gradle`)로 `:liquidglass:assembleRelease` 를 돌렸습니다. `BUILD SUCCESSFUL`(3분 50초)였습니다. 소비 쪽은 AGP 9.3.3 / Gradle 9.5.1, 이 저장소는 AGP 9.3.2 / Gradle 9.7.1 / Kotlin 2.4.10 입니다.

사용자에게 물었고 **그대로 두기**를 골랐습니다.

## 지시서와 다르게 만든 곳

- **`:parity` 단위 테스트 둘도 기준값으로 굳혔습니다.** 지시서 §1 은 골든, S01, A01 만 말합니다. 하지만 셰이더 문자열 동일성과 장식 기본값 비교도 모듈과 함께 사라지는 회귀 가드라서 같은 방식으로 옮겼습니다 (`FrozenOriginalTest`).
- **Kotlin 버전을 고정하는 선언을 더했습니다 (`c55715e`).** 루트의 KMP 플러그인 선언(2.4.10)을 지우자 AGP 9 내장 Kotlin 이 자기 기본값 2.2.10 으로 내려갔습니다. POM 의 `kotlin-stdlib` 버전이 바뀐 것으로 알아챘습니다. 지시서는 툴체인을 혼자 바꾸지 말라고 하므로, `org.jetbrains.kotlin.android` 를 `apply false` 로 선언해서 2.4.10 을 유지했습니다. 적용하지는 않습니다. 이유는 루트 `build.gradle.kts` 주석에 적었습니다.
- **배포는 Gradle 내장 `maven-publish` 입니다.** 지시서가 실행자에게 맡긴 부분입니다. AGP 의 `singleVariant("release") { withSourcesJar() }` 를 씁니다. 서명과 Central 설정이 아예 없으므로 키를 요구하지 않습니다. 쓰지 않게 된 `com.vanniktech.maven.publish` 선언은 지웠습니다.
- **`:liquidglass` 가 `libs.plugins.android.library` 를 씁니다.** 전에는 루트의 KMP 라이브러리 플러그인 선언 덕에 AGP 가 클래스패스에 있어서 `id("com.android.library")` 로 됐습니다. 그 선언을 지우면서 별칭을 더했습니다.
- **`artworks/` 를 모두 지웠습니다.** 원본 그림은 전부 Compose 판의 화면입니다. README 의 새 스크린샷은 폰이 없어서 찍지 못했습니다. 사용자가 다음으로 미뤘습니다. README 의 데모 절에는 아직 그림이 없습니다.
- **`scripts/catalog-compare.sh` 는 그대로 두었습니다.** 원본 앱이 없어서 대조 모드는 더 쓸 수 없습니다. `--view-only` 와 `--perf` 의 View 쪽은 쓸 수 있고, README 스크린샷을 찍을 때 씁니다.

## README 대조 — "API 레벨별 동작"과 "한계"

네 보고서의 "확인하지 못한 것"을 README 와 한 줄씩 대조했습니다.

| 보고서 항목 | README |
|---|---|
| 10·20: API 31~32 (blur·색 필터만, `lens`·`runtimeShaderEffect` 무시, 단색 하이라이트, 경로 윤곽은 `clipPath`) | "API levels" 표의 31–32 줄과 "Only API 33 has been run" |
| 10·20: API 31 우회 (`f49068f09485`), 실행 검증 없음 | 같은 절에 명시 |
| 10·20: API 29~30 (효과 없음, 그림자·단색 하이라이트, 안쪽 그림자 없음) | 표의 29–30 줄, 미검증 명시 |
| 10·20: API 21~28 (배경·장식 없음, 훅과 클립만) | 표의 21–28 줄과 그 아래 문단, 미검증 명시 |
| 10: API 34 이상 | "API 34 and up have not been run either", "Not verified" |
| 10: 다른 창, SurfaceView·TextureView·WebView, 유리 위의 유리 | "Limitations"(같은 창, SurfaceView·TextureView, WebView 보고)와 "Not verified" |
| 10: L06 소프트웨어 캔버스의 모양 | "Not verified: hooks on a software canvas" |
| 20: 내보내기끼리 순환 판정, 테스트 없음 | "Not verified: cycle detection between exported backdrops" |
| 20: 장식의 소프트웨어 캔버스 경로 | "Nothing is drawn into the backdrop on a software canvas" |
| 30·40: 라이트 테마, 회전, 두 손가락 제스처, 센서 기울임 | "Not verified" 의 카탈로그 줄 |
| 30·40: API 23~32 카탈로그 동작 | "Not verified: ... including the catalog's fallbacks" |
| 40: LazyScrollContainer 성능 차이 | "Limitations: Recycled list items cost more" (수치 포함) |
| 20: 원본 동작을 그대로 옮긴 곳 (하이라이트 `cornerRadii`, 내보내기 클립 없음, 그림자 레이어 크기, 안쪽 그림자 크기, Ambient 고정값, 페인트 플래그, `GraphicsLayerV29` 규칙) | "Behavior kept from the original on purpose" |
| 20: 원본 API 대응표 | "API compared with the original". `canServe`, `invalidateEffects`, `layerBlock` 없음을 따로 짚음 |

빠진 항목은 없습니다. 이미지 고르기(30)는 카탈로그 기능이라 README 에 넣지 않았습니다.

## 다섯 단계의 "확인하지 못한 것" 모음

- **API 33 이외의 모든 레벨.** 21~28, 29~30, 31(우회 포함), 32, 34 이상. lint `NewApi` 와 바이트코드 검사(20번)로만 확인했습니다.
- **다른 창**(Dialog·Popup), SurfaceView·TextureView·WebView 가 든 배경, 유리 위의 유리.
- **소프트웨어 캔버스**에서 그린 모양 (예외가 없는 것까지만 확인).
- **내보내기끼리 서로를 쓰는 순환**의 판정.
- **카탈로그**: 라이트 테마, 회전 뒤 상태 유지, 이미지 고르기, 실제 두 손가락 제스처, 센서 기울임, API 23~32 대체 동작.
- **LazyScrollContainer 성능 차이**의 정확한 원인.
- **골든 테스트의 건너뜀**은 코드로만 확인했습니다. 다른 기기가 없어서 실제로 건너뜀으로 보고되는지는 돌려 보지 못했습니다.
- **이번 단계에서 폰이 필요한 것 전부** (아래 "남은 일").

## 남은 일 (폰 연결 후)

1. `sh ./gradlew :liquidglass:connectedDebugAndroidTest :catalog:connectedDebugAndroidTest`. §2 의 "지운 뒤 골든 다시 돌리기"입니다. 골든 32개가 **통과**(건너뜀이 아님), S01, C01 이 나와야 합니다.
2. 화면 14개를 `--es destination` 으로 띄워 `FATAL EXCEPTION`, `Fatal signal` 이 없는지 확인. 머지된 드래그 수정이 들어간 빌드입니다.
3. README 스크린샷. `sh scripts/catalog-compare.sh --view-only Home Buttons ControlCenter GlassPlayground LockScreen Magnifier` 로 찍어 `artworks/` 에 넣고 README 의 "Demo" 절에 붙입니다.

라이브러리 코드는 `c639607` 이후 바뀌지 않았습니다. 바뀐 것은 빌드 설정(Kotlin 버전은 같게 유지)과 문서입니다. 그래서 1 의 결과가 달라질 이유는 없어 보이지만, 돌려 보기 전까지는 확인한 것이 아닙니다.

## 사용자에게 알릴 것

- **Maven Central 구성을 같이 할 차례입니다** (결정 12). 서명, POM 의 developers·scm·url, 원격 저장소 설정이 남았습니다.
- 소비 쪽 세션은 **GitHub Packages 로 옮기고 싶다는 의향**을 전해 왔습니다 (F41). 어느 쪽으로 갈지는 그때 정합니다.
- 소비 쪽이 바란 **효과 레이어 공유(P10, F44)는 하지 않았습니다.** 유리마다 효과 레이어가 하나라서 비용이 개수에 비례합니다 (F30: 유리 12개에서 Janky 47.8%). `Backdrop` 인터페이스는 나중에 더할 수 있게 열어 두었습니다.
