package com.android.purebilibili.feature.audio.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.audio.viewmodel.ListenVideoCollectionViewModel
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Composable
internal fun ListenVideoCollectionPlayer(
    mediaId: Long,
    seasonId: Long,
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListenVideoCollectionViewModel = viewModel(),
    player: @Composable (bvid: String, cid: Long) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(mediaId, seasonId) {
        com.android.purebilibili.core.store.ListenVideoBlacklistStore.ensureLoaded(context)
        viewModel.open(mediaId, seasonId)
    }
    val fallbackBackground = com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.Default.middle
    Box(modifier = modifier.fillMaxSize()) {
        state.firstTrack?.let { track -> player(track.bvid, track.cid) }
        if (state.firstTrack == null && state.error == null) {
            AppSurface(modifier = Modifier.fillMaxSize(), color = fallbackBackground) {
                Box(modifier = Modifier.fillMaxSize()) {
                    MusicBackButton(
                        onClick = onBack,
                        glassTintColor = fallbackBackground,
                        isDarkEnvironment = true,
                        iconTint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdaptiveLoadingIndicator()
                        AppText(title, style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White)
                        AppText(stringResource(R.string.w13_aud_reading_playlist), color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.72f))
                    }
                }
            }
        }
        if (state.firstTrack == null && state.error != null) {
            AppSurface(modifier = Modifier.fillMaxSize(), color = fallbackBackground) {
                Box(modifier = Modifier.fillMaxSize()) {
                    MusicBackButton(
                        onClick = onBack,
                        glassTintColor = fallbackBackground,
                        isDarkEnvironment = true,
                        iconTint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppText(title, style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White)
                        AppText(state.error.orEmpty(), color = androidx.compose.ui.graphics.Color.White)
                        AppTextButton(onClick = viewModel::retry) { AppText(stringResource(R.string.w13_retry), color = androidx.compose.ui.graphics.Color.White) }
                    }
                }
            }
        } else if (state.firstTrack != null && state.error != null) {
            AppSurface(
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                    AppText(stringResource(R.string.w13_aud_loaded_n_more_failed_fmt, state.loadedTrackCount), modifier = Modifier.weight(1f))
                    AppTextButton(onClick = viewModel::retry) { AppText(stringResource(R.string.w13_aud_continue_loading)) }
                }
            }
        }
    }
}
