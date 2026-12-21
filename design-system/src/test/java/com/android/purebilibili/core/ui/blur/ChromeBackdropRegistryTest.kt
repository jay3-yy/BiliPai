package com.android.purebilibili.core.ui.blur

import org.junit.Assert.assertEquals
import org.junit.Test

class ChromeBackdropRegistryTest {
    @Test
    fun releaseAllInvokesRegisteredSourcesAndSkipsUnregisteredOnes() {
        var firstReleases = 0
        var secondReleases = 0
        val first = ChromeBackdropReleasable { _, _ -> firstReleases++ }
        val second = ChromeBackdropReleasable { _, _ -> secondReleases++ }

        ChromeBackdropRegistry.register(first)
        ChromeBackdropRegistry.register(second)
        try {
            ChromeBackdropRegistry.releaseAll()
            assertEquals(1, firstReleases)
            assertEquals(1, secondReleases)

            ChromeBackdropRegistry.unregister(first)
            ChromeBackdropRegistry.releaseAll()
            assertEquals(1, firstReleases)
            assertEquals(2, secondReleases)
        } finally {
            ChromeBackdropRegistry.unregister(first)
            ChromeBackdropRegistry.unregister(second)
        }
    }

    @Test
    fun releaseAllHandlesSelfUnregistrationDuringIteration() {
        var calls = 0
        lateinit var selfRemoving: ChromeBackdropReleasable
        selfRemoving = ChromeBackdropReleasable { _, _ ->
            calls++
            ChromeBackdropRegistry.unregister(selfRemoving)
        }

        ChromeBackdropRegistry.register(selfRemoving)
        try {
            ChromeBackdropRegistry.releaseAll()
            ChromeBackdropRegistry.releaseAll()
            assertEquals(1, calls)
        } finally {
            ChromeBackdropRegistry.unregister(selfRemoving)
        }
    }
}
