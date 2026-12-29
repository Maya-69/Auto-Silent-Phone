package com.example.shutup

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.shutup.platform.OemBatteryHelper
import com.example.shutup.platform.OnboardingStore
import com.example.shutup.platform.PermissionManager
import com.example.shutup.platform.QuietMode
import com.example.shutup.ui.components.WarmGradientCanvas
import com.example.shutup.ui.capture.MarkRoomScreen
import com.example.shutup.ui.capture.WalkToMapScreen
import com.example.shutup.ui.home.HomeScreen
import com.example.shutup.ui.insights.LiveInsightsScreen
import com.example.shutup.ui.location.BuildingDetailScreen
import com.example.shutup.ui.location.MarkLocationScreen
import com.example.shutup.ui.navigation.AppTab
import com.example.shutup.ui.navigation.QuickAddLocationSheet
import com.example.shutup.ui.navigation.ShutUpBottomBar
import com.example.shutup.ui.onboarding.OnboardingFlowScreen
import com.example.shutup.ui.onboarding.QuickTutorialOverlay
import com.example.shutup.ui.rooms.RoomsScreen
import com.example.shutup.ui.settings.SettingsScreen
import com.example.shutup.ui.theme.BrandOrange
import com.example.shutup.ui.theme.InkPrimary
import com.example.shutup.ui.theme.PureWhite
import com.example.shutup.ui.theme.ShutUpTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            val app = applicationContext as ShutUpApplication
            var isDark by remember { mutableStateOf(app.onboardingStore.darkModeEnabled) }
            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        scrim = android.graphics.Color.TRANSPARENT,
                        darkScrim = android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            ShutUpTheme(darkTheme = isDark) {
                ShutUpApp(
                    darkModeEnabled = isDark,
                    onToggleDarkMode = { enabled ->
                        isDark = enabled
                        app.onboardingStore.darkModeEnabled = enabled
                    }
                )
            }
        }
    }
}

