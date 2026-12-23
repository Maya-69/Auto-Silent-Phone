package com.example.shutup.ui.capture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.domain.model.BuildingZone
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
import com.example.shutup.ui.components.WarmProgressTrack
import com.example.shutup.ui.theme.BrandAmberDeep
import com.example.shutup.ui.theme.BrandAmberSoft
import com.example.shutup.ui.theme.BrandOrange
import com.example.shutup.ui.theme.BrandOrangeSoft
import com.example.shutup.ui.theme.BrandTeal
import com.example.shutup.ui.theme.BrandTealDeep
import com.example.shutup.ui.theme.BrandTealSoft
import com.example.shutup.ui.theme.CardBorder
import com.example.shutup.ui.theme.InkPrimary
import com.example.shutup.ui.theme.InkSecondary
import com.example.shutup.ui.theme.PureWhite
import com.example.shutup.ui.theme.SoftSurface
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Guided 5–8 s Multi-AP Wi-Fi fingerprint capture screen for marking a specific room.
 */
@Composable
fun MarkRoomScreen(
    buildings: List<BuildingZone>,
    initialBuildingId: Long? = null,
    defaultQuietMode: QuietMode,
    indoorRoomMonitor: IndoorRoomMonitor,
    cornerFingerprint: CapturedFingerprintResult? = null,
    cornerCount: Int = 0,
    onOpenCornerMapper: () -> Unit = {},
    onBack: () -> Unit,
    onNeedBuilding: () -> Unit,
    onRoomSaved: (
        buildingId: Long,
        floorNumber: Int,
        name: String,
        quietMode: QuietMode,
        fingerprint: CapturedFingerprintResult
    ) -> Unit
) {
    val scope = rememberCoroutineScope()

    var selectedBuildingId by remember(buildings, initialBuildingId) {
        mutableStateOf(
            initialBuildingId?.takeIf { id -> buildings.any { it.id == id } }
                ?: buildings.firstOrNull()?.id
        )
    }
    var roomName by remember { mutableStateOf("") }
    var floorText by remember { mutableStateOf("0") }
    var quietMode by remember { mutableStateOf(defaultQuietMode) }
    var roughRadiusMeters by remember { mutableFloatStateOf(4f) }

    var isScanning by remember { mutableStateOf(false) }
    var scanStep by remember { mutableIntStateOf(0) }
    var scanTotal by remember { mutableIntStateOf(3) }
    var lastApCount by remember { mutableIntStateOf(0) }
    var captured by remember { mutableStateOf<CapturedFingerprintResult?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val combinedFingerprint = remember(captured, cornerFingerprint) {
        combineRoomCaptures(center = captured, corners = cornerFingerprint)
    }

    fun startScan() {
        isScanning = true
        errorText = null
        captured = null
        scanStep = 0
        scope.launch {
            val result = indoorRoomMonitor.captureRoomFingerprint(
                sampleCount = 3,
                intervalMillis = 1600L
            ) { step, total, apCount ->
                scanStep = step
                scanTotal = total
                lastApCount = apCount
            }
            isScanning = false
            captured = result
            if (result.meanRssiByBssid.isEmpty()) {
                errorText = "No Wi-Fi access points detected. Ensure Wi-Fi and Location are ON, then retry."
            }
        }
    }

    WarmGradientCanvas {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // Header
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
                    Text("Mark Current Room", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Stand near the center for a 5 s Wi-Fi scan",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                    )
                }
                StatusPill(
                    text = "Wi-Fi",
                    containerColor = BrandOrangeSoft,
                    contentColor = BrandOrange
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (buildings.isEmpty()) {
                    ShutUpCard(contentPadding = PaddingValues(18.dp)) {
                        PastelIconBadge(
                            iconRes = R.drawable.ic_building,
                            containerColor = BrandAmberSoft,
                            iconTint = BrandAmberDeep,
                            size = 46.dp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Save a Building First", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Rooms live inside a building geofence so ShutUp only runs Wi-Fi scans when you're actually on campus or in your office.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        PrimaryOrangeButton(
                            text = "Mark Building on Map",
                            onClick = onNeedBuilding
                        )
                    }
                } else {
                    // Building selector chips
                    ShutUpCard(contentPadding = PaddingValues(16.dp)) {
                        Text("Select Building", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            buildings.forEach { building ->
                                val selected = building.id == selectedBuildingId
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) BrandTeal else SoftSurface)
                                        .border(
                                            1.dp,
                                            if (selected) BrandTeal else CardBorder,
                                            RoundedCornerShape(50)
                                        )
                                        .clickable { selectedBuildingId = building.id }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = building.name,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.sp,
                                            color = if (selected) PureWhite else InkPrimary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Multi-AP Wi-Fi fingerprint capture card
                    ShutUpCard(contentPadding = PaddingValues(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(
                                        color = BrandOrange,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(38.dp)
                                    )
                                } else {
                                    PastelIconBadge(
                                        iconRes = R.drawable.ic_wifi,
                                        containerColor = if (captured != null && captured!!.meanRssiByBssid.isNotEmpty()) BrandTealSoft else BrandOrangeSoft,
                                        iconTint = if (captured != null && captured!!.meanRssiByBssid.isNotEmpty()) BrandTeal else BrandOrange,
                                        size = 42.dp
                                    )
                                }
                                Column {
                                    Text(
                                        text = when {
                                            isScanning -> "Scanning Wi-Fi ($scanStep/$scanTotal)..."
                                            captured != null && captured!!.meanRssiByBssid.isNotEmpty() ->
                                                "Captured ${captured!!.meanRssiByBssid.size} APs"
                                            else -> "Ready to Fingerprint"
                                        },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    val subtitle = when {
                                        isScanning -> "$lastApCount access points visible now"
                                        captured != null -> {
                                            val p = captured!!.pressureHpa?.let {
                                                " • ${String.format(Locale.US, "%.1f", it)} hPa"
                                            }.orEmpty()
                                            "${captured!!.sampleCount} scans aggregated$p"
                                        }
                                        else -> "Uses all nearby campus routers — no need to connect."
                                    }
                                    Text(subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp))
                                }
                            }
                        }

                        if (isScanning) {
                            Spacer(Modifier.height(12.dp))
                            WarmProgressTrack(
                                progress = if (scanTotal > 0) scanStep.toFloat() / scanTotal else 0f,
                                fillColor = BrandOrange
                            )
                        }

                        captured?.let { snap ->
                            if (snap.meanRssiByBssid.size == 1) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Tip: Only 1 AP seen. Works best with 3+ visible Wi-Fi routers for room-level accuracy.",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 12.sp,
                                        color = BrandAmberDeep
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        SecondaryWhiteButton(
                            text = if (captured == null) "Start 5-Second Center Scan" else "Re-scan Room Center",
                            onClick = { if (!isScanning) startScan() }
                        )
                    }

                    // Rough room radius (always shown) + Optional corner-marking accuracy boost
                    ShutUpCard(contentPadding = PaddingValues(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Rough Room Size",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                                Text(
                                    "Stand in the center and estimate the radius",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                            StatusPill(
                                text = "~${roughRadiusMeters.toInt()} m",
                                containerColor = BrandTealSoft,
                                contentColor = BrandTealDeep
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Canvas(modifier = Modifier.size(52.dp)) {
                                val frac = (roughRadiusMeters / 15f).coerceIn(0.28f, 1f)
                                val r = (size.minDimension / 2f - 4f) * frac
                                drawCircle(color = BrandTeal.copy(alpha = 0.18f), radius = r)
                                drawCircle(color = BrandTeal, radius = r, style = Stroke(width = 3f))
                                drawCircle(color = BrandOrange, radius = 5f, center = Offset(size.width / 2f, size.height / 2f))
                            }
                            Slider(
                                value = roughRadiusMeters,
                                onValueChange = { roughRadiusMeters = it },
                                valueRange = 2f..15f,
                                steps = 12,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = BrandOrange,
                                    activeTrackColor = BrandOrange,
                                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        SecondaryWhiteButton(
                            text = if (cornerCount >= 3) {
                                "Corners Added ($cornerCount) — Tap to Re-mark"
                            } else {
                                "Optional: Walk Corners for Best Accuracy"
                            },
                            onClick = onOpenCornerMapper
                        )
                        if (cornerCount >= 3 && captured != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Best accuracy: Center scan + $cornerCount corner scans combined (${combinedFingerprint?.meanRssiByBssid?.size ?: 0} routers).",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 12.sp,
                                    color = BrandTealDeep
                                )
                            )
                        } else if (cornerCount >= 3) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "$cornerCount corner scans ready. Add a center scan too for best accuracy.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 12.sp,
                                    color = BrandTealDeep
                                )
                            )
                        }
                    }

                    // Room details form
                    ShutUpCard(contentPadding = PaddingValues(16.dp)) {
                        Text("Room Details", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = roomName,
                                onValueChange = {
                                    roomName = it
                                    errorText = null
                                },
                                label = { Text("Room (e.g., Lab 204)") },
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

                        Spacer(Modifier.height(12.dp))
                        Text("Sound Mode Inside This Room", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuietMode.entries.forEach { mode ->
                                val selected = mode == quietMode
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
                                        .clickable { quietMode = mode }
                                        .padding(vertical = 10.dp, horizontal = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) BrandOrange else InkPrimary
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (errorText != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = errorText.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD93025))
                            )
                        }
                    }
                }
            }

            if (buildings.isNotEmpty()) {
                Box(modifier = Modifier.padding(vertical = 12.dp)) {
                    PrimaryOrangeButton(
                        text = "Save Room",
                        enabled = !isScanning,
                        onClick = {
                            val bId = selectedBuildingId
                            val cleanName = ZoneValidators.sanitizeName(roomName)
                            val snap = combinedFingerprint
                            when {
                                bId == null -> errorText = "Select a building first."
                                cleanName.isEmpty() -> errorText = "Enter a room name."
                                snap == null || snap.meanRssiByBssid.isEmpty() ->
                                    errorText = "Run the center Wi-Fi scan or mark corners first."
                                else -> {
                                    val floor = floorText.toIntOrNull() ?: 0
                                    onRoomSaved(bId, floor, cleanName, quietMode, snap)
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

private fun combineRoomCaptures(
    center: CapturedFingerprintResult?,
    corners: CapturedFingerprintResult?
): CapturedFingerprintResult? {
    if (center == null && corners == null) return null
    if (center == null) return corners
    if (corners == null) return center
    val allBssids = center.meanRssiByBssid.keys + corners.meanRssiByBssid.keys
    val merged = buildMap<String, Float> {
        for (b in allBssids) {
            val c = center.meanRssiByBssid[b]
            val k = corners.meanRssiByBssid[b]
            put(
                b,
                when {
                    c != null && k != null -> c * 0.55f + k * 0.45f
                    c != null -> c
                    else -> k!!
                }
            )
        }
    }
    val pressure = when {
        center.pressureHpa != null && corners.pressureHpa != null -> (center.pressureHpa + corners.pressureHpa) / 2f
        else -> center.pressureHpa ?: corners.pressureHpa
    }
    return CapturedFingerprintResult(
        meanRssiByBssid = merged,
        pressureHpa = pressure,
        sampleCount = center.sampleCount + corners.sampleCount
    )
}
