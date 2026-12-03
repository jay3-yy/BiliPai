package com.android.purebilibili.core.ui.renderer.miuix

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import com.android.purebilibili.core.ui.ProvideAppTextStyle
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BadgeDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun AppMiuixBadge(
    modifier: Modifier,
    containerColor: Color,
    contentColor: Color,
    content: @Composable (RowScope.() -> Unit)?,
) = Badge(
    modifier = modifier,
    containerColor = containerColor.takeOrElse { BadgeDefaults.containerColor },
    contentColor = contentColor.takeOrElse { BadgeDefaults.contentColor },
    content = content?.let { slot ->
        {
            ProvideAppTextStyle(MiuixTheme.textStyles.footnote2) {
                slot()
            }
        }
    },
)
