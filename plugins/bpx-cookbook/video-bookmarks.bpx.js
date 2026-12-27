/// <reference path="../types/bpx-env.d.ts" />

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.cookbook.video_bookmarks",
    name: "视频书签与笔记卡片",
    version: "1.0.0",
    description: "离线零配置随手记录视频时间点与笔记，支持一键跳转、编辑管理、Markdown 导出及可选自建 Webhook 同步。",
    license: "MIT",
    licenseNote: "BiliPai 官方精选示例扩展",
    author: { name: "BiliPai 项目示例" },
    mounts: [
      {
        slot: "detail.companion",
        id: "main",
        title: "书签笔记",
        entry: "onOpenSheet",
        priority: 20
      },
      {
        slot: "action.menu",
        id: "quick_bookmark",
        target: "player_more",
        title: "记书签（当前进度）",
        entry: "onQuickBookmark",
        priority: 20
      }
    ],
    permissions: {
      videoContext: ["metadata", "playbackPosition"],
      storage: true,
      clipboardWrite: true,
      userDomains: true
    },
    settings: [
      {
        key: "defaultTag",
        type: "select",
        title: "默认书签分类",
        description: "新建书签或快捷打点时默认选中的标签",
        default: "重点",
        options: [
          { label: "重点", value: "重点" },
          { label: "灵感", value: "灵感" },
          { label: "待复盘", value: "待复盘" },
          { label: "踩坑", value: "踩坑" }
        ]
      },
      {
        key: "includeUrl",
        type: "switch",
        title: "导出 Markdown 包含跳转链接",
        description: "复制笔记时自动附上带 ?t=秒数 的 B 站视频链接",
        default: true
      },
      {
        key: "syncHeader",
        type: "header",
        title: "可选：同步到自建笔记服务"
      },
      {
        key: "syncEnabled",
        type: "switch",
        title: "启用自定义 Webhook 同步",
        description: "默认完全离线运行；开启后可将当前视频笔记同步至你的 Memos / Flomo / 自定义 HTTPS 接口",
        default: false
      },
      {
        key: "syncEndpoint",
        type: "url",
        title: "同步接口地址（HTTPS）",
        placeholder: "https://notes.example.com/api/v1/memos",
        visibleWhen: { key: "syncEnabled", equals: "true" }
      },
      {
        key: "syncMethod",
        type: "segment",
        title: "请求方法",
        default: "POST",
        visibleWhen: { key: "syncEnabled", equals: "true" },
        options: [
          { label: "POST", value: "POST" },
          { label: "PUT", value: "PUT" }
        ]
      },
      {
        key: "syncAuthToken",
        type: "secret",
        title: "鉴权令牌（可选）",
        description: "留空则不附带 Authorization 请求头；填写后仅以 Bearer Token 发往上述端点",
        placeholder: "输入你的 API Token",
        visibleWhen: { key: "syncEnabled", equals: "true" }
      }
    ]
  },

  handlers: {
    async onQuickBookmark(ctx, settings) {
      const bvid = String(ctx.bvid || "").trim();
      if (!bvid) {
        return { toast: "未获取到当前视频信息，无法记书签" };
      }
      const posSec = Math.max(0, Math.floor(Number(ctx.positionMs || 0) / 1000));
      const tag = String(settings.defaultTag || "重点");
      const record = await loadVideoRecord(bvid, ctx);
      const existing = record.items.find((it) => Math.abs(it.timeSec - posSec) <= 2);
      if (existing) {
        existing.timeSec = posSec;
        existing.updatedAt = Date.now();
        await saveVideoRecord(record);
        return {
          toast: "已更新 " + formatSec(posSec) + " 处的书签（本视频共 " + record.items.length + " 条）"
        };
      }
      if (record.items.length >= 50) {
        return { toast: "单个视频最多保存 50 条书签，请先在详情页清理旧条目" };
      }
      record.items.push({
        id: makeId(),
        timeSec: posSec,
        tag: tag,
        note: "播放中快速标记（" + formatSec(posSec) + "）",
        createdAt: Date.now()
      });
      sortBookmarks(record.items);
      await saveVideoRecord(record);
      return {
        toast: "已记书签 " + formatSec(posSec) + "（共 " + record.items.length + " 条，详情页可编辑笔记）"
      };
    },

    async onOpenSheet(ctx, settings) {
      const bvid = String(ctx.bvid || "").trim();
      if (!bvid) {
        return {
          title: "视频书签与笔记",
          blocks: [{ type: "callout", title: "暂无视频上下文", content: "请在视频详情页打开书签笔记。" }]
        };
      }

      const record = await loadVideoRecord(bvid, ctx);
      const action = ctx.callback && ctx.callback.action ? String(ctx.callback.action) : "";
      const payload = parseJsonSafe(ctx.callback && ctx.callback.payload);
      const includeUrl = settings.includeUrl !== false;
      const defaultTag = String(settings.defaultTag || "重点");

      if (action === "add_bookmark") {
        const note = String(payload.note || "").trim().slice(0, 300);
        if (!note) {
          return buildHomeSheet(record, settings, includeUrl, defaultTag, "笔记内容不能为空", await loadIndex());
        }
        const parsedSec = parseTimeInput(payload.time);
        if (parsedSec === null) {
          return buildHomeSheet(
            record,
            settings,
            includeUrl,
            defaultTag,
            "时间格式无效，请输入如 01:25、1:02:10 或纯秒数 85",
            await loadIndex()
          );
        }
        if (record.items.length >= 50) {
          return buildHomeSheet(record, settings, includeUrl, defaultTag, "单视频最多保存 50 条书签", await loadIndex());
        }
        record.items.push({
          id: makeId(),
          timeSec: parsedSec,
          tag: String(payload.tag || defaultTag),
          note: note,
          createdAt: Date.now()
        });
        sortBookmarks(record.items);
        await saveVideoRecord(record);
        return buildHomeSheet(
          record,
          settings,
          includeUrl,
          defaultTag,
          "已保存书签：" + formatSec(parsedSec),
          await loadIndex()
        );
      }

      if (action === "open_item") {
        const target = record.items.find((it) => it.id === payload.id);
        if (!target) {
          return buildHomeSheet(record, settings, includeUrl, defaultTag, "该书签已不存在", await loadIndex());
        }
        return buildItemDetailSheet(record, target, includeUrl);
      }

      if (action === "edit_item") {
        const target = record.items.find((it) => it.id === payload.id);
        if (!target) {
          return buildHomeSheet(record, settings, includeUrl, defaultTag, "该书签已不存在", await loadIndex());
        }
        const parsedSec = parseTimeInput(payload.time);
        const note = String(payload.note || "").trim().slice(0, 300);
        if (parsedSec === null || !note) {
          return buildItemDetailSheet(record, target, includeUrl, "请检查时间格式与非空笔记内容");
        }
        target.timeSec = parsedSec;
        target.tag = String(payload.tag || target.tag || defaultTag);
        target.note = note;
        target.updatedAt = Date.now();
        sortBookmarks(record.items);
        await saveVideoRecord(record);
        return buildHomeSheet(
          record,
          settings,
          includeUrl,
          defaultTag,
          "已更新书签：" + formatSec(parsedSec),
          await loadIndex()
        );
      }

      if (action === "delete_item") {
        const next = record.items.filter((it) => it.id !== payload.id);
        record.items = next;
        await saveVideoRecord(record);
        return buildHomeSheet(record, settings, includeUrl, defaultTag, "已删除该条书签", await loadIndex());
      }

      if (action === "confirm_clear_video") {
        return {
          title: "确认清空书签",
          pageId: "confirm_clear",
          navigation: "push",
          blocks: [
            {
              type: "callout",
              title: "清空当前视频全部书签",
              content: "将删除「" + record.title + "」下的 " + record.items.length + " 条书签与笔记，此操作不可撤销。"
            },
            {
              type: "actions",
              buttons: [
                { label: "确认清空", callbackAction: "do_clear_video" },
                { label: "取消返回", navigate: "pop" }
              ]
            }
          ]
        };
      }

      if (action === "do_clear_video") {
        record.items = [];
        await saveVideoRecord(record);
        return buildHomeSheet(record, settings, includeUrl, defaultTag, "已清空当前视频的全部书签", await loadIndex());
      }

      if (action === "view_all") {
        const index = await loadIndex();
        return buildAllVideosSheet(index, bvid);
      }

      if (action === "view_other_video") {
        const targetBvid = String(payload.bvid || "").trim();
        const other = await loadVideoRecord(targetBvid, { bvid: targetBvid, title: payload.title || targetBvid });
        const md = buildMarkdown(other, includeUrl);
        return {
          title: other.title || targetBvid,
          pageId: "other_" + targetBvid,
          navigation: "push",
          blocks: [
            {
              type: "kv",
              rows: [
                { label: "BV 号", value: targetBvid },
                { label: "UP 主", value: other.ownerName || "未知" },
                { label: "书签数", value: other.items.length + " 条" }
              ]
            },
            { type: "markdown", content: md },
            {
              type: "actions",
              buttons: [
                { label: "复制 Markdown", copyText: md },
                { label: "返回全部书签", navigate: "pop" }
              ]
            }
          ]
        };
      }

      if (action === "sync_webhook") {
        return await handleWebhookSync(record, settings, includeUrl);
      }

      const index = await loadIndex();
      return buildHomeSheet(record, settings, includeUrl, defaultTag, null, index);
    }
  }
};

