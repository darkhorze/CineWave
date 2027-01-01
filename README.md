# CineWave — All-Codec Android Video Player

CineWave is a native Kotlin + Jetpack Compose Android video player powered by **AndroidX Media3** and **NextLib (FFmpeg + dav1d + libass)** with a custom real-time PCM cinema DSP engine.

## Features

- **All-Codec Local Playback**
  - Hardware (`MediaCodec`) with automatic runtime fallback to bundled **FFmpeg / dav1d** software decoders (`AUTO`, `HW`, `SW`, `FFmpeg` selectable live while playing).
  - Video: H.264/AVC, H.265/HEVC (8/10-bit), AV1 (dav1d 8/10-bit + film grain), VP8, VP9, MPEG-4, and legacy formats.
  - Audio: AC-3, E-AC-3, DTS (DCA), TrueHD/MLP, ALAC, FLAC, Opus, Vorbis, AAC, MP3, AMR, PCM.
  - Containers: MKV, MP4, AVI, MOV, WMV, FLV, WebM, TS/M2TS, VOB, OGV, RMVB, MPG via `MediaStore` scanning, **SAF file/folder pickers**, and `ACTION_VIEW` intents.
- **Real-Time Audio DSP & Surround Engine** (`CinemaDspAudioProcessor` / `DspCoreEngine`)
  - **Virtual 7.1 Surround**: 8-speaker binaural array (`FL`, `FC`, `FR`, `SL`, `SR`, `BL`, `BR`, `LFE`) using ITD delay lines, ILD panning, head-shadow LPFs, and room reflections (stereo upmix + discrete 5.1/7.1 support).
  - **3D Surround**: Mid/Side width expansion + damped multi-tap Haas early reflections.
  - **Dolby-style Cinema DSP**: Movie, Music, Voice, Game, and Night modes with 1.2–3.8 kHz dialog enhancer, intelligent EQ contour, and RMS dynamic range compressor / volume leveler.
  - **DTS / DTS:X-style DSP**: Cinema, DTS:X Immersive, Headphone:X, Action, and Wide modes with TruBass (72 Hz), Definition high shelf, transient punch, and overhead height virtualizer cues.
  - **10-Band Interactive Graphic EQ** (draggable spline curve), Bass Boost, Treble Clarity, Volume Boost up to **200%** with `tanh` soft limiter, Channel Modes (Auto, Stereo, Surround Mix, Mono, Swap L/R), Stereo Balance, and Audio Sync Delay (`0..+2000 ms`).
  - **USB DAC & Hi-Res Headphones**: Live `AudioDeviceCallback` hot-plug detection (shows product name, max kHz, bit depths/encodings, channel count), output routing (`Auto`, `USB DAC`, `Wired`, `Bluetooth`, `Speaker`), 32-bit float Hi-Res PCM pipeline, Bit-Perfect direct DSP bypass (with **Android 14+ `MIXER_BEHAVIOR_BIT_PERFECT`** USB mixer request when supported), Auto-Bypass on DAC plug-in, and Meier-style 700 Hz audiophile headphone crossfeed.
  - Android 12+ `Spatializer` capability detection & live device codec inspector.
- **Subtitles & Online Download**
  - Embedded **ASS/SSA (libass)**, **PGS**, **VobSub**, **DVB**, plus **SRT / WebVTT / TTML / TX3G**.
  - Local sidecar auto-detection and manual SAF import.
  - **OpenSubtitles.com REST API v1** search & download using **64-bit movie hash** matching + title/language query (configure your free API key in Settings or directly in the Subtitle sheet).
  - Live subtitle styling (size, color, edge style, background opacity, bottom margin, bold, embedded ASS style toggle) and sync delay/speed controls.
- **Screen Orientation & Player Customization**
  - Orientation modes: **Auto (Sensor)** (`FULL_SENSOR`, detects portrait/landscape even when system auto-rotate is off), **Auto by Video** (matches aspect ratio), **System Auto**, **Landscape**, and **Portrait**, plus quick top-bar flip button and floating sensor tilt-to-rotate suggestion pill.
  - Left swipe = brightness, Right swipe = volume + preamp boost up to 200%, Horizontal swipe = seek preview with delta, Double-tap = ±10s skip, Hold = 2x speed, Lock screen, Mirror flip, Aspect ratios (`FIT`, `ZOOM`, `FILL`, `16:9`, `4:3`, `21:9`), Picture-in-Picture, A-B Repeat Loop, Sleep Timer, Playback Speed (`0.25x–4.0x`).
  - Resume playback positions, Continue Watching row, Folders view, Grid/List toggle, Search, and FFmpeg-backed thumbnails.

## Build & Run

```bash
cd /home/antigravity/CineWave
gradle testDebugUnitTest assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.
Open `/home/antigravity/CineWave` in Android Studio to install on a device or emulator.

> **Note on Dolby / DTS**: Dolby and DTS modes inside CineWave are real-time PCM cinema DSP presets modeled for broad headphone and speaker immersion; Dolby Digital / Plus / DTS / TrueHD bitstreams decode natively through bundled FFmpeg decoders.
