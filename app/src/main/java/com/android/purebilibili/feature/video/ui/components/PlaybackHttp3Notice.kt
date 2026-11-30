package com.android.purebilibili.feature.video.ui.components

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.player.PlaybackHttpDataSourceFactory
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@Composable
internal fun PlaybackHttp3Notice(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled || !LocalWindowInfo.current.isWindowFocused) return

    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            PlaybackHttpDataSourceFactory.http3Observed.first { it }
            delay(700)
            val preferences = withContext(Dispatchers.IO) {
                context.getSharedPreferences("playback_notices", Context.MODE_PRIVATE)
                    .takeUnless { it.getBoolean("http3_shown", false) }
            } ?: return@repeatOnLifecycle
            // The preferences are loaded. Claim the notice on Main before any other host can show it.
            if (preferences.getBoolean("http3_shown", false)) return@repeatOnLifecycle
            preferences.edit().putBoolean("http3_shown", true).apply()
            visible = true
            try {
                delay(1_800)
            } finally {
                visible = false
            }
        }
    }
    if (visible) {
        AppSurface(
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
            shape = AppShapes.container(ContainerLevel.Floating),
            color = Color.Black.copy(alpha = 0.65f),
            contentColor = Color.White,
        ) {
            AppText(
                text = stringResource(R.string.playback_http3_notice),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                tapToCopyEnabled = false,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}
