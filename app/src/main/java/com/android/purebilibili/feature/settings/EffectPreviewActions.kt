package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.LiquidGlassAdvancedSettings
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy

private enum class EffectSample { Glass, Blur }

@Composable
internal fun EffectPreviewActions(settings: LiquidGlassAdvancedSettings) {
    var sample by rememberSaveable { mutableStateOf<EffectSample?>(null) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        AppTextButton(onClick = { sample = EffectSample.Glass }, modifier = Modifier.weight(1f)) {
            AppText(stringResource(R.string.settings_try_glass))
        }
        AppTextButton(onClick = { sample = EffectSample.Blur }, modifier = Modifier.weight(1f)) {
            AppText(stringResource(R.string.settings_try_blur))
        }
    }
    when (sample) {
        EffectSample.Glass -> GlassSampleDialog { sample = null }
        EffectSample.Blur -> ProgressiveBlurComparisonDialog(settings) { sample = null }
        null -> Unit
    }
}

@Composable
private fun GlassSampleDialog(onDismiss: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        contentLayout = resolveAppContentDialogLayoutPolicy(maxWidthDp = 480, minWidthDp = 0, horizontalPaddingDp = 16),
        title = { AppText(stringResource(R.string.settings_try_glass)) },
        text = {
            Column(
                Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp.dp * 0.64f).coerceAtLeast(80.dp))
                    .appVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppText(stringResource(R.string.glass_sample_hint), style = MaterialTheme.typography.bodyMedium)
                GlassSamplePreview(adjustable = true)
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_close)) }
        },
    )
}
