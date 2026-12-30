#!/usr/bin/env python3
"""Verify both ABI packages, full Android results and their corresponding source archive."""
import hashlib,json,os,pathlib,re,shutil,struct,subprocess,urllib.request,zipfile,xml.etree.ElementTree as ET
root=pathlib.Path.cwd();out=root/'artifacts/delivery';out.mkdir(parents=True,exist_ok=True)
ci=root/'artifacts/ci';ci.mkdir(parents=True,exist_ok=True)
tools=pathlib.Path(os.environ['ANDROID_HOME'])/'build-tools/35.0.0'
name='document-studio-0.8.17-preview';pkg='kr.documentstudio.polishpreview';sha=os.environ.get('STUDIO_APK_BUILD_SHA',os.environ['GITHUB_SHA'])
# Recovery may add only delivery metadata; the preserved app code must be identical.
source_sha=os.environ['GITHUB_SHA']
if sha!=source_sha:
    subprocess.run(['git','merge-base','--is-ancestor',sha,'HEAD'],check=True)
    changes=subprocess.check_output(['git','diff','--name-only',sha,'HEAD'],text=True).splitlines()
    assert all(p=='README.md' or p=='scripts/package-mobile-release.py' or p.startswith(('docs/','.github/workflows/')) for p in changes),changes
