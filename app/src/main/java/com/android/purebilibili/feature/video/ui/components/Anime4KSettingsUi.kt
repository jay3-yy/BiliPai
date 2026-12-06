package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.feature.anime4k.Anime4KBypassReason
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import com.android.purebilibili.feature.anime4k.FSR_SHARPNESS_SLIDER_STEPS
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.feature.anime4k.resolveAnime4KPresetLabel
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@Composable
internal fun VideoEnhancementAlgorithmOptions(
    algorithm: VideoEnhancementAlgorithm,
    onAlgorithmChange: (VideoEnhancementAlgorithm) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        VideoEnhancementAlgorithm.entries.forEach { value ->
            AppFilterChip(
                selected = algorithm == value,
                onClick = { onAlgorithmChange(value) },
                label = {
                    AppText(
                        when (value) {
                            VideoEnhancementAlgorithm.ANIME4K -> stringResource(R.string.w10v_anime4k_label)
                            VideoEnhancementAlgorithm.FSR_1_0 -> stringResource(R.string.w10v_fsr_label)
                        }
                    )
                }
            )
        }
    }
}

@Composable
internal fun Anime4KPresetOptions(
    preset: Anime4KPreset,
    onPresetChange: (Anime4KPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(
        Anime4KPreset.FAST,
        Anime4KPreset.QUALITY
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { value ->
            AppFilterChip(
                selected = preset == value,
                onClick = { onPresetChange(value) },
                label = { AppText(resolveAnime4KPresetLabel(value)) }
            )
        }
    }
}

@Composable
internal fun FsrSharpnessOptions(
    sharpness: Float,
    onSharpnessChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeSharpness = sharpness.coerceIn(0f, 1f)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppText(
                text = stringResource(R.string.w10v_fsr_sharpening),
                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                color = AppContentColors.secondaryText()
            )
            AppText(
                text = "${(safeSharpness * 100).roundToInt()}%",
                style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText()
            )
        }
        AppSlider(
            value = safeSharpness,
            onValueChange = onSharpnessChange,
            valueRange = 0f..1f,
            steps = FSR_SHARPNESS_SLIDER_STEPS,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

internal fun resolveAnime4KSettingsSubtitle(
    enabled: Boolean,
    available: Boolean,
    bypassReason: Anime4KBypassReason,
    context: android.content.Context? = com.android.purebilibili.core.network.NetworkModule.appContext,
): String {
    fun s(id: Int, fb: String) = context?.getString(id) ?: fb
    if (!available) return s(R.string.w10v_gles3_unsupported, "当前设备不支持 OpenGL ES 3.0")
    if (!enabled) return s(R.string.w10v_off, "关闭")
    return when (bypassReason) {
        Anime4KBypassReason.NONE -> s(R.string.w10v_enabled, "已启用")
        Anime4KBypassReason.HDR_OR_DOLBY_VISION -> s(R.string.w10v_bypass_hdr, "HDR / 杜比视界使用原始输出")
        Anime4KBypassReason.PICTURE_IN_PICTURE -> s(R.string.w10v_bypass_pip, "小窗模式使用原始输出")
        Anime4KBypassReason.AUDIO_ONLY -> s(R.string.w10v_bypass_audio_only, "音频模式使用原始输出")
        Anime4KBypassReason.HOST_NOT_STARTED -> s(R.string.w10v_bypass_background, "后台时使用原始输出")
        Anime4KBypassReason.GL_UNAVAILABLE -> s(R.string.w10v_bypass_gl_unavailable, "渲染管线不可用")
        Anime4KBypassReason.DISABLED -> s(R.string.w10v_off, "关闭")
    }
}
