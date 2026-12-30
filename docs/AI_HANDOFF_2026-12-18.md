# 문서 스튜디오 Android 앱 — AI 작업 인수인계

작성 기준: **2026-12-18 14:10 UTC**. 다음 AI는 실제 저장소와 CI를 다시 확인하고 이어서 작업한다. 이 문서의 시점 이후 상태가 바뀔 수 있다.

## 1. 가장 먼저 알아야 할 현재 상태

**0.8.12-preview의 코드 수정·전체 CI·APK 생성은 완료됐다. 새 GitHub Release 공개와 공개 다운로드 검증은 아직 하지 않았다.**

| 항목 | 확인한 상태 |
|---|---|
| 저장소 | https://github.com/Ch-wook/File_Translator |
| 실제 작업 브랜치 | `codex/hangul-mobile-editing` |
| 최종 앱/엔진 빌드 커밋 | `b34d1ae60e6ad9d15b9dc54f543195997fc91858` |
| 인수인계 정리 직전 원격 HEAD | `02fd7d9d78eb9ed333a7bf19a7bab8bd2cf7bbfc` — 이후 이 문서·검증 원자료를 추가로 푸시한다. 최신 HEAD는 원격에서 조회할 것. |
| Android 전체 검사 | **73건 통과**, 실패/오류/건너뜀0 |
| 단위 검사 | **180건 통과**: core133, Office2, app45 |
| JavaScript | **28건 통과** |
| 추가 집중 Android 검사 | 개발 파일/읽기3건 통과. 전체73건과 중복 합산 금지. |
| APK | ARM64·x86_64 생성, 서명·ABI·16KiB 정렬·소스/엔진 자산 확인 |
| 실제 설치·실행 | API35 x86_64 에뮬레이터에서 검증. 기존0.8.11 앱/검사용 비공개 데이터 보존·동일 서명 재설치 통과 |
| 실제 ARM64 휴대폰 | **미검증** |
| 새 공개 Release | **미게시**. 기존0.8.11을 이번 APK라고 안내하지 말 것. |
| 상용화 판정 | **미완료**. 실기기·접근성·성능·보안/운영 검증이 남음. |

앱 코드는 b34d1ae로 고정한 뒤 문서·검증 자료·배포 검사만 정리하고 있다. 메타데이터 정리만으로 APK를 다시 빌드하거나 다른 CI 작업의 APK로 바꾸지 않는다.

## 2. 사용자 목표와 이미 받은 권한

최신 요청은 다음 세 가지다.

1. Markdown뿐 아니라 `.env`, JSON/YAML/TOML, 소스 코드·설정·로그 등 개발 파일도 열어 읽고 편집하기.
2. 여러 쪽 문서에서 첫 쪽만 보이는 문제, 연속 스크롤·페이지 이동·확대/축소 문제를 실제 엔진에서 점검하고 수정하기.
3. 툭툭 끊기는 스크롤과 읽기 편의성을 개선하고, 상용 제품의 사용자 흐름을 참고하되 실제 검증 범위를 구분하기.

이전부터 Word/Excel/PowerPoint/HWPX/PDF/MD/TXT의 편집·안전 저장·복구·자필 서명·로컬 변환·공통 모바일 UI 개선도 이어지는 작업이다. 새 프로젝트 생성이나 기술 스택 교체, 기존 정상 기능 삭제, 문서의 텍스트 추출 편집기로 대체, 인쇄/인쇄 미리보기 추가는 금지다.

사용자는 코드 수정·GitHub push·PR 정리·APK 빌드·Release 업로드를 이미 요청했다. 반복 허가 질문으로 중단하지 말고 실제 결과를 준비한다. 새 토큰/서명키를 채팅에 요청하거나 명령행·Git URL·로그에 넣지 않는다.

사용자는 **기존 서명키/보안 비밀을 설정하지 않았고, 기존 앱을 보존하는 별도 프리뷰 배포**를 선택했다. 휴대폰 사용자에게 PC 전용 절차만 안내하지 않는다. 인증이 필요하면 ChatGPT 웹/앱의 안전한 GitHub 연결 재인증을 우선한다.

이번 사용자 요청은 작업 인수인계 Markdown 작성이다. 이 문서는 새 Release 공개가 완료됐다고 보고하는 문서가 아니다.

## 3. 과거 소스 복구와 이번 작업의 출처

