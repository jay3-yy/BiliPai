@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.appfunctions

import android.app.appfunctions.AppFunctionException
import android.app.appfunctions.AppFunctionService
import android.app.appfunctions.ExecuteAppFunctionRequest
import android.app.appfunctions.ExecuteAppFunctionResponse
import android.app.appsearch.GenericDocument
import android.content.ComponentName
import android.content.Intent
import android.content.pm.SigningInfo
import android.os.Build
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.android.purebilibili.EXTRA_PENDING_NAVIGATION_ROUTE
import com.android.purebilibili.MainActivity
import com.android.purebilibili.R
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.data.repository.BangumiRepository
import com.android.purebilibili.data.repository.WatchLaterRepository
import com.android.purebilibili.feature.audio.player.AudioMediaLibrary
import com.android.purebilibili.feature.audio.player.BackgroundAudioService
import com.android.purebilibili.feature.audio.player.SystemMediaPreferences
import com.android.purebilibili.feature.audio.player.awaitBackgroundAudio
import com.android.purebilibili.navigation.ScreenRoutes
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Android 16/17 原生 AppFunctions 系统级入口服务。
 * 保留 4 个既有 ID 的原意且完全独立于模型配置与 AI 插件开关：
 * 负责调用方核验、账号恢复等待、隐私锁执行前/回传前双重复核、超时与用户取消分流及单次回调保证。
 */
