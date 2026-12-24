package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.crossfade
import coil3.size.Size as CoilSize
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.playback.policy.resolveAbLoopProgressFractions
import com.android.purebilibili.feature.video.ui.overlay.FilmstripTileLayout
import com.android.purebilibili.feature.video.ui.overlay.resolveActiveChapterLabelAtPosition
import com.android.purebilibili.feature.video.ui.overlay.resolveFilmstripDimensions
import com.android.purebilibili.feature.video.ui.overlay.resolveFilmstripStepMs
import com.android.purebilibili.feature.video.ui.overlay.resolveProgressFraction
import com.android.purebilibili.feature.video.ui.overlay.resolveSponsorProgressBarMarkers
import com.android.purebilibili.feature.video.ui.overlay.resolveVisibleFilmstripTiles
import kotlinx.coroutines.CancellationException
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private const val MAX_CACHED_FILMSTRIP_SHEETS = 6
private val FILMSTRIP_PILL_BG = Color(0xBA141418)
private val FILMSTRIP_STRIP_BG = Color(0xE60B0B0F)
private val FILMSTRIP_TILE_PLACEHOLDER = Color(0xFF1C1C23)
private val FILMSTRIP_AB_LOOP_COLOR = Color(0xFF4FC3F7)

/**
 * 精准时间轴横向缩略图胶片带（Fine Scrubbing）：
 * - 上方居中悬浮时间胶囊（等宽数字、相对偏移、取消跳转/章节提示）
 * - 紧贴胶片带顶边的全宽全局进度条（含缓冲、章节刻度、高能/空降与拖动起点标记）
 * - 满宽无缝连续滚动缩略图胶片带（单 Canvas 像素级平滑滚动 + 居中白色指针线）
 * - 无雪碧图时以同结构连续滚动时间刻度尺平滑降级
 */
