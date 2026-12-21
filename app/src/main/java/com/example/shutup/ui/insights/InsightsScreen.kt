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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.shutup.ui.theme.PureWhite

@Composable
fun InsightsScreen() {
    val days = listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Insights",
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 26.sp)
        )
        Text(
            text = "Quiet time overview and background battery guard.",
            style = MaterialTheme.typography.bodyMedium
        )

        // Two bold KPI cards mirroring the Report screen in reference image #2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricWaveCard(
                value = "0",
                label = "Auto-Silenced",
                background = BrandTeal,
                modifier = Modifier.weight(1f)
            )
            MetricWaveCard(
                value = "0m",
                label = "Quiet Time",
                background = BrandAmber,
                modifier = Modifier.weight(1f)
            )
        }

        // 7-day bar chart overview card
        ShutUpCard(contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Weekly Quiet Overview",
                    style = MaterialTheme.typography.titleMedium
                )
                StatusPill(
                    text = "Last 7 days",
                    containerColor = BrandTealSoft,
                    contentColor = BrandTealDeep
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
                days.forEach { day ->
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
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(BrandTeal.copy(alpha = 0.25f))
                            )
                            Box(
                                modifier = Modifier
                                    .width(7.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(BrandAmber.copy(alpha = 0.35f))
                            )
                        }
                        Text(
                            text = day,
                            style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary)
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
                LegendDot(color = BrandTeal, label = "Auto-Quiet")
                Spacer(Modifier.width(18.dp))
                LegendDot(color = BrandAmber, label = "Manual Override")
            }
        }

        // Battery guard report card
        ShutUpCard(contentPadding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PastelIconBadge(
                    iconRes = R.drawable.ic_battery,
                    containerColor = BrandAmberSoft,
                    iconTint = BrandAmberDeep,
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Battery Guard: StandBy",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "0 indoor Wi-Fi bursts active. Scans wake only inside saved buildings after motion.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricWaveCard(
    value: String,
    label: String,
    background: Color,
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
                color = Color.White.copy(alpha = 0.28f),
                style = Stroke(width = 4f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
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
                    color = PureWhite,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = PureWhite.copy(alpha = 0.92f),
                    fontSize = 13.sp
                )
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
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
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary)
        )
    }
}
