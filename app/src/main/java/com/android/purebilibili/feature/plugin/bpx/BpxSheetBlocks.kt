@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.plugin.bpx.BpxActionButton
import com.android.purebilibili.core.plugin.bpx.BpxImageCardItem
import com.android.purebilibili.core.plugin.bpx.BpxListItem
import com.android.purebilibili.core.plugin.bpx.BpxSheetBlock
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppAdaptiveSwitch
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

@Composable
internal fun BpxFormBlock(
    block: BpxSheetBlock,
    loading: Boolean,
    onSubmit: (action: String, payloadJson: String) -> Unit,
) {
    if (block.formFields.isEmpty()) return
    val values = remember(block.formFields, block.callbackAction) {
        mutableStateMapOf<String, String>().apply {
            block.formFields.forEach { field ->
                val initial = field.default ?: when (field.type) {
                    "switch" -> "false"
                    "select" -> field.options.firstOrNull()?.value.orEmpty()
                    else -> ""
                }
                put(field.key, initial)
            }
        }
    }
    var formError by remember(block.formFields, block.callbackAction) { mutableStateOf<String?>(null) }

    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            block.title?.takeIf { it.isNotBlank() }?.let { title ->
                AppText(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                )
            }
            block.formFields.forEach { field ->
                when (field.type) {
                    "switch" -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = field.label.ifBlank { field.key },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.primaryText(),
                            modifier = Modifier.weight(1f),
                        )
                        AppAdaptiveSwitch(
                            checked = values[field.key].equals("true", ignoreCase = true),
                            onCheckedChange = { checked ->
                                values[field.key] = checked.toString()
                                formError = null
                            },
                        )
                    }
                    "select" -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppText(
                            text = field.label.ifBlank { field.key },
                            style = MaterialTheme.typography.labelMedium,
                            color = AppContentColors.secondaryText(),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            field.options.forEach { option ->
                                val selected = values[field.key] == option.value
                                AppFilterChip(
                                    selected = selected,
                                    onClick = {
                                        values[field.key] = option.value
                                        formError = null
                                    },
                                    label = { AppText(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                    else -> AppOutlinedTextField(
                        value = values[field.key].orEmpty(),
                        onValueChange = { next ->
                            values[field.key] = next
                            formError = null
                        },
                        labelText = field.label.ifBlank { field.key },
                        placeholderText = field.placeholder.orEmpty(),
                        singleLine = field.type != "textarea",
                        minLines = if (field.type == "textarea") 3 else 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            formError?.let { err ->
                AppText(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            val submitAction = block.callbackAction?.takeIf { it.isNotBlank() }
            if (submitAction != null) {
                AppPrimaryButton(
                    text = block.submitLabel?.takeIf { it.isNotBlank() } ?: "提交",
                    enabled = !loading,
                    isLoading = loading,
                    onClick = {
                        val missing = block.formFields.firstOrNull { field ->
                            field.required && values[field.key].isNullOrBlank()
                        }
                        if (missing != null) {
                            formError = "请填写「${missing.label.ifBlank { missing.key }}」"
                            return@AppPrimaryButton
                        }
                        val payload = buildJsonObject {
                            block.formFields.forEach { field ->
                                val raw = values[field.key].orEmpty()
                                if (field.type == "switch") {
                                    put(field.key, JsonPrimitive(raw.equals("true", ignoreCase = true)))
                                } else {
                                    put(field.key, JsonPrimitive(raw))
                                }
                            }
                        }.toString()
                        if (payload.toByteArray(Charsets.UTF_8).size > 4 * 1024) {
                            formError = "表单内容超过 4 KiB 限制，请精简后重试"
                            return@AppPrimaryButton
                        }
                        onSubmit(submitAction, payload)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun BpxListBlock(
    block: BpxSheetBlock,
    onAction: (BpxActionButton) -> Unit,
) {
    val items = block.listItems.take(60)
    if (items.isEmpty()) return
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            block.title?.takeIf { it.isNotBlank() }?.let { title ->
                AppText(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
                )
            }
            items.forEachIndexed { idx, item ->
                BpxListRow(item = item, onAction = onAction)
                if (idx < items.lastIndex) AppPreferenceDivider()
            }
        }
    }
}

@Composable
private fun BpxListRow(
    item: BpxListItem,
    onAction: (BpxActionButton) -> Unit,
) {
    val hasAction = !item.callbackAction.isNullOrBlank() ||
        item.seekSec != null ||
        !item.copyText.isNullOrBlank() ||
        !item.openUri.isNullOrBlank() ||
        !item.navigate.isNullOrBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (hasAction) {
                    Modifier.clickable {
                        onAction(
                            BpxActionButton(
                                id = item.id,
                                label = item.title,
                                copyText = item.copyText,
                                openUri = item.openUri,
                                seekSec = item.seekSec,
                                callbackAction = item.callbackAction,
                                callbackPayload = item.callbackPayload,
                                navigate = item.navigate,
                            )
                        )
                    }
                } else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppText(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                item.badge?.takeIf { it.isNotBlank() }?.let { badge ->
                    AppSurface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        AppText(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            item.subtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                AppText(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val trailing = item.meta?.takeIf { it.isNotBlank() } ?: if (hasAction) "›" else null
        trailing?.let { label ->
            AppText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun BpxImageCardsBlock(
    block: BpxSheetBlock,
    onAction: (BpxActionButton) -> Unit,
) {
    val cards = block.cards.take(30)
    if (cards.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        block.title?.takeIf { it.isNotBlank() }?.let { title ->
            AppText(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
        }
        cards.forEach { card ->
            BpxImageCardRow(card = card, onAction = onAction)
        }
    }
}

@Composable
private fun BpxImageCardRow(
    card: BpxImageCardItem,
    onAction: (BpxActionButton) -> Unit,
) {
    val hasAction = !card.callbackAction.isNullOrBlank() ||
        card.seekSec != null ||
        !card.copyText.isNullOrBlank() ||
        !card.openUri.isNullOrBlank() ||
        !card.navigate.isNullOrBlank()
    val cardContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!card.imageUrl.isNullOrBlank()) {
                PageAwareAsyncImage(
                    model = card.imageUrl,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(104.dp)
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(8.dp)),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppText(
                        text = card.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    card.badge?.takeIf { it.isNotBlank() }?.let { badge ->
                        AppSurface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            AppText(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                card.subtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                    AppText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                card.meta?.takeIf { it.isNotBlank() }?.let { meta ->
                    AppText(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    if (hasAction) {
        AppSurface(
            onClick = {
                onAction(
                    BpxActionButton(
                        id = card.id,
                        label = card.title,
                        copyText = card.copyText,
                        openUri = card.openUri,
                        seekSec = card.seekSec,
                        callbackAction = card.callbackAction,
                        callbackPayload = card.callbackPayload,
                        navigate = card.navigate,
                    )
                )
            },
            shape = AppShapes.container(ContainerLevel.Card),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
            content = cardContent,
        )
    } else {
        AppSurface(
            shape = AppShapes.container(ContainerLevel.Card),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
            content = cardContent,
        )
    }
}
