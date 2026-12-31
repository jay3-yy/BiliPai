/// <reference path="../types/bpx-env.d.ts" />

/**
 * 通用直播 / IPTV（M3U & TXT 双格式，适配 vbskycn/iptv 等公开直播源）BPX v2 模板。
 * - 支持 M3U（#EXTM3U / #EXTINF）与 TXT（分组,#genre# + 频道名,地址1$线路名#地址2）双格式自动识别；
 * - 支持主订阅源 + 备用/附加源（如同时配置 IPv4 + IPv6）并自动合并同台多线路；
 * - 内置内存 + 分片持久化二级缓存，翻页/筛选/搜索/换台零重复拉取；
 * - 严格走 permissions.userDomains，不硬编码第三方源，仅放行用户主动填写的 HTTPS 域名。
 */

const _iptvMemCache = { key: "", ts: 0, channels: null };
const _IPTV_CACHE_META_KEY = "iptv_cache_meta_v1";
const _IPTV_CACHE_CHUNK_PREFIX = "iptv_cache_c_";
const _IPTV_CHUNK_SIZE = 44000;
const _IPTV_MAX_CHUNKS = 32;
const _IPTV_MAX_LINES_PER_CHANNEL = 12;

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "official.template.iptv_live",
    name: "通用直播频道（M3U / TXT）",
    version: "1.1.0",
    description: "支持 M3U 与 TXT（#genre#）直播源订阅、双源合并（如 IPv4+IPv6）、分级缓存、分类筛选、搜索与站内多线路换台。",
    license: "MIT",
    licenseNote: "BiliPai 官方通用直播插件模板，用户自行配置合法公开直播源",
    author: { name: "BiliPai 项目示例" },
    mounts: [
      { slot: "channel.feed", id: "live_channels", title: "直播频道", entry: "loadChannelFeed" },
      { slot: "search.source", id: "live_search", title: "搜直播台", entry: "search" },
      { slot: "media.resolve", id: "live_resolve", title: "解析直播流", entry: "resolveMedia" }
    ],
    permissions: {
      externalPlayback: true,
      userDomains: true,
      storage: true
    },
    settings: [
      { type: "header", title: "直播源订阅（HTTPS）" },
      {
        key: "m3uUrl",
        type: "url",
        title: "主订阅地址（M3U / TXT）",
        description: "填写合法公开的 HTTPS .m3u / .m3u8 / .txt 直播源链接（例如 live.zbds.top/tv/iptv4.m3u）；留空时展示内置演示条目。",
        placeholder: "https://example.com/iptv4.m3u"
      },
      {
        key: "backupUrl",
        type: "url",
        title: "附加订阅地址（可选，如 IPv6）",
        description: "可选填入第二个 HTTPS 源（如 iptv6.m3u / iptv6.txt），同名频道会自动合并为多条备用线路。",
        placeholder: "https://example.com/iptv6.m3u"
      },
      { type: "header", title: "性能与播放" },
      {
        key: "cacheMinutes",
        type: "select",
        title: "列表缓存时长",
        description: "缓存期内翻页、搜索与换台直接命中本地缓存，修改订阅地址后自动失效。",
        defaultValue: "15",
        options: [
          { value: "0", label: "不缓存（每次实时拉取）" },
          { value: "15", label: "15 分钟（推荐）" },
          { value: "60", label: "1 小时" },
          { value: "360", label: "6 小时" }
        ]
      },
      {
        key: "excludeKeywords",
        type: "text",
        title: "屏蔽分组或频道关键词（可选）",
        description: "多个关键词用逗号分隔，例如：购物,测试,广播",
        placeholder: "购物,测试"
      },
      {
        key: "userAgent",
        type: "text",
        title: "拉取/播放 User-Agent（可选）",
        placeholder: "留空使用默认 UA"
      }
    ]
  },
  handlers: {
    async loadChannelFeed(ctx, settings) {
      const channels = await loadMergedChannels(settings);
      const groupSet = new Set();
      for (const ch of channels) groupSet.add(ch.g || "默认分组");
      const categories = [{ id: "__all__", title: "全部 (" + channels.length + ")" }];
      for (const g of groupSet) categories.push({ id: g, title: g });

      const activeFilter = ctx.filter && ctx.filter !== "__all__" ? String(ctx.filter) : null;
      const filtered = activeFilter ? channels.filter(c => (c.g || "默认分组") === activeFilter) : channels;
      const page = Math.max(1, Number(ctx.page || 1));
      const pageSize = Math.min(50, Math.max(10, Number(ctx.pageSize || 30)));
      const slice = filtered.slice((page - 1) * pageSize, page * pageSize);

      return {
        layout: "list",
        categories,
        items: slice.map(toFeedItem),
        hasMore: page * pageSize < filtered.length,
        emptyHint: "请在扩展配置中填写合法公开的 HTTPS M3U / TXT 直播源地址"
      };
    },

    async search(ctx, settings) {
      const q = String(ctx.query || "").trim().toLowerCase();
      if (!q) return { items: [], hasMore: false, total: 0 };
      const channels = await loadMergedChannels(settings);
      const matched = channels.filter(c =>
        c.n.toLowerCase().includes(q) || (c.g || "").toLowerCase().includes(q)
      );
      return {
        layout: "list",
        items: matched.slice(0, 50).map(toFeedItem),
        hasMore: matched.length > 50,
        total: matched.length
      };
    },

    async resolveMedia(ctx, settings) {
      const channels = await loadMergedChannels(settings);
      const target = channels.find(c => c.i === ctx.mediaId) || channels[0];
      if (!target || !target.u || !target.u.length) {
        throw new Error("未找到对应直播频道或可用线路");
      }
      const headers = {};
      const ua = String(settings && settings.userAgent || "").trim();
      if (ua) headers["User-Agent"] = ua;
      return {
        title: target.n,
        subtitle: (target.g || "直播频道") + " · " + target.u.length + " 条线路",
        coverUrl: target.l || undefined,
        isLive: true,
        streams: target.u.map((entry, idx) => {
          const url = typeof entry === "string" ? entry : entry.u;
          const label = typeof entry === "string" ? "" : (entry.t || "");
          return {
            id: "line_" + (idx + 1),
            title: label ? ("线路 " + (idx + 1) + " · " + label) : ("线路 " + (idx + 1)),
            url,
            mimeType: inferLiveMimeType(url),
            headers,
            isLive: true
          };
        })
      };
    }
  }
};

