package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ai.AiSkill
import com.android.purebilibili.core.ai.AiToolArgRule
import com.android.purebilibili.core.ai.AiToolArgType
import com.android.purebilibili.core.ai.AiToolDataScope
import com.android.purebilibili.core.ai.AiToolDescriptor
import com.android.purebilibili.core.ai.AiToolEntrySurface
import com.android.purebilibili.core.ai.AiToolGateDecision
import com.android.purebilibili.core.ai.AiToolGateRequest
import com.android.purebilibili.core.ai.AiToolNameBinding
import com.android.purebilibili.core.ai.AiToolNameMapper
import com.android.purebilibili.core.ai.AiToolStreamResponse
import com.android.purebilibili.core.ai.AiToolValidationResult
import com.android.purebilibili.core.ai.evaluateAiToolAuthorization
import com.android.purebilibili.core.ai.sanitizeAiToolResultForModel
import com.android.purebilibili.core.ai.validateAiToolCalls
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal const val SETTINGS_QUERY_TOOL_INTERNAL_ID = "settings.query"
internal const val SETTINGS_QUERY_TOOL_ADAPTER_NAME = "settings_query"
internal const val SETTINGS_INSPECT_TOOL_INTERNAL_ID = "settings.inspect"
internal const val SETTINGS_INSPECT_TOOL_ADAPTER_NAME = "settings_inspect"
internal const val SETTINGS_LIST_WRITABLE_TOOL_INTERNAL_ID = "settings.list_writable"
internal const val SETTINGS_LIST_WRITABLE_TOOL_ADAPTER_NAME = "settings_list_writable"
internal const val SETTINGS_PROPOSE_CHANGE_TOOL_INTERNAL_ID = "settings.propose_change"
internal const val SETTINGS_PROPOSE_CHANGE_TOOL_ADAPTER_NAME = "settings_propose_change"
internal const val SKILL_LOAD_TOOL_INTERNAL_ID = "skill.load"
internal const val SKILL_LOAD_TOOL_ADAPTER_NAME = "skill_load"
internal const val UI_RENDER_WIDGET_TOOL_INTERNAL_ID = "ui.render_widget"
internal const val UI_RENDER_WIDGET_TOOL_ADAPTER_NAME = "ui_render_widget"
internal const val PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID = "personal.request_context"
internal const val PERSONAL_REQUEST_CONTEXT_TOOL_ADAPTER_NAME = "personal_request_context"
internal const val PERSONAL_PROPOSE_ORG_TOOL_INTERNAL_ID = "personal.propose_organization"
internal const val PERSONAL_PROPOSE_ORG_TOOL_ADAPTER_NAME = "personal_propose_organization"
internal const val PUBLIC_BANGUMI_TODAY_TOOL_INTERNAL_ID = "bangumi.query_today"
internal const val PUBLIC_BANGUMI_TODAY_TOOL_ADAPTER_NAME = "bangumi_query_today"

/**
 * 宿主受控原生工具集：
 * - `settings.query`：只读检索全量非敏感设置条目及当前生效值、是否支持 AI 修改及合法取值；
 * - `settings.inspect`：按 settingId 或分类读取精确当前值、选项与联动约束；
 * - `settings.list_writable`：按分类列出可生成修改建议的原生设置清单及合法取值；
 * - `settings.propose_change`：校验目标值并生成待用户确认的变更建议条目（绝不直接落盘）；
 * - `bangumi.query_today`：纯公开今日番剧查询（不含个人追番态，供系统入口与 MCP 试点复用）。
 */