function makeId() {
  return "bm_" + Date.now().toString(36) + "_" + Math.random().toString(36).slice(2, 6);
}

function parseJsonSafe(raw) {
  if (!raw) return {};
  try {
    const parsed = JSON.parse(String(raw));
    return parsed && typeof parsed === "object" ? parsed : {};
  } catch (_) {
    return {};
  }
}

function formatSec(totalSec) {
  const sec = Math.max(0, Math.floor(Number(totalSec) || 0));
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  const pad = (n) => (n < 10 ? "0" + n : String(n));
  return h > 0 ? h + ":" + pad(m) + ":" + pad(s) : pad(m) + ":" + pad(s);
}

function parseTimeInput(raw) {
  const text = String(raw == null ? "" : raw).trim();
  if (!text) return 0;
  if (/^\d{1,5}s?$/i.test(text)) {
    const n = parseInt(text, 10);
    return n >= 0 && n <= 86400 ? n : null;
  }
  const zh = text.match(/^(\d{1,3})\s*分\s*(\d{1,2})\s*秒?$/);
  if (zh) {
    const m = parseInt(zh[1], 10);
    const s = parseInt(zh[2], 10);
    return s < 60 ? m * 60 + s : null;
  }
  const parts = text.replace(/：/g, ":").split(":");
  if (parts.length !== 2 && parts.length !== 3) return null;
  if (!parts.every((p) => /^\d{1,3}$/.test(p))) return null;
  const nums = parts.map((p) => parseInt(p, 10));
  if (nums.length === 2) {
    return nums[1] < 60 ? nums[0] * 60 + nums[1] : null;
  }
  return nums[1] < 60 && nums[2] < 60 ? nums[0] * 3600 + nums[1] * 60 + nums[2] : null;
}

