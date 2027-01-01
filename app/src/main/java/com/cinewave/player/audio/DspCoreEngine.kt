package com.cinewave.player.audio

import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.ChannelMode
import com.cinewave.player.data.model.DolbyEffectMode
import com.cinewave.player.data.model.DtsEffectMode
import com.cinewave.player.data.model.EQ_FREQUENCIES_HZ
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time stereo & multichannel PCM DSP engine implementing:
 * - Virtual 7.1 binaural speaker array with ITD delay lines, ILD panning & head-shadow LPF
 * - 3D Surround Haas early-reflection matrix & Mid/Side expansion
 * - Dolby-style cinema DSP (dialog bandpass enhancer, intelligent EQ contour, RMS DRC leveler)
 * - DTS / DTS:X style DSP (TruBass warmth, Definition high shelf, Height pinna cues & ceiling taps)
 * - 10-band ISO peaking EQ + Bass Boost + Treble Clarity
 * - Channel modes (Auto / Stereo / Surround Mix / Mono / Swap L-R) + Stereo Balance
 * - Preamp Volume Boost (100–200%) with smooth tanh soft limiter
 * - Real-time audio sync delay buffer (0..2000 ms)
 */
class DspCoreEngine {
    private val pendingSettings = AtomicReference(AudioSettings())
    @Volatile
    private var appliedSettings = AudioSettings()
    private var appliedVersion = -1L
    private var requestedVersion = 0L

    private var sampleRate = 48_000
    private var inputChannels = 2

    // 10-band stereo EQ
    private val eqLeft = Array(10) { BiquadFilter() }
    private val eqRight = Array(10) { BiquadFilter() }

    // Tone & Cinema filters
    private val bassLeft = BiquadFilter()
    private val bassRight = BiquadFilter()
    private val trebleLeft = BiquadFilter()
    private val trebleRight = BiquadFilter()
    private val dialogBandFilter = BiquadFilter()
    private val dolbyContourLowL = BiquadFilter()
    private val dolbyContourLowR = BiquadFilter()
    private val dolbyContourHighL = BiquadFilter()
    private val dolbyContourHighR = BiquadFilter()
    private val truBassL = BiquadFilter()
    private val truBassR = BiquadFilter()
    private val dtsDefL = BiquadFilter()
    private val dtsDefR = BiquadFilter()
    private val dtsHeightFilterL = BiquadFilter()
    private val dtsHeightFilterR = BiquadFilter()

    // Head-shadow LPFs for contralateral ears in Virtual 7.1
    private val shadowSideL = BiquadFilter()
    private val shadowSideR = BiquadFilter()
    private val shadowBackL = BiquadFilter()
    private val shadowBackR = BiquadFilter()

    // Audiophile headphone crossfeed (Meier-style gentle 700 Hz LPF + ~0.28 ms delay)
    private val crossfeedLpfL = BiquadFilter()
    private val crossfeedLpfR = BiquadFilter()
    private val crossfeedBufMax = 128
    private val crossfeedBufL = FloatArray(crossfeedBufMax)
    private val crossfeedBufR = FloatArray(crossfeedBufMax)
    private var crossfeedIdx = 0

    // Simple 1-pole damping state for room reflections
    private var reflDampL = 0f
    private var reflDampR = 0f
    private var prevMonoTransient = 0f

    // Binaural ITD circular delay buffers (max ~4ms at 96kHz -> 512 samples)
    private val itdMax = 512
    private val itdFrontL = FloatArray(itdMax)
    private val itdFrontR = FloatArray(itdMax)
    private val itdSideL = FloatArray(itdMax)
    private val itdSideR = FloatArray(itdMax)
    private val itdBackL = FloatArray(itdMax)
    private val itdBackR = FloatArray(itdMax)
    private var itdIdx = 0

