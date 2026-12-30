package com.android.purebilibili.core.ai

import java.util.Locale
import kotlinx.serialization.Serializable

internal const val MAX_CUSTOM_AI_SKILLS = 24
internal const val MAX_AI_SKILL_INSTRUCTIONS_CHARS = 4_000

/**
 * 声明式 AI Skill（渐进式披露）：
 * - 零代码执行、不新增宿主权限，只编排模型推理步骤与已有原生工具；
 * - 默认仅向模型暴露轻量索引（id + name + 一句话 description），命中后再通过 `skill_load` 按需读取完整指引。
 */
@Serializable
internal data class AiSkill(
    val id: String,
    val name: String,
    val description: String,
    val triggers: List<String> = emptyList(),
    val instructions: String,
    val isBuiltin: Boolean = false,
    val enabled: Boolean = true,
)

internal val BUILTIN_AI_SKILLS: List<AiSkill> = listOf(
    AiSkill(
        id = "night-comfort",
        name = "夜间护眼与助眠",
        description = "用户希望夜间看视频/听视频不刺眼、护眼或助眠定时关闭时使用",
        triggers = listOf("夜间", "护眼", "纯黑", "助眠", "睡前", "太刺眼", "暗黑"),
        instructions = """
            目标：为用户配置柔和省电的夜间观看与助眠体验。
            步骤：
            1. 先调用 `settings_inspect` 查看 `appearance` 与 `playback` 相关当前值，跳过已经达标的条目。
            2. 按用户描述灵活组合 `settings_propose_change`：
               - `appearance.theme_mode` -> `DARK`（深色模式）
               - `appearance.dark_theme_style` -> `AMOLED`（OLED 纯黑背景）
               - `playback.loudness_normalization_enabled` -> `true`（防夜间音量忽大忽小）
               - `playback.sleep_timer_fade_out_enabled` -> `true`（定时结束前渐弱淡出）
               - 若用户提到防打扰/防震动，可一并建议 `animation.haptic_feedback_enabled` -> `false`。
            3. 在回答中简洁说明本次跳过与建议修改的项，并提示在下方确认生效（可一键撤销）。
        """.trimIndent(),
        isBuiltin = true,
    ),
    AiSkill(
        id = "battery-data-saver",
        name = "省电与省流量调优",
        description = "用户反馈耗电、发热、掉帧或想节省移动流量时使用",
        triggers = listOf("省电", "省流", "发热", "烫", "省流量", "掉帧", "续航"),
        instructions = """
            目标：在保证基本观影体验的前提下降低能耗、发热与流量消耗。
            步骤：
            1. 先调用 `settings_inspect` 检查当前 `playback` 与 `animation` 配置。
            2. 仅对未处于节能状态的设置调用 `settings_propose_change`：
               - `playback.hw_decode` -> `true`（优先硬解降低发热）
               - `playback.data_saver_mode` -> `MOBILE_ONLY`（或用户要求全天省流时 `ALWAYS`）
               - `playback.auto_highest_quality_enabled` -> `false`（避免自动拉满高码率）
               - `animation.card_animation_enabled` -> `false`（减少列表渲染开销）
               - 若开启了 `animation.header_blur_enabled`、`animation.bottom_bar_blur_enabled` 或 `appearance.effective_liquid_glass_enabled`，建议按需关闭实时模糊/玻璃材质。
            3. 解释每项调整带来的流畅度与省电收益。
        """.trimIndent(),
        isBuiltin = true,
    ),
    AiSkill(
        id = "focus-watching",
        name = "沉浸专注观赏",
        description = "用户想减少干扰、隐藏播放量点赞数、跳过广告/片头或防误触时使用",
        triggers = listOf("专注", "纯净", "沉浸", "隐藏播放量", "无数字", "跳广告", "空降"),
        instructions = """
            目标：打造少干扰、高专注的纯净观影界面。
            步骤：
            1. 先读取当前 `home`、`playback`、`comments` 相关设置状态。
            2. 按需通过 `settings_propose_change` 组合建议：
               - `content.focus_viewing_hide_stats` -> `true`（隐藏互动数字）
               - `playback.show_detail_related_videos` -> `false`（隐藏详情页相关推荐）
               - `playback.danmaku_tap_interaction_enabled` -> `false`（防误触弹幕弹窗）
               - `playback.auto_skip_op_ed` -> `true`（自动跳过片头片尾）
               - `playback.sponsor_block_enabled` -> `true`（启用空降助手跳过恰饭广告）
            3. 若用户只需要其中一部分，按用户偏好裁剪。
        """.trimIndent(),
        isBuiltin = true,
    ),
    AiSkill(
        id = "tablet-bigscreen",
        name = "平板与大屏调优",
        description = "用户在平板、折叠屏或横屏大屏上优化导航布局与缩放比例时使用",
        triggers = listOf("平板", "折叠屏", "大屏", "侧边栏", "横屏"),
        instructions = """
            目标：优化大屏与平板下的导航效率、视野利用率与旋转体验。
            步骤：
            1. 先调用 `settings_inspect` 查看 `navigation` 与 `appearance` 当前状态。
            2. 按需通过 `settings_propose_change` 建议：
               - `navigation.tablet_use_sidebar` -> `true`（平板使用左侧边栏）
               - `playback.auto_rotate_enabled` -> `true`（跟随设备自动横竖屏）
               - `appearance.app_ui_scale_preset` -> 按偏好选 `COMPACT` 或 `STANDARD`
               - `navigation.is_bottom_bar_floating` -> 按用户偏好选择是否悬浮。
            3. 说明每项对大屏操作顺手度的影响。
        """.trimIndent(),
        isBuiltin = true,
    ),
    AiSkill(
        id = "commute-audio",
        name = "通勤听视频与后台播放",
        description = "用户在通勤、锁屏听播客/听视频或配置画中画小窗与弱网抗卡顿时使用",
        triggers = listOf("通勤", "听视频", "后台播放", "锁屏听", "画中画", "小窗", "弱网", "播客"),
        instructions = """
            目标：让锁屏、切应用或弱网通勤时的连续听看体验顺畅不中断。
            步骤：
            1. 先查询 `playback.background_playback_enabled`、`playback.stop_playback_on_exit`、`playback.mini_player_mode`、`playback.audio_focus_enabled`、`playback.resilient_video_buffer`。
            2. 按用户需求通过 `settings_propose_change` 建议：
               - `playback.background_playback_enabled` -> `true`（主动向用户说明：开启后会同步关闭「离开播放页后停止」）
               - `playback.mini_player_mode` -> `SYSTEM_PIP` 或 `IN_APP_AND_SYSTEM_PIP`
               - `playback.resilient_video_buffer` -> `true`（地铁/弱网抗波动缓冲）
               - `playback.loudness_normalization_enabled` -> `true`（平衡各视频音量）。
            3. 清晰告知联动影响，确认后即可一键应用。
        """.trimIndent(),
        isBuiltin = true,
    ),
    AiSkill(
        id = "motion-glass-tuning",
        name = "动效与材质精调",
        description = "用户想调整一镜到底动画曲线/时长/弹簧/散焦节奏、页面转场、返回手势、液态玻璃光学参数或触感手感时使用",
        triggers = listOf("一镜到底", "动画", "动效", "曲线", "贝塞尔", "弹簧", "阻尼", "刚度", "转场", "丝滑", "干脆", "利落", "回弹", "液态玻璃", "色散", "通透", "震动质感", "手感"),
        instructions = """
            目标：把用户的体感描述精准翻译为 BiliPai 的实时动效与光学材质参数方案。
            步骤：
            1. 先调用 `settings_inspect` 读取实时状态：
               - 涉及一镜到底时，传入 `setting_id="animation.card_transition_motion"` 一次性读取全部 14 项细粒度参数；
               - 涉及液态玻璃时，传入 `setting_id="appearance.effective_liquid_glass_enabled"` 读取全部光学参数；
               - 涉及页面转场/触感/返回手势时，传入 `category="animation"` 或 `settings_list_writable(category="animation")`。
            2. 根据用户描述决定生成单套还是多套方案（绝不编造 settingId）：
               - 若用户想「生成几套方案选一选 / 对比几种风格 / 给我搭配 2-3 套完整配置」，直接调用一次 `settings_propose_profiles` 输出 2–4 套完整差异化方案（例如「极速利落」「丝滑果味」「弹簧灵动」），让用户在下方直接切换标签并一键确认应用。
               - 若用户目标明确，直接并行调用 `settings_propose_change` 调整具体项：
               - 想要「更干脆/快一点」：可选 `animation.card_transition_motion.preset` -> `SNAPPY`（或自定 `duration_ms` 260–300、`return_ratio` 0.78–0.82、`blur_rhythm` -> `TIGHT`）。
               - 想要「更丝滑/舒缓/果味」：可选 `FLUID`/`ELEGANT`（或 `duration_ms` 400–480、`bezier` -> `0.18, 0.84, 0.24, 1.00`、`blur_rhythm` -> `GENTLE`）。
               - 想要「带弹性/物理回弹」：开启 `animation.card_transition_motion.spring_enabled` -> `true`，配合 `spring_damping`（0.86–0.94 轻回弹，1.00 临界无过冲）与 `spring_stiffness`（380–520 更利落，240–340 更柔和）。
               - 想要「全向拖拽返回」：开启 `animation.video_free_drag_return_enabled` -> `true`。
               - 想要调整页面切换/返回风格：调整 `animation.page_transition_style`（miuix/aosp/ios/fade/no_transition）、`animation.scroll_feedback_preset`（STANDARD/GENTLE/LIVELY）、`animation.haptic_texture`（CRISP_TIGHT/SOFT_BALANCED）。
               - 想要调整液态玻璃质感（Android 13+）：调整 `glass.advanced_preset`（READABLE/BALANCED/PRISM/CLASSIC_FROSTED）、`glass.progress`（0%–100%）及 `glass.progressive_blur_radius` / `glass.chromatic_aberration` / `glass.content_distortion` / `glass.content_readability`。
            3. 在回答中用通俗语言说明每个参数改变后的直观手感，并提示用户在下方确认生效（下一次进出视频/切页立即生效，不满意可一键撤销）。
        """.trimIndent(),
        isBuiltin = true,
    ),
    AiSkill(
        id = "visual-deep-dive",
        name = "多模态与视频深度拆解",
        description = "用户发送了图片、截图或视频字幕，希望做精细识别、代码/公式提取或结构化知识笔记时使用",
        triggers = listOf("拆解", "识别图", "看图", "截帧", "画面", "思维导图", "知识笔记", "公式", "截图"),
        instructions = """
            目标：充分发挥多模态视觉与推理能力，对图片、视频画面和字幕给出高信息密度拆解。
            输出要求：
            1. 若附带图片/视频帧：先准确识别画面中的文字、代码、图表、UI 元素或物体细节，再给出结论；看不清处如实说明，绝不编造。
            2. 若附带视频字幕：按「核心结论 → 分点拆解（尽量标注 `MM:SS` 时间点） → 延伸思考/可执行清单」输出，方便用户直接点时间跳转或一键追加到视频笔记草稿。
            3. 保持结构清晰、信息密度高，避免空泛套话。
        """.trimIndent(),
        isBuiltin = true,
    ),
)

