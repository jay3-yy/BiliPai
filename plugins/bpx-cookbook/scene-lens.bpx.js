globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.lens.scene_time",
    name: "场景时间透镜",
    version: "1.0.0",
    description: "按当前场景（摸鱼短片 / 下饭中长片 / 硬核深度 / 伴听播客）纯本地重排首页推荐流并打上场景徽标",
    license: "MIT",
    licenseNote: "BiliPai 官方精选扩展，纯本地计算，零联网，MIT 开源",
    author: {
      name: "BiliPai 官方工坊",
      biliMid: 233333,
      github: "jay3-yy",
      bio: "把首页推荐变成符合当下时间预算的片单"
    },
    mounts: [
      { slot: "home.lens", id: "scene_lens", title: "场景透镜", entry: "rerankCandidates" }
    ],
    permissions: {
      videoContext: ["candidates"]
    },
    settings: [
      {
        key: "scene",
        type: "segment",
        title: "当前观影场景",
        default: "meal",
        options: [
          { label: "摸鱼 5min", value: "commute" },
          { label: "下饭 20min", value: "meal" },
          { label: "硬核深度", value: "deep" },
          { label: "助眠伴听", value: "audio" }
        ]
      },
      {
        key: "minLikeRate",
        type: "slider",
        title: "精选徽标最低赞播比",
        description: "达到设定赞播比且匹配当前时长的视频会获颁推荐角标",
        default: 4,
        min: 1,
        max: 15,
        step: 1,
        unit: "%"
      }
    ]
  },
  handlers: {
    rerankCandidates(req, settings) {
      const candidates = Array.isArray(req.candidates) ? req.candidates : [];
      const scene = String(settings.scene || "meal");
      const minRate = Number(settings.minLikeRate || 4) / 100;
      const audioKeywords = ["播客", "歌单", "白噪音", "助眠", "电台", "纯音乐", "学习陪伴", "ASMR", "BGM", "听书"];

      const scored = candidates.map((v) => {
        const dur = Number(v.durationSec || 0);
        const play = Math.max(Number(v.playCount || 0), 1);
        const like = Number(v.likeCount || 0);
        const rate = like / play;
        const title = String(v.title || "");

        let score = rate * 10;
        let badge = null;

        if (scene === "commute") {
          if (dur >= 60 && dur <= 360) {
            score += 4.5;
            if (rate >= minRate) badge = "摸鱼正好";
          } else if (dur > 900) {
            score -= 2.5;
          }
        } else if (scene === "meal") {
          if (dur >= 600 && dur <= 1800) {
            score += 5.0;
            if (rate >= minRate) badge = "下饭精选";
          } else if (dur < 180) {
            score -= 2.0;
          }
        } else if (scene === "deep") {
          if (dur >= 1200) {
            score += 5.5 + Math.min(dur / 1800, 2.0);
            if (rate >= minRate) badge = "硬核长片";
          } else if (dur < 300) {
            score -= 3.0;
          }
        } else if (scene === "audio") {
          const hitAudio = audioKeywords.some((kw) => title.toLowerCase().includes(kw.toLowerCase()));
          if (hitAudio) {
            score += 7.0;
            badge = "适合伴听";
          } else if (dur >= 1500) {
            score += 2.5;
            if (rate >= minRate) badge = "长音频向";
          }
        }

        return {
          bvid: v.bvid,
          score: Number(score.toFixed(3)),
          reasonBadge: badge
        };
      });

      scored.sort((a, b) => b.score - a.score);
      BiliPai.log("info", "场景透镜[" + scene + "]重排 " + scored.length + " 条候选");
      return scored;
    }
  }
};
