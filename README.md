# Aster

## 0.5.0 首页与 iPhone

iPhone 先在 Safari 打开 [Aster](https://aster-anime-hk-51.jiabin-qian.chatgpt.site)，使用站点所属账号登录，分享并添加到主屏幕。若网络拦截该域名，安装 [Scriptable](https://apps.apple.com/cn/app/scriptable/id1405459188)，下载 Aster-iPhone.zip 到手机，解压后把 Aster.scriptable 分享给 Scriptable 并导入。也可将包里的 Aster.js 放到 iCloud 云盘的 Scriptable 文件夹。点击 Aster 运行。无需 Mac，需联网。不同方式的记录保存在各自设备环境，不互通。

首页提供今日短片、最近选择的作品、追番更新和分类片单。「多源」或「有备用源」按播放列表匹配筛选，不保证都能起播。播放器支持自备直链。

## 应用内播放

安卓 8 及以上下载 Aster.apk。包名 app.hutaoking.mellow。可选的局域网方案需要在 Mac 上解压 Aster-iPhone.zip。双击「启动 Aster.command」，按提示用同一 Wi-Fi 的 iPhone 在 Safari 打开。保持 Mac 运行，仅在可信网络使用。独立安装需要 Xcode、iOS 16 以上设备和开发者签名。详见包内使用说明。运行 python3 apple.py 可重建苹果端。

点集数直接在 Aster 播放。点「换源」切换到可嵌入的整季列表，需自行选择对应集数。也可以输入自己有权使用的 HTTPS 视频直链。普通网页链接不能播放。部分作品只有一个平台。平台可能限制嵌入、地区或会员资格。进度不跨平台同步。

开放动画使用 Internet Archive 节点。可在播放器换线续播。备用节点也可能同时失效。mirrors.py 可重新检查节点。viewer.js 管理追番播放器和苹果端播放控件。

- 来源对照表由 [bangumi-data](https://github.com/bangumi-data/bangumi-data) 的 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 数据筛选、转换和合并生成。可用 python3 sources.py 重建媒体编号表。离线季编号别名可通过 python3 sources.py data.json 分页缓存目录 一并生成。运行测试时使用 javac -d "$classes" SourceLinks.java SourceLinksTest.java 和 java -ea -cp "$classes" app.hutaoking.mellow.SourceLinksTest 。

## 0.3.0 追番

Aster 内置哔哩哔哩公开番剧与国创索引的压缩快照，不包含视频。首次打开可离线搜片名。搜索范围包括两个分类，“在追”只查已关注的条目。点击条目在线读取正片选集，最新集在前。点击集数后进入内嵌播放器。登录、会员、地区和下架状态以 B 站为准。Aster 不读取账号凭据，也不读取 B 站观看进度。

点“追番”保存关注。目录的集数说明变化时，“在追”显示“有更新”。成功打开选集后清除这个标记。关注记录保存在本机，不发送给网站。原开放动画仍在“发现”页。

- 打开应用时检查最新目录，前台每 5 分钟检查一次，点“刷新”可立即检查。每次增量查询各分类最近更新的 100 条，按 season_id 合并。
- 安卓系统约每 30 分钟调度一次后台增量检查。距离上次全量同步超过 7 天时，在充电且网络不计费的维护窗口核对所有分页，移除已下架条目。强制停止、省电模式、网络故障可能延迟同步。长时间离线漏掉的旧变更等待下一次全量核对。
- “更新时间”按手机本地时间显示。请求异常保留旧索引。公开接口不是稳定性承诺，目录可能与登录后结果不同。
- bangumi.py 生成打包用的 bangumi.gz。执行 python3 bangumi.py 后执行 python3 test_bangumi.py。Series.java 管理索引和缓存。IndexJob.java 负责定时任务。SeasonView.java 提供搜索、追番、选集界面。
- 站点入口 https://www.bilibili.com/anime/index/ 和 https://www.bilibili.com/guochuang/index/ 。仅个人使用，不包含正片或解锁功能。

## 0.2.0 本地片单

1. 点“导入”，在系统文件选择器里多选同一季的视频。输入片单名。后续导入同名片单可追加集数。
2. 进入“本地”，点“全部片单”或当前片单名切换。文件名中的数字按自然顺序排列。建议用 S01E01、S01E02 命名。
3. 播放页可选集、调整倍速或定时暂停。自动连播默认关闭。开启后，本地视频只在同一片单内连播，在线片库按目录顺序播放。
4. “本集结束”优先于自动连播。也可以选 15、30 或 60 分钟。计时以当前应用进程为准。
5. 移除条目不会删除手机原文件。应用只保留选中文件的读取授权，不上传视频或文件名。移动或删除原文件后需要重新导入。

播放能力取决于安卓系统解码器。推荐 MP4（H.264 / AAC）。云端文件是否可离线观看取决于文件提供方。旧版没有记录完播标记，旧历史无法自动区分看完和刚开始播放。

## 使用

- 首页支持中文名、英文名和类型搜索。点影片查看简介和许可。
- 播放时点画面可暂停或拖动。横屏自动全屏，返回键退出全屏。
- 收藏和播放进度只保存在手机里。卸载会清空记录。
- 点“片源”中的“更新已有播放地址”会依次读取 Internet Archive 的公开元数据，检查已有影片的许可、时长和 MP4 地址。失败时保留旧地址。每次更新最多查询片单内的条目。
- 在线播放需要能访问 archive.org。片库只内置封面和目录。没有离线正片，没有外挂字幕。惊悚和成人主题见影片简介。

## 0.2.1 增量采集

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

## 设计参考

参考 [Aniyomi](https://github.com/aniyomiorg/aniyomi) 的媒体库分类和本地观看方式，以及 [Seanime](https://github.com/5rahim/seanime) 的播放列表。Aster 使用 Android 系统播放器和文件选择器独立实现。
