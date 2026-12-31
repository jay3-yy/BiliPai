/// <reference path="../types/bpx-env.d.ts" />

/**
 * YouTube 外部视频源（BPX v2 四槽完整实现）
 *
 * 能力与路径：
 * 1. 默认零配置直连 YouTube InnerTube API（支持 ANDROID_VR -> IOS 双客户端自动兜底）；
 * 2. 可选在插件设置填写自定义公网 HTTPS 后端（兼容 Invidious / Piped API）；
 * 3. 完整支持 channel.feed（分类 + 分页）、search.source、media.detail（简介 + 相关推荐）、
 *    media.resolve（多画质音画分离、HLS 直播、WebVTT 字幕、简介章节与链接过期时间）。
 */

var YT_WEB_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36";

var YT_PLAYER_CLIENTS = [
  {
    id: "ANDROID_VR",
    ua: "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
    buildClient: function (hl, gl, visitorData) {
      return {
        clientName: "ANDROID_VR",
        clientVersion: "1.65.10",
        deviceMake: "Oculus",
        deviceModel: "Quest 3",
        osName: "Android",
        osVersion: "12L",
        androidSdkVersion: 32,
        visitorData: visitorData || undefined,
        hl: hl,
        gl: gl
      };
    }
  },
  {
    id: "IOS",
    ua: "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
    buildClient: function (hl, gl, visitorData) {
      return {
        clientName: "IOS",
        clientVersion: "20.10.4",
        deviceMake: "Apple",
        deviceModel: "iPhone16,2",
        osName: "iPhone",
        osVersion: "18.3.2.22D82",
        visitorData: visitorData || undefined,
        hl: hl,
        gl: gl
      };
    }
  }
];

var YT_FEED_CATEGORIES = [
  { id: "popular", title: "热门推荐", query: "trending videos", params: "EgIQAQ%3D%3D" },
  { id: "tech", title: "科技数码", query: "tech review", params: "EgIIAw%3D%3D" },
  { id: "gaming", title: "游戏", query: "gaming highlights", params: "EgIIAw%3D%3D" },
  { id: "music", title: "音乐", query: "official music video", params: "EgIIAw%3D%3D" },
  { id: "anime", title: "动画 ACG", query: "anime trailer pv", params: "EgIIAw%3D%3D" },
  { id: "live", title: "正在直播", query: "live", params: "EgJAAQ%3D%3D" }
];

function getSettingStr(settings, key, fallback) {
  if (!settings || settings[key] === undefined || settings[key] === null) return fallback;
  var val = String(settings[key]).trim();
  return val.length > 0 ? val : fallback;
}

function getApiBase(settings) {
  var raw = getSettingStr(settings, "apiBase", "");
  if (!raw) return "";
  return raw.replace(/\/+$/, "");
}

function getLocale(settings) {
  return {
    hl: getSettingStr(settings, "language", "zh-CN"),
    gl: getSettingStr(settings, "region", "US")
  };
}

function buildWebContext(settings, visitorData) {
  var loc = getLocale(settings);
  return {
    client: {
      clientName: "WEB",
      clientVersion: "2.20250401.00.00",
      hl: loc.hl,
      gl: loc.gl,
      visitorData: visitorData || undefined
    }
  };
}

function safeJsonParse(text) {
  if (!text || typeof text !== "string") return null;
  try {
    return JSON.parse(text);
  } catch (e) {
    return null;
  }
}

function readRunsText(node) {
  if (!node) return "";
  if (typeof node === "string") return node;
  if (typeof node.simpleText === "string") return node.simpleText;
  if (Array.isArray(node.runs)) {
    var parts = [];
    for (var i = 0; i < node.runs.length; i++) {
      if (node.runs[i] && typeof node.runs[i].text === "string") {
        parts.push(node.runs[i].text);
      }
    }
    return parts.join("");
  }
  if (typeof node.content === "string") return node.content;
  return "";
}

function parseDurationText(text) {
  if (!text || typeof text !== "string") return undefined;
  var cleaned = text.trim();
  if (!/^\d+(:\d{1,2}){1,2}$/.test(cleaned)) return undefined;
  var parts = cleaned.split(":");
  var total = 0;
  for (var i = 0; i < parts.length; i++) {
    total = total * 60 + parseInt(parts[i], 10);
  }
  return total > 0 ? total : undefined;
}

function ytThumb(videoId, quality) {
  if (!videoId) return undefined;
  return "https://i.ytimg.com/vi/" + videoId + "/" + (quality || "hqdefault") + ".jpg";
}

function pickThumbnail(thumbnails, videoId) {
  if (Array.isArray(thumbnails) && thumbnails.length > 0) {
    var last = thumbnails[thumbnails.length - 1];
    if (last && typeof last.url === "string" && last.url.indexOf("https://") === 0) {
      return last.url;
    }
  }
  return ytThumb(videoId, "hqdefault");
}

function extractVideoId(raw) {
  var s = String(raw || "").trim();
  if (!s) return "";
  if (/^[A-Za-z0-9_-]{11}$/.test(s)) return s;
  var m1 = s.match(/[?&]v=([A-Za-z0-9_-]{11})/);
  if (m1) return m1[1];
  var m2 = s.match(/(?:youtu\.be\/|\/shorts\/|\/live\/|\/embed\/)([A-Za-z0-9_-]{11})/);
  if (m2) return m2[1];
  return s;
}

