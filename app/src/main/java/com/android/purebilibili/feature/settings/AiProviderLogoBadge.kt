package com.android.purebilibili.feature.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiModelVendor
import com.android.purebilibili.core.ui.components.AppIcon

@DrawableRes
internal fun AiModelVendor.logoDrawableResOrNull(): Int? = when (this) {
    AiModelVendor.DEEPSEEK -> R.drawable.ic_ai_vendor_deepseek
    AiModelVendor.OPENAI -> R.drawable.ic_ai_vendor_openai
    AiModelVendor.ANTHROPIC -> R.drawable.ic_ai_vendor_claude
    AiModelVendor.GOOGLE -> R.drawable.ic_ai_vendor_gemini
    AiModelVendor.OPENROUTER -> R.drawable.ic_ai_vendor_openrouter
    AiModelVendor.QWEN -> R.drawable.ic_ai_vendor_qwen
    AiModelVendor.ZHIPU -> R.drawable.ic_ai_vendor_zhipu
    AiModelVendor.MOONSHOT -> R.drawable.ic_ai_vendor_moonshot
    AiModelVendor.XAI -> R.drawable.ic_ai_vendor_grok
    AiModelVendor.SILICONFLOW -> R.drawable.ic_ai_vendor_siliconflow
    AiModelVendor.META -> R.drawable.ic_ai_vendor_meta
    AiModelVendor.MISTRAL -> R.drawable.ic_ai_vendor_mistral
    AiModelVendor.OLLAMA -> R.drawable.ic_ai_vendor_ollama
    AiModelVendor.CUSTOM -> null
}

/**
 * 厂家官方矢量 Logo 徽章：基于 Android VectorDrawable 渲染，零网络依赖、适配明暗主题与三套视觉风格。
 */
@Composable
internal fun AiProviderLogoBadge(
    vendor: AiModelVendor,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    val bgColor = Color(vendor.brandColorArgb)
    val shape = RoundedCornerShape(size * 0.28f)
    val borderColor = when (vendor) {
        AiModelVendor.XAI, AiModelVendor.MOONSHOT, AiModelVendor.OLLAMA -> Color.White.copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    val drawableRes = vendor.logoDrawableResOrNull()
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bgColor)
            .border(width = 0.75.dp, color = borderColor, shape = shape)
            .semantics { contentDescription = vendor.displayName },
        contentAlignment = Alignment.Center,
    ) {
        if (drawableRes != null) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(size * 0.68f),
            )
        } else {
            AppIcon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.64f),
            )
        }
    }
}