function inferLiveMimeType(url) {
  const clean = String(url || "").split("?")[0].split("#")[0].toLowerCase();
  if (clean.endsWith(".m3u8") || clean.endsWith(".m3u")) return "application/x-mpegURL";
  if (clean.endsWith(".flv")) return "video/x-flv";
  if (clean.endsWith(".mpd")) return "application/dash+xml";
  return undefined;
}

function toFeedItem(ch) {
  return {
    id: ch.i,
    mediaId: ch.i,
    title: ch.n,
    subtitle: (ch.g || "默认分组") + " · " + ch.u.length + " 条线路",
    coverUrl: ch.l || undefined,
    badge: ch.g || "直播",
    mediaKind: "live",
    playable: true,
    isLive: true,
    epgNow: ch.e || undefined
  };
}

function parseExcludeKeywords(settings) {
  const raw = String(settings && settings.excludeKeywords || "").trim();
  if (!raw) return [];
  return raw.split(/[,，\n]/).map(s => s.trim().toLowerCase()).filter(Boolean);
}

function getCacheTtlMs(settings) {
  const mins = Number(settings && settings.cacheMinutes != null ? settings.cacheMinutes : 15);
  if (!isFinite(mins) || mins <= 0) return 0;
  return mins * 60 * 1000;
}

async function readStorageCache(cacheKey, ttlMs) {
  if (ttlMs <= 0 || !BiliPai || !BiliPai.storage) return null;
  try {
    const metaRaw = await BiliPai.storage.get(_IPTV_CACHE_META_KEY);
    if (!metaRaw) return null;
    const meta = JSON.parse(metaRaw);
    if (!meta || meta.key !== cacheKey || !meta.ts || (Date.now() - meta.ts) > ttlMs) return null;
    const count = Number(meta.chunks || 0);
    if (count <= 0 || count > _IPTV_MAX_CHUNKS) return null;
    let joined = "";
    for (let i = 0; i < count; i++) {
      const part = await BiliPai.storage.get(_IPTV_CACHE_CHUNK_PREFIX + i);
      if (typeof part !== "string") return null;
      joined += part;
    }
    const parsed = JSON.parse(joined);
    return Array.isArray(parsed) ? parsed : null;
  } catch (_) {
    return null;
  }
}

