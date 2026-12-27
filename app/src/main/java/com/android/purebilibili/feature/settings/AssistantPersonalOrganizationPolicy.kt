package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Immutable
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.IdUtils
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.RelationTagItem
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.FavoriteRepository
import com.android.purebilibili.feature.list.isFavoriteFolderPrivate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val MAX_PERSONAL_ORG_ITEMS_PER_PLAN = 6
private val orgBvidRegex = Regex("^BV[0-9A-Za-z]{6,16}$")

internal enum class PersonalOrganizationActionKind(
    val title: String,
    val badge: String,
) {
    ADD_VIDEO_TO_FAVORITE(
        title = "归类到公开收藏夹",
        badge = "收藏整理",
    ),
    SET_FOLLOW_GROUP(
        title = "调整关注分组",
        badge = "关注分组",
    ),
}

internal enum class PersonalOrganizationPlanStatus {
    PROPOSED,
    APPLIED,
    UNDONE,
}

@Immutable
internal data class PersonalOrganizationItem(
    val itemKey: String,
    val kind: PersonalOrganizationActionKind,
    val targetLabel: String,
    val currentStateLabel: String,
    val proposedStateLabel: String,
    val reason: String = "",
    val alreadyAtTarget: Boolean = false,
    val targetAid: Long = 0L,
    val targetBvid: String = "",
    val targetFolderId: Long = 0L,
    val targetMid: Long = 0L,
    val targetTagIds: List<Long> = emptyList(),
    val previousTagIds: List<Long> = emptyList(),
)

@Immutable
internal data class PersonalOrganizationPlan(
    val planId: String = UUID.randomUUID().toString(),
    val items: List<PersonalOrganizationItem>,
    val summary: String = "",
) {
    val actionableItems: List<PersonalOrganizationItem>
        get() = items.filterNot { it.alreadyAtTarget }
}

internal sealed interface ProposePersonalOrganizationOutcome {
    data class Proposed(val item: PersonalOrganizationItem) : ProposePersonalOrganizationOutcome
    data class Rejected(val code: String, val message: String) : ProposePersonalOrganizationOutcome
}

internal data class PersonalOrganizationApplyResult(
    val appliedItems: List<PersonalOrganizationItem>,
    val failedItems: List<Pair<PersonalOrganizationItem, String>>,
    val abortedBySession: Boolean = false,
) {
    val isFullSuccess: Boolean
        get() = appliedItems.isNotEmpty() && failedItems.isEmpty() && !abortedBySession
}

internal fun parsePersonalOrgActionKind(raw: String): PersonalOrganizationActionKind? = when (raw.trim().lowercase()) {
    "add_video_to_favorite", "add_to_favorite", "collect_to_favorite" -> PersonalOrganizationActionKind.ADD_VIDEO_TO_FAVORITE
    "set_follow_group", "assign_follow_group", "update_follow_group" -> PersonalOrganizationActionKind.SET_FOLLOW_GROUP
    else -> null
}

internal fun parsePositiveIdList(raw: String): List<Long> =
    raw.split(',', '，', ';', ' ')
        .mapNotNull { token -> token.trim().toLongOrNull() }
        .filter { it >= 0L }
        .distinct()
        .take(5)

