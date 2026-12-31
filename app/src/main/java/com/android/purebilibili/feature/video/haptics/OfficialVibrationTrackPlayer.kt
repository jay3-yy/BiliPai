package com.android.purebilibili.feature.video.haptics

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.android.purebilibili.core.lifecycle.BackgroundManager
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

private const val TAG = "OfficialVibration"
private const val SYNC_POLL_INTERVAL_MS = 28L
private const val IDLE_POLL_INTERVAL_MS = 180L
private const val TRANSIENT_DURATION_MS = 18L

/**
 * Fetches, caches for the active video session, and plays official Bilibili
 * `.ahap` / RichTap `.he` vibration timelines synchronized to player position.
 */
class OfficialVibrationTrackPlayer(
    private val context: Context,
    private val scope: CoroutineScope,
    private val positionProvider: () -> Long?,
    private val isPlayingProvider: () -> Boolean,
) {
    private data class HardwareCapabilities(
        val vibrator: Vibrator,
        val hasAmplitudeControl: Boolean,
        val supportedPrimitives: Set<Int>,
        val envelopeCapabilities: OfficialVibrationEnvelopeCapabilities?,
    )

    @Volatile
    private var cachedCapabilities: HardwareCapabilities? = null
    @Volatile
    private var capabilitiesResolved: Boolean = false

    private var activeVideoKey: String? = null
    private var loadedUrl: String? = null
    private var notifiedVideoKey: String? = null
    private var loadJob: Job? = null
    private var syncJob: Job? = null
    private var cursor: OfficialVibrationTimelineCursor? = null
    private var hapticEnabled: Boolean = true
    private var officialTrackEnabled: Boolean = true
    private var preferenceJob: Job? = null

    init {
        preferenceJob = scope.launch {
            combine(
                SettingsManager.getHapticFeedbackEnabled(context),
                SettingsManager.getOfficialVibrationTrackEnabled(context),
            ) { masterEnabled, trackEnabled ->
                masterEnabled to trackEnabled
            }.collect { (masterEnabled, trackEnabled) ->
                hapticEnabled = masterEnabled
                officialTrackEnabled = trackEnabled
                if (!masterEnabled || !trackEnabled) {
                    cancelHardwareVibration()
                }
            }
        }
    }

    /**
     * Requests loading the official vibration track for the given video.
     * Deduplicates repeated calls for the same `(bvid, cid, url)`.
     */
    fun load(bvid: String, cid: Long, rawUrl: String?) {
        val url = normalizeVibrationUrl(rawUrl) ?: return
        if (bvid.isBlank() || cid <= 0L) return

        val videoKey = "$bvid:$cid"
        if (activeVideoKey == videoKey && loadedUrl == url) return

        cancelPlayback()
        activeVideoKey = videoKey
        loadedUrl = url

        loadJob = scope.launch {
            val capabilities = getOrResolveCapabilities() ?: return@launch
            val (masterEnabled, trackEnabled) = runCatching {
                SettingsManager.getHapticFeedbackEnabled(context).first() to
                    SettingsManager.getOfficialVibrationTrackEnabled(context).first()
            }.getOrDefault(hapticEnabled to officialTrackEnabled)
            hapticEnabled = masterEnabled
            officialTrackEnabled = trackEnabled
            if (!masterEnabled || !trackEnabled) return@launch

            val rawJson = fetchVibrationTrackJson(url) ?: return@launch
            val events = withContext(Dispatchers.Default) {
                parseOfficialVibrationTimeline(rawJson)
            }
            if (activeVideoKey != videoKey || loadedUrl != url) return@launch
            if (events.isEmpty()) {
                Logger.d(TAG, "No playable vibration events parsed for $videoKey")
                return@launch
            }
            Logger.d(TAG, "Loaded ${events.size} official vibration events for $videoKey")
            cursor = OfficialVibrationTimelineCursor(events)
            startSyncLoop(videoKey, capabilities)
        }
    }

    private suspend fun getOrResolveCapabilities(): HardwareCapabilities? {
        if (capabilitiesResolved) return cachedCapabilities
        return withContext(Dispatchers.IO) {
            if (!capabilitiesResolved) {
                cachedCapabilities = resolveHardwareCapabilities(context)
                capabilitiesResolved = true
            }
            cachedCapabilities
        }
    }

    /** Clears state for a video switch or player release. */
    fun clear() {
        activeVideoKey = null
        loadedUrl = null
        notifiedVideoKey = null
        cancelPlayback()
    }

    fun release() {
        clear()
        preferenceJob?.cancel()
        preferenceJob = null
    }

    private fun cancelPlayback() {
        loadJob?.cancel()
        loadJob = null
        syncJob?.cancel()
        syncJob = null
        cursor = null
        cancelHardwareVibration()
    }

    private fun startSyncLoop(videoKey: String, capabilities: HardwareCapabilities) {
        syncJob?.cancel()
        syncJob = scope.launch {
            var wasPlaying = false
            while (isActive && activeVideoKey == videoKey) {
                val activeCursor = cursor ?: break
                val inBackground = BackgroundManager.isInBackground
                val playing = !inBackground && hapticEnabled && officialTrackEnabled && isPlayingProvider()
                if (!playing) {
                    if (wasPlaying) {
                        wasPlaying = false
                        cancelHardwareVibration()
                    }
                    delay(IDLE_POLL_INTERVAL_MS)
                    continue
                }
                wasPlaying = true
                if (notifiedVideoKey != videoKey) {
                    notifiedVideoKey = videoKey
                    val message = if (capabilities.envelopeCapabilities != null) {
                        "已启用官方振动轨（逐点包络）"
                    } else {
                        "已启用官方振动轨"
                    }
                    AppStatusPillBus.showOrToast(context, message)
                }
                val positionMs = positionProvider()
                if (positionMs != null) {
                    when (val step = activeCursor.step(positionMs = positionMs, isPlaying = true)) {
                        is OfficialVibrationCursorStep.Trigger -> playEvent(step.event, capabilities)
                        OfficialVibrationCursorStep.Seeked -> cancelHardwareVibration()
                        OfficialVibrationCursorStep.Idle -> Unit
                    }
                }
                delay(SYNC_POLL_INTERVAL_MS)
            }
        }
    }

    private fun playEvent(event: OfficialVibrationEvent, capabilities: HardwareCapabilities) {
        val deviceVibrator = capabilities.vibrator
        val effect = buildMediaVibrationEffect(
            event = event,
            hasAmplitudeControl = capabilities.hasAmplitudeControl,
            supportedPrimitives = capabilities.supportedPrimitives,
            envelopeCapabilities = capabilities.envelopeCapabilities,
        ) ?: return

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_MEDIA)
                    .build()
                deviceVibrator.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                deviceVibrator.vibrate(effect, audioAttrs)
            }
        }
    }

    private fun cancelHardwareVibration() {
        runCatching { cachedCapabilities?.vibrator?.cancel() }
    }

    private fun resolveHardwareCapabilities(appContext: Context): HardwareCapabilities? {
        val deviceVibrator = resolveVibrator(appContext)?.takeIf { it.hasVibrator() } ?: return null
        val supportedPrimitives = resolveSupportedPrimitives(deviceVibrator)
        val envelopeCapabilities = resolveEnvelopeCapabilities(deviceVibrator)
        val hasAmplitudeControl = runCatching { deviceVibrator.hasAmplitudeControl() }.getOrDefault(false)
        return HardwareCapabilities(
            vibrator = deviceVibrator,
            hasAmplitudeControl = hasAmplitudeControl,
            supportedPrimitives = supportedPrimitives,
            envelopeCapabilities = envelopeCapabilities,
        )
    }
}

