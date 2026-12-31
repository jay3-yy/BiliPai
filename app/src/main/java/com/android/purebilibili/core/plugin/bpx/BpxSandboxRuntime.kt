package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.web.PluginSafety
import com.android.purebilibili.core.plugin.web.PluginsPaused
import com.android.purebilibili.core.plugin.web.WebSandboxClient
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.data.repository.OnDemandRequestCache
import com.android.purebilibili.data.repository.recommendationAccountScope
import com.android.purebilibili.data.repository.videoMetadataAccountScope
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/** The host owns grants, cache and lifecycle. Only the private service evaluates scripts. */
object BpxSandboxRuntime {
    internal const val HOME_LENS_TOTAL_BUDGET_MS = 5_000L
    internal const val PLAYER_TRACK_TOTAL_BUDGET_MS = 18_000L
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = BpxSlotResultCache()
    private val revision = java.util.concurrent.atomic.AtomicLong()
    internal val trackRevision: Long get() = revision.get()
    private val requests = OnDemandRequestCache<String, String>(maxEntries = 32, maxAgeMs = 0L)

    internal suspend fun verifySyntax(context: Context, script: String) {
        WebSandboxClient.runBpx(
            context = context, extensionId = "preview", allowedDomains = emptySet(),
            storageDirPath = "", allowStorage = false, slot = "preview", verifyOnly = true,
            script = script, entryFunction = "", arg1Json = "{}", arg2Json = "{}",
            timeoutMs = 5_000L, onEmit = null,
        )
    }

    internal fun clearResults(extensionId: String) = cache.invalidateExtension(extensionId)

    fun invalidateCache(extensionId: String) {
        revision.incrementAndGet()
        cache.invalidateExtension(extensionId)
        requests.invalidateWhere { it.startsWith("$extensionId|") }
    }

    fun clearAllCaches() {
        revision.incrementAndGet()
        cache.clear()
        requests.clearCompleted()
    }

    private fun session(slot: String): String {
        val scope = if (slot == "home.lens") recommendationAccountScope() else videoMetadataAccountScope()
        return "$scope/${TokenManager.accountIdentity.value.generation}/${PluginSafety.generation}"
    }

    private fun current(record: InstalledBpxRecord, slot: String, expected: String) =
        !PluginSafety.paused.value && session(slot) == expected && BpxInstaller.isCurrent(record)

    private fun effectiveDomains(record: InstalledBpxRecord, includeUserSettings: Boolean = true): Set<String> =
        resolveEffectiveAllowedDomains(
            manifest = record.manifest,
            settingValues = if (includeUserSettings) record.settingValues else emptyMap(),
        )

    private fun decodeSheet(record: InstalledBpxRecord, raw: String, allowedDomains: Set<String> = effectiveDomains(record)): BpxSheetDocument =
        json.decodeFromString(BpxSheetDocument.serializer(), raw).also {
            record.manifest.permissions.checkSheet(it, allowedDomains)
        }

    private fun decodeAction(record: InstalledBpxRecord, raw: String, allowedDomains: Set<String> = effectiveDomains(record)): BpxActionMenuResult =
        json.decodeFromString(BpxActionMenuResult.serializer(), raw).also {
            record.manifest.permissions.checkAction(it)
            it.sheet?.let { sheet -> record.manifest.permissions.checkSheet(sheet, allowedDomains) }
        }

