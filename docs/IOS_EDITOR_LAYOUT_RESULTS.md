# 문서 스튜디오 0.8.15-preview 애플 iPhone 스타일 편집 도구 레이아웃 개편 보고서

## 1. 작업 개요
- **대상 브랜치**: `codex/hangul-mobile-editing` (`main` 미변경)
- **검증 빌드 커밋**: `714f2b360e6901c1c20ab11247327e2e544f8c6b`
- **패키지 / 버전**: `kr.documentstudio.ioseditpreview` / `versionCode 25` / `0.8.15-preview` (`문서 스튜디오 0.8.15 프리뷰`)
- **기존 프리뷰 공존**: `v0.8.14-preview` (`kr.documentstudio.uxpreview`)와 별도 앱으로 공존하며 기존 APK 해시 및 비공개 데이터를 보존합니다.

## 2. 핵심 개선 내역 (Apple iPhone Pages·Notes·iWork 벤치마킹)

### 2.1 공통 Apple iOS 디자인 시스템 & 공유 웹 인스펙터 프리미티브
- **네이티브 테마 (`app/src/main/java/kr/documentstudio/ui/StudioTheme.kt`)**:
  - Apple iOS 그룹 표면 계층으로 색 토큰을 정비했습니다(라이트: 그룹 배경 `#F2F2F7`, 카드 표면 `#FFFFFF`, 세그먼트 트랙 `#E5E5EA`, 기본 강조색 `#007AFF` / 다크: 배경 `#0E1014`, 카드 표면 `#1C1C1E`, 세그먼트 트랙 `#2C2C2E`, 강조 칩 `#3A3A3C`).
- **공통 웹 인스펙터 CSS (`shared/editor-ui/dist/studio-editor-ui.css`)**:
  - `.studio-ui-sheet`에 iOS 그룹 배경(`#F2F2F7` / 다크 `#1C1C1E`), 상단 `18px` 둥근 모서리, 중앙 `36px×4px` 그랩바 pill, 원형 닫기 버튼을 적용했습니다.
  - 한글·Office 공통 iOS 레이아웃 프리미티브(`.studio-ios-section`, `.studio-ios-card`, `.studio-ios-segment`, `.studio-ios-scroll`, `.studio-ios-sizes` 6열 크기 그리드, `.studio-ios-grid`, `.studio-ios-disclosure`, `.studio-ios-swatches`/원형 `36px` `.studio-ios-swatch`, `.studio-ios-primary-btn`)를 정의하고 기존 `48px` 헤더·`48px` 도크 레이아웃 계약을 100% 유지했습니다.

### 2.2 네이티브 Compose 편집 컨트롤 & 인스펙터 시트 (TXT·Markdown·PDF)
- **공통 iOS Compose 프리미티브 (`app/src/main/java/kr/documentstudio/ui/MobileEditorControls.kt`)**:
  - `IosInspectorCard`, `IosSegmentedBar`, `IosPillStrip`, `IosToggleRow`(Material3 `Switch`), `IosDisclosureRow`를 추가했습니다.
  - `QuickEditBar`를 iPhone Notes/Pages 키보드 액세서리 바 스타일(입체 키캡 pill)로 고도화하고, `MobileEditorSheet`에 iOS 그룹 배경·`20.dp` 둥근 상단 모서리·그랩바·`44.dp` 터치 영역을 유지한 `32.dp` 원형 닫기 버튼을 적용했습니다.
- **포맷별 인스펙터 전면 재구성 (`app/src/main/java/kr/documentstudio/ui/FormatWorkspace.kt`)**:
  - `글자`, `문단`, `표`, `그림`, `삽입`, `편집`/`찾기`, `보기 설정`/`더보기` 전체 시트를 불규칙한 평면 버튼 나열에서 iOS 그룹 카드 + 세그먼트 바 + 가로 스크롤 칩 + 스위치 행 구조로 재구성했습니다.

### 2.3 한글(HWP/HWPX) 편집 인스펙터 개편
- **한글 모바일 도구 & 호스트 스타일 (`web/hangul/mobile-tools.js`, `web/hangul/host.css`)**:
  - `글자` 탭의 `굵게`/`기울임`/`밑줄`을 `#tools.studio-ios-segment` 세그먼트 바로, `문단`/`목록`/`표`/`그림`/`삽입`/`쪽`/`클립보드`/`더보기` 기본 도구를 `#tools.studio-ios-grid` 균일 타일 그리드로 정리했습니다.
  - 세부 설정 패널을 `글꼴 · 크기`(전체 폭 글꼴 선택 행 + 스테퍼 + 6열 2줄 크기 그리드 `[8..32]`), `글자 스타일` 세그먼트, `색상`(원형 스와치), `한글 글자 모양`, `글자 서식` 그리드, `줄 간격`/`들여쓰기 · 간격`, `새 표 만들기`/`셀 이동 · 선택`, `찾기 · 바꾸기`, `자주 쓰는 기호` 카드 및 하단 전체 폭 `설정 완료` 버튼으로 재구성했습니다.

