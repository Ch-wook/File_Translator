# 문서 스튜디오 0.8.13-preview — TXT/PDF 스크롤 렌더링 최적화 및 관성 안정화

검증 기준: 2026-12-18 UTC. 공개된 `v0.8.12-preview`(`862f98ed0e5ed4574ffa93c633236a9458608723`, APK 빌드 `b34d1ae`)에서 이어서 수정했다. 미푸시 0.8.0 원본을 복구한 것이 아니다. 최종 앱 `529ffdbd46f2e8b62d79f12cf6b094f8c17b49c2`의 전체 CI와 APK 패키징 결과이며, 상용 출시 완료 판정이 아니다.

## 1. 확인한 원인과 실제 수정

- **TXT 읽기 스크롤 최적화** (`app/src/main/java/kr/documentstudio/ui/LineNumberEditText.kt`, `FormatWorkspace.kt`)
  - 기존 `computeScroll()`(draw 단계)에서 `scrollTo()` + `postInvalidateOnAnimation()`을 호출하던 관성 드라이버를 Choreographer 애니메이션 단계(`postOnAnimation(flingStep)`)로 옮겨 draw 중 부모 `AndroidViewHolder` 무효화와 경계 불필요 호출을 제거했다.
  - 읽기 전용·비선택 상태에서 `EditText`/`Editor`의 400줄 단위 `TextDisplayList` 블록 재기록 스파이크(0.8.12 최대 `38.64ms`)를 우회하도록 16줄 경량 `RenderNode` 디스플레이 리스트 캐시(`MAX_CACHED_CHUNKS = 16`, 공개 `Layout.draw(Canvas)` 사용, 오프스크린 FBO 미사용)를 적용했다. 선택 시작·편집 전환·텍스트/글꼴/크기/테마/줄바꿈 변경·뷰 분리 시 즉시 캐시를 폐기하고 네이티브 `EditText` 경로로 복귀한다.
  - 줄 번호 그리기를 가시 영역 1회 이진 탐색 + 선형 전진 + `CharArray(12)` 재사용(`formatPositiveInt`)으로 무할당화하고, 읽기 전용 모드에서 `isSuggestionsEnabled()`를 비활성화했다.
  - 불투명 `NativeTextEditor` 뒤의 중복 전체 화면 배경 오버드로우를 제거했다.
  - `ACTION_UP`의 0px 샘플 주입으로 `VelocityTracker` 100ms 구간 속도가 0으로 소실되는 문제를 수정하고, 직전 150ms 내 실제 이동이 있었으나 프레임 지연으로 `VelocityTracker`가 끊긴 경우에만 직전 이동 속도를 보조 사용하도록 보완했다(손을 멈춘 뒤 떼면 관성 미발동).
- **PDF 연속 보기 구독 최적화** (`app/src/main/java/kr/documentstudio/ui/PdfContinuousReader.kt`)
  - 현재 페이지 추적 `snapshotFlow`에서 미사용 `firstVisibleItemScrollOffset` 읽기를 제거해 픽셀 단위 `Triple` 할당과 불필요한 emit을 없앴다.
- **서명 복구 대화상자 상태 반영 안정화** (`app/src/main/java/kr/documentstudio/ui/SaveRecoveryDialog.kt`)
  - `Dispatchers.IO` 서명 보관함 검사 결과를 `Dispatchers.Main.immediate`에서 반영해 문서 저장 락 점유 중에도 서명 복구 UI가 즉시 재구성되도록 보완했다.
- **계측·단위 테스트 보강** (`ReadingOptimizationTest.kt`, `ReaderScrollPerformanceTest.kt`)
  - `LineNumberEditText` 정수 포맷·읽기 모드 맞춤법 비활성화·소프트웨어 캔버스 그리기 및 캐시 정리 단위 테스트 추가(app 단위 테스트 45 → 46건).
  - 기존 2건 스크롤 프레임 비교 테스트의 지표·조건을 유지한 채 `animation`, `swap`, `gpu`(API 31+ 가드) 세부 단계와 TXT 실제 이동 거리(`scrollDistancePx`) 기록을 추가했다.

## 2. 실제 검증 결과 (`529ffdbd46f2e8b62d79f12cf6b094f8c17b49c2`)

