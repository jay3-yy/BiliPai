/// <reference path="../types/bpx-env.d.ts" />

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.demo.channel_search",
    name: "独立频道与聚合搜索示例",
    version: "1.0.0",
    description: "纯本地零联网示例：演示 channel.feed 与 search.source 标准分页返回格式。",
    license: "MIT",
    licenseNote: "BiliPai 官方示例扩展",
    author: { name: "BiliPai 项目示例" },
    mounts: [
      { slot: "channel.feed", id: "demo_channel", title: "精选专题", entry: "loadChannelFeed" },
      { slot: "search.source", id: "demo_search", title: "专题搜索", entry: "search" }
    ],
    permissions: {
      openExternalLink: true
    }
  },
  handlers: {
    async loadChannelFeed(ctx) {
      const page = Number(ctx.page || 1);
      const items = [
        {
          id: "ch-" + page + "-1",
          title: "BPX v2 扩展开发指南（第 " + page + " 页）",
          subtitle: "演示如何返回 B 站视频 BV 号或 HTTPS 外部链接。",
          authorName: "BiliPai",
          badge: "文档",
          openUri: "https://github.com/jay3-yy/BiliPai-Plugins",
          publishedAt: "2026-12"
        },
        {
          id: "ch-" + page + "-2",
          title: "示例视频条目 · 快速定位",
          subtitle: "包含合法 BV 号时会优先在 BiliPai 内打开视频页。",
          authorName: "示例作者",
          bvid: "BV1xx411c7mD",
          badge: "视频",
          durationSec: 645
        }
      ];
      return {
        items,
        hasMore: page < 2,
        nextCursor: page < 2 ? "page_" + (page + 1) : null
      };
    },
    async search(ctx) {
      const query = String(ctx.query || "").trim();
      if (!query) return { items: [], hasMore: false, total: 0 };
      const items = [
        {
          id: "sr-1",
          title: "与「" + query + "」相关的开源示例",
          subtitle: "真实扩展可在声明 permissions.networkDomains 后调用 BiliPai.http.get。",
          authorName: "BiliPai 聚合示例",
          badge: "搜索结果",
          openUri: "https://github.com/jay3-yy/BiliPai-Plugins"
        }
      ];
      return { items, hasMore: false, total: items.length };
    }
  }
};
