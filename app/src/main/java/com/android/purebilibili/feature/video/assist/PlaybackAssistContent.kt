package com.android.purebilibili.feature.video.assist

import android.app.assist.AssistContent
import android.net.Uri
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.purebilibili.feature.video.handoff.PlaybackHandoffPayload
import com.android.purebilibili.feature.video.player.MiniPlayerManager

private val ASSIST_BVID_PATTERN = Regex("^BV[0-9A-Za-z]{10}$", RegexOption.IGNORE_CASE)
private val ASSIST_NUMERIC_ID_PATTERN = Regex("^[0-9]+$")
private const val MAX_ASSIST_TITLE_LENGTH = 200
private const val MAX_ASSIST_DESCRIPTION_LENGTH = 300
private const val MAX_ASSIST_AUTHOR_LENGTH = 100

internal data class PlaybackAssistSnapshot(
    val webUrl: String,
    val structuredJsonLd: String,
)

internal sealed interface AssistPageContext {
    data class Live(
        val roomId: Long,
        val siteId: String,
        val title: String? = null,
        val hostName: String? = null,
        val coverUrl: String? = null,
    ) : AssistPageContext

    data class Article(
        val articleId: Long,
        val title: String? = null,
        val authorName: String? = null,
        val coverUrl: String? = null,
        val description: String? = null,
    ) : AssistPageContext

    data class Dynamic(
        val dynamicId: String,
        val authorName: String? = null,
        val description: String? = null,
    ) : AssistPageContext
}

internal data class BangumiAssistMeta(
    val seasonId: Long,
    val epId: Long,
    val title: String? = null,
    val coverUrl: String? = null,
    val durationProvider: () -> Long = { 0L },
)

/**
 * 纯内存的当前前台页面与番剧上下文注册表，供 `onProvideAssistContent` 主线程即时读取。
 *
 * - 页面上下文按 `owner` 令牌入栈保存（`LinkedHashMap` 插入序）：
 *   后续仅更新同一 `owner` 的元数据不会破坏层级顺序，退出顶层页面时自动恢复下层页面。
 * - 番剧元数据按 `(seasonId, epId)` 匹配，避免切集或普通视频混入过期标题/封面。
 */
internal object AssistContentContextRegistry {
    private val pageStack = LinkedHashMap<Any, AssistPageContext>()
    private var bangumiMeta: BangumiAssistMeta? = null

    @Synchronized
    fun publishPage(owner: Any, context: AssistPageContext) {
        pageStack[owner] = context
    }

    @Synchronized
    fun clearPage(owner: Any) {
        pageStack.remove(owner)
    }

    @Synchronized
    fun currentPageContext(): AssistPageContext? {
        var last: AssistPageContext? = null
        for (value in pageStack.values) {
            last = value
        }
        return last
    }

    @Synchronized
    fun publishBangumiMeta(meta: BangumiAssistMeta) {
        bangumiMeta = if (meta.seasonId > 0L || meta.epId > 0L) meta else null
    }

    @Synchronized
    fun clearBangumiMeta(seasonId: Long, epId: Long) {
        val current = bangumiMeta
        if (current != null && current.seasonId == seasonId && current.epId == epId) {
            bangumiMeta = null
        }
    }

    @Synchronized
    fun bangumiMetaFor(seasonId: Long, epId: Long): BangumiAssistMeta? {
        val current = bangumiMeta ?: return null
        return current.takeIf { it.seasonId == seasonId && it.epId == epId }
    }

    @Synchronized
    fun clearAllForTest() {
        pageStack.clear()
        bangumiMeta = null
    }
}

/**
 * 将当前页面上下文绑定到页面生命周期，仅在 `RESUMED` 期间入栈暴露：
 * - 页面被 NavHost 压到后台（如从专栏跳转视频详情）时自动退栈，避免遮蔽前景播放页；
 * - 离开页面或切到后台时仅清除自身令牌对应记录，避免误清其他页面。
 */
@Composable
internal fun BindAssistPageContext(context: AssistPageContext) {
    val owner = remember { Any() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestContext = rememberUpdatedState(context)
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    SideEffect {
        if (isResumed) {
            AssistContentContextRegistry.publishPage(owner, latestContext.value)
        }
    }
    DisposableEffect(owner, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    AssistContentContextRegistry.publishPage(owner, latestContext.value)
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> {
                    isResumed = false
                    AssistContentContextRegistry.clearPage(owner)
                }
                else -> Unit
            }
        }
        val lifecycle = lifecycleOwner.lifecycle
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            isResumed = true
            AssistContentContextRegistry.publishPage(owner, latestContext.value)
        } else {
            isResumed = false
            AssistContentContextRegistry.clearPage(owner)
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            AssistContentContextRegistry.clearPage(owner)
        }
    }
}

internal fun isWindowFlagSecure(windowFlags: Int): Boolean =
    (windowFlags and WindowManager.LayoutParams.FLAG_SECURE) != 0

internal fun normalizePublicHttpsUrl(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val normalized = when {
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        else -> return null
    }
    return normalized.takeIf { it.length > "https://".length }
}

