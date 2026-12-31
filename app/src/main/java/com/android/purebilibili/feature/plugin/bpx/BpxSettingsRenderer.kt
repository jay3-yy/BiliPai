@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.bpx.BpxSettingField
import com.android.purebilibili.core.plugin.bpx.BpxSettingsPolicy
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.appSectionLabelTextStyle
import com.android.purebilibili.core.ui.components.AppAdaptiveSwitch
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppNativeSegmentedControl
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.feature.settings.rememberSettingsVector
import kotlin.math.roundToInt

/**
 * 原生声明式设置项渲染器：
 * 通过 `:design-system` `App*` 门面渲染所有 BPX 设置类型，自动兼容 MD3、Miuix 与液态玻璃。
 */
@Composable
fun BpxSettingsForm(
    fields: List<BpxSettingField>,
    values: Map<String, String>,
    errors: Map<String, String>,
    onValueChange: (key: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        fields.forEach { field ->
            if (!BpxSettingsPolicy.isFieldVisible(field, values)) return@forEach
            val currentValue = values[field.key] ?: BpxSettingsPolicy.defaultStringValue(field)
            val fieldError = errors[field.key]
            when (field.type) {
                "header" -> BpxSettingHeaderItem(field)
                "divider" -> AppPreferenceDivider()
                "switch" -> BpxSettingSwitchItem(
                    field = field,
                    checked = currentValue.equals("true", ignoreCase = true),
                    onCheckedChange = { onValueChange(field.key, if (it) "true" else "false") },
                )
                "segment" -> BpxSettingSegmentItem(
                    field = field,
                    selected = currentValue,
                    error = fieldError,
                    onSelect = { onValueChange(field.key, it) },
                )
                "select" -> BpxSettingSelectItem(
                    field = field,
                    selected = currentValue,
                    error = fieldError,
                    onSelect = { onValueChange(field.key, it) },
                )
                "slider" -> BpxSettingSliderItem(
                    field = field,
                    rawValue = currentValue,
                    error = fieldError,
                    onChange = { onValueChange(field.key, it) },
                )
                "secret" -> BpxSettingSecretItem(
                    field = field,
                    value = currentValue,
                    error = fieldError,
                    onChange = { onValueChange(field.key, it) },
                )
                "url" -> BpxSettingUrlItem(
                    field = field,
                    value = currentValue,
                    error = fieldError,
                    onChange = { onValueChange(field.key, it) },
                )
                "stringList" -> BpxSettingStringListItem(
                    field = field,
                    value = currentValue,
                    error = fieldError,
                    onChange = { onValueChange(field.key, it) },
                )
                else -> BpxSettingTextItem(
                    field = field,
                    value = currentValue,
                    error = fieldError,
                    onChange = { onValueChange(field.key, it) },
                )
            }
        }
    }
}

@Composable
fun BpxSettingsModalSheet(
    record: InstalledBpxRecord,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit,
) {
    val fields = record.manifest.settings
    val drafts = remember(record.manifest.id, record.manifest.version, record.settingValues) {
        mutableStateMapOf<String, String>().apply {
            putAll(BpxSettingsPolicy.resolveEffectiveValues(fields, record.settingValues))
        }
    }
    var validationErrors by remember(record.manifest.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.78f

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = record.manifest.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = "${record.manifest.id} · v${record.manifest.version} · ${if (record.format == "js") "QuickJS" else "JSON"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                AppTextButton(
                    onClick = {
                        val defaults = BpxSettingsPolicy.resetToDefaults(fields)
                        drafts.clear()
                        drafts.putAll(defaults)
                        validationErrors = emptyMap()
                    }
                ) {
                    AppText("恢复默认")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .appVerticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                BpxSettingsForm(
                    fields = fields,
                    values = drafts.toMap(),
                    errors = validationErrors,
                    onValueChange = { key, value ->
                        drafts[key] = value
                        if (key in validationErrors) {
                            validationErrors = validationErrors - key
                        }
                    },
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            AppPreferenceDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppSurface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppText(
                            text = "取消",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText(),
                        )
                    }
                }
                AppPrimaryButton(
                    text = "保存配置",
                    onClick = {
                        val snapshot = drafts.toMap()
                        val errs = BpxSettingsPolicy.validate(fields, snapshot)
                        if (errs.isNotEmpty()) {
                            validationErrors = errs
                        } else {
                            onSave(snapshot)
                        }
                    },
                    modifier = Modifier
                        .weight(1.6f)
                        .heightIn(min = 46.dp),
                )
            }
        }
    }
}

