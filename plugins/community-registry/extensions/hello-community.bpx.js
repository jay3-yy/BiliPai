/// <reference path="../types/bpx-env.d.ts" />

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "community.template.video_card_copy",
    name: "视频摘要一键复制",
    version: "1.0.0",
    description: "社区扩展示例：从视频详情或卡片菜单一键复制标题、UP 主与链接",
    license: "MIT",
    licenseNote: "MIT 开源社区示例扩展",
    author: {
      name: "BiliPai Community",
      bio: "BPX v2 社区扩展模板"
    },
    mounts: [
      {
        slot: "action.menu",
        target: "video_detail",
        id: "copy_detail",
        title: "复制视频摘要",
        entry: "copySummary"
      },
      {
        slot: "action.menu",
        target: "video_card",
        id: "copy_card",
        title: "复制视频摘要",
        entry: "copySummary"
      }
    ],
    permissions: {
      videoContext: ["metadata"],
      clipboardWrite: true
    },
    settings: [
      {
        key: "includeOwner",
        type: "switch",
        title: "附带 UP 主名称",
        default: true
      }
    ]
  },
  handlers: {
    copySummary(ctx, settings) {
      const title = ctx.title || ctx.bvid || "未知视频";
      const owner = settings.includeOwner && ctx.ownerName ? ` - ${ctx.ownerName}` : "";
      const url = ctx.url || (ctx.bvid ? `https://www.bilibili.com/video/${ctx.bvid}` : "");
      return {
        copyText: `${title}${owner}\n${url}`.trim(),
        toast: "已复制视频摘要"
      };
    }
  }
};