    private fun validateOutput(record: InstalledBpxRecord, slot: String, raw: String, allowedDomains: Set<String>) {
        when (slot) {
            "detail.companion" -> decodeSheet(record, raw, allowedDomains)
            "action.menu" -> {
                val action = decodeAction(record, raw, allowedDomains)
                require(!action.copyText.isNullOrBlank() || !action.toast.isNullOrBlank() ||
                    !action.openUri.isNullOrBlank() || !action.sheet?.blocks.isNullOrEmpty()) { "扩展未返回有效操作" }
            }
            "home.lens" -> json.decodeFromString(ListSerializer(BpxLensScoreItem.serializer()), raw)
            "community.craft" -> json.decodeFromString(BpxCommentCraftResult.serializer(), raw)
            "comment.composer" -> json.decodeFromString(BpxComposerTransformResult.serializer(), raw).also { res ->
                require(
                    res.replaceText != null ||
                        res.insertText != null ||
                        !res.toast.isNullOrBlank() ||
                        res.choices.isNotEmpty()
                ) {
                    "扩展未返回有效文本操作、候选结果或提示"
                }
                res.choices.forEach { choice ->
                    require(choice.label.isNotBlank()) { "候选结果缺少 label" }
                    choice.imageUrl?.takeIf { it.isNotBlank() }?.let { img ->
                        BpxNetworkGuard.validateUrl(img, allowedDomains)
                    }
                }
            }
            "player.track" -> json.decodeFromString(BpxPlayerTrackResult.serializer(), raw)
            "channel.feed" -> json.decodeFromString(BpxChannelFeedResult.serializer(), raw).also {
                record.manifest.permissions.checkFeedItems(it.items, allowedDomains)
            }
            "search.source" -> json.decodeFromString(BpxSearchSourceResult.serializer(), raw).also {
                record.manifest.permissions.checkFeedItems(it.items, allowedDomains)
            }
            "media.detail" -> json.decodeFromString(BpxMediaDetailResult.serializer(), raw).also {
                record.manifest.permissions.checkMediaDetail(it, allowedDomains)
            }
            "media.resolve" -> json.decodeFromString(BpxMediaResolveResult.serializer(), raw).also {
                record.manifest.permissions.checkMediaResolve(it, allowedDomains)
            }
            "player.control" -> json.decodeFromString(BpxPlayerControlResult.serializer(), raw).also {
                BpxPlayerControlPolicy.sanitizeAndValidate(record.manifest.permissions, it, durationSec = 0L)
            }
            else -> error("不支持的脚本插槽")
        }
    }

    private suspend fun invoke(
        context: Context, record: InstalledBpxRecord, mount: BpxMount, input: JsonObject,
        dry: Boolean = false, entryOverride: String? = null, emit: ((String) -> Unit)? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        val slot = mount.slot
        val expected = session(slot)
        runCatching {
            if (PluginSafety.isPaused(context)) throw PluginsPaused()
            BpxCompatibility.requireSupported(record.manifest)
            check(record.format == "js" && (record.enabled || dry) && mount in record.manifest.mounts) { "扩展未启用或挂载已变化" }
            check(current(record, slot, expected)) { "扩展状态已变化" }
            if (slot == "action.menu") {
                val target = requireNotNull(BpxActionTarget.resolve(mount.target))
                require(input["target"] == JsonPrimitive(target.wire)) { "动作位置与授权不一致" }
            }
            val args = record.manifest.permissions.filterContext(input).toString()
            val ttl = if (dry) 0L else when (slot) {
                "home.lens", "channel.feed", "media.detail" -> 60_000L
                "search.source" -> 30_000L
                "community.craft" -> 120_000L
                "player.track" -> 300_000L
                else -> 0L
            }
            val result = if (ttl == 0L) {
                execute(context, record, mount, args, expected, dry, entryOverride, emit)
            } else {
                val key = listOf(record.manifest.id, record.sha256, record.activationId, record.installedAtMs, slot, mount.id,
                    entryOverride ?: mount.entry, expected, BpxSettingsPolicy.settingsFingerprint(record.settingValues),
                    BpxOfflineCodec.sha256Hex(args.toByteArray())).joinToString("|")
                cache.get(key) ?: requests.getOrLoad(key) {
                    cache.get(key) ?: execute(context, record, mount, args, expected, false, entryOverride, null).also {
                        if (current(record, slot, expected)) cache.put(record.manifest.id, key, it, ttl)
                    }
                }
            }
            check(current(record, slot, expected)) { "扩展会话已变化" }
            result
        }.onFailure { if (it is CancellationException) throw it }
    }

