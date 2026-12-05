package com.android.purebilibili.feature.video.ui.section

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.feature.plugin.SponsorBlockConfig
import com.android.purebilibili.feature.plugin.SponsorBlockDataSourceMode
import com.android.purebilibili.feature.plugin.loadSponsorBlockConfig
import com.android.purebilibili.feature.plugin.sponsorBlockPlaybackConfigFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val youtubeIdPattern = Regex("[A-Za-z0-9_-]{11}")

internal fun youtubeSponsorVideoId(link: String): String? {
    val url = link.toHttpUrlOrNull() ?: return null
    val path = url.pathSegments
    val videoId = when (url.host) {
        "youtu.be", "www.youtu.be" -> path.singleOrNull()
        "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com" -> when {
            path == listOf("watch") -> url.queryParameter("v")
            path.size == 2 && path.first() in setOf("shorts", "live", "embed") -> path[1]
            else -> null
        }
        else -> null
    }
    return videoId?.takeIf(youtubeIdPattern::matches)
}

private data class SponsorVideoLink(
    val url: String,
    val id: String,
    val config: SponsorBlockConfig,
)

@Composable
internal fun rememberSponsorVideoLinkHandler(
    info: ViewInfo,
    openUrl: ((String) -> Unit)?,
): ((String) -> Unit)? {
    val openLink = openUrl ?: return null
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val latestOpenUrl by rememberUpdatedState(openLink)
    val config by remember(context) { sponsorBlockPlaybackConfigFlow(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val duration = remember(info.pages, info.cid) { info.pages.firstOrNull { it.cid == info.cid }?.duration ?: 0L }
    var target by remember { mutableStateOf<SponsorVideoLink?>(null) }

    target?.let { link ->
        var lookup by remember(link) { mutableStateOf<Result<String?>?>(null) }
        var posting by remember(link) { mutableStateOf(false) }
        var submission by remember(link) { mutableStateOf<Result<String>?>(null) }
        LaunchedEffect(link, info.bvid, info.cid) {
            lookup = SponsorBlockRepository.getLinkedYouTubeVideo(link.config.serverBaseUrl, info.bvid, info.cid)
            lookup?.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        }

        val linkedId = lookup?.getOrNull()
        val alreadyLinked = linkedId == link.id
        val linkedNow = submission?.isSuccess == true
        val canSubmit = lookup?.isSuccess == true && !alreadyLinked && !linkedNow && !posting
        AppAlertDialog(
            onDismissRequest = { if (!posting) target = null },
            title = { AppText("同步社区片段") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(
                        when {
                            linkedNow -> "已提交 YouTube 视频绑定"
                            posting -> "正在提交绑定…"
                            lookup == null -> "正在查询当前分 P 的绑定…"
                            alreadyLinked -> "当前分 P 已绑定此 YouTube 视频"
                            lookup?.isFailure == true -> "无法查询当前绑定"
                            linkedId != null -> "当前绑定 $linkedId。确认后将向社区提交新的匹配视频。"
                            else -> "确认两段视频是同一剪辑版本后提交，以免跳过位置错位。"
                        }
                    )
                    AppText("YouTube · ${link.id}", color = AppContentColors.secondaryText())
                    if (canSubmit) AppText(link.config.serverBaseUrl, color = AppContentColors.secondaryText())
                    val error = submission?.exceptionOrNull() ?: lookup?.exceptionOrNull()
                    error?.message?.let { AppText(it, color = AppContentColors.error()) }
                }
            },
            confirmButton = {
                if (canSubmit) {
                    AppDialogAction(onClick = {
                        posting = true
                        scope.launch {
                            try {
                                val latestConfig = sponsorBlockPlaybackConfigFlow(context).first()
                                val canWrite = latestConfig?.communityContributionEnabled == true &&
                                    latestConfig.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY &&
                                    latestConfig.serverBaseUrl == link.config.serverBaseUrl
                                check(canWrite) { "社区设置已改变，请关闭后重新打开链接" }
                                val identity = loadSponsorBlockConfig(context)
                                check(PluginStore.isEnabled(context, BuiltinPluginIds.SPONSOR_BLOCK) &&
                                    identity.communityContributionEnabled &&
                                    identity.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY &&
                                    identity.serverBaseUrl == link.config.serverBaseUrl &&
                                    (link.config.userId.isBlank() || identity.userId == link.config.userId)
                                ) { "社区设置已改变，请关闭后重新打开链接" }
                                submission = SponsorBlockRepository.linkYouTubeVideo(
                                    baseUrl = identity.serverBaseUrl,
                                    bvid = info.bvid,
                                    cid = info.cid,
                                    youtubeId = link.id,
                                    userId = identity.userId,
                                    durationSeconds = duration,
                                )
                                submission?.exceptionOrNull()?.let { if (it is CancellationException) throw it }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                submission = Result.failure(error)
                            } finally {
                                posting = false
                            }
                        }
                    }) { AppText("确认绑定") }
                } else if (!posting) {
                    AppDialogAction(onClick = { target = null }) { AppText("关闭") }
                }
            },
            dismissButton = {
                if (!posting) AppDialogAction(onClick = {
                    target = null
                    latestOpenUrl(link.url)
                }) { AppText("打开链接") }
            },
        )
    }

    return remember(info.bvid, info.cid, duration) {
        { url: String ->
            val current = config
            val youtubeId = youtubeSponsorVideoId(url)
            if (youtubeId != null && info.bvid.isNotBlank() && info.cid > 0L && duration > 0L &&
                current?.communityContributionEnabled == true && current.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY
            ) {
                target = SponsorVideoLink(url, youtubeId, current)
            } else latestOpenUrl(url)
        }
    }
}