internal fun buildFavoriteOrganizationItem(
    bvid: String,
    targetAid: Long,
    targetLabel: String,
    targetFolderId: Long,
    ownedFolders: List<FavFolder>,
    videoFolderMembership: List<FavFolder>,
    reason: String,
): ProposePersonalOrganizationOutcome {
    val cleanBvid = bvid.trim()
    if (targetAid <= 0L) {
        return ProposePersonalOrganizationOutcome.Rejected("INVALID_VIDEO_ID", "无效的视频标识，请提供有效的 BV 号")
    }
    val folder = ownedFolders.firstOrNull { it.id == targetFolderId }
        ?: return ProposePersonalOrganizationOutcome.Rejected("FOLDER_NOT_FOUND", "未找到编号为 $targetFolderId 的收藏夹")
    if (isFavoriteFolderPrivate(folder.attr)) {
        return ProposePersonalOrganizationOutcome.Rejected("PRIVATE_FOLDER_FORBIDDEN", "安全策略禁止 AI 操作私密收藏夹")
    }
    val alreadyInFolder = videoFolderMembership.firstOrNull { it.id == targetFolderId }?.fav_state == 1
    val folderTitle = folder.title.trim().ifBlank { "公开收藏夹" }
    val displayTarget = targetLabel.trim().take(60).ifBlank { cleanBvid.ifBlank { "视频 #$targetAid" } }
    return ProposePersonalOrganizationOutcome.Proposed(
        PersonalOrganizationItem(
            itemKey = "fav:${targetAid}:${targetFolderId}",
            kind = PersonalOrganizationActionKind.ADD_VIDEO_TO_FAVORITE,
            targetLabel = displayTarget,
            currentStateLabel = if (alreadyInFolder) "已在「$folderTitle」中" else "未加入「$folderTitle」",
            proposedStateLabel = "添加到公开收藏夹「$folderTitle」",
            reason = reason.trim().take(120),
            alreadyAtTarget = alreadyInFolder,
            targetAid = targetAid,
            targetBvid = cleanBvid,
            targetFolderId = targetFolderId,
        )
    )
}

internal fun buildFollowGroupOrganizationItem(
    targetMid: Long,
    targetLabel: String,
    requestedTagIds: List<Long>,
    availableTags: List<RelationTagItem>,
    isCurrentlyFollowing: Boolean,
    currentTagIds: Set<Long>,
    reason: String,
): ProposePersonalOrganizationOutcome {
    if (targetMid <= 0L) {
        return ProposePersonalOrganizationOutcome.Rejected("INVALID_MID", "无效的 UP 主 UID")
    }
    if (!isCurrentlyFollowing) {
        return ProposePersonalOrganizationOutcome.Rejected("NOT_FOLLOWING", "仅支持调整当前已关注 UP 主的分组，不支持静默关注")
    }
    val tagById = availableTags.associateBy { it.tagid }
    val normalizedTarget = requestedTagIds.filter { it > 0L }.distinct()
    val unknown = normalizedTarget.filter { it !in tagById }
    if (unknown.isNotEmpty()) {
        return ProposePersonalOrganizationOutcome.Rejected(
            "UNKNOWN_FOLLOW_GROUP",
            "未找到对应关注分组 ID：${unknown.joinToString(",")}",
        )
    }
    val normalizedCurrent = currentTagIds.filter { it > 0L }.sorted()
    val sortedTarget = normalizedTarget.sorted()
    val currentLabel = if (normalizedCurrent.isEmpty()) {
        "默认分组"
    } else {
        normalizedCurrent.joinToString("、") { id -> tagById[id]?.name?.ifBlank { "分组#$id" } ?: "分组#$id" }
    }
    val proposedLabel = if (sortedTarget.isEmpty()) {
        "默认分组"
    } else {
        sortedTarget.joinToString("、") { id -> tagById[id]?.name?.ifBlank { "分组#$id" } ?: "分组#$id" }
    }
    val displayTarget = targetLabel.trim().take(48).ifBlank { "UP主 #$targetMid" }
    return ProposePersonalOrganizationOutcome.Proposed(
        PersonalOrganizationItem(
            itemKey = "follow_group:$targetMid",
            kind = PersonalOrganizationActionKind.SET_FOLLOW_GROUP,
            targetLabel = displayTarget,
            currentStateLabel = currentLabel,
            proposedStateLabel = proposedLabel,
            reason = reason.trim().take(120),
            alreadyAtTarget = normalizedCurrent == sortedTarget,
            targetMid = targetMid,
            targetTagIds = sortedTarget,
            previousTagIds = normalizedCurrent,
        )
    )
}

