#!/usr/bin/env bash
set -euo pipefail
ROOT=artifacts/reader-scroll-performance
AAPT="$ANDROID_HOME/build-tools/35.0.0/aapt2"
for label in baseline candidate; do
  apk="$ROOT/apks/$label.apk"
  pkg=$("$AAPT" dump badging "$apk" | sed -n "s/package: name='\([^']*\)'.*/\1/p")
  adb install -r "$apk"
  adb install -r "$ROOT/apks/$label-test.apk"
  adb shell am force-stop com.android.launcher3
  mkdir -p "$ROOT/$label"
  adb shell am instrument -w -r -e class kr.documentstudio.ReaderScrollPerformanceTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$ROOT/$label/instrumentation.txt"
  adb pull "/sdcard/Android/data/$pkg/files/reader-scroll/." "$ROOT/$label/"
  python3 - "$ROOT/$label" <<'PY'
import json,pathlib,sys
p=pathlib.Path(sys.argv[1]);log=(p/'instrumentation.txt').read_text()
assert 'OK (2 tests)' in log and 'FAILURES!!!' not in log,log[-8000:]
for name in ('text','pdf'):
 r=json.loads((p/(name+'.json')).read_text());assert r['samples']>=10 and r['sourceUnchanged'] and r['sixActualAndroidSwipes']
PY
  adb shell am force-stop "$pkg"
  adb uninstall "$pkg.test"
  adb uninstall "$pkg"
done
python3 - <<'PY'
import json,pathlib,os,shutil
root=pathlib.Path('artifacts/reader-scroll-performance')
result={'baselineCommit':os.environ['BASELINE_SHA'],'candidateCommit':os.environ['GITHUB_SHA'],'environment':'same Android35 x86_64 Pixel7, SwiftShader, RAM3072MiB; baseline then candidate; fixed six actual swipes; window TOTAL_DURATION, not physical FPS','records':{label:{name:json.loads((root/label/(name+'.json')).read_text()) for name in ('text','pdf')} for label in ('baseline','candidate')}}
(root/'comparison.json').write_text(json.dumps(result,indent=2));print('READER_SCROLL_PERFORMANCE',json.dumps(result));shutil.rmtree(root/'apks')
PY
