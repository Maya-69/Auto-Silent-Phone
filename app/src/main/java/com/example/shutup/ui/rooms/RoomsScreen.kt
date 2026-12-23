package com.example.shutup.ui.rooms

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.data.repository.RoomTransitionEdge
import com.example.shutup.domain.model.BuildingZone
import com.example.shutup.domain.model.QuietEvent
import com.example.shutup.domain.model.QuietEventType
import com.example.shutup.domain.model.RoomZone
import com.example.shutup.engine.indoor.IndoorMonitorStatus
import com.example.shutup.platform.QuietMode
import com.example.shutup.ui.components.PastelIconBadge
import com.example.shutup.ui.components.PrimaryOrangeButton
import com.example.shutup.ui.components.SecondaryWhiteButton
import com.example.shutup.ui.components.SegmentedPillToggle
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.theme.BadgeBlue
import com.example.shutup.ui.theme.BadgeBlueSoft
import com.example.shutup.ui.theme.BadgeViolet
import com.example.shutup.ui.theme.BrandAmber
import com.example.shutup.ui.theme.BrandAmberDeep
import com.example.shutup.ui.theme.BrandAmberSoft
import com.example.shutup.ui.theme.BrandOrange
import com.example.shutup.ui.theme.BrandOrangeSoft
import com.example.shutup.ui.theme.BrandTeal
import com.example.shutup.ui.theme.BrandTealDeep
import com.example.shutup.ui.theme.BrandTealSoft
import com.example.shutup.ui.theme.CardBorder
import com.example.shutup.ui.theme.InkMuted
import com.example.shutup.ui.theme.LocalShutUpPalette
import com.example.shutup.ui.theme.PureWhite
import com.example.shutup.ui.theme.SoftSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

