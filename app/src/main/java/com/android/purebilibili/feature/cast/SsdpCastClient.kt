package com.android.purebilibili.feature.cast

import com.android.purebilibili.core.lifecycle.BackgroundManager
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import com.android.purebilibili.plugin.sdk.CastSessionAction
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.io.IOException
import java.net.URI
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.coroutines.resumeWithException
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/**
 * 投屏状态轮询间隔：前台 1 秒保证进度条/播放态精度；后台降到 5 秒，
 * 避免挂着的投屏会话整夜每秒唤醒无线电。
 */
private const val FOREGROUND_CAST_POLL_INTERVAL_MS = 1_000L
private const val BACKGROUND_CAST_POLL_INTERVAL_MS = 5_000L

internal fun resolveCastPlaybackPollIntervalMs(isInBackground: Boolean): Long =
    if (isInBackground) BACKGROUND_CAST_POLL_INTERVAL_MS else FOREGROUND_CAST_POLL_INTERVAL_MS

/**
 * SSDP/DLNA caster.
 * 通过 SOAP 调 AVTransport。
 */
object SsdpCastClient {
    private const val TAG = "SsdpCastClient"
    private val soapContentType = "text/xml; charset=utf-8".toMediaType()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _playbackState = MutableStateFlow(CastPluginPlaybackState())
    val playbackState: StateFlow<CastPluginPlaybackState> = _playbackState.asStateFlow()

    private data class PlaybackSession(val id: String, val endpoint: AvTransportEndpoint)

    private val commandMutex = Mutex()
    private val sessionLock = Any()
    @Volatile
    private var activeSession: PlaybackSession? = null
    private var pollJob: Job? = null