internal suspend fun applyPersonalOrganizationPlan(
    plan: PersonalOrganizationPlan,
    isCurrent: () -> Boolean,
    executeItem: suspend (PersonalOrganizationItem) -> Result<Unit>,
): PersonalOrganizationApplyResult {
    val applied = mutableListOf<PersonalOrganizationItem>()
    val failed = mutableListOf<Pair<PersonalOrganizationItem, String>>()
    for (item in plan.actionableItems) {
        if (!isCurrent()) {
            return PersonalOrganizationApplyResult(
                appliedItems = applied,
                failedItems = failed,
                abortedBySession = true,
            )
        }
        val outcome = executeItem(item)
        if (outcome.isSuccess) {
            applied += item
        } else {
            val detail = outcome.exceptionOrNull()?.message?.takeIf { it.isNotBlank() } ?: "执行失败"
            failed += item to detail
        }
    }
    return PersonalOrganizationApplyResult(
        appliedItems = applied,
        failedItems = failed,
        abortedBySession = false,
    )
}

internal suspend fun undoPersonalOrganizationItems(
    items: List<PersonalOrganizationItem>,
    isCurrent: () -> Boolean,
    undoItem: suspend (PersonalOrganizationItem) -> Result<Unit>,
): PersonalOrganizationApplyResult {
    val undone = mutableListOf<PersonalOrganizationItem>()
    val failed = mutableListOf<Pair<PersonalOrganizationItem, String>>()
    for (item in items.asReversed()) {
        if (!isCurrent()) {
            return PersonalOrganizationApplyResult(
                appliedItems = undone,
                failedItems = failed,
                abortedBySession = true,
            )
        }
        val outcome = undoItem(item)
        if (outcome.isSuccess) {
            undone += item
        } else {
            val detail = outcome.exceptionOrNull()?.message?.takeIf { it.isNotBlank() } ?: "撤销失败"
            failed += item to detail
        }
    }
    return PersonalOrganizationApplyResult(
        appliedItems = undone,
        failedItems = failed,
        abortedBySession = false,
    )
}

internal object AssistantPersonalOrganizationExecutor {

