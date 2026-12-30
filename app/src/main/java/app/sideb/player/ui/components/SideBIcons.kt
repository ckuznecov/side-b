package app.sideb.player.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object SideBIcons {

    val Home: ImageVector by lazy {
        ImageVector.Builder("SideB.Home", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 10.8f)
                lineTo(12f, 4f)
                lineTo(20.5f, 10.8f)
                moveTo(6f, 9.5f)
                verticalLineTo(19f)
                curveTo(6f, 19.55f, 6.45f, 20f, 7f, 20f)
                horizontalLineTo(17f)
                curveTo(17.55f, 20f, 18f, 19.55f, 18f, 19f)
                verticalLineTo(9.5f)
                moveTo(10f, 20f)
                verticalLineTo(14.5f)
                horizontalLineTo(14f)
                verticalLineTo(20f)
            }
        }.build()
    }

    val PhoneDevice: ImageVector by lazy {
        ImageVector.Builder("SideB.PhoneDevice", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7.5f, 3.5f)
                horizontalLineTo(16.5f)
                curveTo(17.33f, 3.5f, 18f, 4.17f, 18f, 5f)
                verticalLineTo(19f)
                curveTo(18f, 19.83f, 17.33f, 20.5f, 16.5f, 20.5f)
                horizontalLineTo(7.5f)
                curveTo(6.67f, 20.5f, 6f, 19.83f, 6f, 19f)
                verticalLineTo(5f)
                curveTo(6f, 4.17f, 6.67f, 3.5f, 7.5f, 3.5f)
                close()
                moveTo(10.5f, 17.5f)
                horizontalLineTo(13.5f)
            }
        }.build()
    }

    val AllSources: ImageVector by lazy {
        ImageVector.Builder("SideB.AllSources", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 4.5f)
                lineTo(20f, 8.8f)
                lineTo(12f, 13.1f)
                lineTo(4f, 8.8f)
                close()
                moveTo(4f, 12.8f)
                lineTo(12f, 17.1f)
                lineTo(20f, 12.8f)
                moveTo(4f, 16.6f)
                lineTo(12f, 20.5f)
                lineTo(20f, 16.6f)
            }
        }.build()
    }

    val Album: ImageVector by lazy {
        ImageVector.Builder("SideB.Album", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                curveTo(7.03f, 3f, 3f, 7.03f, 3f, 12f)
                curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f)
                curveTo(16.97f, 21f, 21f, 16.97f, 21f, 12f)
                curveTo(21f, 7.03f, 16.97f, 3f, 12f, 3f)
                close()
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f
            ) {
                moveTo(12f, 9.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 12f, 14.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 12f, 9.5f)
                close()
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 11.2f)
                arcTo(0.8f, 0.8f, 0f, true, false, 12f, 12.8f)
                arcTo(0.8f, 0.8f, 0f, true, false, 12f, 11.2f)
                close()
            }
        }.build()
    }

    val LibraryMusic: ImageVector by lazy {
        ImageVector.Builder("SideB.LibraryMusic", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 7f)
                verticalLineTo(19f)
                curveTo(4f, 19.55f, 4.45f, 20f, 5f, 20f)
                horizontalLineTo(17f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(8f, 4f)
                horizontalLineTo(19f)
                curveTo(19.55f, 4f, 20f, 4.45f, 20f, 5f)
                verticalLineTo(16f)
                curveTo(20f, 16.55f, 19.55f, 17f, 19f, 17f)
                horizontalLineTo(8f)
                curveTo(7.45f, 17f, 7f, 16.55f, 7f, 16f)
                verticalLineTo(5f)
                curveTo(7f, 4.45f, 7.45f, 4f, 8f, 4f)
                close()
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12.5f, 13.5f)
                verticalLineTo(8.5f)
                lineTo(16.5f, 7.5f)
                verticalLineTo(12.5f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(11.3f, 13.5f)
                arcTo(1.5f, 1.5f, 0f, true, false, 14.3f, 13.5f)
                arcTo(1.5f, 1.5f, 0f, true, false, 11.3f, 13.5f)
                close()
                moveTo(15.3f, 12.5f)
                arcTo(1.5f, 1.5f, 0f, true, false, 18.3f, 12.5f)
                arcTo(1.5f, 1.5f, 0f, true, false, 15.3f, 12.5f)
                close()
            }
        }.build()
    }

    val NotificationsActive: ImageVector by lazy {
        ImageVector.Builder("SideB.NotificationsActive", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 4f)
                curveTo(8.96f, 4f, 6.5f, 6.46f, 6.5f, 9.5f)
                verticalLineTo(14.5f)
                lineTo(4.5f, 17f)
                horizontalLineTo(19.5f)
                lineTo(17.5f, 14.5f)
                verticalLineTo(9.5f)
                curveTo(17.5f, 6.46f, 15.04f, 4f, 12f, 4f)
                close()
                moveTo(10.2f, 17f)
                curveTo(10.2f, 18.1f, 11f, 19f, 12f, 19f)
                curveTo(13f, 19f, 13.8f, 18.1f, 13.8f, 17f)
            }
        }.build()
    }

    val Settings: ImageVector by lazy {
        ImageVector.Builder("SideB.Settings", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 8.5f)
                arcTo(3.5f, 3.5f, 0f, true, false, 12f, 15.5f)
                arcTo(3.5f, 3.5f, 0f, true, false, 12f, 8.5f)
                close()
                moveTo(12f, 3f)
                verticalLineTo(5.2f)
                moveTo(12f, 18.8f)
                verticalLineTo(21f)
                moveTo(3f, 12f)
                horizontalLineTo(5.2f)
                moveTo(18.8f, 12f)
                horizontalLineTo(21f)
                moveTo(5.64f, 5.64f)
                lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f)
                lineTo(18.36f, 18.36f)
                moveTo(18.36f, 5.64f)
                lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f)
                lineTo(5.64f, 18.36f)
            }
        }.build()
    }

    val ArrowBack: ImageVector by lazy {
        ImageVector.Builder("SideB.ArrowBack", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19f, 12f)
                horizontalLineTo(5f)
                moveTo(11f, 6f)
                lineTo(5f, 12f)
                lineTo(11f, 18f)
            }
        }.build()
    }

    val Check: ImageVector by lazy {
        ImageVector.Builder("SideB.Check", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12.5f)
                lineTo(10f, 17.5f)
                lineTo(19.5f, 7.5f)
            }
        }.build()
    }

    val ChevronRight: ImageVector by lazy {
        ImageVector.Builder("SideB.ChevronRight", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 6f)
                lineTo(15f, 12f)
                lineTo(9f, 18f)
            }
        }.build()
    }

    val Close: ImageVector by lazy {
        ImageVector.Builder("SideB.Close", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f)
                lineTo(6.5f, 17.5f)
            }
        }.build()
    }

    val DeleteOutline: ImageVector by lazy {
        ImageVector.Builder("SideB.DeleteOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 7f)
                horizontalLineTo(19f)
                moveTo(9f, 7f)
                verticalLineTo(5f)
                horizontalLineTo(15f)
                verticalLineTo(7f)
                moveTo(7f, 7f)
                lineTo(8f, 19.5f)
                horizontalLineTo(16f)
                lineTo(17f, 7f)
                moveTo(10.5f, 10.5f)
                verticalLineTo(16f)
                moveTo(13.5f, 10.5f)
                verticalLineTo(16f)
            }
        }.build()
    }

    val DragHandle: ImageVector by lazy {
        ImageVector.Builder("SideB.DragHandle", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 9f)
                horizontalLineTo(20f)
                moveTo(4f, 15f)
                horizontalLineTo(20f)
            }
        }.build()
    }

    val Favorite: ImageVector by lazy {
        ImageVector.Builder("SideB.Favorite", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 20.5f)
                lineTo(10.55f, 19.18f)
                curveTo(5.4f, 14.5f, 2f, 11.42f, 2f, 7.65f)
                curveTo(2f, 4.57f, 4.42f, 2.15f, 7.5f, 2.15f)
                curveTo(9.24f, 2.15f, 10.91f, 2.96f, 12f, 4.24f)
                curveTo(13.09f, 2.96f, 14.76f, 2.15f, 16.5f, 2.15f)
                curveTo(19.58f, 2.15f, 22f, 4.57f, 22f, 7.65f)
                curveTo(22f, 11.42f, 18.6f, 14.5f, 13.45f, 19.19f)
                close()
            }
        }.build()
    }

    val FavoriteBorder: ImageVector by lazy {
        ImageVector.Builder("SideB.FavoriteBorder", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 20.2f)
                lineTo(10.55f, 18.88f)
                curveTo(5.4f, 14.2f, 2f, 11.12f, 2f, 7.5f)
                curveTo(2f, 4.5f, 4.35f, 2.2f, 7.35f, 2.2f)
                curveTo(9.05f, 2.2f, 10.68f, 2.99f, 12f, 4.24f)
                curveTo(13.32f, 2.99f, 14.95f, 2.2f, 16.65f, 2.2f)
                curveTo(19.65f, 2.2f, 22f, 4.5f, 22f, 7.5f)
                curveTo(22f, 11.12f, 18.6f, 14.2f, 13.45f, 18.89f)
                close()
            }
        }.build()
    }

    val Folder: ImageVector by lazy {
        ImageVector.Builder("SideB.Folder", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(4f, 5f)
                horizontalLineTo(10f)
                lineTo(12f, 7.5f)
                horizontalLineTo(20f)
                curveTo(20.55f, 7.5f, 21f, 7.95f, 21f, 8.5f)
                verticalLineTo(18.5f)
                curveTo(21f, 19.05f, 20.55f, 19.5f, 20f, 19.5f)
                horizontalLineTo(4f)
                curveTo(3.45f, 19.5f, 3f, 19.05f, 3f, 18.5f)
                verticalLineTo(6f)
                curveTo(3f, 5.45f, 3.45f, 5f, 4f, 5f)
                close()
            }
        }.build()
    }

    val FolderOpen: ImageVector by lazy {
        ImageVector.Builder("SideB.FolderOpen", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 6.5f)
                curveTo(3f, 5.95f, 3.45f, 5.5f, 4f, 5.5f)
                horizontalLineTo(9.5f)
                lineTo(11.5f, 7.8f)
                horizontalLineTo(19.5f)
                curveTo(20.05f, 7.8f, 20.5f, 8.25f, 20.5f, 8.8f)
                verticalLineTo(10.5f)
                moveTo(3f, 10.5f)
                lineTo(4.6f, 18.5f)
                curveTo(4.72f, 19.08f, 5.23f, 19.5f, 5.82f, 19.5f)
                horizontalLineTo(18.8f)
                curveTo(19.38f, 19.5f, 19.88f, 19.1f, 20.02f, 18.54f)
                lineTo(21.6f, 11.5f)
                curveTo(21.74f, 10.94f, 21.32f, 10.5f, 20.74f, 10.5f)
                horizontalLineTo(3f)
                close()
            }
        }.build()
    }

    val GraphicEq: ImageVector by lazy {
        ImageVector.Builder("SideB.GraphicEq", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 10.5f)
                verticalLineTo(13.5f)
                moveTo(8f, 7f)
                verticalLineTo(17f)
                moveTo(12f, 4.5f)
                verticalLineTo(19.5f)
                moveTo(16f, 7.5f)
                verticalLineTo(16.5f)
                moveTo(20f, 10f)
                verticalLineTo(14f)
            }
        }.build()
    }

    val Info: ImageVector by lazy {
        ImageVector.Builder("SideB.Info", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, false, 12f, 21f)
                arcTo(9f, 9f, 0f, true, false, 12f, 3f)
                close()
                moveTo(12f, 10.5f)
                verticalLineTo(16.5f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 7.3f)
                arcTo(1.1f, 1.1f, 0f, true, false, 12f, 9.5f)
                arcTo(1.1f, 1.1f, 0f, true, false, 12f, 7.3f)
                close()
            }
        }.build()
    }

    val KeyboardArrowDown: ImageVector by lazy {
        ImageVector.Builder("SideB.KeyboardArrowDown", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.5f, 9.5f)
                lineTo(12f, 15f)
                lineTo(17.5f, 9.5f)
            }
        }.build()
    }

    val MoreVert: ImageVector by lazy {
        ImageVector.Builder("SideB.MoreVert", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 5f)
                arcTo(1.6f, 1.6f, 0f, true, false, 12f, 8.2f)
                arcTo(1.6f, 1.6f, 0f, true, false, 12f, 5f)
                close()
                moveTo(12f, 10.4f)
                arcTo(1.6f, 1.6f, 0f, true, false, 12f, 13.6f)
                arcTo(1.6f, 1.6f, 0f, true, false, 12f, 10.4f)
                close()
                moveTo(12f, 15.8f)
                arcTo(1.6f, 1.6f, 0f, true, false, 12f, 19f)
                arcTo(1.6f, 1.6f, 0f, true, false, 12f, 15.8f)
                close()
            }
        }.build()
    }

    val MusicNote: ImageVector by lazy {
        ImageVector.Builder("SideB.MusicNote", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10f, 17.5f)
                verticalLineTo(5.5f)
                lineTo(18.5f, 4f)
                verticalLineTo(15.5f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(7.5f, 17.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 12.5f, 17.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 7.5f, 17.5f)
                close()
                moveTo(16f, 15.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 21f, 15.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 16f, 15.5f)
                close()
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder("SideB.Pause", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6.5f, 5f)
                horizontalLineTo(10.2f)
                verticalLineTo(19f)
                horizontalLineTo(6.5f)
                close()
                moveTo(13.8f, 5f)
                horizontalLineTo(17.5f)
                verticalLineTo(19f)
                horizontalLineTo(13.8f)
                close()
            }
        }.build()
    }

    val PlayArrow: ImageVector by lazy {
        ImageVector.Builder("SideB.PlayArrow", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(7.5f, 5.2f)
                lineTo(19.2f, 12f)
                lineTo(7.5f, 18.8f)
                close()
            }
        }.build()
    }

    val PlaylistAdd: ImageVector by lazy {
        ImageVector.Builder("SideB.PlaylistAdd", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(15f)
                moveTo(4f, 12f)
                horizontalLineTo(15f)
                moveTo(4f, 17f)
                horizontalLineTo(11f)
                moveTo(17.5f, 14f)
                verticalLineTo(20f)
                moveTo(14.5f, 17f)
                horizontalLineTo(20.5f)
            }
        }.build()
    }

    val PlaylistPlay: ImageVector by lazy {
        ImageVector.Builder("SideB.PlaylistPlay", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(16f)
                moveTo(4f, 12f)
                horizontalLineTo(16f)
                moveTo(4f, 17f)
                horizontalLineTo(11f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(14.5f, 13.5f)
                lineTo(20.5f, 17f)
                lineTo(14.5f, 20.5f)
                close()
            }
        }.build()
    }

    val QueueMusic: ImageVector by lazy {
        ImageVector.Builder("SideB.QueueMusic", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 6.5f)
                horizontalLineTo(16f)
                moveTo(4f, 11.5f)
                horizontalLineTo(16f)
                moveTo(4f, 16.5f)
                horizontalLineTo(11.5f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16.5f, 17.5f)
                verticalLineTo(11.5f)
                lineTo(20.5f, 10.5f)
                verticalLineTo(16.5f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(15.2f, 17.5f)
                arcTo(1.3f, 1.3f, 0f, true, false, 17.8f, 17.5f)
                arcTo(1.3f, 1.3f, 0f, true, false, 15.2f, 17.5f)
                close()
                moveTo(19.2f, 16.5f)
                arcTo(1.3f, 1.3f, 0f, true, false, 21.8f, 16.5f)
                arcTo(1.3f, 1.3f, 0f, true, false, 19.2f, 16.5f)
                close()
            }
        }.build()
    }

    val Refresh: ImageVector by lazy {
        ImageVector.Builder("SideB.Refresh", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19.5f, 12f)
                arcTo(7.5f, 7.5f, 0f, true, true, 17.2f, 6.6f)
                moveTo(19.5f, 5f)
                verticalLineTo(9.5f)
                horizontalLineTo(15f)
            }
        }.build()
    }

    val Repeat: ImageVector by lazy {
        ImageVector.Builder("SideB.Repeat", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(17f, 4.5f)
                lineTo(20f, 7.5f)
                lineTo(17f, 10.5f)
                moveTo(20f, 7.5f)
                horizontalLineTo(7f)
                curveTo(5.3f, 7.5f, 4f, 8.8f, 4f, 10.5f)
                verticalLineTo(12f)
                moveTo(7f, 19.5f)
                lineTo(4f, 16.5f)
                lineTo(7f, 13.5f)
                moveTo(4f, 16.5f)
                horizontalLineTo(17f)
                curveTo(18.7f, 16.5f, 20f, 15.2f, 20f, 13.5f)
                verticalLineTo(12f)
            }
        }.build()
    }

    val RepeatOne: ImageVector by lazy {
        ImageVector.Builder("SideB.RepeatOne", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(17f, 4.5f)
                lineTo(20f, 7.5f)
                lineTo(17f, 10.5f)
                moveTo(20f, 7.5f)
                horizontalLineTo(7f)
                curveTo(5.3f, 7.5f, 4f, 8.8f, 4f, 10.5f)
                verticalLineTo(12f)
                moveTo(7f, 19.5f)
                lineTo(4f, 16.5f)
                lineTo(7f, 13.5f)
                moveTo(4f, 16.5f)
                horizontalLineTo(17f)
                curveTo(18.7f, 16.5f, 20f, 15.2f, 20f, 13.5f)
                verticalLineTo(12f)
                moveTo(10.8f, 10.6f)
                lineTo(12.3f, 9.5f)
                verticalLineTo(14.5f)
            }
        }.build()
    }

    val Search: ImageVector by lazy {
        ImageVector.Builder("SideB.Search", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(11f, 4.5f)
                arcTo(6.5f, 6.5f, 0f, true, false, 11f, 17.5f)
                arcTo(6.5f, 6.5f, 0f, true, false, 11f, 4.5f)
                close()
                moveTo(16f, 16f)
                lineTo(20.5f, 20.5f)
            }
        }.build()
    }

    val Share: ImageVector by lazy {
        ImageVector.Builder("SideB.Share", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16.5f, 5.5f)
                lineTo(8.5f, 10.5f)
                lineTo(16.5f, 18.5f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(17f, 3.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 17f, 8.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 17f, 3.5f)
                close()
                moveTo(7f, 9.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 7f, 14.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 7f, 9.5f)
                close()
                moveTo(17f, 15.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 17f, 20.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 17f, 15.5f)
                close()
            }
        }.build()
    }

    val Shuffle: ImageVector by lazy {
        ImageVector.Builder("SideB.Shuffle", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 6.5f)
                horizontalLineTo(8.2f)
                lineTo(15.8f, 17.5f)
                horizontalLineTo(20f)
                moveTo(17.5f, 4.5f)
                lineTo(20f, 6.5f)
                lineTo(17.5f, 8.5f)
                moveTo(20f, 6.5f)
                horizontalLineTo(15.8f)
                lineTo(13.8f, 9.4f)
                moveTo(4f, 17.5f)
                horizontalLineTo(8.2f)
                lineTo(10.2f, 14.6f)
                moveTo(17.5f, 15.5f)
                lineTo(20f, 17.5f)
                lineTo(17.5f, 19.5f)
            }
        }.build()
    }

    val SkipNext: ImageVector by lazy {
        ImageVector.Builder("SideB.SkipNext", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(5.5f, 6f)
                lineTo(15.5f, 12f)
                lineTo(5.5f, 18f)
                close()
                moveTo(17f, 6f)
                horizontalLineTo(19.5f)
                verticalLineTo(18f)
                horizontalLineTo(17f)
                close()
            }
        }.build()
    }

    val SkipPrevious: ImageVector by lazy {
        ImageVector.Builder("SideB.SkipPrevious", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(18.5f, 6f)
                lineTo(8.5f, 12f)
                lineTo(18.5f, 18f)
                close()
                moveTo(4.5f, 6f)
                horizontalLineTo(7f)
                verticalLineTo(18f)
                horizontalLineTo(4.5f)
                close()
            }
        }.build()
    }

    val SwapVert: ImageVector by lazy {
        ImageVector.Builder("SideB.SwapVert", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(8.5f, 4.5f)
                verticalLineTo(17.5f)
                moveTo(5.5f, 7.5f)
                lineTo(8.5f, 4.5f)
                lineTo(11.5f, 7.5f)
                moveTo(15.5f, 19.5f)
                verticalLineTo(6.5f)
                moveTo(12.5f, 16.5f)
                lineTo(15.5f, 19.5f)
                lineTo(18.5f, 16.5f)
            }
        }.build()
    }

    val Tune: ImageVector by lazy {
        ImageVector.Builder("SideB.Tune", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(10f)
                moveTo(14f, 7f)
                horizontalLineTo(20f)
                moveTo(4f, 12f)
                horizontalLineTo(14f)
                moveTo(18f, 12f)
                horizontalLineTo(20f)
                moveTo(4f, 17f)
                horizontalLineTo(7f)
                moveTo(11f, 17f)
                horizontalLineTo(20f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f
            ) {
                moveTo(12f, 5.2f)
                arcTo(1.8f, 1.8f, 0f, true, false, 12f, 8.8f)
                arcTo(1.8f, 1.8f, 0f, true, false, 12f, 5.2f)
                close()
                moveTo(16f, 10.2f)
                arcTo(1.8f, 1.8f, 0f, true, false, 16f, 13.8f)
                arcTo(1.8f, 1.8f, 0f, true, false, 16f, 10.2f)
                close()
                moveTo(9f, 15.2f)
                arcTo(1.8f, 1.8f, 0f, true, false, 9f, 18.8f)
                arcTo(1.8f, 1.8f, 0f, true, false, 9f, 15.2f)
                close()
            }
        }.build()
    }

    val VisibilityOff: ImageVector by lazy {
        ImageVector.Builder("SideB.VisibilityOff", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 12f)
                curveTo(5.6f, 8.2f, 8.6f, 6.5f, 12f, 6.5f)
                curveTo(15.4f, 6.5f, 18.4f, 8.2f, 20.5f, 12f)
                curveTo(18.4f, 15.8f, 15.4f, 17.5f, 12f, 17.5f)
                curveTo(8.6f, 17.5f, 5.6f, 15.8f, 3.5f, 12f)
                close()
                moveTo(4.5f, 4.5f)
                lineTo(19.5f, 19.5f)
            }
        }.build()
    }

    val Add: ImageVector by lazy {
        ImageVector.Builder("SideB.Add", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }.build()
    }

    val Edit: ImageVector by lazy {
        ImageVector.Builder("SideB.Edit", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 20f)
                lineTo(8.2f, 19f)
                lineTo(18.8f, 8.4f)
                curveTo(19.5f, 7.7f, 19.5f, 6.5f, 18.8f, 5.8f)
                lineTo(18.2f, 5.2f)
                curveTo(17.5f, 4.5f, 16.3f, 4.5f, 15.6f, 5.2f)
                lineTo(5f, 15.8f)
                close()
                moveTo(13.8f, 7f)
                lineTo(17f, 10.2f)
            }
        }.build()
    }

    val Bedtime: ImageVector by lazy {
        ImageVector.Builder("SideB.Bedtime", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19.5f, 14.8f)
                arcTo(7.5f, 7.5f, 0f, true, true, 9.2f, 4.5f)
                arcTo(6.0f, 6.0f, 0f, false, false, 19.5f, 14.8f)
                close()
            }
        }.build()
    }

    val Speed: ImageVector by lazy {
        ImageVector.Builder("SideB.Speed", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.2f, 16.8f)
                arcTo(8.5f, 8.5f, 0f, true, true, 19.8f, 16.8f)
                moveTo(12f, 14.5f)
                lineTo(16.2f, 9.8f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 13.0f)
                arcTo(1.5f, 1.5f, 0f, true, false, 12f, 16.0f)
                arcTo(1.5f, 1.5f, 0f, true, false, 12f, 13.0f)
                close()
            }
        }.build()
    }

    val Equalizer: ImageVector by lazy {
        ImageVector.Builder("SideB.Equalizer", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6.5f, 4.5f)
                verticalLineTo(9.5f)
                moveTo(6.5f, 14.5f)
                verticalLineTo(19.5f)
                moveTo(12f, 4.5f)
                verticalLineTo(13.5f)
                moveTo(12f, 18.5f)
                verticalLineTo(19.5f)
                moveTo(17.5f, 4.5f)
                verticalLineTo(6.5f)
                moveTo(17.5f, 11.5f)
                verticalLineTo(19.5f)
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f
            ) {
                moveTo(6.5f, 10.2f)
                arcTo(1.8f, 1.8f, 0f, true, false, 6.5f, 13.8f)
                arcTo(1.8f, 1.8f, 0f, true, false, 6.5f, 10.2f)
                close()
                moveTo(12f, 14.2f)
                arcTo(1.8f, 1.8f, 0f, true, false, 12f, 17.8f)
                arcTo(1.8f, 1.8f, 0f, true, false, 12f, 14.2f)
                close()
                moveTo(17.5f, 7.2f)
                arcTo(1.8f, 1.8f, 0f, true, false, 17.5f, 10.8f)
                arcTo(1.8f, 1.8f, 0f, true, false, 17.5f, 7.2f)
                close()
            }
        }.build()
    }

    val History: ImageVector by lazy {
        ImageVector.Builder("SideB.History", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.0f, 7.5f)
                arcTo(7.5f, 7.5f, 0f, true, true, 4.5f, 12.0f)
                moveTo(5.6f, 4.5f)
                verticalLineTo(8.3f)
                horizontalLineTo(9.4f)
                moveTo(12f, 8.2f)
                verticalLineTo(12.2f)
                lineTo(14.8f, 13.8f)
            }
        }.build()
    }

    val BarChart: ImageVector by lazy {
        ImageVector.Builder("SideB.BarChart", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4.5f, 19.5f)
                horizontalLineTo(19.5f)
                moveTo(7.5f, 16.5f)
                verticalLineTo(11.5f)
                moveTo(12f, 16.5f)
                verticalLineTo(5.5f)
                moveTo(16.5f, 16.5f)
                verticalLineTo(8.5f)
            }
        }.build()
    }

    val Contrast: ImageVector by lazy {
        ImageVector.Builder("SideB.Contrast", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, false, 12f, 20.5f)
                arcTo(8.5f, 8.5f, 0f, true, false, 12f, 3.5f)
                close()
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, false, true, 12f, 20.5f)
                close()
            }
        }.build()
    }

    val Palette: ImageVector by lazy {
        ImageVector.Builder("SideB.Palette", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                curveTo(7.3f, 3.5f, 3.5f, 7.1f, 3.5f, 11.7f)
                curveTo(3.5f, 16.4f, 7.3f, 20.2f, 12f, 20.2f)
                curveTo(13.4f, 20.2f, 14.3f, 19.3f, 14.3f, 18.1f)
                curveTo(14.3f, 17.5f, 14.0f, 17.0f, 13.7f, 16.6f)
                curveTo(13.4f, 16.2f, 13.3f, 15.8f, 13.5f, 15.3f)
                curveTo(13.8f, 14.8f, 14.3f, 14.5f, 14.9f, 14.5f)
                horizontalLineTo(16.6f)
                curveTo(18.8f, 14.5f, 20.5f, 12.9f, 20.5f, 10.8f)
                curveTo(20.5f, 6.7f, 16.7f, 3.5f, 12f, 3.5f)
                close()
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(7.5f, 10.6f)
                arcTo(1.2f, 1.2f, 0f, true, false, 7.5f, 13.0f)
                arcTo(1.2f, 1.2f, 0f, true, false, 7.5f, 10.6f)
                close()
                moveTo(9.8f, 7.1f)
                arcTo(1.2f, 1.2f, 0f, true, false, 9.8f, 9.5f)
                arcTo(1.2f, 1.2f, 0f, true, false, 9.8f, 7.1f)
                close()
                moveTo(14.2f, 7.1f)
                arcTo(1.2f, 1.2f, 0f, true, false, 14.2f, 9.5f)
                arcTo(1.2f, 1.2f, 0f, true, false, 14.2f, 7.1f)
                close()
                moveTo(16.5f, 10.2f)
                arcTo(1.2f, 1.2f, 0f, true, false, 16.5f, 12.6f)
                arcTo(1.2f, 1.2f, 0f, true, false, 16.5f, 10.2f)
                close()
            }
        }.build()
    }

    val Globe: ImageVector by lazy {
        ImageVector.Builder("SideB.Globe", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.2f)
                arcTo(8.8f, 8.8f, 0f, true, false, 12f, 20.8f)
                arcTo(8.8f, 8.8f, 0f, true, false, 12f, 3.2f)
                close()
                moveTo(3.5f, 12f)
                horizontalLineTo(20.5f)
                moveTo(12f, 3.2f)
                curveTo(14.6f, 5.6f, 15.8f, 8.6f, 15.8f, 12f)
                curveTo(15.8f, 15.4f, 14.6f, 18.4f, 12f, 20.8f)
                curveTo(9.4f, 18.4f, 8.2f, 15.4f, 8.2f, 12f)
                curveTo(8.2f, 8.6f, 9.4f, 5.6f, 12f, 3.2f)
            }
        }.build()
    }

    val Download: ImageVector by lazy {
        ImageVector.Builder("SideB.Download", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 4f)
                verticalLineTo(15.2f)
                moveTo(7.5f, 11f)
                lineTo(12f, 15.5f)
                lineTo(16.5f, 11f)
                moveTo(5f, 19.2f)
                horizontalLineTo(19f)
            }
        }.build()
    }
}
