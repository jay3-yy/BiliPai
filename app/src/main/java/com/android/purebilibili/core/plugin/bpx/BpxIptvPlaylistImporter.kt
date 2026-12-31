package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray

internal data class ParsedIptvStream(
    val url: String,
    val tag: String = "",
)

internal data class ParsedIptvChannel(
    val id: String,
    val name: String,
    val group: String,
    val logo: String = "",
    val streams: List<ParsedIptvStream>,
)

internal data class ParsedIptvPlaylist(
    val channels: List<ParsedIptvChannel>,
    val totalLinesAccepted: Int,
    val skippedInvalidCount: Int,
)

/**
 * 原生 IPTV 直播源（M3U / TXT）导入器：
 * - 在线订阅模式：校验公网 HTTPS 地址并生成内置双格式解析与二级缓存的 BPX v2 扩展（走 `permissions.userDomains`）；
 * - 本地文件模式：在 IO 线程解析本地 `.m3u` / `.m3u8` / `.txt` 并打包为紧凑离线 BPX v2 扩展（仅需 `externalPlayback` 权限）。
 * 两种模式均经过 `BpxOfflineCodec.parseBpxSource` 与标准 `BpxInstallAuditSheet` 审查确认后才安装。
 */
internal object BpxIptvPlaylistImporter {
    private const val MAX_LOCAL_PLAYLIST_BYTES = 6 * 1024 * 1024
    private const val MAX_LINES_PER_CHANNEL = 12
    private const val LOCAL_PAYLOAD_BUDGET_BYTES = 148 * 1024

    private val tvgNameRegex = Regex("""tvg-name="([^"]*)"""", RegexOption.IGNORE_CASE)
    private val groupTitleRegex = Regex("""group-title="([^"]*)"""", RegexOption.IGNORE_CASE)
    private val tvgLogoRegex = Regex("""tvg-logo="([^"]*)"""", RegexOption.IGNORE_CASE)

    fun parseIptvPlaylist(rawText: String): ParsedIptvPlaylist {
        val text = rawText.removePrefix("\uFEFF")
        if (text.isBlank()) {
            return ParsedIptvPlaylist(emptyList(), totalLinesAccepted = 0, skippedInvalidCount = 0)
        }
        val lines = text.split('\n')
        val isM3u = text.contains("#EXTINF:", ignoreCase = true) ||
            text.trimStart().startsWith("#EXTM3U", ignoreCase = true)

        val channelMap = LinkedHashMap<String, MutableChannelAccumulator>()
        var accepted = 0
        var skipped = 0

        fun acceptLine(group: String, name: String, logo: String, rawCandidate: String) {
            val trimmed = rawCandidate.trim()
            if (trimmed.isEmpty()) return
            val dollarIdx = trimmed.indexOf('$')
            val urlPart = if (dollarIdx > 0) trimmed.substring(0, dollarIdx).trim() else trimmed
            val tagPart = if (dollarIdx > 0) trimmed.substring(dollarIdx + 1).trim().take(16) else ""
            if (!isSafePublicMediaUrl(urlPart)) {
                skipped++
                return
            }
            val cleanGroup = group.trim().ifEmpty { "默认分组" }.take(32)
            val cleanName = name.trim().ifEmpty { "未命名频道" }.take(48)
            val cleanLogo = logo.trim().takeIf { it.isNotEmpty() && isSafePublicMediaUrl(it) }.orEmpty()
            val key = "$cleanGroup::$cleanName"
            val acc = channelMap.getOrPut(key) {
                MutableChannelAccumulator(
                    id = "ch_${channelMap.size}",
                    name = cleanName,
                    group = cleanGroup,
                    logo = cleanLogo,
                )
            }
            if (acc.logo.isEmpty() && cleanLogo.isNotEmpty()) {
                acc.logo = cleanLogo
            }
            if (acc.streams.size < MAX_LINES_PER_CHANNEL && acc.seenUrls.add(urlPart)) {
                acc.streams += ParsedIptvStream(url = urlPart, tag = tagPart)
                accepted++
            }
        }

        if (isM3u) {
            var pendingName: String? = null
            var pendingGroup = "默认分组"
            var pendingLogo = ""
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty()) continue
                if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                    val commaIdx = line.lastIndexOf(',')
                    val title = if (commaIdx >= 0) line.substring(commaIdx + 1).trim() else ""
                    val tvgName = tvgNameRegex.find(line)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                    pendingName = title.ifEmpty { tvgName }.ifEmpty { "未命名频道" }
                    pendingGroup = groupTitleRegex.find(line)?.groupValues?.getOrNull(1)?.trim()
                        ?.ifEmpty { "默认分组" } ?: "默认分组"
                    pendingLogo = tvgLogoRegex.find(line)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                } else if (!line.startsWith("#")) {
                    val name = pendingName ?: line.substringAfterLast('/').substringBefore('?').ifEmpty { "未命名频道" }
                    acceptLine(pendingGroup, name, pendingLogo, line)
                    pendingName = null
                    pendingGroup = "默认分组"
                    pendingLogo = ""
                }
            }
        } else {
            var currentGroup = "默认分组"
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue
                val commaIdx = line.indexOf(',')
                if (commaIdx <= 0) continue
                val left = line.substring(0, commaIdx).trim()
                val right = line.substring(commaIdx + 1).trim()
                if (right.isEmpty()) continue
                if (right.equals("#genre#", ignoreCase = true)) {
                    currentGroup = left.ifEmpty { "默认分组" }
                    continue
                }
                for (candidate in right.split('#')) {
                    acceptLine(currentGroup, left, "", candidate)
                }
            }
        }

