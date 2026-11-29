package com.ghostcam.rec.audio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.ghostcam.rec.data.BluetoothAudioDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BluetoothAudioRouter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val audioManager: AudioManager? by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        manager?.adapter
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothEnabled(): Boolean = runCatching { bluetoothAdapter?.isEnabled == true }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun listAvailableAudioDevices(): List<BluetoothAudioDevice> {
        val results = mutableListOf<BluetoothAudioDevice>()
        val am = audioManager ?: return results

        val activeOutputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        activeOutputs.forEach { info ->
            val isWirelessOrHeadset = when (info.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET -> true
                else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                        info.type == AudioDeviceInfo.TYPE_BLE_BROADCAST
                } else {
                    false
                }
            }

            if (isWirelessOrHeadset) {
                val typeLabel = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER) -> "LE Audio (Low Latency)"
                    info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
                    info.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
                    info.type == AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio"
                    else -> "Wired Headset"
                }
                val isBle = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
                val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    info.address.ifBlank { "output_${info.id}" }
                } else {
                    "output_${info.id}"
                }

                results.add(
                    BluetoothAudioDevice(
                        id = "active_${info.id}",
                        name = info.productName?.toString()?.ifBlank { "Wireless Output" }
                            ?: "Wireless Output",
                        address = address,
                        transportLabel = typeLabel,
                        isConnected = true,
                        isLowLatencyPreferred = isBle ||
                            info.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            info.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            info.type == AudioDeviceInfo.TYPE_USB_HEADSET,
                        audioDeviceInfoId = info.id
                    )
                )
            }
        }

        if (hasBluetoothConnectPermission()) {
            val bonded = runCatching { bluetoothAdapter?.bondedDevices.orEmpty() }.getOrDefault(emptySet())
            val a2dpConnected = runCatching {
                bluetoothAdapter?.getProfileConnectionState(BluetoothProfile.A2DP) ==
                    BluetoothProfile.STATE_CONNECTED
            }.getOrDefault(false)

            bonded.forEach { device ->
                val addr = device.address ?: return@forEach
                val alreadyListed = results.any { it.address.equals(addr, ignoreCase = true) }
                if (!alreadyListed) {
                    results.add(
                        BluetoothAudioDevice(
                            id = "bonded_$addr",
                            name = device.name ?: "Paired Bluetooth Device",
                            address = addr,
                            transportLabel = if (a2dpConnected) "Paired Bluetooth" else "Paired (Standby)",
                            isConnected = false,
                            isLowLatencyPreferred = false,
                            audioDeviceInfoId = null
                        )
                    )
                }
            }
        }

        return results.distinctBy { it.address.ifBlank { it.id } }
    }

    fun findOutputAudioDeviceInfo(targetAddressOrId: String?): AudioDeviceInfo? {
        val am = audioManager ?: return null
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        if (!targetAddressOrId.isNullOrBlank()) {
            outputs.firstOrNull { info ->
                val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.address else ""
                addr.equals(targetAddressOrId, ignoreCase = true) ||
                    "output_${info.id}" == targetAddressOrId ||
                    "active_${info.id}" == targetAddressOrId
            }?.let { return it }
        }
        return outputs.firstOrNull { info ->
            info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)) ||
                info.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                info.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
    }

    fun routeToDevice(targetAddressOrId: String?): AudioDeviceInfo? {
        val am = audioManager ?: return null
        val targetInfo = findOutputAudioDeviceInfo(targetAddressOrId) ?: return null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val commDevices = am.availableCommunicationDevices
            val matchingComm = commDevices.firstOrNull { it.id == targetInfo.id }
            if (matchingComm != null && targetInfo.type != AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) {
                runCatching { am.setCommunicationDevice(matchingComm) }
            }
        } else if (targetInfo.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
            @Suppress("DEPRECATION")
            runCatching {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                am.startBluetoothSco()
                am.isBluetoothScoOn = true
            }
        }
        return targetInfo
    }

    fun clearRouting() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.clearCommunicationDevice() }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                if (am.isBluetoothScoOn) {
                    am.isBluetoothScoOn = false
                    am.stopBluetoothSco()
                }
                am.mode = AudioManager.MODE_NORMAL
            }
        }
    }
}