function isLiveBadgeRenderer(badges) {
  if (!Array.isArray(badges)) return false;
  for (var i = 0; i < badges.length; i++) {
    var b = badges[i] && badges[i].metadataBadgeRenderer;
    if (!b) continue;
    var style = String(b.style || "");
    var label = String(b.label || "").toUpperCase();
    if (style.indexOf("LIVE") !== -1 || label === "LIVE" || label === "直播") return true;
  }
  return false;
}

function mapVideoRendererToFeedItem(v) {
  if (!v || !v.videoId) return null;
  var videoId = String(v.videoId).trim();
  if (!videoId) return null;
  var title = readRunsText(v.title).trim();
  if (!title) return null;
  var author =
    readRunsText(v.ownerText).trim() ||
    readRunsText(v.longBylineText).trim() ||
    readRunsText(v.shortBylineText).trim();
  var lengthText = readRunsText(v.lengthText).trim();
  var durationSec = parseDurationText(lengthText);
  var isLive = !durationSec && (isLiveBadgeRenderer(v.badges) || lengthText.toUpperCase() === "LIVE");
  var viewText = readRunsText(v.shortViewCountText).trim() || readRunsText(v.viewCountText).trim();
  var published = readRunsText(v.publishedTimeText).trim();
  var subParts = [];
  if (viewText) subParts.push(viewText);
  if (published) subParts.push(published);

  return {
    id: videoId,
    mediaId: videoId,
    detailId: videoId,
    title: title,
    subtitle: subParts.join(" · ") || undefined,
    authorName: author || undefined,
    coverUrl: pickThumbnail(v.thumbnail && v.thumbnail.thumbnails, videoId),
    durationSec: durationSec,
    badge: isLive ? "LIVE" : undefined,
    badgeTone: isLive ? "live" : "default",
    publishedAt: published || undefined,
    mediaKind: isLive ? "live" : "vod",
    playable: true,
    isLive: isLive,
    aspectRatio: "16:9",
    openUri: "https://www.youtube.com/watch?v=" + videoId,
    meta: {
      videoId: videoId,
      source: "youtube"
    }
  };
}

function mapLockupViewModelToFeedItem(lockup) {
  if (!lockup || !lockup.contentId) return null;
  var videoId = String(lockup.contentId).trim();
  if (!/^[A-Za-z0-9_-]{11}$/.test(videoId)) return null;
  var metaModel = lockup.metadata && lockup.metadata.lockupMetadataViewModel;
  var title = readRunsText(metaModel && metaModel.title).trim();
  if (!title) return null;

  var rows =
    (metaModel &&
      metaModel.metadata &&
      metaModel.metadata.contentMetadataViewModel &&
      metaModel.metadata.contentMetadataViewModel.metadataRows) ||
    [];
  var author = "";
  var subParts = [];
  for (var i = 0; i < rows.length; i++) {
    var parts = (rows[i] && rows[i].metadataParts) || [];
    for (var j = 0; j < parts.length; j++) {
      var txt = readRunsText(parts[j] && parts[j].text).trim();
      if (!txt) continue;
      if (!author && i === 0 && j === 0) author = txt;
      else subParts.push(txt);
    }
  }

  return {
    id: videoId,
    mediaId: videoId,
    detailId: videoId,
    title: title,
    subtitle: subParts.join(" · ") || undefined,
    authorName: author || undefined,
    coverUrl: ytThumb(videoId, "hqdefault"),
    mediaKind: "vod",
    playable: true,
    aspectRatio: "16:9",
    openUri: "https://www.youtube.com/watch?v=" + videoId,
    meta: {
      videoId: videoId,
      source: "youtube"
    }
  };
}

function extractContinuationToken(contents) {
  if (!Array.isArray(contents)) return undefined;
  for (var i = 0; i < contents.length; i++) {
    var item = contents[i];
    var token =
      item &&
      item.continuationItemRenderer &&
      item.continuationItemRenderer.continuationEndpoint &&
      item.continuationItemRenderer.continuationEndpoint.continuationCommand &&
      item.continuationItemRenderer.continuationEndpoint.continuationCommand.token;
    if (token) return String(token);
  }
  return undefined;
}

function collectSearchVideosAndCursor(data) {
  var items = [];
  var seen = {};
  var nextCursor;

  function pushItem(mapped) {
    if (!mapped || !mapped.id || seen[mapped.id]) return;
    seen[mapped.id] = true;
    items.push(mapped);
  }

  var sections =
    (data &&
      data.contents &&
      data.contents.twoColumnSearchResultsRenderer &&
      data.contents.twoColumnSearchResultsRenderer.primaryContents &&
      data.contents.twoColumnSearchResultsRenderer.primaryContents.sectionListRenderer &&
      data.contents.twoColumnSearchResultsRenderer.primaryContents.sectionListRenderer.contents) ||
    [];

  if (sections.length > 0) {
    nextCursor = extractContinuationToken(sections);
    for (var s = 0; s < sections.length; s++) {
      var list = (sections[s] && sections[s].itemSectionRenderer && sections[s].itemSectionRenderer.contents) || [];
      for (var i = 0; i < list.length; i++) {
        if (list[i] && list[i].videoRenderer) {
          pushItem(mapVideoRendererToFeedItem(list[i].videoRenderer));
        }
      }
    }
  }

  var commands = (data && data.onResponseReceivedCommands) || [];
  for (var c = 0; c < commands.length; c++) {
    var contItems =
      (commands[c] &&
        commands[c].appendContinuationItemsAction &&
        commands[c].appendContinuationItemsAction.continuationItems) ||
      [];
    if (contItems.length > 0) {
      nextCursor = extractContinuationToken(contItems) || nextCursor;
      for (var k = 0; k < contItems.length; k++) {
        var secList =
          (contItems[k] && contItems[k].itemSectionRenderer && contItems[k].itemSectionRenderer.contents) || [];
        for (var m = 0; m < secList.length; m++) {
          if (secList[m] && secList[m].videoRenderer) {
            pushItem(mapVideoRendererToFeedItem(secList[m].videoRenderer));
          }
        }
      }
    }
  }

  return { items: items, nextCursor: nextCursor };
}

