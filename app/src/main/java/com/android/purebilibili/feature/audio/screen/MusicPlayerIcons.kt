package com.android.purebilibili.feature.audio.screen

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Apple Music 风格的听视频/音频播放器专用矢量图标集（24×24dp 视口）。
 * 统一采用饱满圆角剪影、光学居中与柔和圆头描边，替代尖锐的默认 Material 图标。
 */
internal object MusicPlayerIcons {

    /** 饱满圆角播放三角（向右光学微移，避免视觉偏左）。 */
    val Play: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Play",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.NonZero,
            ) {
                moveTo(7.2f, 5.95f)
                curveTo(7.2f, 4.55f, 8.72f, 3.68f, 9.92f, 4.4f)
                lineTo(19.65f, 10.45f)
                curveTo(20.78f, 11.15f, 20.78f, 12.85f, 19.65f, 13.55f)
                lineTo(9.92f, 19.6f)
                curveTo(8.72f, 20.32f, 7.2f, 19.45f, 7.2f, 18.05f)
                close()
            }
        }.build()
    }

    /** 饱满双胶囊暂停图标。 */
    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Pause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // 左胶囊 (x: 5.4..10.2, y: 4.2..19.8, r=1.8)
            path(fill = SolidColor(Color.White)) {
                moveTo(7.2f, 4.2f)
                horizontalLineTo(8.4f)
                curveTo(9.4f, 4.2f, 10.2f, 5.0f, 10.2f, 6.0f)
                verticalLineTo(18.0f)
                curveTo(10.2f, 19.0f, 9.4f, 19.8f, 8.4f, 19.8f)
                horizontalLineTo(7.2f)
                curveTo(6.2f, 19.8f, 5.4f, 19.0f, 5.4f, 18.0f)
                verticalLineTo(6.0f)
                curveTo(5.4f, 5.0f, 6.2f, 4.2f, 7.2f, 4.2f)
                close()
            }
            // 右胶囊 (x: 13.8..18.6, y: 4.2..19.8, r=1.8)
            path(fill = SolidColor(Color.White)) {
                moveTo(15.6f, 4.2f)
                horizontalLineTo(16.8f)
                curveTo(17.8f, 4.2f, 18.6f, 5.0f, 18.6f, 6.0f)
                verticalLineTo(18.0f)
                curveTo(18.6f, 19.0f, 17.8f, 19.8f, 16.8f, 19.8f)
                horizontalLineTo(15.6f)
                curveTo(14.6f, 19.8f, 13.8f, 19.0f, 13.8f, 18.0f)
                verticalLineTo(6.0f)
                curveTo(13.8f, 5.0f, 14.6f, 4.2f, 15.6f, 4.2f)
                close()
            }
        }.build()
    }

    /** Apple Music 风格双圆角左三角（上一首）。 */
    val Previous: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Previous",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // 左三角 (尖端 x=2.6, 底边 x=11.6)
            path(fill = SolidColor(Color.White)) {
                moveTo(11.6f, 7.15f)
                curveTo(11.6f, 6.1f, 10.44f, 5.46f, 9.55f, 6.02f)
                lineTo(2.9f, 10.87f)
                curveTo(2.14f, 11.42f, 2.14f, 12.58f, 2.9f, 13.13f)
                lineTo(9.55f, 17.98f)
                curveTo(10.44f, 18.54f, 11.6f, 17.9f, 11.6f, 16.85f)
                close()
            }
            // 右三角 (尖端 x=11.7, 底边 x=20.7)
            path(fill = SolidColor(Color.White)) {
                moveTo(20.9f, 7.15f)
                curveTo(20.9f, 6.1f, 19.74f, 5.46f, 18.85f, 6.02f)
                lineTo(12.2f, 10.87f)
                curveTo(11.44f, 11.42f, 11.44f, 12.58f, 12.2f, 13.13f)
                lineTo(18.85f, 17.98f)
                curveTo(19.74f, 18.54f, 20.9f, 17.9f, 20.9f, 16.85f)
                close()
            }
        }.build()
    }

    /** Apple Music 风格双圆角右三角（下一首）。 */
    val Next: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Next",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // 左三角 (底边 x=3.1, 尖端 x=12.1)
            path(fill = SolidColor(Color.White)) {
                moveTo(3.1f, 7.15f)
                curveTo(3.1f, 6.1f, 4.26f, 5.46f, 5.15f, 6.02f)
                lineTo(11.8f, 10.87f)
                curveTo(12.56f, 11.42f, 12.56f, 12.58f, 11.8f, 13.13f)
                lineTo(5.15f, 17.98f)
                curveTo(4.26f, 18.54f, 3.1f, 17.9f, 3.1f, 16.85f)
                close()
            }
            // 右三角 (底边 x=12.4, 尖端 x=21.4)
            path(fill = SolidColor(Color.White)) {
                moveTo(12.4f, 7.15f)
                curveTo(12.4f, 6.1f, 13.56f, 5.46f, 14.45f, 6.02f)
                lineTo(21.1f, 10.87f)
                curveTo(21.86f, 11.42f, 21.86f, 12.58f, 21.1f, 13.13f)
                lineTo(14.45f, 17.98f)
                curveTo(13.56f, 18.54f, 12.4f, 17.9f, 12.4f, 16.85f)
                close()
            }
        }.build()
    }

    /** 实心圆角最小音量扬声器（speaker.fill 风格）。 */
    val VolumeMin: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.VolumeMin",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(7.4f, 9.0f)
                horizontalLineTo(10.3f)
                lineTo(14.7f, 5.45f)
                curveTo(15.52f, 4.78f, 16.75f, 5.36f, 16.75f, 6.42f)
                verticalLineTo(17.58f)
                curveTo(16.75f, 18.64f, 15.52f, 19.22f, 14.7f, 18.55f)
                lineTo(10.3f, 15.0f)
                horizontalLineTo(7.4f)
                curveTo(6.52f, 15.0f, 5.8f, 14.28f, 5.8f, 13.4f)
                verticalLineTo(10.6f)
                curveTo(5.8f, 9.72f, 6.52f, 9.0f, 7.4f, 9.0f)
                close()
            }
        }.build()
    }

    /** 实心圆角最大音量扬声器 + 三道柔和声波（speaker.wave.3.fill 风格）。 */
    val VolumeMax: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.VolumeMax",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(3.6f, 9.0f)
                horizontalLineTo(6.3f)
                lineTo(10.5f, 5.5f)
                curveTo(11.3f, 4.84f, 12.5f, 5.42f, 12.5f, 6.45f)
                verticalLineTo(17.55f)
                curveTo(12.5f, 18.58f, 11.3f, 19.16f, 10.5f, 18.5f)
                lineTo(6.3f, 15.0f)
                horizontalLineTo(3.6f)
                curveTo(2.72f, 15.0f, 2.0f, 14.28f, 2.0f, 13.4f)
                verticalLineTo(10.6f)
                curveTo(2.0f, 9.72f, 2.72f, 9.0f, 3.6f, 9.0f)
                close()
            }
            // 内圈声波
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(15.2f, 9.4f)
                curveTo(16.25f, 10.7f, 16.25f, 13.3f, 15.2f, 14.6f)
            }
            // 中圈声波
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(17.7f, 7.2f)
                curveTo(19.55f, 9.75f, 19.55f, 14.25f, 17.7f, 16.8f)
            }
            // 外圈声波
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(20.15f, 5.05f)
                curveTo(22.75f, 8.8f, 22.75f, 15.2f, 20.15f, 18.95f)
            }
        }.build()
    }

    /** 柔和圆头随机播放图标。 */
    val Shuffle: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Shuffle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 16.8f)
                horizontalLineTo(6.2f)
                curveTo(8.3f, 16.8f, 9.6f, 15.5f, 11.4f, 12.6f)
                lineTo(12.6f, 10.6f)
                curveTo(14.3f, 7.9f, 15.6f, 7.0f, 17.6f, 7.0f)
                horizontalLineTo(20.2f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.8f, 4.4f)
                lineTo(20.5f, 7.0f)
                lineTo(17.8f, 9.6f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 7.0f)
                horizontalLineTo(6.2f)
                curveTo(7.8f, 7.0f, 8.9f, 7.7f, 10.1f, 9.4f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(13.8f, 14.7f)
                curveTo(14.9f, 16.1f, 16.0f, 16.8f, 17.6f, 16.8f)
                horizontalLineTo(20.2f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.8f, 14.2f)
                lineTo(20.5f, 16.8f)
                lineTo(17.8f, 19.4f)
            }
        }.build()
    }

    /** 柔和圆角列表循环图标。 */
    val Repeat: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Repeat",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // 上半环
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.0f, 11.2f)
                verticalLineTo(9.4f)
                curveTo(4.0f, 7.75f, 5.35f, 6.4f, 7.0f, 6.4f)
                horizontalLineTo(19.6f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.1f, 3.9f)
                lineTo(19.8f, 6.4f)
                lineTo(17.1f, 8.9f)
            }
            // 下半环
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20.0f, 12.8f)
                verticalLineTo(14.6f)
                curveTo(20.0f, 16.25f, 18.65f, 17.6f, 17.0f, 17.6f)
                horizontalLineTo(4.4f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.9f, 15.1f)
                lineTo(4.2f, 17.6f)
                lineTo(6.9f, 20.1f)
            }
        }.build()
    }

    /** 柔和圆角单曲循环图标（内嵌清晰“1”标识）。 */
    val RepeatOne: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.RepeatOne",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.0f, 11.2f)
                verticalLineTo(9.4f)
                curveTo(4.0f, 7.75f, 5.35f, 6.4f, 7.0f, 6.4f)
                horizontalLineTo(19.6f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.1f, 3.9f)
                lineTo(19.8f, 6.4f)
                lineTo(17.1f, 8.9f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20.0f, 12.8f)
                verticalLineTo(14.6f)
                curveTo(20.0f, 16.25f, 18.65f, 17.6f, 17.0f, 17.6f)
                horizontalLineTo(4.4f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.9f, 15.1f)
                lineTo(4.2f, 17.6f)
                lineTo(6.9f, 20.1f)
            }
            // 居中数字 1
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(11.1f, 10.6f)
                lineTo(12.4f, 9.6f)
                verticalLineTo(14.6f)
            }
        }.build()
    }

    /** 圆润对话气泡评论图标（柔和圆角 + 双文本线）。 */
    val Comments: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Comments",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.2f, 4.5f)
                horizontalLineTo(17.8f)
                curveTo(19.57f, 4.5f, 21.0f, 5.93f, 21.0f, 7.7f)
                verticalLineTo(13.8f)
                curveTo(21.0f, 15.57f, 19.57f, 17.0f, 17.8f, 17.0f)
                horizontalLineTo(11.4f)
                lineTo(7.2f, 20.0f)
                curveTo(6.65f, 20.38f, 5.9f, 19.98f, 5.9f, 19.3f)
                verticalLineTo(17.0f)
                horizontalLineTo(6.2f)
                curveTo(4.43f, 17.0f, 3.0f, 15.57f, 3.0f, 13.8f)
                verticalLineTo(7.7f)
                curveTo(3.0f, 5.93f, 4.43f, 4.5f, 6.2f, 4.5f)
                close()
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(7.8f, 9.4f)
                horizontalLineTo(16.2f)
                moveTo(7.8f, 12.8f)
                horizontalLineTo(13.2f)
            }
        }.build()
    }

    /** Apple Music 风格待播列表图标（左上小三角 + 三条圆角横条）。 */
    val Queue: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Queue",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // 左上圆角小播放三角
            path(fill = SolidColor(Color.White)) {
                moveTo(3.6f, 5.25f)
                curveTo(3.6f, 4.68f, 4.22f, 4.33f, 4.71f, 4.63f)
                lineTo(8.15f, 6.72f)
                curveTo(8.62f, 7.01f, 8.62f, 7.69f, 8.15f, 7.98f)
                lineTo(4.71f, 10.07f)
                curveTo(4.22f, 10.37f, 3.6f, 10.02f, 3.6f, 9.45f)
                close()
            }
            // 三条均匀圆角列表横线
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.05f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(11.4f, 7.35f)
                horizontalLineTo(20.4f)
                moveTo(3.8f, 13.0f)
                horizontalLineTo(20.4f)
                moveTo(3.8f, 18.2f)
                horizontalLineTo(20.4f)
            }
        }.build()
    }

    /** 圆润双音符图标（用于歌词预览提示与占位）。 */
    val LyricsNote: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.LyricsNote",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(17.9f, 3.55f)
                lineTo(10.1f, 5.15f)
                curveTo(9.4f, 5.3f, 8.9f, 5.92f, 8.9f, 6.64f)
                verticalLineTo(15.1f)
                curveTo(8.32f, 14.82f, 7.64f, 14.74f, 6.95f, 14.92f)
                curveTo(5.45f, 15.32f, 4.55f, 16.72f, 4.9f, 18.08f)
                curveTo(5.26f, 19.44f, 6.76f, 20.22f, 8.26f, 19.82f)
                curveTo(9.62f, 19.46f, 10.55f, 18.28f, 10.55f, 17.0f)
                verticalLineTo(9.1f)
                lineTo(17.35f, 7.72f)
                verticalLineTo(13.55f)
                curveTo(16.77f, 13.27f, 16.09f, 13.19f, 15.4f, 13.37f)
                curveTo(13.9f, 13.77f, 13.0f, 15.17f, 13.35f, 16.53f)
                curveTo(13.71f, 17.89f, 15.21f, 18.67f, 16.71f, 18.27f)
                curveTo(18.07f, 17.91f, 19.0f, 16.73f, 19.0f, 15.45f)
                verticalLineTo(4.48f)
                curveTo(19.0f, 3.88f, 18.48f, 3.43f, 17.9f, 3.55f)
                close()
            }
        }.build()
    }

    /** 紧凑饱满三圆点更多图标（•••）。 */
    val More: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.More",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            val r = 1.75f
            listOf(6.2f, 12.0f, 17.8f).forEach { cx ->
                path(fill = SolidColor(Color.White)) {
                    moveTo(cx - r, 12f)
                    arcTo(r, r, 0f, true, true, cx + r, 12f)
                    arcTo(r, r, 0f, true, true, cx - r, 12f)
                    close()
                }
            }
        }.build()
    }

    /** SF 风格精致搜索放大镜图标。 */
    val Search: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Search",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(10.8f, 4.3f)
                arcTo(6.5f, 6.5f, 0f, true, true, 10.79f, 17.3f)
                arcTo(6.5f, 6.5f, 0f, true, true, 10.8f, 4.3f)
                close()
                moveTo(15.6f, 15.6f)
                lineTo(19.8f, 19.8f)
            }
        }.build()
    }

    /** 饱满圆润实心爱心（已赞/已收藏）。 */
    val HeartFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.HeartFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12.0f, 20.35f)
                curveTo(11.72f, 20.35f, 11.45f, 20.25f, 11.24f, 20.07f)
                curveTo(6.35f, 15.95f, 3.2f, 13.02f, 3.2f, 9.25f)
                curveTo(3.2f, 6.38f, 5.42f, 4.2f, 8.2f, 4.2f)
                curveTo(9.82f, 4.2f, 11.28f, 4.98f, 12.0f, 6.18f)
                curveTo(12.72f, 4.98f, 14.18f, 4.2f, 15.8f, 4.2f)
                curveTo(18.58f, 4.2f, 20.8f, 6.38f, 20.8f, 9.25f)
                curveTo(20.8f, 13.02f, 17.65f, 15.95f, 12.76f, 20.07f)
                curveTo(12.55f, 20.25f, 12.28f, 20.35f, 12.0f, 20.35f)
                close()
            }
        }.build()
    }

    /** 柔和圆头描边爱心（未赞/未收藏）。 */
    val HeartOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.HeartOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12.0f, 19.8f)
                curveTo(7.15f, 15.72f, 3.8f, 12.82f, 3.8f, 9.25f)
                curveTo(3.8f, 6.72f, 5.75f, 4.8f, 8.2f, 4.8f)
                curveTo(9.78f, 4.8f, 11.22f, 5.62f, 12.0f, 6.88f)
                curveTo(12.78f, 5.62f, 14.22f, 4.8f, 15.8f, 4.8f)
                curveTo(18.25f, 4.8f, 20.2f, 6.72f, 20.2f, 9.25f)
                curveTo(20.2f, 12.82f, 16.85f, 15.72f, 12.0f, 19.8f)
                close()
            }
        }.build()
    }

    /** 柔和圆头关闭叉号（迷你播放条等紧凑控件）。 */
    val Close: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Close",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f)
                lineTo(6.5f, 17.5f)
            }
        }.build()
    }

    /** Apple Music 无损/音质微标声波图标。 */
    val LosslessWave: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.LosslessWave",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4.0f, 12.0f)
                curveTo(6.2f, 6.8f, 9.4f, 6.8f, 12.0f, 12.0f)
                curveTo(14.6f, 17.2f, 17.8f, 17.2f, 20.0f, 12.0f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4.0f, 12.0f)
                curveTo(6.2f, 17.2f, 9.4f, 17.2f, 12.0f, 12.0f)
                curveTo(14.6f, 6.8f, 17.8f, 6.8f, 20.0f, 12.0f)
            }
        }.build()
    }

    /** 圆润歌词气泡图标（用于歌词空态徽章）。 */
    val LyricsBubble: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.LyricsBubble",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.0f, 4.5f)
                horizontalLineTo(18.0f)
                curveTo(19.66f, 4.5f, 21.0f, 5.84f, 21.0f, 7.5f)
                verticalLineTo(13.8f)
                curveTo(21.0f, 15.46f, 19.66f, 16.8f, 18.0f, 16.8f)
                horizontalLineTo(11.4f)
                lineTo(7.4f, 19.75f)
                curveTo(6.88f, 20.12f, 6.15f, 19.75f, 6.15f, 19.1f)
                verticalLineTo(16.8f)
                horizontalLineTo(6.0f)
                curveTo(4.34f, 16.8f, 3.0f, 15.46f, 3.0f, 13.8f)
                verticalLineTo(7.5f)
                curveTo(3.0f, 5.84f, 4.34f, 4.5f, 6.0f, 4.5f)
                close()
            }
            // 双引号造型（Apple Music quote.bubble 风格）
            path(fill = SolidColor(Color.White)) {
                moveTo(8.3f, 8.9f)
                curveTo(8.3f, 8.18f, 8.88f, 7.6f, 9.6f, 7.6f)
                curveTo(10.32f, 7.6f, 10.9f, 8.18f, 10.9f, 8.9f)
                verticalLineTo(10.5f)
                curveTo(10.9f, 11.8f, 10.15f, 12.75f, 8.95f, 13.2f)
                lineTo(8.55f, 12.2f)
                curveTo(9.25f, 11.9f, 9.62f, 11.4f, 9.68f, 10.7f)
                horizontalLineTo(9.55f)
                curveTo(8.85f, 10.7f, 8.3f, 10.12f, 8.3f, 9.42f)
                close()
                moveTo(13.1f, 8.9f)
                curveTo(13.1f, 8.18f, 13.68f, 7.6f, 14.4f, 7.6f)
                curveTo(15.12f, 7.6f, 15.7f, 8.18f, 15.7f, 8.9f)
                verticalLineTo(10.5f)
                curveTo(15.7f, 11.8f, 14.95f, 12.75f, 13.75f, 13.2f)
                lineTo(13.35f, 12.2f)
                curveTo(14.05f, 11.9f, 14.42f, 11.4f, 14.48f, 10.7f)
                horizontalLineTo(14.35f)
                curveTo(13.65f, 10.7f, 13.1f, 10.12f, 13.1f, 9.42f)
                close()
            }
        }.build()
    }

    /** 2dp 圆头定时关闭表盘图标。 */
    val Timer: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Timer",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.5f, 3.2f)
                horizontalLineTo(14.5f)
                moveTo(12.0f, 6.2f)
                arcTo(7.4f, 7.4f, 0f, true, true, 11.99f, 21.0f)
                arcTo(7.4f, 7.4f, 0f, true, true, 12.0f, 6.2f)
                close()
                moveTo(12.0f, 9.6f)
                verticalLineTo(13.6f)
                lineTo(14.8f, 15.2f)
            }
        }.build()
    }

    /** 2dp 圆头最近播放历史图标。 */
    val History: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.History",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.4f, 12.0f)
                arcTo(7.6f, 7.6f, 0f, true, true, 6.8f, 17.55f)
                moveTo(4.4f, 6.4f)
                verticalLineTo(11.6f)
                horizontalLineTo(9.4f)
                moveTo(12.0f, 8.2f)
                verticalLineTo(12.2f)
                lineTo(14.9f, 13.9f)
            }
        }.build()
    }

    /** 2dp 圆头刷新环图标。 */
    val Refresh: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Refresh",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19.5f, 12.2f)
                arcTo(7.5f, 7.5f, 0f, true, true, 17.3f, 6.7f)
                lineTo(19.6f, 8.9f)
                moveTo(19.6f, 4.4f)
                verticalLineTo(8.9f)
                horizontalLineTo(15.1f)
            }
        }.build()
    }

    /** 2dp 圆头编辑/手动修正铅笔图标。 */
    val Edit: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.Edit",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.8f, 4.6f)
                lineTo(19.4f, 8.2f)
                lineTo(8.8f, 18.8f)
                lineTo(4.4f, 19.6f)
                lineTo(5.2f, 15.2f)
                close()
                moveTo(13.4f, 7.0f)
                lineTo(17.0f, 10.6f)
            }
        }.build()
    }

    /** 播客随听快退 15 秒圆环图标。 */
    val SeekBackward15: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.SeekBackward15",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // 逆时针弧线 + 左上箭头
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12.0f, 4.6f)
                arcTo(8.1f, 8.1f, 0f, true, true, 4.25f, 10.6f)
                moveTo(12.0f, 4.6f)
                lineTo(9.8f, 2.6f)
                moveTo(12.0f, 4.6f)
                lineTo(9.8f, 6.7f)
            }
            // 数字 1
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.8f, 11.4f)
                lineTo(9.8f, 10.5f)
                verticalLineTo(15.3f)
            }
            // 数字 5
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(14.8f, 10.5f)
                horizontalLineTo(12.3f)
                verticalLineTo(12.6f)
                horizontalLineTo(13.8f)
                curveTo(14.65f, 12.6f, 15.2f, 13.15f, 15.2f, 13.95f)
                curveTo(15.2f, 14.75f, 14.65f, 15.3f, 13.75f, 15.3f)
                horizontalLineTo(12.1f)
            }
        }.build()
    }

    /** 播客随听快进 15 秒圆环图标。 */
    val SeekForward15: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicPlayer.SeekForward15",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // 顺时针弧线 + 右上箭头
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12.0f, 4.6f)
                arcTo(8.1f, 8.1f, 0f, true, false, 19.75f, 10.6f)
                moveTo(12.0f, 4.6f)
                lineTo(14.2f, 2.6f)
                moveTo(12.0f, 4.6f)
                lineTo(14.2f, 6.7f)
            }
            // 数字 1
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.8f, 11.4f)
                lineTo(9.8f, 10.5f)
                verticalLineTo(15.3f)
            }
            // 数字 5
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(14.8f, 10.5f)
                horizontalLineTo(12.3f)
                verticalLineTo(12.6f)
                horizontalLineTo(13.8f)
                curveTo(14.65f, 12.6f, 15.2f, 13.15f, 15.2f, 13.95f)
                curveTo(15.2f, 14.75f, 14.65f, 15.3f, 13.75f, 15.3f)
                horizontalLineTo(12.1f)
            }
        }.build()
    }
}
