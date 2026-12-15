![Aster 两端同步播放示意图](./aster-cover.svg)

# Aster

个人追番播放器。搜番、选集、换源都在 Aster 里完成。和朋友看同一部开放动画时，房主按下暂停，两边一起停。

**v0.8.2**　[安卓 APK](https://github.com/HuTao-King/Aster/raw/refs/heads/main/Aster.apk)　｜　[iPhone 压缩包](https://github.com/HuTao-King/Aster/raw/refs/heads/main/Aster-iPhone.zip)　｜　[使用与构建指南](GUIDE.md)

## 在手机上打开

| 设备 | 安装方式 |
| --- | --- |
| Android 8 及以上 | 下载 [Aster.apk](https://github.com/HuTao-King/Aster/raw/refs/heads/main/Aster.apk) 后安装。旧版可直接覆盖更新。 |
| iPhone | 安装免费的 [Scriptable](https://apps.apple.com/cn/app/scriptable/id1405459188)，将 [Aster.scriptable](https://github.com/HuTao-King/Aster/raw/refs/heads/main/Aster.scriptable) 分享给它并导入。打开后点 Aster。无需 Mac。 |
| Safari | 站点所有者可将 [网页版](https://aster-anime-hk-51.jiabin-qian.chatgpt.site) 添加到主屏幕。若网络拦截该地址，请用上面的脚本版。 |

iPhone 压缩包内含脚本和 Xcode 工程，不含签名 IPA。

## 樱花动漫与动漫巴士

选一集，点「换源」，再选「樱花动漫」或「动漫巴士」。首次选择时会把片名发给所选网站。匹配同名作品后按集数查找，其他线路在「换源」中横滑选择。只加载可识别的视频地址或独立播放器。匹配失败时留在 Aster 换线。平台播放器仍可能带有片头广告。

## 更新 Aster

0.8.2 新增了查找视频的接口。安卓可点「检查更新」，iPhone 请重新导入脚本。

仓库已改名。从 0.7 或更早的版本升级时，需要先覆盖安装一次安卓包，或在 iPhone 上替换一次 Scriptable 脚本。不要卸载旧版。

- 打开应用会检查 GitHub 的 main 分支。首页的「检查更新」可手动检查。「刷新」只更新追番目录。
- 播放器、一起看、片库和线路按文件更新。iPhone 和网页版还会更新首页。新文件在下次打开时生效，正在看的视频不会中断。
- 安卓原生功能更新会提示安装。优先使用差量包。跨版本或差量不可用时，下载完整包前会先询问。
- 更新需要能访问公开的 GitHub 仓库。网络异常时仍使用已保存的版本。

[更新范围与发布步骤](GUIDE.md#发布更新)

## 第一次一起看

双方先打开同一部影片。推荐用开放动画《春天》试一次。

1. **房主**在播放页点「一起看」，选择「创建房间」，复制房间码并私发给好友。
2. **好友**在同一部影片里点「一起看」，粘贴房间码，点「加入」。
3. **看到房间人数后**，房主可以播放、暂停或拖动进度。好友端如果没有声音或画面，先点一次播放。

| 播放方式 | 一起看支持范围 |
| --- | --- |
| 开放动画 | 跟随房主播放、暂停、跳转和调整倍速。各自选择线路。 |
| 自备 HTTPS 视频直链 | 双方分别在同一集的「换源」里填入相同版本的视频，再加入房间。 |
| 平台内嵌播放器 | 房主发起 5 秒倒计时，双方手动点播放。平台未开放的进度无法自动同步。 |
| 安卓本地文件 | 仅支持单人播放。 |

房间只转发加密的片目标识和同步信息，不传视频、播放地址或账号。请保管好房间码。[连接失败或进度不同步？](GUIDE.md#一起看排查)

## 平时怎么用

- **首页**　从最近观看回到上次选过的作品。追番有更新时，优先显示新集。
- **找片**　搜索番剧和国创。想提前找好替补线路，安卓选「多源」，iPhone 选「多平台」。
- **换源**　选集加载失败也可以打开播放器。可切换站点或粘贴视频链接。整季列表需要重新选集。开放动画切换节点时保留进度。
- **本地片单**　安卓支持批量导入、按集号排序、连播和定时停止。

目录收录不代表一定可播。地区、会员和嵌入限制由平台决定。每位观众都需要能够访问自己的片源。

## 开发与参考

[构建安卓包](GUIDE.md#构建)　｜　[运行测试](GUIDE.md#检查播放逻辑)　｜　[片源与署名](GUIDE.md#署名)

仓库首页参考 [Animeko](https://github.com/open-ani/animeko) 的分平台下载入口和 [Aniyomi](https://github.com/aniyomiorg/aniyomi) 的功能导航。一起看采用 [Syncplay](https://github.com/Syncplay/syncplay) 的独立播放、同步进度思路。房间协议独立实现，不能互相加入房间。

浏览器和安卓内置 [hls.js](https://github.com/video-dev/hls.js) 1.7.5 轻量版，用于播放 HLS 视频。[许可证](HLS-LICENSE.txt)

## 图片来源

[胡桃头像](https://enka.network/ui/UI_AvatarIcon_Hutao.png)来自 Enka 的《原神》素材。角色与图像权利归米哈游及相关权利人。Aster 是个人项目，与游戏官方无关。番剧封面来自哔哩哔哩目录，首屏内置 32 张缩略图。
