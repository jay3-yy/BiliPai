package com.android.purebilibili.core.ui.liquidglass.primitives

import com.android.purebilibili.core.ui.MiuixContainerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.LayoutDirection

val GlassCapsuleShape: CornerBasedShape = GlassContour(CircleShape)

/**
 * Compose hit-tests `Outline.Generic` by intersecting a 0.01px box with the clip path via Skia
 * PathOps. Once container coordinates reach a few thousand pixels, 0.01px falls within Skia's
 * Float32 ULP coincidence tolerance and pointer events beyond that offset are silently rejected.
 * Oversized containers (e.g., long settings groups) fall back to `Outline.Rounded` so hit-testing
 * stays analytic at any height.
 */
internal const val MAX_GENERIC_OUTLINE_EXTENT_PX = 2048f

/** Keep nominal radii available to the lens and rim shaders. Preserve custom silhouettes. */
fun Shape.withGlassCorners(enabled: Boolean = true): Shape = if (!enabled) this else when (this) {
    CircleShape -> GlassCapsuleShape
    is MiuixContainerShape -> GlassContour(RoundedCornerShape(radius))
    is RoundedCornerShape -> GlassContour(this)
    else -> this
}

internal data class GlassContour(val source: RoundedCornerShape) : CornerBasedShape(
    source.topStart, source.topEnd, source.bottomEnd, source.bottomStart,
) {
    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape = GlassContour(RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart))

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        if (size.isEmpty() || maxOf(topStart, topEnd, bottomEnd, bottomStart) == 0f) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        // A square capsule is an exact circle. Keep the platform round-rect fast path.
        if (size.width == size.height && minOf(topStart, topEnd, bottomEnd, bottomStart) >= size.width / 2f) {
            return source.createOutline(size, topStart, topEnd, bottomEnd, bottomStart, layoutDirection)
        }
        if (maxOf(size.width, size.height) > MAX_GENERIC_OUTLINE_EXTENT_PX) {
            return source.createOutline(size, topStart, topEnd, bottomEnd, bottomStart, layoutDirection)
        }
        val ltr = layoutDirection == LayoutDirection.Ltr
        val geometry = GlassCornerGeometry(
            size.width, size.height,
            if (ltr) topStart else topEnd,
            if (ltr) topEnd else topStart,
            if (ltr) bottomEnd else bottomStart,
            if (ltr) bottomStart else bottomEnd,
        )
        return Outline.Generic(Path().also { geometry.addPath(it) })
    }
}
