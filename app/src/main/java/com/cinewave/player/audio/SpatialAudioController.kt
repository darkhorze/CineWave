package com.cinewave.player.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.media.MediaCodecList
import android.media.Spatializer
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.cinewave.player.data.model.AudioOutputRouting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioOutputDeviceSummary(
    val id: Int,
    val name: String,
    val typeLabel: String,
    val isUsbDac: Boolean,
    val isWiredHeadphones: Boolean,
    val isBluetooth: Boolean,
    val maxSampleRateHz: Int,
    val supportedSampleRatesHz: List<Int>,
    val supportedEncodingsLabel: String,
    val maxChannels: Int,
    val bitPerfectSupported: Boolean
)

data class AudioCapabilityReport(
    val spatializerSupported: Boolean,
    val spatializerAvailable: Boolean,
    val spatializerEnabled: Boolean,
    val headTrackerAvailable: Boolean,
    val connectedOutputName: String,
    val supportsMultichannelOut: Boolean,
    val hardwareDolbyPresent: Boolean,
    val hardwareDtsPresent: Boolean,
    val usbDacConnected: Boolean = false,
    val usbDacName: String? = null,
    val maxSampleRateHz: Int = 48_000,
    val supportedEncodingsLabel: String = "PCM 16-bit",
    val bitPerfectSupported: Boolean = false,
    val bitPerfectActive: Boolean = false,
    val connectedDevices: List<AudioOutputDeviceSummary> = emptyList()
)

data class CodecEntry(
    val name: String,
    val mimeType: String,
    val category: String, // "Video" or "Audio" or "Subtitle"
    val engine: String,   // "Hardware", "Android SW", "FFmpeg / dav1d / libass"
    val isHardware: Boolean
)

/**
 * Monitors connected audio output devices (USB DAC dongles, wired audiophile headphones,
 * Bluetooth, HDMI/eARC, speakers) via AudioDeviceCallback and exposes live capabilities
 * plus Android 14+ bit-perfect USB mixer control.
 */
class AudioOutputMonitor(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val _report = MutableStateFlow(SpatialAudioController.inspectCapabilities(context))
    val report: StateFlow<AudioCapabilityReport> = _report.asStateFlow()

    private val appContext = context.applicationContext
    private var bitPerfectAppliedDevice: AudioDeviceInfo? = null
    private var registered = false

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            if (removedDevices != null && bitPerfectAppliedDevice != null) {
                if (removedDevices.any { it.id == bitPerfectAppliedDevice?.id }) {
                    bitPerfectAppliedDevice = null
                }
            }
            refresh()
        }
    }

    fun start() {
        val mgr = audioManager ?: return
        if (registered) return
        runCatching {
            mgr.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
            registered = true
        }
        refresh()
    }

    fun stop() {
        val mgr = audioManager ?: return
        if (!registered) return
        runCatching {
            clearBitPerfectMixer()
            mgr.unregisterAudioDeviceCallback(callback)
        }
        registered = false
    }

    fun refresh(bitPerfectActive: Boolean = bitPerfectAppliedDevice != null) {
        val fresh = SpatialAudioController.inspectCapabilities(appContext)
        _report.value = fresh.copy(bitPerfectActive = bitPerfectActive && fresh.usbDacConnected)
    }

    fun findPreferredDevice(routing: AudioOutputRouting): AudioDeviceInfo? {
        val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        if (outputs.isEmpty()) return null
        return when (routing) {
            AudioOutputRouting.AUTO -> {
                outputs.firstOrNull { isUsbDacType(it.type) }
                    ?: outputs.firstOrNull { isWiredHeadphonesType(it.type) }
                    ?: outputs.firstOrNull { isBluetoothType(it.type) }
            }
            AudioOutputRouting.USB_DAC -> outputs.firstOrNull { isUsbDacType(it.type) }
            AudioOutputRouting.WIRED_HEADPHONES -> outputs.firstOrNull { isWiredHeadphonesType(it.type) }
            AudioOutputRouting.BLUETOOTH -> outputs.firstOrNull { isBluetoothType(it.type) }
            AudioOutputRouting.SPEAKER -> outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        }
    }

    /**
     * Requests Android 14+ (API 34+) MIXER_BEHAVIOR_BIT_PERFECT on a USB DAC when enabled.
     * Returns true if the OS accepted the bit-perfect mixer configuration.
     */
    fun applyBitPerfectMixer(targetDevice: AudioDeviceInfo?, enabled: Boolean): Boolean {
        val mgr = audioManager
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || mgr == null) {
            refresh(bitPerfectActive = false)
            return false
        }
        if (!enabled || targetDevice == null || !isUsbDacType(targetDevice.type)) {
            clearBitPerfectMixer()
            refresh(bitPerfectActive = false)
            return false
        }
        val mediaAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()

        val accepted = runCatching {
            val supported = mgr.getSupportedMixerAttributes(targetDevice)
            val bestBitPerfect = supported
                .filter { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
                .maxByOrNull { it.format.sampleRate }
            if (bestBitPerfect != null) {
                val ok = mgr.setPreferredMixerAttributes(mediaAttrs, targetDevice, bestBitPerfect)
                bitPerfectAppliedDevice = if (ok) targetDevice else null
                ok
            } else {
                false
            }
        }.getOrDefault(false)

        refresh(bitPerfectActive = accepted)
        return accepted
    }

    fun clearBitPerfectMixer() {
        val mgr = audioManager ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val dev = bitPerfectAppliedDevice ?: return
        val mediaAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
        runCatching { mgr.clearPreferredMixerAttributes(mediaAttrs, dev) }
        bitPerfectAppliedDevice = null
    }

    companion object {
        fun isUsbDacType(type: Int): Boolean =
            type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                type == AudioDeviceInfo.TYPE_USB_ACCESSORY

        fun isWiredHeadphonesType(type: Int): Boolean =
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                type == AudioDeviceInfo.TYPE_WIRED_HEADSET

        fun isBluetoothType(type: Int): Boolean =
            type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
    }
}