internal fun formatIso8601Duration(durationMs: Long): String? {
    if (durationMs <= 0L) return null
    val totalSeconds = durationMs / 1_000L
    if (totalSeconds <= 0L) return null
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return buildString {
        append("PT")
        if (hours > 0L) append(hours).append('H')
        if (minutes > 0L) append(minutes).append('M')
        if (seconds > 0L || (hours == 0L && minutes == 0L)) append(seconds).append('S')
    }
}

internal fun buildPlaybackAssistSnapshot(
    payload: PlaybackHandoffPayload,
    title: String? = null,
    ownerName: String? = null,
    coverUrl: String? = null,
    description: String? = null,
    durationMs: Long = 0L,
    privacyBlocked: Boolean = false,
): PlaybackAssistSnapshot? {
    if (privacyBlocked) return null
    val webUrl = when (payload) {
        is PlaybackHandoffPayload.V1.Video -> {
            val safeBvid = payload.bvid.trim()
            if (!ASSIST_BVID_PATTERN.matches(safeBvid)) return null
            "https://www.bilibili.com/video/$safeBvid"
        }
        is PlaybackHandoffPayload.V1.Bangumi -> {
            when {
                payload.epId > 0L -> "https://www.bilibili.com/bangumi/play/ep${payload.epId}"
                payload.seasonId > 0L -> "https://www.bilibili.com/bangumi/play/ss${payload.seasonId}"
                else -> return null
            }
        }
    }
    val jsonLd = buildVideoObjectJsonLd(
        webUrl = webUrl,
        title = title,
        ownerName = ownerName,
        coverUrl = coverUrl,
        description = description,
        durationMs = durationMs,
        isLiveBroadcast = false,
    )
    return PlaybackAssistSnapshot(
        webUrl = webUrl,
        structuredJsonLd = jsonLd,
    )
}

internal fun buildPageAssistSnapshot(
    context: AssistPageContext,
    privacyBlocked: Boolean = false,
): PlaybackAssistSnapshot? {
    if (privacyBlocked) return null
    return when (context) {
        is AssistPageContext.Live -> {
            if (!context.siteId.equals("bilibili", ignoreCase = true) || context.roomId <= 0L) {
                return null
            }
            val webUrl = "https://live.bilibili.com/${context.roomId}"
            PlaybackAssistSnapshot(
                webUrl = webUrl,
                structuredJsonLd = buildVideoObjectJsonLd(
                    webUrl = webUrl,
                    title = context.title,
                    ownerName = context.hostName,
                    coverUrl = context.coverUrl,
                    description = null,
                    durationMs = 0L,
                    isLiveBroadcast = true,
                ),
            )
        }
        is AssistPageContext.Article -> {
            if (context.articleId <= 0L) return null
            val webUrl = "https://www.bilibili.com/read/cv${context.articleId}"
            PlaybackAssistSnapshot(
                webUrl = webUrl,
                structuredJsonLd = buildArticleJsonLd(
                    webUrl = webUrl,
                    headline = context.title,
                    authorName = context.authorName,
                    coverUrl = context.coverUrl,
                    description = context.description,
                ),
            )
        }
        is AssistPageContext.Dynamic -> {
            val safeId = context.dynamicId.trim()
            if (!ASSIST_NUMERIC_ID_PATTERN.matches(safeId)) return null
            val webUrl = "https://www.bilibili.com/opus/$safeId"
            PlaybackAssistSnapshot(
                webUrl = webUrl,
                structuredJsonLd = buildSocialPostJsonLd(
                    webUrl = webUrl,
                    authorName = context.authorName,
                    text = context.description,
                ),
            )
        }
    }
}

internal fun resolvePlaybackAssistSnapshotFromMemory(
    payload: PlaybackHandoffPayload?,
    miniPlayerManager: MiniPlayerManager?,
    privacyModeEnabled: Boolean,
    windowFlags: Int,
    includePageRegistry: Boolean = true,
): PlaybackAssistSnapshot? {
    if (privacyModeEnabled || isWindowFlagSecure(windowFlags)) return null
    if (includePageRegistry) {
        val activePage = AssistContentContextRegistry.currentPageContext()
        if (activePage != null) {
            // 当前前台页面优先；若是外部非 B 站直播等无效条目，直接返回 null 而不回落泄漏后台视频。
            return buildPageAssistSnapshot(activePage, privacyBlocked = false)
        }
    }
    if (payload == null) return null
    return when (payload) {
        is PlaybackHandoffPayload.V1.Video -> {
            val matchesMini = miniPlayerManager != null &&
                miniPlayerManager.currentBvid?.trim().equals(payload.bvid.trim(), ignoreCase = true)
            buildPlaybackAssistSnapshot(
                payload = payload,
                title = if (matchesMini) miniPlayerManager.currentTitle else null,
                ownerName = if (matchesMini) miniPlayerManager.currentOwner else null,
                coverUrl = if (matchesMini) miniPlayerManager.currentCover else null,
                description = if (matchesMini) miniPlayerManager.cachedUiState?.info?.desc else null,
                durationMs = if (matchesMini) miniPlayerManager.duration else 0L,
                privacyBlocked = false,
            )
        }
        is PlaybackHandoffPayload.V1.Bangumi -> {
            val meta = AssistContentContextRegistry.bangumiMetaFor(payload.seasonId, payload.epId)
            buildPlaybackAssistSnapshot(
                payload = payload,
                title = meta?.title,
                coverUrl = meta?.coverUrl,
                durationMs = meta?.durationProvider?.invoke() ?: 0L,
                privacyBlocked = false,
            )
        }
    }
}

