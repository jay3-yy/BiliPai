package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.plugin.ExternalPluginInstallDecision
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.core.plugin.kotlinpkg.ExternalKotlinPluginPayloadEntry
import com.android.purebilibili.core.plugin.kotlinpkg.ExternalKotlinPluginPayloadType
import com.android.purebilibili.core.plugin.kotlinpkg.InstalledExternalPluginPackage
import com.android.purebilibili.core.plugin.skin.InstalledUiSkinPackage
import com.android.purebilibili.core.plugin.skin.UiSkinManifest
import com.android.purebilibili.core.plugin.skin.UiSkinPackagePreview
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class PluginCapabilityUiModel(
    val capability: PluginCapability,
    val label: String,
    val description: String,
    val requiresExplicitApproval: Boolean
)

data class ExternalPluginInstallPreviewUiModel(
    val title: String,
    val subtitle: String,
    val packageHashText: String,
    val signerText: String,
    val sensitiveCapabilityLabels: List<String>
)

data class ExternalKotlinPluginEntryUiState(
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val enabled: Boolean,
)

fun resolveExternalKotlinPluginEntryUiState(): ExternalKotlinPluginEntryUiState =
    ExternalKotlinPluginEntryUiState(
        title = localizedString(R.string.w16a_plg_kotlin_title, "Kotlin 插件包（.bpplugin）"),
        subtitle = localizedString(R.string.w16a_plg_kotlin_sub, "开发中功能：暂无法修改软件机制或运行插件代码，已暂时锁定"),
        badgeText = localizedString(R.string.plug_ext_kotlin_badge, "开发中"),
        enabled = false,
    )

data class InstalledExternalPluginPackageUiModel(
    val pluginId: String,
    val packageSha256: String,
    val title: String,
    val subtitle: String,
    val stateText: String,
    val packageHashText: String,
    val signerText: String,
    val grantedCapabilityLabels: List<String>
)

data class UiSkinPackagePreviewUiModel(
    val title: String,
    val subtitle: String,
    val packageHashText: String,
    val assetSummaryText: String,
    val sourceText: String,
    val licenseText: String,
    val shareText: String,
    val officialAssetText: String
)

data class InstalledUiSkinPreviewUiModel(
    val title: String,
    val subtitle: String,
    val packageHashText: String,
    val assetSummaryText: String,
    val sourceText: String,
    val licenseText: String,
    val shareText: String,
    val officialAssetText: String,
    val canDelete: Boolean
)

data class UiSkinImagePreviewItem(
    val label: String,
    val localPath: String,
    val isVideo: Boolean = false,
)

private val capabilityOrder = listOf(
    PluginCapability.PLAYER_STATE,
    PluginCapability.PLAYER_CONTROL,
    PluginCapability.PLAYBACK_CDN,
    PluginCapability.DANMAKU_STREAM,
    PluginCapability.DANMAKU_MUTATION,
    PluginCapability.RECOMMENDATION_CANDIDATES,
    PluginCapability.LOCAL_HISTORY_READ,
    PluginCapability.LOCAL_FEEDBACK_READ,
    PluginCapability.NETWORK,
    PluginCapability.PLUGIN_STORAGE,
    PluginCapability.EXTERNAL_MEDIA_PLAYBACK
)

private val explicitApprovalCapabilities = setOf(
    PluginCapability.PLAYER_CONTROL,
    PluginCapability.PLAYBACK_CDN,
    PluginCapability.DANMAKU_MUTATION,
    PluginCapability.LOCAL_HISTORY_READ,
    PluginCapability.LOCAL_FEEDBACK_READ,
    PluginCapability.NETWORK,
    PluginCapability.PLUGIN_STORAGE,
    PluginCapability.EXTERNAL_MEDIA_PLAYBACK
)

fun resolvePluginCapabilityUiModels(
    capabilities: Set<PluginCapability>
): List<PluginCapabilityUiModel> {
    return capabilities
        .sortedBy { capabilityOrder.indexOf(it).let { index -> if (index >= 0) index else Int.MAX_VALUE } }
        .map { capability ->
            PluginCapabilityUiModel(
                capability = capability,
                label = capability.label,
                description = capability.description,
                requiresExplicitApproval = capability in explicitApprovalCapabilities
            )
        }
}

