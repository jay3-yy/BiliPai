package com.android.purebilibili.core.plugin.js

import com.dokar.quickjs.QuickJs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class BiliPaiJsRuntimeScriptPolicyTest {
    @Test
    fun previewAndAsyncModuleUseActualPluginObject() = runBlocking {
        val js = QuickJs.create(jobDispatcher = Dispatchers.Default)
        try {
            val plugin = """
                window.BiliPaiPlugin = {
                    id: "demo.tv",
                    async list(p) { return [{ title: p.tag, page: p.page }]; }
                };
            """.trimIndent()
            suspend fun evaluate(expression: String) = js.evaluate<String>(
                buildBiliPaiJsQuickJsHarness(plugin, expression), asModule = false,
            )
            assertEquals("""{"id":"demo.tv"}""", evaluate(buildBiliPaiJsPreviewExpression()))
            val args = """{"tag":"直播","page":2}"""
            assertEquals("""[{"title":"直播","page":2}]""", evaluate(buildBiliPaiJsModuleExpression("list", args)))
            assertFails { evaluate(buildBiliPaiJsModuleExpression("missing", args)) }
            Unit
        } finally {
            js.close()
        }
    }
}
