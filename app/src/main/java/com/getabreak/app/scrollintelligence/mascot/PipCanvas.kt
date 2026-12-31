package com.getabreak.app.scrollintelligence.mascot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val ARTBOARD_W = 512f
private const val ARTBOARD_H = 600f
private const val BODY_RIG_X = 256f
private const val BODY_RIG_Y = 420f
private const val FACE_CENTER_X = 256f
private const val FACE_CENTER_Y = 225f
private const val RAD_TO_DEG = (180.0 / PI).toFloat()

private val PipBodyBlack = Color(0xFF141418)
private val PipWingDetailDark = Color(0xFF2E2E34)
private val PipBrowBlack = Color(0xFF111115)
private val PipEyeNavy = Color(0xFF153142)
private val PipBlushPink = Color(0xFFF6A3A0)
private val PipBeakOrange = Color(0xFFF18A56)
private val PipBeakHighlight = Color(0xFFFFC18D)
private val PipFootStrokeOrange = Color(0xFFD76D43)
private val PipScarfTeal = Color(0xFF51C8C4)
private val PipScarfTailTeal = Color(0xFF43B7B5)
private val PipScarfHighlight = Color(0xFFA5ECE4)
private val PipSparkleGold = Color(0xFFF4BD57)
private val PipHeartRose = Color(0xFFE96F79)
private val PipDropBlue = Color(0xFF72C9E5)
private val PipSleepTeal = Color(0xFF6DA6B0)

private data class RmlVertex(
    val x: Float,
    val y: Float,
    val inX: Float = x,
    val inY: Float = y,
    val outX: Float = x,
    val outY: Float = y
)

private fun straightVertex(x: Float, y: Float) = RmlVertex(x, y)

private fun mirroredVertex(x: Float, y: Float, rotation: Float, distance: Float): RmlVertex {
    val dx = cos(rotation) * distance
    val dy = sin(rotation) * distance
    return RmlVertex(x, y, inX = x - dx, inY = y - dy, outX = x + dx, outY = y + dy)
}

private fun asymmetricVertex(
    x: Float,
    y: Float,
    rotation: Float,
    inDistance: Float,
    outDistance: Float
): RmlVertex {
    val cx = cos(rotation)
    val sy = sin(rotation)
    return RmlVertex(
        x = x,
        y = y,
        inX = x - cx * inDistance,
        inY = y - sy * inDistance,
        outX = x + cx * outDistance,
        outY = y + sy * outDistance
    )
}

private fun detachedVertex(
    x: Float,
    y: Float,
    inRotation: Float = 0f,
    inDistance: Float = 0f,
    outRotation: Float = 0f,
    outDistance: Float = 0f
): RmlVertex = RmlVertex(
    x = x,
    y = y,
    inX = if (inDistance == 0f) x else x + cos(inRotation) * inDistance,
    inY = if (inDistance == 0f) y else y + sin(inRotation) * inDistance,
    outX = if (outDistance == 0f) x else x + cos(outRotation) * outDistance,
    outY = if (outDistance == 0f) y else y + sin(outRotation) * outDistance
)

private fun buildRmlPath(
    offsetX: Float,
    offsetY: Float,
    isClosed: Boolean,
    vertices: List<RmlVertex>
): Path {
    val path = Path()
    if (vertices.isEmpty()) return path
    val first = vertices.first()
    path.moveTo(offsetX + first.x, offsetY + first.y)
    for (i in 1 until vertices.size) {
        val prev = vertices[i - 1]
        val curr = vertices[i]
        path.cubicTo(
            offsetX + prev.outX, offsetY + prev.outY,
            offsetX + curr.inX, offsetY + curr.inY,
            offsetX + curr.x, offsetY + curr.y
        )
    }
    if (isClosed && vertices.size > 1) {
        val last = vertices.last()
        path.cubicTo(
            offsetX + last.outX, offsetY + last.outY,
            offsetX + first.inX, offsetY + first.inY,
            offsetX + first.x, offsetY + first.y
        )
        path.close()
    }
    return path
}