internal object BiliPaiHostAiTools {
    val settingsQueryDescriptor = AiToolDescriptor(
        internalId = SETTINGS_QUERY_TOOL_INTERNAL_ID,
        adapterName = SETTINGS_QUERY_TOOL_ADAPTER_NAME,
        description = "按关键词或分类只读检索 BiliPai 应用设置，返回 settingId、当前实时值、说明及是否支持 AI 生成修改方案。",
        dataScope = AiToolDataScope.APP_LOCAL_STATE,
        allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
        requiresUserConfirmation = false,
        argRules = listOf(
            AiToolArgRule(name = "query", type = AiToolArgType.STRING, required = true, maxLength = 80),
            AiToolArgRule(name = "category", type = AiToolArgType.STRING, required = false, maxLength = 40),
            AiToolArgRule(name = "limit", type = AiToolArgType.INT, required = false, minInt = 1, maxInt = 12),
        ),
        parametersSchema = buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            putJsonObject("properties") {
                putJsonObject("query") {
                    put("type", "string")
                    put("description", "要查找的设置关键词（中文或英文，如 夜间模式、后台播放、省流量、液态玻璃）")
                }
                putJsonObject("category") {
                    put("type", "string")
                    put("description", "可选分类过滤：appearance、home、navigation、playback、gesture、comments、animation、plugins、system")
                }
                putJsonObject("limit") {
                    put("type", "integer")
                    put("description", "最多返回条数（1-12）")
                }
            }
            putJsonArray("required") { add("query") }
        },
    )

    val settingsInspectDescriptor = AiToolDescriptor(
        internalId = SETTINGS_INSPECT_TOOL_INTERNAL_ID,
        adapterName = SETTINGS_INSPECT_TOOL_ADAPTER_NAME,
        description = "读取指定 setting_id 的实时当前值、合法可选值与联动规则；也可按 category 查看该分类下常用设置的当前配置快照。",
        dataScope = AiToolDataScope.APP_LOCAL_STATE,
        allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
        requiresUserConfirmation = false,
        argRules = listOf(
            AiToolArgRule(name = "setting_id", type = AiToolArgType.STRING, required = false, maxLength = 80),
            AiToolArgRule(name = "category", type = AiToolArgType.STRING, required = false, maxLength = 40),
        ),
        parametersSchema = buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            putJsonObject("properties") {
                putJsonObject("setting_id") {
                    put("type", "string")
                    put("description", "要查看精确当前值的设置 ID（如 appearance.theme_mode）")
                }
                putJsonObject("category") {
                    put("type", "string")
                    put("description", "要查看配置快照的分类：appearance、home、navigation、playback、gesture、comments、animation")
                }
            }
        },
    )

    val settingsListWritableDescriptor = AiToolDescriptor(
        internalId = SETTINGS_LIST_WRITABLE_TOOL_INTERNAL_ID,
        adapterName = SETTINGS_LIST_WRITABLE_TOOL_ADAPTER_NAME,
        description = "列出当前支持通过 settings_propose_change 生成修改建议的 BiliPai 设置 ID、标题与合法可选值。",
        dataScope = AiToolDataScope.APP_LOCAL_STATE,
        allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
        requiresUserConfirmation = false,
        argRules = listOf(
            AiToolArgRule(name = "category", type = AiToolArgType.STRING, required = false, maxLength = 40),
        ),
        parametersSchema = buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            putJsonObject("properties") {
                putJsonObject("category") {
                    put("type", "string")
                    put("description", "可选分类过滤：appearance、home、navigation、playback、gesture、comments、animation")
                }
            }
        },
    )

    val settingsProposeChangeDescriptor = AiToolDescriptor(
        internalId = SETTINGS_PROPOSE_CHANGE_TOOL_INTERNAL_ID,
        adapterName = SETTINGS_PROPOSE_CHANGE_TOOL_ADAPTER_NAME,
        description = "提交一条待用户确认的 BiliPai 设置修改建议（不直接生效，由宿主展示修改前后差异并经用户确认后执行）。可并行多次调用以提出多项联动修改。",
        dataScope = AiToolDataScope.APP_LOCAL_STATE,
        allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
        requiresUserConfirmation = false, // 生成预览方案本身只读无副作用；实际落盘由宿主独立确认票据保护
        argRules = listOf(
            AiToolArgRule(name = "setting_id", type = AiToolArgType.STRING, required = true, maxLength = 80),
            AiToolArgRule(name = "value", type = AiToolArgType.STRING, required = true, maxLength = 40),
            AiToolArgRule(name = "reason", type = AiToolArgType.STRING, required = false, maxLength = 120),
        ),
        parametersSchema = buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            putJsonObject("properties") {
                putJsonObject("setting_id") {
                    put("type", "string")
                    put("description", "目标设置的规范 settingId（须来自 settings_query / settings_list_writable）")
                }
                putJsonObject("value") {
                    put("type", "string")
                    put("description", "目标值（布尔项填 true 或 false；枚举项填标准枚举值如 DARK、AMOLED、MIUIX、MOBILE_ONLY、1.5）")
                }
                putJsonObject("reason") {
                    put("type", "string")
                    put("description", "给用户看的简短修改理由")
                }
            }
            putJsonArray("required") {
                add("setting_id")
                add("value")
            }
        },
    )

    val publicBangumiTodayDescriptor = AiToolDescriptor(
        internalId = PUBLIC_BANGUMI_TODAY_TOOL_INTERNAL_ID,
        adapterName = PUBLIC_BANGUMI_TODAY_TOOL_ADAPTER_NAME,
        description = "只读查询公开的今日番剧更新时间表，不包含个人追番状态。",
        dataScope = AiToolDataScope.PUBLIC_DATA,
        allowedSurfaces = setOf(
            AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            AiToolEntrySurface.ANDROID_APP_FUNCTIONS,
            AiToolEntrySurface.LOCAL_MCP_PILOT,
        ),
        requiresUserConfirmation = false,
        argRules = listOf(
            AiToolArgRule(name = "limit", type = AiToolArgType.INT, required = false, minInt = 1, maxInt = 8),
        ),
        parametersSchema = buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            putJsonObject("properties") {
                putJsonObject("limit") {
                    put("type", "integer")
                    put("description", "最多返回条数（1-8）")
                }
            }
        },
    )

    val skillLoadDescriptor = AiToolDescriptor(
        internalId = SKILL_LOAD_TOOL_INTERNAL_ID,
        adapterName = SKILL_LOAD_TOOL_ADAPTER_NAME,
        description = "按需渐进加载指定 Skill 的完整工作流指引（仅当用户需求命中系统提示中的某个 Skill 时调用）。",
        dataScope = AiToolDataScope.APP_LOCAL_STATE,
        allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
        requiresUserConfirmation = false,
        argRules = listOf(
            AiToolArgRule(name = "skill_id", type = AiToolArgType.STRING, required = true, maxLength = 64),
        ),
        parametersSchema = buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            putJsonObject("properties") {
                putJsonObject("skill_id") {
                    put("type", "string")
                    put("description", "要加载的 Skill ID（来自可用 Skills 列表）")
                }
            }
            putJsonArray("required") { add("skill_id") }
        },
    )

    val uiRenderWidgetDescriptor = AiToolDescriptor(
        internalId = UI_RENDER_WIDGET_TOOL_INTERNAL_ID,
        adapterName = UI_RENDER_WIDGET_TOOL_ADAPTER_NAME,
        description = "在回答中实时渲染一个原生交互式 Intelligent UI 组件（支持 metrics 指标看板、comparison 方案对比、checklist 可勾选清单、bar_chart 柱状对比图、callout 结论卡、action_group 快捷操作组）。仅在可视化/交互组件能显著提升阅读与操作效率时按需调用。",
        dataScope = AiToolDataScope.APP_LOCAL_STATE,
        allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
        requiresUserConfirmation = false,
        argRules = listOf(
            AiToolArgRule(name = "spec_json", type = AiToolArgType.STRING, required = true, maxLength = 3_600),
        ),
        parametersSchema = buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            putJsonObject("properties") {
                putJsonObject("spec_json") {
                    put("type", "string")
                    put(
                        "description",
                        "严格 JSON 字符串，顶层包含 type（metrics|comparison|checklist|bar_chart|callout|action_group）、title 与对应数据字段",
                    )
                }
            }
            putJsonArray("required") { add("spec_json") }
        },
    )

    val personalRequestContextDescriptor = AiToolDescriptor(
        internalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
        adapterName = PERSONAL_REQUEST_CONTEXT_TOOL_ADAPTER_NAME,
        description = "当用户主动要求分析其 B 站观看历史、今日关注动态、公开收藏夹、个人关注或近期点赞，且本轮尚未附带个人数据快照时，向宿主发起一次性读取授权请求（绝不直接返回个人数据，由宿主展示授权卡并经用户本次确认后才读取）。",
        dataScope = AiToolDataScope.ACCOUNT_PRIVATE_DATA,
        allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
        requiresUserConfirmation = false, // 仅发起待确认请求本身不读取数据；实际读取由宿主一次性确认票据保护
        argRules = listOf(
            AiToolArgRule(
                name = "source",
                type = AiToolArgType.STRING,
                required = true,
                maxLength = 32,
                allowedValues = setOf("watch_history", "dynamic_digest", "favorite_folders", "followings", "liked_videos"),
            ),
            AiToolArgRule("history_query", AiToolArgType.STRING, maxLength = 60),
            AiToolArgRule(
                name = "window",
                type = AiToolArgType.STRING,
                required = false,
                maxLength = 16,
                allowedValues = setOf("7d", "30d"),
            ),
            AiToolArgRule(
                name = "reason",
                type = AiToolArgType.STRING,
                required = false,
                maxLength = 120,
            ),
        ),
        parametersSchema = buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            putJsonObject("properties") {
                putJsonObject("source") {
                    put("type", "string")
                    put("description", "请求解读的数据类型：watch_history（观看历史）、dynamic_digest（今日关注动态）、favorite_folders（公开收藏夹）、followings（个人关注）、liked_videos（近期点赞）")
                }
                putJsonObject("history_query") {
                    put("type", "string")
                    put("description", "仅找回看过的视频时填写，提取标题、UP 主或 BV 号关键词，空格分隔多个必须匹配的词，不含日期及问句")
                }
                putJsonObject("window") {
                    put("type", "string")
                    put("description", "仅 watch_history 可选：7d（近 7 天）或 30d（近 30 天）")
                }
                putJsonObject("reason") {
                    put("type", "string")
                    put("description", "向用户展示的简短读取用途说明")
                }
            }
            putJsonArray("required") { add("source") }
        },
    )

    val personalProposeOrganizationDescriptor = AiToolDescriptor(
        internalId = PERSONAL_PROPOSE_ORG_TOOL_INTERNAL_ID,
        adapterName = PERSONAL_PROPOSE_ORG_TOOL_ADAPTER_NAME,
        description = "仅在用户明确要求整理收藏夹或调整关注分组、且上下文中已有真实目标 ID 时调用：生成一条待用户确认的可逆 B 站账号整理草案（绝不直接执行写入，由宿主弹出确认弹窗并支持一键撤销）。仅支持 add_video_to_favorite（归类视频到公开收藏夹）与 set_follow_group（调整已关注 UP 主分组），绝不支持删除、清空或取消关注。",
        dataScope = AiToolDataScope.ACCOUNT_PRIVATE_DATA,
        allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
        requiresUserConfirmation = false, // 生成预览草案本身只读；实际远端写入由宿主独立一次性确认票据保护
        argRules = listOf(
            AiToolArgRule(
                name = "action",
                type = AiToolArgType.STRING,
                required = true,
                maxLength = 32,
                allowedValues = setOf("add_video_to_favorite", "set_follow_group"),
            ),
            AiToolArgRule(name = "target_id", type = AiToolArgType.STRING, required = true, maxLength = 32),
            AiToolArgRule(name = "target_label", type = AiToolArgType.STRING, required = false, maxLength = 64),
            AiToolArgRule(name = "destination_id", type = AiToolArgType.STRING, required = true, maxLength = 64),
            AiToolArgRule(name = "reason", type = AiToolArgType.STRING, required = false, maxLength = 120),
        ),
        parametersSchema = buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            putJsonObject("properties") {
                putJsonObject("action") {
                    put("type", "string")
                    put("description", "操作类型：add_video_to_favorite（添加视频到公开收藏夹）或 set_follow_group（设置已关注 UP 主分组）")
                }
                putJsonObject("target_id") {
                    put("type", "string")
                    put("description", "目标对象 ID：add_video_to_favorite 填视频 bvid（如 BV1...），set_follow_group 填 UP 主 mid")
                }
                putJsonObject("target_label") {
                    put("type", "string")
                    put("description", "给用户展示的目标名称（视频标题或 UP 主昵称）")
                }
                putJsonObject("destination_id") {
                    put("type", "string")
                    put("description", "目标位置 ID：add_video_to_favorite 填公开收藏夹 folder_id；set_follow_group 填分组 tag_id（多个用逗号分隔，0 表示默认分组）")
                }
                putJsonObject("reason") {
                    put("type", "string")
                    put("description", "给用户看的简短整理理由")
                }
            }
            putJsonArray("required") {
                add("action")
                add("target_id")
                add("destination_id")
            }
        },
    )

    val settingsAssistantTools: List<AiToolDescriptor> = listOf(
        assistantSearchTool,
        assistantPlaylistTool,
        settingsQueryDescriptor,
        settingsInspectDescriptor,
        settingsListWritableDescriptor,
        settingsProposeChangeDescriptor,
        personalRequestContextDescriptor,
        personalProposeOrganizationDescriptor,
        skillLoadDescriptor,
        uiRenderWidgetDescriptor,
    )

    val registry: Map<String, AiToolDescriptor> =
        (settingsAssistantTools + publicBangumiTodayDescriptor).associateBy { it.internalId }

    val nameMapper: AiToolNameMapper = AiToolNameMapper(
        registry.values.map { AiToolNameBinding(it.internalId, it.adapterName) }
    )

    val argRulesByInternalId: Map<String, List<AiToolArgRule>> =
        registry.mapValues { (_, descriptor) -> descriptor.argRules }
}

