package com.getabreak.app.scrollintelligence.mascot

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal const val PIP_ARTBOARD_SIZE = 512f
private const val BODY_RIG_X = 256f
private const val BODY_RIG_Y = 360f
private const val HEAD_CENTER_X = 256f
private const val HEAD_CENTER_Y = 192f
private const val FACE_CENTER_X = 256f
private const val FACE_CENTER_Y = 186f
private const val RAD_TO_DEG = (180.0 / PI).toFloat()

internal val PipCharcoalBody = Color(0xFF1E1A26)
internal val PipFlipperCharcoal = Color(0xFF332D40)
internal val PipRimHighlight = Color(0xFF564E68)
internal val PipOutlineDark = Color(0xFF1B1626)
internal val PipCreamFace = Color(0xFFFFF6E6)
internal val PipCreamBelly = Color(0xFFFFF6E6)
internal val PipBellyShade = Color(0xFFF3E7D2)
internal val PipBlushPink = Color(0xFFF7A9B0)
internal val PipBeakUpper = Color(0xFFE08C18)
internal val PipBeakOrange = Color(0xFFF5A524)
internal val PipBeakHighlight = Color(0xFFFFD27A)
internal val PipMouthInterior = Color(0xFFE8543F)
internal val PipTonguePink = Color(0xFFFF8A80)
internal val PipScarfPurple = Color(0xFF5B3FC4)
internal val PipScarfStripe = Color(0xFF7C5CD6)
internal val PipTearBlue = Color(0xFF5AA9F0)
internal val PipTearCore = Color(0xFFA6D8FF)
internal val PipSweatBlue = Color(0xFF5AA9F0)
internal val PipPurpleEffect = Color(0xFF6B4FD8)
internal val PipOrangeExclaim = Color(0xFFF59E0B)
internal val PipAngerRed = Color(0xFFE5484D)
internal val PipGoldSpark = Color(0xFFF6B93B)
internal val PipEyeBlack = Color(0xFF181420)
internal val PipShadowColor = Color(0x221B1626)

private const val OUTLINE_WIDTH = 15f

private class PipPaths {
    // Wide chubby egg body, widest near the bottom (~112% of 260px head width = 292px), lower centre of mass
    val body = Path().apply {
        moveTo(156f, 264f)
        cubicTo(122f, 304f, 106f, 360f, 110f, 398f)
        cubicTo(116f, 440f, 174f, 452f, 256f, 452f)
        cubicTo(338f, 452f, 396f, 440f, 402f, 398f)
        cubicTo(406f, 360f, 390f, 304f, 356f, 264f)
        close()
    }

    // Large cream belly oval matching the wide chubby body
    val belly = Path().apply {
        moveTo(256f, 292f)
        cubicTo(176f, 292f, 138f, 336f, 142f, 390f)
        cubicTo(148f, 430f, 194f, 442f, 256f, 442f)
        cubicTo(318f, 442f, 364f, 430f, 370f, 390f)
        cubicTo(374f, 336f, 336f, 292f, 256f, 292f)
        close()
    }

    // Real paddle flippers (~45% of body height = ~85px, clearly thick with rounded tips) attached low at body sides
    val leftWing = Path().apply {
        moveTo(132f, 322f)
        cubicTo(98f, 334f, 76f, 372f, 84f, 398f)
        cubicTo(90f, 414f, 114f, 414f, 128f, 394f)
        cubicTo(140f, 376f, 144f, 344f, 132f, 322f)
        close()
    }

    val leftWingRim = Path().apply {
        moveTo(124f, 330f)
        cubicTo(98f, 344f, 84f, 374f, 90f, 396f)
    }

    val rightWing = Path().apply {
        moveTo(380f, 322f)
        cubicTo(414f, 334f, 436f, 372f, 428f, 398f)
        cubicTo(422f, 414f, 398f, 414f, 384f, 394f)
        cubicTo(372f, 376f, 368f, 344f, 380f, 322f)
        close()
    }

    val rightWingRim = Path().apply {
        moveTo(388f, 330f)
        cubicTo(414f, 344f, 428f, 374f, 422f, 396f)
    }

    // Chunky orange feet with 3 toe lines
    val leftFoot = Path().apply {
        moveTo(176f, 434f)
        cubicTo(150f, 442f, 144f, 466f, 162f, 474f)
        cubicTo(184f, 482f, 226f, 480f, 238f, 466f)
        cubicTo(244f, 456f, 234f, 438f, 216f, 432f)
        cubicTo(202f, 429f, 186f, 431f, 176f, 434f)
        close()
    }

    val rightFoot = Path().apply {
        moveTo(336f, 434f)
        cubicTo(362f, 442f, 368f, 466f, 350f, 474f)
        cubicTo(328f, 482f, 286f, 480f, 274f, 466f)
        cubicTo(268f, 456f, 278f, 438f, 296f, 432f)
        cubicTo(310f, 429f, 326f, 431f, 336f, 434f)
        close()
    }

    // Big round head (~52% of total height) with tiny curved cowlick tuft on top
    val head = Path().apply {
        moveTo(256f, 68f)
        // Small curved cowlick tuft (2 feathers)
        cubicTo(250f, 50f, 260f, 40f, 268f, 46f)
        cubicTo(264f, 56f, 268f, 62f, 274f, 68f)
        cubicTo(282f, 56f, 292f, 52f, 294f, 58f)
        cubicTo(288f, 64f, 284f, 68f, 282f, 70f)
        // Right side of head
        cubicTo(346f, 78f, 386f, 124f, 386f, 186f)
        cubicTo(386f, 250f, 338f, 288f, 256f, 288f)
        // Left side of head
        cubicTo(174f, 288f, 126f, 250f, 126f, 186f)
        cubicTo(126f, 122f, 172f, 72f, 256f, 68f)
        close()
    }

    // Rounded cream face with shallow heart-shaped top edge
    val faceLobes = Path().apply {
        moveTo(256f, 152f)
        cubicTo(278f, 126f, 324f, 124f, 348f, 148f)
        cubicTo(368f, 168f, 368f, 224f, 346f, 256f)
        cubicTo(324f, 282f, 290f, 284f, 256f, 284f)
        cubicTo(222f, 284f, 188f, 282f, 166f, 256f)
        cubicTo(144f, 224f, 144f, 168f, 164f, 148f)
        cubicTo(188f, 124f, 234f, 126f, 256f, 152f)
        close()
    }

    // Small rounded orange beak centered just below eye level
    val beakUpper = Path().apply {
        moveTo(256f, 204f)
        cubicTo(267f, 204f, 276f, 209f, 277f, 214f)
        cubicTo(276f, 218f, 267f, 220f, 256f, 220f)
        cubicTo(245f, 220f, 236f, 218f, 235f, 214f)
        cubicTo(236f, 209f, 245f, 204f, 256f, 204f)
        close()
    }