    private suspend fun execute(
        context: Context, record: InstalledBpxRecord, mount: BpxMount, args: String,
        expected: String, dry: Boolean, entryOverride: String?, emit: ((String) -> Unit)?,
    ): String {
        val id = record.manifest.id
        val slot = mount.slot
        val permissions = record.manifest.permissions
        val owner = if (slot == "home.lens") recommendationAccountScope()
            else TokenManager.accountIdentity.value.mid?.toString() ?: "guest"
        val storage = File(context.applicationContext.filesDir, "bpx_storage/$id/${record.storageNamespace}/$owner")
        val settings = BpxSettingsPolicy.buildTypedSettingsJson(record.manifest.settings,
            if (dry) emptyMap() else record.settingValues)
        val hasSecrets = !dry && record.manifest.settings.any { it.type == "secret" && !record.settingValues[it.key].isNullOrEmpty() }
        val redactionReason = resolveBpxTraceRedactionReason(
            hasSecrets = hasSecrets,
            permissions = permissions,
            isManagedAiTask = false,
        )
        val suppressRawLogs = redactionReason != BpxTraceRedactionReason.NONE
        val started = System.nanoTime()
        val diagnosticSlot = if (dry) "$slot:dry_run" else slot
        try {
            val script = BpxInstaller.readScriptSource(context, record)
                ?: error(localizedString(R.string.w17_bpx_src_not_found, "找不到扩展源码文件或校验不一致"))
            check(current(record, slot, expected))
            val entryName = entryOverride?.trim()?.takeIf { it.isNotBlank() } ?: mount.handler()
            val runtimeAllowedDomains = if (dry || slot == "player.control") emptySet() else effectiveDomains(record)
            val outputAllowedDomains = if (slot == "player.control") emptySet() else effectiveDomains(record, includeUserSettings = !dry)
            val raw = WebSandboxClient.runBpx(
                context = context, extensionId = id, storageDirPath = storage.absolutePath,
                valid = { current(record, slot, expected) },
                allowedDomains = runtimeAllowedDomains,
                allowStorage = !dry && permissions.storage, slot = diagnosticSlot, script = script,
                entryFunction = entryName, arg1Json = args, arg2Json = settings.toString(),
                timeoutMs = if (dry) 6_000L else when (slot) {
                    "detail.companion" -> 25_000L
                    "channel.feed", "media.detail", "media.resolve" -> 15_000L
                    "player.track" -> 12_000L
                    "action.menu", "comment.composer", "search.source" -> 10_000L
                    "player.control" -> 2_000L
                    else -> 2_500L
                },
                onLog = if (suppressRawLogs) null else { line ->
                    if (current(record, slot, expected)) BpxRuntimeLogStore.append(id, diagnosticSlot, BpxLogLevel.INFO, line)
                },
                onEmit = emit?.let { callback -> { text -> if (current(record, slot, expected)) callback(text) } },
            )
            currentCoroutineContext().ensureActive()
            check(current(record, slot, expected)) { "扩展会话已变化" }
            validateOutput(record, slot, raw, outputAllowedDomains)
            if (!dry) BpxInstaller.recordExecutionSuccess(context, record)
            val durationMs = (System.nanoTime() - started) / 1_000_000
            BpxRuntimeLogStore.append(id, diagnosticSlot, BpxLogLevel.INFO, "执行完成", durationMs)
            BpxRuntimeLogStore.recordTrace(
                extensionId = id,
                slot = diagnosticSlot,
                entryFunction = entryName,
                durationMs = durationMs,
                ok = true,
                inputSummary = args,
                outputPreview = raw,
                redacted = redactionReason != BpxTraceRedactionReason.NONE,
                redactionReason = redactionReason,
            )
            return raw
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            val rawMessage = failure.message?.take(400) ?: "扩展执行失败"
            val isTransientNetwork = rawMessage.contains(BPX_NETWORK_ERROR_PREFIX)
            val message = when (redactionReason) {
                BpxTraceRedactionReason.HAS_SECRETS -> "扩展执行失败，已隐藏敏感配置相关信息"
                BpxTraceRedactionReason.MANAGED_AI_TASK -> "托管 AI 扩展任务失败，已隐藏敏感内容"
                BpxTraceRedactionReason.SENSITIVE_CONTENT -> if (isTransientNetwork) {
                    "扩展网络请求失败，请检查网络后重试"
                } else {
                    "扩展执行失败，已隐藏涉及敏感内容的错误详情"
                }
                BpxTraceRedactionReason.NONE -> sanitizeBpxLogText(rawMessage, 400)
            }
            val durationMs = (System.nanoTime() - started) / 1_000_000
            if (current(record, slot, expected) && failure !is PluginsPaused) {
                BpxRuntimeLogStore.append(id, diagnosticSlot, BpxLogLevel.ERROR, message, durationMs)
                BpxRuntimeLogStore.recordTrace(
                    extensionId = id,
                    slot = diagnosticSlot,
                    entryFunction = entryOverride?.trim()?.takeIf { it.isNotBlank() } ?: mount.handler(),
                    durationMs = durationMs,
                    ok = false,
                    inputSummary = args,
                    errorMessage = message,
                    redacted = redactionReason != BpxTraceRedactionReason.NONE,
                    redactionReason = redactionReason,
                )
                if (!dry) BpxInstaller.recordCircuitBreakerFailure(context, record, message, countTowardTrip = !isTransientNetwork)
            }
            throw IllegalStateException(message)
        }
    }

