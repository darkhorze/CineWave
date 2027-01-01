package com.cinewave.player.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.DecoderSettings
import com.cinewave.player.data.model.SubtitleSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cinewave_settings")

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private object Keys {
        val AUDIO_SETTINGS = stringPreferencesKey("audio_settings_json")
        val SUBTITLE_SETTINGS = stringPreferencesKey("subtitle_settings_json")
        val DECODER_SETTINGS = stringPreferencesKey("decoder_settings_json")
        val RESUME_POSITIONS = stringPreferencesKey("resume_positions_json")
        val SAF_FOLDERS = stringSetPreferencesKey("saf_folders")
        val RECENT_URIS = stringPreferencesKey("recent_uris_json")
    }

    val audioSettings: Flow<AudioSettings> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.AUDIO_SETTINGS]
        if (raw.isNullOrBlank()) AudioSettings()
        else runCatching { json.decodeFromString<AudioSettings>(raw) }.getOrDefault(AudioSettings())
    }

    val subtitleSettings: Flow<SubtitleSettings> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.SUBTITLE_SETTINGS]
        if (raw.isNullOrBlank()) SubtitleSettings()
        else runCatching { json.decodeFromString<SubtitleSettings>(raw) }.getOrDefault(SubtitleSettings())
    }

    val decoderSettings: Flow<DecoderSettings> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.DECODER_SETTINGS]
        if (raw.isNullOrBlank()) DecoderSettings()
        else runCatching { json.decodeFromString<DecoderSettings>(raw) }.getOrDefault(DecoderSettings())
    }

    val resumePositions: Flow<Map<String, Long>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.RESUME_POSITIONS]
        if (raw.isNullOrBlank()) emptyMap()
        else runCatching { json.decodeFromString<Map<String, Long>>(raw) }.getOrDefault(emptyMap())
    }

    val safFolders: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.SAF_FOLDERS] ?: emptySet()
    }

    val recentUris: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_URIS]
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun saveAudioSettings(settings: AudioSettings) {
        context.dataStore.edit { it[Keys.AUDIO_SETTINGS] = json.encodeToString(settings) }
    }

    suspend fun saveSubtitleSettings(settings: SubtitleSettings) {
        context.dataStore.edit { it[Keys.SUBTITLE_SETTINGS] = json.encodeToString(settings) }
    }

    suspend fun saveDecoderSettings(settings: DecoderSettings) {
        context.dataStore.edit { it[Keys.DECODER_SETTINGS] = json.encodeToString(settings) }
    }

    suspend fun saveResumePosition(uriString: String, positionMs: Long, durationMs: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RESUME_POSITIONS]?.let {
                runCatching { json.decodeFromString<Map<String, Long>>(it) }.getOrDefault(emptyMap())
            }?.toMutableMap() ?: mutableMapOf()

            if (durationMs > 0 && positionMs >= durationMs * 0.96f) {
                current[uriString] = durationMs
            } else if (positionMs > 1_500L) {
                current[uriString] = positionMs
            }
            // Cap history to 200 entries
            if (current.size > 200) {
                val trimKey = current.keys.first()
                current.remove(trimKey)
            }
            prefs[Keys.RESUME_POSITIONS] = json.encodeToString(current)

            val recent = prefs[Keys.RECENT_URIS]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrDefault(emptyList())
            }?.toMutableList() ?: mutableListOf()
            recent.remove(uriString)
            recent.add(0, uriString)
            prefs[Keys.RECENT_URIS] = json.encodeToString(recent.take(25))
        }
    }

    suspend fun addSafFolder(treeUri: String) {
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.SAF_FOLDERS]?.toMutableSet() ?: mutableSetOf()
            existing.add(treeUri)
            prefs[Keys.SAF_FOLDERS] = existing
        }
    }

    suspend fun removeSafFolder(treeUri: String) {
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.SAF_FOLDERS]?.toMutableSet() ?: mutableSetOf()
            existing.remove(treeUri)
            prefs[Keys.SAF_FOLDERS] = existing
        }
    }
}