internal fun sanitizeSkillId(raw: String): String {
    val slug = raw.trim().lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9_-]+"), "-")
        .trim('-', '_')
        .take(40)
    return if (slug.isNotEmpty()) slug else "custom-${System.currentTimeMillis().toString(36)}"
}

/**
 * 解析标准 `SKILL.md`（支持 YAML frontmatter `--- ... ---` 或普通 Markdown 文本）。
 * 严格拦截包含凭据/密钥的内容，确保 Skill 始终为安全声明式指令。
 */
internal fun parseSkillMarkdown(rawText: String): AiSkill? {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return null
    if (containsSensitiveAiSecret(trimmed)) return null

    var id = ""
    var name = ""
    var description = ""
    val triggers = mutableListOf<String>()
    var body = trimmed

    if (trimmed.startsWith("---")) {
        val afterOpen = trimmed.removePrefix("---").trimStart('\r', '\n')
        val closeIdx = afterOpen.indexOf("\n---")
        if (closeIdx >= 0) {
            val header = afterOpen.substring(0, closeIdx)
            body = afterOpen.substring(closeIdx + 4).trim()
            for (line in header.lines()) {
                val sep = line.indexOf(':')
                if (sep <= 0) continue
                val key = line.substring(0, sep).trim().lowercase(Locale.ROOT)
                val value = line.substring(sep + 1).trim().trim('"', '\'')
                when (key) {
                    "id" -> id = value
                    "name", "title" -> name = value
                    "description", "desc" -> description = value
                    "triggers", "keywords", "tags" -> {
                        value.trim('[', ']').split(',', '，', '、', ';')
                            .map { it.trim().trim('"', '\'') }
                            .filter { it.isNotEmpty() }
                            .forEach { triggers += it }
                    }
                }
            }
        }
    }

    if (name.isBlank()) {
        val firstHeading = body.lines().firstOrNull { it.trim().startsWith("#") }
            ?.trim()?.trimStart('#')?.trim()
        name = firstHeading?.take(48).orEmpty()
    }
    if (name.isBlank()) return null

    if (description.isBlank()) {
        val firstContentLine = body.lines()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
            .orEmpty()
        description = firstContentLine.take(120).ifBlank { "自定义 Skill：$name" }
    }
    val finalInstructions = body.take(MAX_AI_SKILL_INSTRUCTIONS_CHARS).trim()
    if (finalInstructions.isEmpty()) return null

    val finalId = if (id.isNotBlank()) sanitizeSkillId(id) else "custom-${sanitizeSkillId(name)}"
    return AiSkill(
        id = finalId,
        name = name.take(48),
        description = description.take(140),
        triggers = triggers.distinct().take(12),
        instructions = finalInstructions,
        isBuiltin = false,
        enabled = true,
    )
}

