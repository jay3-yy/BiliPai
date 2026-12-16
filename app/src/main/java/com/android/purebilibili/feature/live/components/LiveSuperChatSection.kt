package com.android.purebilibili.feature.live.components

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.adaptive.onSecondaryClick
import com.android.purebilibili.feature.live.encodeLiveDanmakuInfo
import com.android.purebilibili.feature.live.resolveLiveMessageMedal
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.core.ui.common.AppSelectedTextAction
import com.android.purebilibili.core.ui.common.AppSelectionContainer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.feature.live.LiveDanmakuItem
import com.android.purebilibili.feature.live.formatLiveSuperChatCountdown
import com.android.purebilibili.feature.live.rememberLiveChromePalette
import com.android.purebilibili.feature.live.resolveLiveSuperChatColor
import com.android.purebilibili.feature.live.remainingLiveSuperChatSeconds
import kotlinx.coroutines.delay
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

internal val LocalLiveSuperChatSelectionActions =
    staticCompositionLocalOf<(String) -> List<AppSelectedTextAction>> { { emptyList() } }

@Composable
fun LiveSuperChatSection(
    items: List<LiveDanmakuItem>,
    active: Boolean = true,
    persistent: Boolean = false,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    modifier: Modifier = Modifier,
    remainingSeconds: (LiveDanmakuItem, Long) -> Int,
    onUserClick: (Long) -> Unit = {},
    onReport: (LiveDanmakuItem) -> Unit = {},
    onCountdownPauseChange: (LiveDanmakuItem, Boolean) -> Unit = { _, _ -> },
) {
    val palette = rememberLiveChromePalette()
    val clock = rememberLiveSuperChatClock(!persistent && items.isNotEmpty() && active)
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(
            items = items,
            key = { "${it.superChatId}_${it.uid}_${it.text}_${it.superChatPrice}" },
            contentType = { "super_chat" },
        ) { item ->
            LiveSuperChatCard(
                item = item,
                persistent = persistent,
                countdownClock = clock,
                onCountdownPauseChange = { paused -> onCountdownPauseChange(item, paused) },
                remainingSeconds = remainingSeconds,
                onExpired = {},
                onUserClick = { onUserClick(item.uid) },
                onReport = { onReport(item) },
            )
        }
        if (items.isEmpty()) {
            item(key = "empty", contentType = "super_chat_empty") {
                AppText(
                    text = stringResource(R.string.w12_live_sc_empty),
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = AppSpacingTokens.Large),
                )
            }
        }
    }
}

