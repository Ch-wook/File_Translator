# 문서 스튜디오 `0.8.17-preview` 완성도·애플 iOS 스타일 UI 및 확대·축소 끊김 제거 보고서

## 1. 작업 목표
- `0.8.16-preview` 실기기 사용 피드백("야매티가 많이 나는 마감", "화면 축소·확대 시 툭툭 끊기는 현상")을 전면 분석해, 앱 전반을 **Apple iPhone (파일·Pages·메모·미리보기)** 수준의 일관된 마감으로 끌어올리고, 확대·축소 제스처의 끊김과 1프레임 스냅 원인을 구조적으로 제거했습니다.
- `0.8.16-preview`에서 도입한 압축 Release APK 패키징(`useLegacyPackaging = true`, `debuggable = false`, `v1+v2+v3` 비디버그 서명, 16KB ELF 정렬)과 모든 기존 문서 엔진(Compose/PDFBox, Rhwp 0.8.7, Collabora/LibreOffice)은 그대로 유지했습니다.

## 2. 핵심 개선 내역

### A. 확대·축소 끊김 및 1프레임 점프 근본 해결
1. **PDF 연속 보기 ([`PdfContinuousReader.kt`](../app/src/main/java/kr/documentstudio/ui/PdfContinuousReader.kt))**
   - **120Hz 전체 재구성 제거**: 기존에는 `liveScale`을 컴포저블 본문에서 직접 읽어 핀치 매 터치 샘플마다 `LazyColumn`과 모든 가시 페이지가 재구성되었음 → 독립 컴포저블 `PdfZoomBadge`로 격리하고 `graphicsLayer` 드로우 단계에서만 스케일/이동을 읽도록 변경.
   - **코루틴 취소·재시작 스팸 제거**: 핀치 도중 매 프레임 배지 타이머 코루틴을 취소·재생성하던 로직을 `holdZoomBadge()` / `releaseZoomBadge()`로 분리.
   - **커밋 시 1프레임 가로 스냅-점프 제거**: `zoom` 커밋 프레임에 `ScrollState.scrollTo`가 다음 프레임에 반영되며 생기던 1프레임 점프를, 커밋 프레임에 `liveTranslation = Offset(-panDelta, 0f)`로 정확히 상쇄한 뒤 `withFrameNanos`에서 `pan.scrollTo`와 동시에 `Offset.Zero`로 해제하도록 동기화.
   - **빠른 연속 확대/축소 버튼 누적(`targetZoom`)**: `+`/`−` 연속 탭 시 목표 배율을 즉시 누적하며 부드러운 보간 애니메이션 적용.
2. **PDF 단일·편집 뷰어 ([`PdfCanvasEditor.kt`](../app/src/main/java/kr/documentstudio/ui/PdfCanvasEditor.kt))**
   - **중복 스케일 감지 충돌 제거**: Compose `PointerEventPass.Initial` 핀치와 `AndroidView`(`PdfObjectCanvas`)의 `ScaleGestureDetector.onScale`이 동시에 `zoom`을 변경하던 이중 스케일 버그를 제거.
   - **양축 1프레임 스냅 제거 & 스크롤 디바운스**: 가로·세로 `ScrollState` 커밋을 `graphicsLayer` 오프셋과 프레임 동기화하고, `verticalPosition` 상태 보고에 `debounce(180)` 적용.
   - **Apple 미리보기 용지 표면**: 탁한 회색 배경/1dp 테두리를 다크 대응 데스크 표면(`#ECECF1` / `#111216`) + 그림자 용지 카드(`shadowElevation = 3.dp`)로 교체.
3. **한글 뷰어·편집기 ([`studio-touch.ts`](../web/hangul/studio-touch.ts))**
   - **핀치 커밋 초점 점프 수정**: `setZoom`에 최종 좌표 대신 초기 앵커 초점(`startX, startY`)을 전달한 뒤 손가락 이동량(`last - start`)만큼 정확히 스크롤 보정해 릴리스 점프 제거.
   - **rAF 배지 갱신 & `transitionend` 동기화**: 핀치 중 배지 DOM 갱신을 `requestAnimationFrame`으로 통합하고, 더블탭 확대는 `transitionend` 이벤트로 깔끔하게 커밋.
   - **iOS 콜아웃 바**: 선택 플로팅 메뉴를 반투명 다크 iOS 콜아웃 바와 `#007AFF` 선택 핸들로 업그레이드.
4. **오피스 뷰어 ([`studio-policy.js`](../officeruntime/src/main/assets/dist/studio-policy.js))**
   - 배율 변경 시 반투명 iOS 배율 배지(`#studio-office-zoom-pill`)와 하단 배율 필 칩 추가.

### B. 앱 전반 Apple iPhone 수준 완성도 업그레이드
1. **적응형 앱 아이콘 및 테마 ([`ic_app.xml`](../app/src/main/res/drawable-v26/ic_app.xml), [`StudioTheme.kt`](../app/src/main/java/kr/documentstudio/ui/StudioTheme.kt), [`WorkspaceComponents.kt`](../app/src/main/java/kr/documentstudio/ui/WorkspaceComponents.kt))**
   - 기존 단색 청록 사각형 아이콘을 블루 그라데이션 + 입체 문서 페이지 **Adaptive Icon + Monochrome(Android 13+ Material You)** 벡터로 전면 교체.
   - `styles.xml` / `values-night/styles.xml` 시작 윈도우 배경을 `#F2F2F7` / `#0E1014`, 강조색을 `#007AFF` / `#0A84FF`로 통일.
   - Apple iWork 스타일 포맷 스쿼클 그라데이션 아이콘(Word 블루, Excel 그린, PowerPoint 오렌지, 한글 스카이블루, PDF 레드, 텍스트 인디고)과 정교한 타이포그래피 스케일 적용.
