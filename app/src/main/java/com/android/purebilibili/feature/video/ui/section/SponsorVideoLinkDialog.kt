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
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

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
            title = { AppText(stringResource(R.string.w10v_sponsor_sync_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(
                        when {
                            linkedNow -> stringResource(R.string.w10v_sponsor_yt_submitted)
                            posting -> stringResource(R.string.w10v_sponsor_yt_submitting)
                            lookup == null -> stringResource(R.string.w10v_sponsor_yt_querying)
                            alreadyLinked -> stringResource(R.string.w10v_sponsor_yt_already)
                            lookup?.isFailure == true -> stringResource(R.string.w10v_sponsor_yt_lookup_fail)
                            linkedId != null -> stringResource(R.string.w10v_sponsor_yt_bound_confirm_fmt, linkedId)
                            else -> stringResource(R.string.w10v_sponsor_yt_confirm_hint)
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
                                check(canWrite) { context.getString(R.string.w10v_sponsor_community_changed) }
                                val identity = loadSponsorBlockConfig(context)
                                check(PluginStore.isEnabled(context, BuiltinPluginIds.SPONSOR_BLOCK) &&
                                    identity.communityContributionEnabled &&
                                    identity.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY &&
                                    identity.serverBaseUrl == link.config.serverBaseUrl &&
                                    (link.config.userId.isBlank() || identity.userId == link.config.userId)
                                ) { context.getString(R.string.w10v_sponsor_community_changed) }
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
                    }) { AppText(stringResource(R.string.w10v_confirm_bind)) }
                } else if (!posting) {
                    AppDialogAction(onClick = { target = null }) { AppText(stringResource(R.string.w10v_close)) }
                }
            },
            dismissButton = {
                if (!posting) AppDialogAction(onClick = {
                    target = null
                    latestOpenUrl(link.url)
                }) { AppText(stringResource(R.string.w10v_open_link)) }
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
