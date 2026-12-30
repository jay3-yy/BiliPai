package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import androidx.compose.ui.res.stringResource

/** 继承各材质的原生字阶，长说明显式左对齐，不使用弹窗正文默认的居中排版。 */
@Composable
internal fun PerformanceCaptureConsentContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppText(
            text = localizedString(R.string.w16b_perf_consent_lead, "帮助开发者排查页面滑动和切换时的卡顿。"),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start,
        )
        PerformanceConsentParagraph(
            title = stringResource(R.string.w16b_perf_test_method_t),
            body = localizedString(
                R.string.w16b_perf_test_method_d,
                "开启后顶部会显示可拖动采集条，正常使用并复现卡顿（建议 1～5 分钟）。遇到卡顿时点采集条上的“标记”锁定前 30 秒，点“结束”立即保存并补充说明后分享给开发者。最长采集 15 分钟，后台自动暂停。",
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        PerformanceConsentParagraph(
            title = stringResource(R.string.w16b_perf_recorded_t),
            body = localizedString(
                R.string.w16b_perf_recorded_d,
                "页面卡顿、HWUI 渲染各阶段耗时、主线程 ≥120ms 阻塞精简调用栈（仅类/方法/行号），以及 CPU、GC、内存、温控、视觉配置和页面/播放器同步耗时；不包含解码与缓冲专项数据。",
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        PerformanceConsentParagraph(
            title = stringResource(R.string.w16b_perf_privacy_t),
            body = localizedString(
                R.string.w16b_perf_privacy_d,
                "不记录账号、观看内容、搜索词、参数值或网络请求明细。报告保存在本机，仅在你主动分享时发送。",
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        AppText(
            text = stringResource(R.string.w16b_perf_retention_fmt, com.android.purebilibili.core.performance.PERFORMANCE_HISTORY_LIMIT),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start,
        )
    }
}

@Composable
private fun PerformanceConsentParagraph(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppText(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Start,
        )
        AppText(text = body, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
    }
}
