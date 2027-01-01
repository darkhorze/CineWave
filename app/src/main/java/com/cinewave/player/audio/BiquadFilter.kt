package com.cinewave.player.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * RBJ Audio EQ Cookbook second-order IIR biquad filter using double-precision state
 * for numerical stability at low frequencies (e.g. 31 Hz at 48/96 kHz).
 */
class BiquadFilter {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0

    private var z1 = 0.0
    private var z2 = 0.0

    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }

    fun setBypass() {
        b0 = 1.0; b1 = 0.0; b2 = 0.0
        a1 = 0.0; a2 = 0.0
    }

    fun setPeaking(sampleRate: Int, freqHz: Double, gainDb: Double, q: Double = 1.414) {
        if (kotlin.math.abs(gainDb) < 0.01 || freqHz >= sampleRate * 0.48) {
            setBypass()
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * freqHz / sampleRate
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / (2.0 * q)

        val a0 = 1.0 + alpha / a
        b0 = (1.0 + alpha * a) / a0
        b1 = (-2.0 * cosW) / a0
        b2 = (1.0 - alpha * a) / a0
        a1 = (-2.0 * cosW) / a0
        a2 = (1.0 - alpha / a) / a0
    }

    fun setLowShelf(sampleRate: Int, freqHz: Double, gainDb: Double, slope: Double = 0.9) {
        if (kotlin.math.abs(gainDb) < 0.01 || freqHz >= sampleRate * 0.48) {
            setBypass()
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * freqHz / sampleRate
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha)) / a0
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW)) / a0
        b2 = (a * ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha)) / a0
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW)) / a0
        a2 = ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha) / a0
    }

    fun setHighShelf(sampleRate: Int, freqHz: Double, gainDb: Double, slope: Double = 0.9) {
        if (kotlin.math.abs(gainDb) < 0.01 || freqHz >= sampleRate * 0.48) {
            setBypass()
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * freqHz / sampleRate
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha)) / a0
        b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW)) / a0
        b2 = (a * ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha)) / a0
        a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW)) / a0
        a2 = ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha) / a0
    }

    fun setLowPass(sampleRate: Int, freqHz: Double, q: Double = 0.707) {
        val clamped = freqHz.coerceIn(20.0, sampleRate * 0.45)
        val omega = 2.0 * PI * clamped / sampleRate
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / (2.0 * q)

        val a0 = 1.0 + alpha
        b0 = ((1.0 - cosW) * 0.5) / a0
        b1 = (1.0 - cosW) / a0
        b2 = ((1.0 - cosW) * 0.5) / a0
        a1 = (-2.0 * cosW) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun setBandPass(sampleRate: Int, freqHz: Double, q: Double = 1.0) {
        val clamped = freqHz.coerceIn(40.0, sampleRate * 0.45)
        val omega = 2.0 * PI * clamped / sampleRate
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / (2.0 * q)

        val a0 = 1.0 + alpha
        b0 = alpha / a0
        b1 = 0.0
        b2 = -alpha / a0
        a1 = (-2.0 * cosW) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun process(input: Float): Float {
        val x = input.toDouble()
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        // Prevent denormals from accumulating
        if (kotlin.math.abs(z1) < 1e-18) z1 = 0.0
        if (kotlin.math.abs(z2) < 1e-18) z2 = 0.0
        return y.toFloat()
    }
}