internal data class SettingsToolExecutionOutcome(
    val callId: String,
    val adapterName: String,
    val executed: Boolean,
    val contentForModel: String,
    val proposedChange: AssistantSettingChangeItem? = null,
    val personalContextRequest: PendingPersonalContextAuthRequest? = null,
    val proposedOrganizationItem: PersonalOrganizationItem? = null,
    val liveWidget: IntelligentUiSpec? = null,
    val discoveredSettingIds: List<String> = emptyList(),
    val loadedSkillName: String? = null,
    val activitySummary: String = "",
)

internal data class NativeSettingsToolHandlers(
    val querySettings: suspend (query: String, category: String?, limit: Int) -> List<NativeSettingsQueryItem>,
    val inspectSettings: suspend (settingId: String?, category: String?) -> List<NativeSettingsQueryItem>,
    val listWritableSettings: suspend (category: String?) -> List<NativeSettingsQueryItem>,
    val proposeChange: suspend (settingId: String, value: String, reason: String) -> NativeProposeChangeOutcome,
    val proposeOrganization: suspend (
        action: String,
        targetId: String,
        targetLabel: String,
        destinationId: String,
        reason: String,
    ) -> ProposePersonalOrganizationOutcome = { _, _, _, _, _ ->
        ProposePersonalOrganizationOutcome.Rejected("UNSUPPORTED", "当前会话未启用个人整理提案")
    },
    val loadSkill: suspend (skillId: String) -> AiSkill? = { null },
    val videoSession: AssistantVideoSession? = null,
)