@Composable
private fun BpxSettingHeaderItem(field: BpxSettingField) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppText(
            text = field.title,
            style = appSectionLabelTextStyle(),
            fontWeight = FontWeight.Bold,
            color = AppContentColors.accent(),
        )
        field.description?.takeIf { it.isNotBlank() }?.let { desc ->
            AppText(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
private fun BpxSettingSwitchItem(
    field: BpxSettingField,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = field.title.ifBlank { field.key },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                )
                field.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    AppText(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            AppAdaptiveSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

@Composable
private fun BpxSettingSegmentItem(
    field: BpxSettingField,
    selected: String,
    error: String?,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BpxSettingLabelHeader(field)
        if (field.options.size in 2..4) {
            val segOptions = remember(field.options) {
                field.options.map { opt -> AppSegmentOption(value = opt.value, label = opt.label) }
            }
            AppNativeSegmentedControl(
                options = segOptions,
                selectedValue = selected.ifBlank { field.options.first().value },
                modifier = Modifier.fillMaxWidth(),
                onSelectionChange = onSelect,
            )
        } else {
            BpxSettingChoiceChips(field = field, selected = selected, onSelect = onSelect)
        }
        error?.let { BpxSettingErrorText(it) }
    }
}

@Composable
private fun BpxSettingSelectItem(
    field: BpxSettingField,
    selected: String,
    error: String?,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BpxSettingLabelHeader(field)
        BpxSettingChoiceChips(field = field, selected = selected, onSelect = onSelect)
        error?.let { BpxSettingErrorText(it) }
    }
}

@Composable
private fun BpxSettingChoiceChips(
    field: BpxSettingField,
    selected: String,
    onSelect: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        field.options.forEach { opt ->
            val isSelected = opt.value == selected
            AppSurface(
                onClick = { onSelect(opt.value) },
                shape = AppShapes.container(ContainerLevel.Chip),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            ) {
                AppText(
                    text = opt.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        AppContentColors.primaryText()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun BpxSettingSliderItem(
    field: BpxSettingField,
    rawValue: String,
    error: String?,
    onChange: (String) -> Unit,
) {
    val min = (field.min ?: 0.0).toFloat()
    val max = (field.max ?: 100.0).coerceAtLeast(min + 1.0).toFloat()
    val step = (field.step ?: 1.0).takeIf { it > 0.0 }?.toFloat() ?: 1f
    val current = (rawValue.toFloatOrNull() ?: min).coerceIn(min, max)
    val discreteSteps = (((max - min) / step).roundToInt() - 1).coerceIn(0, 40)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = field.title.ifBlank { field.key },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = AppContentColors.primaryText(),
                modifier = Modifier.weight(1f),
            )
            AppText(
                text = BpxSettingsPolicy.formatSliderValue(field, current.toDouble()),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.accent(),
            )
        }
        field.description?.takeIf { it.isNotBlank() }?.let { desc ->
            AppText(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        AppSlider(
            value = current,
            onValueChange = { next ->
                val snapped = (min + ((next - min) / step).roundToInt() * step).coerceIn(min, max)
                onChange(BpxSettingsPolicy.formatNumber(snapped.toDouble()))
            },
            valueRange = min..max,
            steps = discreteSteps,
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let { BpxSettingErrorText(it) }
    }
}

@Composable
private fun BpxSettingSecretItem(
    field: BpxSettingField,
    value: String,
    error: String?,
    onChange: (String) -> Unit,
) {
    var visible by remember(field.key) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BpxSettingLabelHeader(field)
        AppOutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            isError = error != null,
            placeholder = {
                AppText(field.placeholder ?: "输入${field.title.ifBlank { field.key }}")
            },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                AppIconButton(onClick = { visible = !visible }) {
                    AppIcon(
                        imageVector = if (visible) {
                            rememberSettingsVector(R.drawable.ph_eye_slash_24, R.drawable.ms_visibility_off_24)
                        } else {
                            rememberSettingsVector(R.drawable.ph_eye_24, R.drawable.ms_visibility_24)
                        },
                        contentDescription = if (visible) "隐藏密钥" else "显示密钥",
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let { BpxSettingErrorText(it) }
    }
}

@Composable
private fun BpxSettingUrlItem(
    field: BpxSettingField,
    value: String,
    error: String?,
    onChange: (String) -> Unit,
) {
    val parsedHost = remember(value) {
        if (value.isBlank()) null
        else runCatching {
            com.android.purebilibili.core.plugin.bpx.BpxNetworkGuard.extractValidatedPublicHttpsHost(value)
        }.getOrNull()
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BpxSettingLabelHeader(field)
        AppOutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            isError = error != null,
            placeholder = {
                AppText(field.placeholder ?: "https://api.example.com/v1")
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
            BpxSettingErrorText(error)
        } else {
            AppText(
                text = if (parsedHost != null) {
                    "保存后将仅向 $parsedHost 放行无 Cookie HTTPS 请求"
                } else {
                    "仅支持公网 HTTPS 地址（禁止内网与 IP），留空则不放行额外域名"
                },
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
private fun BpxSettingStringListItem(
    field: BpxSettingField,
    value: String,
    error: String?,
    onChange: (String) -> Unit,
) {
    val parsedTags = remember(value) { BpxSettingsPolicy.parseStringList(value) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BpxSettingLabelHeader(field)
        AppTextField(
            value = value,
            onValueChange = onChange,
            singleLine = false,
            minLines = 2,
            maxLines = 5,
            isError = error != null,
            placeholder = field.placeholder ?: "每行一项，或使用逗号分隔",
            modifier = Modifier.fillMaxWidth(),
        )
        if (parsedTags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                parsedTags.take(12).forEach { tag ->
                    AppSurface(
                        shape = AppShapes.container(ContainerLevel.Chip),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    ) {
                        AppText(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
        error?.let { BpxSettingErrorText(it) }
    }
}

@Composable
private fun BpxSettingTextItem(
    field: BpxSettingField,
    value: String,
    error: String?,
    onChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BpxSettingLabelHeader(field)
        AppTextField(
            value = value,
            onValueChange = onChange,
            singleLine = !field.multiline,
            minLines = if (field.multiline) 3 else 1,
            maxLines = if (field.multiline) 6 else 1,
            isError = error != null,
            placeholder = field.placeholder ?: field.title,
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let { BpxSettingErrorText(it) }
    }
}

@Composable
private fun BpxSettingLabelHeader(field: BpxSettingField) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val label = if (field.required) "${field.title.ifBlank { field.key }} *" else field.title.ifBlank { field.key }
        AppText(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = AppContentColors.primaryText(),
        )
        field.description?.takeIf { it.isNotBlank() }?.let { desc ->
            AppText(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
private fun BpxSettingErrorText(message: String) {
    AppText(
        text = message,
        style = MaterialTheme.typography.labelSmall,
        color = AppContentColors.error(),
    )
}
