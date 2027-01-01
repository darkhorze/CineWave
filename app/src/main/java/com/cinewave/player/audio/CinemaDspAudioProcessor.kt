package com.cinewave.player.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.cinewave.player.data.model.AudioSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Media3 AudioProcessor bridging ExoPlayer's decoded PCM pipeline (MediaCodec & FFmpeg)
 * directly through [DspCoreEngine] for glitch-free real-time surround & cinema effects.
 */
@OptIn(UnstableApi::class)
class CinemaDspAudioProcessor : BaseAudioProcessor() {

    private val engine = DspCoreEngine()
    private var inputEncoding = C.ENCODING_INVALID
    private var inputChannels = 2
    private var frameScratch = FloatArray(8)
    private val outStereo = FloatArray(2)

    fun updateSettings(settings: AudioSettings) {
        engine.updateSettings(settings)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        val channels = inputAudioFormat.channelCount
        if (channels !in 1..8) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        inputEncoding = encoding
        inputChannels = channels
        frameScratch = FloatArray(channels)
        engine.configure(inputAudioFormat.sampleRate, channels)

        // Output stereo PCM_16BIT when downmixing multichannel or running spatial DSP;
        // always keep PCM_16BIT so AudioTrack receives universal stereo/high-compat PCM.
        val outputChannels = if (channels > 2) 2 else channels
        return AudioFormat(inputAudioFormat.sampleRate, outputChannels, encoding)
    }

    override fun isActive(): Boolean {
        return super.isActive() && (inputChannels > 2 || engine.shouldProcess())
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val bytesPerSample = if (inputEncoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val inFrameBytes = inputChannels * bytesPerSample
        val frameCount = remaining / inFrameBytes
        if (frameCount <= 0) return

        val outChannels = outputAudioFormat.channelCount
        val outBytes = frameCount * outChannels * bytesPerSample
        val out = replaceOutputBuffer(outBytes).order(ByteOrder.nativeOrder())
        val inBuf = inputBuffer.order(ByteOrder.nativeOrder())

        for (f in 0 until frameCount) {
            if (inputEncoding == C.ENCODING_PCM_FLOAT) {
                for (c in 0 until inputChannels) {
                    frameScratch[c] = inBuf.float
                }
            } else {
                for (c in 0 until inputChannels) {
                    frameScratch[c] = inBuf.short / 32768f
                }
            }

            engine.processFrame(frameScratch, outStereo)

            if (outChannels == 1) {
                val mono = (outStereo[0] + outStereo[1]) * 0.5f
                writeSample(out, mono)
            } else {
                writeSample(out, outStereo[0])
                writeSample(out, outStereo[1])
            }
        }

        // Advance input buffer in case of partial bytes
        if (inBuf.hasRemaining()) {
            inBuf.position(inBuf.limit())
        }
        out.flip()
    }

    private fun writeSample(buffer: ByteBuffer, value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        if (inputEncoding == C.ENCODING_PCM_FLOAT) {
            buffer.putFloat(clamped)
        } else {
            buffer.putShort((clamped * 32767f).toInt().toShort())
        }
    }

    override fun onFlush() {
        engine.resetState()
    }

    override fun onReset() {
        engine.resetState()
        inputEncoding = C.ENCODING_INVALID
        inputChannels = 2
    }
}
