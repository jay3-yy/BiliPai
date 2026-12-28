<div align="center">

<img src="docs/images/233娘.jpeg" height="96" alt="BiliPai" />

# BiliPai

**原生、纯净、可扩展的第三方 BiliBili Android 客户端**

[简体中文](README.md) · [English](README_EN.md)

<img src="https://img.shields.io/badge/Source-0.15.7%20%28703%29-007AFF?style=flat-square" alt="Source 0.15.7 (703)" />
<img src="https://img.shields.io/badge/Android-8.0%2B-34C759?style=flat-square" alt="Android 8.0+" />
<img src="https://img.shields.io/badge/License-GPLv3-FF3B30?style=flat-square" alt="GPLv3" />

[功能一览](#功能一览) · [下载](#下载与安装) · [Wiki](https://github.com/jay3-yy/BiliPai/wiki) · [Telegram 频道](https://t.me/bilipai666) · [Telegram 交流群](https://t.me/bilipai888/1)

</div>

基于 Kotlin 与 Jetpack Compose 打造，覆盖视频、听视频与本地音乐、番剧、直播、动态、评论、私信、离线缓存与 AI 辅助体验，适配手机、平板、折叠屏，并提供配套的 TV 与 Wear 遥控模块。

## 功能一览

### 视频播放与全屏交互
- **解码与画质**：支持 DASH、高清 / 4K / HDR、HEVC / AV1、FFmpeg 杜比音频解码、独立音频品质选择、硬件解码开关与多 CDN 节点自动/手动选线。
- **实时超分与画面增强**：内置 Anime4K / FSR1 GLSL 着色器超分、画面比例与镜像翻转、双指自由缩放与动态环境光。
- **无缝全屏与手势**：横屏与竖屏同窗原地全屏过渡；支持双指上下/左右调速、长按倍速锁、亮度/音量/进度手势、雪碧图胶片带精准预览，以及播放合集/分 P 时的上下滑切集。
- **横屏侧栏与作者联动**：横屏全屏顶部展示 UP 主头像、昵称与关注按钮，点击头像可在右侧抽屉直接浏览并切换播放该 UP 主的投稿视频，同抽屉集成相关推荐、合集选集与 AI 总结。
- **多形态与续播**：应用内悬浮小窗（支持 2D 惯性贴边与藏边）、系统画中画（PiP）、后台音频播放、播放进度记忆、AB 循环、睡眠定时、互动视频、官方 `.ahap` / RichTap 振动轨联动与离线断点缓存。

### 弹幕与字幕
- **全类型弹幕渲染**：支持滚动、顶部、底部、逆向、高级与 BAS 弹幕，内置官方弹幕蒙版人物避让。
- **可读性与互动**：支持「自适应明暗对比度」反色与「深色弹幕自动白描边」；支持弹幕轻触点赞/复制/屏蔽，以及 UP 主投票、评分、关注/三连互动弹幕弹窗。
- **多语言与本地字幕**：支持官方多语字幕切换、本地字幕导入导出，以及字体大小、样式与时间偏移微调。

### 听视频与本地音乐
- **沉浸听音界面**：提供专辑、黑胶、播客与沉浸式播放界面，支持经典与沉浸式高刷逐帧歌词、双语翻译与罗马音显示。
- **本地音乐与混合歌单**：支持扫描本机音乐并读取标签与封面，按歌曲、文件夹、专辑或歌手浏览，可将本地歌曲与 B 站音频混排至同一歌单。
- **音频体验与系统联动**：支持硬件音效预设、响度归一化、睡眠定时渐弱与一键重复、底部悬浮听音条、锁屏/通知栏控制、桌面小组件与 Android Auto 车载接入。

### AI 能力与学习笔记
- **视频 AI 伴读与笔记**：支持官方 AI 总结与时间点跳转、视频 AI 伴读与私有笔记草稿，可结合当前播放画面与时间戳快速记录整理。
- **内置 AI 设置助手**：内置 10 家常用模型供应商预设及自定义 OpenAI 兼容接口，支持离线「设置速查」、问答卡片直达设置项，以及可预览与撤销的播放开关调整。
- **评论区净化与翻译**：支持按需下载 ONNX Runtime 与本地模型进行双引擎 AI 挂机评论识别，并提供外语评论自动识别与翻译。

### 内容浏览、番剧、直播与社交
- **首页与发现**：支持 Web/App 推荐流、规则网格与 4:3 官方封面、双指跨档缩放、长按快捷预览、推荐去重计数冷却与角标、「不感兴趣」一键撤销；覆盖热门、排行、全部分区、稍后再看、历史记录、宽屏双栏收藏夹与个人空间。
- **竖屏沉浸刷视频**：上滑切换推荐流与合集分 P、UP 主半屏预览与评论互动。
- **番剧与直播**：追番管理、自适应选集与大屏分栏；直播间支持同分区快捷切播、实时弹幕、横屏可调大小与透明度的互动窗，以及按标题/主播/分区屏蔽直播。
- **动态、评论与私信**：关注动态与 UP 主更新窗口筛选、九宫格与大图手势查看器、专栏即时阅读、外链卡片预览与匿名外链独立隔离进程；评论区支持楼中楼「树状 / 经典」一键切换、手动 `@` 身份保留与草稿恢复、IP 归属地与性别紧凑标签、按等级/关键词/用户屏蔽，以及完整私信会话。

### 内容过滤与净化
- **全维度屏蔽规则**：在「内容过滤」与「去广告增强」中支持按标题、UP 主、视频实际标签、官方分区、时长、播放量、点赞率屏蔽，支持一键屏蔽课堂视频与充电专属视频。
- **精细范围与豁免**：支持分别控制推荐、热门、排行、搜索生效范围，支持白名单与已关注 UP 主豁免；标签与分区补拉自动合并请求、限流退避并批量防抖回填。
- **空降助手（SponsorBlock）**：自动跳过恰饭/片头/片尾/互动提醒等片段，支持社区片段标记与投稿。

### 外观、多端适配与系统集成
- **双设计语言与液态玻璃**：支持 Google Material 3 与 Miuix 两套组件体系，Android 13+ 可选全局液态玻璃材质与弹性微动效，支持 MaterialKolor 动态取色、深浅色独立壁纸与模糊/压暗调节。
- **主题皮肤中心**：支持一键同步当前登录 B 站账号穿戴的个性装扮，或导入 `.bpskin` 静态皮肤包。
- **多端与大屏优化**：适配手机、平板与折叠屏（支持伴随分栏播放、折叠桌立/悬停姿态、键盘快捷键、鼠标滚轮与游戏手柄），仓库同步提供 TV 端（`app-tv`）与 Wear 手表遥控端（`app-wear`）。
- **系统集成与多账号**：支持全局自由拖拽预测性返回、多账号与用途账号隔离、桌面小组件、快捷设置磁贴（Tile）、DLNA / Google Cast 投屏、跨设备播放接力与 WebDAV / 本地配置导入导出备份。

部分画质与接口能力需要登录或相应账号权限。桌面小组件与车载入口见[系统媒体使用说明](docs/wiki/SYSTEM_MEDIA.md)。

## 界面预览

<div align="center">

**液态玻璃设计，贯穿全局**

截图仅展示部分界面下的液态玻璃效果。

<img src="docs/images/screenshot-glass-1.png" height="400" alt="BiliPai 首页" />
<img src="docs/images/screenshot-glass-2.png" height="400" alt="BiliPai 外观设置" />
<img src="docs/images/screenshot-glass-3.png" height="400" alt="BiliPai 视频详情" />
<img src="docs/images/screenshot-glass-4.png" height="400" alt="BiliPai 搜索" />

</div>

界面随版本、主题和设备尺寸有所不同，实际功能覆盖范围大于截图展示。

## 下载与安装

从 [Telegram 频道](https://t.me/bilipai666) 获取安装包与发布说明，交流反馈可加入 [Telegram 群组](https://t.me/bilipai888/1)。

- 系统要求：Android 8.0+
- 登录方式：TV 扫码、密码、短信验证码或 Cookie 导入
- 安装 APK 时需允许对应来源安装应用

## 插件与扩展生态

内置空降助手、去广告增强、内容过滤、Anime4K、弹幕增强、夜间护眼、推荐与投屏等插件，并提供多种外部扩展方式：

- **BPX v2 扩展（`.bpx.js` / `.bpx.json`）**：运行于独立进程 QuickJS 隔离沙盒（无登录 Cookie、精确域名白名单、连续异常自动熔断），覆盖视频详情伴侣、快捷菜单、播放器章节/字幕/弹幕轨道、首页透镜、评论净化、评论输入扩展键盘/表情包、内容管线与光学主题八大挂载槽；支持签名订阅源、本地文件、本地 `.zip` 表情包与粘贴源码/预览链接导入。
- **传统 JS 插件（`.bilipai.js`）**：在 QuickJS 沙盒中扩展内容源，支持直播源、影视目录与网页抓取。
- **JSON / `.bp` 规则**：通过 URL 导入，用于内容过滤与弹幕处理等。
- **`.bpskin` 皮肤包**：纯静态导入背景、颜色与部分动效资源，不执行代码。

导入第三方扩展前，请审查源码与权限声明。官方插件市场与开发者文档托管于 [BiliPai-Plugins](https://github.com/jay3-yy/BiliPai-Plugins)（默认已验签订阅源：`https://jay3-yy.github.io/BiliPai-Plugins/registry.json`）。仓库内说明见 [外部扩展开发指南](docs-site/reference/spec.md)、[官方扩展食谱](plugins/bpx-cookbook/)、[独立社区源模板](plugins/community-registry/README.md) 与 [传统 JS 插件脚手架](plugins/tools/create-plugin.js)。

## 最近更新（v0.15.7）

- **横屏作者联动与投稿列表**：横屏全屏顶部加入 UP 主头像、昵称与关注/已关注按钮，点击头像可在右侧抽屉浏览并直接切换播放其投稿视频。
- **听视频与本地音乐**：支持扫描本地音乐（按歌曲/文件夹/专辑/歌手浏览）并与站内音频混合建歌单；经典歌词接入高刷逐帧插值与前后台停帧门控；修复后台音频模式下息屏停播问题。
- **内容过滤与推荐去重**：新增屏蔽课堂视频、屏蔽充电专属视频与分区关键词过滤开关；分区/标签改为条数弹窗编辑并优化异步补拉批合并；修复推荐去重切后台误计次。
- **评论与弹幕体验**：评论区 IP 归属地与性别改为时间行紧凑圆角标签，保留 `@` 身份与草稿恢复并精简窄屏操作栏；修复 Android 14 及以下系统反向弹幕轨闪退与密集弹幕命中问题。
- **直播、外链与流畅度**：直播间支持同分区切播与可调互动窗；完善外链卡片预览与匿名外链隔离进程；修复竖屏推荐流偶遇合集视频误连播的问题。

完整历史见 [CHANGELOG.md](CHANGELOG.md)。

## 构建

构建需要 JDK 21，以及 Android SDK Platform 37.0 和 37.2。

```bash
git clone https://github.com/jay3-yy/BiliPai.git
cd BiliPai
./gradlew :app:assembleDev
```

Miuix 依赖从 GitHub Packages 获取，需在本机 `~/.gradle/gradle.properties` 配置 `gpr.user`、`gpr.key`（或设置 `GITHUB_ACTOR`、`GITHUB_TOKEN`）。APK 输出至 `app/build/outputs/bilipai/dev/`。`app/google-services.json` 为可选配置，缺失时跳过 Firebase。

## 参与贡献

欢迎通过 [Issue](https://github.com/jay3-yy/BiliPai/issues/new/choose) 反馈问题、提出建议，也欢迎提交 [Pull Request](https://github.com/jay3-yy/BiliPai/pulls)，一起完善功能和翻译。

## 致谢

- [Kotlin](https://kotlinlang.org/) — 开发语言与协程
- [Jetpack Compose](https://developer.android.com/jetpack/compose) — 声明式 UI 框架
- [AndroidX Media3](https://github.com/androidx/media) — Media3 / ExoPlayer 播放引擎
- [FFmpeg](https://ffmpeg.org/) — 音频解码
- [Room](https://developer.android.com/training/data-storage/room) / [DataStore](https://developer.android.com/topic/libraries/architecture/datastore) — 本地数据与偏好存储
- [Retrofit](https://github.com/square/retrofit) / [OkHttp](https://github.com/square/okhttp) — 网络请求
- [Coil](https://github.com/coil-kt/coil) — 图片加载
- [Lottie](https://github.com/airbnb/lottie-android) — 矢量动画
- [MaterialKolor](https://github.com/jordond/MaterialKolor) — 动态主题配色
- [Compose Rich Editor](https://github.com/MohamedRejeb/Compose-Rich-Editor) — 富文本编辑
- [DanmakuRenderEngine](https://github.com/bytedance/DanmakuRenderEngine) — 弹幕渲染引擎
- [BiliBili-API-collect](https://github.com/SocialSisterYi/bilibili-API-collect) — B 站 API 文档
- [大肥鱼消除计划](https://github.com/liyupi/dafeiyu-cleaner) — 评论区 AI 挂机账号识别规则
- [BiliFlashDrop](https://github.com/BilibiliSponsorBlock/plugin) — 空降助手社区数据与 API，延续自 [原版 BiliBiliSponsorBlock](https://github.com/hanydd/BilibiliSponsorBlock)
- [Miuix](https://github.com/compose-miuix-ui/miuix) — 界面组件库
- [Haze](https://github.com/chrisbanes/haze) — 毛玻璃效果
- [PiliPlus](https://github.com/bggRGjQaUbCoE/PiliPlus) — 全局应用交互参考
- [Bili Pilot](https://github.com/siwei-yuan/bili-pilot) — CDN 选线参考
- [金标联盟（ITGSA）SharedViewKit](https://gitee.com/itgsa_sharedviewkit/SharedViewDemo) — 视频卡片系统级转场 SDK 与接入参考
- 小米澎湃 OS 系统动效 — 卡片运动参数参考

其余依赖与来源见 [第三方声明](THIRD_PARTY_NOTICES.md)。

## 许可证与声明

本项目采用 [GPLv3](LICENSE)。分发时请遵守许可证，提供对应源代码并保留版权声明。

本项目为非官方客户端，与 BiliBili 无隶属关系。内容版权归对应权利方所有，使用时请遵守相关法律法规与平台规则。登录信息保存在本地；使用统计可在设置中管理。

<div align="center">

<sub>源码版本 0.15.7（703） · 更新于 2026-12-28 · Made by [YangY](https://x.com/YangY_0x00)</sub>

</div>