    // Early reflection / room reverb buffer (max ~100ms at 96kHz -> 9600 samples)
    private var roomSizeSamples = 4800
    private var roomBufL = FloatArray(roomSizeSamples)
    private var roomBufR = FloatArray(roomSizeSamples)
    private var roomIdx = 0

    // Positive audio delay ring buffer (max 2000ms)
    private var maxDelaySamples = 96_000
    private var delayBufL = FloatArray(maxDelaySamples)
    private var delayBufR = FloatArray(maxDelaySamples)
    private var delayIdx = 0

    // RMS dynamic range compressor / leveler state
    private var envRmsSq = 0f
    private var compGain = 1f

    // Smooth gain tracking to avoid clicks
    private var currentMasterGain = 1f

    // Reusable 8-channel scratch frame (FL, FR, FC, LFE, SL, SR, BL, BR)
    private val ch = FloatArray(8)
    private val outPair = FloatArray(2)

    fun updateSettings(settings: AudioSettings) {
        pendingSettings.set(settings)
        requestedVersion++
    }

    fun configure(sampleRate: Int, inputChannels: Int) {
        this.sampleRate = sampleRate.coerceIn(8_000, 192_000)
        this.inputChannels = inputChannels.coerceIn(1, 8)
        roomSizeSamples = (this.sampleRate * 0.12f).toInt().coerceAtLeast(1024)
        roomBufL = FloatArray(roomSizeSamples)
        roomBufR = FloatArray(roomSizeSamples)
        maxDelaySamples = (this.sampleRate * 2.05f).toInt().coerceAtLeast(1024)
        delayBufL = FloatArray(maxDelaySamples)
        delayBufR = FloatArray(maxDelaySamples)
        resetState()
        reconfigureFilters(pendingSettings.get())
    }

    fun resetState() {
        eqLeft.forEach { it.reset() }
        eqRight.forEach { it.reset() }
        bassLeft.reset(); bassRight.reset()
        trebleLeft.reset(); trebleRight.reset()
        dialogBandFilter.reset()
        dolbyContourLowL.reset(); dolbyContourLowR.reset()
        dolbyContourHighL.reset(); dolbyContourHighR.reset()
        truBassL.reset(); truBassR.reset()
        dtsDefL.reset(); dtsDefR.reset()
        dtsHeightFilterL.reset(); dtsHeightFilterR.reset()
        shadowSideL.reset(); shadowSideR.reset()
        shadowBackL.reset(); shadowBackR.reset()
        crossfeedLpfL.reset(); crossfeedLpfR.reset()
        crossfeedBufL.fill(0f); crossfeedBufR.fill(0f)
        crossfeedIdx = 0
        itdFrontL.fill(0f); itdFrontR.fill(0f)
        itdSideL.fill(0f); itdSideR.fill(0f)
        itdBackL.fill(0f); itdBackR.fill(0f)
        roomBufL.fill(0f); roomBufR.fill(0f)
        delayBufL.fill(0f); delayBufR.fill(0f)
        itdIdx = 0; roomIdx = 0; delayIdx = 0
        reflDampL = 0f; reflDampR = 0f
        prevMonoTransient = 0f
        envRmsSq = 0f; compGain = 1f
        currentMasterGain = pendingSettings.get().volumeBoostPercent / 100f
    }

    fun shouldProcess(): Boolean {
        val s = pendingSettings.get()
        // True zero-processing bypass for DAC Bit-Perfect stereo/mono playback
        if (s.dacBitPerfectMode && inputChannels <= 2) return false
        return inputChannels > 2 ||
            s.virtual71Enabled ||
            s.surround3dEnabled ||
            s.dolbyEffectMode != DolbyEffectMode.OFF ||
            s.dolbyVolumeLeveler ||
            s.dtsEffectMode != DtsEffectMode.OFF ||
            s.dacHeadphoneCrossfeed ||
            s.eqEnabled ||
            abs(s.bassBoost) > 0.01f ||
            abs(s.trebleClarity) > 0.01f ||
            s.volumeBoostPercent != 100 ||
            s.audioDelayMs > 0L ||
            s.channelMode != ChannelMode.AUTO ||
            abs(s.stereoBalance) > 0.01f ||
            s.normalizeAudio
    }

