package com.android.purebilibili.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.android.purebilibili.core.ui.components.withTabularNumbers
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.OfficialVerifyAvatarBadge
import com.android.purebilibili.core.ui.ProvideAppGlassPopupContentColors
import com.android.purebilibili.core.ui.resolveOfficialVerifyBadge
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuScope
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.UserLevelBadge
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.glassMenuItem
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.popup.appGlassDrawerSurface
import com.android.purebilibili.core.ui.popup.resolveAppGlassSurfaceColor
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.data.model.response.SearchSuggestBadge
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop

/**
 * 官方客户端形态的全宽覆盖式搜索联想页：
 * - 关键词行：历史时钟/放大镜前置图标 + 高亮词 + 角标/推荐理由 + 右侧回填箭头
 * - UP 主直达卡：头像/认证/等级/直播态/粉丝投稿
 * - 番剧/影视直达卡：竖版封面/元信息/评分
 * - 列表拖动时自动收起输入法
 */
@Composable
internal fun SearchSuggestPage(
    suggestions: List<SearchSuggestionUiModel>,
    onKeywordClick: (String) -> Unit,
    onFillQuery: (String) -> Unit,
    onUpDirectClick: (SearchSuggestionUiModel) -> Unit,
    onPgcDirectClick: (SearchSuggestionUiModel) -> Unit,
    modifier: Modifier = Modifier,
    glassEnabled: Boolean = false,
    backdrop: MiuixBackdrop? = null,
    tuning: LiquidGlassTuning? = null,
    darkTheme: Boolean = false,
) {
    if (suggestions.isEmpty()) return
    val keyboardController = LocalSoftwareKeyboardController.current
    val hideImeOnScroll = remember(keyboardController) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && kotlin.math.abs(available.y) > 4f) {
                    keyboardController?.hide()
                }
                return Offset.Zero
            }
        }
    }
    val lowBlurBudgetForced = isLowBlurBudgetForced()
    val surfaceMode = resolveSearchSuggestionSurfaceMode(
        glassEnabled = glassEnabled,
        hasBackdrop = backdrop != null,
        sdkInt = android.os.Build.VERSION.SDK_INT,
        lowBlurBudgetForced = lowBlurBudgetForced,
    )
    val glassActive = surfaceMode == SearchSuggestionSurfaceMode.LIQUID_GLASS
    val resolvedTuning = tuning ?: LocalLiquidGlassRenderConfig.current.tuning
    val surfaceColor = if (glassActive) {
        resolveAppGlassSurfaceColor(
            darkTheme = darkTheme,
            lowBlurBudget = lowBlurBudgetForced,
            interactivePanel = false,
            mediaBackdrop = false,
            tuning = resolvedTuning,
        )
    } else {
        AppSurfaceTokens.surface()
    }
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (glassActive) 0.5f else 0.35f,
    )

    val containerModifier = if (glassActive && backdrop != null) {
        modifier
            .fillMaxSize()
            .appGlassDrawerSurface(
                backdrop = backdrop,
                shape = RectangleShape,
                darkTheme = darkTheme,
                tuning = resolvedTuning,
                forceLowBlurBudget = false,
            )
    } else {
        modifier
            .fillMaxSize()
            .globalWallpaperAwareBackground()
    }

    Box(modifier = containerModifier) {
        val listContent: @Composable () -> Unit = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .responsiveContentWidth()
                    .nestedScroll(hideImeOnScroll)
                    .imePadding(),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                itemsIndexed(
                    items = suggestions,
                    key = { index, item ->
                        "${item.kind.name}:${item.uid ?: 0L}:${item.seasonId ?: 0L}:${item.keyword}:$index"
                    },
                    contentType = { _, item -> item.kind },
                ) { index, item ->
                    when (item.kind) {
                        SearchSuggestionKind.UP_DIRECT -> UpDirectSuggestionRow(
                            item = item,
                            onClick = { onUpDirectClick(item) },
                        )
                        SearchSuggestionKind.PGC_DIRECT -> PgcDirectSuggestionRow(
                            item = item,
                            onClick = { onPgcDirectClick(item) },
                        )
                        SearchSuggestionKind.KEYWORD,
                        SearchSuggestionKind.FOLLOWED_UP -> KeywordSuggestionRow(
                            item = item,
                            onClick = { onKeywordClick(item.keyword) },
                            onFillClick = { onFillQuery(item.keyword) },
                        )
                    }
                    if (index != suggestions.lastIndex) {
                        AppHorizontalDivider(
                            modifier = Modifier.padding(start = 48.dp),
                            color = dividerColor,
                        )
                    }
                }
            }
        }
        if (glassActive) {
            ProvideAppGlassPopupContentColors(surfaceColor) {
                listContent()
            }
        } else {
            listContent()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeywordSuggestionRow(
    item: SearchSuggestionUiModel,
    onClick: () -> Unit,
    onFillClick: (() -> Unit)? = null,
) {
    val inGlassMenu = LocalAppGlassMenuScope.current != null
    val highlightColor = AppContentColors.accent()
    val annotatedTitle = remember(item.richText, item.keyword, highlightColor) {
        buildSuggestionAnnotatedString(
            richText = item.richText,
            fallback = item.keyword,
            highlightColor = highlightColor,
        )
    }
    val showFillAction = item.showFillBackArrow && onFillClick != null
    if (inGlassMenu) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = if (showFillAction) 6.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .glassMenuItem(
                        enabled = true,
                        dismissOnClick = true,
                        onClick = onClick,
                    )
                    .padding(
                        start = 16.dp,
                        end = if (showFillAction) 6.dp else 16.dp,
                        top = 10.dp,
                        bottom = 10.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    imageVector = if (item.isHistory) Icons.Outlined.History else Icons.Rounded.Search,
                    contentDescription = null,
                    tint = AppContentColors.secondaryText().copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = annotatedTitle,
                            color = AppContentColors.primaryText(),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        item.badges.take(2).forEach { badge ->
                            SuggestBadgePill(badge = badge)
                        }
                    }
                    item.subtitle?.takeIf { it.isNotBlank() }?.let { reason ->
                        AppText(
                            text = reason,
                            color = AppContentColors.secondaryText(),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (showFillAction) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .glassMenuItem(
                            enabled = true,
                            dismissOnClick = false,
                            onClick = { onFillClick?.invoke() },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.ArrowUpward,
                        contentDescription = stringResource(R.string.search_suggest_fill_query),
                        tint = AppContentColors.secondaryText().copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = -45f },
                    )
                }
            }
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appActionClickable(role = Role.Button, onClick = onClick)
            .padding(
                start = 16.dp,
                end = if (showFillAction) 6.dp else 16.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            imageVector = if (item.isHistory) Icons.Outlined.History else Icons.Rounded.Search,
            contentDescription = null,
            tint = AppContentColors.secondaryText().copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = annotatedTitle,
                    color = AppContentColors.primaryText(),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                item.badges.take(2).forEach { badge ->
                    SuggestBadgePill(badge = badge)
                }
            }
            item.subtitle?.takeIf { it.isNotBlank() }?.let { reason ->
                AppText(
                    text = reason,
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showFillAction) {
            AppIconButton(
                onClick = { onFillClick?.invoke() },
                modifier = Modifier.size(40.dp),
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.ArrowUpward,
                    contentDescription = stringResource(R.string.search_suggest_fill_query),
                    tint = AppContentColors.secondaryText().copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = -45f },
                )
            }
        }
    }
}

