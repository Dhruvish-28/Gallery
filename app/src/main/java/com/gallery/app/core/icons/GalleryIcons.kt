package com.gallery.app.core.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Original Material Symbols Rounded-style 24dp vector icons.
 * Keeps APK slim without pulling in deprecated material-icons-extended.
 */
object GalleryIcons {
    private fun symbol(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        width: Float = 1.9f,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    val Timeline: ImageVector by lazy {
        symbol("Timeline") {
            // Back photo card edge peeking cleanly top-right
            strokePath(1.8f) {
                moveTo(7.2f, 3.6f)
                lineTo(17.8f, 3.6f)
                curveTo(19.4f, 3.6f, 20.4f, 4.6f, 20.4f, 6.2f)
                lineTo(20.4f, 16.8f)
            }
            // Front rounded photo card with smooth mountain & sun
            strokePath(1.9f) {
                moveTo(6.2f, 6.4f)
                lineTo(14.8f, 6.4f)
                curveTo(16.4f, 6.4f, 17.6f, 7.6f, 17.6f, 9.2f)
                lineTo(17.6f, 17.8f)
                curveTo(17.6f, 19.4f, 16.4f, 20.6f, 14.8f, 20.6f)
                lineTo(6.2f, 20.6f)
                curveTo(4.6f, 20.6f, 3.4f, 19.4f, 3.4f, 17.8f)
                lineTo(3.4f, 9.2f)
                curveTo(3.4f, 7.6f, 4.6f, 6.4f, 6.2f, 6.4f)
                close()
                // Smooth curved hill landscape
                moveTo(3.8f, 17.2f)
                lineTo(7.6f, 13.0f)
                curveTo(8.3f, 12.2f, 9.3f, 12.2f, 10.0f, 13.0f)
                lineTo(11.6f, 14.8f)
                lineTo(13.2f, 13.2f)
                curveTo(13.8f, 12.6f, 14.6f, 12.7f, 15.2f, 13.3f)
                lineTo(17.3f, 16.0f)
            }
            // Crisp sun dot
            path(
                fill = SolidColor(Color.Black),
                stroke = null,
            ) {
                moveTo(7.8f, 9.6f)
                arcTo(1.15f, 1.15f, 0f, true, true, 7.79f, 9.6f)
                close()
            }
        }
    }

    val Collections: ImageVector by lazy {
        symbol("Collections") {
            // Layered album stack bar above folder
            strokePath(1.8f) {
                moveTo(6.2f, 4.5f)
                lineTo(17.8f, 4.5f)
            }
            // Rounded folder / album container with smooth tab & inner crease
            strokePath(1.9f) {
                moveTo(3.5f, 9.2f)
                curveTo(3.5f, 7.8f, 4.6f, 6.8f, 6.0f, 6.8f)
                lineTo(9.4f, 6.8f)
                curveTo(10.1f, 6.8f, 10.6f, 7.1f, 11.1f, 7.7f)
                lineTo(12.2f, 8.9f)
                lineTo(18.0f, 8.9f)
                curveTo(19.4f, 8.9f, 20.5f, 10.0f, 20.5f, 11.4f)
                lineTo(20.5f, 17.6f)
                curveTo(20.5f, 19.0f, 19.4f, 20.1f, 18.0f, 20.1f)
                lineTo(6.0f, 20.1f)
                curveTo(4.6f, 20.1f, 3.5f, 19.0f, 3.5f, 17.6f)
                close()
                // Subtle inner album divider line
                moveTo(7.2f, 13.8f)
                lineTo(16.8f, 13.8f)
            }
        }
    }

    val Studio: ImageVector by lazy {
        symbol("Studio") {
            strokePath {
                moveTo(11f, 3.5f); lineTo(12.9f, 9.1f); lineTo(18.5f, 11f)
                lineTo(12.9f, 12.9f); lineTo(11f, 18.5f); lineTo(9.1f, 12.9f)
                lineTo(3.5f, 11f); lineTo(9.1f, 9.1f); close()
                moveTo(18.4f, 15.8f); lineTo(19.1f, 17.9f); lineTo(21.2f, 18.6f)
                lineTo(19.1f, 19.3f); lineTo(18.4f, 21.4f); lineTo(17.7f, 19.3f)
                lineTo(15.6f, 18.6f); lineTo(17.7f, 17.9f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        symbol("Search") {
            strokePath(2f) {
                moveTo(10.8f, 4.5f)
                arcTo(6.3f, 6.3f, 0f, true, true, 10.79f, 4.5f)
                moveTo(15.6f, 15.6f); lineTo(20f, 20f)
            }
        }
    }

    val GridLayout: ImageVector by lazy {
        symbol("GridLayout") {
            strokePath {
                moveTo(4f, 4f); lineTo(10.4f, 4f); lineTo(10.4f, 10.4f); lineTo(4f, 10.4f); close()
                moveTo(13.6f, 4f); lineTo(20f, 4f); lineTo(20f, 10.4f); lineTo(13.6f, 10.4f); close()
                moveTo(4f, 13.6f); lineTo(10.4f, 13.6f); lineTo(10.4f, 20f); lineTo(4f, 20f); close()
                moveTo(13.6f, 13.6f); lineTo(20f, 13.6f); lineTo(20f, 20f); lineTo(13.6f, 20f); close()
            }
        }
    }

    val MosaicLayout: ImageVector by lazy {
        symbol("MosaicLayout") {
            strokePath {
                moveTo(4f, 4f); lineTo(10.5f, 4f); lineTo(10.5f, 13.5f); lineTo(4f, 13.5f); close()
                moveTo(13.5f, 4f); lineTo(20f, 4f); lineTo(20f, 9.2f); lineTo(13.5f, 9.2f); close()
                moveTo(4f, 16.5f); lineTo(10.5f, 16.5f); lineTo(10.5f, 20f); lineTo(4f, 20f); close()
                moveTo(13.5f, 12.2f); lineTo(20f, 12.2f); lineTo(20f, 20f); lineTo(13.5f, 20f); close()
            }
        }
    }

    val Sort: ImageVector by lazy {
        symbol("Sort") {
            strokePath(2f) {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(7f, 12f); lineTo(17f, 12f)
                moveTo(10f, 17f); lineTo(14f, 17f)
            }
        }
    }

    val Check: ImageVector by lazy {
        symbol("Check") {
            strokePath(2.6f) {
                moveTo(5.2f, 12.4f); lineTo(9.8f, 17f); lineTo(19f, 7.6f)
            }
        }
    }

    val Close: ImageVector by lazy {
        symbol("Close") {
            strokePath(2.1f) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val Share: ImageVector by lazy {
        symbol("Share") {
            strokePath {
                moveTo(12f, 3.8f); lineTo(12f, 15f)
                moveTo(8f, 7.8f); lineTo(12f, 3.8f); lineTo(16f, 7.8f)
                moveTo(5f, 12.8f); lineTo(5f, 18.2f)
                curveTo(5f, 19.2f, 5.8f, 20f, 6.8f, 20f)
                lineTo(17.2f, 20f); curveTo(18.2f, 20f, 19f, 19.2f, 19f, 18.2f)
                lineTo(19f, 12.8f)
            }
        }
    }

    val SelectAll: ImageVector by lazy {
        symbol("SelectAll") {
            strokePath {
                moveTo(4f, 6.2f); curveTo(4f, 5f, 5f, 4f, 6.2f, 4f); lineTo(17.8f, 4f)
                curveTo(19f, 4f, 20f, 5f, 20f, 6.2f); lineTo(20f, 17.8f)
                curveTo(20f, 19f, 19f, 20f, 17.8f, 20f); lineTo(6.2f, 20f)
                curveTo(5f, 20f, 4f, 19f, 4f, 17.8f); close()
                moveTo(8.2f, 12.2f); lineTo(10.8f, 14.8f); lineTo(16f, 9.5f)
            }
        }
    }

    val PlayFilled: ImageVector by lazy {
        symbol("PlayFilled") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
                moveTo(8f, 5.8f); lineTo(18.5f, 12f); lineTo(8f, 18.2f); close()
            }
        }
    }

    val PauseFilled: ImageVector by lazy {
        symbol("PauseFilled") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.5f, 5f); lineTo(10.5f, 5f); lineTo(10.5f, 19f); lineTo(6.5f, 19f); close()
                moveTo(13.5f, 5f); lineTo(17.5f, 5f); lineTo(17.5f, 19f); lineTo(13.5f, 19f); close()
            }
        }
    }

    val Sun: ImageVector by lazy {
        symbol("Sun") {
            strokePath {
                moveTo(12f, 8f); arcTo(4f, 4f, 0f, true, true, 11.99f, 8f)
                moveTo(12f, 2.8f); lineTo(12f, 4.6f)
                moveTo(12f, 19.4f); lineTo(12f, 21.2f)
                moveTo(2.8f, 12f); lineTo(4.6f, 12f)
                moveTo(19.4f, 12f); lineTo(21.2f, 12f)
                moveTo(5.5f, 5.5f); lineTo(6.8f, 6.8f)
                moveTo(17.2f, 17.2f); lineTo(18.5f, 18.5f)
                moveTo(18.5f, 5.5f); lineTo(17.2f, 6.8f)
                moveTo(6.8f, 17.2f); lineTo(5.5f, 18.5f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        symbol("Moon") {
            strokePath {
                moveTo(19.4f, 14.9f)
                arcTo(7.8f, 7.8f, 0f, true, true, 9.1f, 4.6f)
                arcTo(6.2f, 6.2f, 0f, false, false, 19.4f, 14.9f)
                close()
            }
        }
    }

    val Contrast: ImageVector by lazy {
        symbol("Contrast") {
            strokePath {
                moveTo(12f, 3.8f); arcTo(8.2f, 8.2f, 0f, true, true, 11.99f, 3.8f)
                moveTo(12f, 3.8f); lineTo(12f, 20.2f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3.8f); arcTo(8.2f, 8.2f, 0f, false, true, 12f, 20.2f); close()
            }
        }
    }

    val ArrowUp: ImageVector by lazy {
        symbol("ArrowUp") {
            strokePath(2f) {
                moveTo(12f, 19f); lineTo(12f, 5.5f)
                moveTo(7f, 10.5f); lineTo(12f, 5.5f); lineTo(17f, 10.5f)
            }
        }
    }

    val ArrowDown: ImageVector by lazy {
        symbol("ArrowDown") {
            strokePath(2f) {
                moveTo(12f, 5f); lineTo(12f, 18.5f)
                moveTo(7f, 13.5f); lineTo(12f, 18.5f); lineTo(17f, 13.5f)
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        symbol("ArrowBack") {
            strokePath(2.1f) {
                moveTo(19f, 12f); lineTo(5.5f, 12f)
                moveTo(11f, 6.5f); lineTo(5.5f, 12f); lineTo(11f, 17.5f)
            }
        }
    }

    val FavoriteBorder: ImageVector by lazy {
        symbol("FavoriteBorder") {
            strokePath {
                moveTo(12f, 19.6f)
                curveTo(12f, 19.6f, 4.2f, 14.5f, 4.2f, 8.9f)
                curveTo(4.2f, 6.2f, 6.3f, 4.4f, 8.7f, 4.4f)
                curveTo(10.2f, 4.4f, 11.4f, 5.2f, 12f, 6.3f)
                curveTo(12.6f, 5.2f, 13.8f, 4.4f, 15.3f, 4.4f)
                curveTo(17.7f, 4.4f, 19.8f, 6.2f, 19.8f, 8.9f)
                curveTo(19.8f, 14.5f, 12f, 19.6f, 12f, 19.6f)
                close()
            }
        }
    }

    val FavoriteFilled: ImageVector by lazy {
        symbol("FavoriteFilled") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 19.6f)
                curveTo(12f, 19.6f, 4.2f, 14.5f, 4.2f, 8.9f)
                curveTo(4.2f, 6.2f, 6.3f, 4.4f, 8.7f, 4.4f)
                curveTo(10.2f, 4.4f, 11.4f, 5.2f, 12f, 6.3f)
                curveTo(12.6f, 5.2f, 13.8f, 4.4f, 15.3f, 4.4f)
                curveTo(17.7f, 4.4f, 19.8f, 6.2f, 19.8f, 8.9f)
                curveTo(19.8f, 14.5f, 12f, 19.6f, 12f, 19.6f)
                close()
            }
        }
    }

    val Delete: ImageVector by lazy {
        symbol("Delete") {
            strokePath {
                moveTo(4.5f, 7f); lineTo(19.5f, 7f)
                moveTo(9f, 7f); lineTo(9f, 4.8f); lineTo(15f, 4.8f); lineTo(15f, 7f)
                moveTo(6.8f, 7f); lineTo(7.6f, 19.2f)
                curveTo(7.7f, 20f, 8.3f, 20.5f, 9.1f, 20.5f)
                lineTo(14.9f, 20.5f); curveTo(15.7f, 20.5f, 16.3f, 20f, 16.4f, 19.2f)
                lineTo(17.2f, 7f)
                moveTo(10.2f, 11f); lineTo(10.2f, 16.5f)
                moveTo(13.8f, 11f); lineTo(13.8f, 16.5f)
            }
        }
    }

    val Info: ImageVector by lazy {
        symbol("Info") {
            strokePath {
                moveTo(12f, 3.8f); arcTo(8.2f, 8.2f, 0f, true, true, 11.99f, 3.8f)
                moveTo(12f, 11.2f); lineTo(12f, 16.2f)
                moveTo(12f, 8.1f); lineTo(12.05f, 8.1f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        symbol("Edit") {
            strokePath {
                moveTo(4.5f, 19.5f); lineTo(5.6f, 15.1f); lineTo(16.1f, 4.6f)
                curveTo(16.9f, 3.8f, 18.2f, 3.8f, 19f, 4.6f); lineTo(19.4f, 5f)
                curveTo(20.2f, 5.8f, 20.2f, 7.1f, 19.4f, 7.9f)
                lineTo(8.9f, 18.4f); close()
                moveTo(14.4f, 6.4f); lineTo(17.6f, 9.6f)
            }
        }
    }

    val VolumeUp: ImageVector by lazy {
        symbol("VolumeUp") {
            strokePath {
                moveTo(4.5f, 9.5f); lineTo(8.2f, 9.5f); lineTo(12.6f, 5.5f); lineTo(12.6f, 18.5f)
                lineTo(8.2f, 14.5f); lineTo(4.5f, 14.5f); close()
                moveTo(15.8f, 9.2f); curveTo(17f, 10.6f, 17f, 13.4f, 15.8f, 14.8f)
                moveTo(18.5f, 6.8f); curveTo(20.8f, 9.4f, 20.8f, 14.6f, 18.5f, 17.2f)
            }
        }
    }

    val VolumeOff: ImageVector by lazy {
        symbol("VolumeOff") {
            strokePath {
                moveTo(4.5f, 9.5f); lineTo(8.2f, 9.5f); lineTo(12.6f, 5.5f); lineTo(12.6f, 18.5f)
                lineTo(8.2f, 14.5f); lineTo(4.5f, 14.5f); close()
                moveTo(15.8f, 9.6f); lineTo(20.2f, 14.4f)
                moveTo(20.2f, 9.6f); lineTo(15.8f, 14.4f)
            }
        }
    }

    val Restore: ImageVector by lazy {
        symbol("Restore") {
            strokePath {
                moveTo(5.5f, 8.5f); lineTo(5.5f, 4.5f)
                moveTo(5.5f, 8.5f); lineTo(9.5f, 8.5f)
                moveTo(6.2f, 8.2f); arcTo(7.4f, 7.4f, 0f, true, true, 5.2f, 13.4f)
            }
        }
    }

    val Add: ImageVector by lazy {
        symbol("Add") {
            strokePath(2.2f) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    val Videocam: ImageVector by lazy {
        symbol("Videocam") {
            strokePath {
                moveTo(3.8f, 7.5f); curveTo(3.8f, 6.5f, 4.6f, 5.7f, 5.6f, 5.7f)
                lineTo(13.4f, 5.7f); curveTo(14.4f, 5.7f, 15.2f, 6.5f, 15.2f, 7.5f)
                lineTo(15.2f, 16.5f); curveTo(15.2f, 17.5f, 14.4f, 18.3f, 13.4f, 18.3f)
                lineTo(5.6f, 18.3f); curveTo(4.6f, 18.3f, 3.8f, 17.5f, 3.8f, 16.5f); close()
                moveTo(15.2f, 10.2f); lineTo(20.2f, 7.4f); lineTo(20.2f, 16.6f); lineTo(15.2f, 13.8f)
            }
        }
    }

    val Screenshot: ImageVector by lazy {
        symbol("Screenshot") {
            strokePath {
                moveTo(7f, 3.5f); lineTo(17f, 3.5f); curveTo(18f, 3.5f, 18.8f, 4.3f, 18.8f, 5.3f)
                lineTo(18.8f, 18.7f); curveTo(18.8f, 19.7f, 18f, 20.5f, 17f, 20.5f)
                lineTo(7f, 20.5f); curveTo(6f, 20.5f, 5.2f, 19.7f, 5.2f, 18.7f)
                lineTo(5.2f, 5.3f); curveTo(5.2f, 4.3f, 6f, 3.5f, 7f, 3.5f); close()
                moveTo(8.5f, 9f); lineTo(8.5f, 7f); lineTo(10.5f, 7f)
                moveTo(15.5f, 15f); lineTo(15.5f, 17f); lineTo(13.5f, 17f)
            }
        }
    }

    val Crop: ImageVector by lazy {
        symbol("Crop") {
            strokePath {
                moveTo(7.2f, 3.5f); lineTo(7.2f, 16.8f); lineTo(20.5f, 16.8f)
                moveTo(3.5f, 7.2f); lineTo(16.8f, 7.2f); lineTo(16.8f, 20.5f)
            }
        }
    }

    val RotateRight: ImageVector by lazy {
        symbol("RotateRight") {
            strokePath {
                moveTo(19f, 4.5f); lineTo(19f, 9.2f); lineTo(14.3f, 9.2f)
                moveTo(18.6f, 9f); arcTo(7.6f, 7.6f, 0f, true, false, 19.2f, 14.5f)
            }
        }
    }

    val Flip: ImageVector by lazy {
        symbol("Flip") {
            strokePath {
                moveTo(12f, 3.5f); lineTo(12f, 20.5f)
                moveTo(8.8f, 6.2f); lineTo(4.2f, 17.8f); lineTo(8.8f, 17.8f); close()
                moveTo(15.2f, 6.2f); lineTo(19.8f, 17.8f); lineTo(15.2f, 17.8f); close()
            }
        }
    }

    val Tune: ImageVector by lazy {
        symbol("Tune") {
            strokePath {
                moveTo(4f, 7f); lineTo(9f, 7f); moveTo(13f, 7f); lineTo(20f, 7f)
                moveTo(11f, 5f); arcTo(2f, 2f, 0f, true, true, 10.99f, 5f)
                moveTo(4f, 12f); lineTo(14f, 12f); moveTo(18f, 12f); lineTo(20f, 12f)
                moveTo(16f, 10f); arcTo(2f, 2f, 0f, true, true, 15.99f, 10f)
                moveTo(4f, 17f); lineTo(7f, 17f); moveTo(11f, 17f); lineTo(20f, 17f)
                moveTo(9f, 15f); arcTo(2f, 2f, 0f, true, true, 8.99f, 15f)
            }
        }
    }

    val Filter: ImageVector by lazy {
        symbol("Filter") {
            strokePath {
                moveTo(12f, 4.4f); arcTo(4.6f, 4.6f, 0f, true, true, 11.99f, 4.4f)
                moveTo(8.6f, 10.6f); arcTo(4.6f, 4.6f, 0f, true, true, 8.59f, 10.6f)
                moveTo(15.4f, 10.6f); arcTo(4.6f, 4.6f, 0f, true, true, 15.39f, 10.6f)
            }
        }
    }

    val Undo: ImageVector by lazy {
        symbol("Undo") {
            strokePath {
                moveTo(8f, 9f); lineTo(4.2f, 9f); lineTo(4.2f, 5.2f)
                moveTo(4.5f, 9f); curveTo(7.2f, 5.2f, 13.4f, 4.6f, 17f, 7.6f)
                curveTo(20f, 10.2f, 20.4f, 15f, 17.5f, 18.2f)
            }
        }
    }

    val Redo: ImageVector by lazy {
        symbol("Redo") {
            strokePath {
                moveTo(16f, 9f); lineTo(19.8f, 9f); lineTo(19.8f, 5.2f)
                moveTo(19.5f, 9f); curveTo(16.8f, 5.2f, 10.6f, 4.6f, 7f, 7.6f)
                curveTo(4f, 10.2f, 3.6f, 15f, 6.5f, 18.2f)
            }
        }
    }

    val Download: ImageVector by lazy {
        symbol("Download") {
            strokePath {
                moveTo(12f, 4f); lineTo(12f, 15.2f)
                moveTo(7.8f, 11.2f); lineTo(12f, 15.2f); lineTo(16.2f, 11.2f)
                moveTo(5f, 19.2f); lineTo(19f, 19.2f)
            }
        }
    }

    val Collage: ImageVector by lazy {
        symbol("Collage") {
            strokePath {
                moveTo(4f, 4f); lineTo(11f, 4f); lineTo(11f, 20f); lineTo(4f, 20f); close()
                moveTo(13.8f, 4f); lineTo(20f, 4f); lineTo(20f, 11f); lineTo(13.8f, 11f); close()
                moveTo(13.8f, 13.8f); lineTo(20f, 13.8f); lineTo(20f, 20f); lineTo(13.8f, 20f); close()
            }
        }
    }

    val MusicNote: ImageVector by lazy {
        symbol("MusicNote") {
            strokePath {
                moveTo(10f, 17f); lineTo(10f, 5.8f); lineTo(19f, 4f); lineTo(19f, 15f)
                moveTo(7.6f, 15f); arcTo(2.4f, 2.4f, 0f, true, true, 7.59f, 15f)
                moveTo(16.6f, 13f); arcTo(2.4f, 2.4f, 0f, true, true, 16.59f, 13f)
            }
        }
    }

    val Slideshow: ImageVector by lazy {
        symbol("Slideshow") {
            strokePath {
                moveTo(3.8f, 5.5f); lineTo(20.2f, 5.5f); lineTo(20.2f, 16.5f); lineTo(3.8f, 16.5f); close()
                moveTo(10f, 8.6f); lineTo(15.2f, 11f); lineTo(10f, 13.4f); close()
                moveTo(8f, 19.5f); lineTo(16f, 19.5f)
            }
        }
    }

    val GifBadge: ImageVector by lazy {
        symbol("GifBadge") {
            strokePath {
                moveTo(3.8f, 6.2f); curveTo(3.8f, 5.1f, 4.7f, 4.2f, 5.8f, 4.2f)
                lineTo(18.2f, 4.2f); curveTo(19.3f, 4.2f, 20.2f, 5.1f, 20.2f, 6.2f)
                lineTo(20.2f, 17.8f); curveTo(20.2f, 18.9f, 19.3f, 19.8f, 18.2f, 19.8f)
                lineTo(5.8f, 19.8f); curveTo(4.7f, 19.8f, 3.8f, 18.9f, 3.8f, 17.8f); close()
                moveTo(10.2f, 10f); lineTo(8.2f, 10f); lineTo(8.2f, 14f); lineTo(10.2f, 14f); lineTo(10.2f, 12.2f); lineTo(9.3f, 12.2f)
                moveTo(12.2f, 10f); lineTo(12.2f, 14f)
                moveTo(14.4f, 14f); lineTo(14.4f, 10f); lineTo(16.6f, 10f)
                moveTo(14.4f, 12f); lineTo(16f, 12f)
            }
        }
    }

    val Resize: ImageVector by lazy {
        symbol("Resize") {
            strokePath {
                moveTo(4f, 10f); lineTo(4f, 4f); lineTo(10f, 4f)
                moveTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f)
                moveTo(4.5f, 4.5f); lineTo(9.8f, 9.8f)
                moveTo(19.5f, 19.5f); lineTo(14.2f, 14.2f)
            }
        }
    }

    val MoreVert: ImageVector by lazy {
        symbol("MoreVert") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 5.2f); arcTo(1.5f, 1.5f, 0f, true, true, 11.99f, 5.2f)
                moveTo(12f, 10.5f); arcTo(1.5f, 1.5f, 0f, true, true, 11.99f, 10.5f)
                moveTo(12f, 15.8f); arcTo(1.5f, 1.5f, 0f, true, true, 11.99f, 15.8f)
            }
        }
    }

    val History: ImageVector by lazy {
        symbol("History") {
            strokePath {
                moveTo(12f, 4f); arcTo(8f, 8f, 0f, true, true, 5.2f, 16.2f)
                moveTo(12f, 8f); lineTo(12f, 12.2f); lineTo(15f, 13.8f)
            }
        }
    }
}