fun resolveJsonRulePluginCapabilities(type: String): Set<PluginCapability> {
    return when (type) {
        "feed" -> setOf(PluginCapability.RECOMMENDATION_CANDIDATES)
        "danmaku" -> setOf(
            PluginCapability.DANMAKU_STREAM,
            PluginCapability.DANMAKU_MUTATION
        )
        else -> emptySet()
    }
}

fun buildExternalPluginInstallPreview(
    decision: ExternalPluginInstallDecision
): ExternalPluginInstallPreviewUiModel {
    return when (decision) {
        is ExternalPluginInstallDecision.RequiresUserApproval -> ExternalPluginInstallPreviewUiModel(
            title = decision.manifest.displayName,
            subtitle = "${decision.manifest.pluginId} · v${decision.manifest.version}",
            packageHashText = "SHA-256: ${decision.packageSha256}",
            signerText = if (decision.signerTrusted) localizedString(R.string.w16a_plg_sig_trusted, "签名可信") else localizedString(R.string.w16a_plg_sig_untrusted, "签名未信任"),
            sensitiveCapabilityLabels = resolvePluginCapabilityUiModels(decision.sensitiveCapabilities)
                .map { it.label }
        )
        is ExternalPluginInstallDecision.Rejected -> ExternalPluginInstallPreviewUiModel(
            title = localizedString(R.string.w16a_plg_cannot_install, "插件不可安装"),
            subtitle = decision.reason,
            packageHashText = "",
            signerText = localizedString(R.string.w16a_rejected, "已拒绝"),
            sensitiveCapabilityLabels = emptyList()
        )
    }
}

fun buildExternalPluginPayloadSummary(
    payloadEntries: List<ExternalKotlinPluginPayloadEntry>
): String {
    if (payloadEntries.isEmpty()) return localizedString(R.string.w16a_plg_payload_none, "载荷：无，当前不执行")

    val labels = buildList {
        if (payloadEntries.any { it.type == ExternalKotlinPluginPayloadType.CLASSES_JAR }) {
            add("classes.jar")
        }
        if (payloadEntries.any { it.type == ExternalKotlinPluginPayloadType.CLASSES_DEX }) {
            add("classes.dex")
        }
        val otherCount = payloadEntries.count { it.type == ExternalKotlinPluginPayloadType.OTHER }
        if (otherCount > 0) {
            add(localizedString(R.string.w16a_plg_other_files_fmt, "其他文件 $otherCount 个", otherCount))
        }
    }
    return localizedString(R.string.w16a_plg_payload_items_fmt, "载荷：${labels.joinToString("、")}，当前不执行", labels.joinToString("、"))
}

fun buildInstalledExternalPluginUiModels(
    installedPackages: List<InstalledExternalPluginPackage>
): List<InstalledExternalPluginPackageUiModel> {
    return installedPackages
        .sortedBy { it.manifest.displayName }
        .map { installed ->
            InstalledExternalPluginPackageUiModel(
                pluginId = installed.manifest.pluginId,
                packageSha256 = installed.packageSha256,
                title = installed.manifest.displayName,
                subtitle = "${installed.manifest.pluginId} · v${installed.manifest.version}",
                stateText = if (installed.enabled) localizedString(R.string.w15_enabled, "已启用") else localizedString(R.string.w16a_plg_saved_inactive, "已保存，暂不运行"),
                packageHashText = "SHA-256: ${installed.packageSha256}",
                signerText = if (installed.signerSha256.isNullOrBlank()) localizedString(R.string.w16a_plg_sig_untrusted, "签名未信任") else localizedString(R.string.w16a_plg_sig_trusted, "签名可信"),
                grantedCapabilityLabels = resolvePluginCapabilityUiModels(installed.grantedCapabilities)
                    .map { it.label }
            )
        }
}

