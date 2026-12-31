/// <reference path="../types/bpx-env.d.ts" />

/**
 * 通用视频 / 番剧 / 影视 / YouTube 风格外部内容源 BPX v2 模板。
 * 演示完整的四槽联动：
 * 1. `channel.feed`：分类筛选 + 海报/网格列表；
 * 2. `search.source`：聚合关键词检索；
 * 3. `media.detail`：剧集/合集详情、标签、分季选集与相关推荐；
 * 4. `media.resolve`：多画质线路、音画分离（url + audioUrl）、外挂字幕（VTT/内嵌 cue）与外挂弹幕。
 */

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.template.external_vod",
    name: "通用番剧与视频源（四槽模板）",
    version: "1.0.0",
    description: "演示 channel.feed + search.source + media.detail + media.resolve 完整外部点播/番剧/音画分离与字幕链路。",
    license: "MIT",
    licenseNote: "BiliPai 官方通用点播与番剧插件模板",
    author: { name: "BiliPai 项目示例" },
    mounts: [
      { slot: "channel.feed", id: "vod_home", title: "外部片库", entry: "loadChannelFeed" },
      { slot: "search.source", id: "vod_search", title: "搜片库", entry: "search" },
      { slot: "media.detail", id: "vod_detail", title: "剧集详情", entry: "loadMediaDetail" },
      { slot: "media.resolve", id: "vod_resolve", title: "解析播放源", entry: "resolveMedia" }
    ],
    permissions: {
      externalPlayback: true,
      userDomains: true
    },
    settings: [
      {
        key: "apiBase",
        type: "url",
        title: "自定义后端 API 端点（可选）",
        description: "可填写自建媒体服务 / Invidious / Piped 等公网 HTTPS 端点；留空时运行内置零联网演示。",
        placeholder: "https://api.example.com"
      }
    ]
  },
  handlers: {
    async loadChannelFeed(ctx) {
      const cat = String(ctx.filter || "all");
      const allItems = [
        {
          id: "series_demo_1",
          detailId: "series_demo_1",
          title: "示例番剧 · 星际旅人",
          subtitle: "演示多季选集、内嵌字幕与外挂弹幕",
          authorName: "BiliPai 模板库",
          badge: "全 2 话",
          mediaKind: "series",
          meta: { kind: "series" }
        },
        {
          id: "vod_demo_1",
          mediaId: "vod_demo_1",
          title: "示例单集 · 音画分离与多画质演示",
          subtitle: "点击直接调起 media.resolve 解析播放",
          authorName: "BiliPai 模板库",
          badge: "HLS / 字幕",
          durationSec: 634,
          mediaKind: "vod",
          playable: true,
          meta: { kind: "vod" }
        }
      ];
      const items = cat === "all" ? allItems : allItems.filter(it => it.mediaKind === cat);
      return {
        layout: cat === "series" ? "poster" : "list",
        categories: [
          { id: "all", title: "全部" },
          { id: "series", title: "番剧合集" },
          { id: "vod", title: "独立视频" }
        ],
        items,
        hasMore: false
      };
    },

    async search(ctx) {
      const q = String(ctx.query || "").trim();
      if (!q) return { items: [], hasMore: false, total: 0 };
      return {
        layout: "list",
        items: [
          {
            id: "search_demo_1",
            mediaId: "vod_demo_1",
            title: "搜索匹配：" + q,
            subtitle: "直接触发 media.resolve 站内播放",
            authorName: "模板搜索源",
            badge: "点播",
            mediaKind: "vod",
            playable: true
          }
        ],
        hasMore: false,
        total: 1
      };
    },

    async loadMediaDetail(ctx) {
      return {
        id: ctx.detailId || "series_demo_1",
        title: ctx.itemTitle || "示例番剧 · 星际旅人",
        subtitle: "BPX v2 通用媒体详情模板",
        description: "可替换为你自己的第三方 API 请求，支持分季选集、标签、简介、EPG 节目单与相关推荐。",
        authorName: "BiliPai 模板库",
        mediaKind: "series",
        statusText: "已完结 · 共 2 话",
        tags: ["科幻", "演示模板", "外挂字幕", "外挂弹幕"],
        groups: [
          {
            id: "season_1",
            title: "第 1 季",
            episodes: [
              { id: "ep_1", mediaId: "vod_demo_1", title: "第 1 话 · 启程", durationSec: 634, badge: "1080P" },
              { id: "ep_2", mediaId: "vod_demo_2", title: "第 2 话 · 抵达", durationSec: 596, badge: "1080P" }
            ]
          }
        ]
      };
    },

    async resolveMedia(ctx) {
      return {
        title: ctx.itemTitle || "演示视频流",
        subtitle: "多线路 + 内嵌字幕 + 外挂弹幕",
        isLive: false,
        streams: [
          {
            id: "hls_hd",
            title: "1080P HLS",
            url: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            mimeType: "application/x-mpegURL",
            quality: "1080P"
          }
        ],
        subtitles: [
          {
            id: "zh_inline",
            label: "简体中文（演示）",
            language: "zh",
            isDefault: true,
            cues: [
              { fromSec: 0, toSec: 6, content: "欢迎体验 BiliPai BPX 通用外部媒体播放器" },
              { fromSec: 6, toSec: 12, content: "支持音画分离、HLS/DASH、外挂字幕、弹幕与全屏选集" }
            ]
          }
        ],
        danmaku: [
          { timeSec: 2.0, text: "BPX 外部播放器弹幕演示！", color: "#FFFFFF", mode: "scroll" },
          { timeSec: 5.5, text: "支持番剧 / 直播 / 第三方视频源", color: "#66CCFF", mode: "top" }
        ]
      };
    }
  }
};
