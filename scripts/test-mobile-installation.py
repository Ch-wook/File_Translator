#!/usr/bin/env python3
"""Verify a fresh mobile preview install alongside the published 0.8.9 and a data-preserving reinstall."""
import hashlib,json,os,pathlib,shutil,subprocess,urllib.request
ROOT=pathlib.Path.cwd();OUT=ROOT/'artifacts/mobile-install';OUT.mkdir(parents=True,exist_ok=True)
PKG='kr.documentstudio.releasepreview';OLD='kr.documentstudio.ioseditpreview'
BASE='https://github.com/Ch-wook/File_Translator/releases/download/v0.8.15-preview/'
def digest(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def run(args,name,allow_fail=False):
    p=subprocess.run(args,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
    (OUT/(name+'.txt')).write_text(p.stdout);print(name,p.returncode,p.stdout[:3000],flush=True)
    if not allow_fail:assert p.returncode==0,(name,p.stdout)
    return p.returncode,p.stdout
def download(url,p):
    with urllib.request.urlopen(url,timeout=120) as src,p.open('wb') as dst:shutil.copyfileobj(src,dst,1024*1024)
def apk_hash(pkg):
    _,path=run(['adb','shell','pm','path',pkg],pkg+'-package-path')
    path=path.strip().removeprefix('package:')
    assert path.startswith('/data/app/') and '\n' not in path
    _,out=run(['adb','shell','sha256sum',path],pkg+'-installed-apk-hash')
    return out.split()[0]
metadata=OUT/'baseline-metadata.json';download(BASE+'document-studio-0.8.15-preview-apk-metadata.json',metadata)
prior=json.loads(metadata.read_text());assert prior['commit']=='714f2b360e6901c1c20ab11247327e2e544f8c6b'
item=next(a for a in prior['apks'] if a['abi']=='x86_64')
assert item['applicationId']==OLD and item['versionCode']==25
assert item['certificateSHA256']=='b744e67ac1cfb9324d3614f48725b7e1aa5eb482b5c38b6b02862515341b50ee'
old=OUT/'baseline-0815.apk';download(BASE+item['file'],old);assert digest(old)==item['sha256']
tool=pathlib.Path(os.environ['ANDROID_HOME'])/'build-tools/35.0.0/apksigner'
certificate=subprocess.check_output([str(tool),'verify','--print-certs',str(old)],text=True)
assert item['certificateSHA256'] in certificate
run(['adb','install',str(old)],'baseline-0815-install')
before=apk_hash(OLD)
canary=OUT/'canary.txt';canary.write_text('KEEP_IOSEDIT_PREVIEW_DATA_0815\n')
run(['adb','push',str(canary),'/data/local/tmp/studio-mobile-canary'],'upload-canary')
run(['adb','shell','run-as',OLD,'mkdir','-p','files'],OLD+'-private-directory')
run(['adb','shell','run-as',OLD,'cp','/data/local/tmp/studio-mobile-canary','files/mobile-install-canary'],OLD+'-create-canary')
new=ROOT/'artifacts/mobile-build/x86_64.apk'
run(['adb','install',str(new)],'mobile-fresh-release-install-with-0815-present')
_,launch=run(['adb','shell','am','start','-W','-n',PKG+'/kr.documentstudio.MainActivity'],'mobile-launch')
assert 'Status: ok' in launch
run(['adb','shell','am','force-stop',PKG],'mobile-stop')
rc,runas_out=run(['adb','shell','run-as',PKG,'id'],'mobile-release-not-debuggable',allow_fail=True)
assert rc!=0 or 'not debuggable' in runas_out.lower(),(rc,runas_out)
run(['adb','install','-r',str(new)],'mobile-same-signer-release-reinstall')
_,relaunch=run(['adb','shell','am','start','-W','-n',PKG+'/kr.documentstudio.MainActivity'],'mobile-relaunch')
assert 'Status: ok' in relaunch
run(['adb','shell','am','force-stop',PKG],'mobile-stop-after-reinstall')
_,value=run(['adb','shell','run-as',OLD,'cat','files/mobile-install-canary'],OLD+'-canary-after-install')
assert value==canary.read_text()
after=apk_hash(OLD);assert before==after
_,packages=run(['adb','shell','pm','list','packages','kr.documentstudio'],'both-preview-packages')
assert 'package:'+OLD+'\n' in packages and 'package:'+PKG+'\n' in packages
# Remove the Release APK so connectedDebugAndroidTest installs the debug test build cleanly.
run(['adb','uninstall',PKG],'mobile-uninstall-release-before-debug-tests')
old.unlink() # The baseline is public and need not inflate verification ZIPs.
result={'package':PKG,'installedABI':'x86_64','releaseNonDebuggable':True,'cleanInstallWithoutTestFlag':True,'launch':True,'coexistsWith0815':True,
        'priorApkHashUnchanged':before==after,'priorPrivateDataPreserved':True,'sameSignerReinstallSucceeded':True,'physicalDeviceTested':False}
(OUT/'summary.json').write_text(json.dumps(result,indent=2))
print('MOBILE_INSTALLATION_RESULT',json.dumps(result),flush=True)