    suspend fun propose(
        expectedIdentity: AccountSessionIdentity,
        actionRaw: String,
        targetIdRaw: String,
        targetLabel: String,
        destinationIdRaw: String,
        reason: String,
    ): ProposePersonalOrganizationOutcome = withContext(Dispatchers.IO) {
        try {
            TokenManager.awaitRestore()
            if (TokenManager.accountIdentity.value != expectedIdentity) {
                throw CancellationException("Account session changed")
            }
            val mainMid = expectedIdentity.mid?.takeIf { it > 0L }
                ?: return@withContext ProposePersonalOrganizationOutcome.Rejected("NOT_LOGGED_IN", "请先登录 B 站账号后再生成整理方案")
            val kind = parsePersonalOrgActionKind(actionRaw)
                ?: return@withContext ProposePersonalOrganizationOutcome.Rejected(
                    "UNSUPPORTED_ACTION",
                    "仅支持可逆的公开收藏夹归类（add_video_to_favorite）与已关注 UP 主分组调整（set_follow_group），不支持删除或取关操作",
                )

            when (kind) {
                PersonalOrganizationActionKind.ADD_VIDEO_TO_FAVORITE -> {
                    val trimmedTarget = targetIdRaw.trim()
                    val resolvedAid = when {
                        orgBvidRegex.matches(trimmedTarget) -> runCatching { IdUtils.bv2av(trimmedTarget) }.getOrDefault(0L)
                        else -> trimmedTarget.toLongOrNull()?.takeIf { it > 0L } ?: 0L
                    }
                    val resolvedBvid = if (orgBvidRegex.matches(trimmedTarget)) trimmedTarget else ""
                    val folderId = destinationIdRaw.trim().toLongOrNull()?.takeIf { it > 0L }
                        ?: return@withContext ProposePersonalOrganizationOutcome.Rejected("INVALID_FOLDER_ID", "请提供有效的目标公开收藏夹 folder_id")
                    val ownedFolders = FavoriteRepository.getFavFolders(mainMid).getOrThrow()
                    val videoFolders = ActionRepository.getFavoriteFolders(aid = resolvedAid).getOrDefault(emptyList())
                    if (TokenManager.accountIdentity.value != expectedIdentity) {
                        throw CancellationException("Account session changed")
                    }
                    buildFavoriteOrganizationItem(
                        bvid = resolvedBvid,
                        targetAid = resolvedAid,
                        targetLabel = targetLabel,
                        targetFolderId = folderId,
                        ownedFolders = ownedFolders,
                        videoFolderMembership = videoFolders,
                        reason = reason,
                    )
                }
                PersonalOrganizationActionKind.SET_FOLLOW_GROUP -> {
                    val targetMid = targetIdRaw.trim().toLongOrNull()?.takeIf { it > 0L }
                        ?: return@withContext ProposePersonalOrganizationOutcome.Rejected("INVALID_MID", "请提供有效的 UP 主 mid")
                    val requestedTagIds = parsePositiveIdList(destinationIdRaw)
                    val availableTags = ActionRepository.getFollowGroupTags().getOrThrow()
                    val isFollowing = ActionRepository.queryFollowStatus(targetMid).getOrDefault(false)
                    val currentTags = if (isFollowing) {
                        ActionRepository.getUserFollowGroupIds(targetMid).getOrDefault(emptySet())
                    } else {
                        emptySet()
                    }
                    if (TokenManager.accountIdentity.value != expectedIdentity) {
                        throw CancellationException("Account session changed")
                    }
                    buildFollowGroupOrganizationItem(
                        targetMid = targetMid,
                        targetLabel = targetLabel,
                        requestedTagIds = requestedTagIds,
                        availableTags = availableTags,
                        isCurrentlyFollowing = isFollowing,
                        currentTagIds = currentTags,
                        reason = reason,
                    )
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            ProposePersonalOrganizationOutcome.Rejected(
                "PRECHECK_FAILED",
                error.message?.takeIf { it.isNotBlank() } ?: "校验整理目标失败",
            )
        }
    }

    suspend fun executeItem(
        expectedIdentity: AccountSessionIdentity,
        item: PersonalOrganizationItem,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (TokenManager.accountIdentity.value != expectedIdentity) {
                return@withContext Result.failure(IllegalStateException("账号已变更，已中止远端写入"))
            }
            when (item.kind) {
                PersonalOrganizationActionKind.ADD_VIDEO_TO_FAVORITE -> {
                    ActionRepository.updateFavoriteFolders(
                        aid = item.targetAid,
                        addFolderIds = setOf(item.targetFolderId),
                        removeFolderIds = emptySet(),
                    ).map { Unit }
                }
                PersonalOrganizationActionKind.SET_FOLLOW_GROUP -> {
                    ActionRepository.overwriteFollowGroupIds(
                        targetMids = setOf(item.targetMid),
                        selectedTagIds = item.targetTagIds.toSet(),
                    ).map { Unit }
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun undoItem(
        expectedIdentity: AccountSessionIdentity,
        item: PersonalOrganizationItem,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (TokenManager.accountIdentity.value != expectedIdentity) {
                return@withContext Result.failure(IllegalStateException("账号已变更，无法撤销旧账号操作"))
            }
            when (item.kind) {
                PersonalOrganizationActionKind.ADD_VIDEO_TO_FAVORITE -> {
                    ActionRepository.updateFavoriteFolders(
                        aid = item.targetAid,
                        addFolderIds = emptySet(),
                        removeFolderIds = setOf(item.targetFolderId),
                    ).map { Unit }
                }
                PersonalOrganizationActionKind.SET_FOLLOW_GROUP -> {
                    ActionRepository.overwriteFollowGroupIds(
                        targetMids = setOf(item.targetMid),
                        selectedTagIds = item.previousTagIds.toSet(),
                    ).map { Unit }
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
