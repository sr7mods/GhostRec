package com.ghostcam.rec.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ghostcam.rec.data.AppThemeMode
import com.ghostcam.rec.data.MediaLibraryRepository
import com.ghostcam.rec.data.SettingsDataStore
import com.ghostcam.rec.data.StealthDisguise
import com.ghostcam.rec.data.StorageSummary
import com.ghostcam.rec.data.TileConflictPolicy
import com.ghostcam.rec.data.UserSettings
import com.ghostcam.rec.data.VideoResolution
import com.ghostcam.rec.settings.AppLockManager
import com.ghostcam.rec.settings.StealthAliasManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val stealthAliasManager: StealthAliasManager,
    private val appLockManager: AppLockManager
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsDataStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserSettings()
    )

    val storageSummary: StateFlow<StorageSummary> = mediaLibraryRepository.storageSummary

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val isBiometricAvailable: Boolean
        get() = appLockManager.isBiometricAvailable()

    init {
        viewModelScope.launch { mediaLibraryRepository.refreshMedia() }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setDynamicColor(enabled) }
    }

    fun setVideoResolution(res: VideoResolution) {
        viewModelScope.launch { settingsDataStore.setVideoResolution(res) }
    }

    fun setVideoFps(fps: Int) {
        viewModelScope.launch { settingsDataStore.setVideoFps(fps) }
    }

    fun setVideoBitrate(mbps: Int) {
        viewModelScope.launch { settingsDataStore.setVideoBitrateMbps(mbps) }
    }

    fun setSegmentDuration(minutes: Int) {
        viewModelScope.launch { settingsDataStore.setSegmentDurationMinutes(minutes) }
    }

    fun setTimestampWatermark(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setTimestampWatermark(enabled) }
    }

    fun setTileConflictPolicy(policy: TileConflictPolicy) {
        viewModelScope.launch { settingsDataStore.setTileConflictPolicy(policy) }
    }

    fun setSaveAudioByDefault(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setSaveAudioSessionByDefault(enabled) }
    }

    fun applyStealthDisguise(disguise: StealthDisguise) {
        viewModelScope.launch {
            stealthAliasManager.applyDisguise(disguise)
            settingsDataStore.setStealthDisguise(disguise)
            _statusMessage.value = if (disguise == StealthDisguise.GHOSTREC) {
                "Restored default GhostRec launcher icon."
            } else {
                "Launcher icon updated to ${disguise.displayName}. Some launchers take a few seconds to refresh."
            }
        }
    }

    fun togglePanicHide(enabled: Boolean) {
        viewModelScope.launch {
            val target = if (enabled) {
                val last = settings.value.lastChosenDisguise
                if (last == StealthDisguise.GHOSTREC) StealthDisguise.NOTES else last
            } else {
                StealthDisguise.GHOSTREC
            }
            applyStealthDisguise(target)
        }
    }

    fun saveAppLockPin(pin: String) {
        viewModelScope.launch {
            settingsDataStore.setAppLockPin(pin)
            _statusMessage.value = "App lock PIN enabled."
        }
    }

    fun disableAppLock() {
        viewModelScope.launch {
            settingsDataStore.setAppLockEnabled(false)
            settingsDataStore.setBiometricUnlockEnabled(false)
            _statusMessage.value = "App lock disabled."
        }
    }

    fun setBiometricUnlock(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setBiometricUnlockEnabled(enabled)
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = mediaLibraryRepository.clearCache()
            val kb = freed / 1024L
            _statusMessage.value = "Cleared ${kb} KB of temporary cache."
        }
    }

    fun dismissStatusMessage() {
        _statusMessage.value = null
    }
}
