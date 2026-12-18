/// <reference path="../types/bpx-env.d.ts" />
/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.tools.interactive_guide",
    name: "互动导览卡片（示例）",
    version: "1.0.0",
    description: "纯本地演示 callout、table、seekSec 跳转与 callbackAction 翻页/切换视角交互",
    license: "MIT",
    licenseNote: "MIT 开源示例扩展，纯本地运行零联网",
    author: {
      name: "BiliPai 官方工坊",
      biliMid: 233333,
      github: "jay3-yy"
    },
    mounts: [
      {
        slot: "detail.companion",
        id: "guide",
        title: "互动导览",
        entry: "onOpenSheet"
      }
    ],
    permissions: {
      videoContext: ["metadata"]
    }
  },
  handlers: {
    onOpenSheet(ctx) {
      const duration = Math.max(0, Math.round(Number(ctx.durationSec || 0)));
      const tab = (ctx.callback && ctx.callback.action === "switch_tab" && ctx.callback.payload)
        ? String(ctx.callback.payload)
        : "overview";
      const turn = ctx.callback ? Number(ctx.callback.turn || 0) : 0;

      const formatTime = (sec) => {
        const s = Math.max(0, Math.round(sec));
        return String(Math.floor(s / 60)).padStart(2, "0") + ":" + String(s % 60).padStart(2, "0");
      };

      const q1 = Math.floor(duration * 0.25);
      const q2 = Math.floor(duration * 0.5);
      const q3 = Math.floor(duration * 0.75);

      const blocks = [
        {
          type: "callout",
          title: tab === "segments" ? "分段预览（第 " + turn + " 轮交互）" : "导览概览",
          content: tab === "segments"
            ? "点击下方跳转按钮可直达对应播放位置，不会离开当前视频或请求网络。"
            : "当前视频：" + String(ctx.title || "未命名") + "（时长 " + formatTime(duration) + "）"
        }
      ];

      if (tab === "segments") {
        blocks.push({
          type: "table",
          title: "快速分段",
          headers: ["阶段", "位置", "占比"],
          tableRows: [
            ["开场", formatTime(0), "0%"],
            ["展开", formatTime(q1), "25%"],
            ["中段", formatTime(q2), "50%"],
            ["收尾", formatTime(q3), "75%"]
          ]
        });
        blocks.push({
          type: "actions",
          buttons: [
            { id: "jump_q1", label: "跳到 " + formatTime(q1), seekSec: q1 },
            { id: "jump_q2", label: "跳到 " + formatTime(q2), seekSec: q2 },
            { id: "back_overview", label: "返回概览", callbackAction: "switch_tab", callbackPayload: "overview" }
          ]
        });
      } else {
        blocks.push({
          type: "kv",
          rows: [
            { label: "UP 主", value: String(ctx.ownerName || "未知") },
            { label: "BV 号", value: String(ctx.bvid || "-") },
            { label: "交互轮次", value: String(turn) }
          ]
        });
        blocks.push({
          type: "actions",
          buttons: [
            { id: "show_segments", label: "查看分段表", callbackAction: "switch_tab", callbackPayload: "segments" },
            { id: "jump_mid", label: "跳到中段", seekSec: q2 }
          ]
        });
      }

      return { blocks };
    }
  }
};