function sortBookmarks(items) {
  items.sort((a, b) => (a.timeSec - b.timeSec) || ((a.createdAt || 0) - (b.createdAt || 0)));
}

async function loadIndex() {
  const raw = await BiliPai.storage.get("index_v1");
  if (!raw) return [];
  try {
    const arr = JSON.parse(raw);
    return Array.isArray(arr) ? arr : [];
  } catch (_) {
    return [];
  }
}

async function loadVideoRecord(bvid, ctx) {
  const raw = await BiliPai.storage.get("v:" + bvid);
  const fallbackUrl = (ctx && ctx.url) ? String(ctx.url) : ("https://www.bilibili.com/video/" + bvid);
  const base = {
    bvid: bvid,
    title: (ctx && ctx.title) ? String(ctx.title) : bvid,
    ownerName: (ctx && ctx.ownerName) ? String(ctx.ownerName) : "",
    url: fallbackUrl,
    updatedAt: Date.now(),
    items: []
  };
  if (!raw) return base;
  try {
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== "object") return base;
    return {
      bvid: bvid,
      title: (ctx && ctx.title) ? String(ctx.title) : String(parsed.title || bvid),
      ownerName: (ctx && ctx.ownerName) ? String(ctx.ownerName) : String(parsed.ownerName || ""),
      url: (ctx && ctx.url) ? String(ctx.url) : String(parsed.url || fallbackUrl),
      updatedAt: Number(parsed.updatedAt || Date.now()),
      items: Array.isArray(parsed.items) ? parsed.items : []
    };
  } catch (_) {
    return base;
  }
}

async function saveVideoRecord(record) {
  record.updatedAt = Date.now();
  const key = "v:" + record.bvid;
  const index = (await loadIndex()).filter((entry) => entry && entry.bvid !== record.bvid);
  if (record.items.length === 0) {
    await BiliPai.storage.remove(key);
  } else {
    await BiliPai.storage.set(key, JSON.stringify(record));
    index.unshift({
      bvid: record.bvid,
      title: record.title,
      ownerName: record.ownerName,
      count: record.items.length,
      updatedAt: record.updatedAt
    });
  }
  const trimmed = index.slice(0, 60);
  await BiliPai.storage.set("index_v1", JSON.stringify(trimmed));
}

