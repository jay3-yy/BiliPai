package com.android.purebilibili.core.plugin.bpx

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

@Serializable
internal data class BpxHtmlDocHandle(
    val docId: Int,
    val title: String,
    val text: String,
)

@Serializable
internal data class BpxHtmlElementSnapshot(
    val tagName: String,
    val text: String,
    val html: String,
    val attrs: Map<String, String> = emptyMap(),
)

/**
 * 运行期受控 Jsoup HTML 解析桥：
 * 为 QuickJS 沙盒提供 `BiliPai.html.parse(html)` 及其 `select` / `selectOne` CSS 选择器能力，
 * 并在单次沙盒执行结束后由 `close()` 统一释放全部文档引用。
 */
internal class BpxHtmlSession(
    private val maxDocs: Int = 16,
    private val maxHtmlBytes: Int = 1024 * 1024,
    private val maxSelectLimit: Int = 200,
    private val maxFragmentCacheDocs: Int = 4,
    private val maxCacheableFragmentBytes: Int = 128 * 1024,
) : AutoCloseable {
    private val json = Json { encodeDefaults = true }
    private val docs = LinkedHashMap<Int, Document>()
    private val fragmentDocs = object : LinkedHashMap<String, Document>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Document>?): Boolean =
            size > maxFragmentCacheDocs
    }
    private var nextDocId = 1

    private fun requireWithinByteLimit(html: String): Int {
        require(html.length <= maxHtmlBytes) {
            "HTML 输入超过 ${maxHtmlBytes / 1024} KiB 限制"
        }
        val bytes = html.toByteArray(Charsets.UTF_8).size
        require(bytes <= maxHtmlBytes) {
            "HTML 输入超过 ${maxHtmlBytes / 1024} KiB 限制"
        }
        return bytes
    }

    private fun parseOrReuseFragment(fragmentHtml: String): Document {
        val bytes = requireWithinByteLimit(fragmentHtml)
        if (bytes <= maxCacheableFragmentBytes) {
            fragmentDocs[fragmentHtml]?.let { return it }
        }
        val doc = Jsoup.parseBodyFragment(fragmentHtml)
        if (bytes <= maxCacheableFragmentBytes && maxFragmentCacheDocs > 0) {
            fragmentDocs[fragmentHtml] = doc
        }
        return doc
    }

    @Synchronized
    fun parse(html: String, baseUri: String = ""): String {
        requireWithinByteLimit(html)
        val doc = if (baseUri.isNotBlank()) Jsoup.parse(html, baseUri) else Jsoup.parse(html)
        if (docs.size >= maxDocs) {
            val oldestKey = docs.keys.firstOrNull()
            if (oldestKey != null) docs.remove(oldestKey)
        }
        val id = nextDocId++
        docs[id] = doc
        val handle = BpxHtmlDocHandle(
            docId = id,
            title = doc.title().orEmpty(),
            text = doc.body()?.text().orEmpty().take(128 * 1024),
        )
        return json.encodeToString(handle)
    }

    @Synchronized
    fun select(docId: Int, selector: String, limit: Int = 100): String {
        val doc = docs[docId] ?: throw IllegalStateException("HTML 文档句柄已释放: $docId")
        val trimmed = selector.trim()
        require(trimmed.isNotEmpty()) { "CSS 选择器不能为空" }
        val bounded = limit.coerceIn(1, maxSelectLimit)
        val elements = doc.select(trimmed).take(bounded).map { it.toSnapshot() }
        return json.encodeToString(elements)
    }

    @Synchronized
    fun selectOne(docId: Int, selector: String): String {
        val doc = docs[docId] ?: throw IllegalStateException("HTML 文档句柄已释放: $docId")
        val trimmed = selector.trim()
        require(trimmed.isNotEmpty()) { "CSS 选择器不能为空" }
        val element = doc.selectFirst(trimmed)?.toSnapshot() ?: return "null"
        return json.encodeToString(element)
    }

    @Synchronized
    fun selectFragment(fragmentHtml: String, selector: String, limit: Int = 100): String {
        val trimmed = selector.trim()
        require(trimmed.isNotEmpty()) { "CSS 选择器不能为空" }
        val bounded = limit.coerceIn(1, maxSelectLimit)
        val doc = parseOrReuseFragment(fragmentHtml)
        val elements = doc.body().select(trimmed).take(bounded).map { it.toSnapshot() }
        return json.encodeToString(elements)
    }

    @Synchronized
    fun selectOneFragment(fragmentHtml: String, selector: String): String {
        val trimmed = selector.trim()
        require(trimmed.isNotEmpty()) { "CSS 选择器不能为空" }
        val doc = parseOrReuseFragment(fragmentHtml)
        val element = doc.body().selectFirst(trimmed)?.toSnapshot() ?: return "null"
        return json.encodeToString(element)
    }

    @Synchronized
    override fun close() {
        docs.clear()
        fragmentDocs.clear()
    }

    private fun Element.toSnapshot(): BpxHtmlElementSnapshot {
        val attrMap = LinkedHashMap<String, String>()
        attributes().forEach { attr ->
            attrMap[attr.key] = attr.value
        }
        return BpxHtmlElementSnapshot(
            tagName = tagName().lowercase(),
            text = text().trim(),
            html = html(),
            attrs = attrMap,
        )
    }
}
