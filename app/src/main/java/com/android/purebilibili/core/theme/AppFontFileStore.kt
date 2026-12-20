package com.android.purebilibili.core.theme

import android.content.Context
import android.database.Cursor
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.roundToInt
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val APP_FONT_DIR_NAME = "app_fonts"
private const val APP_FONT_FILE_PREFIX = "custom_app_font"
private val APP_FONT_ALLOWED_EXTENSIONS = setOf("ttf", "otf", "ttc")
private val storedAppFontFamilyCache = ConcurrentHashMap<String, FontFamily>()
private val storedAppTypefaceCache = ConcurrentHashMap<String, Typeface>()

data class ImportedAppFontFile(
    val fileName: String,
    val displayName: String,
    /** 导入字体是否覆盖 CJK 代表字形;false 时中文渲染回退系统字体。 */
    val coversCjk: Boolean = true,
)

/** 缺少中文字形时的用户提示;覆盖完整时返回 null,便于纯 JVM 断言。 */
internal fun resolveAppFontCoverageNotice(coversCjk: Boolean): String? =
    if (coversCjk) null else localizedString(R.string.w17_font_no_cjk, "该字体缺少中文字形，中文将回退系统字体")

/**
 * 探测导入字体的 CJK 覆盖情况;接口化以便策略测试不依赖 android.graphics。
 */
fun interface AppFontGlyphProbe {
    fun coversCjk(typeface: Typeface): Boolean
}

/** 用系统 Paint 对「哔哩」采样做逐字探测,探测本身失败时按覆盖处理。 */
val DefaultAppFontGlyphProbe = AppFontGlyphProbe { typeface ->
    val paint = android.graphics.Paint()
    paint.typeface = typeface
    localizedString(R.string.w17_font_sample_cjk, "哔哩").all { paint.hasGlyph(it.toString()) }
}

internal fun sanitizeAppFontDisplayName(name: String?): String {
    val trimmed = name?.trim().orEmpty()
    return trimmed.ifBlank { localizedString(R.string.w17_local_font, "本地字体") }
}

internal fun resolveAppFontExtension(displayName: String?): String {
    val extension = displayName
        ?.substringAfterLast('.', missingDelimiterValue = "")
        ?.lowercase(Locale.ROOT)
        .orEmpty()
    return extension.takeIf { it in APP_FONT_ALLOWED_EXTENSIONS } ?: "ttf"
}

internal fun buildStoredAppFontFileName(displayName: String?): String {
    return "$APP_FONT_FILE_PREFIX.${resolveAppFontExtension(displayName)}"
}

internal fun buildVersionedStoredAppFontFileName(
    displayName: String?,
    versionToken: Long = System.currentTimeMillis(),
): String {
    return "${APP_FONT_FILE_PREFIX}_${versionToken}.${resolveAppFontExtension(displayName)}"
}

fun resolveStoredAppFontFile(context: Context, fileName: String): File? {
    val normalizedName = fileName.substringAfterLast('/').trim()
    if (normalizedName.isBlank()) return null
    return File(File(context.filesDir, APP_FONT_DIR_NAME), normalizedName)
        .takeIf { it.exists() && it.isFile }
}

fun cachedStoredAppFontFamily(fileName: String): FontFamily? {
    val normalizedName = fileName.substringAfterLast('/').trim()
    if (normalizedName.isBlank()) return null
    return storedAppFontFamilyCache[normalizedName]
}