        val channels = channelMap.values.map { acc ->
            ParsedIptvChannel(
                id = acc.id,
                name = acc.name,
                group = acc.group,
                logo = acc.logo,
                streams = acc.streams.toList(),
            )
        }
        return ParsedIptvPlaylist(
            channels = channels,
            totalLinesAccepted = accepted,
            skippedInvalidCount = skipped,
        )
    }

    fun buildSubscriptionPreview(
        primaryUrl: String,
        backupUrl: String = "",
        customName: String = "",
        userAgent: String = "",
    ): Result<BpxPreviewPackage> = runCatching {
        val cleanPrimary = primaryUrl.trim()
        require(cleanPrimary.isNotEmpty()) { "请填写直播源 HTTPS 订阅地址" }
        val primaryHost = BpxNetworkGuard.extractValidatedPublicHttpsHost(cleanPrimary)

        val cleanBackup = backupUrl.trim()
        if (cleanBackup.isNotEmpty()) {
            BpxNetworkGuard.extractValidatedPublicHttpsHost(cleanBackup)
        }

        val derivedName = customName.trim().ifEmpty {
            deriveDisplayNameFromUrl(cleanPrimary, primaryHost)
        }.take(32)
        val slugHash = BpxOfflineCodec.sha256Hex(
            "$cleanPrimary|$cleanBackup".toByteArray(Charsets.UTF_8),
        ).take(10)
        val extId = "local.iptv.sub_$slugHash"

        val sourceCode = buildSubscriptionExtensionSource(
            extId = extId,
            displayName = derivedName,
            primaryUrl = cleanPrimary,
            backupUrl = cleanBackup,
            userAgent = userAgent.trim(),
        )
        BpxOfflineCodec.parseBpxSource(
            rawSource = sourceCode,
            sourceOrigin = "iptv_subscription",
            trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
            sourceFileName = "iptv_$slugHash.bpx.js",
        ).getOrThrow()
    }

    suspend fun importLocalFileAsPreview(
        context: Context,
        fileUri: Uri,
        customName: String = "",
    ): Result<BpxPreviewPackage> = withContext(Dispatchers.IO) {
        runCatching {
            val app = context.applicationContext
            val rawText = app.contentResolver.openInputStream(fileUri)?.use { stream ->
                readBoundedUtf8(stream, MAX_LOCAL_PLAYLIST_BYTES)
            } ?: error("无法读取所选直播源文件")

            val fileName = queryDisplayName(app, fileUri)
            val displayName = customName.trim().ifEmpty {
                fileName
                    ?.removeSuffix(".m3u8")
                    ?.removeSuffix(".m3u")
                    ?.removeSuffix(".txt")
                    ?.removeSuffix(".M3U8")
                    ?.removeSuffix(".M3U")
                    ?.removeSuffix(".TXT")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: "本地直播源"
            }.take(32)

            buildLocalOfflinePreview(
                rawText = rawText,
                displayName = displayName,
            ).getOrThrow()
        }.onFailure { if (it is CancellationException) throw it }
    }

    internal fun buildLocalOfflinePreview(
        rawText: String,
        displayName: String,
    ): Result<BpxPreviewPackage> = runCatching {
        val parsed = parseIptvPlaylist(rawText)
        require(parsed.channels.isNotEmpty()) {
            "未在文件中解析到可用的公网直播频道（支持标准 M3U 或 TXT #genre# 格式）"
        }

        val packed = packCompactChannelsWithinBudget(parsed.channels, LOCAL_PAYLOAD_BUDGET_BYTES)
        require(packed.includedCount > 0) { "直播源条目过大，无法封装为本地扩展" }

        val slugHash = BpxOfflineCodec.sha256Hex(
            "$displayName:${parsed.channels.size}:${packed.payloadJson.length}".toByteArray(Charsets.UTF_8),
        ).take(10)
        val extId = "local.iptv.file_$slugHash"
        val truncatedSuffix = if (packed.truncatedCount > 0) {
            "（因单包体积限制已截断其余 ${packed.truncatedCount} 个频道）"
        } else {
            ""
        }
        val description = "本地导入的离线直播源：共 ${packed.includedCount} 个频道、${packed.groupCount} 个分组$truncatedSuffix。"
        val sourceCode = buildLocalOfflineExtensionSource(
            extId = extId,
            displayName = displayName.take(32),
            description = description,
            groupsJson = packed.groupsJson,
            channelsJson = packed.payloadJson,
        )
        BpxOfflineCodec.parseBpxSource(
            rawSource = sourceCode,
            sourceOrigin = "local_iptv_file",
            trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
            sourceFileName = "iptv_$slugHash.bpx.js",
        ).getOrThrow()
    }

    private fun isSafePublicMediaUrl(rawUrl: String): Boolean {
        if (rawUrl.isBlank() || rawUrl.any { it.isWhitespace() }) return false
        return runCatching {
            BpxNetworkGuard.validateMediaUrl(rawUrl)
            true
        }.getOrDefault(false)
    }

    private fun deriveDisplayNameFromUrl(url: String, host: String): String {
        val pathSegment = runCatching { URI(url).path }
            .getOrNull()
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.trim()
            .orEmpty()
        return if (pathSegment.isNotEmpty() && pathSegment.length >= 2) {
            "直播源 · $pathSegment"
        } else {
            "直播源 · $host"
        }
    }

    private data class CompactPackedChannels(
        val groupsJson: String,
        val payloadJson: String,
        val includedCount: Int,
        val truncatedCount: Int,
        val groupCount: Int,
    )

    private fun packCompactChannelsWithinBudget(
        channels: List<ParsedIptvChannel>,
        budgetBytes: Int,
    ): CompactPackedChannels {
        val groups = ArrayList<String>()
        val groupIndexMap = LinkedHashMap<String, Int>()
        val encodedItems = ArrayList<String>(channels.size)
        var usedBytes = 2 // "[]"

        for (ch in channels) {
            val groupIdx = groupIndexMap.getOrPut(ch.group) {
                groups.add(ch.group)
                groups.lastIndex
            }
            val itemJson = buildJsonArray {
                add(JsonPrimitive(groupIdx))
                add(JsonPrimitive(ch.name))
                add(JsonPrimitive(ch.logo))
                add(
                    buildJsonArray {
                        for (s in ch.streams) {
                            if (s.tag.isEmpty()) {
                                add(JsonPrimitive(s.url))
                            } else {
                                add(
                                    buildJsonArray {
                                        add(JsonPrimitive(s.url))
                                        add(JsonPrimitive(s.tag))
                                    },
                                )
                            }
                        }
                    },
                )
            }.toString()
            val itemBytes = itemJson.toByteArray(Charsets.UTF_8).size + 1
            if (usedBytes + itemBytes > budgetBytes) break
            encodedItems += itemJson
            usedBytes += itemBytes
        }

        val groupsJson = JsonArray(groups.map { JsonPrimitive(it) }).toString()
        val payloadJson = encodedItems.joinToString(prefix = "[", postfix = "]", separator = ",")
        return CompactPackedChannels(
            groupsJson = groupsJson,
            payloadJson = payloadJson,
            includedCount = encodedItems.size,
            truncatedCount = (channels.size - encodedItems.size).coerceAtLeast(0),
            groupCount = groups.size,
        )
    }

    private fun jsQuote(value: String): String = JsonPrimitive(value).toString()

    private fun buildSubscriptionExtensionSource(
        extId: String,
        displayName: String,
        primaryUrl: String,
        backupUrl: String,
        userAgent: String,
    ): String {
        val desc = if (backupUrl.isNotEmpty()) {
            "自定义双源 IPTV 直播订阅（支持 M3U / TXT 自动解析、同台多线路合并与二级缓存）。"
        } else {
            "自定义 IPTV 直播订阅（支持 M3U / TXT 自动解析、分类筛选、搜索与二级缓存）。"
        }
        return """
const _iptvMemCache = { key: "", ts: 0, channels: null };
const _IPTV_CACHE_META_KEY = "iptv_cache_meta_v1";
const _IPTV_CACHE_CHUNK_PREFIX = "iptv_cache_c_";
const _IPTV_CHUNK_SIZE = 44000;
const _IPTV_MAX_CHUNKS = 32;
const _IPTV_MAX_LINES = 12;

globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: ${jsQuote(extId)},
    name: ${jsQuote(displayName)},
    version: "1.0.0",
    description: ${jsQuote(desc)},
    author: { name: "直播源订阅导入" },
    mounts: [
      { slot: "channel.feed", id: "live_channels", title: ${jsQuote(displayName.take(12))}, entry: "loadChannelFeed" },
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
        defaultValue: ${jsQuote(primaryUrl)},
        placeholder: "https://example.com/iptv4.m3u"
      },
      {
        key: "backupUrl",
        type: "url",
        title: "附加订阅地址（可选，如 IPv6）",
        defaultValue: ${jsQuote(backupUrl)},
        placeholder: "https://example.com/iptv6.m3u"
      },
      { type: "header", title: "性能与播放" },
      {
        key: "cacheMinutes",
        type: "select",
        title: "列表缓存时长",
        defaultValue: "15",
        options: [
          { value: "0", label: "不缓存" },
          { value: "15", label: "15 分钟（推荐）" },
          { value: "60", label: "1 小时" },
          { value: "360", label: "6 小时" }
        ]
      },
      {
        key: "excludeKeywords",
        type: "text",
        title: "屏蔽分组或频道关键词（可选）",
        placeholder: "购物,测试"
      },
      {
        key: "userAgent",
        type: "text",
        title: "拉取/播放 User-Agent（可选）",
        defaultValue: ${jsQuote(userAgent)},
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
        emptyHint: "未解析到可用频道，请检查订阅链接是否可访问"
      };
    },
    async search(ctx, settings) {
      const q = String(ctx.query || "").trim().toLowerCase();
      if (!q) return { items: [], hasMore: false, total: 0 };
      const channels = await loadMergedChannels(settings);
      const matched = channels.filter(c => c.n.toLowerCase().includes(q) || (c.g || "").toLowerCase().includes(q));
      return { layout: "list", items: matched.slice(0, 50).map(toFeedItem), hasMore: matched.length > 50, total: matched.length };
    },
    async resolveMedia(ctx, settings) {
      const channels = await loadMergedChannels(settings);
      const target = channels.find(c => c.i === ctx.mediaId) || channels[0];
      if (!target || !target.u || !target.u.length) throw new Error("未找到对应直播频道");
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
          const tag = typeof entry === "string" ? "" : (entry.t || "");
          return {
            id: "line_" + (idx + 1),
            title: tag ? ("线路 " + (idx + 1) + " · " + tag) : ("线路 " + (idx + 1)),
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
    isLive: true
  };
}
function parseExcludeKeywords(settings) {
  const raw = String(settings && settings.excludeKeywords || "").trim();
  return raw ? raw.split(/[,，\n]/).map(s => s.trim().toLowerCase()).filter(Boolean) : [];
}
function getCacheTtlMs(settings) {
  const mins = Number(settings && settings.cacheMinutes != null ? settings.cacheMinutes : 15);
  return isFinite(mins) && mins > 0 ? mins * 60 * 1000 : 0;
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
  } catch (_) { return null; }
}
async function writeStorageCache(cacheKey, channels) {
  if (!BiliPai || !BiliPai.storage) return;
  try {
    const payload = JSON.stringify(channels);
    const totalChunks = Math.ceil(payload.length / _IPTV_CHUNK_SIZE);
    if (totalChunks <= 0 || totalChunks > _IPTV_MAX_CHUNKS) return;
    for (let i = 0; i < totalChunks; i++) {
      await BiliPai.storage.set(_IPTV_CACHE_CHUNK_PREFIX + i, payload.slice(i * _IPTV_CHUNK_SIZE, (i + 1) * _IPTV_CHUNK_SIZE));
    }
    await BiliPai.storage.set(_IPTV_CACHE_META_KEY, JSON.stringify({ key: cacheKey, ts: Date.now(), chunks: totalChunks }));
  } catch (_) {}
}
async function loadMergedChannels(settings) {
  const urls = [];
  const primary = String(settings && settings.m3uUrl || "").trim();
  const backup = String(settings && settings.backupUrl || "").trim();
  if (primary) urls.push(primary);
  if (backup && backup !== primary) urls.push(backup);
  if (!urls.length) throw new Error("请先在扩展配置中填写直播源订阅地址");
  const ua = String(settings && settings.userAgent || "").trim();
  const exclude = parseExcludeKeywords(settings);
  const ttlMs = getCacheTtlMs(settings);
  const cacheKey = urls.join("|") + "::" + ua + "::" + exclude.join(",");
  if (ttlMs > 0 && _iptvMemCache.channels && _iptvMemCache.key === cacheKey && (Date.now() - _iptvMemCache.ts) <= ttlMs) {
    return _iptvMemCache.channels;
  }
  const persisted = await readStorageCache(cacheKey, ttlMs);
  if (persisted && persisted.length) {
    _iptvMemCache.key = cacheKey; _iptvMemCache.ts = Date.now(); _iptvMemCache.channels = persisted;
    return persisted;
  }
  const headers = {};
  if (ua) headers["User-Agent"] = ua;
  const mergedMap = new Map();
  const errors = [];
  for (const url of urls) {
    try {
      const resp = await BiliPai.http.request(url, { method: "GET", headers, followRedirects: true });
      if (!resp.ok) { errors.push("HTTP " + resp.status); continue; }
      parsePlaylistIntoMap(resp.body, mergedMap, exclude);
    } catch (e) { errors.push(String(e && e.message || e)); }
  }
  const list = Array.from(mergedMap.values());
  if (!list.length) throw new Error("未解析到可用直播频道" + (errors.length ? "（" + errors[0] + "）" : ""));
  _iptvMemCache.key = cacheKey; _iptvMemCache.ts = Date.now(); _iptvMemCache.channels = list;
  if (ttlMs > 0) await writeStorageCache(cacheKey, list);
  return list;
}
function isSafePublicUrl(raw) {
  const u = String(raw || "").trim();
  if (!/^https?:\/\/[^\s"'<>]+$/i.test(u)) return false;
  if (u.indexOf("@") >= 0 && u.indexOf("@") < u.indexOf("/", 8)) return false;
  const m = u.match(/^https?:\/\/(\[[^\]]+\]|[^/:?#]+)/i);
  if (!m) return false;
  const host = m[1].toLowerCase();
  if (host === "localhost" || host === "[::1]" || host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".internal")) return false;
  if (/^(127\.|10\.|192\.168\.|169\.254\.|0\.|172\.(1[6-9]|2\d|3[01])\.)/.test(host)) return false;
  return true;
}
function shouldExclude(name, group, kws) {
  if (!kws.length) return false;
  const hay = (name + " " + group).toLowerCase();
  for (const kw of kws) if (hay.indexOf(kw) >= 0) return true;
  return false;
}
function addChannelLine(map, group, name, logo, rawUrl, tag, exclude) {
  const cleanName = String(name || "").trim() || "未命名频道";
  const cleanGroup = String(group || "").trim() || "默认分组";
  if (shouldExclude(cleanName, cleanGroup, exclude)) return;
  const cleanUrl = String(rawUrl || "").trim();
  if (!isSafePublicUrl(cleanUrl)) return;
  const cleanLogo = isSafePublicUrl(logo) ? String(logo).trim() : "";
  const key = cleanGroup + "::" + cleanName;
  let entry = map.get(key);
  if (!entry) {
    entry = { i: "ch_" + map.size, n: cleanName, g: cleanGroup, l: cleanLogo, u: [] };
    map.set(key, entry);
  } else if (!entry.l && cleanLogo) entry.l = cleanLogo;
  if (entry.u.length >= _IPTV_MAX_LINES) return;
  for (const ex of entry.u) if (ex.u === cleanUrl) return;
  entry.u.push(tag ? { u: cleanUrl, t: tag } : { u: cleanUrl });
}
function parsePlaylistIntoMap(text, map, exclude) {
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
        const tvgName = line.match(/tvg-name="([^"]*)"/i);
        const grp = line.match(/group-title="([^"]*)"/i);
        const logo = line.match(/tvg-logo="([^"]*)"/i);
        pending = {
          name: title || (tvgName && tvgName[1] ? tvgName[1].trim() : "") || "未命名频道",
          group: (grp && grp[1] ? grp[1].trim() : "") || "默认分组",
          logo: logo && logo[1] ? logo[1].trim() : ""
        };
      } else if (!line.startsWith("#")) {
        const info = pending || { name: line, group: "默认分组", logo: "" };
        pending = null;
        const d = line.indexOf("$");
        addChannelLine(map, info.group, info.name, info.logo, d > 0 ? line.slice(0, d).trim() : line, d > 0 ? line.slice(d + 1).trim().slice(0, 16) : "", exclude);
      }
    }
    return;
  }
  let currentGroup = "默认分组";
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#") || line.startsWith("//")) continue;
    const commaIdx = line.indexOf(",");
    if (commaIdx <= 0) continue;
    const left = line.slice(0, commaIdx).trim();
    const right = line.slice(commaIdx + 1).trim();
    if (!right) continue;
    if (right.toLowerCase() === "#genre#") { currentGroup = left || "默认分组"; continue; }
    for (const cand of right.split("#")) {
      const t = cand.trim();
      if (!t) continue;
      const d = t.indexOf("$");
      addChannelLine(map, currentGroup, left, "", d > 0 ? t.slice(0, d).trim() : t, d > 0 ? t.slice(d + 1).trim().slice(0, 16) : "", exclude);
    }
  }
}
        """.trimIndent()
    }

    private fun buildLocalOfflineExtensionSource(
        extId: String,
        displayName: String,
        description: String,
        groupsJson: String,
        channelsJson: String,
    ): String = """
const _GROUPS = $groupsJson;
const _CHANNELS = $channelsJson;

globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: ${jsQuote(extId)},
    name: ${jsQuote(displayName)},
    version: "1.0.0",
    description: ${jsQuote(description)},
    author: { name: "本地直播源导入" },
    mounts: [
      { slot: "channel.feed", id: "live_channels", title: ${jsQuote(displayName.take(12))}, entry: "loadChannelFeed" },
      { slot: "search.source", id: "live_search", title: "搜直播台", entry: "search" },
      { slot: "media.resolve", id: "live_resolve", title: "解析直播流", entry: "resolveMedia" }
    ],
    permissions: {
      externalPlayback: true
    },
    settings: [
      {
        key: "userAgent",
        type: "text",
        title: "播放 User-Agent（可选）",
        placeholder: "留空使用默认 UA"
      }
    ]
  },
  handlers: {
    async loadChannelFeed(ctx) {
      const categories = [{ id: "__all__", title: "全部 (" + _CHANNELS.length + ")" }];
      for (let i = 0; i < _GROUPS.length; i++) {
        categories.push({ id: String(i), title: _GROUPS[i] });
      }
      const filterIdx = ctx.filter && ctx.filter !== "__all__" ? Number(ctx.filter) : -1;
      const filtered = [];
      for (let i = 0; i < _CHANNELS.length; i++) {
        if (filterIdx < 0 || _CHANNELS[i][0] === filterIdx) filtered.push(i);
      }
      const page = Math.max(1, Number(ctx.page || 1));
      const pageSize = Math.min(50, Math.max(10, Number(ctx.pageSize || 30)));
      const slice = filtered.slice((page - 1) * pageSize, page * pageSize);
      return {
        layout: "list",
        categories,
        items: slice.map(toFeedItem),
        hasMore: page * pageSize < filtered.length,
        emptyHint: "当前分组下没有直播频道"
      };
    },
    async search(ctx) {
      const q = String(ctx.query || "").trim().toLowerCase();
      if (!q) return { items: [], hasMore: false, total: 0 };
      const matched = [];
      for (let i = 0; i < _CHANNELS.length; i++) {
        const ch = _CHANNELS[i];
        const grp = _GROUPS[ch[0]] || "默认分组";
        if (ch[1].toLowerCase().includes(q) || grp.toLowerCase().includes(q)) matched.push(i);
      }
      return {
        layout: "list",
        items: matched.slice(0, 50).map(toFeedItem),
        hasMore: matched.length > 50,
        total: matched.length
      };
    },
    async resolveMedia(ctx, settings) {
      const idx = Number(String(ctx.mediaId || "").replace("ch_", ""));
      const ch = (isFinite(idx) && idx >= 0 && idx < _CHANNELS.length) ? _CHANNELS[idx] : _CHANNELS[0];
      if (!ch) throw new Error("未找到对应直播频道");
      const grp = _GROUPS[ch[0]] || "直播频道";
      const headers = {};
      const ua = String(settings && settings.userAgent || "").trim();
      if (ua) headers["User-Agent"] = ua;
      return {
        title: ch[1],
        subtitle: grp + " · " + ch[3].length + " 条线路",
        coverUrl: ch[2] || undefined,
        isLive: true,
        streams: ch[3].map((s, i) => {
          const url = Array.isArray(s) ? s[0] : s;
          const tag = Array.isArray(s) ? (s[1] || "") : "";
          return {
            id: "line_" + (i + 1),
            title: tag ? ("线路 " + (i + 1) + " · " + tag) : ("线路 " + (i + 1)),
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
function toFeedItem(idx) {
  const ch = _CHANNELS[idx];
  const grp = _GROUPS[ch[0]] || "默认分组";
  return {
    id: "ch_" + idx,
    mediaId: "ch_" + idx,
    title: ch[1],
    subtitle: grp + " · " + ch[3].length + " 条线路",
    coverUrl: ch[2] || undefined,
    badge: grp,
    mediaKind: "live",
    playable: true,
    isLive: true
  };
}
    """.trimIndent()

    private fun readBoundedUtf8(input: java.io.InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read < 0) break
            total += read
            require(total <= maxBytes) { "直播源文件超过 ${maxBytes / (1024 * 1024)} MiB 安全上限" }
            out.write(buf, 0, read)
        }
        return out.toString("UTF-8")
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    private class MutableChannelAccumulator(
        val id: String,
        val name: String,
        val group: String,
        var logo: String,
    ) {
        val seenUrls = HashSet<String>()
        val streams = ArrayList<ParsedIptvStream>()
    }
}
