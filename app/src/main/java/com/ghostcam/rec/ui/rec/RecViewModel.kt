package com.ghostcam.rec.ui.rec

import android.content.Intent
import android.media.MediaPlayer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ghostcam.rec.audio.BluetoothAudioRouter
import com.ghostcam.rec.coordinator.ActiveSessionState
import com.ghostcam.rec.coordinator.SessionCoordinator
import com.ghostcam.rec.data.AiSummaryRepository
import com.ghostcam.rec.data.AudioSessionItem
import com.ghostcam.rec.data.BluetoothAudioDevice
import com.ghostcam.rec.data.MediaLibraryRepository
import com.ghostcam.rec.data.SettingsDataStore
import com.ghostcam.rec.data.UserSettings
import com.ghostcam.rec.ui.cam.AiInsightUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val sessionCoordinator: SessionCoordinator,
    private val bluetoothAudioRouter: BluetoothAudioRouter,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val aiSummaryRepository: AiSummaryRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsDataStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserSettings()
    )

    val sessionState: StateFlow<ActiveSessionState> = sessionCoordinator.sessionState
    val audioSessions: StateFlow<List<AudioSessionItem>> = mediaLibraryRepository.audioSessions

    private val _devices = MutableStateFlow<List<BluetoothAudioDevice>>(emptyList())
    val devices: StateFlow<List<BluetoothAudioDevice>> = _devices.asStateFlow()

    private val _saveThisSession = MutableStateFlow(false)
    val saveThisSession: StateFlow<Boolean> = _saveThisSession.asStateFlow()

    private val _playingSessionId = MutableStateFlow<String?>(null)
    val playingSessionId: StateFlow<String?> = _playingSessionId.asStateFlow()

    private val _aiInsightState = MutableStateFlow<AiInsightUiState>(AiInsightUiState.Idle)
    val aiInsightState: StateFlow<AiInsightUiState> = _aiInsightState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null

    init {
        viewModelScope.launch {
            settingsDataStore.settingsFlow.collect { userSettings ->
                if (!sessionState.value.isAudioStreaming) {
                    _saveThisSession.value = userSettings.saveAudioSessionByDefault
                }
            }
        }
        refreshDevices()
        viewModelScope.launch { mediaLibraryRepository.refreshMedia() }
    }

    fun refreshDevices() {
        _devices.value = bluetoothAudioRouter.listAvailableAudioDevices()
    }

    fun selectDevice(device: BluetoothAudioDevice) {
        viewModelScope.launch {
            settingsDataStore.setSelectedBluetoothAddress(device.address)
        }
    }

    fun setSaveThisSession(enabled: Boolean) {
        _saveThisSession.value = enabled
    }

    fun toggleTransmission() {
        sessionCoordinator.toggleAudioTransmission(
            saveToFile = _saveThisSession.value,
            deviceAddress = settings.value.selectedBluetoothAddress
        )
    }

    fun clearAudioError() {
        sessionCoordinator.clearAudioError()
    }

    fun togglePlaySession(item: AudioSessionItem) {
        if (_playingSessionId.value == item.id) {
            stopPlayback()
            return
        }
        stopPlayback()
        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(item.filePath)
                setOnCompletionListener { stopPlayback() }
                prepare()
                start()
            }
            _playingSessionId.value = item.id
        }
    }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        _playingSessionId.value = null
    }

    fun deleteSession(item: AudioSessionItem) {
        if (_playingSessionId.value == item.id) stopPlayback()
        viewModelScope.launch {
            mediaLibraryRepository.deleteFile(item.filePath)
        }
    }

    fun createShareIntent(item: AudioSessionItem): Intent =
        mediaLibraryRepository.createShareIntent(
            filePath = item.filePath,
            mimeType = "audio/wav",
            title = item.fileName
        )

    fun requestAiSummary(item: AudioSessionItem) {
        viewModelScope.launch {
            _aiInsightState.value = AiInsightUiState.Loading
            val result = aiSummaryRepository.summarizeRecording(
                title = item.fileName,
                kind = "Wireless Audio Session (${item.deviceName})",
                durationSeconds = item.durationMs / 1000L,
                metadataDetails = "44.1kHz PCM WAV • Routed via ${item.deviceName}"
            )
            _aiInsightState.value = AiInsightUiState.Ready(result)
        }
    }

    fun clearAiInsight() {
        _aiInsightState.value = AiInsightUiState.Idle
    }

    override fun onCleared() {
        stopPlayback()
        super.onCleared()
    }
}
