package com.android.purebilibili.feature.video.ambient

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.HardwareBufferRenderer
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.hardware.HardwareBuffer
import android.os.Build
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.util.concurrent.Executor
import kotlin.coroutines.suspendCoroutine

/**
 * 氛围光晕的 GPU 模糊路径（API 34+）。
 *
 * 用 RenderEffect + HardwareBufferRenderer 在采样帧上做高斯模糊，替代 CPU 逐像素
 * 内核；任何一步失败返回 null，调用方锁定当前会话回退 [AmbientFrameAnalyzer.blur]。
 *
 * 语义与 CPU 内核对齐：
 * - 模糊源只有内容区域（letterbox 黑边不参与），模糊结果边缘色向外延伸填满全帧；
 * - 高斯 σ 与 CPU 内核一致（σ²=36 → σ=6，RenderEffect 的半径即标准差）。
 *
 * [Session] 归属单个采样协程会话，按内容尺寸复用私有 [HardwareBuffer]、
 * [HardwareBufferRenderer] 与 [RenderNode]；返回的最终位图始终为独立新副本，
 * 不与已发布帧共享或覆盖。
 */
internal object AmbientGpuBlurPolicy {

    private const val GLOW_BLUR_SIGMA = 6f
    private const val RENDER_NODE_NAME = "ambient_glow_blur"
    private val callbackExecutor: Executor = Executor { it.run() }

    /** 单会话私有复用资源；必须仅由单一采样协程顺序调用，退出或失活时调用 [close]。 */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    internal class Session : Closeable {
        private var bufferWidth = 0
        private var bufferHeight = 0
        private var buffer: HardwareBuffer? = null
        private var renderer: HardwareBufferRenderer? = null
        private var node: RenderNode? = null
        private val extendPaint = Paint()

        @DoNotInline
        suspend fun glow(source: Bitmap, crop: AmbientCrop): Bitmap? {
            val width = source.width
            val height = source.height
            if (width <= 0 || height <= 0 || source.config != Bitmap.Config.ARGB_8888) return null
            val left = crop.left.coerceIn(0, width)
            val top = crop.top.coerceIn(0, height)
            val right = crop.right.coerceIn(left, width)
            val bottom = crop.bottom.coerceIn(top, height)
            val cropWidth = right - left
            val cropHeight = bottom - top
            if (cropWidth <= 0 || cropHeight <= 0) return null

            val isFullFrame = left == 0 && top == 0 && cropWidth == width && cropHeight == height
            val region = if (isFullFrame) source else Bitmap.createBitmap(source, left, top, cropWidth, cropHeight)
            val blurredRegion = try {
                blurRegion(region)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                close()
                null
            } ?: return null
            return if (isFullFrame) {
                blurredRegion
            } else {
                edgeExtendToFrame(
                    blurredRegion = blurredRegion,
                    left = left,
                    top = top,
                    cropWidth = cropWidth,
                    cropHeight = cropHeight,
                    width = width,
                    height = height,
                )
            }
        }

        private fun ensureResources(width: Int, height: Int): Pair<HardwareBuffer, HardwareBufferRenderer> {
            val existingBuffer = buffer
            val existingRenderer = renderer
            if (existingBuffer != null && existingRenderer != null &&
                bufferWidth == width && bufferHeight == height
            ) {
                return existingBuffer to existingRenderer
            }
            close()
            val newBuffer = HardwareBuffer.create(
                width,
                height,
                HardwareBuffer.RGBA_8888,
                1,
                HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE,
            )
            val newRenderer = try {
                HardwareBufferRenderer(newBuffer)
            } catch (error: Throwable) {
                newBuffer.close()
                throw error
            }
            val newNode = RenderNode(RENDER_NODE_NAME).apply {
                setPosition(0, 0, width, height)
                setRenderEffect(
                    RenderEffect.createBlurEffect(GLOW_BLUR_SIGMA, GLOW_BLUR_SIGMA, Shader.TileMode.CLAMP)
                )
            }
            newRenderer.setContentRoot(newNode)
            buffer = newBuffer
            renderer = newRenderer
            node = newNode
            bufferWidth = width
            bufferHeight = height
            return newBuffer to newRenderer
        }

        /** GPU 高斯模糊单帧；异步绘制回调与栅栏完成后再读取副本，取消也不中途释放正在写入的缓冲。 */
        private suspend fun blurRegion(region: Bitmap): Bitmap? {
            val (targetBuffer, targetRenderer) = ensureResources(region.width, region.height)
            val targetNode = node ?: return null
            val recording = targetNode.beginRecording()
            recording.drawBitmap(region, 0f, 0f, null)
            targetNode.endRecording()

            return withContext(Dispatchers.IO + NonCancellable) {
                val result = suspendCoroutine<HardwareBufferRenderer.RenderResult> { continuation ->
                    try {
                        targetRenderer.obtainRenderRequest()
                            .setColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                            .draw(callbackExecutor) { renderResult ->
                                continuation.resumeWith(Result.success(renderResult))
                            }
                    } catch (error: Throwable) {
                        continuation.resumeWith(Result.failure(error))
                    }
                }

                // 回调交付的是同步栅栏。在工作线程等待 GPU 完成，再读取缓冲副本。
                val writeFinished = result.fence.use { it.awaitForever() }
                if (!writeFinished || result.status != HardwareBufferRenderer.RenderResult.SUCCESS) {
                    close()
                    return@withContext null
                }
                Bitmap.wrapHardwareBuffer(targetBuffer, ColorSpace.get(ColorSpace.Named.SRGB))
                    ?.copy(Bitmap.Config.ARGB_8888, false)
            }
        }

        /**
         * CLAMP 平铺把模糊结果的边缘像素向外无限延伸，等效 CPU 内核对采样坐标
         * 钳制到内容区域边界的取值：区域内是正常模糊，区域外是模糊后的边缘色。
         */
        private fun edgeExtendToFrame(
            blurredRegion: Bitmap,
            left: Int,
            top: Int,
            cropWidth: Int,
            cropHeight: Int,
            width: Int,
            height: Int,
        ): Bitmap {
            val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            extendPaint.shader = BitmapShader(blurredRegion, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            canvas.save()
            canvas.translate(left.toFloat(), top.toFloat())
            canvas.drawRect(
                -width.toFloat(),
                -height.toFloat(),
                (cropWidth + width).toFloat(),
                (cropHeight + height).toFloat(),
                extendPaint,
            )
            canvas.restore()
            extendPaint.shader = null
            return output
        }

        override fun close() {
            val oldRenderer = renderer
            val oldBuffer = buffer
            renderer = null
            buffer = null
            node = null
            bufferWidth = 0
            bufferHeight = 0
            extendPaint.shader = null
            runCatching { oldRenderer?.close() }
            runCatching { oldBuffer?.close() }
        }
    }

    /** 兼容单次调用入口；高频采样优先使用 [Session] 复用私有 GPU 资源。 */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @DoNotInline
    suspend fun glow(source: Bitmap, crop: AmbientCrop): Bitmap? =
        Session().use { it.glow(source, crop) }
}