internal data class NativeSettingsQueryItem(
    val settingId: String,
    val title: String,
    val category: String,
    val currentValue: String,
    val subtitle: String,
    val writable: Boolean = false,
    val options: List<String> = emptyList(),
    val coupledWith: List<String> = emptyList(),
)

internal sealed interface NativeProposeChangeOutcome {
    data class Proposed(val item: AssistantSettingChangeItem) : NativeProposeChangeOutcome
    data class Rejected(val code: String, val message: String) : NativeProposeChangeOutcome
}

internal suspend fun executeNativeSettingsAssistantToolCalls(
    response: AiToolStreamResponse,
    previouslySeenCallIds: Set<String>,
    stepsAlreadyUsed: Int = 0,
    baseGateRequest: (toolInternalId: String, stepIndex: Int) -> AiToolGateRequest,
    handlers: NativeSettingsToolHandlers,
): List<SettingsToolExecutionOutcome> {
    val validated = validateAiToolCalls(
        response = response,
        mapper = BiliPaiHostAiTools.nameMapper,
        argRulesByInternalId = BiliPaiHostAiTools.argRulesByInternalId,
        previouslySeenCallIds = previouslySeenCallIds,
    )
    var stepsUsed = stepsAlreadyUsed
    return validated.map { item ->
        when (item) {
            is AiToolValidationResult.Invalid -> SettingsToolExecutionOutcome(
                callId = item.callId.orEmpty(),
                adapterName = item.adapterName.orEmpty(),
                executed = false,
                contentForModel = buildJsonObject {
                    put("error", item.error.name)
                    put("detail", item.detail)
                }.toString(),
            )
            is AiToolValidationResult.Valid -> {
                val decision = evaluateAiToolAuthorization(
                    registry = BiliPaiHostAiTools.registry,
                    request = baseGateRequest(item.internalId, stepsUsed),
                    hasHostIssuedConfirmation = false,
                )
                when (decision) {
                    is AiToolGateDecision.Denied -> SettingsToolExecutionOutcome(
                        callId = item.callId,
                        adapterName = item.adapterName,
                        executed = false,
                        contentForModel = buildJsonObject {
                            put("error", decision.reason.name)
                            put("detail", decision.detail)
                        }.toString(),
                    )
                    is AiToolGateDecision.Allowed -> {
                        stepsUsed += 1
                        dispatchAllowedSettingsTool(item, handlers)
                    }
                }
            }
        }
    }
}