    val beakLower = Path().apply {
        moveTo(239f, 215f)
        cubicTo(244f, 223f, 250f, 226f, 256f, 226f)
        cubicTo(262f, 226f, 268f, 223f, 273f, 215f)
        cubicTo(266f, 218f, 246f, 218f, 239f, 215f)
        close()
    }

    val beakHighlight = Path().apply {
        moveTo(256f, 206f)
        cubicTo(263f, 206f, 270f, 209f, 271f, 212f)
        cubicTo(265f, 213f, 247f, 213f, 241f, 212f)
        cubicTo(242f, 209f, 249f, 206f, 256f, 206f)
        close()
    }

    // Purple scarf band wrapping the neck + right-side tail + tiny mountain emblem
    val scarfBand = Path().apply {
        moveTo(162f, 268f)
        cubicTo(192f, 280f, 320f, 280f, 350f, 268f)
        cubicTo(358f, 280f, 358f, 296f, 348f, 304f)
        cubicTo(318f, 314f, 194f, 314f, 164f, 304f)
        cubicTo(154f, 296f, 154f, 280f, 162f, 268f)
        close()
    }

    val scarfStripe = Path().apply {
        moveTo(170f, 284f)
        cubicTo(202f, 294f, 310f, 294f, 342f, 284f)
    }

    val scarfTail = Path().apply {
        moveTo(292f, 296f)
        cubicTo(314f, 294f, 328f, 296f, 330f, 308f)
        lineTo(334f, 360f)
        cubicTo(334f, 368f, 326f, 372f, 316f, 372f)
        lineTo(296f, 372f)
        cubicTo(288f, 372f, 284f, 366f, 286f, 358f)
        lineTo(292f, 296f)
        close()
    }

    val scarfEmblem = Path().apply {
        // Tiny mountain emblem on the scarf tail
        moveTo(298f, 354f)
        lineTo(306f, 340f)
        lineTo(312f, 348f)
        lineTo(318f, 336f)
        lineTo(324f, 354f)
    }

    val eyeClipLeft = Path()
    val eyeClipRight = Path()
    val starHighlight = Path()
    val happyArcPath = Path()
    val sleepyArcPath = Path()
    val waterRimPath = Path()
    val mouthPath = Path()
    val effectPath = Path()
    val tearDropPath = Path()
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
    effectPhase: Float = 0.25f,
    zoomFace: Boolean = false,
    silhouetteOnly: Boolean = false
) {
    PipCanvas(
        poseProvider = { pose },
        modifier = modifier,
        faceTintProvider = { faceTint },
        bodyYOffsetProvider = { bodyYOffset },
        bodyScaleXProvider = { bodyScaleX },
        bodyScaleYProvider = { bodyScaleY },
        blinkScaleYProvider = { blinkScaleY },
        effectPhaseProvider = { effectPhase },
        zoomFace = zoomFace,
        silhouetteOnly = silhouetteOnly
    )
}

