package com.cinewave.player.util

import android.content.pm.ActivityInfo
import com.cinewave.player.data.model.OrientationMode

enum class DetectedOrientation {
    PORTRAIT,
    LANDSCAPE
}

object OrientationHelper {

    /**
     * Maps raw OrientationEventListener degrees [0..359] (or ORIENTATION_UNKNOWN = -1)
     * into PORTRAIT or LANDSCAPE using a ±25° deadzone around each cardinal angle
     * so diagonal tilting never triggers jittery suggestions.
     */
    fun classifySensorAngle(angleDegrees: Int): DetectedOrientation? {
        if (angleDegrees < 0 || angleDegrees >= 360) return null
        return when {
            angleDegrees <= 25 || angleDegrees >= 335 -> DetectedOrientation.PORTRAIT
            angleDegrees in 155..205 -> DetectedOrientation.PORTRAIT
            angleDegrees in 65..115 -> DetectedOrientation.LANDSCAPE
            angleDegrees in 245..295 -> DetectedOrientation.LANDSCAPE
            else -> null
        }
    }

    /**
     * Translates an [OrientationMode] + video stream dimensions into the Android
     * ActivityInfo.SCREEN_ORIENTATION_* constant.
     */
    fun resolveActivityOrientation(
        mode: OrientationMode,
        videoWidth: Int,
        videoHeight: Int
    ): Int = when (mode) {
        OrientationMode.AUTO_SENSOR -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        OrientationMode.AUTO_SYSTEM -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        OrientationMode.AUTO_VIDEO -> when {
            videoWidth <= 0 || videoHeight <= 0 -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            videoHeight > videoWidth -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    }

    /**
     * Quick toggle action for the player's one-tap Rotate button: flips cleanly
     * to the opposite orientation from the current display orientation.
     */
    fun toggledOrientationMode(isCurrentlyLandscape: Boolean): OrientationMode {
        return if (isCurrentlyLandscape) OrientationMode.PORTRAIT else OrientationMode.LANDSCAPE
    }
}
