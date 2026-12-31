package com.android.purebilibili.feature.home

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.android.purebilibili.core.store.RecommendationBlockField
import com.android.purebilibili.feature.home.components.BlockCreatorMode
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.zIndex
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.video.share.VideoSharePayload
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop

/** 预览、分享和封面保存的动作留在独立宿主，导航只通过视频点击回调上交。 */
@Composable
internal fun HomeVideoPreviewHost(
    viewModel: HomeViewModel,
    targetVideoItemState: MutableState<VideoItem?>,
    pendingVideoShare: MutableState<VideoSharePayload?>,
    currentCategory: HomeCategory,
    downloadSelection: HomeDownloadSelection,
    onVideoClick: (HomeVideoClickRequest) -> Unit,
    onDismissVideoCallback: (VideoItem) -> Unit,
    hazeState: HazeState?,
    miuixBackdrop: Backdrop?,
    backgroundBlurEnabled: Boolean,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val overlayMotionSpec = remember { resolveHomeOverlayMotionSpec() }
    var editingField by rememberSaveable { mutableStateOf<RecommendationBlockField?>(null) }
    var editingValue by rememberSaveable { mutableStateOf("") }
    var pendingZoneVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingTagVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingBlockVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingBlockCreatorMode by remember { mutableStateOf(BlockCreatorMode.LOCAL_AND_REMOTE) }
    com.android.purebilibili.feature.video.share.VideoShareSheetHost(
        payload = pendingVideoShare.value,
        onDismiss = { pendingVideoShare.value = null },
    )

    // [Feature] Video Preview Overlay with Same-Window Spatial Lift (cards spring from source bounds inside VideoPreviewDialog)
    androidx.compose.animation.AnimatedVisibility(
        visible = targetVideoItemState.value != null,
        enter = fadeIn(tween(overlayMotionSpec.previewOverlayFadeDurationMillis)),
        exit = fadeOut(tween(overlayMotionSpec.previewOverlayFadeDurationMillis)) + scaleOut(
            targetScale = 0.94f,
            animationSpec = tween(
                overlayMotionSpec.previewOverlayScaleDurationMillis,
                easing = AppMotionEasing.M1Standard
            )
        ),
        modifier = Modifier.fillMaxSize().zIndex(100f) // Ensure on top
    ) {
        val item = targetVideoItemState.value
        if (item != null) {
            com.android.purebilibili.feature.home.components.VideoPreviewDialog(
                video = item,
                onDismiss = { targetVideoItemState.value = null },
                onPlay = {
                    onVideoClick(
                        HomeVideoClickRequest(
                            bvid = item.bvid,
                            cid = item.cid,
                            coverUrl = item.pic,
                            title = item.title,
                            isVerticalVideo = item.resolveIsVerticalForNavigation(),
                            source = HomeVideoClickSource.PREVIEW,
                            sourceRoute = resolveHomeCategoryVideoSourceRoute(currentCategory),
                        )
                    )
                    targetVideoItemState.value = null
                },
                onWatchLater = {
                    viewModel.addToWatchLater(item.bvid, resolveWatchLaterAid(item))
                    targetVideoItemState.value = null
                },
                onDownloadVideo = if (item.supportsFeedDownload()) {
                    { downloadSelection.openSingle(item) }
                } else null,
                onStartBatchDownload = if (item.supportsFeedDownload()) {
                    { downloadSelection.start(item) }
                } else null,
                onSaveCover = {
                    val coverUrl = com.android.purebilibili.core.util.FormatUtils.fixImageUrl(item.pic)
                    if (coverUrl.isBlank()) {
                        com.android.purebilibili.core.ui.AppStatusPillBus.warning(context.getString(com.android.purebilibili.R.string.w8h_cover_url_missing))
                        targetVideoItemState.value = null
                    } else {
                        com.android.purebilibili.core.ui.AppStatusPillBus.loading("正在保存封面…", replaceKey = "save_cover")
                        coroutineScope.launch {
                            val success = com.android.purebilibili.feature.download.DownloadManager
                                .saveImageToGallery(context, coverUrl, item.title)
                            if (success) {
                                com.android.purebilibili.core.ui.AppStatusPillBus.success(context.getString(com.android.purebilibili.R.string.w8h_cover_saved), replaceKey = "save_cover")
                            } else {
                                com.android.purebilibili.core.ui.AppStatusPillBus.error(context.getString(com.android.purebilibili.R.string.w8h_cover_save_failed), replaceKey = "save_cover")
                            }
                        }
                        targetVideoItemState.value = null
                    }
                },
                onShare = {
                    pendingVideoShare.value = com.android.purebilibili.feature.video.share.buildVideoSharePayload(
                        title = item.title,
                        bvid = item.bvid,
                        coverUrl = item.pic,
                    )
                    targetVideoItemState.value = null
                },
                onNotInterested = { onDismissVideoCallback(item) },
                onRecommendationBlock = if (currentCategory == HomeCategory.RECOMMEND) {
                    { field ->
                        editingValue = field.prefill(item)
                        editingField = field
                    }
                } else null,
                onZoneBlock = if (currentCategory == HomeCategory.RECOMMEND) {
                    { pendingZoneVideo = item }
                } else null,
                onTagBlock = if (currentCategory == HomeCategory.RECOMMEND) {
                    { pendingTagVideo = item }
                } else null,
                onBlockCreator = { mode ->
                    pendingBlockVideo = item
                    pendingBlockCreatorMode = mode
                    targetVideoItemState.value = null
                },
                onGetPreviewUrl = { bvid, cid -> viewModel.getPreviewVideoUrl(bvid, cid) },
                hazeState = hazeState,
                miuixBackdrop = miuixBackdrop,
                backgroundBlurEnabled = backgroundBlurEnabled,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    editingField?.let { field ->
        RecommendationBlockEditor(field, editingValue, quick = true) {
            editingField = null
            editingValue = ""
        }
    }

    pendingZoneVideo?.let { video ->
        RecommendationZoneBlockDialog(video = video) {
            pendingZoneVideo = null
        }
    }

    pendingTagVideo?.let { video ->
        RecommendationTagBlockDialog(video = video) {
            pendingTagVideo = null
        }
    }

    pendingBlockVideo?.let { video ->
        AppAlertDialog(
            onDismissRequest = { pendingBlockVideo = null },
            title = { AppText(stringResource(R.string.w8h_block_up_title)) },
            text = { AppText(stringResource(R.string.w8h_block_up_confirm, video.owner.name)) },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    onClick = {
                        val mode = pendingBlockCreatorMode
                        pendingBlockVideo = null
                        if (mode == BlockCreatorMode.LOCAL_ONLY) viewModel.blockCreatorLocally(video)
                        else viewModel.blockCreator(video)
                    }
                ) {
                    AppText(
                        stringResource(
                            if (pendingBlockCreatorMode == BlockCreatorMode.LOCAL_ONLY) {
                                R.string.rec_block_local_only
                            } else {
                                R.string.rec_block_local_and_remote
                            }
                        )
                    )
                }
            },
            dismissButton = {
                com.android.purebilibili.core.ui.AppDialogAction(onClick = { pendingBlockVideo = null }) {
                    AppText(stringResource(R.string.w8h_cancel))
                }
            }
        )
    }
}