    private fun reconfigureFilters(s: AudioSettings) {
        for (i in 0 until 10) {
            val gain = if (s.eqEnabled) s.eqBandsDb.getOrElse(i) { 0f }.coerceIn(-12f, 12f).toDouble() else 0.0
            val freq = EQ_FREQUENCIES_HZ[i].toDouble()
            eqLeft[i].setPeaking(sampleRate, freq, gain, q = 1.414)
            eqRight[i].setPeaking(sampleRate, freq, gain, q = 1.414)
        }

        val bassDb = (s.bassBoost * 9.0).coerceIn(0.0, 10.0)
        bassLeft.setLowShelf(sampleRate, 95.0, bassDb)
        bassRight.setLowShelf(sampleRate, 95.0, bassDb)

        val trebleDb = (s.trebleClarity * 7.5).coerceIn(0.0, 8.5)
        trebleLeft.setHighShelf(sampleRate, 6200.0, trebleDb)
        trebleRight.setHighShelf(sampleRate, 6200.0, trebleDb)

        dialogBandFilter.setBandPass(sampleRate, 2250.0, q = 0.85)

        // Dolby-style intelligent EQ contour
        val (dLow, dHigh) = if (s.dolbyIntelligentEq) {
            when (s.dolbyEffectMode) {
                DolbyEffectMode.MOVIE -> 3.0 to 2.0
                DolbyEffectMode.MUSIC -> 2.0 to 1.8
                DolbyEffectMode.VOICE -> -1.5 to 2.8
                DolbyEffectMode.GAME -> 2.5 to 3.5
                DolbyEffectMode.NIGHT -> -1.0 to -2.2
                DolbyEffectMode.OFF -> 0.0 to 0.0
            }
        } else 0.0 to 0.0
        dolbyContourLowL.setLowShelf(sampleRate, 110.0, dLow)
        dolbyContourLowR.setLowShelf(sampleRate, 110.0, dLow)
        dolbyContourHighL.setHighShelf(sampleRate, 4800.0, dHigh)
        dolbyContourHighR.setHighShelf(sampleRate, 4800.0, dHigh)

        // DTS-style TruBass, Definition & Height pinna cues
        val dtsActive = s.dtsEffectMode != DtsEffectMode.OFF
        val truBassDb = if (dtsActive) {
            val scale = when (s.dtsEffectMode) {
                DtsEffectMode.ACTION -> 1.2
                DtsEffectMode.CINEMA -> 1.1
                else -> 0.95
            }
            (s.dtsTruBass * 8.0 * scale).coerceIn(0.0, 10.0)
        } else 0.0
        truBassL.setLowShelf(sampleRate, 72.0, truBassDb, slope = 1.0)
        truBassR.setLowShelf(sampleRate, 72.0, truBassDb, slope = 1.0)

        val defDb = if (dtsActive) (s.dtsDefinition * 6.5).coerceIn(0.0, 7.5) else 0.0
        dtsDefL.setHighShelf(sampleRate, 7400.0, defDb, slope = 0.85)
        dtsDefR.setHighShelf(sampleRate, 7400.0, defDb, slope = 0.85)

        val heightDb = if (dtsActive && (s.dtsEffectMode == DtsEffectMode.X_IMMERSIVE || s.dtsEffectMode == DtsEffectMode.HEADPHONE_X)) {
            (s.dtsHeightVirtualizer * 4.5).coerceIn(0.0, 5.5)
        } else 0.0
        dtsHeightFilterL.setPeaking(sampleRate, 8200.0, heightDb, q = 2.6)
        dtsHeightFilterR.setPeaking(sampleRate, 8200.0, heightDb, q = 2.6)

        // Contralateral ear head-shadow low-pass filters
        shadowSideL.setLowPass(sampleRate, 2600.0)
        shadowSideR.setLowPass(sampleRate, 2600.0)
        shadowBackL.setLowPass(sampleRate, 1850.0)
        shadowBackR.setLowPass(sampleRate, 1850.0)

        // Audiophile headphone crossfeed low-pass filters (700 Hz gentle roll-off)
        crossfeedLpfL.setLowPass(sampleRate, 700.0, q = 0.707)
        crossfeedLpfR.setLowPass(sampleRate, 700.0, q = 0.707)

        appliedSettings = s
        appliedVersion = requestedVersion
    }

