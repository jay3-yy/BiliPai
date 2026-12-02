package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppListItemStyle
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalAppListItemStyle
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class LiquidSwitchPreferenceUiRegressionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun tapWithSmallMovementAcrossSwitchEdgeTogglesOnce() {
        val checked = mutableStateOf(false)
        val changes = mutableListOf<Boolean>()
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalAppUiStyle provides AppUiStyle.MATERIAL3,
                    LocalAppListItemStyle provides AppListItemStyle.CUSTOM,
                    LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = true),
                    LocalComponentMotionEnabled provides false,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                ) {
                    Box(Modifier.width(288.dp)) {
                        AppSwitchPreference(
                            title = "定时深色模式",
                            checked = checked.value,
                            onCheckedChange = {
                                changes.add(it)
                                checked.value = it
                            },
                        )
                    }
                }
            }
        }

        val preference = rule.onNodeWithText("定时深色模式")
        preference.performTouchInput {
            // The trailing control ends at the row's 16dp inset.
            val edge = width - 16.dp.roundToPx()
            val drift = viewConfiguration.touchSlop / 4f
            down(Offset(edge - drift, center.y))
            moveTo(Offset(edge + drift, center.y))
            up()
        }
        preference.assertIsOn()
        rule.runOnIdle { assertEquals(listOf(true), changes) }
    }
}
