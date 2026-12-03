package com.android.purebilibili.feature.cast

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocalNetworkAccessPolicyTest {
    @Test
    fun `api 37 uses local network permission`() {
        assertEquals(
            LocalNetworkPermissionRequirement.LOCAL_NETWORK,
            resolveLocalNetworkPermissionRequirement(37)
        )
        assertEquals(
            "android.permission.ACCESS_LOCAL_NETWORK",
            localNetworkRuntimePermissions(37).single()
        )
    }

    @Test
    fun `api 33 through 36 use nearby devices`() {
        (33..36).forEach { sdk ->
            assertEquals(
                LocalNetworkPermissionRequirement.NEARBY_WIFI_DEVICES,
                resolveLocalNetworkPermissionRequirement(sdk)
            )
        }
    }

    @Test
    fun `api 32 and older need no location runtime permission`() {
        (30..32).forEach { sdk ->
            assertEquals(
                LocalNetworkPermissionRequirement.NONE,
                resolveLocalNetworkPermissionRequirement(sdk)
            )
            assertTrue(localNetworkRuntimePermissions(sdk).isEmpty())
        }
    }
}
