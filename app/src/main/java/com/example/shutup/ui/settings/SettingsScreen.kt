package com.example.shutup.ui.settings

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.shutup.ui.theme.DividerHairline
import com.example.shutup.ui.theme.InkSecondary

@Composable
fun SettingsScreen(
    permissions: PermissionStateSnapshot,
    defaultQuietMode: QuietMode,
    onCycleQuietMode: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAutoStart: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenDeveloperSettings: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val capabilities = remember { PermissionManager.detectCapabilities(context) }
    val oemFamily = remember { OemBatteryHelper.currentOemFamily() }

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
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 26.sp)
        )

        // Group 1: Permissions & Battery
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
                title = "OEM AutoStart",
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

        // Group 2: Automation Rules
        SectionTitle("Automation")
        ShutUpCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            SettingsRowItem(
                title = "Default Quiet Mode",
                subtitle = "${defaultQuietMode.displayName} — tap to cycle Vibrate / Silent / DND / Ring",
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
                title = "Manual Override Guard",
                subtitle = "Unmuting inside a room pauses automation until exit",
                iconRes = R.drawable.ic_shield,
                badgeColor = BadgeBlue,
                trailing = {
                    StatusPill(
                        text = "Always On",
                        containerColor = BrandTealSoft,
                        contentColor = BrandTealDeep
                    )
                },
                onClick = { onShowMessage("Manual override pause-until-exit is enabled by default (Phase 3 engine).") }
            )
            HairlineDivider()
            SettingsRowItem(
                title = "Router-Drop Hold State",
                subtitle = "Holds current room mode until motion + new valid zone",
                iconRes = R.drawable.ic_wifi,
                badgeColor = BrandTeal,
                trailing = {
                    StatusPill(
                        text = "Always On",
                        containerColor = BrandTealSoft,
                        contentColor = BrandTealDeep
                    )
                },
                onClick = { onShowMessage("Hold-state safeguard protects against router restarts (Phase 4 engine).") }
            )
        }

        // Group 3: Accuracy Boost & Device Sensors
        SectionTitle("Accuracy Boost")
        ShutUpCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            SettingsRowItem(
                title = "Wi-Fi Scan Throttling",
                subtitle = "Optional Developer Options tweak for faster room detection",
                iconRes = R.drawable.ic_wifi,
                badgeColor = BadgeViolet,
                onClick = onOpenDeveloperSettings
            )
            HairlineDivider()
            SettingsRowItem(
                title = "Device Sensor Check",
                subtitle = buildSensorSummary(
                    barometer = capabilities.hasBarometer,
                    sigMotion = capabilities.hasSignificantMotion,
                    stepDetector = capabilities.hasStepDetector,
                    wifiRtt = capabilities.hasWifiRtt
                ),
                iconRes = R.drawable.ic_motion,
                badgeColor = BadgeGreen,
                trailing = {},
                onClick = null
            )
        }

        // Group 4: Appearance & Privacy
        SectionTitle("Appearance & Privacy")
        ShutUpCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            SettingsRowItem(
                title = "Appearance",
                subtitle = "Warm Light active • Black theme planned later",
                iconRes = R.drawable.ic_palette,
                badgeColor = BrandOrange,
                trailing = {
                    StatusPill(
                        text = "Light",
                        containerColor = BrandOrangeSoft,
                        contentColor = BrandOrange
                    )
                },
                onClick = { onShowMessage("Black / Dark theme is on the roadmap after v1.") }
            )
            HairlineDivider()
            SettingsRowItem(
                title = "Local-Only Privacy",
                subtitle = "Room Wi-Fi fingerprints & coordinates stay on this phone. No BLE in v1.",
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
}

@Composable
private fun SectionTitle(text: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(start = 4.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                color = InkSecondary,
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
        color = DividerHairline
    )
}

private fun buildSensorSummary(
    barometer: Boolean,
    sigMotion: Boolean,
    stepDetector: Boolean,
    wifiRtt: Boolean
): String {
    fun tag(present: Boolean) = if (present) "Yes" else "No"
    return "Barometer: ${tag(barometer)} • Motion: ${tag(sigMotion)} • Steps: ${tag(stepDetector)} • Wi-Fi RTT: ${tag(wifiRtt)}"
}