private fun resolveSupportedPrimitives(vibrator: Vibrator): Set<Int> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptySet()
    val candidates = buildList {
        add(VibrationEffect.Composition.PRIMITIVE_CLICK)
        add(VibrationEffect.Composition.PRIMITIVE_TICK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
            add(VibrationEffect.Composition.PRIMITIVE_THUD)
        }
    }
    val flags = runCatching { vibrator.arePrimitivesSupported(*candidates.toIntArray()) }.getOrNull()
        ?: return emptySet()
    return buildSet {
        candidates.forEachIndexed { index, primitive ->
            if (index < flags.size && flags[index]) add(primitive)
        }
    }
}

private fun resolveEnvelopeCapabilities(vibrator: Vibrator?): OfficialVibrationEnvelopeCapabilities? {
    if (vibrator == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return null
    if (!runCatching { vibrator.areEnvelopeEffectsSupported() }.getOrDefault(false)) return null
    val info = runCatching { vibrator.envelopeEffectInfo }.getOrNull() ?: return null
    return OfficialVibrationEnvelopeCapabilities(
        maxSize = info.maxSize,
        minControlPointDurationMillis = info.minControlPointDurationMillis,
        maxControlPointDurationMillis = info.maxControlPointDurationMillis,
        maxDurationMillis = info.maxDurationMillis,
    ).takeIf { it.isValid }
}

private fun buildMediaVibrationEffect(
    event: OfficialVibrationEvent,
    hasAmplitudeControl: Boolean,
    supportedPrimitives: Set<Int>,
    envelopeCapabilities: OfficialVibrationEnvelopeCapabilities?,
): VibrationEffect? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && envelopeCapabilities != null) {
        val spec = buildOfficialVibrationEnvelopeSpec(event, envelopeCapabilities)
        if (spec != null && spec.points.isNotEmpty()) {
            val built = runCatching {
                val builder = VibrationEffect.BasicEnvelopeBuilder()
                    .setInitialSharpness(spec.initialSharpness)
                spec.points.forEach { point ->
                    builder.addControlPoint(point.intensity, point.sharpness, point.durationMs)
                }
                builder.build()
            }.getOrNull()
            if (built != null) return built
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !event.isContinuous) {
        val primitiveStep = resolveOfficialVibrationTransientPrimitive(event, supportedPrimitives)
        if (primitiveStep != null) {
            val composed = runCatching {
                VibrationEffect.startComposition()
                    .addPrimitive(primitiveStep.primitiveId, primitiveStep.scale)
                    .compose()
            }.getOrNull()
            if (composed != null) return composed
        }
    }
    if (hasAmplitudeControl && event.isContinuous) {
        val waveformSpec = buildOfficialVibrationWaveformSpec(event)
        if (waveformSpec != null) {
            val waveform = runCatching {
                VibrationEffect.createWaveform(waveformSpec.timings, waveformSpec.amplitudes, -1)
            }.getOrNull()
            if (waveform != null) return waveform
        }
    }
    val durationMs = if (event.isContinuous) event.durationMs.coerceIn(20L, 5000L) else TRANSIENT_DURATION_MS
    val amplitude = if (hasAmplitudeControl) {
        (event.intensity.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(1, 255)
    } else {
        VibrationEffect.DEFAULT_AMPLITUDE
    }
    return runCatching { VibrationEffect.createOneShot(durationMs, amplitude) }.getOrNull()
}

private fun resolveVibrator(context: Context): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}

