package com.example.shutup.ui.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.rotate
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.platform.OemBatteryHelper
import com.example.shutup.platform.PermissionKey
import com.example.shutup.platform.PermissionManager
import com.example.shutup.platform.PermissionStateSnapshot
import com.example.shutup.ui.components.PastelIconBadge
import com.example.shutup.ui.components.PrimaryOrangeButton
import com.example.shutup.ui.components.SecondaryWhiteButton
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.components.WarmGradientCanvas
import com.example.shutup.ui.components.WarmProgressTrack
import com.example.shutup.ui.theme.AmbientMintGlow
import com.example.shutup.ui.theme.AmbientPeachGlow
import com.example.shutup.ui.theme.BadgeBlue
import com.example.shutup.ui.theme.BadgeBlueSoft
import com.example.shutup.ui.theme.BadgeCoral
import com.example.shutup.ui.theme.BadgeCoralSoft
import com.example.shutup.ui.theme.BadgeViolet
import com.example.shutup.ui.theme.BadgeVioletSoft
import com.example.shutup.ui.theme.BrandAmber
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
import com.example.shutup.ui.theme.LocalShutUpPalette
import com.example.shutup.ui.theme.PureWhite

@Composable
fun OnboardingFlowScreen(
    permissions: PermissionStateSnapshot,
    startOnPermissions: Boolean = false,
    onRefreshPermissions: () -> Unit,
    onAutoStartReviewed: () -> Unit,
    onShowMessage: (String) -> Unit,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val p = LocalShutUpPalette.current
    var pageIndex by remember(startOnPermissions) { mutableIntStateOf(if (startOnPermissions) 2 else 0) }
    val oemFamily = remember { OemBatteryHelper.currentOemFamily() }

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onRefreshPermissions()
    }

    fun handlePermissionAction(key: PermissionKey) {
        when (key) {
            PermissionKey.LOCATION -> {
                singlePermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            PermissionKey.BACKGROUND_LOCATION -> {
                if (!permissions.locationGranted) {
                    onShowMessage("Grant Precise Location first, then choose \"Allow all the time\".")
                    singlePermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                } else {
                    val opened = PermissionManager.openAppDetailsForBackgroundLocation(context)
                    if (!opened) {
                        onShowMessage("Open App Info -> Permissions -> Location -> Allow all the time.")
                    } else {
                        onShowMessage("Tap Permissions -> Location -> Allow all the time.")
                    }
                }
            }
            PermissionKey.NEARBY_WIFI -> {
                singlePermissionLauncher.launch(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
            PermissionKey.NOTIFICATION_POLICY -> {
                if (!PermissionManager.openNotificationPolicySettings(context)) {
                    onShowMessage("Unable to open Do Not Disturb settings on this device.")
                }
            }
            PermissionKey.ACTIVITY_RECOGNITION -> {
                singlePermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            }
            PermissionKey.BATTERY_OPTIMIZATION -> {
                if (!PermissionManager.requestIgnoreBatteryOptimizations(context)) {
                    onShowMessage("Open Settings -> Battery -> ShutUp -> Unrestricted.")
                }
            }
            PermissionKey.AUTO_START -> {
                val opened = OemBatteryHelper.openAutoStartSettings(context)
                onAutoStartReviewed()
                if (!opened) {
                    onShowMessage("Please allow ShutUp to run in the background in Settings.")
                }
            }
            PermissionKey.POST_NOTIFICATIONS -> {
                singlePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    WarmGradientCanvas {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Top bar with back button when opened from Settings
            if (startOnPermissions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(p.surface)
                            .clickable(onClick = onComplete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_back),
                            contentDescription = "Back",
                            tint = p.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Permissions",
                        style = MaterialTheme.typography.titleLarge.copy(color = p.inkPrimary)
                    )
                }
            } else {
                // Step indicator dots matching reference onboarding card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(3) { index ->
                        val active = index == pageIndex
                        val dotWidth by animateDpAsState(if (active) 24.dp else 8.dp, label = "dotW")
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) p.accent else p.accent.copy(alpha = 0.22f))
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = pageIndex,
                modifier = Modifier.weight(1f),
                label = "onboardingPage"
            ) { page ->
                when (page) {
                    0 -> IntroSlideCard(
                        badgeText = "ROOM-LEVEL SMART SILENT",
                        title = "Quiet phones in the\nexact right room",
                        description = "ShutUp combines low-power building geofences with multi-AP Wi-Fi fingerprints so your phone switches to Vibrate, Silent, or DND only inside saved rooms.",
                        graphic = { ZoneStackIllustration() }
                    )
                    1 -> IntroSlideCard(
                        badgeText = "LOW BATTERY & PRIVATE",
                        title = "Saves battery and\nrespects your override",
                        description = "Zero indoor scanning when you're outside or sitting still. Unmute manually inside a room and ShutUp pauses until you leave and return.",
                        graphic = { BatteryAndGuardIllustration() }
                    )
                    else -> PermissionChecklistContent(
                        permissions = permissions,
                        oemLabel = oemFamily.displayLabel,
                        onRequest = ::handlePermissionAction,
                        onRefresh = onRefreshPermissions
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (pageIndex < 2) {
                PrimaryOrangeButton(
                    text = "Next",
                    onClick = { pageIndex += 1 }
                )
                Spacer(Modifier.height(10.dp))
                SecondaryWhiteButton(
                    text = "Skip to Permissions",
                    onClick = { pageIndex = 2 }
                )
            } else {
                PrimaryOrangeButton(
                    text = if (permissions.allRequiredGranted) {
                        if (startOnPermissions) "Done" else "Continue"
                    } else {
                        "Grant Core (${permissions.requiredGrantedCount}/${permissions.requiredTotalCount})"
                    },
                    enabled = permissions.allRequiredGranted || startOnPermissions,
                    onClick = onComplete
                )
                if (!permissions.allRequiredGranted && !startOnPermissions) {
                    Spacer(Modifier.height(10.dp))
                    SecondaryWhiteButton(
                        text = "Set Up Later",
                        onClick = onComplete
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Only 3 core permissions are needed. You can add optional ones anytime in Settings.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = p.inkSecondary),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun IntroSlideCard(
    badgeText: String,
    title: String,
    description: String,
    graphic: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        graphic()
        Spacer(Modifier.height(28.dp))
        StatusPill(
            text = badgeText,
            containerColor = BrandOrangeSoft,
            contentColor = BrandOrange
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 27.sp, lineHeight = 33.sp),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge.copy(color = InkSecondary),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

/**
 * Floating pill stack illustration inspired directly by the onboarding card in reference image #2.
 */
@Composable
private fun ZoneStackIllustration() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        // Offset orange frame peeking behind like reference card
        Box(
            modifier = Modifier
                .width(248.dp)
                .height(216.dp)
                .padding(start = 18.dp, top = 18.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(BrandOrange)
        )
        Box(
            modifier = Modifier
                .width(252.dp)
                .height(214.dp)
                .padding(end = 10.dp, bottom = 10.dp)
                .shadow(18.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x18000000))
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(PureWhite, AmbientPeachGlow.copy(alpha = 0.55f), AmbientMintGlow.copy(alpha = 0.7f))
                    )
                )
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IllustrationPillRow("Lecture Hall 204", "Vibrate", BrandTeal, R.drawable.ic_room)
                IllustrationPillRow("Central Library", "Silent", BadgeBlue, R.drawable.ic_building)
                IllustrationPillRow("Faculty Office", "DND", BadgeCoral, R.drawable.ic_sound_dnd)
            }
        }
    }
}

@Composable
private fun BatteryAndGuardIllustration() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(248.dp)
                .height(216.dp)
                .padding(start = 18.dp, top = 18.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(BrandTeal)
        )
        Box(
            modifier = Modifier
                .width(252.dp)
                .height(214.dp)
                .padding(end = 10.dp, bottom = 10.dp)
                .shadow(18.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x18000000))
                .clip(RoundedCornerShape(28.dp))
                .background(PureWhite)
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = AmbientMintGlow.copy(alpha = 0.6f),
                    radius = size.width * 0.45f,
                    center = Offset(size.width * 0.85f, size.height * 0.15f)
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IllustrationPillRow("Stationary Sleep", "0 Scans", BrandOrange, R.drawable.ic_battery)
                IllustrationPillRow("Manual Override", "Paused", BrandAmber, R.drawable.ic_shield)
                IllustrationPillRow("100% On-Device", "Local", BrandTeal, R.drawable.ic_lock)
            }
        }
    }
}

