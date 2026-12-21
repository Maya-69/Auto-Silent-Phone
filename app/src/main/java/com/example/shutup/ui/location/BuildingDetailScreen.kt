package com.example.shutup.ui.location

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.domain.model.BuildingZone
import com.example.shutup.domain.model.RoomZone
import com.example.shutup.domain.model.ZoneValidators
import com.example.shutup.engine.indoor.CapturedFingerprintResult
import com.example.shutup.engine.indoor.IndoorRoomMonitor
import com.example.shutup.platform.QuietMode
import com.example.shutup.ui.components.PastelIconBadge
import com.example.shutup.ui.components.PrimaryOrangeButton
import com.example.shutup.ui.components.SecondaryWhiteButton
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.components.WarmGradientCanvas
import com.example.shutup.ui.theme.BadgeBlue
import com.example.shutup.ui.theme.BadgeBlueSoft
import com.example.shutup.ui.theme.BadgeViolet
import com.example.shutup.ui.theme.BadgeVioletSoft
import com.example.shutup.ui.theme.BrandAmberDeep
import com.example.shutup.ui.theme.BrandAmberSoft
import com.example.shutup.ui.theme.BrandOrange
import com.example.shutup.ui.theme.BrandOrangeSoft
import com.example.shutup.ui.theme.BrandTeal
import com.example.shutup.ui.theme.BrandTealDeep
import com.example.shutup.ui.theme.BrandTealSoft
import com.example.shutup.ui.theme.CardBorder
import com.example.shutup.ui.theme.InkMuted
import com.example.shutup.ui.theme.InkPrimary
import com.example.shutup.ui.theme.InkSecondary
import com.example.shutup.ui.theme.PureWhite
import com.example.shutup.ui.theme.SoftSurface
import kotlinx.coroutines.launch

/**
 * Detail view for a saved building/location opened from Home -> My Locations.
 * Shows all rooms inside it with inline editing (name, floor, mode, Wi-Fi re-scan), toggle & delete.
 */
