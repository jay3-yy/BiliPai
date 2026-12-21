package com.android.purebilibili.feature.profile

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.AppContentColors

import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.appGentleActionClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.request.ImageRequest
import com.android.purebilibili.R
import com.android.purebilibili.core.store.HomeWallpaperEffectMode
import com.android.purebilibili.core.store.SettingsManager
import androidx.compose.material.icons.Icons
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.rememberAppClearIcon
import com.android.purebilibili.core.ui.rememberAppPhotoIcon
import com.android.purebilibili.core.ui.rememberAppCheckCircleIcon
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.PickGalleryVisualMedia
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 * 🖼️ 开屏壁纸选择器 (用于设置页)
 * 仅用于选择开屏壁纸，简化的单一用途组件
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplashWallpaperPickerSheet(
    viewModel: ProfileViewModel = viewModel(),
    target: WallpaperPickerTarget = WallpaperPickerTarget.SPLASH,
    onDismiss: () -> Unit
) {
    val clearIcon = rememberAppClearIcon()
    val photoIcon = rememberAppPhotoIcon()
    val context = LocalContext.current
    val archiveUriHandler = LocalUriHandler.current
    val officialWallpapers by viewModel.officialWallpapers.collectAsStateWithLifecycle()
    val isLoading by viewModel.officialWallpapersLoading.collectAsStateWithLifecycle()
    val error by viewModel.officialWallpapersError.collectAsStateWithLifecycle()
    val saveState by viewModel.splashSaveState.collectAsStateWithLifecycle()

    var selectedUrl by remember { mutableStateOf<String?>(null) }
    val isHomeTarget = target == WallpaperPickerTarget.HOME || target == WallpaperPickerTarget.HOME_DARK
    val isDarkHomeTarget = target == WallpaperPickerTarget.HOME_DARK
    val offersBundledWallpaper = isHomeTarget
    val bundledWallpaperSelected = selectedUrl == ALPINE_PAGE_WALLPAPER_URI
    var saveToGallery by remember { mutableStateOf(false) }
    var showSplashAdjustmentSheet by remember { mutableStateOf(false) }
    var showHomeAdjustmentSheet by remember { mutableStateOf(false) }
    val homeSelection by SettingsManager.getHomeWallpaperSelection(context)
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.home.HomeWallpaperSelection())
    val homeEffectMode by SettingsManager.getHomeWallpaperEffectMode(context)
        .collectAsStateWithLifecycle(initialValue = HomeWallpaperEffectMode.SOFT_BLUR)
    val homeCustomBlurDp by SettingsManager.getHomeWallpaperCustomBlurDp(context)
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.UNSET_HOME_WALLPAPER_BLUR_DP)
    val homeDimPercent by SettingsManager.getHomeWallpaperDimPercent(context)
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.UNSET_HOME_WALLPAPER_DIM_PERCENT)
    var isImportingWallpaper by remember { mutableStateOf(false) }
    var importedWallpaper by remember { mutableStateOf<File?>(null) }
    val importScope = rememberCoroutineScope()
    DisposableEffect(importedWallpaper) {
        val previewFile = importedWallpaper
        onDispose { previewFile?.delete() }
    }
    val initialSplashMobileBias by viewModel.getSplashAlignment(false).collectAsStateWithLifecycle(initialValue = 0f
        )
    val initialSplashTabletBias by viewModel.getSplashAlignment(true).collectAsStateWithLifecycle(initialValue = 0f
        )
    val initialSplashMobileScale by viewModel.getSplashScale(false).collectAsStateWithLifecycle(initialValue = 1f)
    val initialSplashTabletScale by viewModel.getSplashScale(true).collectAsStateWithLifecycle(initialValue = 1f)
    val customWallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = PickGalleryVisualMedia()
    ) { uri ->
        if (uri != null) {
            isImportingWallpaper = true
            showSplashAdjustmentSheet = false
            importScope.launch {
                try {
                    val file = if (isHomeTarget) importWallpaperMedia(
                        context, uri, File(context.cacheDir, "wallpaper_imports"),
                    ) else importWallpaperImage(
                        context = context,
                        source = uri,
                        destinationDirectory = File(context.cacheDir, "wallpaper_imports"),
                    )
                    importedWallpaper = file
                    selectedUrl = Uri.fromFile(file).toString()
                    saveToGallery = false
                    showSplashAdjustmentSheet = target == WallpaperPickerTarget.SPLASH
                    showHomeAdjustmentSheet = isHomeTarget
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Logger.w("SplashWallpaperPicker", "Unable to import selected wallpaper", error)
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w14_wp_import_unsupported))
                } finally {
                    isImportingWallpaper = false
                }
            }
        }
    }
    val openCustomWallpaperPicker = {
        if (!isImportingWallpaper) {
            customWallpaperPickerLauncher.launch(
                PickVisualMediaRequest(if (isHomeTarget) ActivityResultContracts.PickVisualMedia.ImageAndVideo else ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }
    val titleText = when (target) {
        WallpaperPickerTarget.SPLASH -> localizedString(R.string.w14_wp_choose_splash, "选择开屏壁纸")
        WallpaperPickerTarget.HOME -> stringResource(R.string.appearance_home_wallpaper_choose)
        WallpaperPickerTarget.HOME_DARK -> stringResource(R.string.appearance_home_wallpaper_dark_choose)
        WallpaperPickerTarget.SUBSCRIPTION_ARTICLE -> localizedString(R.string.w14_wp_choose_article, "选择正文壁纸")
    }
    val actionText = when (target) {
        WallpaperPickerTarget.SPLASH -> localizedString(R.string.w14_wp_set_splash_title, "设为开屏壁纸")
        WallpaperPickerTarget.HOME -> stringResource(R.string.appearance_home_wallpaper_apply)
        WallpaperPickerTarget.HOME_DARK -> stringResource(R.string.appearance_home_wallpaper_dark_apply)
        WallpaperPickerTarget.SUBSCRIPTION_ARTICLE -> localizedString(R.string.w14_wp_set_article_title, "设为正文壁纸")
    }

    val dismissSheet = {
        viewModel.clearSplashSaveError()
        onDismiss()
    }

    // 初始化加载
    LaunchedEffect(viewModel) {
        viewModel.clearSplashSaveError()
        viewModel.loadOfficialWallpapers()
    }
    DisposableEffect(viewModel) {
        onDispose {
            viewModel.clearSplashSaveError()
        }
    }
    LaunchedEffect(officialWallpapers) {
        val randomPool = resolveVisibleSplashWallpaperPool(officialWallpapers)
        if (target != WallpaperPickerTarget.SUBSCRIPTION_ARTICLE) {
            SettingsManager.setSplashRandomPoolUris(context, randomPool)
        }
    }

    AppModalBottomSheet(
        onDismissRequest = dismissSheet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // 1. 顶部栏
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AppIconButton(onClick = dismissSheet) {
                        AppIcon(clearIcon, contentDescription = stringResource(R.string.w14_close))
                    }

                    AppText(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    AppTextButton(
                        onClick = { viewModel.loadOfficialWallpapers() },
                        enabled = !isLoading,
                        modifier = Modifier.widthIn(min = 48.dp),
                    ) {
                        AppText(stringResource(if (isLoading) R.string.w14_loading else R.string.w14_refresh))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    stringResource(R.string.w14_wp_total_source_fmt, officialWallpapers.size),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                )
                com.android.purebilibili.data.repository.wallpaperArchiveSources.forEach { (name, url) ->
                    AppTextButton(onClick = { archiveUriHandler.openUri(url) }) {
                        AppText(stringResource(if (name == "bili_app_splash") R.string.w14_wp_splash_archive else R.string.w14_wp_illu_archive), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (error != null && (offersBundledWallpaper || officialWallpapers.isNotEmpty())) {
                AppText(
                    text = error.orEmpty(),
                    color = AppContentColors.error(),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            // 2. 内容区
            when {
                !offersBundledWallpaper && isLoading && officialWallpapers.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppOutlinedButton(onClick = openCustomWallpaperPicker) {
                            AppIcon(photoIcon, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(stringResource(R.string.w14_wp_pick_album))
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        AdaptiveLoadingIndicator()
                    }
                }
                !offersBundledWallpaper && error != null && officialWallpapers.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppText(text = error ?: stringResource(R.string.w14_load_failed), color = AppContentColors.secondaryText())
                        Spacer(modifier = Modifier.height(12.dp))
                        AppOutlinedButton(onClick = openCustomWallpaperPicker) {
                            AppIcon(photoIcon, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(stringResource(R.string.w14_wp_pick_album))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        AppButton(onClick = { viewModel.loadOfficialWallpapers() }) {
                            AppText(stringResource(R.string.w14_retry))
                        }
                    }
                }
                !offersBundledWallpaper && officialWallpapers.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppText(text = stringResource(R.string.w14_wp_no_official), color = AppContentColors.secondaryText())
                        Spacer(modifier = Modifier.height(12.dp))
                        AppOutlinedButton(onClick = openCustomWallpaperPicker) {
                            AppIcon(photoIcon, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(stringResource(R.string.w14_wp_pick_album))
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 100.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        item {
                            SplashCustomWallpaperTile(
                                isSelected = isUserSelectedSplashWallpaperUri(selectedUrl),
                                onClick = openCustomWallpaperPicker
                            )
                        }

                        if (offersBundledWallpaper) {
                            item(key = ALPINE_PAGE_WALLPAPER_URI) {
                                WallpaperSelectionTile(
                                    isSelected = (selectedUrl ?: homeSelection.uri) == ALPINE_PAGE_WALLPAPER_URI,
                                    onClick = { selectedUrl = ALPINE_PAGE_WALLPAPER_URI },
                                    title = stringResource(R.string.appearance_wallpaper_alpine_daylight),
                                ) {
                                    PageAwareAsyncImage(
                                        model = ALPINE_PAGE_WALLPAPER_URI,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }

                        items(officialWallpapers, key = { resolveOfficialWallpaperDetailUrl(it) }) { item ->
                            val detailUrl = resolveOfficialWallpaperDetailUrl(item)
                            val imageUrl = resolveOfficialWallpaperThumbnailUrl(item)
                            val isSelected = selectedUrl == detailUrl

                            WallpaperSelectionTile(
                                isSelected = isSelected,
                                onClick = { selectedUrl = detailUrl },
                                title = item.title.ifEmpty { stringResource(R.string.w14_unnamed) },
                            ) {
                                PageAwareAsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(imageUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            if (isHomeTarget && isUserSelectedSplashWallpaperUri(selectedUrl) && !showHomeAdjustmentSheet) {
                com.android.purebilibili.core.ui.wallpaper.WallpaperMedia(
                    uri = selectedUrl.orEmpty(),
                    playbackPriority = 5,
                    modifier = Modifier.fillMaxWidth().height(140.dp)
                        .clip(AppShapes.container(ContainerLevel.Card)),
                )
            }

            // 3. 底部操作栏
            AppSurface(
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val isSaving = saveState is WallpaperSaveState.Loading || isImportingWallpaper
                    val saveSelectedWallpaper = {
                        selectedUrl?.let { url ->
                            when (target) {
                                WallpaperPickerTarget.SPLASH -> {
                                    showSplashAdjustmentSheet = true
                                }

                                WallpaperPickerTarget.SUBSCRIPTION_ARTICLE -> {
                                    viewModel.setAsSubscriptionArticleWallpaper(url, saveToGallery) {
                                        onDismiss()
                                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w14_wp_article_set_ok))
                                    }
                                }

                                WallpaperPickerTarget.HOME,
                                WallpaperPickerTarget.HOME_DARK -> {
                                    showHomeAdjustmentSheet = true
                                }
                            }
                        }
                    }

                    if (showHomeAdjustmentSheet && selectedUrl != null) {
                        val previewUri = normalizeSplashWallpaperUrl(selectedUrl)
                        val sameSelection = if (isDarkHomeTarget) previewUri == homeSelection.darkUri
                            else previewUri == homeSelection.uri
                        HomeWallpaperAdjustmentSheet(
                            uri = previewUri,
                            initialMobileTransform = if (sameSelection) {
                                if (isDarkHomeTarget) homeSelection.darkMobileTransform else homeSelection.mobileTransform
                            } else com.android.purebilibili.core.ui.wallpaper.WallpaperTransform(),
                            initialTabletTransform = if (sameSelection) {
                                if (isDarkHomeTarget) homeSelection.darkTabletTransform else homeSelection.tabletTransform
                            } else com.android.purebilibili.core.ui.wallpaper.WallpaperTransform(),
                            effectMode = if (bundledWallpaperSelected && homeEffectMode == HomeWallpaperEffectMode.OFF) {
                                HomeWallpaperEffectMode.ORIGINAL
                            } else homeEffectMode,
                            customBlurRadiusDp = homeCustomBlurDp,
                            customDimPercent = homeDimPercent,
                            saving = isSaving,
                            saveError = (saveState as? WallpaperSaveState.Error)?.message,
                            onDismiss = {
                                viewModel.clearSplashSaveError()
                                showHomeAdjustmentSheet = false
                            },
                            onSave = { mobile, tablet ->
                                val done = {
                                    showHomeAdjustmentSheet = false
                                    onDismiss()
                                    AppStatusPillBus.showOrToast(
                                        context,
                                        context.getString(
                                            if (isDarkHomeTarget) R.string.appearance_home_wallpaper_dark_set_ok
                                            else R.string.w14_wp_bg_set_ok
                                        ),
                                    )
                                }
                                if (bundledWallpaperSelected || isUserSelectedSplashWallpaperUri(previewUri)) {
                                    viewModel.setLocalHomeWallpaper(
                                        uri = previewUri,
                                        mobileTransform = mobile,
                                        tabletTransform = tablet,
                                        isDarkVariant = isDarkHomeTarget,
                                        onComplete = done,
                                    )
                                } else {
                                    viewModel.setAsHomeWallpaper(
                                        url = previewUri,
                                        saveToGallery = saveToGallery,
                                        mobileTransform = mobile,
                                        tabletTransform = tablet,
                                        isDarkVariant = isDarkHomeTarget,
                                        onComplete = done,
                                    )
                                }
                            },
                        )
                    }

                    if (showSplashAdjustmentSheet && selectedUrl != null) {
                        WallpaperAdjustmentSheet(
                            imageUri = normalizeSplashWallpaperUrl(selectedUrl),
                            initialMobileBias = initialSplashMobileBias,
                            initialTabletBias = initialSplashTabletBias,
                            initialMobileScale = initialSplashMobileScale,
                            initialTabletScale = initialSplashTabletScale,
                            onDismiss = { showSplashAdjustmentSheet = false },
                            onSave = { mBias, tBias, mScale, tScale ->
                                showSplashAdjustmentSheet = false
                                selectedUrl?.let { url ->
                                    if (isUserSelectedSplashWallpaperUri(url)) {
                                        viewModel.setCustomSplashWallpaper(
                                            uri = url,
                                            mobileBias = mBias,
                                            tabletBias = tBias,
                                            mobileScale = mScale,
                                            tabletScale = tScale
                                        ) {
                                            onDismiss()
                                            AppStatusPillBus.showOrToast(context, context.getString(R.string.w14_wp_custom_set_ok))
                                        }
                                    } else {
                                        viewModel.setAsSplashWallpaper(
                                            url = url,
                                            saveToGallery = saveToGallery,
                                            mobileBias = mBias,
                                            tabletBias = tBias,
                                            mobileScale = mScale,
                                            tabletScale = tScale
                                        ) {
                                            onDismiss()
                                            AppStatusPillBus.showOrToast(context, context.getString(R.string.w14_wp_splash_set_ok))
                                        }
                                    }
                                }
                            }
                        )
                    }

                    // 保存到相册开关
                    AnimatedVisibility(
                        visible = !bundledWallpaperSelected && !isUserSelectedSplashWallpaperUri(selectedUrl)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clickable { saveToGallery = !saveToGallery },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AppText(
                                text = stringResource(R.string.w14_wp_also_save_album),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppContentColors.primaryText()
                            )
                            AppSwitch(
                                checked = saveToGallery,
                                onCheckedChange = { saveToGallery = it },
                                modifier = Modifier.scale(0.8f)
                            )
                        }
                    }

                    // 确认按钮
                    AppButton(
                        onClick = {
                            saveSelectedWallpaper()
                        },
                        enabled = selectedUrl != null && !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = AppShapes.container(ContainerLevel.Floating)
                    ) {
                        if (isSaving) {
                            AppCircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            AppText(actionText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (saveState is WallpaperSaveState.Error) {
                        AppText(
                            text = (saveState as WallpaperSaveState.Error).message,
                            color = AppContentColors.error(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SplashCustomWallpaperTile(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photoIcon = rememberAppPhotoIcon()
    val motionEnabled = LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) AppContentColors.accent() else AppContentColors.secondaryText(),
        animationSpec = tween(if (motionEnabled) 150 else 0),
        label = "customWallpaperContent",
    )
    WallpaperSelectionTile(
        isSelected = isSelected,
        onClick = onClick,
        title = stringResource(R.string.w14_wp_pick_album),
        modifier = modifier,
        unselectedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppIcon(photoIcon, contentDescription = null, tint = contentColor, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.height(8.dp))
            AppText(stringResource(R.string.w14_album_short), style = MaterialTheme.typography.labelMedium, color = contentColor)
        }
    }
}

/** 相册与官方壁纸共用选中反馈，不改变缩略图尺寸和网格测量。 */
@Composable
private fun WallpaperSelectionTile(
    isSelected: Boolean,
    onClick: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    unselectedBorderColor: Color = Color.Transparent,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = AppShapes.container(ContainerLevel.Chip)
    val motionEnabled = LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    val duration = if (motionEnabled) 150 else 0
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) AppContentColors.accent() else unselectedBorderColor,
        animationSpec = tween(duration),
        label = "wallpaperSelectionBorder",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isSelected) AppContentColors.accent() else AppContentColors.primaryText(),
        animationSpec = tween(duration),
        label = "wallpaperSelectionTitle",
    )
    Column(
        modifier = modifier
            .semantics { selected = isSelected }
            .appGentleActionClickable(shape = shape, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(9f / 16f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(if (isSelected) 2.dp else 1.dp, borderColor, shape),
            contentAlignment = Alignment.Center,
        ) {
            content()
            androidx.compose.animation.AnimatedVisibility(
                visible = isSelected,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                enter = fadeIn(tween(duration)) + scaleIn(tween(duration), initialScale = if (motionEnabled) 0.85f else 1f),
                exit = fadeOut(tween(duration)),
            ) {
                AppIcon(
                    imageVector = rememberAppCheckCircleIcon(),
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(20.dp).background(Color.White, CircleShape),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        AppText(title, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = titleColor)
    }
}
