package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.util.toUserFriendlyMessage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.feature.plugin.LocalSponsorStore
import com.android.purebilibili.feature.plugin.LocalSponsorVideoContextCache
import com.android.purebilibili.feature.plugin.SponsorBlockConfig
import com.android.purebilibili.feature.plugin.SponsorBlockDataSourceMode
import com.android.purebilibili.feature.plugin.SponsorBlockSegmentBehavior
import com.android.purebilibili.feature.plugin.loadSponsorBlockConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

/** Keep this session above chrome/dialog visibility branches so dispatched requests survive closing. */
data class PiliSponsorMenuSession(
    val configReady: Boolean,
    val behaviorForCategory: (String) -> SponsorBlockSegmentBehavior,
    val categoryColors: Map<String, String>,
    val minimumSegmentDurationSeconds: Float,
    val upMid: Long = 0L,
    val upName: String = "",
    val isUpWhitelisted: Boolean = false,
    val onToggleUpWhitelist: () -> Unit = {},
    val onVote: (segmentId: String, voteType: Int) -> Unit,
    val onChangeCategory: (segmentId: String, category: String) -> Unit,
)

@Composable
fun rememberPiliSponsorMenuSession(
    bvid: String,
    visible: Boolean,
    onConfigFailure: () -> Unit,
    cid: Long = 0L,
    markers: List<SponsorProgressMarker> = emptyList(),
): PiliSponsorMenuSession {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var config by remember(context) { mutableStateOf(SponsorBlockConfig()) }
    var configReady by remember(context, bvid, cid) { mutableStateOf(false) }
    var upMid by remember(bvid, cid) { mutableStateOf(0L) }
    var upName by remember(bvid, cid) { mutableStateOf("") }
    var isUpWhitelisted by remember(context, bvid, cid) { mutableStateOf(false) }
    val latestOnConfigFailure by rememberUpdatedState(onConfigFailure)
    val latestMarkers by rememberUpdatedState(markers)

    LaunchedEffect(context, bvid, cid, visible) {
        if (!visible) {
            configReady = false
            return@LaunchedEffect
        }
        try {
            config = loadSponsorBlockConfig(context, config)
            val videoCtx = LocalSponsorVideoContextCache.get(bvid, cid)
            val resolvedMid = videoCtx?.upMid ?: 0L
            upMid = resolvedMid
            upName = videoCtx?.upName.orEmpty()
            isUpWhitelisted = if (resolvedMid > 0L) {
                LocalSponsorStore.isUpWhitelisted(context, resolvedMid)
            } else {
                false
            }
            configReady = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AppStatusPillBus.showOrToast(
                context,
                error.toUserFriendlyMessage(context.getString(R.string.w9v_sponsor_load_settings_failed))
            )
            latestOnConfigFailure()
        }
    }

    return remember(context, scope, bvid, cid, config, configReady, upMid, upName, isUpWhitelisted) {
        fun submit(segmentId: String, voteType: Int? = null, category: String? = null) {
            val targetMarker = latestMarkers.firstOrNull { it.segmentId == segmentId } ?: return
            scope.launch {
                if (targetMarker.isLocal) {
                    try {
                        val segment = SponsorSegment(
                            segment = listOf(targetMarker.startTimeMs / 1000f, targetMarker.endTimeMs / 1000f),
                            UUID = targetMarker.segmentId,
                            category = targetMarker.category,
                            actionType = targetMarker.actionType,
                            source = targetMarker.source,
                            note = targetMarker.note,
                        )
                        when {
                            category != null -> {
                                LocalSponsorStore.updateLocalSegmentCategory(context, bvid, cid, segment, category)
                                AppStatusPillBus.showOrToast(context, context.getString(R.string.w9v_sponsor_local_category_updated))
                            }
                            voteType == 1 -> {
                                val videoCtx = LocalSponsorVideoContextCache.get(bvid, cid)
                                LocalSponsorStore.confirmSegment(
                                    context = context,
                                    bvid = bvid,
                                    cid = cid,
                                    videoTitle = videoCtx?.title.orEmpty(),
                                    upMid = videoCtx?.upMid ?: 0L,
                                    upName = videoCtx?.upName.orEmpty(),
                                    segment = segment,
                                )
                                AppStatusPillBus.showOrToast(context, context.getString(R.string.w9v_sponsor_local_saved))
                            }
                            voteType == 0 -> {
                                LocalSponsorStore.suppressOrDeleteSegment(context, bvid, cid, segment)
                                AppStatusPillBus.showOrToast(context, context.getString(R.string.w9v_sponsor_local_removed))
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        AppStatusPillBus.showOrToast(
                            context,
                            error.toUserFriendlyMessage(context.getString(R.string.w9v_sponsor_local_action_failed))
                        )
                    }
                    return@launch
                }

                val success = context.getString(if (category == null) R.string.w9v_sponsor_vote_success else R.string.w9v_sponsor_category_changed)
                val failure = context.getString(if (category == null) R.string.w9v_sponsor_vote_failed else R.string.w9v_sponsor_category_change_failed)
                try {
                    val current = loadSponsorBlockConfig(context, config)
                    config = current
                    if (current.dataSourceMode == SponsorBlockDataSourceMode.LOCAL_ONLY) return@launch
                    SponsorBlockRepository.voteOnSegment(
                        baseUrl = targetMarker.remoteServerBaseUrl ?: current.serverBaseUrl,
                        userId = current.userId,
                        segmentId = segmentId,
                        voteType = voteType,
                        category = category,
                    ).getOrThrow()
                    AppStatusPillBus.showOrToast(context, success)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    AppStatusPillBus.showOrToast(
                        context,
                        error.toUserFriendlyMessage(failure),
                        longDuration = true,
                    )
                }
            }
        }
        PiliSponsorMenuSession(
            configReady = configReady,
            behaviorForCategory = config::behaviorFor,
            categoryColors = config.categoryColorHex,
            minimumSegmentDurationSeconds = config.minimumSegmentDurationSeconds,
            upMid = upMid,
            upName = upName,
            isUpWhitelisted = isUpWhitelisted,
            onToggleUpWhitelist = {
                val targetMid = upMid
                if (targetMid <= 0L) return@PiliSponsorMenuSession
                val targetName = upName
                scope.launch {
                    try {
                        val nowWhitelisted = LocalSponsorStore.toggleUpWhitelist(context, targetMid, targetName)
                        isUpWhitelisted = nowWhitelisted
                        AppStatusPillBus.showOrToast(
                            context,
                            context.getString(
                                if (nowWhitelisted) R.string.w9v_sponsor_whitelist_added
                                else R.string.w9v_sponsor_whitelist_removed
                            )
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        AppStatusPillBus.showOrToast(
                            context,
                            error.toUserFriendlyMessage(context.getString(R.string.w9v_sponsor_local_action_failed))
                        )
                    }
                }
            },
            onVote = { segmentId, voteType -> submit(segmentId, voteType = voteType) },
            onChangeCategory = { segmentId, category -> submit(segmentId, category = category) },
        )
    }
}
