package com.android.purebilibili.feature.dynamic

import com.android.purebilibili.data.model.response.DynamicBasic
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.feature.video.viewmodel.CommentSortMode

internal data class DynamicCommentTarget(
    val oid: Long,
    val type: Int
)

internal fun shouldApplyDynamicCommentPageResult(
    activeRequestId: Long,
    requestId: Long,
    activeTarget: DynamicCommentTarget?,
    requestTarget: DynamicCommentTarget,
    activeSortMode: CommentSortMode,
    requestSortMode: CommentSortMode,
): Boolean = activeRequestId == requestId &&
    activeTarget == requestTarget &&
    activeSortMode == requestSortMode

private val DESKTOP_DYNAMIC_COMMENT_TYPES = setOf(
    "DYNAMIC_TYPE_WORD",
    "DYNAMIC_TYPE_FORWARD",
    "DYNAMIC_TYPE_LIVE_RCMD",
    "DYNAMIC_TYPE_COMMON_SQUARE",
    "DYNAMIC_TYPE_COMMON_VERTICAL"
)

private fun String.toPositiveLongOrNull(): Long? {
    return trim().toLongOrNull()?.takeIf { it > 0L }
}

private fun resolveCommentTargetFromBasic(basic: DynamicBasic?): DynamicCommentTarget? {
    if (basic == null || basic.comment_type <= 0) return null
    val oid = basic.comment_id_str.toPositiveLongOrNull()
        ?: basic.rid_str.toPositiveLongOrNull()
        ?: return null
    return DynamicCommentTarget(oid = oid, type = basic.comment_type)
}

internal fun shouldIncludeDynamicItemInVideoTab(item: DynamicItem): Boolean {
    return when (item.type.trim()) {
        "DYNAMIC_TYPE_AV",
        "DYNAMIC_TYPE_UGC_SEASON" -> true
        else -> {
            val major = item.modules.module_dynamic?.major
            (major?.archive != null || major?.ugc_season != null) &&
                !shouldIncludeDynamicItemInPgcTab(item)
        }
    }
}

internal fun shouldIncludeDynamicItemInPgcTab(item: DynamicItem): Boolean {
    if (item.type.trim() in setOf(
            "DYNAMIC_TYPE_PGC",
            "DYNAMIC_TYPE_PGC_UNION"
        )
    ) {
        return true
    }

    val major = item.modules.module_dynamic?.major
    return major?.type == "MAJOR_TYPE_PGC" || major?.pgc != null
}

internal fun shouldIncludeDynamicItemInArticleTab(item: DynamicItem): Boolean {
    return when (item.type.trim()) {
        "DYNAMIC_TYPE_ARTICLE",
        "DYNAMIC_TYPE_DRAW",
        "DYNAMIC_TYPE_WORD" -> true
        else -> {
            val major = item.modules.module_dynamic?.major
            major?.opus != null || major?.draw != null || major?.article != null
        }
    }
}

internal fun isDynamicCommentSupported(item: DynamicItem): Boolean {
    if (item.type.trim() == "DYNAMIC_TYPE_FORWARD") return true
    if (resolveCommentTargetFromBasic(item.basic) != null) return true
    val type = item.type.trim()
    val major = item.modules.module_dynamic?.major
    if (type == "DYNAMIC_TYPE_LIVE" || major?.type == "MAJOR_TYPE_LIVE" || major?.live != null) {
        return false
    }
    return true
}

