package com.getabreak.app.scrollintelligence.mascot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI

internal const val PIP_ARTBOARD_SIZE = 512f
private const val BODY_RIG_X = 256f
private const val BODY_RIG_Y = 360f
private const val HEAD_CENTER_X = 256f
private const val HEAD_CENTER_Y = 192f
private const val FACE_CENTER_X = 256f
private const val FACE_CENTER_Y = 205f
private const val RAD_TO_DEG = (180.0 / PI).toFloat()

internal val PipCharcoalBody = Color(0xFF3A3A3E)
internal val PipCharcoalShade = Color(0xFF313135)
internal val PipOutlineDark = Color(0xFF232326)
internal val PipCreamFace = Color(0xFFFFF6E3)
internal val PipCreamBelly = Color(0xFFFFFAEE)
internal val PipBlushPink = Color(0xFFF7A9A0)
internal val PipBeakOrange = Color(0xFFF5A33B)
internal val PipBeakHighlight = Color(0xFFFFD08A)
internal val PipMouthInterior = Color(0xFF7A2E3A)
internal val PipTonguePink = Color(0xFFE8707A)
internal val PipTearBlue = Color(0xFF7CC6F0)
internal val PipSweatBlue = Color(0xFF9ED8F5)
internal val PipAngerRed = Color(0xFFE5484D)
internal val PipEyeBlack = Color(0xFF18181B)
internal val PipShadowColor = Color(0x24000000)

private const val OUTLINE_WIDTH = 15f

private class PipPaths {
    val body = Path().apply {
        moveTo(188f, 274f)
        cubicTo(156f, 304f, 148f, 366f, 162f, 408f)
        cubicTo(174f, 438f, 212f, 448f, 256f, 448f)
        cubicTo(300f, 448f, 338f, 438f, 350f, 408f)
        cubicTo(364f, 366f, 356f, 304f, 324f, 274f)
        close()
    }

    val belly = Path().apply {
        moveTo(256f, 294f)
        cubicTo(206f, 294f, 178f, 332f, 182f, 382f)
        cubicTo(186f, 422f, 218f, 436f, 256f, 436f)
        cubicTo(294f, 436f, 326f, 422f, 330f, 382f)
        cubicTo(334f, 332f, 306f, 294f, 256f, 294f)
        close()
    }

    val leftWing = Path().apply {
        moveTo(166f, 296f)
        cubicTo(126f, 314f, 108f, 356f, 120f, 382f)
        cubicTo(128f, 398f, 150f, 392f, 166f, 368f)
        cubicTo(174f, 354f, 176f, 320f, 166f, 296f)
        close()
    }

    val rightWing = Path().apply {
        moveTo(346f, 296f)
        cubicTo(386f, 314f, 404f, 356f, 392f, 382f)
        cubicTo(384f, 398f, 362f, 392f, 346f, 368f)
        cubicTo(338f, 354f, 336f, 320f, 346f, 296f)
        close()
    }

    val leftFoot = Path().apply {
        moveTo(184f, 434f)
        cubicTo(172f, 444f, 172f, 464f, 186f, 468f)
        cubicTo(202f, 472f, 224f, 470f, 234f, 460f)
        cubicTo(240f, 452f, 234f, 436f, 218f, 432f)
        cubicTo(204f, 429f, 192f, 430f, 184f, 434f)
        close()
    }

    val rightFoot = Path().apply {
        moveTo(328f, 434f)
        cubicTo(340f, 444f, 340f, 464f, 326f, 468f)
        cubicTo(310f, 472f, 288f, 470f, 278f, 460f)
        cubicTo(272f, 452f, 278f, 436f, 294f, 432f)
        cubicTo(308f, 429f, 320f, 430f, 328f, 434f)
        close()
    }

    val head = Path().apply {
        // Huge round chibi head with slight chubby cheek curve and top hair tuft
        moveTo(256f, 74f)
        // Hair tuft right curve + main tuft
        cubicTo(248f, 52f, 260f, 42f, 270f, 48f)
        cubicTo(266f, 58f, 270f, 66f, 278f, 74f)
        // Right side of head
        cubicTo(356f, 78f, 404f, 134f, 404f, 206f)
        cubicTo(404f, 270f, 352f, 304f, 256f, 304f)
        // Left side of head
        cubicTo(160f, 304f, 108f, 270f, 108f, 206f)
        cubicTo(108f, 134f, 156f, 78f, 236f, 74f)
        cubicTo(234f, 62f, 240f, 50f, 248f, 54f)
        cubicTo(248f, 62f, 250f, 68f, 256f, 74f)
        close()
    }