function buildTimestampUrl(baseUrl, timeSec) {
  const sep = baseUrl.indexOf("?") >= 0 ? "&" : "?";
  return baseUrl + sep + "t=" + Math.floor(timeSec);
}

function buildMarkdown(record, includeUrl) {
  const lines = ["## " + record.title];
  if (record.ownerName) {
    lines.push("- UP 主：" + record.ownerName + "（" + record.bvid + "）");
  }
  if (includeUrl && record.url) {
    lines.push("- 链接：" + record.url);
  }
  lines.push("");
  if (record.items.length === 0) {
    lines.push("暂无书签记录。");
    return lines.join("\n");
  }
  for (const item of record.items) {
    const timeLabel = formatSec(item.timeSec);
    const prefix = includeUrl && record.url
      ? "[" + timeLabel + "](" + buildTimestampUrl(record.url, item.timeSec) + ")"
      : "`" + timeLabel + "`";
    const tagPart = item.tag ? "【" + item.tag + "】" : "";
    lines.push("- " + prefix + " " + tagPart + item.note);
  }
  return lines.join("\n");
}

function buildHomeSheet(record, settings, includeUrl, defaultTag, notice, index) {
  const blocks = [];
  if (notice) {
    blocks.push({ type: "callout", title: "提示", content: notice });
  }
  if (record.items.length > 0) {
    blocks.push({
      type: "timestamps",
      items: record.items.map((it) => ({
        timeSec: it.timeSec,
        label: (it.tag ? "[" + it.tag + "] " : "") + it.note.slice(0, 22),
        summary: it.note
      }))
    });
    blocks.push({
      type: "list",
      title: "已保存书签（点条目可编辑或删除）",
      listItems: record.items.map((it) => ({
        id: it.id,
        title: it.note,
        subtitle: "点击进入编辑 / 删除 / 单条复制",
        badge: it.tag || "笔记",
        meta: formatSec(it.timeSec),
        callbackAction: "open_item",
        callbackPayload: JSON.stringify({ id: it.id })
      }))
    });
  } else {
    blocks.push({
      type: "callout",
      title: "当前视频还没有书签",
      content: "可在下方直接添加笔记，或在播放页点「更多 → 记书签（当前进度）」一键打点。"
    });
  }

  blocks.push({
    type: "form",
    title: "添加书签与笔记",
    callbackAction: "add_bookmark",
    submitLabel: "保存书签",
    formFields: [
      {
        key: "time",
        type: "text",
        label: "时间点",
        placeholder: "如 01:25、1:02:10 或 85（留空记为 00:00）"
      },
      {
        key: "tag",
        type: "select",
        label: "分类",
        default: defaultTag,
        options: [
          { label: "重点", value: "重点" },
          { label: "灵感", value: "灵感" },
          { label: "待复盘", value: "待复盘" },
          { label: "踩坑", value: "踩坑" }
        ]
      },
      {
        key: "note",
        type: "textarea",
        label: "笔记内容",
        placeholder: "记录这一段的要点、结论、公式或感想",
        required: true
      }
    ]
  });

  const buttons = [];
  if (record.items.length > 0) {
    buttons.push({ label: "复制 Markdown", copyText: buildMarkdown(record, includeUrl) });
  }
  buttons.push({ label: "全部视频书签（" + index.length + "）", callbackAction: "view_all" });
  if (settings.syncEnabled === true && String(settings.syncEndpoint || "").trim() && record.items.length > 0) {
    buttons.push({ label: "同步到 Webhook", callbackAction: "sync_webhook" });
  }
  if (record.items.length > 0) {
    buttons.push({ label: "清空本视频书签", callbackAction: "confirm_clear_video" });
  }
  blocks.push({ type: "actions", buttons: buttons });

  return {
    title: "书签笔记（" + record.items.length + "）",
    pageId: "home",
    navigation: "replace",
    blocks: blocks
  };
}

