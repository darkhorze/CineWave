package com.cinewave.player.audio

import com.cinewave.player.data.model.AudioEffectProfile
import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.ChannelMode
import com.cinewave.player.data.model.DolbyEffectMode
import com.cinewave.player.data.model.DtsEffectMode
import com.cinewave.player.data.model.EqPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class DspCoreEngineTest {

    private fun rms(samples: FloatArray): Double {
        var sum = 0.0
        for (s in samples) sum += s * s
        return sqrt(sum / samples.size.coerceAtLeast(1))
    }

    @Test
    fun biquadPeakingBoostsTargetFrequency() {
        val filter = BiquadFilter()
        val sr = 48_000
        filter.setPeaking(sr, freqHz = 1000.0, gainDb = 9.0, q = 1.414)

        val in1k = FloatArray(4000) { i -> (0.25 * sin(2.0 * PI * 1000.0 * i / sr)).toFloat() }
        val out1k = FloatArray(4000) { i -> filter.process(in1k[i]) }

        // Measure steady-state second half
        val gainRatio = rms(out1k.copyOfRange(2000, 4000)) / rms(in1k.copyOfRange(2000, 4000))
        // +9 dB is ~2.82x amplitude
        assertTrue("Expected ~2.82x boost at 1kHz, got $gainRatio", gainRatio > 2.4 && gainRatio < 3.2)
    }

    @Test
    fun virtual71HandlesDiscrete8ChannelsWithSpatialSeparation() {
        val engine = DspCoreEngine()
        engine.configure(sampleRate = 48_000, inputChannels = 8)
        engine.updateSettings(AudioSettings().applyProfile(AudioEffectProfile.VIRTUAL_7_1))

        val out = FloatArray(2)
        // Drive only Side-Left (Android 7.1 index 6 = SL, index 7 = SR)
        var leftEnergy = 0.0
        var rightEnergy = 0.0
        for (i in 0 until 2048) {
            val sig = (0.5 * sin(2.0 * PI * 600.0 * i / 48_000)).toFloat()
            val frame = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, sig, 0f)
            engine.processFrame(frame, out)
            assertTrue("Output must be finite", out[0].isFinite() && out[1].isFinite())
            leftEnergy += out[0] * out[0]
            rightEnergy += out[1] * out[1]
        }

        assertTrue("Virtual 7.1 SL must localize louder to left ear (L=$leftEnergy, R=$rightEnergy)", leftEnergy > rightEnergy * 1.8)
    }

    @Test
    fun dolbyNightModeCompressesDynamicPeaksAndBoostsQuietDialogue() {
        val engine = DspCoreEngine()
        engine.configure(sampleRate = 48_000, inputChannels = 2)
        engine.updateSettings(AudioSettings().applyProfile(AudioEffectProfile.DOLBY_NIGHT))

        val out = FloatArray(2)
        val quietOut = FloatArray(4000)
        for (i in 0 until 4000) {
            val s = (0.04 * sin(2.0 * PI * 1800.0 * i / 48_000)).toFloat()
            engine.processFrame(floatArrayOf(s, s), out)
            quietOut[i] = out[0]
        }
        val quietGain = rms(quietOut.copyOfRange(2500, 4000)) / (0.04 / sqrt(2.0))

        engine.resetState()
        val loudOut = FloatArray(4000)
        for (i in 0 until 4000) {
            val s = (0.85 * sin(2.0 * PI * 500.0 * i / 48_000)).toFloat()
            engine.processFrame(floatArrayOf(s, s), out)
            loudOut[i] = out[0]
        }
        val loudGain = rms(loudOut.copyOfRange(2500, 4000)) / (0.85 / sqrt(2.0))

        assertTrue("Night mode should lift quiet signals more than loud signals (quiet=$quietGain, loud=$loudGain)", quietGain > loudGain * 1.6)
    }

    @Test
    fun dtsXImmersiveProducesStableStereoExpansion() {
        val engine = DspCoreEngine()
        engine.configure(sampleRate = 48_000, inputChannels = 2)
        engine.updateSettings(AudioSettings().applyProfile(AudioEffectProfile.DTS_X_STYLE))

        val out = FloatArray(2)
        var nonZero = false
        for (i in 0 until 4096) {
            val fl = (0.35 * sin(2.0 * PI * 100.0 * i / 48_000)).toFloat()
            val fr = (0.35 * sin(2.0 * PI * 320.0 * i / 48_000)).toFloat()
            engine.processFrame(floatArrayOf(fl, fr), out)
            assertTrue("DTS:X output must stay finite", out[0].isFinite() && out[1].isFinite())
            assertTrue("DTS:X output must stay soft-limited within [-1, 1]", abs(out[0]) <= 1.0f && abs(out[1]) <= 1.0f)
            if (abs(out[0]) > 0.05f) nonZero = true
        }
        assertTrue(nonZero)
    }

    @Test
    fun volumeBoostSoftLimiterPreventsHardClipping() {
        val limitedHigh = DspCoreEngine.softLimitSample(2.8f)
        val limitedNeg = DspCoreEngine.softLimitSample(-3.5f)
        assertTrue(limitedHigh in 0.85f..1.0f)
        assertTrue(limitedNeg in -1.0f..-0.85f)
        assertEquals(0.4f, DspCoreEngine.softLimitSample(0.4f), 0.0001f)
    }

    @Test
    fun monoAndSwapChannelModesWorkCorrectly() {
        val engine = DspCoreEngine()
        engine.configure(48_000, 2)
        engine.updateSettings(AudioSettings(channelMode = ChannelMode.MONO))
        val out = FloatArray(2)
        engine.processFrame(floatArrayOf(0.6f, -0.2f), out)
        assertEquals(0.2f, out[0], 0.001f)
        assertEquals(0.2f, out[1], 0.001f)

        engine.updateSettings(AudioSettings(channelMode = ChannelMode.SWAP_LR))
        engine.processFrame(floatArrayOf(0.5f, -0.3f), out)
        assertEquals(-0.3f, out[0], 0.001f)
        assertEquals(0.5f, out[1], 0.001f)
    }

    @Test
    fun positiveAudioDelayShiftsImpulseByExpectedSamples() {
        val engine = DspCoreEngine()
        engine.configure(sampleRate = 10_000, inputChannels = 2)
        engine.updateSettings(AudioSettings(audioDelayMs = 100L)) // 1000 samples @ 10kHz

        val out = FloatArray(2)
        engine.processFrame(floatArrayOf(0.7f, 0.7f), out)
        assertEquals("Delayed impulse should not arrive immediately", 0f, out[0], 0.0001f)

        for (i in 1 until 1000) {
            engine.processFrame(floatArrayOf(0f, 0f), out)
        }
        engine.processFrame(floatArrayOf(0f, 0f), out)
        assertEquals("Impulse should emerge after 1000 samples", 0.7f, out[0], 0.005f)
    }

    @Test
    fun eqAndProfilesSetExpectedFlags() {
        val atmos = AudioSettings().applyProfile(AudioEffectProfile.DOLBY_ATMOS_STYLE)
        assertTrue(atmos.virtual71Enabled)
        assertTrue(atmos.surround3dEnabled)
        assertEquals(DolbyEffectMode.MOVIE, atmos.dolbyEffectMode)
        assertEquals(EqPreset.CINEMA, atmos.eqPreset)

        val dts = AudioSettings().applyProfile(AudioEffectProfile.DTS_HEADPHONE_X)
        assertTrue(dts.virtual71Enabled)
        assertEquals(DtsEffectMode.HEADPHONE_X, dts.dtsEffectMode)

        val raw = dts.applyProfile(AudioEffectProfile.OFF)
        assertFalse(raw.virtual71Enabled)
        assertFalse(raw.surround3dEnabled)
        assertFalse(raw.eqEnabled)
        assertEquals(null, raw.activeBadge)
    }

    @Test
    fun dacBitPerfectBypassesAllDspAndPreservesExactStereoSamples() {
        val engine = DspCoreEngine()
        engine.configure(sampleRate = 96_000, inputChannels = 2)
        val settings = AudioSettings(
            virtual71Enabled = true,
            surround3dEnabled = true,
            eqEnabled = true,
            eqBandsDb = List(10) { 10f },
            volumeBoostPercent = 180,
            dacBitPerfectMode = true
        )
        engine.updateSettings(settings)
        assertFalse("Bit-perfect stereo should bypass AudioProcessor completely", engine.shouldProcess())
        assertEquals("BIT*", settings.activeBadge)

        val out = FloatArray(2)
        engine.processFrame(floatArrayOf(0.31415f, -0.27182f), out)
        assertEquals(0.31415f, out[0], 0.00001f)
        assertEquals(-0.27182f, out[1], 0.00001f)
    }

    @Test
    fun headphoneCrossfeedBlendsSubtleContralateralSignal() {
        val engine = DspCoreEngine()
        engine.configure(sampleRate = 48_000, inputChannels = 2)
        engine.updateSettings(AudioSettings(dacHeadphoneCrossfeed = true, dacCrossfeedLevel = 0.65f))
        assertTrue(engine.shouldProcess())

        val out = FloatArray(2)
        var rightBleedEnergy = 0.0
        var leftEnergy = 0.0
        for (i in 0 until 2000) {
            // Hard-panned 300 Hz tone on left channel only
            val sig = (0.5 * sin(2.0 * PI * 300.0 * i / 48_000)).toFloat()
            engine.processFrame(floatArrayOf(sig, 0f), out)
            assertTrue(out[0].isFinite() && out[1].isFinite())
            leftEnergy += out[0] * out[0]
            rightBleedEnergy += out[1] * out[1]
        }
        assertTrue("Crossfeed should stay predominantly left (L=$leftEnergy, R=$rightBleedEnergy)", leftEnergy > rightBleedEnergy * 5.0)
        assertTrue("Crossfeed should introduce subtle contralateral energy (R=$rightBleedEnergy)", rightBleedEnergy > 0.1)
    }
}