@RequiresApi(Build.VERSION_CODES.BAKLAVA)
class BiliPaiAppFunctionService : AppFunctionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onExecuteFunction(
        request: ExecuteAppFunctionRequest,
        callingPackage: String,
        callingPackageSigningInfo: SigningInfo,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<ExecuteAppFunctionResponse, AppFunctionException>,
    ) {
        val dispatcher = SingleShotAppFunctionDispatcher<GenericDocument, AppFunctionException>(
            onResult = { doc -> callback.onResult(ExecuteAppFunctionResponse(doc)) },
            onError = { err -> callback.onError(err) },
        )

        if (!validateAppFunctionCallerPackage(callingPackage)) {
            dispatcher.deliverError(
                AppFunctionException(
                    AppFunctionException.ERROR_DENIED,
                    localizedString(R.string.w15_af_privacy_denied, "拒绝来源不明的系统调用"),
                )
            )
            return
        }

        val queryParam = request.parameters.getPropertyString("query")
        val parsed = parseBiliPaiAppFunctionRequest(
            functionId = request.functionIdentifier,
            queryParam = queryParam,
        )
        val action = when (parsed) {
            is AppFunctionParseResult.Valid -> parsed.action
            is AppFunctionParseResult.UnknownFunction -> {
                dispatcher.deliverError(
                    AppFunctionException(
                        AppFunctionException.ERROR_FUNCTION_NOT_FOUND,
                        localizedString(R.string.w15_af_unsupported_fmt, "不支持的功能：${parsed.functionId}", parsed.functionId),
                    )
                )
                return
            }
            is AppFunctionParseResult.InvalidArgument -> {
                dispatcher.deliverError(
                    AppFunctionException(AppFunctionException.ERROR_INVALID_ARGUMENT, parsed.reason)
                )
                return
            }
        }

        val callerCanceled = AtomicBoolean(cancellationSignal.isCanceled)
        if (callerCanceled.get()) {
            dispatcher.deliverError(
                AppFunctionException(
                    AppFunctionException.ERROR_CANCELLED,
                    localizedString(R.string.w15_af_cancelled, "操作已取消"),
                )
            )
            return
        }

        val job = serviceScope.launch(start = CoroutineStart.LAZY) {
            try {
                val (doc, deliveryGate) = withTimeout(10_000L) {
                    if (action.requiresPrivacyCheck) TokenManager.sessionRestored.first { it }
                    val owner = TokenManager.accountIdentity.value
                    val executionContext = currentCoroutineContext()
                    fun checkOwner() {
                        executionContext.ensureActive()
                        if (cancellationSignal.isCanceled) throw CancellationException()
                        if (action.requiresPrivacyCheck && TokenManager.accountIdentity.value != owner) {
                            throw SecurityException("账号已变更，请重新发起请求")
                        }
                    }
                    checkOwner()
                    val result = executeAction(request.functionIdentifier, action, ::checkOwner)
                    val isProtected = action.requiresPrivacyCheck &&
                        SystemMediaPreferences.libraryProtected(applicationContext)
                    result to evaluateAppFunctionDeliveryGate(
                        callerCanceled = callerCanceled.get() || cancellationSignal.isCanceled,
                        requiresPrivacyCheck = action.requiresPrivacyCheck,
                        privacyProtectedNow = isProtected,
                        sameAccountSession = TokenManager.accountIdentity.value == owner,
                    )
                }
                when (deliveryGate) {
                    AppFunctionDeliveryGate.DELIVER -> dispatcher.deliverResult(doc)
                    AppFunctionDeliveryGate.CANCELLED -> dispatcher.deliverError(
                        AppFunctionException(
                            AppFunctionException.ERROR_CANCELLED,
                            localizedString(R.string.w15_af_cancelled, "操作已取消"),
                        )
                    )
                    AppFunctionDeliveryGate.PRIVACY_DENIED -> dispatcher.deliverError(
                        AppFunctionException(
                            AppFunctionException.ERROR_DENIED,
                            localizedString(R.string.w15_af_privacy_denied, "隐私保护已开启"),
                        )
                    )
                }
            } catch (timeout: TimeoutCancellationException) {
                dispatcher.deliverError(
                    AppFunctionException(
                        AppFunctionException.ERROR_APP_UNKNOWN_ERROR,
                        "执行 BiliPai 能力超时，请稍后重试",
                    )
                )
            } catch (cancelled: CancellationException) {
                dispatcher.deliverError(
                    AppFunctionException(
                        AppFunctionException.ERROR_CANCELLED,
                        localizedString(R.string.w15_af_cancelled, "操作已取消"),
                    )
                )
                throw cancelled
            } catch (error: Exception) {
                val kind = classifyAppFunctionFailure(
                    error = error,
                    callerCanceled = callerCanceled.get() || cancellationSignal.isCanceled,
                )
                val (code, message) = when (kind) {
                    AppFunctionFailureKind.CANCELLED_BY_CALLER ->
                        AppFunctionException.ERROR_CANCELLED to localizedString(R.string.w15_af_cancelled, "操作已取消")
                    AppFunctionFailureKind.TIMED_OUT ->
                        AppFunctionException.ERROR_APP_UNKNOWN_ERROR to "执行 BiliPai 能力超时，请稍后重试"
                    AppFunctionFailureKind.PRIVACY_DENIED ->
                        AppFunctionException.ERROR_DENIED to (error.message ?: localizedString(R.string.w15_af_privacy_denied, "隐私保护已开启"))
                    AppFunctionFailureKind.UNKNOWN_ERROR ->
                        AppFunctionException.ERROR_APP_UNKNOWN_ERROR to (error.message ?: localizedString(R.string.w15_af_exec_err, "执行 BiliPai 能力失败"))
                }
                dispatcher.deliverError(AppFunctionException(code, message))
            }
        }

        job.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                dispatcher.deliverError(AppFunctionException(
                    AppFunctionException.ERROR_CANCELLED,
                    localizedString(R.string.w15_af_cancelled, "操作已取消"),
                ))
            }
        }
        cancellationSignal.setOnCancelListener {
            callerCanceled.set(true)
            job.cancel()
        }
        job.start()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun executeAction(
        functionId: String,
        action: BiliPaiAppFunctionAction,
        checkOwner: () -> Unit,
    ): GenericDocument {
        val appContext = applicationContext
        return when (action) {
            is BiliPaiAppFunctionAction.SearchContent -> {
                launchRoute(ScreenRoutes.Search.createRoute(action.query))
                buildResultDocument(
                    functionId = functionId,
                    summary = localizedString(R.string.w15_af_opened_search_fmt, "已在 BiliPai 打开搜索：${action.query}", action.query),
                    extraProperties = mapOf("pageOpened" to "true"),
                )
            }
            BiliPaiAppFunctionAction.OpenWatchLater -> {
                if (SystemMediaPreferences.libraryProtected(appContext)) {
                    throw SecurityException(localizedString(R.string.w15_af_wl_privacy, "已开启隐私验证，请在应用内查看稍后再看"))
                }
                checkOwner()
                launchRoute(ScreenRoutes.WatchLater.route)
                val isLoggedIn = !TokenManager.sessDataCache.isNullOrEmpty()
                val previewResult = if (isLoggedIn) {
                    WatchLaterRepository.getPage(1, 0, "", false).map { page ->
                        page.items.take(5).map { it.title }
                    }
                } else {
                    null
                }
                val outcome = buildWatchLaterFunctionOutcome(
                    isLoggedIn = isLoggedIn,
                    previewResult = previewResult,
                )
                buildResultDocument(
                    functionId = functionId,
                    summary = outcome.summary,
                    items = outcome.items,
                    extraProperties = mapOf(
                        "pageOpened" to outcome.pageOpened.toString(),
                        "previewStatus" to outcome.previewStatus,
                    ),
                )
            }
            BiliPaiAppFunctionAction.ResumeBackgroundAudio -> {
                if (SystemMediaPreferences.libraryProtected(appContext)) {
                    throw SecurityException(localizedString(R.string.w15_af_audio_privacy, "已开启隐私验证，暂停外部唤起听视频续播"))
                }
                val saved = AudioMediaLibrary(appContext).saved()?.current
                    ?: error(localizedString(R.string.w15_af_no_audio_queue, "暂无可续播的听视频队列"))
                val controllerFuture = MediaController.Builder(
                    appContext,
                    SessionToken(appContext, ComponentName(appContext, BackgroundAudioService::class.java)),
                ).buildAsync()
                var controller: MediaController? = null
                var isPlayingNow = false
                try {
                    controller = controllerFuture.awaitBackgroundAudio()
                    if (SystemMediaPreferences.libraryProtected(appContext)) {
                        throw SecurityException(localizedString(R.string.w15_af_audio_privacy, "已开启隐私验证，暂停外部唤起听视频续播"))
                    }
                    checkOwner()
                    controller.play()
                    isPlayingNow = controller.isPlaying
                } finally {
                    controller?.release()
                    MediaController.releaseFuture(controllerFuture)
                }
                val outcome = buildResumeAudioFunctionOutcome(
                    title = saved.title,
                    isPlayingNow = isPlayingNow,
                )
                buildResultDocument(
                    functionId = functionId,
                    summary = outcome.summary,
                    items = listOf(outcome.title),
                    extraProperties = mapOf("playbackState" to outcome.playbackState),
                )
            }
            BiliPaiAppFunctionAction.QueryTodayBangumi -> {
                val days = BangumiRepository.getTimeline(type = 1, before = 0, after = 1).getOrThrow()
                val items = formatTodayBangumiSummaryItems(days, maxItems = 8)
                buildResultDocument(
                    functionId = functionId,
                    summary = if (items.isEmpty()) localizedString(R.string.w15_wgt_no_anime_today, "今日暂无番剧更新") else localizedString(R.string.w15_af_bangumi_updates_fmt, "今日共有 ${items.size} 部番剧更新", items.size),
                    items = items,
                    extraProperties = mapOf("dataScope" to "public"),
                )
            }
        }
    }

    private fun launchRoute(route: String) {
        val intent = Intent(applicationContext, MainActivity::class.java)
            .putExtra(EXTRA_PENDING_NAVIGATION_ROUTE, route)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        applicationContext.startActivity(intent)
    }

    private class ResultDocumentBuilder(
        namespace: String,
        id: String,
        schemaType: String,
    ) : GenericDocument.Builder<ResultDocumentBuilder>(namespace, id, schemaType)

    private fun buildResultDocument(
        functionId: String,
        summary: String,
        items: List<String> = emptyList(),
        extraProperties: Map<String, String> = emptyMap(),
    ): GenericDocument {
        return ResultDocumentBuilder("bilipai", functionId, "BiliPaiFunctionResult")
            .setPropertyString("status", "ok")
            .setPropertyString("summary", summary)
            .apply {
                if (items.isNotEmpty()) {
                    setPropertyString("items", *items.toTypedArray())
                }
                for ((key, value) in extraProperties) {
                    setPropertyString(key, value)
                }
            }
            .build()
    }
}
