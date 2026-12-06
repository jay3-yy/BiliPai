package com.android.purebilibili.feature.settings

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.app.StatusBarScrollableContent

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.json.*
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private val sourceEditorJson = Json { prettyPrint = true; ignoreUnknownKeys = true }
private val newRuleSource = """
{
  "id": "filter_documentary_uploaders",
  "name": "过滤纪录片后缀UP主",
  "version": "1.0.0",
  "type": "feed",
  "rules": [
    {
      "field": "owner.name",
      "op": "regex",
      "value": "纪录片$",
      "action": "hide"
    }
  ]
}
""".trimIndent()

private val feedTestSamples = """
[
  {"title": "自然探索", "owner": {"name": "探索纪录片", "mid": 1}, "duration": 600, "stat": {"view": 1000}},
  {"title": "旅行日记", "owner": {"name": "小明", "mid": 2}, "duration": 120, "stat": {"view": 500}},
  {"title": "幕后故事", "owner": {"name": "纪录片爱好者", "mid": 3}, "duration": 300, "stat": {"view": 800}}
]
""".trimIndent()
private val danmakuTestSamples = """
[
  {"content": "测试弹幕", "userId": "123", "type": 1},
  {"content": "另一条弹幕", "userId": "456", "type": 5}
]
""".trimIndent()

private data class JsonRuleEditorEvaluation(
    val plugin: JsonRulePlugin?,
    val ruleError: JsonSourceDiagnostic?,
    val sampleError: JsonSourceDiagnostic?,
    val results: List<JsonRuleTestResult>,
)

@Composable
internal fun JsonRuleSourceEditorScreen(
    plugin: JsonRulePlugin?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var source by rememberSaveable(plugin?.id) {
        mutableStateOf(plugin?.let { sourceEditorJson.encodeToString(JsonRulePlugin.serializer(), it) } ?: newRuleSource)
    }
    var samples by rememberSaveable(plugin?.id) {
        mutableStateOf(if (plugin?.type == "danmaku") danmakuTestSamples else feedTestSamples)
    }
    var checkedSource by remember { mutableStateOf<String?>(null) }
    var checkedSamples by remember { mutableStateOf<String?>(null) }
    var parsedPlugin by remember { mutableStateOf<JsonRulePlugin?>(null) }
    var ruleError by remember { mutableStateOf<JsonSourceDiagnostic?>(null) }
    var sampleError by remember { mutableStateOf<JsonSourceDiagnostic?>(null) }
    var results by remember { mutableStateOf<List<JsonRuleTestResult>>(emptyList()) }
    var checking by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var savedSource by remember { mutableStateOf<String?>(null) }
    var installedId by rememberSaveable(plugin?.id) { mutableStateOf(plugin?.id) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(source, samples) {
        checking = true
        delay(250)
        val evaluated = withContext(Dispatchers.Default) {
            val parsed = runCatching { JsonPluginManager.parsePluginSource(source) }
            val tested = parsed.getOrNull()?.let { runCatching { previewJsonRules(it, samples) } }
            JsonRuleEditorEvaluation(
                plugin = parsed.getOrNull(),
                ruleError = parsed.exceptionOrNull()?.let { diagnoseJsonSource(source, it) },
                sampleError = tested?.exceptionOrNull()?.let { diagnoseJsonSource(samples, it) },
                results = tested?.getOrNull().orEmpty(),
            )
        }
        parsedPlugin = evaluated.plugin
        ruleError = evaluated.ruleError
        sampleError = evaluated.sampleError
        results = evaluated.results
        checkedSource = source
        checkedSamples = samples
        checking = false
    }

    SettingsPageScaffold(
        modifier = modifier,
        title = stringResource(if (plugin == null) R.string.w8s_json_rule_new_title else R.string.w8s_json_rule_edit_title),
        onBack = onBack,
        backContentDescription = stringResource(R.string.w8s_action_back),
        bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        scrollHost = SettingsPageScrollHost.External,
        actions = {
            AppTextButton(
                enabled = !saving && checkedSource == source && parsedPlugin != null && savedSource != source,
                onClick = {
                    saving = true
                    saveError = null
                    val sourceToSave = source
                    scope.launch {
                        try {
                            val installed = JsonPluginManager.installFromSource(sourceToSave, installedId)
                            installedId = installed.id
                            savedSource = sourceToSave
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            saveError = e.message
                        } finally {
                            saving = false
                        }
                    }
                },
            ) { AppText(stringResource(if (saving) R.string.w8s_saving_ellipsis else if (installedId == null) R.string.w8s_install else R.string.w8s_action_save)) }
        },
    ) {
        val scrollState = rememberScrollState()
        StatusBarScrollableContent(scrollState)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(settingsScrollContentPadding(extraHorizontal = 16.dp, extraVertical = 16.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppText(stringResource(R.string.w8s_json_rule_intro1), color = AppContentColors.secondaryText())
            AppText(stringResource(R.string.w8s_json_rule_intro2), style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
            JsonSourceCodeField(
                value = source,
                onValueChange = { if (!saving) { source = it; saveError = null } },
                label = stringResource(R.string.w8s_json_plugin_label),
                modifier = Modifier.fillMaxWidth(),
                minLines = 8,
                maxLines = 18,
                readOnly = saving,
                pluginType = parsedPlugin?.type ?: "feed",
                diagnostic = ruleError.takeIf { checkedSource == source },
            )
            if (checking || checkedSource != source || checkedSamples != samples) {
                AppText(stringResource(R.string.w8s_json_checking))
            } else if (ruleError != null) {
                AppText(stringResource(R.string.w8s_json_fix_error), color = AppContentColors.error())
            } else {
                parsedPlugin?.let {
                    AppText(stringResource(R.string.w8s_json_parsed_summary, it.name, it.rules.size, stringResource(if (it.type == "feed") R.string.w8s_json_type_feed else R.string.w8s_json_type_danmaku)))
                }
            }
            saveError?.let { AppText(stringResource(R.string.w8s_save_failed_format, it), color = AppContentColors.error()) }
            if (savedSource == source) AppText(stringResource(R.string.w8s_json_saved_hint))
            AppText(stringResource(R.string.w8s_json_live_test_title), style = MaterialTheme.typography.titleMedium)
            AppText(stringResource(R.string.w8s_json_live_test_hint), style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextButton(onClick = { samples = feedTestSamples }) { AppText(stringResource(R.string.w8s_json_sample_feed)) }
                AppTextButton(onClick = { samples = danmakuTestSamples }) { AppText(stringResource(R.string.w8s_json_sample_danmaku)) }
            }
            JsonSourceCodeField(
                value = samples,
                onValueChange = { samples = it },
                label = stringResource(R.string.w8s_json_sample_label),
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                maxLines = 12,
                diagnostic = sampleError.takeIf { checkedSamples == samples && checkedSource == source },
            )
            if (!checking && checkedSource == source && checkedSamples == samples && parsedPlugin != null) {
                if (sampleError == null) {
                    AppText(stringResource(R.string.w8s_json_test_summary, results.size, results.count { it.hidden }, results.count { !it.hidden }))
                    results.forEach { result ->
                        AppSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AppText(result.label)
                                AppText(
                                    stringResource(if (result.hidden) R.string.w8s_json_res_hidden else if (result.highlighted) R.string.w8s_json_res_highlighted else R.string.w8s_json_res_kept),
                                    style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                                )
                                AppText(
                                    if (result.matchedRules.isEmpty()) stringResource(R.string.w8s_json_unmatched) else stringResource(R.string.w8s_json_matched_format, result.matchedRules.joinToString(", ")),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