private suspend fun dispatchAllowedSettingsTool(
    item: AiToolValidationResult.Valid,
    handlers: NativeSettingsToolHandlers,
): SettingsToolExecutionOutcome = when (item.internalId) {
    VIDEO_SEARCH_TOOL_ID, VIDEO_PLAYLIST_TOOL_ID -> handlers.videoSession?.execute(item)
        ?: SettingsToolExecutionOutcome(item.callId, item.adapterName, false, """{"error":"VIDEO_UNAVAILABLE"}""")
    SETTINGS_QUERY_TOOL_INTERNAL_ID -> {
        val query = item.normalizedArgs["query"]?.content.orEmpty()
        val category = item.normalizedArgs["category"]?.content
        val limit = (item.normalizedArgs["limit"]?.intOrNull ?: 6).coerceIn(1, 12)
        val entries = handlers.querySettings(query, category, limit).take(limit)
        val payload = formatQueryItemsJson(query = query, category = category, entries = entries)
        SettingsToolExecutionOutcome(
            callId = item.callId,
            adapterName = item.adapterName,
            executed = true,
            contentForModel = sanitizeAiToolResultForModel(payload),
            discoveredSettingIds = entries.map { it.settingId },
            activitySummary = "检索「$query」（命中 ${entries.size} 项）",
        )
    }
    SETTINGS_INSPECT_TOOL_INTERNAL_ID -> {
        val settingId = item.normalizedArgs["setting_id"]?.content
        val category = item.normalizedArgs["category"]?.content
        val entries = handlers.inspectSettings(settingId, category).take(12)
        val payload = formatQueryItemsJson(query = settingId.orEmpty(), category = category, entries = entries)
        SettingsToolExecutionOutcome(
            callId = item.callId,
            adapterName = item.adapterName,
            executed = true,
            contentForModel = sanitizeAiToolResultForModel(payload),
            discoveredSettingIds = entries.map { it.settingId },
            activitySummary = if (!settingId.isNullOrBlank()) "读取设置状态「$settingId」" else "读取分类状态「${category ?: "常用"}」",
        )
    }
    SETTINGS_LIST_WRITABLE_TOOL_INTERNAL_ID -> {
        val category = item.normalizedArgs["category"]?.content
        val entries = handlers.listWritableSettings(category)
        val payload = buildJsonObject {
            if (!category.isNullOrBlank()) put("category", category)
            put("totalWritable", entries.size)
            putJsonArray("writableSettings") {
                for (entry in entries.take(30)) {
                    addJsonObject {
                        put("settingId", entry.settingId)
                        put("title", entry.title.take(60))
                        put("category", entry.category.take(30))
                        put("currentValue", entry.currentValue.take(40))
                        if (entry.options.isNotEmpty()) {
                            putJsonArray("options") { entry.options.forEach { add(it) } }
                        }
                    }
                }
            }
        }.toString()
        SettingsToolExecutionOutcome(
            callId = item.callId,
            adapterName = item.adapterName,
            executed = true,
            contentForModel = sanitizeAiToolResultForModel(payload),
            activitySummary = "查看可修改设置清单（${entries.size} 项）",
        )
    }
    SETTINGS_PROPOSE_CHANGE_TOOL_INTERNAL_ID -> {
        val settingId = item.normalizedArgs["setting_id"]?.content.orEmpty()
        val value = item.normalizedArgs["value"]?.content.orEmpty()
        val reason = item.normalizedArgs["reason"]?.content.orEmpty()
        when (val outcome = handlers.proposeChange(settingId, value, reason)) {
            is NativeProposeChangeOutcome.Rejected -> SettingsToolExecutionOutcome(
                callId = item.callId,
                adapterName = item.adapterName,
                executed = false,
                contentForModel = sanitizeAiToolResultForModel(
                    buildJsonObject {
                        put("proposed", false)
                        put("error", outcome.code)
                        put("detail", outcome.message)
                    }.toString()
                ),
            )
            is NativeProposeChangeOutcome.Proposed -> {
                val change = outcome.item
                val payload = buildJsonObject {
                    put("proposed", true)
                    put("requiresUserConfirmation", true)
                    put("settingId", change.settingId)
                    put("title", change.title)
                    put("currentValue", change.currentDisplayValue)
                    put("targetValue", change.targetDisplayValue)
                    put("alreadyAtTarget", change.alreadyAtTarget)
                    put("effect", change.effectDescription)
                    change.coupledHint?.let { put("coupledEffect", it) }
                    change.unavailableReason?.let { put("unavailableReason", it) }
                }.toString()
                SettingsToolExecutionOutcome(
                    callId = item.callId,
                    adapterName = item.adapterName,
                    executed = true,
                    contentForModel = sanitizeAiToolResultForModel(payload),
                    proposedChange = change,
                    discoveredSettingIds = listOf(change.settingId),
                    activitySummary = "生成修改建议：${change.title}（${change.currentDisplayValue} → ${change.targetDisplayValue}）",
                )
            }
        }
    }
    PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID -> {
        val rawSource = item.normalizedArgs["source"]?.content.orEmpty()
        val parsedSource = parsePersonalContextSourceArg(rawSource)
        if (parsedSource == null) {
            SettingsToolExecutionOutcome(
                callId = item.callId,
                adapterName = item.adapterName,
                executed = false,
                contentForModel = buildJsonObject {
                    put("error", "INVALID_PERSONAL_SOURCE")
                    put("detail", "不支持的个人数据类型：$rawSource")
                }.toString(),
            )
        } else {
            val window = parsePersonalContextWindowArg(item.normalizedArgs["window"]?.content)
            val reason = item.normalizedArgs["reason"]?.content.orEmpty().trim().take(120)
            val authReq = PendingPersonalContextAuthRequest(
                source = parsedSource,
                historyQuery = if (parsedSource == PersonalContextSource.WATCH_HISTORY) {
                    item.normalizedArgs["history_query"]?.content.orEmpty().trim()
                } else "",
                historyWindow = window,
                reason = reason.ifBlank { "用于解答你当前关于${parsedSource.title}的分析提问" },
            )
            val payload = buildJsonObject {
                put("status", "AWAITING_USER_AUTHORIZATION")
                put("source", rawSource)
                put("sourceTitle", parsedSource.title)
                if (parsedSource == PersonalContextSource.WATCH_HISTORY) {
                    put("window", window.title)
                }
                put("requiresUserConfirmation", true)
                put(
                    "note",
                    "宿主已向用户展示一次性授权卡片；在用户确认前你未获得任何个人数据，请简洁引导用户在下方卡片选择统计摘要或样本明细并点击授权。",
                )
            }.toString()
            SettingsToolExecutionOutcome(
                callId = item.callId,
                adapterName = item.adapterName,
                executed = true,
                contentForModel = sanitizeAiToolResultForModel(payload),
                personalContextRequest = authReq,
                activitySummary = "请求一次性授权读取「${parsedSource.title}」",
            )
        }
    }
    PERSONAL_PROPOSE_ORG_TOOL_INTERNAL_ID -> {
        val action = item.normalizedArgs["action"]?.content.orEmpty()
        val targetId = item.normalizedArgs["target_id"]?.content.orEmpty()
        val targetLabel = item.normalizedArgs["target_label"]?.content.orEmpty()
        val destinationId = item.normalizedArgs["destination_id"]?.content.orEmpty()
        val reason = item.normalizedArgs["reason"]?.content.orEmpty()
        when (val outcome = handlers.proposeOrganization(action, targetId, targetLabel, destinationId, reason)) {
            is ProposePersonalOrganizationOutcome.Rejected -> SettingsToolExecutionOutcome(
                callId = item.callId,
                adapterName = item.adapterName,
                executed = false,
                contentForModel = sanitizeAiToolResultForModel(
                    buildJsonObject {
                        put("proposed", false)
                        put("error", outcome.code)
                        put("detail", outcome.message)
                    }.toString()
                ),
            )
            is ProposePersonalOrganizationOutcome.Proposed -> {
                val orgItem = outcome.item
                val payload = buildJsonObject {
                    put("proposed", true)
                    put("requiresUserConfirmation", true)
                    put("action", orgItem.kind.title)
                    put("target", orgItem.targetLabel)
                    put("currentState", orgItem.currentStateLabel)
                    put("proposedState", orgItem.proposedStateLabel)
                    put("alreadyAtTarget", orgItem.alreadyAtTarget)
                }.toString()
                SettingsToolExecutionOutcome(
                    callId = item.callId,
                    adapterName = item.adapterName,
                    executed = true,
                    contentForModel = sanitizeAiToolResultForModel(payload),
                    proposedOrganizationItem = orgItem,
                    activitySummary = "生成整理建议：${orgItem.targetLabel} → ${orgItem.proposedStateLabel}",
                )
            }
        }
    }
    SKILL_LOAD_TOOL_INTERNAL_ID -> {
        val skillId = item.normalizedArgs["skill_id"]?.content.orEmpty()
        val skill = handlers.loadSkill(skillId)
        if (skill == null || !skill.enabled) {
            SettingsToolExecutionOutcome(
                callId = item.callId,
                adapterName = item.adapterName,
                executed = false,
                contentForModel = buildJsonObject {
                    put("error", "SKILL_NOT_FOUND")
                    put("detail", "未找到已启用的 Skill：$skillId")
                }.toString(),
            )
        } else {
            val payload = buildJsonObject {
                put("skillId", skill.id)
                put("name", skill.name)
                put("instructions", skill.instructions)
            }.toString()
            SettingsToolExecutionOutcome(
                callId = item.callId,
                adapterName = item.adapterName,
                executed = true,
                contentForModel = sanitizeAiToolResultForModel(payload, maxChars = 4_200),
                loadedSkillName = skill.name,
                activitySummary = "加载 Skill「${skill.name}」",
            )
        }
    }
    UI_RENDER_WIDGET_TOOL_INTERNAL_ID -> {
        val rawSpec = item.normalizedArgs["spec_json"]?.content.orEmpty()
        val parsed = parseIntelligentUiSpec(rawSpec)
        if (parsed == null) {
            SettingsToolExecutionOutcome(
                callId = item.callId,
                adapterName = item.adapterName,
                executed = false,
                contentForModel = buildJsonObject {
                    put("rendered", false)
                    put("error", "INVALID_WIDGET_SPEC")
                    put("detail", "组件 JSON 格式不合法或包含不允许的字段，请改用简洁 Markdown 或修正 JSON")
                }.toString(),
            )
        } else {
            val widgetTitle = when (parsed) {
                is IntelligentUiSpec.Metrics -> parsed.title
                is IntelligentUiSpec.Comparison -> parsed.title
                is IntelligentUiSpec.Checklist -> parsed.title
                is IntelligentUiSpec.BarChart -> parsed.title
                is IntelligentUiSpec.Callout -> parsed.title
                is IntelligentUiSpec.ActionGroup -> parsed.title
                is IntelligentUiSpec.Timeline -> parsed.title
            }
            SettingsToolExecutionOutcome(
                callId = item.callId,
                adapterName = item.adapterName,
                executed = true,
                contentForModel = buildJsonObject {
                    put("rendered", true)
                    put("title", widgetTitle)
                }.toString(),
                liveWidget = parsed,
                activitySummary = "渲染实时交互组件「$widgetTitle」",
            )
        }
    }
    else -> SettingsToolExecutionOutcome(
        callId = item.callId,
        adapterName = item.adapterName,
        executed = false,
        contentForModel = """{"error":"UNSUPPORTED_LOCAL_EXECUTOR"}""",
    )
}