internal fun resolveDynamicCommentTarget(item: DynamicItem): DynamicCommentTarget? {
    if (item.type.trim() == "DYNAMIC_TYPE_FORWARD") {
        item.id_str.toPositiveLongOrNull()?.let {
            return DynamicCommentTarget(oid = it, type = 17)
        }
    }

    // The dynamic API explicitly supplies the reply subject as basic.comment_id_str +
    // basic.comment_type. Prefer it over display-shape inference (for example OPUS),
    // because an image dynamic may render as OPUS while still using reply type 11.
    resolveCommentTargetFromBasic(item.basic)?.let { return it }

    val major = item.modules.module_dynamic?.major
    when (major?.type.orEmpty()) {
        "MAJOR_TYPE_OPUS" -> {
            val oid = item.id_str.toPositiveLongOrNull() ?: return null
            return DynamicCommentTarget(oid = oid, type = 17)
        }
        "MAJOR_TYPE_ARCHIVE" -> {
            val aid = major?.archive?.aid?.toPositiveLongOrNull() ?: return null
            return DynamicCommentTarget(oid = aid, type = 1)
        }
        "MAJOR_TYPE_PGC" -> {
            val aid = major?.pgc?.aid?.toPositiveLongOrNull() ?: return null
            return DynamicCommentTarget(oid = aid, type = 1)
        }
        "MAJOR_TYPE_UGC_SEASON" -> {
            val aid = major?.ugc_season?.aid?.takeIf { it > 0L } ?: return null
            return DynamicCommentTarget(oid = aid, type = 1)
        }
        "MAJOR_TYPE_DRAW" -> {
            val drawId = major?.draw?.id?.takeIf { it > 0L } ?: return null
            return DynamicCommentTarget(oid = drawId, type = 11)
        }
        "MAJOR_TYPE_LIVE" -> return null
    }
    if (major?.live != null) return null

    return when (item.type.trim()) {
        "DYNAMIC_TYPE_AV",
        "DYNAMIC_TYPE_PGC",
        "DYNAMIC_TYPE_PGC_UNION",
        "DYNAMIC_TYPE_UGC_SEASON" -> {
            val oid = major?.archive?.aid?.toPositiveLongOrNull()
                ?: major?.pgc?.aid?.toPositiveLongOrNull()
                ?: major?.ugc_season?.aid?.takeIf { it > 0L }
                ?: return null
            DynamicCommentTarget(oid = oid, type = 1)
        }
        "DYNAMIC_TYPE_DRAW" -> {
            val drawId = major?.draw?.id?.takeIf { it > 0L } ?: return item.id_str.toPositiveLongOrNull()
                ?.let { DynamicCommentTarget(oid = it, type = 17) }
            DynamicCommentTarget(oid = drawId, type = 11)
        }
        "DYNAMIC_TYPE_FORWARD" -> {
            val oid = item.id_str.toPositiveLongOrNull() ?: return null
            DynamicCommentTarget(oid = oid, type = 17)
        }
        "DYNAMIC_TYPE_WORD",
        "DYNAMIC_TYPE_LIVE_RCMD",
        "DYNAMIC_TYPE_COMMON_SQUARE",
        "DYNAMIC_TYPE_COMMON_VERTICAL" -> {
            val oid = item.id_str.toPositiveLongOrNull()
                ?: return null
            DynamicCommentTarget(oid = oid, type = 17)
        }
        "DYNAMIC_TYPE_LIVE" -> {
            return null
        }
        "DYNAMIC_TYPE_ARTICLE" -> {
            return null
        }
        "DYNAMIC_TYPE_MUSIC" -> {
            return null
        }
        "DYNAMIC_TYPE_MEDIALIST" -> {
            return null
        }
        else -> {
            val oid = item.id_str.toPositiveLongOrNull()
                ?: return null
            DynamicCommentTarget(oid = oid, type = 17)
        }
    }
}

internal fun resolveRepostCommentTarget(
    dynamicId: String,
    sourceItem: DynamicItem?,
    lookup: (String) -> DynamicItem?,
): DynamicCommentTarget? {
    val source = sourceItem?.takeIf { it.id_str == dynamicId } ?: lookup(dynamicId) ?: return null
    return resolveDynamicCommentTargets(source).firstOrNull()
}

internal fun resolveDynamicCommentTargets(item: DynamicItem): List<DynamicCommentTarget> {
    val targets = linkedSetOf<DynamicCommentTarget>()

    if (item.type.trim() == "DYNAMIC_TYPE_FORWARD") {
        item.id_str.toPositiveLongOrNull()?.let {
            targets += DynamicCommentTarget(oid = it, type = 17)
        }
    }

    val primary = resolveDynamicCommentTarget(item)
    if (primary != null) targets += primary

    val basicTarget = resolveCommentTargetFromBasic(item.basic)
    if (basicTarget != null) targets += basicTarget

    val desktopDynamicTarget = item.id_str.toPositiveLongOrNull()
        ?.takeIf {
            item.modules.module_dynamic?.major?.type == "MAJOR_TYPE_OPUS" ||
                item.type.trim() in DESKTOP_DYNAMIC_COMMENT_TYPES
        }
        ?.let { DynamicCommentTarget(oid = it, type = 17) }
    if (desktopDynamicTarget != null) targets += desktopDynamicTarget

    item.orig?.let { origItem ->
        targets += resolveDynamicCommentTargets(origItem)
    }

    return targets.toList()
}