async function ytPost(endpoint, payload, extraHeaders) {
  var headers = {
    "Content-Type": "application/json",
    "User-Agent": (extraHeaders && extraHeaders["User-Agent"]) || YT_WEB_UA
  };
  if (extraHeaders) {
    var keys = Object.keys(extraHeaders);
    for (var i = 0; i < keys.length; i++) {
      headers[keys[i]] = extraHeaders[keys[i]];
    }
  }
  var res = await BiliPai.http.post(
    "https://www.youtube.com/youtubei/v1/" + endpoint + "?prettyPrint=false",
    JSON.stringify(payload),
    headers
  );
  if (!res.ok) {
    throw new Error("YouTube " + endpoint + " 请求失败（HTTP " + res.status + "）");
  }
  var parsed = safeJsonParse(res.body);
  if (!parsed) {
    throw new Error("YouTube " + endpoint + " 返回了无法解析的 JSON");
  }
  return parsed;
}

async function fetchVisitorData(settings) {
  try {
    var data = await ytPost("browse", {
      context: buildWebContext(settings),
      browseId: "FEwhat_to_watch"
    });
    return (data && data.responseContext && data.responseContext.visitorData) || "";
  } catch (e) {
    BiliPai.log("WARN", "获取 YouTube visitorData 失败，将无 visitorData 继续: " + String(e && e.message ? e.message : e));
    return "";
  }
}

async function fetchInnerTubePlayer(videoId, settings) {
  var loc = getLocale(settings);
  var visitorData = await fetchVisitorData(settings);
  var lastReason = "";

  for (var i = 0; i < YT_PLAYER_CLIENTS.length; i++) {
    var profile = YT_PLAYER_CLIENTS[i];
    try {
      var headers = { "User-Agent": profile.ua };
      if (visitorData) headers["X-Goog-Visitor-Id"] = visitorData;
      var data = await ytPost(
        "player",
        {
          videoId: videoId,
          contentCheckOk: true,
          racyCheckOk: true,
          context: {
            client: profile.buildClient(loc.hl, loc.gl, visitorData)
          }
        },
        headers
      );
      var status = data && data.playabilityStatus && data.playabilityStatus.status;
      var streaming = data && data.streamingData;
      var hasStreams =
        streaming &&
        (streaming.hlsManifestUrl ||
          (Array.isArray(streaming.adaptiveFormats) && streaming.adaptiveFormats.length > 0) ||
          (Array.isArray(streaming.formats) && streaming.formats.length > 0));
      if (status === "OK" && hasStreams) {
        return { data: data, ua: profile.ua, clientId: profile.id };
      }
      lastReason =
        profile.id +
        ":" +
        String(status || "UNKNOWN") +
        (data && data.playabilityStatus && data.playabilityStatus.reason
          ? " (" + data.playabilityStatus.reason + ")"
          : "");
    } catch (e) {
      lastReason = profile.id + ":" + String(e && e.message ? e.message : e);
    }
  }
  throw new Error("YouTube 播放流解析失败: " + (lastReason || "未返回可用播放源"));
}

function parseQualityHeight(format) {
  if (typeof format.height === "number" && format.height > 0) return format.height;
  var label = String(format.qualityLabel || "");
  var m = label.match(/(\d{3,4})p/i);
  return m ? parseInt(m[1], 10) : 0;
}

function extractBaseMime(rawMime) {
  if (!rawMime || typeof rawMime !== "string") return "";
  return rawMime.split(";")[0].trim().toLowerCase();
}

function extractCodecTag(rawMime) {
  var s = String(rawMime || "").toLowerCase();
  if (s.indexOf("avc1") !== -1) return "avc";
  if (s.indexOf("vp9") !== -1 || s.indexOf("vp09") !== -1) return "vp9";
  if (s.indexOf("av01") !== -1) return "av1";
  return "other";
}

function toVttSubtitleUrl(baseUrl) {
  var raw = String(baseUrl || "").trim();
  if (!raw) return "";
  if (/([?&])fmt=[^&]*/i.test(raw)) {
    return raw.replace(/([?&])fmt=[^&]*/i, "$1fmt=vtt");
  }
  return raw + (raw.indexOf("?") !== -1 ? "&fmt=vtt" : "?fmt=vtt");
}

