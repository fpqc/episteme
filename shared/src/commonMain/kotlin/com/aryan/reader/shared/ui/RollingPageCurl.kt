package com.aryan.reader.shared.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer

private const val CurlStrips = 24

/** A rolling sheet with live page content and a soft shadow on the page underneath. */
@Composable
fun Modifier.rollingPageCurl(
    pageOffsetProvider: () -> Float,
    touchYProvider: () -> Float?,
    paperColor: Color,
    textureBitmap: ImageBitmap? = null,
    textureAlpha: Float = 0f,
    rightToLeft: Boolean = false
): Modifier {
    val pageLayer = rememberGraphicsLayer()
    val matrix = remember { Matrix() }

    val darkPaper = sharedReaderPaperIsDark(paperColor)
    val paperTexture = remember(textureBitmap) {
        textureBitmap?.let { ShaderBrush(ImageShader(it, TileMode.Repeated, TileMode.Repeated)) }
    }

    return drawWithContent {
        fun DrawScope.drawPaper() {
            drawRect(paperColor)
            if (paperTexture != null && textureAlpha > 0f) {
                drawRect(paperTexture, alpha = textureAlpha)
            }
        }

        val progress = -pageOffsetProvider()
        val width = size.width
        val height = size.height
        if (progress <= 0.001f || progress >= 1f || width <= 0f || height <= 0f) {
            drawPaper()
            drawContent()
            return@drawWithContent
        }

        val curl = RollingPageGeometry(width, height, progress, touchYProvider())
        fun screenX(x: Float) = if (rightToLeft) width - x else x

        val bendX = screenX(curl.projectedX(0f))
        val edgeX = screenX(curl.edge)
        val direction = if (rightToLeft) -1f else 1f
        val shadowEnd = (edgeX + direction * width * 0.13f).coerceIn(0f, width)
        val shadowWidth = kotlin.math.abs(shadowEnd - edgeX)
        if (shadowWidth > 0f) {
            val opacity = minOf(progress * 30f, (1f - progress) * 18f, 1f)
            val rim = if (darkPaper) Color.White else Color.Black
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to rim.copy(alpha = (if (darkPaper) 0.12f else 0.28f) * opacity),
                    0.15f to rim.copy(alpha = (if (darkPaper) 0.11f else 0.22f) * opacity),
                    0.55f to rim.copy(alpha = (if (darkPaper) 0.045f else 0.08f) * opacity),
                    1f to Color.Transparent,
                    startX = edgeX,
                    endX = edgeX + direction * width * 0.13f
                ),
                topLeft = Offset(minOf(edgeX, shadowEnd), 0f),
                size = Size(shadowWidth, height)
            )
        }

        // Record once per frame. Each strip reuses the display list, including images and highlights.
        pageLayer.clip = true
        pageLayer.record {
            drawPaper()
            this@drawWithContent.drawContent()
        }

        var sourceX = screenX(curl.sourceX(0f))
        var projectedX = bendX
        var scale = curl.heightScale(0f)
        for (strip in 1..CurlStrips) {
            val fraction = strip.toFloat() / CurlStrips
            val nextSourceX = screenX(curl.sourceX(fraction))
            val nextProjectedX = screenX(curl.projectedX(fraction))
            val nextScale = curl.heightScale(fraction)
            val left = minOf(projectedX, nextProjectedX)
            val right = maxOf(projectedX, nextProjectedX)
            if (right > left && nextSourceX != sourceX) {
                setCurlStripTransform(
                    matrix, curl.pivotY, sourceX, nextSourceX, projectedX, nextProjectedX, scale, nextScale
                )
                withTransform({
                    clipRect(left = left, right = right)
                    transform(matrix)
                }) {
                    drawLayer(pageLayer)
                }
            }

            sourceX = nextSourceX
            projectedX = nextProjectedX
            scale = nextScale
        }
    }
}

/** Map the strip's four corners with a perspective transform so its edges join the next strip. */
private fun setCurlStripTransform(
    matrix: Matrix,
    pivotY: Float,
    sourceX: Float,
    nextSourceX: Float,
    projectedX: Float,
    nextProjectedX: Float,
    heightScale: Float,
    nextHeightScale: Float
) {
    val sourceWidth = nextSourceX - sourceX
    val nearDepth = 1f / heightScale
    val farDepth = 1f / nextHeightScale
    val depthSlope = (farDepth - nearDepth) / sourceWidth
    val depthOffset = nearDepth - depthSlope * sourceX
    val xSlope = (nextProjectedX * farDepth - projectedX * nearDepth) / sourceWidth

    // Compose maps x and y using the first two columns and divides by the fourth.
    // y' = pivotY + (y - pivotY) / depth(x).
    matrix[0, 0] = xSlope
    matrix[3, 0] = projectedX * nearDepth - xSlope * sourceX
    matrix[0, 1] = pivotY * depthSlope
    matrix[3, 1] = pivotY * (depthOffset - 1f)
    matrix[0, 3] = depthSlope
    matrix[3, 3] = depthOffset
}
