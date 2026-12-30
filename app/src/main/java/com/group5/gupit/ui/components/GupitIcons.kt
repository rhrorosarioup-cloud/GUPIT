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
    private var _back: ImageVector? = null
    private var _trash: ImageVector? = null
    private var _check: ImageVector? = null
    private var _refresh: ImageVector? = null
    private var _edit: ImageVector? = null
    private var _copy: ImageVector? = null
    private var _chevronDown: ImageVector? = null
    private var _chevronUp: ImageVector? = null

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

    val Back: ImageVector
        get() = _back ?: buildStrokeIcon("GupitBack") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19f, 12f)
                lineTo(5f, 12f)
                moveTo(11.5f, 5.5f)
                lineTo(5f, 12f)
                lineTo(11.5f, 18.5f)
            }
        }.also { _back = it }

    val Trash: ImageVector
        get() = _trash ?: buildStrokeIcon("GupitTrash") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.5f, 7f)
                lineTo(19.5f, 7f)
                moveTo(9.5f, 7f)
                lineTo(9.5f, 4.8f)
                quadTo(9.5f, 4f, 10.3f, 4f)
                lineTo(13.7f, 4f)
                quadTo(14.5f, 4f, 14.5f, 4.8f)
                lineTo(14.5f, 7f)
                moveTo(6.5f, 7f)
                lineTo(7.3f, 19f)
                quadTo(7.4f, 20f, 8.4f, 20f)
                lineTo(15.6f, 20f)
                quadTo(16.6f, 20f, 16.7f, 19f)
                lineTo(17.5f, 7f)
                moveTo(10.2f, 10.5f)
                lineTo(10.2f, 16.5f)
                moveTo(13.8f, 10.5f)
                lineTo(13.8f, 16.5f)
            }
        }.also { _trash = it }

    val Check: ImageVector
        get() = _check ?: buildStrokeIcon("GupitCheck") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7.5f)
            }
        }.also { _check = it }

    val Refresh: ImageVector
        get() = _refresh ?: buildStrokeIcon("GupitRefresh") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(18.58f, 14.39f)
                arcTo(
                    horizontalEllipseRadius = 7f,
                    verticalEllipseRadius = 7f,
                    theta = 0f,
                    isMoreThanHalf = true,
                    isPositiveArc = true,
                    x1 = 16.95f,
                    y1 = 7.05f
                )
                moveTo(17.3f, 3.8f)
                lineTo(17.3f, 7.4f)
                lineTo(13.7f, 7.4f)
            }
        }.also { _refresh = it }

    val Edit: ImageVector
        get() = _edit ?: buildStrokeIcon("GupitEdit") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(15.72f, 6.16f)
                lineTo(17.84f, 8.28f)
                moveTo(17.836f, 4.047f)
                lineTo(19.953f, 6.164f)
                lineTo(8.5f, 17.617f)
                lineTo(4.5f, 19.5f)
                lineTo(6.383f, 15.5f)
                close()
            }
        }.also { _edit = it }

    val Copy: ImageVector
        get() = _copy ?: buildStrokeIcon("GupitCopy") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Front sheet
                moveTo(9.5f, 9f)
                lineTo(18.5f, 9f)
                quadTo(19.5f, 9f, 19.5f, 10f)
                lineTo(19.5f, 19f)
                quadTo(19.5f, 20f, 18.5f, 20f)
                lineTo(9.5f, 20f)
                quadTo(8.5f, 20f, 8.5f, 19f)
                lineTo(8.5f, 10f)
                quadTo(8.5f, 9f, 9.5f, 9f)
                close()
                // Back sheet outline
                moveTo(6f, 15f)
                lineTo(5.5f, 15f)
                quadTo(4.5f, 15f, 4.5f, 14f)
                lineTo(4.5f, 5f)
                quadTo(4.5f, 4f, 5.5f, 4f)
                lineTo(14.5f, 4f)
                quadTo(15.5f, 4f, 15.5f, 5f)
                lineTo(15.5f, 6f)
            }
        }.also { _copy = it }

    val ChevronDown: ImageVector
        get() = _chevronDown ?: buildStrokeIcon("GupitChevronDown") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.5f, 9.5f)
                lineTo(12f, 15f)
                lineTo(17.5f, 9.5f)
            }
        }.also { _chevronDown = it }

    val ChevronUp: ImageVector
        get() = _chevronUp ?: buildStrokeIcon("GupitChevronUp") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.5f, 14.5f)
                lineTo(12f, 9f)
                lineTo(17.5f, 14.5f)
            }
        }.also { _chevronUp = it }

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