private fun buildFourPointStarPath(cx: Float, cy: Float, size: Float, innerRatio: Float = 0.32f): Path {
    val outer = size / 2f
    val inner = outer * innerRatio
    val path = Path()
    for (i in 0 until 8) {
        val r = if (i % 2 == 0) outer else inner
        val angle = (-PI / 2.0 + i * (PI / 4.0)).toFloat()
        val px = cx + cos(angle) * r
        val py = cy + sin(angle) * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    return path
}

private class PipPaths {
    val bodySilhouette: Path = buildRmlPath(
        offsetX = 256f,
        offsetY = 324.5f,
        isClosed = true,
        vertices = listOf(
            detachedVertex(-139f, -43.5f, outRotation = -1.5708f, outDistance = 110f),
            mirroredVertex(0f, -233.5f, rotation = 0f, distance = 82f),
            detachedVertex(139f, -43.5f, inRotation = -1.5708f, inDistance = 110f),
            detachedVertex(139f, 90.5f, outRotation = 1.5708f, outDistance = 91f),
            mirroredVertex(0f, 233.5f, rotation = 3.14159f, distance = 81f),
            detachedVertex(-139f, 90.5f, inRotation = 1.5708f, inDistance = 91f)
        )
    )

    val rightWing: Path = buildRmlPath(
        offsetX = 397.141f,
        offsetY = 377.642f,
        isClosed = true,
        vertices = listOf(
            detachedVertex(-13.1414f, -90.6424f, outRotation = 0.52959f, outDistance = 47.5079f),
            asymmetricVertex(34.8586f, 41.3576f, rotation = 1.79288f, inDistance = 54.3415f, outDistance = 31.7805f),
            mirroredVertex(-11.1414f, 90.3576f, rotation = -2.9997f, distance = 21.2132f),
            detachedVertex(-37.1414f, 30.3576f, inRotation = 1.73071f, inDistance = 31.4006f),
            straightVertex(-29.1414f, -89.6424f)
        )
    )

    val leftWing: Path = buildRmlPath(
        offsetX = 114.859f,
        offsetY = 377.642f,
        isClosed = true,
        vertices = listOf(
            detachedVertex(13.1414f, -90.6424f, outRotation = 2.612f, outDistance = 47.5079f),
            asymmetricVertex(-34.8586f, 41.3576f, rotation = 1.34871f, inDistance = 54.3415f, outDistance = 31.7805f),
            mirroredVertex(11.1414f, 90.3576f, rotation = -0.141897f, distance = 21.2132f),
            detachedVertex(37.1414f, 30.3576f, inRotation = 1.41088f, inDistance = 31.4006f),
            straightVertex(29.1414f, -89.6424f)
        )
    )

    val rightWingDetail: Path = buildRmlPath(
        offsetX = 404.222f,
        offsetY = 395f,
        isClosed = false,
        vertices = listOf(
            detachedVertex(2.7778f, -38f, outRotation = 1.32582f, outDistance = 28.8617f),
            detachedVertex(-6.2222f, 38f, inRotation = -1.03038f, inDistance = 23.3238f)
        )
    )

    val leftWingDetail: Path = buildRmlPath(
        offsetX = 107.778f,
        offsetY = 395f,
        isClosed = false,
        vertices = listOf(
            detachedVertex(-2.77777f, -38f, outRotation = 1.81578f, outDistance = 28.8617f),
            detachedVertex(6.22223f, 38f, inRotation = -2.11122f, inDistance = 23.3238f)
        )
    )

    val belly: Path = buildRmlPath(
        offsetX = 256f,
        offsetY = 338f,
        isClosed = true,
        vertices = listOf(
            detachedVertex(-97f, -44f, outRotation = -1.5708f, outDistance = 85f),
            mirroredVertex(0f, -187f, rotation = 0f, distance = 59f),
            detachedVertex(97f, -44f, inRotation = -1.5708f, inDistance = 85f),
            detachedVertex(97f, 68f, outRotation = 1.5708f, outDistance = 76f),
            mirroredVertex(0f, 187f, rotation = 3.14159f, distance = 58f),
            detachedVertex(-97f, 68f, inRotation = 1.5708f, inDistance = 76f)
        )
    )

    val rightFoot: Path = buildRmlPath(
        offsetX = 314.5f,
        offsetY = 545f,
        isClosed = true,
        vertices = listOf(
            detachedVertex(13.5f, -25f, outRotation = 0.655696f, outDistance = 16.4012f),
            asymmetricVertex(40.5f, 11f, rotation = 1.5708f, inDistance = 12f, outDistance = 10f),
            asymmetricVertex(-0.5f, 26f, rotation = 3.14159f, inDistance = 27f, outDistance = 25f),
            asymmetricVertex(-40.5f, 12f, rotation = -1.5708f, inDistance = 9f, outDistance = 11f),
            detachedVertex(-6.5f, -26f, inRotation = 2.58299f, inDistance = 18.868f)
        )
    )

    val leftFoot: Path = buildRmlPath(
        offsetX = 197.5f,
        offsetY = 545f,
        isClosed = true,
        vertices = listOf(
            detachedVertex(-13.5f, -25f, outRotation = 2.4859f, outDistance = 16.4012f),
            asymmetricVertex(-40.5f, 11f, rotation = 1.5708f, inDistance = 12f, outDistance = 10f),
            asymmetricVertex(0.5f, 26f, rotation = 0f, inDistance = 27f, outDistance = 25f),
            asymmetricVertex(40.5f, 12f, rotation = -1.5708f, inDistance = 9f, outDistance = 11f),
            detachedVertex(6.5f, -26f, inRotation = 0.558599f, inDistance = 18.868f)
        )
    )

    val scarfTail: Path = buildRmlPath(
        offsetX = 314f,
        offsetY = 367.49f,
        isClosed = true,
        vertices = listOf(
            detachedVertex(-10f, -58.4905f, outRotation = 0.302885f, outDistance = 16.7631f),
            detachedVertex(29f, -34.4905f, inRotation = -2.30861f, inDistance = 14.8661f),
            detachedVertex(17f, 44.5095f, outRotation = 1.73594f, outDistance = 12.1655f),
            detachedVertex(-7f, 55.5095f, inRotation = 0.610726f, inDistance = 12.2066f),
            straightVertex(-29f, 39.5095f)
        )
    )

    val scarfCollar: Path = buildRmlPath(
        offsetX = 256f,
        offsetY = 290f,
        isClosed = true,
        vertices = listOf(
            detachedVertex(-105f, -35f, outRotation = 0.658806f, outDistance = 39.2046f),
            mirroredVertex(0f, 1f, rotation = 0f, distance = 43f),
            detachedVertex(105f, -35f, inRotation = 2.48279f, inDistance = 39.2046f),
            detachedVertex(98f, 4f, outRotation = 2.52134f, outDistance = 34.4093f),
            mirroredVertex(0f, 35f, rotation = 3.14159f, distance = 37f),
            detachedVertex(-98f, 4f, inRotation = 0.62025f, inDistance = 34.4093f)
        )
    )

    // Beak centered at origin (0, 0) so scaling around (256, 255.5) matches RML
    val beakCentered: Path = buildRmlPath(
        offsetX = 0f,
        offsetY = 0f,
        isClosed = true,
        vertices = listOf(
            asymmetricVertex(-25f, -1.5f, rotation = -1.5708f, inDistance = 11f, outDistance = 12f),
            mirroredVertex(0f, -21.5f, rotation = 0f, distance = 14f),
            asymmetricVertex(25f, -1.5f, rotation = 1.5708f, inDistance = 12f, outDistance = 11f),
            mirroredVertex(0f, 21.5f, rotation = 3.14159f, distance = 10f)
        )
    )

    val beakHighlight: Path = buildRmlPath(
        offsetX = 252.5f,
        offsetY = 244.128f,
        isClosed = false,
        vertices = listOf(
            detachedVertex(-8.5f, 1.87216f, outRotation = -0.674741f, outDistance = 6.40312f),
            detachedVertex(8.5f, -0.127838f, inRotation = -2.60117f, inDistance = 5.83095f)
        )
    )

    val sparkleLeft: Path = buildFourPointStarPath(152f, 185f, 28f)
    val sparkleRight: Path = buildFourPointStarPath(362f, 210f, 22f)

    val angryMark: Path = buildRmlPath(
        offsetX = 352f,
        offsetY = 192f,
        isClosed = false,
        vertices = listOf(
            straightVertex(-6f, -10f),
            straightVertex(6f, 0f),
            straightVertex(-6f, 10f)
        )
    )

    val sleepZzz: Path = buildRmlPath(
        offsetX = 356f,
        offsetY = 182f,
        isClosed = false,
        vertices = listOf(
            straightVertex(-10f, -10f),
            straightVertex(10f, -10f),
            straightVertex(-10f, 10f),
            straightVertex(10f, 10f)
        )
    )

    val curiousCurve: Path = buildRmlPath(
        offsetX = 360f,
        offsetY = 186f,
        isClosed = false,
        vertices = listOf(
            detachedVertex(-10f, -4f, outRotation = -1.2f, outDistance = 14f),
            detachedVertex(10f, -4f, inRotation = -1.9f, inDistance = 14f, outRotation = 1.6f, outDistance = 12f),
            straightVertex(0f, 14f)
        )
    )
}

/**
 * Pure vector Canvas renderer for Pip the Penguin, faithful to `penguin-mascot/scene.rml`.
 */
@Composable
fun PipCanvas(
    pose: PipPose,
    modifier: Modifier = Modifier,
    faceTint: Color = Color.Transparent,
    bodyYOffset: Float = 0f,
    bodyScaleX: Float = 1f,
    bodyScaleY: Float = 1f,
    blinkScaleY: Float = 0.02f,
    zoomFace: Boolean = false
) {
    val paths = remember { PipPaths() }
    val facePatchColor = remember(faceTint) {
        if (faceTint == Color.Transparent) Color.White else lerp(Color.White, faceTint, 0.16f)
    }

    Canvas(modifier = modifier) {
        val baseScale = minOf(size.width / ARTBOARD_W, size.height / ARTBOARD_H)
        val fitOffsetX = (size.width - ARTBOARD_W * baseScale) / 2f
        val fitOffsetY = (size.height - ARTBOARD_H * baseScale) / 2f

        withTransform({
            translate(fitOffsetX, fitOffsetY)
            scale(baseScale, baseScale, pivot = Offset.Zero)
            if (zoomFace) {
                // Center tightly on Pip's face near artboard (256, 225) inside the circular badge
                val zoom = 1.72f
                translate(
                    left = ARTBOARD_W / 2f - FACE_CENTER_X * zoom,
                    top = ARTBOARD_H / 2f - FACE_CENTER_Y * zoom
                )
                scale(zoom, zoom, pivot = Offset.Zero)
            }
        }) {
            // 1. Ground Shadow (not rotated with BodyRig)
            if (!zoomFace) {
                drawOval(
                    color = Color.Black.copy(alpha = 0.12f),
                    topLeft = Offset(256f - 278f / 2f, 555f - 44f / 2f),
                    size = Size(278f, 44f)
                )
            }

            // 2. BodyRig: rotated, scaled, and translated around (256, 420)
            withTransform({
                translate(left = 0f, top = bodyYOffset)
                rotate(
                    degrees = pose.bodyRotationRad * RAD_TO_DEG,
                    pivot = Offset(BODY_RIG_X, BODY_RIG_Y)
                )
                scale(
                    scaleX = bodyScaleX,
                    scaleY = bodyScaleY,
                    pivot = Offset(BODY_RIG_X, BODY_RIG_Y)
                )
            }) {
                // Body silhouette + Wings (with Wing_Details rotated alongside each wing)
                drawPath(paths.bodySilhouette, color = PipBodyBlack)

                rotate(
                    degrees = pose.rightWingRotationRad * RAD_TO_DEG,
                    pivot = Offset(397.141f, 377.642f)
                ) {
                    drawPath(paths.rightWing, color = PipBodyBlack)
                    drawPath(
                        paths.rightWingDetail,
                        color = PipWingDetailDark.copy(alpha = 0.78f),
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )
                }

                rotate(
                    degrees = pose.leftWingRotationRad * RAD_TO_DEG,
                    pivot = Offset(114.859f, 377.642f)
                ) {
                    drawPath(paths.leftWing, color = PipBodyBlack)
                    drawPath(
                        paths.leftWingDetail,
                        color = PipWingDetailDark.copy(alpha = 0.78f),
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )
                }

                // Belly (white / mood-tinted face & belly patch + side ovals)
                drawPath(paths.belly, color = facePatchColor)
                drawOval(
                    color = facePatchColor,
                    topLeft = Offset(319f - 18f, 382f - 30f),
                    size = Size(36f, 60f)
                )
                drawOval(
                    color = facePatchColor,
                    topLeft = Offset(193f - 18f, 382f - 30f),
                    size = Size(36f, 60f)
                )

                // Feet + toe detail strokes
                drawPath(paths.leftFoot, color = PipBeakOrange)
                drawPath(paths.rightFoot, color = PipBeakOrange)
                drawLine(
                    color = PipFootStrokeOrange,
                    start = Offset(256f - 85f, 544f),
                    end = Offset(256f - 46f, 544f),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = PipFootStrokeOrange,
                    start = Offset(256f + 46f, 544f),
                    end = Offset(256f + 85f, 544f),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round
                )

                // Scarf collar, tail, and highlight strokes
                drawPath(paths.scarfCollar, color = PipScarfTeal)
                drawPath(paths.scarfTail, color = PipScarfTailTeal)
                val scarfStroke = Stroke(width = 5f, cap = StrokeCap.Round)
                drawLine(PipScarfHighlight, Offset(316f - 10f, 367f - 26f), Offset(316f + 19f, 367f - 18f), strokeWidth = scarfStroke.width, cap = StrokeCap.Round)
                drawLine(PipScarfHighlight, Offset(316f - 15f, 367f - 4f), Offset(316f + 14f, 367f + 4f), strokeWidth = scarfStroke.width, cap = StrokeCap.Round)
                drawLine(PipScarfHighlight, Offset(316f - 19f, 367f + 18f), Offset(316f + 9f, 367f + 26f), strokeWidth = scarfStroke.width, cap = StrokeCap.Round)

                // Eyes (Left at (218, 223), Right at (294, 223))
                drawEye(cx = 218f, cy = 223f, scaleX = pose.leftEyeScaleX, scaleY = pose.leftEyeScaleY)
                drawEye(cx = 294f, cy = 223f, scaleX = pose.rightEyeScaleX, scaleY = pose.rightEyeScaleY)

                // Beak & highlight
                withTransform({
                    translate(256f, 255.5f)
                    scale(pose.beakScaleX, pose.beakScaleY, pivot = Offset.Zero)
                }) {
                    drawPath(paths.beakCentered, color = PipBeakOrange)
                }
                drawPath(
                    paths.beakHighlight,
                    color = PipBeakHighlight,
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )

                // Blush
                if (pose.blushAlpha > 0.001f) {
                    val blushColor = PipBlushPink.copy(alpha = pose.blushAlpha.coerceIn(0f, 1f))
                    drawOval(color = blushColor, topLeft = Offset(191f - 13f, 259f - 7f), size = Size(26f, 14f))
                    drawOval(color = blushColor, topLeft = Offset(321f - 13f, 259f - 7f), size = Size(26f, 14f))
                }

                // Eyelids (crisp face-patch color, anchored at top y=204)
                val effectiveEyelidScale = maxOf(pose.eyelidScaleY, blinkScaleY).coerceIn(0.02f, 1f)
                if (effectiveEyelidScale > 0.025f) {
                    val lidHeight = 40f * effectiveEyelidScale
                    drawRoundRect(
                        color = facePatchColor,
                        topLeft = Offset(218f - 18f, 204f),
                        size = Size(36f, lidHeight),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    drawRoundRect(
                        color = facePatchColor,
                        topLeft = Offset(294f - 18f, 204f),
                        size = Size(36f, lidHeight),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }

                // Eyebrows
                drawEyebrow(
                    cx = 218f,
                    cy = pose.leftBrowY,
                    rotationRad = pose.leftBrowRotationRad,
                    opacity = pose.leftBrowOpacity
                )
                drawEyebrow(
                    cx = 294f,
                    cy = pose.rightBrowY,
                    rotationRad = pose.rightBrowRotationRad,
                    opacity = pose.rightBrowOpacity
                )

                // Decorative Mood Overlays
                drawDeco(pose.deco, paths)
            }
        }
    }
}

private fun DrawScope.drawEye(cx: Float, cy: Float, scaleX: Float, scaleY: Float) {
    withTransform({
        translate(cx, cy)
        scale(scaleX, scaleY, pivot = Offset.Zero)
    }) {
        drawOval(
            color = PipEyeNavy,
            topLeft = Offset(-15f, -19f),
            size = Size(30f, 38f)
        )
        drawOval(
            color = Color.White,
            topLeft = Offset(5f - 5f, -7f - 5f),
            size = Size(10f, 10f)
        )
    }
}

private fun DrawScope.drawEyebrow(cx: Float, cy: Float, rotationRad: Float, opacity: Float) {
    if (opacity <= 0.01f) return
    rotate(degrees = rotationRad * RAD_TO_DEG, pivot = Offset(cx, cy)) {
        drawRoundRect(
            color = PipBrowBlack.copy(alpha = opacity.coerceIn(0f, 1f)),
            topLeft = Offset(cx - 17f, cy - 3f),
            size = Size(34f, 6f),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }
}

private fun DrawScope.drawDeco(deco: PipDeco, paths: PipPaths) {
    when (deco) {
        PipDeco.NONE -> Unit
        PipDeco.SPARKLES -> {
            drawPath(paths.sparkleLeft, color = PipSparkleGold)
            drawPath(paths.sparkleRight, color = PipSparkleGold)
        }
        PipDeco.HEARTS -> {
            drawOval(PipHeartRose, topLeft = Offset(148f - 8f, 205f - 8f), size = Size(16f, 16f))
            drawOval(PipHeartRose, topLeft = Offset(360f - 10f, 180f - 10f), size = Size(20f, 20f))
        }
        PipDeco.TEAR -> {
            drawOval(PipDropBlue, topLeft = Offset(206f - 7f, 256f - 10f), size = Size(14f, 20f))
        }
        PipDeco.SWEAT -> {
            drawOval(PipDropBlue, topLeft = Offset(334f - 7f, 220f - 11f), size = Size(14f, 22f))
        }
        PipDeco.ANGRY_MARKS -> {
            drawPath(
                paths.angryMark,
                color = PipBeakOrange,
                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        PipDeco.SLEEP -> {
            drawPath(
                paths.sleepZzz,
                color = PipSleepTeal,
                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        PipDeco.CURIOUS -> {
            drawPath(
                paths.curiousCurve,
                color = PipScarfTeal,
                style = Stroke(width = 6f, cap = StrokeCap.Round)
            )
            drawOval(PipScarfTeal, topLeft = Offset(360f - 4f, 212f - 4f), size = Size(8f, 8f))
        }
    }
}

@Preview(name = "All 10 Moods 2x Density", showBackground = true, widthDp = 360, heightDp = 240)
@Composable
private fun PipCanvasAllMoods2xPreview() {
    CompositionLocalProvider(LocalDensity provides Density(2f)) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PipMood.entries.chunked(5).forEach { rowMoods ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowMoods.forEach { mood ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PipCanvas(
                                pose = PipPoses.forMood(mood),
                                faceTint = moodAccentColor(mood),
                                modifier = Modifier.size(62.dp)
                            )
                            Text(mood.name.lowercase(), fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Sizes 28/62/120dp 3x Density", showBackground = true)
@Composable
private fun PipCanvasSizes3xPreview() {
    CompositionLocalProvider(LocalDensity provides Density(3f)) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PipCanvas(pose = PipPoses.forMood(PipMood.HAPPY), modifier = Modifier.size(28.dp))
            PipCanvas(pose = PipPoses.forMood(PipMood.EXCITED), modifier = Modifier.size(62.dp), zoomFace = true)
            PipCanvas(pose = PipPoses.forMood(PipMood.CURIOUS), modifier = Modifier.size(120.dp))
        }
    }
}
