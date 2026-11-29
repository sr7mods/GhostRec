package com.ghostcam.rec

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.ghostcam.rec.ui.GhostRecApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private var openPermissionsRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openPermissionsRequested = intent?.getBooleanExtra(EXTRA_OPEN_PERMISSIONS, false) == true

        setContent {
            GhostRecApp(
                activity = this,
                initialShowPermissions = openPermissionsRequested,
                onConsumedPermissionsFlag = { openPermissionsRequested = false }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_PERMISSIONS, false)) {
            openPermissionsRequested = true
        }
    }

    companion object {
        const val EXTRA_OPEN_PERMISSIONS = "extra_open_permissions"
    }
}