@Composable
private fun IllustrationPillRow(
    label: String,
    tag: String,
    pillColor: Color,
    iconRes: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(pillColor)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = PureWhite,
                    fontSize = 12.sp
                )
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.24f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
private fun PermissionChecklistContent(
    permissions: PermissionStateSnapshot,
    oemLabel: String,
    onRequest: (PermissionKey) -> Unit,
    onRefresh: () -> Unit
) {
    val p = LocalShutUpPalette.current
    var showOptional by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (showOptional) 90f else 0f,
        label = "optionalChevron"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ShutUpCard(
            contentPadding = PaddingValues(16.dp),
            cornerRadius = 22.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Essential Setup",
                        style = MaterialTheme.typography.titleLarge.copy(color = p.inkPrimary)
                    )
                    Text(
                        text = "${permissions.requiredGrantedCount} of ${permissions.requiredTotalCount} core permissions granted",
                        style = MaterialTheme.typography.bodyMedium.copy(color = p.inkSecondary)
                    )
                }
                StatusPill(
                    text = if (permissions.allRequiredGranted) "Ready" else "3 Needed",
                    containerColor = if (permissions.allRequiredGranted) p.secondarySoft else p.accentSoft,
                    contentColor = if (permissions.allRequiredGranted) p.secondaryDeep else p.accent
                )
            }
            Spacer(Modifier.height(12.dp))
            WarmProgressTrack(
                progress = permissions.progressFraction,
                fillColor = if (permissions.allRequiredGranted) p.secondary else p.accent
            )
        }

        permissions.requiredKeys.forEach { key ->
            PermissionRowCard(
                key = key,
                granted = permissions.isGranted(key),
                onRequest = onRequest
            )
        }

        // Collapsible optional section keeps first-time setup calm and uncluttered
        ShutUpCard(
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            containerColor = p.surfaceVariant.copy(alpha = 0.7f),
            onClick = { showOptional = !showOptional }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Optional (${permissions.optionalGrantedCount}/${permissions.optionalTotalCount})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.sp,
                            color = p.inkPrimary
                        )
                    )
                    Text(
                        text = "Screen-off reliability & extras • $oemLabel",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            color = p.inkSecondary
                        )
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = if (showOptional) "Collapse" else "Expand",
                    tint = p.inkSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }
        }

        AnimatedVisibility(
            visible = showOptional,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                permissions.optionalKeys.forEach { key ->
                    PermissionRowCard(
                        key = key,
                        granted = permissions.isGranted(key),
                        onRequest = onRequest
                    )
                }
            }
        }

        SecondaryWhiteButton(
            text = "Re-check Permissions",
            onClick = onRefresh
        )
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun PermissionRowCard(
    key: PermissionKey,
    granted: Boolean,
    onRequest: (PermissionKey) -> Unit
) {
    val p = LocalShutUpPalette.current
    val (iconRes, badgeBg, badgeTint) = permissionVisuals(key)

    ShutUpCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = { onRequest(key) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PastelIconBadge(
                iconRes = iconRes,
                containerColor = if (p.isDark) {
                    if (granted) p.accent else p.surfaceVariant
                } else {
                    if (granted) BrandTealSoft else badgeBg
                },
                iconTint = if (p.isDark) {
                    if (granted) p.onAccent else p.inkPrimary
                } else {
                    if (granted) BrandTeal else badgeTint
                },
                size = 40.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = key.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.sp,
                            color = p.inkPrimary
                        )
                    )
                    if (!key.requiredForCore) {
                        Text(
                            text = "Optional",
                            style = MaterialTheme.typography.labelSmall.copy(color = p.inkMuted)
                        )
                    }
                }
                Text(
                    text = key.description,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.sp,
                        color = p.inkSecondary
                    )
                )
            }
            Spacer(Modifier.width(8.dp))
            if (granted) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(p.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = "Granted",
                        tint = p.onSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                StatusPill(
                    text = if (key == PermissionKey.AUTO_START) "Open" else "Allow",
                    containerColor = if (key.requiredForCore) p.accentSoft else p.tertiarySoft,
                    contentColor = if (key.requiredForCore) p.accent else p.tertiaryDeep
                )
            }
        }
    }
}

private fun permissionVisuals(key: PermissionKey): Triple<Int, Color, Color> = when (key) {
    PermissionKey.LOCATION -> Triple(R.drawable.ic_location_pin, BrandOrangeSoft, BrandOrange)
    PermissionKey.BACKGROUND_LOCATION -> Triple(R.drawable.ic_shield, BadgeBlueSoft, BadgeBlue)
    PermissionKey.NEARBY_WIFI -> Triple(R.drawable.ic_wifi, BrandTealSoft, BrandTeal)
    PermissionKey.NOTIFICATION_POLICY -> Triple(R.drawable.ic_sound_dnd, BadgeVioletSoft, BadgeViolet)
    PermissionKey.ACTIVITY_RECOGNITION -> Triple(R.drawable.ic_motion, BrandAmberSoft, BrandAmberDeep)
    PermissionKey.BATTERY_OPTIMIZATION -> Triple(R.drawable.ic_battery, BadgeCoralSoft, BadgeCoral)
    PermissionKey.AUTO_START -> Triple(R.drawable.ic_bolt, BrandOrangeSoft, BrandOrange)
    PermissionKey.POST_NOTIFICATIONS -> Triple(R.drawable.ic_bell, BadgeBlueSoft, BadgeBlue)
}
