from pathlib import Path
import base64,gzip,json,re,shutil,zipfile
from urllib.parse import urlsplit,parse_qs
root=Path(__file__).resolve().parent
dest=root.parent/'Aster-iPhone'
dest.mkdir(exist_ok=True)
links={}
aliases={}
for row in (root/'sources.tsv').read_text().splitlines():
    mid,name,url=row.split('\t')
    if name=='alias':
        aliases[mid]=url
        continue
    u=urlsplit(url)
    if (u.hostname=='www.youtube.com' and u.path in ('/playlist','/watch')):
        links.setdefault(mid,[]).append(dict(name=name,page=url))
for sid,mid in aliases.items():
    if mid in links: links[sid]=links[mid]
data=json.loads(gzip.decompress((root/'bangumi.gz').read_bytes()))
lib=dict(extra=json.loads((root/'directory-index.json').read_text()),icon=base64.b64encode((root/'aster-icon.png').read_bytes()).decode(),covers=json.loads((root/'covers.json').read_text()),first=json.loads((root/'first.json').read_text()),anime=data['1'],china=data['4'],time=data['time'],films=json.loads((root/'catalog.json').read_text()),mirrors=json.loads((root/'mirrors.json').read_text()),links=links)
print('季数',len(lib['anime'])+len(lib['china']),'其他平台匹配',sum(str(-r[0]) in links for r in lib['anime']+lib['china']),'开放动画',len(lib['films']))
import hashlib
def git(name):
    data=(root/name).read_bytes()
    return hashlib.sha1(b'blob '+str(len(data)).encode()+bytes(1)+data).hexdigest()
def shell(phone=False):
    names=['mobile.html','viewer.js','together.js','sources.tsv','mirrors.json','catalog.json','bangumi.gz']
    base=dict(version='0.8.3',phone=phone,hash={n:git(n) for n in names},library=lib,template=(root/'mobile.html').read_text(),viewer=(root/'viewer.js').read_text(),together=(root/'together.js').read_text(),bridge=(root/'phone-bridge.js').read_text() if phone else '')
    data=json.dumps(base,ensure_ascii=False,separators=(',',':')).replace('<',r'\u003c')
    loader=(root/'updater.js').read_text()
    if not phone:
        loader='/*'+(root/'HLS-LICENSE.txt').read_text()+'*/\n'+(root/'hls.light.min.js').read_text()+'\n;'+loader
    return '<!doctype html><html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover"><title>Aster</title></head><body><script>'+loader+'\nbootAster('+data+')</script></body></html>'
html=shell()
(dest/'index.html').write_text(html)
for f in ['Aster.swift','serve.py']: shutil.copyfile(root/f,dest/f)
launcher=dest/'启动 Aster.command'
launcher.write_text('#!/bin/bash\ncd "$(dirname "$0")"\nexec python3 serve.py\n')
launcher.chmod(0o755)
(dest/'使用说明.txt').write_text("""Aster 0.8.3

iPhone 直接用 Safari 打开 https://aster-anime-hk-51.jiabin-qian.chatgpt.site ，使用站点所属账号登录。点分享，添加到主屏幕，作为网页 App 打开。
若站点被拦截，在 iPhone 上安装 Scriptable。在「文件」中解压，分享 Aster.scriptable 给 Scriptable 并导入。若分享菜单未显示，可把 Aster.js 存入 iCloud 云盘的 Scriptable 文件夹。点 Aster 运行。不要重复导入。两种手机方式都需要联网看视频。
以下是可选的 Mac 方案。
在 Mac 上解压。网页版需要 Python 3。双击「启动 Aster.command」，也可以在解压目录执行 python3 serve.py。
让 iPhone 与 Mac 连同一个可信 Wi-Fi。在 Safari 打开终端显示的完整网址。不要把网址发给别人。
播放时保持 Mac 唤醒。重启脚本会生成新网址。停止时按 Control+C。

独立安装需要完整 Xcode 和 iOS 16 以上设备。用 Xcode 打开 Aster.xcodeproj，选择签名团队，必要时更换 Bundle ID。连接设备后运行。安装后无需 Mac 提供网页。
选集后在播放器点「换源」。部分平台只有整季播放列表，需要自行选集。地区、会员或嵌入限制可能导致播放失败。自备链接只支持设备能解码的 HTTPS 视频，不能填普通网页。
来源对照表基于 bangumi-data，已筛选转换。https://github.com/bangumi-data/bangumi-data
CC BY 4.0 https://creativecommons.org/licenses/by/4.0/
""")
proj=dest/'Aster.xcodeproj'
proj.mkdir(exist_ok=True)
objects=[]
def make(kind,**fields):
    uid='%024X'%(len(objects)+1)
    body=' '.join(k+' = '+v+';' for k,v in fields.items())
    objects.append(uid+' = { isa = '+kind+'; '+body+' };')
    return uid