@Composable
fun ShutUpApp(
    darkModeEnabled: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as ShutUpApplication
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val buildings by app.repository.buildings.collectAsState()
    val rooms by app.roomRepository.rooms.collectAsState()
    val transitions by app.roomRepository.transitions.collectAsState()
    val events by app.repository.events.collectAsState()
    val engineState by app.zoneCoordinator.engineState.collectAsState()
    val indoorStatus by app.indoorRoomMonitor.status.collectAsState()

    val onboardingStore = remember { OnboardingStore(context) }
    var permissionSnapshot by remember {
        mutableStateOf(PermissionManager.snapshot(context, onboardingStore))
    }
    var onboardingDone by rememberSaveable {
        mutableStateOf(onboardingStore.onboardingCompleted)
    }
    var showTutorialOverlay by rememberSaveable {
        mutableStateOf(onboardingStore.onboardingCompleted && !onboardingStore.tutorialCompleted)
    }
    var showPermissionsOverlay by rememberSaveable { mutableStateOf(false) }
    var showMarkLocationOverlay by rememberSaveable { mutableStateOf(false) }
    var markLocationAsCurrent by rememberSaveable { mutableStateOf(false) }
    var showMarkRoomOverlay by rememberSaveable { mutableStateOf(false) }
    var showWalkToMapOverlay by rememberSaveable { mutableStateOf(false) }
    var cornerFingerprint by remember {
        mutableStateOf<com.example.shutup.engine.indoor.CapturedFingerprintResult?>(null)
    }
    var cornerCount by rememberSaveable { mutableStateOf(0) }
    var selectedBuildingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var preselectedRoomBuildingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedBuilding = remember(buildings, selectedBuildingId) {
        selectedBuildingId?.let { id -> buildings.firstOrNull { it.id == id } }
    }
    var defaultQuietMode by remember { mutableStateOf(onboardingStore.defaultQuietMode) }
    var manualOverrideEnabled by remember { mutableStateOf(onboardingStore.manualOverrideEnabled) }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }

    fun refreshPermissions() {
        permissionSnapshot = PermissionManager.snapshot(context, onboardingStore)
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun selectQuietMode(mode: QuietMode) {
        defaultQuietMode = mode
        onboardingStore.defaultQuietMode = mode
        showMessage("Default mode set to ${mode.displayName}")
    }

    fun cycleQuietMode() {
        val all = QuietMode.entries
        val next = all[(all.indexOf(defaultQuietMode) + 1) % all.size]
        selectQuietMode(next)
    }

    // Re-check permissions whenever the user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(
                        bottom = if (onboardingDone && !showPermissionsOverlay && !showMarkLocationOverlay && !showMarkRoomOverlay && !showWalkToMapOverlay && selectedBuilding == null) 96.dp else 12.dp
                    )
            ) { data ->
                val p = com.example.shutup.ui.theme.LocalShutUpPalette.current
                Snackbar(
                    snackbarData = data,
                    containerColor = if (p.isDark) p.accent else InkPrimary,
                    contentColor = if (p.isDark) p.onAccent else PureWhite,
                    actionColor = if (p.isDark) p.onAccent else BrandOrange,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    ) { _ ->
        when {
            !onboardingDone -> {
                OnboardingFlowScreen(
                    permissions = permissionSnapshot,
                    startOnPermissions = false,
                    onRefreshPermissions = ::refreshPermissions,
                    onAutoStartReviewed = {
                        onboardingStore.autoStartReviewed = true
                        refreshPermissions()
                    },
                    onShowMessage = ::showMessage,
                    onComplete = {
                        onboardingStore.onboardingCompleted = true
                        onboardingDone = true
                        if (!onboardingStore.tutorialCompleted) {
                            showTutorialOverlay = true
                        }
                        refreshPermissions()
                    }
                )
            }

            showPermissionsOverlay -> {
                OnboardingFlowScreen(
                    permissions = permissionSnapshot,
                    startOnPermissions = true,
                    onRefreshPermissions = ::refreshPermissions,
                    onAutoStartReviewed = {
                        onboardingStore.autoStartReviewed = true
                        refreshPermissions()
                    },
                    onShowMessage = ::showMessage,
                    onComplete = {
                        showPermissionsOverlay = false
                        refreshPermissions()
                    }
                )
            }

            showMarkLocationOverlay -> {
                MarkLocationScreen(
                    defaultQuietMode = defaultQuietMode,
                    isCurrentLocationMode = markLocationAsCurrent,
                    onBack = {
                        showMarkLocationOverlay = false
                        markLocationAsCurrent = false
                    },
                    onSave = { zone ->
                        val saved = app.repository.insertBuilding(zone)
                        app.geofenceManager.syncAllEnabledBuildings { synced ->
                            val status = if (synced) "Active." else "Saved (grant Background Location to activate)."
                            showMessage("Saved \"${saved.name}\". $status")
                        }
                        showMarkLocationOverlay = false
                        markLocationAsCurrent = false
                    },
                    onShowMessage = ::showMessage
                )
            }

            showMarkRoomOverlay -> {
                MarkRoomScreen(
                    buildings = buildings,
                    initialBuildingId = preselectedRoomBuildingId,
                    defaultQuietMode = defaultQuietMode,
                    indoorRoomMonitor = app.indoorRoomMonitor,
                    cornerFingerprint = cornerFingerprint,
                    cornerCount = cornerCount,
                    onOpenCornerMapper = {
                        showMarkRoomOverlay = false
                        showWalkToMapOverlay = true
                    },
                    onBack = {
                        showMarkRoomOverlay = false
                        preselectedRoomBuildingId = null
                        cornerFingerprint = null
                        cornerCount = 0
                    },
                    onNeedBuilding = {
                        showMarkRoomOverlay = false
                        preselectedRoomBuildingId = null
                        cornerFingerprint = null
                        cornerCount = 0
                        markLocationAsCurrent = false
                        showMarkLocationOverlay = true
                    },
                    onRoomSaved = { buildingId, floor, name, mode, fp ->
                        app.roomRepository.saveRoomWithFingerprint(
                            buildingId = buildingId,
                            floorNumber = floor,
                            name = name,
                            quietMode = mode,
                            pressureHpa = fp.pressureHpa,
                            meanRssiByBssid = fp.meanRssiByBssid,
                            sampleCount = fp.sampleCount
                        )
                        buildings.firstOrNull { it.id == buildingId }?.let { b ->
                            app.indoorRoomMonitor.startForBuilding(b)
                        }
                        showMarkRoomOverlay = false
                        val returnToBuilding = preselectedRoomBuildingId != null
                        preselectedRoomBuildingId = null
                        cornerFingerprint = null
                        cornerCount = 0
                        if (!returnToBuilding) {
                            selectedBuildingId = buildingId
                        }
                        showMessage("Saved room \"$name\".")
                    }
                )
            }

            showWalkToMapOverlay -> {
                WalkToMapScreen(
                    indoorRoomMonitor = app.indoorRoomMonitor,
                    onBack = {
                        showWalkToMapOverlay = false
                        showMarkRoomOverlay = true
                    },
                    onFinishWithCorners = { mergedFp, count ->
                        cornerFingerprint = mergedFp
                        cornerCount = count
                        showWalkToMapOverlay = false
                        showMarkRoomOverlay = true
                        showMessage("Added $count room corners for better accuracy.")
                    }
                )
            }

            selectedBuilding != null -> {
                val buildingRooms = remember(rooms, selectedBuilding.id) {
                    rooms.filter { it.buildingId == selectedBuilding.id }
                }
                BuildingDetailScreen(
                    building = selectedBuilding,
                    rooms = buildingRooms,
                    indoorRoomMonitor = app.indoorRoomMonitor,
                    onBack = { selectedBuildingId = null },
                    onChangeBuildingMode = { mode ->
                        app.repository.updateBuildingQuietMode(selectedBuilding.id, mode)
                        val updated = selectedBuilding.copy(quietMode = mode)
                        app.indoorRoomMonitor.updateBuildingMetadata(updated)
                        app.geofenceManager.syncAllEnabledBuildings()
                        showMessage("${selectedBuilding.name} default set to ${mode.displayName}.")
                    },
                    onAddRoomHere = {
                        preselectedRoomBuildingId = selectedBuilding.id
                        showMarkRoomOverlay = true
                    },
                    onWalkToMapHere = {
                        preselectedRoomBuildingId = selectedBuilding.id
                        showWalkToMapOverlay = true
                    },
                    onToggleRoom = { roomId, enabled ->
                        app.roomRepository.setRoomEnabled(roomId, enabled)
                        if (!enabled) {
                            app.indoorRoomMonitor.clearRoomIfConfirmed(roomId)
                            app.zoneCoordinator.onRoomExited(roomId, fallbackBuilding = selectedBuilding)
                        }
                    },
                    onDeleteRoom = { roomId ->
                        app.indoorRoomMonitor.clearRoomIfConfirmed(roomId)
                        app.zoneCoordinator.onRoomExited(roomId, fallbackBuilding = selectedBuilding)
                        app.roomRepository.deleteRoom(roomId)
                        showMessage("Room removed.")
                    },
                    onUpdateRoom = { roomId, name, floor, mode ->
                        app.roomRepository.updateRoomDetails(roomId, name, floor, mode)
                        showMessage("Updated room \"$name\" (${mode.displayName}).")
                    },
                    onReplaceFingerprint = { roomId, fp ->
                        app.roomRepository.replaceRoomFingerprint(
                            roomId = roomId,
                            meanRssiByBssid = fp.meanRssiByBssid,
                            pressureHpa = fp.pressureHpa,
                            sampleCount = fp.sampleCount
                        )
                        showMessage("Fingerprint refreshed (${fp.meanRssiByBssid.size} APs).")
                    }
                )
            }

            else -> {
                WarmGradientCanvas {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    ) {
                        when (currentTab) {
                            AppTab.HOME -> HomeScreen(
                                permissions = permissionSnapshot,
                                defaultQuietMode = defaultQuietMode,
                                buildings = buildings,
                                activeZoneName = indoorStatus.confirmedRoomName ?: engineState.activeZoneName,
                                isHoldingSignalDrop = indoorStatus.holdingDueToSignalDrop || engineState.holdingDueToSignalDrop,
                                onSelectQuietMode = ::selectQuietMode,
                                onOpenPermissions = { showPermissionsOverlay = true },
                                onMarkCurrentRoom = { showMarkRoomOverlay = true },
                                onMarkOtherLocation = { showMarkLocationOverlay = true },
                                onViewLocations = { currentTab = AppTab.ROOMS },
                                onToggleBuilding = { id, enabled ->
                                    app.repository.setBuildingEnabled(id, enabled)
                                    if (!enabled) {
                                        val activeRoomId = app.indoorRoomMonitor.stopIfMonitoringBuilding(id)
                                        app.zoneCoordinator.onBuildingExited(
                                            buildingId = id,
                                            exitedRoomId = activeRoomId
                                        )
                                    }
                                    app.geofenceManager.syncAllEnabledBuildings()
                                },
                                onDeleteBuilding = { id ->
                                    val activeRoomId = app.indoorRoomMonitor.stopIfMonitoringBuilding(id)
                                        ?: rooms.firstOrNull { it.buildingId == id && "room_${it.id}" == engineState.activeZoneKey }?.id
                                    app.zoneCoordinator.onBuildingExited(
                                        buildingId = id,
                                        exitedRoomId = activeRoomId
                                    )
                                    app.geofenceManager.removeBuilding(id)
                                    app.repository.deleteBuilding(id)
                                    app.roomRepository.refreshAll()
                                    if (selectedBuildingId == id) selectedBuildingId = null
                                    showMessage("Location removed.")
                                },
                                onOpenBuilding = { id -> selectedBuildingId = id }
                            )

                            AppTab.ROOMS -> RoomsScreen(
                                buildings = buildings,
                                rooms = rooms,
                                transitions = transitions,
                                events = events,
                                indoorStatus = indoorStatus,
                                onAddRoomClick = { showMarkRoomOverlay = true },
                                onAddBuildingClick = { showMarkLocationOverlay = true },
                                onWalkToMapClick = { showWalkToMapOverlay = true },
                                onToggleRoom = { roomId, enabled ->
                                    val parent = rooms.firstOrNull { it.id == roomId }?.buildingId?.let { bId ->
                                        buildings.firstOrNull { it.id == bId }
                                    }
                                    app.roomRepository.setRoomEnabled(roomId, enabled)
                                    if (!enabled) {
                                        app.indoorRoomMonitor.clearRoomIfConfirmed(roomId)
                                        app.zoneCoordinator.onRoomExited(roomId, fallbackBuilding = parent)
                                    }
                                },
                                onDeleteRoom = { roomId ->
                                    val parent = rooms.firstOrNull { it.id == roomId }?.buildingId?.let { bId ->
                                        buildings.firstOrNull { it.id == bId }
                                    }
                                    app.indoorRoomMonitor.clearRoomIfConfirmed(roomId)
                                    app.zoneCoordinator.onRoomExited(roomId, fallbackBuilding = parent)
                                    app.roomRepository.deleteRoom(roomId)
                                    showMessage("Room removed.")
                                },
                                onCheckRoomNow = {
                                    if (indoorStatus.isMonitoring) {
                                        app.indoorRoomMonitor.triggerManualCheck()
                                        showMessage("Checking nearby Wi-Fi APs...")
                                    } else {
                                        val targetBuilding = rooms.firstOrNull()?.buildingId?.let { bId ->
                                            buildings.firstOrNull { it.id == bId && it.enabled }
                                        } ?: buildings.firstOrNull { it.enabled }
                                        if (targetBuilding != null) {
                                            app.indoorRoomMonitor.startForBuilding(targetBuilding)
                                            showMessage("Started Wi-Fi check for \"${targetBuilding.name}\".")
                                        } else {
                                            showMessage("Save and enable a building first.")
                                        }
                                    }
                                }
                            )

                            AppTab.INSIGHTS -> LiveInsightsScreen(
                                events = events,
                                indoorStatus = indoorStatus
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                permissions = permissionSnapshot,
                                defaultQuietMode = defaultQuietMode,
                                manualOverrideEnabled = manualOverrideEnabled,
                                darkModeEnabled = darkModeEnabled,
                                onCycleQuietMode = ::cycleQuietMode,
                                onToggleManualOverride = { enabled ->
                                    manualOverrideEnabled = enabled
                                    onboardingStore.manualOverrideEnabled = enabled
                                    showMessage(
                                        if (enabled) "Manual override enabled."
                                        else "Manual override disabled."
                                    )
                                },
                                onToggleDarkMode = onToggleDarkMode,
                                onOpenPermissions = { showPermissionsOverlay = true },
                                onOpenAutoStart = {
                                    OemBatteryHelper.openAutoStartSettings(context)
                                    onboardingStore.autoStartReviewed = true
                                    refreshPermissions()
                                },
                                onOpenBatterySettings = {
                                    if (!PermissionManager.requestIgnoreBatteryOptimizations(context)) {
                                        showMessage("Open Settings -> Battery -> ShutUp -> Unrestricted.")
                                    }
                                },
                                onOpenDeveloperSettings = {
                                    if (!PermissionManager.openDeveloperSettings(context)) {
                                        showMessage("Enable Developer Options to toggle Wi-Fi scan throttling.")
                                    }
                                },
                                onReplayTutorial = {
                                    currentTab = AppTab.HOME
                                    showTutorialOverlay = true
                                },
                                onShowMessage = ::showMessage
                            )
                        }

                        ShutUpBottomBar(
                            currentTab = currentTab,
                            onSelectTab = { currentTab = it },
                            onAddClick = { showAddSheet = true },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )

                        if (showTutorialOverlay) {
                            QuickTutorialOverlay(
                                onFinish = {
                                    onboardingStore.tutorialCompleted = true
                                    showTutorialOverlay = false
                                },
                                onSkip = {
                                    onboardingStore.tutorialCompleted = true
                                    showTutorialOverlay = false
                                }
                            )
                        }
                    }
                }

                if (showAddSheet) {
                    QuickAddLocationSheet(
                        onDismiss = { showAddSheet = false },
                        onMarkCurrentLocation = {
                            markLocationAsCurrent = true
                            showMarkLocationOverlay = true
                        },
                        onMarkCurrentRoom = {
                            cornerFingerprint = null
                            cornerCount = 0
                            showMarkRoomOverlay = true
                        },
                        onMarkOtherLocation = {
                            markLocationAsCurrent = false
                            showMarkLocationOverlay = true
                        }
                    )
                }
            }
        }
    }
}
