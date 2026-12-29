/* ThanosEffect TextureView/EGL host port. See docs/telegram-thanos-port.md. */
package com.android.purebilibili.core.ui.animation.gl

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.view.Window
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

internal fun isThanosEffectSupported(context: Context): Boolean {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    return supportsThanosGlVersion(manager.deviceConfigurationInfo.reqGlEsVersion)
}

private fun particleBudget(context: Context): Int {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    return when {
        manager == null || manager.isLowRamDevice -> 30_000
        manager.memoryClass >= 256 -> 120_000
        else -> 60_000
    }
}

/**
 * Handle for a single dissolve animation hosted inside a per-window shared
 * transparent TextureView + single EGL thread.
 */
internal class ThanosEffectView private constructor(
    private val host: ThanosWindowOverlayHost,
    private val animationId: Long,
) {
    private var disposed = false

    fun dispose() {
        if (disposed) return
        disposed = true
        host.disposeAnimation(animationId)
    }

    companion object {
        private val nextAnimationId = AtomicLong(1L)
        private val windowHosts = WeakHashMap<ViewGroup, ThanosWindowOverlayHost>()

        /** Takes ownership of bitmap if a handle is returned. */
        fun attach(
            window: Window,
            bitmap: Bitmap,
            windowBounds: RectF,
            onFirstFrame: () -> Unit,
            onComplete: () -> Unit,
            onFinalTail: (() -> Unit)? = null,
            sweepReversed: Boolean = false,
            // 窗口坐标中的触发按钮中心；提供时从该点向外消散。
            originInWindow: PointF? = null,
            timeScale: Float = THANOS_TIME_SCALE,
        ): ThanosEffectView? {
            val root = window.decorView as? ViewGroup ?: return null
            if (!root.isAttachedToWindow || !isThanosEffectSupported(root.context)) return null
            if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0 ||
                windowBounds.width() <= 0f || windowBounds.height() <= 0f
            ) {
                return null
            }
            val location = IntArray(2)
            root.getLocationInWindow(location)
            val bounds = RectF(windowBounds).apply { offset(-location[0].toFloat(), -location[1].toFloat()) }
            val origin = originInWindow?.let { pt ->
                resolveThanosDissolveOrigin(
                    originX = pt.x,
                    originY = pt.y,
                    boundsLeft = windowBounds.left,
                    boundsTop = windowBounds.top,
                    boundsWidth = windowBounds.width(),
                    boundsHeight = windowBounds.height(),
                )?.let { (ox, oy) -> PointF(ox, oy) }
            }

            val host = windowHosts[root]?.takeIf { !it.isClosed } ?: run {
                val created = ThanosWindowOverlayHost(root.context, root) { closedHost ->
                    if (windowHosts[root] === closedHost) windowHosts.remove(root)
                }
                if (!created.attachToRoot()) {
                    return null
                }
                windowHosts[root] = created
                created
            }

            val id = nextAnimationId.getAndIncrement()
            val entry = AnimationEntry(
                id = id,
                bitmap = bitmap,
                bounds = bounds,
                budget = particleBudget(root.context),
                sweepReversed = sweepReversed,
                dissolveOrigin = origin,
                timeScale = timeScale,
                onFirstFrame = onFirstFrame,
                onComplete = onComplete,
                onFinalTail = onFinalTail,
            )
            host.addAnimation(entry)
            return ThanosEffectView(host, id)
        }
    }
}

private class AnimationEntry(
    val id: Long,
    var bitmap: Bitmap?,
    val bounds: RectF,
    val budget: Int,
    val sweepReversed: Boolean,
    val dissolveOrigin: PointF?,
    val timeScale: Float,
    var onFirstFrame: (() -> Unit)?,
    var onComplete: (() -> Unit)?,
    var onFinalTail: (() -> Unit)?,
) {
    var firstFrameDelivered: Boolean = false
    var transferredToGl: Boolean = false

    fun clearCallbacks() {
        onFirstFrame = null
        onComplete = null
        onFinalTail = null
    }

    fun recycleIfUnowned() {
        if (!transferredToGl) {
            bitmap?.let { if (!it.isRecycled) it.recycle() }
            bitmap = null
        }
    }
}

