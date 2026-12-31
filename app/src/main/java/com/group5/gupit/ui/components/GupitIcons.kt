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
    private var _store: ImageVector? = null
    private var _queue: ImageVector? = null
    private var _qrCode: ImageVector? = null
    private var _styles: ImageVector? = null
    private var _reports: ImageVector? = null
    private var _metrics: ImageVector? = null
    private var _signOut: ImageVector? = null
    private var _mail: ImageVector? = null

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
                moveTo(4f, 8.5f)
                lineTo(4f, 5f)
                quadTo(4f, 4f, 5f, 4f)
                lineTo(8.5f, 4f)
                moveTo(15.5f, 4f)
                lineTo(19f, 4f)
                quadTo(20f, 4f, 20f, 5f)
                lineTo(20f, 8.5f)
                moveTo(20f, 15.5f)
                lineTo(20f, 19f)
                quadTo(20f, 20f, 19f, 20f)
                lineTo(15.5f, 20f)
                moveTo(8.5f, 20f)
                lineTo(5f, 20f)
                quadTo(4f, 20f, 4f, 19f)
                lineTo(4f, 15.5f)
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

    val Store: ImageVector
        get() = _store ?: buildStrokeIcon("GupitStore") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 9.5f)
                lineTo(5.5f, 4.5f)
                lineTo(18.5f, 4.5f)
                lineTo(20f, 9.5f)
                close()
                moveTo(5.5f, 9.5f)
                lineTo(5.5f, 19.5f)
                lineTo(18.5f, 19.5f)
                lineTo(18.5f, 9.5f)
                moveTo(9.5f, 19.5f)
                lineTo(9.5f, 14f)
                lineTo(14.5f, 14f)
                lineTo(14.5f, 19.5f)
            }
        }.also { _store = it }

    val Queue: ImageVector
        get() = _queue ?: buildStrokeIcon("GupitQueue") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.5f, 6.5f)
                lineTo(19.5f, 6.5f)
                moveTo(4.5f, 12f)
                lineTo(15.5f, 12f)
                moveTo(4.5f, 17.5f)
                lineTo(12f, 17.5f)
                moveTo(16.5f, 15.5f)
                lineTo(19.5f, 18.5f)
                moveTo(19.5f, 15.5f)
                lineTo(16.5f, 18.5f)
            }
        }.also { _queue = it }

    val QrCode: ImageVector
        get() = _qrCode ?: buildStrokeIcon("GupitQrCode") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Top-left finder
                moveTo(4f, 4f)
                lineTo(9.5f, 4f)
                lineTo(9.5f, 9.5f)
                lineTo(4f, 9.5f)
                close()
                // Top-right finder
                moveTo(14.5f, 4f)
                lineTo(20f, 4f)
                lineTo(20f, 9.5f)
                lineTo(14.5f, 9.5f)
                close()
                // Bottom-left finder
                moveTo(4f, 14.5f)
                lineTo(9.5f, 14.5f)
                lineTo(9.5f, 20f)
                lineTo(4f, 20f)
                close()
                // Bottom-right modules
                moveTo(14.5f, 14.5f)
                lineTo(14.5f, 17f)
                moveTo(17.5f, 14.5f)
                lineTo(20f, 14.5f)
                lineTo(20f, 20f)
                lineTo(14.5f, 20f)
            }
        }.also { _qrCode = it }

    val Styles: ImageVector
        get() = _styles ?: buildStrokeIcon("GupitStyles") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.5f, 4.5f)
                lineTo(10.5f, 4.5f)
                lineTo(10.5f, 10.5f)
                lineTo(4.5f, 10.5f)
                close()
                moveTo(13.5f, 4.5f)
                lineTo(19.5f, 4.5f)
                lineTo(19.5f, 10.5f)
                lineTo(13.5f, 10.5f)
                close()
                moveTo(4.5f, 13.5f)
                lineTo(10.5f, 13.5f)
                lineTo(10.5f, 19.5f)
                lineTo(4.5f, 19.5f)
                close()
                moveTo(13.5f, 13.5f)
                lineTo(19.5f, 13.5f)
                lineTo(19.5f, 19.5f)
                lineTo(13.5f, 19.5f)
                close()
            }
        }.also { _styles = it }

    val Reports: ImageVector
        get() = _reports ?: buildStrokeIcon("GupitReports") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                lineTo(19f, 6.2f)
                lineTo(19f, 12.2f)
                quadTo(19f, 17.2f, 12f, 20.5f)
                quadTo(5f, 17.2f, 5f, 12.2f)
                lineTo(5f, 6.2f)
                close()
                moveTo(12f, 8.8f)
                lineTo(12f, 12.8f)
                moveTo(12f, 15.8f)
                lineTo(12f, 16f)
            }
        }.also { _reports = it }

    val Metrics: ImageVector
        get() = _metrics ?: buildStrokeIcon("GupitMetrics") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.5f, 19.5f)
                lineTo(19.5f, 19.5f)
                moveTo(7f, 19.5f)
                lineTo(7f, 13f)
                moveTo(12f, 19.5f)
                lineTo(12f, 7.5f)
                moveTo(17f, 19.5f)
                lineTo(17f, 10.5f)
            }
        }.also { _metrics = it }

    val SignOut: ImageVector
        get() = _signOut ?: buildStrokeIcon("GupitSignOut") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14.5f, 5f)
                lineTo(6.5f, 5f)
                quadTo(5.5f, 5f, 5.5f, 6f)
                lineTo(5.5f, 18f)
                quadTo(5.5f, 19f, 6.5f, 19f)
                lineTo(14.5f, 19f)
                moveTo(10.5f, 12f)
                lineTo(19.5f, 12f)
                moveTo(16.5f, 9f)
                lineTo(19.5f, 12f)
                lineTo(16.5f, 15f)
            }
        }.also { _signOut = it }

    val Mail: ImageVector
        get() = _mail ?: buildStrokeIcon("GupitMail") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.5f, 6f)
                lineTo(19.5f, 6f)
                quadTo(20.5f, 6f, 20.5f, 7f)
                lineTo(20.5f, 17f)
                quadTo(20.5f, 18f, 19.5f, 18f)
                lineTo(4.5f, 18f)
                quadTo(3.5f, 18f, 3.5f, 17f)
                lineTo(3.5f, 7f)
                quadTo(3.5f, 6f, 4.5f, 6f)
                close()
                moveTo(4.5f, 7.2f)
                lineTo(12f, 12.8f)
                lineTo(19.5f, 7.2f)
            }
        }.also { _mail = it }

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
