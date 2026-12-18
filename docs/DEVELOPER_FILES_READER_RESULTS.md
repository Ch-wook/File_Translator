# 문서 스튜디오 0.8.12-preview — 개발 파일·전체 페이지·스크롤 보완

실제 공개된 0.8.11 소스 `be60ca4c5460f5b15e3d49c6699669a68c7aaa1f`에서 이어서 수정했다. 미푸시0.8.0 원본을 복구한 것이 아니다. 현재 문서는 최종 Android 검증 진행 상태이며, 상용 출시 완료 판정이 아니다.

## 1. 확인한 문제와 원인

| 사용자 문제 | 실제 확인 사항 |
|---|---|
| ENV·JSON·설정/코드 파일 열기 실패 | 기존 판별은 TXT/MD 확장자 또는 text/* MIME 중심이었다. 파일 제공자가 application/octet-stream/application/json으로 전달하면 정상 UTF-8 개발 파일을 거부했다. |
| 다른 이름으로 저장하면 확장자 변경 | 앱이 파일명에 .txt를 붙였고, Android 저장 창도 text/plain 요청에 따라 .txt를 붙일 수 있었다. 이름과 ACTION_CREATE_DOCUMENT의 MIME을 함께 수정했다. |
| 한글 스크롤이 손을 떼면 즉시 끝남 | 읽기 입력 보호를 위해 직접 처리하던 터치 이동에 관성이 없었고 모든 touchmove에서 스크롤을 반영했다. |
| TXT 읽기 스크롤 | Android 텍스트 선택과 드래그가 같은 경로에 있었다. 첫 관성 구현은 실제 Android 검사에서 실패했고, 읽기 드래그를 분리해 재검사한다. 편집 입력은 기존 경로를 유지한다. |
| PDF 스크롤 중 갱신 부담 | 매 픽셀의 읽기 위치를 상위 Compose 화면 상태로 전달했다. 새 페이지를 최종 해상도로 그리며 빠른 스크롤 중에도 반복 작업이 발생했다. |
| Markdown 재열기 시 맨 위로 복귀 | 실제 파싱 전에 빈 HTML을 먼저 열어 읽던 위치가 0으로 덮일 수 있었다. |
| 전체 검사 시작 실패 | 새 CI 서버에 Chromium이 없는데 첫 브라우저 검사보다 뒤에서 설치했다. 캐시 유무와 관계없이 먼저 설치하도록 수정했다. |

사용자가 겪은 특정 원본 파일은 제공받지 않아 동일 파일의 첫 쪽 현상을 재현했다고 주장하지 않는다. 기존 원본 엔진을 유지하며 생성한 다중 페이지와 강제 쪽 나눔 없는 문서를 구분해 검증한다. 첫 쪽 복제나 빈 쪽 추가를 사용하지 않는다.

## 2. 실제 수정과 사용 방법

- 파일 열기/폴더 탐색/다른 앱의 열기로 MD·ENV·JSON·YAML·TOML·XML·HTML·Kotlin·Java·JS/TS·Python·셸·SQL·로그·Dockerfile·Makefile·dotfile 등을 텍스트로 연다. 확장자만 신뢰하지 않고 실제 바이트·인코딩·크기를 검사한다. 스크립트나 HTML은 실행하지 않는다. PDF·Office·한글의 실제 컨테이너는 기존 엔진으로 연다.
- 최초 진입은 읽기다. 필요한 때 편집을 선택한다. 원래 이름·확장자, BOM·선택 인코딩·줄바꿈을 보존하고 동일한 안전 저장·복구 경로를 사용한다. `.env`를 `.txt`로 변환한 것처럼 표시하지 않는다. 파일 정보는 실제 이름의 확장자와 텍스트 보기임을 표시한다.
- 홈은 개발 파일 열기를 안내하고 최근 문서의 텍스트 분류에도 개발 파일을 포함한다. 보기 설정의 실제 글꼴·크기·줄바꿈·줄 번호·야간 보기를 재사용한다. TXT/코드의 글꼴은 화면 표시 설정이며 파일 서식으로 저장하지 않는다.
- 한글 읽기는 이동을 프레임마다 묶고 손을 뗀 뒤 감속한다. 새 터치·핀치·쪽 이동·맞춤·복원·화면 이탈은 이전 이동을 중단한다. 편집·개체·한국어 조합 입력 경로는 유지한다.
- TXT는 읽기 중 드래그가 일정 거리를 넘으면 네이티브 스크롤로 처리하고 OverScroller로 감속한다. 길게 누르기와 선택 핸들, 편집 입력을 구분한다. 도구/탐색을 누르면 남은 이동을 멈춘다.
- PDF는 기본 세로 연속 보기와 모든 논리 페이지를 유지한다. 읽기 좌표 전달을 완충하고 닫을 때는 실제 마지막 위치를 직접 읽는다. 이동 중 새 쪽은 작은 실제 미리보기를 먼저 그리고 정지 후 최종 해상도를 채운다. 확대·이동은 문서 서식을 바꾸지 않는다.
- Markdown은 실제 본문 준비 후 처음 표시해 위치를 복원한다. 원문과 미리보기, 표/코드 블록 스크롤·읽기 설정을 유지한다. 문서를 다시 파싱하며 확대하거나 글꼴 크기를 파일에 쓰지 않는다.

## 3. 상용 제품·플랫폼과 비교한 기준

실제 상용 앱의 APK를 동일 기기에서 벤치마크한 결과가 아니다. 다음 공개 사용 안내와 플랫폼 코드를 확인해 사용자 흐름을 비교했다.

| 기준 자료 | 확인한 흐름 | 이번 범위 |
|---|---|---|
| [Adobe Acrobat 모바일 보기 모드](https://helpx.adobe.com/acrobat/mobile/view-manage-files/viewing-modes.html) | 연속/한 페이지/읽기/야간 모드 선택 | 원본 연속 보기·명시적 한 페이지·맞춤·야간 보기를 유지. Acrobat Liquid Mode 수준의 원문 재배치는 구현했다고 주장하지 않는다. |
| [VS Code 언어 지원](https://code.visualstudio.com/docs/languages/overview) | 파일 형식에 맞는 원문 표시와 언어 구분 | 개발 파일의 안전한 원문 보기·편집·파일명 보존. 문법 강조·자동 완성·실행/터미널·LSP는 추가하지 않았다. |
| [Android OverScroller](https://developer.android.com/reference/android/widget/OverScroller) | 손을 뗀 뒤 감속하는 네이티브 이동 | TXT 읽기에서 사용. 한글 WebView는 프레임 기반 감속을 별도로 사용한다. |
| [Android FileUtils의 파일명/MIME 처리](https://github.com/aosp-mirror/platform_frameworks_base/blob/master/core/java/android/os/FileUtils.java) | MIME에 맞춰 확장자를 붙일 수 있음 | 명시적 원래 파일명을 보존하는 generic MIME으로 텍스트 저장 요청. Android 계약과 실제 저장/재열기를 검사한다. |

## 4. 실제 검증 결과

| 검사 | 현재 결과 |
|---|---|
| 로컬 JavaScript | 기존28건 통과, 실패0. |
| 로컬 실제 Rhwp/Chromium | HWPX20쪽의 화면 Canvas/내보내기 각각 다른20개 해시, 관성·쪽 이동 시 관성 취소·핀치·더블 탭·마지막 위치 재열기·문서 쓰기0 통과. |
| 자연 페이지 나눔 | 명시적 쪽 나눔과 반복 section 속성을 제거한120문단이 실제17쪽으로 배치됐고 마지막 쪽 접근·첫/마지막 그림 차이·문서 쓰기0을 확인했다. 모든 특수 조판의 호환성을 증명한 결과는 아니다. |
| Android 개발 파일/읽기 | 초기13건 중 TXT 관성1건 실패. 수정본의3건 집중 검사 진행 중. 실패를 통과로 바꾸거나 제외하지 않는다. |
| 전체 Android | 수정본73건 실행 중. HWPX20/DOCX12/PPTX30/XLSX3시트·원거리 셀/PDF100쪽, 실제 손가락 PDF 스크롤·서식·저장·서명·변환·복구를 포함한다. |
| 성능 비교 | 실제0.8.11 기준과 수정본에 동일6회 손가락 스와이프를 적용해 API35 창 TOTAL_DURATION 표본을 수집 중. 실제 휴대폰 FPS·입력→첫 프레임 지연·최대 RAM은 별도다. |
| 보안 | 공개 Maven157개에서 권고 일치0인 선행 검사가 통과. 최종 앱 구조 검사는 재실행 중. fresh npm production 분류0, 전체20건(높음8/치명2 포함)은 미해결이다. |

[로컬 보기 원자료](releases/0.8.12-preview-local-browser.json) · [npm 원자료](releases/0.8.12-preview-node-audit.json)

CI Android는 API35 x86_64 Pixel7, SwiftShader, RAM3072MiB다. 로컬은 Chromium141의412×915 터치 화면이며 Android 실기기 검증과 다르다. 테스트는 생성한 파일만 사용하며 사용자의 ENV·문서·서명을 서버에 업로드하지 않았다.

## 5. 지원 제한과 남은 위험

- 텍스트 편집은 기존2MiB 한도다. 큰 로그의 스트리밍 보기·문법 강조·코드 실행·개발 서버를 제공하지 않는다. 한글 인코딩은 BOM 또는 설정의 UTF-8/MS949 등을 사용하며 임의로 재인코딩하지 않는다.
- Markdown은 임의 스크립트·외부 자원·상대 경로 그림을 자동 실행/다운로드하지 않는다. 코드/설정 파일은 서식 없는 원문이며 JSON/ENV 구문 검증기나 실행 환경을 뜻하지 않는다.
- PDF 연속 보기의 최종 래스터는 쪽당2M픽셀 예산이다. 매우 높은 확대의 선명도·모든 PDF의 원문 재배치나 수정은 보장하지 않는다. 한글/Office 고급 요소·특정 사용자 문서의 첫 쪽 현상은 추가 호환성 확인이 필요하다.
- 실제 ARM64 휴대폰, Samsung/Gboard·S펜·TalkBack·모든 화면 크기·장시간·저장 공간 부족·제공자별 권한 회수/클라우드 저장은 미검증/추가 검증 대상이다. 기존 저장 저널과 이전/최신 복구 사본을 유지한다. SAF 제공자 전체의 원자 교체나 원격 영구 저장을 보장하지 않는다.
- npm의 치명2건은 cross-spawn의 Windows 명령 실행과 Vite 개발 서버 관련 권고다. 현재 CI는 Linux 정적 빌드이고 앱에서 개발 서버를 시작하지 않는다. 그렇다고 최종 APK/전체 native·Wasm의 보안 인증이나 취약점0으로 판정하지 않는다. 빌드 도구20건·PDFBox·전체 라이선스/개인정보·운영 서명/스토어 검토가 남는다.
- 이전 앱 서명키는 없으므로 별도 앱 `kr.documentstudio.readerpreview`, 0.8.12-preview/code22로 제공한다. 기존 앱·복구본·내 서명을 삭제하지 않는다. 외부 저장/백업한 파일로 옮길 수 있으며 비공개 자료는 자동 이관하지 않는다. 개발 서명 프리뷰이고 상용 출시 완료가 아니다.

## 6. 수정 파일과 배포 기록

핵심: `core/.../TextFiles.kt`, `Document.kt`; `DocumentRepository.kt`, `StudioApp.kt`, `WorkspaceHome.kt`, `LineNumberEditText.kt`, `MobileEditorControls.kt`, `MarkdownPreview.kt`, `PdfContinuousReader.kt`, `PdfCanvasEditor.kt`; `web/hangul/studio-touch.ts`, `engine-adapter.ts`; Android MIME 필터·개발 파일/실제 스크롤 시험·자연 페이지 fixture·성능/배포 검사.

기존 Kotlin/Compose·Rhwp0.8.7·Collabora/LibreOffice·PDFBox·파일/복구 모델을 유지한다. 새 프로젝트나 인쇄 기능을 추가하지 않았다. 배포 전 실제 APK의 설치·서명·ABI·엔진 자산·해시, 전체 소스와 태그·패치·Git 이력 및 공개 다운로드를 검증한다. 최종 결과가 나오기 전 빈 Release나 예전 APK를 이번 결과로 안내하지 않는다.
