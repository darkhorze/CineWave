package com.cinewave.player.util

import android.content.pm.ActivityInfo
import com.cinewave.player.data.model.OrientationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrientationHelperTest {

    @Test
    fun classifySensorAngleHandlesCardinalsAndDeadzones() {
        assertEquals(DetectedOrientation.PORTRAIT, OrientationHelper.classifySensorAngle(0))
        assertEquals(DetectedOrientation.PORTRAIT, OrientationHelper.classifySensorAngle(350))
        assertEquals(DetectedOrientation.PORTRAIT, OrientationHelper.classifySensorAngle(180))
        assertEquals(DetectedOrientation.LANDSCAPE, OrientationHelper.classifySensorAngle(90))
        assertEquals(DetectedOrientation.LANDSCAPE, OrientationHelper.classifySensorAngle(270))

        // Deadzones near diagonals & invalid angles must return null
        assertNull(OrientationHelper.classifySensorAngle(-1))
        assertNull(OrientationHelper.classifySensorAngle(45))
        assertNull(OrientationHelper.classifySensorAngle(135))
        assertNull(OrientationHelper.classifySensorAngle(225))
        assertNull(OrientationHelper.classifySensorAngle(315))
    }

    @Test
    fun resolveActivityOrientationMatchesAllModes() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
            OrientationHelper.resolveActivityOrientation(OrientationMode.AUTO_SENSOR, 1920, 1080)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            OrientationHelper.resolveActivityOrientation(OrientationMode.AUTO_SYSTEM, 1920, 1080)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            OrientationHelper.resolveActivityOrientation(OrientationMode.AUTO_VIDEO, 1920, 1080)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
            OrientationHelper.resolveActivityOrientation(OrientationMode.AUTO_VIDEO, 1080, 1920)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
            OrientationHelper.resolveActivityOrientation(OrientationMode.AUTO_VIDEO, 0, 0)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            OrientationHelper.resolveActivityOrientation(OrientationMode.LANDSCAPE, 1080, 1920)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
            OrientationHelper.resolveActivityOrientation(OrientationMode.PORTRAIT, 1920, 1080)
        )
    }

    @Test
    fun toggledOrientationFlipsOppositeToCurrent() {
        assertEquals(OrientationMode.PORTRAIT, OrientationHelper.toggledOrientationMode(isCurrentlyLandscape = true))
        assertEquals(OrientationMode.LANDSCAPE, OrientationHelper.toggledOrientationMode(isCurrentlyLandscape = false))
    }
}
