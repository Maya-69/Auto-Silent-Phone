package com.example.shutup.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.theme.LocalShutUpPalette

private const val TOTAL_STEPS = 4

/**
 * Compact, animated 4-step walkthrough rendered smoothly over the Home screen.
 * Can be skipped at any stage and replayed anytime from Settings.
 */
@Composable
fun QuickTutorialOverlay(
    onFinish: () -> Unit,
    onSkip: () -> Unit
) {
    val p = LocalShutUpPalette.current
    var step by remember { mutableIntStateOf(0) }
    val pulse = rememberInfiniteTransition(label = "tutorialPulse")
    val ringScale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringScale"
    )
    val ringAlpha by pulse.animateFloat(
        initialValue = 0.72f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringAlpha"
    )
    val bounceY by pulse.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bounceY"
    )

    val scrimColor = if (p.isDark) Color(0xBD000000) else Color(0x991A1D26)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // Persistent Skip button at top-right on every single stage
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                text = "Quick Tour • ${step + 1}/$TOTAL_STEPS",
                containerColor = p.surface.copy(alpha = 0.94f),
                contentColor = p.inkPrimary
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = p.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onSkip)
            ) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = p.inkPrimary,
                        fontSize = 13.sp
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Animated pulse beacon positioned near the center "+" FAB on step 0
        if (step == 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 36.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .scale(ringScale)
                        .alpha(ringAlpha)
                        .clip(CircleShape)
                        .background(p.accent)
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(p.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_plus),
                        contentDescription = null,
                        tint = p.onAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Main compact animated card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(if (step == 0) Alignment.BottomCenter else Alignment.Center)
                .navigationBarsPadding()
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    bottom = if (step == 0) 130.dp else 0.dp
                )
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = p.surface,
                border = BorderStroke(1.dp, p.border),
                shadowElevation = 18.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Animated step indicator dots
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(TOTAL_STEPS) { index ->
                            val active = index == step
                            val dotW by animateDpAsState(if (active) 22.dp else 7.dp, label = "tutDot")
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .height(6.dp)
                                    .width(dotW)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) p.accent else p.border)
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 5 * dir }) togetherWith
                                (fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { -it / 5 * dir })
                        },
                        label = "tutorialStep"
                    ) { current ->
                        when (current) {
                            0 -> TutorialAddStep(bounceY = bounceY)
                            1 -> TutorialCardsStep()
                            2 -> TutorialModesStep()
                            else -> TutorialDoneStep(pulseScale = 0.96f + (ringScale - 0.94f) * 0.25f)
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (step > 0) {
                            TextButton(
                                onClick = { step -= 1 },
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text(
                                    text = "Back",
                                    style = MaterialTheme.typography.labelLarge.copy(color = p.inkSecondary)
                                )
                            }
                        } else {
                            Spacer(Modifier.width(4.dp))
                        }

                        Button(
                            onClick = {
                                if (step < TOTAL_STEPS - 1) step += 1 else onFinish()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = p.accent,
                                contentColor = p.onAccent
                            )
                        ) {
                            Text(
                                text = if (step < TOTAL_STEPS - 1) "Next" else "Get Started",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = p.onAccent,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorialAddStep(bounceY: Float) {
    val p = LocalShutUpPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Tap + to Mark Anything",
            style = MaterialTheme.typography.titleLarge.copy(
                color = p.inkPrimary,
                fontSize = 20.sp
            ),
            textAlign = TextAlign.Center
        )
        Text(
            text = "Open the quick menu to save where you are, pin another building, or map a room.",
            style = MaterialTheme.typography.bodyMedium.copy(color = p.inkSecondary),
            textAlign = TextAlign.Center
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MiniChip(Modifier.weight(1f), R.drawable.ic_crosshair, "Current", p.accentSoft, p.accent)
            MiniChip(Modifier.weight(1f), R.drawable.ic_room, "Room", p.secondarySoft, p.secondaryDeep)
            MiniChip(Modifier.weight(1f), R.drawable.ic_location_pin, "Other", p.tertiarySoft, p.tertiaryDeep)
        }
        Text(
            text = "↓",
            style = MaterialTheme.typography.titleLarge.copy(
                color = p.accent,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.offset(y = bounceY.dp)
        )
    }
}

@Composable
private fun TutorialCardsStep() {
    val p = LocalShutUpPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Fast Home Shortcuts",
            style = MaterialTheme.typography.titleLarge.copy(
                color = p.inkPrimary,
                fontSize = 20.sp
            ),
            textAlign = TextAlign.Center
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PreviewHeroBox(
                modifier = Modifier.weight(1f),
                bg = p.heroPrimaryBg,
                fg = p.heroPrimaryFg,
                iconRes = R.drawable.ic_wifi,
                title = "Current Room",
                subtitle = "5 s Wi-Fi scan\n+ optional corners"
            )
            PreviewHeroBox(
                modifier = Modifier.weight(1f),
                bg = p.heroSecondaryBg,
                fg = p.heroSecondaryFg,
                iconRes = R.drawable.ic_location_pin,
                title = "Other Location",
                subtitle = "Search map or\npaste coordinates"
            )
        }
        Text(
            text = "Tap any saved location under My Locations to edit its rooms and default mode.",
            style = MaterialTheme.typography.bodyMedium.copy(color = p.inkSecondary),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TutorialModesStep() {
    val p = LocalShutUpPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "3-Tier Default Modes",
            style = MaterialTheme.typography.titleLarge.copy(
                color = p.inkPrimary,
                fontSize = 20.sp
            ),
            textAlign = TextAlign.Center
        )
        TierRow(
            badge = "1",
            title = "Room Mode",
            detail = "Used inside a mapped room (e.g., Library → Silent)",
            bg = p.accentSoft,
            fg = p.accent
        )
        TierRow(
            badge = "2",
            title = "Location Default",
            detail = "Used elsewhere in that building (e.g., Hallway → Vibrate)",
            bg = p.secondarySoft,
            fg = p.secondaryDeep
        )
        TierRow(
            badge = "3",
            title = "App Default",
            detail = "Used outside all saved zones (e.g., Ring on Home screen)",
            bg = p.tertiarySoft,
            fg = p.tertiaryDeep
        )
    }
}

@Composable
private fun TutorialDoneStep(pulseScale: Float) {
    val p = LocalShutUpPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(p.secondarySoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = p.secondaryDeep,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = "You're All Set",
            style = MaterialTheme.typography.titleLarge.copy(
                color = p.inkPrimary,
                fontSize = 20.sp
            ),
            textAlign = TextAlign.Center
        )
        Text(
            text = "ShutUp runs automatically with minimal battery. Replay this quick guide anytime in Settings.",
            style = MaterialTheme.typography.bodyMedium.copy(color = p.inkSecondary),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MiniChip(
    modifier: Modifier,
    iconRes: Int,
    label: String,
    bg: Color,
    fg: Color
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = fg,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun PreviewHeroBox(
    modifier: Modifier,
    bg: Color,
    fg: Color,
    iconRes: Int,
    title: String,
    subtitle: String
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(fg.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                color = fg,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = fg.copy(alpha = 0.85f),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        )
    }
}

@Composable
private fun TierRow(
    badge: String,
    title: String,
    detail: String,
    bg: Color,
    fg: Color
) {
    val p = LocalShutUpPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = p.inkPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = p.inkSecondary,
                    fontSize = 11.sp
                )
            )
        }
    }
}