    private val client by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            // Local device description endpoints are often slow or half-awake.
            .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .build()
            .also { com.android.purebilibili.core.network.NetworkModule.registerIdleConnectionPool(it.connectionPool) }
    }

    data class AvTransportEndpoint(
        val controlUrl: String,
        val serviceType: String
    )

    data class SsdpDeviceProfile(
        val friendlyName: String,
        val modelName: String?,
        val avTransportEndpoint: AvTransportEndpoint?
    )

    suspend fun cast(
        device: SsdpDiscovery.SsdpDevice,
        mediaUrl: String,
        title: String,
        creator: String,
        startPositionMs: Long = 0L,
        autoplay: Boolean = true,
        contentType: String = "video/mp4",
    ): Result<Unit> = executeCommand {
        val profile = fetchDeviceProfile(device.location)
        val endpoint = profile?.avTransportEndpoint
            ?: error(localizedString(R.string.w15_cast_no_avtransport, "设备不支持 AVTransport 控制"))
        val previousEndpoint = activeSession?.endpoint
        val metadata = buildDidlMetadata(mediaUrl, title, creator, contentType)

        sendSoapAction(
            endpoint = endpoint,
            action = "SetAVTransportURI",
            actionBody = buildSetUriActionBody(endpoint.serviceType, mediaUrl, metadata)
        )

        if (autoplay) {
            sendSoapAction(
                endpoint = endpoint,
                action = "Play",
                actionBody = buildPlayActionBody(endpoint.serviceType)
            )
        }

        if (startPositionMs > 0L) {
            runCatching {
                sendSoapAction(
                    endpoint = endpoint,
                    action = "Seek",
                    actionBody = buildSeekActionBody(endpoint.serviceType, startPositionMs)
                )
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Logger.w(TAG, "📺 [SSDP] Initial seek failed: ${error.message}")
            }
        }

        if (previousEndpoint != null && previousEndpoint != endpoint) {
            runCatching {
                sendSoapAction(
                    endpoint = previousEndpoint,
                    action = "Pause",
                    actionBody = buildPauseActionBody(previousEndpoint.serviceType),
                )
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Logger.w(TAG, "📺 [SSDP] Previous device pause failed: ${error.message}")
            }
        }

        currentCoroutineContext().ensureActive()
        attachSession(
            endpoint = endpoint,
            deviceLabel = profile.friendlyName.ifBlank { device.server },
            title = title,
            isPlaying = autoplay
        )
        Logger.i(TAG, "📺 [SSDP] Cast command sent to ${device.server.take(40)}")
    }

    suspend fun play(): Result<Unit> = control(CastSessionAction.PLAY)

    suspend fun pause(): Result<Unit> = control(CastSessionAction.PAUSE)

    suspend fun controlSession(sessionId: String, action: CastSessionAction): Result<Unit> =
        control(action, sessionId)

    private suspend fun control(action: CastSessionAction, sessionId: String? = null): Result<Unit> =
        executeCommand {
            val session = requireActiveSession(sessionId)
            val endpoint = session.endpoint
            val serviceType = endpoint.serviceType
            val (name, body) = when (action) {
                CastSessionAction.PLAY -> "Play" to buildPlayActionBody(serviceType)
                CastSessionAction.PAUSE -> "Pause" to buildPauseActionBody(serviceType)
                CastSessionAction.STOP -> "Stop" to """
                    <u:Stop xmlns:u="$serviceType"><InstanceID>0</InstanceID></u:Stop>
                """.trimIndent()
            }
            sendSoapAction(endpoint, name, body)
            if (action == CastSessionAction.STOP) {
                synchronized(sessionLock) {
                    if (activeSession === session) clearPlaybackSession()
                }
            } else {
                updatePlaybackState(session) { it.copy(isPlaying = action == CastSessionAction.PLAY, isBuffering = false) }
            }
        }

    suspend fun seek(positionMs: Long): Result<Unit> = executeCommand {
        val safePositionMs = positionMs.coerceAtLeast(0L)
        val session = requireActiveSession()
        val endpoint = session.endpoint
        sendSoapAction(
            endpoint = endpoint,
            action = "Seek",
            actionBody = buildSeekActionBody(endpoint.serviceType, safePositionMs)
        )
        updatePlaybackState(session) {
            it.copy(
                currentPositionMs = safePositionMs,
                bufferedPositionMs = maxOf(it.bufferedPositionMs, safePositionMs)
            )
        }
    }

    private suspend fun executeCommand(command: suspend () -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) {
            commandMutex.withLock {
                try {
                    command()
                    Result.success(Unit)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Result.failure(error)
                }
            }
        }

    fun clearPlaybackSession() = synchronized(sessionLock) {
        pollJob?.cancel()
        pollJob = null
        activeSession = null
        _playbackState.value = CastPluginPlaybackState()
    }

    suspend fun fetchDeviceProfile(
        device: SsdpDiscovery.SsdpDevice
    ): SsdpDeviceProfile? = withContext(Dispatchers.IO) {
        fetchDeviceProfile(device.location)
    }

    private fun fetchDeviceProfile(descriptionLocation: String): SsdpDeviceProfile? {
        return runCatching {
            val request = Request.Builder()
                .url(descriptionLocation)
                // Some TV firmwares reject empty / generic clients.
                .header("User-Agent", "BiliPai/1.0 UPnP/1.0 DLNADOC/1.50")
                .header("Accept", "text/xml, application/xml, */*")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Logger.w(TAG, "📺 [SSDP] Fetch device description failed: ${response.code}")
                    return null
                }
                val descriptionXml = response.body.string()
                val profile = parseDeviceProfile(descriptionXml, descriptionLocation)
                if (profile == null) {
                    Logger.w(TAG, "📺 [SSDP] Device description parse returned null")
                } else if (profile.avTransportEndpoint == null) {
                    Logger.w(
                        TAG,
                        "📺 [SSDP] Device has no AVTransport: name=${profile.friendlyName.take(40)}"
                    )
                }
                return profile
            }
        }.getOrElse { error ->
            Logger.w(TAG, "📺 [SSDP] Fetch device profile exception: ${error.message}")
            null
        }
    }

    internal fun parseAvTransportEndpoint(
        descriptionXml: String,
        descriptionLocation: String
    ): AvTransportEndpoint? = parseDeviceProfile(
        descriptionXml = descriptionXml,
        descriptionLocation = descriptionLocation
    )?.avTransportEndpoint

    internal fun parseDeviceProfile(
        descriptionXml: String,
        descriptionLocation: String
    ): SsdpDeviceProfile? {
        if (descriptionXml.isBlank()) return null
        return runCatching {
            val document = parseDocument(descriptionXml)
            val urlBase = document.firstTagText("URLBase").takeIf { it.isNotBlank() }
                ?.let { value -> runCatching { URI(descriptionLocation).resolve(value) }.getOrNull() }
                ?.takeIf { it.isAbsolute && (it.scheme.equals("http", true) || it.scheme.equals("https", true)) }
                ?.toString() ?: descriptionLocation
            val deviceNodes = document.getElementsByTagNameNS("*", "device")
            if (deviceNodes.length == 0) return null

            // Root devices often embed MediaRenderer; prefer the node that actually owns AVTransport.
            var selectedDevice: Element? = null
            var endpoint: AvTransportEndpoint? = null
            for (i in 0 until deviceNodes.length) {
                val device = deviceNodes.item(i) as? Element ?: continue
                val candidate = findDirectAvTransportEndpoint(device, urlBase) ?: continue
                val deviceType = device.getFirstChildContent("deviceType")
                val isRenderer = deviceType.contains("MediaRenderer", ignoreCase = true)
                if (endpoint == null || isRenderer) {
                    selectedDevice = device
                    endpoint = candidate
                    if (isRenderer) break
                }
            }

            val fallbackDevice = deviceNodes.item(0) as? Element
            val nameSource = selectedDevice ?: fallbackDevice ?: return null
            SsdpDeviceProfile(
                friendlyName = nameSource.getFirstChildContent("friendlyName"),
                modelName = nameSource.getFirstChildContent("modelName").ifBlank { null },
                avTransportEndpoint = endpoint
            )
        }.getOrElse { error ->
            Logger.w(TAG, "📺 [SSDP] Parse description failed: ${error.message}")
            null
        }
    }

    /**
     * Inspect this device node's own serviceList only (ignore nested embedded devices).
     */
    private fun findDirectAvTransportEndpoint(
        device: Element,
        descriptionLocation: String,
    ): AvTransportEndpoint? {
        val serviceList = device.directChildElement("serviceList") ?: return null
        var child = serviceList.firstChild
        while (child != null) {
            val service = child as? Element
            child = child.nextSibling
            if (service == null || !service.localOrTagName().equals("service", ignoreCase = true)) {
                continue
            }
            val serviceType = service.getFirstChildContent("serviceType")
            if (!serviceType.contains("AVTransport", ignoreCase = true)) continue
            val controlUrlRaw = service.getFirstChildContent("controlURL")
            if (controlUrlRaw.isBlank()) continue
            val resolvedControlUrl = runCatching {
                URI(descriptionLocation).resolve(normalizeDlnaControlUrl(controlUrlRaw)).toString()
            }.getOrNull() ?: continue
            return AvTransportEndpoint(
                controlUrl = resolvedControlUrl,
                serviceType = serviceType
            )
        }
        return null
    }

    internal fun normalizeDlnaControlUrl(controlUrl: String): String {
        val trimmed = controlUrl.trim()
        val hasHttpScheme = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        val isRelativePath = trimmed.startsWith("/") || trimmed.startsWith("./") || trimmed.startsWith("../")
        return if (!hasHttpScheme && !isRelativePath && trimmed.substringBefore('/').contains(':')) {
            "./$trimmed"
        } else {
            trimmed
        }
    }

    private fun Element.directChildElement(tagName: String): Element? {
        var child = firstChild
        while (child != null) {
            val element = child as? Element
            if (element != null && element.localOrTagName().equals(tagName, ignoreCase = true)) {
                return element
            }
            child = child.nextSibling
        }
        return null
    }

    private fun Element.localOrTagName(): String {
        val local = localName
        if (!local.isNullOrBlank()) return local
        return tagName.substringAfter(':')
    }

    internal fun buildSetUriActionBody(
        serviceType: String,
        mediaUrl: String,
        metadata: String
    ): String {
        val escapedMediaUrl = escapeXml(mediaUrl)
        val escapedMetadata = escapeXml(metadata)
        return """
            <u:SetAVTransportURI xmlns:u="$serviceType">
                <InstanceID>0</InstanceID>
                <CurrentURI>$escapedMediaUrl</CurrentURI>
                <CurrentURIMetaData>$escapedMetadata</CurrentURIMetaData>
            </u:SetAVTransportURI>
        """.trimIndent()
    }

    internal fun buildSeekActionBody(serviceType: String, positionMs: Long): String = """
        <u:Seek xmlns:u="$serviceType">
            <InstanceID>0</InstanceID>
            <Unit>REL_TIME</Unit>
            <Target>${formatDlnaTime(positionMs)}</Target>
        </u:Seek>
    """.trimIndent()

    internal fun parseDlnaTimeMs(value: String): Long {
        val parts = value.trim().split(":")
        if (parts.size != 3) return 0L
        val hours = parts[0].toLongOrNull() ?: return 0L
        val minutes = parts[1].toLongOrNull() ?: return 0L
        val seconds = parts[2].toDoubleOrNull() ?: return 0L
        if (hours < 0L || minutes !in 0L..59L || seconds < 0.0 || seconds >= 60.0) return 0L
        return ((hours * 60L + minutes) * 60_000L + (seconds * 1_000.0).toLong())
    }

    private fun buildPlayActionBody(serviceType: String): String = """
        <u:Play xmlns:u="$serviceType">
            <InstanceID>0</InstanceID>
            <Speed>1</Speed>
        </u:Play>
    """.trimIndent()

    private fun buildPauseActionBody(serviceType: String): String = """
        <u:Pause xmlns:u="$serviceType">
            <InstanceID>0</InstanceID>
        </u:Pause>
    """.trimIndent()

    private fun attachSession(
        endpoint: AvTransportEndpoint,
        deviceLabel: String,
        title: String,
        isPlaying: Boolean
    ) = synchronized(sessionLock) {
        pollJob?.cancel()
        val session = PlaybackSession(UUID.randomUUID().toString(), endpoint)
        activeSession = session
        _playbackState.value = CastPluginPlaybackState(
            isActive = true,
            deviceLabel = deviceLabel,
            title = title,
            isPlaying = isPlaying,
            canSeek = true,
            sessionId = session.id,
        )
        pollJob = scope.launch {
            while (isActive && activeSession === session) {
                refreshPlaybackState(session)
                // 投屏会话可能整夜挂着：后台时把每秒一次的 SOAP 轮询降到 5 秒，
                // 减少无线电唤醒；回前台立即恢复 1 秒精度。
                delay(resolveCastPlaybackPollIntervalMs(isInBackground = BackgroundManager.isInBackground))
            }
        }
    }

    private suspend fun refreshPlaybackState(session: PlaybackSession) {
        val endpoint = session.endpoint
        val transportState = runCatching {
            parseDocument(
                sendSoapAction(
                    endpoint = endpoint,
                    action = "GetTransportInfo",
                    actionBody = buildGetTransportInfoActionBody(endpoint.serviceType)
                )
            ).firstTagText("CurrentTransportState")
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
        currentCoroutineContext().ensureActive()
        val positionInfo = runCatching {
            val document = parseDocument(
                sendSoapAction(
                    endpoint = endpoint,
                    action = "GetPositionInfo",
                    actionBody = buildGetPositionInfoActionBody(endpoint.serviceType)
                )
            )
            PlaybackPosition(
                positionMs = parseDlnaTimeMs(document.firstTagText("RelTime")),
                durationMs = parseDlnaTimeMs(document.firstTagText("TrackDuration"))
            )
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()

        if (transportState == null && positionInfo == null) return
        val normalizedState = transportState.orEmpty().uppercase()
        updatePlaybackState(session) { current ->
            current.copy(
                isPlaying = normalizedState == "PLAYING" ||
                    (transportState == null && current.isPlaying),
                isBuffering = normalizedState == "TRANSITIONING",
                currentPositionMs = positionInfo?.positionMs ?: current.currentPositionMs,
                durationMs = positionInfo?.durationMs?.takeIf { it > 0L } ?: current.durationMs,
                bufferedPositionMs = positionInfo?.positionMs ?: current.bufferedPositionMs,
                canSeek = (positionInfo?.durationMs ?: current.durationMs) > 0L
            )
        }
    }

    private data class PlaybackPosition(
        val positionMs: Long,
        val durationMs: Long
    )

    private fun requireActiveSession(sessionId: String? = null): PlaybackSession =
        activeSession?.takeIf { sessionId == null || it.id == sessionId } ?: error(localizedString(R.string.w15_cast_session_ended, "投屏会话已结束或切换"))

    private inline fun updatePlaybackState(session: PlaybackSession, update: (CastPluginPlaybackState) -> CastPluginPlaybackState) {
        _playbackState.update { current -> if (current.sessionId == session.id) update(current) else current }
    }

    private fun buildGetTransportInfoActionBody(serviceType: String): String = """
        <u:GetTransportInfo xmlns:u="$serviceType">
            <InstanceID>0</InstanceID>
        </u:GetTransportInfo>
    """.trimIndent()

    private fun buildGetPositionInfoActionBody(serviceType: String): String = """
        <u:GetPositionInfo xmlns:u="$serviceType">
            <InstanceID>0</InstanceID>
        </u:GetPositionInfo>
    """.trimIndent()

    private fun formatDlnaTime(positionMs: Long): String {
        val totalSeconds = positionMs.coerceAtLeast(0L) / 1_000L
        return "%02d:%02d:%02d".format(
            totalSeconds / 3_600L,
            (totalSeconds / 60L) % 60L,
            totalSeconds % 60L
        )
    }

    internal fun buildDidlMetadata(url: String, title: String, creator: String, contentType: String): String {
        val escapedUrl = escapeXml(url)
        val escapedTitle = escapeXml(title.ifBlank { "BiliPai Video" })
        val escapedCreator = escapeXml(creator.ifBlank { "BiliPai" })
        val mimeType = contentType.substringBefore(';').trim()
            .takeIf { it.matches(Regex("[A-Za-z0-9.+_-]+/[A-Za-z0-9.+_-]+")) }
            ?: "video/mp4"
        return """
            <DIDL-Lite xmlns:dc="http://purl.org/dc/elements/1.1/"
                xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"
                xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/">
                <item id="1" parentID="0" restricted="1">
                    <dc:title>$escapedTitle</dc:title>
                    <upnp:class>object.item.videoItem</upnp:class>
                    <dc:creator>$escapedCreator</dc:creator>
                    <res protocolInfo="http-get:*:${escapeXml(mimeType)}:*">$escapedUrl</res>
                </item>
            </DIDL-Lite>
        """.trimIndent()
    }

    private fun parseDocument(xml: String): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // Android's XML implementations vary by release. Do not reject a
            // legitimate UPnP description because one optional feature is missing.
            runCatching {
                setFeature("http://xml.org/sax/features/external-general-entities", false)
            }
            runCatching {
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            }
            runCatching {
                setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            }
            runCatching { setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { isXIncludeAware = false }
            runCatching { isExpandEntityReferences = false }
        }
        return factory.newDocumentBuilder().apply {
            // Keep external resources disabled even when a feature flag is absent.
            setEntityResolver { _, _ -> InputSource(StringReader("")) }
        }.parse(InputSource(StringReader(xml)))
    }

    private fun Document.firstTagText(tagName: String): String {
        val namespaced = getElementsByTagNameNS("*", tagName)
        if (namespaced.length > 0) return namespaced.item(0)?.textContent?.trim().orEmpty()
        val plain = getElementsByTagName(tagName)
        return if (plain.length > 0) plain.item(0)?.textContent?.trim().orEmpty() else ""
    }

    private suspend fun sendSoapAction(
        endpoint: AvTransportEndpoint,
        action: String,
        actionBody: String
    ): String {
        val envelope = """
            <?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                <s:Body>
                    $actionBody
                </s:Body>
            </s:Envelope>
        """.trimIndent()

        val request = Request.Builder()
            .url(endpoint.controlUrl)
            .header("SOAPACTION", "\"${endpoint.serviceType}#$action\"")
            .post(envelope.toRequestBody(soapContentType))
            .build()

        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use {
                            val payload = it.body.string()
                            check(it.isSuccessful) { "SOAP $action failed (${it.code}): ${payload.take(180)}" }
                            payload
                        }
                    }
                    continuation.resumeWith(result)
                }
            })
        }
    }

    private fun escapeXml(value: String): String = buildString(value.length + 16) {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun Element.getFirstChildContent(tagName: String): String {
        val nodes = getElementsByTagNameNS("*", tagName)
        if (nodes.length == 0) return ""
        return nodes.item(0)?.textContent?.trim().orEmpty()
    }
}
