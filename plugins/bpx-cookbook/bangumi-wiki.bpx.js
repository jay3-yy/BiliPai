globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.acg.bangumi_wiki",
    name: "番剧资料百科卡 (Bangumi)",
    version: "1.0.0",
    description: "无需 API Key，调用 Bangumi 公开接口在视频详情页展示番剧评分、排名、首播日期与简介，一键直达条目页",
    license: "MIT",
    licenseNote: "仅调用 api.bgm.tv 公开搜索接口，零登录凭据，MIT 开源",
    author: {
      name: "BiliPai 官方工坊",
      biliMid: 233333,
      github: "jay3-yy",
      bio: "为番剧与动画二创补齐 Bangumi 评分百科"
    },
    mounts: [
      { slot: "detail.companion", id: "bgm_card", title: "Bangumi 百科", entry: "onOpenSheet" }
    ],
    permissions: {
      clipboardWrite: true,
      openExternalLink: true,
      videoContext: ["metadata"],
      networkDomains: ["api.bgm.tv"]
    },
    settings: [
      {
        key: "subjectType",
        type: "segment",
        title: "优先匹配分类",
        default: "2",
        options: [
          { label: "动画", value: "2" },
          { label: "游戏", value: "4" },
          { label: "书籍", value: "1" },
          { label: "全部", value: "0" }
        ]
      }
    ]
  },
  handlers: {
    async onOpenSheet(ctx, settings) {
      const keyword = cleanTitleForSearch(ctx.title || "");
      if (!keyword) {
        return { blocks: [{ type: "markdown", content: "当前视频标题为空，无法检索 Bangumi 条目。" }] };
      }

      const typeCode = Number(settings.subjectType || 2);
      const query = encodeURIComponent(keyword);
      const typeParam = typeCode > 0 ? ("&type=" + typeCode) : "";
      const url = "https://api.bgm.tv/search/subject/" + query + "?responseGroup=large&max_results=3" + typeParam;

      const resp = await BiliPai.http.get(url, {
        Accept: "application/json",
        "User-Agent": "BiliPai/BPX-BangumiWiki (https://github.com/jay3-yy/BiliPai)"
      });
      if (resp.status !== 200) {
        throw new Error("Bangumi 接口响应异常: HTTP " + resp.status);
      }

      const parsed = JSON.parse(resp.body || "{}");
      const list = Array.isArray(parsed.list) ? parsed.list : [];
      if (list.length === 0) {
        return {
          blocks: [
            { type: "markdown", content: "### 未找到匹配条目\n\n检索关键词：`" + keyword + "`" }
          ]
        };
      }

      const top = list[0];
      const displayName = top.name_cn || top.name || keyword;
      const score = top.rating && top.rating.score ? String(top.rating.score) : "暂无";
      const totalVotes = top.rating && top.rating.total ? (top.rating.total + " 人评分") : "-";
      const rank = top.rank ? ("#" + top.rank) : "未上榜";
      const airDate = top.air_date || "未知";
      const summary = String(top.summary || "暂无简介").trim().slice(0, 320);
      const entryUrl = "https://bgm.tv/subject/" + top.id;

      const kvRows = [
        { label: "Bangumi 评分", value: score + "（" + totalVotes + "）" },
        { label: "全站排名", value: rank },
        { label: "首播 / 发行", value: airDate },
        { label: "检索关键词", value: keyword }
      ];

      const md = [
        "### " + displayName,
        top.name && top.name !== displayName ? ("*" + top.name + "*") : "",
        "",
        summary
      ].filter(Boolean).join("\n");

      BiliPai.log("info", "命中 Bangumi 条目 #" + top.id + " (" + displayName + ")");
      return {
        blocks: [
          { type: "markdown", content: md },
          { type: "kv", rows: kvRows },
          {
            type: "actions",
            buttons: [
              { id: "open_bgm", label: "前往 Bangumi 条目页", openUri: entryUrl },
              { id: "copy_info", label: "复制评分信息", copyText: displayName + " · Bangumi " + score + " (" + rank + ") " + entryUrl }
            ]
          }
        ]
      };
    }
  }
};

function cleanTitleForSearch(rawTitle) {
  let text = String(rawTitle || "");
  text = text.replace(/【[^】]*】/g, " ").replace(/\[[^\]]*\]/g, " ");
  text = text.replace(/第\s*\d+\s*[话話集期季卷]/g, " ");
  text = text.replace(/\b(4K|1080P|60FPS|HDR|PV|CM|OP|ED|MAD|AMV|OST)\b/gi, " ");
  text = text.replace(/[|｜/／\-—–_:：]+/g, " ").trim();
  const firstSegment = text.split(/\s+/)[0] || text;
  return (text.length <= 24 ? text : firstSegment).slice(0, 24).trim();
}
