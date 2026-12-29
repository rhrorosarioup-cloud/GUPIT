package com.group5.gupit.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight monochrome 24dp vector icons built inline to avoid external icon library weight.
 */
object GupitIcons {
    private var _home: ImageVector? = null
    private var _scan: ImageVector? = null
    private var _saved: ImageVector? = null

    val Home: ImageVector
        get() = _home ?: buildStrokeIcon("GupitHome") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 10.5f)
                lineTo(12f, 3.5f)
                lineTo(20.5f, 10.5f)
                moveTo(5.5f, 9.2f)
                lineTo(5.5f, 20f)
                lineTo(18.5f, 20f)
                lineTo(18.5f, 9.2f)
                moveTo(9.75f, 20f)
                lineTo(9.75f, 14f)
                lineTo(14.25f, 14f)
                lineTo(14.25f, 20f)
            }
        }.also { _home = it }

    val Scan: ImageVector
        get() = _scan ?: buildStrokeIcon("GupitScan") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Top-left corner
                moveTo(4f, 8.5f)
                lineTo(4f, 5f)
                quadTo(4f, 4f, 5f, 4f)
                lineTo(8.5f, 4f)
                // Top-right corner
                moveTo(15.5f, 4f)
                lineTo(19f, 4f)
                quadTo(20f, 4f, 20f, 5f)
                lineTo(20f, 8.5f)
                // Bottom-right corner
                moveTo(20f, 15.5f)
                lineTo(20f, 19f)
                quadTo(20f, 20f, 19f, 20f)
                lineTo(15.5f, 20f)
                // Bottom-left corner
                moveTo(8.5f, 20f)
                lineTo(5f, 20f)
                quadTo(4f, 20f, 4f, 19f)
                lineTo(4f, 15.5f)
                // Center horizontal scan line
                moveTo(7.5f, 12f)
                lineTo(16.5f, 12f)
            }
        }.also { _scan = it }

    val Saved: ImageVector
        get() = _saved ?: buildStrokeIcon("GupitSaved") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7.5f, 4f)
                lineTo(16.5f, 4f)
                quadTo(17.5f, 4f, 17.5f, 5f)
                lineTo(17.5f, 20f)
                lineTo(12f, 16f)
                lineTo(6.5f, 20f)
                lineTo(6.5f, 5f)
                quadTo(6.5f, 4f, 7.5f, 4f)
                close()
            }
        }.also { _saved = it }

    private inline fun buildStrokeIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()
}