    private fun BpxMount.handler() = entry?.trim()?.takeIf { it.isNotBlank() } ?: when (slot) {
        "detail.companion" -> "onOpenSheet"
        "community.craft" -> "enhanceComments"
        "home.lens" -> "rerankCandidates"
        "player.track" -> "loadTracks"
        "player.control" -> "onPlayerEvent"
        "channel.feed" -> "loadChannelFeed"
        "search.source" -> "search"
        "media.detail" -> "loadMediaDetail"
        "media.resolve" -> "resolveMedia"
        "action.menu" -> "onAction"
        "comment.composer" -> "onComposerAction"
        else -> error("没有可执行的脚本插槽")
    }

    suspend fun runCompanionSheet(
        context: Context,
        record: InstalledBpxRecord,
        mount: BpxMount,
        videoContextJson: JsonObject,
        onEmit: (BpxSheetDocument) -> Unit,
    ): Result<BpxSheetDocument> =
        invoke(context, record, mount, videoContextJson) { raw ->
            runCatching { decodeSheet(record, raw) }.getOrNull()?.let(onEmit)
        }.mapCatching { decodeSheet(record, it) }

    suspend fun runCommunityCraft(
        context: Context,
        record: InstalledBpxRecord,
        mount: BpxMount,
        commentsSnapshotJson: JsonObject,
    ): Result<BpxCommentCraftResult> =
        invoke(context, record, mount, commentsSnapshotJson).mapCatching {
            json.decodeFromString(BpxCommentCraftResult.serializer(), it)
        }

    suspend fun applyHomeLensIfEnabled(
        context: Context,
        videos: List<com.android.purebilibili.data.model.response.VideoItem>,
        consumedBvids: Set<String> = emptySet(),
    ): List<com.android.purebilibili.data.model.response.VideoItem> {
        if (videos.size <= 1 || PluginSafety.isPaused(context)) return videos
        BpxInstaller.ensureLoaded(context)
        val owner = session("home.lens")
        val lensExtensions = BpxInstaller.extensionsFlow.value.filter { rec ->
            rec.enabled && rec.format == "js" && rec.manifest.mounts.any { it.slot == "home.lens" }
        }
        if (lensExtensions.isEmpty()) return videos

        val boundedConsumed = consumedBvids.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(120)
            .toList()
        var current = videos
        val startedAtMs = android.os.SystemClock.elapsedRealtime()
        for (rec in lensExtensions) {
            if (android.os.SystemClock.elapsedRealtime() - startedAtMs >= HOME_LENS_TOTAL_BUDGET_MS) {
                BpxRuntimeLogStore.append(
                    rec.manifest.id,
                    "home.lens",
                    BpxLogLevel.WARN,
                    "已超出推荐重排总预算（${HOME_LENS_TOTAL_BUDGET_MS}ms），保留前序结果并跳过",
                )
                break
            }
            val mount = rec.manifest.mounts.firstOrNull { it.slot == "home.lens" } ?: continue
            val reranked = runSingleHomeLens(context, rec, mount, current, boundedConsumed).getOrNull() ?: continue
            if (reranked.isEmpty()) continue
            val byBvid = current.associateBy { it.bvid }
            val ordered = mutableListOf<com.android.purebilibili.data.model.response.VideoItem>()
            val placed = HashSet<String>()
            for (scored in reranked) {
                val item = byBvid[scored.bvid] ?: continue
                if (!placed.add(scored.bvid)) continue
                val badge = scored.reasonBadge?.trim().orEmpty()
                val decorated = if (badge.isNotEmpty() && item.recommendationReason != badge) {
                    item.copy(recommendationReason = badge)
                } else item
                ordered.add(decorated)
            }
            for (item in current) {
                if (placed.add(item.bvid)) ordered.add(item)
            }
            current = ordered
        }
        return if (owner == session("home.lens") && lensExtensions.all { BpxInstaller.isCurrent(it) }) current else videos
    }

    private suspend fun runSingleHomeLens(
        context: Context,
        record: InstalledBpxRecord,
        mount: BpxMount,
        videos: List<com.android.purebilibili.data.model.response.VideoItem>,
        consumedBvids: List<String>,
    ): Result<List<BpxLensScoreItem>> {
        val reqJson = buildJsonObject {
            put(
                "candidates",
                buildJsonArray {
                    videos.take(60).forEach { v ->
                        add(
                            buildJsonObject {
                                put("bvid", JsonPrimitive(v.bvid))
                                put("title", JsonPrimitive(v.title))
                                put("durationSec", JsonPrimitive(v.duration))
                                put("playCount", JsonPrimitive(v.stat.view))
                                put("likeCount", JsonPrimitive(v.stat.like))
                                put("ownerName", JsonPrimitive(v.owner.name))
                            }
                        )
                    }
                }
            )
            put("consumedBvids", buildJsonArray { consumedBvids.forEach { add(JsonPrimitive(it)) } })
        }
        return invoke(context, record, mount, reqJson).mapCatching {
            json.decodeFromString(ListSerializer(BpxLensScoreItem.serializer()), it)
        }
    }

