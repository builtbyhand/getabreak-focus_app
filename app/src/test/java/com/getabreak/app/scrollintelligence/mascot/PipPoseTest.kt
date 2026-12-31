package com.getabreak.app.scrollintelligence.mascot

import org.junit.Assert.assertEquals
import org.junit.Test

class PipPoseTest {

    @Test
    fun `every PipMood maps to a pose matching the RML table`() {
        assertEquals(10, PipMood.entries.size)

        val calm = PipPoses.forMood(PipMood.CALM)
        assertEquals(0f, calm.bodyRotationRad, 0.0001f)
        assertEquals(0f, calm.leftBrowOpacity, 0.0001f)
        assertEquals(0.25f, calm.blushAlpha, 0.0001f)
        assertEquals(PipDeco.NONE, calm.deco)

        val happy = PipPoses.forMood(PipMood.HAPPY)
        assertEquals(-0.03f, happy.bodyRotationRad, 0.0001f)
        assertEquals(192f, happy.leftBrowY, 0.0001f)
        assertEquals(-0.14f, happy.leftBrowRotationRad, 0.0001f)
        assertEquals(0.65f, happy.blushAlpha, 0.0001f)
        assertEquals(PipDeco.SPARKLES, happy.deco)

        val excited = PipPoses.forMood(PipMood.EXCITED)
        assertEquals(1.15f, excited.beakScaleX, 0.0001f)
        assertEquals(1.2f, excited.beakScaleY, 0.0001f)
        assertEquals(1.18f, excited.leftEyeScaleX, 0.0001f)
        assertEquals(-0.38f, excited.rightWingRotationRad, 0.0001f)
        assertEquals(PipDeco.SPARKLES, excited.deco)

        val sad = PipPoses.forMood(PipMood.SAD)
        assertEquals(-0.04f, sad.bodyRotationRad, 0.0001f)
        assertEquals(0.2f, sad.blushAlpha, 0.0001f)
        assertEquals(0.88f, sad.leftEyeScaleX, 0.0001f)
        assertEquals(0.82f, sad.leftEyeScaleY, 0.0001f)
        assertEquals(PipDeco.TEAR, sad.deco)

        val angry = PipPoses.forMood(PipMood.ANGRY)
        assertEquals(0.04f, angry.bodyRotationRad, 0.0001f)
        assertEquals(0.36f, angry.leftBrowRotationRad, 0.0001f)
        assertEquals(-0.36f, angry.rightBrowRotationRad, 0.0001f)
        assertEquals(0.72f, angry.leftEyeScaleY, 0.0001f)
        assertEquals(PipDeco.ANGRY_MARKS, angry.deco)

        val surprised = PipPoses.forMood(PipMood.SURPRISED)
        assertEquals(184f, surprised.leftBrowY, 0.0001f)
        assertEquals(0.65f, surprised.beakScaleX, 0.0001f)
        assertEquals(1.15f, surprised.beakScaleY, 0.0001f)
        assertEquals(1.25f, surprised.leftEyeScaleX, 0.0001f)
        assertEquals(PipDeco.SPARKLES, surprised.deco)

        val love = PipPoses.forMood(PipMood.LOVE)
        assertEquals(0.05f, love.bodyRotationRad, 0.0001f)
        assertEquals(0.85f, love.blushAlpha, 0.0001f)
        assertEquals(1.1f, love.leftEyeScaleX, 0.0001f)
        assertEquals(PipDeco.HEARTS, love.deco)

        val sleepy = PipPoses.forMood(PipMood.SLEEPY)
        assertEquals(0.06f, sleepy.bodyRotationRad, 0.0001f)
        assertEquals(0.88f, sleepy.eyelidScaleY, 0.0001f)
        assertEquals(0.9f, sleepy.beakScaleX, 0.0001f)
        assertEquals(0.7f, sleepy.beakScaleY, 0.0001f)
        assertEquals(PipDeco.SLEEP, sleepy.deco)

        val curious = PipPoses.forMood(PipMood.CURIOUS)
        assertEquals(0.1f, curious.bodyRotationRad, 0.0001f)
        assertEquals(188f, curious.leftBrowY, 0.0001f)
        assertEquals(198f, curious.rightBrowY, 0.0001f)
        assertEquals(1.1f, curious.leftEyeScaleX, 0.0001f)
        assertEquals(0.9f, curious.rightEyeScaleX, 0.0001f)
        assertEquals(PipDeco.CURIOUS, curious.deco)

        val nervous = PipPoses.forMood(PipMood.NERVOUS)
        assertEquals(0.35f, nervous.blushAlpha, 0.0001f)
        assertEquals(0.85f, nervous.beakScaleX, 0.0001f)
        assertEquals(0.75f, nervous.beakScaleY, 0.0001f)
        assertEquals(1.15f, nervous.leftEyeScaleX, 0.0001f)
        assertEquals(PipDeco.SWEAT, nervous.deco)
    }
}