- 과거 환경의 미푸시0.8.0 커밋 `aa3be049e29e34095ed6b3a9651af17659b638a2`의 소스/패치/APK는 **회수하지 못했다**. 복구했다고 표현하지 않는다.
- 이번 작업의 실제 기준은 원격0.8.11 소스 `be60ca4c5460f5b15e3d49c6699669a68c7aaa1f`다. 확인 가능한 기존 구현에 이어 수정했다.
- 이번 환경에서는 `/workspace/File_Translator`에 저장소가 있고 명령 실행이 가능하다. 초기 저장소는 clean이었다.
- 수정 전 Git 이력은 `/workspace/scratch/file-translator-before-reader-fixes.bundle`에 보존했다.
- 공개0.8.11 검증 ZIP을 내려받아 해시/CRC를 확인하고 기존 테스트 fixture7개만 재사용했다. 이것을0.8.0 복구라고 부르지 않는다.
- 이전 환경 ID·지원 요청용 비공개 복구 정보는 공개 GitHub 문서에 옮기지 않는다. 장애가 파일 삭제나 코드 손상을 뜻한다고 단정하지 않는다.

## 4. 실제 구현한 수정

### 4.1 개발 파일 열기·파일명 보존

- `core/src/main/kotlin/kr/documentstudio/core/TextFiles.kt` 신규: 약90개 확장자와 명시적 설정 파일명·dotfile·MIME을 판별한다.
- 지원 예: MD/Markdown, `.env`/`.env.*`, JSON/JSONL, YAML, TOML, XML/HTML/SVG, Kotlin/Java/JS/TS/Python/셸/SQL, 로그, Dockerfile/Makefile, `.gitignore`/`.editorconfig` 등.
- 실제 헤더가 PDF/Office/HWP 컨테이너이면 원래 엔진을 우선한다. 이름만 `.env`로 바꾼 DOCX를 텍스트로 열지 않는다.
- 실제 인코딩·바이트를 검사한다. 기존2MiB 제한을 읽기 도중에도 적용하고 잘못된 인코딩/NUL/바이너리를 거부한다. 일반 공백·줄바꿈·폼피드·ANSI 로그의 ESC/백스페이스는 보존한다.
- UTF-8 기본, BOM과 설정의 명시 인코딩을 사용한다. BOM/MS949/한글/CRLF 보존을 검사했다. 무조건 UTF-8로 재인코딩하지 않는다.
- `.env` 저장 때 앱이 `.txt`를 붙이는 문제와 Android `text/plain` 저장 요청이 확장자를 덧붙일 수 있는 문제를 함께 수정했다. 원래 이름 + `ACTION_CREATE_DOCUMENT`의 generic MIME을 사용한다.
- 기존 가져오기/작업 사본/저널/복구/원본 보호를 재사용한다. 최초 열기는 보기다. HTML·스크립트를 실행하거나 사용자의 ENV를 외부로 업로드하지 않는다.
- 홈 안내·최근 문서의 텍스트 분류·파일 정보에도 개발 파일을 반영했다. TXT/코드 글꼴은 보기 설정이며 원본 서식처럼 저장하지 않는다.
- 문법 강조, 코드 실행, 터미널, LSP, JSON/ENV 구문 검증, 큰 로그 스트리밍은 구현하지 않았다.

### 4.2 첫 쪽·전체 페이지·확대/탐색

- 기존0.8.11에서 이미 수정한 PDF 기본 단일 쪽 문제, HWP 읽기 보호와 터치 제스처 충돌, Office 실제 쪽/현재 번호 불일치, PPT 스택 전체 맞춤 문제를 코드/문서로 확인하고 유지했다.
- HWP 엔진이 첫 쪽만 파싱한다는 증거는 없었다. 실제 pageCount와 가시 영역 렌더링을 사용한다.
- 이번 CI는 HWPX20쪽의 각각 다른 Canvas/내보내기 해시, 끝 쪽/재열기·연속 이동·핀치·더블 탭·회전·맞춤·읽기 문서 쓰기0을 검사한다.
- 강제 페이지 나눔 없는120문단 fixture를 추가했다. `secPr`를 첫 문단에만 남겨 실제 엔진이 **17쪽**으로 자연 배치하고 마지막 쪽까지 표시함을 확인했다. 반복된 section 속성으로 인위적인 페이지를 만드는 fixture 오류도 피했다.
- DOCX12쪽, PPTX30슬라이드, XLSX3시트/CV5000, PDF100쪽을 실제 Android 엔진에서 검사했다. 첫 쪽 복제/빈 쪽 추가는 없다.
- 사용자가 문제가 난 실제 원본 파일은 받지 못했다. 특정 사용자 파일의 동일 증상을 재현해 완전히 해결했다고 과장하지 않는다. 미해결 파일은 별도 호환성 확인 대상이다.

