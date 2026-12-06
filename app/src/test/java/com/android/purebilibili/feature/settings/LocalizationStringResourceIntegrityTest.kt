package com.android.purebilibili.feature.settings

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.w3c.dom.Element

class LocalizationStringResourceIntegrityTest {

    private data class StringEntry(
        val value: String,
        val translatable: Boolean,
        val fileName: String,
    )

    private data class LocaleResources(
        val strings: Map<String, StringEntry>,
        val plurals: Map<String, Map<String, String>>,
        val duplicateKeys: List<String>,
    )

    @Test
    fun allLocales_haveNoDuplicateStringKeys() {
        for ((module, resRoot) in resolveModuleResRoots()) {
            for (localeDir in listOf("values", "values-en", "values-zh-rTW")) {
                val resources = loadLocaleResources(resRoot, localeDir)
                assertTrue(
                    resources.duplicateKeys.isEmpty(),
                    "[$module] Duplicate string keys in $localeDir: ${resources.duplicateKeys}"
                )
            }
        }
    }

    @Test
    fun valuesEn_matchesDefaultKeysAndHasNoChineseCharacters() {
        val cjkRegex = Regex("[\u4e00-\u9fff]")
        for ((module, resRoot) in resolveModuleResRoots()) {
            val defaultRes = loadLocaleResources(resRoot, "values")
            val enRes = loadLocaleResources(resRoot, "values-en")

            val expectedKeys = defaultRes.strings
                .filterValues { it.translatable }
                .keys
            val actualKeys = enRes.strings.keys

            val missing = (expectedKeys - actualKeys).sorted()
            val extra = (actualKeys - defaultRes.strings.keys).sorted()
            assertTrue(missing.isEmpty(), "[$module] Missing keys in values-en: $missing")
            assertTrue(extra.isEmpty(), "[$module] Extra orphan keys in values-en: $extra")
            assertEquals(
                defaultRes.plurals.keys,
                enRes.plurals.keys,
                "[$module] Plurals key mismatch in values-en",
            )

            val untranslated = enRes.strings
                .filterValues { cjkRegex.containsMatchIn(it.value) }
                .keys
                .sorted()
            assertTrue(
                untranslated.isEmpty(),
                "[$module] values-en contains untranslated CJK characters in keys: $untranslated"
            )

            val untranslatedPlurals = enRes.plurals.entries
                .filter { (_, items) -> items.values.any { cjkRegex.containsMatchIn(it) } }
                .map { it.key }
            assertTrue(
                untranslatedPlurals.isEmpty(),
                "[$module] values-en plurals contain untranslated CJK characters: $untranslatedPlurals"
            )
        }
    }

    @Test
    fun valuesZhTw_matchesDefaultKeysAndHasNoSimplifiedOnlyCharacters() {
        for ((module, resRoot) in resolveModuleResRoots()) {
            val defaultRes = loadLocaleResources(resRoot, "values")
            val twRes = loadLocaleResources(resRoot, "values-zh-rTW")

            val expectedKeys = defaultRes.strings
                .filterValues { it.translatable }
                .keys
            val actualKeys = twRes.strings.keys

            val missing = (expectedKeys - actualKeys).sorted()
            val extra = (actualKeys - defaultRes.strings.keys).sorted()
            assertTrue(missing.isEmpty(), "[$module] Missing keys in values-zh-rTW (${missing.size}): ${missing.take(20)}")
            assertTrue(extra.isEmpty(), "[$module] Extra orphan keys in values-zh-rTW: $extra")
            assertEquals(
                defaultRes.plurals.keys,
                twRes.plurals.keys,
                "[$module] Plurals key mismatch in values-zh-rTW",
            )

            val simplifiedHits = twRes.strings.entries
                .mapNotNull { (key, entry) ->
                    val found = entry.value.filter { it in STRICT_SIMPLIFIED_ONLY_CHARS }.toSet()
                    if (found.isEmpty()) null else "$key (${found.joinToString("")})"
                }
            assertTrue(
                simplifiedHits.isEmpty(),
                "[$module] values-zh-rTW contains strictly Simplified-only chars: ${simplifiedHits.take(20)}"
            )

            val pluralHits = twRes.plurals.entries
                .mapNotNull { (key, items) ->
                    val found = items.values.flatMap { value ->
                        value.filter { it in STRICT_SIMPLIFIED_ONLY_CHARS }.toList()
                    }.toSet()
                    if (found.isEmpty()) null else "$key (${found.joinToString("")})"
                }
            assertTrue(
                pluralHits.isEmpty(),
                "[$module] values-zh-rTW plurals contain strictly Simplified-only chars: $pluralHits"
            )
        }
    }

