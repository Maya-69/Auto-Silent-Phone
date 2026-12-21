package com.example.shutup.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color(0x18000000),
                    spotColor = Color(0x14000000)
                ),
            shape = RoundedCornerShape(24.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, CardBorder.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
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
                Spacer(Modifier.width(60.dp))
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

        // Prominent circular Orange '+' button floating slightly above the bar
        Box(
            modifier = Modifier
                .offset(y = (-18).dp)
                .size(58.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    ambientColor = BrandOrange.copy(alpha = 0.45f),
                    spotColor = BrandOrange.copy(alpha = 0.45f)
                )
                .clip(CircleShape)
                .background(BrandOrange)
                .clickable(onClick = onAddClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_plus),
                contentDescription = "Add silent location",
                tint = PureWhite,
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
    val tint = if (selected) BrandOrange else InkMuted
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
                .background(if (selected) BrandOrange else Color.Transparent)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddLocationSheet(
    onDismiss: () -> Unit,
    onMarkCurrentRoom: () -> Unit,
    onMarkOtherLocation: () -> Unit,
    onWalkToMapRoom: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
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
                text = "Add Quiet Zone",
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp)
            )
            Text(
                text = "Choose how you want to mark a building or specific room.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(4.dp))

            QuickSheetOption(
                title = "Mark Current Room",
                subtitle = "5–8 s multi-AP Wi-Fi fingerprint capture",
                badgeLabel = "Phase 5",
                badgeBg = BrandOrangeSoft,
                badgeFg = BrandOrange,
                iconRes = R.drawable.ic_wifi,
                iconBg = BrandOrange,
                onClick = {
                    onDismiss()
                    onMarkCurrentRoom()
                }
            )
            QuickSheetOption(
                title = "Mark Other Location",
                subtitle = "OpenStreetMap pin, coordinates & building radius",
                badgeLabel = "Phase 3",
                badgeBg = BrandTealSoft,
                badgeFg = BrandTealDeep,
                iconRes = R.drawable.ic_location_pin,
                iconBg = BrandTeal,
                onClick = {
                    onDismiss()
                    onMarkOtherLocation()
                }
            )
            QuickSheetOption(
                title = "Walk-to-Map Room",
                subtitle = "Optional step + compass outline for the 2D map",
                badgeLabel = "Phase 5",
                badgeBg = BrandAmberSoft,
                badgeFg = BrandAmberDeep,
                iconRes = R.drawable.ic_motion,
                iconBg = BrandAmberDeep,
                onClick = {
                    onDismiss()
                    onWalkToMapRoom()
                }
            )
        }
    }
}

@Composable
private fun QuickSheetOption(
    title: String,
    subtitle: String,
    badgeLabel: String,
    badgeBg: Color,
    badgeFg: Color,
    @DrawableRes iconRes: Int,
    iconBg: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, CardBorder)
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
                size = 42.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                text = badgeLabel,
                containerColor = badgeBg,
                contentColor = badgeFg
            )
        }
    }
}
