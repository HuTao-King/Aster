# Aster 使用与构建指南

[返回首页](README.md)

## iPhone

在 iPhone 上安装 [Scriptable](https://apps.apple.com/cn/app/scriptable/id1405459188)。下载仓库中的 Aster-iPhone.zip，存到「文件」并解压。选中 Aster.scriptable，点分享并导入 Scriptable。若分享菜单中没有 Scriptable，可将 Aster.js 存入 iCloud 云盘的 Scriptable 文件夹。两种方式任选一种。打开 Scriptable，点 Aster。无需 Mac。

站点所有者还可用 Safari 打开 [私有网页版](https://aster-anime-hk-51.jiabin-qian.chatgpt.site)，登录后分享并添加到主屏幕。该地址在部分网络下被拦截。网页版、本地脚本和安卓的观看记录互相独立。普通局域网 HTTP 页面可能无法使用加密房间。

## 一起看排查

- 一直显示连接中时，确认双方网络都能访问 EMQX 的加密 WebSocket 端口 8084。公共服务不保证可用性。断线会自动重连，退出房间即停止。
- 房主与好友要打开同一片目和集数。双方都选视频直链，或双方都选内嵌播放器。不同剪辑版本即使进度一致，画面也可能不同。
- 好友端若提示「请点播放」，先手动点一下视频。保持播放器在前台。暂停时允许少量误差，正常播放时偏差超过约一秒才校正。
- 退出后对方可能要等约 15 秒才能看到人数变化。房主退出后重新建房会生成新码。
- 房间码是临时共享凭据。控制消息使用 AES-GCM 加密，经 [EMQX 公共服务](https://www.emqx.com/en/mqtt/public-mqtt5-broker) 转发。服务能看到网络地址、随机主题和消息时间。知道房间码的人可以加入或发送指令。请只私下分享。没有房间账号或视频转发服务。

## 发布更新

客户端只读取 HuTao-King/mellow-anime 的 main 分支。仓库须能匿名读取。前台启动或恢复时自动检查，成功后 15 分钟内不重复检查。Android 与 iPhone 的「检查更新」可立即重查。更新过程不上传观看记录。无需在手机上配置 GitHub 令牌。

1. 只改资源时，把相关文件一起提交到 main。客户端按 Git 文件标识下载有变化的文件。README 等文档的变更不会触发资源下载。
2. 安卓、Scriptable 和网页版共同检查 viewer.js、together.js、catalog.json、mirrors.json、sources.tsv、bangumi.gz。Scriptable 和网页也检查 mobile.html。保持文件名、数据结构与播放器入口兼容。更新播放器时测试新旧壳。只有可信维护者可以写入 main，因为播放器脚本会在应用的网页环境执行。
3. 修改 Android 原生代码时，先保留上一版 Aster.apk 在源码根目录。递增 AndroidManifest.xml 里的 versionCode 和 versionName，使用原签名执行 bash build.sh。脚本从上一版生成 Aster.delta 和 updates.json，更新源码目录的 Aster.apk。将三个产物和变更一起提交。不要把签名目录上传。只提交 Java 源码不会得到可安装的新版。
4. 必须从上一个已发布的安装包生成差量。若重复构建，先恢复该版本作为差量基线。手机检查旧包哈希、补丁哈希、还原包哈希、包名、版本和签名，再调用安卓系统安装器。确认覆盖安装，勿卸载。跨版本无法匹配时，可选完整包。
5. 修改 phone.js、phone-bridge.js、updater.js 或 Swift 原生部分，需要运行 python3 apple.py 并重新导入脚本或更新对应客户端。网页版壳或服务端改动需要重新部署。原生客户端本身不能通过网页脚本替换。网页数据清除、系统回收缓存或重装可能需要重新获取资源。

### 更新验证

使用 Node 24。在源码目录运行 python3 apple.py 和 node test-updater.cjs。测试使用本地模拟仓库，覆盖无变更、单文件、重复检查、损坏、脚本语法错误、回退和目录更新。

差量验证需要在构建前将上一版 APK 另存为源码目录外的 previous.apk。使用 JDK 21 运行以下命令。

```sh
classes=$(mktemp -d)
javac -d "$classes" Delta.java DeltaTest.java
java -cp "$classes" app.hutaoking.mellow.DeltaTest ../previous.apk Aster.delta Aster.apk
```

## 数据和构建

运行 python3 apple.py 生成 iPhone 压缩包和 Scriptable 文件。原生工程需要 Xcode、签名与 iOS 16 以上设备。仅在独立的 Sites 工程已放在上级目录的 aster-web 时运行 python3 site-build.py。

viewer.js 管理换源与播放。together.js 管理房间、心跳和同步。node test-together.cjs 使用随机临时房间联测，需要 Node 24 和网络。不会发送真实片目。

- 来源对照表由 [bangumi-data](https://github.com/bangumi-data/bangumi-data) 的 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 数据筛选、转换和合并生成。可用 python3 sources.py 重建媒体编号表。离线季编号别名可通过 python3 sources.py data.json 分页缓存目录 一并生成。运行测试时使用 javac -d "$classes" SourceLinks.java SourceLinksTest.java 和 java -ea -cp "$classes" app.hutaoking.mellow.SourceLinksTest 。

## 追番与更新

Aster 内置哔哩哔哩公开番剧与国创索引的压缩快照，不包含视频。首次打开可离线搜片名。搜索范围包括两个分类，“在追”只查已关注的条目。点击条目在线读取正片选集，最新集在前。点击集数后进入内嵌播放器。登录、会员、地区和下架状态以 B 站为准。Aster 不读取账号凭据，也不读取 B 站观看进度。

点“追番”保存关注。目录的集数说明变化时，“在追”显示“有更新”。成功打开选集后清除这个标记。关注记录保存在本机，不发送给网站。原开放动画仍在“发现”页。

- 打开应用时检查最新目录，前台每 5 分钟检查一次，点“刷新”可立即检查。每次增量查询各分类最近更新的 100 条，按 season_id 合并。
- 安卓系统约每 30 分钟调度一次后台增量检查。距离上次全量同步超过 7 天时，在充电且网络不计费的维护窗口核对所有分页，移除已下架条目。强制停止、省电模式、网络故障可能延迟同步。长时间离线漏掉的旧变更等待下一次全量核对。
- “更新时间”按手机本地时间显示。请求异常保留旧索引。公开接口不是稳定性承诺，目录可能与登录后结果不同。
- bangumi.py 生成打包用的 bangumi.gz。执行 python3 bangumi.py 后执行 python3 test_bangumi.py。Series.java 管理索引和缓存。IndexJob.java 负责定时任务。SeasonView.java 提供搜索、追番、选集界面。
- 站点入口 https://www.bilibili.com/anime/index/ 和 https://www.bilibili.com/guochuang/index/ 。仅个人使用，不包含正片或解锁功能。

## 安卓本地片单

1. 点“导入”，在系统文件选择器里多选同一季的视频。输入片单名。后续导入同名片单可追加集数。
2. 进入“本地”，点“全部片单”或当前片单名切换。文件名中的数字按自然顺序排列。建议用 S01E01、S01E02 命名。
3. 播放页可选集、调整倍速或定时暂停。自动连播默认关闭。开启后，本地视频只在同一片单内连播，在线片库按目录顺序播放。
4. “本集结束”优先于自动连播。也可以选 15、30 或 60 分钟。计时以当前应用进程为准。
5. 移除条目不会删除手机原文件。应用只保留选中文件的读取授权，不上传视频或文件名。移动或删除原文件后需要重新导入。

播放能力取决于安卓系统解码器。推荐 MP4（H.264 / AAC）。云端文件是否可离线观看取决于文件提供方。旧版没有记录完播标记，旧历史无法自动区分看完和刚开始播放。

## 安卓开放动画

- 发现页支持中文名、英文名和类型搜索。点影片查看简介和许可。
- 播放时点画面可暂停或拖动。横屏自动全屏，返回键退出全屏。
- 收藏和播放进度只保存在手机里。卸载会清空记录。
- 点“片源”中的“更新已有播放地址”会依次读取 Internet Archive 的公开元数据，检查已有影片的许可、时长和 MP4 地址。失败时保留旧地址。每次更新最多查询片单内的条目。
- 在线播放需要能访问 archive.org。片库只内置封面和目录。没有离线正片，没有外挂字幕。惊悚和成人主题见影片简介。

## 增量采集开放动画

在电脑上运行 Python 3.9 以上版本和 curl。无需账号。进入源码目录执行以下命令。

```sh
python3 catalog.py
```

脚本读取 Internet Archive 搜索结果，筛选作者、片名及 CC BY 或 CC BY-SA 标签，按标题和标识符去重。只取 MP4 开头和封面，不下载正片。失败保留原片单。平台授权标签由上传者填写，不能替代人工核对。

把 catalog.json 发到自己手机上，打开 Aster 的“片源”，点“导入采集片单”。保留已有条目，最多合计 60 部在线影片。片单不会自动同步。无需重新打包。手机里的“更新已有播放地址”仅刷新地址。

默认查第一页 100 条记录，尝试最多 16 组新片。可用 python3 catalog.py --page 2 查下一页。若修改 QUERY 或 CREDIT，请同时核对媒体出处。不要把个人链接、登录信息写入片单。离线测试用 python3 test_catalog.py 。

## 构建

使用 JDK 21、Android SDK 36、Build Tools 36.0.0、zip、OpenSSL。设置 JAVA_HOME 和 ANDROID_HOME，在源码目录执行 bash build.sh。安装包写入上级目录。初次构建在用户目录的 .android/mellow-signing 创建签名，或用 MELLOW_KEYS 指向已有签名目录。保管好签名，切勿上传。覆盖安装必须使用原签名，发布新版本前递增 AndroidManifest.xml 的 versionCode。

MainActivity.java 负责界面、播放、本地记录和片源更新。catalog.json 保存目录。icon.xml 为启动图标。AndroidManifest.xml 声明网络访问、网络状态和重启后恢复定时任务所需的权限。

## 署名

影片及缩略图来自 Blender、Morevna Project 和各片署名作者。缩略图按各片相同许可提供。每部片的 creator、license 和 id 见 catalog.json。原片页面为 https://archive.org/details/ 加 id。缩略图做了画面裁切。影片内容未修改。各片署名许可独立于本仓库代码。Pepper & Carrot 原作见 https://www.peppercarrot.com/ 。


## 检查播放逻辑

在源码目录执行以下命令。测试覆盖自然排序、观看状态、进度和连播停止条件。

```sh
classes=$(mktemp -d)
javac -d "$classes" Playback.java PlaybackTest.java
java -ea -cp "$classes" app.hutaoking.mellow.PlaybackTest
```