fun loadStoredAppFontFamily(context: Context, fileName: String): FontFamily? {
    val normalizedName = fileName.substringAfterLast('/').trim()
    if (normalizedName.isBlank()) return null
    storedAppFontFamilyCache[normalizedName]?.let { return it }
    val fontFile = resolveStoredAppFontFile(context, normalizedName) ?: return null
    return runCatching {
        val typeface = Typeface.createFromFile(fontFile)
        val style = if (typeface.isItalic) FontStyle.Italic else FontStyle.Normal
        val weightAxis = readAppFontWeightAxis(fontFile)
        if (weightAxis != null) {
            // 只为真实存在的 wght 轴声明实例，其他轴保留字体默认值。
            val weights = ((100..900 step 100).map { it.toFloat() } + weightAxis.default)
                .map { it.coerceIn(weightAxis.min, weightAxis.max) }
                .distinct()
            FontFamily(weights.map { weight ->
                Font(
                    file = fontFile,
                    weight = FontWeight(weight.roundToInt()),
                    style = style,
                    variationSettings = FontVariation.Settings(FontVariation.Setting("wght", weight))
                )
            })
        } else {
            // 静态文件只声明其实际字重，缺少的粗体/斜体仍交给 Compose 的字体匹配与合成。
            val weight = if (Build.VERSION.SDK_INT >= 28) typeface.weight
                else if (typeface.isBold) 700 else 400
            FontFamily(Font(file = fontFile, weight = FontWeight(weight), style = style,
                variationSettings = FontVariation.Settings()))
        }
    }.getOrNull()?.also { family ->
        storedAppFontFamilyCache[normalizedName] = family
    }
}

fun loadStoredAppTypeface(
    context: Context,
    fileName: String,
    bold: Boolean = false,
): Typeface? {
    val normalizedName = fileName.substringAfterLast('/').trim()
    if (normalizedName.isBlank()) return null
    val base = storedAppTypefaceCache[normalizedName] ?: run {
        val fontFile = resolveStoredAppFontFile(context, normalizedName) ?: return null
        runCatching { Typeface.createFromFile(fontFile) }.getOrNull()?.also { loaded ->
            storedAppTypefaceCache[normalizedName] = loaded
        } ?: return null
    }
    if (!bold) return base
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, 700, base.isItalic)
        } else {
            Typeface.create(base, Typeface.BOLD)
        }
    }.getOrDefault(base)
}

fun importAppFontFromUri(
    context: Context,
    uri: Uri,
    glyphProbe: AppFontGlyphProbe = DefaultAppFontGlyphProbe,
): Result<ImportedAppFontFile> {
    return runCatching {
        val displayName = sanitizeAppFontDisplayName(queryDisplayName(context, uri))
        val storedFileName = buildVersionedStoredAppFontFileName(displayName)
        val fontDir = File(context.filesDir, APP_FONT_DIR_NAME).apply { mkdirs() }
        val targetFile = File(fontDir, storedFileName)
        try {
            context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { localizedString(R.string.w10b_font_read_err, "无法读取字体文件") }
                targetFile.outputStream().use { output -> input.copyTo(output) }
            }

            // 先加载一次，避免把非字体文件保存为全局字体后导致后续启动回退。
            val typeface = Typeface.createFromFile(targetFile)
            val coversCjk = runCatching { glyphProbe.coversCjk(typeface) }.getOrDefault(true)
            // 验证通过后再清理历史字体文件与缓存，避免损坏文件覆盖原有可用字体。
            fontDir.listFiles()?.forEach { existing ->
                if (existing.name != storedFileName && existing.isFile) {
                    storedAppFontFamilyCache.remove(existing.name)
                    storedAppTypefaceCache.remove(existing.name)
                    existing.delete()
                }
            }
            storedAppFontFamilyCache.remove(storedFileName)
            storedAppTypefaceCache.remove(storedFileName)
            ImportedAppFontFile(
                fileName = storedFileName,
                displayName = displayName,
                coversCjk = coversCjk,
            )
        } catch (t: Throwable) {
            targetFile.delete()
            throw t
        }
    }
}

fun deleteStoredAppFont(context: Context, fileName: String) {
    val normalizedName = fileName.substringAfterLast('/').trim()
    if (normalizedName.isNotBlank()) {
        storedAppFontFamilyCache.remove(normalizedName)
        storedAppTypefaceCache.remove(normalizedName)
    }
    resolveStoredAppFontFile(context, fileName)?.delete()
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    val cursor: Cursor? = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )
    return cursor.use {
        if (it != null && it.moveToFirst()) {
            it.getString(0)
        } else {
            uri.lastPathSegment
        }
    }
}
