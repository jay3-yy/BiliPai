<div align="center">

<img src="docs/images/233娘.jpeg" height="96" alt="BiliPai" />

# BiliPai

**A native, clean and extensible BiliBili client for Android**

[简体中文](README.md) · [English](README_EN.md)

<img src="https://img.shields.io/badge/Source-0.15.7%20%28703%29-007AFF?style=flat-square" alt="Source 0.15.7 (703)" />
<img src="https://img.shields.io/badge/Android-8.0%2B-34C759?style=flat-square" alt="Android 8.0+" />
<img src="https://img.shields.io/badge/License-GPLv3-FF3B30?style=flat-square" alt="GPLv3" />

[Features](#features) · [Download](#download) · [Wiki](https://github.com/jay3-yy/BiliPai/wiki) · [Telegram channel](https://t.me/bilipai666) · [Telegram group](https://t.me/bilipai888/1)

</div>

Built with Kotlin and Jetpack Compose, BiliPai covers video playback, audio mode & local music, bangumi, live streams, feeds, comments, direct messages, offline downloads and AI assistance—adapting across phones, tablets and foldables, with companion TV and Wear remote modules.

## Features

### Video Playback & Fullscreen Controls
- **Quality & decoding**: DASH, HD / 4K / HDR, HEVC / AV1, FFmpeg Dolby audio decoding, independent audio quality selection, hardware decoding toggle and automatic/manual CDN node selection.
- **Shaders & visual enhancement**: Built-in Anime4K / FSR1 GLSL upscaling, aspect ratio & flip controls, pinch-to-zoom and dynamic ambient lighting.
- **Seamless fullscreen & gestures**: In-window fullscreen transitions for both landscape and portrait videos; two-finger speed gestures, long-press speed lock, brightness/volume/seek gestures, sprite filmstrip seek previews, and vertical swipe episode switching for collections/multi-part videos.
- **Landscape creator bar & side drawer**: Shows creator avatar, name and Follow/Following button in the landscape fullscreen top bar; tapping the avatar opens the creator's video list in the right-side drawer alongside Recommended, Collection and AI Summary tabs.
- **Continuity & multitasking**: Floating in-app mini-player (with 2D inertial edge-snap & tuck), system Picture-in-Picture (PiP), background audio playback, resume history, A-B loop, sleep timer, interactive videos, official `.ahap` / RichTap haptic tracks and resumable offline downloads.

### Danmaku & Subtitles
- **Full danmaku rendering**: Scroll, top, bottom, reverse, advanced and BAS danmaku with official portrait mask occlusion.
- **Readability & interaction**: Adaptive light/dark contrast danmaku, automatic white stroke for dark danmaku on dark backgrounds, tap-to-act danmaku (like/copy/block) and interactive poll/rating/follow-triple popups.
- **Subtitles**: Multi-language subtitle switching, local subtitle import/export, and style/timing offset adjustments.

### Audio Mode & Local Music
- **Audio-first playback**: Album, vinyl, podcast and immersive layouts with high-refresh frame-interpolated classic & immersive lyrics, translations and romanization.
- **Local music & mixed playlists**: Scan local audio files with tag and artwork extraction, browse by track/folder/album/artist, and mix local tracks with BiliBili audio in the same playlist.
- **Audio controls & system integration**: Hardware audio effect presets, loudness normalization, sleep timer fade-out & one-tap repeat, floating bottom audio bar, lock-screen media controls, home screen widgets and Android Auto support.

### AI Assistance & Notes
- **Video AI companion & notes**: Official AI summary with timestamp jumps, video AI companion and private timestamped note drafts tied to the playback frame.
- **Built-in AI Settings Assistant**: Presets for 10 popular model providers plus custom OpenAI-compatible endpoints, offline quick-reference directory, direct navigation to settings and previewable/undoable playback setting changes.
- **Comment filtering & translation**: On-demand ONNX Runtime + local model dual-engine AI bot detection for comments, plus automatic foreign-language comment translation.

### Feeds, Bangumi, Live & Social
- **Home & discovery**: Web/App recommendation feeds, regular grids with official 4:3 covers, pinch-to-resize grid columns, long-press quick preview, recommendation deduplication cooldown & count badges, undoable "Not interested" feedback, Popular, Ranking, Categories, Watch Later, History, two-pane Favorites on wide screens and Creator Spaces.
- **Vertical immersive feed**: Swipe through vertical recommendations and collection parts with creator preview sheets and inline comments.
- **Bangumi & live**: Series following, adaptive episode lists and wide-screen panes; live rooms with same-category quick switching, live danmaku, resizable/translucent landscape chat windows and live filtering by title, streamer or category.
- **Dynamics, comments & messages**: Followed creator feeds with update window filters, gesture image viewer, instant article reader, rich link previews with an isolated anonymous web process; comments with one-tap Tree/Classic sub-reply switching, `@` mention preservation & draft recovery, compact IP/gender tags, level/keyword/user blocking and full direct messaging.

### Content Filtering
- **Multi-dimensional rules**: Filter by title, creator, actual video tags, official categories, duration, view count and like ratio, plus toggles to hide course/classroom videos and charging-exclusive videos.
- **Scoped rules & exemptions**: Independent toggles for Recommendations, Popular, Ranking and Search, with creator whitelist and followed-creator exemption; batched tag/category lookups with rate-limit backoff.
- **SponsorBlock**: Automatically skip sponsored segments, intros, outros and interaction reminders, with community segment submission.

### Appearance, Multi-Device & System Integration
- **Dual design systems & Liquid Glass**: Google Material 3 and Miuix component suites, optional Android 13+ Liquid Glass with elastic motion, MaterialKolor dynamic colors, separate light/dark wallpapers with blur/dimming sliders.
- **Theme & skin center**: One-tap sync of your BiliBili account's equipped official theme/garb, or import static `.bpskin` skin packs.
- **Multi-device support**: Optimized for phones, tablets and foldables (companion split-pane playback, tabletop posture, keyboard shortcuts, mouse wheel and gamepad support), plus companion TV (`app-tv`) and Wear OS remote (`app-wear`) modules.
- **System features & backup**: Free-drag predictive back gestures, multi-account & purpose-account isolation, home screen widgets, Quick Settings tiles, DLNA / Google Cast, nearby device handoff, and WebDAV / local settings backup.

Some quality tiers and APIs require login or account privileges. See the [widget and Android Auto guide (Chinese)](docs/wiki/SYSTEM_MEDIA.md) for system media entry points.

## Preview

<div align="center">

**Liquid Glass, throughout the app**

Screenshots show Liquid Glass in a few parts of the app.

<img src="docs/images/screenshot-glass-1.png" height="400" alt="BiliPai home" />
<img src="docs/images/screenshot-glass-2.png" height="400" alt="BiliPai appearance settings" />
<img src="docs/images/screenshot-glass-3.png" height="400" alt="BiliPai video detail" />
<img src="docs/images/screenshot-glass-4.png" height="400" alt="BiliPai search" />

</div>

Appearance varies by version, theme and screen size; the app includes many features beyond the screenshots.

## Download

Get APKs and release notes from the [Telegram channel](https://t.me/bilipai666). Join the [Telegram group](https://t.me/bilipai888/1) for feedback.

- Requires Android 8.0+
- Sign in with a TV QR code, password, SMS code or imported cookies
- Allow installation from the source used to open the APK

## Plugins & Extensions

Built-in plugins cover sponsor skipping, ad filtering, content filtering, Anime4K, danmaku, eye care, recommendations and casting. Additional extension formats include:

- **BPX v2 extensions (`.bpx.js` / `.bpx.json`)**: Run in an isolated QuickJS process (cookie-free HTTP, exact domain allowlist, automatic circuit breaker) across eight host slots (`detail.companion`, `action.menu`, `player.track`, `home.lens`, `community.craft`, `comment.composer`, `feed.pipe`, `theme.skin`), installable via signed registries, local files, local `.zip` sticker packs, or pasted source / preview links.
- **Legacy JS plugins (`.bilipai.js`)**: Add content sources such as live streams, video catalogs and scraped web content inside QuickJS.
- **JSON / `.bp` rules**: Import by URL for content filtering, danmaku processing and more.
- **`.bpskin` skin packs**: Import backgrounds, colors and selected motion assets without executing code.

Review the source and declared permissions before importing third-party extensions. The official plugin marketplace and developer documentation live in [BiliPai-Plugins](https://github.com/jay3-yy/BiliPai-Plugins) (default signed registry: `https://jay3-yy.github.io/BiliPai-Plugins/registry.json`). In-repo references: [extension development guide](docs-site/reference/spec.md), [official cookbook](plugins/bpx-cookbook/), [standalone community registry template](plugins/community-registry/README.md), and [legacy JS plugin generator](plugins/tools/create-plugin.js).

## Recent Updates (v0.15.7)

- **Landscape creator bar & uploads drawer**: Added creator avatar, name and Follow/Following button to the landscape fullscreen top bar; tapping the avatar opens the creator's video list in the right-side drawer.
- **Audio mode & local music**: Added local music scanning (browse by track/folder/album/artist) and mixed local + BiliBili playlists; added high-refresh frame interpolation with lifecycle gating for classic lyrics; fixed background audio pausing shortly after screen-off.
- **Content filtering & recommendation dedupe**: Added toggles to block course/classroom videos, charging-exclusive videos and category keywords; streamlined keyword editors into count dialogs with batched lookups; fixed duplicate recommendation counting after background resume.
- **Comments & danmaku**: Styled comment IP location and gender as compact rounded pills on the timestamp row, preserved `@` mentions and drafts, and compacted narrow-screen action rows; fixed `ArrayList.removeLast()` crash on Android 14 and below and improved dense danmaku hit testing.
- **Live, web links & playback**: Added same-category live switching and resizable landscape chat windows; improved rich link previews with an isolated anonymous web process; fixed portrait feed auto-advancing into unactivated collections.

See [CHANGELOG.md](CHANGELOG.md) for the full history.

## Build

Use JDK 21 and Android SDK Platforms 37.0 and 37.2.

```bash
git clone https://github.com/jay3-yy/BiliPai.git
cd BiliPai
./gradlew :app:assembleDev
```

Miuix dependencies require GitHub Packages access. Set `gpr.user` and `gpr.key` in your local `~/.gradle/gradle.properties`, or use `GITHUB_ACTOR` and `GITHUB_TOKEN`. APKs are exported to `app/build/outputs/bilipai/dev/`. `app/google-services.json` is optional; Firebase is skipped when absent.

## Contributing

Share bugs and ideas through [Issues](https://github.com/jay3-yy/BiliPai/issues/new/choose), or help improve features and translations with a [pull request](https://github.com/jay3-yy/BiliPai/pulls).

## Acknowledgements

- [Kotlin](https://kotlinlang.org/) — language and coroutines
- [Jetpack Compose](https://developer.android.com/jetpack/compose) — declarative UI framework
- [AndroidX Media3](https://github.com/androidx/media) — Media3 / ExoPlayer playback engine
- [FFmpeg](https://ffmpeg.org/) — audio decoding
- [Room](https://developer.android.com/training/data-storage/room) / [DataStore](https://developer.android.com/topic/libraries/architecture/datastore) — local data and preferences
- [Retrofit](https://github.com/square/retrofit) / [OkHttp](https://github.com/square/okhttp) — networking
- [Coil](https://github.com/coil-kt/coil) — image loading
- [Lottie](https://github.com/airbnb/lottie-android) — vector animation
- [MaterialKolor](https://github.com/jordond/MaterialKolor) — dynamic theme colors
- [Compose Rich Editor](https://github.com/MohamedRejeb/Compose-Rich-Editor) — rich text editing
- [DanmakuRenderEngine](https://github.com/bytedance/DanmakuRenderEngine) — danmaku rendering engine
- [BiliBili-API-collect](https://github.com/SocialSisterYi/bilibili-API-collect) — BiliBili API reference
- [大肥鱼消除计划](https://github.com/liyupi/dafeiyu-cleaner) — AI bot detection rules for comment sections
- [BiliFlashDrop](https://github.com/BilibiliSponsorBlock/plugin) — community sponsor-skip data and API, continuing the original [BiliBiliSponsorBlock](https://github.com/hanydd/BilibiliSponsorBlock) project
- [Miuix](https://github.com/compose-miuix-ui/miuix) — UI component library
- [Haze](https://github.com/chrisbanes/haze) — blur effects
- [PiliPlus](https://github.com/bggRGjQaUbCoE/PiliPlus) — overall app interaction reference
- [Bili Pilot](https://github.com/siwei-yuan/bili-pilot) — CDN routing reference
- [ITGSA SharedViewKit](https://gitee.com/itgsa_sharedviewkit/SharedViewDemo) — system-level video-card transition SDK and integration reference
- Xiaomi HyperOS system motion — motion parameter reference

See [third-party notices](THIRD_PARTY_NOTICES.md) for all other dependencies and sources.

## License and disclaimer

Licensed under [GPLv3](LICENSE). When distributing, provide the corresponding source code and retain copyright notices as required by the license.

This is an unofficial client and is not affiliated with BiliBili. Content belongs to its respective rights holders. Follow applicable laws and platform rules. Login information is stored locally; usage statistics can be managed in Settings.

<div align="center">

<sub>Source version 0.15.7 (703) · Updated 2026-12-28 · Made by [YangY](https://x.com/YangY_0x00)</sub>

</div>