@Composable
fun PipCanvas(
    poseProvider: () -> PipPose,
    modifier: Modifier = Modifier,
    faceTintProvider: () -> Color = { Color.Transparent },
    bodyYOffsetProvider: () -> Float = { 0f },
    bodyScaleXProvider: () -> Float = { 1f },
    bodyScaleYProvider: () -> Float = { 1f },
    blinkScaleYProvider: () -> Float = { 0.02f },
    effectPhaseProvider: () -> Float = { 0.25f },
    zoomFace: Boolean = false,
    silhouetteOnly: Boolean = false
) {
    Box(
        modifier = modifier.drawWithCache {
            val paths = PipPaths()
            onDrawBehind {
                val pose = poseProvider()
        faceTintProvider()
        val bodyYOffset = bodyYOffsetProvider()
        val bodyScaleX = bodyScaleXProvider()
        val bodyScaleY = bodyScaleYProvider()
        val blinkScaleY = blinkScaleYProvider()
        val effectPhase = effectPhaseProvider()

        val poseTintColor = Color(
            red = pose.faceTintR.coerceIn(0f, 1f),
            green = pose.faceTintG.coerceIn(0f, 1f),
            blue = pose.faceTintB.coerceIn(0f, 1f)
        )
        // Face lobes stay near-white cream (#FFF8EA), shifted at most 8% toward the mood colour
        val facePatchColor = lerp(PipCreamFace, poseTintColor, pose.faceTintAlpha.coerceIn(0f, 0.08f))
        val baseScale = minOf(size.width, size.height) / PIP_ARTBOARD_SIZE
        val sizeDp = size.minDimension / density
        val isCompactOrSmall = sizeDp <= 48f
        val showScarfEmblem = sizeDp >= 48f
        val outlineMultiplier = if (isCompactOrSmall) 1.4f else 1f
        val detailMultiplier = if (isCompactOrSmall) 1.5f else 1f
        val eyeBoost = if (isCompactOrSmall) 1.15f else 1f
        val showFineDetails = sizeDp >= 48f
        val zoomFactor = if (zoomFace) 1.55f else 1f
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
                width = OUTLINE_WIDTH * outlineMultiplier,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            // Soft ground shadow under chunky feet (shrinks slightly when Pip hops up)
            val liftScale = (1f + (pose.bodyOffsetY + bodyYOffset) / 90f).coerceIn(0.6f, 1.1f)
            drawOval(
                color = PipShadowColor,
                topLeft = Offset(256f - 114f * liftScale, 468f),
                size = Size(228f * liftScale, 26f * liftScale)
            )

            withTransform({
                translate(left = 0f, top = bodyYOffset + pose.bodyOffsetY)
                scale(
                    scaleX = bodyScaleX * pose.bodyScaleX,
                    scaleY = bodyScaleY * pose.bodyScaleY,
                    pivot = Offset(BODY_RIG_X, BODY_RIG_Y)
                )
                rotate(
                    degrees = pose.bodyRotationRad * RAD_TO_DEG,
                    pivot = Offset(BODY_RIG_X, BODY_RIG_Y)
                )
            }) {
                // Feet (behind body bottom, with individual lift for stomping/hopping)
                withTransform({ translate(left = 0f, top = pose.leftFootLiftY) }) {
                    drawFoot(
                        paths.leftFoot,
                        toeStartX = 166f,
                        toeDirection = 1f,
                        outlineStroke = outlineStroke,
                        showToes = showFineDetails && !silhouetteOnly,
                        silhouetteOnly = silhouetteOnly
                    )
                }
                withTransform({ translate(left = 0f, top = pose.rightFootLiftY) }) {
                    drawFoot(
                        paths.rightFoot,
                        toeStartX = 346f,
                        toeDirection = -1f,
                        outlineStroke = outlineStroke,
                        showToes = showFineDetails && !silhouetteOnly,
                        silhouetteOnly = silhouetteOnly
                    )
                }

                val leftInFront = pose.leftWingRotationRad > 0.35f && !silhouetteOnly
                val rightInFront = pose.rightWingRotationRad < -0.35f && !silhouetteOnly

                // Shoulder-mounted paddle flippers (behind body when outward/downward)
                if (!leftInFront) {
                    drawWing(
                        path = paths.leftWing,
                        rimPath = paths.leftWingRim,
                        pivot = Offset(128f, 330f),
                        raiseY = pose.leftWingRaiseY,
                        rotationRad = pose.leftWingRotationRad,
                        outlineStroke = outlineStroke,
                        silhouetteOnly = silhouetteOnly
                    )
                }
                if (!rightInFront) {
                    drawWing(
                        path = paths.rightWing,
                        rimPath = paths.rightWingRim,
                        pivot = Offset(384f, 330f),
                        raiseY = pose.rightWingRaiseY,
                        rotationRad = pose.rightWingRotationRad,
                        outlineStroke = outlineStroke,
                        silhouetteOnly = silhouetteOnly
                    )
                }

                // Outlines first for body + head so their fills cover any internal neck seam
                drawPath(paths.body, color = PipOutlineDark, style = outlineStroke)
                withTransform({
                    translate(left = 0f, top = pose.headOffsetY)
                    rotate(
                        degrees = pose.headTiltRad * RAD_TO_DEG,
                        pivot = Offset(HEAD_CENTER_X, HEAD_CENTER_Y)
                    )
                }) {
                    drawPath(paths.head, color = PipOutlineDark, style = outlineStroke)
                }

                // Body + belly with soft inner shade at the bottom
                drawPath(paths.body, color = if (silhouetteOnly) PipOutlineDark else PipCharcoalBody)
                if (!silhouetteOnly) {
                    drawPath(paths.belly, color = PipCreamBelly)
                    clipPath(paths.belly) {
                        drawOval(
                            color = PipBellyShade,
                            topLeft = Offset(132f, 400f),
                            size = Size(248f, 66f)
                        )
                    }
                }

                // Head fill + face mask + flush + blush + eyes + brows + beak (drawn over body fill with no seam)
                withTransform({
                    translate(left = 0f, top = pose.headOffsetY)
                    rotate(
                        degrees = pose.headTiltRad * RAD_TO_DEG,
                        pivot = Offset(HEAD_CENTER_X, HEAD_CENTER_Y)
                    )
                }) {
                    drawPath(paths.head, color = if (silhouetteOnly) PipOutlineDark else PipCharcoalBody)
                    if (!silhouetteOnly) {
                        drawPath(paths.faceLobes, color = facePatchColor)
                        // Soft translucent flush over cheek and brow area (alpha at most 0.25)
                        if (pose.flushAlpha > 0.01f) {
                            val flushColor = Color(
                                red = pose.flushR.coerceIn(0f, 1f),
                                green = pose.flushG.coerceIn(0f, 1f),
                                blue = pose.flushB.coerceIn(0f, 1f),
                                alpha = pose.flushAlpha.coerceIn(0f, 0.25f)
                            )
                            clipPath(paths.faceLobes) {
                                // Brow-area flush
                                drawOval(
                                    color = flushColor.copy(alpha = flushColor.alpha * 0.75f),
                                    topLeft = Offset(152f, 128f),
                                    size = Size(208f, 64f)
                                )
                                // Cheek-area flush
                                drawOval(
                                    color = flushColor,
                                    topLeft = Offset(138f, 206f),
                                    size = Size(72f, 52f)
                                )
                                drawOval(
                                    color = flushColor,
                                    topLeft = Offset(302f, 206f),
                                    size = Size(72f, 52f)
                                )
                            }
                        }
                    }
                    if (!silhouetteOnly) {
                        // Blush ovals (raised slightly during happy squint)
                        if (pose.blushAlpha > 0.01f) {
                            val blushLiftY = -6f * pose.happyArcAmount.coerceIn(0f, 1f)
                            val blushColor = Color(
                                red = pose.blushR.coerceIn(0f, 1f),
                                green = pose.blushG.coerceIn(0f, 1f),
                                blue = pose.blushB.coerceIn(0f, 1f),
                                alpha = pose.blushAlpha.coerceIn(0f, 1f)
                            )
                            drawOval(
                                color = blushColor,
                                topLeft = Offset(154f, 224f + blushLiftY),
                                size = Size(32f, 16f)
                            )
                            drawOval(
                                color = blushColor,
                                topLeft = Offset(326f, 224f + blushLiftY),
                                size = Size(32f, 16f)
                            )
                        }

                        // Wide-set round glossy eyes
                        drawPipEye(
                            center = Offset(194f, 194f),
                            scaleX = pose.leftEyeScaleX * eyeBoost,
                            scaleY = pose.leftEyeScaleY * eyeBoost,
                            isLeft = true,
                            pose = pose,
                            blinkScaleY = blinkScaleY,
                            showSmallHighlight = showFineDetails,
                            clipPathBuffer = paths.eyeClipLeft,
                            paths = paths
                        )
                        drawPipEye(
                            center = Offset(318f, 194f),
                            scaleX = pose.rightEyeScaleX * eyeBoost,
                            scaleY = pose.rightEyeScaleY * eyeBoost,
                            isLeft = false,
                            pose = pose,
                            blinkScaleY = blinkScaleY,
                            showSmallHighlight = showFineDetails,
                            clipPathBuffer = paths.eyeClipRight,
                            paths = paths
                        )
                        drawPipBrows(pose, detailMultiplier)

                        // Mouth, teeth, tongue (drawn below/emerging from the bill)
                        drawPipMouth(pose, detailMultiplier, paths)

                        // Two-tone penguin beak (scaled around its center (256, 214))
                        withTransform({
                            scale(
                                scaleX = pose.beakScaleX,
                                scaleY = pose.beakScaleY,
                                pivot = Offset(256f, 214f)
                            )
                        }) {
                            val beakStroke = Stroke(
                                width = 6.5f * outlineMultiplier,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                            drawPath(paths.beakLower, color = PipBeakOrange)
                            drawPath(paths.beakLower, color = PipOutlineDark, style = beakStroke)
                            drawPath(paths.beakUpper, color = PipBeakUpper)
                            drawPath(paths.beakHighlight, color = PipBeakHighlight)
                            drawPath(paths.beakUpper, color = PipOutlineDark, style = beakStroke)
                        }
                    }
                }

                if (!silhouetteOnly) {
                    // Purple scarf with swinging tail & mountain emblem (>=48dp)
                    drawPipScarf(
                        paths = paths,
                        tailSwingRad = pose.scarfTailSwingRad,
                        bunchScale = pose.scarfBunchScale,
                        outlineStroke = outlineStroke,
                        showEmblem = showScarfEmblem
                    )
                    // Inward-tucked flippers (Curious chin, Sleepy belly, Nervous cheeks)
                    if (leftInFront) {
                        drawWing(
                            path = paths.leftWing,
                            rimPath = paths.leftWingRim,
                            pivot = Offset(128f, 330f),
                            raiseY = pose.leftWingRaiseY,
                            rotationRad = pose.leftWingRotationRad,
                            outlineStroke = outlineStroke,
                            silhouetteOnly = false
                        )
                    }
                    if (rightInFront) {
                        drawWing(
                            path = paths.rightWing,
                            rimPath = paths.rightWingRim,
                            pivot = Offset(384f, 330f),
                            raiseY = pose.rightWingRaiseY,
                            rotationRad = pose.rightWingRotationRad,
                            outlineStroke = outlineStroke,
                            silhouetteOnly = false
                        )
                    }
                    // Head-anchored effects (drawn on top of scarf & flippers)
                    withTransform({
                        translate(left = 0f, top = pose.headOffsetY)
                        rotate(
                            degrees = pose.headTiltRad * RAD_TO_DEG,
                            pivot = Offset(HEAD_CENTER_X, HEAD_CENTER_Y)
                        )
                    }) {
                        drawPipEffects(pose, effectPhase, detailMultiplier, paths)
                    }
                }
            }
        }
            }
        }
    )
}

