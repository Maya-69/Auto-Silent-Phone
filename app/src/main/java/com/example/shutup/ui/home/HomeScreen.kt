package com.example.shutup.ui.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.domain.model.BuildingZone
import com.example.shutup.platform.PermissionStateSnapshot
import com.example.shutup.platform.QuietMode
import com.example.shutup.ui.components.HeroActionCard
import com.example.shutup.ui.components.PastelIconBadge
import com.example.shutup.ui.components.SearchBarField
import com.example.shutup.ui.components.SectionHeaderRow
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.ShutUpFilterChip
import com.example.shutup.ui.components.StatusPill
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

@Composable
fun HomeScreen(
    permissions: PermissionStateSnapshot,
    defaultQuietMode: QuietMode,
    buildings: List<BuildingZone> = emptyList(),
    activeZoneName: String? = null,
    isHoldingSignalDrop: Boolean = false,
    onSelectQuietMode: (QuietMode) -> Unit,
    onOpenPermissions: () -> Unit,
    onMarkCurrentRoom: () -> Unit,
    onMarkOtherLocation: () -> Unit,
    onViewLocations: () -> Unit,
    onToggleBuilding: (Long, Boolean) -> Unit = { _, _ -> },
    onDeleteBuilding: (Long) -> Unit = {},
    onOpenBuilding: (Long) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    val filters = listOf("All (${buildings.size})", "Active", "Buildings", "Rooms")
    val filteredBuildings = remember(buildings, searchQuery, selectedFilterIndex) {
        val q = searchQuery.trim().lowercase()
        buildings.filter { zone ->
            val matchesQuery = q.isEmpty() || zone.name.lowercase().contains(q)
            val matchesFilter = when (selectedFilterIndex) {
                1 -> zone.enabled
                3 -> false
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header row matching reference image #2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(BrandOrangeSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(
                            when (defaultQuietMode) {
                                QuietMode.VIBRATE -> R.drawable.ic_sound_vibrate
                                QuietMode.SILENT -> R.drawable.ic_sound_silent
                                QuietMode.DND -> R.drawable.ic_sound_dnd
                                QuietMode.RING -> R.drawable.ic_sound_ring
                            }
                        ),
                        contentDescription = null,
                        tint = BrandOrange,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "ShutUp",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = when {
                            !permissions.allRequiredGranted -> "Permissions Needed"
                            isHoldingSignalDrop && activeZoneName != null -> "Holding • $activeZoneName"
                            activeZoneName != null -> "Inside • $activeZoneName"
                            else -> "StandBy • Low Battery"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            color = if (permissions.allRequiredGranted) BrandTealDeep else BrandOrange
                        )
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(PureWhite)
                        .border(1.dp, CardBorder, RoundedCornerShape(13.dp))
                        .clickable(onClick = onOpenPermissions),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield),
                        contentDescription = "Permissions status",
                        tint = if (permissions.allRequiredGranted) BrandTeal else BrandOrange,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Punchy Display Title matching "Landing Page Design & Develope"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Auto-Silent &\nRoom Control",
                style = MaterialTheme.typography.displayLarge
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(BrandOrangeSoft)
                    .clickable(onClick = onMarkCurrentRoom),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up_right),
                    contentDescription = null,
                    tint = BrandOrange,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Search Bar
        SearchBarField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search rooms or buildings..."
        )

        // Filter Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            filters.forEachIndexed { index, label ->
                ShutUpFilterChip(
                    label = label,
                    selected = index == selectedFilterIndex,
                    onClick = { selectedFilterIndex = index }
                )
            }
        }

        // Missing permissions banner if user revoked one after onboarding
        if (!permissions.allRequiredGranted) {
            ShutUpCard(
                containerColor = BrandAmberSoft,
                borderColor = BrandAmberDeep.copy(alpha = 0.2f),
                contentPadding = PaddingValues(14.dp),
                onClick = onOpenPermissions
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PastelIconBadge(
                        iconRes = R.drawable.ic_battery,
                        containerColor = BrandOrange,
                        size = 38.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Finish Permission Setup",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
                        )
                        Text(
                            text = "${permissions.missingRequired.size} required permission(s) missing.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.sp,
                                color = BrandAmberDeep
                            )
                        )
                    }
                    StatusPill(
                        text = "Fix",
                        containerColor = PureWhite,
                        contentColor = BrandOrange
                    )
                }
            }
        }

        // Side-by-side bold Orange + Teal Hero Action Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeroActionCard(
                tag = "Wi-Fi",
                title = "Mark Current\nRoom",
                subtitle = "Multi-AP fingerprint\nfor room accuracy",
                footerLabel = "5–8s scan",
                containerColor = BrandOrange,
                footerIcon = R.drawable.ic_wifi,
                modifier = Modifier.weight(1f),
                onClick = onMarkCurrentRoom
            )
            HeroActionCard(
                tag = "Map",
                title = "Mark Other\nLocation",
                subtitle = "OpenStreetMap pin\n& building radius",
                footerLabel = "No API key",
                containerColor = BrandTeal,
                footerIcon = R.drawable.ic_location_pin,
                modifier = Modifier.weight(1f),
                onClick = onMarkOtherLocation
            )
        }

        // Default Quiet Mode quick selector (Vibrate default, live-persisted in Phase 1)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeaderRow(title = "Default Mode")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuietMode.entries.forEach { mode ->
                    val selected = mode == defaultQuietMode
                    val iconRes = when (mode) {
                        QuietMode.VIBRATE -> R.drawable.ic_sound_vibrate
                        QuietMode.SILENT -> R.drawable.ic_sound_silent
                        QuietMode.DND -> R.drawable.ic_sound_dnd
                        QuietMode.RING -> R.drawable.ic_sound_ring
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) BrandOrangeSoft else PureWhite)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) BrandOrange else CardBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectQuietMode(mode) }
                            .padding(vertical = 11.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = mode.displayName,
                                tint = if (selected) BrandOrange else InkSecondary,
                                modifier = Modifier.size(19.dp)
                            )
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
        }

        // "My Locations" section mirroring "My Cards" in reference image #2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeaderRow(
                title = "My Locations",
                actionLabel = "See All",
                onActionClick = onViewLocations
            )
            if (filteredBuildings.isEmpty()) {
                ShutUpCard(
                    contentPadding = PaddingValues(14.dp),
                    onClick = onMarkOtherLocation
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PastelIconBadge(
                            iconRes = R.drawable.ic_building,
                            containerColor = BrandAmberSoft,
                            iconTint = BrandAmberDeep,
                            size = 46.dp,
                            iconSize = 22.dp,
                            cornerRadius = 14.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    selectedFilterIndex == 3 -> "Room Wi-Fi zones coming in Phase 4–5"
                                    searchQuery.isBlank() -> "No saved locations yet"
                                    else -> "No matches for \"$searchQuery\""
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Tap Mark Other Location or + to pin a building.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                filteredBuildings.forEach { zone ->
                    ShutUpCard(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        onClick = { onOpenBuilding(zone.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PastelIconBadge(
                                iconRes = R.drawable.ic_building,
                                containerColor = if (zone.enabled) BrandTealSoft else BrandAmberSoft,
                                iconTint = if (zone.enabled) BrandTealDeep else BrandAmberDeep,
                                size = 44.dp,
                                iconSize = 21.dp,
                                cornerRadius = 13.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = zone.name,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${zone.radiusMeters.toInt()}m • ${zone.quietMode.displayName}" +
                                        (zone.anchorWifiSsid?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                                )
                            }
                            Switch(
                                checked = zone.enabled,
                                onCheckedChange = { onToggleBuilding(zone.id, it) },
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
                                contentDescription = "Delete ${zone.name}",
                                tint = InkMuted,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { onDeleteBuilding(zone.id) }
                            )
                        }
                    }
                }
            }

            // Standby battery safety indicator card
            ShutUpCard(
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PastelIconBadge(
                        iconRes = R.drawable.ic_battery,
                        containerColor = BrandTealSoft,
                        iconTint = BrandTeal,
                        size = 42.dp,
                        cornerRadius = 13.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "StandBy Battery Guard",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp)
                        )
                        Text(
                            text = "Manual override pauses until exit • Hold-state on router drop",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                        )
                    }
                    StatusPill(
                        text = "On",
                        containerColor = BrandTealSoft,
                        contentColor = BrandTealDeep
                    )
                }
            }
        }
    }
}