@Composable
fun RoomsScreen(
    buildings: List<BuildingZone> = emptyList(),
    rooms: List<RoomZone> = emptyList(),
    transitions: List<RoomTransitionEdge> = emptyList(),
    events: List<QuietEvent> = emptyList(),
    indoorStatus: IndoorMonitorStatus = IndoorMonitorStatus(),
    onAddRoomClick: () -> Unit,
    onAddBuildingClick: () -> Unit,
    onWalkToMapClick: () -> Unit = {},
    onToggleRoom: (Long, Boolean) -> Unit = { _, _ -> },
    onDeleteRoom: (Long) -> Unit = {},
    onCheckRoomNow: () -> Unit = {}
) {
    val p = LocalShutUpPalette.current
    var segmentIndex by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Rooms & Map",
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 26.sp)
        )
        Text(
            text = "Your self-built building topology and room switch timeline.",
            style = MaterialTheme.typography.bodyMedium
        )

        SegmentedPillToggle(
            options = listOf("Room Map", "Activity"),
            selectedIndex = segmentIndex,
            onSelect = { segmentIndex = it }
        )

        if (segmentIndex == 0) {
            if (indoorStatus.isMonitoring || rooms.isNotEmpty()) {
                val active = indoorStatus.isMonitoring
                ShutUpCard(
                    containerColor = if (active) p.secondarySoft else p.tertiarySoft,
                    borderColor = p.border,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PastelIconBadge(
                            iconRes = R.drawable.ic_wifi,
                            containerColor = if (active) p.secondary else p.tertiary,
                            iconTint = if (p.isDark) p.onAccent else PureWhite,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    !active -> "Room Monitor Paused"
                                    indoorStatus.holdingDueToSignalDrop -> "Holding Room State"
                                    indoorStatus.confirmedRoomName != null -> "In ${indoorStatus.confirmedRoomName}"
                                    else -> "Monitoring Building"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, color = p.inkPrimary)
                            )
                            val subText = if (!active) {
                                "Tap Check to scan Wi-Fi & resume inside your building."
                            } else {
                                buildString {
                                    append("Last scan: ${indoorStatus.lastScanApCount} APs")
                                    indoorStatus.lastConfidence?.let { append(" • ${(it * 100).toInt()}% match") }
                                }
                            }
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 12.sp,
                                    color = if (active) p.secondaryDeep else p.tertiaryDeep
                                )
                            )
                            indoorStatus.lastDiagnostic?.takeIf { it.isNotBlank() && active }?.let { diag ->
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = diag,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 11.sp,
                                        color = p.tertiaryDeep
                                    )
                                )
                            }
                        }
                        StatusPill(
                            text = if (active) "Check" else "Start",
                            containerColor = p.surface,
                            contentColor = if (active) p.secondaryDeep else p.tertiaryDeep,
                            modifier = Modifier.clickable(onClick = onCheckRoomNow)
                        )
                    }
                }
            }

            // Live 2D Room Graph (or preview if no rooms saved yet)
            ShutUpCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (rooms.isEmpty()) "Indoor Graph Preview" else "Live Room Graph",
                        style = MaterialTheme.typography.titleMedium
                    )
                    StatusPill(
                        text = if (rooms.isEmpty()) "Empty" else "${rooms.size} room${if (rooms.size == 1) "" else "s"}",
                        containerColor = if (rooms.isEmpty()) BrandOrangeSoft else BrandTealSoft,
                        contentColor = if (rooms.isEmpty()) BrandOrange else BrandTealDeep
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (rooms.isEmpty()) {
                    PreviewGraphCanvas()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Capture rooms with Multi-AP Wi-Fi (or optional Walk-to-Map) and doorway transition links appear here automatically.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LiveRoomGraphCanvas(
                        rooms = rooms,
                        transitions = transitions,
                        activeRoomId = indoorStatus.confirmedRoomId
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Colors: Orange = Vibrate • Teal = Silent • Violet = DND • Blue = Ring. Dashed lines show doorway walks.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShutUpCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    onClick = onAddBuildingClick
                ) {
                    PastelIconBadge(
                        iconRes = R.drawable.ic_building,
                        containerColor = BrandTealSoft,
                        iconTint = BrandTealDeep
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "${buildings.size} Building${if (buildings.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Tap to pin on map", style = MaterialTheme.typography.bodyMedium)
                }
                ShutUpCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    onClick = onAddRoomClick
                ) {
                    PastelIconBadge(
                        iconRes = R.drawable.ic_room,
                        containerColor = BrandOrangeSoft,
                        iconTint = BrandOrange
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "${rooms.size} Room${if (rooms.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Tap to scan Wi-Fi", style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (rooms.isNotEmpty()) {
                val buildingNameById = remember(buildings) { buildings.associate { it.id to it.name } }
                rooms.forEach { room ->
                    val (badgeBg, badgeTint) = when (room.quietMode) {
                        QuietMode.VIBRATE -> BrandOrangeSoft to BrandOrange
                        QuietMode.SILENT -> BrandTealSoft to BrandTealDeep
                        QuietMode.DND -> Color(0xFFF0EDFF) to BadgeViolet
                        QuietMode.RING -> BadgeBlueSoft to BadgeBlue
                    }
                    ShutUpCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PastelIconBadge(
                                iconRes = R.drawable.ic_room,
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
                                    text = "${buildingNameById[room.buildingId] ?: "Building"} • F${room.floorNumber} • ${room.quietMode.displayName}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = room.enabled,
                                onCheckedChange = { onToggleRoom(room.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = p.onAccent,
                                    checkedTrackColor = p.accent,
                                    uncheckedThumbColor = p.inkSecondary,
                                    uncheckedTrackColor = p.surfaceVariant,
                                    uncheckedBorderColor = p.border
                                )
                            )
                            Spacer(Modifier.width(6.dp))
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

            PrimaryOrangeButton(
                text = if (rooms.isEmpty()) "Mark Your First Room" else "Add Another Room",
                onClick = onAddRoomClick
            )
            SecondaryWhiteButton(
                text = "Walk-to-Map Room Outline",
                onClick = onWalkToMapClick
            )
        } else {
            if (events.isEmpty()) {
                ShutUpCard(contentPadding = PaddingValues(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PastelIconBadge(
                            iconRes = R.drawable.ic_bolt,
                            containerColor = BrandAmberSoft,
                            iconTint = BrandAmberDeep,
                            size = 44.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("No transitions yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Auto-silenced entries, exits, router hold-states, and manual overrides will appear here.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                val timeFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                events.forEach { event ->
                    val (bg, fg, icon) = when (event.eventType) {
                        QuietEventType.APPLIED_MODE, QuietEventType.ENTERED_BUILDING ->
                            Triple(BrandTealSoft, BrandTealDeep, R.drawable.ic_sound_vibrate)
                        QuietEventType.MANUAL_OVERRIDE_PAUSED ->
                            Triple(BrandAmberSoft, BrandAmberDeep, R.drawable.ic_shield)
                        QuietEventType.HOLD_STATE_AP_DROP ->
                            Triple(BrandOrangeSoft, BrandOrange, R.drawable.ic_wifi)
                        else -> Triple(SoftSurface, BrandTealDeep, R.drawable.ic_location_pin)
                    }
                    ShutUpCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PastelIconBadge(
                                iconRes = icon,
                                containerColor = bg,
                                iconTint = fg,
                                size = 40.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${event.zoneName} • ${event.eventType.label}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
                                )
                                Text(
                                    text = "${event.detail} • ${timeFmt.format(Date(event.timestampMillis))}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRoomGraphCanvas(
    rooms: List<RoomZone>,
    transitions: List<RoomTransitionEdge>,
    activeRoomId: Long?
) {
    val cols = 2
    val rows = ceil(rooms.size / cols.toDouble()).toInt().coerceAtLeast(1)
    val canvasHeight = (rows * 88 + 36).coerceIn(150, 320).dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(canvasHeight)
            .clip(RoundedCornerShape(18.dp))
            .background(SoftSurface)
            .padding(14.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)

            drawRoundRect(
                color = BrandTeal.copy(alpha = 0.28f),
                topLeft = Offset(4f, 4f),
                size = Size(w - 8f, h - 8f),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(width = 3f, pathEffect = dash)
            )

            val cellW = w / cols
            val cellH = h / rows
            val centers = rooms.mapIndexed { idx, room ->
                val c = idx % cols
                val r = idx / cols
                room.id to Offset(c * cellW + cellW / 2f, r * cellH + cellH / 2f)
            }.toMap()

            // Doorway transition links
            for (edge in transitions) {
                val a = centers[edge.fromRoomId] ?: continue
                val b = centers[edge.toRoomId] ?: continue
                drawLine(
                    color = Color(0xFF9F968B),
                    start = a,
                    end = b,
                    strokeWidth = 5f,
                    pathEffect = dash
                )
            }

            // Room node rectangles
            val nodeW = (cellW * 0.78f).coerceAtMost(240f)
            val nodeH = (cellH * 0.62f).coerceAtMost(120f)
            for (room in rooms) {
                val center = centers[room.id] ?: continue
                val color = when (room.quietMode) {
                    QuietMode.VIBRATE -> BrandOrange
                    QuietMode.SILENT -> BrandTeal
                    QuietMode.DND -> BadgeViolet
                    QuietMode.RING -> BadgeBlue
                }
                val topLeft = Offset(center.x - nodeW / 2f, center.y - nodeH / 2f)
                drawRoundRect(
                    color = color.copy(alpha = if (room.enabled) 0.92f else 0.35f),
                    topLeft = topLeft,
                    size = Size(nodeW, nodeH),
                    cornerRadius = CornerRadius(20f, 20f)
                )
                if (activeRoomId == room.id) {
                    drawRoundRect(
                        color = BrandAmber,
                        topLeft = topLeft,
                        size = Size(nodeW, nodeH),
                        cornerRadius = CornerRadius(20f, 20f),
                        style = Stroke(width = 6f)
                    )
                }
            }
        }

        // Crisp room labels aligned over each grid cell
        Column(modifier = Modifier.fillMaxSize()) {
            for (r in 0 until rows) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        Box(
                            modifier = Modifier.weight(1f).fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            rooms.getOrNull(idx)?.let { room ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = room.name,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = PureWhite,
                                            fontSize = 12.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "F${room.floorNumber} • ${room.quietMode.displayName}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = PureWhite.copy(alpha = 0.88f)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewGraphCanvas() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(SoftSurface)
            .padding(12.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)

            drawRoundRect(
                color = BrandTeal.copy(alpha = 0.35f),
                topLeft = Offset(8f, 8f),
                size = Size(w - 16f, h - 16f),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(width = 3f, pathEffect = dash)
            )
            val hallCenter = Offset(w * 0.50f, h * 0.72f)
            val roomACenter = Offset(w * 0.25f, h * 0.34f)
            val roomBCenter = Offset(w * 0.75f, h * 0.34f)
            drawLine(Color(0xFFBDB5AA), hallCenter, roomACenter, strokeWidth = 5f, pathEffect = dash)
            drawLine(Color(0xFFBDB5AA), hallCenter, roomBCenter, strokeWidth = 5f, pathEffect = dash)
            drawRoundRect(
                color = BrandOrange.copy(alpha = 0.9f),
                topLeft = Offset(w * 0.08f, h * 0.16f),
                size = Size(w * 0.34f, h * 0.34f),
                cornerRadius = CornerRadius(20f, 20f)
            )
            drawRoundRect(
                color = BrandTeal.copy(alpha = 0.9f),
                topLeft = Offset(w * 0.58f, h * 0.16f),
                size = Size(w * 0.34f, h * 0.34f),
                cornerRadius = CornerRadius(20f, 20f)
            )
            drawRoundRect(
                color = BrandAmber.copy(alpha = 0.85f),
                topLeft = Offset(w * 0.28f, h * 0.62f),
                size = Size(w * 0.44f, h * 0.22f),
                cornerRadius = CornerRadius(18f, 18f)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            Text("Hall A\nVibrate", style = MaterialTheme.typography.labelMedium.copy(color = Color.White))
            Text("Library\nSilent", style = MaterialTheme.typography.labelMedium.copy(color = Color.White))
        }
        Text(
            text = "Corridor (Ring)",
            style = MaterialTheme.typography.labelMedium.copy(color = BrandAmberDeep),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp)
        )
    }
}