@Composable
fun BuildingDetailScreen(
    building: BuildingZone,
    rooms: List<RoomZone>,
    indoorRoomMonitor: IndoorRoomMonitor,
    onBack: () -> Unit,
    onChangeBuildingMode: (QuietMode) -> Unit,
    onAddRoomHere: () -> Unit,
    onWalkToMapHere: () -> Unit,
    onToggleRoom: (Long, Boolean) -> Unit,
    onDeleteRoom: (Long) -> Unit,
    onUpdateRoom: (roomId: Long, name: String, floorNumber: Int, mode: QuietMode) -> Unit,
    onReplaceFingerprint: (roomId: Long, result: CapturedFingerprintResult) -> Unit
) {
    var editingRoom by remember { mutableStateOf<RoomZone?>(null) }

    WarmGradientCanvas {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PureWhite)
                        .border(1.dp, CardBorder, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = "Back",
                        tint = InkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = building.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${building.radiusMeters.toInt()}m radius • ${rooms.size} room${if (rooms.size == 1) "" else "s"}" +
                            (building.anchorWifiSsid?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    text = if (building.enabled) "Active" else "Off",
                    containerColor = if (building.enabled) BrandTealSoft else SoftSurface,
                    contentColor = if (building.enabled) BrandTealDeep else InkSecondary
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Building default mode card (Vibrate / Silent / DND / Ring)
                ShutUpCard(contentPadding = PaddingValues(16.dp)) {
                    Text("Building Default Mode", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Used when no specific room fingerprint matches inside this building.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                    )
                    Spacer(Modifier.height(10.dp))
                    ModePickerRow(
                        selectedMode = building.quietMode,
                        onSelect = onChangeBuildingMode
                    )
                }

                // Rooms header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Rooms Inside", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Tap a room to edit",
                        style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary)
                    )
                }

                if (rooms.isEmpty()) {
                    ShutUpCard(
                        contentPadding = PaddingValues(18.dp),
                        onClick = onAddRoomHere
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PastelIconBadge(
                                iconRes = R.drawable.ic_room,
                                containerColor = BrandAmberSoft,
                                iconTint = BrandAmberDeep,
                                size = 44.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("No rooms mapped here yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap \"Add Room Here\" to scan Wi-Fi inside a classroom, library, or office.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                                )
                            }
                        }
                    }
                } else {
                    rooms.forEach { room ->
                        val (badgeBg, badgeTint, iconRes) = roomModeVisuals(room.quietMode)
                        ShutUpCard(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            onClick = { editingRoom = room }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PastelIconBadge(
                                    iconRes = iconRes,
                                    containerColor = badgeBg,
                                    iconTint = badgeTint,
                                    size = 42.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = room.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Floor ${room.floorNumber} • ${room.quietMode.displayName} • ${room.sampleCount} scan${if (room.sampleCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                                    )
                                }
                                StatusPill(
                                    text = "Edit",
                                    containerColor = BrandOrangeSoft,
                                    contentColor = BrandOrange,
                                    modifier = Modifier.clickable { editingRoom = room }
                                )
                                Spacer(Modifier.width(6.dp))
                                Switch(
                                    checked = room.enabled,
                                    onCheckedChange = { onToggleRoom(room.id, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = PureWhite,
                                        checkedTrackColor = BrandOrange,
                                        uncheckedThumbColor = PureWhite,
                                        uncheckedTrackColor = CardBorder
                                    )
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    painter = painterResource(R.drawable.ic_trash),
                                    contentDescription = "Delete ${room.name}",
                                    tint = InkMuted,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { onDeleteRoom(room.id) }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            Column(
                modifier = Modifier.padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrimaryOrangeButton(
                    text = "Add Room Here",
                    onClick = onAddRoomHere
                )
                SecondaryWhiteButton(
                    text = "Walk-to-Map Room Outline",
                    onClick = onWalkToMapHere
                )
            }
        }
    }

    editingRoom?.let { room ->
        EditRoomDialog(
            room = room,
            indoorRoomMonitor = indoorRoomMonitor,
            onDismiss = { editingRoom = null },
            onSave = { name, floor, mode, newFingerprint ->
                onUpdateRoom(room.id, name, floor, mode)
                if (newFingerprint != null && newFingerprint.meanRssiByBssid.isNotEmpty()) {
                    onReplaceFingerprint(room.id, newFingerprint)
                }
                editingRoom = null
            }
        )
    }
}

@Composable
private fun EditRoomDialog(
    room: RoomZone,
    indoorRoomMonitor: IndoorRoomMonitor,
    onDismiss: () -> Unit,
    onSave: (name: String, floor: Int, mode: QuietMode, newFingerprint: CapturedFingerprintResult?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember(room.id) { mutableStateOf(room.name) }
    var floorText by remember(room.id) { mutableStateOf(room.floorNumber.toString()) }
    var mode by remember(room.id) { mutableStateOf(room.quietMode) }
    var isScanning by remember { mutableStateOf(false) }
    var scanStep by remember { mutableIntStateOf(0) }
    var rescanned by remember { mutableStateOf<CapturedFingerprintResult?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isScanning) onDismiss() },
        containerColor = PureWhite,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("Edit Room", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorText = null
                        },
                        label = { Text("Room Name") },
                        singleLine = true,
                        modifier = Modifier.weight(2f),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrandOrange,
                            unfocusedBorderColor = CardBorder,
                            focusedLabelColor = BrandOrange,
                            cursorColor = BrandOrange
                        )
                    )
                    OutlinedTextField(
                        value = floorText,
                        onValueChange = { floorText = it.filter { ch -> ch.isDigit() || ch == '-' }.take(3) },
                        label = { Text("Floor") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.9f),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrandOrange,
                            unfocusedBorderColor = CardBorder,
                            focusedLabelColor = BrandOrange,
                            cursorColor = BrandOrange
                        )
                    )
                }

                Text("Sound Mode", style = MaterialTheme.typography.labelLarge)
                ModePickerRow(selectedMode = mode, onSelect = { mode = it })

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SoftSurface)
                        .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = !isScanning) {
                            isScanning = true
                            scanStep = 0
                            errorText = null
                            scope.launch {
                                val result = indoorRoomMonitor.captureRoomFingerprint(
                                    sampleCount = 3,
                                    intervalMillis = 1500L
                                ) { step, _, _ -> scanStep = step }
                                isScanning = false
                                if (result.meanRssiByBssid.isNotEmpty()) {
                                    rescanned = result
                                } else {
                                    errorText = "No Wi-Fi APs found during re-scan."
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            color = BrandOrange,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_wifi),
                            contentDescription = null,
                            tint = if (rescanned != null) BrandTeal else BrandOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = when {
                            isScanning -> "Re-scanning Wi-Fi ($scanStep/3)..."
                            rescanned != null -> "New scan ready (${rescanned!!.meanRssiByBssid.size} APs)"
                            else -> "Tap to re-scan Wi-Fi fingerprint"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            color = if (rescanned != null) BrandTealDeep else InkPrimary
                        )
                    )
                }

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color(0xFFD93025),
                            fontSize = 12.sp
                        )
                    )
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isScanning, onClick = onDismiss) {
                Text("Cancel", color = InkSecondary)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isScanning,
                onClick = {
                    val cleanName = ZoneValidators.sanitizeName(name)
                    if (cleanName.isEmpty()) {
                        errorText = "Room name cannot be blank."
                    } else {
                        onSave(cleanName, floorText.toIntOrNull() ?: 0, mode, rescanned)
                    }
                }
            ) {
                Text("Save", color = BrandOrange, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun ModePickerRow(
    selectedMode: QuietMode,
    onSelect: (QuietMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        QuietMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) BrandOrangeSoft else SoftSurface)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) BrandOrange else CardBorder,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect(mode) }
                    .padding(vertical = 9.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mode.displayName,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        color = if (selected) BrandOrange else InkPrimary
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

private fun roomModeVisuals(mode: QuietMode): Triple<Color, Color, Int> = when (mode) {
    QuietMode.VIBRATE -> Triple(BrandOrangeSoft, BrandOrange, R.drawable.ic_sound_vibrate)
    QuietMode.SILENT -> Triple(BrandTealSoft, BrandTealDeep, R.drawable.ic_sound_silent)
    QuietMode.DND -> Triple(BadgeVioletSoft, BadgeViolet, R.drawable.ic_sound_dnd)
    QuietMode.RING -> Triple(BadgeBlueSoft, BadgeBlue, R.drawable.ic_sound_ring)
}
