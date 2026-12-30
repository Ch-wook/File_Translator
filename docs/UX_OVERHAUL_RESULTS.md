# 문서 스튜디오 0.8.14-preview UX·확대·편집 개편 보고서

## 1. 작업 개요
- **대상 브랜치**: `codex/hangul-mobile-editing` (`main` 미변경)
- **검증 빌드 커밋**: `15bf3657a12e1cbacf1818b8e5384f2b6d535d70`
- **패키지 / 버전**: `kr.documentstudio.uxpreview` / `versionCode 24` / `0.8.14-preview` (`문서 스튜디오 0.8.14 프리뷰`)
- **기존 프리뷰 공존**: `v0.8.13-preview` (`kr.documentstudio.scrollpreview`)와 별도 앱으로 공존하며 기존 APK 해시 및 비공개 데이터를 보존합니다.

## 2. 핵심 개선 내역

### 2.1 확대/축소 "툭툭 끊김" 해소 (GPU-First Pinch & Smooth Zoom)
- **PDF 연속 보기 (`app/src/main/java/kr/documentstudio/ui/PdfContinuousReader.kt`)**:
  - 2손가락 핀치 중 Compose `zoom` 레이아웃 상태를 매 샘플마다 변경하지 않고, GPU `graphicsLayer { scaleX; scaleY; translationX; translationY; transformOrigin = TransformOrigin(0f, 0f) }`로 손가락 중심점을 실시간 추적합니다.
  - `isPinching` 가드를 `ContinuousPage`의 `moving` 조건에 포함해 핀치 중 불필요한 PDF 재래스터화(IO·비트맵 할당)를 차단했습니다.
  - 제스처 종료 시 최종 배율·포커스를 단 1회 커밋하고, 더블탭 줌에는 160ms `Animatable` 보간 전환 및 실시간 배율 배지(`배율 N%`)를 적용했습니다.
- **PDF 단일 페이지/편집 (`app/src/main/java/kr/documentstudio/ui/PdfCanvasEditor.kt`)**:
  - 스케일되지 않는 외부 `Box`에서 `PointerEventPass.Initial`로 2손가락 핀치를 감지해 `AndroidView` 입력 역행렬 진동을 차단하고, GPU `graphicsLayer` 실시간 프리뷰 + 제스처 종료 1회 커밋 + 더블탭 보간 전환을 적용했습니다.
- **한글 HWP/HWPX (`web/hangul/studio-touch.ts`)**:
  - 핀치 중 `touchmove`마다 동기 호출되던 `viewportManager.setZoom()`과 `documentStudioHost.toolsChanged()` 폭주를 제거하고, `#scroll-content`에 `requestAnimationFrame` 기반 GPU CSS `translate3d(...) scale(...)` 실시간 프리뷰를 적용했습니다.
  - `touchend` 시 CSS transform 해제와 동시에 최종 배율·포커스를 엔진에 단 1회 동기 커밋하며, 더블탭 줌이 직전 배율로 자연스럽게 복귀하도록 개선했습니다.

### 2.2 사용자 친화적 화면 틀 & 메뉴·클릭 동선 개편
- **홈 화면 (`app/src/main/java/kr/documentstudio/ui/WorkspaceHome.kt`)**:
  - `파일 변환`·`폴더 탐색·파일 검색`을 1줄 병렬 액션 바로 정리하고, 새 문서 포맷 카드를 컴팩트한 가로형 카드로 개편해 **최근 작업 · 복구** 목록이 스크롤 없이 상단에 보이도록 개선했습니다.
  - 최근 파일 검색창에 원탭 지우기 버튼(`검색어 지우기`)을 추가하고, 미저장 복구본이 있는 문서에 `복구 가능` 배지를 표시했습니다.
- **상단 헤더 & 오버플로우 메뉴 (`app/src/main/java/kr/documentstudio/ui/StudioApp.kt`)**:
  - `48.dp` 헤더에 미저장 상태 점 표시 및 읽기 모드 `편집하기` 버튼 시인성(`FilledTonalIconButton`)을 강화했습니다.
  - 18개 평면 `DropdownMenu`를 4개 그룹(`보기 · 모드`, `문서 · 전환`, `저장 · 백업 · 복구`, 기타·설정)과 아이콘·구분선으로 재구성했습니다.
  - 전체 화면 복귀 버튼을 우상단에서 엄지가 닿기 편한 하단 우측(`Alignment.BottomEnd`) 반투명 알약 버튼으로 이동했습니다.
- **공통 웹 UI · 한글 · Office (`shared/editor-ui/dist/studio-editor-ui.{js,css}`, `web/hangul/host.{js,css}`, `officeruntime/src/main/assets/dist/studio-policy.js`)**:
  - 공통 `popup()`에 섹션 소제목(`heading`) 지원 및 활성 터치 피드백을 추가하고, 한글/Office 팝업 메뉴를 용도별 그룹으로 정리했습니다(자주 쓰는 보기·확대 항목을 최상단 배치).
  - 웹 전체 화면 복귀 버튼(`.studio-reader-reveal`)을 하단 우측 엄지 영역으로 이동하고, 한글 `host.css`와 Office `studio-policy.js`에 OS 다크 모드 크롬 스타일을 완비했습니다(기존 `48px` 헤더·`48px` 도크 레이아웃 계약 100% 보존).