@Composable
internal fun LiveSuperChatCard(
    item: LiveDanmakuItem,
    onExpired: () -> Unit,
    onUserClick: () -> Unit,
    onReport: () -> Unit,
    persistent: Boolean = false,
    onMenuVisibilityChange: (Boolean) -> Unit = {},
    onCountdownPauseChange: (Boolean) -> Unit = {},
    interactive: Boolean = true,
    countdownClock: LongState? = null,
    remainingSeconds: (LiveDanmakuItem, Long) -> Int = { message, now ->
        remainingLiveSuperChatSeconds(message.superChatEndTime, now)
    },
    onMenuWindowChanged: ((WindowInfo, Boolean) -> Unit)? = null,
) {
    val palette = rememberLiveChromePalette()
    val scope = androidx.compose.runtime.key(item.superChatId) { rememberCoroutineScope() }
    val graphicsContext = LocalGraphicsContext.current
    var cardLayer by remember(item.superChatId, graphicsContext) { mutableStateOf<GraphicsLayer?>(null) }
    var captureRequest by remember(item.superChatId) {
        mutableStateOf<kotlinx.coroutines.CompletableDeferred<GraphicsLayer>?>(null)
    }
    val saving = captureRequest != null
    val context = LocalContext.current
    var menuExpanded by remember(item.superChatId) { mutableStateOf(false) }
    val needsCaptureLayer = saving
    androidx.compose.runtime.DisposableEffect(needsCaptureLayer, item.superChatId, graphicsContext) {
        if (needsCaptureLayer) {
            val layer = graphicsContext.createGraphicsLayer()
            cardLayer = layer
            onDispose {
                if (cardLayer === layer) cardLayer = null
                if (!layer.isReleased) {
                    if (layer.size.width > 1 || layer.size.height > 1) {
                        layer.record(
                            density = androidx.compose.ui.unit.Density(1f),
                            layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
                            size = androidx.compose.ui.unit.IntSize(1, 1),
                        ) {}
                    }
                    graphicsContext.releaseGraphicsLayer(layer)
                }
            }
        } else {
            onDispose {}
        }
    }
    var previewFiles by remember(item.superChatId) { mutableStateOf<List<java.io.File>>(emptyList()) }
    if (previewFiles.isNotEmpty()) {
        com.android.purebilibili.feature.share.ShareImagePreviewSheet(
            document = com.android.purebilibili.feature.share.ShareImageDocument(
                key = "sc:${item.superChatId}", title = stringResource(R.string.w12_live_super_chat), url = "", blocks = emptyList(),
            ),
            capturedFiles = previewFiles,
            onDismiss = { previewFiles = emptyList() },
        )
    }

    val latestOnMenuVisibilityChange by rememberUpdatedState(onMenuVisibilityChange)
    androidx.compose.runtime.DisposableEffect(item.superChatId, menuExpanded) {
        latestOnMenuVisibilityChange(menuExpanded)
        onDispose { if (menuExpanded) latestOnMenuVisibilityChange(false) }
    }
    androidx.compose.runtime.DisposableEffect(item.superChatId, menuExpanded || saving || previewFiles.isNotEmpty(), persistent) {
        val holdsCountdown = (menuExpanded || saving || previewFiles.isNotEmpty()) && !persistent
        val notifyPause = onCountdownPauseChange
        if (holdsCountdown) notifyPause(true)
        onDispose { if (holdsCountdown) notifyPause(false) }
    }
    val paused = menuExpanded || saving || previewFiles.isNotEmpty()
    Box {
      val bottom = resolveLiveSuperChatColor(item.superChatBackgroundColor)
      val header = if (item.superChatHeaderColor != 0) Color(item.superChatHeaderColor) else Color.White
      val messageColor = if (item.superChatMessageColor != 0) Color(item.superChatMessageColor) else Color.White
      val nameColor = if (item.superChatNameColor != 0) Color(item.superChatNameColor) else Color.Black
      AppSurface(
          shape = RoundedCornerShape(8.dp),
          color = bottom,
          border = BorderStroke(1.dp, bottom),
          modifier = Modifier.fillMaxWidth().drawWithContent {
              val captured = captureRequest
              val activeLayer = cardLayer
              if (captured != null && activeLayer != null && !activeLayer.isReleased && !captured.isCompleted) {
                  activeLayer.record { this@drawWithContent.drawContent() }
                  drawLayer(activeLayer)
                  captured.complete(activeLayer)
              } else {
                  drawContent()
              }
          },
      ) {
          Column {
              Box(Modifier.fillMaxWidth().background(header)) {
              if (item.superChatHeaderImage.isNotBlank()) PageAwareAsyncImage(
                  model = item.superChatHeaderImage, contentDescription = null,
                  modifier = Modifier.matchParentSize(), alignment = Alignment.TopEnd, contentScale = ContentScale.Inside,
              )
              Row(
                  modifier = Modifier.fillMaxWidth()
                      .then(if (interactive) {
                          Modifier.onSecondaryClick { menuExpanded = true }
                              .clickable(onClickLabel = stringResource(R.string.w12_live_sc_actions_cd)) { menuExpanded = true }
                      } else Modifier)
                      .padding(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                  Box(Modifier.size(45.dp), contentAlignment = Alignment.Center) {
                      val superChatContext = LocalContext.current
                      val faceRequest = remember(superChatContext, item.superChatFace) {
                          coil3.request.ImageRequest.Builder(superChatContext)
                              .data(item.superChatFace)
                              .size(160, 160)
                              .build()
                      }
                      PageAwareAsyncImage(model = faceRequest, contentDescription = null,
                          modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                      if (item.superChatFaceFrame.isNotBlank()) {
                          val frameRequest = remember(superChatContext, item.superChatFaceFrame) {
                              coil3.request.ImageRequest.Builder(superChatContext)
                                  .data(item.superChatFaceFrame)
                                  .size(192, 192)
                                  .build()
                          }
                          PageAwareAsyncImage(
                              model = frameRequest, contentDescription = null,
                              modifier = Modifier.size(52.2.dp), contentScale = ContentScale.Fit)
                      }
                  }
                  Column(Modifier.weight(1f)) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                          resolveLiveMessageMedal(item)?.let { medal -> LiveMedalBadge(medal) }
                          AppText(item.uname, color = nameColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                      }
                      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                          AppText(item.superChatPrice, color = bottom)
                          if (persistent && item.superChatStartTime > 0L) AppText(
                              android.text.format.DateFormat.format("MM-dd HH:mm", item.superChatStartTime * 1_000L).toString(),
                              color = bottom, style = MaterialTheme.typography.bodySmall,
                          )
                      }
                  }
                  if (!persistent) LiveSuperChatCountdown(item, paused, countdownClock, remainingSeconds, onExpired)
              }
              }
              val message: @Composable () -> Unit = {
                  AppText(item.text, color = messageColor, modifier = Modifier.fillMaxWidth().padding(8.dp))
              }
              if (interactive) {
                  AppSelectionContainer(additionalActions = LocalLiveSuperChatSelectionActions.current, content = message)
              } else message()
          }
      }
      AppDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
          LiveChatMenuWindowEffect(onMenuWindowChanged)
          AppDropdownMenuItem(
              text = { AppText(stringResource(R.string.w12_live_sc_visit_fmt, item.uname.ifBlank { stringResource(R.string.w12_live_sc_user_fallback) })) },
              enabled = item.uid > 0L,
              onClick = { menuExpanded = false; onUserClick() },
          )
          AppDropdownMenuItem(
              text = { AppText(stringResource(R.string.w12_live_sc_copy_info)) },
              onClick = {
                  menuExpanded = false
                  val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                  clipboard.setPrimaryClip(
                      ClipData.newPlainText(
                          context.getString(R.string.w12_live_sc_clip_label),
                          item.superChatRawInfo.ifBlank { encodeLiveDanmakuInfo(item) },
                      ),
                  )
                  AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_live_sc_copied))
              },
          )
          AppDropdownMenuItem(
              text = { AppText(stringResource(if (saving) R.string.w12_saving else R.string.w12_save_as_image)) },
              enabled = !saving,
              onClick = {
                  menuExpanded = false
                  val request = kotlinx.coroutines.CompletableDeferred<GraphicsLayer>()
                  captureRequest = request
                  scope.launch {
                      try {
                          val activeLayer = kotlinx.coroutines.withTimeoutOrNull(2_000L) {
                              request.await()
                          } ?: error("Capture layer unavailable")
                          kotlinx.coroutines.yield()
                          val bitmap = activeLayer.toImageBitmap().asAndroidBitmap()
                          val saved = com.android.purebilibili.feature.screenshot.saveAppScreenshotBitmapToGallery(
                              context, bitmap, "SC_${item.superChatId}_${System.currentTimeMillis()}.png",
                          )
                          AppStatusPillBus.showOrToast(context, context.getString(if (saved) R.string.w12_saved_to_gallery else R.string.w12_save_failed))
                      } catch (cancelled: kotlinx.coroutines.CancellationException) {
                          throw cancelled
                      } catch (_: Exception) {
                          AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_save_failed))
                      } finally { captureRequest = null }
                  }
              },
          )
          AppDropdownMenuItem(
              text = { AppText(stringResource(if (saving) R.string.w12_generating else R.string.w12_preview_share_image)) },
              enabled = !saving,
              onClick = {
                  val request = kotlinx.coroutines.CompletableDeferred<GraphicsLayer>()
                  captureRequest = request
                  scope.launch {
                      try {
                          val activeLayer = kotlinx.coroutines.withTimeoutOrNull(2_000L) {
                              request.await()
                          } ?: error("Capture layer unavailable")
                          kotlinx.coroutines.yield()
                          val bitmap = activeLayer.toImageBitmap().asAndroidBitmap()
                          previewFiles = listOf(com.android.purebilibili.feature.share.cacheCapturedShareImage(context, bitmap))
                          menuExpanded = false
                      } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled } catch (_: Exception) { AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_generate_image_failed_retry)) } finally { captureRequest = null }
                  }
              },
          )
          AppDropdownMenuItem(
              text = { AppText(stringResource(R.string.w12_report)) },
              onClick = { menuExpanded = false; onReport() },
          )
      }
    }
}

@Composable
private fun rememberLiveSuperChatClock(enabled: Boolean): LongState {
    val ticking = enabled && com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val now = remember(ticking) { mutableLongStateOf(System.currentTimeMillis() / 1_000L) }
    LaunchedEffect(ticking) {
        if (!ticking) return@LaunchedEffect
        while (true) {
            val millis = System.currentTimeMillis()
            now.longValue = millis / 1_000L
            delay(1_000L - millis % 1_000L)
        }
    }
    return now
}

@Composable
private fun LiveSuperChatCountdown(
    item: LiveDanmakuItem,
    paused: Boolean,
    sharedClock: LongState?,
    remainingSeconds: (LiveDanmakuItem, Long) -> Int,
    onExpired: () -> Unit,
) {
    val end = item.superChatEndTime
    val now = if (paused) {
        remember(item.superChatId, end) { System.currentTimeMillis() / 1_000L }
    } else {
        val clock = sharedClock ?: rememberLiveSuperChatClock(enabled = true)
        clock.longValue
    }
    val seconds = remainingSeconds(item, now)
    if (!paused && seconds == 0) {
        LaunchedEffect(item.superChatId, end) { onExpired() }
    }
    AppText(seconds.toString(), color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
}