object SpatialAudioController {

    fun inspectCapabilities(context: Context): AudioCapabilityReport {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        var spSupported = false
        var spAvailable = false
        var spEnabled = false
        var headTracker = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2 && audioManager != null) {
            runCatching {
                val sp = audioManager.spatializer
                spSupported = sp.immersiveAudioLevel != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
                spAvailable = sp.isAvailable
                spEnabled = sp.isEnabled
                headTracker = sp.isHeadTrackerAvailable
            }
        }

        val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        val summaries = outputs
            .filter { dev ->
                AudioOutputMonitor.isUsbDacType(dev.type) ||
                    AudioOutputMonitor.isWiredHeadphonesType(dev.type) ||
                    AudioOutputMonitor.isBluetoothType(dev.type) ||
                    dev.type == AudioDeviceInfo.TYPE_HDMI ||
                    dev.type == AudioDeviceInfo.TYPE_HDMI_EARC ||
                    dev.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            }
            .map { dev -> summarizeDevice(audioManager, dev) }
            .distinctBy { "${it.typeLabel}_${it.name}" }

        val usbDacSummary = summaries.firstOrNull { it.isUsbDac }
        val activeSummary = usbDacSummary
            ?: summaries.firstOrNull { it.isWiredHeadphones }
            ?: summaries.firstOrNull { it.isBluetooth }
            ?: summaries.firstOrNull { it.typeLabel == "HDMI eARC" || it.typeLabel == "HDMI" }
            ?: summaries.firstOrNull()

        val multichannelOut = outputs.any { dev -> dev.channelCounts.any { it >= 6 } }