    suspend fun runPlayerTracks(
        context: Context,
        bvid: String,
        aid: Long,
        cid: Long,
        title: String,
        durationSec: Long,
        desc: String = "",
    ): List<BpxExternalDanmakuItem> = runPlayerTracksFull(
        context = context,
        bvid = bvid,
        aid = aid,
        cid = cid,
        title = title,
        durationSec = durationSec,
        desc = desc,
    ).danmaku

    suspend fun runPlayerTracksFull(
        context: Context,
        bvid: String,
        aid: Long,
        cid: Long,
        title: String,
        durationSec: Long,
        desc: String = "",
    ): BpxPlayerTrackResult = withContext(Dispatchers.Default) {
        if (PluginSafety.isPaused(context)) return@withContext BpxPlayerTrackResult()
        val account = TokenManager.accountIdentity.value
        val safety = PluginSafety.generation
        BpxInstaller.ensureLoaded(context)
        val trackExtensions = BpxInstaller.extensionsFlow.value.filter { rec ->
            rec.enabled && rec.format == "js" && rec.manifest.mounts.any { it.slot == "player.track" }
        }
        if (trackExtensions.isEmpty()) return@withContext BpxPlayerTrackResult()

        val ctxJson = buildJsonObject {
            put("bvid", JsonPrimitive(bvid))
            put("aid", JsonPrimitive(aid))
            put("cid", JsonPrimitive(cid))
            put("title", JsonPrimitive(title))
            put("desc", JsonPrimitive(desc))
            put("url", JsonPrimitive("https://www.bilibili.com/video/$bvid"))
            put("durationSec", JsonPrimitive(durationSec))
        }
        val mergedDanmaku = mutableListOf<BpxExternalDanmakuItem>()
        val mergedMarkers = mutableListOf<BpxPlayerMarkerItem>()
        val mergedSubtitles = mutableListOf<BpxExternalSubtitleCue>()
        val startedAtMs = android.os.SystemClock.elapsedRealtime()
        for (rec in trackExtensions) {
            if (android.os.SystemClock.elapsedRealtime() - startedAtMs >= PLAYER_TRACK_TOTAL_BUDGET_MS) {
                BpxRuntimeLogStore.append(
                    rec.manifest.id,
                    "player.track",
                    BpxLogLevel.WARN,
                    "已超出播放器轨道总预算（${PLAYER_TRACK_TOTAL_BUDGET_MS}ms），保留前序结果并跳过",
                )
                break
            }
            val mount = rec.manifest.mounts.firstOrNull { it.slot == "player.track" } ?: continue
            val result = invoke(context, rec, mount, ctxJson).mapCatching {
                json.decodeFromString(BpxPlayerTrackResult.serializer(), it)
            }.getOrNull() ?: continue
            mergedDanmaku.addAll(normalizeDanmakuTimes(result.danmaku.take(2_500)))
            mergedMarkers.addAll(result.markers.take(64))
            mergedSubtitles.addAll(result.subtitles.take(1_500))
        }
        if (account != TokenManager.accountIdentity.value || safety != PluginSafety.generation ||
            trackExtensions.any { !BpxInstaller.isCurrent(it) }
        ) return@withContext BpxPlayerTrackResult()
        BpxPlayerTrackResult(
            danmaku = mergedDanmaku,
            markers = mergedMarkers.sortedBy { it.startSec },
            subtitles = mergedSubtitles.sortedBy { it.fromSec },
        )
    }

    suspend fun runActionMenu(
        context: Context,
        record: InstalledBpxRecord,
        mount: BpxMount,
        actionContextJson: JsonObject,
    ): Result<BpxActionMenuResult> =
        invoke(context, record, mount, actionContextJson).mapCatching { decodeAction(record, it) }

    suspend fun runComposerTransform(
        context: Context,
        record: InstalledBpxRecord,
        mount: BpxMount,
        entryFunction: String?,
        composerContextJson: JsonObject,
    ): Result<BpxComposerTransformResult> =
        invoke(context, record, mount, composerContextJson, entryOverride = entryFunction).mapCatching { raw ->
            json.decodeFromString(BpxComposerTransformResult.serializer(), raw)
        }

