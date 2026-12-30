package com.android.purebilibili.core.performance

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/** 使用带版本与时间戳的文件名以及开发者速览正文调起系统分享。 */
internal fun sharePerformanceReportBundle(context: Context, bundle: PerformanceExportBundle) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", bundle.file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, bundle.subject)
        putExtra(Intent.EXTRA_TEXT, bundle.shareText)
        clipData = ClipData.newRawUri(bundle.fileName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(intent, localizedString(R.string.w16b_perf_share_title, "分享性能报告"))
    )
}