/**
 * 渐进式披露索引：只传已启用 Skill 的 `id + name + 一句话说明`，节省 Token。
 */
internal fun buildSkillIndexPrompt(skills: List<AiSkill>): String {
    val active = skills.filter { it.enabled }
    if (active.isEmpty()) return ""
    return buildString {
        append("可用 Skills（按需渐进加载：仅当用户请求明显命中某一场景时调用 `skill_load(skill_id)` 获取完整步骤，未命中无需调用）：\n")
        for (skill in active) {
            append("- `").append(skill.id).append("`（").append(skill.name).append("）：")
                .append(skill.description.take(120)).append('\n')
        }
    }.trimEnd()
}

/**
 * 为不支持函数调用的模型或显式触发词场景提供轻量自动匹配。
 */
internal fun matchAutoTriggeredSkill(
    question: String,
    skills: List<AiSkill>,
): AiSkill? {
    val lower = question.trim().lowercase(Locale.ROOT)
    if (lower.isEmpty()) return null
    val active = skills.filter { it.enabled }
    return active.mapNotNull { skill ->
        val score = skill.triggers.count { trigger ->
            trigger.length >= 2 && lower.contains(trigger.lowercase(Locale.ROOT))
        } + if (lower.contains(skill.name.lowercase(Locale.ROOT))) 3 else 0
        if (score >= 1) score to skill else null
    }.maxByOrNull { it.first }?.second
}
