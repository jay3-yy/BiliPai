package com.android.purebilibili.feature.live

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.data.model.response.LiveContributionRankItem
import com.android.purebilibili.data.repository.LiveContributionRankType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val NeutralLiveAmbientSeed = Color(0xFF5A6278)
private val LiveHeaderChipSurface = Color(0x9930323B)
private val LiveRankRingColors = listOf(Color(0xFFFFDC83), Color(0xFFD9DCEB), Color(0xFFEAB38E))

/**
 * 直播间主播关注胶囊按钮：统一复用主题主色与 48dp 无障碍触控高度。
 */
@Composable
internal fun LiveFollowChip(
    isFollowing: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(if (isFollowing) R.string.w14_following else R.string.w14_follow)
    val containerColor = if (isFollowing) {
        Color.White.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.primary
    }
    val contentColor = if (isFollowing) {
        Color.White.copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    val touchHeight = if (compact) 34.dp else 48.dp
    val pillHeight = if (compact) 28.dp else 30.dp
    Box(
        modifier = modifier
            .heightIn(min = touchHeight)
            .appElasticPress(enabled = true)
            .clickable(
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = label
                selected = isFollowing
                stateDescription = label
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(pillHeight)
                .clip(CircleShape)
                .background(containerColor)
                .padding(horizontal = if (compact) 10.dp else 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppText(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isFollowing) FontWeight.Medium else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

/**
 * 竖屏直播全屏底画上的上下渐变暗角：保证顶栏、悬浮聊天与底栏在亮画面上保持高对比度。
 */
@Composable
internal fun LiveVerticalOverlayScrims(
    topScrimHeight: Dp,
    bottomScrimHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (topScrimHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(topScrimHeight)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.68f),
                            0.55f to Color.Black.copy(alpha = 0.28f),
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }
        if (bottomScrimHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottomScrimHeight)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.32f to Color.Black.copy(alpha = 0.28f),
                            0.72f to Color.Black.copy(alpha = 0.62f),
                            1f to Color.Black.copy(alpha = 0.80f),
                        ),
                    ),
            )
        }
    }
}

/**
 * 按每通道高四位聚类抽取封面主色，忽略过暗、过亮和低饱和像素。
 */
internal fun extractLiveRoomAmbientRgb(pixels: IntArray): Int? {
    val weights = LongArray(4096)
    var bestBin = -1
    for (pixel in pixels) {
        if ((pixel ushr 24) < 128) continue
        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF
        val maxChannel = maxOf(r, g, b)
        val minChannel = minOf(r, g, b)
        val chroma = maxChannel - minChannel
        if (chroma < 12 || maxChannel < 36 || minChannel > 228) continue
        val bin = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
        weights[bin] += chroma.toLong() + 24L
        if (bestBin < 0 || weights[bin] > weights[bestBin]) {
            bestBin = bin
        }
    }
    if (bestBin < 0) return null
    return 0xFF080808.toInt() or
        ((bestBin and 0xF00) shl 12) or
        ((bestBin and 0x0F0) shl 8) or
        ((bestBin and 0x00F) shl 4)
}