### 2.3 편집 편의성 향상
- **TXT / Markdown 원탭 빠른 편집 바 (`app/src/main/java/kr/documentstudio/ui/FormatWorkspace.kt`, `app/src/main/java/kr/documentstudio/ui/MobileEditorControls.kt`)**:
  - 키보드 포커스를 뺏지 않는 `QuickEditBar`를 `MobileEditorDock` 바로 위에 배치해 Markdown(`B`, `I`, `H`, `•`, `☑`, `` ` ``, `URL`, `⊞`, `Tab`, `⇤`, `⇄`) 및 TXT/코드(`Tab`, `⇤`, `()`, `{}`, `[]`, `""`, `⇄`, `줄바꿈`, `줄번호`, `↑`, `↓`) 작업을 시트를 열지 않고 원탭으로 수행할 수 있습니다.
  - `NativeEditorController`에 `insertSnippet()`(선택 감싸기/커서 중앙 배치)과 `indentLines()`(다중 줄 들여쓰기/내어쓰기)를 추가했습니다.
  - `MobileEditorSheet`에 상단 드래그 핸들 pill과 둥근 모서리를 적용하고, PDF 읽기 하단 바에 원탭 `−`/`+` 빠른 줌 버튼 및 보기 설정 배율 프리셋(`75%`~`300%`)을 추가했습니다.
- **한글 선택 플로팅 메뉴 (`web/hangul/studio-touch.ts`, `web/hangul/mobile-tools.js`)**:
  - 선택 영역 중앙 X 기준 스마트 좌우 클램핑, 상단 공간 부족 시 하단 자동 배치, 다크 모드 대응, `기울임` 빠른 버튼을 추가했습니다.

## 3. 실행된 검증 결과
- **전체 모바일 릴리스 CI (`mobile-release.yml`, Run `50435332749`, Commit `15bf365`)**: **통과**
  - Android 계측 테스트: **73 / 73 통과** (실패·오류·건너뜀 0건 — `ReadingUxTest`, `CommonMobileUiTest`, `ViewerNavigationTest`, `QualityUiTest`, `NativeHangulModeSmokeTest`, `NativeOfficeModeSmokeTest`, `NativeHangulEditingTest`, `P0ModeUiTest` 등 전수 통과)
  - 단위 테스트: **182 / 182 통과** (`core` 133, `officeruntime` 2, `app` 47 — 신규 `quickEditHelpersWrapSnippetsAndIndentLinesCleanly` 포함)
  - JavaScript 단위 테스트: **29 / 29 통과** (신규 `popup menu renders section headings...` 포함)
  - Chromium 모바일 레이아웃(`compact-web-metrics.json`): 3개 뷰포트 모두 헤더 `48px`, 도크 `48px`, 엔진 `viewport - 96px` 계약 충족 및 실제 터치 핀치 통과
  - 설치 공존성: `v0.8.13-preview`(`kr.documentstudio.scrollpreview`) 설치 상태에서 `v0.8.14-preview`(`kr.documentstudio.uxpreview`) 신규 설치·재설치 시 기존 APK 해시 및 비공개 데이터 보존 검증 완료
- **보안·릴리스 구조 점검 (`quality-security.yml`, Run `50435332891`, Commit `15bf365`)**: **통과**
  - Release APK 디버그/테스트 픽스처 미포함, `INTERNET` 권한 없음, 공개 Maven 의존성 OSV 권고 일치 0건
- **스크롤 성능 비교 (`reader-scroll-performance.yml`, Run `50433070853`, Commit `5debc3c`)**: **통과** (동일 Android 35 x86_64 SwiftShader 에뮬레이터)
  - PDF 스크롤: baseline 중앙값 `51.36ms` / p95 `150.62ms` → candidate 중앙값 `50.24ms` / p95 `134.20ms`
  - TXT 스크롤: baseline 이동 거리 `5,553px` (중앙값 `53.43ms`) → candidate 이동 거리 `6,963px` (중앙값 `83.63ms`, 소프트웨어 GPU 특성상 장거리 관성 프레임 포함)

## 4. 미검증 항목 및 제한 사항
- **실기기 미검증**: 실제 ARM64 휴대폰, TalkBack 전수, S펜, 실기기 60fps 체감은 아직 검증되지 않았습니다.
- **상용 출시 미완료**: 본 빌드는 개발 서명 프리뷰이며 정식 서명·스토어 배포·외부 보안 감사·네이티브/Wasm 전체 보안 검토가 남아 있습니다.
- **범위 제한**: 기존과 동일하게 한글 PDF는 페이지 이미지 방식이며, 편집 가능한 PDF→Word, DOCX↔HWPX, 일괄 변환, 문법 강조는 포함하지 않았습니다.
