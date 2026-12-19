globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.player.desc_chapters",
    name: "简介时间轴自动章节",
    version: "1.0.0",
    description: "纯本地识别视频简介里的 01:20 / 1:05:30 时间点，自动点亮播放器进度条章节分段与上下章跳转",
    license: "MIT",
    licenseNote: "BiliPai 官方精选扩展，纯离线运行，MIT 开源",
    author: {
      name: "BiliPai 官方工坊",
      biliMid: 233333,
      github: "jay3-yy",
      bio: "零联网为长视频自动补齐播放器进度条章节"
    },
    mounts: [
      { slot: "player.track", id: "desc_chapters", title: "简介自动章节", entry: "loadTracks" }
    ],
    permissions: {
      videoContext: ["metadata"]
    },
    settings: [
      { key: "hdr_parse", type: "header", title: "章节识别规则" },
      {
        key: "minGapSec",
        type: "slider",
        title: "最小章节间隔",
        description: "过近的时间点会被自动合并，避免进度条过于密集",
        default: 10,
        min: 5,
        max: 60,
        step: 5,
        unit: "秒"
      },
      {
        key: "minChapters",
        type: "slider",
        title: "最少触发章节数",
        description: "简介里至少匹配到该数量的时间点才生成进度条章节",
        default: 2,
        min: 1,
        max: 5,
        step: 1,
        unit: "段"
      },
      {
        key: "maxLabelLen",
        type: "slider",
        title: "章节标题截断长度",
        default: 22,
        min: 10,
        max: 40,
        step: 2,
        unit: "字"
      }
    ]
  },
  handlers: {
    loadTracks(ctx, settings) {
      const desc = String(ctx.desc || "");
      if (!desc.trim()) return { markers: [] };

      const durationSec = Number(ctx.durationSec || 0);
      const minGap = Number(settings.minGapSec || 10);
      const minChapters = Number(settings.minChapters || 2);
      const maxLen = Number(settings.maxLabelLen || 22);

      const lines = desc.split(/\r?\n/);
      const rawMarkers = [];
      const lineRe = /^\s*[\[\(【（]?\s*(\d{1,2})\s*[:：]\s*(\d{2})(?:\s*[:：]\s*(\d{2}))?\s*[\]\)】）]?\s*[-—–|~·、.．]?\s*(.+?)\s*$/;

      for (const rawLine of lines) {
        const line = rawLine.trim();
        if (!line) continue;
        const m = lineRe.exec(line);
        if (!m) continue;

        let sec = 0;
        if (m[3] !== undefined) {
          sec = Number(m[1]) * 3600 + Number(m[2]) * 60 + Number(m[3]);
        } else {
          sec = Number(m[1]) * 60 + Number(m[2]);
        }
        if (!Number.isFinite(sec) || sec < 0) continue;
        if (durationSec > 0 && sec >= durationSec) continue;

        const cleanLabel = String(m[4] || "")
          .replace(/^[-—–|~·、:：.\s]+/, "")
          .trim()
          .slice(0, maxLen);
        if (!cleanLabel) continue;
        rawMarkers.push({ startSec: sec, label: cleanLabel });
      }

      rawMarkers.sort((a, b) => a.startSec - b.startSec);
      const filtered = [];
      for (const item of rawMarkers) {
        if (filtered.length === 0 || item.startSec - filtered[filtered.length - 1].startSec >= minGap) {
          filtered.push(item);
        }
      }

      if (filtered.length < minChapters) {
        return { markers: [] };
      }

      const markers = filtered.map((item, idx) => {
        const nextStart = filtered[idx + 1]?.startSec;
        const endSec = nextStart !== undefined
          ? nextStart
          : (durationSec > item.startSec ? durationSec : item.startSec + 30);
        return {
          startSec: item.startSec,
          endSec,
          label: item.label
        };
      });

      BiliPai.log("info", "从简介提取 " + markers.length + " 个章节节点 (" + (ctx.bvid || "") + ")");
      return { markers };
    }
  }
};
