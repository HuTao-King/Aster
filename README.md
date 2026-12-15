# Aster

安卓开放动画播放器。支持 Android 8.0 及以上。下载本仓库的 Aster.apk 安装。更新前请核对包名 app.hutaoking.mellow 和签名。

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
- 点“更新片源”会依次读取 Internet Archive 的公开元数据，检查已有影片的许可、时长和 MP4 地址。失败时保留旧地址。每次更新最多查询片单内的条目。
- 在线播放需要能访问 archive.org。片库只内置封面和目录。没有离线正片，没有外挂字幕。惊悚和成人主题见影片简介。

## 加片

在 catalog.py 的 films 列表添加已确认允许传播的动画条目。顺序是 Internet Archive 标识符、中文片名、英文片名、类型、简介。先核对原作者和授权。脚本只接受列出的 CC BY 版本，自动找 MP4、探测文件头和提取一张缩略图。请人工复核采集结果。执行 python3 catalog.py 后重打包。手机端更新只刷新已收录的条目。

## 构建

使用 JDK 21、Android SDK 36、Build Tools 36.0.0、zip、OpenSSL。设置 JAVA_HOME 和 ANDROID_HOME，在源码目录执行 bash build.sh。安装包写入上级目录。初次构建在用户目录的 .android/mellow-signing 创建签名，或用 MELLOW_KEYS 指向已有签名目录。保管好签名，切勿上传。覆盖安装必须使用原签名，发布新版本前递增 AndroidManifest.xml 的 versionCode。

MainActivity.java 负责界面、播放、本地记录和片源更新。catalog.json 保存目录。icon.xml 为启动图标。AndroidManifest.xml 声明唯一权限 INTERNET。

## 署名

影片及其缩略图来自 Blender Foundation、Blender Studio 和各片署名作者。每部片的 creator、license 和 id 见 catalog.json。原片页面为 https://archive.org/details/ 加 id。缩略图做了画面裁切。影片内容未修改。各片署名许可独立于本仓库代码。


## 检查播放逻辑

在源码目录执行以下命令。测试覆盖自然排序、观看状态、进度和连播停止条件。

```sh
classes=$(mktemp -d)
javac -d "$classes" Playback.java PlaybackTest.java
java -ea -cp "$classes" app.hutaoking.mellow.PlaybackTest
```

## 设计参考

参考 [Aniyomi](https://github.com/aniyomiorg/aniyomi) 的媒体库分类和本地观看方式，以及 [Seanime](https://github.com/5rahim/seanime) 的播放列表。Aster 使用 Android 系统播放器和文件选择器独立实现。
