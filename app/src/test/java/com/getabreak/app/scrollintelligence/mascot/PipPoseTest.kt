package com.getabreak.app.scrollintelligence.mascot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PipPoseTest {

    @Test
    fun `every reachable PipMood maps to a valid pose within parameter bounds`() {
        assertEquals(9, PipMood.entries.size)

        for (mood in PipMood.entries) {
            val p = PipPoses.forMood(mood)
            assertTrue("Non-finite values in $mood", p.allFinite())
            assertTrue("leftEyeScaleX out of range in $mood", p.leftEyeScaleX in 0.7f..1.4f)
            assertTrue("leftEyeScaleY out of range in $mood", p.leftEyeScaleY in 0.7f..1.4f)
            assertTrue("rightEyeScaleX out of range in $mood", p.rightEyeScaleX in 0.7f..1.4f)
            assertTrue("rightEyeScaleY out of range in $mood", p.rightEyeScaleY in 0.7f..1.4f)
            assertTrue("pupilScale out of range in $mood", p.pupilScale in 0.35f..1.3f)
            assertTrue("upperLidCover out of range in $mood", p.upperLidCover in 0f..1f)
            assertTrue("mouthCurve out of range in $mood", p.mouthCurve in -1f..1f)
            assertTrue("mouthOpen out of range in $mood", p.mouthOpen in 0f..1f)
            assertTrue("blushAlpha out of range in $mood", p.blushAlpha in 0f..1f)
            assertTrue("faceTintAlpha exceeds 8% in $mood", p.faceTintAlpha in 0f..0.08f)
            assertTrue("flushAlpha exceeds 25% in $mood", p.flushAlpha in 0f..0.25f)
            val (r, g, b) = p.resolvedFaceRgb()
            assertTrue("Face red left near-white range in $mood: $r", r >= 0.94f)
            assertTrue("Face green left near-white range in $mood: $g", g >= 0.92f)
            assertTrue("Face blue left near-white range in $mood: $b", b >= 0.88f)
            assertTrue("bodyScaleX out of range in $mood", p.bodyScaleX in 0.85f..1.15f)
            assertTrue("bodyScaleY out of range in $mood", p.bodyScaleY in 0.85f..1.15f)
        }
    }

    @Test
    fun `no two moods are near-identical in key expressive parameters`() {
        val moods = PipMood.entries
        for (i in moods.indices) {
            for (j in i + 1 until moods.size) {
                val a = PipPoses.forMood(moods[i])
                val b = PipPoses.forMood(moods[j])
                val dist = a.distanceTo(b)
                assertTrue(
                    "Moods ${moods[i]} and ${moods[j]} are too similar (distance=$dist)",
                    dist >= 1.5f
                )
                val smallDist = a.smallSizeDistanceTo(b)
                assertTrue(
                    "Moods ${moods[i]} and ${moods[j]} are too similar at small sizes (smallDist=$smallDist)",
                    smallDist >= 1.0f
                )
            }
        }
    }

    @Test
    fun `interpolating between any two moods yields finite values`() {
        val moods = PipMood.entries
        val fractions = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (aMood in moods) {
            for (bMood in moods) {
                val a = PipPoses.forMood(aMood)
                val b = PipPoses.forMood(bMood)
                for (t in fractions) {
                    val lerped = PipPose.lerp(a, b, t)
                    assertTrue(
                        "Non-finite interpolated pose between $aMood and $bMood at t=$t",
                        lerped.allFinite()
                    )
                }
            }
        }
    }
}
