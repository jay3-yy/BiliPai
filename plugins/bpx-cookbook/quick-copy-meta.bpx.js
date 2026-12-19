globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "community.tools.quick_copy_meta",
    name: "视频元信息一键复制",
    version: "1.0.0",
    description: "在视频详情页注入快捷动作按钮，按自定义模板一键复制标题、BV号与链接",
    license: "MIT",
    licenseNote: "纯本地离线动作扩展，MIT 协议开源",
    author: {
      name: "BiliPai 共创工坊",
      biliMid: 233333,
      github: "jay3-yy",
      bio: "零联网、零 Cookie 的轻量详情页快捷动作样板"
    },
    mounts: [
      { slot: "action.menu", id: "copy_meta", target: "video_detail", title: "复制元信息", entry: "onAction", priority: 10 }
    ],
    permissions: {
      videoContext: ["metadata"],
      clipboardWrite: true
    },
    settings: [
      {
        key: "format",
        type: "segment",
        title: "复制格式",
        default: "markdown",
        options: [
          { label: "Markdown", value: "markdown" },
          { label: "纯文本", value: "plain" }
        ]
      },
      {
        key: "includeOwner",
        type: "switch",
        title: "附带 UP 主名称",
        default: true
      }
    ]
  },
  handlers: {
    onAction(ctx, settings) {
      const url = ctx.url || ("https://www.bilibili.com/video/" + ctx.bvid);
      const ownerSuffix = settings.includeOwner && ctx.ownerName ? (" - " + ctx.ownerName) : "";
      const text = settings.format === "plain"
        ? (ctx.title + ownerSuffix + "\n" + url)
        : ("[" + ctx.title + ownerSuffix + "](" + url + ")");
      BiliPai.log("info", "Copied meta for " + ctx.bvid);
      return {
        copyText: text,
        toast: "已复制视频元信息"
      };
    }
  }
};
