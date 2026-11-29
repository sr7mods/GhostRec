package com.ghostcam.rec.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ghostcam.rec.navigation.CamRoute
import com.ghostcam.rec.navigation.RecRoute
import com.ghostcam.rec.navigation.RecordingsGalleryRoute
import com.ghostcam.rec.navigation.SettingsRoute
import com.ghostcam.rec.ui.cam.CamScreen
import com.ghostcam.rec.ui.cam.CamViewModel
import com.ghostcam.rec.ui.cam.RecordingsGalleryScreen
import com.ghostcam.rec.ui.components.AppLockGate
import com.ghostcam.rec.ui.components.FloatingGlassNavBar
import com.ghostcam.rec.ui.components.FloatingNavTab
import com.ghostcam.rec.ui.components.PermissionsRationaleDialog
import com.ghostcam.rec.ui.rec.RecScreen
import com.ghostcam.rec.ui.rec.RecViewModel
import com.ghostcam.rec.ui.settings.SettingsScreen
import com.ghostcam.rec.ui.settings.SettingsViewModel
import com.ghostcam.rec.ui.theme.GhostRecTheme

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun GhostRecApp(
    activity: FragmentActivity,
    initialShowPermissions: Boolean,
    onConsumedPermissionsFlag: () -> Unit,
    mainViewModel: MainViewModel = hiltViewModel()
) {
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val isUnlocked by mainViewModel.isUnlocked.collectAsStateWithLifecycle()

    var showPermissionsDialog by remember(initialShowPermissions) {
        mutableStateOf(initialShowPermissions)
    }
    var permissionRefreshKey by remember { mutableIntStateOf(0) }

    GhostRecTheme(
        themeMode = settings.themeMode,
        dynamicColor = settings.dynamicColor
    ) {
        if (settings.appLockEnabled && settings.appLockPinHash.isNotEmpty() && !isUnlocked) {
            AppLockGate(
                biometricAvailable = mainViewModel.isBiometricAvailable,
                biometricEnabled = settings.biometricUnlockEnabled,
                onRequestBiometric = {
                    mainViewModel.launchBiometric(activity) { }
                },
                onVerifyPin = { pin -> mainViewModel.verifyPin(pin) },
                onUnlocked = { mainViewModel.markUnlocked() }
            )
            return@GhostRecTheme
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val destination = backStackEntry?.destination

        val selectedTabKey = when {
            destination?.hasRoute<RecRoute>() == true -> "rec"
            destination?.hasRoute<SettingsRoute>() == true -> "settings"
            else -> "cam"
        }

        val showFloatingBottomBar = destination?.hasRoute<RecordingsGalleryRoute>() != true

        val tabs = remember {
            listOf(
                FloatingNavTab(
                    routeKey = "cam",
                    label = "Cam",
                    selectedIcon = Icons.Filled.Videocam,
                    unselectedIcon = Icons.Outlined.Videocam,
                    testTag = "nav_tab_cam"
                ),
                FloatingNavTab(
                    routeKey = "rec",
                    label = "Rec",
                    selectedIcon = Icons.Filled.GraphicEq,
                    unselectedIcon = Icons.Outlined.GraphicEq,
                    testTag = "nav_tab_rec"
                ),
                FloatingNavTab(
                    routeKey = "settings",
                    label = "Settings",
                    selectedIcon = Icons.Filled.Settings,
                    unselectedIcon = Icons.Outlined.Settings,
                    testTag = "nav_tab_settings"
                )
            )
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showFloatingBottomBar) {
                    FloatingGlassNavBar(
                        tabs = tabs,
                        selectedRouteKey = selectedTabKey,
                        onSelectTab = { tab ->
                            val targetRoute: Any = when (tab.routeKey) {
                                "rec" -> RecRoute
                                "settings" -> SettingsRoute
                                else -> CamRoute
                            }
                            navController.navigate(targetRoute) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = CamRoute
                ) {
                    composable<CamRoute> {
                        val camVm: CamViewModel = hiltViewModel()
                        CamScreen(
                            viewModel = camVm,
                            permissionRefreshKey = permissionRefreshKey,
                            onOpenRecordings = { navController.navigate(RecordingsGalleryRoute) },
                            onOpenSettings = {
                                navController.navigate(SettingsRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onRequestPermissions = { showPermissionsDialog = true }
                        )
                    }

                    composable<RecordingsGalleryRoute> {
                        val parentEntry = remember(it) {
                            runCatching { navController.getBackStackEntry<CamRoute>() }.getOrNull()
                        }
                        val camVm: CamViewModel = if (parentEntry != null) {
                            hiltViewModel(parentEntry)
                        } else {
                            hiltViewModel()
                        }
                        RecordingsGalleryScreen(
                            viewModel = camVm,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RecRoute> {
                        val recVm: RecViewModel = hiltViewModel()
                        RecScreen(
                            viewModel = recVm,
                            permissionRefreshKey = permissionRefreshKey,
                            onRequestPermissions = { showPermissionsDialog = true }
                        )
                    }

                    composable<SettingsRoute> {
                        val settingsVm: SettingsViewModel = hiltViewModel()
                        SettingsScreen(
                            viewModel = settingsVm,
                            onOpenPermissions = { showPermissionsDialog = true }
                        )
                    }
                }
            }
        }

        if (showPermissionsDialog) {
            PermissionsRationaleDialog(
                onDismiss = {
                    showPermissionsDialog = false
                    onConsumedPermissionsFlag()
                },
                onPermissionsChanged = {
                    permissionRefreshKey++
                }
            )
        }
    }
}
