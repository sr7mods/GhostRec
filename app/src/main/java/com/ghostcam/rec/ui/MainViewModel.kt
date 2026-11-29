package com.ghostcam.rec.ui

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ghostcam.rec.data.SettingsDataStore
import com.ghostcam.rec.data.UserSettings
import com.ghostcam.rec.settings.AppLockManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val appLockManager: AppLockManager
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsDataStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserSettings()
    )

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    val isBiometricAvailable: Boolean
        get() = appLockManager.isBiometricAvailable()

    fun verifyPin(rawPin: String): Boolean {
        val ok = settingsDataStore.verifyPin(rawPin, settings.value.appLockPinHash)
        if (ok) _isUnlocked.value = true
        return ok
    }

    fun markUnlocked() {
        _isUnlocked.value = true
    }

    fun launchBiometric(activity: FragmentActivity, onError: (String) -> Unit) {
        appLockManager.showBiometricPrompt(
            activity = activity,
            onSuccess = { _isUnlocked.value = true },
            onError = onError
        )
    }
}