    val faceLobes = Path().apply {
        // Center forehead notch coming down between eyes, forming two big cream lobes
        moveTo(256f, 174f)
        // Right lobe top arch
        cubicTo(272f, 134f, 324f, 126f, 362f, 152f)
        cubicTo(392f, 172f, 396f, 224f, 376f, 260f)
        cubicTo(356f, 290f, 306f, 298f, 256f, 298f)
        // Left lobe bottom-to-top
        cubicTo(206f, 298f, 156f, 290f, 136f, 260f)
        cubicTo(116f, 224f, 120f, 172f, 150f, 152f)
        cubicTo(188f, 126f, 240f, 134f, 256f, 174f)
        close()
    }

    val beak = Path().apply {
        moveTo(256f, 212f)
        cubicTo(264f, 212f, 274f, 218f, 275f, 224f)
        cubicTo(274f, 231f, 264f, 237f, 256f, 237f)
        cubicTo(248f, 237f, 238f, 231f, 237f, 224f)
        cubicTo(238f, 218f, 248f, 212f, 256f, 212f)
        close()
    }

    val beakHighlight = Path().apply {
        moveTo(256f, 215f)
        cubicTo(262f, 215f, 268f, 219f, 269f, 222f)
        cubicTo(264f, 224f, 248f, 224f, 243f, 222f)
        cubicTo(244f, 219f, 250f, 215f, 256f, 215f)
        close()
    }

