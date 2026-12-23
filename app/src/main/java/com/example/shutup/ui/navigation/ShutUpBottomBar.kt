package com.example.shutup.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.ui.components.PastelIconBadge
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
import com.example.shutup.ui.theme.LocalShutUpPalette
import com.example.shutup.ui.theme.PureWhite

enum class AppTab(
    val label: String,
    @param:DrawableRes val iconRes: Int
) {
    HOME("Home", R.drawable.ic_nav_home),
    ROOMS("Rooms", R.drawable.ic_nav_map),
    INSIGHTS("Insights", R.drawable.ic_nav_insights),
    SETTINGS("Settings", R.drawable.ic_nav_settings)
}

/**
 * 5-slot bottom bar with centered floating circular Orange '+' FAB matching reference image #2.
 */
@Composable
fun ShutUpBottomBar(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalShutUpPalette.current
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Docked flush to the bottom edge (extends behind Android navigation bar so nothing peeks underneath)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    ambientColor = Color(0x1F000000),
                    spotColor = Color(0x1A000000)
                ),
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = p.surface,
            border = BorderStroke(1.dp, p.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                BottomNavItem(
                    tab = AppTab.HOME,
                    selected = currentTab == AppTab.HOME,
                    onClick = { onSelectTab(AppTab.HOME) }
                )
                BottomNavItem(
                    tab = AppTab.ROOMS,
                    selected = currentTab == AppTab.ROOMS,
                    onClick = { onSelectTab(AppTab.ROOMS) }
                )
                // Reserve space under center floating '+' FAB
                Spacer(Modifier.width(64.dp))
                BottomNavItem(
                    tab = AppTab.INSIGHTS,
                    selected = currentTab == AppTab.INSIGHTS,
                    onClick = { onSelectTab(AppTab.INSIGHTS) }
                )
                BottomNavItem(
                    tab = AppTab.SETTINGS,
                    selected = currentTab == AppTab.SETTINGS,
                    onClick = { onSelectTab(AppTab.SETTINGS) }
                )
            }
        }

        // Circular '+' button sitting gracefully on the top edge of the docked bar
        Box(
            modifier = Modifier
                .size(58.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    ambientColor = p.accent.copy(alpha = 0.35f),
                    spotColor = p.accent.copy(alpha = 0.35f)
                )
                .clip(CircleShape)
                .background(p.accent)
                .border(3.dp, p.surface, CircleShape)
                .clickable(onClick = onAddClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_plus),
                contentDescription = "Add silent location",
                tint = p.onAccent,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    tab: AppTab,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = LocalShutUpPalette.current
    val tint = if (selected) p.accent else p.inkMuted
    Column(
        modifier = Modifier
            .width(58.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            painter = painterResource(tab.iconRes),
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (selected) p.accent else Color.Transparent)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddLocationSheet(
    onDismiss: () -> Unit,
    onMarkCurrentLocation: () -> Unit,
    onMarkCurrentRoom: () -> Unit,
    onMarkOtherLocation: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Location",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
            Text(
                text = "Choose how you want to mark a building or room.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Spacer(Modifier.height(4.dp))

            val p = LocalShutUpPalette.current
            QuickSheetOption(
                title = "Mark Current Location",
                subtitle = "Pin where you are right now using GPS",
                iconRes = R.drawable.ic_crosshair,
                iconBg = p.secondary,
                iconTint = p.onSecondary,
                onClick = {
                    onDismiss()
                    onMarkCurrentLocation()
                }
            )
            QuickSheetOption(
                title = "Mark Current Room",
                subtitle = "Scan Wi-Fi, set room size, or mark corners",
                iconRes = R.drawable.ic_wifi,
                iconBg = p.accent,
                iconTint = p.onAccent,
                onClick = {
                    onDismiss()
                    onMarkCurrentRoom()
                }
            )
            QuickSheetOption(
                title = "Mark Other Location",
                subtitle = "Search or pin any building on the map",
                iconRes = R.drawable.ic_location_pin,
                iconBg = p.tertiary,
                iconTint = if (p.isDark) p.onAccent else PureWhite,
                onClick = {
                    onDismiss()
                    onMarkOtherLocation()
                }
            )
        }
    }
}

@Composable
private fun QuickSheetOption(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    iconBg: Color,
    iconTint: Color = PureWhite,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PastelIconBadge(
                iconRes = iconRes,
                containerColor = iconBg,
                iconTint = iconTint,
                size = 42.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