fun buildUiSkinPackagePreview(
    preview: UiSkinPackagePreview
): UiSkinPackagePreviewUiModel {
    val manifest = preview.manifest
    val sourceName = manifest.styleSourceName?.takeIf { it.isNotBlank() } ?: localizedString(R.string.w16a_undeclared, "未声明")
    val licenseNote = manifest.licenseNote?.takeIf { it.isNotBlank() } ?: localizedString(R.string.w16a_plg_no_share_license, "未声明分享许可")
    return UiSkinPackagePreviewUiModel(
        title = manifest.displayName,
        subtitle = "${manifest.skinId} · v${manifest.version}",
        packageHashText = "SHA-256: ${preview.packageSha256}",
        assetSummaryText = localizedString(R.string.w16a_plg_assets_preview_fmt, "资源：${preview.assetEntries.size} 个，当前只作为装饰输入", preview.assetEntries.size),
        sourceText = localizedString(R.string.w16a_source_fmt, "来源：$sourceName", sourceName),
        licenseText = localizedString(R.string.w16a_license_fmt, "授权：$licenseNote", licenseNote),
        shareText = if (manifest.communityShareable) localizedString(R.string.w16a_plg_comm_allow, "社区分享：允许") else localizedString(R.string.w16a_plg_comm_unspec, "社区分享：未声明允许"),
        officialAssetText = if (manifest.containsOfficialAssets) {
            localizedString(R.string.w16a_plg_official_yes, "官方素材：声明包含，请勿作为社区包分发")
        } else {
            localizedString(R.string.w16a_plg_official_no, "官方素材：未声明包含")
        }
    )
}

fun buildInstalledUiSkinSubtitle(manifest: UiSkinManifest): String {
    val surfaceText = manifest.surfaces
        .sortedBy { it.ordinal }
        .joinToString("、") { it.displayLabel }
    return localizedString(R.string.w16a_plg_skin_meta_fmt, "${manifest.version} · $surfaceText · 资源装饰", manifest.version, surfaceText)
}

fun buildInstalledUiSkinPreview(
    installed: InstalledUiSkinPackage,
    isActive: Boolean
): InstalledUiSkinPreviewUiModel {
    val manifest = installed.manifest
    val surfaceText = manifest.surfaces
        .sortedBy { it.ordinal }
        .joinToString("、") { it.displayLabel }
    val sourceName = manifest.styleSourceName?.takeIf { it.isNotBlank() } ?: localizedString(R.string.w16a_undeclared, "未声明")
    val licenseNote = manifest.licenseNote?.takeIf { it.isNotBlank() } ?: localizedString(R.string.w16a_plg_no_share_license, "未声明分享许可")
    return InstalledUiSkinPreviewUiModel(
        title = installed.displayName,
        subtitle = "${manifest.version} · $surfaceText · ${if (isActive) localizedString(R.string.w16a_plg_currently_enabled, "当前启用") else localizedString(R.string.plug_disabled, "未启用")}",
        packageHashText = "SHA-256: ${installed.packageSha256}",
        assetSummaryText = localizedString(R.string.w16a_plg_assets_saved_fmt, "资源：${installed.assetFiles.size} 个，已保存到本地", installed.assetFiles.size),
        sourceText = localizedString(R.string.w16a_source_fmt, "来源：$sourceName", sourceName),
        licenseText = localizedString(R.string.w16a_license_fmt, "授权：$licenseNote", licenseNote),
        shareText = if (manifest.communityShareable) localizedString(R.string.w16a_plg_comm_allow, "社区分享：允许") else localizedString(R.string.w16a_plg_comm_unspec, "社区分享：未声明允许"),
        officialAssetText = if (manifest.containsOfficialAssets) {
            localizedString(R.string.w16a_plg_official_yes, "官方素材：声明包含，请勿作为社区包分发")
        } else {
            localizedString(R.string.w16a_plg_official_no, "官方素材：未声明包含")
        },
        canDelete = true
    )
}

fun buildUiSkinImagePreviewItems(
    assetFiles: Map<String, String>
): List<UiSkinImagePreviewItem> {
    return assetFiles
        .toList()
        .sortedWith(compareBy({ (assetPath, _) -> assetPath.previewOrder }, { (assetPath, _) -> assetPath }))
        .map { (assetPath, localPath) ->
            UiSkinImagePreviewItem(
                label = assetPath.previewLabel,
                localPath = localPath,
                isVideo = assetPath.endsWith(".mp4", ignoreCase = true),
            )
        }
}

