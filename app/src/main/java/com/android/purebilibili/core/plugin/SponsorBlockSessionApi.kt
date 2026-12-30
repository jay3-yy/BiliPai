package com.android.purebilibili.core.plugin

import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.plugin.sdk.PlayerPluginSession

data class SponsorSegmentDraft(
    val startMs: Long,
    val endMs: Long,
    val category: String,
    val actionType: String,
)

data class SponsorSubmissionOutcome(
    val segments: List<SponsorSegment>,
    val savedLocally: Boolean,
    val submittedRemotely: Boolean,
    val remoteError: String? = null,
)

/** Per-playback SponsorBlock state and explicitly requested community/local operations. */
interface SponsorBlockSessionApi : PlayerPluginSession {
    fun markAsSkipped(segmentId: String): SponsorSegment?
    /** Suppresses automatic skip/mute for this segment during the rest of the current playback session. */
    fun suppressAutoSkipForSession(segmentId: String) {}
    /** Whether the interactive 5s undo pill should be shown after an automatic skip. */
    fun isSkipUndoBannerEnabled(): Boolean = false
    fun getProgressMarkers(): List<SponsorProgressMarker>
    fun getSegmentInfo(): List<SponsorProgressMarker> = getProgressMarkers()
    fun getSegments(): List<SponsorSegment>
    fun getActiveSegment(): SponsorSegment?
    fun isCommunityContributionEnabled(): Boolean
    fun getCommunityServerBaseUrl(): String
    fun isLocalModeOnly(): Boolean = false
    fun savesCommunitySubmissionsLocally(): Boolean = isLocalModeOnly()
    fun sendsCommunitySubmissions(): Boolean = !isLocalModeOnly()
    suspend fun refreshLocalSegments() {}
    suspend fun refreshRemoteSegments() {}
    suspend fun deleteOrSuppressSegment(segmentId: String): Result<Unit> = Result.success(Unit)
    suspend fun updateLocalSegmentCategory(segmentId: String, category: String): Result<Unit> = Result.success(Unit)
    suspend fun uploadViewedSegmentIfEnabled(segmentId: String)
    suspend fun voteOnCommunitySegment(segmentId: String, voteType: Int): Result<Unit>
    suspend fun submitCommunitySegment(
        bvid: String,
        cid: Long,
        videoDurationSeconds: Float,
        startMs: Long,
        endMs: Long,
        category: String,
        actionType: String,
    ): Result<List<SponsorSegment>>

    suspend fun submitCommunitySegments(
        bvid: String,
        cid: Long,
        videoDurationSeconds: Float,
        drafts: List<SponsorSegmentDraft>,
    ): Result<SponsorSubmissionOutcome> {
        val draft = drafts.single()
        return submitCommunitySegment(
            bvid, cid, videoDurationSeconds, draft.startMs, draft.endMs, draft.category, draft.actionType,
        ).map { SponsorSubmissionOutcome(it, savesCommunitySubmissionsLocally(), sendsCommunitySubmissions()) }
    }
}
