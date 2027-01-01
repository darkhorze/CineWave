package com.cinewave.player.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class AudioEffectProfile(val displayName: String, val badge: String, val description: String) {
    OFF("Standard", "RAW", "Unprocessed original audio output"),
    SURROUND_3D("3D Surround", "3D", "Binaural spatial width with room reflections"),
    VIRTUAL_7_1("Virtual 7.1", "7.1", "8-channel virtual speaker array with ITD/ILD"),
    DOLBY_ATMOS_STYLE("Dolby Atmos Style", "ATMOS*", "Height-lifted cinema stage with dialog clarity"),
    DOLBY_CINEMA("Dolby Cinema", "DOLBY*", "Rich cinema contour, dialog boost & warm lows"),
    DOLBY_NIGHT("Dolby Night", "NIGHT*", "Heavy dynamic leveling for late-night viewing"),
    DTS_X_STYLE("DTS:X Immersive", "DTS:X*", "Ultra-wide hemisphere stage & crisp transients"),
    DTS_HEADPHONE_X("DTS Headphone:X", "DTS:H*", "Out-of-head headphone localization & TruBass"),
    DTS_THEATER("DTS Theater", "DTS*", "High-impact theater punch & rear surround lift"),
    CUSTOM("Custom DSP", "DSP", "Your tailored spatial, Dolby, DTS & EQ mix")
}

@Serializable
enum class DolbyEffectMode(val displayName: String) {
    OFF("Off"),
    MOVIE("Movie"),
    MUSIC("Music"),
    VOICE("Voice"),
    GAME("Game"),
    NIGHT("Night")
}

@Serializable
enum class DtsEffectMode(val displayName: String) {
    OFF("Off"),
    CINEMA("Cinema"),
    X_IMMERSIVE("DTS:X"),
    HEADPHONE_X("HP:X"),
    ACTION("Action"),
    WIDE_STAGE("Wide")
}

@Serializable
enum class ChannelMode(val displayName: String) {
    AUTO("Auto"),
    STEREO("Stereo"),
    DOWNMIX_SURROUND("Surround Mix"),
    MONO("Mono"),
    SWAP_LR("Swap L/R")
}

@Serializable
enum class EqPreset(val displayName: String, val gainsDb: List<Float>) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    CINEMA("Cinema", listOf(4f, 3.5f, 1.5f, -0.5f, 0f, 1.5f, 2.5f, 2f, 3f, 2f)),
    BASS_BOOST("Bass+", listOf(7f, 6f, 4.5f, 2f, 0f, 0f, 0f, 0.5f, 1f, 0.5f)),
    VOCAL("Dialogue", listOf(-2f, -2f, -1f, 0f, 2.5f, 4.5f, 5f, 3f, 0.5f, -1f)),
    ROCK("Rock", listOf(4.5f, 3.5f, 2f, 0f, -1.5f, 0.5f, 2.5f, 3.5f, 4f, 3f)),
    CLASSICAL("Classical", listOf(2f, 1.5f, 0f, 0f, 0f, 0f, 1f, 2f, 2.5f, 3f)),
    POP("Pop", listOf(1.5f, 2.5f, 3f, 1.5f, -0.5f, -0.5f, 1.5f, 2.5f, 2f, 1.5f)),
    JAZZ("Jazz", listOf(2.5f, 2f, 1f, 0.5f, -1f, 1f, 2f, 1.5f, 2.5f, 2f)),
    ELECTRONIC("EDM", listOf(5.5f, 4.5f, 2f, 0f, -1.5f, 0.5f, 1.5f, 3.5f, 4.5f, 3.5f)),
    TREBLE("Crisp", listOf(-1f, -0.5f, 0f, 0f, 0.5f, 1.5f, 3.5f, 5f, 6f, 6.5f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f))
}

val EQ_FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
val EQ_FREQUENCY_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

@Serializable
enum class AudioOutputRouting(val displayName: String, val shortLabel: String) {
    AUTO("Auto (Prefer DAC)", "AUTO"),
    USB_DAC("USB DAC", "DAC"),
    WIRED_HEADPHONES("Wired Headphones", "WIRED"),
    BLUETOOTH("Bluetooth", "BT"),
    SPEAKER("Device Speaker", "SPK")
}

