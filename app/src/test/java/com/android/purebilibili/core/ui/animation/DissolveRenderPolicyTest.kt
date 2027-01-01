package com.android.purebilibili.core.ui.animation

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DissolveRenderPolicyTest {

    @Test
    fun `shouldWrapWithDissolveAnimation only when dissolving`() {
        assertTrue(shouldWrapWithDissolveAnimation(isDissolving = true))
        assertFalse(shouldWrapWithDissolveAnimation(isDissolving = false))
    }

    @Test
    fun `scrolling video lists mount dissolve tracking only when requested`() {
        listOf(
            "feature/home/HomeCategoryPage.kt",
            "feature/list/CommonListScreen.kt",
            "feature/watchlater/WatchLaterScreen.kt",
        ).forEach { relativePath ->
            val source = listOf(
                File("app/src/main/java/com/android/purebilibili/$relativePath"),
                File("src/main/java/com/android/purebilibili/$relativePath"),
            ).first { it.exists() }.readText()

            assertTrue(source.contains("MaybeDissolvableVideoCard("), relativePath)
            assertFalse(
                Regex("(?m)^\\s*DissolvableVideoCard\\(").containsMatchIn(source),
                relativePath,
            )
        }
    }

    @Test
    fun `shouldJiggleOnDissolve stays disabled for card already dissolving`() {
        assertFalse(
            shouldJiggleOnDissolve(
                enabled = true,
                isAnyCardDissolving = true,
                dissolvingCardId = "card-b",
                cardId = "card-a",
                isCurrentCardDissolving = true
            )
        )
    }

    @Test
    fun `shouldJiggleOnDissolve keeps neighboring cards animated`() {
        assertTrue(
            shouldJiggleOnDissolve(
                enabled = true,
                isAnyCardDissolving = true,
                dissolvingCardId = "card-b",
                cardId = "card-a",
                isCurrentCardDissolving = false
            )
        )
    }

    @Test
    fun `shouldPublishGlobalDissolveState follows explicit flag`() {
        assertTrue(shouldPublishGlobalDissolveState(publishGlobalState = true))
        assertFalse(shouldPublishGlobalDissolveState(publishGlobalState = false))
    }

    @Test
    fun `shouldCreateDissolveBitmap requires positive width and height`() {
        assertTrue(shouldCreateDissolveBitmap(width = 1, height = 1))
        assertFalse(shouldCreateDissolveBitmap(width = 0, height = 1))
        assertFalse(shouldCreateDissolveBitmap(width = 1, height = 0))
        assertFalse(shouldCreateDissolveBitmap(width = 0, height = 0))
    }

    @Test
    fun `shouldDispatchDissolveCompletion blocks repeated completion`() {
        assertTrue(shouldDispatchDissolveCompletion(hasCompletedCurrentDissolve = false))
        assertFalse(shouldDispatchDissolveCompletion(hasCompletedCurrentDissolve = true))
    }

    @Test
    fun `shouldRunCardDissolveEffect respects system reduce motion`() {
        assertTrue(
            shouldRunCardDissolveEffect(
                isDissolving = true,
                entryVisible = true,
                visualWorkActive = true,
                reduceMotion = false,
            ),
        )
        assertFalse(
            shouldRunCardDissolveEffect(
                isDissolving = true,
                entryVisible = true,
                visualWorkActive = true,
                reduceMotion = true,
            ),
        )
    }

    @Test
    fun `shouldAwaitCardDissolveVisualWork waits while modal sheet releases window focus`() {
        assertTrue(
            shouldAwaitCardDissolveVisualWork(
                isDissolving = true,
                entryVisible = true,
                resumed = true,
                visualWorkActive = false,
                reduceMotion = false,
            ),
        )
        assertFalse(
            shouldAwaitCardDissolveVisualWork(
                isDissolving = true,
                entryVisible = false,
                resumed = true,
                visualWorkActive = false,
                reduceMotion = false,
            ),
        )
        assertFalse(
            shouldAwaitCardDissolveVisualWork(
                isDissolving = true,
                entryVisible = true,
                resumed = false,
                visualWorkActive = false,
                reduceMotion = false,
            ),
        )
        assertFalse(
            shouldAwaitCardDissolveVisualWork(
                isDissolving = true,
                entryVisible = true,
                resumed = true,
                visualWorkActive = false,
                reduceMotion = true,
            ),
        )
        assertFalse(
            shouldAwaitCardDissolveVisualWork(
                isDissolving = true,
                entryVisible = true,
                resumed = true,
                visualWorkActive = true,
                reduceMotion = false,
            ),
        )
    }

    @Test
    fun `global dissolve manager tracks concurrent cards without leaking jiggle state`() {
        DissolveAnimationManager.stopDissolving()
        try {
            DissolveAnimationManager.startDissolving("card-a")
            DissolveAnimationManager.startDissolving("card-b")
            assertTrue(DissolveAnimationManager.isAnyCardDissolving.value)
            assertTrue(
                shouldJiggleOnDissolve(
                    enabled = true,
                    activeDissolvingCardIds = DissolveAnimationManager.activeCardIds.value,
                    cardId = "card-c",
                    isCurrentCardDissolving = false,
                ),
            )
            assertFalse(
                shouldJiggleOnDissolve(
                    enabled = true,
                    activeDissolvingCardIds = DissolveAnimationManager.activeCardIds.value,
                    cardId = "card-a",
                    isCurrentCardDissolving = true,
                ),
            )

            // Out-of-order completion of card-b keeps card-a active until card-a finishes.
            DissolveAnimationManager.stopDissolving("card-b")
            assertTrue(DissolveAnimationManager.isAnyCardDissolving.value)
            assertTrue("card-a" in DissolveAnimationManager.activeCardIds.value)

            DissolveAnimationManager.stopDissolving("card-a")
            assertFalse(DissolveAnimationManager.isAnyCardDissolving.value)
            assertTrue(DissolveAnimationManager.activeCardIds.value.isEmpty())
        } finally {
            DissolveAnimationManager.stopDissolving()
        }
    }
}