internal val UiSkinSurface.displayLabel: String
    get() = when (this) {
        UiSkinSurface.HOME_BOTTOM_BAR -> localizedString(R.string.w16a_skin_surf_bottom_bar, "首页底栏")
        UiSkinSurface.HOME_TOP_CHROME -> localizedString(R.string.w16a_skin_surf_home_top, "首页顶部")
        UiSkinSurface.HOME_DRAWER -> localizedString(R.string.w16a_skin_surf_home_sidebar, "首页侧栏")
        UiSkinSurface.PROFILE -> localizedString(R.string.w16a_skin_surf_profile_space, "个人页与空间")
        UiSkinSurface.DYNAMIC_PUBLISH -> localizedString(R.string.w16a_skin_surf_dyn_post, "动态发布")
        UiSkinSurface.COMMENT_CARD -> localizedString(R.string.w16a_skin_surf_reply_card, "评论装扮卡")
        UiSkinSurface.LOADING_INDICATOR -> localizedString(R.string.w16a_skin_surf_loading, "加载动画")
        UiSkinSurface.LIKE_EFFECT -> localizedString(R.string.w16a_skin_surf_like, "点赞特效")
        UiSkinSurface.PLAYER_PROGRESS -> localizedString(R.string.w16a_skin_surf_seekbar, "播放器进度条")
    }

private val String.previewOrder: Int
    get() = when {
        substringAfterLast("/").startsWith("cover_image.") -> 0
        substringAfterLast("/") in setOf("tail_bg.png", "tail_bg.jpg") -> 1
        substringAfterLast("/") in setOf("head_bg.jpg", "head_bg.png", "head_tab_bg.jpg", "head_tab_bg.png") -> 2
        substringAfterLast("/") in setOf("side_bg.jpg", "side_bg.png", "side_bg_bottom.png", "side_bg_bottom.jpg") -> 3
        substringAfterLast("/").startsWith("head_myself_") || startsWith("assets/space_bg/") -> 4
        substringAfterLast("/").startsWith("comment_card_bg.") || substringAfterLast("/").startsWith("fan_") -> 5
        substringAfterLast("/").startsWith("tail_icon_") -> 6
        startsWith("assets/emojis/") -> 8
        else -> 7
    }

private val String.previewLabel: String
    get() = when {
        substringAfterLast("/").startsWith("cover_image.") -> localizedString(R.string.w16a_skin_slot_cover, "套装封面")
        substringAfterLast("/") in setOf("tail_bg.png", "tail_bg.jpg") -> localizedString(R.string.w16a_skin_slot_dock_surf, "底栏饰面")
        substringAfterLast("/") in setOf("side_bg_bottom.png", "side_bg_bottom.jpg") -> localizedString(R.string.w16a_skin_slot_rail_surf, "侧栏底饰")
        substringAfterLast("/") in setOf("head_bg.jpg", "head_bg.png", "head_tab_bg.jpg", "head_tab_bg.png") -> localizedString(R.string.w16a_skin_slot_top_amb, "顶部氛围")
        substringAfterLast("/") in setOf("side_bg.jpg", "side_bg.png") -> localizedString(R.string.w16a_skin_slot_rail_bg, "侧栏背景")
        substringAfterLast("/") in setOf("head_myself_bg.jpg", "head_myself_bg.png") -> localizedString(R.string.w16a_skin_slot_prof_bg, "个人页背景")
        substringAfterLast("/") in setOf("head_myself_squared_bg.jpg", "head_myself_squared_bg.png") -> localizedString(R.string.w16a_skin_slot_prof_tile, "个人页方图")
        substringAfterLast("/") == "head_myself_mp4_bg.mp4" -> localizedString(R.string.w16a_skin_slot_prof_dyn_bg, "个人页动态背景")
        startsWith("assets/space_bg/") -> localizedString(R.string.w16a_skin_slot_space_bg, "空间背景")
        substringAfterLast("/").startsWith("comment_card_bg.") -> localizedString(R.string.w16a_skin_slot_reply_banner, "评论装扮横幅")
        substringAfterLast("/").startsWith("fan_share_card.") -> localizedString(R.string.w16a_skin_slot_fan_card, "粉丝专属卡")
        substringAfterLast("/").startsWith("fan_card.") -> localizedString(R.string.w16a_skin_slot_col_card, "收藏集装扮卡")
        substringAfterLast("/") in setOf("tail_icon_pub_btn_bg.png", "tail_icon_pub_btn_bg.jpg") -> localizedString(R.string.w16a_skin_slot_pub_icon, "发布图标")
        substringAfterLast("/") in setOf("tail_icon_selected_pub_btn_bg.png", "tail_icon_selected_pub_btn_bg.jpg") -> localizedString(R.string.w16a_skin_slot_pub_pressed, "按下发布图标")
        substringAfterLast("/") in setOf("tail_icon_channel.png", "tail_icon_channel.jpg") -> localizedString(R.string.w16a_skin_slot_chan_icon, "频道图标")
        substringAfterLast("/") in setOf("tail_icon_selected_channel.png", "tail_icon_selected_channel.jpg") -> localizedString(R.string.w16a_skin_slot_chan_sel, "选中频道图标")
        startsWith("assets/emojis/") -> substringAfterLast("/").substringBeforeLast(".")
        substringAfterLast("/").startsWith("tail_icon_") -> localizedString(R.string.w16a_skin_slot_dock_icon, "底栏图标")
        else -> localizedString(R.string.w16a_skin_slot_asset, "装扮资源")
    }

