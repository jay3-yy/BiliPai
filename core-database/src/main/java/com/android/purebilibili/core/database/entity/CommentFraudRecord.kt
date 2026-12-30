package com.android.purebilibili.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.android.purebilibili.data.model.CommentFraudStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 评论反诈全生命周期记录实体
 * 包含官方 ctime、初始状态、复检状态、UID、BV号及风控定性
 */
@Serializable
@Entity(tableName = "comment_fraud_records")
data class CommentFraudRecord(
    @PrimaryKey
    @SerialName("rpid")
    val rpid: Long,

    @SerialName("oid")
    val oid: Long,

    @SerialName("type")
    val type: Int = 1,

    @SerialName("root")
    val root: Long = 0L,

    @SerialName("parent")
    val parent: Long = 0L,

    @SerialName("uid")
    val uid: Long = 0L,

    @SerialName("source_id")
    val source_id: String? = null, // 例如 "BV1aQJV6CEyG" 或 "cv12345"

    @SerialName("origin_url")
    val origin_url: String? = null,

    @SerialName("message")
    val message: String = "",

    @SerialName("initial_status")
    val initial_status: String? = null, // 发评初检状态

    @SerialName("status")
    val status: String = "UNKNOWN", // 当前/最后复检状态

    @SerialName("post_time")
    val post_time: Long = 0L, // B站服务器官方 ctime (毫秒)，0 表示未记录

    @SerialName("proto3_payload")
    val proto3_payload: String? = null,

    @SerialName("timestamp")
    val timestamp: Long = System.currentTimeMillis() // 本地最后检查时间
) {
    /** 当前状态枚举 */
    val fraudStatus: CommentFraudStatus
        get() = parseStatus(status)

    /** 初始状态枚举 */
    val initialFraudStatus: CommentFraudStatus?
        get() = initial_status?.let { parseStatus(it) }

    companion object {
        fun parseStatus(raw: String): CommentFraudStatus {
            return when (raw.lowercase().replace("_", "").replace("-", "")) {
                "normal", "ok" -> CommentFraudStatus.NORMAL
                "shadowban", "shadowbanned" -> CommentFraudStatus.SHADOW_BANNED
                "notfound" -> CommentFraudStatus.NOT_FOUND
                "deleted", "del" -> CommentFraudStatus.DELETED
                "invisible", "inv" -> CommentFraudStatus.INVISIBLE
                "underreview", "review", "auditing" -> CommentFraudStatus.UNDER_REVIEW
                else -> CommentFraudStatus.UNKNOWN
            }
        }
    }
}