    suspend fun runChannelFeed(
        context: Context,
        record: InstalledBpxRecord,
        mount: BpxMount,
        page: Int = 1,
        pageSize: Int = 20,
        cursor: String? = null,
        filter: String? = null,
    ): Result<BpxChannelFeedResult> {
        val req = buildJsonObject {
            put("channelId", JsonPrimitive(mount.id))
            put("page", JsonPrimitive(page.coerceAtLeast(1)))
            put("pageSize", JsonPrimitive(pageSize.coerceIn(1, 50)))
            cursor?.takeIf { it.isNotBlank() }?.let { put("cursor", JsonPrimitive(it)) }
            filter?.takeIf { it.isNotBlank() }?.let { put("filter", JsonPrimitive(it)) }
        }
        return invoke(context, record, mount, req).mapCatching { raw ->
            json.decodeFromString(BpxChannelFeedResult.serializer(), raw).also {
                record.manifest.permissions.checkFeedItems(it.items, effectiveDomains(record))
            }
        }
    }

    suspend fun runSearchSource(
        context: Context,
        record: InstalledBpxRecord,
        mount: BpxMount,
        query: String,
        page: Int = 1,
        pageSize: Int = 20,
    ): Result<BpxSearchSourceResult> {
        val req = buildJsonObject {
            put("query", JsonPrimitive(query.trim()))
            put("page", JsonPrimitive(page.coerceAtLeast(1)))
            put("pageSize", JsonPrimitive(pageSize.coerceIn(1, 50)))
        }
        return invoke(context, record, mount, req).mapCatching { raw ->
            json.decodeFromString(BpxSearchSourceResult.serializer(), raw).also {
                record.manifest.permissions.checkFeedItems(it.items, effectiveDomains(record))
            }
        }
    }

    suspend fun runMediaDetail(
        context: Context,
        record: InstalledBpxRecord,
        mount: BpxMount,
        detailId: String,
        mediaId: String? = null,
        itemTitle: String? = null,
        mediaKind: String? = null,
        meta: Map<String, String> = emptyMap(),
    ): Result<BpxMediaDetailResult> {
        val req = buildJsonObject {
            put("detailId", JsonPrimitive(detailId))
            mediaId?.takeIf { it.isNotBlank() }?.let { put("mediaId", JsonPrimitive(it)) }
            itemTitle?.takeIf { it.isNotBlank() }?.let { put("itemTitle", JsonPrimitive(it)) }
            mediaKind?.takeIf { it.isNotBlank() }?.let { put("mediaKind", JsonPrimitive(it)) }
            if (meta.isNotEmpty()) {
                put("meta", buildJsonObject {
                    meta.forEach { (k, v) -> put(k, JsonPrimitive(v)) }
                })
            }
        }
        return invoke(context, record, mount, req).mapCatching { raw ->
            json.decodeFromString(BpxMediaDetailResult.serializer(), raw).also {
                record.manifest.permissions.checkMediaDetail(it, effectiveDomains(record))
            }
        }
    }

    suspend fun runMediaResolve(
        context: Context,
        record: InstalledBpxRecord,
        mount: BpxMount,
        mediaId: String,
        episodeId: String? = null,
        itemTitle: String? = null,
        mediaKind: String? = null,
        isLive: Boolean = false,
        preferredQuality: String? = null,
        meta: Map<String, String> = emptyMap(),
    ): Result<BpxMediaResolveResult> {
        val req = buildJsonObject {
            put("mediaId", JsonPrimitive(mediaId))
            episodeId?.takeIf { it.isNotBlank() }?.let { put("episodeId", JsonPrimitive(it)) }
            itemTitle?.takeIf { it.isNotBlank() }?.let { put("itemTitle", JsonPrimitive(it)) }
            mediaKind?.takeIf { it.isNotBlank() }?.let { put("mediaKind", JsonPrimitive(it)) }
            put("isLive", JsonPrimitive(isLive))
            preferredQuality?.takeIf { it.isNotBlank() }?.let { put("preferredQuality", JsonPrimitive(it)) }
            if (meta.isNotEmpty()) {
                put("meta", buildJsonObject {
                    meta.forEach { (k, v) -> put(k, JsonPrimitive(v)) }
                })
            }
        }
        return invoke(context, record, mount, req).mapCatching { raw ->
            json.decodeFromString(BpxMediaResolveResult.serializer(), raw).also {
                record.manifest.permissions.checkMediaResolve(it, effectiveDomains(record))
            }
        }
    }

