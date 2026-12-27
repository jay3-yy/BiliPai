package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiModelVendor
import com.android.purebilibili.core.ai.toVendor
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AiVendorLogoVectorIntegrityTest {

    private val numberRegex = Regex("""[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?""")
    private val commandRegex = Regex("""([a-zA-Z])([^a-zA-Z]*)""")
    private val expectedArgsPerCommand = mapOf(
        'M' to 2, 'm' to 2,
        'L' to 2, 'l' to 2,
        'H' to 1, 'h' to 1,
        'V' to 1, 'v' to 1,
        'C' to 6, 'c' to 6,
        'S' to 4, 's' to 4,
        'Q' to 4, 'q' to 4,
        'T' to 2, 't' to 2,
        'A' to 7, 'a' to 7,
        'Z' to 0, 'z' to 0,
    )

    private fun resolveDrawableDir(): File {
        val candidates = listOf(
            File("src/main/res/drawable"),
            File("app/src/main/res/drawable"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/res/drawable from ${File(".").absolutePath}")
    }

    @Test
    fun allAiVendorVectorDrawablesUseAndroidPathParserSafeCommands() {
        val drawableDir = resolveDrawableDir()
        val vendorFiles = drawableDir.listFiles { file ->
            file.isFile && file.name.startsWith("ic_ai_vendor_") && file.name.endsWith(".xml")
        }?.sortedBy { it.name }.orEmpty()

        assertTrue(vendorFiles.size >= 13, "Expected at least 13 vendor drawables, found ${vendorFiles.size}")

        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val failures = mutableListOf<String>()

        for (file in vendorFiles) {
            val doc = factory.newDocumentBuilder().parse(file)
            val pathNodes = doc.getElementsByTagName("path")
            assertTrue(pathNodes.length > 0, "${file.name} has no <path> elements")

            for (i in 0 until pathNodes.length) {
                val attrs = pathNodes.item(i).attributes
                val pathData = attrs.getNamedItemNS("http://schemas.android.com/apk/res/android", "pathData")?.nodeValue
                    ?: attrs.getNamedItem("android:pathData")?.nodeValue
                    ?: ""
                assertTrue(pathData.isNotBlank(), "${file.name} path[$i] has blank pathData")

                for (match in commandRegex.findAll(pathData)) {
                    val cmd = match.groupValues[1][0]
                    val body = match.groupValues[2]
                    val expected = expectedArgsPerCommand[cmd]
                    if (expected == null) {
                        failures += "${file.name}: unknown command '$cmd'"
                        continue
                    }
                    val nums = numberRegex.findAll(body).map { it.value }.toList()
                    if (expected == 0) {
                        if (nums.isNotEmpty()) {
                            failures += "${file.name}: command '$cmd' should have no args but got $nums"
                        }
                        continue
                    }
                    if (nums.isEmpty() || nums.size % expected != 0) {
                        failures += "${file.name}: command '$cmd' got ${nums.size} floats (expected multiple of $expected) in '${body.take(48)}'"
                        continue
                    }
                    if (cmd == 'a' || cmd == 'A') {
                        for (offset in nums.indices step 7) {
                            val largeArc = nums[offset + 3]
                            val sweep = nums[offset + 4]
                            if (largeArc !in setOf("0", "1") || sweep !in setOf("0", "1")) {
                                failures += "${file.name}: invalid arc flags ($largeArc, $sweep) in '${body.take(48)}'"
                            }
                        }
                    }
                }
            }
        }

        assertEquals(emptyList(), failures, "Android VectorDrawable PathParser errors:\n${failures.joinToString("\n")}")
    }

    @Test
    fun allConcreteVendorsResolveToLogoDrawable() {
        for (vendor in AiModelVendor.entries) {
            if (vendor != AiModelVendor.CUSTOM) {
                assertNotNull(vendor.logoDrawableResOrNull(), "Missing drawable mapping for $vendor")
            }
        }
        for (provider in AiModelProvider.entries) {
            if (provider != AiModelProvider.CUSTOM) {
                assertNotNull(provider.toVendor().logoDrawableResOrNull(), "Missing drawable mapping for provider $provider")
            }
        }
    }
}
