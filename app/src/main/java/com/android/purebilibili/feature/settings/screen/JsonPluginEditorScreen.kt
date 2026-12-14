// 文件路径: feature/settings/JsonPluginEditorScreen.kt
package com.android.purebilibili.feature.settings

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.app.rememberStatusBarLazyListState

import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.json.JsonPluginManager
import com.android.purebilibili.core.plugin.json.JsonRulePlugin
import com.android.purebilibili.core.plugin.json.Rule
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppCardDefaults
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import kotlinx.serialization.json.JsonPrimitive

/**
 * 🔧 JSON 插件编辑器界面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JsonPluginEditorScreen(
    plugin: JsonRulePlugin,
    onBack: () -> Unit,
    onSave: (JsonRulePlugin) -> Unit
) {
    var name by remember { mutableStateOf(plugin.name) }
    var description by remember { mutableStateOf(plugin.description) }
    var rules by remember { mutableStateOf(plugin.rules.toMutableList()) }
    val screenTitle = stringResource(R.string.w8s_json_plugin_edit_title)
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = screenTitle,
        onBack = onBack,
        backContentDescription = stringResource(R.string.w8s_action_back),
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
        actions = {
            AppIconButton(onClick = {
                val updated = plugin.copy(
                    name = name,
                    description = description,
                    rules = rules,
                )
                onSave(updated)
            }) {
                AppIcon(rememberSettingsVector(R.drawable.ph_check_24, R.drawable.ms_check_24), contentDescription = stringResource(R.string.w8s_action_save))
            }
        },
    ) {
        JsonPluginEditorContent(
            name = name,
            onNameChange = { name = it },
            description = description,
            onDescriptionChange = { description = it },
            rules = rules,
            onRulesChange = { rules = it.toMutableList() },
            pluginType = plugin.type,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JsonPluginEditorContent(
    modifier: Modifier = Modifier,
    name: String,
    onNameChange: (String) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    rules: List<Rule>,
    onRulesChange: (List<Rule>) -> Unit,
    pluginType: String
) {
    if (pluginType != "json_rule") {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppText(stringResource(R.string.w8s_json_builtin_readonly), style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    LazyColumn(
        state = rememberStatusBarLazyListState(),
        modifier = modifier.fillMaxSize(),
        contentPadding = settingsScrollContentPadding(extraHorizontal = 16.dp, extraVertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 基本信息
        item {
            AppCard(
                colors = AppCardDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    AppText(stringResource(R.string.w8s_json_basic_info), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))

                    AppTextField(
                        value = name,
                        onValueChange = onNameChange,
                        label = stringResource(R.string.w8s_json_plugin_name)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    AppTextField(
                        value = description,
                        onValueChange = onDescriptionChange,
                        label = stringResource(R.string.w8s_json_plugin_desc),
                        singleLine = false,
                        minLines = 2
                    )
                }
            }
        }

        // 规则列表
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AppText(stringResource(R.string.w8s_json_filter_rules), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                AppTextButton(onClick = {
                    onRulesChange(rules + Rule(field = "title", op = "contains", value = JsonPrimitive(""), action = "hide"))
                }) {
                    AppIcon(rememberSettingsVector(R.drawable.ph_plus_24, R.drawable.ms_add_24), null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    AppText(stringResource(R.string.w8s_json_add_rule))
                }
            }
        }

        itemsIndexed(rules, key = { index, _ -> index }) { index, rule ->
            RuleEditor(
                rule = rule,
                pluginType = pluginType,
                onUpdate = { updatedRule ->
                    val newRules = rules.toMutableList()
                    newRules[index] = updatedRule
                    onRulesChange(newRules)
                },
                onDelete = {
                    val newRules = rules.toMutableList()
                    newRules.removeAt(index)
                    onRulesChange(newRules)
                }
            )
        }

        if (rules.isEmpty()) {
            item {
                AppText(
                    text = stringResource(R.string.w8s_json_empty_rules),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText()
                )
            }
        }
    }
}

@Composable
private fun RuleEditor(
    rule: Rule,
    pluginType: String,
    onUpdate: (Rule) -> Unit,
    onDelete: () -> Unit
) {
    val fieldOptions = if (pluginType == "feed") {
        listOf(
            "title",
            "duration",
            "tid",
            "tname",
            "owner.mid",
            "owner.name",
            "stat.view",
            "stat.like",
            "stat.reply",
            "stat.danmaku",
            "stat.coin",
            "stat.favorite"
        )
    } else {
        listOf("content", "userId", "type")
    }

    val opOptions = listOf("eq", "ne", "lt", "le", "gt", "ge", "contains", "startsWith", "endsWith", "regex")
    val actionOptions = if (pluginType == "feed") listOf("hide") else listOf("hide", "highlight")

    var field by remember { mutableStateOf(rule.field ?: "title") }
    var op by remember { mutableStateOf(rule.op ?: "contains") }
    var value by remember { mutableStateOf(
        (rule.value as? JsonPrimitive)?.content ?: ""
    ) }
    var action by remember { mutableStateOf(rule.action) }

    val wallpaperVisible = com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible.current
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card)),
        color = com.android.purebilibili.core.ui.components.adaptivePreferenceGroupContainerColor(),
        tonalElevation = if (wallpaperVisible) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppText(
                    text = stringResource(R.string.w8s_json_rule_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.link()
                )
                AppIconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    AppIcon(
                        rememberSettingsVector(R.drawable.ph_trash_24, R.drawable.ms_delete_24),
                        contentDescription = stringResource(R.string.w8s_action_delete),
                        tint = AppContentColors.error(),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 字段选择
            DropdownSelector(
                label = stringResource(R.string.w8s_json_field_label),
                value = field,
                options = fieldOptions,
                onSelect = {
                    field = it
                    onUpdate(rule.copy(field = it))
                }
            )

            // 操作符选择
            DropdownSelector(
                label = stringResource(R.string.w8s_json_operator_label),
                value = op,
                options = opOptions,
                onSelect = {
                    op = it
                    onUpdate(rule.copy(op = it))
                }
            )

            // 值输入
            AppTextField(
                value = value,
                onValueChange = {
                    value = it
                    onUpdate(rule.copy(value = JsonPrimitive(it)))
                },
                label = stringResource(R.string.w8s_json_value_label),
                singleLine = true
            )

            // 动作选择
            DropdownSelector(
                label = stringResource(R.string.w8s_json_action_label),
                value = action,
                options = actionOptions,
                onSelect = {
                    action = it
                    onUpdate(rule.copy(action = it))
                }
            )
        }
    }
}

@Composable
private fun DropdownSelector(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText()
        )
        com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { expanded = true }) {
            AppOutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                AppText(value.ifEmpty { stringResource(R.string.w8s_json_select_ellipsis) })
            }
            AppDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    AppDropdownMenuItem(
                        text = { AppText(option) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