private class PendingFirstFrameBatch(
    val swapSeq: Long,
    val animationIds: LongArray,
)

/**
 * Shared full-window transparent TextureView so concurrent particles share
 * one GraphicBuffer queue, one EGLContext, one shader program, and one frame loop.
 */
private class ThanosWindowOverlayHost(
    context: Context,
    private val root: ViewGroup,
    private val onHostClosed: (ThanosWindowOverlayHost) -> Unit,
) : TextureView(context), TextureView.SurfaceTextureListener {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val choreographer = Choreographer.getInstance()
    private val entries = LinkedHashMap<Long, AnimationEntry>()
    private val pendingForSurface = ArrayDeque<AnimationEntry>()
    private val pendingFirstFrames = ConcurrentLinkedQueue<PendingFirstFrameBatch>()
    private var session: SharedRenderSession? = null
    private var frameScheduled = false
    private var hasDeliveredAnySurfaceFrame = false
    private var closed = false
    private val frameCallback = Choreographer.FrameCallback { frameNanos ->
        frameScheduled = false
        if (!closed && entries.isNotEmpty()) {
            session?.drawFrame(frameNanos)
        }
    }

    val isClosed: Boolean get() = closed

    init {
        isOpaque = false
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        surfaceTextureListener = this
    }

    fun attachToRoot(): Boolean {
        return try {
            root.addView(
                this,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            true
        } catch (error: RuntimeException) {
            Log.w("ThanosEffect", "Cannot attach particle overlay", error)
            closed = true
            false
        }
    }

    fun addAnimation(entry: AnimationEntry) {
        if (closed) {
            entry.recycleIfUnowned()
            entry.clearCallbacks()
            return
        }
        entries[entry.id] = entry
        val activeSession = session
        if (activeSession != null) {
            entry.transferredToGl = true
            activeSession.addAnimation(entry)
            scheduleNextFrame()
        } else {
            pendingForSurface.addLast(entry)
        }
    }

    fun disposeAnimation(id: Long) {
        val entry = entries.remove(id) ?: return
        entry.clearCallbacks()
        pendingForSurface.remove(entry)
        entry.recycleIfUnowned()
        session?.removeAnimation(id)
        if (entries.isEmpty()) {
            teardownHost()
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        if (closed || entries.isEmpty()) {
            teardownHost()
            return
        }
        val initialEntries = ArrayList<AnimationEntry>(pendingForSurface.size)
        while (pendingForSurface.isNotEmpty()) {
            val item = pendingForSurface.removeFirst()
            if (entries.containsKey(item.id)) {
                item.transferredToGl = true
                initialEntries.add(item)
            } else {
                item.recycleIfUnowned()
            }
        }
        val newSession = SharedRenderSession(
            context = context.applicationContext,
            surfaceTexture = surface,
            initialWidth = width,
            initialHeight = height,
            pendingFirstFrames = pendingFirstFrames,
            onFrameFinished = { hasRemaining ->
                mainHandler.post {
                    if (!closed) {
                        if (hasRemaining && entries.isNotEmpty()) {
                            if (hasDeliveredAnySurfaceFrame) {
                                scheduleNextFrame()
                            }
                        } else if (entries.isEmpty()) {
                            teardownHost()
                        }
                    }
                }
            },
            onAnimationFinalTail = { id ->
                mainHandler.post {
                    if (!closed) entries[id]?.onFinalTail?.invoke()
                }
            },
            onAnimationCompleted = { id ->
                mainHandler.post {
                    if (closed) return@post
                    val entry = entries.remove(id) ?: return@post
                    val callback = entry.onComplete
                    entry.clearCallbacks()
                    if (entries.isEmpty()) {
                        teardownHost()
                    }
                    callback?.invoke()
                }
            },
            onFatalError = {
                mainHandler.post { completeAndTeardownAll() }
            },
        )
        session = newSession
        newSession.start(initialEntries)
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        if (closed) return
        hasDeliveredAnySurfaceFrame = true
        // Drain every animation whose first frame has been swapped to this SurfaceTexture.
        while (true) {
            val batch = pendingFirstFrames.poll() ?: break
            for (id in batch.animationIds) {
                val entry = entries[id] ?: continue
                if (!entry.firstFrameDelivered) {
                    entry.firstFrameDelivered = true
                    entry.onFirstFrame?.invoke()
                }
            }
        }
        if (entries.isNotEmpty()) {
            scheduleNextFrame()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        session?.resize(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        val current = session ?: return true
        val willReleaseOnGlThread = current.destroySurface()
        mainHandler.post { completeAndTeardownAll() }
        // Return false when the EGL thread owns SurfaceTexture.release(); true otherwise.
        return !willReleaseOnGlThread
    }

    private fun scheduleNextFrame() {
        if (closed || frameScheduled || entries.isEmpty()) return
        frameScheduled = true
        choreographer.postFrameCallback(frameCallback)
    }

    private fun completeAndTeardownAll() {
        if (closed) return
        val callbacks = entries.values.mapNotNull { entry ->
            val cb = entry.onComplete
            entry.clearCallbacks()
            entry.recycleIfUnowned()
            cb
        }
        entries.clear()
        pendingForSurface.clear()
        teardownHost()
        callbacks.forEach { it.invoke() }
    }

    private fun teardownHost() {
        if (closed) return
        closed = true
        onHostClosed(this)
        choreographer.removeFrameCallback(frameCallback)
        frameScheduled = false
        pendingFirstFrames.clear()
        while (pendingForSurface.isNotEmpty()) {
            val item = pendingForSurface.removeFirst()
            item.clearCallbacks()
            item.recycleIfUnowned()
        }
        entries.values.forEach {
            it.clearCallbacks()
            it.recycleIfUnowned()
        }
        entries.clear()
        session?.close()
        (parent as? ViewGroup)?.removeView(this)
    }
}

/**
 * Owns one shared EGL context, shader program, and all active particle animations
 * for a single window. Never blocks the UI thread waiting for looper creation.
 */
private class SharedRenderSession(
    private val context: Context,
    private val surfaceTexture: SurfaceTexture,
    private val initialWidth: Int,
    private val initialHeight: Int,
    private val pendingFirstFrames: ConcurrentLinkedQueue<PendingFirstFrameBatch>,
    private val onFrameFinished: (hasRemaining: Boolean) -> Unit,
    private val onAnimationFinalTail: (Long) -> Unit,
    private val onAnimationCompleted: (Long) -> Unit,
    private val onFatalError: () -> Unit,
) {
    private val queueLock = Any()
    private val pendingTasks = ArrayDeque<() -> Unit>()
    private var glHandler: Handler? = null
    private val thread = object : HandlerThread("BiliPai-Thanos") {
        override fun onLooperPrepared() {
            val preparedHandler = Handler(looper)
            val buffered = ArrayList<() -> Unit>()
            synchronized(queueLock) {
                glHandler = preparedHandler
                while (pendingTasks.isNotEmpty()) {
                    buffered.add(pendingTasks.removeFirst())
                }
            }
            for (task in buffered) {
                preparedHandler.post(task)
            }
        }
    }

    private val closed = AtomicBoolean(false)
    private val surfaceDestroyed = AtomicBoolean(false)
    private val swapSeq = AtomicLong(0L)
    private var resourcesReleased = false
    private var eglInitialized = false
    private var display = EGL14.EGL_NO_DISPLAY
    private var eglContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface = EGL14.EGL_NO_SURFACE
    private var nativeSurface: Surface? = null
    private var sharedProgram: ThanosSharedProgram? = null
    private val activeRenderers = LinkedHashMap<Long, ParticleRenderer>()

    private fun postToGl(task: () -> Unit) {
        val target = synchronized(queueLock) {
            val h = glHandler
            if (h == null) {
                pendingTasks.addLast(task)
            }
            h
        }
        target?.post(task)
    }

    fun start(initialEntries: List<AnimationEntry>) {
        thread.start()
        postToGl {
            if (closed.get()) {
                initialEntries.forEach { entry ->
                    entry.bitmap?.let { if (!it.isRecycled) it.recycle() }
                    entry.bitmap = null
                }
                return@postToGl
            }
            runSafely {
                initializeEgl()
                val program = ThanosSharedProgram().also {
                    it.initialize(context.resources, initialWidth, initialHeight)
                }
                sharedProgram = program
                for (entry in initialEntries) {
                    attachRendererOnGl(program, entry)
                }
                if (activeRenderers.isNotEmpty()) {
                    // Initial reset frame uses zero delta; subsequent draws follow Choreographer.
                    renderFrameOnGl(System.nanoTime())
                }
            }
        }
    }

    fun addAnimation(entry: AnimationEntry) {
        if (closed.get()) {
            entry.bitmap?.let { if (!it.isRecycled) it.recycle() }
            entry.bitmap = null
            return
        }
        postToGl {
            if (closed.get()) {
                entry.bitmap?.let { if (!it.isRecycled) it.recycle() }
                entry.bitmap = null
                return@postToGl
            }
            val program = sharedProgram ?: run {
                entry.bitmap?.let { if (!it.isRecycled) it.recycle() }
                entry.bitmap = null
                onAnimationCompleted(entry.id)
                return@postToGl
            }
            attachRendererOnGl(program, entry)
        }
    }

    fun removeAnimation(id: Long) {
        postToGl {
            activeRenderers.remove(id)?.release()
        }
    }

    fun drawFrame(frameNanos: Long) {
        if (closed.get()) return
        postToGl {
            if (!closed.get() && activeRenderers.isNotEmpty()) {
                runSafely { renderFrameOnGl(frameNanos) }
            }
        }
    }

    fun resize(width: Int, height: Int) {
        if (closed.get()) return
        postToGl {
            if (!closed.get()) {
                runSafely { sharedProgram?.resize(width, height) }
            }
        }
    }

    fun close() {
        closed.set(true)
        postToGl {
            releaseEgl()
            // Guard against a detached TextureView that never delivers onSurfaceTextureDestroyed.
            glHandler?.postDelayed({
                if (surfaceDestroyed.compareAndSet(false, true)) {
                    releaseEgl()
                    thread.quitSafely()
                }
            }, 2_000L)
        }
    }

    fun destroySurface(): Boolean {
        if (!surfaceDestroyed.compareAndSet(false, true)) return false
        closed.set(true)
        postToGl {
            try {
                releaseEgl()
            } finally {
                surfaceTexture.release()
                thread.quitSafely()
            }
        }
        return true
    }

    private fun attachRendererOnGl(program: ThanosSharedProgram, entry: AnimationEntry) {
        val renderer = ParticleRenderer(
            bitmap = entry.bitmap,
            bounds = entry.bounds,
            density = context.resources.displayMetrics.density,
            maxParticles = entry.budget,
            sweepReversed = entry.sweepReversed,
            dissolveOrigin = entry.dissolveOrigin,
            timeScale = entry.timeScale,
        )
        // Ownership of entry.bitmap has moved to ParticleRenderer.
        entry.bitmap = null
        try {
            renderer.initialize(program)
            activeRenderers[entry.id] = renderer
        } catch (error: RuntimeException) {
            Log.w("ThanosEffect", "Particle item init failed", error)
            renderer.release()
            onAnimationCompleted(entry.id)
        }
    }

    private fun renderFrameOnGl(frameNanos: Long) {
        val program = sharedProgram ?: return
        program.beginFrame()
        val newlyRenderedIds = ArrayList<Long>()
        val finalTailIds = ArrayList<Long>()
        val completedIds = ArrayList<Long>()

        val iterator = activeRenderers.entries.iterator()
        while (iterator.hasNext()) {
            val (id, renderer) = iterator.next()
            val finished = try {
                renderer.draw(program, frameNanos)
            } catch (error: RuntimeException) {
                Log.w("ThanosEffect", "Particle item draw failed", error)
                iterator.remove()
                renderer.release()
                completedIds.add(id)
                continue
            }
            if (!renderer.firstFrameRecorded) {
                renderer.firstFrameRecorded = true
                newlyRenderedIds.add(id)
            }
            if (!renderer.finalTailDelivered && renderer.isInFinalTail()) {
                renderer.finalTailDelivered = true
                finalTailIds.add(id)
            }
            if (finished) {
                iterator.remove()
                renderer.release()
                completedIds.add(id)
            }
        }

        val pendingBatch = if (newlyRenderedIds.isNotEmpty()) {
            val ids = LongArray(newlyRenderedIds.size) { newlyRenderedIds[it] }
            PendingFirstFrameBatch(swapSeq.incrementAndGet(), ids).also {
                pendingFirstFrames.add(it)
            }
        } else {
            null
        }

        if (!EGL14.eglSwapBuffers(display, eglSurface)) {
            if (pendingBatch != null) pendingFirstFrames.remove(pendingBatch)
            error("Cannot swap EGL buffers")
        }

        for (id in finalTailIds) {
            onAnimationFinalTail(id)
        }
        for (id in completedIds) {
            onAnimationCompleted(id)
        }
        onFrameFinished(activeRenderers.isNotEmpty())
    }

    private fun initializeEgl() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "No EGL display" }
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "Cannot initialize EGL" }
        eglInitialized = true
        val attributes = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        check(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0) {
            "No RGBA GLES3 EGL config"
        }
        val config = checkNotNull(configs[0])
        eglContext = EGL14.eglCreateContext(
            display, config, EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0,
        )
        check(eglContext != EGL14.EGL_NO_CONTEXT) { "Cannot create GLES3 context" }
        nativeSurface = Surface(surfaceTexture)
        eglSurface = EGL14.eglCreateWindowSurface(display, config, nativeSurface, intArrayOf(EGL14.EGL_NONE), 0)
        check(eglSurface != EGL14.EGL_NO_SURFACE) { "Cannot create EGL window surface" }
        check(EGL14.eglMakeCurrent(display, eglSurface, eglSurface, eglContext)) { "Cannot make EGL current" }
    }

    private inline fun runSafely(block: () -> Unit) {
        try {
            block()
        } catch (error: RuntimeException) {
            Log.w("ThanosEffect", "Particle rendering unavailable", error)
            failSession()
        }
    }

    private fun failSession() {
        if (!closed.compareAndSet(false, true)) return
        releaseEgl()
        onFatalError()
    }

    private fun releaseEgl() {
        if (resourcesReleased) return
        resourcesReleased = true
        try {
            activeRenderers.values.forEach { it.release() }
            activeRenderers.clear()
            sharedProgram?.release()
            sharedProgram = null
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT,
                )
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(display, eglSurface)
                    eglSurface = EGL14.EGL_NO_SURFACE
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(display, eglContext)
                    eglContext = EGL14.EGL_NO_CONTEXT
                }
                if (eglInitialized) {
                    EGL14.eglTerminate(display)
                    eglInitialized = false
                }
                EGL14.eglReleaseThread()
                display = EGL14.EGL_NO_DISPLAY
            }
            nativeSurface?.release()
            nativeSurface = null
        }
    }
}