        val codecList = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos }.getOrDefault(emptyArray())
        val decoders = codecList.filter { !it.isEncoder }
        val hwDolby = decoders.any { info ->
            info.supportedTypes.any { t ->
                val lower = t.lowercase()
                lower.contains("ac3") || lower.contains("eac3") || lower.contains("ac4")
            }
        }
        val hwDts = decoders.any { info ->
            info.supportedTypes.any { it.lowercase().contains("dts") }
        }

        return AudioCapabilityReport(
            spatializerSupported = spSupported,
            spatializerAvailable = spAvailable,
            spatializerEnabled = spEnabled,
            headTrackerAvailable = headTracker,
            connectedOutputName = activeSummary?.let {
                if (it.isUsbDac) "${it.name} (USB DAC)" else it.typeLabel
            } ?: "Default Audio Output",
            supportsMultichannelOut = multichannelOut,
            hardwareDolbyPresent = hwDolby,
            hardwareDtsPresent = hwDts,
            usbDacConnected = usbDacSummary != null,
            usbDacName = usbDacSummary?.name,
            maxSampleRateHz = activeSummary?.maxSampleRateHz ?: 48_000,
            supportedEncodingsLabel = activeSummary?.supportedEncodingsLabel ?: "PCM 16-bit",
            bitPerfectSupported = usbDacSummary?.bitPerfectSupported == true,
            bitPerfectActive = false,
            connectedDevices = summaries
        )
    }

    private fun summarizeDevice(audioManager: AudioManager?, dev: AudioDeviceInfo): AudioOutputDeviceSummary {
        val isUsb = AudioOutputMonitor.isUsbDacType(dev.type)
        val isWired = AudioOutputMonitor.isWiredHeadphonesType(dev.type)
        val isBt = AudioOutputMonitor.isBluetoothType(dev.type)
        val typeLabel = when (dev.type) {
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB DAC"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headphones"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth Audio"
            AudioDeviceInfo.TYPE_BLE_HEADSET -> "LE Audio Headset"
            AudioDeviceInfo.TYPE_HDMI_EARC -> "HDMI eARC"
            AudioDeviceInfo.TYPE_HDMI -> "HDMI"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Device Speakers"
            else -> "Audio Output"
        }
        val rawName = dev.productName?.toString()?.trim().orEmpty()
        val displayName = rawName.ifBlank { typeLabel }
        val rates = dev.sampleRates.filter { it > 0 }.sorted()
        val maxRate = rates.maxOrNull() ?: 48_000
        val encLabel = formatEncodings(dev.encodings)
        val maxCh = dev.channelCounts.maxOrNull() ?: 2
        val bitPerfectOk = isUsb && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            runCatching {
                audioManager?.getSupportedMixerAttributes(dev)?.any {
                    it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
                } == true
            }.getOrDefault(false)

        return AudioOutputDeviceSummary(
            id = dev.id,
            name = displayName,
            typeLabel = typeLabel,
            isUsbDac = isUsb,
            isWiredHeadphones = isWired,
            isBluetooth = isBt,
            maxSampleRateHz = maxRate,
            supportedSampleRatesHz = rates,
            supportedEncodingsLabel = encLabel,
            maxChannels = maxCh,
            bitPerfectSupported = bitPerfectOk
        )
    }

    private fun formatEncodings(encodings: IntArray): String {
        val parts = mutableListOf<String>()
        if (encodings.contains(AudioFormat.ENCODING_PCM_16BIT)) parts += "16b"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && encodings.contains(AudioFormat.ENCODING_PCM_24BIT_PACKED)) parts += "24b"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && encodings.contains(AudioFormat.ENCODING_PCM_32BIT)) parts += "32b"
        if (encodings.contains(AudioFormat.ENCODING_PCM_FLOAT)) parts += "32f"
        return if (parts.isEmpty()) "PCM 16-bit / Float" else "PCM ${parts.joinToString(" / ")}"
    }

    fun scanSupportedCodecs(): List<CodecEntry> {
        val entries = mutableListOf<CodecEntry>()

        val bundled = listOf(
            CodecEntry("FFmpeg H.264 / AVC", "video/avc", "Video", "FFmpeg", false),
            CodecEntry("FFmpeg H.265 / HEVC (8/10-bit)", "video/hevc", "Video", "FFmpeg", false),
            CodecEntry("dav1d AV1 (8/10-bit + film grain)", "video/av01", "Video", "dav1d", false),
            CodecEntry("FFmpeg VP8 / VP9", "video/x-vnd.on2.vp9", "Video", "FFmpeg", false),
            CodecEntry("FFmpeg AC-3 (Dolby Digital)", "audio/ac3", "Audio", "FFmpeg", false),
            CodecEntry("FFmpeg E-AC-3 (Dolby Digital Plus)", "audio/eac3", "Audio", "FFmpeg", false),
            CodecEntry("FFmpeg DTS (DCA)", "audio/vnd.dts", "Audio", "FFmpeg", false),
            CodecEntry("FFmpeg TrueHD / MLP", "audio/true-hd", "Audio", "FFmpeg", false),
            CodecEntry("FFmpeg ALAC / FLAC / Opus / Vorbis", "audio/flac", "Audio", "FFmpeg", false),
            CodecEntry("FFmpeg AAC / MP3 / AMR / PCM", "audio/mp4a-latm", "Audio", "FFmpeg", false),
            CodecEntry("libass ASS / SSA (Styled)", "text/x-ssa", "Subtitle", "libass", false),
            CodecEntry("FFmpeg PGS / VobSub / DVB", "application/pgs", "Subtitle", "FFmpeg", false),
            CodecEntry("Media3 SRT / WebVTT / TTML / TX3G", "application/x-subrip", "Subtitle", "Media3", false)
        )
        entries.addAll(bundled)

        runCatching {
            val codecInfos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            val seen = mutableSetOf<String>()
            for (info in codecInfos) {
                if (info.isEncoder) continue
                val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.isHardwareAccelerated
                } else {
                    !info.name.startsWith("OMX.google.", ignoreCase = true)
                }
                for (type in info.supportedTypes) {
                    val lower = type.lowercase()
                    if (!lower.startsWith("video/") && !lower.startsWith("audio/")) continue
                    val key = "${info.name}:$lower"
                    if (!seen.add(key)) continue
                    entries += CodecEntry(
                        name = info.name,
                        mimeType = type,
                        category = if (lower.startsWith("video/")) "Video" else "Audio",
                        engine = if (isHw) "Hardware" else "Android SW",
                        isHardware = isHw
                    )
                }
            }
        }
        return entries
    }
}
