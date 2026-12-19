/// <reference path="../types/bpx-env.d.ts" />

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.demo.declarative_ui",
    name: "声明式面板组件示例",
    version: "1.0.0",
    description: "纯本地零联网示例：演示 form、list、imageCard 与 push/pop 多级页面导航。",
    license: "MIT",
    licenseNote: "BiliPai 官方示例扩展",
    author: { name: "BiliPai 项目示例" },
    mounts: [
      { slot: "detail.companion", id: "main", title: "UI 示例", entry: "onOpenSheet", priority: 1 }
    ],
    permissions: {
      videoContext: ["metadata"],
      openExternalLink: true
    }
  },
  handlers: {
    async onOpenSheet(ctx) {
      const action = ctx.callback && ctx.callback.action;
      if (action === "open_detail") {
        let payload = {};
        try { payload = JSON.parse(ctx.callback.payload || "{}"); } catch (_) {}
        return {
          title: payload.title || "二级详情页",
          pageId: "detail",
          navigation: "push",
          blocks: [
            { type: "callout", title: "已进入二级页面", content: "点左上角「← 返回上一页」或下方按钮即可回到首页，无需重新请求。" },
            { type: "markdown", content: "当前视频：**" + (ctx.title || "未知标题") + "**\n传入参数：`" + JSON.stringify(payload) + "`" },
            { type: "actions", buttons: [{ label: "返回上一页", navigate: "pop" }] }
          ]
        };
      }
      if (action === "submit_note") {
        let form = {};
        try { form = JSON.parse(ctx.callback.payload || "{}"); } catch (_) {}
        return {
          title: "提交结果",
          pageId: "result",
          navigation: "push",
          blocks: [
            { type: "callout", title: "表单已接收", content: "关键词：" + (form.keyword || "空") + " · 模式：" + (form.mode || "normal") + " · 仅本机演示未联网。" },
            { type: "actions", buttons: [{ label: "返回表单", navigate: "pop" }] }
          ]
        };
      }
      return {
        title: "声明式 UI 演示",
        pageId: "home",
        navigation: "replace",
        blocks: [
          {
            type: "form",
            title: "筛选表单",
            callbackAction: "submit_note",
            submitLabel: "提交并查看结果页",
            formFields: [
              { key: "keyword", type: "text", label: "关键词", placeholder: "输入你想标记的内容", required: true },
              {
                key: "mode",
                type: "select",
                label: "模式",
                default: "normal",
                options: [
                  { label: "常规", value: "normal" },
                  { label: "精简", value: "compact" }
                ]
              },
              { key: "pin", type: "switch", label: "置顶提醒", default: "false" }
            ]
          },
          {
            type: "list",
            title: "结构化列表",
            listItems: [
              {
                id: "item_1",
                title: "打开二级页面（push）",
                subtitle: "点击进入子页并保留返回栈",
                badge: "示例",
                meta: "详情",
                callbackAction: "open_detail",
                callbackPayload: JSON.stringify({ title: "子页面演示", from: "list" })
              },
              {
                id: "item_2",
                title: "跳到 00:30",
                subtitle: "无需额外权限的本地播放跳转",
                seekSec: 30,
                meta: "00:30"
              }
            ]
          },
          {
            type: "imageCard",
            title: "图文卡片（无封面图兜底）",
            cards: [
              {
                id: "card_1",
                title: ctx.title || "当前视频卡片",
                subtitle: "如声明 networkDomains 并传入 HTTPS imageUrl，宿主会自动按权限与加载策略展示封面。",
                badge: "卡片",
                callbackAction: "open_detail",
                callbackPayload: JSON.stringify({ title: "卡片详情", bvid: ctx.bvid || "" })
              }
            ]
          }
        ]
      };
    }
  }
};
