/// <reference path="../types/bpx-env.d.ts" />

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "demo.composer.comment_formatter",
    name: "评论排版与防剧透助手",
    version: "1.0.0",
    description: "纯本地零联网 JS 键盘示例：点击后对当前草稿执行时间轴排版、剧透预警包装或多余标点清理，所有修改均经预览确认并支持撤销。",
    author: {
      name: "BiliPai 项目示例"
    },
    mounts: [
      { slot: "comment.composer", id: "formatter", title: "智能排版", entry: "formatTimeline", priority: 8 }
    ],
    permissions: {
      draftRead: true,
      videoContext: ["playbackPosition"]
    },
    composer: {
      tabs: [
        {
          id: "smart_tools",
          title: "智能排版",
          layout: "keyboard",
          columns: 2,
          keys: [
            { label: "时间轴排版", action: "script", entry: "formatTimeline", style: "accent", hint: "将行内时间点整理为换行目录" },
            { label: "加剧透预警", action: "script", entry: "wrapSpoiler", hint: "为当前草稿加上剧透预警头" },
            { label: "清理多余标点", action: "script", entry: "cleanText", hint: "合并重复空格与感叹/问号" },
            { label: "撤销", action: "undo", style: "muted", hint: "撤销上一步修改" }
          ]
        }
      ]
    }
  },
  handlers: {
    formatTimeline(ctx) {
      const draft = String(ctx?.draft || "").trim();
      if (!draft) {
        return { toast: "先输入包含时间点（如 1:20 开头 3:05 反转）的草稿再点排版" };
      }
      const formatted = draft
        .replace(/\s+(?=\d{1,2}:\d{2}(?::\d{2})?)/g, "\n")
        .replace(/\n{3,}/g, "\n\n");
      if (formatted === draft) {
        return { toast: "未检测到需要换行整理的时间点" };
      }
      return {
        replaceText: formatted,
        toast: "已整理为时间轴目录"
      };
    },
    wrapSpoiler(ctx) {
      const draft = String(ctx?.draft || "").trim();
      if (!draft) {
        return { insertText: "【剧透预警】\n{{cursor}}", toast: "已插入剧透预警头" };
      }
      if (draft.startsWith("【剧透预警】")) {
        return { toast: "草稿已包含剧透预警" };
      }
      return {
        replaceText: "【剧透预警】\n" + draft,
        toast: "已添加剧透预警头"
      };
    },
    cleanText(ctx) {
      const draft = String(ctx?.draft || "");
      if (!draft.trim()) {
        return { toast: "草稿为空" };
      }
      const cleaned = draft
        .replace(/[ \t]{2,}/g, " ")
        .replace(/！{3,}/g, "！！")
        .replace(/!{3,}/g, "!!")
        .replace(/？{3,}/g, "？？")
        .replace(/\?{3,}/g, "??")
        .replace(/\n{3,}/g, "\n\n")
        .trim();
      if (cleaned === draft.trim()) {
        return { toast: "未发现多余空格或重复标点" };
      }
      return {
        replaceText: cleaned,
        toast: "已清理多余空格与重复标点"
      };
    }
  }
};