private fun normalizeVibrationUrl(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val resolved = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
    return resolved.takeIf { it.startsWith("https://") || it.startsWith("http://") }
}

private suspend fun fetchVibrationTrackJson(url: String): String? = withContext(Dispatchers.IO) {
    try {
        val request = Request.Builder().url(url).get().build()
        NetworkModule.okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body ?: return@use null
            val declaredLength = body.contentLength()
            if (declaredLength > MAX_OFFICIAL_VIBRATION_TRACK_BYTES) {
                Logger.w(TAG, "Official vibration track too large: $declaredLength bytes")
                return@use null
            }
            val initialCapacity = declaredLength
                .takeIf { it in 1..MAX_OFFICIAL_VIBRATION_TRACK_BYTES }
                ?.toInt()
                ?: (16 * 1024)
            val output = ByteArrayOutputStream(initialCapacity)
            val buffer = ByteArray(8 * 1024)
            body.byteStream().use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (output.size() + read > MAX_OFFICIAL_VIBRATION_TRACK_BYTES) {
                        Logger.w(TAG, "Official vibration track exceeded size cap")
                        return@use null
                    }
                    output.write(buffer, 0, read)
                }
            }
            output.toString(Charsets.UTF_8.name()).takeIf { it.isNotBlank() }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Logger.w(TAG, "Failed to fetch official vibration track: ${e.message}")
        null
    }
}