@Composable
internal fun SeekPreviewFilmstrip(
    videoshotData: VideoshotData?,
    targetPositionMs: Long,
    currentPositionMs: Long,
    durationMs: Long,
    statusLabel: String?,
    modifier: Modifier = Modifier,
    bufferedPositionMs: Long = 0L,
    originPositionMs: Long = -1L,
    primaryColor: Color = Color(0xFFFB7299),
    bufferedTrackColor: Color = Color.White.copy(alpha = 0.42f),
    inactiveTrackColor: Color = Color.White.copy(alpha = 0.26f),
    viewPoints: List<ViewPoint> = emptyList(),
    sponsorMarkers: List<SponsorProgressMarker> = emptyList(),
    abLoopPointAMs: Long? = null,
    abLoopPointBMs: Long? = null,
    videoAspectRatio: Float? = null,
) {
    com.android.purebilibili.feature.video.screen.VideoUiWorkConsumerEffect(
        com.android.purebilibili.feature.video.playback.policy.VideoUiWorkKind.SEEK_PREVIEW,
    )

    val activeChapterLabel = remember(viewPoints, targetPositionMs) {
        resolveActiveChapterLabelAtPosition(viewPoints, targetPositionMs)
    }
    val deltaSeconds = (targetPositionMs - currentPositionMs) / 1000L

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val density = LocalDensity.current
        val containerWidthDp = maxWidth.value
        val dimensions = remember(containerWidthDp, videoshotData, videoAspectRatio) {
            resolveFilmstripDimensions(
                containerWidthDp = containerWidthDp,
                videoshotData = videoshotData,
                videoAspectRatio = videoAspectRatio,
            )
        }
        val stripWidthPx = with(density) { maxWidth.toPx() }
        val tileWidthPx = with(density) { dimensions.tileWidthDp.dp.toPx() }
        val stepMs = remember(durationMs, videoshotData) {
            resolveFilmstripStepMs(durationMs = durationMs, videoshotData = videoshotData)
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!activeChapterLabel.isNullOrBlank()) {
                AppText(
                    text = activeChapterLabel,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.65f),
                            offset = Offset(0f, 1f),
                            blurRadius = 4f,
                        ),
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 4.dp),
                )
            }

            FilmstripTimePill(
                targetPositionMs = targetPositionMs,
                deltaSeconds = deltaSeconds,
                statusLabel = statusLabel,
                accentColor = primaryColor,
            )

            Spacer(modifier = Modifier.height(7.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 4.dp, bottomEnd = 4.dp)),
            ) {
                FilmstripGlobalProgressTrack(
                    targetPositionMs = targetPositionMs,
                    bufferedPositionMs = bufferedPositionMs,
                    originPositionMs = originPositionMs,
                    durationMs = durationMs,
                    primaryColor = primaryColor,
                    bufferedTrackColor = bufferedTrackColor,
                    inactiveTrackColor = inactiveTrackColor,
                    viewPoints = viewPoints,
                    sponsorMarkers = sponsorMarkers,
                    abLoopPointAMs = abLoopPointAMs,
                    abLoopPointBMs = abLoopPointBMs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                )

                if (videoshotData != null && videoshotData.isValid && durationMs > 0L) {
                    FilmstripSpriteCanvas(
                        videoshotData = videoshotData,
                        targetPositionMs = targetPositionMs,
                        durationMs = durationMs,
                        stripWidthPx = stripWidthPx,
                        tileWidthPx = tileWidthPx,
                        stepMs = stepMs,
                        videoAspectRatio = videoAspectRatio,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(dimensions.stripHeightDp.dp),
                    )
                } else {
                    FilmstripPrecisionRulerCanvas(
                        targetPositionMs = targetPositionMs,
                        durationMs = durationMs,
                        tileWidthPx = tileWidthPx,
                        stepMs = stepMs,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(dimensions.stripHeightDp.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilmstripTimePill(
    targetPositionMs: Long,
    deltaSeconds: Long,
    statusLabel: String?,
    accentColor: Color,
) {
    val deltaText = when {
        deltaSeconds > 0L -> "+${deltaSeconds}s"
        deltaSeconds < 0L -> "${deltaSeconds}s"
        else -> null
    }
    val hasStatus = !statusLabel.isNullOrBlank()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .playerFeedbackSurface(RoundedCornerShape(50), FILMSTRIP_PILL_BG)
            .border(
                width = 0.5.dp,
                color = if (hasStatus) accentColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
            )
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        PlayerFeedbackNumber(
            value = targetPositionMs / 1000L,
            text = FormatUtils.formatDuration((targetPositionMs / 1000L).coerceAtLeast(0L).toInt()),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        if (deltaText != null) {
            Spacer(modifier = Modifier.width(6.dp))
            PlayerFeedbackNumber(
                value = deltaSeconds,
                text = deltaText,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }
        if (hasStatus) {
            Spacer(modifier = Modifier.width(6.dp))
            AppText(
                text = "· $statusLabel",
                color = accentColor.copy(alpha = 0.95f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }
    }
}

@Composable
private fun FilmstripGlobalProgressTrack(
    targetPositionMs: Long,
    bufferedPositionMs: Long,
    originPositionMs: Long,
    durationMs: Long,
    primaryColor: Color,
    bufferedTrackColor: Color,
    inactiveTrackColor: Color,
    viewPoints: List<ViewPoint>,
    sponsorMarkers: List<SponsorProgressMarker>,
    abLoopPointAMs: Long?,
    abLoopPointBMs: Long?,
    modifier: Modifier = Modifier,
) {
    val resolvedSponsorMarkers = remember(durationMs, sponsorMarkers) {
        resolveSponsorProgressBarMarkers(durationMs = durationMs, markers = sponsorMarkers)
    }
    val chapterFractions = remember(durationMs, viewPoints) {
        if (durationMs <= 0L) emptyList()
        else viewPoints.mapNotNull { point ->
            resolveProgressFraction(point.fromMs, durationMs).takeIf { it in 0.01f..0.99f }
        }
    }
    val (abStartFraction, abEndFraction) = remember(abLoopPointAMs, abLoopPointBMs, durationMs) {
        resolveAbLoopProgressFractions(abLoopPointAMs, abLoopPointBMs, durationMs)
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // 底轨
        drawRect(color = inactiveTrackColor, size = Size(w, h))

        // 缓冲轨
        val bufferedFraction = resolveProgressFraction(bufferedPositionMs, durationMs)
        if (bufferedFraction > 0f) {
            drawRect(color = bufferedTrackColor, size = Size(w * bufferedFraction, h))
        }

        // 已播放/目标进度轨
        val progressFraction = resolveProgressFraction(targetPositionMs, durationMs)
        if (progressFraction > 0f) {
            drawRect(color = primaryColor, size = Size(w * progressFraction, h))
        }

        // 空降片段色条
        resolvedSponsorMarkers.forEach { marker ->
            val startX = w * marker.startFraction
            val endX = w * marker.endFraction
            if (endX > startX) {
                drawRect(
                    color = marker.color,
                    topLeft = Offset(startX, 0f),
                    size = Size(endX - startX, h),
                )
            }
        }

        // A-B 循环区间
        if (abStartFraction != null && abEndFraction != null && abEndFraction > abStartFraction) {
            val startX = w * abStartFraction
            val endX = w * abEndFraction
            drawRect(
                color = FILMSTRIP_AB_LOOP_COLOR.copy(alpha = 0.9f),
                topLeft = Offset(startX, 0f),
                size = Size(endX - startX, h),
            )
        }

        // 章节分隔刻度
        chapterFractions.forEach { fraction ->
            val x = w * fraction
            drawLine(
                color = Color.Black.copy(alpha = 0.55f),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1.5.dp.toPx(),
            )
        }

        // 拖动起点回看标记
        if (originPositionMs >= 0L && durationMs > 0L) {
            val originFraction = resolveProgressFraction(originPositionMs, durationMs)
            val originX = (w * originFraction).coerceIn(1.dp.toPx(), (w - 1.dp.toPx()).coerceAtLeast(1.dp.toPx()))
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(originX - 1.dp.toPx(), 0f),
                size = Size(2.dp.toPx(), h),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            )
        }
    }
}

@Composable
private fun FilmstripSpriteCanvas(
    videoshotData: VideoshotData,
    targetPositionMs: Long,
    durationMs: Long,
    stripWidthPx: Float,
    tileWidthPx: Float,
    stepMs: Long,
    videoAspectRatio: Float?,
    modifier: Modifier = Modifier,
) {
    val visibleTiles = remember(targetPositionMs, durationMs, stripWidthPx, tileWidthPx, stepMs) {
        resolveVisibleFilmstripTiles(
            centerPositionMs = targetPositionMs,
            durationMs = durationMs,
            stripWidthPx = stripWidthPx,
            tileWidthPx = tileWidthPx,
            stepMs = stepMs,
        )
    }

    val tilePreviews = remember(videoshotData, visibleTiles, durationMs) {
        visibleTiles.map { tile ->
            tile to videoshotData.getPreviewInfo(tile.samplePositionMs, durationMs)
        }
    }

    val neededSheetUrls = remember(tilePreviews, videoshotData) {
        val urls = LinkedHashSet<String>(4)
        val visibleIndices = HashSet<Int>(2)
        tilePreviews.forEach { (_, preview) ->
            val rawUrl = preview?.first ?: return@forEach
            urls += normalizeSpriteUrl(rawUrl)
            val sheetIdx = videoshotData.image.indexOf(rawUrl)
            if (sheetIdx >= 0) visibleIndices += sheetIdx
        }
        // 预取相邻雪碧图，跨图拖动零闪烁
        visibleIndices.forEach { idx ->
            videoshotData.image.getOrNull(idx - 1)?.let { urls += normalizeSpriteUrl(it) }
            videoshotData.image.getOrNull(idx + 1)?.let { urls += normalizeSpriteUrl(it) }
        }
        urls.toList()
    }

    val loadedBitmaps = rememberVideoshotSpriteSheetBitmaps(
        videoshotData = videoshotData,
        requestedUrls = neededSheetUrls,
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        drawRect(color = FILMSTRIP_STRIP_BG, size = Size(w, h))

        val expectedSheetWidth = (videoshotData.img_x_size * videoshotData.img_x_len).coerceAtLeast(1)
        val expectedSheetHeight = (videoshotData.img_y_size * videoshotData.img_y_len).coerceAtLeast(1)
        val dividerWidthPx = 0.75.dp.toPx()

        tilePreviews.forEach { (tile, preview) ->
            drawFilmstripTile(
                tile = tile,
                preview = preview,
                videoshotData = videoshotData,
                loadedBitmaps = loadedBitmaps,
                expectedSheetWidth = expectedSheetWidth,
                expectedSheetHeight = expectedSheetHeight,
                fullTileWidthPx = tileWidthPx,
                stripHeightPx = h,
                dividerWidthPx = dividerWidthPx,
                videoAspectRatio = videoAspectRatio,
            )
        }

        drawFilmstripEdgeVignetteAndPlayhead(width = w, height = h)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFilmstripTile(
    tile: FilmstripTileLayout,
    preview: Triple<String, Int, Int>?,
    videoshotData: VideoshotData,
    loadedBitmaps: Map<String, ImageBitmap>,
    expectedSheetWidth: Int,
    expectedSheetHeight: Int,
    fullTileWidthPx: Float,
    stripHeightPx: Float,
    dividerWidthPx: Float,
    videoAspectRatio: Float?,
) {
    val dstLeft = tile.leftPx.roundToInt()
    val dstWidth = tile.widthPx.roundToInt().coerceAtLeast(1)
    val dstHeight = stripHeightPx.roundToInt().coerceAtLeast(1)
    val bitmap = preview?.first?.let { loadedBitmaps[normalizeSpriteUrl(it)] }

    if (bitmap != null) {
        val (_, spriteOffsetX, spriteOffsetY) = preview
        val scaleX = bitmap.width.toFloat() / expectedSheetWidth.toFloat()
        val scaleY = bitmap.height.toFloat() / expectedSheetHeight.toFloat()
        val rawCellWidth = (videoshotData.img_x_size * scaleX).roundToInt().coerceAtLeast(1)
        val rawCellHeight = (videoshotData.img_y_size * scaleY).roundToInt().coerceAtLeast(1)
        val cellLeft = (spriteOffsetX * scaleX).roundToInt().coerceIn(0, (bitmap.width - 1).coerceAtLeast(0))
        val cellTop = (spriteOffsetY * scaleY).roundToInt().coerceIn(0, (bitmap.height - 1).coerceAtLeast(0))
        val clampedCellWidth = rawCellWidth.coerceIn(1, (bitmap.width - cellLeft).coerceAtLeast(1))
        val clampedCellHeight = rawCellHeight.coerceIn(1, (bitmap.height - cellTop).coerceAtLeast(1))

        // 竖屏视频的 16:9 雪碧图左右含黑边：先按视频实际比例裁去黑边，再按目标帧格居中裁切。
        val contentCrop = resolveSeekPreviewSourceCrop(
            sourceWidthPx = clampedCellWidth,
            sourceHeightPx = clampedCellHeight,
            videoAspectRatio = videoAspectRatio,
        )
        val contentLeft = (cellLeft + contentCrop.offsetX).coerceIn(0, (bitmap.width - 1).coerceAtLeast(0))
        val contentTop = (cellTop + contentCrop.offsetY).coerceIn(0, (bitmap.height - 1).coerceAtLeast(0))
        val contentWidth = contentCrop.width.coerceIn(1, (bitmap.width - contentLeft).coerceAtLeast(1))
        val contentHeight = contentCrop.height.coerceIn(1, (bitmap.height - contentTop).coerceAtLeast(1))

        val targetAspect = (fullTileWidthPx / stripHeightPx.coerceAtLeast(1f)).coerceAtLeast(0.1f)
        val sourceAspect = contentWidth.toFloat() / contentHeight.toFloat()
        val cropW: Int
        val cropH: Int
        val cropX: Int
        val cropY: Int
        if (sourceAspect > targetAspect) {
            cropH = contentHeight
            cropW = (contentHeight * targetAspect).roundToInt().coerceIn(1, contentWidth)
            cropX = contentLeft + (contentWidth - cropW) / 2
            cropY = contentTop
        } else {
            cropW = contentWidth
            cropH = (contentWidth / targetAspect).roundToInt().coerceIn(1, contentHeight)
            cropX = contentLeft
            cropY = contentTop + (contentHeight - cropH) / 2
        }

        // 末尾不足整格的最后一帧按比例截断源宽度，避免画面挤压
        val widthFraction = (tile.widthPx / fullTileWidthPx.coerceAtLeast(1f)).coerceIn(0.05f, 1f)
        val finalSrcW = (cropW * widthFraction).roundToInt().coerceIn(1, (bitmap.width - cropX).coerceAtLeast(1))

        drawImage(
            image = bitmap,
            srcOffset = IntOffset(cropX, cropY),
            srcSize = IntSize(finalSrcW, cropH),
            dstOffset = IntOffset(dstLeft, 0),
            dstSize = IntSize(dstWidth, dstHeight),
        )
    } else {
        drawRect(
            color = FILMSTRIP_TILE_PLACEHOLDER,
            topLeft = Offset(tile.leftPx, 0f),
            size = Size(tile.widthPx, stripHeightPx),
        )
    }

    // 帧间极细分隔线，增强帧边界清晰度同时保持胶片带整体无缝感
    drawLine(
        color = Color.Black.copy(alpha = 0.28f),
        start = Offset(tile.leftPx, 0f),
        end = Offset(tile.leftPx, stripHeightPx),
        strokeWidth = dividerWidthPx,
    )
}

@Composable
private fun FilmstripPrecisionRulerCanvas(
    targetPositionMs: Long,
    durationMs: Long,
    tileWidthPx: Float,
    stepMs: Long,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = remember {
        TextStyle(
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        drawRect(color = FILMSTRIP_STRIP_BG, size = Size(w, h))

        if (durationMs > 0L && stepMs > 0L && tileWidthPx > 0f) {
            val safeCenterMs = targetPositionMs.coerceIn(0L, durationMs)
            val subDivisions = 5
            val subStepMs = (stepMs / subDivisions).coerceAtLeast(200L)
            val subStepPx = tileWidthPx / subDivisions.toFloat()
            val centerX = w / 2f
            val exactSubTick = safeCenterMs.toDouble() / subStepMs.toDouble()
            val maxSubTick = floor(durationMs.toDouble() / subStepMs.toDouble()).toInt()
            val halfVisibleTicks = (centerX / subStepPx).toDouble()
            val firstTick = floor(exactSubTick - halfVisibleTicks - 1.0).toInt().coerceAtLeast(0)
            val lastTick = ceil(exactSubTick + halfVisibleTicks + 1.0).toInt().coerceAtMost(maxSubTick)

            val majorTickHeight = h * 0.34f
            val minorTickHeight = h * 0.18f
            val tickBaselineY = h - 6.dp.toPx()

            for (tick in firstTick..lastTick) {
                val x = centerX + ((tick.toDouble() - exactSubTick) * subStepPx).toFloat()
                if (x < -24f || x > w + 24f) continue
                val isMajor = tick % subDivisions == 0
                val tickH = if (isMajor) majorTickHeight else minorTickHeight
                drawLine(
                    color = if (isMajor) Color.White.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.28f),
                    start = Offset(x, tickBaselineY - tickH),
                    end = Offset(x, tickBaselineY),
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                if (isMajor && x in 20f..(w - 20f)) {
                    val tickMs = (tick.toLong() * subStepMs).coerceIn(0L, durationMs)
                    val label = FormatUtils.formatDuration((tickMs / 1000L).toInt())
                    val layoutResult = textMeasurer.measure(label, labelStyle)
                    val textX = x - layoutResult.size.width / 2f
                    val textY = 6.dp.toPx()
                    drawText(
                        textLayoutResult = layoutResult,
                        topLeft = Offset(textX, textY),
                    )
                }
            }
        }

        drawFilmstripEdgeVignetteAndPlayhead(width = w, height = h)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFilmstripEdgeVignetteAndPlayhead(
    width: Float,
    height: Float,
) {
    // 左右边缘轻微暗角过渡
    val fadeWidth = 24.dp.toPx().coerceAtMost(width * 0.16f)
    if (fadeWidth > 1f) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
                startX = 0f,
                endX = fadeWidth,
            ),
            topLeft = Offset.Zero,
            size = Size(fadeWidth, height),
        )
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                startX = width - fadeWidth,
                endX = width,
            ),
            topLeft = Offset(width - fadeWidth, 0f),
            size = Size(fadeWidth, height),
        )
    }

    // 居中白色时间指针线（带轻微暗色描边保证亮画面下依然清晰锐利）
    val centerX = width / 2f
    drawLine(
        color = Color.Black.copy(alpha = 0.55f),
        start = Offset(centerX, 0f),
        end = Offset(centerX, height),
        strokeWidth = 3.5.dp.toPx(),
    )
    drawLine(
        color = Color.White,
        start = Offset(centerX, 0f),
        end = Offset(centerX, height),
        strokeWidth = 2.dp.toPx(),
    )
}

@Composable
private fun rememberVideoshotSpriteSheetBitmaps(
    videoshotData: VideoshotData,
    requestedUrls: List<String>,
): Map<String, ImageBitmap> {
    val context = LocalContext.current
    val cache = remember(videoshotData) { mutableStateMapOf<String, ImageBitmap>() }

    LaunchedEffect(videoshotData, requestedUrls) {
        if (requestedUrls.isEmpty()) return@LaunchedEffect
        val loader = SingletonImageLoader.get(context)
        for (url in requestedUrls) {
            if (url.isBlank() || cache.containsKey(url)) continue
            try {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(CoilSize.ORIGINAL)
                    .crossfade(false)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
                val result = loader.execute(request)
                val bitmap = ((result as? SuccessResult)?.image as? BitmapImage)?.bitmap
                if (bitmap != null) {
                    if (cache.size >= MAX_CACHED_FILMSTRIP_SHEETS) {
                        val evictKey = cache.keys.firstOrNull { it !in requestedUrls }
                        if (evictKey != null) cache.remove(evictKey)
                    }
                    cache[url] = bitmap.asImageBitmap()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // 单张雪碧图加载失败时保留占位块，避免打断拖动
            }
        }
    }

    return cache
}

private fun normalizeSpriteUrl(rawUrl: String): String {
    return if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
}
