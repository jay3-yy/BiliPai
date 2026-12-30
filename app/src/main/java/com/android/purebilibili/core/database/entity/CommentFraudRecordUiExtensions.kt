package com.android.purebilibili.core.database.entity

import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.data.model.CommentFraudStatus

/** 业务类型文本描述 */
val CommentFraudRecord.typeName: String
    get() = when (type) {
        1 -> localizedString(R.string.w17_cmt_type_video, "视频 (type=1)")
        12 -> localizedString(R.string.w17_cmt_type_article, "专栏 (type=12)")
        11, 17 -> localizedString(R.string.w17_cmt_type_dyn_fmt, "动态 (type=$type)", type)
        else -> localizedString(R.string.w17_cmt_type_other_fmt, "业务 (type=$type)", type)
    }

/**
 * 风险定性分析
 * 对齐原作者的流程
 */
val CommentFraudRecord.fraudAssessment: String
    get() {
        val init = initialFraudStatus
        val curr = fraudStatus
        val timeDiff = timestamp - post_time
        val days = if (post_time > 0L && timeDiff > 0L) (timeDiff / (1000L * 60 * 60 * 24)).toInt() else 0

        return when {
            // 0. 初检进行中
            curr == CommentFraudStatus.NOT_FOUND -> localizedString(R.string.comment_check_not_found_desc, "发表账号和游客暂时都查不到这条评论。可以稍后重新检查。")
            curr == CommentFraudStatus.UNKNOWN -> localizedString(R.string.w17_cmt_fraud_unchecked, "⚪ 尚未检查或状态暂未确认")

            // 1. 状态健康公开
            curr == CommentFraudStatus.NORMAL -> localizedString(R.string.w17_cmt_fraud_normal, "🟢 评论正常显示 (路人视角可见)")

            // 2. 状态演化 (初检正常，后续复查异常)
            init == CommentFraudStatus.NORMAL && curr == CommentFraudStatus.SHADOW_BANNED -> {
                if (days > 0) localizedString(R.string.w17_cmt_fraud_ret_sb_fmt, "⚠️ 秋后算账 (发评 $days 天后转为 shadowBan)", days)
                else localizedString(R.string.w17_cmt_fraud_delayed_sb, "⚠️ 延迟拦截 (初检正常，后转为 shadowBan)")
            }
            init == CommentFraudStatus.NORMAL && curr == CommentFraudStatus.DELETED -> {
                if (days > 0) localizedString(R.string.w17_cmt_fraud_deleted_days_fmt, "⚠️ 评论已失效 (发评 $days 天后已被删除或清理)", days)
                else localizedString(R.string.w17_cmt_fraud_delayed_del, "⚠️ 延迟失效 (初检正常，后已被删除或清理)")
            }

            // 3. 即时状态 / 固有状态
            curr == CommentFraudStatus.SHADOW_BANNED -> localizedString(R.string.w17_cmt_fraud_shadowban, "🔴 评论被 shadowBan (仅自己可见)")
            curr == CommentFraudStatus.DELETED -> localizedString(R.string.w17_cmt_fraud_deleted, "⚫ 评论已失效 (已被删除或不存在)")
            curr == CommentFraudStatus.UNDER_REVIEW -> localizedString(R.string.w17_cmt_fraud_reviewing, "🟡 评论疑似审核中 (处于先审后发队列)")
            curr == CommentFraudStatus.INVISIBLE -> localizedString(R.string.w17_cmt_fraud_softblock, "🟠 评论被软屏蔽 (Invisible: 前端强制隐藏)")

            else -> localizedString(R.string.w17_cmt_fraud_pending, "⚪ 状态待确定")
        }
    }