private val PluginCapability.label: String
    get() = when (this) {
        PluginCapability.PLAYER_STATE -> localizedString(R.string.plug_cap_player_state_label, "播放器状态")
        PluginCapability.PLAYER_CONTROL -> localizedString(R.string.plug_cap_player_control_label, "播放器控制")
        PluginCapability.PLAYBACK_CDN -> localizedString(R.string.plug_cap_playback_cdn_label, "播放 CDN")
        PluginCapability.DANMAKU_STREAM -> localizedString(R.string.plug_cap_danmaku_stream_label, "弹幕流")
        PluginCapability.DANMAKU_MUTATION -> localizedString(R.string.plug_cap_danmaku_mutation_label, "弹幕改写")
        PluginCapability.RECOMMENDATION_CANDIDATES -> localizedString(R.string.plug_cap_recommendation_label, "推荐候选")
        PluginCapability.LOCAL_HISTORY_READ -> localizedString(R.string.shortcut_history_long, "观看历史")
        PluginCapability.LOCAL_FEEDBACK_READ -> localizedString(R.string.plug_cap_feedback_label, "本地反馈")
        PluginCapability.NETWORK -> localizedString(R.string.plug_cap_network_label, "网络访问")
        PluginCapability.PLUGIN_STORAGE -> localizedString(R.string.plug_cap_storage_label, "插件存储")
        PluginCapability.EXTERNAL_MEDIA_PLAYBACK -> localizedString(R.string.plug_cap_ext_media_label, "外部媒体播放")
        PluginCapability.FEED_SOURCE -> localizedString(R.string.plug_cap_feed_source_label, "订阅源")
    }

private val PluginCapability.description: String
    get() = when (this) {
        PluginCapability.PLAYER_STATE -> localizedString(R.string.plug_cap_player_state_desc, "读取当前播放位置、视频标识与播放状态")
        PluginCapability.PLAYER_CONTROL -> localizedString(R.string.plug_cap_player_control_desc, "控制跳转、跳过片段或调整播放行为")
        PluginCapability.PLAYBACK_CDN -> localizedString(R.string.plug_cap_playback_cdn_desc, "读取和调整播放地址候选线路")
        PluginCapability.DANMAKU_STREAM -> localizedString(R.string.plug_cap_danmaku_stream_desc, "读取当前视频弹幕内容")
        PluginCapability.DANMAKU_MUTATION -> localizedString(R.string.plug_cap_danmaku_mutation_desc, "过滤、高亮或改写弹幕显示")
        PluginCapability.RECOMMENDATION_CANDIDATES -> localizedString(R.string.plug_cap_recommendation_desc, "读取首页候选内容用于排序或筛选")
        PluginCapability.LOCAL_HISTORY_READ -> localizedString(R.string.plug_cap_history_desc, "读取本地历史摘要和偏好画像")
        PluginCapability.LOCAL_FEEDBACK_READ -> localizedString(R.string.plug_cap_feedback_desc, "读取不感兴趣等本地反馈信号")
        PluginCapability.NETWORK -> localizedString(R.string.plug_cap_network_desc, "访问网络获取远程数据或服务")
        PluginCapability.PLUGIN_STORAGE -> localizedString(R.string.plug_cap_storage_desc, "读写插件自己的本地配置或缓存")
        PluginCapability.EXTERNAL_MEDIA_PLAYBACK -> localizedString(R.string.plug_cap_ext_media_desc, "播放插件返回的外部媒体链接")
        PluginCapability.FEED_SOURCE -> localizedString(R.string.plug_cap_feed_source_desc, "声明 RSS 或 Atom 订阅地址，由应用解析并在首页展示")
    }