@Composable
internal fun UpDirectSuggestionRow(
    item: SearchSuggestionUiModel,
    onClick: () -> Unit,
) {
    val inGlassMenu = LocalAppGlassMenuScope.current != null
    val highlightColor = AppContentColors.accent()
    val annotatedTitle = remember(item.richText, item.keyword, highlightColor) {
        buildSuggestionAnnotatedString(
            richText = item.richText,
            fallback = item.keyword,
            highlightColor = highlightColor,
        )
    }
    val clickModifier = if (inGlassMenu) {
        Modifier.glassMenuItem(
            enabled = true,
            dismissOnClick = true,
            onClick = onClick,
        )
    } else {
        Modifier.appActionClickable(role = Role.Button, onClick = onClick)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickModifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(40.dp)) {
            if (!item.avatarUrl.isNullOrBlank()) {
                PageAwareAsyncImage(
                    model = item.avatarUrl,
                    contentDescription = item.keyword,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(AppSurfaceTokens.surfaceContainerHigh()),
                )
            }
            val verifyBadge = remember(item.officialVerifyType) {
                resolveOfficialVerifyBadge(item.officialVerifyType)
            }
            if (verifyBadge != null) {
                OfficialVerifyAvatarBadge(
                    badge = verifyBadge,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppText(
                    text = annotatedTitle,
                    color = AppContentColors.primaryText(),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                item.level?.takeIf { it > 0 }?.let { lvl ->
                    UserLevelBadge(level = lvl, isSeniorMember = item.isSeniorMember)
                }
                if (item.isLive) {
                    AppSurface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    ) {
                        AppText(
                            text = stringResource(R.string.search_live_now),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            item.subtitle?.takeIf { it.isNotBlank() }?.let { stats ->
                AppText(
                    text = stats,
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun PgcDirectSuggestionRow(
    item: SearchSuggestionUiModel,
    onClick: () -> Unit,
) {
    val inGlassMenu = LocalAppGlassMenuScope.current != null
    val highlightColor = AppContentColors.accent()
    val annotatedTitle = remember(item.richText, item.keyword, highlightColor) {
        buildSuggestionAnnotatedString(
            richText = item.richText,
            fallback = item.keyword,
            highlightColor = highlightColor,
        )
    }
    val clickModifier = if (inGlassMenu) {
        Modifier.glassMenuItem(
            enabled = true,
            dismissOnClick = true,
            onClick = onClick,
        )
    } else {
        Modifier.appActionClickable(role = Role.Button, onClick = onClick)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickModifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!item.avatarUrl.isNullOrBlank()) {
            PageAwareAsyncImage(
                model = item.avatarUrl,
                contentDescription = item.keyword,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(42.dp)
                    .height(56.dp)
                    .clip(AppShapes.container(ContainerLevel.Tag)),
            )
        } else {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(56.dp)
                    .clip(AppShapes.container(ContainerLevel.Tag))
                    .background(AppSurfaceTokens.surfaceContainerHigh()),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppText(
                    text = annotatedTitle,
                    color = AppContentColors.primaryText(),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                item.badges.take(1).forEach { badge ->
                    SuggestBadgePill(badge = badge)
                }
            }
            item.subtitle?.takeIf { it.isNotBlank() }?.let { meta ->
                AppText(
                    text = meta,
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        item.rating?.takeIf { it > 0.0 }?.let { score ->
            Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
            AppText(
                text = stringResource(R.string.search_suggest_rating, score),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                ).withTabularNumbers(),
            )
        }
    }
}

@Composable
private fun SuggestBadgePill(badge: SearchSuggestBadge) {
    val isDark = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val bgHex = if (isDark) badge.bgColorNight.ifBlank { badge.bgColor } else badge.bgColor
    val textHex = if (isDark) badge.textColorNight.ifBlank { badge.textColor } else badge.textColor
    val bgColor = parseHexColorOrNull(bgHex) ?: MaterialTheme.colorScheme.secondaryContainer
    val textColor = parseHexColorOrNull(textHex) ?: MaterialTheme.colorScheme.onSecondaryContainer

    AppSurface(
        shape = RoundedCornerShape(4.dp),
        color = bgColor,
    ) {
        AppText(
            text = badge.text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

private fun parseHexColorOrNull(raw: String): Color? {
    val clean = raw.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return null
    val parsed = clean.toLongOrNull(16) ?: return null
    val argb = if (clean.length == 6) (0xFF000000L or parsed) else parsed
    return Color(argb)
}
