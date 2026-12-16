package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CameraMode
import com.example.data.model.GameSettings
import com.example.data.model.GraphicsQuality
import com.example.data.model.WeatherMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "ultimate_football_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val GRAPHICS = stringPreferencesKey("graphics_quality")
        val FPS = intPreferencesKey("target_fps")
        val CAMERA = stringPreferencesKey("camera_mode")
        val WEATHER = stringPreferencesKey("weather_mode")
        val DURATION = intPreferencesKey("match_duration_min")
        val AUDIO_ENABLED = booleanPreferencesKey("audio_enabled")
        val SFX_VOL = floatPreferencesKey("sfx_vol")
        val CROWD_VOL = floatPreferencesKey("crowd_vol")
        val MUSIC_VOL = floatPreferencesKey("music_vol")
        val CTRL_SIZE = floatPreferencesKey("ctrl_size")
        val CTRL_ALPHA = floatPreferencesKey("ctrl_alpha")
        val CTRL_PAD = floatPreferencesKey("ctrl_pad")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            graphicsQuality = enumValues<GraphicsQuality>().firstOrNull { it.name == prefs[Keys.GRAPHICS] }
                ?: GraphicsQuality.HIGH,
            targetFps = prefs[Keys.FPS] ?: 60,
            cameraMode = enumValues<CameraMode>().firstOrNull { it.name == prefs[Keys.CAMERA] }
                ?: CameraMode.BROADCAST,
            weatherMode = enumValues<WeatherMode>().firstOrNull { it.name == prefs[Keys.WEATHER] }
                ?: WeatherMode.CLEAR,
            matchDurationMinutes = prefs[Keys.DURATION] ?: 4,
            audioEnabled = prefs[Keys.AUDIO_ENABLED] ?: true,
            sfxVolume = prefs[Keys.SFX_VOL] ?: 0.9f,
            crowdVolume = prefs[Keys.CROWD_VOL] ?: 0.75f,
            musicVolume = prefs[Keys.MUSIC_VOL] ?: 0.5f,
            controlSizeScale = prefs[Keys.CTRL_SIZE] ?: 1.0f,
            controlTransparency = prefs[Keys.CTRL_ALPHA] ?: 0.85f,
            controlEdgePadding = prefs[Keys.CTRL_PAD] ?: 1.0f
        )
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = GameSettings(
                graphicsQuality = enumValues<GraphicsQuality>().firstOrNull { it.name == prefs[Keys.GRAPHICS] } ?: GraphicsQuality.HIGH,
                targetFps = prefs[Keys.FPS] ?: 60,
                cameraMode = enumValues<CameraMode>().firstOrNull { it.name == prefs[Keys.CAMERA] } ?: CameraMode.BROADCAST,
                weatherMode = enumValues<WeatherMode>().firstOrNull { it.name == prefs[Keys.WEATHER] } ?: WeatherMode.CLEAR,
                matchDurationMinutes = prefs[Keys.DURATION] ?: 4,
                audioEnabled = prefs[Keys.AUDIO_ENABLED] ?: true,
                sfxVolume = prefs[Keys.SFX_VOL] ?: 0.9f,
                crowdVolume = prefs[Keys.CROWD_VOL] ?: 0.75f,
                musicVolume = prefs[Keys.MUSIC_VOL] ?: 0.5f,
                controlSizeScale = prefs[Keys.CTRL_SIZE] ?: 1.0f,
                controlTransparency = prefs[Keys.CTRL_ALPHA] ?: 0.85f,
                controlEdgePadding = prefs[Keys.CTRL_PAD] ?: 1.0f
            )
            val next = transform(current)
            prefs[Keys.GRAPHICS] = next.graphicsQuality.name
            prefs[Keys.FPS] = next.targetFps
            prefs[Keys.CAMERA] = next.cameraMode.name
            prefs[Keys.WEATHER] = next.weatherMode.name
            prefs[Keys.DURATION] = next.matchDurationMinutes
            prefs[Keys.AUDIO_ENABLED] = next.audioEnabled
            prefs[Keys.SFX_VOL] = next.sfxVolume
            prefs[Keys.CROWD_VOL] = next.crowdVolume
            prefs[Keys.MUSIC_VOL] = next.musicVolume
            prefs[Keys.CTRL_SIZE] = next.controlSizeScale
            prefs[Keys.CTRL_ALPHA] = next.controlTransparency
            prefs[Keys.CTRL_PAD] = next.controlEdgePadding
        }
    }
}
