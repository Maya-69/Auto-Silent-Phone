package com.example.shutup.ui.rooms

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.domain.model.BuildingZone
import com.example.shutup.domain.model.QuietEvent
import com.example.shutup.domain.model.QuietEventType
import com.example.shutup.ui.components.PastelIconBadge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.shutup.ui.components.PrimaryOrangeButton
import com.example.shutup.ui.components.SegmentedPillToggle
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.theme.BrandAmber
import com.example.shutup.ui.theme.BrandAmberDeep
import com.example.shutup.ui.theme.BrandAmberSoft
import com.example.shutup.ui.theme.BrandOrange
import com.example.shutup.ui.theme.BrandOrangeSoft
import com.example.shutup.ui.theme.BrandTeal
import com.example.shutup.ui.theme.BrandTealDeep
import com.example.shutup.ui.theme.BrandTealSoft
import com.example.shutup.ui.theme.SoftSurface

@Composable
fun RoomsScreen(
    buildings: List<BuildingZone> = emptyList(),
    events: List<QuietEvent> = emptyList(),
    onAddRoomClick: () -> Unit,
    onAddBuildingClick: () -> Unit
) {
    var segmentIndex by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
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
            ShutUpCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Indoor Graph Preview",
                        style = MaterialTheme.typography.titleMedium
                    )
                    StatusPill(
                        text = "Phase 5",
                        containerColor = BrandOrangeSoft,
                        contentColor = BrandOrange
                    )
                }
                Spacer(Modifier.height(12.dp))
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

                        // Building outer dashed fence
                        drawRoundRect(
                            color = BrandTeal.copy(alpha = 0.35f),
                            topLeft = Offset(8f, 8f),
                            size = Size(w - 16f, h - 16f),
                            cornerRadius = CornerRadius(24f, 24f),
                            style = Stroke(width = 3f, pathEffect = dash)
                        )

                        // Doorway transition links
                        val hallCenter = Offset(w * 0.50f, h * 0.72f)
                        val roomACenter = Offset(w * 0.25f, h * 0.34f)
                        val roomBCenter = Offset(w * 0.75f, h * 0.34f)
                        drawLine(
                            color = Color(0xFFBDB5AA),
                            start = hallCenter,
                            end = roomACenter,
                            strokeWidth = 5f,
                            pathEffect = dash
                        )
                        drawLine(
                            color = Color(0xFFBDB5AA),
                            start = hallCenter,
                            end = roomBCenter,
                            strokeWidth = 5f,
                            pathEffect = dash
                        )

                        // Room nodes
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
                        Text(
                            text = "Hall A\nVibrate",
                            style = MaterialTheme.typography.labelMedium.copy(color = Color.White)
                        )
                        Text(
                            text = "Library\nSilent",
                            style = MaterialTheme.typography.labelMedium.copy(color = Color.White)
                        )
                    }
                    Text(
                        text = "Corridor (Ring)",
                        style = MaterialTheme.typography.labelMedium.copy(color = BrandAmberDeep),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 30.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Once you capture rooms with Multi-AP Wi-Fi (or optional Walk-to-Map), adjacent rooms and doorway links appear here automatically.",
                    style = MaterialTheme.typography.bodyMedium
                )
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
                    Text("${buildings.size} Building${if (buildings.size == 1) "" else "s"}", style = MaterialTheme.typography.titleMedium)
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
                    Text("0 Rooms", style = MaterialTheme.typography.titleMedium)
                    Text("Tap to scan Wi-Fi", style = MaterialTheme.typography.bodyMedium)
                }
            }

            PrimaryOrangeButton(
                text = "Mark Your First Room",
                onClick = onAddRoomClick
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