private fun DrawScope.drawPipScarf(
    paths: PipPaths,
    tailSwingRad: Float,
    bunchScale: Float,
    outlineStroke: Stroke,
    showEmblem: Boolean
) {
    val scarfOutline = Stroke(
        width = outlineStroke.width * 0.85f,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )
    // Swinging scarf tail on viewer's right
    withTransform({
        rotate(degrees = tailSwingRad * RAD_TO_DEG, pivot = Offset(310f, 298f))
    }) {
        drawPath(paths.scarfTail, color = PipScarfPurple)
        drawPath(paths.scarfTail, color = PipOutlineDark, style = scarfOutline)
        if (showEmblem) {
            drawPath(
                paths.scarfEmblem,
                color = Color(0xFFE9E2FF),
                style = Stroke(width = 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
    // Wrapped neck band (bunches slightly when Angry)
    withTransform({
        scale(scaleX = 1f, scaleY = bunchScale.coerceIn(0.9f, 1.25f), pivot = Offset(256f, 286f))
    }) {
        drawPath(paths.scarfBand, color = PipScarfPurple)
        drawPath(
            paths.scarfStripe,
            color = PipScarfStripe,
            style = Stroke(width = 7f, cap = StrokeCap.Round)
        )
        drawPath(paths.scarfBand, color = PipOutlineDark, style = scarfOutline)
    }
}

private fun DrawScope.drawWing(
    path: Path,
    rimPath: Path,
    pivot: Offset,
    raiseY: Float,
    rotationRad: Float,
    outlineStroke: Stroke,
    silhouetteOnly: Boolean
) {
    withTransform({
        translate(left = 0f, top = raiseY)
        rotate(degrees = rotationRad * RAD_TO_DEG, pivot = pivot)
    }) {
        drawPath(path, color = if (silhouetteOnly) PipOutlineDark else PipFlipperCharcoal)
        if (!silhouetteOnly) {
            drawPath(
                rimPath,
                color = PipRimHighlight,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round)
            )
        }
        drawPath(path, color = PipOutlineDark, style = outlineStroke)
    }
}

private fun DrawScope.drawFoot(
    path: Path,
    toeStartX: Float,
    toeDirection: Float,
    outlineStroke: Stroke,
    showToes: Boolean,
    silhouetteOnly: Boolean
) {
    drawPath(path, color = if (silhouetteOnly) PipOutlineDark else PipBeakOrange)
    drawPath(path, color = PipOutlineDark, style = outlineStroke)
    if (!showToes) return
    val toeStrokeWidth = 6f
    for (i in 0..2) {
        val x = toeStartX + toeDirection * i * 16f
        val endX = x - toeDirection * (2f - i) * 3.5f
        drawLine(
            color = PipOutlineDark,
            start = Offset(x, 460f),
            end = Offset(endX, 476f),
            strokeWidth = toeStrokeWidth,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawPipEye(
    center: Offset,
    scaleX: Float,
    scaleY: Float,
    isLeft: Boolean,
    pose: PipPose,
    blinkScaleY: Float,
    showSmallHighlight: Boolean,
    clipPathBuffer: Path,
    paths: PipPaths
) {
    val rx = 22f * scaleX
    val ry = 23f * scaleY

    // Happy squint arc
    if (pose.happyArcAmount > 0.55f) {
        val alpha = ((pose.happyArcAmount - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val arc = paths.happyArcPath
        arc.reset()
        arc.moveTo(center.x - rx * 0.85f, center.y + 4f)
        arc.cubicTo(
            center.x - rx * 0.4f, center.y - ry * 0.9f,
            center.x + rx * 0.4f, center.y - ry * 0.9f,
            center.x + rx * 0.85f, center.y + 4f
        )
        drawPath(
            path = arc,
            color = PipOutlineDark.copy(alpha = alpha),
            style = Stroke(width = 8.5f, cap = StrokeCap.Round)
        )
        return
    }

    // Sleepy heavy closed downward arc
    if (pose.sleepyArcAmount > 0.55f) {
        val alpha = ((pose.sleepyArcAmount - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val arc = paths.sleepyArcPath
        arc.reset()
        arc.moveTo(center.x - rx * 0.9f, center.y - 2f)
        arc.cubicTo(
            center.x - rx * 0.45f, center.y + ry * 0.72f,
            center.x + rx * 0.45f, center.y + ry * 0.72f,
            center.x + rx * 0.9f, center.y - 2f
        )
        drawPath(
            path = arc,
            color = PipOutlineDark.copy(alpha = alpha),
            style = Stroke(width = 8.5f, cap = StrokeCap.Round)
        )
        return
    }

    val effectiveRy = ry * (1f - blinkScaleY * 0.92f).coerceAtLeast(0.08f)
    clipPathBuffer.reset()
    clipPathBuffer.addOval(
        androidx.compose.ui.geometry.Rect(
            left = center.x - rx,
            top = center.y - effectiveRy,
            right = center.x + rx,
            bottom = center.y + effectiveRy
        )
    )

    val showSclera = pose.pupilScale < 0.92f
    clipPath(clipPathBuffer) {
        if (showSclera) {
            drawRect(
                color = Color.White,
                topLeft = Offset(center.x - rx - 2f, center.y - effectiveRy - 2f),
                size = Size(rx * 2f + 4f, effectiveRy * 2f + 4f)
            )
            val pupilRx = rx * pose.pupilScale
            val pupilRy = effectiveRy * pose.pupilScale
            val px = center.x + pose.pupilOffsetX * (rx - pupilRx) * 0.85f
            val py = center.y + pose.pupilOffsetY * (effectiveRy - pupilRy) * 0.85f
            drawOval(
                color = PipEyeBlack,
                topLeft = Offset(px - pupilRx, py - pupilRy),
                size = Size(pupilRx * 2f, pupilRy * 2f)
            )
        } else {
            drawRect(
                color = PipEyeBlack,
                topLeft = Offset(center.x - rx - 2f, center.y - effectiveRy - 2f),
                size = Size(rx * 2f + 4f, effectiveRy * 2f + 4f)
            )
        }

        // Highlights
        if (pose.highlightScale > 0.05f && blinkScaleY < 0.5f) {
            val hScale = pose.highlightScale
            val hCenter = Offset(
                center.x - rx * 0.28f + pose.pupilOffsetX * 5f,
                center.y - effectiveRy * 0.30f + pose.pupilOffsetY * 4f
            )
            if (pose.starHighlightAlpha > 0.2f) {
                val r = 9.5f * hScale
                val inner = r * 0.35f
                val star = paths.starHighlight
                star.reset()
                star.moveTo(hCenter.x, hCenter.y - r)
                star.lineTo(hCenter.x + inner, hCenter.y - inner)
                star.lineTo(hCenter.x + r, hCenter.y)
                star.lineTo(hCenter.x + inner, hCenter.y + inner)
                star.lineTo(hCenter.x, hCenter.y + r)
                star.lineTo(hCenter.x - inner, hCenter.y + inner)
                star.lineTo(hCenter.x - r, hCenter.y)
                star.lineTo(hCenter.x - inner, hCenter.y - inner)
                star.close()
                drawPath(star, color = Color.White.copy(alpha = pose.starHighlightAlpha.coerceIn(0f, 1f)))
            } else {
                drawCircle(
                    color = Color.White,
                    radius = 9.2f * hScale,
                    center = hCenter
                )
            }
            if (showSmallHighlight) {
                drawCircle(
                    color = Color.White,
                    radius = 4.2f * hScale,
                    center = Offset(
                        center.x + rx * 0.30f + pose.pupilOffsetX * 4f,
                        center.y + effectiveRy * 0.28f + pose.pupilOffsetY * 4f
                    )
                )
            }
        }

        // Lower lid brimming water highlight (Sad)
        if (pose.lowerLidWaterAlpha > 0.05f) {
            val water = paths.waterRimPath
            water.reset()
            water.moveTo(center.x - rx * 0.85f, center.y + effectiveRy * 0.45f)
            water.cubicTo(
                center.x - rx * 0.35f, center.y + effectiveRy * 1.05f,
                center.x + rx * 0.35f, center.y + effectiveRy * 1.05f,
                center.x + rx * 0.85f, center.y + effectiveRy * 0.45f
            )
            water.lineTo(center.x + rx, center.y + effectiveRy + 4f)
            water.lineTo(center.x - rx, center.y + effectiveRy + 4f)
            water.close()
            drawPath(water, color = PipTearBlue.copy(alpha = pose.lowerLidWaterAlpha.coerceIn(0f, 1f) * 0.85f))
        }

        // Heavy slanted upper lid (Angry glare)
        if (pose.upperLidCover > 0.02f) {
            val tiltDeg = (if (isLeft) pose.upperLidTiltRad else -pose.upperLidTiltRad) * RAD_TO_DEG
            val lidBottomY = center.y - effectiveRy + effectiveRy * 2f * pose.upperLidCover
            withTransform({
                rotate(degrees = tiltDeg, pivot = Offset(center.x, lidBottomY))
            }) {
                drawRect(
                    color = PipCharcoalBody,
                    topLeft = Offset(center.x - rx * 2f, lidBottomY - effectiveRy * 2.5f),
                    size = Size(rx * 4f, effectiveRy * 2.5f)
                )
                drawLine(
                    color = PipOutlineDark,
                    start = Offset(center.x - rx * 1.8f, lidBottomY),
                    end = Offset(center.x + rx * 1.8f, lidBottomY),
                    strokeWidth = 7.5f,
                    cap = StrokeCap.Round
                )
            }
        }
    }

    if (showSclera || pose.upperLidCover > 0.05f) {
        drawOval(
            color = PipOutlineDark,
            topLeft = Offset(center.x - rx, center.y - effectiveRy),
            size = Size(rx * 2f, effectiveRy * 2f),
            style = Stroke(width = 5.5f)
        )
    }
}

private fun DrawScope.drawPipBrows(pose: PipPose, detailMultiplier: Float) {
    val strokeWidth = 8.5f * max(0.8f, pose.browThicknessScale) * detailMultiplier
    if (pose.leftBrowOpacity > 0.02f) {
        val center = Offset(194f, 154f + pose.leftBrowYOffset)
        withTransform({
            rotate(degrees = pose.leftBrowRotationRad * RAD_TO_DEG, pivot = center)
        }) {
            drawLine(
                color = PipOutlineDark.copy(alpha = pose.leftBrowOpacity.coerceIn(0f, 1f)),
                start = Offset(center.x - 21f, center.y),
                end = Offset(center.x + 21f, center.y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
    if (pose.rightBrowOpacity > 0.02f) {
        val center = Offset(318f, 154f + pose.rightBrowYOffset)
        withTransform({
            rotate(degrees = pose.rightBrowRotationRad * RAD_TO_DEG, pivot = center)
        }) {
            drawLine(
                color = PipOutlineDark.copy(alpha = pose.rightBrowOpacity.coerceIn(0f, 1f)),
                start = Offset(center.x - 21f, center.y),
                end = Offset(center.x + 21f, center.y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
    if (pose.furrowCreaseAlpha > 0.05f) {
        val alpha = pose.furrowCreaseAlpha.coerceIn(0f, 1f)
        drawLine(
            color = PipOutlineDark.copy(alpha = alpha),
            start = Offset(248f, 150f),
            end = Offset(252f, 168f),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = PipOutlineDark.copy(alpha = alpha),
            start = Offset(264f, 150f),
            end = Offset(260f, 168f),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawPipMouth(pose: PipPose, detailMultiplier: Float, paths: PipPaths) {
    val cx = 256f
    val cy = 244f
    val halfW = 17f * pose.mouthWidthScale.coerceIn(0.45f, 1.5f)
    val mouthStroke = Stroke(
        width = 6f * detailMultiplier,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    // 1. Clenched-teeth snarl (Angry)
    if (pose.teethAlpha > 0.35f) {
        val snarlY = 242f
        val h = 11f * pose.mouthOpen.coerceAtLeast(0.5f)
        val mPath = paths.mouthPath
        mPath.reset()
        mPath.moveTo(cx - halfW, snarlY + 3f)
        mPath.cubicTo(cx - halfW * 0.5f, snarlY - h * 0.75f, cx + halfW * 0.5f, snarlY - h * 0.75f, cx + halfW, snarlY + 3f)
        mPath.cubicTo(cx + halfW * 0.7f, snarlY + h * 1.0f, cx - halfW * 0.7f, snarlY + h * 1.0f, cx - halfW, snarlY + 3f)
        mPath.close()

        drawPath(mPath, color = Color.White.copy(alpha = pose.teethAlpha.coerceIn(0f, 1f)))
        clipPath(mPath) {
            for (divX in listOf(cx - halfW * 0.45f, cx, cx + halfW * 0.45f)) {
                drawLine(
                    color = PipOutlineDark,
                    start = Offset(divX, snarlY - h),
                    end = Offset(divX, snarlY + h * 1.2f),
                    strokeWidth = 3.5f
                )
            }
        }
        drawPath(mPath, color = PipOutlineDark, style = mouthStroke)
        return
    }

    // 2. Wavy wobbling mouth (Nervous)
    if (pose.mouthWavyAmount > 0.35f) {
        val waveAmp = 5.5f * pose.mouthWavyAmount
        val wPath = paths.mouthPath
        wPath.reset()
        wPath.moveTo(cx - halfW, cy + 2f)
        wPath.cubicTo(cx - halfW * 0.65f, cy - waveAmp, cx - halfW * 0.35f, cy + waveAmp, cx, cy)
        wPath.cubicTo(cx + halfW * 0.35f, cy - waveAmp, cx + halfW * 0.65f, cy + waveAmp, cx + halfW, cy + 2f)
        drawPath(wPath, color = PipOutlineDark, style = mouthStroke)
        return
    }

    // 3. Tall "O" mouth (Surprised) or sleepy tiny open mouth
    if (pose.mouthOpen > 0.2f && pose.mouthCurve in -0.25f..0.25f && pose.tongueAlpha < 0.2f) {
        val rx = halfW * 0.68f
        val ry = 16f * pose.mouthOpen
        val oy = 240f
        drawOval(
            color = PipMouthInterior,
            topLeft = Offset(cx - rx, oy - ry * 0.35f),
            size = Size(rx * 2f, ry * 2f)
        )
        drawOval(
            color = PipOutlineDark,
            topLeft = Offset(cx - rx, oy - ry * 0.35f),
            size = Size(rx * 2f, ry * 2f),
            style = mouthStroke
        )
        return
    }

    // 4. Open smile with tongue (Happy / Excited) below the beak
    if (pose.mouthOpen > 0.2f && pose.mouthCurve > 0.2f) {
        val openTop = 229f
        val openH = 24f * pose.mouthOpen
        val mPath = paths.mouthPath
        mPath.reset()
        mPath.moveTo(cx - halfW, openTop)
        mPath.cubicTo(cx - halfW * 0.4f, openTop + 3f, cx + halfW * 0.4f, openTop + 3f, cx + halfW, openTop)
        mPath.cubicTo(cx + halfW * 0.85f, openTop + openH, cx - halfW * 0.85f, openTop + openH, cx - halfW, openTop)
        mPath.close()

        drawPath(mPath, color = PipMouthInterior)
        if (pose.tongueAlpha > 0.1f) {
            clipPath(mPath) {
                drawOval(
                    color = PipTonguePink.copy(alpha = pose.tongueAlpha.coerceIn(0f, 1f)),
                    topLeft = Offset(cx - halfW * 0.62f, openTop + openH * 0.42f),
                    size = Size(halfW * 1.24f, openH * 0.72f)
                )
            }
        }
        drawPath(mPath, color = PipOutlineDark, style = mouthStroke)
        return
    }

    // 5. Closed / downturned / crooked curve (Calm, Sad, Curious)
    val curveLift = -pose.mouthCurve * 14f
    val tiltOffset = pose.mouthCrookedTilt * 10f
    val cPath = paths.mouthPath
    cPath.reset()
    cPath.moveTo(cx - halfW, cy - tiltOffset)
    cPath.cubicTo(
        cx - halfW * 0.35f, cy - curveLift,
        cx + halfW * 0.35f, cy - curveLift,
        cx + halfW, cy + tiltOffset
    )
    drawPath(cPath, color = PipOutlineDark, style = mouthStroke)
}

private fun DrawScope.drawPipEffects(
    pose: PipPose,
    phase: Float,
    detailMultiplier: Float,
    paths: PipPaths
) {
    val p = phase - phase.toInt()
    val wave = sin(p * 2f * PI.toFloat())

    // 1. Anger mark (pulsing red cross-vein at upper right of head) + white steam puffs with soft grey outline
    if (pose.angerMarkStrength > 0.05f) {
        val alpha = pose.angerMarkStrength.coerceIn(0f, 1f)
        val pulse = 0.9f + 0.18f * wave
        val cx = 352f
        val cy = 102f
        val r = 13f * pulse * detailMultiplier
        val markStroke = Stroke(width = 6f * detailMultiplier, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val mPath = paths.effectPath
        mPath.reset()
        mPath.moveTo(cx - r, cy - r * 0.35f)
        mPath.quadraticTo(cx - r * 0.25f, cy - r * 0.25f, cx - r * 0.35f, cy - r)
        mPath.moveTo(cx + r, cy - r * 0.35f)
        mPath.quadraticTo(cx + r * 0.25f, cy - r * 0.25f, cx + r * 0.35f, cy - r)
        mPath.moveTo(cx - r, cy + r * 0.35f)
        mPath.quadraticTo(cx - r * 0.25f, cy + r * 0.25f, cx - r * 0.35f, cy + r)
        mPath.moveTo(cx + r, cy + r * 0.35f)
        mPath.quadraticTo(cx + r * 0.25f, cy + r * 0.25f, cx + r * 0.35f, cy + r)
        drawPath(mPath, color = PipAngerRed.copy(alpha = alpha), style = markStroke)
    }

    if (pose.steamStrength > 0.05f) {
        val alpha = pose.steamStrength.coerceIn(0f, 1f) * (1f - p * 0.45f)
        val rise = p * 18f
        val steamOutline = Stroke(width = 3f * detailMultiplier)
        for (sideX in listOf(84f, 428f)) {
            val cy = 204f - rise
            val sign = if (sideX < 256f) -1f else 1f
            for ((dx, dy, rad) in listOf(
                Triple(0f, 0f, 13f),
                Triple(sign * 10f, -8f, 10f),
                Triple(-sign * 8f, -6f, 9f)
            )) {
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.95f),
                    radius = rad * detailMultiplier,
                    center = Offset(sideX + dx, cy + dy)
                )
                drawCircle(
                    color = Color(0xFF9AA0A6).copy(alpha = alpha * 0.7f),
                    radius = rad * detailMultiplier,
                    center = Offset(sideX + dx, cy + dy),
                    style = steamOutline
                )
            }
        }
    }

    // 2. Tears (thick blue streams with lighter core over the scarf + falling drops) & cool-blue rain ticks
    if (pose.tearStrength > 0.05f) {
        val alpha = pose.tearStrength.coerceIn(0f, 1f)
        for (tx in listOf(188f, 324f)) {
            drawLine(
                color = PipTearBlue.copy(alpha = alpha * 0.92f),
                start = Offset(tx, 210f),
                end = Offset(tx, 314f),
                strokeWidth = 11f * detailMultiplier,
                cap = StrokeCap.Round
            )
            drawLine(
                color = PipTearCore.copy(alpha = alpha * 0.85f),
                start = Offset(tx, 214f),
                end = Offset(tx, 308f),
                strokeWidth = 4.5f * detailMultiplier,
                cap = StrokeCap.Round
            )
            val dropY = 318f + p * 22f
            drawCircle(
                color = PipTearBlue.copy(alpha = alpha * (1f - p * 0.55f)),
                radius = 5.5f * detailMultiplier,
                center = Offset(tx, dropY)
            )
        }
    }

    if (pose.rainTickStrength > 0.05f) {
        val alpha = pose.rainTickStrength.coerceIn(0f, 1f) * 0.75f
        val rainColor = PipTearBlue.copy(alpha = alpha)
        val rainStroke = 4.5f * detailMultiplier
        for (rx in listOf(96f, 416f)) {
            drawLine(
                color = rainColor,
                start = Offset(rx, 108f + p * 10f),
                end = Offset(rx, 128f + p * 10f),
                strokeWidth = rainStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = rainColor,
                start = Offset(rx + if (rx < 256f) 14f else -14f, 134f + p * 10f),
                end = Offset(rx + if (rx < 256f) 14f else -14f, 150f + p * 10f),
                strokeWidth = rainStroke,
                cap = StrokeCap.Round
            )
        }
    }

    // 3. Sweat drop sliding down temple (blue with lighter core)
    if (pose.sweatStrength > 0.05f) {
        val alpha = pose.sweatStrength.coerceIn(0f, 1f)
        val sx = 392f
        val sy = 136f + p * 20f
        val s = detailMultiplier
        val drop = paths.tearDropPath
        drop.reset()
        drop.moveTo(sx, sy - 15f * s)
        drop.cubicTo(sx + 11f * s, sy, sx + 10f * s, sy + 13f * s, sx, sy + 13f * s)
        drop.cubicTo(sx - 10f * s, sy + 13f * s, sx - 11f * s, sy, sx, sy - 15f * s)
        drop.close()
        drawPath(drop, color = PipSweatBlue.copy(alpha = alpha))
        drawCircle(color = PipTearCore.copy(alpha = alpha * 0.85f), radius = 3.5f * s, center = Offset(sx - 2f * s, sy + 3f * s))
        drawPath(drop, color = PipOutlineDark.copy(alpha = alpha * 0.75f), style = Stroke(width = 3.5f * detailMultiplier))
    }

    // 3b. Nervous tremble squiggle lines at both sides
    if (pose.trembleLinesStrength > 0.05f) {
        val alpha = pose.trembleLinesStrength.coerceIn(0f, 1f) * 0.75f
        val tStroke = Stroke(width = 4.5f * detailMultiplier, cap = StrokeCap.Round, join = StrokeJoin.Round)
        for (sideX in listOf(96f, 416f)) {
            val tp = paths.effectPath
            tp.reset()
            tp.moveTo(sideX, 312f)
            tp.lineTo(sideX - 5f, 326f)
            tp.lineTo(sideX + 5f, 340f)
            tp.lineTo(sideX - 5f, 354f)
            tp.lineTo(sideX, 368f)
            drawPath(tp, color = PipOutlineDark.copy(alpha = alpha), style = tStroke)
        }
    }

    // 4. Calm drifting purple sparkles
    if (pose.sparkleStrength > 0.05f) {
        val alpha = pose.sparkleStrength.coerceIn(0f, 1f)
        val purpleSpark = PipPurpleEffect.copy(alpha = alpha * 0.8f)
        val sScale = (0.85f + 0.25f * cos(p * 2f * PI.toFloat())) * detailMultiplier
        for ((sx, sy, r) in listOf(
            Triple(96f, 146f, 12f),
            Triple(416f, 122f, 11f),
            Triple(426f, 152f, 8f)
        )) {
            val sr = r * sScale
            val inner = sr * 0.28f
            val sp = paths.effectPath
            sp.reset()
            sp.moveTo(sx, sy - sr)
            sp.lineTo(sx + inner, sy - inner)
            sp.lineTo(sx + sr, sy)
            sp.lineTo(sx + inner, sy + inner)
            sp.lineTo(sx, sy + sr)
            sp.lineTo(sx - inner, sy + inner)
            sp.lineTo(sx - sr, sy)
            sp.lineTo(sx - inner, sy - inner)
            sp.close()
            drawPath(sp, color = purpleSpark)
        }
    }

    // 4b. Happy & Excited gold spark lines radiating at upper right (and upper left for Excited)
    if (pose.sparkLineStrength > 0.05f) {
        val alpha = pose.sparkLineStrength.coerceIn(0f, 1f)
        val gold = PipGoldSpark.copy(alpha = alpha)
        val sStroke = Stroke(width = 6.5f * detailMultiplier, cap = StrokeCap.Round)
        // Upper right spark lines (both Happy & Excited)
        drawLine(gold, Offset(384f, 108f), Offset(404f, 82f), strokeWidth = sStroke.width, cap = StrokeCap.Round)
        drawLine(gold, Offset(396f, 126f), Offset(424f, 118f), strokeWidth = sStroke.width, cap = StrokeCap.Round)
        // Upper left spark lines (Excited burst)
        if (pose.sparkLineStrength > 0.75f) {
            val burstAlpha = ((pose.sparkLineStrength - 0.75f) / 0.25f).coerceIn(0f, 1f)
            val burstGold = PipGoldSpark.copy(alpha = burstAlpha)
            drawLine(burstGold, Offset(128f, 108f), Offset(108f, 82f), strokeWidth = sStroke.width, cap = StrokeCap.Round)
            drawLine(burstGold, Offset(116f, 126f), Offset(88f, 118f), strokeWidth = sStroke.width, cap = StrokeCap.Round)
        }
    }

    // 5. Curious purple "?" bobbing at upper right
    if (pose.questionMarkStrength > 0.05f) {
        val alpha = pose.questionMarkStrength.coerceIn(0f, 1f)
        val bob = wave * 6f
        val qx = 376f
        val qy = 84f + bob
        val qs = detailMultiplier
        val qColor = PipPurpleEffect.copy(alpha = alpha)
        val qPath = paths.effectPath
        qPath.reset()
        qPath.moveTo(qx - 10f * qs, qy - 14f * qs)
        qPath.cubicTo(qx - 10f * qs, qy - 28f * qs, qx + 14f * qs, qy - 28f * qs, qx + 14f * qs, qy - 14f * qs)
        qPath.cubicTo(qx + 14f * qs, qy - 4f * qs, qx + 2f * qs, qy - 2f * qs, qx + 2f * qs, qy + 8f * qs)
        drawPath(qPath, color = qColor, style = Stroke(width = 7.5f * detailMultiplier, cap = StrokeCap.Round))
        drawCircle(color = qColor, radius = 4.2f * detailMultiplier, center = Offset(qx + 2f * qs, qy + 19f * qs))
    }

    // 6. Surprised orange "!" at upper right and shake lines at sides
    if (pose.exclamationStrength > 0.05f) {
        val alpha = pose.exclamationStrength.coerceIn(0f, 1f)
        val pop = wave * 5f
        val exColor = PipOrangeExclaim.copy(alpha = alpha)
        val ex = 370f
        drawLine(
            color = exColor,
            start = Offset(ex, 62f + pop),
            end = Offset(ex, 92f + pop),
            strokeWidth = 9f * detailMultiplier,
            cap = StrokeCap.Round
        )
        drawCircle(color = exColor, radius = 5f * detailMultiplier, center = Offset(ex, 106f + pop))
        for (sign in listOf(-1f, 1f)) {
            val sx = 256f + sign * 158f
            drawLine(
                color = PipGoldSpark.copy(alpha = alpha * 0.85f),
                start = Offset(sx, 140f),
                end = Offset(sx + sign * 16f, 130f),
                strokeWidth = 5.5f * detailMultiplier,
                cap = StrokeCap.Round
            )
            drawLine(
                color = PipGoldSpark.copy(alpha = alpha * 0.85f),
                start = Offset(sx, 166f),
                end = Offset(sx + sign * 18f, 166f),
                strokeWidth = 5.5f * detailMultiplier,
                cap = StrokeCap.Round
            )
        }
    }

    // 7. Sleepy purple Zzz & snot bubble
    if (pose.sleepZzzStrength > 0.05f) {
        val alpha = pose.sleepZzzStrength.coerceIn(0f, 1f)
        val zColor = PipPurpleEffect.copy(alpha = alpha)
        val zStroke = Stroke(width = 5.5f * detailMultiplier, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val drift = p * 14f
        for ((zx, zy, szRaw) in listOf(
            Triple(354f, 114f - drift, 12f),
            Triple(380f, 86f - drift * 1.1f, 16f),
            Triple(408f, 56f - drift * 1.2f, 20f)
        )) {
            val sz = szRaw * detailMultiplier
            val zp = paths.effectPath
            zp.reset()
            zp.moveTo(zx - sz * 0.5f, zy - sz * 0.5f)
            zp.lineTo(zx + sz * 0.5f, zy - sz * 0.5f)
            zp.lineTo(zx - sz * 0.5f, zy + sz * 0.5f)
            zp.lineTo(zx + sz * 0.5f, zy + sz * 0.5f)
            drawPath(zp, color = zColor, style = zStroke)
        }
    }

    if (pose.snoreBubbleStrength > 0.05f) {
        val alpha = pose.snoreBubbleStrength.coerceIn(0f, 1f)
        val r = (10f + 7f * (0.5f + 0.5f * wave)) * detailMultiplier
        val bx = 274f
        val by = 224f
        drawCircle(
            color = PipSweatBlue.copy(alpha = alpha * 0.55f),
            radius = r,
            center = Offset(bx, by)
        )
        drawCircle(
            color = PipOutlineDark.copy(alpha = alpha * 0.65f),
            radius = r,
            center = Offset(bx, by),
            style = Stroke(width = 3.5f)
        )
        drawCircle(
            color = Color.White.copy(alpha = alpha * 0.85f),
            radius = r * 0.28f,
            center = Offset(bx - r * 0.35f, by - r * 0.35f)
        )
    }
}

@Preview(name = "Silhouette Test 120dp", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun PipSilhouettePreview() {
    Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
        PipCanvas(
            pose = PipPoses.forMood(PipMood.CALM),
            modifier = Modifier.size(120.dp),
            silhouetteOnly = true
        )
    }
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

@Preview(name = "All 9 Moods 120dp + 28dp/48dp/62dp Strip", showBackground = true, widthDp = 760, heightDp = 600)
@Composable
private fun PipAllMoodsAndSizesPreview() {
    CompositionLocalProvider(LocalDensity provides Density(2f)) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val topRowItems: List<PipMood?> = listOf(null) + PipMood.entries.take(4)
            val bottomRowItems: List<PipMood?> = PipMood.entries.drop(4)
            listOf(topRowItems, bottomRowItems).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { mood ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (mood == null) {
                                Box(
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PipCanvas(
                                        pose = PipPoses.forMood(PipMood.CALM),
                                        modifier = Modifier.size(120.dp),
                                        silhouetteOnly = true
                                    )
                                }
                                Text("silhouette", fontSize = 11.sp)
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(CircleShape)
                                        .pipMoodBackdrop(moodBackdropColor(mood), moodAccentColor(mood)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PipCanvas(
                                        pose = PipPoses.forMood(mood),
                                        faceTint = moodAccentColor(mood),
                                        modifier = Modifier.size(120.dp)
                                    )
                                }
                                Text(mood.name.lowercase(), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PipMood.entries.forEach { mood ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .pipMoodBackdrop(moodBackdropColor(mood), moodAccentColor(mood)),
                        contentAlignment = Alignment.Center
                    ) {
                        PipCanvas(pose = PipPoses.forMood(mood), faceTint = moodAccentColor(mood), modifier = Modifier.size(28.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PipMood.entries.forEach { mood ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .pipMoodBackdrop(moodBackdropColor(mood), moodAccentColor(mood)),
                        contentAlignment = Alignment.Center
                    ) {
                        PipCanvas(pose = PipPoses.forMood(mood), faceTint = moodAccentColor(mood), modifier = Modifier.size(48.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(PipMood.HAPPY, PipMood.ANGRY, PipMood.SAD).forEach { mood ->
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .pipMoodBackdrop(moodBackdropColor(mood), moodAccentColor(mood)),
                        contentAlignment = Alignment.Center
                    ) {
                        PipCanvas(
                            pose = PipPoses.forMood(mood),
                            faceTint = moodAccentColor(mood),
                            zoomFace = true,
                            modifier = Modifier.size(62.dp)
                        )
                    }
                }
            }
        }
    }
}