@Serializable
data class AudioSettings(
    val effectProfile: AudioEffectProfile = AudioEffectProfile.OFF,
    // 3D Surround
    val surround3dEnabled: Boolean = false,
    val surround3dDepth: Float = 0.55f,
    // Virtual 7.1
    val virtual71Enabled: Boolean = false,
    val virtual71RoomSize: Float = 0.45f,
    val virtual71FrontWidth: Float = 0.65f,
    val virtual71CenterBoost: Float = 0.35f,
    val virtual71RearGain: Float = 0.70f,
    val virtual71LfeGain: Float = 0.50f,
    // Dolby-style cinema DSP
    val dolbyEffectMode: DolbyEffectMode = DolbyEffectMode.OFF,
    val dolbyDialogEnhancer: Float = 0.40f,
    val dolbyIntelligentEq: Boolean = true,
    val dolbyVolumeLeveler: Boolean = false,
    // DTS / DTS:X style DSP
    val dtsEffectMode: DtsEffectMode = DtsEffectMode.OFF,
    val dtsTruBass: Float = 0.45f,
    val dtsDefinition: Float = 0.40f,
    val dtsHeightVirtualizer: Float = 0.50f,
    // 10-band EQ & Tone
    val eqEnabled: Boolean = false,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandsDb: List<Float> = List(10) { 0f },
    val bassBoost: Float = 0f,
    val trebleClarity: Float = 0f,
    // Output & Sync
    val volumeBoostPercent: Int = 100, // 100..200%
    val audioDelayMs: Long = 0L,       // 0..+2000 ms
    val channelMode: ChannelMode = ChannelMode.AUTO,
    val stereoBalance: Float = 0f,     // -1f..+1f
    val normalizeAudio: Boolean = false,
    val useHardwareSpatializer: Boolean = true,
    val passthroughPreferred: Boolean = false,
    // USB DAC & Audiophile Headphones
    val audioOutputRouting: AudioOutputRouting = AudioOutputRouting.AUTO,
    val dacFloatOutputEnabled: Boolean = true,
    val dacBitPerfectMode: Boolean = false,
    val dacAutoBypassOnConnect: Boolean = false,
    val dacHeadphoneCrossfeed: Boolean = false,
    val dacCrossfeedLevel: Float = 0.35f
) {
    val activeBadge: String?
        get() = when {
            dacBitPerfectMode -> "BIT*"
            effectProfile != AudioEffectProfile.OFF -> effectProfile.badge
            virtual71Enabled -> "7.1"
            dolbyEffectMode != DolbyEffectMode.OFF -> "DOLBY*"
            dtsEffectMode != DtsEffectMode.OFF -> "DTS*"
            surround3dEnabled -> "3D"
            dacHeadphoneCrossfeed -> "XFEED"
            eqEnabled -> "EQ"
            volumeBoostPercent > 100 -> "${volumeBoostPercent}%"
            else -> null
        }

    fun applyProfile(profile: AudioEffectProfile): AudioSettings {
        return when (profile) {
            AudioEffectProfile.OFF -> copy(
                effectProfile = profile,
                surround3dEnabled = false,
                virtual71Enabled = false,
                dolbyEffectMode = DolbyEffectMode.OFF,
                dolbyVolumeLeveler = false,
                dtsEffectMode = DtsEffectMode.OFF,
                eqEnabled = false,
                eqPreset = EqPreset.FLAT,
                eqBandsDb = EqPreset.FLAT.gainsDb,
                bassBoost = 0f,
                trebleClarity = 0f,
                normalizeAudio = false
            )
            AudioEffectProfile.SURROUND_3D -> copy(
                effectProfile = profile,
                surround3dEnabled = true,
                surround3dDepth = 0.68f,
                virtual71Enabled = false,
                dolbyEffectMode = DolbyEffectMode.OFF,
                dtsEffectMode = DtsEffectMode.OFF,
                bassBoost = 0.20f,
                trebleClarity = 0.18f
            )
            AudioEffectProfile.VIRTUAL_7_1 -> copy(
                effectProfile = profile,
                virtual71Enabled = true,
                virtual71RoomSize = 0.55f,
                virtual71FrontWidth = 0.72f,
                virtual71CenterBoost = 0.45f,
                virtual71RearGain = 0.78f,
                virtual71LfeGain = 0.55f,
                surround3dEnabled = false,
                dolbyEffectMode = DolbyEffectMode.OFF,
                dtsEffectMode = DtsEffectMode.OFF
            )
            AudioEffectProfile.DOLBY_ATMOS_STYLE -> copy(
                effectProfile = profile,
                virtual71Enabled = true,
                virtual71RoomSize = 0.62f,
                virtual71FrontWidth = 0.75f,
                virtual71CenterBoost = 0.55f,
                virtual71RearGain = 0.80f,
                virtual71LfeGain = 0.60f,
                surround3dEnabled = true,
                surround3dDepth = 0.50f,
                dolbyEffectMode = DolbyEffectMode.MOVIE,
                dolbyDialogEnhancer = 0.55f,
                dolbyIntelligentEq = true,
                dolbyVolumeLeveler = true,
                dtsEffectMode = DtsEffectMode.OFF,
                dtsHeightVirtualizer = 0.65f,
                eqEnabled = true,
                eqPreset = EqPreset.CINEMA,
                eqBandsDb = EqPreset.CINEMA.gainsDb
            )
            AudioEffectProfile.DOLBY_CINEMA -> copy(
                effectProfile = profile,
                surround3dEnabled = true,
                surround3dDepth = 0.48f,
                virtual71Enabled = false,
                dolbyEffectMode = DolbyEffectMode.MOVIE,
                dolbyDialogEnhancer = 0.60f,
                dolbyIntelligentEq = true,
                dolbyVolumeLeveler = true,
                dtsEffectMode = DtsEffectMode.OFF,
                eqEnabled = true,
                eqPreset = EqPreset.CINEMA,
                eqBandsDb = EqPreset.CINEMA.gainsDb,
                bassBoost = 0.30f
            )
            AudioEffectProfile.DOLBY_NIGHT -> copy(
                effectProfile = profile,
                surround3dEnabled = false,
                virtual71Enabled = false,
                dolbyEffectMode = DolbyEffectMode.NIGHT,
                dolbyDialogEnhancer = 0.75f,
                dolbyIntelligentEq = true,
                dolbyVolumeLeveler = true,
                dtsEffectMode = DtsEffectMode.OFF,
                normalizeAudio = true,
                bassBoost = 0.10f,
                trebleClarity = 0.05f
            )
            AudioEffectProfile.DTS_X_STYLE -> copy(
                effectProfile = profile,
                virtual71Enabled = true,
                virtual71RoomSize = 0.70f,
                virtual71FrontWidth = 0.85f,
                virtual71CenterBoost = 0.42f,
                virtual71RearGain = 0.85f,
                virtual71LfeGain = 0.72f,
                surround3dEnabled = true,
                surround3dDepth = 0.60f,
                dolbyEffectMode = DolbyEffectMode.OFF,
                dtsEffectMode = DtsEffectMode.X_IMMERSIVE,
                dtsTruBass = 0.62f,
                dtsDefinition = 0.58f,
                dtsHeightVirtualizer = 0.78f
            )
            AudioEffectProfile.DTS_HEADPHONE_X -> copy(
                effectProfile = profile,
                virtual71Enabled = true,
                virtual71RoomSize = 0.50f,
                virtual71FrontWidth = 0.78f,
                virtual71CenterBoost = 0.50f,
                virtual71RearGain = 0.82f,
                virtual71LfeGain = 0.60f,
                surround3dEnabled = false,
                dolbyEffectMode = DolbyEffectMode.OFF,
                dtsEffectMode = DtsEffectMode.HEADPHONE_X,
                dtsTruBass = 0.55f,
                dtsDefinition = 0.50f,
                dtsHeightVirtualizer = 0.62f
            )
            AudioEffectProfile.DTS_THEATER -> copy(
                effectProfile = profile,
                virtual71Enabled = true,
                virtual71RoomSize = 0.76f,
                virtual71FrontWidth = 0.80f,
                virtual71CenterBoost = 0.45f,
                virtual71RearGain = 0.88f,
                virtual71LfeGain = 0.80f,
                surround3dEnabled = true,
                surround3dDepth = 0.45f,
                dolbyEffectMode = DolbyEffectMode.OFF,
                dtsEffectMode = DtsEffectMode.CINEMA,
                dtsTruBass = 0.72f,
                dtsDefinition = 0.52f,
                dtsHeightVirtualizer = 0.48f
            )
            AudioEffectProfile.CUSTOM -> copy(effectProfile = AudioEffectProfile.CUSTOM)
        }
    }
}
