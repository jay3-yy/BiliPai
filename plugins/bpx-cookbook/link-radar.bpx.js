globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.tools.link_radar",
    name: "开源项目 & 资料链接雷达",
    version: "1.0.1",
    description: "纯本地扫描视频简介中的 GitHub 仓库、arXiv 论文、文档链接与 BV 号，归类生成一键直达与复制列表",
    license: "MIT",
    licenseNote: "BiliPai 官方精选扩展，纯离线解析，MIT 开源",
    author: {
      name: "BiliPai 官方工坊",
      biliMid: 233333,
      github: "jay3-yy",
      bio: "看技术教程与论文解读不再翻长简介"
    },
    mounts: [
      { slot: "detail.companion", id: "radar_sheet", title: "资料链接", entry: "onOpenSheet" },
      { slot: "action.menu", id: "copy_first_repo", target: "video_detail", title: "复制首条链接", entry: "onQuickCopy", priority: 8 }
    ],
    permissions: {
      clipboardWrite: true,
      openExternalLink: true,
      videoContext: ["metadata"]
    },
    settings: [
      {
        key: "priorityDomains",
        type: "stringList",
        title: "置顶高亮域名",
        description: "命中的域名会优先排在最前面展示",
        default: ["github.com", "arxiv.org", "huggingface.co", "gitee.com"]
      },
      {
        key: "extractBvids",
        type: "switch",
        title: "同时提取简介中提及的其他 BV 号",
        default: true
      }
    ]
  },
  handlers: {
    onOpenSheet(ctx, settings) {
      const items = extractLinks(ctx, settings);
      if (items.length === 0) {
        return {
          blocks: [
            { type: "markdown", content: "### 未发现外部资料链接\n\n当前视频简介中未包含可识别的网页 URL 或关联 BV 号。" }
          ]
        };
      }

      const mdLines = ["### 提取到 " + items.length + " 条参考资料", ""];
      items.forEach((it, idx) => {
        const tag = it.tag ? (" `" + it.tag + "`") : "";
        mdLines.push("- **" + (idx + 1) + ". " + it.shortLabel + "**" + tag + "\n  [" + it.url + "](" + it.url + ")");
      });

      const buttons = items.filter(it => it.url.startsWith("https://")).slice(0, 6).map((it, idx) => ({
        id: "open_" + idx,
        label: "打开 " + it.shortLabel,
        openUri: it.url
      }));
      buttons.push({
        id: "copy_all",
        label: "复制全部链接",
        copyText: items.map((it) => it.label + ": " + it.url).join("\n")
      });

      BiliPai.log("info", "资料链接雷达命中 " + items.length + " 条");
      return {
        blocks: [
          { type: "markdown", content: mdLines.join("\n") },
          { type: "actions", buttons }
        ]
      };
    },
    onQuickCopy(ctx, settings) {
      const items = extractLinks(ctx, settings);
      if (items.length === 0) {
        return { toast: "当前视频简介未包含外部资料链接" };
      }
      return {
        copyText: items[0].url,
        toast: "已复制：" + items[0].shortLabel
      };
    }
  }
};

function extractLinks(ctx, settings) {
  const desc = String(ctx.desc || "");
  const priorityList = Array.isArray(settings.priorityDomains)
    ? settings.priorityDomains.map((d) => String(d).toLowerCase().trim()).filter(Boolean)
    : ["github.com", "arxiv.org", "huggingface.co"];
  const seen = Object.create(null);
  const found = [];

  const urlRe = /https?:\/\/[^\s"'<>，。；！）)】\]]+/gi;
  let m;
  while ((m = urlRe.exec(desc)) !== null && found.length < 24) {
    const cleanUrl = m[0].replace(/[.,;:!?)]+$/, "");
    if (seen[cleanUrl]) continue;
    seen[cleanUrl] = true;

    const hostMatch = /^https?:\/\/([^/?#]+)/i.exec(cleanUrl);
    const host = (hostMatch ? hostMatch[1] : "").toLowerCase();
    const isPriority = priorityList.some((p) => host === p || host.endsWith("." + p));
    const tag = host.includes("github.com") ? "GitHub"
      : host.includes("arxiv.org") ? "arXiv"
      : host.includes("huggingface.co") ? "HuggingFace"
      : host.includes("gitee.com") ? "Gitee"
      : host;
    const pathTail = cleanUrl.replace(/^https?:\/\/[^/]+/, "").replace(/\/+$/, "");
    const segments = pathTail.split("/").filter(Boolean);
    const shortLabel = (host.includes("github.com") || host.includes("gitee.com") || host.includes("huggingface.co")) && segments.length >= 2
      ? (segments[0] + "/" + segments[1]).slice(0, 26)
      : host.includes("arxiv.org") && segments.length >= 2
        ? ("arXiv " + segments[segments.length - 1]).slice(0, 22)
        : (segments.length > 0 ? (host + "/" + segments[0]) : host).slice(0, 24);
    found.push({
      url: cleanUrl,
      tag,
      priority: isPriority ? 1 : 0,
      label: pathTail && pathTail !== "/" ? (host + pathTail.slice(0, 32)) : host,
      shortLabel
    });
  }

  if (settings.extractBvids !== false) {
    const bvRe = /\b(BV1[0-9A-Za-z]{9})\b/g;
    while ((m = bvRe.exec(desc)) !== null && found.length < 28) {
      const bv = m[1];
      if (bv === ctx.bvid) continue;
      const url = "https://www.bilibili.com/video/" + bv;
      if (seen[url]) continue;
      seen[url] = true;
      found.push({
        url,
        tag: "关联视频",
        priority: 0,
        label: bv,
        shortLabel: bv
      });
    }
  }

  found.sort((a, b) => b.priority - a.priority);
  return found;
}