    /**
     * Process a single interleaved input frame (of [inputChannels] floats in [-1, 1])
     * into stereo output written to [outStereo] (index 0 = L, index 1 = R).
     */
    fun processFrame(inputFrame: FloatArray, outStereo: FloatArray) {
        if (appliedVersion != requestedVersion) {
            reconfigureFilters(pendingSettings.get())
        }
        val s = appliedSettings

        // 1. Map input channels into canonical 7.1 array: [FL, FR, FC, LFE, SL, SR, BL, BR]
        mapInputTo71(inputFrame)

        // Pure audiophile DAC bit-perfect bypass: skip all EQ, spatial, DRC, gain & limiter stages
        if (s.dacBitPerfectMode) {
            if (inputChannels <= 2) {
                outStereo[0] = ch[0]
                outStereo[1] = ch[1]
            } else {
                // Clean normalized ITU-R BS.775 stereo downmix only
                val fc = ch[2] * 0.707f
                val lfe = ch[3] * 0.25f
                val sl = ch[4] * 0.707f
                val sr = ch[5] * 0.707f
                val bl = ch[6] * 0.50f
                val br = ch[7] * 0.50f
                outStereo[0] = (ch[0] + fc + lfe + sl + bl).coerceIn(-1f, 1f)
                outStereo[1] = (ch[1] + fc + lfe + sr + br).coerceIn(-1f, 1f)
            }
            return
        }

        var l: Float
        var r: Float

        // 2. Spatial Virtual 7.1 Rendering (ITD + ILD + Head-Shadow LPF + Room Reflections)
        if (s.virtual71Enabled) {
            renderVirtual71(s, outPair)
            l = outPair[0]
            r = outPair[1]
        } else if (inputChannels > 2 || s.channelMode == ChannelMode.DOWNMIX_SURROUND) {
            // Standard ITU-R BS.775 downmix preserving center & surround energy
            val fc = ch[2] * 0.707f
            val lfe = ch[3] * 0.35f
            val sl = ch[4] * 0.707f
            val sr = ch[5] * 0.707f
            val bl = ch[6] * 0.55f
            val br = ch[7] * 0.55f
            l = ch[0] + fc + lfe + sl + bl * 0.85f - br * 0.25f
            r = ch[1] + fc + lfe + sr + br * 0.85f - bl * 0.25f
        } else {
            l = ch[0]
            r = ch[1]
        }

        // 2b. Audiophile Headphone Crossfeed (subtle natural soundstage for DAC / studio headphones)
        if (s.dacHeadphoneCrossfeed) {
            val amount = s.dacCrossfeedLevel.coerceIn(0f, 1f) * 0.34f
            val cfDelay = (sampleRate * 0.00028f).toInt().coerceIn(1, crossfeedBufMax - 1)
            crossfeedBufL[crossfeedIdx] = l
            crossfeedBufR[crossfeedIdx] = r
            val readIdx = (crossfeedIdx - cfDelay + crossfeedBufMax) % crossfeedBufMax
            val feedRtoL = crossfeedLpfR.process(crossfeedBufR[readIdx]) * amount
            val feedLtoR = crossfeedLpfL.process(crossfeedBufL[readIdx]) * amount
            crossfeedIdx = (crossfeedIdx + 1) % crossfeedBufMax
            val dryGain = 1f - amount * 0.45f
            l = l * dryGain + feedRtoL
            r = r * dryGain + feedLtoR
        }

        // 3. 3D Surround (Mid/Side width expansion + Haas early reflections)
        if (s.surround3dEnabled) {
            val depth = s.surround3dDepth.coerceIn(0f, 1f)
            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f
            val widthBoost = 1f + depth * 0.85f
            l = mid + side * widthBoost
            r = mid - side * widthBoost

            // Multi-tap room reflection with low-pass damping
            val tap1 = (sampleRate * (0.011f + depth * 0.013f)).toInt().coerceIn(1, roomSizeSamples - 2)
            val tap2 = (sampleRate * (0.023f + depth * 0.021f)).toInt().coerceIn(1, roomSizeSamples - 2)
            val rIdx1 = (roomIdx - tap1 + roomSizeSamples) % roomSizeSamples
            val rIdx2 = (roomIdx - tap2 + roomSizeSamples) % roomSizeSamples
            val rawReflL = (roomBufR[rIdx1] * 0.65f + roomBufL[rIdx2] * 0.35f)
            val rawReflR = (roomBufL[rIdx1] * 0.65f + roomBufR[rIdx2] * 0.35f)
            reflDampL = reflDampL * 0.58f + rawReflL * 0.42f
            reflDampR = reflDampR * 0.58f + rawReflR * 0.42f

            roomBufL[roomIdx] = l + reflDampL * 0.16f
            roomBufR[roomIdx] = r + reflDampR * 0.16f
            roomIdx = (roomIdx + 1) % roomSizeSamples

            val wet = depth * 0.26f
            l = l * (1f - wet * 0.25f) + reflDampL * wet
            r = r * (1f - wet * 0.25f) + reflDampR * wet
        } else if (s.virtual71Enabled || (s.dtsEffectMode == DtsEffectMode.X_IMMERSIVE)) {
            // Keep room buffer fresh for height/virtual reflections
            roomBufL[roomIdx] = l
            roomBufR[roomIdx] = r
            roomIdx = (roomIdx + 1) % roomSizeSamples
        }

        // 4. Dolby-style Dialog Enhancer + Intelligent EQ Contour
        if (s.dolbyEffectMode != DolbyEffectMode.OFF) {
            val mid = (l + r) * 0.5f
            val voice = dialogBandFilter.process(mid)
            val dialogAmt = when (s.dolbyEffectMode) {
                DolbyEffectMode.VOICE -> s.dolbyDialogEnhancer * 0.85f
                DolbyEffectMode.NIGHT -> s.dolbyDialogEnhancer * 0.75f
                DolbyEffectMode.MOVIE -> s.dolbyDialogEnhancer * 0.55f
                DolbyEffectMode.GAME -> s.dolbyDialogEnhancer * 0.35f
                DolbyEffectMode.MUSIC -> s.dolbyDialogEnhancer * 0.18f
                DolbyEffectMode.OFF -> 0f
            }
            l += voice * dialogAmt
            r += voice * dialogAmt

            if (s.dolbyIntelligentEq) {
                l = dolbyContourHighL.process(dolbyContourLowL.process(l))
                r = dolbyContourHighR.process(dolbyContourLowR.process(r))
            }
        }

        // 5. DTS / DTS:X style TruBass, Definition, Wide Stage & Height cues
        if (s.dtsEffectMode != DtsEffectMode.OFF) {
            l = dtsDefL.process(truBassL.process(l))
            r = dtsDefR.process(truBassR.process(r))

            // Slight stereo width lift on Wide/X_IMMERSIVE/HEADPHONE_X
            val extraWidth = when (s.dtsEffectMode) {
                DtsEffectMode.X_IMMERSIVE -> 0.45f
                DtsEffectMode.WIDE_STAGE -> 0.55f
                DtsEffectMode.HEADPHONE_X -> 0.38f
                DtsEffectMode.ACTION -> 0.25f
                DtsEffectMode.CINEMA -> 0.20f
                DtsEffectMode.OFF -> 0f
            }
            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f
            l = mid + side * (1f + extraWidth)
            r = mid - side * (1f + extraWidth)

            // Gentle transient punch on Action/Cinema
            if (s.dtsEffectMode == DtsEffectMode.ACTION || s.dtsEffectMode == DtsEffectMode.CINEMA) {
                val delta = mid - prevMonoTransient
                prevMonoTransient = mid
                val punch = delta * (s.dtsDefinition * 0.16f)
                l += punch
                r += punch
            }

            // Height virtualizer (pinna EQ cue + short ceiling reflection)
            if (s.dtsEffectMode == DtsEffectMode.X_IMMERSIVE || s.dtsEffectMode == DtsEffectMode.HEADPHONE_X) {
                val hAmt = s.dtsHeightVirtualizer.coerceIn(0f, 1f)
                val ceilTap = (sampleRate * 0.0073f).toInt().coerceIn(1, roomSizeSamples - 2)
                val cIdx = (roomIdx - ceilTap + roomSizeSamples) % roomSizeSamples
                val hL = dtsHeightFilterL.process(l + roomBufL[cIdx] * (0.14f * hAmt))
                val hR = dtsHeightFilterR.process(r + roomBufR[cIdx] * (0.14f * hAmt))
                l = l * (1f - 0.35f * hAmt) + hL * (0.35f * hAmt)
                r = r * (1f - 0.35f * hAmt) + hR * (0.35f * hAmt)
            }
        }

        // 6. 10-band EQ + Bass Boost + Treble Clarity
        if (s.eqEnabled) {
            for (i in 0 until 10) {
                l = eqLeft[i].process(l)
                r = eqRight[i].process(r)
            }
        }
        if (s.bassBoost > 0.01f) {
            l = bassLeft.process(l)
            r = bassRight.process(r)
        }
        if (s.trebleClarity > 0.01f) {
            l = trebleLeft.process(l)
            r = trebleRight.process(r)
        }

        // 7. Dynamic Range Compressor / Volume Leveler (Dolby Night / Normalize)
        val levelerActive = s.normalizeAudio || s.dolbyVolumeLeveler || s.dolbyEffectMode == DolbyEffectMode.NIGHT
        if (levelerActive) {
            val isNight = s.dolbyEffectMode == DolbyEffectMode.NIGHT
            val instSq = 0.5f * (l * l + r * r)
            val rmsCoeff = if (instSq > envRmsSq) 0.006f else 0.00045f
            envRmsSq += (instSq - envRmsSq) * rmsCoeff
            val rms = sqrt(envRmsSq.toDouble()).toFloat().coerceAtLeast(1e-5f)

            val threshold = if (isNight) 0.14f else 0.28f
            val ratio = if (isNight) 5.5f else 2.8f
            val makeup = if (isNight) 1.55f else 1.18f
            val targetGain = if (rms > threshold) {
                val compressed = threshold + (rms - threshold) / ratio
                (compressed / rms) * makeup
            } else {
                // Boost quiet dialogs smoothly with cap
                val boostLimit = if (isNight) 2.2f else 1.35f
                min(boostLimit, makeup * (threshold / max(rms, 0.04f)).coerceAtMost(1.45f))
            }
            val smooth = if (targetGain < compGain) 0.015f else 0.0009f
            compGain += (targetGain - compGain) * smooth
            l *= compGain
            r *= compGain
        }

        // 8. Channel Mode & Stereo Balance
        when (s.channelMode) {
            ChannelMode.MONO -> {
                val m = (l + r) * 0.5f
                l = m; r = m
            }
            ChannelMode.SWAP_LR -> {
                val tmp = l; l = r; r = tmp
            }
            else -> Unit
        }
        if (abs(s.stereoBalance) > 0.01f) {
            val bal = s.stereoBalance.coerceIn(-1f, 1f)
            val gainL = if (bal > 0f) 1f - bal else 1f
            val gainR = if (bal < 0f) 1f + bal else 1f
            l *= gainL
            r *= gainR
        }

        // 9. Preamp Volume Boost (100..200%) with click-free gain smoothing + tanh soft limiter
        val targetMaster = (s.volumeBoostPercent.coerceIn(100, 200)) / 100f
        currentMasterGain += (targetMaster - currentMasterGain) * 0.01f
        l = softLimit(l * currentMasterGain)
        r = softLimit(r * currentMasterGain)

        // 10. Positive Audio Sync Delay Line (0..2000ms)
        if (s.audioDelayMs > 0L) {
            val delaySamples = ((s.audioDelayMs / 1000.0) * sampleRate).toInt().coerceIn(0, maxDelaySamples - 1)
            delayBufL[delayIdx] = l
            delayBufR[delayIdx] = r
            val readIdx = (delayIdx - delaySamples + maxDelaySamples) % maxDelaySamples
            l = delayBufL[readIdx]
            r = delayBufR[readIdx]
            delayIdx = (delayIdx + 1) % maxDelaySamples
        }

        outStereo[0] = l
        outStereo[1] = r
    }

