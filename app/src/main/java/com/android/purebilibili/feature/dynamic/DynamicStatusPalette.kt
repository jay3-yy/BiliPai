package com.android.purebilibili.feature.dynamic

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppSurfaceTokens
import androidx.compose.ui.graphics.Color

internal fun resolveDynamicLikedColor(colorScheme: ColorScheme): Color = colorScheme.tertiary

internal object DynamicStatusPalette {
    @Composable
    fun liked(): Color = if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
        AppSurfaceTokens.primary()
    } else {
        resolveDynamicLikedColor(MaterialTheme.colorScheme)
    }
}
