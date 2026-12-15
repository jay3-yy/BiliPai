package com.android.purebilibili.feature.video.ui.overlay

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.android.purebilibili.R
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppStatusPillAction
import com.android.purebilibili.core.ui.AppStatusPillBus
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// 控制条随显隐反复移出组合，首次引导按应用进程共享，不持久化用户偏好。
private val fineGuideShown = AtomicBoolean(false)
private const val FINE_GUIDE_DURATION_MS = 1_500L
private const val FINE_OFFER_KEY = "player_fine_scrubbing"

@Composable
internal fun rememberFineScrubbingGuide(eligible: Boolean): Boolean {
    if (!eligible) return false
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!fineGuideShown.compareAndSet(false, true)) return@LaunchedEffect
        visible = true
        delay(FINE_GUIDE_DURATION_MS)
        visible = false
    }
    return visible
}

internal fun offerFineScrubbing(context: Context) {
    val app = context.applicationContext
    AppStatusPillBus.showOrToast(
        context = context,
        resId = R.string.w9v_scrub_enable_question,
        replaceKey = FINE_OFFER_KEY,
        action = AppStatusPillAction(context.getString(R.string.w9v_scrub_enable_action)) {
            // 松手后控制条可能已隐藏，确认写入不依赖进度条的组合生命周期。
            AppScope.mainScope.launch {
                try {
                    SettingsManager.setProgressFineScrubbingEnabled(app, true)
                    fineGuideShown.set(true)
                    AppStatusPillBus.success(app.getString(R.string.w9v_scrub_enabled), replaceKey = FINE_OFFER_KEY)
                } catch (_: IOException) {
                    AppStatusPillBus.error(app.getString(R.string.notify_save_failed), replaceKey = FINE_OFFER_KEY)
                }
            }
        },
    )
}