### 4.3 스크롤·읽던 위치

- HWP/HWPX: `web/hangul/studio-touch.ts`의 touchmove를 requestAnimationFrame으로 묶고 시간 기반 감속을 넣었다. 새 터치·핀치·페이지 이동·맞춤·복원·blur/화면 이탈에서 기존 관성을 중단한다. `engine-adapter.ts` 탐색 경로도 연결했다.
- TXT: `LineNumberEditText.kt`의 읽기 드래그가 touch slop을 넘으면 기존 선택 제스처를 CANCEL하고 네이티브 스크롤을 소유한다. VelocityTracker/OverScroller로 감속한다. 길게 누르기 선택과 편집 입력은 기존 경로를 유지한다. 모드/텍스트/초점/탐색/화면 종료 때 감속을 중단한다.
- PDF: 모든 논리 페이지는 LazyColumn에 유지한다. 페이지별 변경 알림과 좌표 알림을 분리해 매 픽셀 상위 Compose 갱신을 줄였다. 좌표 알림180ms 완충, 닫을 때 실제 마지막 anchor/offset 직접 읽기를 추가했다.
- PDF 새 페이지는 이동 중 작은 실제512px 미리보기를 먼저 그리고 멈춘 뒤 최종 해상도를 채운다. 기존 래스터 재사용·쪽당2M픽셀 제한·최종 요청 크기 기록으로 불필요한 렌더링 반복을 줄인다.
- Markdown: 파싱 전 빈 HTML을 먼저 열면서 저장 위치가0으로 덮이는 문제를 수정했다. 실제 본문이 준비된 뒤 처음 표시하고 위치를 복원한다. 기존 오프라인/스크립트 차단 정책을 유지한다.
- **관성 동작 통과는 프레임 성능 개선 통과와 다르다. 최종 TXT 프레임 지연은 악화된 표본이 있다.**

## 5. 변경 파일 안내

전체 변경 목록은 `git diff --name-only be60ca4c5460f5b15e3d49c6699669a68c7aaa1f HEAD`로 확인한다.

| 영역 | 주요 실제 경로 |
|---|---|
| 판별·디코딩 | `core/src/main/kotlin/kr/documentstudio/core/TextFiles.kt`, `Document.kt` |
| 저장/복구 연결 | `app/src/main/java/kr/documentstudio/data/DocumentRepository.kt` |
| 홈·저장 UI | `app/src/main/java/kr/documentstudio/ui/StudioApp.kt`, `WorkspaceHome.kt` |
| 네이티브 텍스트 | 같은 UI 디렉터리 `LineNumberEditText.kt`, `MobileEditorControls.kt` |
| PDF·MD 위치/표시 | 같은 UI 디렉터리 `PdfContinuousReader.kt`, `PdfCanvasEditor.kt`, `FormatWorkspace.kt`, `MarkdownPreview.kt` |
| 한글 터치 | `web/hangul/studio-touch.ts`, `engine-adapter.ts` |
| 앱 식별/MIME | `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml` |
| Core 신규5건 | `core/src/test/kotlin/kr/documentstudio/core/DeveloperTextFilesTest.kt` |
| Android 신규3건·측정 | `app/src/androidTest/java/kr/documentstudio/DeveloperFileReadingTest.kt`, `ReaderScrollPerformanceTest.kt`, `ReadingUxTest.kt` |
| fixture·실제 브라우저 | `scripts/prepare-viewer-fixtures.py`, `scripts/tests/viewer-pages.cjs`, `viewer-flow.cjs` |
| 설치·패키징 | `scripts/test-mobile-installation.py`, `scripts/package-mobile-release.py` |
| CI·발행 | `.github/workflows/mobile-release.yml`, `reading-ui-focused.yml`, `reader-scroll-performance.yml`, `reader-publication-check.yml`, `publish-reader-preview.yml` |