function parseDescriptionChapters(description, totalDurationSec) {
  if (!description || typeof description !== "string") return [];
  var lines = description.split(/\r?\n/);
  var rawChapters = [];
  for (var i = 0; i < lines.length; i++) {
    var line = lines[i].trim();
    if (!line) continue;
    var m = line.match(/^(\d{1,2}:\d{2}(?::\d{2})?)\s+(.+)$/);
    if (!m) continue;
    var sec = parseDurationText(m[1]);
    var label = m[2].replace(/^[-–—|•·:\s]+/, "").trim();
    if (sec === undefined && m[1] === "0:00") sec = 0;
    if (sec === undefined && m[1] === "00:00") sec = 0;
    if (sec === undefined || !label) continue;
    rawChapters.push({ startSec: sec, label: label.slice(0, 60) });
  }
  if (rawChapters.length < 2) return [];
  rawChapters.sort(function (a, b) {
    return a.startSec - b.startSec;
  });
  var chapters = [];
  for (var j = 0; j < rawChapters.length; j++) {
    var cur = rawChapters[j];
    var next = rawChapters[j + 1];
    var endSec = next ? next.startSec : totalDurationSec > cur.startSec ? totalDurationSec : undefined;
    chapters.push({
      startSec: cur.startSec,
      endSec: endSec,
      label: cur.label
    });
  }
  return chapters.slice(0, 48);
}

function buildStreamsFromPlayer(playerData, ua, settings) {
  var streaming = (playerData && playerData.streamingData) || {};
  var details = (playerData && playerData.videoDetails) || {};
  var isLive = Boolean(details.isLiveContent && !parseInt(details.lengthSeconds || "0", 10));
  var expiresIn = parseInt(streaming.expiresInSeconds || "0", 10);
  var expiresAtMs = expiresIn > 120 ? Date.now() + (expiresIn - 60) * 1000 : undefined;
  var streamHeaders = ua ? { "User-Agent": ua } : undefined;

  var streams = [];
  if (streaming.hlsManifestUrl) {
    streams.push({
      id: "hls_master",
      title: isLive ? "HLS 直播流" : "HLS 自适应",
      url: streaming.hlsManifestUrl,
      mimeType: "application/x-mpegURL",
      quality: isLive ? "LIVE" : "AUTO",
      headers: streamHeaders,
      isLive: isLive,
      expiresAtMs: expiresAtMs
    });
  }

  var adaptive = Array.isArray(streaming.adaptiveFormats) ? streaming.adaptiveFormats : [];
  var mp4Audios = [];
  var webmAudios = [];
  for (var a = 0; a < adaptive.length; a++) {
    var af = adaptive[a];
    if (!af || !af.url) continue;
    var aMime = extractBaseMime(af.mimeType);
    if (aMime.indexOf("audio/mp4") === 0) mp4Audios.push(af);
    else if (aMime.indexOf("audio/webm") === 0) webmAudios.push(af);
  }
  mp4Audios.sort(function (x, y) {
    return (y.bitrate || 0) - (x.bitrate || 0);
  });
  webmAudios.sort(function (x, y) {
    return (y.bitrate || 0) - (x.bitrate || 0);
  });
  var bestMp4Audio = mp4Audios[0] ? mp4Audios[0].url : undefined;
  var bestWebmAudio = webmAudios[0] ? webmAudios[0].url : undefined;
  var fallbackAudio = bestMp4Audio || bestWebmAudio;

  var maxHeight = parseInt(getSettingStr(settings, "maxQuality", "1080"), 10) || 1080;
  var preferCodec = getSettingStr(settings, "preferCodec", "avc");

  var videoCandidates = [];
  for (var v = 0; v < adaptive.length; v++) {
    var vf = adaptive[v];
    if (!vf || !vf.url) continue;
    var vMime = extractBaseMime(vf.mimeType);
    if (vMime.indexOf("video/") !== 0) continue;
    var height = parseQualityHeight(vf);
    if (height <= 0 || height > maxHeight) continue;
    var codec = extractCodecTag(vf.mimeType);
    if (preferCodec === "avc" && codec !== "avc" && height <= 1080) {
      // Keep non-avc as fallback candidate with lower priority score.
    }
    videoCandidates.push({
      format: vf,
      height: height,
      fps: vf.fps || 30,
      mime: vMime,
      codec: codec,
      bitrate: vf.bitrate || 0
    });
  }

  videoCandidates.sort(function (x, y) {
    if (y.height !== x.height) return y.height - x.height;
    var xPref = x.codec === preferCodec ? 1 : 0;
    var yPref = y.codec === preferCodec ? 1 : 0;
    if (yPref !== xPref) return yPref - xPref;
    if (y.fps !== x.fps) return y.fps - x.fps;
    return y.bitrate - x.bitrate;
  });

  var seenQualities = {};
  for (var c = 0; c < videoCandidates.length; c++) {
    var cand = videoCandidates[c];
    var qKey = cand.height + "p" + (cand.fps > 30 ? cand.fps : "");
    if (seenQualities[qKey]) continue;
    var audioUrl = cand.mime === "video/mp4" ? bestMp4Audio || fallbackAudio : bestWebmAudio || fallbackAudio;
    if (!audioUrl) continue;
    seenQualities[qKey] = true;
    var qualityLabel = cand.height + "P" + (cand.fps > 30 ? " " + cand.fps + "fps" : "");
    streams.push({
      id: "adaptive_" + cand.format.itag,
      title: qualityLabel + " (" + cand.codec.toUpperCase() + ")",
      url: cand.format.url,
      audioUrl: audioUrl,
      mimeType: cand.mime,
      quality: qualityLabel,
      headers: streamHeaders,
      isLive: false,
      expiresAtMs: expiresAtMs
    });
    if (streams.length >= 10) break;
  }

  var muxed = Array.isArray(streaming.formats) ? streaming.formats : [];
  for (var m = 0; m < muxed.length; m++) {
    var mf = muxed[m];
    if (!mf || !mf.url) continue;
    var mHeight = parseQualityHeight(mf);
    var mLabel = mHeight > 0 ? mHeight + "P 兼容合流" : "兼容合流";
    streams.push({
      id: "muxed_" + mf.itag,
      title: mLabel,
      url: mf.url,
      mimeType: extractBaseMime(mf.mimeType) || "video/mp4",
      quality: mHeight > 0 ? mHeight + "P" : "SD",
      headers: streamHeaders,
      isLive: isLive,
      expiresAtMs: expiresAtMs
    });
  }

  return { streams: streams, isLive: isLive };
}

