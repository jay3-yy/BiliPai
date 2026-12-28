package com.android.purebilibili.feature.live

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.resolveDanmakuSettingsScope
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

internal data class LiveFlashStyle(val width: Int, val opacity: Float, val scale: Float)

@Stable
internal class LiveRoomPreferences(
    val isLandscape: Boolean,
    val isFullscreen: Boolean,
    private val writeMutex: kotlinx.coroutines.sync.Mutex,
    normalState: State<DanmakuSettings>,
    fullscreenState: State<DanmakuSettings>,
    superChatEnabledState: State<Boolean>,
    panelEnabledState: State<Boolean>,
    flashEnabledState: State<Boolean>,
    persistentState: State<Boolean>,
    savedWidthState: State<Int>,
    savedOpacityState: State<Float>,
    savedScaleState: State<Float>,
    keyboardEnabledState: State<Boolean>,
    enabledState: State<Boolean>,
    blockImagesState: State<Boolean>,
    hideInPipState: State<Boolean>,
    interactionWindowAlphaState: State<Float> = mutableFloatStateOf(0.95f),
) {
    val normal by normalState
    val fullscreen by fullscreenState
    val superChatEnabled by superChatEnabledState
    val panelEnabled by panelEnabledState
    val flashEnabled by flashEnabledState
    val persistent by persistentState
    val savedWidth by savedWidthState
    val savedOpacity by savedOpacityState
    val savedScale by savedScaleState
    val keyboardEnabled by keyboardEnabledState
    val enabled by enabledState
    val blockImages by blockImagesState
    val hideInPip by hideInPipState
    val interactionWindowAlpha by interactionWindowAlphaState

    val scope = resolveDanmakuSettingsScope(isLandscape = isLandscape)
    private val pending = mutableStateMapOf<LiveDanmakuStyleOption, Float>()
    private val dragging = mutableStateMapOf<LiveDanmakuStyleOption, Float>()
    val preview by derivedStateOf { pending + dragging }
    val danmaku by derivedStateOf(structuralEqualityPolicy()) {
        val saved = resolveLiveDanmakuSettings(isLandscape, isFullscreen, normal, fullscreen)
        applyLiveDanmakuStylePreview(saved, isFullscreen, preview)
    }
    val flashStyle = derivedStateOf(structuralEqualityPolicy()) {
        LiveFlashStyle(
            preview[LiveDanmakuStyleOption.SuperChatWidth]?.roundToInt() ?: savedWidth,
            preview[LiveDanmakuStyleOption.SuperChatOpacity] ?: savedOpacity,
            preview[LiveDanmakuStyleOption.SuperChatScale] ?: savedScale,
        )
    }

    fun previewStyle(option: LiveDanmakuStyleOption, value: Float) {
        dragging[option] = value
    }

    fun discardPreview() = dragging.clear()

    private fun savedValue(option: LiveDanmakuStyleOption) = savedLiveDanmakuStyleValue(
        option, normal, fullscreen, isLandscape, savedWidth, savedOpacity, savedScale,
    )

    // 仅清理已由存储确认的提交，较早的回流不能覆盖新的拖动。
    suspend fun observeSavedValues() {
        snapshotFlow {
            pending.filter { (option, value) -> kotlin.math.abs(savedValue(option) - value) < 0.0001f }
        }.collect { confirmed ->
            confirmed.forEach { (option, value) ->
                if (pending[option] == value) pending.remove(option)
            }
        }
    }

    fun commitStyle(
        option: LiveDanmakuStyleOption,
        value: Float,
        context: Context,
        coroutineScope: kotlinx.coroutines.CoroutineScope,
        showLiveFeedback: (String) -> Unit,
    ) {
        val saved = savedValue(option)
        if (kotlin.math.abs(saved - value) < 0.0001f) pending.remove(option)
        else pending[option] = value
        dragging.remove(option)
        coroutineScope.launch {
            try {
                writeMutex.withLock {
                    when (option) {
                        LiveDanmakuStyleOption.NormalFontScale -> SettingsManager.setDanmakuFontScale(context, value, DanmakuSettingsScope.PORTRAIT)
                        LiveDanmakuStyleOption.FullscreenFontScale -> SettingsManager.setDanmakuFontScale(context, value, DanmakuSettingsScope.LANDSCAPE)
                        LiveDanmakuStyleOption.DisplayArea -> SettingsManager.setDanmakuArea(context, value, scope)
                        LiveDanmakuStyleOption.Opacity -> SettingsManager.setDanmakuOpacity(context, value, scope)
                        LiveDanmakuStyleOption.Speed -> SettingsManager.setDanmakuSpeed(context, value, scope)
                        LiveDanmakuStyleOption.FontWeight -> SettingsManager.setDanmakuFontWeight(context, value.roundToInt(), scope)
                        LiveDanmakuStyleOption.StrokeWidth -> SettingsManager.setDanmakuStrokeWidth(context, value, scope)
                        LiveDanmakuStyleOption.LineHeight -> SettingsManager.setDanmakuLineHeight(context, value, scope)
                        LiveDanmakuStyleOption.ScrollDuration -> SettingsManager.setDanmakuScrollDurationSeconds(context, value, scope)
                        LiveDanmakuStyleOption.StaticDuration -> SettingsManager.setDanmakuStaticDurationSeconds(context, value, scope)
                        LiveDanmakuStyleOption.SuperChatWidth -> SettingsManager.setLiveSuperChatMaxWidthDp(context, value.roundToInt())
                        LiveDanmakuStyleOption.SuperChatOpacity -> SettingsManager.setLiveSuperChatFlashOpacity(context, value)
                        LiveDanmakuStyleOption.SuperChatScale -> SettingsManager.setLiveSuperChatFlashScale(context, value)
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (pending[option] == value) pending.remove(option)
                showLiveFeedback(context.getString(R.string.sm_live_dm_save_failed))
            }
        }
    }
}

@Composable
internal fun rememberLiveRoomPreferences(
    roomId: String,
    siteId: String,
    isLandscape: Boolean,
    isFullscreen: Boolean,
): LiveRoomPreferences {
    val context = LocalContext.current
    val writeMutex = remember { kotlinx.coroutines.sync.Mutex() }
    val normal = remember(context) {
        SettingsManager.getDanmakuSettings(context, DanmakuSettingsScope.PORTRAIT)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
            .getCachedDanmakuSettings(DanmakuSettingsScope.PORTRAIT)
            ?: DanmakuSettings()
    )
    val fullscreen = remember(context) {
        SettingsManager.getDanmakuSettings(context, DanmakuSettingsScope.LANDSCAPE)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
            .getCachedDanmakuSettings(DanmakuSettingsScope.LANDSCAPE)
            ?: DanmakuSettings()
    )
    val superChatEnabled = remember(context) {
        SettingsManager.getLiveSuperChatEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val panelEnabled = remember(context) {
        SettingsManager.getLiveSuperChatPanelEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val flashEnabled = remember(context) {
        SettingsManager.getLiveSuperChatFlashEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val persistent = remember(context) {
        SettingsManager.getLiveSuperChatPersistent(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val savedWidth = remember(context) {
        SettingsManager.getLiveSuperChatMaxWidthDp(context)
    }.collectAsStateWithLifecycle(initialValue = 360)
    val savedOpacity = remember(context) {
        SettingsManager.getLiveSuperChatFlashOpacity(context)
    }.collectAsStateWithLifecycle(initialValue = 1f)
    val savedScale = remember(context) {
        SettingsManager.getLiveSuperChatFlashScale(context)
    }.collectAsStateWithLifecycle(initialValue = 1f)
    val keyboardEnabled = remember(context) {
        SettingsManager.getLiveKeyboardControlsEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val enabled = remember(context) {
        SettingsManager.getLiveDanmakuEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val blockImages = remember(context) {
        SettingsManager.getBlockLiveImageOnlyDanmaku(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val hideInPip = remember(context) {
        SettingsManager.getPipNoDanmakuEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val interactionWindowAlpha = remember(context) {
        SettingsManager.getLiveInteractionWindowAlpha(context)
    }.collectAsStateWithLifecycle(initialValue = 0.95f)
    val preferences = remember(context, roomId, siteId, isLandscape, isFullscreen) {
        LiveRoomPreferences(
            isLandscape, isFullscreen, writeMutex,
            normal, fullscreen, superChatEnabled, panelEnabled, flashEnabled, persistent,
            savedWidth, savedOpacity, savedScale, keyboardEnabled, enabled, blockImages, hideInPip,
            interactionWindowAlpha,
        )
    }
    LaunchedEffect(preferences) { preferences.observeSavedValues() }
    return preferences
}

@Composable
internal fun LivePreferenceEffects(preferences: LiveRoomPreferences, viewModel: LivePlayerViewModel) {
    LaunchedEffect(viewModel, preferences.superChatEnabled) {
        viewModel.setSuperChatEnabled(preferences.superChatEnabled)
    }
    LaunchedEffect(viewModel, preferences.blockImages) {
        viewModel.setBlockImageOnlyDanmaku(preferences.blockImages)
    }
}
