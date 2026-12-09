package com.android.purebilibili.feature.space

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.MediaContrastPalette
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppCoinIcon
import com.android.purebilibili.core.ui.rememberAppCommentIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.rememberAppVisibilityOnIcon
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.LocalizedFormatUtils
import com.android.purebilibili.data.model.response.SpaceArticleItem
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import kotlin.math.roundToInt

/**
 * 空间图文瀑布流卡片。封面按原图比例占满所在列，计数叠在封面上，正文跟在图下。
 */
@Composable
internal fun SpaceOpusWaterfallCard(
    article: SpaceArticleItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val target = when (val action = resolveSpaceArticleClickAction(article)) {
        is SpaceDynamicClickAction.OpenArticle -> BiliPaiNavKey.ArticleDetail(action.articleId, action.title)
        is SpaceDynamicClickAction.OpenDynamicDetail -> BiliPaiNavKey.DynamicDetail(action.dynamicId)
        else -> null
    }
    val shape = AppShapes.container(ContainerLevel.Card)
    val container = target?.let {
        com.android.purebilibili.core.ui.rememberNativeCardContainerTransition(
            target = it,
            onClick = onClick,
            cornerRadius = AppShapes.containerCornerDp(ContainerLevel.Card),
        )
    }
    val openCard = container?.onClick ?: onClick
    val darkTheme = isAppInDarkTheme()
    val cover = remember(article, darkTheme) { resolveSpaceOpusCover(article, darkTheme) }
    val frame = remember(cover?.width, cover?.height) {
        resolveSpaceOpusCoverFrame(cover?.width ?: 0, cover?.height ?: 0)
    }
    val body = remember(article.title, article.summary) { resolveSpaceOpusCardText(article) }
    val lfmtContext = LocalContext.current
    val stat = remember(article, lfmtContext) {
        resolveSpaceOpusCardStat(article) { LocalizedFormatUtils.formatStat(lfmtContext, it) }
    }
    AppSurface(
        onClick = openCard,
        modifier = modifier
            .fillMaxWidth()
            .then(container?.modifier ?: Modifier)
            .clip(shape),
        shape = shape,
        color = AppSurfaceTokens.cardContainer(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (cover != null) {
                SpaceOpusCover(
                    url = cover.url,
                    frame = frame,
                    stat = stat,
                )
            }
            if (body.isNotEmpty()) {
                AppText(
                    text = body,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = resolveSpaceOpusTitleMaxLines(hasCover = cover != null),
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (cover == null) {
                AppText(
                    text = stringResource(R.string.w14_spc_article_opus),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = resolveSpaceOpusTitleMaxLines(hasCover = false),
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (cover == null && stat != null) {
                SpaceOpusStatRow(
                    stat = stat,
                    onCover = false,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun SpaceOpusCover(
    url: String,
    frame: SpaceOpusCoverFrame,
    stat: SpaceOpusCardStat?,
) {
    val context = LocalContext.current
    val decodeWidth = 480
    val decodeHeight = (decodeWidth * frame.heightOverWidth).roundToInt().coerceIn(320, 1296)
    val imageRequest = remember(context, url, decodeWidth, decodeHeight) {
        val sizedUrl = FormatUtils.buildSizedImageUrl(url, width = decodeWidth)
        ImageRequest.Builder(context)
            .data(sizedUrl)
            .size(decodeWidth, decodeHeight)
            .crossfade(false)
            .build()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f / frame.heightOverWidth)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        PageAwareAsyncImage(
            model = imageRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = if (frame.alignToTop) Alignment.TopCenter else Alignment.Center,
            dimInDarkTheme = true,
            modifier = Modifier.fillMaxSize(),
        )
        if (stat != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MediaContrastPalette.Scrim.copy(alpha = 0f),
                                MediaContrastPalette.Scrim.copy(alpha = 0.54f),
                            ),
                        ),
                    ),
            )
            SpaceOpusStatRow(
                stat = stat,
                onCover = true,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun SpaceOpusStatRow(
    stat: SpaceOpusCardStat,
    onCover: Boolean,
    modifier: Modifier = Modifier,
) {
    val description = when (stat.kind) {
        SpaceOpusStatKind.LIKE -> stringResource(R.string.w14_spc_likes_fmt, stat.text)
        SpaceOpusStatKind.PLAY -> stringResource(R.string.w9v_stat_views_fmt, stat.text)
        SpaceOpusStatKind.READ -> stringResource(R.string.w14_spc_reads_fmt, stat.text)
        else -> stat.text
    }
    val tint = if (onCover) MediaContrastPalette.Foreground else AppContentColors.secondaryText()
    val icon = when (stat.kind) {
        SpaceOpusStatKind.LIKE -> rememberAppLikeIcon()
        SpaceOpusStatKind.PLAY -> rememberAppPlayIcon()
        SpaceOpusStatKind.READ -> rememberAppVisibilityOnIcon()
        SpaceOpusStatKind.COMMENT -> rememberAppCommentIcon()
        SpaceOpusStatKind.FAVORITE -> rememberAppBookmarkIcon()
        SpaceOpusStatKind.COIN -> rememberAppCoinIcon()
        SpaceOpusStatKind.OTHER -> null
    }
    val textStyle = MaterialTheme.typography.bodySmall
    val coverTextStyle = remember(textStyle) {
        textStyle.copy(
            shadow = Shadow(
                color = MediaContrastPalette.Scrim.copy(alpha = 0.55f),
                offset = Offset(0f, 1f),
                blurRadius = 3.2f,
            ),
        )
    }
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (icon != null) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(12.dp),
            )
        }
        AppText(
            text = stat.text,
            color = tint,
            style = if (onCover) coverTextStyle else textStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 空间图文文集。封面在上，标题和副标题各一行，按列排开而不是整行横条。
 */
@Composable
internal fun SpaceOpusCollectionCard(
    title: String,
    subtitle: String,
    cover: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    collectionTarget: BiliPaiNavKey.ArticleCollection? = null,
) {
    val shape = AppShapes.container(ContainerLevel.Card)
    val navigation = collectionTarget?.let { rememberSystemWindowNavigationControl(it, shape, onClick) }
    val openCard = navigation?.onClick ?: onClick
    AppSurface(
        onClick = openCard,
        modifier = modifier
            .fillMaxWidth()
            .then(navigation?.modifier ?: Modifier)
            .clip(shape),
        shape = shape,
        color = AppSurfaceTokens.cardContainer(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(SPACE_OPUS_COLLECTION_COVER_ASPECT_RATIO)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (cover.isNotBlank()) {
                    val context = LocalContext.current
                    val imageRequest = remember(context, cover) {
                        ImageRequest.Builder(context)
                            .data(FormatUtils.buildSizedImageUrl(cover, width = 480, height = 560))
                            .size(480, 560)
                            .crossfade(false)
                            .build()
                    }
                    PageAwareAsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        dimInDarkTheme = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            AppText(
                text = title,
                modifier = Modifier.padding(
                    start = 4.dp,
                    top = 4.dp,
                    end = 4.dp,
                    bottom = if (subtitle.isBlank()) 4.dp else 0.dp,
                ),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                AppText(
                    text = subtitle,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