기존 Kotlin/Compose·Rhwp0.8.7·Collabora/LibreOffice·PDFBox·공통 UI·원본/작업 사본 모델을 유지했다.

## 6. 실제 테스트·원자료

| 검사 | 실행/커밋 | 결과 |
|---|---|---|
| 전체 빌드·73 Android·180 단위·28 JS·독립 저장 파서·설치 | [50248904693](https://github.com/Ch-wook/File_Translator/actions/runs/50248904693), b34d1ae | 성공. 작업 job `154979190119`. |
| 개발 파일·읽기 집중3건 | [50248904399](https://github.com/Ch-wook/File_Translator/actions/runs/50248904399), b34d1ae | 성공. job `154979193184`. 전체73과 중복. |
| 같은 에뮬레이터 프레임 비교 | [50248904749](https://github.com/Ch-wook/File_Translator/actions/runs/50248904749), b34d1ae | 측정 완료. 성능 목표 전체 달성 뜻 아님. job `154979190248`. |
| 최종 unsigned Release 구조·Maven 공개 권고 | [50248904750](https://github.com/Ch-wook/File_Translator/actions/runs/50248904750), b34d1ae | 성공. job `154979189420`. |
| pinned Rhwp fresh npm audit | [50244281514](https://github.com/Ch-wook/File_Translator/actions/runs/50244281514), bf0a54c | 검사 성공, 미해결 권고 있음. engine lock/prepare 소스는 최종과 동일. |
| 발행 스크립트 구문 사전 검사 | [50250113778](https://github.com/Ch-wook/File_Translator/actions/runs/50250113778), 02fd7d9 | Python 블록4개·현재 수량/버전 게이트 성공. 실제 발행 실행 아님. |

Android 조건: API35 x86_64 Pixel7 프로필, SwiftShader, RAM3072MiB, Ubuntu24.04 GitHub Actions. 로컬 실제 Rhwp/Chromium141의412×915 화면 검사도 통과했으나 물리 휴대폰 검증과 다르다.

전체 검사에는 기존 선택 서식·한국어 입력·표/그림·원본 보호·자동 복구·저장 실패·프로세스 중단 복구·서명/변환·독립 파서 재열기가 포함된다. 생성한 fixture의 통과를 모든 파일/고급 서식 무손실 보장으로 확대하지 않는다.

ENV 시험은 실제 `ACTION_CREATE_DOCUMENT`의 제목/MIME을 Instrumentation에서 가로채 FileProvider 목적지에 저장·재열기한다. 모든 외부 DocumentsUI/클라우드 제공자 UI의 인증 결과가 아니다. TXT는 실제 ACTION_UP을 관측해1058→1066→1200→1587 이동을 확인했다.

실패 이력도 유지한다. 초기 TXT 관성 검사는 시간 초과했다. 읽기 드래그 분리와 실제 ACTION_UP 관측으로 수정한 뒤 집중3건·전체73건을 통과했다. 초기 전체 CI는 Chromium 설치 순서 때문에 첫 브라우저 시작 전에 실패했고, 설치를 앞으로 옮긴 최종 실행은 성공했다. 실패한 옛 실행을 최종 합격으로 안내하지 않는다.

저장소의 원자료:

- `docs/releases/0.8.12-preview-build-verification.json`
- `docs/releases/0.8.12-preview-developer-android.json`
- `docs/releases/0.8.12-preview-flow-browser.json`
- `docs/releases/0.8.12-preview-local-browser.json`
- `docs/releases/0.8.12-preview-scroll-performance.json`
- `docs/releases/0.8.12-preview-security.json`
- `docs/releases/0.8.12-preview-node-audit.json`
- 설명 보고서: `docs/DEVELOPER_FILES_READER_RESULTS.md`

## 7. 성능 결과 — 해결되지 않은 부분

기준0.8.11 소스 be60ca4와 후보 b34d1ae에 동일 측정 코드를 넣어 같은 에뮬레이터에서 순차 실행했다. 10,000줄 TXT/100쪽 PDF에 각6회 실제 UiDevice 스와이프를 적용했다. 값은 창 `FrameMetrics.TOTAL_DURATION`의 ms다.

| 형식 | 기준→후보 표본 수 | 중앙값 | p95 |
|---|---:|---:|---:|
| TXT | 66→78 | 51.824→68.738 | 87.868→134.058 |
| PDF | 72→74 | 53.095→52.508 | 170.038→146.743 |

TXT의 관성 기능은 작동하지만 프레임 지연은 이 비교에서 증가했다. PDF는 이 표본에서 감소했으나60fps나 일반적 개선을 증명하지 않는다. 관성으로 이동 거리/표본 수가 달라졌고 소프트웨어 GPU의 영향도 있다. 원자료에 input/measure/draw/sync/commands 구성값과 전체 프레임을 남겼다. 실제 ARM64의 Perfetto/FrameMetrics 추적과 동일 이동 거리 비교가 다음 성능 작업이다. 접근성을 끄거나 측정 기준을 약화해서 수치만 좋아 보이게 만들지 않는다.

전체 앱 최대 RAM·장시간 누수·배터리·모든 버튼100ms·모든 메뉴300ms·실제 휴대폰60fps는 이번에 측정/달성하지 않았다.

## 8. 생성된 APK — 공개 업로드 전

빌드 원본은 전체 CI **50248904693의 산출물**이다. 집중 검사나 성능 작업에서 별도로 빌드한 APK로 바꾸지 않는다. runner마다 디버그 서명이 달라질 수 있다.

| 항목 | 값 |
|---|---|
| versionName / versionCode | `0.8.12-preview` / `22` |
| applicationId | `kr.documentstudio.readerpreview` |
| 런처 표시 | 문서 스튜디오 0.8.12 프리뷰 |
| 배포 형태 | 개발 서명·별도 프리뷰. 기존0.8.11 앱 업데이트가 아닌 함께 설치. |
| Android | 10+ 64비트, Office 기능11+ |
| 실제 검증 | x86_64 설치/실행. ARM64 APK 구조·서명/정렬만 검증; 물리 기기 미실행. |

**ARM64 휴대폰용**

```text
document-studio-0.8.12-preview-arm64-v8a.apk
430327692 bytes
SHA-256: 21e1ff19e37721060ecc0f01d2714a44dd438a82a836d50c55c0eb4d0b78406c
```

**x86_64용**

```text
document-studio-0.8.12-preview-x86_64.apk
442214182 bytes
SHA-256: 5d9311617e6ca025c4c37f6813716471e5a2c6678195971346dcc75bfb292da6
```

공통 인증서 SHA-256:

```text
e62b16b9509acb15c8a6b55e65312dbfde21c835cccb6c8a3d09c8df9c16a8f8
```

GitHub Actions 아티팩트:

- `document-studio-mobile-b34d1ae60e6ad9d15b9dc54f543195997fc91858`, ID `17205773429`, ZIP 896803035bytes. APK2개·전체 소스·검증 ZIP·해시·패치·Git 이력 등 배포 묶음.
- `mobile-release-logs-b34d1ae60e6ad9d15b9dc54f543195997fc91858`, ID `17205683590`, 5842513bytes. 전체 증거/보고서.
- `mobile-candidate-b34d1ae60e6ad9d15b9dc54f543195997fc91858`, ID `17206645730`, 922998190bytes. 패키징 전 보존한 APK·엔진 자산.

조회 시점의 만료 예정은 배포 묶음/로그가 **2027-03-18 07:32 UTC**, 예비 candidate가 **2026-12-25 07:41 UTC**다. 보관 정책이나 수동 삭제로 바뀔 수 있어 실제 API 상태를 우선한다.

**Actions 아티팩트에는 보관 기한이 있다. 다음 AI는 먼저 접근/만료 여부를 확인하고 검증된 동일 APK·소스를 보존한다.** 코드만 다시 빌드해 원래 APK/서명이 복구됐다고 말하지 않는다.

다음 명령은 다음 AI의 실행 환경용이다. 휴대폰 사용자에게 PC 절차를 요구하는 안내가 아니다.

```bash
gh run download 50248904693 --repo Ch-wook/File_Translator \
  --name document-studio-mobile-b34d1ae60e6ad9d15b9dc54f543195997fc91858 \
  --dir artifacts/verified-0812
```

안전한 연결의 인증을 사용한다. 토큰을 명령에 직접 붙이지 않는다. 검증 완료 APK를 재빌드·재서명하지 않고 배포한다.

## 9. GitHub 상태와 이어서 할 배포 작업

- 작업 브랜치: `codex/hangul-mobile-editing`. 앱 최종 b34d1ae 뒤 문서/CI 전용 커밋이 있다.
- PR: https://github.com/Ch-wook/File_Translator/pull/1 — draft/open.
- PR head는 `codex/document-engines`이며 인수인계 시점에는 **be60ca4(0.8.11)**다. 작업 브랜치 최신 코드를 아직 반영하지 않았다. 동일하다고 가정하지 말 것.
- main은 `ec785811be646e4ef0fcf79156864ddaf43de94c`로 보존돼 있다. 사용자 변경을 덮어쓰거나 force push하지 않는다.
- 이전 공개 배포: https://github.com/Ch-wook/File_Translator/releases/tag/v0.8.11-preview — 자산10개. 태그 `7aad16c0868575d68ffa40ff33258b7ef438aa5d`, Release ID `433847618`. 이전 APK 빌드는 f72c0aaa이며 이번 APK가 아니다.
- **v0.8.12-preview 태그/Release/공개 다운로드는 아직 생성·검증하지 않았다.** 예전 빈 draft Release도 이번 배포가 아니다. 기존 Release를 수정/삭제하지 않는다.

새 발행 준비 파일은 `.github/workflows/publish-reader-preview.yml`이다. 기존 검증된 배포 경로를0.8.12에 맞게 수정했으며 사전 구문 검사는 통과했다. **실제 발행은 아직 실행하지 않았으므로 배포 중 발견되는 오류는 처리해야 한다.**

현재 env 필드는 `PENDING`이다. 다음 값을 설정하고 원격 CI/산출물 상태를 다시 확인한다.

```yaml
VERIFIED_SHA: b34d1ae60e6ad9d15b9dc54f543195997fc91858
VERIFIED_RUN: '50248904693'
PERFORMANCE_RUN: '50248904749'
PERFORMANCE_SHA: b34d1ae60e6ad9d15b9dc54f543195997fc91858
SECURITY_RUN: '50248904750'
UI_DRIVER_RUN: '50248904693'
UI_DRIVER_SHA: b34d1ae60e6ad9d15b9dc54f543195997fc91858
NODE_AUDIT_RUN: '50244281514'
NODE_AUDIT_SHA: bf0a54ccf74b8df0779da2b68e9951e87a32a69b
PREVIEW_TAG: v0.8.12-preview
```

발행 순서:

1. 산출물·SHA·서명·빌드 이후 앱 코드 변경 여부를 확인한다. b34d1ae 이후 차이가 문서/CI뿐인지 검사한다.
2. 최종 작업 보고서와 README를 실제 결과로 맞춘다. TXT 프레임 악화·미검증 실기기·보안 권고를 숨기지 않는다.
3. 발행 env를 위 값으로 설정하고 `[reader-publication-check] [native-only]` 커밋으로 사전 검사를 실행한다.
4. `[publish-0812] [native-only]` 커밋으로 새 발행을 실행한다. `workflow_dispatch`만 눌러도 job 조건상 실행되지 않을 수 있으므로 실제 if를 확인한다.
5. 이 workflow는 설치 검증된 두 APK를 재사용하고, 태그와 일치하는 최종 문서 포함 소스 ZIP·패치·bundle·작업 보고서·검증 ZIP·SHA256SUMS를 구성한다.
6. draft에10개 자산을 올려 크기/해시를 읽어 확인한 뒤 prerelease로 공개하고, 익명 다운로드로 모든 자산의 크기/SHA-256을 다시 확인한다. 빈 Release나 업로드 시작을 완료로 보고하지 않는다.
7. 성공 로그의 `PUBLIC_MOBILE_EDITING_DOWNLOADS_VERIFIED`를 `docs/releases/0.8.12-preview-download-verification.json`으로 남긴다. 실제 APK/소스/Release 링크를 README/보고서에 기록한다.
8. PR head를 원격 최신 상태와 비교해 **정상 fast-forward + expected SHA**로 동기화하고 제목/본문을 최신 범위·검증·제한으로 갱신한다. main에 강제 반영하지 않는다.

발행 검사는 전체73/core133/Office2/app45·다중 쪽 실제 이미지·서명/변환·이전 앱 보존·새 앱 ANR·source ZIP 바이트·npm/Maven 범위·기존0.8.11 자산 보존까지 확인하도록 구성했다. 검사 우회나 수량 낮추기로 발행하지 않는다.

## 10. 남은 기능·품질·보안 제한

- 특정 사용자 문서의 첫 쪽 현상: 원본을 받지 못해 동일 파일 재현 미완료. 모든 HWP/Office 고급 요소 호환 보장 아님.
- TXT 관성 후 프레임 지연: 실기기 프로파일링과 동일 이동 거리 비교 필요. 전체 스크롤 성능 문제가 모두 해결됐다고 보고하지 않는다.
- 실제 ARM64·Samsung/Gboard·S펜·TalkBack·큰 글자·모든 화면/장시간·최대 RAM·저장 공간 부족·저장 제공자 권한 회수/클라우드 UI는 추가 검증 대상.
- 텍스트2MiB 제한, 문법 강조/언어 서버/코드 실행/대용량 로그 스트리밍 미구현.
- Markdown 임의 스크립트/원격·상대 경로 이미지 차단 정책 유지. 모든 이미지 링크 지원이라고 표시하지 않는다.
- PDF 연속 보기 최종 래스터는 쪽당2M픽셀 예산이어서 높은 확대 선명도에 한계가 있다. 자유로운 원문 재배치·모든 폰트 수정 기능은 보장하지 않는다.
- 기존 변환: Office→PDF는 네이티브 필터, 한글→PDF는 전체 페이지 이미지 방식. 한글 PDF에서 텍스트 선택/검색/링크 보존은 안 된다. 편집 가능한 PDF→Office, DOCX↔HWPX, 전체 OCR·일괄 변환 등은 완료 기능으로 표시하지 않는다.
- 기존 자필 서명은 실제 PNG 문서 그림 삽입·앱 내부 저장/재사용이다. 인증서 전자서명·완전한 직접 벡터 필기 개체 전체는 아니다.
- 원본과 작업/자동 복구본을 구분한다. 읽기만 하면 저장하지 않는다. 저장 실패를 원본 저장 성공으로 표시하지 않으며 기존 저널/복구 사본을 지우지 않는다.
- fresh npm audit: production 분류0, 전체 **20건(낮음3/보통7/높음8/치명2)** 미해결. cross-spawn Windows 실행과 Vite 개발 서버 관련 치명 권고가 있다. 현재 Linux 정적 빌드·앱 개발 서버 미사용이라는 범위만 설명하고 안전 인증으로 확대하지 않는다.
- 공개 Maven157개 권고 조회 일치0·직접 INTERNET 권한 없음·디버그 검사 구성요소 미포함은 확인했다. 전체 native/Wasm/PDFBox2.0.27·악성 문서·ML Kit/OS IPC·개인정보·라이선스/운영 법무 검토는 남는다.
- 운영 서명/스토어 계정/안정된 업데이트 경로는 미설정이다. 기존 앱·서명·복구본을 삭제하지 말고 외부 저장/백업 파일로 옮기도록 안내한다. 비공개 데이터 자동 이관은 하지 않는다.

## 11. 실행 환경·재현 명령·연속성

현재 작업 경로는 `/workspace/File_Translator`다. 이 세션에서는 AGENTS.md를 찾지 못했다. 다음 환경에서는 다시 확인한다. Java21/Node24/Python/Git/gh는 있지만 로컬 Android SDK/adb/KVM은 없어서 Android 빌드/실행은 GitHub Actions를 사용했다. Java17·SDK36·build-tools35·NDK28.2·CMake3.22.1은 workflow가 설치한다.

```bash
git status --short --branch
git log -5 --oneline
git fetch origin codex/hangul-mobile-editing
git diff --name-only b34d1ae60e6ad9d15b9dc54f543195997fc91858 HEAD
git diff --name-only be60ca4c5460f5b15e3d49c6699669a68c7aaa1f HEAD
```

환경이 바뀌면 먼저 작업 트리·커밋·산출물을 보존한다. 초기화/삭제/캐시 정리부터 하지 않는다. 새 환경에서 저장소를 clone한 것과 예전 미푸시 파일 회수는 다르다.

SDK가 있는 환경의 주요 재현 명령은 다음과 같다. 실제 전체 절차는 `mobile-release.yml`을 기준으로 한다. 변경 없는 동일 검증을 무작정 전부 반복하지 않는다.

```bash
python3 scripts/prepare-open-fixtures.py
python3 scripts/prepare-conversion-fixtures.py
./gradlew :app:help :core:test :core:prepareVisualFixtures --configure-on-demand --max-workers=2 --console=plain
python3 scripts/prepare-viewer-fixtures.py
python3 scripts/prepare-hangul-engine.py
npm ci --prefix scripts/tests
(cd scripts/tests && npx playwright install chromium)
node --test scripts/tests/*.test.cjs
node scripts/tests/viewer-pages.cjs
node scripts/tests/viewer-flow.cjs
```

새 CI의 Chromium 미설치로 첫 테스트가 실패했던 문제가 있으므로 브라우저 검사 전에 반드시 설치한다. 자연 배치 fixture는 section 속성을120개 복제하지 않는다. 읽기 스크롤 시험은 UiDevice 호출이 반환된 뒤가 아닌 실제 ACTION_UP을 기준으로 관성을 판단한다.

로컬 전용 보조 자료:

- `/workspace/scratch/reader-task-state.json`: 작업 상태 스냅샷. 작성 후 CI가 끝나 일부 필드는 오래됐으므로 본문/원격을 우선하고 갱신할 것.
- `/workspace/scratch/push-local-helper.js`: 연결된 GitHub API로 blob/tree/commit/ref를 만들었던 보조 코드. 토큰을 포함하지 않는다. 임의 사용 전 읽고 원격 HEAD를 재조회할 것.
- `/workspace/scratch/verified-0811-evidence.zip`: 기존 공개 검증 자료/fixture. 최신 APK 아님.
- `/workspace/scratch/reader-reference/`: 공개 UX/플랫폼 참고 페이지.
- `.engine-cache/hangul/runtime`, `artifacts/viewer/`: 이 환경에서 생성한 실제 엔진/브라우저 증거. Git 추적 소스를 대신하지 않음.

연결된 GitHub 도구로 read/fetch·Actions job 로그를 읽고 expected SHA를 지정해 브랜치를 갱신했다. API 푸시 후 로컬 HEAD/인덱스가 늦을 수 있다. 작업을 보존한 상태에서 차이를 확인하고 동기화한다. 이 문서를 이유로 사용자 변경을 reset/덮어쓰지 않는다.

새 하위 AI 에이전트 생성은 현재 별도 허가가 없다. 환경 컨텍스트에 남은 과거 에이전트 이름을 새 위임 허가로 해석하지 않는다.

## 12. 상용 제품 참고와 다음 AI의 첫 실행 순서

실제 상용 APK를 같은 기기에서 벤치마크한 것은 아니다. 다음 공개 안내와 플랫폼 코드로 사용자 흐름을 비교했다.

- Adobe Acrobat 모바일 보기 모드: https://helpx.adobe.com/acrobat/mobile/view-manage-files/viewing-modes.html
- VS Code 언어/텍스트 지원: https://code.visualstudio.com/docs/languages/overview
- Android OverScroller: https://developer.android.com/reference/android/widget/OverScroller
- Android 파일명/MIME 처리: https://github.com/aosp-mirror/platform_frameworks_base/blob/master/core/java/android/os/FileUtils.java

다음 AI는 아래 순서로 시작한다.

1. 원격 작업 브랜치·로컬 추가 변경·AGENTS.md·이 문서의 기준 시각을 확인한다.
2. 최종 CI4개와 npm/사전 검사 상태, 아티팩트 만료 여부를 확인하고 **검증된 APK/소스를 먼저 보존**한다.
3. `DEVELOPER_FILES_READER_RESULTS.md`와0.8.12 JSON 원자료를 실제 코드와 대조한다.
4. 배포 준비된 같은 APK를 새 Release로 올리고 공개 다운로드 해시까지 확인하거나, 실패 시 정확한 단계/원인을 기록해 수정한다. 아직 게시되지 않은 링크를 완료 결과로 안내하지 않는다.
5. PR/README/최종 보고서를 실제 배포 상태로 동기화한다.
6. TXT 프레임 지연·문제 원본 문서·실제 ARM64 입력/접근성/저장 제공자 검증을 다음 개선 단위로 진행한다.

최종 보고는 **실제 수정·실행한 테스트·부분 지원/미구현·실기기 여부·남은 성능/보안 문제·실제 APK/소스/커밋/PR/Release**를 구분한다. 코드 작성/합격한 생성 샘플/CI 성공만으로 상용 서비스 전체 완료를 선언하지 않는다.