    @Test
    fun allLocales_preserveFormatSpecifiers() {
        for ((module, resRoot) in resolveModuleResRoots()) {
            val defaultRes = loadLocaleResources(resRoot, "values")
            for (localeDir in listOf("values-en", "values-zh-rTW")) {
                val localeRes = loadLocaleResources(resRoot, localeDir)
                val mismatches = mutableListOf<String>()
                for ((key, baseEntry) in defaultRes.strings) {
                    val locEntry = localeRes.strings[key] ?: continue
                    val baseSpecs = extractFormatSpecifiers(baseEntry.value)
                    val locSpecs = extractFormatSpecifiers(locEntry.value)
                    if (baseSpecs != locSpecs) {
                        mismatches += "$key: base=$baseSpecs vs $localeDir=$locSpecs"
                    }
                }
                assertTrue(
                    mismatches.isEmpty(),
                    "[$module] Format specifier mismatches in $localeDir: $mismatches"
                )
            }
        }
    }

    private fun extractFormatSpecifiers(text: String): List<String> {
        val cleaned = text.replace("%%", "")
        return FORMAT_SPECIFIER_REGEX.findAll(cleaned)
            .map { it.value }
            .sorted()
            .toList()
    }

    private fun resolveModuleResRoots(): List<Pair<String, File>> {
        val modules = listOf("app", "app-wear", "app-tv", "design-system", "core-player")
        return modules.map { module ->
            val root = if (module == "app") {
                listOf(File("src/main/res"), File("app/src/main/res")).firstOrNull { it.isDirectory }
            } else {
                listOf(File("../$module/src/main/res"), File("$module/src/main/res")).firstOrNull { it.isDirectory }
            } ?: error("Could not locate $module/src/main/res directory")
            module to root
        }
    }

    private fun loadLocaleResources(resRoot: File, localeDir: String): LocaleResources {
        val targetDir = File(resRoot, localeDir)
        assertTrue(targetDir.isDirectory, "Missing locale directory: $targetDir")

        val strings = linkedMapOf<String, StringEntry>()
        val plurals = linkedMapOf<String, Map<String, String>>()
        val duplicates = mutableListOf<String>()
        val builder = DocumentBuilderFactory.newInstance().newDocumentBuilder()

        val xmlFiles = targetDir.listFiles { file -> file.isFile && file.extension == "xml" }
            ?.sortedBy { it.name }
            .orEmpty()
        for (file in xmlFiles) {
            val doc = builder.parse(file)
            val root = doc.documentElement
            if (root.tagName != "resources") continue

            val children = root.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i) as? Element ?: continue
                when (node.tagName) {
                    "string" -> {
                        val name = node.getAttribute("name")
                        val translatable = node.getAttribute("translatable")
                            .lowercase() != "false"
                        if (name in strings) {
                            duplicates += "$name (${file.name})"
                        }
                        strings[name] = StringEntry(
                            value = node.textContent,
                            translatable = translatable,
                            fileName = file.name,
                        )
                    }

                    "plurals" -> {
                        val name = node.getAttribute("name")
                        val items = linkedMapOf<String, String>()
                        val itemNodes = node.getElementsByTagName("item")
                        for (j in 0 until itemNodes.length) {
                            val item = itemNodes.item(j) as Element
                            items[item.getAttribute("quantity")] = item.textContent
                        }
                        plurals[name] = items
                    }
                }
            }
        }
        return LocaleResources(strings, plurals, duplicates)
    }

    private companion object {
        val FORMAT_SPECIFIER_REGEX =
            Regex("""%(?:\d+\$)?[-#+ 0,(]*(?:\d+)?(?:\.\d+)?[a-zA-Z]|\{\d+\}""")

        // Strictly Simplified-only characters derived from values/*.xml that must not appear in values-zh-rTW.
        val STRICT_SIMPLIFIED_ONLY_CHARS: Set<Char> = (
            "与专业两个临为举义乐习书产仅从仓仪优会传体侧储党关兴内册写决况减凑几凭击则创删别剧务动势匀区协单卖卫厂历压参双发变叠号听启响哔围国图圆场块处备复够头夹奖娱学宝实宽对导将尔尝层属币带帧帮广库应开异张弹强归当录径忆态总悬戏户执扩扫扰护报担拟拦择挂挡换据摊数断无旧时显晓暂机权条来极构标栈栏树样档检楼横欢没洁浅测浏浓渐温溃滚满滤潜点热爱状独环现电画畅监盖盗盘着码础确碍离种称稳竖笔筛签简类紧红约级纪纯纵纸线组细织终经绑结给络绝统继绪续维综绿缓编缘缩网联肤胶脉脱艳节荐获营蓝补衬装见观规视览觉触计订认让议讯记许论设访证评识诊词译试话询该详语误说请读调谢负责败账货质贴费资赏赖赞跃踪车转轮软轴轻载较辅辑输边达过运还这进违连迟适选针钟钮铰铺链销锁锐错键镜长门闭问间阅队阶际险随隐隶雾静页顶项顺须顿预频颗题颜额风飞馈驱驻验鲜"
            ).toSet()
    }
}
