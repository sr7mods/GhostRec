package com.ghostcam.rec.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

private val Context.ghostRecDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ghostrec_preferences"
)

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val DEFAULT_FACING = stringPreferencesKey("default_camera_facing")
        val VIDEO_RESOLUTION = stringPreferencesKey("video_resolution")
        val VIDEO_FPS = intPreferencesKey("video_fps")
        val VIDEO_BITRATE_MBPS = intPreferencesKey("video_bitrate_mbps")
        val TIMESTAMP_WATERMARK = booleanPreferencesKey("timestamp_watermark")
        val SEGMENT_MINUTES = intPreferencesKey("segment_duration_minutes")
        val TILE_CONFLICT_POLICY = stringPreferencesKey("tile_conflict_policy")
        val SAVE_AUDIO_DEFAULT = booleanPreferencesKey("save_audio_by_default")
        val SELECTED_BT_ADDRESS = stringPreferencesKey("selected_bt_address")
        val STEALTH_DISGUISE = stringPreferencesKey("stealth_disguise")
        val LAST_CHOSEN_DISGUISE = stringPreferencesKey("last_chosen_disguise")
        val PANIC_HIDE = booleanPreferencesKey("panic_hide_enabled")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val BIOMETRIC_UNLOCK = booleanPreferencesKey("biometric_unlock_enabled")
    }

    val settingsFlow: Flow<UserSettings> = context.ghostRecDataStore.data.map { prefs ->
        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.DARK,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            defaultCameraFacing = prefs[Keys.DEFAULT_FACING]?.let { runCatching { CameraFacing.valueOf(it) }.getOrNull() }
                ?: CameraFacing.BACK,
            videoResolution = prefs[Keys.VIDEO_RESOLUTION]?.let { runCatching { VideoResolution.valueOf(it) }.getOrNull() }
                ?: VideoResolution.P1080,
            videoFps = prefs[Keys.VIDEO_FPS] ?: 30,
            videoBitrateMbps = prefs[Keys.VIDEO_BITRATE_MBPS] ?: 8,
            timestampWatermark = prefs[Keys.TIMESTAMP_WATERMARK] ?: true,
            segmentDurationMinutes = prefs[Keys.SEGMENT_MINUTES] ?: 15,
            tileConflictPolicy = prefs[Keys.TILE_CONFLICT_POLICY]?.let {
                runCatching { TileConflictPolicy.valueOf(it) }.getOrNull()
            } ?: TileConflictPolicy.SWITCH_CLEANLY,
            saveAudioSessionByDefault = prefs[Keys.SAVE_AUDIO_DEFAULT] ?: false,
            selectedBluetoothAddress = prefs[Keys.SELECTED_BT_ADDRESS],
            stealthDisguise = prefs[Keys.STEALTH_DISGUISE]?.let {
                runCatching { StealthDisguise.valueOf(it) }.getOrNull()
            } ?: StealthDisguise.GHOSTREC,
            lastChosenDisguise = prefs[Keys.LAST_CHOSEN_DISGUISE]?.let {
                runCatching { StealthDisguise.valueOf(it) }.getOrNull()
            } ?: StealthDisguise.NOTES,
            panicHideEnabled = prefs[Keys.PANIC_HIDE] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockPinHash = prefs[Keys.APP_LOCK_PIN_HASH] ?: "",
            biometricUnlockEnabled = prefs[Keys.BIOMETRIC_UNLOCK] ?: false
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.ghostRecDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.ghostRecDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setDefaultCameraFacing(facing: CameraFacing) {
        context.ghostRecDataStore.edit { it[Keys.DEFAULT_FACING] = facing.name }
    }

    suspend fun setVideoResolution(resolution: VideoResolution) {
        context.ghostRecDataStore.edit { it[Keys.VIDEO_RESOLUTION] = resolution.name }
    }

    suspend fun setVideoFps(fps: Int) {
        context.ghostRecDataStore.edit { it[Keys.VIDEO_FPS] = fps }
    }

    suspend fun setVideoBitrateMbps(mbps: Int) {
        context.ghostRecDataStore.edit { it[Keys.VIDEO_BITRATE_MBPS] = mbps }
    }

    suspend fun setTimestampWatermark(enabled: Boolean) {
        context.ghostRecDataStore.edit { it[Keys.TIMESTAMP_WATERMARK] = enabled }
    }

    suspend fun setSegmentDurationMinutes(minutes: Int) {
        context.ghostRecDataStore.edit { it[Keys.SEGMENT_MINUTES] = minutes }
    }

    suspend fun setTileConflictPolicy(policy: TileConflictPolicy) {
        context.ghostRecDataStore.edit { it[Keys.TILE_CONFLICT_POLICY] = policy.name }
    }

    suspend fun setSaveAudioSessionByDefault(enabled: Boolean) {
        context.ghostRecDataStore.edit { it[Keys.SAVE_AUDIO_DEFAULT] = enabled }
    }

    suspend fun setSelectedBluetoothAddress(address: String?) {
        context.ghostRecDataStore.edit {
            if (address == null) it.remove(Keys.SELECTED_BT_ADDRESS)
            else it[Keys.SELECTED_BT_ADDRESS] = address
        }
    }

    suspend fun setStealthDisguise(disguise: StealthDisguise) {
        context.ghostRecDataStore.edit { prefs ->
            prefs[Keys.STEALTH_DISGUISE] = disguise.name
            if (disguise != StealthDisguise.GHOSTREC) {
                prefs[Keys.LAST_CHOSEN_DISGUISE] = disguise.name
                prefs[Keys.PANIC_HIDE] = true
            } else {
                prefs[Keys.PANIC_HIDE] = false
            }
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.ghostRecDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setAppLockPin(pin: String) {
        val hash = hashPin(pin)
        context.ghostRecDataStore.edit {
            it[Keys.APP_LOCK_PIN_HASH] = hash
            it[Keys.APP_LOCK_ENABLED] = true
        }
    }

    suspend fun setBiometricUnlockEnabled(enabled: Boolean) {
        context.ghostRecDataStore.edit { it[Keys.BIOMETRIC_UNLOCK] = enabled }
    }

    fun verifyPin(rawPin: String, expectedHash: String): Boolean {
        if (expectedHash.isBlank()) return false
        return hashPin(rawPin) == expectedHash
    }

    private fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("ghostrec:$pin".toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
