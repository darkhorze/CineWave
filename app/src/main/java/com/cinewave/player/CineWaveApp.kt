package com.cinewave.player

import android.app.Application
import com.cinewave.player.data.repository.LocalVideoRepository
import com.cinewave.player.data.repository.OpenSubtitlesRepository
import com.cinewave.player.data.repository.SettingsRepository

class CineWaveApp : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var videoRepository: LocalVideoRepository
        private set
    lateinit var openSubtitlesRepository: OpenSubtitlesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        videoRepository = LocalVideoRepository(this)
        openSubtitlesRepository = OpenSubtitlesRepository(this)
    }
}
