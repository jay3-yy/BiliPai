package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DanmakuCompactColorGrid(
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    onCustomColor: () -> Unit,
    vipColorAvailable: Boolean,
    modifier: Modifier = Modifier,
) {
    val presets = danmakuSendColorOptions()
    val options = presets +
        (if (vipColorAvailable) listOf(DanmakuSendOption(DANMAKU_SEND_VIP_GRADUAL_COLOR, stringResource(R.string.w9v_danmaku_vip_gradual_color))) else emptyList()) +
        (if (selectedColor >= 0 && presets.none { it.value == selectedColor }) {
            listOf(DanmakuSendOption(selectedColor, stringResource(R.string.w9v_danmaku_custom_color_current)))
        } else emptyList())
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            DanmakuColorSwatchItem(
                colorInt = option.value,
                label = option.label,
                selected = selectedColor == option.value,
                onClick = { onColorSelected(option.value) },
                swatchSize = 40.dp,
                isVipGradient = option.value == DANMAKU_SEND_VIP_GRADUAL_COLOR,
            )
        }
        Box(
            modifier = Modifier.size(40.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp))
                .selectable(false, role = Role.Button, onClick = onCustomColor),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.w9v_danmaku_custom_color),
                tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
internal fun DanmakuColorOptions(
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    onCustomColor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = danmakuSendColorOptions()
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            DanmakuColorSwatchItem(
                colorInt = option.value,
                label = option.label,
                selected = selectedColor == option.value,
                onClick = { onColorSelected(option.value) },
                swatchSize = 36.dp,
                unselectedBorderColor = MaterialTheme.colorScheme.outline,
            )
        }
        AppFilterChip(
            selected = selectedColor >= 0 && options.none { it.value == selectedColor },
            onClick = onCustomColor,
            label = { AppText(stringResource(R.string.w9v_custom)) },
        )
    }
}

@Composable
internal fun DanmakuColorSwatchItem(
    colorInt: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    swatchSize: Dp = 36.dp,
    cornerRadius: Dp = 8.dp,
    unselectedBorderColor: Color = Color.Transparent,
    isVipGradient: Boolean = false,
) {
    val outerShape = RoundedCornerShape(cornerRadius)
    val innerShape = RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp))
    val fillModifier = if (isVipGradient) {
        Modifier.background(
            Brush.linearGradient(
                listOf(Color(DANMAKU_VIP_GRADUAL_START_COLOR), Color(DANMAKU_VIP_GRADUAL_END_COLOR))
            ),
            innerShape
        )
    } else {
        Modifier.background(Color(colorInt or 0xFF000000.toInt()), innerShape)
    }
    Box(
        modifier = modifier
            .size(swatchSize)
            .border(
                width = 2.dp,
                color = if (selected) AppContentColors.accent() else Color.Transparent,
                shape = outerShape,
            )
            .padding(3.dp)
            .then(fillModifier)
            .then(
                if (!selected && unselectedBorderColor != Color.Transparent) {
                    Modifier.border(1.dp, unselectedBorderColor, innerShape)
                } else {
                    Modifier
                }
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
    )
}