async function writeStorageCache(cacheKey, channels) {
  if (!BiliPai || !BiliPai.storage) return;
  try {
    const payload = JSON.stringify(channels);
    const totalChunks = Math.ceil(payload.length / _IPTV_CHUNK_SIZE);
    if (totalChunks <= 0 || totalChunks > _IPTV_MAX_CHUNKS) return;
    for (let i = 0; i < totalChunks; i++) {
      const slice = payload.slice(i * _IPTV_CHUNK_SIZE, (i + 1) * _IPTV_CHUNK_SIZE);
      await BiliPai.storage.set(_IPTV_CACHE_CHUNK_PREFIX + i, slice);
    }
    await BiliPai.storage.set(_IPTV_CACHE_META_KEY, JSON.stringify({
      key: cacheKey,
      ts: Date.now(),
      chunks: totalChunks
    }));
  } catch (_) {
    // 缓存写入失败不影响正常播放与列表展示
  }
}

async function loadMergedChannels(settings) {
  const urls = [];
  const primary = String(settings && settings.m3uUrl || "").trim();
  const backup = String(settings && settings.backupUrl || "").trim();
  if (primary) urls.push(primary);
  if (backup && backup !== primary) urls.push(backup);

  if (!urls.length) {
    return [
      {
        i: "demo_hls_1",
        n: "演示频道 · 公开测试流（HLS）",
        g: "演示分组",
        l: "",
        e: "请在插件配置中填入你的 M3U / TXT 订阅地址",
        u: [{ u: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8", t: "HLS" }]
      }
    ];
  }

  const ua = String(settings && settings.userAgent || "").trim();
  const exclude = parseExcludeKeywords(settings);
  const ttlMs = getCacheTtlMs(settings);
  const cacheKey = urls.join("|") + "::" + ua + "::" + exclude.join(",");

  if (ttlMs > 0 && _iptvMemCache.channels && _iptvMemCache.key === cacheKey && (Date.now() - _iptvMemCache.ts) <= ttlMs) {
    return _iptvMemCache.channels;
  }

  const persisted = await readStorageCache(cacheKey, ttlMs);
  if (persisted && persisted.length) {
    _iptvMemCache.key = cacheKey;
    _iptvMemCache.ts = Date.now();
    _iptvMemCache.channels = persisted;
    return persisted;
  }

  const headers = {};
  if (ua) headers["User-Agent"] = ua;
  const mergedMap = new Map();
  const errors = [];

  for (const url of urls) {
    try {
      const resp = await BiliPai.http.request(url, {
        method: "GET",
        headers,
        followRedirects: true
      });
      if (!resp.ok) {
        errors.push("HTTP " + resp.status);
        continue;
      }
      parsePlaylistIntoMap(resp.body, mergedMap, exclude);
    } catch (e) {
      errors.push(String(e && e.message || e));
    }
  }

  const list = Array.from(mergedMap.values());
  if (!list.length) {
    throw new Error("未解析到可用直播频道" + (errors.length ? "（" + errors[0] + "）" : ""));
  }

  _iptvMemCache.key = cacheKey;
  _iptvMemCache.ts = Date.now();
  _iptvMemCache.channels = list;
  if (ttlMs > 0) {
    await writeStorageCache(cacheKey, list);
  }
  return list;
}

function isSafePublicUrl(raw) {
  const u = String(raw || "").trim();
  if (!/^https?:\/\/[^\s"'<>]+$/i.test(u)) return false;
  if (u.indexOf("@") >= 0 && u.indexOf("@") < u.indexOf("/", 8)) return false;
  const hostMatch = u.match(/^https?:\/\/(\[[^\]]+\]|[^/:?#]+)/i);
  if (!hostMatch) return false;
  const host = hostMatch[1].toLowerCase();
  if (host === "localhost" || host === "[::1]" || host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".internal")) {
    return false;
  }
  if (/^(127\.|10\.|192\.168\.|169\.254\.|0\.|172\.(1[6-9]|2\d|3[01])\.)/.test(host)) {
    return false;
  }
  return true;
}

function shouldExclude(name, group, excludeKeywords) {
  if (!excludeKeywords.length) return false;
  const hay = (name + " " + group).toLowerCase();
  for (const kw of excludeKeywords) {
    if (hay.indexOf(kw) >= 0) return true;
  }
  return false;
}

function addChannelLine(map, group, name, logo, rawUrl, lineTag, excludeKeywords) {
  const cleanName = String(name || "").trim() || "未命名频道";
  const cleanGroup = String(group || "").trim() || "默认分组";
  if (shouldExclude(cleanName, cleanGroup, excludeKeywords)) return;
  const cleanUrl = String(rawUrl || "").trim();
  if (!isSafePublicUrl(cleanUrl)) return;
  const cleanLogo = isSafePublicUrl(logo) ? String(logo).trim() : "";

  const key = cleanGroup + "::" + cleanName;
  let entry = map.get(key);
  if (!entry) {
    entry = {
      i: "ch_" + map.size,
      n: cleanName,
      g: cleanGroup,
      l: cleanLogo,
      u: []
    };
    map.set(key, entry);
  } else if (!entry.l && cleanLogo) {
    entry.l = cleanLogo;
  }
  if (entry.u.length >= _IPTV_MAX_LINES_PER_CHANNEL) return;
  for (const existing of entry.u) {
    if (existing.u === cleanUrl) return;
  }
  entry.u.push(lineTag ? { u: cleanUrl, t: lineTag } : { u: cleanUrl });
}

function parsePlaylistIntoMap(text, map, excludeKeywords) {
  const body = String(text || "");
  if (!body.trim()) return;
  const lines = body.split(/\r?\n/);
  const isM3u = body.indexOf("#EXTINF:") >= 0 || /^\s*#EXTM3U/i.test(body);

  if (isM3u) {
    let pending = null;
    for (const rawLine of lines) {
      const line = rawLine.trim();
      if (!line) continue;
      if (line.startsWith("#EXTINF:")) {
        const commaIdx = line.lastIndexOf(",");
        const title = commaIdx >= 0 ? line.slice(commaIdx + 1).trim() : "";
        const tvgNameMatch = line.match(/tvg-name="([^"]*)"/i);
        const groupMatch = line.match(/group-title="([^"]*)"/i);
        const logoMatch = line.match(/tvg-logo="([^"]*)"/i);
        pending = {
          name: title || (tvgNameMatch && tvgNameMatch[1] ? tvgNameMatch[1].trim() : "") || "未命名频道",
          group: (groupMatch && groupMatch[1] ? groupMatch[1].trim() : "") || "默认分组",
          logo: logoMatch && logoMatch[1] ? logoMatch[1].trim() : ""
        };
      } else if (!line.startsWith("#")) {
        const info = pending || { name: line, group: "默认分组", logo: "" };
        pending = null;
        const dollarIdx = line.indexOf("$");
        const urlPart = dollarIdx > 0 ? line.slice(0, dollarIdx).trim() : line;
        const tagPart = dollarIdx > 0 ? line.slice(dollarIdx + 1).trim().slice(0, 16) : "";
        addChannelLine(map, info.group, info.name, info.logo, urlPart, tagPart, excludeKeywords);
      }
    }
    return;
  }

  // TXT 格式：支持 `分组名,#genre#` + `频道名,地址1$标签#地址2`
  let currentGroup = "默认分组";
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#") || line.startsWith("//")) continue;
    const commaIdx = line.indexOf(",");
    if (commaIdx <= 0) continue;
    const left = line.slice(0, commaIdx).trim();
    const right = line.slice(commaIdx + 1).trim();
    if (!right) continue;
    if (right.toLowerCase() === "#genre#") {
      currentGroup = left || "默认分组";
      continue;
    }
    const candidates = right.split("#");
    for (const cand of candidates) {
      const trimmed = cand.trim();
      if (!trimmed) continue;
      const dollarIdx = trimmed.indexOf("$");
      const urlPart = dollarIdx > 0 ? trimmed.slice(0, dollarIdx).trim() : trimmed;
      const tagPart = dollarIdx > 0 ? trimmed.slice(dollarIdx + 1).trim().slice(0, 16) : "";
      addChannelLine(map, currentGroup, left, "", urlPart, tagPart, excludeKeywords);
    }
  }
}
