package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class AsyncListMotionPolicyTest {

    @Test
    fun `skeleton phase never requests placement motion`() {
        assertEquals(
            AsyncListMotionPhase.Skeleton,
            resolveAsyncListMotionPhase(
                initialContentPresented = false,
                showSkeleton = true,
                contentAvailable = false,
            ),
        )
    }

    @Test
    fun `first real content is displayed directly`() {
        assertEquals(
            AsyncListMotionPhase.InitialContent,
            resolveAsyncListMotionPhase(
                initialContentPresented = false,
                showSkeleton = false,
                contentAvailable = true,
            ),
        )
    }

    @Test
    fun `content arriving after the first presentation may animate placement`() {
        assertEquals(
            AsyncListMotionPhase.SubsequentContent,
            resolveAsyncListMotionPhase(
                initialContentPresented = true,
                showSkeleton = false,
                contentAvailable = true,
            ),
        )
    }

    @Test
    fun `empty list has no item motion`() {
        assertEquals(
            AsyncListMotionPhase.Empty,
            resolveAsyncListMotionPhase(
                initialContentPresented = true,
                showSkeleton = false,
                contentAvailable = false,
            ),
        )
    }
}