### 2.4 Office(Word·Excel·PowerPoint) 편집 인스펙터 개편
- **Office 모바일 정책 (`officeruntime/src/main/assets/dist/studio-policy.js`)**:
  - `글자`/`서식`, `문단`, `표`, `셀`, `수식`, `시트`, `시트 목록`, `슬라이드`, `도형`, `그림`/`개체`, `삽입`, `더보기` 전체 탭을 동일한 iOS 그룹 카드·세그먼트 바·6열 크기 그리드·원형 색상 스와치·균일 타일 그리드로 통일했습니다.
  - `찾기` 시트를 iPhone Safari/Pages 스타일의 단일 행 검색 바(`[찾을 내용] [이전 결과] [다음 결과]`)로 컴팩트화해 소프트 키보드가 열린 상태에서도 모든 검색 버튼이 가리지 않고 노출되도록 개선했으며, 헤더 `48px` 터치 영역 계약을 유지했습니다.

## 3. 실행된 검증 결과
- **전체 모바일 릴리스 CI (`mobile-release.yml`, Run `50482489248`, Commit `714f2b3`)**: **통과**
  - Android 계측 테스트: **73 / 73 통과** (실패·오류·건너뜀 0건 — `ReadingUxTest`, `CommonMobileUiTest`, `ViewerNavigationTest`, `QualityUiTest`, `ConversionIntegrationTest`, `NativeHangulModeSmokeTest`, `NativeOfficeModeSmokeTest`, `NativeHangulEditingTest`, `NativeOfficeFontTest`, `P0ModeUiTest` 등 전수 통과)
  - 단위 테스트: **182 / 182 통과** (`core` 133, `officeruntime` 2, `app` 47)
  - JavaScript 단위 테스트: **29 / 29 통과**
  - Chromium 모바일 레이아웃(`compact-web-metrics.json`): 3개 뷰포트 모두 헤더 `48px`, 도크 `48px`, 엔진 `viewport - 96px`, 시트 높이 제한 충족 및 실제 터치 핀치 통과
  - 설치 공존성: `v0.8.14-preview`(`kr.documentstudio.uxpreview`) 설치 상태에서 `v0.8.15-preview`(`kr.documentstudio.ioseditpreview`) 신규 설치·재설치 시 기존 APK 해시 및 비공개 데이터 보존 검증 완료
- **보안·릴리스 구조 점검 (`quality-security.yml`, Run `50482489528`, Commit `714f2b3`)**: **통과**
  - Release APK 디버그/테스트 픽스처 미포함, `INTERNET` 권한 없음, 공개 Maven 의존성 OSV 권고 일치 0건
- **스크롤 성능 비교 (`reader-scroll-performance.yml`, Run `50482489514`, Commit `714f2b3`)**: **통과** (동일 Android 35 x86_64 SwiftShader 에뮬레이터)
  - PDF 스크롤: baseline 중앙값 `35.79ms` / p95 `73.16ms` → candidate 중앙값 `38.71ms` / p95 `83.50ms`
  - TXT 스크롤: baseline 이동 거리 `5,532px` (중앙값 `33.54ms` / p95 `55.41ms`) → candidate 이동 거리 `7,777px` (중앙값 `85.19ms` / p95 `113.78ms`, 소프트웨어 GPU 특성상 장거리 관성 프레임 포함)

## 4. 미검증 항목 및 제한 사항
- **실기기 미검증**: 실제 ARM64 휴대폰, TalkBack 전수, S펜, 실기기 60fps 체감은 아직 검증되지 않았습니다.
- **상용 출시 미완료**: 본 빌드는 개발 서명 프리뷰이며 정식 서명·스토어 배포·외부 보안 감사·네이티브/Wasm 전체 보안 검토가 남아 있습니다.
- **범위 제한**: 기존과 동일하게 한글 PDF는 페이지 이미지 방식이며, 편집 가능한 PDF→Word, DOCX↔HWPX, 일괄 변환, 문법 강조는 포함하지 않았습니다.