internal fun applyPlaybackAssistContent(
    outContent: AssistContent,
    snapshot: PlaybackAssistSnapshot,
) {
    outContent.webUri = Uri.parse(snapshot.webUrl)
    outContent.structuredData = snapshot.structuredJsonLd
}

private fun buildVideoObjectJsonLd(
    webUrl: String,
    title: String?,
    ownerName: String?,
    coverUrl: String?,
    description: String?,
    durationMs: Long,
    isLiveBroadcast: Boolean,
): String {
    val fields = mutableListOf<String>()
    fields += "\"@context\":\"https://schema.org\""
    fields += "\"@type\":\"VideoObject\""
    fields += "\"@id\":${quoteJson(webUrl)}"
    fields += "\"url\":${quoteJson(webUrl)}"

    cleanAssistText(title, MAX_ASSIST_TITLE_LENGTH)?.let {
        fields += "\"name\":${quoteJson(it)}"
    }
    cleanAssistText(description, MAX_ASSIST_DESCRIPTION_LENGTH)?.let {
        fields += "\"description\":${quoteJson(it)}"
    }
    normalizePublicHttpsUrl(coverUrl)?.let {
        fields += "\"thumbnailUrl\":${quoteJson(it)}"
    }
    if (isLiveBroadcast) {
        fields += "\"isLiveBroadcast\":true"
    } else {
        formatIso8601Duration(durationMs)?.let {
            fields += "\"duration\":${quoteJson(it)}"
        }
    }
    cleanAssistText(ownerName, MAX_ASSIST_AUTHOR_LENGTH)?.let {
        fields += "\"author\":{\"@type\":\"Person\",\"name\":${quoteJson(it)}}"
    }
    return fields.joinToString(prefix = "{", postfix = "}", separator = ",")
}

private fun buildArticleJsonLd(
    webUrl: String,
    headline: String?,
    authorName: String?,
    coverUrl: String?,
    description: String?,
): String {
    val fields = mutableListOf<String>()
    fields += "\"@context\":\"https://schema.org\""
    fields += "\"@type\":\"Article\""
    fields += "\"@id\":${quoteJson(webUrl)}"
    fields += "\"url\":${quoteJson(webUrl)}"

    cleanAssistText(headline, MAX_ASSIST_TITLE_LENGTH)?.let {
        fields += "\"headline\":${quoteJson(it)}"
    }
    cleanAssistText(description, MAX_ASSIST_DESCRIPTION_LENGTH)?.let {
        fields += "\"description\":${quoteJson(it)}"
    }
    normalizePublicHttpsUrl(coverUrl)?.let {
        fields += "\"image\":${quoteJson(it)}"
    }
    cleanAssistText(authorName, MAX_ASSIST_AUTHOR_LENGTH)?.let {
        fields += "\"author\":{\"@type\":\"Person\",\"name\":${quoteJson(it)}}"
    }
    return fields.joinToString(prefix = "{", postfix = "}", separator = ",")
}

private fun buildSocialPostJsonLd(
    webUrl: String,
    authorName: String?,
    text: String?,
): String {
    val fields = mutableListOf<String>()
    fields += "\"@context\":\"https://schema.org\""
    fields += "\"@type\":\"SocialMediaPosting\""
    fields += "\"@id\":${quoteJson(webUrl)}"
    fields += "\"url\":${quoteJson(webUrl)}"

    cleanAssistText(text, MAX_ASSIST_DESCRIPTION_LENGTH)?.let {
        fields += "\"articleBody\":${quoteJson(it)}"
    }
    cleanAssistText(authorName, MAX_ASSIST_AUTHOR_LENGTH)?.let {
        fields += "\"author\":{\"@type\":\"Person\",\"name\":${quoteJson(it)}}"
    }
    return fields.joinToString(prefix = "{", postfix = "}", separator = ",")
}

private fun cleanAssistText(raw: String?, maxLength: Int): String? {
    val collapsed = raw?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
    if (collapsed.isEmpty()) return null
    return if (collapsed.length <= maxLength) collapsed else collapsed.take(maxLength)
}

private fun quoteJson(value: String): String = buildString(value.length + 2) {
    append('"')
    for (ch in value) {
        when (ch) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\b' -> append("\\b")
            '\u000C' -> append("\\f")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (ch < ' ') {
                append("\\u")
                append(ch.code.toString(16).padStart(4, '0'))
            } else {
                append(ch)
            }
        }
    }
    append('"')
}