@Composable
internal fun rememberLiveRoomAmbientSeed(
    coverUrl: String,
    enabled: Boolean,
): Color {
    val context = LocalContext.current
    val reduceMotion = rememberSystemReduceMotion()
    var seed by remember(coverUrl, enabled) { mutableStateOf(NeutralLiveAmbientSeed) }
    LaunchedEffect(coverUrl, enabled) {
        if (!enabled || coverUrl.isBlank()) {
            seed = NeutralLiveAmbientSeed
            return@LaunchedEffect
        }
        val fixedUrl = com.android.purebilibili.core.util.FormatUtils.fixImageUrl(coverUrl)
        val resolved = try {
            val request = ImageRequest.Builder(context)
                .data(fixedUrl)
                .size(64, 64)
                .allowHardware(false)
                .build()
            val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult
            val bitmap = (result?.image as? BitmapImage)?.bitmap
            if (bitmap == null || bitmap.isRecycled) {
                NeutralLiveAmbientSeed
            } else {
                withContext(Dispatchers.Default) {
                    val sample = android.graphics.Bitmap.createScaledBitmap(bitmap, 48, 48, true)
                    try {
                        val pixels = IntArray(48 * 48)
                        sample.getPixels(pixels, 0, 48, 0, 0, 48, 48)
                        val rgb = extractLiveRoomAmbientRgb(pixels) ?: return@withContext NeutralLiveAmbientSeed
                        val hsv = FloatArray(3)
                        android.graphics.Color.colorToHSV(rgb, hsv)
                        Color.hsv(hsv[0], hsv[1].coerceIn(0.26f, 0.68f), 0.78f)
                    } finally {
                        if (sample !== bitmap) sample.recycle()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            NeutralLiveAmbientSeed
        }
        seed = resolved
    }
    return animateColorAsState(
        targetValue = seed,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 360),
        label = "liveRoomAmbientSeed",
    ).value
}

internal fun Modifier.liveRoomAmbientGlow(seed: Color): Modifier = drawWithCache {
    val radius = size.maxDimension.coerceAtLeast(1f)
    fun bloom(x: Float, y: Float, spread: Float, intensity: Float) = Brush.radialGradient(
        0f to seed.copy(alpha = intensity),
        0.48f to seed.copy(alpha = intensity * 0.5f),
        1f to Color.Transparent,
        center = Offset(size.width * x, size.height * y),
        radius = radius * spread,
    )
    val upper = bloom(0.08f, 0.22f, 0.62f, 0.32f)
    val lower = bloom(0.96f, 0.58f, 0.50f, 0.22f)
    val edge = bloom(0.12f, 0.92f, 0.34f, 0.12f)
    onDrawBehind {
        drawRect(Color.Black)
        drawRect(upper)
        drawRect(lower)
        drawRect(edge)
    }
}

/**
 * 顶栏右侧高能观众头像叠层 + 人数胶囊：根据可用宽度与字体缩放分级降级显示 0..3 个头像。
 */
@Composable
internal fun LiveHeaderAudiencePill(
    viewers: List<LiveContributionRankItem>,
    avatarLimit: Int,
    onlineBadgeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleViewers = remember(viewers, avatarLimit) {
        if (avatarLimit <= 0) emptyList() else viewers.take(avatarLimit)
    }
    if (visibleViewers.isEmpty() && onlineBadgeText.isBlank()) return
    val cd = stringResource(R.string.w12_live_high_energy_rank)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .appElasticPress(enabled = true)
            .clickable(role = Role.Button, onClickLabel = cd, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = if (onlineBadgeText.isNotBlank()) "$cd $onlineBadgeText" else cd
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((-6).dp),
    ) {
        visibleViewers.forEachIndexed { index, viewer ->
            val ringColor = LiveRankRingColors.getOrElse(index) { LiveRankRingColors.last() }
            Box(modifier = Modifier.size(28.dp)) {
                PageAwareAsyncImage(
                    model = com.android.purebilibili.core.util.FormatUtils.fixImageUrl(viewer.face),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(LiveHeaderChipSurface)
                        .border(1.dp, ringColor, CircleShape),
                )
                val rankNumber = viewer.rank.takeIf { it > 0 } ?: (index + 1)
                AppText(
                    text = rankNumber.toString(),
                    color = Color.Black,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 10.sp),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 2.dp)
                        .background(ringColor, CircleShape)
                        .padding(horizontal = 3.dp),
                )
            }
        }
        if (onlineBadgeText.isNotBlank()) {
            Box(
                modifier = Modifier
                    .heightIn(min = 28.dp)
                    .clip(CircleShape)
                    .background(LiveHeaderChipSurface)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = onlineBadgeText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 72.dp),
                )
            }
        }
    }
}

/**
 * 竖屏直播间顶栏下方的快捷胶囊行：直达在线榜、日榜、活跃红包与更多直播抽屉。
 */
@Composable
internal fun LiveQuickChipsRow(
    showRankShortcuts: Boolean,
    showMoreRooms: Boolean,
    redPocketText: String?,
    onOpenRank: (LiveContributionRankType) -> Unit,
    onOpenRedPocket: (() -> Unit)?,
    onOpenMoreRooms: () -> Unit,
    modifier: Modifier = Modifier,
    onlineCountBadge: String = "",
    metaContent: (@Composable RowScope.() -> Unit)? = null,
) {
    if (!showRankShortcuts && !showMoreRooms && redPocketText.isNullOrBlank() && metaContent == null) return
    val onlineLabel = if (onlineCountBadge.isNotBlank()) {
        "${LiveContributionRankType.ONLINE.title} $onlineCountBadge"
    } else {
        LiveContributionRankType.ONLINE.title
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showRankShortcuts) {
            LiveCompactHeaderChip(
                label = onlineLabel,
                onClick = { onOpenRank(LiveContributionRankType.ONLINE) },
            )
        }
        if (!redPocketText.isNullOrBlank() && onOpenRedPocket != null) {
            LiveCompactHeaderChip(
                label = redPocketText,
                onClick = onOpenRedPocket,
                leadingIcon = {
                    AppIcon(
                        imageVector = Icons.Outlined.CardGiftcard,
                        contentDescription = null,
                        tint = LiveRankRingColors[0],
                        modifier = Modifier.size(13.dp),
                    )
                },
            )
        }
        if (metaContent != null) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                metaContent()
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (showMoreRooms) {
            LiveCompactHeaderChip(
                label = stringResource(R.string.w12_live_more_rooms),
                onClick = onOpenMoreRooms,
                trailingIcon = {
                    AppIcon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun LiveCompactHeaderChip(
    label: String,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .appElasticPress(enabled = true)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(26.dp)
                .clip(CircleShape)
                .background(LiveHeaderChipSurface)
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            leadingIcon?.invoke()
            AppText(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            trailingIcon?.invoke()
        }
    }
}
