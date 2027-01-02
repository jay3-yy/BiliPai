package com.android.purebilibili.feature.settings.share

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.util.DisplayMetrics
import androidx.core.content.FileProvider
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.settingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal val DEFAULT_SETTINGS_SHARE_PROFILE_NAME: String get() = localizedString(R.string.w16a_shr_share_subject, "BiliPai 设置分享")
internal val LIQUID_GLASS_SETTINGS_SHARE_PROFILE_NAME: String get() = localizedString(R.string.w16a_shr_lg_subject, "BiliPai 液态玻璃设置")
private const val DEFAULT_PROFILE_ASSET = "default_settings_profile.json"
private const val DEFAULT_PROFILE_PREFS = "settings_profile_defaults"
private const val DEFAULT_PROFILE_APPLIED_KEY = "bundled_default_applied_v1"
private val PRIVATE_DEFAULT_PROFILE_KEYS = setOf("home_wallpaper_uri")

interface SettingsShareServiceContract {
    suspend fun exportToUri(
        uri: Uri,
        profileName: String = DEFAULT_SETTINGS_SHARE_PROFILE_NAME,
        includeDeviceDebug: Boolean = true,
    ): Result<SettingsShareExportArtifact>

    suspend fun createShareUri(
        profileName: String = DEFAULT_SETTINGS_SHARE_PROFILE_NAME,
        includeDeviceDebug: Boolean = true,
    ): Result<Uri>

    suspend fun readImportSession(uri: Uri): Result<SettingsShareImportSession>

    suspend fun applyImport(session: SettingsShareImportSession): Result<SettingsShareApplyResult>

    suspend fun listSavedProfiles(): Result<List<SavedSettingsProfile>> = Result.success(emptyList())

    suspend fun saveCurrentProfile(
        name: String,
        overwriteFileName: String? = null,
    ): Result<SavedSettingsProfile> =
        Result.failure(UnsupportedOperationException(localizedString(R.string.w16a_shr_err_save_unavail, "保存配置不可用")))

    suspend fun restoreSavedProfile(profile: SavedSettingsProfile): Result<SettingsShareApplyResult> =
        Result.failure(UnsupportedOperationException(localizedString(R.string.w16a_shr_err_rest_unavail, "恢复配置不可用")))

    suspend fun deleteSavedProfile(profile: SavedSettingsProfile): Result<Unit> =
        Result.failure(UnsupportedOperationException(localizedString(R.string.w20_shr_err_del_unavail, "删除配置不可用")))
}

class SettingsShareService(private val context: Context) : SettingsShareServiceContract {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    private val savedProfilesDirectory: File
        get() = File(context.filesDir, "settings-profiles")

    companion object {
        /**
         * 同步标记检查，供 Application 启动路径判断是否需要为首次运行同步应用内置默认值。
         * 标记已存在时启动路径可以直接跳过，不再进入 runBlocking/IO 派发。
         */
        fun hasBundledDefaultMarker(context: Context): Boolean =
            context.getSharedPreferences(DEFAULT_PROFILE_PREFS, Context.MODE_PRIVATE)
                .getBoolean(DEFAULT_PROFILE_APPLIED_KEY, false)
    }

    private inline fun <T> runSuspendCatching(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        Result.failure(error)
    }

