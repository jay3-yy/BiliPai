package com.android.purebilibili.feature.anime4k.gl

import kotlin.test.Test
import kotlin.test.assertTrue

class Anime4KShadersTest {

    @Test
    fun `GLES 着色器源码都以 version 指令开头`() {
        listOf(
            "VERTEX" to Anime4KShaders.VERTEX,
            "EXTERNAL_COPY" to Anime4KShaders.EXTERNAL_COPY,
            "DISPLAY_COPY" to Anime4KShaders.DISPLAY_COPY,
        ).forEach { (name, source) ->
            assertTrue(
                source.startsWith("#version 300 es"),
                "$name 的源码必须以 #version 300 es 开头",
            )
        }
    }
}