2. **공통 iOS 디자인 시스템 ([`IosDesignSystem.kt`](../app/src/main/java/kr/documentstudio/ui/IosDesignSystem.kt))**
   - `IosModalDialog`, `IosGroupedCard`, `IosGroupedRow`, `IosSectionLabel`, `IosHairline`, `IosIconSquare`, `IosSearchBar` 공통 컴포넌트 구축.
3. **홈 화면 전면 개편 ([`WorkspaceHome.kt`](../app/src/main/java/kr/documentstudio/ui/WorkspaceHome.kt))**
   - Apple 파일 앱 스타일 상단 원형 필 검색바, 경계선 없는 히어로 액션(`파일 열기` / `새 문서`), `파일 변환 · 폴더 탐색` 통합 그룹 카드, 경계선 없는 빠른 새 문서 타일, 통합 Inset Grouped 최근 문서 리스트(인셋 헤어라인 구분선 + 즐겨찾기·필터 필), 차분한 빈 상태 화면으로 재설계.
4. **모든 다이얼로그·보조 화면 및 문서 뷰어 크롬 통일**
   - [`StudioApp.kt`](../app/src/main/java/kr/documentstudio/ui/StudioApp.kt) (상단바, 드롭다운 메뉴, 파일 정보, iPhone 설정 스타일 `SettingsDialog` 및 하위 화면, `SearchDialog`), [`SaveRecoveryDialog.kt`](../app/src/main/java/kr/documentstudio/ui/SaveRecoveryDialog.kt), [`FolderBrowser.kt`](../app/src/main/java/kr/documentstudio/ui/FolderBrowser.kt), [`BackupPasswordDialog.kt`](../app/src/main/java/kr/documentstudio/ui/BackupPasswordDialog.kt), [`OcrDialog.kt`](../app/src/main/java/kr/documentstudio/ui/OcrDialog.kt), [`ConversionActivity.kt`](../app/src/main/java/kr/documentstudio/ConversionActivity.kt) (edge-to-edge + Inset Grouped), [`FormatWorkspace.kt`](../app/src/main/java/kr/documentstudio/ui/FormatWorkspace.kt) (PDF 하단 세그먼트 배율 바, `EncodingDialog`), [`MarkdownPreview.kt`](../app/src/main/java/kr/documentstudio/ui/MarkdownPreview.kt) (Apple Notes/Books 스타일 읽기 타이포그래피), [`studio-editor-ui.css`](../shared/editor-ui/dist/studio-editor-ui.css)를 일관된 iOS 스타일로 통합.

## 3. 자동 검증 결과 (빌드 커밋 `0fd742bbef6099be117f85d4844cdf1fad93e4af`)
- **패키지 / 버전**: `kr.documentstudio.polishpreview` / `versionCode 27` / `0.8.17-preview` (`문서 스튜디오 0.8.17 프리뷰`)
- **CI 워크플로**:
  - `Build and verify mobile editing APKs` (Run `52694920975`): **성공**
  - `Release structure and public dependency audit` (Run `52694921042`): **성공** (권한 `INTERNET` 미포함, Release 디버그 픽스처 0건, 알려진 취약점 0건)
  - `Reader scrolling frame comparison` (Run `52694920780`): **성공** (Android 35 x86_64 에뮬레이터 6회 스와이프 비교 통과; PDF 중앙값 `38.69ms`·p95 `100.18ms`, TXT 중앙값 `59.71ms`·p95 `99.08ms`)
- **테스트 합계**: Android 계측 **73/73**, 단위 테스트 **182/182** (`core` 133 + `officeruntime` 2 + `app` 47), JavaScript **29/29** — 실패·오류·건너뜀 **0건**.
- **설치·공존성 검증**: `v0.8.16-preview`(`kr.documentstudio.releasepreview`)가 설치된 상태에서 신규 설치, `MainActivity` 실행, `debuggable=false` 확인, 동일 서명 재설치, 기존 `v0.8.16-preview` APK 해시 및 실행 유지 모두 통과.
- **APK 산출물**:
  - `document-studio-0.8.17-preview-arm64-v8a.apk`: **213,218,152 bytes (213.22 MB)**, SHA-256 `40e538e11c5c0a13d38b694f49064260d08fe9d9170a44865a7e1c6ca7e97f01`, `debuggable=false`, `testOnly=false`, `elf16k=true`, 서명 `v1+v2+v3`
  - `document-studio-0.8.17-preview-x86_64.apk`: **220,926,341 bytes (220.93 MB)**, SHA-256 `e43e51e79dca40551a28c61164a3b7b78ae946eff70da6748b279cd8bf50890a`

## 4. 미검증·제한 사항
- 실제 ARM64 물리 휴대폰에서의 60fps 체감 프레임·발열·TalkBack·S펜 테스트는 CI 에뮬레이터 환경 특성상 수행되지 않았습니다.
- 정식 스토어 배포 키 서명 및 Google Play 상용 출시 검증은 미완료 상태인 프리뷰 빌드입니다.
