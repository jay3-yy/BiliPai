package com.android.purebilibili.feature.dynamic

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DynamicNeutralUiStructureTest {

    private val sourceRoot = File("src/main/java/com/android/purebilibili/feature/dynamic")

    @Test
    fun `dynamic feature does not read legacy style state`() {
        val source = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .joinToString("\n") { it.readText() }

        assertFalse(source.contains("UiPreset"))
        assertFalse(source.contains("AndroidNativeVariant"))
        assertFalse(source.contains("LocalUiPreset"))
        assertFalse(source.contains("LocalAndroidNativeVariant"))
        assertFalse(source.contains("LocalUiStyle"))
    }

    @Test
    fun `dynamic overlays use neutral dialog and sheet entry points`() {
        val cardSource = File(sourceRoot, "components/DynamicCard.kt").readText()
        val commentSource = File(sourceRoot, "components/DynamicCommentSheet.kt").readText()

        assertTrue(cardSource.contains("AppAlertDialog("))
        assertFalse(Regex("(?m)^\\s*AlertDialog\\(").containsMatchIn(cardSource))
        assertTrue(commentSource.contains("AppModalBottomSheet("))
        assertFalse(commentSource.contains("IOSModalBottomSheet("))
        assertTrue(commentSource.contains("AppTextField("))
        assertTrue(commentSource.contains("val commentFieldContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh"))
        assertTrue(commentSource.contains("focusedContainerColor = commentFieldContainerColor"))
        assertTrue(commentSource.contains("focusedBorderColor = Color.Transparent"))
        assertTrue(commentSource.contains("shape = AppShapes.container(ContainerLevel.Pill)"))
        assertFalse(commentSource.contains("shape = AppShapes.container(ContainerLevel.Sheet)"))
    }

    @Test
    fun `dynamic empty state does not use the telegram mascot animation`() {
        val source = File(sourceRoot, "DynamicScreen.kt").readText()

        assertTrue(source.contains("DynamicEmptyState("))
        assertFalse(source.contains("com.android.purebilibili.core.ui.EmptyState"))
        assertFalse(Regex("(?m)^\\s*EmptyState\\(").containsMatchIn(source))
    }

    @Test
    fun `dynamic primary actions resolve semantic icons inside the component`() {
        val actionSource = File(sourceRoot, "components/ActionButton.kt").readText()
        val cardSource = File(sourceRoot, "components/DynamicCard.kt").readText()

        assertTrue(actionSource.contains("rememberAppLikeIcon()"))
        assertTrue(actionSource.contains("rememberAppLikeFilledIcon()"))
        assertFalse(cardSource.contains("icon = io.github.alexzhirkevich.cupertino"))
    }

    @Test
    fun `dynamic native action buttons reserve width and minimum touch targets`() {
        val actionSource = File(sourceRoot, "components/ActionButton.kt").readText()

        assertTrue(actionSource.contains("insideMargin = PaddingValues("))
        assertTrue(actionSource.contains("horizontal = AppSpacingTokens.Small"))
        assertTrue(actionSource.contains("AppChromeSizeTokens.MinimumTouchTarget"))
        assertFalse(actionSource.contains("FilledTonalButton("))
        assertFalse(actionSource.contains("shape = AppShapes.container(ContainerLevel.Card)"))
    }

    @Test
    fun `dynamic card overflow uses the miuix window action menu`() {
        val cardSource = File(sourceRoot, "components/DynamicCard.kt").readText()

        assertTrue(cardSource.contains("AppWindowActionMenu("))
        assertTrue(cardSource.contains("label = stringResource(R.string.w11_copy_link)"))
        assertTrue(cardSource.contains("label = stringResource(R.string.w11_share_dynamic)"))
        assertTrue(cardSource.contains("label = stringResource(R.string.w11_block_this_up)"))
        assertFalse(cardSource.contains("AppDropdownMenu("))
        assertFalse(cardSource.contains("AppDropdownMenuItem("))
    }

}