private fun formatQueryItemsJson(
    query: String,
    category: String?,
    entries: List<NativeSettingsQueryItem>,
): String = buildJsonObject {
    if (query.isNotBlank()) put("query", query)
    if (!category.isNullOrBlank()) put("category", category)
    put("count", entries.size)
    putJsonArray("matches") {
        for (entry in entries) {
            addJsonObject {
                put("settingId", entry.settingId)
                put("title", entry.title.take(100))
                put("category", entry.category.take(40))
                put("currentValue", entry.currentValue.ifBlank { "未知" }.take(100))
                put("subtitle", entry.subtitle.take(160))
                put("writable", entry.writable)
                if (entry.options.isNotEmpty()) {
                    putJsonArray("options") { entry.options.forEach { add(it) } }
                }
                if (entry.coupledWith.isNotEmpty()) {
                    putJsonArray("coupledWith") { entry.coupledWith.forEach { add(it) } }
                }
            }
        }
    }
}.toString()

/**
 * 兼容旧测试入口：在设置助手上下文内执行经过严格校验与宿主授权裁决的只读 `settings.query` 调用。
 */
internal suspend fun executeAllowlistedSettingsToolCalls(
    response: AiToolStreamResponse,
    previouslySeenCallIds: Set<String>,
    baseGateRequest: (toolInternalId: String, stepIndex: Int) -> AiToolGateRequest,
    querySettings: suspend (query: String, limit: Int) -> List<SettingsAssistantContextEntry>,
): List<SettingsToolExecutionOutcome> = executeNativeSettingsAssistantToolCalls(
    response = response,
    previouslySeenCallIds = previouslySeenCallIds,
    baseGateRequest = baseGateRequest,
    handlers = NativeSettingsToolHandlers(
        querySettings = { q, _, limit ->
            querySettings(q, limit).map {
                NativeSettingsQueryItem(
                    settingId = it.settingId,
                    title = it.title,
                    category = "",
                    currentValue = it.currentValue,
                    subtitle = it.subtitle,
                )
            }
        },
        inspectSettings = { _, _ -> emptyList() },
        listWritableSettings = { emptyList() },
        proposeChange = { _, _, _ -> NativeProposeChangeOutcome.Rejected("UNSUPPORTED", "Read-only test executor") },
    ),
)
