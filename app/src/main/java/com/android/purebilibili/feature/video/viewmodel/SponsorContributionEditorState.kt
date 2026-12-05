package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.plugin.SponsorSegmentDraft
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.feature.plugin.isValidSponsorSegmentDraft
import java.util.Locale

enum class SponsorContributionPhase {
    HIDDEN,
    READY,
    REVIEW,
    PREVIEWING,
    SUBMITTING,
    SUCCESS,
}

data class SponsorContributionDraftFields(
    val id: Int,
    val start: String,
    val end: String,
    val category: String = SponsorCategory.SPONSOR,
    val actionType: String = SponsorActionType.SKIP,
) {
    fun validatedDraft(durationMs: Long): SponsorSegmentDraft? {
        if (actionType == SponsorActionType.FULL) {
            return SponsorSegmentDraft(0L, 0L, category, actionType)
                .takeIf { isValidSponsorSegmentDraft(it, durationMs) }
        }
        val startMs = parseSponsorContributionTime(start) ?: return null
        val endMs = if (actionType == SponsorActionType.POI) startMs
        else parseSponsorContributionTime(end) ?: return null
        return SponsorSegmentDraft(startMs, endMs, category, actionType)
            .takeIf { isValidSponsorSegmentDraft(it, durationMs) }
    }
}

data class SponsorContributionUiState(
    val phase: SponsorContributionPhase = SponsorContributionPhase.HIDDEN,
    val drafts: List<SponsorContributionDraftFields> = emptyList(),
    val durationMs: Long = 0L,
    val serverBaseUrl: String = "",
    val savesLocally: Boolean = true,
    val sendsRemotely: Boolean = false,
    val message: String? = null,
    val remoteSyncFailed: Boolean = false,
) {
    val showsMarkAction: Boolean get() = phase == SponsorContributionPhase.READY
    val showsReview: Boolean
        get() = phase == SponsorContributionPhase.REVIEW ||
            phase == SponsorContributionPhase.SUBMITTING ||
            phase == SponsorContributionPhase.SUCCESS
}

sealed interface SponsorContributionEditorAction {
    data object Add : SponsorContributionEditorAction
    data class Remove(val id: Int) : SponsorContributionEditorAction
    data class SetTime(val id: Int, val start: Boolean, val value: String) : SponsorContributionEditorAction
    data class SetBoundary(val id: Int, val start: Boolean, val useCurrentPosition: Boolean) : SponsorContributionEditorAction
    data class SetCategory(val id: Int, val value: String) : SponsorContributionEditorAction
    data class SetActionType(val id: Int, val value: String) : SponsorContributionEditorAction
    data class Preview(val id: Int) : SponsorContributionEditorAction
}

internal fun parseSponsorContributionTime(raw: String): Long? {
    val parts = raw.trim().split(':')
    if (parts.size !in 1..3 || parts.any { it.isEmpty() || it.length > 15 }) return null
    val seconds = parts.last().toBigDecimalOrNull() ?: return null
    if (seconds.scale() !in 0..3) return null
    if (seconds.signum() < 0 || (parts.size > 1 && seconds >= 60.toBigDecimal())) return null
    val whole = parts.dropLast(1).map { it.toIntOrNull() ?: return null }
    if (whole.any { it < 0 } || (whole.size == 2 && whole.last() >= 60)) return null
    val offsetSeconds = whole.fold(0L) { total, part -> total * 60L + part } * 60L
    return try {
        (seconds + offsetSeconds.toBigDecimal()).movePointRight(3).longValueExact()
    } catch (_: ArithmeticException) {
        null
    }
}

internal fun formatSponsorContributionTime(positionMs: Long): String {
    val minutes = positionMs / 60_000L
    val seconds = positionMs / 1_000L % 60L
    val milliseconds = positionMs % 1_000L
    return String.format(Locale.ROOT, "%02d:%02d.%03d", minutes, seconds, milliseconds)
}