    val neutralSmile = Path().apply {
        moveTo(243f, 249f)
        cubicTo(249f, 257f, 263f, 257f, 269f, 249f)
    }
}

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
        if (faceTint == Color.Transparent) PipCreamFace else lerp(PipCreamFace, faceTint, 0.14f)
    }

    Canvas(modifier = modifier) {
        val baseScale = minOf(size.width, size.height) / PIP_ARTBOARD_SIZE
        val zoomFactor = if (zoomFace) 1.52f else 1f
        val effectiveScale = baseScale * zoomFactor

        withTransform({
            if (zoomFace) {
                translate(
                    left = size.width * 0.5f - FACE_CENTER_X * effectiveScale,
                    top = size.height * 0.5f - FACE_CENTER_Y * effectiveScale
                )
            } else {
                translate(
                    left = (size.width - PIP_ARTBOARD_SIZE * effectiveScale) * 0.5f,
                    top = (size.height - PIP_ARTBOARD_SIZE * effectiveScale) * 0.5f
                )
            }
            scale(scaleX = effectiveScale, scaleY = effectiveScale, pivot = Offset.Zero)
        }) {
            val outlineStroke = Stroke(
                width = OUTLINE_WIDTH,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            // Ground shadow
            drawOval(
                color = PipShadowColor,
                topLeft = Offset(164f, 458f),
                size = Size(184f, 24f)
            )

            withTransform({
                translate(left = 0f, top = bodyYOffset)
                scale(
                    scaleX = bodyScaleX,
                    scaleY = bodyScaleY,
                    pivot = Offset(BODY_RIG_X, BODY_RIG_Y)
                )
                rotate(
                    degrees = pose.bodyRotationRad * RAD_TO_DEG,
                    pivot = Offset(BODY_RIG_X, BODY_RIG_Y)
                )
            }) {
                // Feet (behind body bottom)
                drawFoot(paths.leftFoot, toeStartX = 194f, outlineStroke = outlineStroke)
                drawFoot(paths.rightFoot, toeStartX = 294f, outlineStroke = outlineStroke)

                // Wings
                drawWing(
                    path = paths.leftWing,
                    pivot = Offset(164f, 304f),
                    rotationRad = pose.leftWingRotationRad,
                    outlineStroke = outlineStroke
                )
                drawWing(
                    path = paths.rightWing,
                    pivot = Offset(348f, 304f),
                    rotationRad = pose.rightWingRotationRad,
                    outlineStroke = outlineStroke
                )

                // Body + belly
                drawPath(paths.body, color = PipCharcoalBody)
                drawPath(paths.body, color = PipOutlineDark, style = outlineStroke)
                drawPath(paths.belly, color = PipCreamBelly)

                // Head
                drawPath(paths.head, color = PipCharcoalBody)
                drawPath(paths.faceLobes, color = facePatchColor)
                drawPath(paths.head, color = PipOutlineDark, style = outlineStroke)

                // Blush ovals
                if (pose.blushAlpha > 0.01f) {
                    val blushColor = PipBlushPink.copy(alpha = pose.blushAlpha.coerceIn(0f, 1f))
                    drawOval(
                        color = blushColor,
                        topLeft = Offset(142f, 230f),
                        size = Size(36f, 18f)
                    )
                    drawOval(
                        color = blushColor,
                        topLeft = Offset(334f, 230f),
                        size = Size(36f, 18f)
                    )
                }

                // Glossy black eyes + dual white highlights
                drawEye(center = Offset(198f, 200f))
                drawEye(center = Offset(314f, 200f))

                // Beak
                drawPath(paths.beak, color = PipBeakOrange)
                drawPath(paths.beakHighlight, color = PipBeakHighlight)
                drawPath(
                    paths.beak,
                    color = PipOutlineDark,
                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Neutral closed smile beneath the beak
                drawPath(
                    paths.neutralSmile,
                    color = PipOutlineDark,
                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

private fun DrawScope.drawWing(
    path: Path,
    pivot: Offset,
    rotationRad: Float,
    outlineStroke: Stroke
) {
    withTransform({
        rotate(degrees = rotationRad * RAD_TO_DEG, pivot = pivot)
    }) {
        drawPath(path, color = PipCharcoalBody)
        drawPath(path, color = PipOutlineDark, style = outlineStroke)
    }
}

private fun DrawScope.drawFoot(
    path: Path,
    toeStartX: Float,
    outlineStroke: Stroke
) {
    drawPath(path, color = PipBeakOrange)
    drawPath(path, color = PipOutlineDark, style = outlineStroke)
    val toeStroke = Stroke(width = 5f, cap = StrokeCap.Round)
    for (i in 0..2) {
        val x = toeStartX + i * 11f
        drawLine(
            color = PipOutlineDark,
            start = Offset(x, 456f),
            end = Offset(x, 466f),
            strokeWidth = toeStroke.width,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawEye(center: Offset) {
    val rx = 21f
    val ry = 24f
    drawOval(
        color = PipEyeBlack,
        topLeft = Offset(center.x - rx, center.y - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    // Large primary highlight
    drawCircle(
        color = Color.White,
        radius = 7.5f,
        center = Offset(center.x - 6.5f, center.y - 8f)
    )
    // Small secondary highlight
    drawCircle(
        color = Color.White,
        radius = 3.5f,
        center = Offset(center.x + 7f, center.y + 7.5f)
    )
}

@Preview(name = "Base Neutral Light 28/48/120dp", showBackground = true, backgroundColor = 0xFFF8F9FA)
@Composable
private fun PipBaseLightPreview() {
    CompositionLocalProvider(LocalDensity provides Density(2f)) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(28.dp, 48.dp, 120.dp).forEach { sz ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(sz)
                            .clip(CircleShape)
                            .background(Color(0xFFE3F2F1)),
                        contentAlignment = Alignment.Center
                    ) {
                        PipCanvas(pose = PipPoses.forMood(PipMood.CALM), modifier = Modifier.size(sz))
                    }
                    Text("${sz.value.toInt()}dp", fontSize = 10.sp)
                }
            }
        }
    }
}

@Preview(name = "Base Neutral Dark 28/48/120dp", showBackground = true, backgroundColor = 0xFF141416)
@Composable
private fun PipBaseDarkPreview() {
    CompositionLocalProvider(LocalDensity provides Density(2f)) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(28.dp, 48.dp, 120.dp).forEach { sz ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(sz)
                            .clip(CircleShape)
                            .background(Color(0xFF263238)),
                        contentAlignment = Alignment.Center
                    ) {
                        PipCanvas(pose = PipPoses.forMood(PipMood.CALM), modifier = Modifier.size(sz))
                    }
                    Text("${sz.value.toInt()}dp", fontSize = 10.sp, color = Color.White)
                }
            }
        }
    }
}