def group(*args): return '('+', '.join(args)+')'
def file(path,t):return make('PBXFileReference',lastKnownFileType=t,path=path,sourceTree='"<group>"')
def phase(name,*files):
    return make('PBX'+name+'BuildPhase',buildActionMask='2147483647',files=group(*(make('PBXBuildFile',fileRef=f) for f in files)),runOnlyForDeploymentPostprocessing='0')
def settings(opts):
    configs=[]
    for mode in ('Debug','Release'):
        configs.append(make('XCBuildConfiguration',name=mode,buildSettings='{ '+opts+(' SWIFT_OPTIMIZATION_LEVEL = "-Onone";' if mode=='Debug' else '')+' }'))
    return make('XCConfigurationList',buildConfigurations=group(*configs),defaultConfigurationIsVisible='0',defaultConfigurationName='Release')
swift=file('Aster.swift','sourcecode.swift')
page=file('index.html','text.html')
app=make('PBXFileReference',explicitFileType='wrapper.application',path='Aster.app',sourceTree='BUILT_PRODUCTS_DIR')
products=make('PBXGroup',children=group(app),name='Products',sourceTree='"<group>"')
main=make('PBXGroup',children=group(swift,page,products),sourceTree='"<group>"')
opts='CODE_SIGN_STYLE = Automatic; PRODUCT_BUNDLE_IDENTIFIER = app.hutaoking.aster; PRODUCT_NAME = "$(TARGET_NAME)"; GENERATE_INFOPLIST_FILE = YES; INFOPLIST_KEY_UILaunchScreen_Generation = YES; INFOPLIST_KEY_UIApplicationSceneManifest_Generation = YES; TARGETED_DEVICE_FAMILY = "1,2"; CURRENT_PROJECT_VERSION = 11; MARKETING_VERSION = 0.8.3;'
target=make('PBXNativeTarget',buildConfigurationList=settings(opts),buildPhases=group(phase('Sources',swift),phase('Frameworks'),phase('Resources',page)),buildRules='()',dependencies='()',name='Aster',productName='Aster',productReference=app,productType='"com.apple.product-type.application"')
project=make('PBXProject',buildConfigurationList=settings('SDKROOT = iphoneos; IPHONEOS_DEPLOYMENT_TARGET = 16.0; SWIFT_VERSION = 5.0; CLANG_ENABLE_MODULES = YES;'),compatibilityVersion='"Xcode 14.0"',developmentRegion='en',knownRegions='(en, Base)',mainGroup=main,productRefGroup=products,projectDirPath='""',projectRoot='""',targets=group(target))
(proj/'project.pbxproj').write_text('// !$*UTF8*$!\n{ archiveVersion = 1; classes = {}; objectVersion = 56; objects = {\n'+'\n'.join(objects)+'\n}; rootObject = '+project+'; }\n')
with zipfile.ZipFile(dest.with_suffix('.zip'),'w',zipfile.ZIP_DEFLATED) as z:
    for f in ['Aster.swift','index.html','serve.py',launcher.name,'使用说明.txt','Aster.xcodeproj/project.pbxproj']:
        z.write(dest/f,'Aster-iPhone/'+f)

phonehtml=shell(True)
source=(root/'phone.js').read_text().replace('/*BUNDLE*/""',json.dumps(phonehtml,ensure_ascii=False))
file=dest.parent/'Aster.scriptable'
file.write_text(json.dumps(dict(name='Aster',icon=dict(color='purple',glyph='play'),always_run_in_app=True,script=source),ensure_ascii=False))
with zipfile.ZipFile(dest.with_suffix('.zip'),'a',zipfile.ZIP_DEFLATED) as z:
    z.write(file,'Aster-iPhone/Aster.scriptable')
    z.writestr('Aster-iPhone/Aster.js',source)
    z.write(root/'aster-icon.png','Aster-iPhone/aster-icon.png')