| 검사 | 실행 | 결과 |
|---|---|---|
| 전체 빌드·Android 73건·단위 181건·JS 28건·브라우저·설치 공존 | [50345918618](https://github.com/Ch-wook/File_Translator/actions/runs/50345918618) | 통과. Android 73건, 단위 181건(core 133 / Office 2 / app 46), JS 28건, 실패·오류·건너뜀 0. 기존 `0.8.12-preview`(`kr.documentstudio.readerpreview`) 공존·비공개 canary 보존·동일 서명 재설치 통과. |
| 동일 에뮬레이터 프레임 비교 (`0.8.11` 기준 vs `0.8.13`) | [50345918268](https://github.com/Ch-wook/File_Translator/actions/runs/50345918268) | 측정 완료. 아래 상세 표 참고. |
| unsigned Release 구조·Maven 공개 권고 | [50345918100](https://github.com/Ch-wook/File_Translator/actions/runs/50345918100) | 통과. 공개 Maven 157개 권고 일치 0, 직접 `INTERNET` 권한 없음, 디버그 검사 구성요소 미포함. |
| pinned Rhwp fresh npm audit | [50244281514](https://github.com/Ch-wook/File_Translator/actions/runs/50244281514) | engine lock/prepare 소스 동일. production 0건, 개발·빌드 도구 포함 20건(낮음 3 / 보통 7 / 높음 8 / 치명 2) 미해결. |

[전체 빌드·APK 원자료](releases/0.8.13-preview-build-verification.json) · [프레임 비교 원자료](releases/0.8.13-preview-scroll-performance.json) · [Release 구조 원자료](releases/0.8.13-preview-security.json) · [npm 원자료](releases/0.8.12-preview-node-audit.json)

### 동일 에뮬레이터 스크롤 프레임 비교 (API 35 x86_64 Pixel7 / SwiftShader / RAM 3072MiB)

| 형식 | 항목 | 0.8.11 기준 (`be60ca4`) | 0.8.13 후보 (`529ffdb`) |
|---|---|---:|---:|
| **TXT** | 표본 수 / 이동 거리 | 66 / 5,503 px | 129 / **8,802 px** (+60%) |
| **TXT** | `draw` 중앙값 / 최대 | 0.79 / 10.05 ms | **0.57 / 7.45 ms** (0.8.12 최대 38.64ms 대비 -81%) |
| **TXT** | `commands` / `swap` / `gpu` 중앙값 | 6.04 / 19.43 / 24.91 ms | **5.75 / 18.35** / 24.99 ms |
| **TXT** | 창 `TOTAL_DURATION` 중앙값 / p95 | 50.198 / 102.439 ms | 67.142 / 119.192 ms |
| **PDF** | 표본 수 / 창 `TOTAL_DURATION` 중앙값 / p95 | 70 / 46.585 / 150.194 ms | 72 / 50.358 / **106.625 ms** (-29%) |
| **PDF** | `commands` / `swap` / `gpu` 중앙값 | 5.89 / 18.10 / 24.92 ms | **4.62 / 16.35 / 23.61 ms** |

실패 이력도 기록한다. 첫 실험(`bf31511`, 실행 `50335021400`)에서 청크 `RenderNode`에 `setUseCompositingLayer(true, null)`를 켜자 SwiftShader에서 오프스크린 FBO·알파 블렌딩 비용으로 `gpu`가 `35.25ms`까지 악화됐고, `ee3088d`에서 제거해 해소했다. `d652273` 전체 CI(`50340205643`)에서는 `ACTION_UP` 0px 샘플 주입과 `SaveRecoveryDialog` 비동기 상태 반영 경합으로 2건이 실패했고, `529ffdb`에서 수정해 전체 73건을 통과했다.

에뮬레이터 소프트웨어 GPU(SwiftShader)에서는 관성이 없는 기준선도 `gpu` 중앙값이 `24.91ms`(>16.67ms)여서 연속 관성 프레임(129건)이 돌면 3중 버퍼 큐 대기가 발생한다. UI 그리기와 커맨드 병목은 줄였으나, **실제 ARM64 휴대폰 하드웨어 GPU에서의 60fps·Perfetto 추적은 아직 미검증**이다.

## 3. 남은 제한과 배포 정보

- **실기기 미검증**: ARM64 APK는 구조·서명·16KiB ELF 정렬만 정적 검증했으며, 실제 ARM64 휴대폰 설치·실행, Samsung/Gboard·S펜·TalkBack·큰 글자·장시간/최대 RAM·저장 공간 부족·외부 클라우드 저장 제공자 UI는 미검증이다.
- **기존 기능/보안 제한 유지**: 텍스트 2MiB 제한, 문법 강조/LSP/코드 실행 미구현, PDF 연속 보기 쪽당 2M픽셀 예산, 한글→PDF 이미지 변환 방식, Markdown 스크립트·외부 이미지 차단 유지. npm 개발/빌드 도구 20건(높음 8 / 치명 2) 미해결. 운영 서명·스토어·PDFBox 2.0.27·개인정보/라이선스 검토가 남아 상용 출시 완료가 아니다.

검증된 APK는 전체 CI 실행 `50345918618`(`529ffdbd46f2e8b62d79f12cf6b094f8c17b49c2`)의 `document-studio-mobile-529ffdbd46f2e8b62d79f12cf6b094f8c17b49c2` 아티팩트를 재빌드·재서명 없이 재사용한다.

- 패키지 / 버전: `kr.documentstudio.scrollpreview` (`문서 스튜디오 0.8.13 프리뷰`, `0.8.13-preview` / versionCode `23`). 기존 `0.8.12-preview`와 함께 설치되며 비공개 데이터는 자동 이관하지 않는다.
- ARM64 APK(`document-studio-0.8.13-preview-arm64-v8a.apk`): `430,344,076` bytes, SHA-256 `137c88e89080d89b728221fba82551c049d1f88397b6b2dabc1cb1013933f52f`
- x86_64 APK(`document-studio-0.8.13-preview-x86_64.apk`): `442,230,566` bytes, SHA-256 `e6cb6cb8a0b3a25d7aa13a93c93908db43b00ce40ba13d0c4539768a9907b4a6`
- 공통 개발 인증서 SHA-256: `c1e2f651c1ccbacbd10f920ec3aa67cee7cfb72a73891840e61f43d122f5e9ad`

기존 `v0.8.12-preview` Release와 `main`은 보존한다. 최종 소스 ZIP은 태그의 모든 추적 파일 바이트와 대조하며 APK 빌드 이후 앱 코드 변경이 없는지 별도 검사한다. 공개 전 10개 자산 업로드 readback 크기·해시, 공개 뒤 익명 다운로드의 크기·SHA-256·태그를 검증하며, 공개 다운로드 최종 결과는 별도 확인서와 Actions 로그에 기록한다.

### 공개 배포 확인

[휴대폰 ARM64 APK](https://github.com/Ch-wook/File_Translator/releases/download/v0.8.13-preview/document-studio-0.8.13-preview-arm64-v8a.apk) · [전체 소스 ZIP](https://github.com/Ch-wook/File_Translator/releases/download/v0.8.13-preview/document-studio-0.8.13-preview-source.zip) · [Release·검증 ZIP·해시·패치·Git 이력](https://github.com/Ch-wook/File_Translator/releases/tag/v0.8.13-preview) · [PR #1](https://github.com/Ch-wook/File_Translator/pull/1)

[게시 검사 50350475430](https://github.com/Ch-wook/File_Translator/actions/runs/50350475430)가 통과했다. 태그는 `v0.8.13-preview`(`2e5b57ee9cad815128faf373e1d3480e4ec76b3c`, Release ID `488247476`), APK 빌드는 `529ffdbd46f2e8b62d79f12cf6b094f8c17b49c2`이다. APK 재빌드·재서명 없이 10개 자산 모두 업로드 readback 및 익명 공개 다운로드의 크기·SHA-256이 일치했다. 소스 ZIP `8,866,382` bytes는 태그의 추적 파일 전체와 바이트 대조했고, 변경 패치 역적용 검사와 Git bundle verify도 통과했다. 기존 `v0.8.12-preview` Release(ID `488030168`, 태그 `17178f474c1c3afc7b863a6b81c4d2771eb6f53d`)의 10개 자산과 `main`을 보존했다. [실제 확인서](releases/0.8.13-preview-download-verification.json).

게시 단계의 독립 픽셀 검사도 PPT 그림·도형 위치와 배경, DOCX 그림, XLSX 셀 배경색을 확인했다. 특정 기준 요소의 검사이며 모든 문서의 시각적 무손실 보장은 아니다. 태그 소스·배포용 보고서는 다운로드 확인 전 작성됐고, 이 절과 확인서는 공개 후 추가한 문서다. 앱 코드는 동일하다.