function buildSubtitlesFromPlayer(playerData) {
  var tracks =
    (playerData &&
      playerData.captions &&
      playerData.captions.playerCaptionsTracklistRenderer &&
      playerData.captions.playerCaptionsTracklistRenderer.captionTracks) ||
    [];
  var result = [];
  var hasDefault = false;
  for (var i = 0; i < tracks.length && result.length < 16; i++) {
    var t = tracks[i];
    if (!t || !t.baseUrl) continue;
    var url = toVttSubtitleUrl(t.baseUrl);
    if (!url || url.indexOf("https://") !== 0) continue;
    var lang = String(t.languageCode || "").trim();
    var label = readRunsText(t.name).trim() || lang || "字幕 " + (i + 1);
    var isZh = lang.indexOf("zh") === 0;
    var isDefault = !hasDefault && isZh;
    if (isDefault) hasDefault = true;
    result.push({
      id: String(t.vssId || "sub_" + i),
      label: label,
      language: lang || undefined,
      url: url,
      mimeType: "text/vtt",
      isDefault: isDefault
    });
  }
  return result;
}

// ==================== Optional Custom Invidious / Piped Backend ====================

async function fetchJsonGet(url) {
  var res = await BiliPai.http.get(url, { "User-Agent": YT_WEB_UA, Accept: "application/json" });
  if (!res.ok) throw new Error("自定义后端请求失败（HTTP " + res.status + "）");
  var parsed = safeJsonParse(res.body);
  if (!parsed) throw new Error("自定义后端返回了无效 JSON");
  return parsed;
}

function mapCustomApiItem(raw) {
  var videoId = extractVideoId(raw.videoId || raw.url || raw.id);
  if (!videoId || !raw.title) return null;
  var durationSec =
    typeof raw.lengthSeconds === "number"
      ? raw.lengthSeconds
      : typeof raw.duration === "number" && raw.duration > 0
      ? raw.duration
      : undefined;
  var isLive = Boolean(raw.liveNow || raw.isLive || raw.duration === -1);
  return {
    id: videoId,
    mediaId: videoId,
    detailId: videoId,
    title: String(raw.title),
    subtitle: raw.publishedText || raw.uploadedDate || undefined,
    authorName: raw.author || raw.uploaderName || undefined,
    coverUrl: ytThumb(videoId, "hqdefault"),
    durationSec: durationSec,
    badge: isLive ? "LIVE" : undefined,
    badgeTone: isLive ? "live" : "default",
    mediaKind: isLive ? "live" : "vod",
    playable: true,
    isLive: isLive,
    aspectRatio: "16:9",
    openUri: "https://www.youtube.com/watch?v=" + videoId,
    meta: { videoId: videoId, source: "youtube_custom_api" }
  };
}

async function customApiFeed(apiBase, settings) {
  var loc = getLocale(settings);
  try {
    var list = await fetchJsonGet(apiBase + "/api/v1/trending?region=" + encodeURIComponent(loc.gl));
    if (Array.isArray(list)) {
      return {
        layout: "list",
        items: list.map(mapCustomApiItem).filter(Boolean).slice(0, 30),
        hasMore: false
      };
    }
  } catch (e) {
    // Fallback to Piped endpoint format
  }
  var piped = await fetchJsonGet(apiBase + "/trending?region=" + encodeURIComponent(loc.gl));
  return {
    layout: "list",
    items: (Array.isArray(piped) ? piped : []).map(mapCustomApiItem).filter(Boolean).slice(0, 30),
    hasMore: false
  };
}

async function customApiSearch(apiBase, query, page) {
  try {
    var inv = await fetchJsonGet(
      apiBase + "/api/v1/search?q=" + encodeURIComponent(query) + "&type=video&page=" + page
    );
    if (Array.isArray(inv)) {
      var mapped = inv.map(mapCustomApiItem).filter(Boolean);
      return { layout: "list", items: mapped, hasMore: mapped.length >= 15 };
    }
  } catch (e) {
    // Fallback to Piped search
  }
  var piped = await fetchJsonGet(apiBase + "/search?q=" + encodeURIComponent(query) + "&filter=videos");
  var list = Array.isArray(piped && piped.items) ? piped.items : [];
  return { layout: "list", items: list.map(mapCustomApiItem).filter(Boolean), hasMore: false };
}

