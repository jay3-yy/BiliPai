globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "demo.bilipai.menu_notes",
    name: "随手摘录",
    version: "1.0.0",
    description: "复制视频标题与链接、当前播放时间，或摘录选中的评论。只在本机保存最近一次启用或更新的版本号。",
    author: { name: "BiliPai 项目示例" },
    mounts: [
      { slot: "action.menu", id: "card", target: "video_card", title: "复制标题和链接", entry: "video" },
      { slot: "action.menu", id: "related", target: "related_video", title: "复制推荐视频链接", entry: "video" },
      { slot: "action.menu", id: "quote", target: "comment", title: "复制带署名的评论", entry: "quote" },
      { slot: "action.menu", id: "time", target: "player_more", title: "复制当前时间点", entry: "time" }
    ],
    permissions: {
      videoContext: ["metadata", "comments", "playbackPosition"],
      clipboardWrite: true,
      storage: true,
      events: ["enabled", "updated"]
    }
  },
  handlers: {
    async onEvent(event) {
      await BiliPai.storage.set("lastActiveVersion", event.version);
    },
    video(ctx) {
      return { copyText: ctx.title + "\n" + ctx.url };
    },
    quote(ctx) {
      return { copyText: ctx.comment.memberName + "：" + ctx.comment.content };
    },
    time(ctx) {
      const seconds = Math.floor(ctx.positionMs / 1000);
      const stamp = Math.floor(seconds / 60) + ":" + String(seconds % 60).padStart(2, "0");
      return { copyText: ctx.title + " [" + stamp + "]\n" + ctx.url + (ctx.url.includes("?") ? "&t=" : "?t=") + seconds };
    }
  }
};
