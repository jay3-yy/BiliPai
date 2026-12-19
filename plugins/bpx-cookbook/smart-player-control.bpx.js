/// <reference path="../types/bpx-env.d.ts" />

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.demo.smart_player",
    name: "智能倍速与学习模式示例",
    version: "1.0.0",
    description: "纯本地离线示例：演示 player.control 事件订阅、受控跳转/倍速与防循环规则。",
    license: "MIT",
    licenseNote: "BiliPai 官方示例扩展",
    author: { name: "BiliPai 项目示例" },
    mounts: [
      { slot: "player.control", id: "main", title: "智能播放助手", entry: "onPlayerEvent" }
    ],
    permissions: {
      videoContext: ["metadata", "playbackPosition"],
      playerControl: true,
      events: ["player.started", "player.position", "player.paused", "player.ended", "player.rateChanged"]
    },
    settings: [
      { key: "skip_intro_sec", type: "slider", title: "自动跳过片头秒数（0 为关闭）", default: 0, min: 0, max: 120, step: 5, unit: "秒" },
      { key: "study_rate", type: "slider", title: "学习模式默认倍速", default: 1.0, min: 0.5, max: 2.5, step: 0.25, unit: "x" }
    ]
  },
  handlers: {
    async onPlayerEvent(ctx, settings) {
      const skipIntroSec = Number(settings.skip_intro_sec || 0);
      const studyRate = Number(settings.study_rate || 1.0);
      const positionSec = Number(ctx.positionMs || 0) / 1000;

      if (ctx.event === "player.started" && studyRate !== 1.0 && Math.abs((ctx.rate || 1.0) - studyRate) > 0.05) {
        return {
          action: "setRate",
          playbackRate: studyRate,
          reason: "学习模式已切换至 " + studyRate + "x"
        };
      }
      if (ctx.event === "player.position" && skipIntroSec > 0 && positionSec > 0 && positionSec < skipIntroSec) {
        return {
          action: "seek",
          seekSec: skipIntroSec,
          reason: "已自动跳过片头至 " + skipIntroSec + " 秒"
        };
      }
      return { action: "none" };
    }
  }
};
