package com.example.shutup.ui.insights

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.domain.model.QuietEvent
import com.example.shutup.domain.model.QuietEventType
import com.example.shutup.engine.indoor.IndoorMonitorStatus
import com.example.shutup.ui.components.PastelIconBadge
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.theme.BrandAmber
import com.example.shutup.ui.theme.BrandAmberDeep
import com.example.shutup.ui.theme.BrandAmberSoft
import com.example.shutup.ui.theme.BrandTeal
import com.example.shutup.ui.theme.BrandTealDeep
import com.example.shutup.ui.theme.BrandTealSoft
import com.example.shutup.ui.theme.InkSecondary
import com.example.shutup.ui.theme.LocalShutUpPalette
import com.example.shutup.ui.theme.PureWhite
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyInsightBucket(
    val dayLabel: String,
    val autoQuietCount: Int,
    val overrideCount: Int
)

/**
 * Pure Kotlin aggregator computing live 7-day chart buckets and totals from QuietEvents.
 */
object InsightsAggregator {
    fun buildLast7Days(events: List<QuietEvent>, nowMillis: Long = System.currentTimeMillis()): List<DailyInsightBucket> {
        val labelFmt = SimpleDateFormat("EEE", Locale.US)
        val dayKeyFmt = SimpleDateFormat("yyyyMMdd", Locale.US)

        val buckets = LinkedHashMap<String, Triple<String, Int, Int>>()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        cal.add(Calendar.DAY_OF_YEAR, -6)
        repeat(7) {
            val d = cal.time
            buckets[dayKeyFmt.format(d)] = Triple(labelFmt.format(d), 0, 0)
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        for (event in events) {
            val key = dayKeyFmt.format(Date(event.timestampMillis))
            val existing = buckets[key] ?: continue
            when (event.eventType) {
                QuietEventType.APPLIED_MODE ->
                    buckets[key] = existing.copy(second = existing.second + 1)
                QuietEventType.MANUAL_OVERRIDE_PAUSED ->
                    buckets[key] = existing.copy(third = existing.third + 1)
                else -> Unit
            }
        }
        return buckets.values.map { DailyInsightBucket(it.first, it.second, it.third) }
    }
}

/**
 * Live data-backed Insights screen (leaves frozen Phase 1 InsightsScreen.kt untouched).
 */
@Composable
fun LiveInsightsScreen(
    events: List<QuietEvent>,
    indoorStatus: IndoorMonitorStatus
) {
    val p = LocalShutUpPalette.current
    val autoCount = remember(events) { events.count { it.eventType == QuietEventType.APPLIED_MODE } }
    val overrideCount = remember(events) { events.count { it.eventType == QuietEventType.MANUAL_OVERRIDE_PAUSED } }
    val buckets = remember(events) { InsightsAggregator.buildLast7Days(events) }
    val maxVal = remember(buckets) {
        buckets.maxOfOrNull { maxOf(it.autoQuietCount, it.overrideCount) }?.coerceAtLeast(1) ?: 1
    }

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
            text = "Insights",
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
        )
        Text(
            text = "Your recent automatic sound switches and power usage.",
            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiveMetricWaveCard(
                value = autoCount.toString(),
                label = "Auto-Silenced",
                background = if (p.isDark) p.surface else BrandTeal,
                foreground = if (p.isDark) p.inkPrimary else PureWhite,
                modifier = Modifier.weight(1f)
            )
            LiveMetricWaveCard(
                value = overrideCount.toString(),
                label = "Overrides",
                background = if (p.isDark) p.accent else BrandAmber,
                foreground = if (p.isDark) p.onAccent else PureWhite,
                modifier = Modifier.weight(1f)
            )
        }

        ShutUpCard(contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Weekly Quiet Overview", style = MaterialTheme.typography.titleMedium)
                StatusPill(
                    text = "Last 7 days",
                    containerColor = p.secondarySoft,
                    contentColor = p.secondaryDeep
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                buckets.forEach { bucket ->
                    val autoH = (16f + (bucket.autoQuietCount.toFloat() / maxVal) * 86f).dp
                    val overrideH = (10f + (bucket.overrideCount.toFloat() / maxVal) * 86f).dp
                    val barPrimary = if (p.isDark) p.inkPrimary else BrandTeal
                    val barSecondary = if (p.isDark) p.inkMuted else BrandAmber
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(7.dp)
                                    .height(autoH)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (bucket.autoQuietCount > 0) barPrimary else barPrimary.copy(alpha = 0.22f))
                            )
                            Box(
                                modifier = Modifier
                                    .width(7.dp)
                                    .height(overrideH)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (bucket.overrideCount > 0) barSecondary else barSecondary.copy(alpha = 0.28f))
                            )
                        }
                        Text(
                            text = bucket.dayLabel,
                            style = MaterialTheme.typography.labelSmall.copy(color = p.inkSecondary)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiveLegendDot(if (p.isDark) p.inkPrimary else BrandTeal, "Auto-Quiet")
                Spacer(Modifier.width(18.dp))
                LiveLegendDot(if (p.isDark) p.inkMuted else BrandAmber, "Manual Override")
            }
        }

        ShutUpCard(contentPadding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PastelIconBadge(
                    iconRes = R.drawable.ic_battery,
                    containerColor = if (indoorStatus.isMonitoring) p.secondarySoft else p.tertiarySoft,
                    iconTint = if (indoorStatus.isMonitoring) p.secondaryDeep else p.tertiaryDeep,
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (indoorStatus.isMonitoring) "Active Inside Saved Location" else "Idle — Saving Battery",
                        style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface)
                    )
                    Text(
                        text = if (indoorStatus.isMonitoring) {
                            "Last check saw ${indoorStatus.lastScanApCount} Wi-Fi routers • Scans only when you move."
                        } else {
                            "Outside saved locations • No indoor Wi-Fi scans running."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMetricWaveCard(
    value: String,
    label: String,
    background: Color,
    foreground: Color = PureWhite,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(132.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = Path().apply {
                moveTo(0f, size.height * 0.78f)
                cubicTo(
                    size.width * 0.28f, size.height * 0.56f,
                    size.width * 0.58f, size.height * 0.96f,
                    size.width, size.height * 0.66f
                )
            }
            drawPath(
                path = path,
                color = foreground.copy(alpha = 0.22f),
                style = Stroke(width = 4f)
            )
            drawCircle(
                color = foreground.copy(alpha = 0.12f),
                radius = size.width * 0.24f,
                center = Offset(size.width * 0.88f, size.height * 0.16f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.displayLarge.copy(
                    color = foreground,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = foreground.copy(alpha = 0.88f),
                    fontSize = 13.sp
                )
            )
        }
    }
}

@Composable
private fun LiveLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(8.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary))
    }
}