def digest(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def elf_alignments(z,entry):
    with z.open(entry) as f:
        header=f.read(64);endian='<' if header[5]==1 else '>';wide=header[4]==2
        offset=struct.unpack_from(endian+('Q' if wide else 'I'),header,32 if wide else 28)[0]
        size,count=struct.unpack_from(endian+'HH',header,54 if wide else 42)
        f.seek(offset);programs=f.read(size*count)
    aligns=[]
    for i in range(count):
        values=struct.unpack_from(endian+('IIQQQQQQ' if wide else 'IIIIIIII'),programs,i*size)
        if values[0]==1:aligns.append(values[-1])
    assert aligns and all(v>=16384 for v in aligns),(entry.filename,aligns)
    return aligns
apks=[];engine_assets=[]
for abi in ('arm64-v8a','x86_64'):
    apk=root/'artifacts/mobile-build'/(abi+'.apk')
    assert apk.stat().st_size<300_000_000,(abi,apk.stat().st_size)
    signature=subprocess.check_output([str(tools/'apksigner'),'verify','--verbose','--print-certs',str(apk)],text=True)
    signature_all=subprocess.check_output([str(tools/'apksigner'),'verify','--verbose','--min-sdk-version','21',str(apk)],text=True)
    (ci/(abi+'-signature.txt')).write_text(signature+'\n--- min-sdk-version 21 ---\n'+signature_all)
    assert 'Verified using v3 scheme (APK Signature Scheme v3): true' in signature,signature
    assert 'Verified using v1 scheme (JAR signing): true' in signature_all,signature_all
    assert 'Verified using v2 scheme (APK Signature Scheme v2): true' in signature_all,signature_all
    assert 'Verified using v3 scheme (APK Signature Scheme v3): true' in signature_all,signature_all
    assert 'CN=Android Debug' not in signature,signature
    subprocess.run([str(tools/'zipalign'),'-c','-P','16','4',str(apk)],check=True)
    manifest=subprocess.check_output([str(tools/'aapt2'),'dump','badging',str(apk)],text=True)
    (ci/(abi+'-manifest.txt')).write_text(manifest)
    xml=subprocess.check_output([str(tools/'aapt2'),'dump','xmltree',str(apk),'--file','AndroidManifest.xml'],text=True)
    (ci/(abi+'-manifest-tree.txt')).write_text(xml)
    assert "name='"+pkg+"'" in manifest and "versionCode='27'" in manifest and "versionName='0.8.17-preview'" in manifest
    assert 'application-debuggable' not in manifest,manifest
    assert 'testOnly' not in xml and 'KoreanImeFixture' not in xml,xml
    for dbg in ('DocumentOpenFixtureProvider','HangulProbeProvider','OfficeProbeProvider','FailingProvider','SaveCrashFixtureService'):
        assert dbg not in xml,(abi,dbg)
    permissions=subprocess.check_output([str(tools/'aapt2'),'dump','permissions',str(apk)],text=True)
    assert 'android.permission.INTERNET' not in permissions
    cert=re.findall(r'certificate SHA-256 digest: (.+)',signature);assert len(cert)==1
    with zipfile.ZipFile(apk) as z:
        assert z.testzip() is None
        for dex in z.namelist():
            if re.fullmatch(r'classes\d*\.dex',dex):
                assert b'Lkr/documentstudio/fixtures/KoreanImeFixture;' not in z.read(dex),'Test-only IME leaked into main APK'
        libraries=[p for p in z.infolist() if p.filename.startswith('lib/') and p.filename.endswith('.so')]
        assert {p.filename.split('/')[1] for p in libraries}=={abi}
        assert 'lib/'+abi+'/libandroidapp.so' in z.namelist()
        aligns={p.filename:elf_alignments(z,p) for p in libraries}
        for p in (root/'.engine-cache/hangul/runtime').rglob('*'):
            if not p.is_file():continue
            entry='assets/'+p.relative_to(root/'.engine-cache/hangul/runtime').as_posix()
            data=p.read_bytes();assert z.read(entry)==data,entry
            if abi=='arm64-v8a':engine_assets.append({'path':entry,'sha256':hashlib.sha256(data).hexdigest()})
        assert engine_assets
        for shared in (root/'shared/editor-ui/dist').glob('*'):
            if shared.is_file():
                assert z.read('assets/dist/'+shared.name)==shared.read_bytes()
                assert z.read('assets/hangul/'+shared.name)==shared.read_bytes()
        font_manifest=json.loads((root/'config/studio-fonts.json').read_text())
        checked_fonts=[]
        for family in font_manifest['families']:
            for item in family['files']:
                filename=item['filename']
                folder='font-licenses' if filename.endswith('.txt') else 'fonts'
                data=(root/'.engine-cache/studio-fonts/assets'/folder/filename).read_bytes()
                assert len(data)==item['size'] and hashlib.sha1(b'blob '+str(len(data)).encode()+b'\0'+data).hexdigest()==item['gitBlob']
                assert z.read('assets/'+folder+'/'+filename)==data
                if folder=='fonts':
                    assert z.read('assets/unpack/user/fonts/'+filename)==data
                    checked_fonts.append(dict(family=family['family'],file=filename,sha256=hashlib.sha256(data).hexdigest()))
        assert len(checked_fonts)==15
        (ci/('bundled-fonts-'+abi+'.json')).write_text(json.dumps(checked_fonts,indent=2))
        assert z.read('assets/unpack/user/fonts/NotoSansKR.ttf')==(root/'app/src/main/assets/fonts/NotoSansKR.ttf').read_bytes()
        assert z.read('assets/dist/studio-policy.js')==(root/'officeruntime/src/main/assets/dist/studio-policy.js').read_bytes()
    filename=name+'-'+abi+'.apk';shutil.copy2(apk,out/filename)
    apks.append({'file':filename,'applicationId':pkg,'versionCode':27,'versionName':'0.8.17-preview','abi':abi,'bytes':apk.stat().st_size,
                 'sha256':digest(apk),'certificateSHA256':cert[0],'elf16k':True,'testOnly':False,'debuggable':False,'schemes':['v1','v2','v3']})
assert apks[0]['certificateSHA256']==apks[1]['certificateSHA256']
# Refuse a future incompatible update to this preview identity.
releases=json.loads(subprocess.check_output(['gh','api','repos/Ch-wook/File_Translator/releases?per_page=50'],text=True))
for release in releases:
    if release['draft'] or release['tag_name']=='v0.8.17-preview':continue
    for asset in release.get('assets',[]):
        if not asset['name'].endswith('-apk-metadata.json'):continue
        with urllib.request.urlopen(asset['browser_download_url'],timeout=60) as response: previous=json.load(response)
        for old in previous.get('apks',[]):
            if old['applicationId']==pkg:
                assert old['certificateSHA256']==apks[0]['certificateSHA256'],'Signing key differs from an existing preview. Configure the original secure STUDIO_KEYSTORE; do not publish an incompatible update.'
android=json.loads((ci/'android-summary.json').read_text())
assert os.environ['EMULATOR_OUTCOME']=='success' and android=={'tests':73,'failures':0,'errors':0,'skipped':0},android
install=json.loads((root/'artifacts/mobile-install/summary.json').read_text())
assert install['cleanInstallWithoutTestFlag'] and install['releaseNonDebuggable'] and install['coexistsWith0816'] and install['priorApkHashUnchanged'] and install['priorLaunchPreserved'] and install['sameSignerReinstallSucceeded']
mobile=json.loads((root/'artifacts/hangul-mobile/mobile-engine-results.json').read_text())
assert {r['format'] for r in mobile}=={'hwp','hwpx'} and len(mobile)==2,mobile
for r in mobile:
    assert r['partialSelection'] and r['savedAndReopened'] and r['autosave'] and r['atomicPasteUndoRedo'] and r['pendingFormatSaved'] and r['queuedCloseJoinsAutosave'] and r['failedClosePreservesWork'] and r['duplicateCloseCoalesced'] and r['failedFormatBlocksClose'],r
    assert r['structure']['mergeSplitCycles']==3 and all(v is True or k=='mergeSplitCycles' for k,v in r['structure'].items()),r
old_browser=json.loads((root/'artifacts/document-engines/hangul-browser-results.json').read_text());assert len(old_browser)==5
js=(ci/'javascript.log').read_text()
js_counts={key:int(value) for key,value in re.findall(r'^(?:#|ℹ)\s+(tests|pass|fail|cancelled|skipped)\s+(\d+)\s*$',js,re.M)}
assert js_counts=={'tests':29,'pass':29,'fail':0,'cancelled':0,'skipped':0},(js_counts,js)
assert 'MOBILE_INDEPENDENT_ROUND_TRIP' in (ci/'roundtrip.log').read_text()
regression=json.loads((ci/'open-regression/summary.json').read_text())
assert regression=={'before':{'tests':3,'failures':3,'errors':0,'skipped':0},'after':{'tests':3,'failures':0,'errors':0,'skipped':0}},regression
evidence=root/'artifacts/native-android/native-document-open'
for item in ('metadata-free-hwp.json','metadata-free-hwpx.json','distribution-read-only.json'):
    proof=json.loads((evidence/item).read_text())
    assert all(v is True or k=='originalSha256' for k,v in proof.items()),proof
flow=json.loads((root/'artifacts/viewer/hwpx-flow-results.json').read_text())
assert flow['pages']>5 and flow['lastPageReached'] and flow['distinctFirstLast'] and flow['documentWrites']==0 and not flow['errors'] and not flow['external'],flow
viewer=json.loads((root/'artifacts/viewer/hwpx-20-results.json').read_text())
assert viewer['pages']==20 and viewer['uniqueRenderedPages']==20 and viewer['uniqueVisibleCanvasPages']==20 and viewer['documentWrites']==0
assert all(viewer[k] for k in ('continuousScroll','directLastPage','actualChromiumTouchPinch','actualChromiumSingleTouchScroll','inertialScrollAfterRelease','pageJumpCancelsFling','readingDoubleTapZoom','reopenedLastPage','panAfterZoom','modeSwitchPagePreserved','phoneLandscapeViewport','fitPage','retry','originalUnchanged')),viewer
pdf_viewer=json.loads((root/'artifacts/native-android/native-reading-ux/pdf-100-page-navigation.json').read_text())
assert pdf_viewer['pages']==100 and all(pdf_viewer[k] for k in ('mixedSizesAndRotation','actualOneFingerScroll','actualTwoPointerZoom','doubleTapZoom','page100ReachedAndRestored','sourceHashUnchanged','visibleInkRendered','hiddenInkNotDisclosed')),pdf_viewer
for filename,keys in {'developer-env':['readonlyFirst','preservedCrLfAndKorean','sourceUnchanged','savedAndReopened','originalFilenamePreserved','createDocumentContractPreservesExtension'],'text-kinetic-scroll':['actualAndroidTouch','afterReleaseMotion','sourceUnchanged'],'markdown-reopen-position':['realBodyLoaded','restoredAfterParse','sourceUnchanged']}.items():
    proof=json.loads((root/'artifacts/native-android/native-reading-ux'/(filename+'.json')).read_text())
    assert all(proof[k] is True for k in keys),proof
markdown_reader=json.loads((root/'artifacts/native-android/native-reading-ux/markdown-reader-tools.json').read_text())
assert all(markdown_reader[k] for k in ('nativeTopBottomNavigation','bundledFontSupplied','fontChangesViewportPixels','displayZoomAppliedWithoutReplacingWebView','scriptsAndNetworkDisabled','sourceUnchanged')),markdown_reader
for filename in ('viewer-20.hwpx','viewer-12.docx','viewer-30.pptx','viewer-large.xlsx'):
    proof=json.loads((root/'artifacts/native-android/native-viewer'/(filename+'.json')).read_text())
    assert all(proof[k] for k in ('completed','workingUnchanged','originalUnchanged','actualAndroidPinch','nativeRotation','readingDoubleTapZoom','doubleTapStaysReadonly')),proof
    if filename.endswith(('.hwpx','.docx')):assert proof['actualAndroidContinuousScroll'] is True
    if filename.endswith('.pptx'):assert proof['actualAndroidSlideSwipe'] is True and proof['middlePageReached'] is True and proof['slidePositionPreserved'] is True and proof['documentFocalPointPreserved'] is True and proof['finalState']['index']==29 and .8 <= proof['fitViewportCoverage'] <= 1.05
    if filename.endswith('.xlsx'):assert proof['distantCell']=='CV5000' and proof['distantCellReachedBySearch'] is True
reports={}
for module in ('core','officeruntime','app'):
    totals={k:0 for k in ('tests','failures','errors','skipped')}
    for p in (root/module/'build/test-results').rglob('TEST-*.xml'):
        result=ET.parse(p).getroot()
        for k in totals:totals[k]+=int(result.get(k,0))
    assert totals['tests']>0 and totals['failures']==totals['errors']==totals['skipped']==0,(module,totals)
    reports[module]=totals
subprocess.run(['git','archive','--format=zip','-o',str(out/(name+'-source.zip')),'HEAD'],check=True)
tracked={}
for entry in subprocess.check_output(['git','ls-tree','-r','-z','HEAD']).split(b'\0'):
    if not entry:continue
    meta,path=entry.split(b'\t',1);mode,kind,blob=meta.split();assert kind==b'blob'
    tracked[path.decode()]=blob.decode()
with zipfile.ZipFile(out/(name+'-source.zip')) as z:
    assert z.testzip() is None
    assert {p.filename for p in z.infolist() if not p.is_dir()}==set(tracked)
    for path,blob in tracked.items():
        data=z.read(path);assert hashlib.sha1(b'blob '+str(len(data)).encode()+b'\0'+data).hexdigest()==blob,path
with (out/(name+'-changes.patch')).open('wb') as f:
    subprocess.run(['git','diff','--binary','862f98ed0e5ed4574ffa93c633236a9458608723','HEAD'],stdout=f,check=True)
subprocess.run(['git','apply','--check','--reverse',str(out/(name+'-changes.patch'))],check=True)
subprocess.run(['git','bundle','create',str(out/(name+'-history.bundle')),'--all'],check=True)
subprocess.run(['git','bundle','verify',str(out/(name+'-history.bundle'))],check=True)
layout=json.loads((root/'artifacts/mobile-ui/compact-web-metrics.json').read_text())
assert len(layout)==3
for sample in layout:
    assert sample['closed']['header']['height']==48 and sample['closed']['#edit-dock']['height']==48
    assert sample['closed']['#engine']['height']==sample['viewport']['height']-96
font_result=json.loads((root/'artifacts/native-android/native-office-font/summary.json').read_text())
assert all(font_result[k] is True for k in ['selectedNativeFont','independentSizeAndColor','unselectedPreserved','nativeSaved','parserReopened','engineReopened','originalProtected'])
assert font_result['independentBoldItalicUnderline'] is True and font_result['bundledFamilies']==6
calc_result=json.loads((root/'artifacts/native-android/native-office-font/calc-summary.json').read_text())
assert calc_result['nativeFormulaResults']==15 and all(calc_result[k] is True for k in ['nativePaste','nativeCellFontBoldSize','nativeNewSheet','providerSaved','parserReopened','engineReopened','originalProtected']),calc_result
conversion=root/'artifacts/native-android/native-conversion'
for filename in ('pptx.json','docx.json','xlsx.json','portable.json','signature.json','office-publish-recovery.json'):
    proof=json.loads((conversion/filename).read_text())
    assert all(value is True or key=='pages' for key,value in proof.items()),proof
signatures=json.loads((root/'artifacts/signature-conversion/signature-results.json').read_text())
assert len(signatures)==2 and all(r['savedAndReopened'] and r['tableStructurePreserved'] and r['damagedLibraryBlocked'] and r['failedLibraryPersistenceRetainsVisibleAndSavedEntries'] for r in signatures)
metadata={'commit':sha,'sourceArchiveCommit':source_sha,'physicalDeviceTested':False,'apks':apks}
(out/(name+'-apk-metadata.json')).write_text(json.dumps(metadata,indent=2))
(ci/'apk-engine-assets.json').write_text(json.dumps(engine_assets,indent=2))
summary={'commit':sha,'sourceArchiveCommit':source_sha,'version':'0.8.17-preview','applicationId':pkg,'androidEmulatorOutcome':os.environ['EMULATOR_OUTCOME'],
         'androidTests':android,'signatureConversionVerified':True,'viewerBrowser':viewer,'pdf100Viewer':pdf_viewer,'markdownReader':markdown_reader,'nativeMultiPageFormats':4,'signatureEngineTests':signatures,'unitTests':reports,'installation':install,'mobileEngineTests':mobile,'originalBrowserScenarios':len(old_browser),'javascriptTests':29,'independentPartialFormattingParser':True,'physicalDeviceTested':False,'nativeCalc':calc_result,'additionalBundledFontFamilies':6,'apks':apks}
(ci/'summary.json').write_text(json.dumps(summary,indent=2))
with zipfile.ZipFile(out/(name+'-verification.zip'),'w',zipfile.ZIP_DEFLATED) as z:
    for folder in ('artifacts/open-fixtures','artifacts/ci','artifacts/mobile-install','artifacts/hangul-mobile','artifacts/viewer','artifacts/signature-conversion','artifacts/mobile-ui','artifacts/native-android','artifacts/document-engines',
                   'core/build/test-results','officeruntime/build/test-results','app/build/test-results','app/build/outputs/androidTest-results','app/build/reports','core/build/visual-fixtures'):
        for p in (root/folder).rglob('*'):
            if p.is_file():z.write(p,p.relative_to(root))
(out/'README.txt').write_text("문서 스튜디오 0.8.17 프리뷰 0.8.17-preview\n\n휴대폰: document-studio-0.8.17-preview-arm64-v8a.apk\nx86_64는 해당 아키텍처·에뮬레이터용입니다. Android10+ 64비트, Office는Android11+입니다.\n\n별도 프리뷰: 문서 스튜디오 0.8.17 프리뷰 / kr.documentstudio.polishpreview. 기존 0.8.16 앱·비공개 데이터를 보존합니다. 이전 앱을 삭제하지 마세요. 저장·백업한 파일로 이동할 수 있으며 내 서명·복구본은 자동 이관하지 않습니다.\n\n애플 iPhone 수준의 앱 완성도 전면 개선 및 확대·축소 끊김 제거 업데이트입니다: 1) PDF 연속/단일 뷰어의 핀치 중 120Hz 전체 재구성, 중복 스케일 감지, 커밋 시 1프레임 스냅-점프를 제거하고 한글 핀치 초점 수학 및 Office 배율 배지를 정비, 2) 적응형 블루 문서 런처 아이콘(Adaptive + Monochrome), iOS 타이포그래피·컬러 토큰, Apple iWork 스타일 포맷 스쿼클 아이콘 적용, 3) 홈 화면을 Apple 파일 앱 스타일(상단 필 검색바, 경계선 없는 빠른 새 문서 타일, 통합 Inset Grouped 최근 문서 리스트)로 전면 개편, 4) 설정·새 문서·검색·저장 복구·폴더 탐색·암호화 백업·OCR·파일 변환·파일 정보·Markdown 미리보기까지 앱 전체를 통일된 iOS Inset Grouped 디자인으로 마감, 5) 0.8.16의 압축 Release APK(약 213MB, debuggable=false, v1+v2+v3 비디버그 서명) 패키징을 그대로 유지했습니다.\n\n앱은 INTERNET 권한을 요청하지 않습니다. Google ML Kit·운영체제의 개인정보 동작과 전체 라이선스·보안은 별도 검토 대상입니다. 진단에는 문서명·경로·예외 원문을 기록하지 않습니다. 내부 저장소 전체를 별도 암호화하지는 않습니다.\n\n한글 PDF는 페이지 이미지 방식입니다. OCR·편집 가능한 PDF→Word·DOCX↔HWPX·직접 벡터 필기·일괄 변환은 추가하지 않았습니다. 실제 ARM64 휴대폰·TalkBack·S펜·실기기 60fps·정식 서명·스토어 검증은 미완료입니다. 상용 출시 완료가 아닌 프리뷰이며, 과거 미푸시0.8.0 원본 복구본이 아닙니다.\n\n통과·실패·성능 수치·보안 제한은 work-report.md와 verification.zip을 확인하세요.\n빌드 커밋: "+sha+'\n')
(out/'SHA256SUMS').write_text(''.join(digest(p)+'  '+p.name+'\n' for p in sorted(out.iterdir()) if p.is_file()))
print('MOBILE_RELEASE_VERIFIED',json.dumps(summary),flush=True)
