package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

internal enum class BpxActionTarget(val wire: String) {
    DETAIL("video_detail"), CARD("video_card"), RELATED("related_video"),
    COMMENT("comment"), PLAYER("player_more");

    companion object {
        fun resolve(value: String?): BpxActionTarget? =
            if (value.isNullOrBlank()) DETAIL else BpxActionTarget.entries.firstOrNull { it.wire == value }
    }
}

internal fun BpxMount.matches(target: BpxActionTarget): Boolean =
    slot == "action.menu" && BpxActionTarget.resolve(this.target) == target

internal fun resolveBpxActions(
    records: List<InstalledBpxRecord>,
    target: BpxActionTarget,
): List<Pair<InstalledBpxRecord, BpxMount>> =
    records.filter { it.enabled && it.format == "js" }
        .flatMap { record -> record.manifest.mounts.filter { it.matches(target) }.map { record to it } }
        .sortedWith(compareByDescending<Pair<InstalledBpxRecord, BpxMount>> { it.second.priority }
            .thenBy { it.first.manifest.id })

internal fun bpxVideoAction(
    target: BpxActionTarget, bvid: String, aid: Long, cid: Long, title: String,
    ownerName: String, ownerMid: Long, durationSec: Long? = null, desc: String? = null, positionMs: Long? = null,
    page: Int = 1,
): JsonObject = buildJsonObject {
    put("target", JsonPrimitive(target.wire))
    put("bvid", JsonPrimitive(bvid))
    put("aid", JsonPrimitive(aid))
    put("cid", JsonPrimitive(cid))
    put("title", JsonPrimitive(title))
    put("ownerName", JsonPrimitive(ownerName))
    put("ownerMid", JsonPrimitive(ownerMid))
    val suffix = if (page > 1) "?p=$page" else ""
    put("url", JsonPrimitive("https://www.bilibili.com/video/$bvid$suffix"))
    if (desc != null) put("desc", JsonPrimitive(desc))
    if (durationSec != null && durationSec > 0L) put("durationSec", JsonPrimitive(durationSec))
    if (target == BpxActionTarget.PLAYER && positionMs != null) put("positionMs", JsonPrimitive(positionMs.coerceAtLeast(0)))
}

internal fun VideoItem.cardActionContext() = bpxVideoAction(
    BpxActionTarget.CARD, bvid, aid.takeIf { it > 0 } ?: id, cid, title, owner.name, owner.mid, duration.toLong(),
)

internal fun RelatedVideo.relatedActionContext() = bpxVideoAction(
    BpxActionTarget.RELATED, bvid, aid, cid, title, owner.name, owner.mid, duration.toLong(),
)

internal fun ReplyItem.commentActionContext() = buildJsonObject {
    put("target", JsonPrimitive(BpxActionTarget.COMMENT.wire))
    put("comment", buildJsonObject {
        // Reply IDs exceed the safe integer range of JavaScript.
        put("rpid", JsonPrimitive(rpid.toString()))
        put("memberName", JsonPrimitive(member.uname))
        put("content", JsonPrimitive(content.message))
    })
}