async function customApiResolve(apiBase, videoId, settings) {
  var maxHeight = parseInt(getSettingStr(settings, "maxQuality", "1080"), 10) || 1080;
  try {
    var inv = await fetchJsonGet(apiBase + "/api/v1/videos/" + encodeURIComponent(videoId));
    if (inv && (inv.adaptiveFormats || inv.formatStreams || inv.hlsUrl)) {
      var streams = [];
      if (inv.hlsUrl) {
        streams.push({
          id: "inv_hls",
          title: inv.liveNow ? "HLS 直播流" : "HLS",
          url: inv.hlsUrl,
          mimeType: "application/x-mpegURL",
          quality: inv.liveNow ? "LIVE" : "AUTO",
          isLive: Boolean(inv.liveNow)
        });
      }
      var invAdaptive = Array.isArray(inv.adaptiveFormats) ? inv.adaptiveFormats : [];
      var bestAudio = invAdaptive
        .filter(function (f) {
          return f && f.url && String(f.type || "").indexOf("audio/") === 0;
        })
        .sort(function (a, b) {
          return (parseInt(b.bitrate || "0", 10) || 0) - (parseInt(a.bitrate || "0", 10) || 0);
        })[0];
      if (bestAudio) {
        var seen = {};
        var invVids = invAdaptive
          .filter(function (f) {
            if (!f || !f.url || String(f.type || "").indexOf("video/") !== 0) return false;
            var h = parseQualityHeight(f);
            return h > 0 && h <= maxHeight;
          })
          .sort(function (a, b) {
            return parseQualityHeight(b) - parseQualityHeight(a);
          });
        for (var i = 0; i < invVids.length && streams.length < 8; i++) {
          var h = parseQualityHeight(invVids[i]);
          if (seen[h]) continue;
          seen[h] = true;
          streams.push({
            id: "inv_" + h,
            title: h + "P",
            url: invVids[i].url,
            audioUrl: bestAudio.url,
            mimeType: extractBaseMime(invVids[i].type) || "video/mp4",
            quality: h + "P"
          });
        }
      }
      var invMuxed = Array.isArray(inv.formatStreams) ? inv.formatStreams : [];
      for (var j = 0; j < invMuxed.length; j++) {
        if (!invMuxed[j] || !invMuxed[j].url) continue;
        streams.push({
          id: "inv_mux_" + j,
          title: (invMuxed[j].qualityLabel || "兼容") + " 合流",
          url: invMuxed[j].url,
          mimeType: extractBaseMime(invMuxed[j].type) || "video/mp4",
          quality: invMuxed[j].qualityLabel || "SD"
        });
      }
      if (streams.length > 0) {
        return {
          title: inv.title || videoId,
          subtitle: inv.author || undefined,
          coverUrl: ytThumb(videoId, "hqdefault"),
          isLive: Boolean(inv.liveNow),
          streams: streams
        };
      }
    }
  } catch (e) {
    // Fallback to Piped streams API
  }
  var piped = await fetchJsonGet(apiBase + "/streams/" + encodeURIComponent(videoId));
  var pStreams = [];
  if (piped.hls) {
    pStreams.push({
      id: "piped_hls",
      title: piped.livestream ? "HLS 直播流" : "HLS",
      url: piped.hls,
      mimeType: "application/x-mpegURL",
      quality: piped.livestream ? "LIVE" : "AUTO",
      isLive: Boolean(piped.livestream)
    });
  }
  var pAud = (Array.isArray(piped.audioStreams) ? piped.audioStreams : [])
    .filter(function (s) {
      return s && s.url;
    })
    .sort(function (a, b) {
      return (b.bitrate || 0) - (a.bitrate || 0);
    })[0];
  var pVids = (Array.isArray(piped.videoStreams) ? piped.videoStreams : [])
    .filter(function (s) {
      return s && s.url && (!s.height || s.height <= maxHeight);
    })
    .sort(function (a, b) {
      return (b.height || 0) - (a.height || 0);
    });
  for (var k = 0; k < pVids.length && pStreams.length < 8; k++) {
    var pv = pVids[k];
    if (pv.videoOnly && !pAud) continue;
    pStreams.push({
      id: "piped_" + k,
      title: pv.quality || (pv.height ? pv.height + "P" : "视频流"),
      url: pv.url,
      audioUrl: pv.videoOnly && pAud ? pAud.url : undefined,
      mimeType: pv.mimeType || "video/mp4",
      quality: pv.quality || undefined
    });
  }
  if (pStreams.length === 0) throw new Error("自定义后端未返回可用视频流");
  return {
    title: piped.title || videoId,
    subtitle: piped.uploader || undefined,
    coverUrl: ytThumb(videoId, "hqdefault"),
    isLive: Boolean(piped.livestream),
    streams: pStreams
  };
}

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "community.bilipai.youtube",
    name: "YouTube 外部视频源",
    version: "1.0.0",
    description:
      "支持 YouTube 分类频道、站内搜索、视频详情与多画质音画分离播放（默认直连 InnerTube，可选 Invidious / Piped 后端）。",
    license: "MIT",
    licenseNote: "BiliPai BPX v2 YouTube 外部视频源扩展",
    author: {
      name: "BiliPai",
      github: "jay3-yy"
    },
    mounts: [
      { slot: "channel.feed", id: "youtube_feed", title: "YouTube", entry: "loadChannelFeed" },
      { slot: "search.source", id: "youtube_search", title: "YouTube", entry: "search" },
      { slot: "media.detail", id: "youtube_detail", title: "YouTube 详情", entry: "loadMediaDetail" },
      { slot: "media.resolve", id: "youtube_resolve", title: "YouTube 播放解析", entry: "resolveMedia" }
    ],
    permissions: {
      externalPlayback: true,
      openExternalLink: true,
      userDomains: true,
      networkDomains: ["www.youtube.com", "i.ytimg.com"]
    },
    settings: [
      {
        key: "apiBase",
        type: "url",
        title: "自定义 Invidious / Piped 后端（可选）",
        description: "留空时直接请求 YouTube InnerTube；填写公网 HTTPS 实例地址后改走该后端。",
        placeholder: "https://invidious.example.com"
      },
      {
        key: "maxQuality",
        type: "select",
        title: "最高画质上限",
        default: "1080",
        options: [
          { label: "4K (2160P)", value: "2160" },
          { label: "2K (1440P)", value: "1440" },
          { label: "1080P（推荐）", value: "1080" },
          { label: "720P", value: "720" },
          { label: "480P", value: "480" }
        ]
      },
      {
        key: "preferCodec",
        type: "select",
        title: "优先视频编码",
        default: "avc",
        options: [
          { label: "H.264 / AVC（兼容性最好）", value: "avc" },
          { label: "VP9", value: "vp9" },
          { label: "AV1", value: "av1" }
        ]
      },
      {
        key: "region",
        type: "select",
        title: "内容地区",
        default: "US",
        options: [
          { label: "美国 (US)", value: "US" },
          { label: "日本 (JP)", value: "JP" },
          { label: "台湾 (TW)", value: "TW" },
          { label: "香港 (HK)", value: "HK" },
          { label: "英国 (GB)", value: "GB" }
        ]
      },
      {
        key: "language",
        type: "select",
        title: "界面与字幕偏好语言",
        default: "zh-CN",
        options: [
          { label: "简体中文 (zh-CN)", value: "zh-CN" },
          { label: "繁體中文 (zh-TW)", value: "zh-TW" },
          { label: "English (en)", value: "en" },
          { label: "日本語 (ja)", value: "ja" }
        ]
      }
    ]
  },

  handlers: {
    async loadChannelFeed(ctx, settings) {
      var apiBase = getApiBase(settings);
      if (apiBase) {
        return await customApiFeed(apiBase, settings);
      }

      var filterId = String((ctx && ctx.filter) || "popular");
      var cat = YT_FEED_CATEGORIES[0];
      for (var i = 0; i < YT_FEED_CATEGORIES.length; i++) {
        if (YT_FEED_CATEGORIES[i].id === filterId) {
          cat = YT_FEED_CATEGORIES[i];
          break;
        }
      }

      var payload = { context: buildWebContext(settings) };
      if (ctx && ctx.cursor) {
        payload.continuation = String(ctx.cursor);
      } else {
        payload.query = cat.query;
        if (cat.params) payload.params = cat.params;
      }

      var data = await ytPost("search", payload);
      var parsed = collectSearchVideosAndCursor(data);
      return {
        layout: "list",
        categories: YT_FEED_CATEGORIES.map(function (c) {
          return { id: c.id, title: c.title };
        }),
        items: parsed.items,
        hasMore: Boolean(parsed.nextCursor),
        nextCursor: parsed.nextCursor,
        emptyHint: "未获取到 YouTube 视频，请检查网络连通性或尝试切换分类"
      };
    },

    async search(ctx, settings) {
      var query = String((ctx && ctx.query) || "").trim();
      if (!query) return { layout: "list", items: [], hasMore: false, total: 0 };

      var apiBase = getApiBase(settings);
      if (apiBase) {
        return await customApiSearch(apiBase, query, (ctx && ctx.page) || 1);
      }

      var data = await ytPost("search", {
        context: buildWebContext(settings),
        query: query
      });
      var parsed = collectSearchVideosAndCursor(data);
      return {
        layout: "list",
        items: parsed.items,
        hasMore: Boolean(parsed.nextCursor),
        total: parsed.items.length
      };
    },

    async loadMediaDetail(ctx, settings) {
      var videoId = extractVideoId(
        (ctx && (ctx.detailId || ctx.mediaId || (ctx.meta && ctx.meta.videoId))) || ""
      );
      if (!videoId) throw new Error("缺少有效的 YouTube 视频 ID");

      var apiBase = getApiBase(settings);
      if (apiBase) {
        var resolvedCustom = await customApiResolve(apiBase, videoId, settings);
        return {
          id: videoId,
          title: resolvedCustom.title || (ctx && ctx.itemTitle) || videoId,
          subtitle: resolvedCustom.subtitle,
          coverUrl: ytThumb(videoId, "hqdefault"),
          backdropUrl: ytThumb(videoId, "maxresdefault"),
          authorName: resolvedCustom.subtitle,
          mediaKind: resolvedCustom.isLive ? "live" : "vod",
          isLive: resolvedCustom.isLive,
          openUri: "https://www.youtube.com/watch?v=" + videoId,
          groups: [
            {
              id: "main",
              title: "播放",
              episodes: [
                {
                  id: videoId,
                  mediaId: videoId,
                  title: resolvedCustom.title || (ctx && ctx.itemTitle) || "立即播放",
                  isLive: resolvedCustom.isLive,
                  meta: { videoId: videoId }
                }
              ]
            }
          ]
        };
      }

      var nextData = await ytPost("next", {
        context: buildWebContext(settings),
        videoId: videoId
      });

      var primary =
        (nextData &&
          nextData.contents &&
          nextData.contents.twoColumnWatchNextResults &&
          nextData.contents.twoColumnWatchNextResults.results &&
          nextData.contents.twoColumnWatchNextResults.results.results &&
          nextData.contents.twoColumnWatchNextResults.results.results.contents) ||
        [];

      var title = (ctx && ctx.itemTitle) || videoId;
      var viewCountText = "";
      var dateText = "";
      var authorName = "";
      var description = "";

      for (var i = 0; i < primary.length; i++) {
        var block = primary[i];
        if (block && block.videoPrimaryInfoRenderer) {
          var pInfo = block.videoPrimaryInfoRenderer;
          title = readRunsText(pInfo.title).trim() || title;
          viewCountText =
            readRunsText(pInfo.viewCount && pInfo.viewCount.videoViewCountRenderer && pInfo.viewCount.videoViewCountRenderer.viewCount)
              .trim() || viewCountText;
          dateText = readRunsText(pInfo.dateText).trim() || dateText;
        }
        if (block && block.videoSecondaryInfoRenderer) {
          var sInfo = block.videoSecondaryInfoRenderer;
          authorName =
            readRunsText(sInfo.owner && sInfo.owner.videoOwnerRenderer && sInfo.owner.videoOwnerRenderer.title).trim() ||
            authorName;
          description =
            (sInfo.attributedDescription && sInfo.attributedDescription.content) ||
            readRunsText(sInfo.description).trim() ||
            description;
        }
      }

      var secondary =
        (nextData &&
          nextData.contents &&
          nextData.contents.twoColumnWatchNextResults &&
          nextData.contents.twoColumnWatchNextResults.secondaryResults &&
          nextData.contents.twoColumnWatchNextResults.secondaryResults.secondaryResults &&
          nextData.contents.twoColumnWatchNextResults.secondaryResults.secondaryResults.results) ||
        [];
      var related = [];
      for (var r = 0; r < secondary.length && related.length < 16; r++) {
        var sec = secondary[r];
        var mapped = null;
        if (sec && sec.compactVideoRenderer) mapped = mapVideoRendererToFeedItem(sec.compactVideoRenderer);
        else if (sec && sec.lockupViewModel) mapped = mapLockupViewModelToFeedItem(sec.lockupViewModel);
        if (mapped) related.push(mapped);
      }

      var subParts = [];
      if (viewCountText) subParts.push(viewCountText);
      if (dateText) subParts.push(dateText);

      return {
        id: videoId,
        title: title,
        subtitle: subParts.join(" · ") || undefined,
        description: description ? description.slice(0, 2000) : undefined,
        coverUrl: ytThumb(videoId, "hqdefault"),
        backdropUrl: ytThumb(videoId, "hqdefault"),
        authorName: authorName || undefined,
        mediaKind: "vod",
        statusText: subParts.join(" · ") || "YouTube",
        tags: ["YouTube"],
        openUri: "https://www.youtube.com/watch?v=" + videoId,
        groups: [
          {
            id: "main",
            title: "视频源",
            episodes: [
              {
                id: videoId,
                mediaId: videoId,
                title: title,
                subtitle: authorName || undefined,
                coverUrl: ytThumb(videoId, "hqdefault"),
                meta: { videoId: videoId }
              }
            ]
          }
        ],
        related: related,
        meta: { videoId: videoId }
      };
    },

    async resolveMedia(ctx, settings) {
      var videoId = extractVideoId(
        (ctx && (ctx.mediaId || ctx.episodeId || (ctx.meta && ctx.meta.videoId))) || ""
      );
      if (!videoId) throw new Error("缺少有效的 YouTube 视频 ID");

      var apiBase = getApiBase(settings);
      if (apiBase) {
        return await customApiResolve(apiBase, videoId, settings);
      }

      var fetched = await fetchInnerTubePlayer(videoId, settings);
      var playerData = fetched.data;
      var details = (playerData && playerData.videoDetails) || {};
      var built = buildStreamsFromPlayer(playerData, fetched.ua, settings);

      if (built.streams.length === 0) {
        throw new Error("未解析到可播放的 YouTube 音视频流");
      }

      var durationSec = parseInt(details.lengthSeconds || "0", 10) || 0;
      var subtitles = buildSubtitlesFromPlayer(playerData);
      var chapters = parseDescriptionChapters(details.shortDescription || "", durationSec);

      return {
        title: details.title || (ctx && ctx.itemTitle) || videoId,
        subtitle: details.author || undefined,
        coverUrl: ytThumb(videoId, "hqdefault"),
        isLive: built.isLive,
        streams: built.streams,
        subtitles: subtitles.length > 0 ? subtitles : undefined,
        chapters: chapters.length > 0 ? chapters : undefined,
        defaultStreamIndex: 0
      };
    }
  }
};