function buildItemDetailSheet(record, item, includeUrl, errorMsg) {
  const blocks = [];
  if (errorMsg) {
    blocks.push({ type: "callout", title: "输入有误", content: errorMsg });
  }
  const singleMd = "- " + (includeUrl && record.url
    ? "[" + formatSec(item.timeSec) + "](" + buildTimestampUrl(record.url, item.timeSec) + ")"
    : "`" + formatSec(item.timeSec) + "`") + " 【" + (item.tag || "笔记") + "】" + item.note;

  blocks.push({
    type: "kv",
    rows: [
      { label: "时间点", value: formatSec(item.timeSec) },
      { label: "分类", value: item.tag || "笔记" }
    ]
  });
  blocks.push({
    type: "form",
    title: "编辑书签",
    callbackAction: "edit_item",
    submitLabel: "保存修改",
    formFields: [
      { key: "id", type: "text", label: "条目 ID（保持默认）", default: item.id, required: true },
      { key: "time", type: "text", label: "时间点", default: formatSec(item.timeSec), required: true },
      {
        key: "tag",
        type: "select",
        label: "分类",
        default: item.tag || "重点",
        options: [
          { label: "重点", value: "重点" },
          { label: "灵感", value: "灵感" },
          { label: "待复盘", value: "待复盘" },
          { label: "踩坑", value: "踩坑" }
        ]
      },
      { key: "note", type: "textarea", label: "笔记内容", default: item.note, required: true }
    ]
  });
  blocks.push({
    type: "actions",
    buttons: [
      { label: "跳到 " + formatSec(item.timeSec), seekSec: item.timeSec },
      { label: "复制此条", copyText: singleMd },
      { label: "删除此条", callbackAction: "delete_item", callbackPayload: JSON.stringify({ id: item.id }) },
      { label: "返回列表", navigate: "pop" }
    ]
  });
  return {
    title: "书签详情 · " + formatSec(item.timeSec),
    pageId: "item_" + item.id,
    navigation: "push",
    blocks: blocks
  };
}

function buildAllVideosSheet(index, currentBvid) {
  const blocks = [];
  if (index.length === 0) {
    blocks.push({ type: "callout", title: "还没有任何视频书签", content: "在任意视频中保存书签后，这里会自动汇总你的跨视频笔记索引。" });
  } else {
    blocks.push({
      type: "list",
      title: "已收藏书签的视频（最近更新在前）",
      listItems: index.map((entry) => ({
        id: entry.bvid,
        title: entry.title || entry.bvid,
        subtitle: (entry.ownerName ? entry.ownerName + " · " : "") + entry.bvid,
        badge: entry.bvid === currentBvid ? "当前视频" : (entry.count + " 条"),
        meta: entry.count + " 条",
        callbackAction: "view_other_video",
        callbackPayload: JSON.stringify({ bvid: entry.bvid, title: entry.title || entry.bvid })
      }))
    });
  }
  blocks.push({
    type: "actions",
    buttons: [{ label: "返回当前视频", navigate: "pop" }]
  });
  return {
    title: "全部视频书签（" + index.length + "）",
    pageId: "all_videos",
    navigation: "push",
    blocks: blocks
  };
}

async function handleWebhookSync(record, settings, includeUrl) {
  const endpoint = String(settings.syncEndpoint || "").trim();
  if (!settings.syncEnabled || !endpoint) {
    return {
      title: "Webhook 同步",
      pageId: "sync_result",
      navigation: "push",
      blocks: [
        { type: "callout", title: "尚未开启同步", content: "请先在扩展设置中开启「自定义 Webhook 同步」并填写公网 HTTPS 端点地址。" },
        { type: "actions", buttons: [{ label: "返回", navigate: "pop" }] }
      ]
    };
  }
  const method = String(settings.syncMethod || "POST").toUpperCase() === "PUT" ? "PUT" : "POST";
  const headers = { "Content-Type": "application/json; charset=utf-8" };
  const token = String(settings.syncAuthToken || "").trim();
  if (token) {
    headers["Authorization"] = "Bearer " + token;
  }
  const markdown = buildMarkdown(record, includeUrl);
  const body = JSON.stringify({
    source: "bilipai.video_bookmarks",
    bvid: record.bvid,
    title: record.title,
    ownerName: record.ownerName,
    url: record.url,
    content: markdown,
    items: record.items
  });
  const resp = await BiliPai.http.request(endpoint, { method: method, body: body, headers: headers });
  return {
    title: "同步结果",
    pageId: "sync_result",
    navigation: "push",
    blocks: [
      {
        type: "callout",
        title: resp.ok ? "同步成功（HTTP " + resp.status + "）" : "同步失败（HTTP " + resp.status + "）",
        content: resp.ok
          ? "已将「" + record.title + "」的 " + record.items.length + " 条书签发送至你的自定义接口。"
          : "接口返回状态码 " + resp.status + "，请检查端点路径与鉴权配置后重试。"
      },
      { type: "actions", buttons: [{ label: "返回书签列表", navigate: "pop" }] }
    ]
  };
}
