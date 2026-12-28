package com.android.purebilibili.feature.agreement

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import com.android.purebilibili.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class UserAgreementUpdateTest {
    @get:Rule val rule = createComposeRule()

    private fun label(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test
    fun jumpingToChangesDoesNotAcceptTheAgreement() {
        var confirmations = 0
        rule.setContent {
            MaterialTheme {
                UserAgreementGateScreen(
                    previousVersion = 1,
                    crashTrackingEnabled = false,
                    analyticsEnabled = false,
                    onCrashTrackingChange = {},
                    onAnalyticsChange = {},
                    isSaving = false,
                    saveFailed = false,
                    onAgree = { confirmations++ },
                )
            }
        }
        rule.onNodeWithText(label(R.string.agreement_jump_to_new)).performScrollTo().performClick()
        rule.onNodeWithText(label(R.string.agreement_new_section)).assertIsDisplayed()
        rule.onNodeWithText(label(R.string.user_agreement_read_to_end_action)).assertIsNotEnabled()
        rule.runOnIdle { assertEquals(0, confirmations) }
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label(R.string.user_agreement_read_to_end)))
        rule.onNodeWithText(label(R.string.user_agreement_agree_continue)).performClick()
        rule.runOnIdle { assertEquals(1, confirmations) }
    }

    @Test
    fun readOnlyReviewOpensChangesThenFullTermsAndClosesWithoutConsent() {
        val reviewVisible = mutableStateOf(true)
        rule.setContent {
            MaterialTheme {
                if (reviewVisible.value) {
                    UserAgreementReviewDialog(startAtChanges = true) { reviewVisible.value = false }
                }
            }
        }
        rule.onNodeWithText(label(R.string.agreement_new_section)).assertIsDisplayed()
        rule.onNodeWithText(label(R.string.user_agreement_section_open_source)).assertDoesNotExist()
        rule.onNodeWithText(label(R.string.onboarding_view_user_agreement_summary)).performScrollTo().performClick()
        rule.onNodeWithText(label(R.string.user_agreement_section_open_source)).assertIsDisplayed()
        rule.onNodeWithText(label(R.string.user_agreement_agree_continue)).assertDoesNotExist()
        rule.onNodeWithText(label(R.string.common_close)).performClick()
        rule.onNodeWithText(label(R.string.user_agreement_title)).assertDoesNotExist()
    }
}