    private fun mapInputTo71(frame: FloatArray) {
        ch.fill(0f)
        when (inputChannels) {
            1 -> {
                val m = frame[0]
                ch[0] = m; ch[1] = m; ch[2] = m * 0.7f
            }
            2 -> {
                val fl = frame[0]
                val fr = frame[1]
                val mid = (fl + fr) * 0.5f
                val side = (fl - fr) * 0.5f
                ch[0] = fl
                ch[1] = fr
                // Extract virtual center & decorrelated side/rear beds from stereo mix
                ch[2] = mid * 0.55f
                ch[3] = mid * 0.25f
                ch[4] = side * 0.75f
                ch[5] = -side * 0.75f
                ch[6] = side * 0.55f
                ch[7] = -side * 0.55f
            }
            3 -> {
                ch[0] = frame[0]; ch[1] = frame[1]; ch[2] = frame[2]
            }
            4 -> {
                ch[0] = frame[0]; ch[1] = frame[1]; ch[4] = frame[2]; ch[5] = frame[3]
            }
            5 -> {
                ch[0] = frame[0]; ch[1] = frame[1]; ch[2] = frame[2]; ch[4] = frame[3]; ch[5] = frame[4]
            }
            6 -> {
                // 5.1 layout: FL, FR, FC, LFE, SL, SR
                ch[0] = frame[0]; ch[1] = frame[1]; ch[2] = frame[2]; ch[3] = frame[3]
                ch[4] = frame[4]; ch[5] = frame[5]
                ch[6] = frame[4] * 0.45f; ch[7] = frame[5] * 0.45f
            }
            7 -> {
                ch[0] = frame[0]; ch[1] = frame[1]; ch[2] = frame[2]; ch[3] = frame[3]
                ch[4] = frame[4]; ch[5] = frame[5]; ch[6] = frame[6] * 0.7f; ch[7] = frame[6] * 0.7f
            }
            else -> {
                // 7.1 layout: FL, FR, FC, LFE, BL, BR, SL, SR (Android canonical WAV/PCM order)
                ch[0] = frame[0]; ch[1] = frame[1]; ch[2] = frame[2]; ch[3] = frame[3]
                ch[6] = frame[4]; ch[7] = frame[5]; ch[4] = frame[6]; ch[5] = frame[7]
            }
        }
    }

