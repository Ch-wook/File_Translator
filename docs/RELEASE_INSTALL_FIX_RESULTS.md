# 문서 스튜디오 0.8.16-preview 모바일 다운로드·설치 오류 수정 보고서

## 1. 작업 개요
- **대상 브랜치**: `codex/hangul-mobile-editing` (`main` 미변경)
- **검증 빌드 커밋**: `cd72d76207e951e3248581330e60d66d1b0b1e04`
- **패키지 / 버전**: `kr.documentstudio.releasepreview` / `versionCode 26` / `0.8.16-preview` (`문서 스튜디오 0.8.16 프리뷰`)
- **기존 프리뷰 공존**: `v0.8.15-preview` (`kr.documentstudio.ioseditpreview`)와 별도 앱으로 공존하며 기존 APK 해시 및 비공개 데이터를 보존합니다.

## 2. 확인된 원인 및 수정 내역

### 2.1 원인 분석 (`v0.8.15-preview` 실APK 바이너리·서명 점검)
1. **비압축 430.5MB 초대용량**: `lib/*.so` (`227.20MB`)와 디버그 `*.dex` 19개(`83.18MB`)가 비압축(STORED) 상태로 패키징되어 모바일 브라우저 다운로드 중단·손상 및 설치 시 과도한 저장 공간 요구로 `"앱이 설치되지 않았습니다"` 오류를 유발했습니다.
2. **디버그 APK(`assembleDebug`) 배포**: `android:debuggable="true"`이며, 디버그 테스트 전용 Provider/Service 6개(`DocumentOpenFixtureProvider`, `HangulProbeProvider`, `OfficeProbeProvider`, `FailingProvider`, `FileProvider.testfiles`, `SaveCrashFixtureService`) 및 `ui-test-manifest`가 포함되어 있었습니다.
3. **`CN=Android Debug` 임시 키 + v2 단일 서명**: `v1=false`, `v2=true`, `v3=false`로 서명되어 있어 삼성 One UI / Play 프로텍트 및 일부 제조사 패키지 인스톨러 호환성·보안 차단에 취약했습니다.

### 2.2 적용된 수정 (`app/build.gradle.kts`, `.github/workflows/mobile-release.yml`, `scripts/`)
1. **APK 용량 50.5% 절감 (`430.53MB` → `213.19MB`)**:
   - `packaging.jniLibs.useLegacyPackaging = true` 및 `packaging.dex.useLegacyPackaging = true`를 적용해 네이티브 `.so`와 `.dex`를 압축 패키징했습니다.
   - 모든 18개 `.so`의 16KB ELF `PT_LOAD` 정렬(`p_align >= 16384`)과 `zipalign -c -P 16 4` 검증은 그대로 유지됩니다.
2. **진짜 Release APK(`assembleRelease`)로 배포 전환**:
   - 휴대폰용 `arm64-v8a` 및 에뮬레이터용 `x86_64` 배포 APK 모두 `:app:assembleRelease`로 빌드합니다.
   - `android:debuggable="false"`이며 디버그 테스트 Provider/Service 6개와 `ui-test-manifest`가 완전히 제거되었습니다.
3. **비디버그 서명 + APK 서명 스키마 v1·v2·v3 전체 활성화**:
   - `enableV1Signing = true`, `enableV2Signing = true`, `enableV3Signing = true`를 활성화하고, 비디버그 RSA-2048 인증서(`CN=Document Studio Preview, O=Document Studio, L=Seoul, C=KR`)로 서명했습니다.
   - `apksigner verify` 기본 검증(v3)과 `--min-sdk-version 21` 검증(v1·v2·v3 3종 모두 `true`) 및 ZIP 내부 `META-INF/CERT.SF`/`CERT.RSA` + Signing Block `0x7109871a`(v2)·`0xf05368c0`(v3) 존재를 확인했습니다.
4. **기능 유지**: `v0.8.15-preview`의 애플 아이폰(iOS Pages·Notes·iWork) 스타일 전체 편집 도구 레이아웃 최적화 및 `v0.8.14-preview`의 부드러운 GPU 확대/UX 개편 내역은 100% 그대로 포함됩니다.

## 3. 실행된 검증 결과
- **모바일 Release APK 빌드·설치·에뮬레이터 전수 검증 (`mobile-release.yml`, Run `52528991368`, Commit `cd72d76`)**:
  - **APK 크기**: ARM64 **`213,189,419 bytes` (`213.19 MB`)**, x86_64 **`220,897,601 bytes` (`220.90 MB`)**
  - **실제 Android 15 에뮬레이터 Release 설치 검증 (`test-mobile-installation.py`)**: `v0.8.15-preview` 공존 상태에서 Release APK 신규 설치(`-t` 없음), `MainActivity` 실제 실행(`Status: ok`), `run-as` 거부(`debuggable=false` 확인), 동일 서명 재설치(`adb install -r`)·재실행, 기존 `v0.8.15-preview` APK 해시 및 비공개 데이터 보존 **모두 통과**
  - **Android 계측 테스트**: **73 / 73 통과** (실패·오류·건너뜀 0건)
  - **단위 테스트**: **182 / 182 통과** (`core` 133, `officeruntime` 2, `app` 47)
  - **JavaScript 단위 테스트**: **29 / 29 통과**
  - *참고*: Run `52528991368`의 마지막 패키징 스크립트 1줄(`apksigner verify` 기본 출력에서 `minSdk=29`의 v3 우선 검증으로 인해 v1이 `false`로 출력되는 문제)을 `--min-sdk-version 21` 병행 검증으로 수정하고, 앱 코드·APK를 단 1바이트도 재빌드하지 않은 동일 검증 바이너리를 패키징·발행했습니다.
- **보안·릴리스 구조 점검 (`quality-security.yml`, Run `52528991126`, Commit `cd72d76`)**: **통과** (`INTERNET` 권한 없음, 디버그 픽스처 미포함, Maven OSV 권고 일치 0건)
- **스크롤 성능 비교 (`reader-scroll-performance.yml`, Run `52528991076`, Commit `cd72d76`)**: **통과**
  - PDF 스크롤: baseline 중앙값 `45.05ms` / p95 `100.89ms` → candidate 중앙값 `44.56ms` / p95 `88.87ms`
  - TXT 스크롤: baseline 이동 거리 `5,544px` (중앙값 `39.16ms` / p95 `72.92ms`) → candidate 이동 거리 `8,668px` (중앙값 `71.33ms` / p95 `114.36ms`)

## 4. 미검증 항목 및 휴대폰 설치 안내
- **실기기 미검증**: 실제 ARM64 휴대폰, TalkBack 전수, S펜, 실기기 60fps, 운영 스토어 서명은 아직 검증되지 않았습니다.
- **휴대폰 설치 시 참고**: 카카오톡·네이버 등 앱 내장 브라우저에서는 대용량 GitHub 릴리즈 리다이렉트가 막힐 수 있으므로 **Chrome 또는 삼성 인터넷 브라우저**에서 직접 다운로드하시고, 삼성 갤럭시에서 **설정 → 보안 및 개인정보 보호 → 보안 위험 자동 차단**이 켜져 있는 경우 프리뷰 APK 설치 시 일시 해제 또는 '출처를 알 수 없는 앱 설치' 허용이 필요합니다.