    /** Applies the bundled profile once, only for a genuinely new settings store. */
    suspend fun applyBundledDefaultIfNeeded(): Result<Boolean> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val marker = context.getSharedPreferences(DEFAULT_PROFILE_PREFS, Context.MODE_PRIVATE)
            if (marker.getBoolean(DEFAULT_PROFILE_APPLIED_KEY, false)) return@runSuspendCatching false
            if (context.settingsDataStore.data.first().asMap().isNotEmpty()) {
                marker.edit().putBoolean(DEFAULT_PROFILE_APPLIED_KEY, true).apply()
                return@runSuspendCatching false
            }
            val profile = context.assets.open(DEFAULT_PROFILE_ASSET).use { input ->
                decodeProfile(input.bufferedReader(Charsets.UTF_8).readText())
            }
            SettingsManager.applyShareableSettingsSnapshot(
                context = context,
                settings = flattenSettingsShareSections(profile.sections)
                    .filterKeys { it !in PRIVATE_DEFAULT_PROFILE_KEYS },
            )
            SettingsManager.markHomeVisualDefaultsCurrent(context)
            marker.edit().putBoolean(DEFAULT_PROFILE_APPLIED_KEY, true).apply()
            true
        }
    }

    suspend fun createExportArtifact(
        profileName: String = DEFAULT_SETTINGS_SHARE_PROFILE_NAME,
        includeDeviceDebug: Boolean = true,
    ): SettingsShareExportArtifact = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val rawSettings = SettingsManager.exportShareableSettingsSnapshot(context)
        val definitions = SettingsManager.getShareableSettingsEntryDefinitions()
        val deviceDebug = if (includeDeviceDebug) {
            captureDeviceDebugInfo(context, rawSettings)
        } else {
            null
        }
        val profile = buildSettingsShareProfile(
            profileName = profileName,
            appVersion = BuildConfig.VERSION_NAME,
            exportedAtIso = Instant.ofEpochMilli(now).toString(),
            rawSettings = rawSettings,
            definitions = definitions,
            deviceDebug = deviceDebug,
        )
        SettingsShareExportArtifact(
            fileName = buildSettingsShareFileName(
                appVersion = BuildConfig.VERSION_NAME,
                epochMs = now
            ),
            json = json.encodeToString(SettingsShareProfile.serializer(), profile),
            profile = profile
        )
    }

    internal suspend fun createLiquidGlassExportArtifact(
        profileName: String = LIQUID_GLASS_SETTINGS_SHARE_PROFILE_NAME,
    ): SettingsShareExportArtifact =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val profile = buildSettingsShareProfile(
                profileName = profileName,
                appVersion = BuildConfig.VERSION_NAME,
                exportedAtIso = Instant.ofEpochMilli(now).toString(),
                rawSettings = SettingsManager.exportLiquidGlassShareableSettingsSnapshot(context),
                definitions = SettingsManager
                    .getLiquidGlassShareableSettingsEntryDefinitions(),
                deviceDebug = null,
            )
            SettingsShareExportArtifact(
                fileName = buildLiquidGlassSettingsShareFileName(
                    appVersion = BuildConfig.VERSION_NAME,
                    epochMs = now,
                ),
                json = json.encodeToString(SettingsShareProfile.serializer(), profile),
                profile = profile,
            )
        }

    override suspend fun exportToUri(
        uri: Uri,
        profileName: String,
        includeDeviceDebug: Boolean,
    ): Result<SettingsShareExportArtifact> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val artifact = createExportArtifact(
                profileName = profileName,
                includeDeviceDebug = includeDeviceDebug,
            )
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(artifact.json.toByteArray(Charsets.UTF_8))
            } ?: error(localizedString(R.string.w16a_shr_err_write, "无法写入导出文件"))
            artifact
        }
    }

    override suspend fun createShareUri(
        profileName: String,
        includeDeviceDebug: Boolean,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val artifact = createExportArtifact(
                profileName = profileName,
                includeDeviceDebug = includeDeviceDebug,
            )
            writeShareArtifactToCache(artifact)
        }
    }

    suspend fun createLiquidGlassShareUri(): Result<Uri> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val artifact = createLiquidGlassExportArtifact()
            writeShareArtifactToCache(artifact)
        }
    }

    private val liquidGlassProfilesDirectory: File
        get() = File(context.filesDir, "liquid-glass-profiles")

    suspend fun listLiquidGlassProfiles(): List<SavedSettingsProfile> = withContext(Dispatchers.IO) {
        liquidGlassProfilesDirectory.listFiles().orEmpty()
            .filter { it.isFile && it.extension == "json" }
            .mapNotNull { file ->
                val rawJson = file.readText(Charsets.UTF_8)
                // A damaged preset must not prevent other saved presets from being used.
                val profile = try {
                    decodeProfile(rawJson)
                } catch (_: kotlinx.serialization.SerializationException) {
                    return@mapNotNull null
                }
                SavedSettingsProfile(profile.profileName, file.name, profile.exportedAtIso)
            }
            .sortedByDescending { it.exportedAtIso }
    }

    suspend fun saveLiquidGlassProfile(name: String): SavedSettingsProfile = withContext(Dispatchers.IO) {
        val normalizedName = name.trim().take(80).ifBlank { error(localizedString(R.string.w16a_shr_err_preset_empty, "预设名称不能为空")) }
        val artifact = createLiquidGlassExportArtifact(normalizedName)
        val fileName = "${java.util.UUID.randomUUID()}.json"
        check(liquidGlassProfilesDirectory.isDirectory || liquidGlassProfilesDirectory.mkdirs()) {
            localizedString(R.string.w16a_shr_err_preset_dir, "无法创建预设目录")
        }
        val file = File(liquidGlassProfilesDirectory, fileName)
        val atomicFile = android.util.AtomicFile(file)
        val output = atomicFile.startWrite()
        try {
            output.write(artifact.json.toByteArray(Charsets.UTF_8))
            atomicFile.finishWrite(output)
        } catch (error: Throwable) {
            atomicFile.failWrite(output)
            throw error
        }
        SavedSettingsProfile(normalizedName, fileName, artifact.profile.exportedAtIso)
    }

    private fun liquidGlassProfileFile(profile: SavedSettingsProfile): File {
        val file = File(liquidGlassProfilesDirectory, profile.fileName)
        require(file.parentFile?.canonicalFile == liquidGlassProfilesDirectory.canonicalFile) {
            localizedString(R.string.w16a_shr_err_preset_inv, "无效的预设文件")
        }
        return file
    }

    suspend fun restoreLiquidGlassProfile(profile: SavedSettingsProfile): SettingsShareApplyResult =
        withContext(Dispatchers.IO) {
            val saved = decodeProfile(liquidGlassProfileFile(profile).readText(Charsets.UTF_8))
            val allowedKeys = SettingsManager.getLiquidGlassShareableSettingsEntryDefinitions()
                .mapTo(linkedSetOf()) { it.storageKey }
            val settings = flattenSettingsShareSections(saved.sections).filterKeys(allowedKeys::contains)
            require(settings.isNotEmpty()) { localizedString(R.string.w16a_shr_err_preset_empty_params, "预设没有可恢复的液态玻璃参数") }
            SettingsManager.applyShareableSettingsSnapshot(context, settings)
        }

    suspend fun shareLiquidGlassProfile(profile: SavedSettingsProfile): Uri = withContext(Dispatchers.IO) {
        val rawJson = liquidGlassProfileFile(profile).readText(Charsets.UTF_8)
        val saved = decodeProfile(rawJson)
        writeShareArtifactToCache(SettingsShareExportArtifact(profile.fileName, rawJson, saved))
    }

    suspend fun deleteLiquidGlassProfile(profile: SavedSettingsProfile) = withContext(Dispatchers.IO) {
        val file = liquidGlassProfileFile(profile)
        check(!file.exists() || file.delete()) { localizedString(R.string.w16a_shr_err_preset_del, "无法删除预设") }
    }

    private fun writeShareArtifactToCache(artifact: SettingsShareExportArtifact): Uri {
        val shareDir = File(context.cacheDir, "logs/settings-share").apply { mkdirs() }
        val shareFile = File(shareDir, artifact.fileName)
        shareFile.writeText(artifact.json, Charsets.UTF_8)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile,
        )
    }

    private fun captureDeviceDebugInfo(
        context: Context,
        rawSettings: Map<String, kotlinx.serialization.json.JsonElement>,
    ): SettingsShareDeviceDebugInfo {
        val metrics: DisplayMetrics = context.resources.displayMetrics
        val config: Configuration = context.resources.configuration
        val (uiPresetValue, nativeVariantValue) = resolveDebugThemeValues(rawSettings)
        val nightMask = config.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return buildSettingsShareDeviceDebugInfo(
            androidSdkInt = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Build.VERSION.SECURITY_PATCH.orEmpty()
            } else {
                ""
            },
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            product = Build.PRODUCT.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            displayId = Build.DISPLAY.orEmpty(),
            widthPixels = metrics.widthPixels,
            heightPixels = metrics.heightPixels,
            density = metrics.density,
            densityDpi = metrics.densityDpi,
            scaledDensity = metrics.scaledDensity,
            xdpi = metrics.xdpi,
            ydpi = metrics.ydpi,
            widthDp = config.screenWidthDp.toFloat(),
            heightDp = config.screenHeightDp.toFloat(),
            smallestWidthDp = config.smallestScreenWidthDp,
            fontScale = config.fontScale,
            uiModeNight = nightMask == Configuration.UI_MODE_NIGHT_YES,
            uiPresetValue = uiPresetValue,
            uiPresetName = resolveUiPresetNameFromValue(uiPresetValue),
            androidNativeVariantValue = nativeVariantValue,
            androidNativeVariantName = resolveAndroidNativeVariantNameFromValue(nativeVariantValue),
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE.toLong(),
        )
    }

    override suspend fun readImportSession(uri: Uri): Result<SettingsShareImportSession> =
        withContext(Dispatchers.IO) {
            runSuspendCatching {
                val rawJson = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: error(localizedString(R.string.w16a_shr_err_read, "无法读取导入文件"))
                val profile = decodeProfile(rawJson)
                // 旧格式文件在导入边界归一化为新键 theme_selection_v1，
                // 预览与回写都基于归一化后的 profile（旧键仅用于旧文件导入兼容）。
                val normalizedProfile = normalizeThemeSelectionForImport(profile.sections)
                    .let { sections ->
                        if (sections == profile.sections) profile else profile.copy(sections = sections)
                    }
                val preview = resolveSettingsShareImportPreview(
                    profile = normalizedProfile,
                    definitions = SettingsManager.getShareableSettingsEntryDefinitions()
                )
                SettingsShareImportSession(
                    profile = normalizedProfile,
                    preview = preview,
                    rawJson = rawJson
                )
            }
        }

    suspend fun readLiquidGlassImportSession(uri: Uri): Result<SettingsShareImportSession> =
        withContext(Dispatchers.IO) {
            runSuspendCatching {
                val rawJson = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: error(localizedString(R.string.w16a_shr_err_read, "无法读取导入文件"))
                val profile = decodeProfile(rawJson)
                val definitions = SettingsManager.getLiquidGlassShareableSettingsEntryDefinitions()
                val allowedKeys = definitions.mapTo(linkedSetOf()) { it.storageKey }
                val filteredSections = filterSettingsShareSections(profile.sections, allowedKeys)
                if (flattenSettingsShareSections(filteredSections).isEmpty()) {
                    error(localizedString(R.string.w16a_shr_err_no_lg, "所选文件中没有可导入的液态玻璃设置"))
                }
                val filteredProfile = profile.copy(sections = filteredSections)
                SettingsShareImportSession(
                    profile = filteredProfile,
                    preview = resolveSettingsShareImportPreview(
                        profile = filteredProfile,
                        definitions = definitions,
                    ),
                    rawJson = rawJson,
                )
            }
        }

    suspend fun applyLiquidGlassImport(
        session: SettingsShareImportSession,
    ): Result<SettingsShareApplyResult> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val allowedKeys = SettingsManager.getLiquidGlassShareableSettingsEntryDefinitions()
                .mapTo(linkedSetOf()) { it.storageKey }
            val settings = flattenSettingsShareSections(session.profile.sections)
                .filterKeys(allowedKeys::contains)
            if (settings.isEmpty()) {
                error(localizedString(R.string.w16a_shr_err_no_lg_apply, "导入文件中没有可应用的液态玻璃设置"))
            }
            SettingsManager.applyShareableSettingsSnapshot(
                context = context,
                settings = settings,
            )
        }
    }

    /** In-memory twin of [readImportSession] used by device transfer (no Uri involved). */
    suspend fun buildTransferImportSession(rawJson: String): Result<SettingsShareImportSession> =
        withContext(Dispatchers.IO) {
            runSuspendCatching {
                val profile = decodeProfile(rawJson)
                val normalizedProfile = normalizeThemeSelectionForImport(profile.sections)
                    .let { sections ->
                        if (sections == profile.sections) profile else profile.copy(sections = sections)
                    }
                SettingsShareImportSession(
                    profile = normalizedProfile,
                    preview = resolveSettingsShareImportPreview(
                        profile = normalizedProfile,
                        definitions = SettingsManager.getShareableSettingsEntryDefinitions()
                    ),
                    rawJson = rawJson
                )
            }
        }

    override suspend fun applyImport(session: SettingsShareImportSession): Result<SettingsShareApplyResult> =
        withContext(Dispatchers.IO) {
            runSuspendCatching {
                val settings = flattenSettingsShareSections(session.profile.sections)
                SettingsManager.applyShareableSettingsSnapshot(
                    context = context,
                    settings = settings
                )
            }
        }

    override suspend fun listSavedProfiles(): Result<List<SavedSettingsProfile>> =
        withContext(Dispatchers.IO) {
            runSuspendCatching {
                savedProfilesDirectory.listFiles()
                    .orEmpty()
                    .filter { it.isFile && it.extension == "json" }
                    .mapNotNull { file ->
                        runCatching {
                            val profile = decodeProfile(file.readText(Charsets.UTF_8))
                            SavedSettingsProfile(
                                name = profile.profileName,
                                fileName = file.name,
                                exportedAtIso = profile.exportedAtIso,
                            )
                        }.getOrNull()
                    }
                    .sortedByDescending { it.exportedAtIso }
            }
        }

    private fun savedProfileFile(fileName: String): File {
        require(fileName.isNotBlank() && !fileName.contains('/') && !fileName.contains('\\')) {
            localizedString(R.string.w16a_shr_err_prof_inv, "无效的配置文件")
        }
        val file = File(savedProfilesDirectory, fileName)
        require(file.parentFile?.canonicalFile == savedProfilesDirectory.canonicalFile) {
            localizedString(R.string.w16a_shr_err_prof_inv, "无效的配置文件")
        }
        return file
    }

    override suspend fun saveCurrentProfile(
        name: String,
        overwriteFileName: String?,
    ): Result<SavedSettingsProfile> =
        withContext(Dispatchers.IO) {
            runSuspendCatching {
                val normalizedName = name.trim().take(80).ifBlank { error(localizedString(R.string.w16a_shr_err_prof_empty, "配置名不能为空")) }
                val artifact = createExportArtifact(
                    profileName = normalizedName,
                    includeDeviceDebug = false,
                )
                check(savedProfilesDirectory.isDirectory || savedProfilesDirectory.mkdirs()) {
                    localizedString(R.string.w16a_shr_err_write, "无法写入导出文件")
                }
                val fileName = overwriteFileName?.takeIf { it.isNotBlank() }
                    ?: "${sanitizeProfileFileName(normalizedName)}-${System.currentTimeMillis()}.json"
                val file = savedProfileFile(fileName)
                val atomicFile = android.util.AtomicFile(file)
                val output = atomicFile.startWrite()
                try {
                    output.write(artifact.json.toByteArray(Charsets.UTF_8))
                    atomicFile.finishWrite(output)
                } catch (error: Throwable) {
                    atomicFile.failWrite(output)
                    throw error
                }
                SavedSettingsProfile(
                    name = normalizedName,
                    fileName = fileName,
                    exportedAtIso = artifact.profile.exportedAtIso,
                )
            }
        }

    override suspend fun restoreSavedProfile(
        profile: SavedSettingsProfile,
    ): Result<SettingsShareApplyResult> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val file = savedProfileFile(profile.fileName)
            val saved = decodeProfile(file.readText(Charsets.UTF_8))
            val normalizedSections = normalizeThemeSelectionForImport(saved.sections)
            SettingsManager.applyShareableSettingsSnapshot(
                context = context,
                settings = flattenSettingsShareSections(normalizedSections),
            )
        }
    }

    override suspend fun deleteSavedProfile(
        profile: SavedSettingsProfile,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val file = savedProfileFile(profile.fileName)
            check(!file.exists() || file.delete()) {
                localizedString(R.string.w20_shr_err_del_file, "无法删除配置文件")
            }
        }
    }

    private fun decodeProfile(rawJson: String): SettingsShareProfile {
        return json.decodeFromString(SettingsShareProfile.serializer(), rawJson)
    }

    private fun sanitizeProfileFileName(name: String): String = name
        .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
        .trim('_')
        .ifBlank { "profile" }
}
