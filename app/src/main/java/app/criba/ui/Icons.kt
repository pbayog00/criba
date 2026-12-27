package app.criba.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Iconos de trazo propios, para que todos compartan grosor. */
object Icons {
    val Back = icon("M15 5l-7 7l7 7")
    val Undo = icon("M9 6L4 11L9 16 M4 11H14A5 5 0 0 1 14 21H11")
    val Trash = icon("M4 7H20 M9 7V4H15V7 M6 7L7 20H17L18 7 M10 11V16 M14 11V16")
    val Heart = icon("M12 20C5 15 3.5 12 3.5 9A4.3 4.3 0 0 1 12 7.5A4.3 4.3 0 0 1 20.5 9C20.5 12 19 15 12 20Z")
    val Star = icon("M12 3.5L14.6 9L20.5 9.7L16.1 13.8L17.3 19.7L12 16.7L6.7 19.7L7.9 13.8L3.5 9.7L9.4 9Z")
    val Later = icon("M12 3.5A8.5 8.5 0 1 1 11.99 3.5Z M12 7.5V12L15 14")
    val Sound = icon("M4 9.5V14.5H7.5L12 18.5V5.5L7.5 9.5Z M15.5 9A4 4 0 0 1 15.5 15 M18 6.5A7.5 7.5 0 0 1 18 17.5")
    val Muted = icon("M4 9.5V14.5H7.5L12 18.5V5.5L7.5 9.5Z M16 9.5L21 14.5 M21 9.5L16 14.5")
    val Play = icon("M8 5.5V18.5L18.5 12Z")
    val Next = icon("M9 5l7 7l-7 7")
    val Close = icon("M6 6L18 18 M18 6L6 18")
    val Open = icon("M13 4.5H19.5V11 M19.5 4.5L11 13 M10 5.5H5.5V18.5H18.5V14")
    val Check = icon("M5 12.5L10 17.5L19.5 7")

    private fun icon(path: String): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}