    suspend fun runAggregatedSearch(
        context: Context,
        query: String,
        page: Int = 1,
        pageSize: Int = 20,
    ): List<Pair<InstalledBpxRecord, Result<BpxSearchSourceResult>>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || PluginSafety.isPaused(context)) return@withContext emptyList()
        BpxInstaller.ensureLoaded(context)
        val targets = BpxInstaller.extensionsFlow.value.mapNotNull { rec ->
            if (!rec.enabled || rec.format != "js" || rec.manifest.bpxVersion != 2) return@mapNotNull null
            val mount = rec.manifest.mounts.firstOrNull { it.slot == "search.source" } ?: return@mapNotNull null
            rec to mount
        }
        targets.map { (rec, mount) ->
            rec to runSearchSource(context, rec, mount, trimmed, page, pageSize)
        }
    }

    suspend fun runPlayerControl(
        context: Context,
        eventName: String,
        bvid: String,
        aid: Long,
        cid: Long,
        durationSec: Long,
        positionMs: Long,
        rate: Float = 1f,
        isPlaying: Boolean = true,
    ): List<Pair<InstalledBpxRecord, BpxPlayerControlResult>> = withContext(Dispatchers.Default) {
        if (eventName !in bpxPlayerEventNames || PluginSafety.isPaused(context)) return@withContext emptyList()
        BpxInstaller.ensureLoaded(context)
        val controllers = BpxInstaller.extensionsFlow.value.mapNotNull { rec ->
            if (!rec.enabled || rec.format != "js" || rec.manifest.bpxVersion != 2) return@mapNotNull null
            if (rec.manifest.permissions.events.isNotEmpty() && eventName !in rec.manifest.permissions.events) return@mapNotNull null
            val mount = rec.manifest.mounts.firstOrNull { it.slot == "player.control" } ?: return@mapNotNull null
            rec to mount
        }
        if (controllers.isEmpty()) return@withContext emptyList()
        val req = buildJsonObject {
            put("event", JsonPrimitive(eventName))
            put("bvid", JsonPrimitive(bvid))
            put("aid", JsonPrimitive(aid))
            put("cid", JsonPrimitive(cid))
            put("durationSec", JsonPrimitive(durationSec))
            put("positionMs", JsonPrimitive(positionMs.coerceAtLeast(0L)))
            put("rate", JsonPrimitive(rate))
            put("isPlaying", JsonPrimitive(isPlaying))
        }
        controllers.mapNotNull { (rec, mount) ->
            val res = invoke(context, rec, mount, req).mapCatching { raw ->
                val parsed = json.decodeFromString(BpxPlayerControlResult.serializer(), raw)
                BpxPlayerControlPolicy.sanitizeAndValidate(rec.manifest.permissions, parsed, durationSec)
            }.getOrNull() ?: return@mapNotNull null
            if (res.action == "none") null else rec to res
        }
    }

    suspend fun runDryRun(context: Context, record: InstalledBpxRecord): Result<BpxDryRunReport> {
        if (record.format != "js") {
            return Result.failure(IllegalStateException("声明式扩展无需脚本试运行"))
        }
        val mount = record.manifest.mounts.firstOrNull { it.slot != "theme.skin" && it.slot != "feed.pipe" }
            ?: return Result.failure(IllegalStateException("没有可执行的脚本插槽"))
        val key = if (mount.slot == "comment.composer") {
            record.manifest.composer?.tabs?.asSequence()
                ?.flatMap { it.keys.asSequence() }
                ?.firstOrNull { it.action == "script" }
                ?: return Result.failure(IllegalStateException("当前键盘没有可试运行的脚本按键"))
        } else null
        val entryOverride = key?.entry?.trim()
        val started = System.nanoTime()
        var emitted = 0
        return invoke(context, record, mount, buildDryRunSampleContext(mount, key?.label), dry = true, entryOverride = entryOverride) { emitted++ }
            .map { raw -> BpxDryRunReport(mount.slot, entryOverride ?: mount.handler(), (System.nanoTime() - started) / 1_000_000, raw, emitted) }
    }

    private fun buildDryRunSampleContext(mount: BpxMount, keyLabel: String?): JsonObject = when (mount.slot) {
        "action.menu" -> {
            val target = requireNotNull(BpxActionTarget.resolve(mount.target))
            if (target == BpxActionTarget.COMMENT) buildJsonObject {
                put("target", JsonPrimitive(target.wire))
                put("comment", buildJsonObject {
                    put("content", JsonPrimitive("测试评论"))
                    put("memberName", JsonPrimitive("示例用户"))
                    put("rpid", JsonPrimitive("10001"))
                })
            } else bpxVideoAction(target, "BV1xx411c7mD", 170001L, 279786L, "测试视频", "示例作者", 1L,
                desc = if (target == BpxActionTarget.DETAIL) "测试简介" else null, positionMs = 32_000L)
        }
        "home.lens" -> buildJsonObject {
            put("candidates", buildJsonArray {
                add(buildJsonObject {
                    put("bvid", JsonPrimitive("BV1xx411c7mD"))
                    put("title", JsonPrimitive("【硬核科普】QuickJS 引擎原理解析"))
                    put("durationSec", JsonPrimitive(920))
                    put("playCount", JsonPrimitive(18500))
                    put("likeCount", JsonPrimitive(2400))
                    put("ownerName", JsonPrimitive("测试UP主"))
                })
            })
            put("consumedBvids", buildJsonArray {})
        }
        "comment.composer" -> buildJsonObject {
            put("keyLabel", JsonPrimitive(requireNotNull(keyLabel)))
            put("draft", JsonPrimitive("1:20 开头 3:05 反转 7:40 总结"))
            put("selection", JsonPrimitive(""))
            put("positionMs", JsonPrimitive(80_000L))
            put("replyTo", JsonPrimitive("示例用户"))
        }
        "channel.feed" -> buildJsonObject {
            put("channelId", JsonPrimitive(mount.id))
            put("page", JsonPrimitive(1))
            put("pageSize", JsonPrimitive(10))
        }
        "search.source" -> buildJsonObject {
            put("query", JsonPrimitive("BiliPai"))
            put("page", JsonPrimitive(1))
            put("pageSize", JsonPrimitive(10))
        }
        "media.detail" -> buildJsonObject {
            put("detailId", JsonPrimitive("demo_series_1"))
            put("itemTitle", JsonPrimitive("示例剧集"))
            put("mediaKind", JsonPrimitive("series"))
        }
        "media.resolve" -> buildJsonObject {
            put("mediaId", JsonPrimitive("demo_ep_1"))
            put("itemTitle", JsonPrimitive("第 1 话"))
            put("mediaKind", JsonPrimitive("vod"))
            put("isLive", JsonPrimitive(false))
        }
        "player.control" -> buildJsonObject {
            put("event", JsonPrimitive("player.position"))
            put("bvid", JsonPrimitive("BV1xx411c7mD"))
            put("aid", JsonPrimitive(170001L))
            put("cid", JsonPrimitive(279786L))
            put("durationSec", JsonPrimitive(480))
            put("positionMs", JsonPrimitive(32_000L))
            put("rate", JsonPrimitive(1.0))
            put("isPlaying", JsonPrimitive(true))
        }
        "community.craft" -> buildJsonObject {
            put("bvid", JsonPrimitive("BV1xx411c7mD"))
            put("comments", buildJsonArray {
                add(buildJsonObject {
                    put("rpid", JsonPrimitive("10001"))
                    put("memberName", JsonPrimitive("热心课代表"))
                    put("content", JsonPrimitive("01:20 原理讲解 05:45 性能实测"))
                    put("likeCount", JsonPrimitive(320))
                })
            })
        }
        else -> buildJsonObject {
            put("bvid", JsonPrimitive("BV1xx411c7mD"))
            put("aid", JsonPrimitive(170001L))
            put("cid", JsonPrimitive(279786L))
            put("title", JsonPrimitive("BiliPai Dry-Run 样例视频"))
            put("desc", JsonPrimitive("用于验证扩展输出格式的测试简介"))
            put("ownerName", JsonPrimitive("示例作者"))
            put("ownerMid", JsonPrimitive(1L))
            put("url", JsonPrimitive("https://www.bilibili.com/video/BV1xx411c7mD"))
            put("durationSec", JsonPrimitive(480))
            put("subtitles", buildJsonArray {
                add(buildJsonObject {
                    put("fromSec", JsonPrimitive(10.0))
                    put("toSec", JsonPrimitive(18.0))
                    put("content", JsonPrimitive("大家好，这是一条用于试运行的样例字幕"))
                })
            })
        }
    }

    private fun normalizeDanmakuTimes(items: List<BpxExternalDanmakuItem>): List<BpxExternalDanmakuItem> =
        items.map { item -> item.copy(timeSec = item.resolvedTimeSec()) }

}
