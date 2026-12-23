package com.example.shutup.ui.settings

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.wifi.WifiManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.platform.OemBatteryHelper
import com.example.shutup.platform.PermissionManager
import com.example.shutup.platform.PermissionStateSnapshot
import com.example.shutup.platform.QuietMode
import com.example.shutup.ui.components.SettingsRowItem
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.theme.BadgeBlue
import com.example.shutup.ui.theme.BadgeCoral
import com.example.shutup.ui.theme.BadgeGreen
import com.example.shutup.ui.theme.BadgeViolet
import com.example.shutup.ui.theme.BrandAmber
import com.example.shutup.ui.theme.BrandAmberDeep
import com.example.shutup.ui.theme.BrandAmberSoft
import com.example.shutup.ui.theme.BrandOrange
import com.example.shutup.ui.theme.BrandOrangeSoft
import com.example.shutup.ui.theme.BrandTeal
import com.example.shutup.ui.theme.BrandTealDeep
import com.example.shutup.ui.theme.BrandTealSoft
import com.example.shutup.ui.theme.PureWhite

@Composable
fun SettingsScreen(
    permissions: PermissionStateSnapshot,
    defaultQuietMode: QuietMode,
    manualOverrideEnabled: Boolean = true,
    darkModeEnabled: Boolean = false,
    onCycleQuietMode: () -> Unit,
    onToggleManualOverride: (Boolean) -> Unit = {},
    onToggleDarkMode: (Boolean) -> Unit = {},
    onOpenPermissions: () -> Unit,
    onOpenAutoStart: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenDeveloperSettings: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val capabilities = remember { PermissionManager.detectCapabilities(context) }
    val oemFamily = remember { OemBatteryHelper.currentOemFamily() }

    var showThrottleDialog by remember { mutableStateOf(false) }
    var throttleEnabled by remember { mutableStateOf<Boolean?>(null) }
    var showSensorDialog by remember { mutableStateOf(false) }
    var sensorReport by remember { mutableStateOf<List<SensorCheckItem>>(emptyList()) }

    fun runThrottleCheck() {
        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
        throttleEnabled = runCatching { wm?.isScanThrottleEnabled }.getOrNull()
        showThrottleDialog = true
    }

    fun runSensorCheck() {
        sensorReport = buildDeviceSensorReport(context, capabilities.hasWifiRtt)
        showSensorDialog = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
        )

        // Permissions & Battery
        SectionTitle("Permissions & Battery")
        ShutUpCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            SettingsRowItem(
                title = "Permission Checklist",
                subtitle = "${permissions.requiredGrantedCount}/${permissions.requiredTotalCount} required granted",
                iconRes = R.drawable.ic_shield,
                badgeColor = if (permissions.allRequiredGranted) BrandTeal else BrandOrange,
                trailing = {
                    StatusPill(
                        text = if (permissions.allRequiredGranted) "Ready" else "Fix",
                        containerColor = if (permissions.allRequiredGranted) BrandTealSoft else BrandOrangeSoft,
                        contentColor = if (permissions.allRequiredGranted) BrandTealDeep else BrandOrange
                    )
                },
                onClick = onOpenPermissions
            )
            HairlineDivider()
            SettingsRowItem(
                title = "Background AutoStart",
                subtitle = "Detected: ${oemFamily.displayLabel}",
                iconRes = R.drawable.ic_bolt,
                badgeColor = BrandOrange,
                onClick = onOpenAutoStart
            )
            HairlineDivider()
            SettingsRowItem(
                title = "Battery Optimization",
                subtitle = if (permissions.batteryUnrestricted) "Unrestricted (Recommended)" else "Restricted — tap to allow",
                iconRes = R.drawable.ic_battery,
                badgeColor = BadgeCoral,
                trailing = {
                    StatusPill(
                        text = if (permissions.batteryUnrestricted) "OK" else "Set",
                        containerColor = if (permissions.batteryUnrestricted) BrandTealSoft else BrandAmberSoft,
                        contentColor = if (permissions.batteryUnrestricted) BrandTealDeep else BrandAmberDeep
                    )
                },
                onClick = onOpenBatterySettings
            )
        }

        // Automation Rules
        SectionTitle("Automation")
        ShutUpCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            SettingsRowItem(
                title = "Default Sound Mode",
                subtitle = "Used outside saved locations • Tap to switch",
                iconRes = when (defaultQuietMode) {
                    QuietMode.VIBRATE -> R.drawable.ic_sound_vibrate
                    QuietMode.SILENT -> R.drawable.ic_sound_silent
                    QuietMode.DND -> R.drawable.ic_sound_dnd
                    QuietMode.RING -> R.drawable.ic_sound_ring
                },
                badgeColor = BrandAmber,
                trailing = {
                    StatusPill(
                        text = defaultQuietMode.displayName,
                        containerColor = BrandOrangeSoft,
                        contentColor = BrandOrange
                    )
                },
                onClick = onCycleQuietMode
            )
            HairlineDivider()
            SettingsRowItem(
                title = "Manual Override",
                subtitle = if (manualOverrideEnabled) {
                    "Changing sound manually pauses that room until you leave"
                } else {
                    "Disabled — ShutUp enforces room modes automatically"
                },
                iconRes = R.drawable.ic_shield,
                badgeColor = BadgeBlue,
                trailing = {
                    Switch(
                        checked = manualOverrideEnabled,
                        onCheckedChange = onToggleManualOverride,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = BrandOrange,
                            uncheckedThumbColor = PureWhite,
                            uncheckedTrackColor = MaterialTheme.colorScheme.outline
                        )
                    )
                },
                onClick = { onToggleManualOverride(!manualOverrideEnabled) }
            )
            HairlineDivider()
            SettingsRowItem(
                title = "Signal-Drop Protection",
                subtitle = "Holds current room mode if Wi-Fi briefly drops",
                iconRes = R.drawable.ic_wifi,
                badgeColor = BrandTeal,
                trailing = {
                    StatusPill(
                        text = "On",
                        containerColor = BrandTealSoft,
                        contentColor = BrandTealDeep
                    )
                },
                onClick = {
                    onShowMessage("If a router restarts, ShutUp holds your current mode until you move to a confirmed room.")
                }
            )
        }

        // Device Diagnostics
        SectionTitle("Device Checks")
        ShutUpCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            SettingsRowItem(
                title = "Wi-Fi Scan Throttling",
                subtitle = "Tap to check if Android is limiting room Wi-Fi scans",
                iconRes = R.drawable.ic_wifi,
                badgeColor = BadgeViolet,
                trailing = {
                    StatusPill(
                        text = "Check",
                        containerColor = BrandOrangeSoft,
                        contentColor = BrandOrange
                    )
                },
                onClick = { runThrottleCheck() }
            )
            HairlineDivider()
            SettingsRowItem(
                title = "Device Sensor Check",
                subtitle = "Tap to test motion, step, compass, barometer & Wi-Fi RTT",
                iconRes = R.drawable.ic_motion,
                badgeColor = BadgeGreen,
                trailing = {
                    StatusPill(
                        text = "Check",
                        containerColor = BrandTealSoft,
                        contentColor = BrandTealDeep
                    )
                },
                onClick = { runSensorCheck() }
            )
        }

        // Appearance & Privacy
        SectionTitle("Appearance & Privacy")
        ShutUpCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            SettingsRowItem(
                title = "Dark Mode",
                subtitle = if (darkModeEnabled) "Dark theme enabled" else "Light theme enabled",
                iconRes = R.drawable.ic_palette,
                badgeColor = BrandOrange,
                trailing = {
                    Switch(
                        checked = darkModeEnabled,
                        onCheckedChange = onToggleDarkMode,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = BrandOrange,
                            uncheckedThumbColor = PureWhite,
                            uncheckedTrackColor = MaterialTheme.colorScheme.outline
                        )
                    )
                },
                onClick = { onToggleDarkMode(!darkModeEnabled) }
            )
            HairlineDivider()
            SettingsRowItem(
                title = "Local-Only Privacy",
                subtitle = "All locations and Wi-Fi room signatures stay on this phone.",
                iconRes = R.drawable.ic_lock,
                badgeColor = BrandTeal,
                trailing = {
                    StatusPill(
                        text = "Local",
                        containerColor = BrandTealSoft,
                        contentColor = BrandTealDeep
                    )
                },
                onClick = null
            )
        }
        Spacer(Modifier.height(4.dp))
    }

    if (showThrottleDialog) {
        AlertDialog(
            onDismissRequest = { showThrottleDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Wi-Fi Scan Throttling",
                    style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val statusText = when (throttleEnabled) {
                        true -> "Throttling is ON"
                        false -> "Throttling is OFF (Fast Mode)"
                        null -> "Unable to read status"
                    }
                    StatusPill(
                        text = statusText,
                        containerColor = if (throttleEnabled == false) BrandTealSoft else BrandAmberSoft,
                        contentColor = if (throttleEnabled == false) BrandTealDeep else BrandAmberDeep
                    )
                    Text(
                        text = when (throttleEnabled) {
                            true -> "Android limits Wi-Fi scans to ~4 per 2 minutes, which can delay switching between nearby rooms. For faster detection, turn off \"Wi-Fi scan throttling\" in Developer Options."
                            false -> "Your phone allows fast Wi-Fi scans. Switching between rooms 5–10 steps apart will respond much more quickly."
                            null -> "Open Developer Options to verify whether \"Wi-Fi scan throttling\" is enabled on your phone."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showThrottleDialog = false }) {
                    Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showThrottleDialog = false
                        onOpenDeveloperSettings()
                    }
                ) {
                    Text("Developer Options", color = BrandOrange, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showSensorDialog) {
        AlertDialog(
            onDismissRequest = { showSensorDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Device Sensors",
                    style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sensorReport.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                                Text(
                                    text = item.note,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                            StatusPill(
                                text = if (item.supported) "Yes" else "No",
                                containerColor = if (item.supported) BrandTealSoft else BrandAmberSoft,
                                contentColor = if (item.supported) BrandTealDeep else BrandAmberDeep
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSensorDialog = false }) {
                    Text("Done", color = BrandOrange, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

private data class SensorCheckItem(
    val name: String,
    val note: String,
    val supported: Boolean
)

private fun buildDeviceSensorReport(context: Context, hasWifiRtt: Boolean): List<SensorCheckItem> {
    val sm = context.getSystemService(SensorManager::class.java)
    val hasStep = sm?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
    val hasSigMotion = sm?.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION) != null
    val hasRotation = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
    val hasBarometer = sm?.getDefaultSensor(Sensor.TYPE_PRESSURE) != null
    val hasWifi = context.applicationContext.getSystemService(WifiManager::class.java) != null

    return listOf(
        SensorCheckItem("Wi-Fi Scanner", "Core feature for identifying rooms", hasWifi),
        SensorCheckItem("Step Detector", "Detects short 4–10 step walks between rooms", hasStep),
        SensorCheckItem("Significant Motion", "Low-power backup motion trigger", hasSigMotion),
        SensorCheckItem("Compass / Orientation", "Improves corner-marking room outlines", hasRotation),
        SensorCheckItem("Barometer", "Helps separate different floors", hasBarometer),
        SensorCheckItem("Wi-Fi RTT", "Fine indoor distance (when router supports it)", hasWifiRtt)
    )
}

@Composable
private fun SectionTitle(text: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(start = 4.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        )
    }
}

@Composable
private fun HairlineDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 64.dp, end = 14.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}
