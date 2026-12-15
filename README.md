# 帧屿 Mellow Anime

安卓开放动画播放器。支持 Android 8.0 及以上。下载本仓库的 MellowAnime.apk 安装。更新前请核对包名 app.hutaoking.mellow 和签名。

## 使用

- 首页支持中文名、英文名和类型搜索。点影片查看简介和许可。
- 播放时点画面可暂停或拖动。横屏自动全屏，返回键退出全屏。
- 收藏和播放进度只保存在手机里。卸载会清空记录。
- 点“更新片源”会依次读取 Internet Archive 的公开元数据，检查已有影片的许可、时长和 MP4 地址。失败时保留旧地址。每次更新最多查询片单内的条目。
- 播放需要能访问 archive.org。片库只内置封面和目录。没有离线正片，没有外挂字幕。惊悚和成人主题见影片简介。

## 加片

在 catalog.py 的 films 列表添加已确认允许传播的动画条目。顺序是 Internet Archive 标识符、中文片名、英文片名、类型、简介。先核对原作者和授权。脚本只接受列出的 CC BY 版本，自动找 MP4、探测文件头和提取一张缩略图。请人工复核采集结果。执行 python3 catalog.py 后重打包。手机端更新只刷新已收录的条目。

## 构建

使用 JDK 21、Android SDK 36、Build Tools 36.0.0、zip、OpenSSL。设置 JAVA_HOME 和 ANDROID_HOME，在源码目录执行 bash build.sh。安装包写入上级目录。初次构建在用户目录的 .android/mellow-signing 创建签名，或用 MELLOW_KEYS 指向已有签名目录。保管好签名，切勿上传。覆盖安装必须使用原签名，发布新版本前递增 AndroidManifest.xml 的 versionCode。

MainActivity.java 负责界面、播放、本地记录和片源更新。catalog.json 保存目录。icon.xml 为启动图标。AndroidManifest.xml 声明唯一权限 INTERNET。

## 署名

影片及其缩略图来自 Blender Foundation、Blender Studio 和各片署名作者。每部片的 creator、license 和 id 见 catalog.json。原片页面为 https://archive.org/details/ 加 id。缩略图做了画面裁切。影片内容未修改。各片署名许可独立于本仓库代码。
