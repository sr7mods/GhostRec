package com.ghostcam.rec.tiles

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ghostcam.rec.MainActivity
import com.ghostcam.rec.R
import com.ghostcam.rec.coordinator.SessionCoordinator
import com.ghostcam.rec.data.CameraFacing
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class FrontCamTileService : TileService() {

    @Inject lateinit var sessionCoordinator: SessionCoordinator

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var listenJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        listenJob?.cancel()
        listenJob = tileScope.launch {
            sessionCoordinator.sessionState.collect { state ->
                val isActive = state.isCameraRecording &&
                    state.activeCameraFacing == CameraFacing.FRONT
                syncTile(isActive, state.cameraDurationSeconds)
            }
        }
    }

    override fun onStopListening() {
        listenJob?.cancel()
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        if (!sessionCoordinator.hasCameraPermission()) {
            openPermissionPrompt()
            return
        }
        sessionCoordinator.toggleCameraFromTileOrUi(CameraFacing.FRONT)
        val current = sessionCoordinator.sessionState.value
        val willBeActive = !(current.isCameraRecording && current.activeCameraFacing == CameraFacing.FRONT)
        syncTile(willBeActive, current.cameraDurationSeconds)
    }

    private fun syncTile(isActive: Boolean, durationSec: Long) {
        val tile = qsTile ?: return
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_front_cam)
        tile.label = getString(R.string.tile_front_cam)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isActive) {
                val clock = "%02d:%02d".format(durationSec / 60, durationSec % 60)
                "Recording $clock"
            } else {
                "Ready"
            }
        }
        tile.updateTile()
    }

    private fun openPermissionPrompt() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_OPEN_PERMISSIONS, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                301,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }
}
