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
            assertTrue("faceTintAlpha exceeds 5% in $mood", p.faceTintAlpha in 0f..0.05f)
            assertTrue("flushAlpha exceeds 25% in $mood", p.flushAlpha in 0f..0.25f)
            val (r, g, b) = p.resolvedFaceRgb()
            assertTrue("Face red left near-white range in $mood: $r", r >= 0.96f)
            assertTrue("Face green left near-white range in $mood: $g", g >= 0.94f)
            assertTrue("Face blue left near-white range in $mood: $b", b >= 0.89f)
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
    fun `flipper poses match mood character language`() {
        val calm = PipPoses.forMood(PipMood.CALM)
        val happy = PipPoses.forMood(PipMood.HAPPY)
        val excited = PipPoses.forMood(PipMood.EXCITED)
        val surprised = PipPoses.forMood(PipMood.SURPRISED)
        val angry = PipPoses.forMood(PipMood.ANGRY)
        val sad = PipPoses.forMood(PipMood.SAD)
        val nervous = PipPoses.forMood(PipMood.NERVOUS)
        val curious = PipPoses.forMood(PipMood.CURIOUS)
        val sleepy = PipPoses.forMood(PipMood.SLEEPY)

        assertTrue("Calm hangs outward ~20deg", calm.leftWingRotationRad >= 0f && calm.rightWingRotationRad <= 0f)
        assertTrue("Happy waves out further than Calm", happy.leftWingRotationRad > calm.leftWingRotationRad && happy.rightWingRotationRad < calm.rightWingRotationRad)
        assertTrue("Excited raises highest and hops", excited.leftWingRotationRad > surprised.leftWingRotationRad && excited.bodyOffsetY < -10f)
        assertTrue("Surprised flings wide", surprised.leftWingRotationRad > happy.leftWingRotationRad)
        assertTrue("Angry holds stiff/down", angry.leftWingRaiseY > 0f && angry.rightWingRaiseY > 0f)
        assertTrue("Sad hangs limp", sad.leftWingRaiseY > 0f && sad.leftWingRotationRad < angry.leftWingRotationRad)
        assertTrue("Nervous pulls in to cheeks", nervous.leftWingRotationRad < -1f && nervous.rightWingRotationRad > 1f)
        assertTrue("Curious puts one flipper to chin", curious.leftWingRotationRad < -1.5f && curious.rightWingRotationRad <= 0f)
        assertTrue("Sleepy rests flippers on belly", sleepy.leftWingRotationRad in -0.9f..-0.4f && sleepy.rightWingRotationRad in 0.4f..0.9f)
    }

    @Test
    fun `calm, curious, and nervous are strongly distinct at 28dp`() {
        val calm = PipPoses.forMood(PipMood.CALM)
        val curious = PipPoses.forMood(PipMood.CURIOUS)
        val nervous = PipPoses.forMood(PipMood.NERVOUS)

        assertTrue("Curious should tilt ~20 degrees", curious.headTiltRad >= 0.33f)
        assertTrue("Nervous should hunch lower", nervous.bodyScaleY <= 0.91f && nervous.bodyOffsetY >= 6f)
        assertTrue("Calm vs Curious smallSizeDist", calm.smallSizeDistanceTo(curious) >= 2.0f)
        assertTrue("Calm vs Nervous smallSizeDist", calm.smallSizeDistanceTo(nervous) >= 2.0f)
        assertTrue("Curious vs Nervous smallSizeDist", curious.smallSizeDistanceTo(nervous) >= 2.0f)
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