    private fun renderVirtual71(s: AudioSettings, out: FloatArray) {
        val frontW = s.virtual71FrontWidth.coerceIn(0f, 1f)
        val centerBoost = 0.65f + s.virtual71CenterBoost.coerceIn(0f, 1f) * 0.75f
        val rearGain = s.virtual71RearGain.coerceIn(0f, 1.2f)
        val lfeGain = 0.25f + s.virtual71LfeGain.coerceIn(0f, 1f) * 0.65f
        val room = s.virtual71RoomSize.coerceIn(0f, 1f)

        // Write discrete channels into ITD circular delay lines
        itdFrontL[itdIdx] = ch[0]
        itdFrontR[itdIdx] = ch[1]
        itdSideL[itdIdx] = ch[4]
        itdSideR[itdIdx] = ch[5]
        itdBackL[itdIdx] = ch[6]
        itdBackR[itdIdx] = ch[7]

        // Realistic ITD sample offsets (human head ~0.22ms front 30°, ~0.65ms side 90°, ~0.44ms back 145°)
        val dFront = (sampleRate * (0.00018f + frontW * 0.00014f)).toInt().coerceIn(1, itdMax - 1)
        val dSide = (sampleRate * 0.00062f).toInt().coerceIn(1, itdMax - 1)
        val dBack = (sampleRate * 0.00046f).toInt().coerceIn(1, itdMax - 1)

        val flCross = itdFrontL[(itdIdx - dFront + itdMax) % itdMax] * (0.34f - frontW * 0.14f)
        val frCross = itdFrontR[(itdIdx - dFront + itdMax) % itdMax] * (0.34f - frontW * 0.14f)

        val slCross = shadowSideL.process(itdSideL[(itdIdx - dSide + itdMax) % itdMax]) * 0.26f
        val srCross = shadowSideR.process(itdSideR[(itdIdx - dSide + itdMax) % itdMax]) * 0.26f

        val blCross = shadowBackL.process(itdBackL[(itdIdx - dBack + itdMax) % itdMax]) * 0.30f
        val brCross = shadowBackR.process(itdBackR[(itdIdx - dBack + itdMax) % itdMax]) * 0.30f

        itdIdx = (itdIdx + 1) % itdMax

        val fc = ch[2] * 0.56f * centerBoost
        val lfe = ch[3] * lfeGain * 0.45f

        var l = ch[0] * 0.85f + frCross + fc + lfe +
            ch[4] * (0.62f * rearGain) + srCross * rearGain +
            ch[6] * (0.50f * rearGain) + brCross * rearGain
        var r = ch[1] * 0.85f + flCross + fc + lfe +
            ch[5] * (0.62f * rearGain) + slCross * rearGain +
            ch[7] * (0.50f * rearGain) + blCross * rearGain

        // Room acoustic early reflection (subtle virtualization cue for out-of-head perception)
        val rTap = (sampleRate * (0.009f + room * 0.018f)).toInt().coerceIn(1, roomSizeSamples - 2)
        val rIdx = (roomIdx - rTap + roomSizeSamples) % roomSizeSamples
        val roomWet = room * 0.18f
        l += roomBufR[rIdx] * roomWet
        r += roomBufL[rIdx] * roomWet

        // Normalize energy slightly so 8 summed speakers don't slam limiter
        val norm = 0.78f
        out[0] = l * norm
        out[1] = r * norm
    }

    private fun softLimit(x: Float): Float {
        if (!x.isFinite()) return 0f
        return if (abs(x) <= 0.85f) {
            x
        } else {
            val sign = if (x >= 0f) 1f else -1f
            val excess = abs(x) - 0.85f
            sign * (0.85f + 0.15f * tanh(excess / 0.15f))
        }
    }

    companion object {
        /** Helper for testing/diagnostics: approximate compressor curve attenuation in dB. */
        fun softLimitSample(x: Float): Float {
            if (!x.isFinite()) return 0f
            return if (abs(x) <= 0.85f) x
            else {
                val sign = if (x >= 0f) 1f else -1f
                sign * (0.85f + 0.15f * tanh((abs(x) - 0.85f) / 0.15f))
            }
        }
    }
}
