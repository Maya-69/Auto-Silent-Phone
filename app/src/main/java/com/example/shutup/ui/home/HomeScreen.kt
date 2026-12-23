package com.example.shutup.ui.home

import androidx.compose.foundation.Image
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
import com.example.shutup.ui.theme.LocalShutUpPalette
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
    val p = LocalShutUpPalette.current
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
            .navigationBarsPadding()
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
                        .background(p.surface)
                        .border(1.dp, p.border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_mascot),
                        contentDescription = "ShutUp",
                        modifier = Modifier.size(34.dp)
                    )
                }
                Column {
                    Text(
                        text = "ShutUp",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = p.inkPrimary
                        )
                    )
                    Text(
                        text = when {
                            !permissions.allRequiredGranted -> "Permissions Needed"
                            isHoldingSignalDrop && activeZoneName != null -> "Holding • $activeZoneName"
                            activeZoneName != null -> "Inside • $activeZoneName"
                            else -> "Ready"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            color = if (permissions.allRequiredGranted) p.secondaryDeep else p.accent
                        )
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(p.surface)
                        .border(1.dp, p.border, RoundedCornerShape(13.dp))
                        .clickable(onClick = onOpenPermissions),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield),
                        contentDescription = "Permissions status",
                        tint = if (permissions.allRequiredGranted) p.secondary else p.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Punchy Display Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Auto-Silent &\nRoom Control",
                style = MaterialTheme.typography.displayLarge.copy(color = p.inkPrimary)
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(p.accentSoft)
                    .clickable(onClick = onMarkCurrentRoom),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up_right),
                    contentDescription = null,
                    tint = p.accent,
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
                containerColor = p.tertiarySoft,
                borderColor = p.border,
                contentPadding = PaddingValues(14.dp),
                onClick = onOpenPermissions
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PastelIconBadge(
                        iconRes = R.drawable.ic_battery,
                        containerColor = p.accent,
                        iconTint = p.onAccent,
                        size = 38.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Finish Permission Setup",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, color = p.inkPrimary)
                        )
                        Text(
                            text = "${permissions.missingRequired.size} required permission(s) missing.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.sp,
                                color = p.tertiaryDeep
                            )
                        )
                    }
                    StatusPill(
                        text = "Fix",
                        containerColor = p.surface,
                        contentColor = p.accent
                    )
                }
            }
        }

        // Side-by-side Hero Action Cards (colored in Light mode, crisp B&W in Dark mode)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeroActionCard(
                tag = "Wi-Fi",
                title = "Mark Current\nRoom",
                subtitle = "Scan Wi-Fi, radius\n& optional corners",
                footerLabel = "Room level",
                containerColor = p.heroPrimaryBg,
                contentColor = p.heroPrimaryFg,
                footerIcon = R.drawable.ic_wifi,
                modifier = Modifier.weight(1f),
                onClick = onMarkCurrentRoom
            )
            HeroActionCard(
                tag = "Map",
                title = "Mark Other\nLocation",
                subtitle = "Search or pin\nany building",
                footerLabel = "Map pin",
                containerColor = p.heroSecondaryBg,
                contentColor = p.heroSecondaryFg,
                borderColor = if (p.isDark) p.border else Color.Transparent,
                footerIcon = R.drawable.ic_location_pin,
                modifier = Modifier.weight(1f),
                onClick = onMarkOtherLocation
            )
        }

        // Default Sound Mode quick selector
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
                            .background(if (selected) (if (p.isDark) p.accent else p.accentSoft) else p.surface)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) p.accent else p.border,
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
                                tint = if (selected) (if (p.isDark) p.onAccent else p.accent) else p.inkSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = mode.displayName,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 12.sp,
                                    color = if (selected) (if (p.isDark) p.onAccent else p.accent) else p.inkPrimary
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // "My Locations" section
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
                            containerColor = p.tertiarySoft,
                            iconTint = p.tertiaryDeep,
                            size = 46.dp,
                            iconSize = 22.dp,
                            cornerRadius = 14.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    selectedFilterIndex == 3 -> "Open a saved location to view rooms"
                                    searchQuery.isBlank() -> "No saved locations yet"
                                    else -> "No matches for \"$searchQuery\""
                                },
                                style = MaterialTheme.typography.titleMedium.copy(color = p.inkPrimary)
                            )
                            Text(
                                text = "Tap Mark Other Location or + to pin a building.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = p.inkSecondary)
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = p.inkMuted,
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
                                containerColor = if (zone.enabled) p.secondarySoft else p.tertiarySoft,
                                iconTint = if (zone.enabled) p.secondaryDeep else p.tertiaryDeep,
                                size = 44.dp,
                                iconSize = 21.dp,
                                cornerRadius = 13.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = zone.name,
                                    style = MaterialTheme.typography.titleMedium.copy(color = p.inkPrimary)
                                )
                                Text(
                                    text = "${zone.radiusMeters.toInt()}m • ${zone.quietMode.displayName}" +
                                        (zone.anchorWifiSsid?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = p.inkSecondary)
                                )
                            }
                            Switch(
                                checked = zone.enabled,
                                onCheckedChange = { onToggleBuilding(zone.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = p.onAccent,
                                    checkedTrackColor = p.accent,
                                    uncheckedThumbColor = p.inkSecondary,
                                    uncheckedTrackColor = p.surfaceVariant,
                                    uncheckedBorderColor = p.border
                                )
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                painter = painterResource(R.drawable.ic_trash),
                                contentDescription = "Delete ${zone.name}",
                                tint = p.inkMuted,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { onDeleteBuilding(zone.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
