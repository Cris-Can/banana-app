package com.eventos.banana.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

public val Icons.Filled.Visibility: ImageVector
    get() {
        if (_visibility != null) {
            return _visibility!!
        }
        _visibility = ImageVector.Builder(
            name = "Filled.Visibility",
            defaultWidth = 24.0.dp,
            defaultHeight = 24.0.dp,
            viewportWidth = 24.0f,
            viewportHeight = 24.0f
        ).apply {
            path(
                fill = SolidColor(Color(0xFF000000)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathBuilder = {
                    moveTo(12.0f, 4.5f)
                    curveTo(7.0f, 4.5f, 2.73f, 7.61f, 1.0f, 12.0f)
                    curveTo(2.73f, 16.39f, 7.0f, 19.5f, 12.0f, 19.5f)
                    curveTo(17.0f, 19.5f, 21.27f, 16.39f, 23.0f, 12.0f)
                    curveTo(21.27f, 7.61f, 17.0f, 4.5f, 12.0f, 4.5f)
                    close()
                    moveTo(12.0f, 17.0f)
                    curveTo(9.24f, 17.0f, 7.0f, 14.76f, 7.0f, 12.0f)
                    curveTo(7.0f, 9.24f, 9.24f, 7.0f, 12.0f, 7.0f)
                    curveTo(14.76f, 7.0f, 17.0f, 9.24f, 17.0f, 12.0f)
                    curveTo(17.0f, 14.76f, 14.76f, 17.0f, 12.0f, 17.0f)
                    close()
                    moveTo(12.0f, 9.0f)
                    curveTo(10.34f, 9.0f, 9.0f, 10.34f, 9.0f, 12.0f)
                    curveTo(9.0f, 13.66f, 10.34f, 15.0f, 12.0f, 15.0f)
                    curveTo(13.66f, 15.0f, 15.0f, 13.66f, 15.0f, 12.0f)
                    curveTo(15.0f, 10.34f, 13.66f, 9.0f, 12.0f, 9.0f)
                    close()
                }
            )
        }.build()
        return _visibility!!
    }

private var _visibility: ImageVector? = null

public val Icons.Filled.VisibilityOff: ImageVector
    get() {
        if (_visibilityOff != null) {
            return _visibilityOff!!
        }
        _visibilityOff = ImageVector.Builder(
            name = "Filled.VisibilityOff",
            defaultWidth = 24.0.dp,
            defaultHeight = 24.0.dp,
            viewportWidth = 24.0f,
            viewportHeight = 24.0f
        ).apply {
            path(
                fill = SolidColor(Color(0xFF000000)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathBuilder = {
                    moveTo(12.0f, 7.0f)
                    curveTo(14.76f, 7.0f, 17.0f, 9.24f, 17.0f, 12.0f)
                    curveTo(17.0f, 13.41f, 16.42f, 14.67f, 15.5f, 15.58f)
                    lineTo(17.0f, 17.08f)
                    curveTo(18.5f, 15.75f, 19.67f, 14.0f, 20.33f, 12.0f)
                    curveTo(18.67f, 7.61f, 14.33f, 4.5f, 9.33f, 4.5f)
                    curveTo(7.92f, 4.5f, 6.58f, 4.83f, 5.33f, 5.42f)
                    lineTo(6.92f, 7.0f)
                    curveTo(7.67f, 7.0f, 8.5f, 7.0f, 9.33f, 7.0f)
                    close()
                    moveTo(2.0f, 4.27f)
                    lineTo(4.28f, 6.55f)
                    curveTo(2.78f, 7.88f, 1.61f, 9.63f, 0.95f, 11.63f)
                    curveTo(2.61f, 16.02f, 6.95f, 19.13f, 11.95f, 19.13f)
                    curveTo(13.36f, 19.13f, 14.7f, 18.8f, 15.95f, 18.21f)
                    lineTo(18.68f, 20.94f)
                    lineTo(19.95f, 19.67f)
                    lineTo(3.27f, 3.0f)
                    lineTo(2.0f, 4.27f)
                    close()
                    moveTo(6.0f, 8.27f)
                    lineTo(8.27f, 10.54f)
                    curveTo(8.0f, 11.0f, 7.95f, 11.45f, 7.95f, 12.0f)
                    curveTo(7.95f, 14.76f, 10.19f, 17.0f, 12.95f, 17.0f)
                    curveTo(13.5f, 17.0f, 13.95f, 16.95f, 14.41f, 16.68f)
                    lineTo(15.68f, 17.95f)
                    curveTo(14.5f, 18.68f, 13.23f, 19.13f, 11.95f, 19.13f)
                    curveTo(7.95f, 19.13f, 4.5f, 16.02f, 2.95f, 12.0f)
                    curveTo(3.61f, 10.54f, 4.67f, 9.27f, 6.0f, 8.27f)
                    close()
                    moveTo(11.95f, 9.0f)
                    curveTo(13.61f, 9.0f, 14.95f, 10.34f, 14.95f, 12.0f)
                    curveTo(14.95f, 12.5f, 14.82f, 12.95f, 14.59f, 13.36f)
                    lineTo(10.59f, 9.36f)
                    curveTo(11.0f, 9.13f, 11.45f, 9.0f, 11.95f, 9.0f)
                    close()
                }
            )
        }.build()
        return _visibilityOff!!
    }

private var _visibilityOff: ImageVector? = null
